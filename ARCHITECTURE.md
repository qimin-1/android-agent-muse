# 架构说明（贡献者版）

> 这份文档描述**现在**的代码是什么样、哪些边界不能碰、以及正在往哪里拆。
> 当前是「单体 Activity → 模块化」的起步阶段；目标结构是草案，实际以每个 PR 的说明为准。

## 1. 一句话

一个不依赖 androidx 的纯 Java Android 助手：单个 `MainActivity` + 多个 Service/Receiver + SQLite + 自研 View；通过 OkHttp 调模型，通过无障碍/输入法/通知监听操作手机，通过 WebSocket 连电脑端 dsh。

## 2. 构建约束

- Java 17 source/target，`compileSdk 35`，`minSdk 26`，AGP 8.6.0，Gradle 8.7（已带 wrapper）。
- `applicationId = com.voicecompanion.app`，**故意不改**：改了等于换一个 App，老用户的对话、记忆、设置、已授权限全部丢失。
- `namespace = com.linyuan.app`，与 applicationId 不同，这是历史原因，不要"顺手统一"。
- `android.useAndroidX=false`：不能引 androidx 依赖。新增第三方库前先确认它不依赖 androidx。
- 单模块 `:app`。目标不是多模块 Gradle，而是**包级边界**；在这个体量下多模块收益低、构建更慢。
- APK 约 500MB：229MB SenseVoice 模型 + 102MB 高德 jar + 22MB sherpa AAR。构建和安装慢是正常的，不是卡死。
- **跑单测要用 ASCII 路径**：工程目录名含中文（`lin渊`）时，Gradle 8.7 把测试 worker 的 classpath 写进 UTF-8 argfile，中文 Windows 的 JVM 却按 GBK 解析，结果**全部测试 ClassNotFoundException**（编译和 `assembleDebug` 不受影响）。先 `subst X: <工程路径>`，再从 `X:\` 跑 `gradlew` 即正常（2026-11-21 实测）。

## 3. 运行时组件

```
MainActivity（应用壳，9,327 行；工具执行已拆到 tools/，提示词拼装与消息清洗在 core/）
├─ UI 面板：AssistantPanel / BrowserPanel / AmapMapPanel / GalleryView / PerceptionView ...
├─ 前台/后台服务：TaskRunnerService / AssistTimerService / GroupDiscussService / AutoReplyService / DshCompanionService ...
├─ 自动化：AssistantAccessibilityService / LinYuanImeService / PhoneNotificationListener / FloatBallService
├─ AI：AiClient / OfflineAsr / Tts / ImageGen / EmbeddingClient
├─ 数据：AppDatabase（SQLiteOpenHelper）/ AppSettings（SharedPreferences）/ SecretBox（Keystore AES-GCM）
├─ 电脑联动：DshClient / DshPairing / DshStore / DshNotifier
└─ 群聊：GroupChatManager / AutoReply* / ContactsHelper / PhoneAwareness
```

## 4. 当前债务（按处理优先级）

| 文件 | 行数 | 问题 | 风险 |
|---|---:|---|---|
| `MainActivity.java` | 8,710 | 聊天/语音/浏览器/弹窗仍在类里；起一轮 `handleUserText` 83 → 26 行（`enterGeneratingState` 切生成态、`runUserTurn` 跑后台这一轮，lambda 体整体反缩进 4 格搬移；设备上「发一句话 → 本地兜底回复」两包 7 行日志、2 行库记录逐字一致，截图除时钟与两条时间文字外 0 像素差）；一次回复的落地 `afterAiReply` 87 → 27 行（`finishReplyUi` / `notifyReplyIfReady` / `takeGeneratedImages` / `storeAssistantReply` / `playbackAfterReply`，**0 条登记改写**；设备上「发一句话 → 本地兜底回复 → 落库 → 渲染」两包 7 行日志、2 行库记录逐字一致，截图除时钟与两条时间文字外 0 像素差）；启动流程 `onCreate` 105 → 15 行（按阶段拆成 initCoreServices / runOneTimeRepairs / rescheduleBackgroundWork / bindUiAndInteractions / warmUpEngines / restoreConversationState / attachOverlays / initPasteMenus / fadeInContent）；`applySettingByKey` 按域收成 `applyChatSetting`/`applyMemorySetting`/`applySearchSetting`/`applyMediaSetting`/`applyOtherSetting`，用私有 `SettingApply{DONE,REJECT,UNKNOWN}` 区分「已处理/被拒/不认识」，编排层统一做 `ed.apply()` 与 `syncSettingsControls`；设置读取 `loadSettings()` 按域收成 `loadChatFields`（基础/提示词迁移/采样/思考档位）→ `loadMemoryFields`（超时、记忆开关与权重、各 token 预算、工具轮数）→ `loadSearchFields` → `loadAuxFields`（Embedding/辅助 chat/Vision/人格/压缩/记忆模型/声纹/高德），与写回侧的 `read*FieldsFromUi` 对称；带图链路收成 `resolveVisionInput`（主模型直传/辅助模型描述）→ `runVisionChat`（工具链 + 不支持工具时的 chat 降级）→ 异常时 `retryImageWithAuxVision`（主模型不收图则换辅助视觉模型重做一轮）→ `showImageFlowFailure`（彻底失败复位），`VisionInput` 承载本次视觉输入；六个权限入口（位置/运动/短信/联系人/日历/通话）收成 `requestPermissionGroup(grantedToast, perms...)` + 一行包装，权限组清单只在包装里写一遍；tap_script 的 `start_recording` 收成 `startTapRecording`（现场状态与返回 JSON）→ `attachTapRecorderOverlay`（UI 线程挂载 + 40×50ms 等待，结果用 `OverlayAttach` 承载）→ `createTapRecorderListener`（5 个录制回调），`handleTapScriptTool` 只剩 3 个 action 分发；设置页大屏两列布局已整体外提到 `ui/TabletSettingsLayout`（Host 注入 activity/dp/isWideLayout/collapseContent/phoneAwarenessView；`applyForOrientation` 按宽窄屏进入两列或还原，内部 `collect` → `addEntryRows` → `addColumns`，快照与按原顺序回填也在类内）；输入法通道弹窗整段（状态探测/摘要/动作表/授权指引/切回/自测/电池优化两项）已外提到 `ui/ImeChannelDialog`（Host 七方法，9,132 → 8,996 行）；附件选择浮层（遮罩+三入口）已外提到 `ui/AttachmentPickerPopup`（Host 六方法，8,996 → 8,928 行）；图片落地（Uri→768 长边 JPEG82 Base64、Base64→files/imgs）已外提到 `data/ImageStore`（采样/缩放两个纯函数可 JVM 测，8,928 → 8,860 行）；知识库检索（关键词 8 条 + 向量补 5 条 + 预算拼接）已外提到 `data/KnowledgeSearch`（Host 五方法，8,860 → 8,816 行）；会话上下文切窗（1000 条 → 去锚点 → 预算回填 → 摘要改写）已外提到 `data/ContextSlicer`（Host 六方法，8,816 → 8,777 行）；折叠段限高包装已外提到 `ui/CollapseContentWrapper`（屏高 62% / 360dp 下限，8,777 → 8,732 行）；选完文档的去向（群聊读正文插入/主对话挂附件）已外提到 `chat/DocImportFlow`（Host 十二方法，8,732 → 8,710 行）；通话 VAD 的 5 个回调与整条呼叫生命周期已收进 `voice/CallSession`（`handleLevel`/`handleSpeechStart`/`handleSpeechEnd`/`handleRejected`/`handleError`，Host 注入；Activity 只留 `callSession().isActive()` 等 20 个调用点），打断续读的「已播比例/剩余文本」在 `core/InterruptionPlan`、声纹闸门在 `core/VoiceprintGate`（均带 JVM 单测）；`addMessageView` 收成 `MessageBubble` 外壳 + `createMessageBubble`/`addMessageSections`/`addMessageBodyAndFooter` 三段（普通气泡、`@@THINKING/@@TOOLS` 折叠区、长回复折叠、编辑并重发均已上机验证）；主对话「流式 → 限流重试 → 非流式」三级降级收在 `runChatLadder`（结果用 `ChatOutcome` 返回，非流式最后一档在 `chatWithToolsFull`）；`bindViews` 只按区块调用 8 个 `bind*` 方法（主控件/设置字段/顶栏/系统按钮/视觉密钥/声纹蒸馏/辅助模型/收尾），`bindInteractions` 收成 4 个区块方法（群聊/发送输入/入口按钮/提示音记忆），声纹与自我蒸馏区 `bindVoiceprintAndPersona` 88 → 7 行（按区块拆成 `bindVoiceprintControls` / `bindPersonaControls` / `bindPersonaModelControls` / `bindCompactModelControls`，语句顺序与旧实现逐条相同：83 条语句顺序展开比对 + 负对照可抓出换行；设置页 ④ 自我蒸馏 / ⑤ 声纹两段 20 / 19 个节点逐项一致），设置页工作音效区 `buildWorkSoundUi` 82 → 6 行（总开关 bindWorkSoundMaster / 音量条 bindWorkSoundVolume / 五个事件行 bindWorkSoundRows / 选音效弹窗 showWorkSoundTonePicker；设备上「① 基础开关」滚到工作音效后 28 个节点一致，点音效按钮弹出的 18 行文案一致），设置回填 `bindSettingsValues` 88 → 6 行，按域分成 `bindChatSettingsValues`（基础/采样/超时/惩罚）/ `bindMemorySettingsValues`（记忆开关与预算）/ `bindSearchSettingsValues`（联网开关、密钥池、通知与工作音效）/ `bindAuxSettingsValues`（视觉、高德、声纹与提示），开头与 `bindSettingsValues` 完全重复的一段设置回填已删，`onActivityResult` 只按请求码分发，相机/相册两条重复的图片投递合并到 `deliverPickedImage`，文档导入/备份导出/备份恢复各收成 `handleDocSendResult`/`handleBackupExportResult`/`handleBackupRestoreResult`；输入框发送 `sendText` 92 → 31 行（附件批次 `sendPendingAttachmentsBatch` / 文档 `sendPendingDoc`（后台读取转 `readPendingDocThenSend`）/ 图片或纯文本两支留原处；设备上用 mock 上游发一条消息，落库行与气泡 840×56 像素逐字节一致）；工具清单在 `tools/ToolRegistry`（`build` 426 → 22 行，按组拆到 `addTaskTools`/`addFilteredMemoryTools`/`addWebTools`/`addScheduleSelfTool`/`addPhoneTools`/`addAccessibilityTools`/`addAppTools`，手机/无障碍/app 三组仍共用一个 try 保持「前一组异常即中止后续」；`addMapTools` 116 → 13 行（9 个工具各一个 `map*Tool()` 构造方法，`addMapTools` 只负责按顺序包成 `{"type":"function",...}`，单个 try 保持「任一工具构造失败即中止后续」；JVM 快照单测 `ToolRegistryTest#mapToolSchemasAreStable` 用 SHA-256 锁住 9 份参数 schema），`buildMemoryTools` 463 → 14 行，再拆 `addMemoryCoreTools`/`addMemoryLibraryTools`/`addPerceptionTool`/`addPhoneExtraTools`/`addBrowserNavTools`+`addBrowserPageTools`/`addPhoneStatusTools`/`addGroupReadTools`/`addDocImageTools`+`addDiaryWebTools`；`addPhoneTools` 再分为 `addDeviceBasicsTools`/`addDeviceQuietTools`/`addPhoneQueryTools`，`addAppTools` 再分为 `addDshTool`/`addAppControlTools`/`addFileManagerTool`，全部 `throws Exception` 由原来的单个 try 兜住；清单有 JVM 快照单测 `ToolRegistryTest` 锁住名字与顺序），21 个工具执行器全部搬进 `tools/`（Accessibility/AppControl/Browser/Diary/Document/FileManager/GroupRead/History/Image/Intent/Map/Memory/Phone/PhoneQuery/Screenshot/System/TapScript/Task/Web/WebLink/Assistant，dsh 在 `dsh/DshToolHandler`），Activity 只留薄委托和界面动作；提示词拼装在 `core/SystemPromptText`、预览弹窗在 `ui/PromptPreviewPanel`，设置读取/落盘分在 `readSettingsFromUi()`（按区块调用 `readChatFieldsFromUi`/`readMemoryFieldsFromUi`/`readSearchFieldsFromUi`/`readAuxModelFieldsFromUi`）与 `core/SettingsPrefs`（`write` 88 → 9 行：按域拆成 `writeMainModel` / `writeSampling` / `writeMemorySettings` / `writeSearchSettings` / `writeVisionSettings` / `writeAuxModelSettings` / `writePersonaSettings`，80 个键的落盘顺序与类型由 JVM 单测 `SettingsPrefsTest#keysKeepTheirCallOrderAndTypes` 锁死；「旧实现副本 vs 新实现」5000 组随机 AppSettings 差分 40 万次 Sink 调用无差异，负对照交换相邻两行可抓出），输入框整串文本的默认值/裁剪规则在 `core/SettingsForm`（带 JVM 单测），数值兜底在 `core/SettingsValues`，保存设置时无输入框字段的搬运与声纹阈值兜底在 `core/SettingsCarryOver`，应用名解析在 `core/AppNameResolver`，消息标记清洗在 `core/MarkerStripper`（`stripAll` 98 → 18 行：按标记类型拆成 `cutAtMarker`（@@THINKING/@@TOOLS 截尾）、`dropMemuseBlock`（@@MEMUSE 连删两行）、`dropMarkerLine`（@@IMG/@@DUR/@@UPTO/@@ERR 删本行）、`dropMarkerLines`（@@IMGMODEL/@@MEMORY 按行过滤）、`replaceDocSection`（@@DOC 换成文档标题+正文），顺序与原来一致；行为用「旧实现副本 vs 新实现」30 万条随机差分验证，负对照注入错误可抓出 976 条差异），消息内 @@TOOLS/@@THINKING/@@IMG/@@DOC 标记解析在 `core/MessageContentParts`（`parse` 76 → 27 行：工具日志 extractToolLog / 思考段 extractThinking / 标记截断 cutBefore（@@MEMUSE、@@DUR、@@UPTO 三处原本是同一段写法，收成一个带 marker 参数的私有方法）/ 图片路径 extractImagePath / 文档段 extractDoc / 图片行收集 collectImageLines / 工具日志清洗 cleanToolLog；12 行登记改写；行为由永久单测 `MessageContentPartsSnapshotTest` 的 15 组场景哈希锁死，设备上主对话两轮探针（思考/图片/记忆使用 与 耗时/上限/错误·记忆/文档/工具）节点逐字逐坐标一致、整屏 0 像素差），token 估算与按预算截断在 `core/TextBudget`，思考档位滑杆弹窗在 `ui/ThinkLevelPicker`（`show` 220 → 36 行：卡片外框 buildCardBox / 顶部一组 addHeader / 模型清单 addModelList / 档位滑杆 addLevelSlider，配色与跨块状态装进 Theme/Header/ModelList/LevelSlider 四个私有持有类）、滑杆绘制在 `ui/ThinkLevelSlider`（`onDraw` 84 → 12 行：drawTrack / drawFill（含 Ultra 流光）/ drawMeteors / drawThumb；设备上「中」「高」两档滑杆区像素 0 差异，Ultra 档同区差 4.46 万像素，证明流光与流星分支照常绘制），模型短名在 `core/ModelNames`，朗读文本清洗在 `core/SpeechText`，记忆打分在 `data/MemoryScoring`，长期记忆整理一轮在 `ai/AiClient.consolidateMemories`（91 → 28 行：请求体 `buildConsolidateBody` / 建连接 `openConsolidateConnection` / 写请求 `writeConsolidateRequest` / 解析 `parseConsolidateResponse`；行为由 JVM 单测 `AiClientConsolidateSnapshotTest` 用本地 ServerSocket 锁住 10 个场景的 SHA-256），记忆写入计划在 `tools/MemoryPlans`，子智能体增删改在 `assistant/ManageSubAgentTool`；历史/文档/定时任务/记忆库面板已拆到 `ui/`（记忆库归档页 `showArchived` 244 → 108 → 39 行（外壳 createArchivedBox / 三个批量按钮 addArchivedPickBar（返回 `PickBar`）/ 计数行 addPickCount / 溢出提示 addArchivedOverflowHint / 滚动列表 addArchivedList / 空态与卡片填充 fillArchivedList / 底部三按钮 addArchivedFooter）：单张归档卡片在 `buildArchivedCard`，全选/反选/恢复选中/删除选中的接线在 `wireArchivedBulk`，弹窗尺寸在 `applyArchivedWindow`；普通记忆卡片 `addMemoryCard` 87 → 8 行（外壳 createMemoryCard / 正文 addCardContent / 侧别标签 storeTagOf / 元信息 addCardMeta / 置顶·删除 addCardButtons），已用探针记忆做过卡片区域像素比对与节点比对；单张归档卡片 `buildArchivedCard` 86 → 26 行（`makeCardPainter` / `makeCardSelector` / `addArchivedContent` / `addArchivedMeta` / `addArchivedActionRow`）；归档页实际可走：首页点标题「lin渊」→ 设置 →「🧠 记忆库」→ 筛选下拉（`memoryFilterDropdownButton` 绑的是 `showAssistantTab`）最后一项「📦 已归档」，列表末尾要下滑才看得到（布局里另有一个 `archivedMemoryButton` 是 0dp 高，走不到）；设备上预置 3 条用户侧 + 1 条 `asst:` 侧归档行，12 步 dump 两包逐字逐坐标全等，截图差只在状态栏；**注意归档弹窗取数走 `storeClassWhere(false)`（`store NOT LIKE 'asst:%'`），实际只列用户侧，和 `showArchived` 注释里「归档不分侧」不一致——既存行为，纯搬移轮未动**）；历史对话弹窗 `buildList` 168 → 12 行（备注编辑弹窗 `showEditNote` 97 → 27 行：外壳 buildNoteRoot / 标题 addNoteTitle / 副标题 addNoteSubtitle / 输入框 addNoteInput / 按钮行 buildButtonRow + addCancelButton·addSaveButton / 窗口 applyNoteWindow），单张卡片外壳与点击切换在 `addConversationCard`，标题行与备注徽章在 `addConversationHead`，「失败 N / 记忆」徽章在 `addHistoryBadges`，删除/备注按钮在 `addCardActionButtons`，预览标记清洗与 40 字截断在 `historyPreview`（定时任务面板在 `ui/TaskPanel`：任务管理弹窗 278 → 72 行，微信自动回复管理页 107 → 29 行（外壳 buildAutoReplyManagerRoot / 隐藏占位 addHiddenHint / 权限提示 addPermHint / 上次触发 addLastEventLine / ＋新建时段 addNewRuleButton / 列表 addRuleList + 内容 addRuleListContent / 关闭行 addManagerCloseRow / 总开关接线 wireMasterSwitch），空态在 `showEmptyTaskManager`，弹窗尺寸在 `applyTaskDialogWindow`，自动回复卡片在 `addAutoReplyCard`（任务面板与自动回复管理页共用，`masterNote` 区分是否补「总开关关着」、回调后回到哪个页面），定时任务卡片 `buildTaskCard` 再分「头部 `addTaskCardHeader` / 按钮 `addTaskCardButtons`」，自动回复编辑页 252 → 121 → 58 行（外壳 buildAutoReplyEditorRoot / 滚动表单 addAutoReplyForm / 星期标题 addDaysLabel / 三处联动刷新 buildRefreshAll / 预览行 addPreviewLine / 模型与思考行 addRuleModelRow·addRuleThinkRow / 底部按钮 addEditorButtons），星期选择在 `buildDayPicker`、快捷行在 `buildDayQuickRow`、起止时间行在 `buildTimeRow`、模型/思考深度在 `addModelPickerRow`/`addThinkPickerRow`、校验保存与落 prefs 在 `saveAutoReplyRule`，两个弹窗尺寸统一走 `applyDialogWindow(dlg, factor)`；定时任务编辑页 227 → 102 → 45 行（外壳 buildTaskEditorRoot / 滚动表单 addTaskEditorForm / 频率 addTaskFrequencyRow / 时分输入 addTaskHourMinFields / 星期 addTaskWeekdayRow / 延时 addTaskDelayField / 模型与思考 addTaskModelRow·addTaskThinkRow / 底部按钮 addTaskEditorButtons），频率在 `addFrequencyRow`、星期在 `addWeekdayRow`、两个开关在 `addTaskSwitches`、模型在 `addTaskModelPickerRow`、校验与新建/更新落库在 `saveScheduledTask`，思考深度复用 `addThinkPickerRow`），已记住登录账号弹窗在 `ui/SavedLoginsDialog`（show 101 → 18 行：外壳 buildRoot / 标题 addTitle / 副标题 addSubtitle / 空态 addEmptyState / 列表 addLoginList（滚动容器 + 逐条 addLoginRow） / 关闭按钮 addCloseButton），网页标签操作弹窗在 `ui/WebLinkDialogs`（`showActions` 90 → 11 行：底板 buildRoot / 标题 addTitle / 地址 addUrl / 改名 addRenameButton / 删除 addDeleteButton / 关闭 addCloseButton / 窗口 showDialog；改名弹窗 `showRename` 79 → 15 行：底板+标题 buildRenameRoot / 名称框 addNameInput / 地址框 addUrlInput / 按钮行 addRenameButtons（返回 `RenameButtons` 持有 cancel·save）/ 保存逻辑 saveRename（空网址只提示不落库）），回复里的图片生成轮播在 `ui/ImageGenSectionView`（`add` 130 → 14 行：外壳 `buildBox` / 标题行 `buildHead`（返回 `GenHead` 持有 row·title）/ 轮播容器 `buildCarousel`（返回 `Carousel` 持有 view·pages·pageW）/ 页码点 `buildPageIndicator` / 翻页接线 `wireCarousel` / 标题与折叠 `wireTitle`；设备上用探针消息放两张图，卡片区（y 614..1542）21 个节点一致、整屏 0 像素差），电脑任务卡片在 `ui/DshTaskCard`（add 124 → 18 行：外壳 buildWrapper / 卡片底色 buildCard / 头部状态 addHead / 标题 addTitle / 正文 resolveBody+addPreview / 会话行 addSessionLine / 按钮行 addActions），设置页的手机感知折叠段在 `ui/PhoneAwarenessSection`（attach 209 → 76 行：说明文案 `addDescription`、五个开关 `createSwitches`、开关监听接线 `wireSwitchListeners`、11 个权限按钮三列铺 `addPermissionRows`、插到「保存设置」前 `insertBeforeSaveButton`），主助手的工作方式与商业框架两大段提示词在 `core/AssistantPromptBlocks`，服务商→模型两步选择在 `ui/ProviderPicker`（清单装配在 `core/ProviderPickerPlans`），主对话「＋」两页面板在 `ui/InputPlusSheet`（build 122 → 35 行：外壳 buildCard / 第一页 10 格 buildFirstPage / 连电脑 addConnectButton / 网页限高列表 addWebLinksScroll / 登录账号行 addLoginRow / 页码 addPageMark），确认框与列表选择弹窗在 `ui/StyledDialogs`，气泡里的图片/文档附件块在 `ui/MessageMediaViews`，回复正文与长回复折叠在 `ui/MessageBodyView`，「💬 回复」小标题在 `ui/ReplyHeaderView`（主对话与助手面板共用），气泡底部信息行/操作行在 `ui/MessageFooterView`，气泡里的播放按钮/进度条/模型短名在 `ui/MessagePlayControls`，气泡上方的思考/工具/记忆折叠区在 `ui/MessageSectionsView`，渲染前的记忆 id 收集与历史回填吸收在 `core/MessageRenderPlan`，系统提示词整屏编辑弹窗在 `ui/SystemPromptEditorDialog`（show 105 → 23 行：外壳 buildRoot / 标题与字数计数 addHeader / 说明 addHint / 多行输入与实时字数 addInput / 底部按钮行 buildFooterRow + addCancelButton·addSaveButton / 全屏窗口 applyFullscreen），用户气泡的编辑并重发弹窗在 `ui/EditResendDialog`（`show` 78 → 20 行：底板 createBox / 标题 addTitle / 附件提醒 addWarn / 多行输入 addInput / 按钮行 addButtons（返回 `Buttons` 持有 cancel·send）/ 弹窗 createDialog；设备上点最后一条用户气泡后 5 个节点一致，空内容点「重新发送」与基线一样保持打开，可编辑正文剥离在 `core/EditableMessageText`），助手回复落库标记拼装在 `core/AssistantReplyStored`，带图消息正文拼装在 `core/VisionUserPrompt`（缺省提问、落库正文的 `@@IMG`/「附图片」标记、视觉描述提示词、记忆条目前缀也在这里），tap_script 录制提示文案在 `tools/TapRecordingNotes`，上下文用量弹窗在 `ui/TokenUsageDialog`（逐项取数顺序与单项兜底在 `core/TokenUsageProbe`，带 JVM 单测） | 高 | 消息分区 `addMessageSections` 72 → 35 行（cleanMessageToolLog / addMessageAttachments / addThinkingAndToolSections / addMessageMemorySections；设备上 r102 与 r103 的主对话 32 个节点一致、差异只在状态栏电量区）；**第 182–211 轮**一轮一个长方法：MessageBodyView.add、AssistantPanel 的 asstHub/timerCell/buildMsgView/bindScrollWatcher、全屏图集、流式播报、文档提问、画像蒸馏、杂项工具分发、DSH 模型/角色/清单三弹窗、实时过程气泡、设置页按域绑定、识别器/TTS 适配器、文档导入四段、销毁五区块（21 轮，全部带永久结构单测；总用例 1051 → 1279） | 高 |
| `GroupChatManager.java` | 4,366 | 群聊调度、提示词、导出仍混在一起，**几乎无注释**；收敛判断/运行时状态/纯规则/展示辅助已拆到 `Convergence`、`RoomRun`、`RoomLiveBuf`、`GroupChatRules`、`GmText`，通用控件在 `GmUiKit`，服务商页在 `GmProviderPanel`（管理页 `showProviderManager` 86 → 12 行：页面骨架 `buildProviderManagerPage` / 空态 `addProviderManagerEmpty` / 服务商卡片 `addProviderManagerCards`；0 条登记改写；设备上设置 →「🏢 服务商 ›」空态 7 节点、有卡 14 节点逐字逐坐标一致，整屏 0 像素差）（管理弹窗 renderProviderDialog 119 → 17 行：外壳 buildProviderDialogRoot / 标题与 ＋添加 addProviderBar / 说明 addProviderHint / 滚动列表 addProviderList / 空态 addProviderEmptyState / 单卡 addProviderCard / 关闭行 addProviderCloseRow / 尺寸 applyProviderDialogWindow；编辑页 330 → 101 → 49 行（外壳 buildEditorBox / 模型列表解析 parseModels / 模型区标签 addModelLabel / 列表 addModelList / 底部行 buildFooterRow + addCancelButton·addSaveButton）：单个模型行在 `buildModelRow`，全选/删除勾选条在 `buildBatchRow`，添加行在 `buildAddModelRow`，一键获取在 `buildFetchButton`，一键全测在 `buildTestAllButton`，校验与落库在 `saveProvider`），基础信息/问答档案/引用在 `GmQaPanel`（`showBasicInfoManager` 88 → 23 行：底板 `buildBasicInfoManagerBox` / 标题头 `addBasicInfoManagerHead` / 副标题 `addBasicInfoManagerSub` / 滚动列表 `buildBasicInfoManagerList` / 空态 `addBasicInfoEmptyState` / 按钮行 `addBasicInfoManagerButtons` / 窗口 `applyBasicInfoManagerWindow`；设备上 r124 旧包与 r125 新包 6 节点全文逐字逐坐标一致、整屏像素差 328 px 只在状态栏时钟；第 170 轮再拆编辑弹窗 `showBasicInfoEditor` 81 → 6 行（底板 `buildBasicInfoBox` / 标题 `buildBasicInfoHeader` / 输入框 `buildBasicInfoInput` / 保存 `saveBasicInfo` / 窗口尺寸 `sizeBasicInfoDialog`；设备上 r170 旧包与新包 7 屏节点全文逐字逐坐标一致）：`showCitationsDialog` 219 → 23 行（`showQaArchiveDialog` 143 → 20 行（`showBatchPanel` 387 → 51 行（`buildMessageCard` 314 → 36 行（`showInquiryDraft` 374 → 42 行：底板 `buildInquiryDraftRoot` / 问题框 `buildInquiryQuestionBox` / 选项片 `addInquiryOptionChips` / 回答框 `addInquiryAnswerField` / 草稿监听 `wireInquiryAnswerWatcher` / 反问历史 `addInquiryClarifyHistory` / 反问面板 `addInquiryClarifyAsk` / 关闭回调 `wireInquiryDismiss` / 「稍后再说」`addInquiryLaterButton` / 「保存并继续」`addInquirySaveButton` / 窗口尺寸 `applyInquiryDraftWindow` / 滚动还原 `restoreInquiryScroll`；设备上 r122 旧包与 r123 新包 10 节点全文逐字逐坐标一致、整屏像素差 273 px 只在状态栏时钟）：外壳 `buildMessageCardShell` / 头部 `buildMessageCardHead`（持 head+meta 的 `MessageHead`）/ 三段正文 `addMessageSections` / 注入基础信息 `addInjectedBasicInfo` / 引用跳转片 `addReferenceChips` / 展开收起 `wireMessageExpand` / 页脚 `addMessageFooter`（`resolveMessageModelName` + `addMessageFooterTags` + `addMessageFooterModelRow`）；设备上 r121 旧包与 r122 新包 45 节点全文逐字逐坐标一致、整屏像素差 270 px 只在状态栏时钟）：骨架 `buildBatchBox` / 标题 `addBatchHeader` / 工具条 `addBatchTools` / 列表 `addBatchList` / 状态行 `createBatchStatus` / 成员遍历 `addBatchMemberCards` / 成员卡 `addBatchMemberCard` / 服务商弹窗 `wireBatchProviderButton` / 模型弹窗 `wireBatchModelButton` / 勾选工具接线 `wireBatchSelectTools` / 状态挂载 `attachBatchStatus` / 保存按钮 `addBatchSaveButton` / 参与行 `addBatchActiveRow` / 统一模型 `addBatchModelButton`·`wireBatchModel` / 思考档位 `addBatchThinkButton`·`wireBatchThink` / 关闭行 `addBatchCloseRow` / 窗口尺寸 `applyBatchWindow` / 接线 `wireBatchClose`·`wireBatchActive`·`wireBatchSave`；设备上 r120 旧包与 r121 新包 23 节点全文逐字逐坐标一致、整屏像素差 273 px 只在状态栏时钟）：底板 `buildQaArchiveBox` / 标题与统计 `addQaArchiveHeader` / 滚动列表 `addQaArchiveList` / 分组遍历 `addQaArchiveGroups` / 分组头 `addQaArchiveGroupHead` / 问答卡 `addQaArchivePair` / 空态 `addQaArchiveEmptyState` / 关闭按钮 `addQaArchiveClose` / 窗口尺寸 `applyQaArchiveWindow`；设备上 r119 旧包与 r120 新包 6 节点全文逐字逐坐标一致、整屏像素差 601 px 只在状态栏时钟）：底板 `buildCitationBox` / 标题与统计 `addCitationHeader` / 滚动列表 `addCitationList` / 分组遍历 `addCitationPairs` / 需求块 `addCitationDemand` / 问答对卡 `addCitationPair` / 空态 `addCitationEmptyState` / 提示 `addCitationNote` / 关闭按钮 `addCitationClose` / 未读判定 `citationHadUnread` / 未读处理 `applyCitationUnread` / 窗口尺寸 `applyCitationWindow`；设备上 r118 旧包与 r119 新包 7 节点全文逐字逐坐标一致、整屏像素差 273 px 只在状态栏时钟），模板选择在 `GmTemplatePanel`（`showTemplatePicker` 220 → 11 行：外壳 `buildTemplatePickerShell` / 内置模板 `addBuiltinTemplateCards` / 角色摘要 `templateRolesText` / 自定义模板 `addCustomTemplateCards` / 占位说明 `addTemplateHowto` / 底部按钮 `buildTemplatePickerFooter` / 窗口 `applyTemplateDialogWindow`），用量统计在 `GmUsagePanel`（`showUsagePanel` 303 → 52 行：顶部栏 `buildUsageBar`（持 bar/refresh/liveSw 的 `UsageBar`）/ 渲染 `renderUsagePanel` / 汇总卡 `addUsageSummary` / 模型卡 `addUsageModelCards` / 角色明细折叠 `addUsageRoleDetails` / 角色卡遍历 `fillUsageRoleCards` / 角色卡 `addUsageRoleCard`（93 → 10 行：外壳 `buildRoleCard` / 名字行 `addRoleCardHead`（返回 model 短名）/ token 计算 `computeRoleTokens`（返回 `RoleTokens` 7 字段）/ 上下文行 `addRoleContextLine` / 分摊明细 `addRoleSubLine` / 进度条 `addRoleBar` / 用量行与模型行 `addRoleFoot`；helper 顶部补 `long x = tok.x;` 别名，原语句一行不改；设备上展开「👥 各角色明细」后 32 节点全文一致、角色卡区 y 842..1800 **0 像素差**，整屏 366 px 只在状态栏时钟），角色库多选在 `GmRolePickerPanel`（`showRoleLibraryPicker` 235 → 25 行：已在群名单 `rolePickerInRoom` / 三类候选 `buildRoleCandidates` / 底板 `buildRolePickerBox` / 搜索框 `addRoleSearchField` / 工具条 `buildRolePickerTools` / 列表 `buildRolePickerList` / 渲染闭包 `buildRoleRender` / 搜索接线 `wireRoleSearch` / 工具条接线 `wireRoleTools` / 底部按钮 `buildRolePickerFooter` / 弹窗 `createRoleDialog` / 入群接线 `wireRolePickerActions`），成员页/角色编辑在 `GmMemberPanel`（成员页 `showMemberManager` 187 → 27 行：骨架 `buildMemberRoot` / 标题行 `addMemberTitleRow` / 工具条 `addMemberBarRow` / 列表 `buildMemberList` / 单卡 `addMemberCard`（壳 `buildMemberCardShell`、名字 `addMemberName`、元信息 `addMemberMeta`、用量 `addMemberUsage`、操作 `addMemberActions`）/ 空态 `addMemberEmptyState`；角色编辑 `showMemberEditor` 158 → 10 行：两个私有静态持有类（`MemberEditorShell` 持 box/sv/form、`MemberEditorFields` 持 8 个输入框 + 联网开关 + 思考档位）/ 外壳 `buildMemberEditorShell` / 字段 `addMemberEditorFields` / 服务商与模型行 `addMemberPickRow` / 思考档位行 `addMemberThinkRow` / 联网开关 `addMemberSearchSwitch` / 底部按钮 `buildMemberEditorFooter` / 接线 `wireMemberEditor` + 保存 `wireMemberEditorSave`），批量勾选在 `GmBatchPanel`（`pickProviderThenModelForChecked` 123 → 21 行：底板与标题 `buildProviderPickBox` / 服务商卡片列表 `buildProviderPickCards` / 底部按钮 `buildProviderPickFooter`（返回 `ProviderFooter{ok,cancel}`）/ 两个按钮接线 `wireProviderPickDialog`；0 条登记改写；设备上插 3 条探针服务商，多选框 17 节点一致、弹窗区 0 像素差、整屏 556/600 px 只在状态栏时钟），方案列表/详情/保存分享在 `GmPlanPanel`（列表 `showPlanList` 132 → 18 行：根布局 `buildPlanListRoot` / 顶行 `addPlanBarRow` / 说明 `addPlanHint` / 空态 `addPlanEmptyState` / 列表 `buildPlanDocList` / 逐文档建卡 `addPlanCards` + `addPlanCard`（壳 `buildPlanCardShell`、模型名 `planModelName`、类型标签 `addPlanTypeTag`、标题 `addPlanTitle`、副标题 `addPlanSub`、摘要 `addPlanPreview`、操作 `addPlanActions`）），管理员模型设置弹窗在 `GmAdminModelPanel`（`showAdminModelPicker` 200 → 41 行：`AdminModelViews`/`AdminThinkViews` 两个持有类 / 底板 `buildAdminModelCard` / 滚动区 `buildAdminScroll` / 表单 `buildAdminBox` / 标题 `addAdminModelHeader` / 模型区 `addAdminModelRows` / 思考区 `addAdminThinkRows` / 四段接线 `wireAdminThink`·`wireAdminThinkFollow`·`wireAdminPickProvider`·`wireAdminModelFollow` / 按钮行 `buildAdminModelFooter` / 保存接线 `wireAdminModelDialog`），反馈收件箱在 `GmFeedbackPanel`（`showFeedbackInbox` 133 → 23 行：`FeedbackHead` 持 items/unread / 根 `buildFeedbackRoot` / 顶栏 `addFeedbackBar` / 占位说明 `addFeedbackHint` / 列表 `buildFeedbackList` / 空态 `addFeedbackEmptyState` / 逐条 `addFeedbackCards` + `addFeedbackCard`（壳 `buildFeedbackCardShell`、头部 `addFeedbackHead`、标题 `addFeedbackTitle`、详情 `addFeedbackDetail`、复制 `addFeedbackActions`）），房间参数页在 `GmRoomSettingsPanel`，提炼实时窗口在 `GmRefineLivePanel`（`show` 102 → 15 行：外框 `buildRootBox` / 标题 `addTitle` / 说明 `addTip` / 正文区 `buildScrollBody`（返回 `ScrollBody` 持 sv·body）/ 触摸与滚动 `bindScrollGestures` / 跳转按钮 `buildJumpHolder` / 关闭行 `addCloseRow` / 弹窗与窗口尺寸 `buildDialog` / 字段绑定与关闭回调 `bindDialogState`；**0 条登记改写**，每个 helper 的方法体都是原段落逐字节搬移；设备上把服务商指向本机黑洞 TCP 让导出请求悬挂住，从终稿卡片「查看 → 查看实时提炼过程」打开实时窗口，弹窗区 1015×1920 **逐像素 0 差异**、整屏 640 px 只在状态栏时钟），提问草稿窗在 `GmInquiryPanel`，消息气泡与失败/问答/识图重试卡片在 `GmMessageCard`（`addToolSection` 89 → 21 行：工具计数与标题 `buildToolTitle`（返回 `ToolTitle{text,fallbackCount}`）/ 卡片外壳 `buildToolCard`（返回 `ToolCard{wrap,box,head,titleView}`）/ 日志行 `buildToolLines` / 折叠接线 `wireToolToggle`；0 条登记改写，`wrap`/`box` 用别名接住；设备上插一条带 `@@TOOLS` 的探针消息，折叠态 47 节点、展开态 53 节点逐字逐坐标一致，工具卡区 y 1600..2060 0 像素差、整屏 321/339 px 只在状态栏时钟），群聊列表页在 `GmRoomListPanel`，管理员对话页与提案应用在 `GmAdminPagePanel`（`showAdminPage` 123 → 42 行：`AdminScrollState`/`AdminChatArea` 两个持有类 / 旧滚动快照 `captureAdminScrollState` / 强制跟随 `resolveAdminForceFollow` / 继续贴底 `resolveAdminKeepFollowing` / 根布局 `buildAdminPageRoot` / 顶栏 `addAdminPageBar` / 待确认盒 `addAdminPendingBox` / 聊天区 `buildAdminChatArea` / 滚动监听 `wireAdminChatScroll` / 内容 `addAdminChatContent` / 滚动定位 `applyAdminChatScrollPosition`；提案派发 `applyAdminProposal` 166 → 17 行（添加角色 `applyAddMemberProposal` / 移除角色 `applyRemoveMemberProposal` / 发言顺序 `applyOrderProposal` / 专家配置 `applyUpdateProposal`；设备上 r125 旧包与 r126 新包 25 节点全文逐字逐坐标一致、整屏像素差只在状态栏时钟，四个「✔ 允许」的失败文案逐字相同；加成员分支第 171 轮再拆 `applyAddMemberProposal` 78 → 21 行（`addProposalMember` 返回 0 空名/落库失败、1 重名、2 已添加 / `collectExistingMemberNames` / `resolveProposalPrompt` 先读 assets 再回落身份描述 / `resolveProposalProviderCreds` 返回 `ProposalCreds{baseUrl,apiKey}` / `applyMemberThinkLevel` / `applyMemberSortOrder`；设备上 seed 一条 add_member 提案、真机点「✔ 允许」，新成员行 11 个字段逐字相同、三屏 31/33/25 节点一致）；待确认盒 `buildPendingBox` 88 → 29 行（外壳与标题/全部确认 `buildPendingShell` 返回 `PendingShell{box,scroll,list}` / 单条按钮行 `buildProposalActions`；设备上插 4 条 pending 提案，29 节点一致、待确认区 y 380..1600 0 像素差）），房间页骨架与消息流重绘在 `GmRoomPagePanel`（`openRoom` 240 → 46 行：`RoomChatArea` 持 scroll/list / 根 `buildRoomRoot` / 开始与导出 `buildStartAndExportButtons` / 聊天滚动区 `buildChatScroll` / 下滑箭头 `buildJumpArrow` / 输入容器 `buildInputWrap` / 输入框 `buildRoomInput` / 工具行 `addRoomTools` / 全屏编辑监听 `addInputWatcher` / 发送行 `buildRoomInputRow` / 草稿与发送 `wireRoomDraftAndSend`；「加载更早」按钮与导出/方案卡片各收成一个方法；第 140 轮再拆导出/提炼卡：`appendExportCard` 104 → 12 行（外壳 `buildExportCardShell` 返回持有类 `ExportCard`（card + textCol）/ 按状态填标题副标题 `fillExportCardText` / 按钮三套动作 `wireExportButton`，4 处 `finCard.` 登记改写为 `card.card.`，文件 612 → 641 行）），上下文拼装在 `GmContextBuilder`（数据源收窄成 `Source` 接口，可假数据单测；上下文拼装 `buildRoomContext` 159 → 37 行（全局提示 `appendGlobalPrompt` / 讨论目标 `appendGoalAnchor` / 用户需求 `appendUserFacts` / 基础信息 `appendInjectedBasicInfo` / 信息库 `appendQaArchiveNote` / 资料池 `appendPoolNote` / 提问板与发言板 `appendSpeakingBoard` / 进度 `appendRoundProgress` / 自己的记忆与工具 `appendSelfMemoryAndTools`；新增 `GmContextBuilderSnapshotTest`，四种典型房间的上下文全文 SHA-256 在拆分前后一字不差）），其中的顺序板/进度/历史窗口文本在 `GmContextText`，导出流水线在 `GmExportFlow`（导出确认框 `confirmExport` 97 → 10 行：底板与说明 `buildExportConfirmBox` / 附原文复选框 `addKeepRawCheckBox` / 思考档位行 `addThinkLevelRow` / 底部按钮 `addExportConfirmButtons`（返回 `ExportButtons{cancel,ok}`）/ 两个按钮接线 `wireExportConfirm`；0 条登记改写；设备上选模型后打开确认框，13 节点一致、弹窗区 0 像素差、整屏 393 px 只在状态栏时钟；**后台提炼流水线 `runExport` 124 → 20 行**（占位提示 `showExportBusyToast` / 导出前状态 `beginExportRun` / 后台执行与兜底 `exportInBackground` / 提炼正文 `runExportInBackground` / 找技术文档师发言 `findDocRoleSpeech` / 拼讨论正文 `buildDiscussionLog` / 流式回调 `buildExportStreamListener` / 落库存盘回帖 `saveExportResult`；4 条登记改写；设备上把服务商指向不可解析的 https 地址，真跑到「提炼失败」，前后两个包落库状态与错误文本逐字一致），建群/存模板/复制在 `GmRoomCreatePanel`，提案构造在 `GmProposalBuilder`（角色库查表 `lookupRoleInLibraries` 也在这里，`GroupChatManager` 只留一行委托），服务商显示名（baseUrl → 名字）在 `GmProviderNames`，管理员工具分发在 `GmAdminToolHandler`（`handleAdminTool` 612 → 63 行：20 个分支各收成一个私有方法 `handleWebTool`/`handleListExperts`/`handleReadDiscussion`/`handleReadPlans`/`handleReadUsage`/`handleReadFeedback`/`handleProposeRemoveMember`/`handleProposeOrder`/`handleProposeMemberConfig`/`handleReadRoleLibrary`/`handleProposeAddMember`/`handleReadQuestions`/`handleReadProgress`/`handleReadExpertDetail`/`handleReadAnomalies`/`handleReadBasicInfo`/`handleApplyBasicInfo`/`handleUserArchive`/`handleRetryFailedRole`/`handleRequestReenroll`；数据源收窄成 `Db` 接口、由 `GmAdminDb` 适配 `AppDatabase`，可在 JVM 单测里跑遍全部分支；新增 `GmAdminToolHandlerTest`，21 个工具名 × 43 个场景的「返回文本 + 数据库写操作 + 宿主回调」快照哈希拆分前后一字不差），失败重试判定在 `GmRetryPolicy`，每轮发言排程在 `GmRoundPlan`，阶段提示在 `GmPhaseNotice`，断点锚点在 `GmResumeAnchor`，少数派续议的激活/收尾判定在 `GmMinorityPhase`，轮末收尾判定在 `GmRoundEnd`，需求档案/资料池的工具文本在 `GmToolText`，成员自己的工具记录拼装在 `GmToolLog`，反问澄清提示在 `GmClarifyPrompt`，管理员假完成判定在 `GmPhantomClaim`，成员工具分发在 `GmGroupToolHandler`（`handle` 164 → 29 行：7 个分支各收成一个私有方法 `handleReadQuestions`/`handleConfirmConvergence`/`handleSearchUserArchive`/`handleFetchUserArchive`/`handleRememberResearch`/`handleSearchMaterialPool`/`handleFetchMaterialPool`；数据源收窄成 `Db` 接口、由 `GmGroupDb` 适配 `AppDatabase`，可在 JVM 单测里跑遍全部分支；新增 `GmGroupToolHandlerTest`，7 个工具名 × 29 个场景的「返回文本 + 数据库写操作 + 宿主回调」快照哈希拆分前后一字不差），提问登记去重在 `GmQuestionCollector`，管理员自动任务文案在 `GmAdminPrompts`，发言间隔计算在 `GmSpeakPacing`，输入框全屏编辑弹窗在 `GmFullScreenEditor`（`show` 103 → 28 行：底板 buildRoot / 大编辑框 addBigEditor（返回 EditText）/ 底部行 addFooterRow（返回私有 `EditorFooter` 持 ok·cancel）/ 窗口 applyWindowSize），消息里的 `@@IMG:` 图片识别替换与「待识别消息」定位在 `GmImageVision`；讨论主循环 `runDiscussionLoop` 只剩「起点 → 逐轮 → 收尾」（106 → 60 行），起点（读房间配置/算硬停线/推断断点并插续跑提示/恢复少数派）在 `prepareDiscussion`（结果用 `DiscussionStart` 承载），「上一轮提问未答完就挂起」在 `pauseForPendingInquiry`，「上下文到硬停线就插提示并结束」在 `stopForContextLimit`；循环里「一轮内按顺序跑完所有成员」收在 `runRoundMembers`（结果用 `RoundTally` 返回，续跑跳过也在这里），「配额/全群上限/暂停/节奏」门槛收在 `speakMemberTurn`（结果用 `SpeakGate` 返回），「单成员发言 + 重试/退化/管理员接管」收在 `speakMemberWithRetries`（结果用 `SpeakOutcome` 返回，单次请求的拼上下文/发请求/记耗时收在 `speakMemberAttempt`，结果用 `SpeakAttempt` 返回，请求失败的记账/通知/找管理员收在 `handleSpeakFailure`，返回 `FailureVerdict`，入口这一层收在 `handleSpeakError`，返回 `SpeakErrorStep`（重试 / 等待后重试 / 跳过）；生成退化重复与工具失败的重跑判定分别在 `retryAfterRepeatAbort` / `retryAfterToolFail`），发言结果的提问/反馈/拉人/落库/确认/断点收在 `applySpeakResult`（82 → 19 行，结果用 `MemberTurn` 返回；提问登记在 `collectMemberQuestions`，结果用 `QuestionStep` 返回，反馈落库与通知在 `deliverMemberFeedback`，少数派拉人回席在 `pullBackExperts`，发言/沉默落库与用量记账在 `persistMemberSpeech`），轮末的续跑跳过/询问汇总/收敛收尾收在 `finishRound`（结果用 `RoundOutcome` 返回，95 → 42 行；「有问题待确认就汇总询问稿并挂起」在 `pauseForRoundInquiry`，「全员确认/默认同意/全员沉默」三种结束文案在 `announceRoundEnd`），少数派续议的激活与收尾收在 `advanceMinorityPhase`（该不该激活/收尾的判定在 `GmMinorityPhase`），管理员回合的执行体收在 `runAdminTurn`（历史装配在 `GmAdminHistory`，纯函数带单测；流式回调在 `adminTurnListener`，成功/失败的落库与前台状态收尾在 `saveAdminTurnResult`/`saveAdminTurnFailure`），发言流式回调收在 `memberSpeakListener`，管理员接管等待收在 `awaitAdminRetryDecision`，讨论收尾（清断点/收前台服务/通知/刷新）收在 `teardownDiscussion`；搜索结果的 RSS 解析在 `ai/RssFeed`，工具调用行格式在 `ai/ToolLogLine`，群聊一轮输出的「思考/发言」切分在 `ai/RoundSpeechText`；**第 202–207 轮**：roomPage/adminPage 各拆出宿主适配器（60+/38 条回调），beginLiveAdminCard 拆摘旧+骨架，startDiscussion 拆闸门/进场/线程/崩溃，createRoomFromTemplate 拆特殊模板+普通建群+阶段解析+两族角色，showActionSheet 拆底板/选项/取消/尺寸（6 轮，均带结构单测） | 最高 |
| `groupchat/GmMessageCard.java` | 889 | 单条群消息气泡与失败 / 识图重试卡片；失败卡片 `appendFailureCard` 88 → 21 行（7 个具名成员：`scanFailureReason` / `cleanFailureReason` / `buildFailureCard` / `addFailureTitle` / `addFailureBody` / `addFailureHint` / `addFailureRetry`）；**1 条登记改写**；卡片里「标题 → 正文 → 提示 → 重试」的先后由永久单测 `GmMessageCardFailureCardStructureTest` 与检查器 G08b 同时钉住；设备上两个包渲染出的 7 个节点逐字一致、卡片区 0 像素差 | 中 |
| `AppDatabase.java` | 2,468 | GM 文档/服务商/模板表仍在门面类；建表与升级 DDL 已拆到 `data/DbSchema`（`onUpgrade` 按版本区间分成 5 个方法，共 62 个版本块，顺序与原实现一致），整库备份/恢复拆到 `data/DbBackup`，房间/成员/消息/管理/问答已拆到 `data/Gm*Store`，其余表在各自 Store | 中 |
| `AiClient.java` | 2,921 | 传输、provider、流式解析、重试耦合；主助手「只说不做」的三类纠正（谎报完成/只宣布不执行/谎报已发送）判定与文案拆到 `ai/ReplyNudge`（三类的前置条件差异在类注释里写死并单测钉住）；群聊发言的结果装配（思考/发言切分累积 `appendParsedRound`、token 与退化元信息 `fillSpeakMeta`、提问/反馈/拉人 `fillQuestions`/`fillFeedback`/`fillPulled`）收成 5 个静态方法，正常收尾与「轮次用尽」兜底共用同一套；一轮流式请求的建连/400 摘 `stream_options` 重发/SSE 解析/用量与首增量诊断收进私有 `streamTurn`（结果用 `StreamTurn` 返回，用户暂停也在里面判定）；第 136 轮再拆一层：4xx 处理（摘 `stream_options` 重发 / 工具被拒 / 其它 4xx）收进 `resolveStreamError`、单个 SSE chunk 的解析收进 `parseStreamChunk`、一轮结束的首末增量诊断收进 `logStreamDiag`，十个平行局部变量收成持有类 `StreamState`（`streamTurn` 163 → 83 行）；12 个 chunk（usage / 正文 / 续写标记 / reasoning / tool_calls 分片 / finish_reason 各种形态）的行为快照单测 `AiClientStreamChunkSnapshotTest` 用 SHA-256 锁住，设备上拆分前后两个包在流式真链路上 DB 行、气泡文字与气泡像素逐字节一致，主助手的工具轮（回灌 assistant/tool 消息、执行 tool_calls、累积 `toolLog` 与 `sLiveToolLog`）收进 `runToolRound`，「轮数用光仍无正文」的撤工具重问收进 `concludeWithoutTools`（`chatWithToolsStream` 303 → 257 行），群聊成员发言里的工具分发收进 `dispatchSpeakTool`（102 → 13 行：分发器 + 7 个私有方法 `handlePullExpert`/`handleAskUser`/`handleConfirmConvergence`/`handlePassRound`/`handleReportToUser`/`handleWebTool`/`countFetchTool`；副作用用 `SpeakToolState` 承载：提问/拉人/反馈/收敛/沉默/抓取计数；35 个场景的行为快照单测 `AiClientSpeakToolDispatchTest` 用 SHA-256 锁住），主助手这一轮流式对话的请求体装配（模型/采样/工具清单/`stream_options`）与思考档位协商收进 `buildChatStreamBody`/`applyChatReasoning`，历史+多模态消息装配收进 `buildChatMessages`，用户暂停保留已生成正文收进 `appendStoppedContent`，本轮思考累计收进 `appendStreamReasoning`，续写内容合并收进 `mergeCarriedContent`，续写/纠正回灌收进 `addContinueMessages`/`addNudgeMessages`，最终答复的思考取舍与正文清洗收进 `resolveFullReasoning`/`sanitizeFullContent`，正常结果与「轮数用尽」兜底装配收进 `buildChatStreamResult`/`buildChatStreamFallback`（`chatWithToolsStream` 256 → 180 行，12 个私有方法；5 组场景的行为快照单测 `AiClientChatStreamSnapshotTest` 用 SHA-256 锁住），群聊一轮请求的建连/`stream_options` 与 `tools` 两种降级重发/SSE 解析/用量与 `RepeatGuard` 退化检测收进 `gmStreamTurn`（结果用 `GmTurn` 返回，`retryWithoutUsage`/`retryWithoutTools` 由调用方回退一轮），管理端工具 schema 拆到 `ai/AdminToolCatalog`，回复质量启发式拆到 `ai/ReplyGuard`，流式 tool_calls 分片合并拆到 `ai/ToolCallAssembler`，一轮结束是否续写的判定拆到 `ai/ReplyCut`，SSE 行解析拆到 `ai/SseLine`，请求体公共字段与采样参数解析拆到 `ai/ChatBody`，群聊成员的工具清单装配（`buildSpeakTools`）拆到 `ai/SpeakToolCatalog`（13 个 schema builder）、工具失败计数与反馈分类拆到 `ai/GmToolRules`，工具摘要/资料正文拆到 `ai/ToolSummary`，历史消息的正文/工具段拆分拆到 `ai/SpeechToolSplitter`，上游错误判定（冷却/限流/工具被拒）拆到 `ai/HttpErrorRules`，记忆整理结果解析拆到 `ai/MemoryOpsParser`，Bing RSS 解析拆到 `ai/RssFeed`，工具调用行格式拆到 `ai/ToolLogLine`，群聊成员/记忆整理/实施方案/群管理员的系统提示词分别拆到 `ai/GmSpeakPrompt`、`ai/MemoryConsolidatePrompt`、`ai/ImplementationDocPrompt`（第 174 轮 `build` 74 → 15 行：语言要求 `languageBlock` / 两步提炼法 `distillerBlock` / 讨论类型 `typeBlock` / 九章结构 `templateBlock` / 翻译质量 `translationBlock` / 七条硬规则 `hardRulesBlock` / 角色草案 `draftBlock`；三组入参全文 SHA-256 与拆分前逐位相同，设备上 mock 上游收到的 9420 字节请求体除 `[Current time]` 分钟外逐字节一致）、`ai/AdminSystemPrompt`，内置「屏幕操作员」子智能体的提示词拆到 `ai/ScreenAgentPrompt`（原文 93 行搬出并分成 9 段：身份 identityBlock / 六步节奏 rhythmBlock / 四个闸门 gatesBlock / 类型卡说明 typeCardsIntro / 购物卡 shoppingCard / 其它卡 otherTypeCards / 三段式交付 deliveryBlock / 记录 recordBlock / 权限禁区 permissionBlock；`text()` 只有 11 行，全文 8793 字节、SHA-256 与搬家前逐字节相同，单测 `ScreenAgentPromptTest#promptTextIsStable` 锁住）（`build` 89 → 13 行：身份 identityBlock / 四件本职工作 purposeBlock / 硬规则 hardRulesBlock / 可见工具 visibilityBlock / 计数只认工具 countingAuthorityBlock / 用量口径 usageNumbersBlock / 改顺序请求 orderRequestBlock / 加人减人 addingPeopleBlock / 四段式汇报 reportStructureBlock / 收尾 closingBlock，时间行由调用方插在最后一段之前；6 组入参的全文 SHA-256 与拆分前逐一相同，单测 `promptTextIsStable` 锁住），主助手这一轮非流式对话（工具轮 + 纠正重问）整体搬进 `chatWithTools`：请求体装配 `buildChatBody`、发请求与错误语义 `postChatForMessage`、工具轮回灌 `runToolRoundSync`（结果用 `SyncToolRound` 承载 toolLog/lastReasoning）、纠正重问 `nudgeAnnouncement`、正常结果与「轮数用尽」兜底装配 `buildChatResult`/`buildChatFallback` 6 个私有方法（`chatWithTools` 163 → 55 行）；`buildChatStreamMessages`/`applyStreamReasoning` 因两条路径共用改名 `buildChatMessages`/`applyChatReasoning`；5 组场景的行为快照单测 `AiClientChatToolsSnapshotTest` 用 SHA-256 锁住，设备上拆分前后两个包在「流式 500 → 非流式降级」真链路上 DB 行与气泡逐字一致、群管理员页 19 节点全文一致、整屏像素差 372 px 只在状态栏时钟；第 137 轮再拆群聊成员发言的主体：`groupChatSpeak`（23 参数主重载）293 → 101 行，系统提示词装配 `buildSpeakSystemText`、消息装配 `buildSpeakMessages`、请求体装配 `buildSpeakRequestBody`、工具挂载 `applySpeakTools`、档位协商 `negotiateSpeakReasoning`、工具轮 `runSpeakToolRound`、正常收尾 `buildSpeakResult`、停止/轮数用尽兜底 `buildEmptySpeakResult` 共 8 个私有方法，跨工具轮累计的 19 个可变状态收进持有类 `SpeakAccum`；4 组场景的行为快照单测 `AiClientGroupSpeakSnapshotTest` 用 SHA-256 锁住，设备上拆分前后两个包在群聊成员发言真链路上 DB 行、mock 请求形态与 33 个 UI 节点逐字节一致（只有气泡时间与实时速率不同）；第 138 轮拆主对话非流式一轮：`chat` 104 → 26 行（记忆段 `buildChatMemoryBlock` / 系统提示词 `buildChatSystemText` / 消息装配 `buildPlainChatMessages` / 发请求与解析 `postChatHttp` 4 个私有方法，一个字都不用改写）；10 组场景的行为快照单测 `AiClientChatSnapshotTest` 用 SHA-256 锁住，设备上拆分前后两个包走「工具被拒 → 退回 chat」真链路，落库行、气泡文字与三次请求形态逐字节一致；第 175 轮拆导出提炼的入口：`buildImplementationDoc` 111 → 20 行（请求体 `buildDocRequestBody` / 建连 `prepareDocConnection` / 判状态码 `throwIfDocHttpError` / 非流式 `readDocOnce` / 流式 `readDocStream` / 流式错误 `throwIfDocStreamError` + 文案 `docStreamErrorAdvice`；4 处早退改写已逐条登记），设备上两个包发给 mock 的请求体除 `[Current time]` 分钟外逐字节相同；**第 208–210 轮**：fetchUrlText 拆规范化/连接/重定向/正文/抽取，searchViaWebsearch 拆选源/请求体/POST/结果映射，describeImage 拆请求体/POST/解包（3 轮，均带结构单测）；**第 331 轮**：图片识别集群（fileToBase64Jpeg / describeImage / buildVisionBody / postVisionRequest / parseVisionResponse）整块搬到 `ai/AiVisionClient`，AiClient 只留两条公开转调；**第 332–335 轮**：抓网页链、联网搜索、长期记忆整理与语音出入口整块搬到 `ai/AiWebFetch` / `ai/AiWebSearch` / `ai/MemoryConsolidation` / `ai/VoiceGateway`，AiClient 只留公开转调（记忆整理改为直接调新类） | 中 |
| `AssistantPanel.java` | 1,852 | 助手面板的其余子页面仍堆在一个类；界面骨架 `buildUi` 142 → 17 行，按区块拆成 `buildAsstRoot`/`addModelLine`/`addMessageArea`/`addThinkBar`/`addInputBar`/`applyAsstWindow`；发送链路 `onSend` 119 → 27 行（占位与 busy 状态 beginAssistantTurn / 历史装配 buildConversationHistory / 工具清单 buildAssistantToolsForTurn / worker 线程 startAssistantChat）；输入条 `addInputBar` 73 → 13 行（buildInputBarShell / buildAsstInput / wireAsstInput / buildAsstSendButton / attachInputBar；设备上 r99 与 r100 的助手面板 5 个节点一致、差异只在状态栏）；消息气泡的渲染骨架与思考/工具/记忆区、正文区、底部信息行分成 `buildMsgView`/`addMsgSections`/`addMsgBody`/`addMsgFooter`；气泡正文 `addMsgBody` 85 → 19 行（用户正文 addUserBody / 流式占位 addLivePlaceholder / 长回复折叠 addLongReply / 普通 AI 正文 addAiBody / 图片附件 addInlineImages，语句顺序与旧实现逐条相同：73 条展开比对 + 负对照；用探针消息覆盖四个分支，设备上 15 个节点一致，长回复与文档折叠都能展开），服务商/定时/子智能体管理已拆到 `ui/AsstProviderPanel`（服务商管理弹窗 `showManager` 72 → 21 行：buildManagerRoot / addManagerHead / addManagerList / addManagerClose / rebuildManagerList；设备上 r100 与 r101 的空态弹窗 4 个节点一致、差异只在状态栏）、`ui/TimerSheet`、`ui/SubAgentManagerPanel`，编辑并重发/编辑备注/角色提示词三个弹窗拆到 `ui/AsstDialogs`，历史对话列表拆到 `ui/AsstHistoryDialog`（`build` 130 → 22 行：标题 `addHistoryTitle` / 空态 `addEmptyHistory` / 单条卡片 `buildHistoryCard` / 预览清洗 `previewOf` / 头部+备注徽章 `addHistoryHead` / 删除+备注按钮 `addHistoryActions`；设备上 r87 与 r88 的历史对话弹窗 6 个节点逐字逐坐标一致、弹窗区像素 0 差异），「+」三页面板拆到 `ui/AsstPlusSheet`；服务商页与子智能体页共用的输入框/字段名/按钮工厂收在 `ui/AsstFormKit`；**第 193 轮**另拆 bindScrollWatcher（触摸守卫 / 「↓」按钮 / 80dp 显隐监听三条接线） | 中 |
| `assistant/SubAgentRunner.java` | 913 | 工具目录/授权边界已拆到 `tools/SubAgentToolCatalog`；运行时调度已整体搬进 `assistant/`，公开 `buildTools/jobs/maxIters` 供面板调用；第 176 轮拆「跑一次」入口 `run` 105 → 46 行（`startRunLog` / `firstPass` / `retryWithoutTools` / `digestEmptyFailure` / `noContentFailure` / `recordOutcome` / `successPayload` / `failurePayload`），设备上主助手派活 → 子智能体 → 回报全链路五类请求体归一后逐字节相同；第 180 轮拆派活入口 `dispatch`(6 参) 85 → 16 行（`claimJob` 占位 / `runDispatchedJob` 后台线程体 / `awaitStart` 延迟等待 / `recordJobOutcome` 记结果 / `dispatchReceipt` 回执 JSON，外加持有类 `DispatchClaim` 取 job 或 error），设备上 mock 链路 17 个请求体归一后两包全等、41 个 UI 节点一致 | 中 |
| `ui/AmapMapPanel.java` | 1,884 | 内置地图：公交方案回调 `handleBusResult` 102 → 38 行（`reportBusFailure` / `appendBusHeader` / `appendBusStep` / `appendBusLine` / `drawBusRoute` / `buildBusPayload`）；设备上以 `map_route` 触发 code=1002 的失败分支，两包 14 个请求体与 68 个节点一致；第 178 轮拆地点搜索回调 `handlePoiResult` 87 → 24 行（`reportPoiFailure` / `appendPoiItem` / `selectPoi` / `buildPoiResponse`），设备上以 `map_search` 触发 code=1002 的失败分支，两包 14 个请求体与 68 个节点一致 | 中 |
| `assistant/TaskRunner.java` | 361 | 定时任务一轮的执行主流程 `run` 160 → 86 → 63 行：6 小时去重 `recentlyRan` / 回报会话 `reportConversation` / 工具上限兜底 `maxToolIterations` / 息屏解锁说明 `screenNoteFor` / 主助手获取 `acquireAssistantHost` / 模型·接口·key·档位四条兜底 `pickModel` `pickBaseUrl` `pickApiKey` `pickThinkLevel` / 系统提示词 `buildTaskSystemText` / 一轮请求 `askAssistant` / 空产出收尾 `handleEmptyReply` / 结果回写 `recordTaskReply` / 成功排下一次 `finishTaskRun` / 失败收尾 `handleRunFailure`；设备上用 `am broadcast` 真触发定时任务（无外网 → 失败分支），前后两个包的 4 行 VC_TASK 日志与任务行状态逐字一致 | 中 |
| `AutoReplyService.java` | 944 | 微信自动回复的调度与工具执行都还在一个 Service 里；`toolAccessibility` 93 → 18 行（10 个具名成员：`accessibilityTap` / `accessibilitySwipe` / `accessibilityClickText` / `accessibilityBack` / `accessibilityHome` / `accessibilityReadScreen` / `accessibilityType` / `accessibilitySetText` / `accessibilityCopyClipboard` / `accessibilityPaste`）；2 条登记改写；**模型看到的 action 枚举与代码实际分派的 action 必须一一对应**，由永久单测 `AutoReplyServiceToolAccessibilityStructureTest` 钉住；设备上两个包的自动回复服务日志逐字相同 | 中 |
| `SystemIslandService.java` | 672 | 系统灵动岛（状态栏胶囊）：挂载、窗口几何、LayoutParams、挖孔开缝都在一个类里；`attach` 95 → 18 行（`isAlreadyOnScreen` / `mountIsland` / `resolveWindowContext` / `wireDetachCallback` / `measureCapsule` / `capsuleWindowY` / `buildIslandParams` / `applyCameraGap`）；2 条登记改写；结构由永久单测 `SystemIslandServiceAttachStructureTest` 钉住，设备上两个包的 `VC_ISLAND` 日志逐字相同、挖孔与灵动岛条带 0 像素差 | 低 |
| `tools/AccessibilityToolHandler.java` | 202 | 主助手 `accessibility` 工具的执行体（点按/滑动/点文字/返回/桌面/通知/最近任务/解锁/读屏/剪贴板/打字）；`handle` 92 → 25 行（方法体 90 → 23 行，12 个具名成员：`tap` / `swipe` / `clickText` / `back` / `home` / `notifications` / `recents` / `wake` / `readScreen` / `readClipboard` / `copyClipboard` / `paste`；`type` / `setText` 原本就是独立方法，没动）；**0 条登记改写**；**模型看到的 action 枚举（`tools/ToolRegistry`）必须与代码实际分派的 14 个 action 一一对应**，由永久单测 `AccessibilityToolHandlerStructureTest` 钉住；设备上用临时探针把 14 个 action 真跑了一遍（17 次调用），拆分前后两个包的输出逐字相同 | 低 |
| 全局 | — | 单测覆盖 RepeatGuard、工具授权边界、工具执行器的纯规则（任务/系统/浏览器/地图/手机/群聊读取/DSH/点击脚本）、系统提示词拼装、主助手提示词块、思考档位/token 估算、数字短写法、群聊收敛判断/纯规则/展示辅助/提案构造/重试判定/发言排程/阶段提示/断点锚点/上下文文本/上下文拼装/轮末收尾/工具文本/工具记录/反问提示/假完成判定/提问登记/管理员任务文案/发言间隔/群聊成员提示词/记忆整理提示词/实施方案提示词/管理员提示词/消息标记解析/RSS 解析/工具行格式/群聊工具规则/设置搬运/少数派阶段/群聊工具分发/群聊流式轮次/发言结果装配/只说不做纠正/上下文用量逐项取数（662 个）；CI 只做仓库卫生 + 手动全量构建、487 处硬编码中文 `setText`、17 份 `dp()` | 中 |

### 4.1 第 277–349 轮：方法体 ≥55 行的收口 + 二十四个类的职责外提

审计口径：对 `app/src/main/java` 全量扫描，先去掉字符串/字符/注释（避免 JSON、JS、SQL 里的花括号干扰），再按方法体行数（不含签名的首行与收尾 `}`）统计，≥55 行即为候选。第 277–290 轮把最后一批可安全搬移的长方法全部拆到 55 行以内，每轮都带一个永久 JVM 结构测试（钉住主方法语句序列、helper 声明顺序、关键阈值与文案、行尾一致性），并在每轮收尾跑一遍全量单测：

> 说明：公开树不含私有语音实现（`EdgeTts` / `EdgeTtsDrm`），下表涉及它们的轮次仅作历史记录；当前公开树的长方法守卫为 28 处。

| 轮次 | 方法 | 拆法 |
|---|---|---|
| r277 | `data/Compactor.compactIfNeeded` 58 → 38 行 | 拼 transcript / 算触发阈值 / 写回摘要 |
| r278 | `ui/AmapMapPanel.setupLocationLayer` 58 → 9 行 | 建定位源 / 蓝点样式 |
| r279 | `ui/GalleryView.showFullScreen` 57 → 18 行 | 图片区 / 参数抽屉 / 按钮接线 |
| r280 | `voice/EdgeTts.buildListener` 57 → 25 行 | 握手两帧 / 失败三分支 |
| r281 | `ui/TokenUsagePanel.buildHero` 56 → 25 行 | 顶行 / 底行 |
| r282 | `data/AssistTimerStore.addSelfMany` 56 → 27 行 | 清过期 / 批校验 / 建条目 |
| r283 | `tools/DiaryToolHandler.handle` 55 → 7 行 | save / list / read |
| r284 | `ai/AiClient.groupChatSpeak` 85 → 66 行 | 请求体 / 工具清单 / 用量累加 |
| r285 | `data/PhoneStore.phoneAppTotals` 57 → 12 行 | 桶查询 / 按天查询 / 结果整理 |
| r286 | `data/PhoneStore.rollupAndPrunePhone` 64 → 16 行 | 桶归档 / 分表清理（事务边界留在主方法） |
| r287 | `MainActivity.addFoldedSection`（9 参）63 → 14 行 | 底板 / 头 / 正文 / 点击接线 |
| r288 | `MainActivity.renderPlusWebLinks` 55 → 23 行 | 空状态 / 单行网页 / 页尾提示 |
| r289 | `ui/MaskedFieldMenu.attach` 58 → 3 行 | 回调构造 / 菜单补齐 / 点击处理 |
| r290 | `ai/AiClient.groupChatSpeak` 66 → 28 行 | 发言循环独立成 `runSpeakLoop`，限流参数独立成 `buildSpeakGuardParams` |
| r291 | `groupchat/GmMessageCard.appendInquiryCard` 70 | 进度 / 提问人 / 卡片组装 / 按钮行 |
| r292 | `assistant/SubAgentRunner.Collect.collect` 68 | 参数摘要 / 记录 / 归档三段 |
| r293 | `groupchat/GmRoomCreatePanel.promptDuplicateRoom` 67 | 输入框 / 底板 / 按钮 / 接线 |
| r294 | `groupchat/GmRoomPagePanel.renderChat` 66 | 近底判断 / 消息行 / 导出卡 |
| r295 | `MainActivity.showTaskModelPicker` 59 | 服务商列表 / 当前下标 / 选择回调 |
| r296 | `groupchat/GroupChatManager.handleSpeakFailure` 67 | 失败记账 / 通知 |
| r297 | `groupchat/GmRoomListPanel.showRoomList` 68 | 重置 / 内容 / 新房间行 / 服务商提示 / 填充 |
| r298 | `groupchat/GmMessageCard.addGmSection` 68 | 底板 / 头 / 正文 / 滚动 / 折叠接线 |
| r299 | `groupchat/GmInquiryPanel.addInquiryOptionChips` 63 | 提示 / 预选 / 单选项 / 切换 / 重绘 |
| r300 | `groupchat/GmInquiryPanel.addInquiryClarifyAsk` 71 | 面板 / 开关 / 发送 |
| r301 | `groupchat/GmInquiryPanel.addInquirySaveButton` 62 | 收集答案 / 归档 / 转录 |
| r302 | `groupchat/GmAdminToolHandler.handleReadRoleLibrary` 66 | 单角色 / 开发角色段 / 专家段 / 人格段 / 页脚 |
| r303 | `groupchat/GmAdminToolHandler.handleProposeMemberConfig` 61 | 单行变更 / 服务商查询 |
| r304 | `groupchat/GmMessageCard.addMessageFooterTags` 57 | 联网 / 速度 / 工具三个标签 |
| r305 | `groupchat/GmBatchPanel.addBatchMemberCard` 70 | 卡框 / 标题行 / 当前模型行 / 按钮行 |
| r306 | `groupchat/GmBatchPanel.buildProviderPickCards` 57 | 单卡工厂 |
| r307 | `groupchat/GmTemplatePanel.templateRolesText` 65 | 手填串 / 内置库两个摘要 |
| r308 | `groupchat/GmTemplatePanel.addCustomTemplateCards` 60 | 小标题 / 单卡 |
| r309 | `groupchat/GmRolePickerPanel.buildRoleRender` 70 | 行渲染 / 单行 / 已在群标记 / 点击 / 空态 |
| r310 | `groupchat/GmToolLog.build` 68 | 取行 / 截断 / 超预算提示 |
| r311 | `ai/GmSpeakPrompt.appendQuestionsAndFeedback` 63 | 提问段 / 反馈段（两段字面量逐字节相接） |
| r312 | `groupchat/GmRoomPagePanel.addRoomTools` 61 | 上传拍照 / 全屏 / 确认 / 开始 / 导出 |
| r313 | `groupchat/GmQaPanel.addCitationPair` 61 | 顶部 / 问题 / 回答 |
| r314 | `groupchat/GmMemberPanel.addMemberActions` 60 | 操作行 / 参与开关 / 思考档 / 内置或删除 / 编辑 |
| r315 | `groupchat/GmPlanPanel.showPlanDetail` 58 | 盒 / 标题 / 来源 / 按钮行 |
| r316 | `groupchat/GmGroupToolHandler.handleRememberResearch` 58 | 入池 / 超预算 / 成功回执 |
| r317 | `groupchat/GmContextText.board` 58 | 位次 / 名牌 / 状态 / 说明 |
| r318 | `groupchat/GmProviderPanel.buildModelRow` 56 | 六个控件工厂 |
| r319 | `groupchat/GmUiKit.addThinkRows` 55 | 单行 / 边框 / 文字 / 对勾 / 点击 / 行距 |
| r320 | `ai/MemoryConsolidatePrompt.build` 70 | 已有块 + 七段提示词（73 个字面量 / 5126 字符逐位相同） |
| r321 | `groupchat/GroupChatManager.createDevRoom` 59 | 群规 / 建成员 / 回执 |
| r322 | `groupchat/GroupChatManager.adminApplyBasicInfo` 55 | 解析 / 收集 / 说明 |
| r324 | `GroupChatManager` 建群集群 → `groupchat/GmRoomFactory`（15 方法 / 约 280 行） | 开发群（solo/全量）/ 平台群 / 个人自用 / 模板装配；Manager 只留三条一行委托 + `rooms()` |
| r325 | `MainActivity` 设置读取集群 → `core/SettingsLoader`（约 130 行） | 聊天/记忆/搜索/辅助四段 + `pref` + 两次旧提示词迁移；`Source` 接口与 `SettingsPrefs.Sink` 对偶 |
| r326 | `GroupChatManager` 本地 IO 三方法 → `groupchat/GmLocalFiles` | 角色 md 三目录查找 / 图片转 Base64 / 写下载（MediaStore 优先回落） |
| r327 | `GroupChatManager` 管理员参数四方法 → `groupchat/GmAdminConfigResolver` | 管理员模型覆盖顺序 / 轮数回退 / 固定上下文 / 发言限制六项夹取 |
| r328 | `GroupChatManager` 问题板三方法 → `groupchat/GmQuestionBoard` | 未答+已答两节 / 用户第一句 / 待识别图片窗口；只读库 |
| r330 | `AiClient` 模型目录集群 → `ai/AiModelCatalog`（10 成员 / 203 行） | 试打与拉列表、6 个候选地址、5 类诊断文案；AiClient 只留两条公开转调 |
| r331 | `AiClient` 图片识别集群 → `ai/AiVisionClient`（5 成员 / 140 行） | 图片采样缩放转 JPEG / 视觉请求体 / POST / 应解析；主对话多模态消息仍留 AiClient |
| r332 | `AiClient` 抓网页整条链 → `ai/AiWebFetch`（11 成员 / 224 行） | 分页窗口 / websearch 优先 / 自解析降级 / 4 跳重定向 / 4MB 正文与编码 / 可读文本抽取 |
| r333 | `AiClient` 联网搜索整块 → `ai/AiWebSearch`（24 成员 / 463 行） | 密钥池与冷却轮询 / 限速器 / 自定义→websearch→Bing 三级降级 / 结果映射与 freshness |
| r334 | `AiClient` 长期记忆整理 → `ai/MemoryConsolidation`（9 成员 / 172 行） | 全量记忆 + 对话交给模型、add/update/merge 解析、记忆 base/key/model 回落 |
| r335 | `AiClient` 语音出入口 → `ai/VoiceGateway`（2 成员 / 46 行） | 离线 SenseVoice 转写（失败不回退云端）/ Edge-TTS 合成（同名 .mp3） |
| r336 | `MainActivity` 启动迁移/修补 → `data/StartupRepairs`（9 成员 / 254 行） | 会话归属 / 记忆维度与画像归位 / 辅助档位默认值 / 向量回填 / 会话边界与伪造思考修补 |
| r337 | `MainActivity` 文档写库/补录 → `data/DocKnowledgeWriter`（7 成员 / 190 行） | 同标题先删后插 / 分块算向量 / @@DOC 历史补录 / sent_at 回填；UI 收成 Host |
| r338 | `MainActivity` 电脑端三个选择器 → `ui/DshPickers`（13 成员 / 294 行） | 模型清单 + 思考档位 + 专家角色；0.92 宽卡片、列表限高 360/320dp；Activity 依赖收成 8 方法 Host |
| r339 | `MainActivity` 电脑端控制面 → `dsh/DshControl`（24 成员 / 630 行） | 状态/控制/清单弹窗 + 任务卡 + 审批 + 广播接收器与深链；7 个弹窗字段一起搬走，Host 17 方法 |
| r341 | `MainActivity` 通话朗读/消息回放整块 → `voice/SpeechPlayback`（38 方法 / 865 行） | 流式切句→后台合成→逐段播放的队列与打断、文件回放三回调与进度条、播放键暂停/续播/合成兜底；MediaPlayer/合成线程/播放中消息 id 全部跟着搬走，Host 25 方法；**修掉抽取初稿的裸字段解引用（29 处改走 `playback()`）** |
| r342 | `MainActivity` 输入框三格附件 → `ui/AttachmentSlots`（8 成员 / 207 行） | 待发清单 + 上限 3 + 三格渲染 + 缩略图降采样 + ✕ 按下标删；发送改为 `takeAll()` 一次取空并重画（旧三步合并），Host 7 方法；空格子仍回调 Activity 打开选择器 |
| r343 | `MainActivity` 聊天发送链路 → `chat/ChatSendPipeline`（9 成员 / 257 行） | 四支互斥（生成中拒绝 / 三格批次 / 待发文档 / 图片或纯文本）；文档后台读→写知识库→落库→交文档对话；批次 @@DOC/@@IMG 拼装与首图 Base64；`pendingImageB64`/`pendingDocUri`/`pendingDocName` 跟着搬走，Host 22 方法 |
| r344 | `MainActivity` 消息渲染集群 → `ui/MessageListRenderer`（20 方法 / 546 行） | 整屏重绘一条链：分页状态（oldestId/limit/keepScroll）+ 记忆缓存 + 空对话提示 + 展开更早 + 单条气泡外壳/附件/思考/工具/记忆/正文/底栏 + `MessageBodyView`/`MessageFooterView`/`MessageSectionsView`/`MessageMediaViews`/`ImageGenSectionView` 五个 Host 适配器；`renderMemoryCache`/`lastUserMsgIdForEdit` 等 5 个字段跟着搬走，Host 28 方法；**唯一登记改写：`reloadRenderMessages` 的回填两行 → `host.repairConversationBackfill()`**（Activity 侧保持「清标记 → StartupRepairs」原顺序） |
| r345 | `MainActivity` 实时过程气泡 → `ui/LiveProcessBubble`（19 方法 / 460 行） | 状态行 + 💭/🔧/💬 三段折叠区、两条流式缓冲与 80ms 合并刷新、气泡被摘掉后的自动重建、首次出现才响提示音、工具行可点链接、收尾 `flushNow`；`liveReasoningBuf`/`liveContentBuf`/`liveBufLock`/`liveFlushPosted`/`liveStatusText` 等 17 个字段跟着搬走，Host 22 方法；**两处登记改写：finishReplyUi 的「清标记 + flush」→ `liveBubble().flushNow()`，primeBrowserIsland 的「读正文缓冲」→ `liveBubble().contentText()`** |
| r346 | `MainActivity` 备份三条路 → `data/BackupFlow`（5 方法 / 175 行） | 导出到用户选的文件 / 从文件恢复 / 生成到缓存并分享；两个请求码 2006/2007 一起搬走，Host 8 方法；恢复成功仍按原顺序刷记忆库与知识库，后台回 UI 前统一 `uiAlive()` 判定 |
| r347 | `MainActivity` 通话状态机 → `voice/CallSession`（11 方法 / 242 行） | 呼叫生命周期（权限 → 音频模式 → 波纹/暂停键/系统岛 → 懒建 VAD）、VAD 五个回调、说话结束后的声纹闸门→转写→交给主对话、打断朗读的剩余文本交接、暂停/继续与波形覆盖、结束通话写「📞 本次通话 N」摘要；`callActive`/`callStartTime`/`vad`/`pauseCallButton`/`vadPaused` 五个字段跟着搬走，Host 42 方法；**逐处登记改写 20 个调用点**（14 处 `callSession().isActive()`、4 处 `toggle()`、2 处 `startListening()`、`setPlaying` 2 处、`afterPlaybackDone`/`forceStop` 各 1 处、暂停键绑定 1 处）；反归一化后与 HEAD 逐语句比对，差异仅限 Host 间接、`Build.VERSION` 守卫移除（minSdk 26）、音频 try/catch 与按钮/输入区收进适配器 |
| r348 | `GroupChatManager` 成员实时卡片 → `groupchat/GmLiveMemberCard`（5 方法 / 167 行） | 「头像+名字 / 💭 思考 / 🔧 工具 / 💬 回复」四段卡片的建卡、按「发言：」合并思考与正文、工具行降级计数与逐行着色、切人/丢轮/清轮三条摘卡路径；11 个视图字段与 `liveMemberName` 跟着搬走，Host 6 方法（activity/dp/col/sectionTag/wrapScroll/chatList）；管理器只留缓冲区读取、切人清缓冲与「重建成功才重绘」的接线 |
| r349 | `GroupChatManager` 管理员实时卡片 → `groupchat/GmLiveAdminCard`（7 方法 / 约 165 行） | 「🧑‍✈️ 管理员 思考中… / 💭 思考过程 / 🔧 工具调用 / 正文」四段卡片的建卡、按房间号挡掉别的房间的增量、工具行剥 `[FB]/[WS]/[API]` 前缀与降级计数/逐行着色、clear 复位全部字段；9 个视图字段 + `toolBuf` + `liveAdminRoomId` 跟着搬走，Host 6 方法（activity/dp/col/sectionTag/wrapScroll/container）；管理器只留 `ui.post` 线程边界、建卡/增量成功后的贴底节奏与管理员页的滚动/读历史状态 |

全量单测从 r276 的 244 类 / 1793 用例涨到 311 个测试类 / 2,284 用例（公开树；已移除私有语音/高德结构测试），0 失败。r291–r322 清了 32 个方法体，r324–r349 又把二十四个类的职责整块外提（建群 / 设置读取 / 本地 IO / 管理员参数 / 问题板 / 模型目录 / 图片识别 / 抓网页 / 联网搜索 / 记忆整理 / 语音出入口 / 启动修补 / 文档写库 / 电脑端选择器 / 电脑端控制面 / 通话朗读回放 / 输入框附件格 / 聊天发送链路 / 消息渲染 / 实时过程气泡 / 备份流程 / 通话状态机 / 群成员实时卡片 / 群管理员实时卡片，合计约 6,004 行；GroupChatManager 5,214 → 4,509 行，MainActivity 12,818 → 9,519 行，AiClient 4,068 → 2,948 行）长方法（每轮一个永久结构测试）；之后再跑同一扫描，≥55 行的 28 个方法全部是 §5.7 记录的「明确不拆」清单（版本迁移 DDL 5、自绘 3、工具目录 7、提示词 2、流式循环 1、页面 Host 适配器 4、工具名分发表 1、编排骨架 5）；第 350 轮把这份清单落成永久守卫 `ArchitectureMethodBudgetTest`：扫描 `app/src/main/java` 全部源文件（含无修饰符的包内方法），未登记的 ≥55 行方法与失效登记都会让单测判红。

### 4.2 第 351 轮：搜索回填逻辑外提到 `core/SearchBackfill`

`MainActivity.buildSearchBackfill` 原本是 49 行的纯字符串/JSON 逻辑（判断回复是否提到旧话题、从搜索快照里挑最多 3 条回填），混在 9,500 行的 Activity 里，JVM 很难直接测。第 351 轮把它整段搬到 `core/SearchBackfill`：

- 公开入口 `SearchBackfill.build(reply, snapshot)` 只留「判空 → 解析 results → 无命中返回 null → 渲染」；
- `refersToPast` / `hasContentHit` / `render` 各收一个私有方法，`build` 回到 20 行以内；
- 行为逐字保持：同一句「📎 历史对话回忆」标题、最多 3 条、跳过空文本与已带 `📎` 前缀的行、`记得/之前/上次/...` 触发词与 12 字前缀/分词命中规则都不变；
- `ArchitectureMethodBudgetTest` 在第一次外提时抓到新方法仍 ≥55 行，拆成三个私有方法后才通过；
- 新增 `SearchBackfillTest`（9 个行为用例）与 `SearchBackfillStructureTest`（2 个结构用例），公开树从 306 类 / 2,260 用例涨到 308 类 / 2,271 用例；`MainActivity` 9,564 → 9,519 行，Checkstyle 违规 5,151 → 5,136（基线只降不升）。

### 4.3 第 352 轮：管理员复读核验文案外提到 `GmAdminPrompts`

`GroupChatManager.runAdminRepeatReview` 里的系统提示追加段与用户任务句（约 15 行）搬到纯静态的 `GmAdminPrompts.repeatReviewSystem(base, who, round, sample, count)` / `repeatReviewUser(who)`：

- 文案逐字保持：`【本次请你处理的突发事件】`、`退化重复`、重复次数/片段、`propose_member_config`、`—` 兜底都不变；
- `GroupChatManager` 4,523 → 4,513 行，只留「取设置 → 拼 base → 调 AI → 落库/通知」编排；
- `GmAdminPromptsTest` 新增 3 个行为用例（正常/空片段/用户任务句），另加 `GmAdminRepeatReviewStructureTest` 2 个结构用例锁住委托与文案归属；
- 公开树 308 类 / 2,271 → 309 类 / 2,276，0 失败。

### 4.4 第 353 轮：管理员升级通知文案外提到 `GmAdminNotices`

`GroupChatManager` 里三处用户可见通知（复读暂停系统消息、失败接管系统消息、管理员兜底回答与两条通知标题/正文）内联拼接，搬到纯静态 `GmAdminNotices`：

- `repeatPausedBody` / `repeatAlertTitle` / `repeatAlertBody`；
- `failurePausedBody` / `failureAlertTitle` / `failureAlertBody` / `failureAnswerFallback`；
- `oneLine` 统一处理 null→`—` 与换行→空格，避免三处各写一遍；
- GroupChatManager 4,513 → 4,509 行；新增 `GmAdminNoticesTest` 6 个行为用例 + `GmAdminNoticesStructureTest` 2 个结构用例；
- 公开树 309 类 / 2,276 → 311 类 / 2,284，0 失败。

### 4.5 第 354 轮：通话模式提示词外提到 `core/CallModePrompt`

`MainActivity.inputModeHint` 与 `shopMethodBlock` 里的 4,389 字符纯提示词搬到 `core/CallModePrompt`：`hint(callActive)` 在非通话时返回空串，通话中返回「口头表达规则 + 购物选购工作法」两段，顺序与文案逐字保持（已用字符级比对确认 4,389/4,389 相同）。两块文本拆成私有 `CALL_HINT` / `SHOP_METHOD`，便于单独评审；`MainActivity` 9,519 → 9,470 行。新增 `CallModePromptTest` 5 个行为用例（空串、口头表达规则、两段顺序、九步购物法、结尾）与 `CallModePromptStructureTest` 2 个结构用例（委托 + 反向断言旧方法与旧文案不再内联）；公开树 311 类 / 2,284 → 313 类 / 2,291，0 失败。

### 4.6 第 355 轮：语音识别错误文案外提到 `core/SpeechErrorText`

`MainActivity.speechErrorText` 的 18 行错误码 switch 搬到 `core/SpeechErrorText.describe(int)`：六个平台错误码（权限 / 网络 / 录音 / 超时 / 忙 / 无匹配）文案逐字保持，default 仍输出「语音识别出错，代码 N」。`MainActivity` 9,470 → 9,455 行；新增 `SpeechErrorTextTest` 7 个行为用例（六个分支 + 未知码）与 `SpeechErrorTextStructureTest` 2 个结构用例（委托 + 反向断言旧文案不再内联）；公开树 313 类 / 2,291 → 315 类 / 2,300，0 失败。

### 4.7 第 356 轮：助手记忆分区路由外提到 `core/AssistantStoreRouting`

`MainActivity.storeFor` 的 10 行主记忆库 → 助手分区映射搬到 `core/AssistantStoreRouting.forStore(mainStore, assistant)`：非助手固定写 `memory`；`order`/`user` → `asst:order`，`episode`/`memory` → `asst:episode`，`judge`/`self` 各自对应，未知库名原样透传（`null` 仍为 `null`）。`MainActivity` 9,455 → 9,448 行；新增 `AssistantStoreRoutingTest` 8 个行为用例（每条路由 + 透传 + `null`）与 `AssistantStoreRoutingStructureTest` 2 个结构用例（委托 + 反向断言旧判断链不再内联）；公开树 315 类 / 2,300 → 317 类 / 2,310，0 失败。

### 4.8 公开树脱敏门禁（r356 附带）

新增 `scripts/check-desensitize.sh`，并由 `scripts/check-repo.sh` 调用，CI 随之生效。门禁检查五类内容：

- 维护者私有地址/域名（服务器 IP、私有中转域名）——出现即失败；
- RFC1918 内网 IP（`10/8`、`192.168/16`、`172.16/12`）——要求改成 `<lan-ip>` 或 `192.0.2.x`；
- 疑似可用凭据字面量（`sk-`、`ghp_`、`xox*`、`AIza`、`AKIA`、`ya29.`、长 `Bearer`）；
- 本机绝对路径（Windows 用户目录、Unix 用户主目录下的 home 路径）；
- 被跟踪的对话记录/私有开发日志（`项目对话`、`对话记录`、`聊天记录`、`CHANGELOG_DEV.md`、`DEPLOY_STATUS.md`、`*.log`）。

同时把 `deepseek/README.md` 的局域网示例 IP 改为占位符/`192.0.2.0/24`，把 `SystemPromptTextTest` 的私有网段 fixture 改为 `192.0.2.9` 并同步整段提示词 SHA-256。`scripts/check-repo.sh` 与 `scripts/verify.sh` 均全绿。

### 4.9 第 357 轮：基础信息公告文案外提到 `GmAdminNotices.basicInfoNote`

`GroupChatManager.basicInfoNote` 的 14 行公告文案（清空提示、条数与名称、新增/移除计数、未知 id 提示）搬到 `GmAdminNotices.basicInfoNote(requested, matched, names, added, removed)`；管理器保留同名薄包装并传 `want.size()` 与 `String.valueOf(names)`，调用点不变。`GroupChatManager` 4,509 → 4,498 行；`GmAdminNoticesTest` 新增 5 个行为用例（清空、正常、增删、未知 id、未知 id + 增删），`GmAdminNoticesStructureTest` 与 `GroupChatManagerApplyBasicInfoStructureTest` 改为断言委托。公开树 317 类 / 2,310 → 317 类 / 2,315，0 失败。

### 4.10 第 358 轮：打字通道状态文案外提到 `core/ImeChannelText`

`MainActivity.buildImeChannelSummary` 的 8 行状态文案（四项开关 + 「一切就绪」页脚）搬到 `core/ImeChannelText.summary(enabled, canSilent, isCurrent, restoreAfterTyping)`；`settings.imeRestoreAfterTyping` 的读取留在 Activity 的一行委托里。`MainActivity` 9,448 → 9,443 行；新增 `ImeChannelTextTest` 6 个行为用例（全就绪、缺启用、缺静默、非当前、无自动切回、全缺）与 `ImeChannelTextStructureTest` 2 个结构用例（委托 + 反向断言旧文案不再内联）；公开树 317 类 / 2,315 → 319 类 / 2,323，0 失败。

### 4.11 第 359 轮：群聊入口提示外提到 `GmUserNotices`

`GroupChatManager.onUserSays` / `startDiscussion` 里四处用户提示（群正在讨论、先加成员、图片识别失败、需求已记下）与「失败张数 > 0 才提示」的判定搬到 `groupchat/GmUserNotices`：`roomBusy()` / `noMembers()` / `shouldWarnVision(failedCount)` / `visionFailed(failedCount)` / `requirementsRecorded()`。文案与判定逐字保持，`GroupChatManager` 行数不变（4,498）；新增 `GmUserNoticesTest` 5 个行为用例与 `GmUserNoticesStructureTest` 2 个结构用例；公开树 319 类 / 2,323 → 321 类 / 2,330，0 失败。

### 4.12 第 360 轮：助手记忆预算拆分外提到 `core/AssistantBudget`

`MainActivity.assistantPartitionBudget` 的 6 行预算计算搬到 `core/AssistantBudget.partition(longTermBudget, selfStoreBudget)`：self 预算 `<= 0` 时兜底 100000，结果取两项之和的三分之一，并 `Math.max(1, …)` 防止 0；Activity 只留读取 `longTermBudget()` 与 `settings.selfStoreBudgetTokens` 的委托。`MainActivity` 9,443 → 9,441 行；新增 `AssistantBudgetTest` 5 个行为用例（正常、零/负兜底、空预算、最小 1）与 `AssistantBudgetStructureTest` 2 个结构用例；公开树 321 类 / 2,330 → 323 类 / 2,337，0 失败。

### 4.13 第 361 轮：定时激活提示头外提到 `core/TimerPromptText`

`MainActivity.buildTimerBlock` 的 12 行固定提示文案（两种排法、5~21600 分钟、15 天上限、只响一次、到点无人等待、list/remove、用户手动时间点不归助手）搬到 `core/TimerPromptText.header()`；Activity 保留 `AssistAutoRunner.appendTimerStatePublic(sb, this)` 追加实时定时状态。`MainActivity` 9,441 → 9,429 行；新增 `TimerPromptTextTest` 5 个行为用例（首尾换行、两种排法、只响一次、list/remove、稳定输出）与 `TimerPromptTextStructureTest` 2 个结构用例（委托 + 仍追加实时状态）；公开树 323 类 / 2,337 → 325 类 / 2,344，0 失败。

### 4.14 第 362 轮：API 密钥掩码外提到 `core/SecretMaskText`

`MainActivity.maskKey` 的 4 行掩码规则（空值返回空串、10 字符以内全掩、长值只留前 6 后 4）搬到 `core/SecretMaskText.mask(String key)`；Activity 只留一行委托，`AppControlToolHandler.Host` 的调用点不变。`MainActivity` 9,429 → 9,427 行；新增 `SecretMaskTextTest` 5 个行为用例（空值、短值全掩、11 字符边界、长值首尾、完整密钥不出现）与 `SecretMaskTextStructureTest` 2 个结构用例（委托 + helper 拥有长度规则）；公开树 325 类 / 2,344 → 327 类 / 2,351，0 失败。

### 4.15 第 363 轮：服务商地址归一化外提到 `core/BaseUrlText`

`MainActivity.normBaseUrl` 的 4 行归一化（`null` → 空串、`trim()`、循环去掉末尾斜杠）搬到 `core/BaseUrlText.normalize(String url)`；Activity 只留一行委托，服务商匹配的 5 个调用点不变。协议、主机大小写、端口与路径都原样保留，只去掉首尾空白和末尾 `/`。`MainActivity` 9,427 → 9,424 行；新增 `BaseUrlTextTest` 5 个行为用例（空值/空白、普通地址、末尾多斜杠、首尾空白、全斜杠）与 `BaseUrlTextStructureTest` 2 个结构用例（委托 + helper 拥有归一化循环）；公开树 327 类 / 2,351 → 329 类 / 2,358，0 失败。

### 4.16 第 364 轮：模型名匹配外提到 `core/ModelMatch`

`MainActivity.modelIn` 的 6 行判定（`models`/`m` 为空或空白即 false，列表逐项 `trim()` 后 `equalsIgnoreCase`，null 元素跳过）搬到 `core/ModelMatch.contains(List<String> models, String wanted)`；Activity 只留一行委托，服务商选择与档位卡的匹配调用点不变。匹配仍区分完整名字，不做前缀/模糊匹配。`MainActivity` 9,424 → 9,420 行；新增 `ModelMatchTest` 5 个行为用例（空值/空白、精确匹配、大小写与空格、null 元素、前缀不算）与 `ModelMatchStructureTest` 2 个结构用例（委托 + helper 拥有判定循环）；公开树 329 类 / 2,358 → 331 类 / 2,365，0 失败。

### 4.17 第 365 轮：知识库注入预算外提到 `core/KnowledgeBudget`

`MainActivity.knowledgeContextBudget` 的 3 行预算计算（记忆预算 `<= 0` 兜底 8000、取五分之一、最低 500）搬到 `core/KnowledgeBudget.fromMemoryStore(int memoryStoreBudget)`；Activity 只留一行读取 `settings.memoryStoreBudgetTokens` 的委托。`MainActivity` 9,420 → 9,418 行；新增 `KnowledgeBudgetTest` 5 个行为用例（非正数兜底、正数五分之一、极小值触底、2500 边界、大预算）与 `KnowledgeBudgetStructureTest` 2 个结构用例（委托 + helper 拥有兜底/除法/下限）；公开树 331 类 / 2,365 → 333 类 / 2,372，0 失败。

### 4.18 第 366 轮：模型显示名外提到 `core/ModelLabel`

`MainActivity.shortModelLabel` 的 5 行格式化（`settings.model` 去空格、空值显示「选模型」、取最后一个 `/` 之后、`Locale.ROOT` 转小写）搬到 `core/ModelLabel.shortName(String model)`；Activity 只留一行委托，输入框上方模型按钮与思考档位弹窗的显示名不变。末尾带 `/` 时保留原样，只做小写化（与旧实现一致）。`MainActivity` 9,418 → 9,414 行；新增 `ModelLabelTest` 5 个行为用例（空值占位、去空格小写、去服务商前缀、多个斜杠取最后、末尾斜杠保留）与 `ModelLabelStructureTest` 2 个结构用例（委托 + helper 拥有格式化规则）；公开树 333 类 / 2,372 → 335 类 / 2,379，0 失败。

### 4.19 第 367 轮：群聊启动闸门外提到 `groupchat/GmStartGate`

`GroupChatManager.admitDiscussionStart` 的三道闸门里，纯判定与文案搬到 `groupchat/GmStartGate`：同群在跑提示 `busy()`、上一场等待上限 `shouldWait(tries)`（`<= 20`）、并行房间上限 `atLimit(activeRooms, max)`（`>=`）与提示 `limitMessage(...)`；`maybeResumeInterrupted` 的并行上限也改用同一个 `atLimit`。运行态 registry、`pendingStartTries` 与 300ms 重排仍留在管理器。`GroupChatManager` 行数不变（4,498）；新增 `GmStartGateTest` 4 个行为用例（提示文案、20 次边界、并行上限 19/20/21、计数文案）与 `GmStartGateStructureTest` 2 个结构用例（管理器委托 + helper 拥有阈值与文案）；`GroupChatManagerStartDiscussionStructureTest` 改为断言委托；公开树 335 类 / 2,379 → 337 类 / 2,385，0 失败。

### 4.20 第 368 轮：批量提案文案外提到 `groupchat/GmProposalNotices`

`GroupChatManager.confirmApplyAllProposals` 的确认标题、说明正文、失败位置与成功提示搬到 `groupchat/GmProposalNotices`：`confirmTitle(total)`、`confirmBody()`（先加角色 → 再排顺序 → 最后改配置；中途失败即停）、`failedAt(itemNumber, error)`（从 1 计数，附「后面的没有应用」）、`appliedAll(total)`。执行循环、落库状态刷新与页面重绘仍留在管理器。`GroupChatManager` 4,498 → 4,497 行；新增 `GmProposalNoticesTest` 4 个行为用例（标题计数、说明顺序与失败即停、失败第 N 项、成功计数）与 `GmProposalNoticesStructureTest` 2 个结构用例（管理器委托 + helper 拥有文案）；公开树 337 类 / 2,385 → 339 类 / 2,391，0 失败。

### 4.21 第 369 轮：服务商行文案外提到 `core/ProviderChoiceText`

`MainActivity.buildProviderChoices` 与子智能体/主助手服务商选择页的两处「服务商 N」回退、以及任务服务商列表的「地址　·　N 个模型」副标题搬到 `core/ProviderChoiceText`：`name(name, id)`（名字为空才回退）与 `subtitle(baseUrl, modelCount)`（地址为 null 时留空前缀）。两处调用点统一改为 helper，避免只修一处后文案漂移。`MainActivity` 行数不变（9,414，一处减一行、一处加一行）；新增 `ProviderChoiceTextTest` 5 个行为用例（正常名字、空名回退、地址与计数、null 地址、空地址）与 `ProviderChoiceTextStructureTest` 2 个结构用例（两处委托 + helper 拥有回退与分隔符）；公开树 339 类 / 2,391 → 341 类 / 2,398，0 失败。

### 4.22 第 370 轮：布尔/长整数解析并入 `core/SettingsValues`

`MainActivity.parseBool` / `parseNum` 的纯解析判定并入已有纯类 `core/SettingsValues`：`parseBool(raw)`（`true` 忽略大小写、`1`、`开`、`是` 为真，不 trim）与 `parseLongOr(raw, def)`（`trim` 后解析，`null`/空串/非法/溢出都用默认值）。Activity 两个薄包装保留，调用点不变。`MainActivity` 9,414 → 9,410 行；新增 `SettingsValuesParsingTest` 6 个行为用例（英文真值、中文真值、其余为假、符号与 trim、非法回退、自定义默认值）与 `SettingsValuesParsingStructureTest` 2 个结构用例（Activity 委托 + SettingsValues 拥有真值表与回退）；公开树 341 类 / 2,398 → 343 类 / 2,406，0 失败。

### 4.23 第 371 轮：长期记忆块元数据外提到 `core/MemoryStoreMeta`

`MainActivity.longTermBlockTitle` 与 `longTermBudget` 的纯规则合并到 `core/MemoryStoreMeta`：`title(String[] dims)`（`Long-term memory (about the user: a / b / c)`，空数组/null 给可读空列表）与 `longTermBudget(int configured)`（正数原样，`<= 0` 兜底 350000）。Activity 两个方法各留一行委托，`buildStoreBlock("memory", …)` 的调用顺序不变。`MainActivity` 9,410 → 9,405 行；新增 `MemoryStoreMetaTest` 6 个行为用例（多维度、单维度、空/null、正数、非正数兜底、大预算）与 `MemoryStoreMetaStructureTest` 2 个结构用例（委托 + helper 拥有标题格式与 35 万兜底）；公开树 343 类 / 2,406 → 345 类 / 2,414，0 失败。

### 4.24 第 372 轮：浏览器岛状态文案外提到 `core/IslandStatusText`

`MainActivity.pushIslandStatus` 里的「去空白 → 连续剥掉开头状态 emoji → 空则兜底『正在处理…』」整段搬到 `core/IslandStatusText`：`normalize(String status)`（null/空白回退，开头可连续剥多个状态符号，未知 emoji 与正文里的 emoji 保留）与包内可见的 `isStatusEmoji(int cp)`（8 个码点：⏳🗭🔧✅📞💬⚠️ 与变体选择符）。Activity 只剩 3 行取岛与一行委托，内联循环和码点表删除。`MainActivity` 9,405 → 9,388 行；新增 `IslandStatusTextTest` 7 个行为用例（空白回退、普通文本 trim、单个/连续前导 emoji、变体选择符、未知前导与正文 emoji 保留、码点集合边界）与 `IslandStatusTextStructureTest` 2 个结构用例（Activity 委托 + helper 拥有码点表与兜底文案）；公开树 345 类 / 2,414 → 347 类 / 2,423，0 失败。

### 4.25 第 373 轮：画像蒸馏样本规则外提到 `core/PersonaDialogueText`

`MainActivity.buildPersonaDialogue` 与私有 `stripInternalMarkers` 的样本规则收进 `core/PersonaDialogueText`：`stripInternalMarkers(content)`（null→空串、在第一个 `@@` 处截断、trim）、`hasEnough(privateCount, groupCount)`（总数 ≥5 才值得蒸馏）、`cap(dialogue)`（≤12 万字符原样，超出保留末 12 万并加「（较早的对话已省略）」前缀）。Activity 三处改为委托，私有方法删除。`MainActivity` 9,388 → 9,376 行；新增 `PersonaDialogueTextTest` 7 个行为用例（空值、首个 `@@` 截断、单个 `@` 与 trim、5 条阈值边界、短样本原样、恰好 12 万、超限保尾加前缀）与 `PersonaDialogueTextStructureTest` 2 个结构用例（三处委托 + helper 拥有阈值/上限/前缀）；公开树 347 类 / 2,423 → 349 类 / 2,432，0 失败。

### 4.26 第 374 轮：TTS 播报 id 解释外提到 `core/TtsUtterance`

`MainActivity.handleTtsDone` / `handleTtsError` 里重复的 `utteranceId != null && startsWith("save_")`、`startsWith("replay_")` 与 `parseId(substring(5))` 收进 `core/TtsUtterance`：`isSave(id)`、`isReplay(id)`、`messageId(id)`（只对 `save_` 前缀解析数字，空/非数字/溢出回退 -1；null 与普通 id 没有消息号）。Activity 两个回调改为委托，私有 `parseId` 删除。`MainActivity` 9,376 → 9,368 行；新增 `TtsUtteranceTest` 7 个行为用例（null/外来 id、save 正常、replay 无号、非数字与空后缀、溢出与 Long.MAX、负数、普通 id）与 `TtsUtteranceStructureTest` 2 个结构用例（两个回调委托 + helper 拥有前缀与回退）；公开树 349 类 / 2,432 → 351 类 / 2,441，0 失败。

### 4.27 第 375 轮：逗号 id 列表解析外提到 `core/IdSetText`

`GroupChatManager.parseIdSet` 的纯解析规则搬到 `core/IdSetText.parse(csv)`：按逗号切分、逐项 trim 后 `Long.parseLong`，只收集 `> 0` 的 id，非数字/空项/溢出跳过，重复自然去重；null/空串返回空集合（旧实现 null 会 NPE，当前调用点传入 `optString` 结果，线上不可达）。管理器只留一行委托，私有方法删除。`GroupChatManager` 4,497 → 4,486 行；新增 `IdSetTextTest` 7 个行为用例（null/空、trim、零与负数、坏 token、溢出与空项、重复、+ 号与 Long.MAX）与 `IdSetTextStructureTest` 2 个结构用例（管理器委托 + helper 拥有切分/解析/正数过滤）；公开树 351 类 / 2,441 → 353 类 / 2,450，0 失败。

### 4.28 第 376 轮：容错 JSON 取文本外提到 `core/JsonText`

`MainActivity.jsonText` 的容错读取搬到 `core/JsonText.text(o, key)`：对象为 null 或键缺失返回空串，JSON null 走 `optString` 回退，字面量 `"null"` 也当作无值；数字/布尔按原样转文本。两个 dsh 宿主适配器的 `jsonText` 覆盖改为直接调用 helper，私有方法删除。`MainActivity` 9,368 → 9,363 行；新增 `JsonTextTest` 7 个行为用例（null 对象、缺键、正常文本、字面量 null、空串、数字/布尔、JSON null）与 `JsonTextStructureTest` 2 个结构用例（两处宿主委托 + helper 拥有容错规则）；公开树 353 类 / 2,450 → 355 类 / 2,459，0 失败。

### 4.29 第 377 轮：朗读语速规则外提到 `core/TtsRate`

`MainActivity.applyTtsRate` 里的「解析失败回 1.0、解析成功夹到 0.5–2.0」搬到 `core/TtsRate.of(raw)`：null/空串/非数字回 1.0，低值夹 0.5，高值夹 2.0，Infinity 按界夹取；NaN 仍原样透传（旧 `Math.max/min` 行为，未顺手修正）。Activity 只剩空判断与一行 `setSpeechRate`。`MainActivity` 9,363 → 9,358 行；新增 `TtsRateTest` 8 个行为用例（正常、下界、上界、非法回退、空白、Infinity、NaN、指数写法）与 `TtsRateStructureTest` 2 个结构用例（Activity 委托 + helper 拥有范围与回退）；公开树 355 类 / 2,459 → 357 类 / 2,469，0 失败。

### 4.30 第 378 轮：管理员回合正文规则外提到 `groupchat/GmAdminAnswerText`

`GroupChatManager` 两处管理员正文兜底（`runAdminTurn` 的暂停/流式分支与 `runAdminRepeatReview` 的空回复）收进 `GmAdminAnswerText.choose(content, streamed, paused)`：正文非空优先并 trim，否则用流式缓冲；两者都空时按暂停与否给两句固定文案；暂停且正文不以「（已暂停」开头时追加「⏸ （已暂停，内容未生成完）」。结构测试同时发现第二处重复文案，两处统一。`GroupChatManager` 4,486 → 4,478 行；新增 `GmAdminAnswerTextTest` 8 个行为用例（正文优先、流式兜底、双空普通/暂停、暂停后缀、已有前缀不重复、未暂停无后缀、null 流式）与 `GmAdminAnswerTextStructureTest` 2 个结构用例（两处委托 + helper 拥有三句文案）；公开树 357 类 / 2,469 → 359 类 / 2,479，0 失败。

### 4.31 第 379 轮：定稿按钮与确认清单文案外提到 `groupchat/GmConfirmText`

`GroupChatManager.refreshConfirmButton` 的「定稿 x/y」按钮文案，以及 `showConfirmList` 的逐人标签（⏳ 还没确认 / ✅ 已确认）与标题（全员已确认 / 还差 N 人）收进 `GmConfirmText`：`button(confirmed, active)`、`pending(name)`、`confirmed(name)`、`title(confirmed, active, waiting)`。数据库遍历、序号收集与弹窗动作仍留在管理器。`GroupChatManager` 4,478 → 4,477 行；新增 `GmConfirmTextTest` 7 个行为用例（按钮、两种标签、全员/还差 N/title 0-0、名字含斜杠）与 `GmConfirmTextStructureTest` 2 个结构用例（四处委托 + helper 拥有全部文案）；公开树 359 类 / 2,479 → 361 类 / 2,488，0 失败。

### 4.32 第 380 轮：基础信息 JSON 片段外提到 `groupchat/GmAdminJson`

`GroupChatManager.adminReadBasicInfo` 里手拼的三段 JSON 收进 `GmAdminJson`：`basicInfo(id, title, content, category, injected)`（字段顺序 id/title/content/category/already_injected，null 文案回空串，引号与换行走 `JSONObject.quote`）、`demand(demandId, title, pairs, answered)`（title 为 null 时回「需求#id」）、`hintField()`（`"hint":...` 长说明）。数据库遍历、逗号分隔与错误日志仍留在管理器。`GroupChatManager` 4,477 → 4,463 行；新增 `GmAdminJsonTest` 8 个行为用例（字段顺序、null 回空、引号/换行转义、demand 回退、计数、hint 可解析且含关键说明）与 `GmAdminJsonStructureTest` 2 个结构用例（三段委托 + helper 拥有 JSON 形状）；公开树 361 类 / 2,488 → 363 类 / 2,498，0 失败。

### 4.33 第 381 轮：失败系统消息与异常摘要外提到 `groupchat/GmFailureText`

`GroupChatManager.recordSpeakFailure` 里的两段固定文案收进 `GmFailureText`：`systemNotice(role, err)`（「⚠️ 角色 请求失败：原因」）与 `anomalySummary(rateLimited, cooldownSec, retryCount, canAutoRetry)`（限流/非限流、冷却秒数、第 N 次失败、自动重试或转管理员）。数据库插入、日志与异常表结构仍留在管理器。`GroupChatManager` 4,463 → 4,461 行；新增 `GmFailureTextTest` 8 个行为用例（系统消息、原因保留换行、限流/非限流、自动重试/转管理员、冷却仅在限流显示、第 1 次失败）与 `GmFailureTextStructureTest` 2 个结构用例（两处委托 + helper 拥有全部文案）；公开树 363 类 / 2,498 → 365 类 / 2,508，0 失败。

### 4.34 第 382 轮：设置页说明外提到 `core/SettingsHintText`

`MainActivity.updateSettingsHint` 里手拼的四段说明（OpenAI 兼容服务、语音、图片识别、联网搜索）收进 `SettingsHintText.build(visionUseMainModel, chatModel, mainModel, visionModel)`：主模型识图分支优先用 trim 后的 `chatModel`、空白回退 `model`；独立视觉分支原样插入 `visionModel`（null 仍显示 `null`，未顺手改行为）；三段换行与搜索段落在最后保持不变。Activity 只留一行 `settingsHint.setText(...)`。`MainActivity` 9,358 → 9,348 行；新增 `SettingsHintTextTest` 8 个行为用例（固定前缀、trim、空白回退、独立视觉、null、末段、三换行、不泄漏视觉模型名）与 `SettingsHintTextStructureTest` 2 个结构用例（Activity 委托且无内联副本 + helper 拥有全部段落）；公开树 365 类 / 2,508 → 367 类 / 2,518，0 失败。

### 4.35 第 383 轮：人格档案状态文案外提到 `core/PersonaStatusText`

`MainActivity.updatePersonaStatusUi` 里的两分支文案收进 `PersonaStatusText.build(profile, distilledCount, lastDistillAt)`：空白档案回固定「尚未蒸馏」提示；有档案时拼「已蒸馏 N 条对话」、可选「（M月d日 HH:mm）」与最多 200 字的预览，超出补「…」。日期格式仍用 `Locale.CHINA`，负/零时间戳按无时间处理。Activity 只留空控件守卫与一行 `setText`。`MainActivity` 9,348 → 9,333 行；新增 `PersonaStatusTextTest` 8 个行为用例（空白/null、无时间、时间格式、200 字截断、恰好 200、短档案、0 条、负时间）与 `PersonaStatusTextStructureTest` 2 个结构用例（Activity 委托且无内联副本 + helper 拥有两分支与格式）；公开树 367 类 / 2,518 → 369 类 / 2,528，0 失败。

### 4.36 第 384 轮：少数派可拉取名单外提到 `GmRoundPlan.pullableNames`

`GroupChatManager.buildPullableNames` 里的「跳过不活跃 / 跳过未确认 / 跳过已拉回 / 名字换行拼接 / 空则 null」收进 `GmRoundPlan.pullableNames(orderedMembers, notConfirmed, pulledIds)`；管理器只留少数派阶段守卫、成员排序、收敛计算与一行委托。名单顺序仍按 `orderMembersForRound` 的结果，null 名字仍按旧行为输出 `null`。`GroupChatManager` 4,461 → 4,454 行；新增 `GmRoundPlanPullableTest` 8 个行为用例（顺序、不活跃、未确认、已拉回、全过滤、空表、同名、null 名）与 `GroupChatManagerPullableNamesStructureTest` 2 个结构用例（管理器委托且无内联过滤 + 规则住在 GmRoundPlan）；公开树 369 类 / 2,528 → 371 类 / 2,538，0 失败。

### 4.37 第 385 轮：打字通道动作文案外提到 `ImeChannelText.actions`

`MainActivity.buildImeChannelActions` 里的五条按钮文案与两条按状态出现的动作（未启用 → 去开启；无静默授权 → 重试授权；切回开关随当前值变化）收进 `ImeChannelText.actions(enabled, canSilent, restoreAfterTyping)`；Activity 只留 `addAll` 与按同一顺序添加 runnables。既有 `MainActivityImeChannelDialogStructureTest` 改为断言文案委托，并继续锁住 runnables 顺序。`MainActivity` 9,333 → 9,330 行；新增 `ImeChannelTextActionsTest` 8 个行为用例（全缺、单缺、齐全、开关两态、新列表、末两条固定）与 `ImeChannelTextActionsStructureTest` 2 个结构用例（Activity 委托 + helper 拥有全部文案）；公开树 371 类 / 2,538 → 373 类 / 2,548，0 失败。

### 4.38 第 386 轮：失败角色判定与续跑锚点扫描外提到 `GmResumeAnchor`

`GroupChatManager` 里两段几乎相同的「从末尾往前扫连续 system 消息、解析「请求失败」、按角色找成员、判断之后是否已发言」收进 `GmResumeAnchor`：`pendingFailureRole(msgs, members)` 保持「最近一条失败若已恢复就回 null」的原语义（恢复判定忽略思考消息），`unrecoveredFailureMember(msgs, members)` 保持续跑锚点「已恢复就继续往前找」的原语义（恢复判定用任意发言）。`pendingFailureRoleName` 与 `inferResumeAnchor` 各删一段内联扫描并改为委托，顺手删掉因此失效的私有 `findMemberByName` 与 `roleNameFromFailureNotice` 包装。`GroupChatManager` 4,454 → 4,407 行；新增 `GmResumeAnchorPendingFailureTest` 12 个行为用例与 `GroupChatManagerPendingFailureStructureTest` 2 个结构用例；公开树 373 类 / 2,548 → 375 类 / 2,562，0 失败。

### 4.39 第 387 轮：群聊壳层文案外提到 `groupchat/GmShellText`

`GroupChatManager` 里散落的六段固定文案收进 `GmShellText`：管理员徽标（有无未读数字）、开始/停止按钮（⏹ 停止 / ▶ 讨论）、等待发言标题（N 秒后发言）、思考/重试标题（原实现末尾没有右括号，原样保留）、群标题回退（null → 群聊，空串保留）、询问稿通知正文（有 N 个问题…）。`notifyInquiry`、`roomTitleOf`、`refreshAdminButtonBadge`、`refreshStartButton` 与两处标题设置改为委托；按钮颜色分支仍留在管理器。`GroupChatManager` 4,407 → 4,406 行；新增 `GmShellTextTest` 10 个行为用例（徽标 0/负数/1/12、开始停止、整秒与不足一秒、重试/思考、标题回退、询问 0/1/3）与 `GmShellTextStructureTest` 2 个结构用例（六处委托 + helper 拥有全部文案）；公开树 375 类 / 2,562 → 377 类 / 2,574，0 失败。

### 4.40 第 388 轮：工具调用/返回行外提到 `GmText`

`GroupChatManager` 三处重复的工具行格式（管理员流式回调、顺序评估回调、成员发言回调）收进 `GmText.toolCallLine(name, argSummary)` 与 `GmText.toolResultLine(name, resultSummary)`：参数/结果摘要为空时分别不加括号、不加冒号；三处共六个调用点改为委托，工具日志拼接与实时卡片显示逻辑不变。`GroupChatManager` 4,406 → 4,402 行；新增 `GmTextToolLinesTest` 8 个行为用例（无参/有参/null/空串、返回行无摘要/有摘要/多行、前缀差异、未知工具名）与 `GroupChatManagerToolLinesStructureTest` 2 个结构用例（三处委托 + helper 拥有两种格式）；公开树 377 类 / 2,574 → 379 类 / 2,584，0 失败。

### 4.41 第 389 轮：运行期通知外提到 `groupchat/GmRunNotices`

`GroupChatManager` 里四段运行期文案收进 `GmRunNotices`：顺序建议系统消息（本轮有 N 位专家…）、重试 toast（继续/接着某角色 + 原冷却剩余）、跳过的成员调用（角色 调用失败，已按「停止」跳过：原因）、退化重复摘要与重跑进度（同一片段重复约 N 次 / 第 N/M 次重跑）。`retryToast` 内部复用 `core/DurationText.cooldown`，与原来的 `fmtDuration` 输出一致；数据库写入与日志仍留在管理器。`GroupChatManager` 4,402 → 4,400 行；新增 `GmRunNoticesTest` 10 个行为用例（顺序 0/2 人、重试四态、冷却边界 5000/5001、跳过调用、重复摘要、重跑进度、空原因）与 `GmRunNoticesStructureTest` 2 个结构用例（五处委托 + helper 拥有全部文案）；公开树 379 类 / 2,584 → 381 类 / 2,596，0 失败。

### 4.42 第 390 轮：声纹注册区文案外提到 `core/VoiceprintText`

`MainActivity` 声纹注册区的状态、录音提示与完成文案收进 `VoiceprintText`：`statusLabel(ready, threshold)`（未注册 / 已注册 ✅（阈值 0.xx））、`recordingButton()`（🎙 录音中…）、`capturePrompt(enroll)`（注册三句 vs 测试一句）、`qualityHint(minSimilarity)`（良好 / 一般 / 偏低三档）、`enrollDone(samples, threshold, quality)`（句数 + 自动阈值 + 质量）。阈值统一 `Locale.CHINA` 保留两位；Activity 只留控件守卫与委托。`MainActivity` 9,330 → 9,327 行；新增 `VoiceprintTextTest` 9 个行为用例（未注册、两位小数、四舍五入、录音按钮、两种提示、质量三档边界、完成文案、0 句）与 `VoiceprintTextStructureTest` 2 个结构用例（五处委托 + helper 拥有全部文案）；公开树 381 类 / 2,596 → 383 类 / 2,607，0 失败。

### 4.43 第 391 轮：上下文硬停与崩溃提示外提到 `GmRunNotices`

`GroupChatManager.stopForContextLimit` 的硬停判定与提示、以及两处讨论崩溃系统消息收进 `GmRunNotices`：`hitsContextLimit(usedTokens, hardStop)`（`>=` 判定，零预算立即触发）、`contextLimitNotice(ctxBudget)`（约 N 万 token 预算 + 另开新群建议）、`crashNotice(message)`（讨论异常结束：原因）。两处崩溃点分别传 `String.valueOf(t)` 与已拼好的 `msg`，行为不变。`GroupChatManager` 4,400 → 4,399 行；新增 `GmRunNoticesGuardTest` 8 个行为用例（硬停下/等于/上/零预算、万位取整与不足一万、崩溃两态）与 `GmRunNoticesGuardStructureTest` 2 个结构用例（四处委托 + helper 拥有文案）；公开树 383 类 / 2,607 → 385 类 / 2,617，0 失败。

### 4.44 第 392 轮：启停/重试直操作文案外提到 `GmControlText`

`GroupChatManager.onStartButtonClick` / `onRetryButtonClick` / `jumpToMessageSeq` 的六段直操作文案收进 `GmControlText`：`pausedNotice()`、`startedNotice(hasAsk, alreadyDiscussed)`（无提问优先；有提问时看过往内容 →「接着之前的内容继续」否则「开始讨论你说的需求」）、`startedToast()`、`retryNeedsStart()`、`retryRestart()`、`seqNotFound(seq)`。七处调用点改为委托，`GroupChatManager` 4,399 → 4,398 行；新增 `GmControlTextTest` 8 个行为用例与 `GmControlTextStructureTest` 2 个结构用例（七处委托 + 旧文案反向锁 + helper 无 Android 依赖）；公开树 385 类 / 2,617 → 387 类 / 2,627，0 失败。

### 4.45 第 393 轮：轮末与拉回席系统消息外提到 `GmRoundText`

`GroupChatManager` 的七段轮末/回席文案收进 `GmRoundText`：`resumeSkipped(count, nextRound)`、`roundSummary(round, confirmed, active)`、`inquirySummary(questions, urgent)`（紧急提问后缀按需）、`done(active)`、`doneByDefault(confirmed, active, notConfirmedCount, namesJoined)`、`allSilent(notConfirmedJoined)`（null 表示没有未确认名单）、`pulledBack(puller, target, reason)`（null/空白原因收「。」，否则冒号 + trim 后原因）。七处调用点改为委托，`GroupChatManager` 4,398 → 4,393 行；新增 `GmRoundTextTest` 11 个行为用例与 `GmRoundTextStructureTest` 2 个结构用例；公开树 387 类 / 2,627 → 389 类 / 2,640，0 失败。

### 4.46 第 394 轮：服务商/模型选择器文案外提到 `GmProviderPickText`

`GroupChatManager.pickProviderForRole` / `pickModelForRole` 的五段文案收进 `GmProviderPickText`：`noProviders()`（还没有服务商，先去「🏢 服务商」添加）、`pickerTitle()`（切换服务商）、`providerSubtitle(baseUrl, modelCount)`（保留原 ASCII「 · 」分隔；baseUrl 为 null 时仍按字符串拼成 "null"，行为不变）、`noModels()`（该服务商还没保存模型，可手动填写）、`modelPickerTitle(providerName)`（选择模型（名字））。五处调用点改为委托，`GroupChatManager` 行数保持 4,393（纯字面量替换）；新增 `GmProviderPickTextTest` 8 个行为用例与 `GmProviderPickTextStructureTest` 2 个结构用例；公开树 389 类 / 2,640 → 391 类 / 2,650，0 失败。

### 4.47 第 395 轮：讨论生命周期系统文案外提到 `GmDiscussionText`

`GroupChatManager` 的五段讨论生命周期文案收进 `GmDiscussionText`：`startedBanner()`（🤖 讨论开始…）、`resumedFrom(round)`（从上次中断处继续：第 N 轮…）、`messageLimit()`（已达全群消息上限，讨论结束。）、`inquiryResumed(started)`（已收到确认继续 / 已保存回答待重开）、`noActiveRoles()`（这个群还没有参战角色）。五处调用点改为委托，`GroupChatManager` 4,393 → 4,392 行；既有 StartDiscussion 结构测试改为断言开始横幅委托；新增 `GmDiscussionTextTest` 7 个行为用例与 `GmDiscussionTextStructureTest` 2 个结构用例；公开树 391 类 / 2,650 → 393 类 / 2,659，0 失败。

### 4.48 第 396 轮：图片重新识别提示外提到 `GmVisionText`

`GroupChatManager.retryVisionForMessage` 的三段提示收进 `GmVisionText`：`retrying()`（正在重新识别图片…）、`retryResult(stillFailed)`（0 → 图片识别完成，内容已交给群里讨论；否则 → 识别还是失败，可以过会儿再试）、`retryError(message)`（重新识别失败：原因，null 原样拼）。三处调用点改为委托，`GroupChatManager` 行数保持 4,392；新增 `GmVisionTextTest` 6 个行为用例与 `GmVisionTextStructureTest` 2 个结构用例；公开树 393 类 / 2,659 → 395 类 / 2,667，0 失败。

### 4.49 第 397 轮：TTS 播报状态行文案外提到 `core/TtsStatusText`

`MainActivity` 的 `handleTtsStart` / `handleTtsDone` / `handleTtsError` 六处状态行文案收进 `TtsStatusText`：`playing()`、`saveDone()`、`replayDone()`、`answerDone()`、`error(save)`（保存失败 → 仍可重播文字 / 播放失败）。`MainActivity` 行数保持 9,327（纯字面量替换）；既有 `MainActivityTtsInitStructureTest` 六处断言改为委托；新增 `TtsStatusTextTest` 6 个行为用例与 `TtsStatusTextStructureTest` 2 个结构用例；公开树 395 类 / 2,667 → 397 类 / 2,675，0 失败。

### 4.50 第 398 轮：提示音按钮与设置结果文案外提到 `core/SoundLabelText`

`MainActivity` 七处提示音文案收进 `SoundLabelText`：`group(toneName)`（群聊提示音：X ▶）、`chat(toneName)`（单聊提示音：X ▶）、`picked(group, name)`（已设置群聊/单聊提示音：X）。`refreshToneButtons` 的「　⚠️ 系统已关闭该通知」后缀仍由 Activity 追加，按钮标签本身统一走 helper；`MainActivity` 9,327 → 9,325 行；新增 `SoundLabelTextTest` 7 个行为用例与 `SoundLabelTextStructureTest` 2 个结构用例（七处委托 + 旧文案反向锁）；公开树 397 类 / 2,675 → 399 类 / 2,684，0 失败。

### 4.51 第 399 轮：记忆扫描状态文案外提到 `core/MemoryScanText`

`MainActivity.bindMemoryScanButton` 与 `showMemoryLastError` 的七段文案收进 `MemoryScanText`：`emptyStatus()` / `emptyToast()`、`startStatus(count)` / `startToast(count)`、`doneStatus(hasError)` / `doneToast(hasError)`（完成两态二选一）、`lastError(when, err)`（时间 + 原因 + 修复指引）。七处调用点改为委托，`MainActivity` 9,325 → 9,324 行；既有 `MainActivityAuxModelsBindStructureTest` 三处文案断言改为委托；新增 `MemoryScanTextTest` 10 个行为用例与 `MemoryScanTextStructureTest` 2 个结构用例；公开树 399 类 / 2,684 → 401 类 / 2,696，0 失败。

### 4.52 第 400 轮：图片/文档导入状态文案外提到 `core/ImportStatusText`

`MainActivity.deliverPickedImage` / `handleDocSendResult` 的十三处导入提示收进 `ImportStatusText`：`reading(label)`、`readFailed(label)`、`addedToInput(label)`、`imported(label)`、`addedPending(label)`、`saveFailed(label)`，以及文档失败的 `docReadFailed(message)` / `docPickFailed(message)`；文档路径复用 `reading("文档")` / `addedToInput("文档")` / `addedPending("文档")`，文案逐字不变。`MainActivity` 行数保持 9,324；新增 `ImportStatusTextTest` 10 个行为用例与 `ImportStatusTextStructureTest` 2 个结构用例（十三处委托 + 旧文案反向锁）；公开树 401 类 / 2,696 → 403 类 / 2,708，0 失败。

### 4.53 第 401 轮：人格蒸馏与档案提示外提到 `core/PersonaActionText`

`MainActivity.runPersonaDistillation` / `failPersonaDistillation` / `showPersonaProfile` 的六段提示收进 `PersonaActionText`：`distilling()`、`start()`、`tooFew()`（少于 5 条）、`done(privateCount, groupCount)`（单聊/群聊计数）、`failed(err)`、`noProfilePrompt()`。六处调用点改为委托，`MainActivity` 行数保持 9,324；既有 `MainActivityPersonaDistillStructureTest` 四条语句清单与失败断言、`MainActivityPersonaProfileStructureTest` 一条语句清单同步改为委托；新增 `PersonaActionTextTest` 8 个行为用例与 `PersonaActionTextStructureTest` 2 个结构用例；公开树 403 类 / 2,708 → 405 类 / 2,718，0 失败。

### 4.54 第 402 轮：网页链接列表文案外提到 `core/WebLinkText`

`MainActivity` 的 ＋面板网页链接区四段文案收进 `WebLinkText`：`emptyHint()`（还没有。把你的网页地址发给我…）、`row(title)`（保留原 `🌐 ` 前缀；title 为 null 时仍拼成 "null"）、`footerHint()`（长按可改名或删除 · 发给助手就能继续加）、`openFailed(message)`（无法打开链接：原因）。四处调用点改为委托，`MainActivity` 行数保持 9,324；既有 `MainActivityWebLinksStructureTest` 三处断言改为委托；新增 `WebLinkTextTest` 7 个行为用例与 `WebLinkTextStructureTest` 2 个结构用例；公开树 405 类 / 2,718 → 407 类 / 2,727，0 失败。

### 4.55 第 403 轮：语音输入状态文案外提到 `core/VoiceInputText`

`MainActivity` 的识别器/云端转写流程十一处文案收进 `VoiceInputText`：`listening()`（正在听…，共四处：状态行、实时字幕、启动系统识别与另一处字幕）、`stopped()`、`noMatchRetry()`、`transcribing()`、`noText()`、`transcribeFailed(message)`（云端转写失败：原因，可改用文字输入）、`transcribeFailedStatus()`、`startFailed(message)`、`imeOnly()`（语音转文字由输入法支持…）。十一处调用点改为委托，`MainActivity` 行数保持 9,324；既有 `MainActivityRecognizerStructureTest` 四处断言改为委托；新增 `VoiceInputTextTest` 10 个行为用例与 `VoiceInputTextStructureTest` 2 个结构用例；公开树 407 类 / 2,727 → 409 类 / 2,739，0 失败。

### 4.56 第 404 轮：媒体入口与看图失败提示外提到 `core/MediaEntryText`

`MainActivity` 的拍照/相册/文件选择器与看图失败提示收进 `MediaEntryText`：`cameraFileFailed()`（无法创建拍照文件）、`cameraOpenFailed(message)`、`galleryOpenFailed(message)`、`pickerOpenFailed(message)`（无法打开文件选择器：原因，MainActivity 三处 + `data/BackupFlow` 导入选择器一处共用）、`imageMissing()`（图片已不存在）、`imageUnopenable()`（图片打不开）。九处调用点改为委托，`MainActivity` 行数保持 9,324；新增 `MediaEntryTextTest` 8 个行为用例与 `MediaEntryTextStructureTest` 2 个结构用例；公开树 409 类 / 2,739 → 411 类 / 2,749，0 失败。

### 4.57 第 405 轮：打字通道授权/切回/测试反馈外提到 `ImeChannelText`

`MainActivity` 的授权重试、授权弹窗标题与正文、复制按钮/复制成功、自动切回两态、切回成功/无记录/失败、未启用与测试提示、测试结果判定共十三处收进已有 `ImeChannelText`：`grantedRetry()`、`grantDialogTitle()`、`grantDialogBody(command)`、`copyButton()`、`copiedCommand()`、`restoreOn()`、`restoreOff()`、`switchedBack(savedIme)`（空名不带括号）、`noSavedIme()`、`switchBackFailed()`、`notEnabled()`、`testHint()`、`testResult(rawResult)`（只有 `"success":true` 算成功，null 显示「通道不可用」）。十三处调用点改为委托，`MainActivity` 9,324 → 9,320 行；新增 `ImeChannelTextFeedbackTest` 18 个行为用例与 `ImeChannelTextFeedbackStructureTest` 2 个结构用例；公开树 411 类 / 2,749 → 413 类 / 2,769，0 失败。

### 4.58 第 406 轮：对话运行状态文案外提到 `core/ChatRunText`

`MainActivity`、`chat/ChatSendPipeline` 与 `voice/SpeechPlayback` 的对话运行状态收进 `ChatRunText`：`busyGenerating()`（正在生成回复，请稍等，三处 Activity + 两处 Pipeline）、`thinking()`（正在思考…，Activity 与 Pipeline 各一处）、`recognizingImage()`（正在识别图片…，Activity 与 Pipeline 各一处）、`auxVisionFallback()`、`imageFailedStatus()`、`imageFailed(message)`（图片识别失败：原因，可改文字提问）、`replyDonePlayback()`（回复完成，点播放可听语音）、`speaking()`（正在播报…，Activity 与 SpeechPlayback 各一处）、`readingReply()`（正在朗读回复…）、`callActiveStatus()`（通话中，AI 回复将自动朗读，Pipeline 两处）。十八处调用点改为委托，`MainActivity` 行数保持 9,320；新增 `ChatRunTextTest` 11 个行为用例与 `ChatRunTextStructureTest` 2 个结构用例，并同步既有四个结构测试的断言；公开树 413 类 / 2,769 → 415 类 / 2,782，0 失败。

### 4.59 第 407 轮：服务商/模型切换反馈外提到 `ProviderChoiceText`

`MainActivity` 的模型切换 toast、服务商空态、服务商行「🏢 名字（当前）」、切到空模型服务商/带默认模型的两种提示、思考档位生效提示共六处收进已有 `ProviderChoiceText`：`switchedModel(model)`、`emptyProviders()`、`providerRow(providerName, current)`、`appliedEmpty(providerName)`、`appliedWithModel(providerName, nextModel)`、`thinkApplied(levelName)`。六处调用点改为委托，`MainActivity` 行数保持 9,320；新增 `ProviderChoiceSwitchTextTest` 9 个行为用例与 `ProviderChoiceSwitchTextStructureTest` 2 个结构用例；公开树 415 类 / 2,782 → 417 类 / 2,793，0 失败。

### 4.60 第 408 轮：对话切换与面板打开提示外提到 `NavigationText`

`MainActivity` 的对话状态行/切换 toast、文档库/画廊/感知树打开失败共五处收进 `NavigationText`：`conversationStatus(no)`（对话 N）、`switchedConversation(no)`（已切换到对话 N）、`docsOpenFailed()`、`galleryOpenFailed()`、`perceptionOpenFailed(message)`。五处调用点改为委托，`MainActivity` 行数保持 9,320；新增 `NavigationTextTest` 6 个行为用例与 `NavigationTextStructureTest` 2 个结构用例；公开树 417 类 / 2,793 → 419 类 / 2,801，0 失败。

### 4.61 第 409 轮：人格档案展示/清除文案外提到 `PersonaActionText`

`MainActivity` 的人格档案弹窗标题、「复制全文」按钮、复制成功 toast、无档案提示与清除完成提示共五处收进已有 `PersonaActionText`：`profileTitle()`、`copyAllButton()`、`copiedToClipboard()`、`noProfile()`、`profileCleared()`。五处调用点改为委托，`MainActivity` 行数保持 9,320；既有 `MainActivityPersonaProfileStructureTest` 三处断言改为委托；新增 `PersonaProfileTextTest` 5 个行为用例与 `PersonaProfileTextStructureTest` 2 个结构用例；公开树 419 类 / 2,801 → 421 类 / 2,808，0 失败。

### 4.62 第 410 轮：能力/权限提示外提到 `FeatureGateText`

`MainActivity` 的 TTS 语言缺失/初始化失败、麦克风权限、相机权限与生成中禁止说话五处提示收进 `FeatureGateText`：`noChineseVoice()`、`ttsInitFailed()`、`micPermission()`、`cameraPermission()`、`busyCannotSpeak()`。五处调用点改为委托，`MainActivity` 行数保持 9,320；既有 `MainActivityTtsInitStructureTest` 两处断言改为委托；新增 `FeatureGateTextTest` 5 个行为用例与 `FeatureGateTextStructureTest` 2 个结构用例；公开树 421 类 / 2,808 → 423 类 / 2,815，0 失败。

### 4.63 第 411 轮：声纹录音流程文案收进 `VoiceprintText`

`MainActivity` 的端上声纹自检两条、录音中提示（两处）、麦克风权限、开始听、太短重来（两处）、正在分析、注册进度、注册/测试按钮复位与清除完成共十二处收进已有 `VoiceprintText`：`selfCheckToast(result)`、`selfCheckStatus(result)`、`busyRecording()`、`micPermission()`、`listening()`、`tooShort()`、`analyzing()`、`enrollProgress(recorded, total)`、`enrollButton()`、`testButton()`、`cleared()`。十二处调用点改为委托，`MainActivity` 行数保持 9,320；既有 `MainActivityVadCallbackStructureTest` 两处断言改为委托；新增 `VoiceprintFlowTextTest` 13 个行为用例与 `VoiceprintFlowTextStructureTest` 2 个结构用例；公开树 423 类 / 2,815 → 425 类 / 2,830，0 失败。

### 4.64 第 412 轮：对话控制提示外提到 `ChatControlText`

`MainActivity` 的停止生成、生成中禁止新对话/编辑、新对话状态行/开启提示、删除旧消息失败共七处收进 `ChatControlText`：`stoppedGenerating()`、`busyNewChat()`、`newChatStatus()`、`newChatStarted()`、`busyEdit()`（两处）、`deleteOldFailed(message)`。七处调用点改为委托，`MainActivity` 行数保持 9,320；新增 `ChatControlTextTest` 7 个行为用例与 `ChatControlTextStructureTest` 2 个结构用例；公开树 425 类 / 2,830 → 427 类 / 2,839，0 失败。

### 4.65 第 413 轮：设置保存/搜索自检/记忆修复提示外提到 `SettingsFeedbackText`

`MainActivity` 的设置保存、搜索密钥缺失、测试中、搜索结果可用/不可用、系统提示词已更新、误归档修复完成共七处收进 `SettingsFeedbackText`：`saved()`、`needSearchKey()`、`testingSearch()`、`searchOk(count)`、`searchFailed(message)`、`promptUpdated()`、`memoryRepaired(count)`。七处调用点改为委托，`MainActivity` 行数保持 9,320；新增 `SettingsFeedbackTextTest` 9 个行为用例与 `SettingsFeedbackTextStructureTest` 2 个结构用例；公开树 427 类 / 2,839 → 429 类 / 2,850，0 失败。

### 4.66 第 414 轮：后台权限与签名信息文案外提到 `SystemPanelText`

`MainActivity` 的后台运行就绪、悬浮窗授权提示/手动指引、签名 SHA1 区块与复制成功共五处收进 `SystemPanelText`：`backgroundReady()`、`overlayHint()`、`overlayManual()`（两处）、`sha1Block(fingerprint, packageName)`、`sha1Copied()`。六处调用点改为委托，`MainActivity` 9,320 → 9,319 行；既有 `MainActivityAuxProvidersBindStructureTest` 两处断言改为委托；新增 `SystemPanelTextTest` 6 个行为用例与 `SystemPanelTextStructureTest` 2 个结构用例；公开树 429 类 / 2,850 → 431 类 / 2,858，0 失败。

### 4.67 第 415 轮：提示音选择与试听文案收进 `SoundLabelText`

`MainActivity` 的群聊/单聊提示音选择标题、铃音已设置、工作音效选择标题、工作音效已设置与两处试听提示共六处收进已有 `SoundLabelText`：`pickerTitle(group)`、`ringtoneSet(name)`、`workToneTitle(eventName)`、`workToneSet(eventName, toneLabel)`、`preview(toneName)`（两处）。六处调用点改为委托，`MainActivity` 行数保持 9,319；新增 `SoundPickerTextTest` 7 个行为用例与 `SoundPickerTextStructureTest` 2 个结构用例；公开树 431 类 / 2,858 → 433 类 / 2,867，0 失败。

### 4.68 第 416 轮：辅助模型配置与任务模型提示外提到 `ModelConfigText`

`MainActivity` 的蒸馏/压缩/记忆整理模型保存确认、服务商空模型提示与任务将使用模型提示共五处收进 `ModelConfigText`：`personaSaved()`、`compactSaved()`、`memorySaved()`、`noModelsHint()`、`taskWillUse(model)`。五处调用点改为委托，`MainActivity` 行数保持 9,319；既有 `MainActivityTaskModelPickerStructureTest` 两处断言改为委托；新增 `ModelConfigTextTest` 6 个行为用例与 `ModelConfigTextStructureTest` 2 个结构用例；公开树 433 类 / 2,867 → 435 类 / 2,875，0 失败。

### 4.69 第 417 轮：破坏性操作确认文案外提到 `DestructiveConfirmText`

`MainActivity` 的清空数据、清除声纹、清除人格档案三组确认弹窗标题/正文/确认按钮与清空完成提示共十处收进 `DestructiveConfirmText`：`clearAllTitle()`、`clearAllBody()`、`clearAllButton()`、`clearedAll()`、`voiceprintClearTitle()`、`voiceprintClearBody()`（保留 `\n\n` 分段）、`personaClearTitle()`、`personaClearBody()`、`clearButton()`（声纹与人格两处共用）。十处调用点改为委托，`MainActivity` 9,319 → 9,321 行；新增 `DestructiveConfirmTextTest` 9 个行为用例与 `DestructiveConfirmTextStructureTest` 2 个结构用例；公开树 435 类 / 2,875 → 437 类 / 2,886，0 失败。

### 4.70 第 418 轮：外部动作失败提示外提到 `ExternalActionText`

`MainActivity` 的打开应用失败、无拨号权限改走拨号盘、拨号失败、网页无地址与网页打开失败共五处收进 `ExternalActionText`：`appOpenFailed(message)`、`dialPermissionMissing()`、`dialFailed(message)`、`webUrlMissing()`、`webOpenFailed(message)`。五处调用点改为委托，`MainActivity` 行数保持 9,321；新增 `ExternalActionTextTest` 7 个行为用例与 `ExternalActionTextStructureTest` 2 个结构用例；公开树 437 类 / 2,886 → 439 类 / 2,895，0 失败。

### 4.71 第 419 轮：点击录制文案外提到 `TapRecordingText`

`MainActivity` 的清空重录确认（标题/正文/按钮）、录制结束两态、结束 toast、录制层打开失败两态与挂载失败共九处收进 `TapRecordingText`：`clearTitle()`、`clearBody(count)`、`clearButton()`、`alreadyStopped()`、`notRecording()`、`stoppedToast(count)`、`overlayOpenFailed(detail)`、`overlayNotReady()`、`overlayNotAttached()`。九处调用点改为委托，`MainActivity` 9,321 → 9,320 行；既有 `MainActivityTapRecorderListenerStructureTest` 两处断言改为委托；新增 `TapRecordingTextTest` 12 个行为用例与 `TapRecordingTextStructureTest` 2 个结构用例；公开树 439 类 / 2,895 → 441 类 / 2,909，0 失败。

### 4.72 第 420 轮：电脑任务文案外提到 `DshTaskText`

`MainActivity.sendDshTaskInternal` 的未配对/连接已关闭/空任务/无有效对话/电脑端未连接/发送瞬间断开（本地失败原因）/失败回复/投递成功共八处收进 `DshTaskText`：`notPaired()`、`disabled()`、`emptyTask()`、`noConversation()`、`disconnected(stateLabel)`、`droppedLocally()`、`droppedReply()`、`delivered(requestId)`。八处调用点改为委托，`MainActivity` 9,320 → 9,318 行；新增 `DshTaskTextTest` 10 个行为用例与 `DshTaskTextStructureTest` 2 个结构用例；公开树 441 类 / 2,909 → 443 类 / 2,921，0 失败。

### 4.73 第 421 轮：文档导入状态并入 `ImportStatusText`

把文档多选导入与发送前的四处提示收进已有 `ImportStatusText`：`noneSelected()`、`importing(count)`、`docTruncated(loaded, raw)`、`docComplete(raw)`。前者用于文件选择器返回空列表，后三者用于多文件导入计数与单文档「超出部分未载入」/「完整导入」摘要。`MainActivity` 行数保持 9,318；既有 `MainActivityDocImportStructureTest` 两条语句列表断言与 `ImportStatusTextStructureTest` 同步改为委托；`ImportStatusTextTest` 新增 5 个行为用例；公开树 443 类 / 2,921 → 2,926 用例，0 失败。

### 4.74 第 422 轮：附件选择器文案外提到 `AttachPickerText`

把附件选择器的标题、三项标签与三条说明收进 `AttachPickerText`：`title()`、`camera()`、`gallery()`、`file()`、`cameraHint()`、`galleryHint()`、`fileHint()`，另加 `labels()` / `hints()` 两个按固定顺序返回新数组的入口。空格子选择器改用 `title()` + `labels()` + `hints()`，图片浮层三个按钮改用 `camera()` / `gallery()` / `file()`，两处重复的标签字面量归并为一处。`MainActivity` 行数保持 9,318；新增 `AttachPickerTextTest` 10 个行为用例与 `AttachPickerTextStructureTest` 2 个结构用例；公开树 443 类 / 2,926 → 445 类 / 2,938，0 失败。

### 4.75 第 423 轮：发送按钮三态描述外提到 `SendButtonMode`

把发送按钮三态的无障碍描述与「更多」图标旋转角收进 `SendButtonMode`：`pauseDescription()`、`sendDescription()`、`moreDescription()`、`moreRotation(plusPanelOpen)`（展开 45°、收起 0°）。`updateSendButtonMode` 的图标的字形、字号与背景资源仍留在 Activity，只把纯文案与角度计算交给 helper。`MainActivity` 行数保持 9,318；新增 `SendButtonModeTest` 5 个行为用例与 `SendButtonModeStructureTest` 2 个结构用例；公开树 445 类 / 2,938 → 447 类 / 2,945，0 失败。

### 4.76 第 424 轮：服务商/模型选择簇文案外提到 `TaskModelPickerText`

把任务级模型选择、助手服务商选择与子智能体服务商选择的文案收进 `TaskModelPickerText`：任务侧 `notConfiguredTitle()` / `notConfiguredBody()` / `providerPickerTitle()` / `followGlobal()` / `followGlobalSubtitle()` / `modelPickerTitle(providerName)` / `noProviderTitle()` / `noProviderBody()` / `addProviderButton()` / `missingModelsHint()`，助手与子智能体侧 `providerModelPickerBody()` / `providerMissingModels()` / `subagentNotConfiguredTitle()` / `subagentNotConfiguredBody()` / `subagentProviderPickerTitle()` / `subagentMissingModels()`，共用 `acknowledgeButton()`。`MainActivity` 十三处调用点改为委托，9,318 → 9,313 行；既有 `MainActivityTaskModelPickerStructureTest` 的语句列表与三处断言同步改为委托；新增 `TaskModelPickerTextTest` 18 个行为用例与 `TaskModelPickerTextStructureTest` 2 个结构用例；公开树 447 类 / 2,945 → 449 类 / 2,965，0 失败。

### 4.77 第 425 轮：模型按钮标签外提到 `ModelButtonText`

把 `bindModelButton` 的标签判定收进 `ModelButtonText.label(modelName)`：null / 空串 / 纯空白显示「选择模型  ▾」，有模型名时先 `trim()` 再追加两空格与 `▾`；全角空格按 `String.trim()` 语义不剥（保留原行为）。`MainActivity` 行数保持 9,313；新增 `ModelButtonTextTest` 8 个行为用例与 `ModelButtonTextStructureTest` 2 个结构用例；公开树 449 类 / 2,965 → 451 类 / 2,975，0 失败。

### 4.78 第 426 轮：登录账号管理行外提到 `LoginMgmtText`

把 `refreshLoginMgmtRow` 的两态文案收进 `LoginMgmtText.row(savedCount)`：0 条显示「🔑 已记住的登录账号：还没有」，其余显示「🔑 已记住的登录账号（N）」（负值按原样拼出，不新增夹取）。`MainActivity` 9,313 → 9,312 行；新增 `LoginMgmtTextTest` 5 个行为用例与 `LoginMgmtTextStructureTest` 2 个结构用例；公开树 451 类 / 2,975 → 453 类 / 2,982，0 失败。

### 4.79 第 427 轮：通知通道关闭警告并入 `SoundLabelText`

把提示音按钮后追加的「　⚠️ 系统已关闭该通知」收进已有 `SoundLabelText`：`channelBlocked()` 给出带全角前导空格的警告串，`blockedSuffix(blocked)` 在通道被系统关闭时返回它、否则返回空串。`refreshToneButtons` 两处三元改为 `blockedSuffix(ChatNotifier.isChannelBlocked(...))`，行数保持 9,312；`SoundLabelTextTest` 新增 3 个行为用例，`SoundLabelTextStructureTest` 补充两条委托断言与字面量反向断言；公开树 453 类 / 2,982 → 2,985 用例，0 失败。

### 4.80 第 428 轮：页头与面板标题并入 `NavigationText`

把页头/返回标题收进已有 `NavigationText`：`homeTitle()`、`settingsTitle()`、`tabTitle(tab)`（0 → 首页，其余 → 设置）、`docsLibraryTitle()`、`memoryLibraryTitle()`、`galleryTitle()`。`switchTab` 的页头与返回标题、文档库/记忆库/画廊三个面板的页头共五处改为委托；`MainActivity` 行数保持 9,312；`NavigationTextTest` 新增 8 个行为用例，`NavigationTextStructureTest` 补充五条委托断言与字面量反向断言；公开树 453 类 / 2,985 → 2,993 用例，0 失败。

### 4.81 第 429 轮：电脑 RPC 错误文案并入 `DshTaskText`

把 `dshRpc` / `dshRpcSync` 的四处连接与 RPC 错误收进已有 `DshTaskText`：`rpcDisconnected()`、`rpcMainThread()`、`rpcTimeout()`、`rpcFailed()`。回调断连、主线程禁用、18 秒超时与「电脑端返回失败」兜底均改为委托；`MainActivity` 行数保持 9,312；`DshTaskTextTest` 新增 4 个行为用例，`DshTaskTextStructureTest` 补充四条委托断言与字面量反向断言；公开树 453 类 / 2,993 → 2,997 用例，0 失败。

### 4.82 第 430 轮：悬浮窗授权确认并入 `SystemPanelText`

把后台运行悬浮窗确认弹窗收进已有 `SystemPanelText`：`overlayConfirmTitle()`（开启后台运行）、`overlayConfirmBody()`（需要先允许「显示在其他应用上层」。）、`overlayConfirmButton()`（去开启）。`setupFloatBallAndBackground` 的 `StyledDialog.confirm` 三处文案改为委托，`MainActivity` 9,312 → 9,313 行；`SystemPanelTextTest` 新增 3 个行为用例，`SystemPanelTextStructureTest` 补充三条委托断言与字面量反向断言；公开树 453 类 / 2,997 → 3,000 用例，0 失败。

### 4.83 第 431 轮：设置页折叠段标题外提到 `SettingsSectionText`

把设置页五个折叠段标题（开关 / 模型与 API / 参数 / 自我蒸馏 / 声纹）、基础功能整段隐藏的首尾段名（搜索 API 地址（可选） / 🌀 后台运行）以及两处重复的段标题数组收进 `SettingsSectionText`：7 个单值入口 + `sections()`（标题与容器键配对）+ `titles()`（标题数组）。`initCollapseSections` 与 `collectTabletSettingsParts` 两处数组、`hideSection` 首尾段名共三处改为委托，重复的五段标题归并为一处；`MainActivity` 行数保持 9,313；`SettingsSectionTextTest` 9 个行为用例、`SettingsSectionTextStructureTest` 2 个结构用例；公开树 453 类 / 3,000 → 455 类 / 3,011，0 失败。

### 4.84 第 432 轮：自动蒸馏开关提示并入 `PersonaActionText`

把人格自动蒸馏开关的两态 toast 收进已有 `PersonaActionText`：`autoDistill(enabled)`（已开启 / 已关闭自动蒸馏）。`bindPersonaControls` 的开关监听改为委托，`MainActivity` 行数保持 9,313；`PersonaActionTextTest` 新增 2 个行为用例，`PersonaActionTextStructureTest` 补充一条委托断言与两条字面量反向断言；公开树 455 类 / 3,011 → 3,013 用例，0 失败。

### 4.85 第 433 轮：思考档位文案外提到 `ThinkLevelText`

把辅助模型「思考档位」的按钮、选择器标题与生效 toast 收进 `ThinkLevelText`：`button(levelName)`（🧠 思考档位）、`pickerTitle(label)`（label · 思考档位）、`applied(label, levelName)`（…（已生效）），以及三个区块名 `personaLabel()` / `compactLabel()` / `memoryLabel()`（蒸馏 / 压缩 / 记忆整理）。`bindAuxThinkButton` 的三处文案与三处调用点改为委托，`MainActivity` 行数保持 9,313；新增 `ThinkLevelTextTest` 7 个行为用例与 `ThinkLevelTextStructureTest` 2 个结构用例；公开树 455 类 / 3,013 → 457 类 / 3,022，0 失败。

### 4.86 第 434 轮：文档区剩余提示并入 `ImportStatusText`

把文档区两处剩余字面量收进已有 `ImportStatusText`：`cannotOpenFile()`（无法打开文件）与 `unnamedDocument()`（未命名文档）。`handleDocSendResult` 的流空异常与 `queryDisplayName` 的显示名兜底改为委托，`MainActivity` 行数保持 9,313；`ImportStatusTextTest` 新增 2 个行为用例，`ImportStatusTextStructureTest` 补充两条委托断言与两条字面量反向断言；公开树 457 类 / 3,022 → 3,024 用例，0 失败。

### 4.87 第 435 轮：对话运行状态行并入 `ChatRunText`

把 `MainActivity` 里 15 处 `setLiveStatus(...)` 的运行状态行收进已有 `ChatRunText`：文档分析、生成中、看图/整理/识别图片、加载记忆与上下文、流式降级、限流重试/降级、请求失败（保留错误串）、暂停无内容（同时用于失败兜底回复）。全部是纯文案与纯拼接，无 Android 依赖，可 JVM 直接断言；`MainActivity` 行数保持 9,313。`ChatRunTextTest` 新增 12 个行为用例（含 `null` 错误串原样拼出 `null`），`ChatRunTextStructureTest` 补充 15 条委托/计数断言与 9 条字面量反向断言；公开树 457 类 / 3,024 → 3,036 用例，0 失败。

### 4.88 第 436 轮：后台运行提示并入 `BackgroundRunText`

把后台运行期的 6 处日志文案收进新 `BackgroundRunText`：唤醒锁申请成功/失败/释放、Activity 销毁后到达的后台任务丢弃、语音模型预热完成（带耗时毫秒）/失败（带 Throwable 原样串）。`MainActivity` 行数保持 9,313；新增 `BackgroundRunTextTest`（8 个行为用例，含 `null` 原样拼出）与 `BackgroundRunTextStructureTest`（2 个结构守卫，含 6 条字面量反向断言），公开树 457 → 459 个测试类、3,036 → 3,046 用例，0 失败。

### 4.89 第 437 轮：图片识别日志并入 `ChatRunText`

把图片链路的 5 处日志文案收进已有 `ChatRunText`：读图失败、主模型直传图片（带 b64 长度或 `null`）、辅助视觉模型 describeImage（同）、主模型识图失败回退辅助视觉模型、回退也失败。`MainActivity` 行数保持 9,313；`ChatRunTextTest` 新增 9 个行为用例（含 `null` 原样拼出），`ChatRunTextStructureTest` 补充 5 条委托断言、5 条字面量反向断言与 5 条 helper 方法断言；公开树 459 类 / 3,046 → 3,055 用例，0 失败。

### 4.90 第 438 轮：流式失败/限流文案并入 `StreamRunText`

把流式请求链路的 6 处诊断文案（5 种消息）收进新 `StreamRunText`：请求失败、用户暂停丢弃、限流 3 秒后重试、限流等待期间暂停、重试仍失败降级非流式。`MainActivity` 行数保持 9,313；新增 `StreamRunTextTest`（8 个行为用例，含空串与 `null`）与 `StreamRunTextStructureTest`（2 个结构守卫，含 5 条字面量反向断言），公开树 459 → 461 个测试类、3,055 → 3,065 用例，0 失败。

### 4.91 第 439 轮：设置页诊断文案并入 `SettingsLogText`

把设置页初始化、密钥打码、高德 SHA1 与分区隐藏的 7 处日志收进新 `SettingsLogText`，其中分区隐藏带标题与子节点区间格式化。`MainActivity` 行数保持 9,313；新增 `SettingsLogTextTest`（10 个行为用例，含 `null` 与区间格式）与 `SettingsLogTextStructureTest`（2 个结构守卫，含 7 条字面量反向断言），并同步 `MainActivityAuxProvidersBindStructureTest` 的两条锁定行；公开树 461 → 463 个测试类、3,065 → 3,077 用例，0 失败。

### 4.92 第 440 轮：通知与系统岛降级文案并入 `IslandLogText`

把单聊提醒失败、系统岛不可用回退应用内岛、退后台开桌面常驻失败、通话岛开关失败、回前台关桌面常驻失败 5 处日志收进新 `IslandLogText`。`MainActivity` 行数保持 9,313；新增 `IslandLogTextTest`（6 个行为用例，含 `null`）与 `IslandLogTextStructureTest`（2 个结构守卫，含 5 条字面量反向断言），公开树 463 → 465 个测试类、3,077 → 3,085 用例，0 失败。

### 4.93 第 441 轮：维护与睡眠整理文案并入 `MaintenanceLogText`

把一次性数据维护与睡眠整理的 10 处日志收进新 `MaintenanceLogText`：误归档恢复、搜索上限抬升、群聊角色开联网、孤儿数据清理、睡眠归档，各有成功计数与失败消息两种形态。`MainActivity` 行数保持 9,313；新增 `MaintenanceLogTextTest`（12 个行为用例，含计数格式与 `null`）与 `MaintenanceLogTextStructureTest`（2 个结构守卫，含 10 条字面量反向断言），公开树 465 → 467 个测试类、3,085 → 3,099 用例，0 失败。

### 4.94 第 442 轮：向量退化文案并入 `EmbeddingLogText`

把主对话侧的 3 处向量退化日志收进新 `EmbeddingLogText`：知识库分片算向量失败、记忆检索查询向量失败、知识库检索查询向量失败。`data/DocKnowledgeWriter` 里自有的两条同类日志保持原样（结构测试继续锁定它）；`MainActivity` 行数保持 9,313。新增 `EmbeddingLogTextTest`（6 个行为用例，含 `null`）与 `EmbeddingLogTextStructureTest`（2 个结构守卫，含 3 条字面量反向断言与 data 层归属断言），并同步 `MainActivityDocImportStructureTest`、`MainActivityMemoryContentsStructureTest` 的锁定行；公开树 467 → 469 个测试类、3,099 → 3,107 用例，0 失败。

### 4.95 第 443 轮：外部能力诊断文案并入 `FeatureLogText`

把助手面板拉起失败/拉起耗时、通用操作超时、打开网页失败、高德初始化失败 5 处日志收进新 `FeatureLogText`；超时消息保留 `what + ms` 的原格式。`MainActivity` 行数保持 9,313；新增 `FeatureLogTextTest`（7 个行为用例，含毫秒格式与 `null`）与 `FeatureLogTextStructureTest`（2 个结构守卫，含 5 条字面量反向断言），公开树 469 → 471 个测试类、3,107 → 3,116 用例，0 失败。

### 4.96 第 444 轮：平台辅助功能文案并入 `PlatformLogText`

把点击脚本（主线程跳过、确认框失败、清点结果）、感知树、导出（MediaStore 与直接写）、平板设置还原/两列布局、顶部公告共 9 处日志收进新 `PlatformLogText`；`groupchat/GmLocalFiles` 自有的两条导出日志保持原样。`MainActivity` 行数保持 9,313；新增 `PlatformLogTextTest`（11 个行为用例，含多段格式化与 `null`）与 `PlatformLogTextStructureTest`（2 个结构守卫，含 9 条字面量反向断言与群聊数据层归属断言），公开树 471 → 473 个测试类、3,116 → 3,129 用例，0 失败。

### 4.97 第 445 轮：记忆入库公告并入 `MemoryScanText`

把记忆整理器回调的两态公告收进已有 `MemoryScanText.storeBanner(added, updated)`：有更新时「已记住 N 条、更新 M 条」，否则「已记住 N 条」。`bindMemoryStoreBanner` 的整段三元收成一行委托，`MainActivity` 9,313 → 9,311；`MemoryScanTextTest` 新增 3 个行为用例（含负更新数按 0 处理），结构测试补委托、反向与 helper 断言；公开树 473 类 / 3,129 → 3,132 用例，0 失败。

### 4.98 第 446 轮：零散反馈文案回到既有 helper

把 4 处零散反馈文案并入既有 helper：`AiErrorText.localDemoFallback(failure)`（云端失败改用本地演示回复）、`IslandStatusText.navigation(status)`（导航状态）、`IslandStatusText.processing()`（原先只藏在 `normalize` 里的兜底串，现公开复用）、`VoiceprintText.retry(reason)`（声纹失败重试）。`MainActivity` 保持 9,311；新增 `FeedbackTextStructureTest`（2 个结构守卫，覆盖 4 条委托与 4 条反向断言），三个既有行为测试各补用例（共 7 个），公开树 473 → 474 个测试类、3,132 → 3,141 用例，0 失败。

### 4.99 第 447 轮：声纹结果文案并入 `VoiceprintText`

把声纹采集/比较的 5 处结果文案收进已有 `VoiceprintText`：分析超时、处理失败、匹配结论（百分比 + 主人/低于阈值，阈值格式化沿用默认 Locale）、听不到说话声、没录到有效声音。`reportVrMatch` 的两行拼接收成一行委托，`MainActivity` 保持 9,311；`VoiceprintTextTest` 新增 7 个行为用例（含主人/陌生人两态与 `null`），结构测试补 5 条委托与 5 条反向断言，`MainActivityVadCallbackStructureTest` 同步 4 处锁定行；公开树 474 类 / 3,141 → 3,148 用例，0 失败。

### 4.100 第 448 轮：工具回复、权限标签与页面名外提

把 MainActivity 剩余的三类主文案簇收口：新建 `ToolReplyText`（未知 action/未知工具、应用歧义、应用未找到、正在打开、主对话无笔记、记忆库助手专属 7 法）、新建 `PermissionText`（位置/运动/短信/联系人/日历/通话记录 6 个授权标签），并把 `PhoneAwareness.noteInAppStep` 的页面名与 tab 名并入已有 `NavigationText`（感知树/设置页/对话页/打开网页/主动式助手）。`MainActivity` 9311 → 9310；新增 4 个测试类（`ToolReplyTextTest`、`PermissionTextTest` 与两个结构守卫）并扩充 `NavigationTextTest`，公开树 474 → 478 个测试类、3,148 → 3,171 用例，0 失败。

### 4.101 第 449 轮：引导与降级提示并入 `GuideText`

把 MainActivity 剩余 6 处引导/降级提示收进新 `GuideText`：SHA1 读取失败提示、系统提示生成预览失败、子智能体不存在（列出可用名）、子智能体 JSON 兜底、统计失败、电池耗电管理手动引导。`MainActivity` 保持 9,310；新增 `GuideTextTest`（8 个行为用例，含 `null`）与 `GuideTextStructureTest`（2 个结构守卫，含 6 条字面量反向断言），公开树 478 → 480 个测试类、3,171 → 3,181 用例，0 失败。

### 4.102 第 450 轮：删除按钮、文档提示与模型选择残留收口

把最后一组高频零散文案并回既有 helper：`DestructiveConfirmText.deleteButton()`（3 处删除确认）、`ImportStatusText.documentLabel/imageLabel/photoLabel/uploadedDocBlock`（文档/图片/照片标签、上传文档包裹、知识库标题兜底）、`SoundLabelText.silent/eventRowSkipped`（静音与音效行不足日志）、`TaskModelPickerText.goAddProviderButton`、`ProviderChoiceText.plainSubtitle/genericName/defaultCurrent`、`ModelLabel.unknownModel`。`MainActivity` 保持 9,310；6 个既有行为/结构测试各补断言，共 +13 用例，公开树 480 类 / 3,181 → 3,194 用例，0 失败。

### 4.103 第 451 轮：系统提示词、群聊导出与上下文用量收口

把 `MainActivity` 最后一批中文拼装搬进 core：默认人格提示词与自述档案在 `SystemPromptText`，实体/知识检索结果块在 `ContextBlockText`，上下文用量面板在 `ContextUsageText`（数字仍走 `Fmt.num`），群聊导出的角色标签/分段标题/成员兜底在 `GmExportText`；点击录制标签、打字通道外壳、搜索池状态与声纹超时分别回到 `TapRecordingText`、`ImeChannelText`、`SettingsFeedbackText`、`VoiceprintText`。`MainActivity` 9,310 → 9,304；新增 `ContextBlockTextTest` / `GmExportTextTest` / `ContextUsageTextTest` / `TailTextStructureTest` 4 个测试类并给 5 个既有行为测试补例，公开树 480 → 484 类、3,194 → 3,219 用例，0 失败。

### 4.104 第 452 轮：记忆库单块拼装收进 MemoryStoreBlock

把 `MainActivity.buildStoreBlock` 的置顶优先/显示分降序排序、预算取舍、`【标题】[已用/预算 tokens used, N entries]` 标题与 `(none yet)` 空态搬到 `core/MemoryStoreBlock`：条目以 id/正文/置顶/显示分/预计算 token 传入，返回文本与本次注入的 id 列表；Activity 只负责取库、算分与 token、把 id 交回 `lastInjectedMemoryIds`。`MainActivity` 9,304 → 9,292；新增 `MemoryStoreBlockTest`（8 例）与 `MemoryStoreBlockStructureTest`（2 例），公开树 484 → 486 类、3,219 → 3,229 用例，0 失败；Checkstyle 5,115 → 5,096（新文件 0 违规）。

### 4.105 第 453 轮：群聊三条全局纪律收进 GmGlobalRules

把 `GroupChatManager` 里三条整段提示词常量——开发全流程 `DEV`（985 字）、场景模板 `SCENE`（244 字）、个人班底 `PERSONAL`（448 字）——搬到 `groupchat/GmGlobalRules`；建群（`GmRoomFactory`）与房间参数页重置（`GmRoomSettingsPanel`）改为引用新所有者，3 个既有结构断言同步。`GroupChatManager` 4,392 → 4,370；新增 `GmGlobalRulesTest`（4 例，含三段 SHA-256 快照）与 `GmGlobalRulesStructureTest`（3 例），公开树 486 → 488 类、3,229 → 3,236 用例，0 失败；Checkstyle 5,096 → 5,095（新文件 0 违规）。

### 4.106 第 454 轮：成员工具回复与管理员通知文案收口

把 `AiClient` 五个成员工具 handler 的 13 条 JSON 回复与 3 条纯错误文案搬到 `ai/GmToolReplies`（拉人 5、提问 3、收敛 2、沉默 1、反馈 3、联网 2），handler 只保留参数清洗、上限判定与状态变更；同时给 `GmAdminNotices` 补 `orderReviewFallback` / `orderReviewMessage` / `alertPreview` / `adminAlertTitle` / `adminAlertOpenHint`，顺序评估与失败接管两处通知共用 80 字预览与标题。`AiClient` 2,948 → 2,944，`GroupChatManager` 保持 4,370；新增 `GmToolRepliesTest`（7 例）与 `GmToolRepliesStructureTest`（2 例）、`GmAdminNoticesTest` +3 例，公开树 488 → 490 类、3,236 → 3,248 用例，0 失败；Checkstyle 保持 5,095（新文件 0 违规）。

### 4.107 第 455 轮：响应解析与流式错误文案收进 AiResponseErrors

把 `AiClient` 里重复的响应失败文案统一搬到 `ai/AiResponseErrors`：缺 `choices` / `message`（4 处各 1 个方法）、文档与蒸馏空正文、`HTTP code + snippet`、401/403 鉴权说明、上游错误前缀与「输入超长 / 临时故障」建议。`throwIfDocStreamError` 只剩一行委托，原私有 `docStreamErrorAdvice` 删除；`AiClient` 2,944 → 2,927。同步三份既有结构测试（文档/人格蒸馏/群聊流式）为断言委托；新增 `AiResponseErrorsTest`（6 例）与 `AiResponseErrorsStructureTest`（2 例），并移除已被新类覆盖的内联建议测试。公开树 490 → 492 类、3,248 → 3,255 用例，0 失败；Checkstyle 保持 5,095（新文件 0 违规）。

### 4.108 第 456 轮：流式诊断日志与假完成自纠提示收口

把 `AiClient` 的 VC_SDIAG 四条诊断日志搬到 `ai/StreamDiagText`：首增量、轮末汇总（迭代/用时/思考与正文增量/首末条/跨度/单条最大/正文总长）、「增量过少」与「增量挤在 300ms 内」两种非真流式告警，`AiClient` 2,927 → 2,921。把假完成复检给管理员的自纠提示搬到 `GmPhantomClaim.repairPrompt(what)`，`GroupChatManager` 4,370 → 4,367。新增 `StreamDiagTextTest`（5 例）、`StreamDiagTextStructureTest`（2 例）与 `GmPhantomClaimStructureTest`（2 例），`GmPhantomClaimTest` +1 例；公开树 492 → 495 类、3,255 → 3,265 用例，0 失败；Checkstyle 保持 5,095（新文件 0 违规）。

### 4.109 第 457 轮：TaskPanel 的频率/星期/时间摘要收口

把 `ui/TaskPanel` 的频率、星期、时间摘要与字段标签搬到 `core/TaskScheduleText`：`frequencyNames` / `frequencyButton` / `frequencyPickerTitle`、`weekdayNames` / `weekdayButton`、`scheduleText`（只执行一次的日期、每天的 HH:mm、每周 X 的 HH:mm，均按原范围夹取星期与频率）、小时/分钟/延时六条字段标签。`TaskPanel` 1,362 → 1,354；新增 `TaskScheduleTextTest`（6 例）与 `TaskScheduleTextStructureTest`（2 例），公开树 495 → 497 类、3,265 → 3,273 用例，0 失败；Checkstyle 5,095 → 5,093（新文件 0 违规）。

### 4.110 第 458 轮：MemoryPanel 卡片与筛选文案收口

把 `ui/MemoryPanel` 的卡片元信息、侧别标签、筛选菜单与十维说明搬到 `core/MemoryPanelText`：`archivedTitle` / `archivedMeta` / `cardMeta`、`assistantStoreTag` / `selfStoreTag` / `userStoreTag`、记忆与助手两套筛选 `items`/`subs`、`userDimHint`（十维 + 兜底）与两个筛选标题。`MemoryPanel` 817 → 784；同步归档卡片结构测试为断言委托；新增 `MemoryPanelTextTest`（6 例）与 `MemoryPanelTextStructureTest`（2 例），公开树 497 → 499 类、3,273 → 3,281 用例，0 失败；Checkstyle 5,093 → 5,077（新文件 0 违规）。

### 4.111 第 459 轮：管理员异常与接管失败文案收口

把 `GroupChatManager` 的管理员回合异常、生成循环核验、接管核验与接管分析失败四段文案搬到 `groupchat/GmAdminFailureText`：`turnFailed` / `phantomReviewed` / `takeoverReviewed` / `takeoverAnalysisFailed`（异常串为 null 时回落「未知错误」）。`GroupChatManager` 4,367 → 4,366；新增 `GmAdminFailureTextTest`（5 例）与 `GmAdminFailureTextStructureTest`（2 例），公开树 499 → 501 类、3,281 → 3,288 用例，0 失败；Checkstyle 保持 5,077（新文件 0 违规）。

### 4.112 第 460 轮：TaskPanel 时间选择器与起止标签收口

扩展 `core/TaskScheduleText`：`hourItems`（24 项「00 点…23 点」）、`minuteItems`（12 项「00 分…55 分」，5 分钟步长）、`hourPickerTitle` / `minutePickerTitle` 与 `startLabel` / `startHint` / `endLabel` / `endHint` / `daysLabel`。`TaskPanel` 新增 9 处委托（共 21 处），1,354 → 1,356；`TaskScheduleTextTest` +4 例并同步结构测试，公开树 501 类不变、3,288 → 3,292 用例，0 失败；Checkstyle 5,077 → 5,075（扩展文件 0 新增）。

### 4.113 第 461 轮：自动回复开关与权限提示收口

把 `ui/TaskPanel` 的自动回复开关 toast、触发记录、权限状态与权限弹窗四类共 10 处文案搬到 `core/AutoReplyText`：`enabledToast` / `disabledToast` / `neverTriggered` / `lastTriggered`、`permissionsReady` / `missingPermissions`（两项都缺时用「、」连接）/ `permissionsAllGood` / `cannotEnableTitle`、`accessibilityListHint` / `accessibilitySettingsHint`。`TaskPanel` 1,356 → 1,351；新增 `AutoReplyTextTest`（8 例）与 `AutoReplyTextStructureTest`（2 例），公开树 501 → 503 类、3,292 → 3,302 用例，0 失败；Checkstyle 5,075 → 5,072（新文件 0 违规）。

### 4.114 第 462 轮：任务/时段表单标签与反馈收口

把 `ui/TaskPanel` 的任务与自动回复表单文案搬到 `core/TaskFormText`：任务名/提示词/时段名三组字段标签与示例、`atLeastOneDay`、`defaultRuleName`、`promptRequired`、`ruleCreated` / `created`、`saved`、两个空态、`followGlobal` 与模型/思考按钮标签。`TaskPanel` 27 处委托、1,351 → 1,352；新增 `TaskFormTextTest`（8 例）与 `TaskFormTextStructureTest`（2 例），并同步 `TaskPanelEditorAndSaveStructureTest`、`TaskPanelAutoReplyCardStructureTest` 的锁定行；公开树 503 → 505 类、3,302 → 3,312 用例，0 失败；Checkstyle 保持 5,072（新文件 0 违规）。

### 4.115 第 463 轮：群聊标题与成员名兜底统一

`groupchat/GmShellText` 新增 `memberName`（null →「成员」，空串保留）；`GroupChatManager` 的 9 处群聊标题回退与 4 处成员名回退统一改走 `GmShellText.roomTitle` / `memberName`（共 13 处），删除各处内联三元。`GroupChatManager` 保持 4,366；`GmShellTextTest` +1 例（共 11 例），`GmShellTextStructureTest` 补 `memberName` 与两条「不再内联回退」反向断言，并同步 `GroupChatManagerSpeakFailureStructureTest` 的标题回退锁定行；公开树 505 类不变、3,312 → 3,313 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.116 第 464 轮：自动回复卡片与管理页文案收口

扩展 `core/AutoReplyText`：`newManageLabel` / `newRuleButton`、`cardTitle` + `pausedSuffix`、`whenLine`、`deleteTitle` / `deleteBody`、`toggleLabel` / `toggleToast` / `taskToggleToast` 共 10 个入口。`TaskPanel` 的自动回复卡片标题/时段行/删除确认/暂停启用与总览页入口、任务卡片暂停后缀共 11 处改为委托（累计 21 处），1,352 → 1,353；`AutoReplyTextTest` +5 例（共 13 例），结构测试同步到 21 处委托并补卡片反向断言，`TaskPanelAutoReplyCardStructureTest` / `TaskPanelShowTaskManagerStructureTest` 的锁定行同步为断言委托；公开树 505 类不变、3,313 → 3,318 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.117 第 465 轮：定时任务卡片文案收口

新增 `core/TaskCardText`：`titleFallback` / `title`（空标题回退「定时任务」+ 暂停后缀）、`promptLine`、`statusLine`（执行次数/连续失败/仅重要提醒）、`modelLine` + `thinkLevelName`（空模型回退「全局模型」、思考档位夹取）、`deleteTitle` / `deleteBody`。`TaskPanel` 的定时任务卡片 6 处改为委托，1,353 → 1,344；`AutoReplyText` 在面板里的引用随之 21 → 20（暂停后缀改由 `TaskCardText.title` 内部复用）；新增 `TaskCardTextTest`（6 例）与 `TaskCardTextStructureTest`（2 例），公开树 505 → 507 类、3,318 → 3,326 用例，0 失败；Checkstyle 保持 5,072（新文件 0 违规）。

### 4.118 第 466 轮：自动回复时段编辑与失效提示收口

扩展 `core/AutoReplyText` 11 个时段编辑入口：`weekdayButton` / `weekdayPickerTitle` / `thinkPickerTitle`、`quickClear` / `quickEveryDay` / `quickWorkday`、`startDisplay` / `endDisplay`、`previewLine`、`blockedTitle` / `blockedBody`（缺失权限提示为 null 时只留空行）。`TaskPanel` 11 处改为委托（累计 31 处），1,344 → 1,342；`AutoReplyTextTest` +5 例（共 18 例），结构测试同步到 31 处委托并补 11 条反向断言；公开树 507 类不变、3,326 → 3,331 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.119 第 467 轮：任务总览入口与卡片下次时间收口

`core/TaskFormText` 新增 `typeAutoReply` / `typeScheduledTask` / `importantOnlySwitch` / `notifySwitch`；`core/TaskCardText` 新增 `nextSuffix`。`TaskPanel` 的两种入口、两个开关标签与卡片「下次」后缀共 5 处改为委托（TaskFormText 31 处、TaskCardText 7 处），1,342 → 1,343；`TaskFormTextTest` / `TaskCardTextTest` 各 +1 例，结构测试同步并补反向断言，`TaskPanelShowTaskManagerStructureTest` 两条语句锁定行同步；公开树 507 类不变、3,331 → 3,333 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.120 第 468 轮：反问交互落库标签收口

`groupchat/GmClarifyPrompt` 新增 `emptyReply`（「（没返回内容）」）、`mine`（「【我的反问】」+ 追问）、`response`（「【回应反问】」+ trim 后的回复）；`GroupChatManager` 3 处改为委托（累计 5 处），行数保持 4,366。新增 `GmClarifyPromptStructureTest`（2 例），`GmClarifyPromptTest` +2 例；公开树 507 → 508 类、3,333 → 3,337 用例，0 失败；Checkstyle 保持 5,072（新文件 0 违规）。

### 4.121 第 469 轮：群聊失败/反馈通知文案收口

新增 `groupchat/GmNotifyText`：`failureBody`（原因 + 换行 + 卡片提示）、`feedbackRole`（单条「反馈」/多条「等 N 条反馈」）、`feedbackBody`（首条 + 反馈入口提示）。`GroupChatManager` 3 处改为委托，行数保持 4,366；新增 `GmNotifyTextTest`（4 例）与 `GmNotifyTextStructureTest`（2 例），并同步 `GroupChatManagerSpeakFailureStructureTest` 的正文锁定行；公开树 508 → 510 类、3,337 → 3,343 用例，0 失败；Checkstyle 保持 5,072（新文件 0 违规）。

### 4.122 第 470 轮：工具调用错误文案收口

新增 `ai/ToolErrorText`：`unknown`（未知错误）、`executionFailedJson`（工具执行失败 JSON）、`truncatedSuffix`（…（已截断））、`badJsonExplanation`（参数不是合法 JSON + 原始分片）、`badJsonJson`（坏参数兜底 JSON）。`AiClient` 5 处改为委托，2,921 → 2,920；新增 `ToolErrorTextTest`（4 例）与 `ToolErrorTextStructureTest`（2 例），公开树 510 → 512 类、3,343 → 3,349 用例，0 失败；Checkstyle 保持 5,072（新文件 0 违规）。

### 4.123 第 471 轮：流式续写提示与空回复异常收口

`core/StreamRunText` 新增 `continueNotice`（「上一段被上游掐断了，正在接着写…（第 N 次）」）；`ai/AiResponseErrors` 新增 `emptyReply`（「接口返回了空内容」）。`AiClient` 2 处改为委托，2,920 → 2,919；`StreamRunTextTest` +1 例、`StreamRunTextStructureTest` +1 例并补 `AiClient` 委托检查，`AiResponseErrorsTest` 补 1 断言、结构测试计数 20 → 21；公开树 512 类不变、3,349 → 3,351 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.124 第 472 轮：截图链路诊断日志收口

新增 `ai/ImageLogText`：发现截图、读图失败、工具结果非 JSON、原生附图成功/失败、辅助视觉描述长度/失败共 7 个入口。`AiClient` 7 处改为委托，2,919 → 2,918；新增 `ImageLogTextTest`（6 例）与 `ImageLogTextStructureTest`（2 例），并同步 `AiClientToolImageInjectStructureTest` 的 7 条日志锁定行；公开树 512 → 514 类、3,351 → 3,359 用例，0 失败；Checkstyle 保持 5,072（新文件 0 违规）。

### 4.125 第 473 轮：基础信息注入的 JSON 兜底收口

`groupchat/GmAdminJson` 新增 `missingIdsError`（缺 ids 的完整 JSON 说明，含 `ids="3,7"` 与 `ids=""` 示例）、`applyBasicInfoError`（注入失败 JSON，null 原样拼成 "null"）、`appliedMessage`（注入成功后的「下一轮起…」说明）。`GroupChatManager` 3 处改为委托（累计 6 处），4,366 → 4,363；`GmAdminJsonTest` +3 例，结构测试同步；公开树 514 类不变、3,359 → 3,362 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.126 第 474 轮：运行期诊断日志收口

新增 `groupchat/GmRunLog`：唤醒锁申请/释放及其失败（`wakeAcquired`/`wakeAcquireFailed`/`wakeReleased`/`wakeReleaseFailed`）、讨论线程启动与异常退出（`threadStarted`/`threadDied`）、线程池快照（`poolStat`/`poolUnavailable`）。`GroupChatManager` 6 处 Log 调用与 `discussPoolStat` 改为委托，4,363 → 4,361；新增 `GmRunLogTest`（6 例）与 `GmRunLogStructureTest`（2 例），`GroupChatManagerStartDiscussionStructureTest` 同步改写；公开树 514 → 516 类、3,362 → 3,370 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.127 第 475 轮：回合级诊断日志并入 GmRunLog

`groupchat/GmRunLog` 扩充 9 个成员：调用失败异常文案 `apiFail`（null 回落「未知」）、生成循环的 `repeatDrift`/`repeatAdminReview`、工具失败族 `toolFailAnomaly`/`toolFailRetry`/`toolFailAdopted`、管理员决策 `adminApprovedRetry`/`takeoverExhausted`/`skipUnapproved`。`GroupChatManager` 9 处拼接改为委托（累计 17 处），4,361 → 4,356；`GmRunLogTest` +4 例、`GmRunLogStructureTest` 扩断言；公开树 516 类不变、3,370 → 3,374 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.128 第 476 轮：外围失败与假完成复检日志并入 GmRunLog

`groupchat/GmRunLog` 再扩 8 个成员：`archiveBackfillFailed`、`inquiryReminderFailed`、`assetsPromptMissing`、`phantomHit`、`phantomCheckFailed`、`failureNotifyFailed`、`feedbackNotifyFailed`、`endNotifyFailed`。`GroupChatManager` 8 处单行日志改为委托（累计 25 处），行数保持 4,356；`GmRunLogTest` +4 例、`GmRunLogStructureTest` 扩断言，`GroupChatManagerSpeakFailureStructureTest` 同步改写；公开树 516 类不变、3,374 → 3,377 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.129 第 477 轮：管理员子系统的失败日志并入 GmRunLog

`groupchat/GmRunLog` 再扩 8 个成员：`adminReadBasicInfoFailed`、`adminReadArchiveFailed`、`orderEvalFailed`、`repeatReviewFailed`、`takeoverEventFailed`、`failedRoleScanFailed`、`resumePointFailed`、`visionFailed`。`GroupChatManager` 8 处单行日志改为委托（累计 33 处），行数保持 4,356；`GmRunLogTest` +2 例、`GmRunLogStructureTest` 扩断言；公开树 516 类不变、3,377 → 3,379 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.130 第 478 轮：续跑与断点日志并入 GmRunLog

`groupchat/GmRunLog` 再扩 7 个成员：`minorityRestored`、`autoResumed`、`resumeAnchorRetry`、`forcedRestart`、`minorityActivated`、`breakpointInferred`、`breakpointResumed`。`GroupChatManager` 7 处拼接改为委托（累计 40 处），4,356 → 4,353；`GmRunLogTest` +3 例、`GmRunLogStructureTest` 扩断言，`GroupChatManagerStartDiscussionStructureTest` 同步改写；公开树 516 类不变、3,379 → 3,382 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.131 第 479 轮：流式截断与思考重试日志并入 StreamDiagText

`ai/StreamDiagText` 再扩 8 个成员：`pausedKept`、`maxTokensCut`、`truncated`（finish_reason 空回落「无」）、`streamBroke`、`reasoningRetry`/`reasoningProbe` 与群聊版 `groupReasoningRetry`/`groupReasoningProbe`。`AiClient` 8 处日志改为委托（该类 `StreamDiagText` 引用 4 → 12 处），2,918 → 2,912 行；`StreamDiagTextTest` +4 例、`StreamDiagTextStructureTest` 计数与清单同步，`AiClientChatWithToolsStreamStructureTest`、`AiClientStreamTurnStructureTest` 改写；公开树 516 类不变、3,382 → 3,386 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.132 第 480 轮：上游兼容降级与自我纠正文案收口

新增 `ai/UpstreamCompatText`：伪造工具行清理 `forgedLinesCleared`、无正文兜底 `noContentFallback`、撤工具重问失败 `retryWithoutToolsFailed`、stream_options 两处降级 `streamOptionsRejected`/`relayStreamOptionsRejected`、tools 降级 `toolsRejected`、只说不做提醒 `lazyNudge`、群聊退化重复 `groupRepeat`。`AiClient` 8 处改为委托，2,912 → 2,911；新增 `UpstreamCompatTextTest`（5 例）与 `UpstreamCompatTextStructureTest`（2 例）；公开树 516 → 518 类、3,386 → 3,393 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.133 第 481 轮：系统消息的角色名统一走 GmShellText

`groupchat/GmShellText` 新增 `systemRole()`；`GroupChatManager`（26 处）、`GmAdminToolHandler`（1 处）、`GmExportFlow`（1 处）共 28 处 `insertGmMessage` 的 `"系统"` 字面量改为委托，行数不变；`GmShellTextTest` +1 例、`GmShellTextStructureTest` 扩正向与反向断言；公开树 518 类不变、3,393 → 3,394 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.134 第 482 轮：群聊壳层与提示的剩余固定文案收口

`GmShellText` 新增 `selfRole`/`settingsTitle`/`hubTabs`；`GmDiscussionText` 新增 `inquiryTitle(round)`/`inquiryFallbackTitle`；`GmNotifyText` 新增 `doneTitle`。`GroupChatManager`（询问稿标题、结束通知、3 处「我」、默认标题、4 个页签）、`GmImageVision`、`GmQuestionBoard`、`GmInquiryPanel`、`GmMessageCard` 共 11 处改为委托，`GroupChatManager` 保持 4,353；`GmShellTextTest` +2、`GmDiscussionTextTest` +1、`GmNotifyTextTest` +1，`GmMessageCardInquiryCardStructureTest` 与 `GmShellTextStructureTest` 同步；公开树 518 类不变、3,394 → 3,398 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.135 第 483 轮：上下文上限注、专家兜底与导出日志收口

`GmContextText` 新增 `capNote(tokens)`（带前导空行的上下文上限说明）；`GmShellText` 新增 `expertFallback`（「某个专家」）与 `poolBudgetReason`（「预算超限移出」）；`GmRunLog` 新增 `bgTaskDiscarded`/`orderFeedbackDiscovered`/`speakFailed`（多字段请求失败日志）；`core/GmExportText` 新增 `docGenerated(id,title)`。`GroupChatManager` 10 处改为委托，4,353 → 4,351；`GmContextTextTest`/`GmShellTextTest`/`GmRunLogTest`/`GmExportTextTest` 各 +1 例，`GroupChatManagerSpeakFailureStructureTest` 同步；公开树 518 类不变、3,398 → 3,402 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.136 第 484 轮：删群确认、定稿与应用全部等固定文案收口

`core/DestructiveConfirmText` 新增 `cancelButton`/`deleteRoomTitle`/`deleteRoomBody(title)`（删除按钮复用既有 `deleteButton`）；`core/GmExportText` 新增 `finalizeLabel`（「定稿」）；`GmProposalNotices` 新增 `applyAllLabel`；`GmShellText` 新增 `roleProbeMarker`（内部压测角色名的历史探针，带说明注释）。`GroupChatManager` 6 处改为委托（跨包调用用全限定名，无新增行），保持 4,351；四个测试类各 +1 例；公开树 518 类不变、3,402 → 3,406 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.137 第 485 轮：11 个群聊面板的「取消/删除」按钮文案收口

`GmShellText` 新增 `cancelLabel`/`deleteLabel`；`GmAdminModelPanel`、`GmExportFlow`、`GmMemberPanel`、`GmProviderPanel`、`GmBatchPanel`、`GmFullScreenEditor`、`GmUiKit`、`GmPlanPanel`、`GmTemplatePanel`、`GmRolePickerPanel`、`GmRoomCreatePanel` 共 14 处 `ghostButton("取消")` 与 2 处 `primaryButton("删除"` 改为委托（同行替换，各文件行数不变）；`GmShellTextTest` +1 例、`GmRoomCreatePanelDuplicateStructureTest` 同步；公开树 518 类不变、3,406 → 3,407 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.138 第 486 轮：群聊面板的「关闭/完成」与残余「删除/取消」收口

`GmShellText` 新增 `closeLabel`/`doneLabel`；`GmQaPanel`、`GmPlanPanel`、`GmBatchPanel`、`GmProviderPanel`、`GmFullScreenEditor`、`GmMemberPanel`、`GmRefineLivePanel` 共 14 处按钮字面量改为委托：`ghostButton` 的「关闭」5 处、「完成」1 处、「删除」4 处、转义 `\u5173\u95ed` 1 处，`rowActionButton` 的「关闭」「取消」各 1 处，另把 `GroupChatManager` 里遗漏的转义「取消」改为 `cancelLabel()`（同行替换，行数保持 4,351）；`GmShellTextTest` +1 例，三处结构测试断言同步；公开树 518 类不变、3,407 → 3,408 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.139 第 487 轮：跨包通用按钮文案收口到 `core/CommonLabels`

新增 `core/CommonLabels`（`cancel`/`confirm`/`close`/`save`/`done`/`delete` 六个静态方法，无 Android 依赖）；`ui` 包 10 个文件的 16 处 `"取消"`（`mkSheetBtn`/`ghostBtn`/`smallButton`/`setText`）与 `TimerSheet` 的 2 处 `"确定"` 改为委托并补 import；`GmShellText.cancelLabel` 与 `DestructiveConfirmText.cancelButton` 同步改为委托，值不变；新增 `CommonLabelsTest`（2 例，含无 Android 依赖守卫）；公开树 518 → 519 个测试类、3,408 → 3,410 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.140 第 488 轮：`ui` 包「关闭/保存/完成」收口到 `CommonLabels`

16 个文件的 30 处按钮字面量改为委托：`"关闭"` 17 处（`ghostBtn`/`mkSheetBtn`/`smallButton`/`setText` 等）、`"保存"` 11 处（含 `TaskPanel` 两处 `isNew ? "创建" : "保存"` 三元）、`"完成"` 2 处（含 `readOnly ? "关闭" : "完成"` 三元）；缺 import 的文件按字典序补 `CommonLabels`；6 个结构测试的断言同步改为 `CommonLabels.close()`；公开树 519 类 / 3,410 用例不变，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.141 第 489 轮：`ui` 包「删除/编辑」收口到 `CommonLabels`

`CommonLabels` 新增 `edit()`；12 个文件的 33 处按钮字面量改为委托：`"删除"` 28 处（行内按钮、确认弹窗按钮、`setText` 等）、`"编辑"` 5 处；缺 import 的文件按字典序补 `CommonLabels`；7 个结构测试的 10 处断言同步（含多行确认文案的拼接断言），`CommonLabelsTest` 增加 `edit` 值断言；公开树 519 类 / 3,410 用例不变，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.142 第 490 轮：`GmShellText` 全量委托 `CommonLabels`，群聊面板残余标签收口

`GmShellText` 的 `cancelLabel`/`deleteLabel`/`closeLabel`/`doneLabel` 全部改为委托 `core/CommonLabels`，新增 `saveLabel`/`editLabel`（同样委托）；8 个群聊面板的 12 处残余字面量改为委托：`primaryButton("保存")` 3 处、`primaryButton("编辑")` 3 处、`setText("取消")` 2 处、`setText("删除")` 1 处、`smallCardButton("删除")` 1 处、`confirmDanger(..., "删除", ...)` 1 处、模板确认 `"删除", true` 1 处；`GmShellTextTest` +1 例、`GmMemberPanelActionsStructureTest` 断言同步；公开树 519 类不变、3,410 → 3,411 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.143 第 491 轮：跨包常用标签收口（`StyledDialog`/`DshControl`/`PerceptionView`/`AssistantPanel`/`DshPairActivity`）

5 个跨包文件的 13 处按钮字面量改为 `CommonLabels` 委托：`core/StyledDialog` 的「取消」1 处，`dsh/DshControl` 的「关闭」4 处（ghostBtn 3 + primaryBtn 1），`perception/PerceptionView` 的「关闭」3 处、「取消」1 处、「保存」1 处，`AssistantPanel` 的确认「删除」与「关闭」各 1 处，`DshPairActivity` 的 AlertDialog「取消」1 处；缺 import 的按字典序补（同包的 `StyledDialog` 不补，避免 RedundantImport）；4 处结构测试断言同步，其中两处经 `DshSourceView.denorm`（`host.activity()`→`this`）后匹配；公开树 519 类 / 3,411 用例不变，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.144 第 492 轮：标签收尾（`DestructiveConfirmText`/`ImeChannelText`/`PerceptionView`/`GmQaPanel`）

`DestructiveConfirmText.deleteButton` 与 `ImeChannelText.closeButton` 改为委托 `CommonLabels`（同包，不补 import）；`PerceptionView` 的 `flexBtn("删除")` 与归档确认 `"删除", true` 改委托；`GmQaPanel` 的保存按钮三元改为 `editing == null ? GmShellText.saveLabel() : "保存修改"`（保留「保存修改」这个本地面板变体）；`GmQaPanelBasicInfoEditorStructureTest` 断言同步；公开树 519 类 / 3,411 用例不变，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.145 第 493 轮：`GroupChatManager` 图标与顿号收口到 `GmIcons`

新增 `groupchat/GmIcons`（13 个静态方法：pin/numbered/warn/play/gear/hand/link/question/check/handshake/fastForward/robot/separator，无 Android 依赖）；`GroupChatManager` 的 32 处图标与顿号字面量（含 4 处转义 `\u26a0\ufe0f` 与 4 处原生 `⚠️`、8 处 `⚙️`、4 处 `📌`）改为委托，全部同行替换，CRLF 与 4,351 行保持不变；`GroupChatManagerSpeakFailureStructureTest` 断言同步；新增 `GmIconsTest`（13 个精确值断言）；公开树 519 → 520 个测试类、3,411 → 3,412 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.146 第 494 轮：常用按钮文案守卫（结构测试）

新增 `core/CommonLabelUsageStructureTest`：扫描 `app/src/main/java` 全部 Java，命中
`ghostBtn`/`primaryBtn`/`primaryButton`/`ghostButton`/`smallButton`/`smallBtn`/`flexBtn`/`mkSheetBtn`/`mkRowBtn`/`sheetBtn`/`rowActionButton`/`smallCardButton`/`confirmDanger`/`setNegativeButton`/`setPositiveButton`/`setText`
后面直接跟「取消/确定/关闭/保存/完成/删除/编辑」字面量的调用即失败（白名单只有 `core/CommonLabels.java` 自身）。当前全仓 0 命中，把 r487–r493 的收口结果锁成可执行约束；公开树 520 → 521 个测试类、3,412 → 3,413 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.147 第 495 轮：地图面板文案收口到 `ui/MapText`

新增 `ui/MapText`（高德错误提示 2 个带签名参数的方法 + 开关/搜索/天气/距离共 27 个短方法，无 Android 依赖）；`AmapMapPanel` 的 `amapSearchHint`/`amapRouteHint` 两个 switch 整体搬进 helper（面板侧只剩一行委托），另替换 31 处调用：蓝点启用/失败、路况与卫星切换状态、退出导航、地图标题与未就绪、附近/搜索结果标题与计数、搜索失败/出错前缀、无结果与「是不是想说」、错误码、距起点/终点与间隔点、天气标题/查询中/无城市/失败前缀、温度与风力单位；新增 `MapTextTest`（2 例，覆盖提示码与全部短文案）；公开树 521 → 522 个测试类、3,413 → 3,415 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.148 第 496 轮：地图面板第二轮文案收口（工具条/初始化/天气/导航/公交）

`ui/MapText` 新增 33 个方法（工具条三项、地图初始化失败前后缀、天气查询/预报失败与无数据、湿度与明日分隔、导航未就绪、路线与导航标题/状态/失败前缀、算路请求未发出、公交标题/查询中/失败/解析失败/无方案、起点终点标记、步行骑行驾车、导航引擎就绪与初始化失败、短「算路失败」）；`AmapMapPanel` 34 处调用改为 `MapText` 委托；`MapTextTest` +1 例；私有树的 `AmapMapPanelForecastStructureTest` 与 `AmapMapPanelBusResultStructureTest` 断言同步；公开树 522 类 / 3,416 用例，0 失败；Checkstyle 保持 5,072（0 新增）。

### 4.149 第 497 轮：地图距离/路线摘要/公交头格式化收口到 `MapText`

`ui/MapText` 新增 6 个格式化方法：`formatDistance`（米/公里）、`routeSummary`（模式+距离+分钟）、`busSummaryHead`、`busCostTail`、`sentenceEnd`、`walkStepLine`；`AmapMapPanel` 的 `fmtDist` 与 `pathSummary` 改为一行委托，`appendBusHeader` 三条拼接与 `appendBusStep` 的步行行改走 helper；`MapTextTest` +1 例（7 个断言），私有树 `AmapMapPanelBusResultStructureTest` 的 HEADER/STEP 断言同步；公开树 522 类 / 3,417 用例，0 失败；Checkstyle 5,072 → 5,071（0 新增）。

### 4.150 第 498 轮：地图导航/定位文案收口到 `MapText`

`ui/MapText` 再增 18 个方法（POI 序号状态、`code` 注解、导航视图/画路线/启动导航/算路结果失败前缀、已到达/模拟结束/导航中状态、步行/骑行路线标题、剩余路程、定位权限待批/正在定位/失败前缀/失败详情/超时、我的位置与我在这里标题）；`AmapMapPanel` 21 处调用改为委托；`MapTextTest` +1 例（18 个断言），私有树 `AmapMapPanelLocateMeStructureTest`/`AmapMapPanelPoiResultStructureTest`/`AmapMapPanelBusResultStructureTest` 断言同步；公开树 522 类 / 3,418 用例，0 失败；Checkstyle 保持 5,071（0 新增）。

### 4.151 第 499 轮：`AmapMapPanel` 字面量清零

`ui/MapText` 新增 7 个方法（公交分段整行 `busStepLine`、面板不可见日志、定位授权给模型的说明、返回箭头字形、摄氏后缀、路线箭头、带描述的 `code` 注解），并复用已有 `levelSuffix`/`endPoint` 收掉风力等级与终点标记；`AmapMapPanel` 11 处调用改为委托，主源码的中文字符串字面量与非 ASCII 字面量均归零（注释除外）；`MapTextTest` +1 例（8 个断言），私有树 `AmapMapPanelBusResultStructureTest`/`AmapMapPanelForecastStructureTest` 断言同步；公开树 522 类 / 3,419 用例，0 失败；Checkstyle 保持 5,071（0 新增）。

### 4.152 第 500 轮：`PhoneAwarenessSection` 文案收口到 `PhoneAwarenessText`

新建 `ui/PhoneAwarenessText`（25 个方法：折叠字符、标题、说明段、五个开关文案、11 个权限入口按钮、清空确认标题/正文/确认词/提示、状态行 11 段）；`ui/PhoneAwarenessSection` 15 处调用改为委托，面板里中文字符串字面量归零（注释除外）；新增 `PhoneAwarenessTextTest` 5 例（约 40 个断言），私有树 `PhoneAwarenessSectionAttachStructureTest`/`PhoneAwarenessSectionPermissionRowsStructureTest` 断言同步；公开树 523 类 / 3,424 用例，0 失败；Checkstyle 保持 5,071（0 新增）。

### 4.153 第 501 轮：`DocsPanel` 文案整体收口到 `DocsText`

新建 `ui/DocsText`（45 个方法：图标/折叠字符、三种空态、五个按钮文案、命名兜底、文档/日记/群文档摘要、知识与字数元信息、生成/保存/发送/分享提示、四类删除确认与回执、群份数）；`ui/DocsPanel` 72 处调用改为委托，主源码中文字符串字面量归零（仅注释里保留 3 处措辞说明）；新增 `DocsTextTest` 6 例（约 45 个断言），两棵树的 `DocsPanelKnowledgeDocCardStructureTest`/`DocsPanelDiaryCardStructureTest`/`DocsPanelGmDocCardStructureTest`/`DocsPanelGmDocGroupStructureTest`/`DocsPanelShowDocContentStructureTest` 断言同步；公开树 524 类 / 3,430 用例，0 失败；Checkstyle 保持 5,071（0 新增）。

### 4.154 第 502 轮：`AsstProviderPanel` 文案收口到 `AsstProviderText`

新建 `ui/AsstProviderText`（37 个方法：标题与新建、空态与卡片元信息、删除确认与回执、编辑器字段标签/占位、模型池工具行（搜索/清空/全选/已选计数/空态/手动添加）、拉取与测试全部模型的全部提示、保存校验与回执）；`ui/AsstProviderPanel` 37 处调用改为委托，面板中文字符串字面量归零；新增 `AsstProviderTextTest` 5 例（约 40 个断言），`AsstProviderPanelCardsStructureTest` 断言同步；公开树 525 类 / 3,435 用例，0 失败；Checkstyle 保持 5,071（0 新增）。

### 4.155 第 503 轮：`MemoryPanel` 剩余文案并入 `MemoryPanelText`

`core/MemoryPanelText` 扩 34 个方法（两侧空态四分、归档批量按钮、归档溢出提示与空态、恢复/永久删除确认与回执、选中计数、置顶/删除、侧签与 `filterLabel` 筛选标签整体下沉）；`ui/MemoryPanel` 24 处调用改为委托，面板中文字符串字面量只剩 1 处注释，`memoryFilterLabel()` 变成一行委托；`MemoryPanelTextTest` +1 例（37 个断言），`MemoryPanelArchivedBulkStructureTest`/`ui/MemoryPanelArchivedCardStructureTest`/`MemoryPanelTextStructureTest` 断言同步（面板引用计数 12→46）；公开树 525 类 / 3,436 用例，0 失败；Checkstyle 5,071 → 5,063（下沉的 8 处单行 if 补上大括号，基线整体下降）。

### 4.156 第 504 轮：无障碍工具文案收口到 `AccessibilityToolText`

新建 `tools/AccessibilityToolText`（44 个方法：14 个动作的成功/失败回执、服务未开启长说明、安全锁屏/解锁三分支、读屏与剪贴板、粘贴、逐字输入的四类失败、`set_text` 三条回执）；`tools/AccessibilityToolHandler` 35 处调用改为委托，中文字符串字面量归零；`AccessibilityToolHandlerStructureTest` 的 REQUIRED 与 47 条消息表迁移到 helper 文件，并新增「handler 只做委托」守卫；公开树 525 类 / 3,437 用例，0 失败；Checkstyle 保持 5,063（0 新增）。

### 4.157 第 505 轮：点位脚本工具文案收口到 `TapScriptText`

新建 `tools/TapScriptText`（30 个方法：未知 action、未录过/找不到点位、更新与记录回执、坐标校验、列表说明、无障碍未开、流程不存在、第 N 步失败、批量点完说明、单击回执、录制中禁删、删除确认/未确认/已删、id/ids/flow 三态、预览头/条目/应用后缀/溢出/不可恢复、删除日志）；`tools/TapScriptToolHandler` 31 处调用改为委托，中文字符串字面量归零；`TapScriptToolHandlerDeleteStructureTest` 的 MAIN/collect/preview/apply 断言同步；新增 `TapScriptTextTest` 4 例（约 40 个断言）；公开树 526 类 / 3,441 用例，0 失败；Checkstyle 保持 5,063（0 新增）。

### 4.158 第 506 轮：定时激活面板文案收口到 `TimerText`

新建 `ui/TimerText`（40 个方法：标题与总开关、三个分组头与空态、三种 owner 标签、任务行（到期/运行中/整行）、叫停回执、重复与星期标签、失败记录、保存回执、时间点编辑器、`🕐` 选时按钮、滚轮时分标签与提示）；`ui/TimerSheet` 39 处调用改为委托，代码中的中文字符串字面量归零（仅注释保留 5 处说明）；`TimerSheetRowLayoutStructureTest` 断言同步；新增 `TimerTextTest` 5 例（约 45 个断言）；公开树 527 类 / 3,446 用例，0 失败；Checkstyle 保持 5,063（0 新增）。

### 4.159 第 507 轮：内置浏览器文案收口到 `BrowserText`

新建 `ui/BrowserText`（49 个方法：13 条 dlog/dbg 诊断、18 条面板状态条/预填条/弹窗/Toast、18 条工具回包（打开与等待、页面信息、点击与导航兜底、输入的五类失败））；`ui/BrowserPanel` 50 处调用改为委托，代码中的中文字符串字面量归零（仅注释保留 3 处说明），WebView 内联 JS 与 JSON 键保持原位；`BrowserPanelWebViewClientStructureTest`/`BrowserPanelOverlayAndLoginStructureTest`/`BrowserPanelClickByTextStructureTest`/`BrowserPanelTypeIntoStructureTest` 的 REQUIRED/MAIN/FILL_MAIN/顺序表断言同步；新增 `BrowserTextTest` 6 例（约 50 个断言）；公开树 528 类 / 3,452 用例，0 失败；Checkstyle 保持 5,063（0 新增）。

### 4.160 第 508 轮：电脑端（DSH）控制面文案收口到 `DshControlText`

新建 `dsh/DshControlText`（64 个方法：配对入口与 8 个连接状态标签、状态弹窗的标题与 4 个按钮、服务器/设备/连接/绑定四段摘要与页脚、控制面板标题与说明、13 条状态装载行（模型/思考/默认/会话/角色/插件数）、插件与设置的 7 条清单文案、任务卡与详情的 7 条文案、审批弹窗与回执的 8 条、2 条广播文案）；`dsh/DshControl` 68 处调用改为委托，代码中的中文字符串字面量归零；`DshControlStructureTest`/`MainActivityDshStatusDialogStructureTest`/`MainActivityDshInventoryStructureTest`/`MainActivityDshApprovalDialogStructureTest` 的 MAIN/REQUIRED/正文断言同步；新增 `DshControlTextTest` 6 例（约 75 个断言）；公开树 529 类 / 3,458 用例，0 失败；Checkstyle 5,063 → 5,062（下沉的状态 switch 里那条单行 `if` 在新类补上大括号）。

### 4.161 第 509 轮：「子智能体」管理面板文案收口到 `SubAgentManagerText`

新建 `ui/SubAgentManagerText`（56 个方法：列表标题/新建/空态/卡片名/记录按钮/删除确认与回执、编辑器标题与三种保存回执、九个表单标签与占位、思考档位的关/最深/其余三档副标题、提示词全屏编辑的标题与字数、工具授权标题与「只要联网」、任务记录标题/清空确认/五个标签/三态结果/节点行与「标签：正文」拼装）；`ui/SubAgentManagerPanel` 57 处调用改为委托，代码中的中文字符串字面量归零；`SubAgentManagerPanelEditorStructureTest`/`SubAgentManagerPanelManagerDialogStructureTest`/`SubAgentManagerPanelLogDialogStructureTest` 的表驱动与正文断言同步；新增 `SubAgentManagerTextTest` 5 例（约 65 个断言）；公开树 530 类 / 3,463 用例，0 失败；Checkstyle 保持 5,062（0 新增）。

### 4.162 第 510 轮：「主助手」面板文案收口到 `AssistantText`

新建 `AssistantText`（77 个方法：智能体清单与 3 条诊断日志、对话历史的输入/忙碌/备注/删除确认与回执、模型的选型/生效/未设置、气泡四类折叠区与长回复标题、流式状态六种、四类失败人话+错误前缀、暂停与空回复（含截断后缀）、加号面板九张卡的标题与副标题、定时卡片四态与时间点/星期拼装、红点 99+、工具授权/角色提示词/用量回执）；`AssistantPanel` 74 处调用改为委托，代码中的中文字符串字面量归零（仅注释保留 4 处）；`AssistantPanelHubDialogStructureTest`/`AssistantPanelTimerCellStructureTest`/`AssistantPanelStartAssistantChatStructureTest` 的正文断言同步；新增 `AssistantTextTest` 8 例（约 90 个断言）；公开树 531 类 / 3,471 用例，0 失败；Checkstyle 保持 5,062（0 新增）。

### 4.163 第 511 轮：「批量勾选」面板文案收口到 `GmBatchText`

新建 `groupchat/GmBatchText`（40 个方法：服务商多选窗的标题/卡片名与两种元信息写法/下一步/勾选守卫/无共同模型与无模型提示、共同模型与单服务商两种标题、分摊回执、批量面板标题与三个全选工具、成员卡的名字状态与当前模型（含未保存标记）、两枚半宽按钮、选服务商/选模型的两级挑选项与四条守卫/回执、保存与参与状态三枚按钮、四条批量动作回执与底部统计行）；`groupchat/GmBatchPanel` 43 处调用改为委托，代码中的中文字符串字面量归零；`GmBatchPanelProviderCardsStructureTest`/`GmBatchPanelMemberCardStructureTest` 的正文断言同步；新增 `GmBatchTextTest` 6 例（约 55 个断言）；公开树 532 类 / 3,477 用例，0 失败；Checkstyle 保持 5,062（0 新增）。

### 4.164 第 512 轮：群成员页与角色编辑弹窗文案收口到 `GmMemberText`

新建 `groupchat/GmMemberText`（44 个方法：列表头与三枚工具按钮、成员卡的名字/阶段标签/思考短名/副标题/配额/两种上下文用量行/参与状态与内置标记与空态、编辑器标题与八个字段的标签+提示+默认值、服务商与模型两个下拉、思考档位行、联网开关、校验、删除确认）；`groupchat/GmMemberPanel` 39 处调用改为委托，代码中的中文字符串字面量归零；`GmMemberPanelActionsStructureTest` 的正文断言同步；新增 `GmMemberTextTest` 7 例（约 70 个断言）；公开树 533 类 / 3,484 用例，0 失败；Checkstyle 保持 5,062（0 新增）。

### 4.165 第 513 轮：服务商管理页/选择弹窗/编辑弹窗文案收口到 `GmProviderText`

新建 `groupchat/GmProviderText`（47 个方法：管理页的添加按钮、长说明、空态、服务商卡（名字/地址+模型串/两种删除确认正文）、全局选择弹窗的标题/添加/说明/模型数行（超过 6 个省略）/删除确认、编辑器的标题与三个字段标签+提示、模型列表标签与空态、单个模型行（名称/测试/测试中占位/删除图标与确认）、批量勾选与删除、添加一行、一键获取与一键测试、保存校验）；`groupchat/GmProviderPanel` 54 处调用改为委托，代码中的中文字符串字面量归零；`GmProviderPanelModelRowStructureTest` 的正文断言同步；新增 `GmProviderTextTest` 8 例（53 个断言）；公开树 534 类 / 3,492 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.166 第 514 轮：建群工厂文案收口到 `GmRoomText`

新建 `groupchat/GmRoomText`（17 个方法：五种建群路径的标题、两套开发群规与两套平台群规、五条建群回执、保存失败与诊断日志文案）；`groupchat/GmRoomFactory` 的 21 处提示词与回执全部改为委托，代码中的中文字符串字面量归零、行数 317→286；`GroupChatManagerDevRoomStructureTest` 与 `GroupChatManagerTemplateRoomStructureTest` 的正文断言同步（提示词内容迁到新测试）；新增 `GmRoomTextTest` 7 例（33 个断言），四段超长群规逐字节比对确认与搬迁前一致；公开树 535 类 / 3,499 用例，0 失败；Checkstyle 5,062→5,061（超长行拆行后少一条）。

### 4.167 第 515 轮：「感知树」弹窗文案收口到 `PerceptionText`

新建 `perception/PerceptionText`（45 个方法：主弹窗标题/新建/缩放三键/归档入口/空态、节点编辑器的标签与三种标题/校验与保存回执、详情页路径/空内容/元信息/固定节点锁/四键/删除确认与回执、归档页标题/空态/卡片标题与元信息/恢复/彻底删除/翻页页脚）；`perception/PerceptionView` 47 处调用改为委托，代码中的中文字符串字面量归零；`PerceptionViewArchiveStructureTest` 的正文断言同步；新增 `PerceptionTextTest` 7 例（52 个断言）；公开树 536 类 / 3,506 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.168 第 516 轮：房间「参数」页文案收口到 `GmRoomSettingsText`

新建 `groupchat/GmRoomSettingsText`（35 个方法：上下文/输出/消息上限、发言间隔与「不用间隔」、语言模式四档与当前档按钮、全群共享规则、保存与日志、五个校验字段名与四条校验提示、默认规则选型用的三个角色名）；`groupchat/GmRoomSettingsPanel` 38 处调用改为委托，代码中的中文字符串字面量归零；新增 `GmRoomSettingsTextTest` 6 例（36 个断言）；公开树 537 类 / 3,512 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.169 第 517 轮：基础信息/用户信息库/引用三弹窗文案收口到 `GmQaText`

新建 `groupchat/GmQaText`（34 个方法：基础信息管理的标题/按钮/删除确认/编辑器/输入提示、用户信息库的标题与统计/群分组/问答对与两种回答态、引用的标题与统计/需求分组/提问者行/问题与回答/底部提醒，以及三类回退名）；`groupchat/GmQaPanel` 35 处调用改为委托，代码中的中文字符串字面量归零；`GmQaPanelBasicInfoEditorStructureTest` 与 `GmQaPanelCitationPairStructureTest` 的正文断言同步；新增 `GmQaTextTest` 6 例（41 个断言）；公开树 538 类 / 3,518 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.170 第 518 轮：群聊消息卡片文案收口到 `GmMessageText`

新建 `groupchat/GmMessageText`（33 个方法：消息头的头像/发言人回退、思考/回复/注入基础信息三段、页脚四个标签、工具折叠卡的四段拼接、待回复卡的标题与统计与按钮与日志、图片失败卡、请求失败卡的标题/正文/两种重试提示/原因前缀与标记/日志、省略号）；`groupchat/GmMessageCard` 33 处调用改为委托，代码中的中文字符串字面量归零；`GmMessageCardInquiryCardStructureTest` 与 `GmMessageCardFailureCardStructureTest` 的正文断言同步；新增 `GmMessageTextTest` 6 例（38 个断言）；公开树 539 类 / 3,524 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.171 第 519 轮：「导出实施方案」流程文案收口到 `GmExportText`

新建 `groupchat/GmExportText`（41 个方法：保存回执三条、选模型的空服务商/无 Key/选项名与副标题/选择器标题、确认弹窗的标题与两段条件警告与提示正文/保留原文/思考档位/开始按钮、运行期的空讨论/忙群提示/进度/两种失败/日志/文档师与成员回退/两条流式工具行、结果的方案标题与文件名后缀与系统消息、全文导出的标题/文件名/正文头部与行格式、入口两种选项与选择标题）；`groupchat/GmExportFlow` 44 处调用改为委托，代码中的中文字符串字面量归零；新增 `GmExportTextTest` 7 例（46 个断言）；公开树 540 类 / 3,531 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.172 第 520 轮：通知与提示音文案收口到 `ChatNotifyText`

新建 `groupchat/ChatNotifyText`（25 个方法：铃声名三条回退、群聊完成/单聊回复两条通知、内置音效表（显示名/raw 资源名/一句说明）、三条提示音日志、失败通知的渠道名与说明/标题/正文/续跑正文/日志、通知渠道说明与两条失败日志）；`groupchat/ChatNotifier` 26 处调用改为委托，代码中的中文字符串字面量归零（`BUILTIN_TONES` 保留为指向新表的公开别名，MainActivity 不用改）；新增 `ChatNotifyTextTest` 6 例（40 个断言）；公开树 541 类 / 3,537 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.173 第 521 轮：手机系统工具回执收口到 `PhoneToolText`

新建 `tools/PhoneToolText`（41 个方法：通用未知工具/失败/省略号/日期短格式；相册的权限/未命名/空态/列表头；音量六个动作与百分比、亮度、勿扰权限与开关；闹钟默认名/不可用/已打开；已安装应用长表头；短信的权限/未知发送者/空态/列表头；通讯录权限与两种结果；日历的读/写权限、事件回退名、空态与列表头、缺参/时间已过/写入空返回/写入成功（含可选提醒）/写入失败）；`tools/PhoneToolHandler` 44 处调用改为委托，代码中的中文字符串字面量归零；新增 `PhoneToolTextTest` 7 例（43 个断言）；公开树 542 类 / 3,544 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.174 第 522 轮：子智能体管理工具回执收口到 `SubAgentToolText`

新建 `assistant/SubAgentToolText`（38 个方法：未知 action/异常前缀；服务商缺失两种、模型清单为空两种、模型不存在；叫停回执（未匹配/已发出/筛选/实际状态头/逐条状态行/无匹配/当前活儿头）；创建（名字必填与重名、面板未选模型、没写职责、屏幕独占、创建成功）；查改删（agent 必填、找不到、固定助手不可改/不可删、已删除）；更新回执（空改动、名字不能为空、重名、各字段变更记录、屏幕独占、服务商/模型变更）；`assistant/ManageSubAgentTool` 55 处字符串片段改为委托，代码中文字符串字面量归零；新增 `SubAgentToolTextTest` 7 例（43 个断言）；公开树 543 类 / 3,551 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.175 第 523 轮：打字通道输入法文案收口到 `ImeServiceText` / `ImeServiceLog`

新建 `core/ImeServiceText`（17 个方法：逐字回执三种、编辑器动作名八个与未知回退、发送未核实/成功/被拒、无输入框、提交失败、提交被拒）与 `core/ImeServiceLog`（22 个方法：持有状态、AI 切换、记住输入法、就绪、发送无连接/尝试/异常/按键失败/已投递、读回检测、不可读、核实结果/连接消失/残留字数/核实失败、打字结果、用户持有不切回/设置保留/自动切回失败/已切回/切回失败/列举失败）；`LinYuanImeService` 56 处字符串片段改为委托，代码中文字符串字面量归零；新增 `ImeServiceTextTest` 3 例、`ImeServiceLogTest` 5 例（合计 8 例 / 40 断言）；公开树 545 类 / 3,559 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.176 第 524 轮：自动回复提示词/文案/日志收口到 `AutoReplyPrompts` / `AutoReplyText` / `AutoReplyLog`

新建 `auto/AutoReplyPrompts`（26 个方法：唤醒句、当前时间注、角色/六步流程/打字发送/别打转/铁律五大段、两个记忆库标题与提示、实体与知识库标题、四个工具描述与参数说明、检索回退提示、无结果与仅结果说明、点不到文字与读不到屏幕兜底）、`auto/AutoReplyText`（17 个方法：运行中/未完成/出错/已完成、被拦原因与结论、回复卡片头与空内容、完成两种、来源/内容键、通知渠道名与说明、通知标题、微信/企业别名）、`auto/AutoReplyLog`（18 个方法：异常、规则模型、结果、写库、三类注入、构建工具、工具调用、五类检索失败、截图清理）；`AutoReplyService` 73 处字符串片段改为委托，代码中文字符串字面量归零；两个既有结构测试改为「服务只留委托 + 运行时校验提示词内容」；新增 `AutoReplyPromptsTest` 6 例、`AutoReplyTextTest` 3 例、`AutoReplyLogTest` 3 例（合计 12 例 / 83 断言）；公开树 548 类 / 3,571 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.177 第 525 轮：管理员只读工具回执收口到 `GmAdminReadText`

新建 `groupchat/GmAdminReadText`（57 个方法：角色清单的未排序/思考档位/参与状态；发言截断与空态；方案标题与模型注；上下文占用/上限占比/历史账单/逐人用量行/上限行/口径说明；反馈逐条；角色库空态、成员角色块、角色详情、三段表头与逐条行、提示词行、全量清单收尾；提问账本表头/待答/已回答/合计；讨论进度汇总、未确认名单、逐人确认行、两条判断依据；专家用量摘要、配置行、逐条发言行、空态；异常日志表头、四类异常名、逐条行、重复片段、收尾）；`GmAdminToolHandler` 的只读工具路径 55 处字符串片段改为委托（提案/重试/重新入群等写操作留待下一轮，文件内仍有 64 个中文字面量）；行为快照测试 `GmAdminToolHandlerTest` 的 SHA-256 未变，证明输出逐字一致；新增 `GmAdminReadTextTest` 8 例（70 断言）；公开树 549 类 / 3,579 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.178 第 526 轮：管理员写操作回执收口到 `GmAdminActionText`

新建 `groupchat/GmAdminActionText`（42 个方法：未知工具/联网未配置、移除角色四种回执与两类错误拼装、发言顺序的必填/无匹配/摘要/成功/忽略/确认提示、成员配置的无一可用/摘要/成功/未处理、四个字段名与活跃值归一、未知字段/变更摘要/服务商缺失、添加成员的四种回执与名人提示、管理员角色名、重试的四种回执与两条日志、重新入群的群消息与服务端提示）；`GmAdminToolHandler` 写操作路径 34 处字符串片段改为委托，全文件中文字符串字面量归零；行为快照 `GmAdminToolHandlerTest` 的 SHA-256 未变（读+写两半覆盖到的回执全部逐字一致）；`GmAdminToolHandlerProposeConfigStructureTest` 断言同步；新增 `GmAdminActionTextTest` 6 例（46 断言）；公开树 550 类 / 3,585 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.179 第 527 轮：子智能体运行日志收口到 `SubAgentRunText`

新建 `assistant/SubAgentRunText`（42 个方法：首轮只调工具的日志、撤工具重试三步、接到任务/看清工具两个起始节点、两条终态失败（空转/模型未产出）、交付判定（碎碎念 vs 可交付、四段格式提醒、作废标 ok 的教训、碎碎念前缀、无工具教训）、异常三件套、截断教训、写日志失败、工具节点（失败前缀、判断/失败/成功/这一步没做成）、有步骤失败的记录、补读页面正文、以及三个汇报格式标记）；`SubAgentRunner` 运行路径 18 处字符串片段改为委托（任务派发/回执/提示词部分留待下一轮，文件内仍有 51 个中文字面量）；`SubAgentRunnerRunStructureTest` 语句表/空行/行数与 `SubAgentRunnerCollectStructureTest` 断言同步；新增 `SubAgentRunTextTest` 6 例（44 断言）；公开树 551 类 / 3,591 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.180 第 528 轮：子智能体任务状态/回执/提示词收口到 `SubAgentJobText` / `SubAgentPromptText`

新建 `assistant/SubAgentJobText`（22 个方法：五种任务状态、无活儿/表头/逐活儿三段（头/等时或已跑/任务尾）、执行出错、回报后续失败、叫停日志、延迟与立即两种派发提示、空结果、回报卡片（名字/正文/job/用时/状态）、叫停不唤醒、主助手起不来、回报提示标签、回报后那一轮的日志）与 `assistant/SubAgentPromptText`（8 个方法：四段汇报格式行、四个含「屏幕操作员」的提示片段）；`SubAgentRunner` 再改 22 处委托，**全文件中文字符串字面量归零**（只剩两处注释）；`SubAgentRunnerDispatchStructureTest` 四处断言同步；新增 `SubAgentJobTextTest` 4 例（22 断言）、`SubAgentPromptTextTest` 2 例（8 断言）；公开树 553 类 / 3,597 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.181 第 529 轮：电脑端工具结果文案收口到 `DshToolText`

新建 `dsh/DshToolText`（38 个方法：未知 action、任务查询与取消、电脑端状态与模型清单、切模型、专家角色、插件与设置清单、截断后缀）；`DshToolHandler` 35 处委托，**代码中文字符串字面量归零**；新增 `DshToolTextTest` 9 例（41 断言）；同轮评估 `ToolRegistry`（50 个中文字面量）后判定为**工具声明数据**（与 `AdminToolCatalog`/`SpeakToolCatalog` 同类），留在数据侧不做文案收口；公开树 554 类 / 3,606 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.182 第 530 轮：文档库工具结果文案收口到 `DocumentToolText`

新建 `tools/DocumentToolText`（30 个方法：列表、创建、读取、更新与多份命中五组固定文案，含正文起止标记与截断后缀）；`DocumentToolHandler` 23 处委托，**代码中文字符串字面量归零**（保留 CRLF 与 `U+3000` 版式字符）；新增 `DocumentToolTextTest` 9 例（26 断言，含读/建两条整串拼装比对）；公开树 555 类 / 3,615 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.183 第 531 轮：群聊成员工具文案收口到 `GmGroupToolText`

新建 `groupchat/GmGroupToolText`（15 个方法：工具未配置、收敛确认三态、需求档案缺参与无命中、压缩结论入档与超额、资料池取用三态、入池失败日志）；`GmGroupToolHandler` 16 处委托，**代码中文字符串字面量归零**；JSON 外壳收成两个私有 helper（`errorJson`/`messageJson`），输出与原先逐字相同；新增 `GmGroupToolTextTest` 8 例（17 断言，含超额与入档两条长文比对）；公开树 556 类 / 3,623 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.184 第 532 轮：内置地图工具结果文案收口到 `MapToolText`

新建 `tools/MapToolText`（28 个方法：未知工具、定位/打开、搜索、图层四态、路线导航、天气、停止与关闭）；`MapToolHandler` 27 处委托（`locateParseFailed` 合并两处相同文案），**代码中文字符串字面量归零**（保留 CRLF 与 `"纬度,经度"` 面板标签）；新增 `MapToolTextTest` 5 例（28 断言）；公开树 557 类 / 3,628 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.185 第 533 轮：app_control 工具文案收口到 `AppControlToolText`

新建 `tools/AppControlToolText`（19 个方法 + 6 个状态键常量：通话三态、切页、历史列表、设置前缀与改写回执、未知操作、打字通道开启/关闭/状态说明）；`AppControlToolHandler` 23 处委托，**代码中文字符串字面量归零**（保留 CRLF）；新增 `AppControlToolTextTest` 5 例（28 断言，含状态键稳定性）；公开树 558 类 / 3,633 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.186 第 534 轮：思考档位与参数协商文案收口到 `ReasoningText`

新建 `ai/ReasoningText`（六档简洁名与设置页名两个数组、10 个服务商思考写法标签常量、8 个探测与缓存日志方法）；`ReasoningNegotiator` 20 处委托，**代码中文字符串字面量归零**；新增 `ReasoningTextTest` 5 例（28 断言，含十种写法标签逐个比对）；公开树 559 类 / 3,638 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.187 第 535 轮：自动回复入口文案收口到 `AutoReplyFlowText`

新建 `groupchat/AutoReplyFlowText`（25 个方法：授权引导三态、占用位两条日志、时段/忙/入口异常、主对话与通话的让路三件套、权限被收回五条、起服务四态）；`AutoReply` 11 处委托，**代码中文字符串字面量归零**；`AutoReplyNotificationStructureTest` 四组断言改为委托断言（守卫顺序表同步）；新增 `AutoReplyFlowTextTest` 6 例（25 断言）；公开树 560 类 / 3,644 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.188 第 536 轮：文件管理工具文案收口到 `FileManagerToolText`

新建 `tools/FileManagerToolText`（18 个方法：权限闸门、未知操作、统一失败、列目录（非目录/类型值/清单头）、读文件（不存在/过大/不可读/正文头）、写文件（缺参数/回执）、删与新建文件夹各两条）；`FileManagerToolHandler` 15 处委托，**代码中文字符串字面量归零**（保留 CRLF）；`FileManagerToolHandlerStructureTest` 守卫语句表与五组断言改为委托断言；新增 `FileManagerToolTextTest` 5 例（18 断言）；公开树 561 类 / 3,649 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.189 第 537 轮：电脑端连接状态与错误文案收口到 `DshClientText`

新建 `dsh/DshClientText`（18 个方法：连接态明细六条、配对/连接错误五条、RPC 与帧三条、任务终态三条）；`DshClient` 20 处委托（含两处相同的未配对明细），**代码中文字符串字面量归零**；`DshClientConnectStructureTest` 守卫表与四处断言、`DshClientHandleFrameStructureTest` 两处断言改为委托断言；新增 `DshClientTextTest` 4 例（18 断言）；公开树 562 类 / 3,653 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.190 第 538 轮：启动期修补日志收口到 `StartupRepairLog`

新建 `data/StartupRepairLog`（18 个方法：会话归属回填、记忆提取额度提升、记忆维度迁移、画像/自述归位、向量回填四态、会话边界修补、伪造思考区块清理）；`StartupRepairs` 18 处委托，**代码中文字符串字面量归零**；新增 `StartupRepairLogTest` 5 例（18 断言）；公开树 563 类 / 3,658 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.191 第 539 轮：实时通话状态与错误文案收口到 `CallSessionText`

新建 `voice/CallSessionText`（18 个方法：麦克风权限提示、通话胶囊三态、状态行与实时转写六条、暂停/继续四条、转写失败三态、通话摘要抬头）；`CallSession` 19 处委托（「正在听…」4 处、「已打断」2 处合并），**代码中文字符串字面量归零**；`CallSessionStructureTest` 两处、`MainActivityCallSpeechEndStructureTest` 守卫表与四处断言改为委托断言；新增 `CallSessionTextTest` 4 例（18 断言）；公开树 564 类 / 3,662 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.192 第 540 轮：语音合成与播报文案收口到 `SpeechPlaybackText`

新建 `voice/SpeechPlaybackText`（23 个方法：合成/流式播报六条日志、合成与播报六条状态及失败提示、播报状态四条、回放状态与按钮七条）；`SpeechPlayback` 25 组替换共 26 处委托（「正在回放」2 处、「没有可朗读的文字」2 处、「语音合成失败」状态与 toast 各 1），**代码中文字符串字面量归零**；`SpeechPlaybackStructureTest` 两处、`MainActivityReplayMessageStructureTest` 七条锁定项与两处顺序断言、`MainActivityStreamClipStructureTest` 两处改为委托断言；新增 `SpeechPlaybackTextTest` 4 例（23 断言）；公开树 565 类 / 3,666 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.193 第 541 轮：画廊面板文案收口到 `GalleryText`

新建 `ui/GalleryText`（27 个方法：计数与空态四条、全屏四键四条、参数卡十类标签与尺寸后缀、保存到相册五条、删除确认四条）；`GalleryView` 25 组替换共 28 处委托（「ℹ️ 参数」按钮与收起态共用、参数读取失败拆成标签+原因两条），**代码中文字符串字面量归零**；`GalleryViewFullScreenStructureTest` 的守卫表四条与参数按钮断言改为委托断言；新增 `GalleryTextTest` 5 例（27 断言）；公开树 566 类 / 3,671 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.194 第 542 轮：电脑端配对提示收口到 `DshPairingText`

新建 `dsh/DshPairingText`（19 个方法：自签证书安装指引、连不上电脑、配对载荷/状态、拒绝/取消、超时与轮询降级、二维码过期/限流/待处理、HTTP 403/404/5xx 与兜底）；`DshPairing` 21 组替换共 22 处委托（「配对信息不完整」「拒绝」「取消」各 2 处），**代码中文字符串字面量归零**；新增 `DshPairingTextTest` 4 例（19 断言，含证书指引首尾与安装路径）；公开树 567 类 / 3,675 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.195 第 543 轮：助手工具动作摘要收口到 `AssistantToolText`

新建 `tools/AssistantToolText`（19 个方法：子智能体建/删/改/派与四类失败、档案增改归档恢复查询地图列表七条、记忆/自述增改写删与列表四条）；`AssistantToolHandler` 15 组替换共 15 处委托（子智能体成功/失败成对、自述与普通记忆按 `self` 分流），**代码中文字符串字面量归零**；新增 `AssistantToolTextTest` 3 例（22 断言，覆盖 `self` 两态）；公开树 568 类 / 3,678 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.196 第 544 轮：系统工具提示收口到 `SystemToolText`

新建 `tools/SystemToolText`（20 个方法：未知工具/失败兜底/时间格式/电量未知、手电筒五条、打开应用与拨号六条、网络标签五条含未校验后缀）；`SystemToolHandler` 20 组替换共 21 处委托（「设备不支持手电筒」2 处、网络标签同时用于赋值与判定），**代码中文字符串字面量归零**；新增 `SystemToolTextTest` 5 例（20 断言），既有 `SystemToolHandlerTest` 的行为断言保持原样并通过；公开树 569 类 / 3,683 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.197 第 545 轮：记忆抽取规则表收口到 `MemoryRules`

新建 `data/MemoryRules`（规则表：12 条带捕获组的正则、7 个记忆分类、9 个落库前缀、9 个兜底回复触发词、5 条兜底回复方法）；`MemoryExtractor` 20 行替换（12 条 `matchAndAdd` 的三元参数、3 组 `contains` 关键词、5 条回复），**代码中文字符串字面量归零**；新增 `MemoryRulesTest` 5 例（45 断言，含 12 条正则的运行时匹配与分类/前缀/触发词逐条比对）；公开树 570 类 / 3,688 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.198 第 546 轮：工作音效文案收口到 `WorkSoundText`

新建 `voice/WorkSoundText`（39 个方法：12 个音色名 + 12 条听感说明、7 个事件名、8 条加载/跳过/播放日志）；`WorkSound` 27 行替换（`TONES` 表的名称与说明列改为 helper 调用、`evName` 七个分支、八处日志），**代码中文字符串字面量归零**，资源 id 列保持原位；新增 `WorkSoundTextTest` 4 例（39 断言）；公开树 571 类 / 3,692 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.199 第 547 轮：扫码配对页文案收口到 `DshPairUiText`

新建 `dsh/DshPairUiText`（32 个方法：顶栏/底部提示四条、相机与测试图错误九条、证书下载弹窗七条、等待与失败八条、手动输入五条）；`DshPairActivity` 35 组替换（「对准电脑上的配对二维码」3 处、「预览启动失败」2 处、「手动输入」2 处，`cameraOpenFailed(int)` 保留整型错误码拼接），**代码中文字符串字面量归零**；`DshPairActivityBuildUiStructureTest` 四条锁定项改为委托断言；新增 `DshPairUiTextTest` 5 例（33 断言）；公开树 572 类 / 3,697 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.200 第 548 轮：灵动岛挂载日志收口到 `SystemIslandLog`

新建 `core/SystemIslandLog`（22 个方法：重挂/挂载四态、胶囊几何五条、窗口类型与常驻三条、屏幕操作员与看门狗四条、无障碍与重挂失败六条）；`SystemIslandService` 23 组替换共 21 条 `VC_ISLAND` 日志的正文改由 helper 生成（tag 与日志条数不变），**代码中文字符串字面量归零**；`SystemIslandServiceAttachStructureTest` 的日志面断言改为比对 helper 调用；新增 `SystemIslandLogTest` 5 例（28 断言，覆盖布尔两态）；公开树 573 类 / 3,702 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.201 第 549 轮：群聊用量面板文案收口到 `GmUsageText`

新建 `groupchat/GmUsageText`（25 个方法：标题/刷新/实时五条、汇总与模型卡八条、角色行七条、上下文明细分片九条、角色脚注两条）；`GmUsagePanel` 24 组替换（3 行汇总、3 行实时上下文与 `append` 链的分片全部改由 helper 提供），**代码中文字符串字面量归零**；新增 `GmUsageTextTest` 5 例（28 断言，含标题空值、待命态与折叠箭头两态）；公开树 574 类 / 3,707 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.202 第 550 轮：已保存方案面板文案收口到 `GmPlanText`

新建 `groupchat/GmPlanText`（21 个方法：列表三条、卡片标题与副标题三条、删除弹窗四条、来源三种与详情元信息两条、保存/分享九条）；`GmPlanPanel` 24 组替换（标题回退、来源三分支、删除正文、文件名安全化两处、分享选择器），**代码中文字符串字面量归零**；`GmPlanPanelDetailStructureTest` 六条锁定项改为委托断言；新增 `GmPlanTextTest` 5 例（27 断言）；公开树 575 类 / 3,712 用例，0 失败；Checkstyle 保持不升（0 新增）。

### 4.203 第 551 轮：需要你确认的问题面板文案收口到 `GmInquiryText`

新建 `groupchat/GmInquiryText`（24 个方法：草稿提示、题号与提问人回退、选项提示/chip/分隔符、作答提示、反问面板八条、稍后与保存、提交回执与归档日志、逐题回执两式）；`GmInquiryPanel` 24 组替换（题号三分支、选项 chip、反问日志拼装与展示、提交回执、表单插入），**代码中文字符串字面量归零**；`GmInquiryPanelClarifyAskStructureTest` / `OptionChipsStructureTest` / `SaveButtonStructureTest` 的锁定项同步改为委托断言；新增 `GmInquiryTextTest` 5 例（46 断言）；公开树 576 类 / 3,717 用例，0 失败；Checkstyle 不升。

### 4.204 第 552 轮：群管理员对话页文案收口到 `GmAdminPageText`

新建 `groupchat/GmAdminPageText`（26 个方法：页面步骤与标题、清空确认三条、设置按钮、提案五种空结果与提示词回落日志、待确认条目/横幅/全部确认、拒绝与允许、应用成功失败、空态/输入/发送、暂停三态）；`GmAdminPagePanel` 26 组替换（标题回退、清空弹窗、待确认列表、应用与暂停反馈），**代码中文字符串字面量归零**；思考过程复用 `GmMessageText.thoughtSection()`；`GmAdminPagePanelAddMemberProposalStructureTest` 的四条锁定语句改为委托断言；新增 `GmAdminPageTextTest` 5 例（29 断言）；公开树 577 类 / 3,722 用例，0 失败；Checkstyle 不升。

### 4.205 第 553 轮：建群入口文案收口到 `GmRoomCreateText`

新建 `groupchat/GmRoomCreateText`（22 个方法：新建输入提示/标题/创建按钮/默认名/失败与成功、存模板前置两条与默认名、模板标题/角色数 chip/保存按钮/成功失败两式、复制名/标题/说明卡/名称标签/按钮/失败/成功回执）；`GmRoomCreatePanel` 24 组替换（新建、存模板、复制三段），**代码中文字符串字面量归零**；`GmRoomCreatePanelDuplicateStructureTest` 七处锁定项改为委托断言（含「会复制/不会复制」说明卡）；新增 `GmRoomCreateTextTest` 5 例（25 断言）；公开树 578 类 / 3,727 用例，0 失败；Checkstyle 不升。

### 4.206 第 554 轮：管理员模型/思考档位弹窗文案收口到 `GmAdminModelText`

新建 `groupchat/GmAdminModelText`（18 个方法：模型区标题、跟随主对话两式、服务商详情两式、选择服务商按钮、思考区标题/展开名/跟随详情/六条说明/选择器标题、无服务商与无模型提示、服务商条目与副标题、模型选择器标题、保存回执）；`GmAdminModelPanel` 23 组替换（模型展示、服务商选择、思考档位、保存），**代码中文字符串字面量归零**；弹窗标题复用 `GmAdminPageText.settingsButton()`；新增 `GmAdminModelTextTest` 4 例（22 断言）；公开树 579 类 / 3,731 用例，0 失败；Checkstyle 不升。

### 4.207 第 555 轮：电脑端三个选择器文案收口到 `DshPickerText`

新建 `ui/DshPickerText`（18 个方法：读取模型/专家角色失败两式、切换与设置失败两套兜底（null/空串）、模型选择器标题与提示、分组标题、思考档位摘要与选择器、默认档位标签、切换中与切换成功回执、专家角色标题与提示、跟随默认行三条、默认标记、应用回执）；`ui/DshPickers` 16 组替换（模型、思考强度、专家角色三个弹窗），**代码中文字符串字面量归零**；三份既有结构测试（DshPickers / ModelPicker / PresetPicker）锁定项同步改为委托断言；新增 `DshPickerTextTest` 5 例（29 断言）；公开树 580 类 / 3,736 用例，0 失败；Checkstyle 不升。

### 4.208 第 556 轮：联网搜索文案收口到 `AiWebSearchText`

新建 `ai/AiWebSearchText`（13 个方法：号池来源两条日志、加载日志、websearch 降级日志、pool 来源标记、无结果与 API 空响应、结果标题、freshness 的「不限/今天/本周/本月/今年」四组中文关键词识别）；`AiWebSearch` 13 组替换（三处日志、LAST_SEARCH_SOURCE、两处异常、API 结果标题、五处时间关键词），**代码中文字符串字面量归零**；三份既有结构测试（AiWebSearch / SearchPoolRefresh / SearchWebsearch）锁定项同步改为委托断言；新增 `AiWebSearchTextTest` 5 例（24 断言）；公开树 581 类 / 3,741 用例，0 失败；Checkstyle 不升。

### 4.209 第 557 轮：截图工具文案收口到 `ScreenshotToolText`

新建 `tools/ScreenshotToolText`（13 个方法：无障碍/相册创建/临时目录/系统未返回四种错误、保存到相册与临时目录两种模型说明、相册目录名、五条 VC_SHOT 日志）；`ScreenshotToolHandler` 13 组替换（四处 err、note 三元、两处目录名、五条日志），**代码中文字符串字面量归零**；新增 `ScreenshotToolTextTest` 5 例（20 断言）；公开树 582 类 / 3,746 用例，0 失败；Checkstyle 不升。

### 4.210 第 558 轮：群聊列表页文案收口到 `GmRoomListText`

新建 `groupchat/GmRoomListText`（19 个方法：页面步骤与标题、三个入口按钮、空态与房间名回退、成员/消息/分隔/提问/消耗五段副标题、四种状态、引用与反馈未读两式、复制与进入）；`GmRoomListPanel` 14 组替换（顶栏、入口、空态、副标题、状态、操作行），**代码中文字符串字面量归零**；`GmRoomListPanelShowRoomListStructureTest` 四处锁定项改为委托断言；新增 `GmRoomListTextTest` 5 例（23 断言）；公开树 583 类 / 3,751 用例，0 失败；Checkstyle 不升。

### 4.211 第 559 轮：定时任务工具文案收口到 `TaskToolText`

新建 `tools/TaskToolText`（12 个方法：未知工具与空 prompt、活动上限、创建/取消/暂停/恢复、不再执行、任务未找到、未知 action、每天与每周排程描述）；`TaskToolHandler` 11 组替换覆盖全部 21 处中文字面量，**本文件中文字面量归零**，星期表从方法内数组搬到 helper 并在越界时收敛到周一/周日；新增 `TaskToolTextTest` 5 例（21 断言）；`TaskToolHandlerTest` 的排程断言保持原输出不变；公开树 584 类 / 3,756 用例，0 失败；Checkstyle 不升。

### 4.212 第 560 轮：内置浏览器工具文案收口到 `BrowserToolText`

新建 `tools/BrowserToolText`（18 个方法：未知工具、url/query/text 三种参数校验、未打开网页长短两式、读正文失败与 loading/成功两种 note、点文字/列链接/输入/后退/关闭的回执）；`BrowserToolHandler` 17 组替换（含 4 处重复的「还没打开过网页」用 replace-all）覆盖全部 21 处中文字面量，**本文件中文字面量归零**；新增 `BrowserToolTextTest` 5 例（21 断言）；公开树 585 类 / 3,761 用例，0 失败；Checkstyle 不升。

### 4.213 第 561 轮：「从角色库添加」弹窗文案收口到 `GmRolePickerText`

新建 `groupchat/GmRolePickerText`（16 个方法：标题/搜索提示/三个工具按钮、专家/名人思维/开发角色三个分类、行标题与副标题、已在本群标签、空态、入群按钮与未选提示、按跳过人数拼后缀的加入回执）；`GmRolePickerPanel` 14 组替换覆盖全部 18 处中文字面量（含名人判断的比较串），**本文件中文字面量归零**；`GmRolePickerPanelRenderStructureTest` 三处锁定项改为委托断言；新增 `GmRolePickerTextTest` 5 例（18 断言）；公开树 586 类 / 3,766 用例，0 失败；Checkstyle 不升。

### 4.214 第 562 轮：手机媒体控制文案收口到 `PhoneMediaText`

新建 `core/PhoneMediaText`（18 个方法：取会话失败日志、空动作提示、系统拒绝/看不到会话/没有会话三种失败、八个动作成功回执、未知动作、控制失败、播放状态五态、带当前播放信息的回执行）；`PhoneNotificationListener` 9 组替换覆盖全部 25 处中文字面量，**本文件中文字面量归零**，并将回执里重复调用 `nowPlaying()` 的两处合并为一次；新增 `PhoneMediaTextTest` 5 例（25 断言）；公开树 587 类 / 3,771 用例，0 失败；Checkstyle 不升。

### 4.215 第 563 轮：定时任务执行器文案收口到 `TaskRunnerText`

新建 `assistant/TaskRunnerText`（13 个方法：执行异常、刚跑过跳过、主助手不在/起不来、完整工具集回写、空产出、连续失败自动停用、会话回写头、判定失败、通知渠道名与描述、完成兜底标题、通知失败）；`TaskRunner` 12 组替换覆盖全部 21 处中文字面量（含两处重复的自动停用日志），**本文件中文字面量归零**，回复头抽出 `replyHead(title)` 统一处理空标题与全角冒号；`TaskRunnerRunStructureTest` 的失败路径锁定项改为委托断言；新增 `TaskRunnerTextTest` 5 例（16 断言）；公开树 588 类 / 3,776 用例，0 失败；Checkstyle 不升。

### 4.216 第 564 轮：群聊控件文案收口到 `GmUiKitText`

新建 `groupchat/GmUiKitText`（12 个方法：粘贴按钮初始化日志、六档思考说明、模型多选标题/搜索提示/清空与全选按钮/已添加后缀/两种选中计数/空态/保存按钮/保存回执）；`GmUiKit` 12 组替换覆盖全部 22 处中文字面量，**本文件中文字面量归零**，六档说明数组由方法内字面量改为 helper 返回；新增 `GmUiKitTextTest` 5 例（18 断言）；公开树 589 类 / 3,781 用例，0 失败；Checkstyle 不升。

### 4.217 第 565 轮：记忆整理器文案收口到 `MemoryConsolidatorText`

新建 `data/MemoryConsolidatorText`（11 个方法：活动入队、重试扫描、单对话失败/异常/完成三条日志、保持未处理与记住错误两种失败、执行 op 失败、写实体失败、「重要」分类名、通话摘要前缀）；`MemoryConsolidator` 9 组替换覆盖全部 22 处中文字面量（含三处「对话 N」与两处「整理失败」变体），**本文件中文字面量归零**；新增 `MemoryConsolidatorTextTest` 5 例（15 断言）；公开树 590 类 / 3,786 用例，0 失败；Checkstyle 不升。

### 4.218 第 566 轮：助手记忆分区文案收口到 `AssistantMemoryText`

新建 `data/AssistantMemoryText`（18 个方法：六个分区标题、六个筛选 tag、无匹配兜底标题、迁移用「偏好/经验」两个分类、迁移成功/失败/单区失败三条日志）；`AssistantMemory` 6 组替换覆盖全部 20 处中文字面量，**本文件中文字面量归零**，存储键 `asst:*` 保持不动；新增 `AssistantMemoryTextTest` 5 例（21 断言，含六个 tag 互不相同）；公开树 591 类 / 3,791 用例，0 失败；Checkstyle 不升。

### 4.219 第 567 轮：长期记忆自检文案收口到 `MemorySelfTestText`

新建 `MemorySelfTestText`（14 个方法：debug 限制与失败日志、三段标题横幅、四个分段标题、缺失/命中/总长、向量覆盖率与失败、默认两条查询词、查询结果与截断、查询失败）；`MemorySelfTest` 12 组替换覆盖全部 21 处中文字面量，**本文件中文字面量归零**，700 字的截断规则随结果行一起移入 helper；新增 `MemorySelfTestTextTest` 5 例（21 断言）；公开树 592 类 / 3,796 用例，0 失败；Checkstyle 不升。

### 4.220 第 568 轮：用户信息库日志收口到 `GmQaStoreText`

新建 `data/GmQaStoreText`（5 个方法：统一的「方法名 失败: 」DAO 日志、补档失败（无空格变体）、「需求：/需求:」两种前缀、补档数量回执）；`GmQaStore` 17 组替换覆盖 20 处中文字面量中的 19 处，**仅剩 SQL 里 `speaker='我'` 这一数据库取值不动**（属 schema 契约，不是文案）；新增 `GmQaStoreTextTest` 5 例（9 断言）；公开树 593 类 / 3,801 用例，0 失败；Checkstyle 不升。

### 4.221 第 569 轮：定时激活文案收口到 `AssistAutoRunnerText`

新建 `assistant/AssistAutoRunnerText`（14 个方法：跳过/完成/逐次失败/全失败/调度异常五条日志、没选服务商与主助手拉不起来、完整工具集行、会话回写头、自我激活与定时激活两种开场白、总开关关着解释）；`AssistAutoRunner` 13 组替换覆盖全部 19 处中文字面量，**本文件中文字面量归零**；`AssistAutoRunnerRunOnceStructureTest` 的 MAIN 三行与四处断言改为委托调用；新增 `AssistAutoRunnerTextTest` 5 例（15 断言）；公开树 594 类 / 3,806 用例，0 失败；Checkstyle 不升。

### 4.222 第 570 轮：群聊模板弹窗文案收口到 `GmTemplateText`

新建 `groupchat/GmTemplateText`（11 个方法：弹窗标题与说明、手填角色按前期/中期/收尾计数摘要、开发角色平铺与分阶段两套摘要、自定义模板区小标题与副标题、删除按钮/确认标题/确认正文/删除回执）；`GmTemplatePanel` 9 组替换覆盖全部 17 处中文字面量，**本文件中文字面量归零**；`GmTemplatePanelRolesTextStructureTest` 与 `GmTemplatePanelCustomCardsStructureTest` 的摘要与删除断言改为委托调用；新增 `GmTemplateTextTest` 5 例（13 断言）；公开树 595 类 / 3,811 用例，0 失败；Checkstyle 不升。

### 4.223 第 571 轮：历史对话弹窗文案收口到 `HistoryPanelText`

新建 `ui/HistoryPanelText`（14 个方法：空态、条目头（含「（当前）」与条数）、失败/记忆徽章、备注按钮、图片文档兜底、删除确认标题与正文、删除回执、备注清除/保存回执、备注弹窗标题/副标题/输入提示）；`HistoryPanel` 13 组替换覆盖全部 17 处中文字面量，**本文件中文字面量归零**；新增 `HistoryPanelTextTest` 4 例（15 断言）；公开树 596 类 / 3,815 用例，0 失败；Checkstyle 不升。

### 4.224 第 572 轮：工具摘要文案收口到 `ToolSummaryText`

新建 `ai/ToolSummaryText`（12 个方法：历史检索/网页搜索/抓取/需求清单/历史问答五种计数行，收敛确认与拒绝、弃权与拒绝、成功兜底、带冒号与纯「失败」两种失败写法）；`ToolSummary` 9 组替换覆盖全部 17 处中文字面量，**本文件中文字面量归零**；既有 `ToolSummaryTest` 的逐字断言全部保持原样并通过；新增 `ToolSummaryTextTest` 4 例（13 断言）；公开树 597 类 / 3,819 用例，0 失败；Checkstyle 不升。

### 4.225 第 573 轮：文档入库与两条补录日志收口到 `DocKnowledgeWriterText`

新建 `data/DocKnowledgeWriterText`（12 个方法：分片向量失败日志、写入成功日志与 toast、写入失败日志、截断标记、补录完成日志与 toast、补录失败、回填完成/失败、批量附件包裹前缀、静默写入失败）；`DocKnowledgeWriter` 11 组替换（向量失败日志两处同串一次替换）覆盖全部 18 处中文字面量，**本文件中文字面量归零**；`DocKnowledgeWriterStructureTest` 六处断言与 `EmbeddingLogTextStructureTest` 一处断言改为委托调用；新增 `DocKnowledgeWriterTextTest` 4 例（12 断言）；公开树 598 类 / 3,823 用例，0 失败；Checkstyle 不升。

### 4.226 第 574 轮：重试提示文案收口到 `GmRetryPolicyText`

新建 `groupchat/GmRetryPolicyText`（5 个方法：成员名空的「该角色」兜底、限流可重试/限流用尽、普通失败可重试/用尽；冷却时长由调用方格式化后传入）；`GmRetryPolicy.decide` 的四分支改为整句委托，覆盖全部 18 处中文字面量，**本文件中文字面量归零**；既有 `GmRetryPolicyTest` 的 contains 断言原样通过；新增 `GmRetryPolicyTextTest` 3 例（7 断言）；公开树 599 类 / 3,826 用例，0 失败；Checkstyle 不升。

### 4.227 第 575 轮：群聊消息查询失败日志收口到 `GmMessageStoreText`

新建 `data/GmMessageStoreText`（3 个方法：按 DAO 方法名拼「X 失败: 原因」、两条读取入口的中文前缀）；`GmMessageStore` 13 组替换把失败日志从 18 处中文字面量降到 5 处，剩下的 `speaker='我'`（4 处）与 `LIKE '%轮结束%' / '%直接进入第%'` 属于 SQL 匹配值，按数据层保留；新增 `GmMessageStoreTextTest` 2 例（4 断言）；公开树 600 类 / 3,828 用例，0 失败；Checkstyle 不升。

### 4.228 第 576 轮：手机感知库失败日志收口到 `PhoneStoreText`

新建 `data/PhoneStoreText`（14 个方法：events/buckets/snapshots/calls/notifications 的读写失败、聚合与 App 合计失败、归档清理与清空失败，外加应用名兜底「未知应用」）；`PhoneStore` 16 组替换覆盖全部 16 处中文字面量，**本文件中文字面量归零**；`PhoneStoreAppTotalsStructureTest` 一处 MAIN 行、`PhoneStoreRollupStructureTest` 一处 MAIN 行与一处 unknownApp 断言改为委托调用；新增 `PhoneStoreTextTest` 3 例（9 断言）；公开树 601 类 / 3,831 用例，0 失败；Checkstyle 不升。

### 4.229 第 577 轮：电脑端通知文案收口到 `DshNotifierText`

新建 `dsh/DshNotifierText`（16 个方法：连接/任务/审批三个渠道的名字与说明、任务完成/取消/失败三态标题、两条通知失败日志、工具名兜底与「工具：」行、审批标题、允许一次/拒绝两个按钮）；`DshNotifier` 14 组替换覆盖全部 16 处中文字面量，**本文件中文字面量归零**；`DshControlStructureTest` 只引用 `cancelApproval`，无需改；新增 `DshNotifierTextTest` 4 例（16 断言）；公开树 602 类 / 3,835 用例，0 失败；Checkstyle 不升。

### 4.230 第 578 轮：提示词预览弹窗文案收口到 `PromptPreviewText`

新建 `ui/PromptPreviewText`（11 个方法：生成中占位、标题、说明区四行、无历史提示、复制按钮与「还在生成/已复制 N 字」两种回执、带字数与 token 估算及关键词检索提示的页脚）；`PromptPreviewPanel` 7 组替换覆盖全部 15 处中文字面量，**本文件中文字面量归零**；新增 `PromptPreviewTextTest` 4 例（13 断言）；公开树 603 类 / 3,839 用例，0 失败；Checkstyle 不升。

### 4.231 第 579 轮：记忆工具回执与只读说明收口到 `MemoryToolText`

新建 `tools/MemoryToolText`（13 个方法：新增/替换/删除的校验与成功回执、删除条数、未知 action、记忆库两本归属标签、读取失败、只读说明）；`MemoryToolHandler` 9 组替换覆盖全部 15 处中文字面量（`没有匹配 old_text 的条目` 两处复用同一方法），**本文件中文字面量归零**；`MainActivityMiscToolStructureTest` 只锁 MainActivity 的 dispatch 行，无需改；新增 `MemoryToolTextTest` 3 例（13 断言）；公开树 604 类 / 3,842 用例，0 失败；Checkstyle 不升。

### 4.232 第 580 轮：自动回复时段描述收口到 `AutoReplyRuleText`

新建 `groupchat/AutoReplyRuleText`（9 个方法：星期名数组、每天/工作日/周末三种整周说法、单日前缀「周」、「（未选星期）」与「（次日）」后缀、读写规则两条失败日志）；`AutoReplyRule` 9 组替换覆盖全部 15 处中文字面量，**本文件中文字面量归零**，`DAY_NAMES` 仍对外暴露但由 helper 供值（TaskPanel 用法不变）；新增 `AutoReplyRuleTextTest` 4 例（11 断言）；公开树 605 类 / 3,846 用例，0 失败；Checkstyle 不升。

### 4.233 第 581 轮：审批页文案收口到 `DshApprovalText`

新建 `dsh/DshApprovalText`（9 个方法：标题、「操作：」行与「未知」兜底、参数区标题、底部说明、超时提示、倒计时行、断连与发送失败两条 Toast）；`DshApprovalActivity` 12 组替换覆盖全部 15 处中文字面量，**本文件中文字面量归零**；其中「✅ 允许一次 / ⛔ 拒绝」复用 `DshNotifierText`（通知栏与页面同一句），「已允许这一次 / 已拒绝」复用 `DshControlText.approvalAnswer`（与站内审批弹窗同一句）；新增 `DshApprovalTextTest` 4 例（11 断言）；公开树 606 类 / 3,850 用例，0 失败；Checkstyle 不升。

### 4.234 第 582 轮：备份摘要与用量行名收口到两个 helper

新建 `core/BackupSummaryText`（7 个方法：八张表显示名、「已备份/已恢复」两段首句与无计数回落句、导出位置提示、跳过/失败尾注）与 `core/TokenUsagePlanText`（9 个方法：四个主项与四个子项行名 + 关键词检索注记）；`BackupSummary` 6 组替换、15 处字面量归零，`LABELS` 仍对外暴露同一份数组；`TokenUsagePlan` 13 处行名全部改调用、字面量归零；新增 `BackupSummaryTextTest` 3 例（10 断言）与 `TokenUsagePlanTextTest` 2 例（9 断言），既有 `BackupSummaryTest`/`TokenUsagePlanTest` 不改一行仍全绿；公开树 608 类 / 3,855 用例，0 失败；Checkstyle 不升。

### 4.235 第 583 轮：输入框两个面板文案收口到 `PlusSheetText`

新建 `ui/PlusSheetText`（20 个方法：十格网格十个入口名、「＋ 新建对话 / 🕘 历史对话 / 🕘 历史对话（N）/ 📊 用量 / 主助手」五个图标变体、工具轮数标签与两条提示、忙碌提示）；`InputPlusSheet` 11 处、`AsstPlusSheet` 14 处中文字面量全部改调用，**两个文件中文字面量归零**；两个面板共用的「拍照/相册/文件/新建对话/历史对话」只维护一份；`AsstPlusSheetMorePageStructureTest` 的三条整句断言改为委托检查；新增 `PlusSheetTextTest` 3 例（20 断言）；公开树 609 类 / 3,858 用例，0 失败；Checkstyle 不升。

### 4.236 第 584 轮：助手弹窗与电脑任务卡片文案收口

新建 `ui/AsstDialogsText`（12 个方法：编辑重发标题/警告/按钮/两条校验提示、编辑备注标题与占位、角色提示词标题/说明/占位、恢复默认与回填提示）与 `ui/DshTaskCardText`（11 个方法：标题两层兜底、排队/执行两句占位、会话前缀、取消/详情/重发与两条结果 Toast）；`AsstDialogs` 13 处、`DshTaskCard` 13 处中文字面量全部改调用，**两文件归零**；卡片头复用 `DshControlText.taskDetailTitle(null)`（与详情弹窗同一句），「已投递」判定新增 `DshTaskText.deliveredOk(String)`（生成方与判定方同处）；新增 `AsstDialogsTextTest` 3 例（12 断言）与 `DshTaskCardTextTest` 3 例（11 断言）；公开树 611 类 / 3,864 用例，0 失败；Checkstyle 不升。

### 4.237 第 585 轮：实时气泡文案收口到 `LiveProcessBubbleText`

新建 `ui/LiveProcessBubbleText`（8 个方法：准备中/重新生成两态、思考/工具调用/回答三段标题、被摘掉重建日志、工具开始与工具返回两行）；`LiveProcessBubble` 11 处中文字面量全部改调用，**本文件归零**，字段初始值、重置、状态行与重建日志共用同一来源；`LiveProcessBubbleStructureTest` 的状态字段断言与「重建日志/三段标题」两条整句断言、`MainActivityLiveProcessViewsStructureTest` 的默认状态断言同步改为委托检查；新增 `LiveProcessBubbleTextTest` 4 例（11 断言）；公开树 612 类 / 3,868 用例，0 失败；Checkstyle 不升。

### 4.238 第 586 轮：管理员配置库失败日志收口到 `GmAdminStoreText`

新建 `data/GmAdminStoreText`（12 个方法：10 条「操作名 失败: 原因」、回滚那条带「顺序保持原样」、异常提问丢弃那条带长度/上限/样本）；`GmAdminStore` 12 处日志全部改调用，**本文件归零**；异常提问的三段拼接收成一个 `droppedQuestion(length, limit, shown)`；新增 `GmAdminStoreTextTest` 3 例（13 断言）；公开树 613 类 / 3,871 用例，0 失败；Checkstyle 不升。

### 4.239 第 587 轮：灵动岛文案收口到 `BrowserIslandText`

新建 `ui/BrowserIslandText`（7 个方法：中缝四段数值日志、量字样本、工具「已返回」行、双击/三连点失败日志、「思考」「完成」两态）；`BrowserIslandView` 12 处中文字面量全部改调用，**本文件归零**；「💭 正在思考」在分栏、整条、状态映射三处共用同一基础串，省略号仍由调用方拼；新增 `BrowserIslandTextTest` 5 例（11 断言）；公开树 614 类 / 3,876 用例，0 失败；Checkstyle 不升。

### 4.240 第 588 轮：生图与日记工具文案收口

新建 `tools/ImageToolText`（9 个方法：必填/密钥池两条校验、失败头与未知原因合成 `failed(cause)`、超时行、回执说明、两个型号说明与并发提示）与 `tools/DiaryToolText`（8 个方法：三条参数错误、默认标题格式、追加/新建两条回执、写入失败、read 缺失标题）；`ImageToolHandler` 12 处、`DiaryToolHandler` 12 处中文字面量全部改调用，**两文件归零**；`ImageToolHandlerGenerateStructureTest` 5 条、`DiaryToolHandlerDispatchStructureTest` 5 条整句断言改为委托检查；新增 `ImageToolTextTest` 4 例（12 断言）与 `DiaryToolTextTest` 3 例（8 断言）；公开树 616 类 / 3,883 用例，0 失败；Checkstyle 不升。

### 4.241 第 589 轮：生图客户端与电脑连接服务文案收口

新建 `ai/ImageGenText`（12 个方法：密钥池两条、提示词为空、请求/HTTP/无图/无 url/下载/落盘七条失败、空响应与落盘日志）与 `dsh/DshCompanionText`（12 个方法：前台通知标题与「准备连接…」、startForeground 失败日志、审批/取消两条 Toast、六个状态标题）；`ImageGen` 12 处、`DshCompanionService` 12 处中文字面量全部改调用，**两文件归零**；`ImageGenGenerateOneStructureTest` 的 7 条源码片段断言（含重复出现 4 对）改为委托检查；新增 `ImageGenTextTest` 4 例（12 断言）与 `DshCompanionTextTest` 3 例（11 断言）；公开树 618 类 / 3,890 用例，0 失败；Checkstyle 不升。

### 4.242 第 590 轮：网页/意图/读群三个工具的回执收口

新建 `tools/WebLinkToolText`（8 个方法：url 必填、更新/新增两条回执、写入失败、删除缺 title、已删除、找不到、action 非法）、`tools/IntentToolText`（9 个方法：地图 target 必填/已打开/无应用，短信参数/联系人缺失/已发出/发送失败/无权限回退/打开失败）与 `tools/GroupReadToolText`（9 个方法：列群说明、room 必填、找不到群、不发言标记、成员兜底、三种 note 结尾、群聊兜底名）；三个 Handler 共 33 处中文字面量全部改调用，**三文件归零**；新增三个测试类共 9 例（26 断言）；公开树 621 类 / 3,899 用例，0 失败；Checkstyle 不升。

### 4.243 第 591 轮：高德初始化、记忆回执、群聊房间页控件文案收口

新建 `core/AmapText`（12 个方法：地图/导航/定位/搜索四类隐私合规失败、四类 Key 设置失败、初始化完成、读签名失败、两条签名提示）、`tools/MemoryPlansText`（4 个方法：保存回执、两条 token 超限模板、self 笔记回执；「序/判/事/身份/笔记」分类键属落库数据，仍留调用方）与 `groupchat/GmRoomPagePanelText`（8 个方法：导出按钮、输入提示、上传/拍照两个图标文案、全屏编辑、加载更早计数行、群聊与实施方案两个兜底标题）；AmapHolder 与 GmRoomPagePanel 中文字面量归零，MemoryPlans 只剩分类键；新增三个测试类共 12 例（31 断言）；公开树 624 类 / 3,911 用例，0 失败；Checkstyle 不升。

### 4.244 第 592 轮：登录账号/密码框/助手历史三个弹窗文案收口

新建 `ui/SavedLoginsText`（8 个方法：标题/说明/空态/用户名兜底/使用次数/删除确认标题与正文/删除回执）、`ui/MaskedFieldText`（8 个方法：显示隐藏、剪贴板空、粘贴字符数、粘贴/粘贴说明、复制、全选、复制回执）与 `ui/AsstHistoryText`（5 个方法：读取失败、标题、空态、忙碌提示、切换回执）；三个文件共 30 处中文字面量归零；`AsstHistoryDialog` 的条目标题、预览兜底与备注按钮改为复用既有 `HistoryPanelText`；新增三个测试类共 12 例（28 断言）；公开树 627 类 / 3,923 用例，0 失败；Checkstyle 不升。

### 4.245 第 593 轮：手机采集标签、备份流程、实时成员卡片文案收口

扩展 `ui/PhoneAwarenessText`（+9 个方法：未知应用/本应用、正在充电两态、通话导入计数与失败日志、步数读取总量与失败日志、运动权限缺失提示）；新建 `data/BackupFlowText`（10 个方法：备份/恢复/生成三条路的进度、打开文件失败、三条失败提示、保存对话框失败、分享选择器标题与分享失败）与 `groupchat/GmLiveMemberCardText`（6 个方法：输入后缀、思考/工具/回复三段标题、降级计数、降级行前缀）；PhoneAwareness 与 BackupFlow 归零，GmLiveMemberCard 只剩「发言：/发言:」协议标记与思考正则；新增两个测试类共 8 例、扩展 `PhoneAwarenessTextTest` 1 例；公开树 629 类 / 3,932 用例，0 失败；Checkstyle 不升。

### 4.246 第 594 轮：麦克风采集、网页弹窗、文档抽取文案收口

新建 `voice/VoiceActivityText`（8 个方法：权限缺失、启动失败、初始化不可用/异常、读取错误码、环境声/非人声两条忽略、保存录音失败）、`ui/WebLinkDialogsText`（9 个方法：改名、删除确认标题与正文、删除回执、编辑标题、名称/网址占位、网址必填、保存回执）与 `core/DocExtractorText`（7 个方法：空文件、超 5MB、读取失败、二进制整句、扫描件 PDF、解码失败、乱码占比句）；三个文件共 27 处中文字面量归零；新增三个测试类共 12 例（9+10+9 断言）；公开树 632 类 / 3,944 用例，0 失败；Checkstyle 不升。

### 4.247 第 595 轮：点击录制层、定时任务服务、自动回复自检文案收口

扩展 `core/TapRecordingText`（+8 个方法：浮层三行提示、撤销/完成录制、松手删除、悬浮窗权限缺失、addView 失败；「清空重录」复用既有 `clearButton()`）；新建 `TaskRunnerText`（8 个方法：唤醒锁两日志、前台启动失败、任务执行失败、通知渠道名与说明、通知标题与正文）与 `AutoReplySelfTestText`（8 个方法：debug 限定、横幅、权限行、锁名、被占用跳过、服务已启动、两条启动失败）；三个文件共 26 处中文字面量归零；新增两个测试类共 8 例、扩展 `TapRecordingTextTest` 1 例；公开树 634 类 / 3,953 用例，0 失败；Checkstyle 不升。

### 4.248 第 596 轮：上下文用量面板、角色反馈面板、输入法切换文案收口

扩展 `core/TokenUsagePlanText`（+7 个方法：计算中、一次请求合计、上限/剩余前缀、上次请求模型实报、暂无占位、校准估算），面板标题复用 `PlusSheetText.tokenUsage()`；新建 `groupchat/GmFeedbackPanelText`（5 个方法：带未读数的标题、空态、成员兜底、复制按钮、复制回执，「群聊」复用 `GmRoomPagePanelText.fallbackTitle()`）；扩展 `core/ImeServiceLog`（+7 个方法：未启用、切换结果、切换失败、切回结果、切回失败、选择器失败、设置页失败；「已记住用户输入法」复用既有 `rememberedIme`）；三个文件共 24 处中文字面量归零；新增 `GmFeedbackPanelTextTest` 4 例，`TokenUsagePlanTextTest`、`ImeServiceLogTest` 各增 1 例；公开树 635 类 / 3,959 用例，0 失败；Checkstyle 不升。

### 4.249 第 597 轮：主助手定时激活、对话压缩、群聊文档库日志收口

新建 `AssistTimerText`（7 个方法：唤醒锁失败、前台失败、执行失败、渠道名与说明、通知标题与正文）、`data/CompactorText`（4 个方法：开始压缩收 token 与断点、空结果、完成收字数与断点、异常前缀）与 `data/GmDocStoreText`（6 个方法：建表/分组列表/单房间列表/单篇/分块读取/预览失败，分块失败把 off 留给调用方）；AssistTimerService 归零，Compactor 只剩转写角色标签「用户」，GmDocStore 只剩建表 SQL 的「（已删除的群）」兜底值；新增三个测试类共 12 例；`CompactorCompactStructureTest` 四条日志断言改委托；公开树 638 类 / 3,971 用例，0 失败；Checkstyle 不升。

### 4.250 第 598 轮：发送链路、消息附件按钮、任务面板残留文案收口

新建 `chat/ChatSendText`（8 个方法：读取文档中、两条读取失败、图片/文档/附件兜底名、两条附件读取日志）与 `ui/MessageMediaText`（4 个方法：查看/收起图片、文档标题带字数、收起标题）；扩展 `core/CommonLabels.create()` 与 `core/AutoReplyText.openSettings()/reminderFailed()`。ChatSendPipeline 只剩 4 处写给模型的协议/提示（过长截断、【文档：、请看、这些附件），MessageMediaViews 归零，TaskPanel 只剩 `s.contains("没动")` 这条状态判断；新增两个测试类各 4 例（10+7 断言），AutoReplyTextTest 补 1 例、CommonLabelsTest 补 1 条断言；`ChatSendPipelineStructureTest` 四条、`MessageMediaViewsImageStructureTest` 两条改委托，`AutoReplyTextStructureTest` 的委托计数 31→34；公开树 640 类 / 3,980 用例，0 失败；Checkstyle 不升。

### 4.251 第 599 轮：联网工具参数、执行校验日志、记忆/子智能体仓库日志收口

新建 `tools/WebToolText`（4 个方法：query/url 必填、未知工具、未知日期）、`ai/ReplyNudgeText`（5 个方法：标签兜底、界面「没执行」提示、三类校验日志收参数与截断后片段）、`data/SubAgentStoreText`（6 个方法：档位兜底、配置读写失败、内置失败、提示词同步版本、内置完成收名字）与 `data/MemoryStoreText`（2 个方法：向量清单失败、恢复误归档失败）；扩展 `ai/AiWebSearchText.searchFailed()`。WebToolHandler 只剩两条工具协议 note，ReplyNudge 归零，SubAgentStore 只剩种子数据「屏幕操作员」，MemoryStore 只剩分类键与 SQL；新增四个测试类共 15 例，`SubAgentStoreEnsureBuiltinsStructureTest` 三条断言改委托；公开树 644 类 / 3,995 用例，0 失败；Checkstyle 不升。

### 4.252 第 600 轮：群聊保活通知、系统提示词编辑弹窗、气泡折叠区与选择器文案收口

新建 `GroupDiscussServiceText`（6 个方法：两条启动/前台日志、渠道名与说明、通知标题与正文）、`ui/SystemPromptEditorText`（4 个方法：标题、字数、说明、占位示例）；扩展 `AssistantText.memoryStoreSection(int)`、`TaskModelPickerText.filled()`、`SecretMaskText.empty()`、`StreamDiagText.iterationStart()`。GroupDiscussService、SystemPromptEditorDialog、MessageSectionsView、ProviderPicker、ThinkLevelPicker 全部归零（其中 ThinkLevelPicker 改用 `ReasoningText.levelNamesSimple()`，ProviderPicker 复用 `TaskModelPickerText`/`ProviderChoiceText`，气泡折叠区复用 `AssistantText`），AiClient 只剩提示词/正则/日期表等 20 处；新增两个测试类 7 例，四组既有测试补 4 例，`AiClientStreamTurnPumpStructureTest` 与 `StreamDiagTextStructureTest` 同步委托；公开树 646 类 / 4,006 用例，0 失败；Checkstyle 不升。

### 4.253 第 601 轮：四个数据仓库日志、联系人权限提示、编辑重发与管理员实时卡文案收口

新建 `data/UserDocStoreText`（6 个方法：单篇/列表/标题查询/分块读取/删除/更新失败，分块失败收 off）、`data/GmPoolStoreText`（6 个方法：两个记忆读写失败、额度拒绝收 tok 与 cap、三项池日志）、`data/WebLinkStoreText`（5 个方法：未命名兜底与四条读写日志）、`data/PerceptionTreeStoreText`（5 个方法：节点/归档读写改日志）、`groupchat/ContactsText`（3 个方法：读写权限提示、无名兜底）；扩展 `AsstDialogsText.editResendWarn(boolean)` 与 `GmLiveMemberCardText.adminThinking()`。UserDocStore、GmPoolStore、WebLinkStore、PerceptionTreeStore、ContactsHelper、EditResendDialog、GmLiveAdminCard 全部归零（编辑弹窗的标题/空内容/按钮复用 `AsstDialogsText`，管理员卡的分区标题与降级前缀/计数复用 `GmLiveMemberCardText`）；新增五个测试类 13 例，`AsstDialogsTextTest` 与 `GmLiveMemberCardTextTest` 各补 1 例，两个实时卡结构测试同步改委托；公开树 651 类 / 4,021 用例，0 失败；Checkstyle 不升。

### 4.254 第 602 轮：语音网关、后台主助手、任务调度与四个数据层日志收口

新建 `ai/VoiceGatewayText`（4 个方法：转写完成收毫秒与片段、空结果、模型未就绪、合成失败前缀）、`assistant/AsstTurnText`（3 个方法）、`core/TaskSchedulerText`（3 个方法）、`data/GmRoomStoreText`（2 个方法：孤儿清理收房间数与行数、失败）、`data/WebLoginStoreText`（4 个方法）、`data/DiaryStoreText`（5 个方法）、`data/AppDatabaseText`（4 个方法：版本降级收新旧版本、三条建表失败）；扩展 `AssistTimerText`（3 个方法：无待触发、下次时间收时间与分钟、排程失败）。VoiceGateway、AsstTurn、TaskScheduler、GmRoomStore、WebLoginStore、DiaryStore、AppDatabase、AssistTimer 全部归零；新增七个测试类 15 例、`AssistTimerTextTest` 补 1 例，`VoiceGatewayStructureTest` 四处断言改委托；公开树 658 类 / 4,037 用例，0 失败；Checkstyle 不升。

### 4.255 第 603 轮：悬浮球服务、图片轮播、消息列表、记忆整理、向量接口与知识库日志收口

新建 `FloatBallServiceText`（4 个方法：通知标题/正文、渠道名/描述）、`ui/ImageGenSectionText`（2 个方法：页码指示收索引与总数、标题收张数）、`ui/MessageListText`（2 个方法：新对话提示、展开更早收条数）、`ai/MemoryConsolidationText`（3 个方法：空响应/结构异常/非 JSON）、`data/EmbeddingClientText`（3 个方法：无 Key、无 data、无 embedding）、`data/KnowledgeStoreText`（2 个方法：回填发送时间失败、列文档失败）；扩展 `AssistTimerText`（3 个方法：到点、前台服务退回、执行失败）与 `assistant/TaskRunnerText`（3 个方法：触发收任务 id、前台服务退回、执行失败）。未知模型名复用 `ModelLabel.unknownModel()`，「未命名文档」复用 `ImportStatusText.unnamedDocument()`；FloatBallService、ImageGenSectionView、MessageListRenderer、MemoryConsolidation、EmbeddingClient、KnowledgeStore、AssistTimerReceiver、TaskAlarmReceiver 全部归零；新增六个测试类 12 例、`AssistTimerTextTest` 补 3 条断言、`TaskRunnerTextTest` 补 1 例，`MemoryConsolidationStructureTest` 三条断言改委托；公开树 664 类 / 4,050 用例，0 失败；Checkstyle 不升。

### 4.256 第 604 轮：无障碍截图、开机重排、子智能体服务商、声纹闸门、加密降级、角色提案、播放按钮与回复标题收口

新建 `assistant/AsstProviderStoreText`（3 个方法：读失败、写失败、模型数后缀收数量）、`core/SecretBoxText`（2 个方法：加密降级、解密失败）；扩展 `tools/AccessibilityToolText`（3 个方法：截图保存失败、系统拒绝收错误码、截图异常）、`core/TaskSchedulerText`（1 个方法：收到广播收 action）、`core/VoiceprintText`（1 个方法：声纹拒绝收百分比）、`groupchat/GmProposalNotices`（2 个方法：添加多角色收数量与名单、添加单角色）、`voice/SpeechPlaybackText`（2 个方法：继续/暂停）、`AssistantText`（1 个方法：回复标题收字数，`longReplyHead` 改为复用）、`core/TokenUsagePlanText`（1 个方法：实测耗时收毫秒）、`core/CommonLabels`（1 个方法：知道了）。回复栏标题复用 `GmMessageText.replySection()`；AssistantAccessibilityService、BootReceiver、AsstProviderStore、VoiceprintGate、SecretBox、GmProposalBuilder、MessagePlayControls、MessageBodyView、ReplyHeaderView、TokenUsageDialog、StyledDialog 全部归零；新增三个测试类 5 例、四个既有测试类各补 1 例，另有三个测试类补断言；公开树 667 类 / 4,059 用例，0 失败；Checkstyle 不升。

### 4.257 第 605 轮：唤醒屏幕、备份恢复、编辑消息、附件上限、离线识别与四个数据层失败日志收口

新建 `core/ScreenWakeText`（1 个方法：点亮屏幕失败）、`data/DbBackupText`（1 个方法：恢复某表一行失败收表名）、`ui/AttachmentSlotsText`（1 个方法：附件上限收数量）、`voice/OfflineAsrText`（2 个方法：模型已加载收文件名、加载失败收异常）、`data/GmMemberStoreText`（1 个方法）、`data/GmTemplateStoreText`（1 个方法）、`data/ScheduledTaskStoreText`（1 个方法）、`data/TapScriptStoreText`（2 个方法）；扩展 `groupchat/GmShellText`（1 个方法：编辑消息标题）。ScreenWake、DbBackup、GmFullScreenEditor、AttachmentSlots、OfflineAsr、GmMemberStore、GmTemplateStore、ScheduledTaskStore、TapScriptStore 全部归零；新增八个测试类 10 例、`GmShellTextTest` 补 1 例，`AttachmentSlotsStructureTest` 一行断言改委托；公开树 675 类 / 4,070 用例，0 失败；Checkstyle 不升。

### 4.258 第 606 轮：工具日志标题、自动回复通知与群聊阶段名收口

新建 `core/ToolCallSummaryText`（3 个方法：标题前缀、搜索收次数、抓取收次数）与 `groupchat/GmPhaseText`（1 个方法：四阶段名收编号）；扩展 `auto/AutoReplyText`（3 个方法：拦截通知渠道描述、通知标题、通知正文收原因）与 `auto/AutoReplyLog`（2 个方法：记录拦截失败、发提醒失败）。ToolCallSummary 与 AutoReplyNotice 归零（5+6 处）；Convergence 的 `phaseName` 改委托后从 8 处降到 4 处（剩余四条是给模型的阶段指令，按提示词豁免）；`channelName` 复用 `AutoReplyText.channelName()`；新增两个测试类 4 例，`AutoReplyTextTest` 补 1 例、`AutoReplyLogTest` 补 2 条断言；公开树 677 类 / 4,075 用例，0 失败；Checkstyle 不升。

### 4.259 第 607 轮：设置页平板两列布局外提到 ui/TabletSettingsLayout

把 MainActivity 里的平板设置布局整段（快照、还原、部件收集、入口两两排、五段分两栏）搬进 `ui/TabletSettingsLayout`：`Host` 只暴露 `activity()`、`dp()`、`isWideLayout()`、`collapseContent()`、`phoneAwarenessView()`，`applyForOrientation()` 按宽窄屏进入两列或按原顺序还原。MainActivity 只保留字段、匿名 Host 与一行委托，9,292 → 9,132 行（净减 160）；入口 id、五个 section key、两栏目标序列 `{colL, colR, colL, colR, colL}`、`entries < 4 || sections < 5 || save == null` 的失败闸门逐字保留。`PlatformLogTextStructureTest` 与 `SettingsSectionTextStructureTest` 的两条委托断言改为读新文件；新增 `TabletSettingsLayoutStructureTest`（4 例）锁拼装顺序、还原顺序、Host 解耦与 MainActivity 去残留。公开树 678 类 / 4,079 用例，0 失败；Checkstyle 5,037 → 5,018（新类 0 违规，MainActivity 少 19 条）。

### 4.260 第 608 轮：输入法通道弹窗外提到 ui/ImeChannelDialog

把 MainActivity 里的「打字通道」弹窗整段搬进 `ui/ImeChannelDialog`（215 行）：`Host` 只暴露 `activity()`、`dp()`、`isRestoreAfterTyping()`、`setRestoreAfterTyping()`、`toast()`、`bgExecute()`、`typeViaImeChannel()`；`show()` 仍按「三项状态探测 → 摘要 → 动态动作表 → 逐行按钮 → 关闭按钮 → 显示」执行，授权重试、切回开关、立即切回、自测与电池优化两项（`isIgnoringBatteryOptimizations` / `requestIgnoreBatteryOptimizations`）一起搬走。MainActivity 只保留字段、匿名 Host 与三处调用点，9,132 → 8,996 行（净减 136）；动作表顺序（未启用才出现「去开启」、无静默权限才出现「重试授权」，随后切回开关/立即切回/自测）、`getMainLooper().postDelayed(..., 3000)`、`pm grant` 命令串、`dp(8)`/`dp(12)` 间距逐字保留。原 `MainActivityImeChannelDialogStructureTest` 改名并搬到 `ui/ImeChannelDialogStructureTest`（10 例，新增 Host 解耦与 MainActivity 去残留断言）；`ImeChannelTextStructureTest`、`ImeChannelTextActionsStructureTest`、`ImeChannelTextFeedbackStructureTest`、`GuideTextStructureTest`、`TailTextStructureTest` 的委托断言改读新文件。公开树 678 类 / 4,081 用例，0 失败；Checkstyle 5,018 → 5,015（新类 0 违规）。

### 4.261 第 609 轮：附件选择浮层外提到 ui/AttachmentPickerPopup

把 MainActivity 里输入框旁的附件浮层整段（半透明遮罩、圆角浮层、三个幽灵按钮、间距与取色）搬进 `ui/AttachmentPickerPopup`：`Host` 只暴露 `activity()`、`dp()`、`col()`、`launchCamera()`、`openGallery()`、`launchDocSendPicker()`；类自己持有 `popup`/`scrim`，首次 `show()` 挂到内容根，之后只切可见性，`hide()` 只置 GONE、不销毁视图。MainActivity 只保留 `imagePicker` 字段、匿名 Host 与两处调用点，8,996 → 8,928 行（净减 68）；三个入口顺序（拍照/相册/文件）、`0x22000000` 遮罩、`dp(14)` 圆角、`dp(1)` 描边、`bottomMargin dp(120)`/`rightMargin dp(14)`、按钮 13sp/幽灵底/`dp(4)` 外边距逐字保留。`AttachPickerTextStructureTest` 的三条按钮断言改读新文件；新增 `AttachmentPickerPopupStructureTest`（7 例：构建顺序、二次 show 只切可见性、按钮样式、hide 不销毁、Host 解耦、MainActivity 去残留、换行符）。公开树 679 类 / 4,088 用例，0 失败；Checkstyle 5,015 → 5,012（新类 0 违规）。

### 4.262 第 610 轮：图片落地外提到 data/ImageStore

把 MainActivity 的 `loadImageAsBase64(Uri)`（探测图头 → 按 768 长边成倍降采样 → 超长等比缩 → JPEG 82 → Base64，finally 回收两张位图）与 `saveImageFile(base64)`（写 `files/imgs/img_<时间戳>.jpg`）搬进 `data/ImageStore`（138 行）。采样与目标尺寸拆成 `sampleSize(width, height, maxSide)` / `targetSize(width, height, maxSide)` 两个纯函数，JVM 直接覆盖 6 组边界（0/负数、恰好 1536、4000×3000→4、8000×6000→8、横竖等比、最小 1 像素）；`probeSampleSize` 只读图头，异常仍向上抛以保持「探测失败=整条读取失败」的原行为。MainActivity 只留四处调用（`ImageStore.load(this, uri)` 与三处 `ImageStore.save(this, ...)`），8,928 → 8,860 行（净减 68）。新增 `ImageStoreTest`（6 例）与 `ImageStoreStructureTest`（6 例：常量、探测、解码回收、保存路径、MainActivity 去残留、换行符）；过程中 `ArchitectureMethodBudgetTest` 先抓到新类 `load` 仍 ≥55 行，拆出 `probeSampleSize` 后才绿。公开树 681 类 / 4,100 用例，0 失败；Checkstyle 5,012 → 5,007（新类 0 违规）。

### 4.263 第 611 轮：知识库检索外提到 data/KnowledgeSearch

把 MainActivity 的 `collectKnowledgeHits`（关键词 `searchKnowledgeLike` 8 条 → 已命中 id 记进 `seen` → 非预览且开启向量时嵌查询 → 余弦排序补最多 5 条且 ≥0.35）与 `appendKnowledgeHits`（按 token 预算拼「[知识库 标题 #片号] 正文」，第一条无论多长都放）搬进 `data/KnowledgeSearch`（103 行）：`Host` 只暴露 `db()`、`settings()`、`previewNoSideEffects()`、`markPreviewKnowledgeKeywordOnly()`、`estimateTokens()`；`loadKnowledgeContext` 只留「库空即返回 → 预算 → collect → append」。MainActivity 8,860 → 8,816 行（净减 44）。规则逐字保留：预览时强制纯关键词、向量只在非预览且开启时算、`k.embedding == null || seen.contains(k.id)` 跳过、`Math.min(5, ...)`、`sim < 0.35d` 跳过。原 `MainActivityKnowledgeContextStructureTest` 改为双文件读取（主流程四步 + 新类 collect 先于 append + Host 解耦），`EmbeddingLogTextStructureTest`、`ImportStatusTextStructureTest`、`TailTextStructureTest` 的三条委托断言改读新文件。公开树 681 类 / 4,102 用例，0 失败；Checkstyle 5,007 → 5,001（新类 0 违规）。

### 4.264 第 612 轮：会话上下文切窗外提到 data/ContextSlicer

把 MainActivity 的 `buildContextByTokenBudget` 两个重载（读本会话最近 1000 条 → 去掉锚点 `excludeId` → 从最新往回按 `shortTermBudgetTokens`（≤0 兜底 40 万）保留、第一条无论多长都留 → 允许时后台 `Compactor.compactIfNeeded(..., 40, convId)` → 摘要行改写为 `user` 角色并放最前）搬进 `data/ContextSlicer`（120 行）：`Host` 只暴露 `db()`、`context()`、`settings()`、`conversationId()`、`estimateTokens()`、`runBg()`；`build(excludeId, allowCompaction=false)` 仍是「只读切片、不顺手写库」的口径。MainActivity 8,816 → 8,777 行（净减 39）。顺序与参数逐字保留（trim 先于 compact、摘要只从 `recent` 取、`alreadyUsed` 累加保持原样）；新增 `ContextSlicerStructureTest`（7 例），三个既有结构测试的四条调用点断言同步改为 `contextSlicer.build(...)`。公开树 682 类 / 4,109 用例，0 失败；Checkstyle 5,001 → 4,999（新类 0 违规）。

### 4.265 第 613 轮：折叠段限高包装外提到 ui/CollapseContentWrapper

把 MainActivity 的 `wrapCollapseContent`（已包过按 tag=wrapped 原样返回；否则把内容从父容器取出、把背景/内边距/高度搬到新的 `NestedLimitScrollView`、按原 index 插回、记 tag；高度上限 = 屏高 62% 且不低于 360dp；任何 Throwable 都退回原 View）搬进 `ui/CollapseContentWrapper.wrap(ctx, content)`（70 行）。MainActivity 只留一行委托，8,777 → 8,732 行（净减 45）；`PhoneAwarenessSection.Host` 的 `wrapCollapseContent` 接口与调用点不变。新增 `CollapseContentWrapperStructureTest`（6 例：已包/非 ViewGroup 短路、原槽位与外观搬运、62%+360dp 上限、异常退回、MainActivity 仅委托、换行符）。公开树 683 类 / 4,115 用例，0 失败；Checkstyle 4,999 → 4,997（新类 0 违规）。

### 4.266 第 614 轮：选完文档的去向外提到 chat/DocImportFlow

把 MainActivity 的 `handleDocSendResult`（取 Uri → 持久化授权 → 写入流水线待发 → 刷新发送键 → 读显示名；有群聊目标则清待发 Uri、状态行「正在读取文档」、后台抽文本后回主线程插 `\n📎【名字】\n正文`；否则登记附件；两支出错只提示）搬进 `chat/DocImportFlow`（119 行）：`Host` 暴露 `context()`、`takePersistablePermission()`、`pipeline()`、`updateSendButtonMode()`、`displayName()`、`groupTarget()`、`appendGroupInput()`、`setStatus()`、`toast()`、`runBg()`、`runUi()`、`addAttachment()`；`handle` 只做装配与按目标分派，`intoGroupInput` / `readAndAppend` / `asPendingAttachment` 各自成段。MainActivity 8,732 → 8,710 行（净减 22）。群聊目标在进入时捕获一次（与原 `final EditText target = gmAttachTarget` 一致），流一定 close、`DocImportNote.prepare` 与截断/完整两种提示逐字保留。新增 `DocImportFlowStructureTest`（7 例）；`ImportStatusTextStructureTest` 的七条断言与两条计数改读新文件，`ChatSendPipelineStructureTest` 的「picker 必须喂流水线」改读新文件。公开树 684 类 / 4,122 用例，0 失败；Checkstyle 4,997 → 4,996（新类 0 违规）。

### 4.267 第 615 轮：字面量收敛审计与文案持有类纯度守卫

对公开树 `app/src/main/java` 做了一次全量中文字面量审计：含中文字面量的文件 321 个、共 6,420 条；按持有类后缀（`Text`/`Log`/`Notices`/`Prompts`/`Rules`/`Labels`/`Catalog`/`Library`/`Schema`/`Registry` 等）排除后，只剩 62 个文件 / 439 条，且全部落在提示词持有者（`GmSpeakPrompt`、`GmPhantomClaim`、`GmContextBuilder`、`GmClarifyPrompt`、`MemoryConsolidatePrompt`、`AdminSystemPrompt`、`VisionUserPrompt`、`InterruptedReplyContext`）、通知/回执持有者（`GmToolReplies`、`GmQuestionBoard`、`GmPhaseNotice`、`GmMinorityNotice`、`TapRecordingNotes`、`DocImportNote`、`DocImportSummary`）、映射表（`AppNameResolver`、`MemoryStore` 分类键）与协议标记（`MarkerStripper`、`ChatSendPipeline`、`SettingsValues`）——即收集阶段定义的豁免类别，没有新的业务类文案。据此新增永久守卫 `TextHelperPurityStructureTest`（3 例）：按后缀遍历全树（≥200 个持有类），除三个写明理由的例外（`core/SpeechErrorText` 用 `SpeechRecognizer` 错误码常量、`groupchat/AutoReplyNotice` 本身是通知构建器、`ui/SubAgentLog` 是 SharedPreferences 存储）外，文案持有类不得 `import android.`，保证它们能在 JVM 上直接跑；例外清单固定为 3 条，新增必须改测试并在评审里说明。公开树 685 类 / 4,125 用例，0 失败；Checkstyle 4,996 不变。

### 4.268 第 616 轮：开源就绪文档收尾

本轮只改文档，不动代码。修正 README 首段的体量数字（旧写「约 7.9 万行 Java / 96 个源文件」，实测 571 个主源码文件 / 116,906 行，另有 687 个测试文件 / 78,866 行）；补明文 CI 现状——仓库里只有 `.github/workflows/ci.yml`（GitHub Actions），而公开仓库托管在 Gitee、个人公开仓库没有默认托管 CI，因此 PR 的合并依据是本地 `scripts/verify.sh` 全绿（`docs/CI.md` 已有同一说明，本轮把它补进 README 与 CONTRIBUTING）；并在 CONTRIBUTING 写明覆盖率口径：`coverageGate` 只统计 JVM 单测可跑的纯 Java 部分，framework 类在 JVM 下返回默认值，该百分比不代表设备集成覆盖率。测试数与 Checkstyle 均不变（公开树 685 类 / 4,125 用例，Checkstyle 4,996）。验证时还发现 `verify.sh` 的 lint 门禁报出 2 个「新增」错误：r607 的 `TabletSettingsLayout` 与 r608 的 `ImeChannelDialog` 把代码搬走后，`app/lint-baseline.xml` 仍指向 `MainActivity` 的旧位置；已把两条基线条目的文件、行号与 `errorLine` 改指新位置（问题总数仍 1,016），无代码或行为改动。

## 5. 不能碰的边界（重构时强制执行）

1. **applicationId / namespace / 数据库 schema / 权限声明 / 现有组件的完整类名**，不改。
2. **Android 组件不搬家。** 下面这些类必须留在 `com.linyuan.app`（或保留旧 FQN 的薄子类），因为组件的完整类名就是系统识别它的身份，改了会丢授权：
   - Activity：`MainActivity`、`DshPairActivity`、`DshApprovalActivity`（电脑端高风险操作的手机审批页；`buildUi` 117 → 10 行：createPage / createCard / addHeader / addArgsSection / addCountdown / addButtons / addNote / attachPage；`exported=false`，只能从 dsh 通知进入，真机无法手动拉起）
   - Service：`DshCompanionService`、`FloatBallService`、`AssistTimerService`、`TaskRunnerService`、`GroupDiscussService`、`AutoReplyService`（微信自动回复；记忆搜索 `searchMemory` 143 → 53 行，按四段检索拆成 searchMemoryKeyword / searchKnowledgeKeyword / embedQuery / searchMemoryVector / searchKnowledgeVector）
   - Receiver：`TaskAlarmReceiver`、`AssistTimerReceiver`、`BootReceiver`、`MemorySelfTest`（debug 专用，`exported=true`；`onReceive` 88 → 21 行：守卫里只判断 debuggable，线程体整体收进 `runSelfTest`，日志分段拆成 `logSections` / `logVectorCoverage` / `logQueries`；设备上用 `am broadcast -n com.voicecompanion.app/com.linyuan.app.MemorySelfTest -a com.linyuan.app.SELFTEST_MEMORY` 触发，19 行输出逐字一致，仅耗时数字不同）、`AutoReplySelfTest`
   - IME：`LinYuanImeService`
   - 无障碍：`AssistantAccessibilityService`
   - 通知监听：`PhoneNotificationListener`
   - Provider：`FileProvider`
3. **行为不变**：重构只搬代码，不顺手改逻辑、不改提示词、不改工具授权集合。
4. **注释跟着代码走**：MainActivity/AppDatabase/AssistantPanel/SubAgentRunner 里的注释记录了边界情况，搬方法时原样保留。
5. **不引框架**：不为了"规范"引入 androidx、Room、Hilt、Compose、协程。当前的纯 Java + 手写 View 是刻意选择。
6. **控制流密集的方法不硬拆**：例如 `ai/AiClient.chatWithToolsStream`（10 参重载，约 180 行）——循环里靠 `continue` / `break` / `return` 在「续写 / 纠正 / 工具轮 / 收尾」之间切换，硬拆要把 `continue` 换成标志位，那就是改行为。r133 已把其中可安全搬走的部分（消息装配、请求体、思考回填、续写回灌、结果拼装）抽成 12 个私有方法，剩下的循环骨架保持原样。同类还有 `data/DbSchema` 的版本迁移方法（展开的 DDL，必须整段执行）。

7. **明确不拆的 27 个长方法**（方法体 ≥55 行；审计口径见 §4.1）。这些方法的长度就是它们的写法本身，硬拆会把「一段连续的数据」或「一段连续的算法」切成碎片，反而更难核对；再跑扫描时它们应当原样出现，不要当成新候选（第 350 轮已把这份清单落成永久守卫 `ArchitectureMethodBudgetTest`：扫描 `app/src/main/java` 全部源文件，未登记且 ≥55 行即判红，清单里的失效条目也判红；包内可见的无修饰符方法同样计入）：
   - **版本迁移 DDL 5 处**：`data/DbSchema.applyV11ToV41GroupChat`（153）`applyV42ToV55Columns`（147）`applyRecentVersions`（113）`applyV2ToV9Schema`（105）`createGroupChatTables`（77）。迁移必须按版本顺序整段执行，拆开容易漏版本或错序。
   - **自绘 onDraw 3 处**：`ui/TechCardDrawable.draw`（72）`ui/BallWaveView.onDraw`（68）`ui/RippleView.onDraw`（58）。绘制顺序即语义，拆出去要传一堆局部坐标与画笔状态。
   - **工具目录 JSON 7 处**：`AutoReplyService.buildAutoReplyTools`（71）`tools/ToolRegistry.addBrowserPageTools`（70）`addMemoryCoreTools`（68）`addDocImageTools`（65）`addPhoneStatusTools`（64）`addAccessibilityTools`（56）`assistant/SubAgentRunner.buildManageTool`（58）。一份 schema 一段连续 literal，拆开反而看不清字段边界。
   - **提示词原文 2 段**：`core/AssistantPromptBlocks.businessWorkingLoop`（68，整段 text block 原文）`core/SystemPromptText.appendMemoryToolGuidance`（55，三个分支的 append 原文）。用户要求原文逐字录入，拆段会打乱阅读顺序。
   - **流式工具循环 1 处**：`ai/AiClient.chatWithToolsStream`（130）。循环里靠 `continue` / `break` / `return` 在「续写 / 纠正 / 工具轮 / 收尾」之间切换，可搬的部分在 r133 已经搬完（12 个私有方法），剩下的骨架按 §5.6 保持原样。
   - **页面 Host 接口适配器 4 处**：`groupchat/GroupChatManager.createRoomPageHost`（72）`createAdminPageHost`（61）、`MainActivity.messageListHost`（83）`callSessionHost`（64）。每个方法是一长串「把 Host 接口的每个方法接到 `this::xxx`」的一行委托，拆开就是把一份接口清单切成几段，核对「有没有漏接」时反而更容易漏；Host 接口增减时这里要能一眼看全。
   - **工具名分发表 1 处**：`groupchat/GmAdminToolHandler.handleAdminTool`（61）。整段就是「工具名 → 处理方法」的清单，拆开会让「支持哪些管理工具」不再能一次读完，新增工具时要在几处之间来回找（该方法是包内可见、无修饰符，守卫测试也已覆盖）。
   - **编排骨架 4 处**：`GroupChatManager.speakMemberWithRetries`（67）`runClarification`（65）`runAdminFailureTakeover`（60）`runDiscussionLoop`（58）。这是「重试 / 追问 / 失败接管 / 主循环」的调度本体：`break` / `continue` / `return` 与多个可变局部量互相纠缠，可搬的段落已在 r133 与 r291–r322 搬完，剩下的硬拆要把 `continue` 换成标志位，等于改行为（同 §5.6）。

## 6. 当前包结构（P1/P2 完成，长方法与类级拆分已收尾）

只搬**非组件类**；组件留在根包。移动过的类都保持行为不变，`MainActivity` 等仍用全限定名或 import 引用。

```
com.linyuan.app
├── MainActivity 及第 5 节列出的组件（保持不动）
├── core/          AppSettings, SecretBox, DocExtractor, ScreenWake, ImeSwitcher,
│                  AmapHolder, TaskScheduler, StyledDialog, Fmt,
│                  SystemPromptText（系统提示词：build 204 → 20 行，按语言/记忆三本/手机感知/群聊提示/感知树/dsh/工具规则分段）,
│                  SettingsPrefs,
│                  AssistantPromptBlocks（商业框架提示词 112 → 3 行：businessWorkingLoop + businessSurvivalGuide 两段原文拼接，`AssistantPromptBlocksTest#businessBlockTextIsStable` 用 SHA-256 锁住全文）, ProviderPickerPlans, MessageRenderPlan, EditableMessageText, AssistantReplyStored, VisionUserPrompt, TokenUsagePlan, DocImportNote, AiErrorText, InterruptedReplyContext, DurationMarker, AssistantStoredText, ToolCallSummary, DocImportSummary, BackupSummary, DocMessageStored, DurationText, RelativeTime, SettingsCarryOver
├── data/          AppDatabase 门面 + 按表拆出的 Store（WebLink/WebLogin/TapScript/ScheduledTask/
│                  UserDoc/Phone/DshTask/Message/Memory/Knowledge/Diary/GmAdmin/GmQa/
│                  GmRoom/GmMember/GmMessage/PerceptionTree），
│                  DraftStore, PerceptionStore（工具入口 handleTool 146 → 37 行：7 个 action 各一个 tool* 方法 toolTree/toolRead/toolAdd/toolUpdate/toolDelete/toolArchive/toolRestore，统一由原 try/catch 兜异常）, SubAgentStore（内置「屏幕操作员」提示词的正文搬到 `ai/ScreenAgentPrompt`，本类只剩存储/同步：文件 390 → 298 行）, DbCount（COUNT 查询统一收尾），
│                  AssistantMemory, MemoryConsolidator（`consolidateOne` 105 → 33 行：拼原文 buildDump（返回 `Dump` 持有 text+ids，纯标记消息只进 ids）/ 全量记忆清单 buildExistingList / 失败退避 reportFailure / 执行 add·update applyMemoryOps（计数用 `Applied`）/ 实体卡片 writeEntityCards；389 → 420 行）, MemoryExtractor, Compactor, EmbeddingClient
├── ai/            AiClient（fetchModelList 87 → 23 行，6 个具名成员：normalizeModelBaseUrl / buildModelCandidates / fetchModelsFromEndpoint / interpretModelResponse / parseModelIds + 私有载体 EndpointOutcome；12 条登记改写，行为由永久单测 `AiClientModelListSnapshotTest` 的 old* 副本差分 + SHA-256 锁死；设备上「一键获取模型」两个场景界面文本逐字相同）, ImageGen, ReasoningNegotiator, RepeatGuard, ReplyCut, ToolCallAssembler,
│                  SseLine（SSE 行解析）, ChatBody（请求体公共字段）, GmToolRules（群聊工具失败计数/反馈分类）,
│                  AdminToolCatalog（群聊管理员工具清单：build 323 → 30 行，18 个 `add*` 各自一个工具 schema）,
│                  SpeakToolCatalog（群聊成员工具清单：13 个 schema builder —— ask_user / report_to_user / read_questions / 用户档案 / 研究记忆 / 共享资料池 / 收敛确认 / 沉默轮 + 联网 + 拉人，从 AiClient 搬出 333 行）,
│                  GmSpeakPrompt（成员发言提示词：build 283 → 18 行，语言/身份/规则/阶段/工具表/材料额度/输出格式/收敛规则分段拼接）,
│                  ReplyNudge（只说不做三类纠正）
├── voice/         Tts（Provider 插座；开源版不内置任何语音合成实现）, OfflineAsr, VoiceActivityDetector（`loop` 83 → 38 行，采集链拆成 `adaptNoiseAndThreshold` / `countSilence` / `beginUtterance` / `rememberPreRoll` / `appendSpeechFrame`；阈值与静音计数的真公式由 `VoiceActivityDetectorThresholdBehaviorTest` 用反射锁死），
│                  VoiceprintManager, ImeTypingChannel（打字通道 `type` 100 → 59 行：输入/通道的跨线程等待收进私有 `TypeWait`（含发送回执闩），真正敲字与等「敲完」在 `typeAndWait`，发送失败文案在 `sendFailureText`）, WorkSound
├── assistant/     ExpertLibrary, PersonaLibrary, DevRoleLibrary, TemplateLibrary,
│                  AssistTimer, AssistFireTimes, AsstProviderStore,
│                  ManageSubAgentTool（handle 210 → 26 行，按 jobs/stop/create/update+delete 拆成私有方法）, SubAgentRunner, TaskRunner,
│                  AsstTurn（r183 从根包搬入；后台「让主助手跑一轮」的串行入口）,
│                  AssistAutoRunner（r184 从根包搬入；定时激活的无界面运行入口）
├── groupchat/     GroupChatManager, GmUiKit, GmProviderPanel, GmQaPanel, GmTemplatePanel,；GmRoomCreatePanel 的新建空白群聊弹窗 `promptNewRoom` 80 → 12 行（buildRoomInput / buildRoomBox / buildRoomButtonRow / addRoomCancelButton / addRoomCreateButton / createRoomDialog / wireRoomDialog；设备上 r103 与 r104 的「＋ 空白群聊」弹窗 4 个节点与整屏像素完全一致）；GmUiKit 的思考档位弹层 `showStyledThinkPicker` 88 → 15 行（buildThinkCard / buildThinkPopup / addThinkRows / showThinkPopup；设备上 r104 与 r105 的成员「🧠」弹层 19 个节点一致、差异只在状态栏）；GmUiKit 的通用单选弹窗 `showStyledListPicker` 88 → 13 行（buildListCardShell / addListTitle / addListScroll / addListRows / addListCancel / applyListWindow；设备上 r105 与 r106 的管理员「思考档位」弹窗 14 个节点一致、差异只在状态栏）；GmRoomCreatePanel 的「存为模板」弹窗 `saveRoomAsTemplate` 123 → 21 行（buildTemplateNameInput / buildTemplateBox / addTemplateTitle·Sub·MemberChip·NameField / buildTemplateRow / addTemplateCancel·Save / createTemplateDialog / wireTemplateActions；设备上 r106 与 r107 的弹窗 5 个节点一致、差异只在状态栏）；GmRoomSettingsPanel 的房间参数页 `showRoomSettings` 141 → 26 行（buildSettingsRoot / buildSettingsForm / 五个 add*Field / addNoIntervalSwitch / addLangPicker / addGlobalPromptField / addResetRulesButton / addSaveButton；设备上 r107 与 r108 的参数页 32 个节点与整屏像素完全一致）；GmUiKit 的模型多选弹窗 `showModelPicker` 167 → 24 行（已选集合 `modelPickerChecked` / 底板 `buildModelPickerBox` / 标题 `addModelPickerHeader` / 搜索 `addModelPickerSearch` / 计数 `addModelPickerCount` / 工具条 `buildModelPickerOps` / 列表 `buildModelPickerList` / 渲染闭包 `buildModelRender` / 搜索监听 `addModelPickerWatcher` / 工具条接线 `wireModelPickerOps` / 底部按钮 `buildModelPickerFooter` / 保存接线 `wireModelPickerDialog`；设备 A/B 未覆盖：唯一入口「一键获取模型」被 debug 包明文 HTTP 策略拒绝）
│                  GmUsagePanel, GmRolePickerPanel, GmMemberPanel, GmBatchPanel, GmPlanPanel,
│                  GmAdminModelPanel, GmFeedbackPanel, GmRoomSettingsPanel, GmRefineLivePanel,
│                  GmInquiryPanel, GmMessageCard, GmRoomListPanel, GmAdminPagePanel, GmRoomPagePanel,
│                  Convergence, RoomRun, RoomLiveBuf, GroupChatRules, GmText, GmContextBuilder, GmContextText, GmExportFlow, GmRoomCreatePanel, GmProposalBuilder,
│                  GmAdminToolHandler, GmAdminDb, GmRetryPolicy, GmRoundPlan, GmPhaseNotice, GmResumeAnchor, GmMinorityPhase, GmRoundEnd, GmToolText, GmToolLog, GmClarifyPrompt, GmPhantomClaim, GmGroupToolHandler, GmGroupDb, GmQuestionCollector, GmAdminPrompts, GmSpeakPacing, GmFullScreenEditor, GmImageVision,
│                  AutoReply, AutoReplyNotice, AutoReplyRule, ChatNotifier, ContactsHelper, PhoneAwareness（手机状态提示块 promptBlock 168 → 30 行：抬头 appendStatusHeadline / 步数网络 appendVitals / 日程 appendCalendarSoon / 使用桶 appendBuckets / App 用量 appendAppsToday / 短信 appendSmsToday / 当前播放 appendNowPlaying / 通知 appendNotifications / 常驻媒体 appendOngoingMedia / 通话 appendCalls / 最近事件 appendRecentEvents / 收尾声明 appendFactsFooter）
├── dsh/           DshClient, DshPairing, DshStore, DshNotifier, DshToolHandler
├── perception/    PerceptionView（主弹窗 show 107 → 33 行：外壳 buildBox / 标题+新建 addHeadRow / 画布+空态 addMap（MapCanvas 配对）/ 缩放行 addZoomRow / 底部行 buildBottomRow + addArchiveButton·addCloseButton / 窗口 applyMainWindow；归档页 showArchive 187 → 70 行：卡片 addArchiveCard 90 → 14 行（壳 buildArchiveCardShell / 标题 addArchiveCardTitle / 元信息 addArchiveCardMeta / 正文 addArchiveCardContent / 按钮行 addArchiveCardActions / 恢复或锁定提示 addArchiveRestoreOrNotice / 彻底删除 addArchivePurge；设备上插 1 条普通归档 + 1 条 _framework 旧拷贝，r96 与 r97 归档页 11 个节点逐字逐坐标一致、除状态栏时钟外像素 0 差异）/ 载入更早 addArchiveFooter / 弹窗尺寸 applyArchiveWindow；画布绘制 onDraw 106 → 22 行（根枝条 drawRootBranches / 子枝条 drawChildBranches / 根圆 drawRootCircle / 节点牌 drawNodes：卡片+内容点 drawNodeCard、标题 drawNodeTitle、收起展开点 drawNodeToggle）；节点编辑 showNodeEditor 126 → 19 行（buildNodeEditorBox / buildNodeEditorHeader / buildNodeFieldLabel / addNodeTitleField / addNodeContentField / addNodeEditorFooter / wireNodeSave / applyNodeEditorWindow；设备上 r89 与 r90 的「＋ 新建」弹窗 5 个节点一致、除时钟外像素 0 差异）；节点详情 showNodeDetail 132 → 19 行：buildDetailBox / addDetailPath / addDetailTitle / addDetailContent / addDetailMeta / 固定节点提示 addFrameworkLockNotice / 按钮行 addDetailButtons / applyDetailWindow）, PerceptionMapView（画布布局 relayoutInner 80 → 29 行：indexNodes 收索引 / measureNodes 量宽+深度 / computeColumnX 列坐标 / layoutRoots 摆根 / layoutRootCircle 根圆；设备上插一棵 4 层探针树，r84 与 r85 的画布区 0 像素差异，探针已删、sqlite_sequence 还原 1）, MemoryDim
├── ui/            HistoryPanel, DocsPanel（用户文档卡片 `buildDocCard` 80 → 12 行：外壳 + 标题 `addDocTitle` / 元信息 `addDocMeta` / 预览 `addDocPreview` / 按钮行 `addDocActions`，四个按钮各自 `doc*Button`，按钮间距走 `docActionParams`；设备上插探针文档后 13 个节点一致，「查看内容」「删除」两个弹窗文案一致），知识库卡片 `buildKnowledgeDocCard` 75 → 15 行：标题 `buildDocTitleView` / 副标题 `buildDocMetaView` / 按钮行 `buildDocButtonRow` / 四个按钮各一个 `add*DocButton`（删除的「确认 → 真删 → 双刷新 → toast」整段留在自己方法里）；设备上种一份三块正文的探针文档，卡片 + 查看内容 + 删除确认三屏节点逐字逐坐标一致、状态栏以下像素 0 差），AsstProviderPanel（服务商管理页 showManager 135 → 72 行：卡片 addProviderCard / 弹窗尺寸 applyManagerWindow；服务商编辑弹层 showAsstProviderEditor 301 → 41 行：外壳 buildEditorRoot / 标题 addEditorTitle / 三个输入框 addEditorFields（持有类 EditorFields 带 nameEd·urlEd·keyEd）/ 模型搜索框 addModelSearchBox / 模型区顶行 addModelOpRow（持有类 ModelOps 带 modelCount·mClear·mAll）/ 模型列表容器 addModelListBox（持有类 ModelBox）/ 渲染闭包主体 renderModelRows / 搜索联动 addModelSearchWatcher / 清空与全选 addModelOpListeners / 手动加模型 addManualModelRow / 一键获取与测试模型 addToolRow / 底部取消保存 addEditorFooter / 保存校验 wireEditorSave / 弹窗展示 showEditorDialog；设备上 r135 拆分前后两个包在「服务商编辑弹层」上 26 个节点、整份界面树 8774 字节逐字一致、正文区像素 0 差异，只差状态栏时钟 259 px）, TimerSheet（时间点编辑 `editUserTimeEntry` 97 → 17 行：buildTimeEntryShell / addTimeEntryTitle / addTimeButton / addTimeNoteLabel / addTimeNoteField / addTimeEntryButtons / applyTimeEntryWindow；设备上 r95 与 r96 的「添加时间」弹窗 6 个节点一致、除时钟外像素 0 差异；定时面板 `show` 536 → 68 行：外壳 `buildRootShell` / 滚动体 `buildScrollBody` / 总开关 `buildMasterSwitch` / 三段自刷新列表 `buildTimesRefresher`·`buildJobsRefresher`·`buildDaysRefresher`（各自再拆 `addUserTimeRows`·`addUserTimeRow`·`addSelfTimeRows`·`addSelfTimeRow`、`fillJobs`·`addJobRow`、`fillDays`·`addDayToggleRow`·`addDayChips`）/ 失败记录 `buildFailSection` / 取消保存行 `buildButtonRow` / 窗口 `applyAndShow`；设备上 r83 与 r84 各跑两遍同一串操作，开面板/按星期选/点星期/回每天四个状态的 18·26·18·18 个节点逐字逐坐标一致，保存与取消都只关窗，prefs md5 不变；时间滚轮弹窗 pickTime 114 → 16 行：buildTimePickerRoot / addWheelPickers / addTimeFooterButtons / applyTimePickerWindow）, TaskPanel, MemoryPanel,；SubAgentManagerPanel 的子智能体列表 `buildSubAgentList` 79 → 15 行（addEmptySubList / buildSubCard / buildSubCardShell / addSubName / addSubLogButton / addSubEditButton / addSubDeleteButton；设备上 r101 与 r102 的子智能体弹窗 6 个节点一致、差异只在状态栏）；思考档位弹窗的模型清单 `addModelList` 109 → 25 行（`createModelListBox` / `renderModelList` / `toggleModelList` 三个私有方法，两个闭包体收成单行 lambda 调用点；设备上插一条探针服务商让清单可展开，弹窗收起态 10 个节点与展开态 18 个节点逐字逐坐标一致，状态栏以下 0 像素差）
│                  SubAgentManagerPanel（子智能体运行记录 `buildSubAgentLog` 83 → 13 行：空态 `emptyLogView` / 卡片外壳+展开收起 `buildLogCard` / 标题行（箭头·✅⚠️❌·截断标题·时间耗时）`buildLogHead` / 详情（委托方/任务/结果/交付/节点/教训）`buildLogDetail`；设备上注入两条探针运行记录，折叠 9 个节点、两张卡全展开 19 个节点与拆分前逐字逐坐标一致，空态 4 个节点一致；编辑弹窗 `showSubAgentEditor` 256 → 80 → 20 行：标题 addEditorTitle / 名字 addNameField / 用途 addPurposeField / 服务商行 addModelRow / 思考档位 addThinkRow（含档位选择弹窗）/ 上下文 addCtxField / 工具行 addToolsRow / 提示词区 addPromptSection（锁定态只读 TextView + 放大按钮）/ 追加要求 addAppendField / 表单外壳 wrapEditorBody / 底部按钮 addEditorFooter / 窗口 applyEditorWindow；第 181 轮再把保存回调拆开——建表单 `buildEditorForm`、保存流程 `saveSubAgent`、三道校验 `subAgentSaveError`（返回提示语或 null）、写回 `applySubAgentFields`、提示词正文 `applySubAgentPrompt`、存完提示 `subAgentSaveToast`，输入项打包进持有类 `EditorInputs`（10 项），主方法只剩 17 条语句，四条提示语一字未动；设备上 r181 两包 16 步 dump 逐字逐坐标全等（空名/重名都被拦下、存盘后列表多出新卡、锁定态「屏幕操作员」提示词正文只读），非 toast 截图差异只在状态栏时钟；工具授权弹窗 `showToolPicker` 135 → 39 行（`buildToolRows` / `addToolGroupHeader` / `addToolCard` / `wireToolChecks` / `addToolFooter` / `applyToolWindow`）；设备上 r86 与 r87 的工具选择器 14 个节点、25 个 `checked` 属性、像素（除状态栏时钟）全一致，点勾选与「只要联网」的状态变化按原语义；提示词放大页 `showSubAgentPromptEditor` 95 → 21 行（`addPromptHead` / `makeBigEditor` / `addPromptBody` / `watchPromptCount` / `addPromptActions` / `applyPromptWindow`），设备上 r88 与 r89 的只读全屏页 4 个节点一致、整屏像素 0 差异）），AsstFormKit（两个面板共用的输入框/字段名/按钮工厂）,
│                  BrowserPanel（ensurePanel 220 → 24 行：createWebView / createWebViewClient / createChromeClient / addOverlayViews / attachPanelToRoot）, BrowserIslandView（灵动岛视图；每拍状态机 `tick` 108 → 17 行：`snapshot` 读本拍状态（结果用 `IslandSnapshot` 承载 userSpeaking/mode/text/spoken/hasContent）/ `handleIdle` 空闲退场判定 / `renderSplit` 分瓣画法 / `renderNormal` 普通胶囊画法 / `nextDelay` 下一拍间隔）, AmapMapPanel（`ensurePanel` 120 → 21 行：createPanel / buildListScroll / buildTopBar / buildStatusText / buildBottomBar / createMap；地图面板只能由 map 工具拉起，主界面无入口）, SubAgentLog,
│                  GalleryView, 自绘 View, MarkdownRenderer, MaskedFieldMenu,
│                  TokenUsagePanel（用量明细 `buildRows` 74 → 17 行：备注行 `buildNoteRow` / 分隔线 `buildRowDivider` / 一整项 `buildRowItem` / 文字行 `buildRowLine` / 比例条 `addRowBar`；设备上主对话 → ＋更多 → 📊 上下文用量，两包弹窗 107 个节点逐字一致、状态栏以下 0 像素差）, TechCardDrawable（Pal 包内绑定，成对搬）, PromptPreviewPanel（提示词预览 show 124 → 30 行：addHeader / buildNoteView / buildBodyView / addBodyScroll / addButtonRow / loadPreview）,
│                  PhoneAwarenessSection, AsstPlusSheet（助手「＋」面板：build 186 → 39 行，三页各自 build*Page，第一页三行再拆 buildAttachRow/ConvRow/ToolRow）, ProviderPicker, InputPlusSheet, AsstDialogs（角色提示词弹窗 `showRolePrompt` 95 → 22 行：buildRolePromptRoot / addRolePromptHeader / addRolePromptEditor / addRolePromptButtons / applyRolePromptWindow；设备上 r93 与 r94 的 5 个节点与正文框 bounds 一致；编辑并重发弹窗 `showEditAndResend` 88 → 14 行：buildResendRoot / addResendTitle / addResendWarning / addResendEditor / buildResendRow / addResendCancel / addResendSend / applyResendWindow / wireResend；设备上 r97 与 r98 点最后一条用户气泡弹出的 5 个节点逐字逐坐标一致、除状态栏时钟外像素 0 差异；编辑备注弹窗 `showEditNote` 75 → 18 行：buildNoteRoot / addNoteTitle / addNoteEditor / buildNoteRow / addNoteCancel / addNoteSave / applyNoteWindow / wireNoteSave；设备上 r98 与 r99 历史对话「备注」弹窗 4 个节点一致、差异只在状态栏时钟）, StyledDialogs（通用确认框 `confirm` 91 → 27 行：buildConfirmBody / addConfirmButtons / applyConfirmWindow；设备上 r94 与 r95 的「用量」确认框 5 个节点一致、弹窗区像素 0 差异；通用单选列表 `listPicker` 89 → 12 行：buildPickerCard / addPickerList / addPickerFooter / applyPickerWindow；设备上 r92 与 r93 的「子智能体的思考档位」12 个节点一致、除时钟外像素 0 差异）, MessageMediaViews, MessageBodyView, MessageFooterView（气泡底部 `add` 93 → 36 行：`buildFooterRows` / `addInfoLine` / `addDurationLabel` / `addTokenLabel`，设备上 r90 与 r91 的主对话 32 个节点一致、除状态栏时钟外像素 0 差异；播放控件 `add` 89 → 20 行：`buildPlayWrap` / `addReplayButton` / `buildProgressRow` / `buildProgressTrack` / `buildProgressFill` / `buildProgressText` / `addModelChip` / `showActiveProgress`；设备上 r91 与 r92 的主对话 32 个节点一致、除时钟外像素 0 差异）, MessagePlayControls, MessageSectionsView, SystemPromptEditorDialog, EditResendDialog
└── tools/         ToolRegistry（工具清单/参数 schema）, SubAgentToolCatalog（子智能体工具目录/授权）,
                   ToolHost（工具执行接口）, TapRecordingNotes（录制流程提示文案）,
                   ToolJson（工具返回值 ok/err 的唯一实现，各执行器只留一行委托）,
                   执行器：Accessibility, AppControl, Assistant, Browser, Document, GroupRead,
                   Image, Intent, Map, Memory, Phone, Screenshot, System, TapScript, Task
```

每个执行器都是 `final class` + 静态 `handle(Host, args)`；Host 只暴露它真正需要的宿主能力
（界面动作、数据库、无障碍、输入法、网络），因此大部分纯判断可以脱离 Android 单测。

仍留在根包、等 P2 拆的：`MainActivity`、`AssistantPanel`
（截至 r290，根包的非组件类只剩这两个；两类的长方法已按 §4 / §4.1 拆到 ≤55 行，组件身份与行为不变）。
（`AsstTurn` r183、`AssistAutoRunner` r184 已搬进 `assistant/`）。`AssistantPanel.showAsstHubDialog` 已拆（r185，61 → 6 条语句：外壳 / 服务商行 / 工具行 / 关闭行 / 窗口）。`MainActivity.showFullscreenImages` 已拆（r186，74 → 7 条语句：扫图 / 遮罩 / 挂页 / 挂载）。`AssistAutoRunner.handleScheduleSelf` 已按 list / remove / add 拆成 `selfListResult` / `selfRemove` / `parseSelfTimes` / `selfAddRejected` / `selfAddOk`（第 164 轮），分派与兜底由 `AssistAutoRunnerScheduleSelfStructureTest` 钉住，时间点解析另有 JVM 行为测试。
`SubAgentRunner` 与 `TaskRunner` 已改为依赖 `assistant/SubAgentHost` 接口（不再写死 MainActivity 类型）。
工具目录与授权边界已拆到 `tools/SubAgentToolCatalog`（纯数据 + 纯判断，带 JVM 单测）；
`SubAgentRunner` 与 `TaskRunner` 已整体搬进 `assistant/`，面板通过公开的 `buildTools/jobs/maxIters` 调用；
`TaskRunner` 仍需要 `MainActivity.class` 把界面拉起来，这是组件身份，不搬。
剩下 `AsstTurn` 仍依赖 MainActivity 的拉起/完整工具集，等 `SubAgentHost` 再收口后搬。
其余类与 MainActivity 的私有成员互相引用，硬搬只会把 `public` 面撑大，P2 用接口解耦后再搬。

## 7. 加功能放哪里

- **新模型 provider**：`ai/`，在 `AiClient` 里加分支，并在设置页暴露配置；不要散落在 UI 里。
- **新工具**：先在 `tools/ToolRegistry` 注册 schema，再在 `MainActivity.handleAllTool` 补执行分支。注意「主助手工具集」和「无人值守工具集」是两套授权，新增时要分别确认。
- **新页面/面板**：`ui/` 或 `assistant/`，由 `MainActivity` 实例化；不要继续往 `MainActivity` 里堆方法。
- **新表**：`data/`，建表 + 迁移 + DAO 三件套一起加；老用户升级不能丢数据。
- **新后台任务**：优先复用 `TaskRunnerService`/`AssistTimerService` 的模式；新增 Service/Receiver 必须在 Manifest 注册，并考虑开机恢复、精确闹钟权限降级。
- **新 dsh RPC**：`dsh/`，服务端插件在 `deepseek/`，两边协议一起改。

## 8. 行为基线与测试

- **行为基线**：单测、`docs/REGRESSION.md` 与 git 历史共同约束；内部开发日志 `CHANGELOG_DEV.md` 不随公开树分发。改行为前先查相关测试与历史。
- **当前全量单测**：685 个测试类 / 4,125 用例，0 失败（2026-11-22，公开树）。`./gradlew :app:testDebugUnitTest` 在中文路径下会因 test worker 的 argfile 编码读成 GBK 而报 `ClassNotFoundException`；`scripts/verify.sh` 会自动加 `-PasciiBuildDir`，`app/build.gradle` 会把 `app/libs/` 本地 jar/aar 复制到 ASCII 的 `~/.gradle/linyuan-local-libs`，手动跑测试时加 `-PasciiBuildDir` 即可（见 §2）。
- **能脱离 Android 跑的工具逻辑，要直接跑真逻辑而不是只看结构**：`org.json` 是测试依赖、`AssistTimerStore.norm` 这类是纯函数，把私有方法用反射拉出来就能在 JVM 里喂真实输入（第 164 轮 `parseSelfTimes` 的 7 个用例就是反射 + 真 JSON 跑出来的）。
- 注释密度不均：MainActivity 约 352 行、AppDatabase 210、SubAgentRunner 65、AssistantPanel 61、TaskPanel 1、MemoryPanel 16、SubAgentManagerPanel 14；而 GroupChatManager 只有 1 行、AmapMapPanel 1 行、PhoneAwareness 只在新拆的 promptBlock 分段方法上有 13 行。**不要假设注释覆盖了所有边界。**
- 每个重构 PR 至少：`./gradlew :app:assembleDebug` 通过 + 受影响路径的真机冒烟；没测到的部分要在 PR 里写明。
- **x86_64 模拟器装不了这个包**：`libs/` 里的高德 jar 与 sherpa-onnx AAR 只有 arm64-v8a / armeabi-v7a，x86_64 AVD 会在安装时报 `INSTALL_FAILED_NO_MATCHING_ABIS`（2026-11-21 复现 `res=-113`）。模拟器冒烟用**临时剔除 `**/*.so` 的测试构建**（0 个 `.so`、520,913,771 字节、安装 Success），只验 Java/UI 路径：r331–r339 重构后复跑冷启动主界面、加号面板 1/2 页、设置页与「② 模型与 API」展开、文档库/群聊 tab、DSH「连电脑」确认框 → `DshPairActivity`、force-stop，全程 0 FATAL / 0 E AndroidRuntime；r341 又加跑播放状态机：合成兜底（`VC_TTS clean speech`）、本地 6s WAV 文件回放（`dumpsys media.player` 见 NuPlayer `audio/raw` 走完到 EOS）、再点一次暂停 / 再点一次续播（renderer `paused(1)` ↔ `paused(0)`）、进入通话→暂停→退出（落「📞 本次通话 6s」），全程 0 FATAL / 0 NullPointerException；r342 再冒烟冷启动 + 「＋」面板（拍照/相册/文件/新建对话四格可见），PhotoPicker 因 AVD 无照片显示「No photos or videos」，三格附件渲染未能在模拟器实点，0 FATAL / crash buffer 空；r343 补跑：推送 `r343_probe.txt` 到 Download → 「＋→文件」选中 → 三格渲染出 `📄 r343_probe.txt` + 两个「＋」、发送键变「↑」→ 点「✕」整行收起 → 再选一次并开飞行模式点发送：`user` 行带 `@@DOC:` 正文落库、`assistant` 兜底行带 `@@ERR:域名` 出现、生成态复位，日志见 `VC_STREAM doc stream failed, fallback: Unable to resolve host`，0 FATAL；该临时打包改动不提交，真包仍是 22 个 `.so`（524,338,769 字节）。r344 补跑渲染链：冷启动首屏渲染历史消息（气泡 + `16:16 · 10 tok` 信息条 + 「▶ 播放」+ 模型芯片）→ 结束一次通话触发 `appendMessageBubble` 增量插入（「📞 本次通话 14s」气泡立即出现）→ 打开「＋」面板（10 格 + `1 / 2`）→「新建对话」触发空态「新对话已开启」→ force-stop 后删掉合成消息、把 `lastConversationId` 还原为 0 再重启复核，全程 0 FATAL / 0 AndroidRuntime:E。r345 补跑实时气泡：开飞行模式后输入并发送「r345 1smok」→ `VC_CHAT` 申请/释放唤醒锁、`VC_STREAM` 两级降级失败（`Unable to resolve host "1.websearch.cn"`）→ 实时气泡状态行随 `setLiveStatus` 更新、收尾 `flushNow` + `removeLiveProcess` 摘除 → 落库 `user` 行与本地兜底 `assistant` 行并渲染（3 tok / 47 tok），全程 0 FATAL；冒烟后删掉两条合成消息、关闭飞行模式，主对话恢复为单条历史行。r346 补跑备份：设置 → 🧠 记忆库 → 「⬇️ 备份」打开系统保存框（文件名 `voice_companion_backup_20261121_1718.json`）→ SAVE 后 `/sdcard/Download` 落地 792 字节 JSON；再「⬆️ 恢复」选中同一文件 → 回到记忆页、数据未变（仍只有「📞 本次通话 6s」），全程 0 FATAL；冒烟后删掉备份文件。r347 补跑通话状态机：主界面点「📞通话」→ 按钮变「📞通话中」、输入区收起、暂停键 ⏸ 出现 → 点暂停变 ▶ → 再点恢复 ⏸ → 点「📞通话中」结束，按钮回到「📞通话」、暂停键消失、对话里立即插入「📞 本次通话 19s」摘要；全程 0 FATAL / 0 AndroidRuntime:E。r348 补跑群聊页与设置子页：设置 → 文档库（主对话/群聊/知识库/日记四页签）与群聊入口可正常打开，`GroupChatManager` 实例化与页面切换 0 FATAL / 0 VerifyError；成员实时卡片需要真实服务商流式发言才会出现，模拟器无云端 API 未触发，改由 `GmLiveMemberCardStructureTest` 锁住建卡/切段/工具着色路径。r349 补跑管理员实时卡周边：冷启动 → 标题进设置 →「👥 群聊」→ 进入「个人自用」房间 → 打开「🧑‍✈️ 管理员」页（空态「还没有对话。」）→「⚙ 管理员设置」弹窗 → 三级返回，页面/弹窗均正常，`liveAdminContainer` 建好而 `liveAdminCard` 只在管理员回复流式到达时才建（无云端 API 未触发），全程 0 FATAL / 0 AndroidRuntime:E，改由 `GmLiveAdminCardStructureTest` 与重写后的 `GroupChatManagerLiveAdminCardStructureTest` 锁住建卡/增量门禁/工具着色/复位路径。语音/声纹/地图/相机真路径仍需真机。
- 真机回归清单见 `docs/REGRESSION.md`。涉及相机、无障碍、输入法、通知监听、电话/短信、dsh 配对的改动，模拟器不能替代真机。
- 纯逻辑（配对串编解码、Compactor、RepeatGuard、解析类）优先抽出来加 JVM 单测；这是后续继续拆的安全绳。
- **源码排版守则**：方法声明不许粘在上一个方法的收尾 `}` 后面（`}    void foo(` 这种），也不许把两条语句挤在一行；`SourceLayoutTest` 会扫全仓把这类行报成测试失败（第 162 轮清了 `data/` 三个 store 里的 77 处）。
- **抽方法后缩进要跟着归位**：把一段代码搬进新方法时必须按新签名的括号深度重排缩进，不许整套原样搬走（会出现「收尾 `return` 在浅层、正文在深层」的假嵌套）。`TaskRunnerRunStructureTest` 会按括号深度算每一行应有的缩进，对不上就红（第 163 轮把 `TaskRunner` 里第 141 轮遗留的 7 个方法归位）。
- **不是所有长方法都要拆**：版本迁移 DDL、自绘 `onDraw`、工具 schema 目录这类「长度就是写法」的方法，拆了只会更难核对 —— 它们已登记在 §5.7，别再当候选。
- **匿名类的回调体不要留在工厂方法里**：`new WebViewClient() { … }` / `new Handler() { … }` 这类，每个 `@Override` 的正文都搬成外层的具名私有方法、匿名类里只留一行转调 —— 否则读代码要看两层缩进，而「这个方法叫什么」永远显示不出来（第 166 轮清了 BrowserPanel 的四个 WebView 回调）。
- **搬方法时受检异常要跟着签名走**：`new JSONObject(text)` 这类会抛 `JSONException` 的语句从 `try` 里搬到新方法，必须把 `throws Exception` 补到新签名上——调用点仍留在原来的 `try` 里，异常照样落进同一个 `catch`，行为不变；漏了就是编译不过（第 167 轮 `ImageGen.parseImageResponse`）。
- **回调体只留一句委托**：`VoiceActivityDetector.Listener` / `WebViewClient` / `Handler` 这类匿名实现，方法体里只允许一句转调，逻辑搬到命名私有方法，名字要能读出「什么时候做什么」（第 168 轮 `beginVrVad` → `handleVrSpeechEnd` / `processVrSample` / `recordVrEnrollment` / `reportVrMatch`）；`-no-snapshot-load` 之外，拆分前先确认文件换行（`MainActivity` 是 CRLF，`data/` 三个 store 是 LF），检查器按对应换行切分。
- **一个方法里只放「选路」，分支体一律命名**：重放/播放这类「同一条消息再点一次」的方法，保留三条早退分支的判断与 delegate 一行，暂停/续播/文件回放/合成各自成方法；`MediaPlayer` 的准备/完成/错误三个监听整块跟着文件回放走（第 169 轮 `replayMessage` → `pauseReplay` / `resumeReplay` / `startFilePlayback` / `playSynthesized`）。
- **弹窗方法只留「装配」，每个零件各收一个方法**：建弹窗的方法只保留「建窗 → 装内容 → 定尺寸 → show」四步，底板/标题/输入框/保存/尺寸各自成一个私有方法；注意 `groupchat/` 下部分文件是 **3 空格缩进**，检查器与单测的缩进基准要跟着改（第 170 轮 `GmQaPanel.showBasicInfoEditor` → `buildBasicInfoBox` / `buildBasicInfoHeader` / `buildBasicInfoInput` / `saveBasicInfo` / `sizeBasicInfoDialog`）。
- **批量循环里「一条怎么处理」收成一个返回状态码的方法**：像「提案里每个人加进群」这种循环，主方法只留「取一条 → 派发 → 按返回码计数」，单条的全部步骤（判重、取凭据、落库、回写、排序）进一个方法，用 0/1/2 表示「跳过 / 重复 / 成功」，原来的 `continue` + 原地自增换成主方法按码计数，语义一一对应（第 171 轮 `applyAddMemberProposal` → `addProposalMember`）。
- **卡片装配方法只留骨架，零件各收一个方法**：列表卡片的建法保留「外壳 → 各零件挂上 → return」；标题、副标题、按钮行各自一个方法，**每个按钮一个 `add*Button(row, ...)`**，按钮里的事件链（确认 → 副作用 → 刷新 → 回执 → 挂行）整段留在自己的方法里。这样卡片长什么样看主方法就知道，某个按钮坏了只看一个方法（第 172 轮 `ui/DocsPanel.buildKnowledgeDocCard` 75 → 15 行 → `buildDocTitleView` / `buildDocMetaView` / `buildDocButtonRow` / `addDeleteDocButton` / `addPeekDocButton` / `addSaveDocButton` / `addShareDocButton`）。
- **列表项拆「一件形状一个方法」，挂载动作跟着形状走**：循环里被反复建的东西（备注行、分隔线、一整项、一行文字、一根条）各一个方法；方法返回建好的 View，`addView(..., params)` 留在需要那对 params 的地方（第 173 轮 `ui/TokenUsagePanel.buildRows` 74 → 17 行 → `buildNoteRow` / `buildRowDivider` / `buildRowItem` / `buildRowLine` / `addRowBar`）。注意 `ui/` 是 **4 空格缩进**，而 `groupchat/` 有 3 空格的文件，缩进基准别照抄。
- **提示词按「一段话一个方法」，并用哈希冻住全文**：系统提示词的拼装方法只留「按顺序 append 各段」；每个语义段落（语言要求 / 方法 / 结构 / 规则 / 草案）各一个返回 String 的方法。这类改动**先跑一次探针单测把几组入参的全文 SHA-256 记下来**，拆完再跑一遍要求逐位相同，然后把哈希写进永久单测（第 174 轮 `ai/ImplementationDocPrompt.build` 74 → 15 行 → `languageBlock` / `distillerBlock` / `typeBlock` / `templateBlock` / `translationBlock` / `hardRulesBlock` / `draftBlock`，三组哈希 6292/6429/6282 字节逐位不变）。


## 9. 重构手法（续）

- **一条网络请求按「拼请求 / 建连 / 判错 / 读取」各收一个方法**：导出提炼这类方法的主干只留「算端点 → 拼 body → 建连接 → try{ 准备 → 判错 → 分流一次读/流读 } finally{ 断开 }」；非流式与流式各一个读取方法，上游 error 的提示文案单独成一个 `…Advice` 方法。接线时允许的唯一改写是把 `if (码 >= 400) { … }` 换成 `if (码 < 400) return;` 这类早退，且必须在语句差分里逐条登记（第 175 轮 `AiClient.buildImplementationDoc` 111 → 20 行）。
- **「跑一次」的流程方法按阶段拆，收尾各成一个方法**：入口只留「前置校验 → 准备上下文 → try{ 首轮 → 空结果的两条补救 → 记录 → 收尾 → 成功包 } catch{ 失败包 }」，每段一个 `private static` 方法；三种失败（空摘要 / 无正文 / 异常）各自的 `outcome/summary/err` 文案分开写，别在主干里复制；「只查资料没写结论」的重试要单独成方法，主方法只看「空 → 查摘要 → 空则失败，否则重试 → 仍空则失败」（第 176 轮 `assistant/SubAgentRunner.run` 105 → 46 行，设备上派活链路五类请求体归一后逐字节相同）。
- **逐段累加的解析循环，单段收成「贡献几条」的方法**：主方法只留 `计数 += parseOne(...)`，单段里的 `continue` 变 `return 0`、成功 `return 1`；画图与回执 JSON 各自成方法，主方法只看「解析 → 画 → 回执」。错误分支的文案 + status + toolErr 收成一个方法，别让判空块里堆四句（第 177 轮 `ui/AmapMapPanel.handleBusResult` 102 → 38 行）。
- **卡片里的回调字段抽成「返回函数」的工厂方法**：`Runnable` / `Consumer<Boolean>` 这类挂在卡片上的回调，把 lambda 体整体搬进 `private Runnable make*(...)` / `private Consumer<X> make*(...)`、原样 `return () -> { … };`，主方法只留 `final X = make*(…)` 一行；参数按「lambda 体里用到什么就传什么」收（第 179 轮 `ui/MemoryPanel.buildArchivedCard` 86 → 26 行，`paint`/`setSel` → `makeCardPainter`/`makeCardSelector`；设备上预置归档行后 12 步 dump 两包逐字逐坐标全等）。注意归档页只列非 `asst:` 行，预置探针数据要用 `store='memory'` 才显示得出来。
- **「要么给结果、要么给错误」用二选一的持有类**：一个 helper 既可能返回一个对象、也可能直接返回错误文案时，别用 `null` 糊弄——起一个私有持有类（如 `DispatchClaim{job, error}`），helper 返回它，主方法判 `error != null` 就回错误、否则取对象；原来的早退文案一字不动地搬进持有类（第 180 轮 `assistant/SubAgentRunner.dispatch` 85 → 16 行）。同一文件里若有**重复出现的相同语句**（比如 `run` 与 `dispatch` 都写了一遍参数校验），负对照锚点要用相邻的唯一行去定位，别拿那行本身当锚点。
- **表单编辑器按「建表单 / 校验 / 写回 / 存盘」四段拆，输入项用持有类打包**：弹窗入口只管建外壳与接线，建表单（`buildEditorForm`）、保存流程（`saveSubAgent`）、校验（`subAgentSaveError`）、写回（`applySubAgentFields` / `applySubAgentPrompt`）、提示（`subAgentSaveToast`）各一个方法；10 个输入项攥在局部变量里会让保存回调长到几十行，收进持有类（如 `EditorInputs`）后参数只有三四个；多条校验改成「helper 返回要拦下的提示语或 null、调用点统一 toast + return」，提示语一字不动；带只读镜像的字段（如锁定态的提示词正文）单独成方法，别混在写回里（第 181 轮 `ui/SubAgentManagerPanel.showSubAgentEditor` 80 → 20 行）。**测这类弹窗注意**：系统 toast 不进 uiautomator dump，要靠「连拍截图 + 裁剪」才读得到提示语，第 0 帧往往只有空壳（淡入中），取第 1 帧。

## 10. 开源树与私有构建

- **公开树（本仓库 `linyuan-muse`）**：AGPL-3.0，包含完整源码、JVM 单测、Gradle wrapper、脚本与 CI 配置；不含私有密钥、私有服务地址或第三方语音实现。
- **私有构建**：维护者本地可保留未跟踪的配置/语音 Provider 实现，用于真机验证；这些内容不进入公开树。
- **同步方式**：公开树是协作主树；维护者用脱敏流程把公开树的改动同步到私有构建做真机验证。外部 PR 直接对公开树提交，合入后由维护者按需同步。
- **禁止**：不要把密钥、私有域名、配对令牌写进代码、测试、示例或日志。

## 11. 重构节奏

- 一次只做一个纵切（一个包、一个巨类、一个模块），编译 + 冒烟通过再进下一个。
- 纯搬家（P1）和改逻辑（P2）分开提交，方便回滚和定位。
- 不追求一次到位；每一步都保持 App 可运行、可安装、数据不丢。
