package com.example.apitool.agent

import com.example.apitool.data.ApiProvider
import com.example.apitool.data.EnvSelection
import com.example.apitool.data.FileOps
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Agent 工具定义与执行。
 *
 * 所有路径都经过 [PathSandbox] 校验，只能操作当前项目目录内的文件。
 */
object AgentTools {

    /** 工具的 JSON Schema 定义（OpenAI function calling 格式）。 */
    fun definitions(): JSONArray = JSONArray().apply {
        put(function("read_file", "读取项目中的文件内容", prop("path", pathParam("文件在项目中的相对路径")), requiredPath()))
        put(
            function(
                "write_file",
                "写入内容到项目中的文件（覆盖已有内容）",
                prop("path", pathParam("文件在项目中的相对路径")).put("content", contentParam()),
                requiredPath()
            )
        )
        put(
            function(
                "create_file",
                "在项目中创建新文件并写入内容",
                prop("path", pathParam("文件在项目中的相对路径")).put("content", contentParam()),
                requiredPath()
            )
        )
        put(
            function(
                "list_files",
                "列出项目目录中的所有文件",
                prop("path", pathParam("子目录相对路径（留空列出根目录）")),
                JSONArray()
            )
        )
        put(
            function(
                "create_directory",
                "在项目中创建目录",
                prop("path", pathParam("目录在项目中的相对路径")),
                requiredPath()
            )
        )
        put(
            function(
                "delete_file",
                "删除项目中的文件或空目录",
                prop("path", pathParam("文件在项目中的相对路径")),
                requiredPath()
            )
        )
    }

    private fun pathParam(description: String) = JSONObject().apply {
        put("type", "string")
        put("description", description)
    }

    private fun contentParam() = JSONObject().apply {
        put("type", "string")
        put("description", "要写入的文件内容")
    }

    private fun requiredPath() = JSONArray().put("path")

    /** 把参数名与参数 schema 包成 properties 里的一个条目。 */
    private fun prop(name: String, schema: JSONObject) = JSONObject().put(name, schema)

    /** 构造 parameters.properties 对象。 */
    private fun props(vararg entries: Pair<String, JSONObject>): JSONObject {
        val o = JSONObject()
        entries.forEach { (k, v) -> o.put(k, v) }
        return o
    }

    private fun function(name: String, description: String, properties: JSONObject, required: JSONArray) =
        JSONObject().apply {
            put("type", "function")
            put("function", JSONObject().apply {
                put("name", name)
                put("description", description)
                put("parameters", JSONObject().apply {
                    put("type", "object")
                    put("properties", properties)
                    if (required.length() > 0) put("required", required)
                })
            })
        }

    /**
     * 执行一次工具调用，返回给模型看的结果文本。
     */
    fun execute(projectRoot: String, funcName: String, argsJson: String): String {
        return try {
        val args = JSONObject(argsJson)
        fun getPath(): String =
            args.optString("path", args.optString("relative_path", "")).takeIf { it.isNotEmpty() } ?: "."

        when (funcName) {
            "read_file" -> {
                val target = PathSandbox.resolve(projectRoot, getPath())
                if (!target.exists()) return "文件不存在: ${target.absolutePath}"
                FileOps.readFile(target.absolutePath)
            }
            "write_file", "create_file" -> {
                val content = args.optString("content", "")
                val target = PathSandbox.resolve(projectRoot, getPath())
                target.parentFile?.mkdirs()
                FileOps.writeFile(target.absolutePath, content)
                "已写入: ${target.absolutePath}"
            }
            "list_files" -> {
                val subPath = args.optString("path", args.optString("relative_path", ""))
                val dir = PathSandbox.resolve(projectRoot, subPath)
                val files = FileOps.listFiles(dir.absolutePath)
                if (files.isEmpty()) "(空目录) ${dir.absolutePath}"
                else files.joinToString("\n") { f ->
                    val prefix = if (f.isDirectory) "[目录] " else "[文件] "
                    val relPath = if (subPath.isEmpty()) f.name else "$subPath/${f.name}"
                    "$prefix$relPath"
                }
            }
            "create_directory" -> {
                val target = PathSandbox.resolve(projectRoot, getPath())
                target.mkdirs()
                "目录已创建"
            }
            "delete_file" -> {
                val target = PathSandbox.resolve(projectRoot, getPath())
                val ok = if (target.isDirectory) target.deleteRecursively() else target.delete()
                if (ok) "已删除" else "删除失败: ${target.absolutePath}"
            }
            else -> "未知操作: $funcName"
        }
    } catch (e: PathSandbox.SandboxViolation) {
        "操作被拒绝: ${e.message}"
        } catch (e: Exception) {
            "操作失败: ${e.message}"
        }
    }

    /**
     * 系统提示词中描述可用工具的部分。
     */
    fun prompt(projectRoot: String, envSelections: List<EnvSelection>): String = buildString {
        append("你是 IDE Agent，运行在 Android 设备上。")
        append("你拥有对项目目录的完整读写权限。")
        append("项目根目录: $projectRoot\n\n")
        if (envSelections.isNotEmpty()) {
            append("用户配置的开发环境:\n")
            envSelections.forEach { e ->
                append("- ${e.name} ${e.version}\n")
            }
            append("\n请根据上述环境生成适配的代码。\n\n")
        }
        append("你可以使用系统提供的工具函数来操作文件：\n")
        append("- write_file / create_file：创建或覆盖写入文件\n")
        append("- read_file：读取文件内容\n")
        append("- list_files：列出目录中的文件\n")
        append("- create_directory：创建目录\n")
        append("- delete_file：删除文件或空目录\n\n")
        append("路径必须是项目根目录下的相对路径，不允许使用绝对路径或 .. 跳出项目。\n")
        append("当用户要求创建或修改文件时，请直接调用 write_file 或 create_file 工具写入完整代码，不要只描述代码而不实际写入。\n")
        append("工具执行结果会自动展示在对话中，你无需额外确认。\n")
    }
}
