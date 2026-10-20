# 一次性 adb 授权：不装 Shizuku，也能让 App 拿到系统级能力

> 这是一份**能力方案 + 风险警示**，不是"一键脚本"。
> 本仓库**已经用了其中一条**：`WRITE_SECURE_SETTINGS`（只用于输入法的自动切换/还原，见第 3 节）。其余权限（`READ_LOGS`、`DUMP`、appops、device owner）尚未实现，授了也不会自动生效。
> 如果你只是普通用户，**不需要执行本文任何命令**；App 的功能在没有这些权限时都能用，只是少了"静默"这一层。

---

## 0. 先看这一段（风险警示）

这套方案的本质是：**你亲手用 adb 把一个普通 App 变成高权限 App**。

一旦授权完成，App 做这些事情**不会再弹窗问你**：

- 改系统设置
- 读系统日志、跑 dumpsys
- （device owner 档）静默安装应用、锁机、恢复出厂

**而本项目还支持"手机连电脑端"。远程指令 + 本地高权限 = 别人可以借电脑端遥控你的手机。** 如果你要开这些权限，请同时确认：

1. 配对只连你自己的电脑，配对令牌不外泄
2. 电脑端设置了「允许才配对」「撤销即停」这类门禁
3. App 侧对高危操作保留二次确认和审计日志
4. 不把配对二维码截图发给别人

### 哪些权限**不要**乱给

| 权限 / 能力 | 为什么危险 |
|---|---|
| `device owner`（设备所有者） | 能恢复出厂、锁机、静默装应用。**只在专属设备上用**，不要在日常主力机开（且要求手机没有登录账号） |
| `READ_LOGS` | 能读系统日志，可能包含其他应用的信息。只给自己写的、可信的 App |
| `WRITE_SECURE_SETTINGS` | 能静默改系统设置。如果 App 还接受远程指令，等于把"改系统"的按钮交给远端 |
| `MANAGE_EXTERNAL_STORAGE` | 全盘文件访问。除非真需要，否则别开 |
| `READ_SMS` / `READ_CALL_LOG` / `READ_CONTACTS` / 精确定位 | 隐私数据。本项目用不到就别授 |
| 任何"来源不明的 APK" | 高权限 + 不可信代码 = 手机被接管。**不要给别人的 App 跑本文的命令** |
| 网上流传的"一键授权脚本" | 你看不清它到底授了什么。要么自己逐条执行，要么不执行 |

**原则：只给"当前功能确实要用"的那一条，给完立刻验证，不用了就撤销。**

---

## 1. 与 Shizuku 的区别（先选路线）

| 方案 | 装几个 App | 需要 adb 的次数 | 重启后 | 能力上限 |
|---|---|---|---|---|
| 无障碍（本仓库现状） | 1 | 0 | 仍在 | 只能操作界面 |
| **一次性 adb 授权（本文）** | **1** | **1 次** | **仍在，不用重跑** | 指定权限对应的系统 API |
| Shizuku | 2 | 每次重启后 | 失效，要重新拉起 | 完整 shell |
| 自建 shell 中转 | 1 | 每次重启后 | 失效，要重新拉起 | 完整 shell |
| root | 1 | 0 | 仍在 | 最高 |

本文只讲**第二行**：一次 adb、永久、单 App、能力有限但足够覆盖大部分"改设置 / 看系统状态 / 装应用"的需求。

> 注意：一次性授权**拿不到**任意 shell 命令、平行虚拟屏、静默卸载任意应用。这些必须走 Shizuku 那条"每次重启重跑"的路。

---

## 2. 能拿到什么（按档位）

### 档位 A：`pm grant` —— 直接授予权限

| 权限 | 能做什么 | 备注 |
|---|---|---|
| `android.permission.WRITE_SECURE_SETTINGS` | 读写 `Settings.Secure/Global`：屏幕超时、自动旋转、动画倍速、字体缩放、甚至重新打开无障碍服务 | 本档最实用的一条 |
| `android.permission.READ_LOGS` | 读 logcat | 诊断崩溃/异常 |
| `android.permission.DUMP` | 执行 dumpsys | 诊断电量、网络、进程状态 |

**前提**：App 的 `AndroidManifest.xml` 里必须声明这些权限，否则 `pm grant` 会失败。

其中 `WRITE_SECURE_SETTINGS` **本仓库已经声明并在使用**——`ImeSwitcher` 用它静默切换输入法（AI 说话时切到内置输入法，说完切回你原来的）。没授权时 `canSwitchSilently()` 返回 false，功能自动降级为"提示你手动切换"，不会崩。

```xml
<uses-permission android:name="android.permission.WRITE_SECURE_SETTINGS"
    tools:ignore="ProtectedPermissions" />
<!-- 以下两条本仓库尚未声明，要用请自行添加 -->
<uses-permission android:name="android.permission.READ_LOGS"
    tools:ignore="ProtectedPermissions" />
<uses-permission android:name="android.permission.DUMP"
    tools:ignore="ProtectedPermissions" />
```

### 本仓库已有的先例：输入法自动切换

这是一个可以直接照抄的"可选特权 + 优雅降级"样板：

1. 清单里声明 `WRITE_SECURE_SETTINGS`
2. 用前先查：`ctx.checkSelfPermission(...) == PERMISSION_GRANTED`
3. 有权限 → `Settings.Secure.putString(DEFAULT_INPUT_METHOD, ...)` 静默切
4. 没权限 → 界面上给出那条 `adb shell pm grant ...` 命令，并提供「复制命令」「重新尝试授权」
5. 权限被拒绝/异常一律 catch，退回手动路径

新增任何特权能力，都应沿用这 5 步。

### 档位 B：`appops` —— 授予"操作"而不是"权限"

| 操作 | 能做什么 |
|---|---|
| `GET_USAGE_STATS` | 读应用使用统计（谁在用、用了多久） |
| `SYSTEM_ALERT_WINDOW` | 悬浮窗（也可以让用户在设置里手动开） |
| `RUN_IN_BACKGROUND` / `START_FOREGROUND` | 后台运行/前台服务限制豁免（各版本名称不同） |

### 档位 C：device owner —— 设备所有者（慎用）

| 能力 | 说明 |
|---|---|
| 静默安装 APK | 不弹安装界面 |
| 静默授予别的 App 运行时权限 | `setPermissionGrantState` |
| Kiosk / 锁屏任务 | 把手机锁在某个应用里 |
| 禁用摄像头、挂起应用 | 设备策略 |
| 修改部分全局设置 | 有白名单，不是任意键 |
| 恢复出厂 | **最重的一条** |

**前提**：手机**不能已登录账号**（通常要恢复出厂后设置），且 App 内要实现 `DeviceAdminReceiver`。本仓库当前**没有**实现。

---

## 3. 怎么执行（以本仓库的 applicationId 为例）

> applicationId：`com.voicecompanion.app`
> 注意：`WRITE_SECURE_SETTINGS` 授权后**立刻生效**（输入法自动切换）。`READ_LOGS` / `DUMP` / appops 目前没有对应代码，授了不会有任何变化，要自己写读取逻辑。

### 3.1 连接手机

```bash
adb devices            # 确认设备已连接
adb shell getprop ro.product.model   # 确认是对的手机
```

### 3.2 最小配置（推荐只做这一档）

```bash
# 改系统设置（含自恢复无障碍）
adb shell pm grant com.voicecompanion.app android.permission.WRITE_SECURE_SETTINGS

# 诊断：日志 + dumpsys
adb shell pm grant com.voicecompanion.app android.permission.READ_LOGS
adb shell pm grant com.voicecompanion.app android.permission.DUMP
```

### 3.3 按需：使用统计

```bash
adb shell appops set com.voicecompanion.app GET_USAGE_STATS allow
```

### 3.4 不推荐（除非你清楚代价）：device owner

```bash
# 需要 App 内先实现 DeviceAdminReceiver，并把 com.xxx/.XxxReceiver 换成实际组件名
adb shell dpm set-device-owner com.voicecompanion.app/.XxxReceiver
```

如果报错 `Not allowed to set the device owner because there are already some accounts on the device`，说明手机有账号——官方要求先恢复出厂并确保没有账号。

---

## 4. 验证

```bash
# 看权限是否授予
adb shell dumpsys package com.voicecompanion.app | grep -E "WRITE_SECURE_SETTINGS|READ_LOGS|DUMP"

# 看 appops
adb shell appops get com.voicecompanion.app GET_USAGE_STATS

# 看 device owner
adb shell dpm list-owners
```

**只看"命令成功"不算数**——要打开 App 对应功能，确认它真的能改设置/读日志，且没有崩溃。

---

## 5. 撤销与恢复

```bash
# 撤销权限
adb shell pm revoke com.voicecompanion.app android.permission.WRITE_SECURE_SETTINGS
adb shell pm revoke com.voicecompanion.app android.permission.READ_LOGS
adb shell pm revoke com.voicecompanion.app android.permission.DUMP

# 撤销 appops（改回默认）
adb shell appops set com.voicecompanion.app GET_USAGE_STATS default

# 撤销 device owner（先移除管理权，才能正常卸载 App）
adb shell dpm remove-active-admin com.voicecompanion.app/.XxxReceiver
```

- 卸载 App 会一并清掉 A/B 档授权；重装后要重新授权
- **device owner 不移除就卸不掉 App**，务必记住这一点

---

## 6. 常见问题

**Q：重启后还在吗？**
A：在。`pm grant` / `appops` / device owner 都持久化在系统里。**只有 Shizuku 那种 shell 中转会失效**，需要重新用 adb 拉起。

**Q：升级 App 会掉吗？**
A：不会。权限按包名保存，覆盖安装不影响；卸载重装会掉。

**Q：授了 `WRITE_SECURE_SETTINGS` 会立刻看到什么变化？**
A：输入法自动切换立刻可用（AI 说话时切到内置输入法，说完切回你原来的）。其他系统设置项目前没有对应功能，需要二次开发才会用到。

**Q：为什么有些手机 `pm grant WRITE_SECURE_SETTINGS` 会失败？**
A：部分厂商 ROM / Android 版本限制较严。先确认开发者选项和"USB 调试（安全设置）"已开；仍失败就是该 ROM 不允许，无解。

**Q：授了就能"任意执行命令"吗？**
A：不能。任意命令需要 shell 身份，只能靠 Shizuku/root。本文这档是"指定权限对应的系统 API"。

**Q：能把 A/B/C 三档都给 AI 用吗？**
A：技术上可以，产品上不建议默认全开。推荐"能力开关 + 高危操作二次确认 + 审计日志"，并且只给当前功能真正需要的那几条。

---

## 7. 给二次开发者的建议

1. **默认只开 A 档最小集**（改设置 + 读日志），能覆盖大部分"让 AI 更懂手机状态"的需求
2. 每次新增一条权限，先问三个问题：这个功能非它不可吗？能不能用系统公开 API 代替？出错时用户看得出来吗？
3. 所有高危动作（装应用、改安全设置、锁机）必须走 App 内确认，不要静默执行
4. 如果 App 支持远程连接，**远程端 × 高权限必须额外加一道审批**，否则等于把手机交给远端
5. device owner 只在专用设备上使用；不要写进"一键安装脚本"发给普通用户
6. 授权过程要可回滚（本文第 5 节），并在文档里写清楚

---

## 8. 参考

- [Android 官方：测试设备管理（device owner 需无账号/恢复出厂）](https://source.android.com/docs/devices/admin/testing-setup)
- [Can I set Device Owner without a factory reset?](https://bayton.org/android/android-enterprise-faq/can-i-set-device-owner-without-factory-reset/)
- [Granting write access to secure settings（adb 授予 WRITE_SECURE_SETTINGS）](https://fmd-foss.org/docs/fmd-android/granting-secure-settings-access)
- [Shizuku（shell 路线，Apache-2.0）](https://github.com/RikkaApps/Shizuku)
- [Dhizuku（device owner 中转，开源）](https://f-droid.org/packages/com.rosan.dhizuku/)
