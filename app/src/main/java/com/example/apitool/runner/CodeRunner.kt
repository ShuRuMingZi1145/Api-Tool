package com.example.apitool.runner

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * 在设备上执行代码的统一入口。
 *
 * 设计要点：
 * - 所有脚本写到应用私有目录（`filesDir/scripts`），不再写公共外部存储，用完即删。
 * - 每个子进程都有超时（[timeoutSeconds]），超时后强制 destroy，避免线程永久挂住。
 * - 输出通过 [onOutput] 回调增量返回，回调发生在后台线程。
 */
object CodeRunner {

    /** 执行结果回调。 */
    class Result(
        val exitCode: Int?,
        val output: String,
        val error: String? = null,
        val timedOut: Boolean = false
    )

    private val mainHandler = Handler(Looper.getMainLooper())

    /**
     * 执行一段脚本内容。
     *
     * @param scriptName 用于临时文件名的前缀
     * @param extension 脚本扩展名（py / sh / js 等）
     * @param command 生成实际命令行；首参是脚本路径
     */
    fun runScript(
        context: Context,
        scriptName: String,
        extension: String,
        content: String,
        command: (scriptPath: String) -> List<String>,
        timeoutSeconds: Long = 60,
        workingDir: File? = null,
        onOutput: (String) -> Unit = {},
        onFinish: (Result) -> Unit = {}
    ) {
        val scriptDir = File(context.filesDir, "scripts").apply { mkdirs() }
        val scriptFile = File(scriptDir, "${scriptName}_${System.currentTimeMillis()}.$extension")
        try {
            scriptFile.writeText(content, Charsets.UTF_8)
            runProcess(
                command = command(scriptFile.absolutePath),
                workingDir = workingDir,
                timeoutSeconds = timeoutSeconds,
                onOutput = onOutput,
                onFinish = { result ->
                    try { scriptFile.delete() } catch (_: Exception) { }
                    onFinish(result)
                }
            )
        } catch (e: Exception) {
            try { scriptFile.delete() } catch (_: Exception) { }
            onFinish(Result(null, "", e.message))
        }
    }

    /**
     * 执行一条 shell 命令（终端面板使用）。
     */
    fun runShell(
        command: String,
        timeoutSeconds: Long = 60,
        onOutput: (String) -> Unit = {},
        onFinish: (Result) -> Unit = {}
    ) {
        runProcess(
            command = listOf("/system/bin/sh", "-c", command),
            workingDir = null,
            timeoutSeconds = timeoutSeconds,
            onOutput = onOutput,
            onFinish = onFinish
        )
    }

    /**
     * 启动子进程并流式读取输出；带超时与强制结束。
     */
    fun runProcess(
        command: List<String>,
        workingDir: File?,
        timeoutSeconds: Long,
        onOutput: (String) -> Unit = {},
        onFinish: (Result) -> Unit = {}
    ) {
        Thread {
            var process: Process? = null
            try {
                val pb = ProcessBuilder(command).redirectErrorStream(true)
                if (workingDir != null && workingDir.exists()) pb.directory(workingDir)
                process = pb.start()
                process.outputStream.close()

                val out = StringBuilder()
                val reader = process.inputStream.bufferedReader()
                val readThread = Thread {
                    try {
                        var line = reader.readLine()
                        while (line != null) {
                            synchronized(out) { out.append(line).append('\n') }
                            onOutput(line)
                            line = reader.readLine()
                        }
                    } catch (_: Exception) {
                    }
                }
                readThread.isDaemon = true
                readThread.start()

                val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
                if (!finished) {
                    process.destroyForcibly()
                    readThread.join(500)
                    onFinish(Result(null, synchronized(out) { out.toString() }, "执行超时（${timeoutSeconds}s）", timedOut = true))
                } else {
                    readThread.join(1000)
                    onFinish(Result(process.exitValue(), synchronized(out) { out.toString() }))
                }
            } catch (e: Exception) {
                try { process?.destroyForcibly() } catch (_: Exception) { }
                onFinish(Result(null, "", e.message))
            }
        }.apply { isDaemon = true }.start()
    }

    /**
     * 在主线程执行回调（便于调用方直接更新 Compose 状态）。
     */
    fun onMain(block: () -> Unit) = mainHandler.post(block)
}
