# dsh-companion — 手机与电脑端 dsh 的桥接插件

让「lin渊」Android App 扫码连接本机的 DeepSeek Harness（dsh）：配对、把手机上的任务交给电脑端智能体执行、把电脑上的危险操作推到手机审批、远程查看/切换电脑端的模型与专家角色。

本目录就是**电脑端**的全部代码（手机端 App 在本仓库 `app/`）。

---

## 1. 组成

| 文件 | 作用 |
|---|---|
| `lib/index.js` | 插件入口（Host 半区）：注册 HTTP 路由与 `/companion/ws` 升级入口，处理对外地址解析 |
| `lib/hub.js` | 连接与任务中枢：WS 心跳、任务派发、进度回流、审批转发、设备工作区 |
| `lib/pairing.js` | 两阶段配对：二维码一次性码 → pending claim → 电脑端「允许」→ 一次性令牌 |
| `lib/store.js` | 状态与审计落盘（`~/.dsh/companion/`） |
| `lib/client.js` | 插件界面（Client 半区）：注入 dsh 设置页的「手机配对」面板 |
| `cordis.patch.yml` | 声明插件挂进 dsh 的那一行（`insert`） |

运行期产生的两个文件：

- `~/.dsh/companion/state.json`：已配对设备与手机会话/电脑会话的绑定关系（权限 600）
- `~/.dsh/companion/audit.ndjson`：配对、连接、撤销等审计流水（权限 600）

---

## 2. 环境要求

- dsh **>= 0.2.1-rc.2**（插件通过 `webServer` / `connection` / `sessionController` / `workspaceRegistry` 四个服务接入）
- Node.js 22+（跟随 dsh 的运行环境）
- 手机端 App 需为支持「两阶段配对」的版本（本仓库 `app/` 的当前版本）
- **对外地址必须是 HTTPS**：App 只接受 `https://` 开头的配对地址（明文 HTTP 会被拒绝）

---

## 3. 安装

### 3.1 放置插件并装依赖

```bash
# 放在任意固定目录，下面以 ~/dsh/companion-plugin 为例
git clone <本仓库> linyuan-muse
cp -r linyuan-muse/deepseek ~/dsh/companion-plugin

cd ~/dsh/companion-plugin
pnpm install --prod      # 或： npm install --omit=dev
```

插件只有两个运行期依赖：`ws`（WebSocket）与 `qrcode`（服务端生成配对二维码 SVG）。仓库里**不带 lock 文件**，也不会安装 dsh 主包——`@deepseek-ai/dsh` 是可选 peer 依赖，由宿主进程提供。
**没有 `node_modules` 时 dsh 会直接加载失败**，这一步不能省。

### 3.2 接入 dsh profile

编辑 `~/.dsh/profiles/web/package.json`：

```jsonc
{
  "dependencies": {
    // 用 link: 指向本地目录，改完插件重启 dsh 即可生效，不需要重新发版
    "dsh-companion": "link:/home/<你的用户名>/dsh/companion-plugin"
  },
  "dsh": {
    "profile": {
      "plugins": [
        // ……你原有的插件……
        "dsh-companion"
      ]
    }
  }
}
```

插件自带的 `cordis.patch.yml` 里已有一行插入声明：

```yaml
- insert:
    - id: dsh-companion
      name: dsh-companion
```

### 3.3 配置对外地址

手机扫码后会直接连这个地址，所以它必须是**手机能访问到、且是 https** 的地址。三选一（优先级从高到低）：

1. **profile 补丁**（推荐）：在 `~/.dsh/profiles/web/cordis.patch.yml` 末尾加

   ```yaml
   - id: dsh-companion
     config:
       publicBaseUrl: https://dsh.example.com
   ```

2. **环境变量**（systemd 写进 `EnvironmentFile` 或 `Environment=`）

   ```bash
   DSH_COMPANION_PUBLIC_URL=https://dsh.example.com
   ```

3. **都不配**：按请求头推断——读 `X-Forwarded-Proto` / `X-Forwarded-Host` / `Host`。反向代理必须正确透传这两个头，否则二维码里的地址会是内网地址。

> 三种都没配出来时，`/companion/admin/pair/start` 会返回 `409 public_base_url_unconfigured`，不会生成一个连不上的二维码。

### 3.4 重启 dsh

```bash
sudo systemctl restart dsh-web     # 按你的部署方式重启 dsh 进程
```

启动日志里应能看到：

```
[dsh-companion] applying v0.1.0
[dsh-companion] public base url: https://dsh.example.com
```

### 3.5 生成二维码

打开 dsh 网页 →「设置」→「手机配对」→「显示配对二维码」。
手机 App：主对话输入条「＋」→「💻 连电脑」→ 扫码。

---

## 4. 配对流程（两阶段）

```
电脑                                          手机
 │  生成一次性配对码（5 分钟）                  │
 │  ───────── 二维码 dsh1://pair?u&c&n ───────▶ │
 │                                              │ POST /companion/public/pair/claim
 │  ◀────────────────────────────────────────── │   { code, deviceName }
 │  登记 pending claim（3 分钟），不建设备       │
 │                                              │
 │  设置页出现「待确认」→ 点「允许」            │
 │  此时才创建设备并生成令牌                    │
 │                                              │ 轮询 /companion/public/pair/status
 │  ────────────── 一次性 deviceToken ─────────▶ │
 │                                              │ 连 /companion/ws（Bearer 令牌）
```

- 二维码 5 分钟内一次性有效；claim 3 分钟；同一时间最多 5 个待确认
- **没有电脑端点「允许」不会发放任何令牌**，扫码只产生一条待确认记录
- 令牌只在 approved 后返回一次，之后服务端只留哈希
- 撤销设备：该设备的 WS 立即以 `1008` 断开，正在跑的任务取消，审批回落到电脑端

---

## 5. 路由清单

| 路由 | 方法 | 鉴权 | 说明 |
|---|---|---|---|
| `/companion/ws` | Upgrade | `Authorization: Bearer <设备令牌>` | 手机长连接（心跳 30s，单帧上限 256KB） |
| `/companion/public/ping` | GET | 无 | 存活探测 |
| `/companion/public/pair/claim` | POST | 无（按 IP 限速 10 次/分） | 扫码后登记 pending claim |
| `/companion/public/pair/status` | POST | claimSecret（按 IP 限速 120 次/分） | 轮询审批结果 / 领取令牌 |
| `/companion/admin/ping` | GET | dsh 浏览器会话 | 本机探活 |
| `/companion/admin/status` | GET | dsh 浏览器会话 | 设备列表、待确认数、对外地址 |
| `/companion/admin/pair/start` | POST | dsh 浏览器会话 | 生成配对码与二维码 SVG |
| `/companion/admin/pair/claims` | GET | dsh 浏览器会话 | 待确认列表 |
| `/companion/admin/pair/claims/:id/approve|reject` | POST | dsh 浏览器会话 | 允许 / 拒绝 |
| `/companion/admin/devices/:id/revoke` | POST | dsh 浏览器会话 | 撤销设备 |

`admin` 路由的鉴权沿用 dsh 自身的浏览器会话（`connection.requestRejection`）；异常时按 **fail-closed** 返回 503。

---

## 6. 反向代理 / 门禁

公网部署时，外层门禁需要放行这三条（方法、路径都要对上）：

```
/companion/public/pair/claim
/companion/public/pair/status
/companion/ws          （需要透传 Upgrade / Connection 头）
```

`/companion/admin/*` 不要放行给公网匿名访问，它依赖 dsh 的浏览器 cookie。

如果前面还有一层 nginx，建议：

```nginx
proxy_set_header Host              $host;
proxy_set_header X-Forwarded-Proto $scheme;
proxy_set_header X-Forwarded-Host  $host;
proxy_set_header X-Real-IP         $remote_addr;
proxy_set_header Upgrade           $http_upgrade;
proxy_set_header Connection        "upgrade";
```

---

## 7. 数据与卸载

- 状态：`~/.dsh/companion/state.json`；审计：`~/.dsh/companion/audit.ndjson`
- 卸载：从 `~/.dsh/profiles/web/package.json` 的依赖与插件列表里删掉 `dsh-companion`，重启 dsh，再删除插件目录；需要一并清空设备记录时删除 `~/.dsh/companion/`
- 撤销设备**不会删除**它在电脑上的工作区与会话（保留数据，重新配对会新建独立工作区）

---

## 8. 已知限制

- **只支持 HTTPS 对外地址**：App 端强制校验 `https://`，局域网明文 HTTP 目前配不上对
- 单实例：一个 dsh 进程只挂一个 companion 插件
- 每台手机在电脑端有独立工作区（`~/dsh-companion-workspaces/<设备ID前8位>`），不同手机之间互相看不到会话
