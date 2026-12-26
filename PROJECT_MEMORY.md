# API Tool 项目记忆

最后更新：2026-12-26

## 1. 项目与现状
- Android Jetpack Compose 应用，包名 `com.example.apitool`；minSdk 24 / targetSdk 36；`versionName = "1.5"` / `versionCode = 10`。
- 功能：OpenAI 兼容多模型对话、Agents 文件工具、IDE（文件树、语法高亮编辑器、终端、运行代码）、开发环境配置。
- 代码运行：内嵌 Python 3.13（ARM64）、Shell、WebView JavaScript；其他语言走 Termux。
- 已删除登录/注册/账户、云同步、预置服务商（AUTO_PROVIDER）与服务端；无账号、无内置 API Key，配置与对话只存本机。
- 当前 UI 方向：Fluent 2 深色（背景 #1F1F1F、品牌蓝 #479EF5、4dp 控件 / 8dp 卡片圆角）；`themes.xml` 也是深色窗口 + 深色状态栏图标。
- 状态：`assembleDebug` 构建通过；当前无 ADB 设备连接，未做真机验证。

## 2. 关键文件
- `app/src/main/java/com/example/apitool/MainActivity.kt` — 几乎全部 UI 与逻辑（单文件，约 3900 行）。
- `app/src/main/java/com/example/apitool/ui/theme/Theme.kt` — Fluent 2 深色 tokens、shapes、typography。
- `app/src/main/res/values/themes.xml`、`colors.xml` — 深色 window / 状态栏。
- `README.md` — 功能、构建、权限、限制；`CHANGELOG.md` — 更新日志。
- `docs/app-icon-prompt.md` — 给 GPT 的 App 图标提示词；`docs/app-icon.png` 是用户生成的图标原稿（已应用到 launcher icon）。

## 3. 约束（给 AI 协作者）
1. 用中文回复。
2. 不要重新引入登录/注册/账户/云同步/服务器代码；不要加回自动服务商或硬编码 API Key。
3. 不要把真实密钥、密码写进仓库或文档。
4. 保持 Fluent 2 深色主题方向，不要退回默认 Material 紫。
5. 构建命令：`./gradlew.bat assembleDebug`（调试）或 `./gradlew.bat assembleRelease`（发布，非 debuggable，使用 debug 证书签名，产物 `app/build/outputs/apk/release/app-release.apk`）。

## 4. 本轮已完成（2026-12-26）
- 按 Fluent 2 图例重构 UI：深色主题、顶部栏、欢迎页、模型选择、聊天气泡、输入区、IDE 图标、设置页、状态栏。
- 删除客户端登录/注册/账户/同步与预置模型；删除 `server/`、用户脚本与电话权限。
- 线上 `serve.srmz.cn:8000` 的 apitool-server 容器/systemd 单元/`/opt/apitool-server` 已删除；保留 `/数据盘/apitool-data`（账号旧数据，284K）。
- 重写 README、PROJECT_MEMORY.md，新增图标提示词；应用上传的图标原稿 `docs/app-icon.png`（adaptive + 各 DPI 方形/圆形 mipmap）。
- 修复：删登录同步时误删了自动保存用的 LaunchedEffect，导致删除/修改不落盘；已恢复为 configLoaded 后按 providers/conversations/envSelections 变化保存（含清空状态）。版本升至 1.5 (10)。
- 发布设置：release 非 debuggable + debug 签名；GitHub Actions 改 assembleRelease；新增 CHANGELOG.md。

## 5. 剩余项（按顺序）
1. 真机验证 Fluent UI（当前无连接设备）。
2. 可选清理：`/数据盘/apitool-data` 的旧账号数据待决定是否一并删除。