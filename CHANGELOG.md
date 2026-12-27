# 更新日志

## v1.6 — 2026-12-27

### 模块化重构
- 把单文件 `MainActivity.kt`（约 3900 行）拆分为独立模块：
  - `data/` — `Models.kt`（ApiProvider / ChatMessage / Conversation / Project / EnvSelection）、`ConfigStorage.kt`、`FileOps.kt`、`SecretStore.kt`（AndroidKeyStore AES/GCM 加密 API Key）
  - `network/ChatClient.kt` — SSE 流式请求、function calling 往返（最多 6 轮工具调用）
  - `agent/` — `PathSandbox.kt`（路径沙箱，越界抛 `SandboxViolation`）、`AgentTools.kt`、`OpMarkers.kt`
  - `runner/CodeRunner.kt` — 统一的脚本 / 终端执行入口，带超时与强制结束
  - `markdown/Markdown.kt` — Markdown 渲染与语法高亮
  - `ui/chat`、`ui/ide`、`ui/settings`、`ui/setup` — 各页面 Composable
- `MainActivity.kt` 现在只保留入口、配置加载与自动保存、权限引导、页面路由（约 620 行）。

### 安全加固
- API Key 改用 AndroidKeyStore（AES/GCM/NoPadding）加密后存储，内部副本密文、外部导出副本不含密钥。
- Agent 工具全部经过 `PathSandbox`，禁止访问项目目录之外的路径。
- `AndroidManifest` 关闭 `allowBackup`，避免配置被系统备份。

### Bug 修复
- 修复 `CodeRunner.runProcess` 调用处缺少右括号导致整个 IDE 模块无法编译的问题。
- 修复 AgentTools `definitions()` 的 JSON Schema 参数错位（`path` / `content` 字段缺失）。
- 修复 `SecretStore.decrypt` 表达式体内 `return` 的编译错误。
- 修复终端命令无超时永久挂起：改为 60 秒超时 + `destroyForcibly`。
- 修复运行文件时静默把编辑器内容写回磁盘：改为写入应用私有目录临时脚本，执行完即删。
- 修复临时脚本写入公共外部存储的越权行为，改写到 `filesDir/scripts`。
- 修复文件树 `LazyColumn` 缺 key、切项目后编辑器状态残留的问题。

### 测试
- 新增单元测试：`PathSandboxTest`、`OpMarkersTest`、`FileOpsTest`（共 20 个用例，全部通过）。

### 发布
- versionName 1.6 / versionCode 11。

## v1.5 — 2026-12-26

### UI 重构（Fluent 2 深色）
- 重写全局主题：Fluent 2 深色配色（背景 #1F1F1F、品牌蓝 #479EF5、卡片 #292929）、4dp 控件 / 8dp 卡片圆角、新的字体层级。
- 顶部栏改为「API Tool + 当前对话/项目」；模式切换改为描边 chip；模型选择改为带「模型」标签的下拉。
- 欢迎页、模型卡片、最近项目卡片重做；无服务商时显示空状态和「去设置添加服务商」按钮。
- 聊天气泡统一为深色卡片 + 边框，助手消息增加 API Agent 头部与蓝色小徽标；助手回复宽度自适应。
- 输入栏改为填充式深色输入框，Agent 开关改为 Agent / Chat 文字，发送按钮 48dp。
- 侧边栏、设置页服务商卡片、IDE 工具栏 / 文件树 / 终端配色统一；面板和操作改用 Material 矢量图标，移除表情符号图标。
- 修复根因：themes.xml 原来继承 Light 主题，深色界面会出现状态栏/窗口观感不一致；现在使用深色 window 主题 + SystemBarStyle.dark。

### 移除登录与默认模型
- 删除客户端的登录 / 注册 / 账户菜单 / 会话云同步代码，以及电话相关权限。
- 删除内置 AUTO_PROVIDER（连同其中的 API Key），不再预置任何模型；服务商由用户自行添加。
- 删除仓库中的 server/ 目录、账号辅助脚本与 GitHub Actions 中过时的服务器文案。
- 线上 apitool-server 容器、systemd 单元、/opt/apitool-server 已清理；旧账号数据目录 /数据盘/apitool-data 已备份至 /数据盘/backups/apitool-data-20261227-192110.tar.gz 后删除。
- 首次启动：服务商和环境都为空时进入环境向导；只有服务商为空时在首页给出添加引导。

### 修复
- 修复删除服务商 / 对话或修改数据后重启又恢复：删除登录同步时误删了自动保存的 LaunchedEffect；已恢复为加载完成后监听 providers / conversations / envSelections 变化并调用 ConfigStorage.save，清空列表时也会保存。
- 修复首次启动和已有数据时的页面初始化逻辑。

### 应用图标
- 应用新图标（上传的手绘原稿 docs/app-icon.png）：由图形生成的 adaptive foreground + #191919 背景，以及 mdpi~xxxhdpi 的方形 / 圆形 mipmap。
- 删除原有 Android 默认矢量图标资源。
- 新增 docs/app-icon-prompt.md：生成图标的提示词。

### 文档
- 重写 README：功能、快速开始、构建、权限、目录结构、已知限制。
- 重写 PROJECT_MEMORY.md：只保留必要信息，按编号整理。
- 新增 CHANGELOG.md。

### 发布
- versionName 1.5 / versionCode 10。
- GitHub Actions 改为构建签名的 release APK（非 debuggable），不再发布 debug 包。
