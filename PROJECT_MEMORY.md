> **出现任何更改或信息都要记录在本文件里**
> **所有回复使用中文**
> **github更新日志要写详细**
# Api Tool - 项目记忆

> **规则：每次对项目做出更改、修复问题或发生任何相关事件，都必须在此文件中追加记录。** 此要求由用户于 2026-06-19 明确下达，必须遵守。
>
> **构建与部署规则：每次对项目代码做出改动后，必须执行 `.\gradlew.bat assembleDebug` 构建 APK，并通过 adb 安装到手机（`adb -s "<serial>" install -r app\build\outputs\apk\debug\app-debug.apk`）。如有多台设备，先执行 `adb devices` 查看 serial 再指定。**

## 项目概览
Android Jetpack Compose 聊天应用，集成 AI 服务商、项目/IDE 模式、语法高亮代码编辑器、Agent 文件操作、首次启动环境设置向导。

## 技术栈
- Kotlin 2.2.10, AGP 9.0.1, Compose BOM 2024.12.01
- Material 3，单文件架构（所有代码在 `MainActivity.kt`）
- 网络：`HttpURLConnection`（无额外依赖）
- 存储：内部 `filesDir` + 外部 `/storage/emulated/0/API Tool配置文件/`

## 版本命名
- 格式：`bata0.X`（从 `data` 前缀改为 `bata`）
- 当前：`1.0`
- APK 文件名：`apitool-1.0.apk`

## 架构

### 界面
- `Screen.Home` - 主聊天界面（含侧菜单、IDE 模式下文件浏览器）
- `Screen.Settings` - 服务商和环境配置
- `Screen.Setup` - 首次启动环境向导（当 `providers.isEmpty()` 时显示）

### 核心对象
- `ApiProvider(customName, apiUrl, apiKey, modelName)` - AI 服务商配置
- `ChatMessage(role, content, reasoningContent?)` - 聊天消息，可含推理内容
- `Conversation(id, title, createdAt, providerIndex, messages)` - 对话历史
- `Project(name, path, createdAt)` - IDE 模式项目
- `EnvSelection(name, version)` - 编程语言环境配置
- `LangEnvironment(name, versions, icon, category)` - 语言定义

### 文件结构（`MainActivity.kt` ~2800 行）
- 数据类 + `FileOps` + `ConfigStorage` + `ApiService`
- `MainActivity` -> `MainApp` -> 路由到各界面
- `MainApp` 管理：providers、conversations、envSelections、projects、界面状态

### 配置存储（ConfigStorage）
- 文件：`providers.json`，位于内部或外部存储
- JSON 格式：`{ providers[], conversations[], envSelections[] }`
- 双写：始终写内部 + 有权限时写外部
- 返回类型：`Triple<List<ApiProvider>, List<Conversation>, List<EnvSelection>>`

### 语法高亮（SyntaxHighlighter 对象）
- 基于正则，支持：Kotlin、Java、Python、JS/TS、HTML、XML、CSS
- VS Code Dark+ 配色方案：
  - 关键字=#569CD6（蓝），控制关键字=#C586C0（紫）
  - 字符串=#CE9178（橙棕），注释=#6A9955（绿）
  - 数字=#B5CEA8（浅绿），注解=#CC6666（红）
  - 函数=#DCDCAA（黄），类型=#4EC9B0（青）
  - 属性=#9CDCFE（浅蓝），标签=#569CD6（蓝）
- 编辑器：背景 `#191A1C`，光标 `#D4D4D4`，文字 `#D4D4D4`
- 使用 `TextFieldValue(annotatedString, selection)` 配合显式 `TextRange` 光标跟踪

### Agent 系统
- 两种模式：Agents（流式对话）和 IDE（文件操作）
- `parseOpMarkers()` - 从 AI 回复解析 `【READ/WRITE/LIST/MKDIR/DELETE:路径】`
- `sendMessage()` - 初始流式请求，含 SSE 解析
- `sendMessageFollowUp()` - 工具执行后的递归后续请求
- 系统提示词在配置环境时包含环境信息

### 环境设置向导
- `SetupWizard` - 全屏分类语言列表（首次启动时显示）
- `EnvConfigDialog` - 版本选择对话框
- `EnvManagerDialog` - 从设置页管理已选环境
- 24 种语言，8 个分类
- AI 提示词在选择环境后包含 `用户配置的开发环境` 段

### 关键设计决策
- 单文件应用（不做多文件重构）
- 直接使用 `TextFieldValue(AnnotatedString, selection)` 实现语法高亮
- `envSelections` 存储在同一个 `providers.json` 的第三个数组中
- 两个 Agent 系统提示词（sendMessage + sendMessageFollowUp）都包含环境信息
- 当 `providers.isEmpty()` 时显示设置向导（而非 `envSelections.isEmpty()`）

## 构建与部署
- 构建：`.\gradlew.bat assembleDebug`
- APK 重命名：`apitool-1.2.apk`
- 安装：`adb -s "<serial>" install -r app\build\outputs\apk\debug\apitool-1.2.apk`
- 多台 ADB 设备时使用 `-s` 参数指定

## GitHub
- 仓库：`ShuRuMingZi1145/Api-Tool`
- 发布版本：`data0.1`、`data0.2`、`data0.3`、`bata0.4`
- 更新日志中文编码：使用 `[System.IO.File]::WriteAllBytes` + `curl.exe --ssl-no-revoke`
- 附件操作：先 `DELETE` 再 `POST` 上传

## 已知问题 / 待办
- 废弃图标：`Icons.Filled.Send` 应改为 `Icons.AutoMirrored.Filled.Send` 等
- `parseInlineMarkdown` 不处理无序列表（- 项目）

## Change Log

### 2026-06-28 (后续)
- **修复**: Python 执行时报 `libandroid-support.so not found` — 内嵌的 Termux Python 3.13 二进制依赖此库，但 zip 中缺失。从 Termux 仓库下载 `libandroid-support_29-1_aarch64.deb` 提取出 `libandroid-support.so`（20KB）加入 `python.zip` 的 `lib/` 目录
- **修复**: 即使 zip 已更新，旧的提取目录因 `pythonBin` 存在且非 0 字节而跳过重提取，导致 `libandroid-support.so` 仍缺失。提取条件增加 `!androidSupportLib.isFile()` 检查，确保依赖库存在
- **验证**: 通过 `pyelftools` 检查 `python3.13` 和 `libpython3.13.so` 的 `DT_NEEDED`，除 `libandroid-support.so` 外其他依赖均为系统库（`libc.so`、`libm.so`、`libdl.so`、`liblog.so`），现已全部可满足
- **构建**: APK 构建成功并安装到设备，需用户测试 Python 脚本运行
- **发布**: 版本升至 `1.0`（versionCode=5），重写 README.md 为完整项目介绍和使用指南
- **发布**: GitHub Release v1.0 已创建，含完整更新说明和 APK 附件（apitool-1.0.apk）
- **配置**: GitHub Token 已保存到 `local.properties`（已 gitignore），后续可用 `gh` 或 API 发布
- **修复**: WebUI 注册报"网络错误" — bcrypt 4.1+ 新增 72 字节限制检查，与 passlib 后端检测冲突。在 requirements.txt 中固定 `bcrypt==4.0.1` 解决
- **部署**: 服务端已部署到 192.168.31.67:8000，Docker 容器运行正常，注册/登录 API 测试通过

### 2026-06-28
- **修复**: Python 提取 0 字节的根源 — `pythonBin.exists()` 不检查文件大小，前一次失败遗留的空文件导致后续跳过提取。改为 `pythonBin.isFile() && pythonBin.length() > 0L`
- **修复**: 临时 zip 复制未验证完整性，添加 `tmpZip.length() < 1024L` 校验，及时发现复制失败
- **修复**: Shizuku 权限弹窗不显示 — 无 `ShizukuProvider` 时 `pingBinder()` 抛 `IllegalStateException`，被外层 `catch (_: Exception) {}` 吞掉导致整个 Shizuku 检查跳过。改为先检查包安装再尝试 `pingBinder()`，异常不再阻止弹窗
- **增强**: `build.gradle.kts` 添加 `aaptOptions.noCompress("zip")`，防止 AAPT2 二次压缩 `python.zip` 导致读取异常
- **构建**: APK 构建成功并安装到设备

### 2026-06-27
- **新增**: IDE 模式顶部项目名改为可点击，弹出项目选择对话框（显示项目名和日期），点击即可切换项目
- **新增**: IDE 编辑器添加 ▶ 运行按钮，支持直接运行代码文件：
  - `.sh` — 通过 `Runtime.exec("sh")` 直接执行
  - `.js` / `.mjs` — 通过 WebView 的 JavaScript 引擎执行
  - 其他语言（Python/Java/Kotlin/Go/Rust/C++/C 等）— 通过 `sh -c` 设置 PATH 环境变量包含 Termux 路径来调用系统命令，多重降级尝试（Termux → Termux applets → 直接调用）
  - 输出结果在对话框中显示（深色终端风格，等宽字体，可选择文本）
- **新增**: 环境缺失自动检测与安装引导：
  - 运行时若系统命令不存在，检查 `envSelections` 中是否已配置该语言
  - 已配置 → 弹窗提示安装 Termux，点击"去下载 Termux"打开 GitHub Releases 页（国内可访问）
  - 未配置 → 提示在设置中先配置开发环境
- **修复**: 运行代码功能无法检测到已安装的 Termux 环境。Android 11+ SELinux 禁止直接访问 Termux 私有目录，改用 Termux 的 `RUN_COMMAND` Intent 调用其后台服务来执行代码，通过 `PendingIntent` + `BroadcastReceiver` 获取执行结果
- **修复**: IDE 文件树遮罩层覆盖了文件树面板导致无法点击文件，调换绘制顺序修复
- **文档**: 补充记录项目记忆、提交推送、编写 README、发布 bata0.4 版本
- **修复**: 删除 PROJECT_MEMORY.md 中的 GitHub token（触发 GitHub secret scanning 告警）
- **指令**: 用户要求将所有记忆保存到项目文件中，且此后每次更改/修复/事件都追加记录到本文件。
- **新增**: 设置页添加"配置开发环境 (N)"按钮，点击弹出 `EnvManagerDialog` 管理已选环境
- **修复**: `git checkout` 回滚丢失了之前的环境配置代码（EnvSelection、SetupWizard、EnvConfigDialog、Triple 等），已全部重写恢复
- **修复**: `SetupWizard` 中 `items()` 在 `item {}` 内部调用导致编译错误，改为直接在 `LazyListScope` 级别调用
- **重构**: IDE 布局 — 文件树从固定左侧栏改为抽屉式（点击 📁 按钮弹出，点击遮罩关闭），编辑器占满全屏
- **新增**: 聊天欢迎页 — 当对话为空且已配置服务商时，显示欢迎界面，包含模型选择、当前项目、最近项目
- **新增**: 顶部标题栏增加 Agent 名称副标题（🤖 模型名），用户随时知道当前使用的模型
- **新增**: 历史记录按模型分组，每组显示 🤖 模型名作为分组标题，组间用分割线分隔
- **修改**: 历史记录删除按钮改为 ⋮ 更多菜单（内含"删除"选项），避免误触
- **增强**: 项目卡片增加文件数量和最后修改时间显示
- **增强**: 欢迎页面的最近项目卡片也显示文件数量
- **重构**: 输入框重排 — 输入框 + Agent 切换按钮(🤖/🧑) + 发送按钮全部在一行，紧凑布局
- **新增**: IDE 工具栏增加保存按钮（快捷保存当前文件）
- **新增**: 文件树加 📁/📄 图标前缀
- **新增**: 聊天加载状态指示器 — 思考中/生成中带转圈动画
- **新增**: 侧菜单增加搜索框，可搜索过滤历史对话
- **修改**: 缩小间距 — 欢迎页、侧菜单、项目列表间距收紧减少留白
- **修改**: Toast 反馈增加 ✅ 图标
- **构建**: APK 成功构建安装到设备

### 2026-06-27 (后续)
- **修复**: 内嵌 Python 3.13 解释器提取失败，回退到 Termux/sh 路径导致 `python3: inaccessible or not found` 错误。根因：tar 头部 size 字段以八进制存储，但 Kotlin 提取代码用 `toLongOrNull()`（十进制）解析，导致数据读取错位、后续条目全部损坏。修复：改为 `toLongOrNull(8)` 以八进制解析
- **构建**: 修复后 `.\gradlew.bat assembleDebug` 构建成功，并通过 adb 安装到手机（`adb-269bad10-WpOaz6._adb-tls-connect._tcp`）
- **规则新增**: 记忆文件中添加构建与部署规则：每次代码改动后必须构建 APK 并安装到手机

### 2026-06-27 (后续 #2)
- **UI**: 移除文件编辑标签页右侧的重复"保存"按钮，只保留顶部工具栏项目名右侧的保存按钮
- **UI**: 编辑器背景改为纯黑（`#1E1E1E`），文字白色（`#D4D4D4`），光标白色（`#FFFFFF`），不再跟随系统主题
- **新增**: 编辑器代码语法高亮 — 基于正则的 `VisualTransformation`，支持 Kotlin/Java/Python/JS/TS/HTML/CSS/Shell 等语言的关键字、字符串、数字、注释着色（VS Code Dark+ 配色）
- **修复**: Python 提取改为先删除旧的有损提取目录再重新提取，提取失败时不再静默吞异常，而是显示具体错误信息

### 2026-06-27 (后续 #3)
- **修复**: Python assets 路径问题 — Android 构建系统在合并 assets 阶段会自动解压 `.tar.gz` 文件，导致 APK 内路径变成 `python/python.tar`（不含 `.gz`），`GZIPInputStream` 因数据已是原始 tar 而读取失败。修复：将资源文件重命名为 `python.tar.pkg`（避开 `.gz` 后缀自动解压），Kotlin 代码对应改为打开 `python/python.tar.pkg`
- **UI**: 编辑器背景改为 `#191A1C`（按用户要求）
- **UI**: 软件全局主题改为固定深色模式，背景色 `#26282C`，不再跟随系统亮暗切换
- **规则新增**: 所有回复使用中文

### 2026-06-27 (后续 #4)
- **修复**: `python.tar.pkg` 仍导致 "Invalid file path" 错误，可能是 Android AssetManager 对含点扩展名的路径有限制。改为无扩展名文件名 `python`，`ctx.assets.open("python/python")` + `GZIPInputStream` 正常工作，APK 大小保持 6.3MB
- **修复**: 提取成功后执行时报 `Permission denied (error=13)` — `/data/data` 分区可能挂载了 `noexec`，`setExecutable()` 和 `chmod` 均无效。改为双重尝试：先直接执行二进制，若失败则通过 `/system/bin/linker64` 加载 ELF（linker64 本身有执行权限，读取 ELF 文件只需读权限）
- **修复**: 改用 zip 替代 tar — 手动 tar 解析在 Android 上仍有问题（文件被写 0 字节），改用 Java 标准库 `ZipInputStream` 提取 `python.zip`，更稳定可靠。APK 大小增至 17.4 MB（python.zip 压缩后 7.4 MB）

### 2026-06-27 (后续 #5)
- **修复**: `ZipInputStream` 在 Android 上仍输出 0 字节，改为将 zip 写入 `cacheDir` 临时文件后用 `ZipFile`（基于文件）提取，`ZipFile` 比 `ZipInputStream` 更稳定可靠
- **新增**: 启动时检测 `MANAGE_EXTERNAL_STORAGE` 权限，未授权则弹窗跳转设置页
- **新增**: 检测 Shizuku 安装，如有则弹窗申请 Shizuku 权限（集成 `dev.rikka.shizuku:api:13.1.5`）
- **构建**: 集成 Shizuku API，更新 AndroidManifest 添加 ShizukuProvider

## Server Project (`server/`)
- **框架**: FastAPI + SQLAlchemy (async) + JWT 认证
- **数据库**: SQLite（可迁移至 PostgreSQL）
- **WebUI**: 登录 / 注册 / 控制面板（Jinja2 模板）
- **部署**: Docker + docker-compose + systemd 自启
- **快捷命令**: `aptitool {start|stop|restart|status|logs}`（部署后加入 `/usr/local/bin`）
- **部署脚本**: `server/deploy.sh` — 一键安装 Docker、复制文件、配置 .env、安装 systemd 服务
- **状态**: 已部署到 192.168.31.67:8000
- **认证**: 以 shurumingzi 用户登录后 sudo 提权
- **快捷命令**: `aptitool {start|stop|restart|status|logs}`（已加入 /usr/local/bin）
- **WebUI**: http://192.168.31.67:8000/web/login
- **API 文档**: http://192.168.31.67:8000/docs
- **健康检查**: http://192.168.31.67:8000/health

## Recent Changes

### 2026-07-03: 客户端登录系统 + 服务端 API 增强
- **菜单底部添加用户信息**: 侧边菜单底部显示 👤 用户信息，未登录显示蓝色"立即登录"，点击进入登录页
- **服务端 API 增强**:
  - 新增 `phone_number` 字段到 User 模型（可选，unique）
  - 新增 `VerificationCode` 模型，用于邮箱验证码存储
  - 新增 `POST /api/auth/send-verification` 发送邮箱验证码（SMTP，BackgroundTasks 异步发送）
  - 更新 `POST /api/auth/register` — 支持邮箱(需验证码)或手机号(无验证)注册
  - 更新 `POST /api/auth/login` — 支持邮箱或手机号登录
  - SMTP 通过环境变量配置（SMTP_HOST/PORT/USER/PASSWORD/FROM_EMAIL），不配置则验证码仅存储不发送
- **客户端登录/注册页面**:
  - 登录/注册 Tab 切换
  - 支持邮箱+密码 和 手机号+密码 登录
  - 邮箱注册需先获取验证码（6位数，10分钟有效）
  - 手机号注册无需验证码
  - Token 持久化到 SharedPreferences，下次打开自动恢复登录状态
- **登录方式选择**: 用户选择了"邮箱用 SMTP 免费发验证码，手机先用无验证版"
- **修复**: `Thread { ... }.apply { join() }` 线程未调用 `.start()` 导致网络请求永不执行 — 改为 `kotlin.concurrent.thread { }`（自动启动），`AuthManager.apiPost/apiGet` 改为同步方法
- **修复**: Android 9+ 禁止明文 HTTP 流量 — `AndroidManifest.xml` 添加 `android:usesCleartextTraffic="true"`

### 2026-07-03: 用户管理后台 + WebUI 升级
- **新增**: 管理员用户管理页面 `/web/users`
  - 管理员面板添加"用户管理"链接
  - 用户列表：ID、邮箱、手机号、用户名、状态、角色、注册时间
  - 操作：启用/禁用用户、设为/取消管理员、删除用户
- **后台 API**:
  - `GET /api/admin/users` — 列出所有用户（需管理员）
  - `PATCH /api/admin/users/{id}` — 修改用户（状态/角色/用户名）
  - `DELETE /api/admin/users/{id}` — 删除用户（不能删自己）
  - 新增 `get_current_admin` 依赖注入
- **WebUI 登录/注册升级**:
  - 登录页支持邮箱/手机号切换
  - 注册页支持邮箱注册（带验证码按钮）和手机注册
  - 验证码按钮 60 秒冷却
  - 无 SMTP 配置时邮箱注册不需验证码（开发模式）
- **配置说明**: 已告知用户 SMTP（QQ/163/Gmail 免费）和短信（Twilio/阿里云等付费）的配置方法

## 2026-07-04
- **修复 Agent 写文件无效**: AI agent 创建文件时仅在回复中描述文件内容而未实际执行 `【WRITE:路径】` 指令。强化 system prompt：
  - 明确要求"**必须**直接使用指令操作文件，不得仅在回复中描述文件创建而不实际执行指令"
  - 增加"创建文件时必须使用【WRITE:路径】...【END_WRITE】，不准只告诉用户文件内容而不实际写入"
  - 两个 system prompt（`sendMessage` 和 `sendMessageFollowUp`）同步更新
- **构建 v1.1.1**: `app-debug.apk` 已构建，需 adb 安装测试

## 2026-07-04（第三次）
- **新增**: 终端面板可拖拽分割线，支持上下拖动调整终端与编辑器比例（80dp-800dp）
- **修复**: 终端拖拽方向反向 — `detectDragGestures` 的 `dragAmount.y` 正方向是向下，改为 `terminalHeight - dragAmount.y`（拖分割线向下 → 终端变小）
- **修复**: 终端新增输出时跑回顶部 — 使用稳定的 `terminalScrollState`（非 `rememberScrollState()` 每次重建），`LaunchedEffect(terminalOutput)` 自动滚到底部
- **修复**: Python 运行无输出 — 后台线程直接修改 Compose `mutableStateOf` 不触发 UI 刷新，所有 `appendTerminal` 改用 `Handler(Looper.getMainLooper()).post` 在主线程执行
- **修复**: `readText()` 在 `waitFor()` 前调用，进程卡死时永久阻塞 — 先 `waitFor(10s)` 再读取输出
- **修复**: `chmod` 可能因管道缓冲区满永久挂起 — 替换为 Java `setExecutable()` + `chmod` 仅 3 秒超时回退
- **修复**: 脚本调用 `input()` 时因 stdin 无数据永久挂起 — 启动进程后保留 stdin 打开，终端输入框在有运行中进程时直接写入其 stdin
- **重构**: Python 进程输出改为按行实时读取（`readLine()` 循环），每次读取立即刷新到终端
- **新增**: 终端输入框互动 — 有运行中进程时输入内容直接发送到进程 stdin，支持猜数字等交互式脚本
- **新增**: `currentRunProcess` 状态变量跟踪当前运行的 Python 进程，进程结束后自动清除
- **提升**: 超时从 10s 延长至 30s，给交互式脚本足够等待时间
- **发布**: v1.2 — GitHub Release，versionCode=7，需注意 Release 正文用 `WriteAllBytes` UTF-8 写入避免中文乱码

## 2026-07-04（第二次）
- **重构 agent 模式**: 用 function calling (tool_calls) 代替文本标记
  - system prompt 改为指导 AI 使用工具函数（write_file、read_file、list_files 等）
  - 发送 `tools` 参数到 API，`tool_choice: "auto"`
  - 同时处理 tool_calls 和文本标记，执行结果展示给用户
  - 文字标记的执行结果通过 `system` 角色消息回传给后续对话
- **修复运行按钮无响应**: `runCurrentFile` 中 Python 路径在两次 `runPython` 都失败后直接 `return@Thread`，未重置 `runLoading` 和 `showRunOutput`。改用 `Handler(Looper.getMainLooper()).post` 更新所有 UI 状态
- **新增终端面板**：
  - 代码编辑器下方增加终端区域（代码上、终端下的分屏布局）
  - 工具栏新增 `>_` 按钮切换终端面板
  - 终端支持输入命令并执行（通过 `/system/bin/sh -c`）
  - 运行文件（▶ 按钮）的输出直接显示在终端中，取代旧弹窗方式

## 2026-07-04（第四次）
- **修复自动服务商不显示**: 登录后自动添加的 `pendingAutoProvider` 用了 `var` 顶级变量，可能导致初始化时机问题。改为 `val AUTO_PROVIDER` 常量，`LaunchedEffect` 和登录成功回调直接用 `AUTO_PROVIDER` 检查 `providers.none { it.apiUrl == AUTO_PROVIDER.apiUrl }`，在服务商列表中不存在时才添加
- **修复 Gradle 配置缓存导致增量编译无效**: 前次 build 由于配置缓存记录了"所有任务 UP-TO-DATE"，即使修改了源码也跳过编译。改用 `.\gradlew clean assembleDebug` 清除缓存重新编译后恢复正常（24s）
- **APK**: 构建并安装到设备，待验证自动服务商是否出现

## 2026-07-08: 文件树新增新建文件/文件夹功能
- **新增**: 文件树抽屉（IDE 模式 📁 按钮）顶部添加 "📄+" 和 "📁+" 按钮，分别用于在项目根目录新建文件和文件夹
- **新增**: 文件树任意项目长按菜单添加"新建文件"和"新建文件夹"选项，长按目录则在目录内创建，长按文件则在同目录创建
- **新增**: `showCreateFileDialog` / `showCreateFolderDialog` / `newFileName` / `newFolderName` / `createParentDir` 状态变量
- **新增**: 新建文件对话框输入文件名（含扩展名），新建后自动选中该文件并清空编辑器内容
- **新增**: 新建文件夹对话框输入文件夹名，创建后刷新文件树
- **APK**: 构建成功并安装到设备
- **发布**: v1.3 — versionCode=8
- **改地址**: 服务器地址改为 `http://serve.srmz.cn:8000`（原 `60.18.38.162`）
