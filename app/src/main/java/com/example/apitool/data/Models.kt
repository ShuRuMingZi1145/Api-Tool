package com.example.apitool.data

/**
 * 应用数据模型。
 * 所有跨层传递的数据结构集中在此，避免在 UI / 网络 / 存储层各自定义。
 */

data class ApiProvider(
    val customName: String = "",
    val apiUrl: String,
    val apiKey: String,
    val modelName: String
)

data class ChatMessage(
    val role: String,
    val content: String,
    val reasoningContent: String? = null
)

data class Conversation(
    val id: String = java.util.UUID.randomUUID().toString(),
    val title: String = "新对话",
    val createdAt: Long = System.currentTimeMillis(),
    val messages: List<ChatMessage> = emptyList(),
    val providerIndex: Int = 0
)

data class Project(
    val name: String,
    val path: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class EnvSelection(
    val name: String,
    val version: String
)

data class LangEnvironment(
    val name: String,
    val versions: List<String>,
    val icon: String,
    val category: String
)

val allEnvironments = listOf(
    LangEnvironment("Python", listOf("3.12", "3.11", "3.10", "3.9", "3.8", "2.7"), "🐍", "后端语言"),
    LangEnvironment("Java", listOf("21", "17", "11", "8"), "☕", "后端语言"),
    LangEnvironment("Kotlin", listOf("2.0", "1.9", "1.8"), "🅺", "后端语言"),
    LangEnvironment("Go", listOf("1.22", "1.21", "1.20"), "🔵", "后端语言"),
    LangEnvironment("Rust", listOf("1.78", "1.77", "1.76"), "🦀", "后端语言"),
    LangEnvironment("C#", listOf(".NET 8", ".NET 6", "Mono"), "#️⃣", "后端语言"),
    LangEnvironment("Ruby", listOf("3.3", "3.2", "3.1"), "💎", "后端语言"),
    LangEnvironment("PHP", listOf("8.3", "8.2", "8.1"), "🐘", "后端语言"),
    LangEnvironment("Scala", listOf("3.4", "3.3", "2.13"), "🔷", "后端语言"),
    LangEnvironment("JavaScript (Node.js)", listOf("22", "20", "18", "16"), "🟨", "前端/全栈"),
    LangEnvironment("TypeScript", listOf("5.4", "5.3", "5.2"), "🟦", "前端/全栈"),
    LangEnvironment("JavaScript (Deno)", listOf("1.42", "1.40"), "🟦", "前端/全栈"),
    LangEnvironment("HTML/CSS", listOf("HTML5", "HTML4"), "🌐", "前端/全栈"),
    LangEnvironment("Vue.js", listOf("3.4", "3.3", "2.7"), "💚", "前端/全栈"),
    LangEnvironment("React", listOf("18", "17", "16"), "⚛️", "前端/全栈"),
    LangEnvironment("C++", listOf("C++23", "C++20", "C++17", "C++14", "C++11"), "⚡", "系统/底层"),
    LangEnvironment("C", listOf("C23", "C17", "C11", "C99"), "🔧", "系统/底层"),
    LangEnvironment("Android (Kotlin)", listOf("API 34", "API 33", "API 32"), "🤖", "移动开发"),
    LangEnvironment("Swift", listOf("5.10", "5.9", "5.8"), "🍎", "移动开发"),
    LangEnvironment("SQL", listOf("SQLite", "PostgreSQL", "MySQL", "SQL Server"), "🗄️", "数据库"),
    LangEnvironment("Bash/Shell", listOf("Bash 5", "Bash 4", "Zsh"), "⌨️", "脚本/运维"),
    LangEnvironment("Lua", listOf("5.4", "5.3", "5.2"), "🌙", "脚本/运维"),
    LangEnvironment("R", listOf("4.4", "4.3", "4.2"), "📊", "数据科学"),
    LangEnvironment("MATLAB", listOf("R2024a", "R2023b", "R2023a"), "📈", "数据科学"),
    LangEnvironment("Arduino", listOf("1.8", "1.6"), "🔌", "脚本/嵌入式"),
)

val categoryOrder = listOf("后端语言", "前端/全栈", "系统/底层", "移动开发", "数据库", "脚本/运维", "数据科学", "脚本/嵌入式")
