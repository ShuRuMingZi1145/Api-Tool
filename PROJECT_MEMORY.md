# API Tool 项目记忆

最后更新：2026-12-27

## 1. 项目与现状
- Android Jetpack Compose 应用，包名 `com.example.apitool`；minSdk 24 / targetSdk 36；`versionName = "1.6"` / `versionCode = 11`。
- 功能：OpenAI 兼容多模型对话、Agents 文件工具、IDE（文件树、语法高亮编辑器、终端、运行代码）、开发环境配置。
- 代码运行：内嵌 Python 3.13（ARM64）、Shell、WebView JavaScript；其他语言走 Termux。
- 已删除登录/注册/账户、云同步、预置服务商（AUTO_PROVIDER）与服务端；无账号、无内置 API Key，配置与对话只存本机。
- UI 方向：Fluent 2 深色（背景 #1F1F1F、品牌蓝 #479EF5、4dp 控件 / 8dp 卡片圆角）；`themes.xml` 也是深色窗口 + 深色状态栏图标。
- 状态：`assembleDebug` 构建通过，20 个单元测试全部通过；当前无 ADB 设备连接，未做真机验证。

## 2. 关键文件（v1.6 已模块化）
- `app/src/main/java/com/example/apitool/MainActivity.kt` — 入口、配置加载与自动保存、权限引导、页面路由（约 620 行）。
- `app/src/main/java/com/example/apitool/data/` — `Models.kt`、`ConfigStorage.kt`、`FileOps.kt`、`SecretStore.kt`（AndroidKeyStore AES/GCM 加密 API Key）。
- `app/src/main/java/com/example/apitool/network/ChatClient.kt` — SSE 流式请求、function calling 往返。
- `app/src/main/java/com/example/apitool/agent/` — `PathSandbox.kt`（路径沙箱）、`AgentTools.kt`、`OpMarkers.kt`。
- `app/src/main/java/com/example/apitool/runner/CodeRunner.kt` — 脚本 / 终端统一执行入口（超时 + destroyForcibly）。
- `app/src/main/java/com/example/apitool/markdown/Markdown.kt` — Markdown 渲染与语法高亮。
- `app/src/main/java/com/example/apitool/ui/` — `chat/`、`ide/`、`settings/`、`setup/`、`theme/`。
- `app/src/test/java/com/example/apitool/` — `PathSandboxTest`、`OpMarkersTest`、`FileOpsTest`。
- `README.md` — 功能、构建、权限、限制；`CHANGELOG.md` — 更新日志。
- `docs/app-icon-prompt.md` — 给 GPT 的 App 图标提示词；`docs/app-icon.png` 是用户生成的图标原稿。

## 3. 约束（给 AI 协作者）
1. 用中文回复。
2. 不要重新引入登录/注册/账户/云同步/服务器代码；不要加回自动服务商或硬编码 API Key。
3. 不要把真实密钥、密码写进仓库或文档。
4. 保持 Fluent 2 深色主题方向，不要退回默认 Material 紫。
5. 模块边界：`data/` 不依赖 UI，`network/`、`agent/`、`runner/` 不依赖 Compose 页面；新增功能请放进对应模块，不要把逻辑塞回 MainActivity.kt。
6. 构建命令：`./gradlew.bat assembleDebug`（调试）或 `./gradlew.bat assembleRelease`（发布，非 debuggable，使用 debug 证书签名，产物 `app/build/outputs/apk/release/app-release.apk`）。

## 4. 本轮已完成（2026-12-27，v1.6）
- 单文件 MainActivity.kt（约 3900 行）拆分为 data / network / agent / runner / markdown / ui 六大模块，MainActivity.kt 精简到约 620 行。
- 安全加固：API Key 用 AndroidKeyStore AES/GCM 加密后存储；Agent 工具全部经 PathSandbox 限制在项目目录内；`allowBackup=false`。
- Bug 修复：`CodeRunner.runProcess` 缺右括号（IDE 模块整体无法编译）、AgentTools JSON Schema 参数错位、SecretStore.decrypt 表达式体 return、终端命令无超时挂起、运行文件静默写盘、临时脚本写公共外部存储、文件树 LazyColumn 缺 key、切项目编辑器状态残留。
- 新增 20 个单元测试全部通过。
- 版本升至 1.6 (11)。

## 5. 剩余项（按顺序）
1. 真机验证 Fluent UI 与 IDE 运行（当前无连接设备）。
2. 可选清理：`/数据盘/apitool-data` 的旧账号数据待决定是否一并删除。
3. 待提交并推送 v1.6 到 GitHub，发布 Release 资产。