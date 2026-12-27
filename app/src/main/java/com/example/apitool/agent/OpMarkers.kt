package com.example.apitool.agent

/**
 * 解析旧版文本指令标记：`【READ/WRITE/LIST/MKDIR/DELETE:路径】`。
 *
 * WRITE 指令的内容位于标记与 `【END_WRITE】` 之间。
 */
object OpMarkers {

    data class Op(val type: String, val path: String, val content: String)

    private val regex = Regex("【(READ|WRITE|LIST|MKDIR|DELETE):(.+?)】")
    private const val END_WRITE = "【END_WRITE】"

    fun parse(text: String): List<Op> {
        val results = mutableListOf<Op>()
        var remaining = text
        while (true) {
            val m = regex.find(remaining) ?: break
            val type = m.groupValues[1]
            val path = m.groupValues[2].trim()
            val start = m.range.last + 1
            if (type == "WRITE") {
                val endIdx = remaining.indexOf(END_WRITE, start)
                if (endIdx >= 0) {
                    val content = remaining.substring(start, endIdx).trim()
                    results.add(Op("WRITE", path, content))
                    remaining = remaining.substring(endIdx + END_WRITE.length)
                } else {
                    remaining = remaining.substring(start)
                }
            } else {
                results.add(Op(type, path, ""))
                remaining = remaining.substring(start)
            }
        }
        return results
    }
}
