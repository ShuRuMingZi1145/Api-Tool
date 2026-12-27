package com.example.apitool.ui.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.apitool.data.ApiProvider
import com.example.apitool.data.ChatMessage
import com.example.apitool.markdown.MarkdownContent

/**
 * 欢迎页里展示的最近项目摘要（仅名称与文件数，避免依赖 FileOps 与 IO）。
 */
data class RecentProjectItem(
    val name: String,
    val fileCount: Int
)

/**
 * Agents（聊天）界面。
 *
 * 包含：欢迎页（无消息时）/ 消息列表（有消息时）、模型下拉、空服务商空状态卡片与底部输入区。
 * 消息气泡渲染见 [ChatBubble]。
 */
@Composable
fun ChatScreen(
    isAgentEnabled: Boolean,
    onToggleAgentEnabled: (Boolean) -> Unit,
    providers: List<ApiProvider>,
    selectedIndex: Int,
    onSelectProvider: (Int) -> Unit,
    messages: List<ChatMessage>,
    isLoading: Boolean,
    isStreaming: Boolean,
    streamContent: String,
    inputText: String,
    onInputTextChange: (String) -> Unit,
    onSend: () -> Unit,
    onNavigateToSettings: () -> Unit,
    streamReasoning: String? = null,
    currentProjectName: String? = null,
    recentProjects: List<RecentProjectItem> = emptyList(),
    showInputBar: Boolean = true
) {
    val listState = rememberLazyListState()
    val selectedProvider = providers.getOrNull(selectedIndex)

    val displayMessages = if (isStreaming) {
        messages + ChatMessage("assistant", streamContent, streamReasoning?.ifEmpty { null })
    } else {
        messages
    }

    // D1: 仅当用户本来就在底部附近时才自动滚动，避免无法回看历史。
    LaunchedEffect(messages.size, streamContent.length, isLoading) {
        val info = listState.layoutInfo
        val count = info.totalItemsCount
        val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
        if (count > 0 && (lastVisible < 0 || count - 1 - lastVisible < 3)) {
            listState.animateScrollToItem(count - 1)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.weight(1f)) {
            when {
                // D5: 判断顺序保持不变——无服务商 -> 空状态；无消息 -> 欢迎页；否则消息列表。
                providers.isEmpty() -> EmptyProviderState(onNavigateToSettings = onNavigateToSettings)
                messages.isEmpty() -> WelcomePage(
                    providers = providers,
                    selectedIndex = selectedIndex,
                    onSelectProvider = onSelectProvider,
                    currentProjectName = currentProjectName,
                    recentProjects = recentProjects
                )
                else -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        ModelDropdown(
                            providers = providers,
                            selectedIndex = selectedIndex,
                            onSelectProvider = onSelectProvider
                        )
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // D2: 为列表项提供稳定 key。
                            itemsIndexed(
                                displayMessages,
                                key = { index, msg -> "$index-${msg.role}-${msg.content.hashCode()}" }
                            ) { _, msg ->
                                ChatBubble(
                                    msg,
                                    isStreaming && msg.role == "assistant" && streamContent.isEmpty()
                                )
                            }
                        }
                    }
                }
            }
        }
        if (isLoading && messages.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(
                        text = if (isStreaming) "正在生成..." else "思考中...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (showInputBar && selectedProvider != null) {
            ChatInputBar(
                isAgentEnabled = isAgentEnabled,
                onToggleAgentEnabled = onToggleAgentEnabled,
                inputText = inputText,
                onInputTextChange = onInputTextChange,
                isLoading = isLoading,
                onSend = onSend
            )
        }
    }
}

/**
 * D3: 无服务商时的居中空状态卡片。
 */
@Composable
private fun EmptyProviderState(onNavigateToSettings: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "还没有配置模型",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "添加一个 OpenAI 兼容的服务商后即可开始对话",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onNavigateToSettings,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text("去设置添加服务商")
                }
            }
        }
    }
}

/**
 * 欢迎页：无消息时展示标题、模型选择卡片、当前项目与最近项目。
 */
@Composable
private fun WelcomePage(
    providers: List<ApiProvider>,
    selectedIndex: Int,
    onSelectProvider: (Int) -> Unit,
    currentProjectName: String?,
    recentProjects: List<RecentProjectItem>
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp)
    ) {
        Text(
            text = "新对话",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            letterSpacing = 1.5.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "今天想构建什么？",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "选择下方模型开始对话，或创建项目使用 IDE 功能",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "选择模型",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))
        providers.forEachIndexed { index, provider ->
            val isSelected = index == selectedIndex
            Card(
                onClick = { onSelectProvider(index) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .border(
                        width = 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                        shape = MaterialTheme.shapes.medium
                    ),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected)
                        MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // D4: 去掉 emoji，改为小圆点 + 名称 + 模型名。
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline
                            )
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = provider.customName.ifEmpty { provider.modelName },
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = provider.modelName,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        if (currentProjectName != null) {
            Text(
                text = "当前项目",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            ) {
                Text(
                    text = currentProjectName,
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        if (recentProjects.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "最近项目",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            recentProjects.take(3).forEach { p ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            shape = MaterialTheme.shapes.medium
                        ),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = p.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${p.fileCount} 文件",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * 消息列表顶部的模型下拉（展开状态在内部管理）。
 */
@Composable
private fun ModelDropdown(
    providers: List<ApiProvider>,
    selectedIndex: Int,
    onSelectProvider: (Int) -> Unit
) {
    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        var expanded by remember { mutableStateOf(false) }
        Row(
            modifier = Modifier
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
                .clickable { expanded = true }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "模型",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = providers.getOrNull(selectedIndex)
                    ?.let { it.customName.ifEmpty { it.modelName } }
                    ?: "选择模型",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                Icons.Default.ArrowDropDown,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            providers.forEachIndexed { index, provider ->
                DropdownMenuItem(
                    text = { Text(provider.customName.ifEmpty { provider.modelName }) },
                    onClick = {
                        onSelectProvider(index)
                        expanded = false
                    }
                )
            }
        }
    }
}

/**
 * 底部输入区：输入框 + Agent/Chat 切换 + 发送按钮。
 */
@Composable
private fun ChatInputBar(
    isAgentEnabled: Boolean,
    onToggleAgentEnabled: (Boolean) -> Unit,
    inputText: String,
    onInputTextChange: (String) -> Unit,
    isLoading: Boolean,
    onSend: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = inputText,
            onValueChange = onInputTextChange,
            modifier = Modifier.weight(1f),
            placeholder = { Text("给 Agent 发消息…") },
            singleLine = true,
            enabled = !isLoading,
            shape = MaterialTheme.shapes.small,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                disabledBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .height(48.dp)
                .clip(MaterialTheme.shapes.small)
                .background(
                    if (isAgentEnabled) MaterialTheme.colorScheme.primaryContainer
                    else Color.Transparent
                )
                .border(
                    width = 1.dp,
                    color = if (isAgentEnabled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.small
                )
                .clickable { onToggleAgentEnabled(!isAgentEnabled) }
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (isAgentEnabled) "Agent" else "Chat",
                style = MaterialTheme.typography.labelMedium,
                color = if (isAgentEnabled) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        IconButton(
            onClick = onSend,
            enabled = !isLoading && inputText.isNotBlank(),
            modifier = Modifier
                .size(48.dp)
                .clip(MaterialTheme.shapes.small)
                .background(
                    if (isLoading) MaterialTheme.colorScheme.surfaceContainerHighest
                    else MaterialTheme.colorScheme.primary
                )
        ) {
            Icon(
                Icons.AutoMirrored.Filled.Send,
                contentDescription = "发送",
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onPrimary
            )
        }
    }
}

/**
 * 单条消息气泡：支持思考内容折叠、Markdown 渲染与点击复制。
 */
@Composable
fun ChatBubble(message: ChatMessage, isThinking: Boolean = false) {
    val isUser = message.role == "user"
    val bg = if (isUser) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surfaceContainerHigh
    val shape = if (isUser) RoundedCornerShape(10.dp, 10.dp, 2.dp, 10.dp)
        else RoundedCornerShape(10.dp, 10.dp, 10.dp, 2.dp)
    val context = LocalContext.current
    var showCopyToast by remember { mutableStateOf(false) }

    LaunchedEffect(showCopyToast) {
        if (showCopyToast) {
            kotlinx.coroutines.delay(1000)
            showCopyToast = false
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        if (!isUser && !message.reasoningContent.isNullOrBlank()) {
            var reasoningExpanded by remember { mutableStateOf(false) }
            var autoCollapsed by remember { mutableStateOf(false) }

            LaunchedEffect(message.content) {
                if (message.content.isNotEmpty() && !autoCollapsed) {
                    reasoningExpanded = false
                    autoCollapsed = true
                }
            }

            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier
                    .fillMaxWidth(0.8f)
                    .padding(bottom = 6.dp)
                    .clickable {
                        reasoningExpanded = !reasoningExpanded
                        autoCollapsed = true
                    }
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = when {
                                isThinking -> "思考中..."
                                reasoningExpanded -> "收起思考内容"
                                else -> "点击展开思考内容"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        if (!isThinking) {
                            Icon(
                                imageVector = if (reasoningExpanded) Icons.Default.ArrowDropDown
                                else Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    AnimatedVisibility(visible = reasoningExpanded) {
                        val reasoningScroll = rememberScrollState()
                        LaunchedEffect(message.reasoningContent) {
                            kotlinx.coroutines.delay(30)
                            reasoningScroll.scrollTo(reasoningScroll.maxValue)
                        }
                        Box(
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .heightIn(max = 200.dp)
                                .verticalScroll(reasoningScroll)
                        ) {
                            MarkdownContent(text = message.reasoningContent)
                        }
                    }
                }
            }
        }

        Card(
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = bg, contentColor = MaterialTheme.colorScheme.onSurface),
            modifier = Modifier
                .fillMaxWidth(if (isUser) 0.85f else 1f)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                .clickable {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("message", message.content))
                    showCopyToast = true
                }
        ) {
            if (message.content.isEmpty() && !isUser) {
                Box(
                    modifier = Modifier
                        .padding(12.dp)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isThinking) "正在生成回答..." else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Column(modifier = Modifier.padding(12.dp)) {
                    if (!isUser) {
                        Row(
                            modifier = Modifier.padding(bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF479EF5), Color(0xFF8AB4D8))
                                        )
                                    )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "API Agent",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    MarkdownContent(text = message.content)
                }
            }
        }
    }
    if (showCopyToast) {
        Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
    }
}
