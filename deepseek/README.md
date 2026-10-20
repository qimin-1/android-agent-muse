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
| `lib/lan-tls.js` | 局域网直连（§4）：自签 CA 与服务器证书，起 TLS 端口只转发配对与长连接 |
| `cordis.patch.yml` | 声明插件挂进 dsh 的那一行（`insert`） |

运行期产生的文件：

- `~/.dsh/companion/state.json`：已配对设备与手机会话/电脑会话的绑定关系（权限 600）
- `~/.dsh/companion/audit.ndjson`：配对、连接、撤销等审计流水（权限 600）
- `~/.dsh/companion/lan/`：局域网自签证书（仅启用局域网直连时生成，见 §4）

---

## 2. 环境要求

- dsh **>= 0.2.1-rc.2**（插件通过 `webServer` / `connection` / `sessionController` / `workspaceRegistry` 四个服务接入）
- Node.js 22+（跟随 dsh 的运行环境）
- 手机端 App 需为支持「两阶段配对」的版本（本仓库 `app/` 的当前版本）
- **对外地址必须是 HTTPS**：App 只接受 `https://` 开头的配对地址（明文 HTTP 会被拒绝）。
  没有域名也没关系——插件自带的局域网直连（§4）本身就是 TLS，地址同样是 `https://`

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

插件只有三个运行期依赖：`ws`（WebSocket）、`qrcode`（服务端生成配对二维码 SVG）、`node-forge`（**纯 JS** 生成局域网自签证书，不依赖 openssl，Linux / macOS / Windows 行为一致）。仓库里**不带 lock 文件**，也不会安装 dsh 主包——`@deepseek-ai/dsh` 是可选 peer 依赖，由宿主进程提供。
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
[dsh-companion] LAN access on https://<lan-ip>:3083 (pairing) and http://<lan-ip>:3084/companion/ca.crt (CA download)
[dsh-companion] LAN pairing url: https://192.168.1.20:3083
```

（后两行只在启用局域网直连、且机器上有可用的私有网卡时出现；没有就跳过，不影响公网那条路。）

### 3.5 生成二维码

打开 dsh 网页 →「设置」→「手机配对」→「显示配对二维码」。
手机 App：主对话输入条「＋」→「💻 连电脑」→ 扫码。

面板上会出现三块二维码：公网配对码、局域网配对码、CA 证书下载码（后两块仅在局域网可用时显示）。

---

## 4. 局域网直连（同一个 WiFi，免域名）

没有域名、或者不想让配对流量绕公网时用这条：手机和电脑连同一个 WiFi，插件自带 TLS 端口直连，
**配对码和长连接都不出局域网**。电脑端零额外步骤——不用跑脚本、不用装 nginx、不用 root，证书由插件自己签。

### 4.1 手机端三步

1. 电脑上打开 dsh 网页 →「设置」→「手机配对」→「显示配对二维码」
2. **用手机浏览器**扫「CA 证书」那个码 → 下载证书文件 → **再走"设置"里的入口把它装进系统**
   （设置 → 安全 / 系统安全 → 凭据存储 → 从存储设备安装证书 → 选「**CA 证书**」→ 仍然安装
   → 文件选择器左上角「显示根目录」→ 下载 → 选那个 `.crt`）。
   **下载不等于安装**，这是最容易卡住的一步；逐屏步骤、厂商菜单差异、故障对照表见
   **[局域网配对完整教程](教程-局域网配对.md)**
   **只需装一次**：以后电脑换 IP、服务器证书重签，手机上都不用再动。
   装完**把 App 完全退掉（后台划掉）再打开**——已经在跑的 App 看不到刚装进去的证书，
   直接扫配对码会报证书错误
3. **用手机 App** 扫「局域网直连」那个码 → 电脑端点「允许」，完成

> 第 2 步必须用**浏览器**扫、并且必须走那个明文端口：装证书之前用 https 下载会先报证书错误（鸡生蛋）。
> 想确认装上了没：凭据存储 →「信任的证书」→「用户」页签里应能看到 `DSH Companion LAN CA`。

### 4.2 端口与防火墙

| 端口 | 默认 | 作用 |
|---|---|---|
| TLS | 3083 | 局域网配对与 `/companion/ws`；**只放行** `/companion/public/*` 与 `/companion/ws`，其余路径一律 404 |
| 明文 | 3084 | 只发 CA 证书（给手机浏览器下载用） |

端口可在 profile 补丁里改：

```yaml
- id: dsh-companion
  config:
    lanEnabled: true        # 不要局域网直连就设 false
    lanHttpsPort: 3083
    lanHttpPort: 3084
    lanUpstreamPort: 3081   # 插件所在的 dsh 进程端口
```

开了系统防火墙要放行这两个端口，**只对局域网网段开放**。ufw 例：

```bash
sudo ufw allow from 192.168.0.0/24 to any port 3083 proto tcp comment 'dsh-companion LAN pairing'
sudo ufw allow from 192.168.0.0/24 to any port 3084 proto tcp comment 'dsh-companion CA download'
```

### 4.3 证书是怎么来的（所以不需要写脚本）

- 用 **node-forge 纯 JS** 现签：不调用 openssl、不依赖任何系统命令，Linux / macOS / Windows 行为一致
- **CA 签一次**（10 年有效）；**服务器证书每次启动按当前网卡 IP 重签** → 内网 IP 变了自动跟上，
  手机上装过的 CA 不用重装，重新扫一次码就行
- 自动排除 docker 网桥之类的地址（优先 `192.168.*` → `10.*` → 其它私有段）
- 落在 `~/.dsh/companion/lan/`：`ca.crt.pem` / `ca.key.pem`(600) / `server.crt.pem` / `server.key.pem`(600)
- **CA 私钥只留在本机，不要外传**：拿到它的人可以为这个地址伪造证书

### 4.4 局域网端口故意不做的事

- 不转发 `/companion/admin/*`，也不转发 dsh 本体界面 → 同一个 WiFi 下别人扫不到你的 dsh 后台
- 不绕过 companion 自己的鉴权：配对仍要一次性码 + 电脑端点「允许」，长连接仍要 Bearer 令牌
- 不开启明文业务流量：App 侧只多信任「用户自己安装的 CA」，明文 HTTP 依旧被拒

---

## 5. 配对流程（两阶段）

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

## 6. 路由清单

| 路由 | 方法 | 鉴权 | 说明 |
|---|---|---|---|
| `/companion/ws` | Upgrade | `Authorization: Bearer <设备令牌>` | 手机长连接（心跳 30s，单帧上限 256KB） |
| `/companion/public/ping` | GET | 无 | 存活探测 |
| `/companion/public/pair/claim` | POST | 无（按 IP 限速 10 次/分） | 扫码后登记 pending claim |
| `/companion/public/pair/status` | POST | claimSecret（按 IP 限速 120 次/分） | 轮询审批结果 / 领取令牌 |
| `/companion/admin/ping` | GET | dsh 浏览器会话 | 本机探活 |
| `/companion/admin/status` | GET | dsh 浏览器会话 | 设备列表、待确认数、对外地址 |
| `/companion/admin/pair/start` | POST | dsh 浏览器会话 | 生成配对码与二维码 SVG（含局域网与 CA 两个码） |
| `/companion/admin/pair/claims` | GET | dsh 浏览器会话 | 待确认列表 |
| `/companion/admin/pair/claims/:id/approve|reject` | POST | dsh 浏览器会话 | 允许 / 拒绝 |
| `/companion/admin/devices/:id/revoke` | POST | dsh 浏览器会话 | 撤销设备 |

`admin` 路由的鉴权沿用 dsh 自身的浏览器会话（`connection.requestRejection`）；异常时按 **fail-closed** 返回 503。

局域网 TLS 端口（§4）只转发上表里的 `/companion/public/*` 与 `/companion/ws`，`admin` 那几行**不转发**。

---

## 7. 反向代理 / 门禁

公网部署时，外层门禁需要放行这三条（方法、路径都要对上）：

```
/companion/public/pair/claim
/companion/public/pair/status
/companion/ws          （需要透传 Upgrade / Connection 头）
```

`/companion/admin/*` 不要放行给公网匿名访问，它依赖 dsh 的浏览器 cookie。

走局域网直连（§4）时不经过这层门禁——companion 自己的配对码与 Bearer 令牌就是那道鉴权。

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

## 8. 数据与卸载

- 状态：`~/.dsh/companion/state.json`；审计：`~/.dsh/companion/audit.ndjson`；局域网证书：`~/.dsh/companion/lan/`
- 卸载：从 `~/.dsh/profiles/web/package.json` 的依赖与插件列表里删掉 `dsh-companion`，重启 dsh，再删除插件目录；需要一并清空设备记录时删除 `~/.dsh/companion/`
- 撤销设备**不会删除**它在电脑上的工作区与会话（保留数据，重新配对会新建独立工作区）

---

## 9. 已知限制

- **App 端强制校验 `https://`**：明文 HTTP 配不上对。局域网走的是自签 TLS（§4），所以同样是 https；
  但**不要**把局域网那两个端口暴露到公网，它们只该对局域网网段开放
- **局域网直连要求手机装过一次 CA**：没装时握手会被系统拒绝（这是预期行为，不是故障）；
  Android 不允许 App 自己往系统里装证书，所以这一步只能由用户手动完成。
  各厂商菜单名不同，**ColorOS / OPPO / 一加 还会拦掉"点下载的文件装证书"这条路**，只能走设置入口——
  逐屏步骤见 [局域网配对完整教程](教程-局域网配对.md)
- 局域网 IP 变了要重新扫码配对（电脑端证书会自动重签，手机端不用重装证书）
- 单实例：一个 dsh 进程只挂一个 companion 插件
- 每台手机在电脑端有独立工作区（`~/dsh-companion-workspaces/<设备ID前8位>`），不同手机之间互相看不到会话