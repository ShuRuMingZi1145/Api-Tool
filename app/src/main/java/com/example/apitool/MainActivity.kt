package com.example.apitool

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.apitool.data.ApiProvider
import com.example.apitool.data.ChatMessage
import com.example.apitool.data.ConfigStorage
import com.example.apitool.data.Conversation
import com.example.apitool.data.EnvSelection
import com.example.apitool.data.FileOps
import com.example.apitool.data.Project
import com.example.apitool.network.ChatClient
import com.example.apitool.ui.chat.ChatScreen
import com.example.apitool.ui.chat.RecentProjectItem
import com.example.apitool.ui.ide.IdeScreen
import com.example.apitool.ui.settings.SettingsScreen
import com.example.apitool.ui.setup.SetupWizard
import com.example.apitool.ui.theme.ApiToolTheme
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            ApiToolTheme {
                MainApp(appContext = this)
            }
        }
    }
}

enum class Screen { Home, Settings, Setup }

@Composable
fun MainApp(appContext: Context) {
    var currentScreen by remember { mutableStateOf(Screen.Home) }
    val providers = remember { mutableStateListOf<ApiProvider>() }
    val conversations = remember { mutableStateListOf<Conversation>() }
    var currentConvId by remember { mutableStateOf("") }
    var isAgentsMode by remember { mutableStateOf(true) }
    var isAgentEnabled by remember { mutableStateOf(false) }
    var projects by remember { mutableStateOf<List<Project>>(emptyList()) }
    var currentProject by remember { mutableStateOf<Project?>(null) }
    val envSelections = remember { mutableStateListOf<EnvSelection>() }
    var configLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val (p, c, e) = ConfigStorage.load(appContext)
        providers.addAll(p)
        conversations.addAll(c)
        envSelections.addAll(e)
        if (providers.isEmpty() && envSelections.isEmpty()) {
            currentScreen = Screen.Setup
        } else {
            if (conversations.isEmpty()) {
                val conv = Conversation()
                conversations.add(conv)
                currentConvId = conv.id
            } else {
                currentConvId = conversations.last().id
            }
        }
        projects = FileOps.loadProjects(appContext)
        configLoaded = true
    }

    // 配置/对话/环境变化后写回磁盘（本地保存，无云同步）
    LaunchedEffect(providers.toList(), conversations.toList(), envSelections.toList(), configLoaded) {
        if (configLoaded) {
            ConfigStorage.save(appContext, providers, conversations, envSelections)
        }
    }

    // --- 权限对话框 ---
    var showStoragePermDialog by remember { mutableStateOf(false) }
    var showShizukuPermDialog by remember { mutableStateOf(false) }
    var permCheckTrigger by remember { mutableStateOf(0) }

    val settingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        permCheckTrigger++
    }

    LaunchedEffect(permCheckTrigger) {
        if (!ConfigStorage.hasExternalPermission(appContext)) {
            showStoragePermDialog = true
        } else {
            showStoragePermDialog = false
            var shizukuInstalled = false
            try {
                appContext.packageManager.getPackageInfo("moe.shizuku.manager", 0)
                shizukuInstalled = true
            } catch (_: Exception) {
                try {
                    appContext.packageManager.getPackageInfo("moe.shizuku.privilege.api", 0)
                    shizukuInstalled = true
                } catch (_: Exception) {}
            }
            if (shizukuInstalled) {
                var binderAlive = false
                try {
                    binderAlive = Shizuku.pingBinder()
                } catch (_: Exception) {}
                if (!binderAlive) showShizukuPermDialog = true
            }
        }
    }

    if (showStoragePermDialog) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("需要文件管理权限") },
            text = { Text("运行代码需要管理所有文件的权限，请在设置中开启。") },
            confirmButton = {
                TextButton(shape = MaterialTheme.shapes.small, onClick = {
                    showStoragePermDialog = false
                    try {
                        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            android.content.Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                                data = android.net.Uri.parse("package:${appContext.packageName}")
                            }
                        } else {
                            android.content.Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = android.net.Uri.parse("package:${appContext.packageName}")
                            }
                        }
                        settingsLauncher.launch(intent)
                    } catch (_: Exception) {}
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(shape = MaterialTheme.shapes.small, onClick = { showStoragePermDialog = false }) { Text("取消") }
            }
        )
    }

    if (showShizukuPermDialog) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("需要 Shizuku 权限") },
            text = { Text("检测到已安装 Shizuku，授予权限后可以使用更高级的功能运行代码。") },
            confirmButton = {
                TextButton(shape = MaterialTheme.shapes.small, onClick = {
                    showShizukuPermDialog = false
                    try { Shizuku.requestPermission(1001) } catch (_: Exception) {}
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(shape = MaterialTheme.shapes.small, onClick = { showShizukuPermDialog = false }) { Text("取消") }
            }
        )
    }

    when (currentScreen) {
        Screen.Home -> {
            if (conversations.isEmpty()) {
                val c = Conversation(); conversations.add(c); currentConvId = c.id
            }
            val conv = conversations.find { it.id == currentConvId } ?: conversations.firstOrNull()
            if (conv != null) {
                HomeScreen(
                    isAgentsMode = isAgentsMode,
                    onToggleMode = { isAgentsMode = it },
                    isAgentEnabled = isAgentEnabled,
                    onToggleAgentEnabled = { isAgentEnabled = it },
                    providers = providers,
                    envSelections = envSelections,
                    conversations = conversations,
                    conversation = conv,
                    currentProject = currentProject,
                    projects = projects,
                    onCreateProject = { name ->
                        val p = FileOps.createProject(appContext, name)
                        currentProject = p
                        projects = FileOps.loadProjects(appContext)
                    },
                    onSelectProject = { p -> currentProject = p },
                    appContext = appContext,
                    onUpdateConversation = { updated ->
                        val idx = conversations.indexOfFirst { it.id == updated.id }
                        if (idx >= 0) conversations[idx] = updated
                    },
                    onNavigateToSettings = { currentScreen = Screen.Settings },
                    onNewChat = {
                        val c = Conversation()
                        conversations.add(c)
                        currentConvId = c.id
                    },
                    onSwitchConversation = { c -> currentConvId = c.id },
                    onDeleteConversation = { c ->
                        conversations.remove(c)
                        if (currentConvId == c.id) {
                            if (conversations.isNotEmpty()) {
                                currentConvId = conversations.last().id
                            } else {
                                val nc = Conversation()
                                conversations.add(nc)
                                currentConvId = nc.id
                            }
                        }
                    },
                    onRenameProject = { p, newName ->
                        val renamed = FileOps.renameProject(p, newName)
                        if (renamed != null && currentProject?.path == p.path) {
                            currentProject = renamed
                        }
                    },
                    onDeleteProject = { p ->
                        FileOps.deleteProject(p)
                        if (currentProject?.path == p.path) currentProject = null
                        projects = FileOps.loadProjects(appContext)
                    }
                )
            }
        }
        Screen.Settings -> SettingsScreen(
            providers = providers,
            envSelections = envSelections,
            onBack = { currentScreen = Screen.Home }
        )
        Screen.Setup -> SetupWizard(
            envSelections = envSelections,
            onComplete = {
                if (conversations.isEmpty()) {
                    val c = Conversation(); conversations.add(c); currentConvId = c.id
                }
                currentScreen = Screen.Home
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    isAgentsMode: Boolean,
    onToggleMode: (Boolean) -> Unit,
    isAgentEnabled: Boolean,
    onToggleAgentEnabled: (Boolean) -> Unit,
    providers: List<ApiProvider>,
    envSelections: List<EnvSelection>,
    conversations: List<Conversation>,
    conversation: Conversation,
    currentProject: Project?,
    projects: List<Project>,
    onCreateProject: (String) -> Unit,
    onSelectProject: (Project?) -> Unit,
    appContext: Context,
    onUpdateConversation: (Conversation) -> Unit,
    onNavigateToSettings: () -> Unit,
    onNewChat: () -> Unit,
    onSwitchConversation: (Conversation) -> Unit,
    onDeleteConversation: (Conversation) -> Unit,
    onRenameProject: (Project, String) -> Unit,
    onDeleteProject: (Project) -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    var selectedIndex by remember(conversation.id) { mutableIntStateOf(conversation.providerIndex) }
    var inputText by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var isStreaming by remember { mutableStateOf(false) }
    var streamContent by remember { mutableStateOf("") }
    var streamReasoning by remember { mutableStateOf("") }
    var deleteConfirmConv by remember { mutableStateOf<Conversation?>(null) }

    val messages = conversation.messages
    val selectedProvider = providers.getOrNull(selectedIndex)

    // 最近项目摘要（仅用于欢迎页展示）
    var recentProjects by remember { mutableStateOf<List<RecentProjectItem>>(emptyList()) }
    LaunchedEffect(projects) {
        recentProjects = projects.map { p ->
            RecentProjectItem(name = p.name, fileCount = try { FileOps.listFiles(p.path).size } catch (_: Exception) { 0 })
        }
    }

    fun send() {
        val text = inputText.trim()
        val provider = selectedProvider
        if (text.isEmpty() || provider == null || isLoading) return
        inputText = ""
        val newMsgs = messages + ChatMessage("user", text)
        val title = if (conversation.messages.isEmpty()) {
            text.take(30) + if (text.length > 30) "..." else ""
        } else conversation.title
        onUpdateConversation(conversation.copy(messages = newMsgs, title = title, providerIndex = selectedIndex))
        isLoading = true
        isStreaming = true
        streamContent = ""
        streamReasoning = ""
        // ChatClient 的回调在调用线程触发，因此放到后台线程执行，并把 UI 更新切回主线程。
        val mainHandler = Handler(Looper.getMainLooper())
        Thread {
            ChatClient.send(
                provider = provider,
                message = text,
                history = messages,
                projectPath = if (isAgentEnabled) currentProject?.path else null,
                envSelections = envSelections,
                onReasoning = { acc ->
                    mainHandler.post { streamReasoning = acc }
                },
                onContent = { acc ->
                    mainHandler.post { streamContent = acc }
                },
                onDone = {
                    mainHandler.post {
                        val finalMsgs = newMsgs + ChatMessage("assistant", streamContent, streamReasoning.ifEmpty { null })
                        onUpdateConversation(conversation.copy(messages = finalMsgs, title = title, providerIndex = selectedIndex))
                        isStreaming = false
                        isLoading = false
                    }
                },
                onError = { err ->
                    mainHandler.post {
                        val finalMsgs = newMsgs + ChatMessage("assistant", err)
                        onUpdateConversation(conversation.copy(messages = finalMsgs, title = title, providerIndex = selectedIndex))
                        isStreaming = false
                        isLoading = false
                    }
                }
            )
        }.start()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            Column {
                                Text(text = "API Tool", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                Text(
                                    text = if (isAgentsMode) conversation.title else (currentProject?.name ?: "IDE"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Default.Menu, contentDescription = "菜单")
                            }
                        },
                        actions = {
                            Box(
                                modifier = Modifier
                                    .width(52.dp)
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .clickable { onToggleMode(!isAgentsMode) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isAgentsMode) "Agents" else "IDE",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isAgentsMode) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            IconButton(onClick = onNavigateToSettings) {
                                Icon(Icons.Default.Settings, contentDescription = "设置")
                            }
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        ) { innerPadding ->
            if (isAgentsMode) {
                Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                ChatScreen(
                    isAgentEnabled = isAgentEnabled,
                    onToggleAgentEnabled = onToggleAgentEnabled,
                    providers = providers,
                    selectedIndex = selectedIndex,
                    onSelectProvider = { selectedIndex = it },
                    messages = messages,
                    isLoading = isLoading,
                    isStreaming = isStreaming,
                    streamContent = streamContent,
                    inputText = inputText,
                    onInputTextChange = { inputText = it },
                    onSend = { send() },
                    onNavigateToSettings = onNavigateToSettings,
                    streamReasoning = streamReasoning.ifEmpty { null },
                    currentProjectName = currentProject?.name,
                    recentProjects = recentProjects
                )
                }
            } else {
                IdeScreen(
                    currentProject = currentProject,
                    projects = projects,
                    envSelections = envSelections,
                    appContext = appContext,
                    onSelectProject = onSelectProject,
                    onCreateProject = onCreateProject,
                    onRenameProject = onRenameProject,
                    onDeleteProject = onDeleteProject,
                    innerPadding = innerPadding
                )
            }
        }

        // 侧边抽屉：对话列表
        AnimatedVisibility(
            visible = menuOpen,
            enter = slideInHorizontally(tween(300)) { -it },
            exit = slideOutHorizontally(tween(300)) { -it }
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.4f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { menuOpen = false }
                )
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.65f)
                        .clip(RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(16.dp)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp)
                                .padding(top = 48.dp)
                        ) {
                            Text(text = "菜单", style = MaterialTheme.typography.headlineSmall)
                            Spacer(modifier = Modifier.height(24.dp))
                            TextButton(shape = MaterialTheme.shapes.small, onClick = { onNewChat(); menuOpen = false }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("新对话", style = MaterialTheme.typography.titleSmall)
                            }
                            Spacer(modifier = Modifier.height(12.dp))

                            var searchQuery by remember { mutableStateOf("") }
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("搜索对话...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                singleLine = true,
                                shape = MaterialTheme.shapes.small,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            if (conversations.isEmpty()) {
                                Text(
                                    text = "暂无历史对话",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                val filtered = if (searchQuery.isBlank()) conversations
                                else conversations.filter { it.title.contains(searchQuery, ignoreCase = true) }
                                val grouped = filtered.sortedByDescending { it.createdAt }
                                    .groupBy { conv ->
                                        providers.getOrNull(conv.providerIndex)?.let { it.customName.ifEmpty { it.modelName } } ?: "默认"
                                    }
                                grouped.forEach { (providerName, convs) ->
                                    Text(
                                        text = providerName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                                    )
                                    convs.forEach { conv ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { menuOpen = false; onSwitchConversation(conv) }
                                                .padding(vertical = 6.dp, horizontal = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = conv.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    maxLines = 1,
                                                    color = if (conv.id == conversation.id)
                                                        MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${conv.messages.size} 条消息",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            var showMore by remember { mutableStateOf(false) }
                                            Box {
                                                IconButton(onClick = { showMore = true }, modifier = Modifier.size(32.dp)) {
                                                    Icon(Icons.Default.MoreVert, contentDescription = "更多", modifier = Modifier.size(18.dp))
                                                }
                                                DropdownMenu(expanded = showMore, onDismissRequest = { showMore = false }) {
                                                    DropdownMenuItem(
                                                        text = { Text("删除", color = MaterialTheme.colorScheme.error) },
                                                        onClick = {
                                                            showMore = false
                                                            deleteConfirmConv = conv
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        deleteConfirmConv?.let { conv ->
            AlertDialog(
                onDismissRequest = { deleteConfirmConv = null },
                title = { Text("删除对话") },
                text = { Text("确定要删除「${conv.title}」吗？") },
                confirmButton = {
                    Button(shape = MaterialTheme.shapes.small, onClick = {
                        onDeleteConversation(conv)
                        deleteConfirmConv = null
                    }) { Text("删除") }
                },
                dismissButton = {
                    TextButton(shape = MaterialTheme.shapes.small, onClick = { deleteConfirmConv = null }) { Text("取消") }
                }
            )
        }
    }
}
