package com.example.apitool.ui.ide

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.apitool.data.EnvSelection
import com.example.apitool.data.FileOps
import com.example.apitool.data.Project
import com.example.apitool.markdown.SyntaxHighlightTransformation
import com.example.apitool.runner.CodeRunner

/** 换行符（用字符码构造，避免源码中出现反斜杠转义）。 */
private val NL: String = Char(10).toString()

/** 美元符号（终端提示符）。 */
private val DOLLAR: String = Char(36).toString()

/** 反斜杠 / 引号字符码，用于 JS 字符串转义。 */
private const val BACKSLASH = 92
private const val QUOTE = 34

/** 把文本转义成可嵌入 JavaScript 字符串字面量的形式。 */
private fun escapeJs(raw: String): String {
    val sb = StringBuilder()
    for (c in raw) {
        when (c) {
            Char(BACKSLASH) -> sb.append(Char(BACKSLASH).toString() + Char(BACKSLASH))
            Char(QUOTE) -> sb.append(Char(BACKSLASH).toString() + Char(QUOTE))
            Char(10) -> sb.append(Char(BACKSLASH).toString() + 'n')
            Char(13) -> sb.append(Char(BACKSLASH).toString() + 'r')
            else -> sb.append(c)
        }
    }
    return sb.toString()
}

/**
 * IDE 模式整块界面。
 *
 * 【状态归属说明】
 * 本文件拥有 IDE 的全部局部状态：当前文件 selectedFilePath、编辑器内容 fileContent、
 * 文件树刷新计数 refreshTrigger、文件树显隐 showFileTree、展开目录 expandedPaths、
 * 剪贴板文件 clipboardFile / isCutAction、各类对话框状态（删除/移动/粘贴/新建文件/
 * 新建文件夹/项目列表）、终端状态 terminalOutput / terminalInput / showTerminal /
 * terminalHeight、运行中的进程 currentRunProcess / currentShellProcess、
 * 安装提示 showInstallPrompt / installLang / installPkgName。
 * 这些状态现在由 IdeScreen 自己持有（此前写在 HomeScreen 的内层分支里），
 * 因此只要 MainActivity 保持对 IdeScreen 的调用，切走 IDE 再切回来
 * 不会丢失编辑器内容、文件选择与终端输出。
 *
 * 【与原实现的差异（缺陷修复）】
 * - D1 切换项目时重置编辑器状态（原来不会，A 项目会看到 B 项目的文件）。
 * - D2 刷新文件树不再清空编辑器内容（原来新建/保存/移动后编辑器被清空）。
 * - D3 运行文件不再静默写回磁盘：只写应用私有目录 filesDir/scripts 下的临时脚本，
 *   执行结束即删除；运行的是「编辑器当前内容（未保存）」。
 * - D4 终端命令带 60 秒超时并强制结束，不再永久挂住。
 * - D5 终端命令也记录当前进程句柄，可向运行中的进程发送输入。
 * - D6 临时脚本不再写公共外部存储 /storage/emulated/0/apitool/。
 * - D7 文件树改为 LazyColumn 惰性渲染一级条目（递归子项仍在 FileTreeItem 内）。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun IdeScreen(
    currentProject: Project?,
    projects: List<Project>,
    envSelections: List<EnvSelection>,
    appContext: Context,
    onSelectProject: (Project?) -> Unit,
    onCreateProject: (String) -> Unit,
    onRenameProject: (Project, String) -> Unit,
    onDeleteProject: (Project) -> Unit,
    innerPadding: PaddingValues = PaddingValues(0.dp)
) {
    // ===== IDE 全部局部状态：现在由 IdeScreen 自己持有 =====
    var selectedFilePath by remember { mutableStateOf<String?>(null) }
    var fileContent by remember { mutableStateOf("") }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var showFileTree by remember { mutableStateOf(false) }
    var expandedPaths by remember { mutableStateOf(setOf<String>()) }
    var clipboardFile by remember { mutableStateOf<java.io.File?>(null) }
    var isCutAction by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var deleteTargetFile by remember { mutableStateOf<java.io.File?>(null) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var moveSourceFile by remember { mutableStateOf<java.io.File?>(null) }
    var moveTargetPath by remember { mutableStateOf("") }
    var showPasteDialog by remember { mutableStateOf(false) }
    var pasteTargetPath by remember { mutableStateOf("") }
    var showCreateFileDialog by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var newFileName by remember { mutableStateOf("") }
    var newFolderName by remember { mutableStateOf("") }
    var createParentDir by remember { mutableStateOf<java.io.File?>(null) }
    var showProjectList by remember { mutableStateOf(false) }
    var runLoading by remember { mutableStateOf(false) }
    var terminalOutput by remember { mutableStateOf("") }
    var terminalInput by remember { mutableStateOf("") }
    var showTerminal by remember { mutableStateOf(false) }
    var terminalHeight by remember { mutableStateOf(200f) }
    val terminalScrollState = rememberScrollState()
    var currentRunProcess by remember { mutableStateOf<java.lang.Process?>(null) }
    var currentShellProcess by remember { mutableStateOf<java.lang.Process?>(null) }
    var showInstallPrompt by remember { mutableStateOf(false) }
    var installLang by remember { mutableStateOf("") }
    var installPkgName by remember { mutableStateOf("") }

    // 终端有新输出时自动滚到底
    LaunchedEffect(terminalOutput) {
        terminalScrollState.animateScrollTo(terminalScrollState.maxValue)
    }

    // D2：刷新只刷新文件树，不再清空编辑器内容 / 当前文件 / 剪贴板
    fun refreshTree() {
        refreshTrigger++
        expandedPaths = setOf()
    }

    fun performDelete(file: java.io.File) {
        if (file.isDirectory) file.deleteRecursively() else file.delete()
        refreshTree()
    }

    fun performMove(source: java.io.File, targetDir: String) {
        val destDir = java.io.File(currentProject?.path ?: "", targetDir)
        destDir.mkdirs()
        source.renameTo(java.io.File(destDir, source.name))
        refreshTree()
    }

    fun performPaste(targetDir: String) {
        val clip = clipboardFile ?: return
        val destDir = java.io.File(currentProject?.path ?: "", targetDir)
        destDir.mkdirs()
        val dest = java.io.File(destDir, clip.name)
        if (isCutAction) {
            clip.renameTo(dest)
        } else {
            if (clip.isDirectory) clip.copyRecursively(dest, true) else clip.copyTo(dest, true)
        }
        clipboardFile = null
        refreshTree()
    }

    fun getLanguageForExt(ext: String): String = when (ext.lowercase()) {
        "py" -> "Python"
        "java" -> "Java"
        "kt", "kts" -> "Kotlin"
        "js", "mjs" -> "JavaScript (Node.js)"
        "ts" -> "TypeScript"
        "go" -> "Go"
        "rs" -> "Rust"
        "cpp", "cc", "cxx", "hpp" -> "C++"
        "c", "h" -> "C"
        "cs" -> "C#"
        "rb" -> "Ruby"
        "php" -> "PHP"
        "scala", "sc" -> "Scala"
        "sh", "bash" -> "Shell"
        "html", "htm" -> "HTML/CSS"
        "css" -> "CSS"
        "vue" -> "Vue.js"
        "jsx", "tsx" -> "React"
        "swift" -> "Swift"
        "r" -> "R"
        else -> ""
    }

    fun getRuntimeCmd(ext: String): List<String>? = when (ext.lowercase()) {
        "sh", "bash" -> listOf("sh")
        "py" -> listOf("python3", "python")
        "js", "mjs" -> listOf("node")
        "java" -> listOf("java")
        "kt", "kts" -> listOf("kotlin")
        "go" -> listOf("go", "run")
        "rs" -> listOf("rustc")
        "cpp", "cc", "cxx" -> listOf("g++", "clang++")
        "c" -> listOf("gcc", "clang")
        else -> null
    }

    fun appendTerminal(text: String) {
        terminalOutput = terminalOutput + text + NL
        showTerminal = true
    }

    /**
     * D4 / D5：执行一条终端命令。
     *
     * - 带 60 秒超时，超时后 destroyForcibly 强制结束，不再永久挂住；
     * - 记录当前进程句柄（currentShellProcess），因此「向运行中进程发送输入」
     *   对终端命令同样有效；
     * - 输出逐行追加到终端面板。
     *
     * 说明：CodeRunner.runShell 不对外暴露 Process 句柄，无法同时满足 D5，
     * 因此按 D5 明确给出的兜底方案，这里用 ProcessBuilder 自行启动 shell，
     * 并实现与 CodeRunner 等价的 60 秒超时 + 强制结束语义。
     */
    fun executeTerminalCommand(cmd: String) {
        if (cmd.isBlank()) return

        val running = currentRunProcess
        if (running != null && running.isAlive) {
            // 向运行中的脚本进程发送输入
            try {
                running.outputStream.write((cmd + NL).toByteArray())
                running.outputStream.flush()
                appendTerminal("→ " + cmd)
            } catch (e: Exception) {
                appendTerminal("❌ 发送输入失败: " + e.message)
            }
            terminalInput = ""
            return
        }

        val shell = currentShellProcess
        if (shell != null && shell.isAlive) {
            // 向运行中的 shell 进程发送输入
            try {
                shell.outputStream.write((cmd + NL).toByteArray())
                shell.outputStream.flush()
                appendTerminal("→ " + cmd)
            } catch (e: Exception) {
                appendTerminal("❌ 发送输入失败: " + e.message)
            }
            terminalInput = ""
            return
        }

        appendTerminal(DOLLAR + " " + cmd)
        terminalInput = ""
        Thread {
            try {
                val proc = ProcessBuilder("/system/bin/sh", "-c", cmd)
                    .redirectErrorStream(true)
                    .start()
                android.os.Handler(android.os.Looper.getMainLooper()).post { currentShellProcess = proc }
                val reader = Thread {
                    try {
                        proc.inputStream.bufferedReader().forEachLine { line ->
                            android.os.Handler(android.os.Looper.getMainLooper()).post { appendTerminal(line) }
                        }
                    } catch (_: Exception) {
                    }
                }
                reader.isDaemon = true
                reader.start();
                val finished = proc.waitFor(60, java.util.concurrent.TimeUnit.SECONDS)
                if (!finished) {
                    proc.destroyForcibly();
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        appendTerminal("❌ 命令超时（60s），已强制结束")
                    }
                }
            } catch (e: Exception) {
                android.os.Handler(android.os.Looper.getMainLooper()).post { appendTerminal("❌ " + e.message) }
            } finally {
                android.os.Handler(android.os.Looper.getMainLooper()).post { currentShellProcess = null }
            }
        }.apply { isDaemon = true }.start()
    }

    /**
     * 运行当前编辑器内容。
     *
     * D3 / D6：不再把编辑器内容写回磁盘，而是写到应用私有目录 filesDir/scripts 下的
     * 临时脚本；执行结束后删除临时文件。因此运行的是「编辑器当前内容（未保存）」。
     */
    fun runCurrentFile(path: String, content: String, envs: List<EnvSelection>, ctx: Context) {
        val ext = path.substringAfterLast('.', "")
        if (ext.isEmpty()) return
        val cmds = getRuntimeCmd(ext)
        if (cmds == null) {
            appendTerminal("⚠️ 不支持的文件类型: ." + ext)
            return
        }

        if (ext.lowercase() == "js" || ext.lowercase() == "mjs") {
            runLoading = true
            val webView = android.webkit.WebView(ctx)
            webView.settings.javaScriptEnabled = true
            webView.addJavascriptInterface(object {
                @android.webkit.JavascriptInterface
                fun onResult(result: String) {
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        appendTerminal("✅ JavaScript 运行结果:" + NL + result)
                        runLoading = false
                    }
                }

                @android.webkit.JavascriptInterface
                fun onError(error: String) {
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        appendTerminal("❌ JavaScript 运行失败:" + NL + error)
                        runLoading = false
                    }
                }
            }, "Android")
            val wrapped = "try { var result = (function() { " + escapeJs(content) +
                " })(); Android.onResult(result !== undefined ? String(result) : '(undefined)'); }" +
                " catch(e) { Android.onError(e.message); }"
            webView.evaluateJavascript("(function(){ " + wrapped + " })()", null)
            showTerminal = true
            return
        }

        val firstCmd = cmds.first()
        val lang = getLanguageForExt(ext)

        // D6：临时脚本只写到应用私有目录，不再写公共外部存储
        val scriptDir = java.io.File(ctx.filesDir, "scripts").apply { mkdirs() }
        val scriptFile = java.io.File(scriptDir, "run_" + System.nanoTime() + "." + ext)
        scriptFile.writeText(content)
        scriptFile.setReadable(true, false)
        scriptFile.setWritable(true, false)

        runLoading = true
        showTerminal = true
        appendTerminal(NL + "▶ 运行 " + lang + ": " + java.io.File(path).name + "（编辑器当前内容，未保存）")

        Thread {
            try {
                var executed = false

                // Python: 尝试内嵌解释器
                if (ext.lowercase() == "py") {
                    val pythonDir = java.io.File(ctx.filesDir, "python")
                    val pythonBin = java.io.File(pythonDir, "bin/python3.13")
                    if (!pythonBin.isFile || pythonBin.length() == 0L) {
                        try {
                            if (pythonDir.exists()) pythonDir.deleteRecursively()
                            pythonDir.mkdirs()
                            val tmpZip = java.io.File(ctx.cacheDir, "python_extract.zip")
                            ctx.assets.open("python/python.zip").use { src ->
                                tmpZip.outputStream().use { dst -> src.copyTo(dst) }
                            }
                            if (!tmpZip.isFile || tmpZip.length() < 1024L)
                                throw java.io.IOException("Temp zip empty: " + tmpZip.length() + " bytes")
                            val zf = java.util.zip.ZipFile(tmpZip)
                            val entries = zf.entries()
                            while (entries.hasMoreElements()) {
                                val ze = entries.nextElement()
                                val f = java.io.File(pythonDir, ze.name)
                                if (ze.isDirectory) f.mkdirs()
                                else {
                                    f.parentFile?.mkdirs()
                                    zf.getInputStream(ze).use { src -> f.outputStream().use { dst -> src.copyTo(dst) } }
                                }
                            }
                            zf.close();
                            tmpZip.delete();
                            fun setExecRecursive(dir: java.io.File) {
                                dir.listFiles()?.forEach { f ->
                                    if (f.isDirectory) setExecRecursive(f)
                                    else f.setExecutable(true, false)
                                }
                            }
                            setExecRecursive(java.io.File(pythonDir, "bin"))
                            try {
                                val p = Runtime.getRuntime().exec(
                                    arrayOf("chmod", "-R", "755", java.io.File(pythonDir, "bin").absolutePath)
                                )
                                p.waitFor(3, java.util.concurrent.TimeUnit.SECONDS)
                            } catch (_: Exception) {
                            }
                        } catch (e: Exception) {
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                appendTerminal("⚠️ 内嵌 Python 提取失败: " + e.message)
                            }
                        }
                    }
                    if (pythonBin.isFile && pythonBin.length() > 0L) {
                        val linker = if (java.io.File("/system/bin/linker64").exists())
                            "/system/bin/linker64" else "/system/bin/linker"
                        val envMap = mapOf(
                            "LD_LIBRARY_PATH" to pythonDir.absolutePath + "/lib",
                            "PYTHONHOME" to pythonDir.absolutePath,
                            "HOME" to ctx.filesDir.absolutePath
                        )

                        fun runPythonProc(cmd: List<String>) {
                            try {
                                val proc = ProcessBuilder(cmd).apply {
                                    envMap.forEach { (k, v) -> environment()[k] = v }
                                    redirectErrorStream(true)
                                }.start()
                                currentRunProcess = proc
                                executed = true
                                val reader = proc.inputStream.bufferedReader()
                                var line: String?
                                while (reader.readLine().also { line = it } != null) {
                                    val l = line
                                    android.os.Handler(android.os.Looper.getMainLooper()).post { appendTerminal(l!!) }
                                }
                                val finished = proc.waitFor(60, java.util.concurrent.TimeUnit.SECONDS)
                                if (!finished) {
                                    proc.destroyForcibly();
                                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                                        appendTerminal("❌ 运行超时（60s），已强制结束")
                                    }
                                }
                            } catch (e: Exception) {
                                android.os.Handler(android.os.Looper.getMainLooper()).post {
                                    appendTerminal("⚠️ 运行异常: " + e.message)
                                }
                            } finally {
                                android.os.Handler(android.os.Looper.getMainLooper()).post { currentRunProcess = null }
                                // D3 / D6：执行结束后删除临时脚本
                                try { scriptFile.delete() } catch (_: Exception) { }
                            }
                        }

                        // 通过 linker 运行（Android 14+ 可用）
                        runPythonProc(listOf(linker, pythonBin.absolutePath, scriptFile.absolutePath))
                    }
                }

                // Termux
                if (!executed) {
                    val termuxInstalled = try {
                        ctx.packageManager.getPackageInfo("com.termux", 0); true
                    } catch (_: Exception) {
                        false
                    }
                    if (termuxInstalled) {
                        CodeRunner.runProcess(
                            command = listOf("/data/data/com.termux/files/usr/bin/" + firstCmd, scriptFile.absolutePath),
                            workingDir = null,
                            timeoutSeconds = 60,
                            onOutput = { line -> CodeRunner.onMain { appendTerminal(line) } },
                            onFinish = { result ->
                                CodeRunner.onMain {
                                    if (result.timedOut) {
                                        appendTerminal("❌ 运行超时（60s），已强制结束")
                                    } else if (result.output.isEmpty()) {
                                        appendTerminal("(无输出)")
                                    }
                                    runLoading = false
                                    try { scriptFile.delete() } catch (_: Exception) { }
                                }
                            }
                        )
                        executed = true
                    } else {
                        // 没有可用运行环境时给出安装引导
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            installLang = lang
                            installPkgName = when (ext.lowercase()) {
                                "py" -> "python"
                                "node" -> "nodejs"
                                else -> "python"
                            }
                            showInstallPrompt = true
                        }
                    }
                }

                if (!executed) {
                    try {
                        val uri = android.net.Uri.fromFile(scriptFile)
                        ctx.startActivity(
                            android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, "text/plain")
                                setClassName("com.termux", "com.termux.app.TermuxActivity")
                                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                        )
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            appendTerminal("📂 已在 Termux 中打开")
                        }
                    } catch (_: Exception) {
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            appendTerminal("❌ Android 14+ 禁止从应用目录执行二进制文件。请安装 Termux (F-Droid) 并执行: pkg install python")
                        }
                    }
                    try { scriptFile.delete() } catch (_: Exception) { }
                    runLoading = false
                }
            } catch (e: Exception) {
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    appendTerminal("❌ 运行失败: " + e.message)
                }
                try { scriptFile.delete() } catch (_: Exception) { }
                runLoading = false
            }
        }.apply { isDaemon = true }.start()
    }

    if (currentProject == null) {
        // ===== 没有选中项目：创建项目界面 =====
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(32.dp))
            Text("创建项目", style = MaterialTheme.typography.headlineSmall)
            Spacer(modifier = Modifier.height(24.dp))
            var projectName by remember { mutableStateOf("") }
            OutlinedTextField(
                value = projectName,
                onValueChange = { projectName = it },
                label = { Text("项目名称") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                shape = MaterialTheme.shapes.small,
                onClick = {
                    if (projectName.isNotBlank()) {
                        onCreateProject(projectName.trim())
                    }
                },
                enabled = projectName.isNotBlank()
            ) {
                Text("创建项目")
            }
            if (projects.isNotEmpty()) {
                Spacer(modifier = Modifier.height(24.dp))
                Text("已有项目", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(projects, key = { it.path }) { p ->
                        val fileCount = remember(p) { FileOps.listFiles(p.path).size }
                        var showMenu by remember { mutableStateOf(false) }
                        var showRenameDialog by remember { mutableStateOf(false) }
                        var showDeleteConfirm by remember { mutableStateOf(false) }
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .combinedClickable(
                                    onClick = { onSelectProject(p) },
                                    onLongClick = { showMenu = true }
                                ),
                            colors = CardDefaults.cardColors(
                                containerColor = if (p == currentProject)
                                    MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = p.name,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "$fileCount 个文件",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
                                            .format(java.util.Date(p.createdAt)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Box { }
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("重命名") },
                                    onClick = { showMenu = false; showRenameDialog = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("删除", color = MaterialTheme.colorScheme.error) },
                                    onClick = { showMenu = false; showDeleteConfirm = true }
                                )
                            }
                        }
                        if (showRenameDialog) {
                            var newName by remember { mutableStateOf(p.name) }
                            AlertDialog(
                                onDismissRequest = { showRenameDialog = false },
                                title = { Text("重命名项目") },
                                text = {
                                    OutlinedTextField(
                                        value = newName, onValueChange = { newName = it },
                                        label = { Text("新名称") }, singleLine = true
                                    )
                                },
                                confirmButton = {
                                    Button(shape = MaterialTheme.shapes.small, onClick = {
                                        if (newName.isNotBlank() && newName != p.name) {
                                            onRenameProject(p, newName.trim())
                                        }
                                        showRenameDialog = false
                                    }) { Text("确定") }
                                },
                                dismissButton = {
                                    TextButton(shape = MaterialTheme.shapes.small, onClick = { showRenameDialog = false }) {
                                        Text("取消")
                                    }
                                }
                            )
                        }
                        if (showDeleteConfirm) {
                            AlertDialog(
                                onDismissRequest = { showDeleteConfirm = false },
                                title = { Text("删除项目") },
                                text = { Text("确定要删除「" + p.name + "」吗？此操作不可恢复。") },
                                confirmButton = {
                                    Button(
                                        shape = MaterialTheme.shapes.small,
                                        onClick = {
                                            onDeleteProject(p)
                                            showDeleteConfirm = false
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                    ) {
                                        Text("删除")
                                    }
                                },
                                dismissButton = {
                                    TextButton(shape = MaterialTheme.shapes.small, onClick = { showDeleteConfirm = false }) {
                                        Text("取消")
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    } else {
        val project = currentProject

        // D1：切换项目时清空上一个项目的文件选择、内容、展开状态与剪贴板
        LaunchedEffect(project.path) {
            selectedFilePath = null
            fileContent = ""
            expandedPaths = emptySet()
            clipboardFile = null
        }

        Column(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { showFileTree = !showFileTree }) {
                    Icon(Icons.AutoMirrored.Filled.List, contentDescription = "文件树")
                }
                Text(
                    text = project.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                        .clickable { showProjectList = true }
                )
                IconButton(onClick = { onSelectProject(null) }) {
                    Icon(Icons.Default.Close, contentDescription = "关闭项目", modifier = Modifier.size(18.dp))
                }
                if (clipboardFile != null) {
                    TextButton(shape = MaterialTheme.shapes.small, onClick = { pasteTargetPath = ""; showPasteDialog = true }) {
                        Text("粘贴")
                    }
                }
                if (selectedFilePath != null) {
                    TextButton(shape = MaterialTheme.shapes.small, onClick = {
                        FileOps.writeFile(selectedFilePath!!, fileContent)
                        android.widget.Toast.makeText(appContext, "已保存", android.widget.Toast.LENGTH_SHORT).show()
                    }) {
                        Text("保存")
                    }
                    IconButton(onClick = {
                        runCurrentFile(selectedFilePath!!, fileContent, envSelections, appContext)
                    }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "运行", modifier = Modifier.size(22.dp))
                    }
                }
                TextButton(shape = MaterialTheme.shapes.small, onClick = { showTerminal = !showTerminal }) {
                    Text(">_")
                }
                IconButton(onClick = { refreshTree() }) {
                    Icon(Icons.Default.Refresh, contentDescription = "刷新", modifier = Modifier.size(20.dp))
                }
            }
            Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxSize().padding(start = 4.dp)) {
                        if (selectedFilePath != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = java.io.File(selectedFilePath!!).name,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            val highlightExt = selectedFilePath!!.substringAfterLast('.')
                            val highlightTrans = remember(highlightExt) { SyntaxHighlightTransformation(highlightExt) }
                            Box(
                                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLowest)
                            ) {
                                OutlinedTextField(
                                    value = fileContent,
                                    onValueChange = { fileContent = it },
                                    modifier = Modifier.fillMaxSize(),
                                    textStyle = TextStyle(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        color = Color(0xFFD4D4D4)
                                    ),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        cursorColor = Color(0xFFFFFFFF),
                                        focusedBorderColor = Color(0xFF3C3C3C),
                                        unfocusedBorderColor = Color(0xFF3C3C3C),
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent,
                                        focusedTextColor = Color(0xFFD4D4D4),
                                        unfocusedTextColor = Color(0xFFD4D4D4)
                                    ),
                                    visualTransformation = highlightTrans
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("选择文件进行编辑", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                // 终端面板
                if (showTerminal) {
                    // 可拖拽分隔条
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                            .pointerInput(Unit) {
                                detectDragGestures { _, dragAmount ->
                                    terminalHeight = (terminalHeight - dragAmount.y / 3f).coerceIn(80f, 800f)
                                }
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 40.dp, height = 4.dp)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.outline)
                                .align(Alignment.Center)
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(terminalHeight.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        // 终端标题栏
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("终端", color = Color(0xFFCCCCCC), fontSize = 11.sp, modifier = Modifier.weight(1f))
                            IconButton(onClick = { showTerminal = false }, modifier = Modifier.size(32.dp)) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "关闭终端",
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        // 终端输出
                        Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(4.dp)) {
                            Text(
                                text = terminalOutput.ifEmpty { "准备就绪" + NL + "点击 ▶ 运行文件或在下方输入命令" },
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = Color(0xFFD4D4D4),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(terminalScrollState)
                            )
                        }
                        // 终端输入行
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(DOLLAR, color = Color(0xFF6A9955), fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                            OutlinedTextField(
                                value = terminalInput,
                                onValueChange = { terminalInput = it },
                                modifier = Modifier.weight(1f).heightIn(min = 28.dp),
                                textStyle = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    color = Color(0xFFD4D4D4)
                                ),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color.Transparent,
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedTextColor = Color(0xFFD4D4D4),
                                    unfocusedTextColor = Color(0xFFD4D4D4)
                                ),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(onSend = { executeTerminalCommand(terminalInput) })
                            )
                            TextButton(shape = MaterialTheme.shapes.small, onClick = { executeTerminalCommand(terminalInput) }) {
                                Text("▶", fontSize = 10.sp)
                            }
                        }
                    }
                }

                if (showFileTree) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.3f))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { showFileTree = false }
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(0.55f)
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(end = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("文件", style = MaterialTheme.typography.titleSmall)
                                Row {
                                    IconButton(onClick = {
                                        createParentDir = java.io.File(project.path)
                                        newFileName = ""
                                        showCreateFileDialog = true
                                    }) {
                                        Icon(Icons.Default.Add, contentDescription = "新建文件", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = {
                                        createParentDir = java.io.File(project.path)
                                        newFolderName = ""
                                        showCreateFolderDialog = true
                                    }) {
                                        Icon(Icons.Default.Add, contentDescription = "新建文件夹", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { showFileTree = false }) {
                                        Icon(Icons.Default.Close, contentDescription = "关闭文件树", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            // D7 / D8：文件树改为 LazyColumn 渲染一级条目，并提供 key
                            LazyColumn(modifier = Modifier.weight(1f)) {
                                    items(
                                        items = FileOps.listFiles(project.path),
                                        key = { refreshTrigger.toString() + "_" + it.absolutePath }
                                    ) { file ->
                                        FileTreeItem(
                                            file = file,
                                            depth = 0,
                                            expandedPaths = expandedPaths,
                                            selectedFilePath = selectedFilePath,
                                            onOpenFile = { f ->
                                                selectedFilePath = f.absolutePath
                                                fileContent = FileOps.readFile(f.absolutePath)
                                            },
                                            onToggleExpand = { f ->
                                                expandedPaths = if (f.absolutePath in expandedPaths)
                                                    expandedPaths - f.absolutePath
                                                else expandedPaths + f.absolutePath
                                            },
                                            onNewFile = { f ->
                                                createParentDir = if (f.isDirectory) f else f.parentFile
                                                newFileName = ""
                                                showCreateFileDialog = true
                                            },
                                            onNewFolder = { f ->
                                                createParentDir = if (f.isDirectory) f else f.parentFile
                                                newFolderName = ""
                                                showCreateFolderDialog = true
                                            },
                                            onCopy = { f ->
                                                clipboardFile = f
                                                isCutAction = false
                                            },
                                            onCut = { f ->
                                                clipboardFile = f
                                                isCutAction = true
                                            },
                                            onMove = { f ->
                                                moveSourceFile = f
                                                moveTargetPath = ""
                                                showMoveDialog = true
                                            },
                                            onDelete = { f ->
                                                deleteTargetFile = f
                                                showDeleteConfirm = true
                                            }
                                        )
                                    }
                            }
                        }
                    }
                }
            }
        }

        if (showDeleteConfirm && deleteTargetFile != null) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false; deleteTargetFile = null },
                title = { Text("确认删除") },
                text = { Text("确定要删除 " + deleteTargetFile!!.name + " 吗？") },
                confirmButton = {
                    TextButton(shape = MaterialTheme.shapes.small, onClick = {
                        performDelete(deleteTargetFile!!)
                        showDeleteConfirm = false; deleteTargetFile = null
                    }) { Text("删除") }
                },
                dismissButton = {
                    TextButton(shape = MaterialTheme.shapes.small, onClick = { showDeleteConfirm = false; deleteTargetFile = null }) {
                        Text("取消")
                    }
                }
            )
        }

        if (showMoveDialog && moveSourceFile != null) {
            AlertDialog(
                onDismissRequest = { showMoveDialog = false; moveSourceFile = null },
                title = { Text("移动文件") },
                text = {
                    Column {
                        Text("将 " + moveSourceFile!!.name + " 移动到：")
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = moveTargetPath,
                            onValueChange = { moveTargetPath = it },
                            label = { Text("目标目录（项目相对路径，留空为根目录）") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(shape = MaterialTheme.shapes.small, onClick = {
                        performMove(moveSourceFile!!, moveTargetPath)
                        showMoveDialog = false; moveSourceFile = null
                    }) { Text("移动") }
                },
                dismissButton = {
                    TextButton(shape = MaterialTheme.shapes.small, onClick = { showMoveDialog = false; moveSourceFile = null }) {
                        Text("取消")
                    }
                }
            )
        }

        if (showPasteDialog && clipboardFile != null) {
            AlertDialog(
                onDismissRequest = { showPasteDialog = false },
                title = { Text("粘贴文件") },
                text = {
                    Column {
                        Text("将 " + clipboardFile!!.name + " 粘贴到：")
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = pasteTargetPath,
                            onValueChange = { pasteTargetPath = it },
                            label = { Text("目标目录（项目相对路径，留空为根目录）") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(shape = MaterialTheme.shapes.small, onClick = {
                        performPaste(pasteTargetPath)
                        showPasteDialog = false
                    }) { Text("粘贴") }
                },
                dismissButton = {
                    TextButton(shape = MaterialTheme.shapes.small, onClick = { showPasteDialog = false }) { Text("取消") }
                }
            )
        }

        if (showCreateFileDialog && createParentDir != null) {
            AlertDialog(
                onDismissRequest = { showCreateFileDialog = false },
                title = { Text("新建文件") },
                text = {
                    Column {
                        Text("在 " + createParentDir!!.name + " 中创建：")
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = newFileName,
                            onValueChange = { newFileName = it },
                            label = { Text("文件名（含扩展名）") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(shape = MaterialTheme.shapes.small,
                        onClick = {
                            val name = newFileName.trim()
                            if (name.isNotEmpty()) {
                                val f = java.io.File(createParentDir, name)
                                if (!f.exists()) {
                                    f.parentFile?.mkdirs()
                                    f.createNewFile()
                                    selectedFilePath = f.absolutePath
                                    fileContent = ""
                                } else {
                                    android.widget.Toast.makeText(appContext, "⚠️ 文件已存在", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                            showCreateFileDialog = false
                            refreshTree()
                        }
                    ) { Text("创建") }
                },
                dismissButton = {
                    TextButton(shape = MaterialTheme.shapes.small, onClick = { showCreateFileDialog = false }) { Text("取消") }
                }
            )
        }

        if (showCreateFolderDialog && createParentDir != null) {
            AlertDialog(
                onDismissRequest = { showCreateFolderDialog = false },
                title = { Text("新建文件夹") },
                text = {
                    Column {
                        Text("在 " + createParentDir!!.name + " 中创建：")
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = newFolderName,
                            onValueChange = { newFolderName = it },
                            label = { Text("文件夹名称") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(shape = MaterialTheme.shapes.small,
                        onClick = {
                            val name = newFolderName.trim()
                            if (name.isNotEmpty()) {
                                val dir = java.io.File(createParentDir, name)
                                if (!dir.exists()) {
                                    dir.mkdirs()
                                } else {
                                    android.widget.Toast.makeText(appContext, "⚠️ 文件夹已存在", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                            showCreateFolderDialog = false
                            refreshTree()
                        }
                    ) { Text("创建") }
                },
                dismissButton = {
                    TextButton(shape = MaterialTheme.shapes.small, onClick = { showCreateFolderDialog = false }) { Text("取消") }
                }
            )
        }

        if (showProjectList) {
            AlertDialog(
                onDismissRequest = { showProjectList = false },
                title = { Text("选择项目") },
                text = {
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp)) {
                        items(projects, key = { it.path }) { p ->
                            Card(
                                onClick = {
                                    onSelectProject(p)
                                    showProjectList = false
                                    refreshTree()
                                },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (p == currentProject)
                                        MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = p.name,
                                        modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = java.text.SimpleDateFormat("MM-dd", java.util.Locale.getDefault())
                                            .format(java.util.Date(p.createdAt)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(shape = MaterialTheme.shapes.small, onClick = { showProjectList = false }) { Text("取消") }
                }
            )
        }

        if (showInstallPrompt) {
            AlertDialog(
                onDismissRequest = { showInstallPrompt = false },
                title = { Text("安装 " + installLang + " 环境") },
                text = {
                    Column {
                        Text("当前设备未检测到 " + installLang + " 运行环境。")
                        Spacer(Modifier.height(8.dp))
                        Text("是否安装 Termux 并在其中安装 " + installPkgName + " 包？")
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "步骤：" + NL +
                                "1. 从 GitHub 下载 Termux (已自动打开页面)" + NL +
                                "2. 安装后打开 Termux，运行：" + NL +
                                "   pkg install " + installPkgName + NL +
                                "3. 返回本应用再次点击 ▶ 运行",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                confirmButton = {
                    TextButton(shape = MaterialTheme.shapes.small, onClick = {
                        showInstallPrompt = false
                        try {
                            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW)
                            intent.data = android.net.Uri.parse("https://github.com/termux/termux-app/releases")
                            appContext.startActivity(intent)
                        } catch (_: Exception) {
                        }
                    }) { Text("去下载 Termux") }
                },
                dismissButton = {
                    TextButton(shape = MaterialTheme.shapes.small, onClick = { showInstallPrompt = false }) { Text("稍后") }
                }
            )
        }
    }
}

/**
 * 文件树条目（递归子项保持在内部）。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileTreeItem(
    file: java.io.File,
    depth: Int,
    expandedPaths: Set<String>,
    selectedFilePath: String?,
    onOpenFile: (java.io.File) -> Unit,
    onToggleExpand: (java.io.File) -> Unit,
    onNewFile: (java.io.File) -> Unit,
    onNewFolder: (java.io.File) -> Unit,
    onCopy: (java.io.File) -> Unit,
    onCut: (java.io.File) -> Unit,
    onMove: (java.io.File) -> Unit,
    onDelete: (java.io.File) -> Unit
) {
    val isExpanded = file.absolutePath in expandedPaths
    var showCtxMenu by remember { mutableStateOf(false) }

    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = (depth * 20).dp)
                .combinedClickable(
                    onClick = {
                        if (file.isDirectory) {
                            onToggleExpand(file)
                        } else {
                            onOpenFile(file)
                        }
                    },
                    onLongClick = { showCtxMenu = true }
                )
                .background(
                    if (file.absolutePath == selectedFilePath) MaterialTheme.colorScheme.primaryContainer
                    else Color.Transparent
                )
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (file.isDirectory) {
                Text(
                    if (isExpanded) "▾" else "▸",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(6.dp))
            } else {
                Spacer(Modifier.width(18.dp))
            }
            Text(
                text = if (file.isDirectory) file.name else file.nameWithoutExtension,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
            if (!file.isDirectory) {
                val ext = file.extension
                if (ext.isNotEmpty()) {
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = "." + ext,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 10.sp
                    )
                }
            }
        }

        DropdownMenu(
            expanded = showCtxMenu,
            onDismissRequest = { showCtxMenu = false }
        ) {
            DropdownMenuItem(
                text = { Text("新建文件") },
                onClick = {
                    onNewFile(file)
                    showCtxMenu = false
                }
            )
            DropdownMenuItem(
                text = { Text("新建文件夹") },
                onClick = {
                    onNewFolder(file)
                    showCtxMenu = false
                }
            )
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("复制") },
                onClick = {
                    onCopy(file)
                    showCtxMenu = false
                }
            )
            DropdownMenuItem(
                text = { Text("剪切") },
                onClick = {
                    onCut(file)
                    showCtxMenu = false
                }
            )
            DropdownMenuItem(
                text = { Text("移动") },
                onClick = {
                    onMove(file)
                    showCtxMenu = false
                }
            )
            DropdownMenuItem(
                text = { Text("删除") },
                onClick = {
                    onDelete(file)
                    showCtxMenu = false
                }
            )
        }
    }

    if (file.isDirectory && isExpanded) {
        val children = FileOps.listFiles(file.absolutePath)
        children.forEach { child ->
            FileTreeItem(
                file = child,
                depth = depth + 1,
                expandedPaths = expandedPaths,
                selectedFilePath = selectedFilePath,
                onOpenFile = onOpenFile,
                onToggleExpand = onToggleExpand,
                onNewFile = onNewFile,
                onNewFolder = onNewFolder,
                onCopy = onCopy,
                onCut = onCut,
                onMove = onMove,
                onDelete = onDelete
            )
        }
    }
}
