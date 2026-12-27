package com.example.apitool.agent

import java.io.File

/**
 * Agent 文件操作沙箱。
 *
 * 所有由模型给出的路径都必须经过这里解析，保证最终落点位于项目目录内，
 * 防止 `../`、绝对路径等方式读写项目之外的文件。
 */
object PathSandbox {

    class SandboxViolation(message: String) : SecurityException(message)

    /**
     * 把模型给出的相对/绝对路径解析为项目目录内的真实路径。
     *
     * @throws SandboxViolation 路径越界时抛出
     */
    fun resolve(projectRoot: String, rawPath: String): File {
        val root = File(projectRoot).canonicalFile
        val candidate = File(rawPath).let {
            if (it.isAbsolute) it.canonicalFile else File(root, rawPath).canonicalFile
        }
        if (!isInside(root, candidate)) {
            throw SandboxViolation("路径超出项目目录: $rawPath")
        }
        return candidate
    }

    /**
     * 与 [resolve] 相同，但不抛异常；越界时返回 null。
     */
    fun resolveOrNull(projectRoot: String, rawPath: String): File? = try {
        resolve(projectRoot, rawPath)
    } catch (_: Exception) {
        null
    }

    /**
     * 判断 [child] 是否位于 [root] 之内（root 本身也算）。
     */
    fun isInside(root: File, child: File): Boolean {
        val rootPath = root.path
        val childPath = child.path
        return childPath == rootPath || childPath.startsWith(rootPath + File.separator)
    }
}
