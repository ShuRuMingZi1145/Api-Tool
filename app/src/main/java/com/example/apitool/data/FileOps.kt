package com.example.apitool.data

import android.content.Context
import android.os.Environment
import java.io.File

/**
 * 项目与文件操作。
 *
 * 约定：
 * - 项目名先经 [sanitizeName] 净化，避免 `../` 或绝对路径把项目建到项目目录之外。
 * - 所有对外暴露的文件操作都应通过 [resolveWithin] 做路径沙箱校验。
 */
object FileOps {
    private const val PROJECTS_DIR = "API Tool配置文件"

    fun getExternalBase(): File =
        File(Environment.getExternalStorageDirectory(), "$PROJECTS_DIR/projects")

    private fun getInternalBase(context: Context): File =
        File(context.filesDir, "projects")

    /**
     * 净化用户输入的名称：去掉路径分隔符与控制字符，限制长度，返回 null 表示非法。
     */
    fun sanitizeName(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.length > 60) return null
        if (trimmed.contains('/') || trimmed.contains('\\')) return null
        if (trimmed == "." || trimmed == "..") return null
        if (trimmed.any { it.isISOControl() }) return null
        return trimmed
    }

    private fun getProjectDir(context: Context, name: String): File {
        val safeName = sanitizeName(name) ?: "project"
        val ext = getExternalBase()
        if (ext.exists() || ext.mkdirs()) {
            val dir = File(ext, safeName)
            dir.mkdirs()
            return dir
        }
        val dir = File(getInternalBase(context), safeName)
        dir.mkdirs()
        return dir
    }

    fun loadProjects(context: Context): List<Project> {
        val list = mutableListOf<Project>()
        val ext = getExternalBase()
        val int = getInternalBase(context)

        // Migrate projects from internal → external so they're visible via file manager
        if (int.exists() && (ext.exists() || ext.mkdirs())) {
            int.listFiles()?.filter { it.isDirectory }?.forEach { f ->
                val extDir = File(ext, f.name)
                if (!extDir.exists()) {
                    try { f.copyRecursively(extDir, true); f.deleteRecursively() } catch (_: Exception) { }
                } else {
                    try { f.deleteRecursively() } catch (_: Exception) { }
                }
            }
        }

        val source = if (ext.exists()) ext else int
        if (source.exists()) {
            source.listFiles()?.filter { it.isDirectory }?.forEach { f ->
                list.add(Project(name = f.name, path = f.absolutePath, createdAt = f.lastModified()))
            }
        }

        return list.sortedByDescending { it.createdAt }
    }

    fun createProject(context: Context, name: String): Project? {
        val safeName = sanitizeName(name) ?: return null
        val dir = getProjectDir(context, safeName)
        return Project(name = safeName, path = dir.absolutePath)
    }

    fun listFiles(projectPath: String): List<File> {
        val dir = File(projectPath)
        if (!dir.exists()) return emptyList()
        return dir.listFiles()?.sortedWith(compareBy({ it.isDirectory }, { it.name })) ?: emptyList()
    }

    fun readFile(filePath: String): String =
        File(filePath).readText(Charsets.UTF_8)

    fun writeFile(filePath: String, content: String) {
        File(filePath).writeText(content, Charsets.UTF_8)
    }

    fun deleteFile(filePath: String) {
        File(filePath).delete()
    }

    fun deleteProject(project: Project) {
        val dir = File(project.path)
        if (dir.exists()) dir.deleteRecursively()
    }

    fun renameProject(project: Project, newName: String): Project? {
        val safeName = sanitizeName(newName) ?: return null
        val dir = File(project.path)
        if (!dir.exists()) return null
        val parent = dir.parentFile ?: return null
        val newDir = File(parent, safeName)
        if (newDir.exists()) return null
        return if (dir.renameTo(newDir)) {
            Project(name = safeName, path = newDir.absolutePath, createdAt = project.createdAt)
        } else null
    }

    fun isTextFile(file: File): Boolean {
        val name = file.name.lowercase()
        val textExtensions = setOf("txt", "kt", "java", "py", "js", "ts", "html", "css", "xml", "json", "yml", "yaml", "md", "cfg", "conf", "ini", "sh", "bat", "ps1", "gradle", "kts", "properties", "env", "gitignore")
        return !name.contains(".") || name.substringAfterLast(".") in textExtensions
    }
}
