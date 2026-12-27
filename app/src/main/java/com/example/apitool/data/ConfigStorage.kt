package com.example.apitool.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 本地配置持久化。
 *
 * - 唯一可信副本：内部存储 `filesDir/providers.json`。
 * - API Key 使用 [SecretStore] 加密后存储（`apiKeyEnc` 字段），不写明文。
 * - 外部存储 `/storage/emulated/0/API Tool配置文件/providers.json` 仅作为
 *   便于用户在文件管理器查看的副本，其中 **不含任何密钥**，仅供导入参考。
 */
object ConfigStorage {
    private const val DIR_NAME = "API Tool配置文件"
    private const val FILE_NAME = "providers.json"

    private fun getExternalDir(): File =
        File(Environment.getExternalStorageDirectory(), DIR_NAME)

    private fun getExternalFile(): File =
        File(getExternalDir(), FILE_NAME)

    private fun getInternalFile(context: Context): File =
        File(context.filesDir, FILE_NAME)

    private fun toJson(
        providers: List<ApiProvider>,
        conversations: List<Conversation>,
        envSelections: List<EnvSelection>,
        includeSecrets: Boolean
    ): String =
        JSONObject().apply {
            put("providers", JSONArray().apply {
                providers.forEach { p ->
                    put(JSONObject().apply {
                        put("customName", p.customName)
                        put("apiUrl", p.apiUrl)
                        put("modelName", p.modelName)
                        if (includeSecrets) {
                            val enc = SecretStore.encrypt(p.apiKey)
                            if (enc != null) {
                                put("apiKeyEnc", enc)
                            } else {
                                // Keystore 不可用时退化为明文，但只写内部存储
                                put("apiKey", p.apiKey)
                            }
                        }
                    })
                }
            })
            put("conversations", JSONArray().apply {
                conversations.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("title", c.title)
                        put("createdAt", c.createdAt)
                        put("providerIndex", c.providerIndex)
                        put("messages", JSONArray().apply {
                            c.messages.forEach { m ->
                                put(JSONObject().apply {
                                    put("role", m.role)
                                    put("content", m.content)
                                    m.reasoningContent?.let { put("reasoningContent", it) }
                                })
                            }
                        })
                    })
                }
            })
            put("envSelections", JSONArray().apply {
                envSelections.forEach { e ->
                    put(JSONObject().apply {
                        put("name", e.name)
                        put("version", e.version)
                    })
                }
            })
        }.toString(2)

    private fun parseJson(text: String): Triple<List<ApiProvider>, List<Conversation>, List<EnvSelection>> {
        val root = JSONObject(text)
        val providers = root.getJSONArray("providers").let { arr ->
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                val key = when {
                    obj.has("apiKeyEnc") -> SecretStore.decrypt(obj.getString("apiKeyEnc")) ?: ""
                    obj.has("apiKey") -> obj.getString("apiKey")
                    else -> ""
                }
                ApiProvider(
                    customName = obj.optString("customName", ""),
                    apiUrl = obj.getString("apiUrl"),
                    apiKey = key,
                    modelName = obj.getString("modelName")
                )
            }
        }
        val conversations = root.getJSONArray("conversations").let { arr ->
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                val msgs = obj.getJSONArray("messages").let { ma ->
                    (0 until ma.length()).map { mi ->
                        val mo = ma.getJSONObject(mi)
                        ChatMessage(
                            role = mo.getString("role"),
                            content = mo.getString("content"),
                            reasoningContent = mo.optString("reasoningContent", "").takeIf { it.isNotEmpty() }
                        )
                    }
                }
                Conversation(
                    id = obj.getString("id"),
                    title = obj.optString("title", "新对话"),
                    createdAt = obj.getLong("createdAt"),
                    messages = msgs,
                    providerIndex = obj.optInt("providerIndex", 0)
                )
            }
        }
        val envSelections = if (root.has("envSelections")) {
            root.getJSONArray("envSelections").let { arr ->
                (0 until arr.length()).map { i ->
                    val obj = arr.getJSONObject(i)
                    EnvSelection(name = obj.getString("name"), version = obj.getString("version"))
                }
            }
        } else emptyList()
        return Triple(providers, conversations, envSelections)
    }

    fun save(
        context: Context,
        providers: List<ApiProvider>,
        conversations: List<Conversation>,
        envSelections: List<EnvSelection> = emptyList()
    ) {
        try {
            // 内部存储：含加密后的密钥，是唯一可信副本
            getInternalFile(context).writeText(
                toJson(providers, conversations, envSelections, includeSecrets = true),
                Charsets.UTF_8
            )
            // 外部存储：不含密钥的副本，仅供用户查看
            if (hasExternalPermission(context)) {
                getExternalDir().mkdirs()
                getExternalFile().writeText(
                    toJson(providers, conversations, envSelections, includeSecrets = false),
                    Charsets.UTF_8
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun load(context: Context): Triple<List<ApiProvider>, List<Conversation>, List<EnvSelection>> {
        val internal = getInternalFile(context)
        val external = getExternalFile()
        // 优先内部存储；旧版本可能只有外部文件
        val candidates = listOfNotNull(
            internal.takeIf { it.exists() },
            external.takeIf { it.exists() }
        )
        for (file in candidates) {
            try {
                return parseJson(file.readText(Charsets.UTF_8))
            } catch (_: Exception) {
                // 尝试下一个候选文件
            }
        }
        return Triple(emptyList(), emptyList(), emptyList())
    }

    fun hasExternalPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager()
        }
        return ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }
}
