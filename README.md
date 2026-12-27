# API Tool

运行在 Android 上的本地 AI 编程助手：把 **多模型对话、Agent 文件操作、代码编辑器、终端和代码运行** 放进手机。

> 无需账号，也不需要自建服务器。配置一个 OpenAI 兼容的模型服务商即可使用，对话和配置只保存在本机。

## 功能

### 多模型对话
- 支持多个 OpenAI 兼容服务商：自定义 API URL、API Key、模型名、显示名
- 流式输出；可折叠的思考过程；Markdown 渲染
- 历史对话：搜索、按模型分组、删除
- 模型快捷选择：欢迎页卡片或对话页的模型下拉

### Agent
- Agents 模式下，模型可以读写当前项目文件
- Function calling 工具：`read_file`、`write_file`、`create_file`、`list_files`、`create_directory`、`delete_file`
- 兼容旧版文本指令：`【READ/WRITE/LIST/MKDIR/DELETE:路径】`
- Agent / Chat 开关：关闭时只做普通对话，不读项目文件

### IDE 与代码运行
- 多项目管理；文件树抽屉；新建文件/文件夹；长按菜单复制、剪切、移动、粘贴、删除
- 代码编辑器：Kotlin / Java / Python / JS / TS / HTML / CSS / Shell 等语法高亮
- 运行当前文件：内嵌 Python 3.13（ARM64）、Shell、JavaScript（WebView）
- 其他语言（Node.js、Java、Go、Rust、C/C++ 等）通过 Termux 执行
- 终端面板：命令行、交互式 stdin，可拖动调整高度
- 开发环境配置向导：选择使用的语言与版本，供 Agent 参考

### 界面
- 固定深色 Fluent 2 风格：Fluent 中性色 + 品牌蓝、圆角控件、语义化配色
- 首次启动引导 + 欢迎页；空状态提示

## 快速开始

1. **安装 APK**（见下方「构建」）。
2. 首次启动进入开发环境向导，可按需选择语言或跳过。
3. 进入后在欢迎页点击 **去设置添加服务商**（或右上角齿轮）。
4. 在设置里「添加服务商」，填写：
   - API URL：OpenAI 兼容的 `/chat/completions` 地址
   - API Key、模型名称（例如 `deepseek-chat`、`gpt-4o`）
   - 自定义名称（可选，只用于显示）
5. 在 **Agents / IDE** 切换按钮处选择模式：
   - Agents：和模型对话；打开 Agent 后可读写项目文件
   - IDE：创建项目、编辑文件、运行代码

> 本项目没有登录、注册或云同步，也不预置任何模型/API Key；服务商由用户自行添加。

## 构建

环境：Android Studio（Android SDK，compileSdk 36）+ JDK 17 及以上。

```bash
# Windows
.\gradlew.bat assembleDebug

# macOS / Linux
./gradlew assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`

- 版本配置在 [app/build.gradle.kts](app/build.gradle.kts)：`versionName = "1.6"`、`versionCode = 11`、`minSdk = 24`、`targetSdk = 36`。
- 如果 Gradle 配置缓存导致改动没编进去，可先 `./gradlew.bat clean assembleDebug`。

## 目录结构

```
app/src/main/java/com/example/apitool/
  MainActivity.kt          # 入口、配置加载与自动保存、权限引导、页面路由
  data/                    # 数据模型、配置存储、文件操作、密钥加密
  network/ChatClient.kt    # SSE 流式请求与 function calling
  agent/                   # 路径沙箱、Agent 工具、文本指令解析
  runner/CodeRunner.kt     # 脚本 / 终端执行入口（带超时）
  markdown/Markdown.kt     # Markdown 渲染与语法高亮
  ui/chat/ ui/ide/ ui/settings/ ui/setup/   # 各页面 Composable
  ui/theme/Theme.kt        # Fluent 2 深色主题 tokens / shapes / typography
app/src/main/assets/python/ # 内嵌 Python 3.13 (ARM64)
app/src/main/res/          # 图标、主题 XML、资源
app/src/test/              # 单元测试（沙箱、指令解析、文件操作）
docs/app-icon-prompt.md    # 给 GPT 的 App 图标生成提示词
```

## 权限

| 权限 | 用途 |
| --- | --- |
| `INTERNET` | 调用用户配置的模型 API |
| 存储权限（旧版读写 / `MANAGE_EXTERNAL_STORAGE`） | 读写项目文件与外部配置文件 |
| `com.termux.permission.RUN_COMMAND` | 通过 Termux 执行 Node.js 等外部工具链 |
| Shizuku 相关查询 | 检测已安装的 Shizuku，申请可选权限 |

`usesCleartextTraffic=true`：允许调用局域网里的 http 模型服务（如 Ollama、自建网关）。

## 已知限制

- 内嵌 Python 面向 ARM64 设备；其他 ABI 或系统限制下会回退到 Termux。
- 除 Python / Shell / JavaScript 外，运行其他语言前需要自行安装 Termux 和对应工具链。
- 运行代码与 Agent 改文件前请先保存重要数据；模型生成内容需自行核对。
- 所有数据都在本机，没有跨设备同步或账号备份。
- API Key 使用 AndroidKeyStore 加密存储；Agent 的文件操作被限制在当前项目目录内。

## 其他

- 更新日志：[CHANGELOG.md](CHANGELOG.md)
- 应用图标：原稿在 [docs/app-icon.png](docs/app-icon.png)，生成提示词在 [docs/app-icon-prompt.md](docs/app-icon-prompt.md)
- 给 AI 协作者的项目记忆：[PROJECT_MEMORY.md](PROJECT_MEMORY.md)