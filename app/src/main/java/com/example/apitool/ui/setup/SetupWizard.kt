package com.example.apitool.ui.setup

// 环境向导模块：从 MainActivity 抽出的开发环境选择向导与环境管理对话框。

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.apitool.data.EnvSelection
import com.example.apitool.data.LangEnvironment
import com.example.apitool.data.allEnvironments
import com.example.apitool.data.categoryOrder

@Composable
fun SetupWizard(envSelections: MutableList<EnvSelection>, onComplete: () -> Unit) {
    var editingEnv by remember { mutableStateOf<LangEnvironment?>(null) }
    var step by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Text(
            text = "配置开发环境",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "选择你使用的编程语言和环境，AI 将根据配置生成适配代码",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(24.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            categoryOrder.forEach { category ->
                val envs = allEnvironments.filter { it.category == category }
                if (envs.isNotEmpty()) {
                    item {
                        Text(
                            text = category,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                        )
                    }
                    items(envs) { env ->
                        val selected = envSelections.find { it.name == env.name }
                        Card(
                            onClick = { editingEnv = env },
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = if (selected != null)
                                    MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${env.icon}  ${env.name}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected != null) {
                                    Text(
                                        text = selected.version,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    Text(
                                        text = "添加",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(shape = MaterialTheme.shapes.small, onClick = onComplete) {
                Text("跳过")
            }
            Button(shape = MaterialTheme.shapes.small,
                onClick = onComplete,
                enabled = envSelections.isNotEmpty()
            ) {
                Text("完成配置 (${envSelections.size} 个环境)")
            }
        }
    }

    if (editingEnv != null) {
        EnvConfigDialog(
            env = editingEnv!!,
            currentSelection = envSelections.find { it.name == editingEnv!!.name },
            onDismiss = { editingEnv = null },
            onConfirm = { name, version ->
                val existing = envSelections.indexOfFirst { it.name == name }
                if (existing >= 0) {
                    envSelections[existing] = EnvSelection(name, version)
                } else {
                    envSelections.add(EnvSelection(name, version))
                }
                editingEnv = null
            },
            onRemove = { name ->
                envSelections.removeAll { it.name == name }
                editingEnv = null
            }
        )
    }
}

@Composable
fun EnvConfigDialog(
    env: LangEnvironment,
    currentSelection: EnvSelection?,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
    onRemove: (String) -> Unit
) {
    var selectedVersion by remember { mutableStateOf(currentSelection?.version ?: env.versions.first()) }
    var versionExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${env.icon}  ${env.name}") },
        text = {
            Column {
                Text(
                    text = "选择版本",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = selectedVersion,
                    onValueChange = { selectedVersion = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { versionExpanded = true }) {
                            Icon(Icons.Default.ArrowDropDown, "选择版本")
                        }
                    }
                )
                DropdownMenu(
                    expanded = versionExpanded,
                    onDismissRequest = { versionExpanded = false }
                ) {
                    env.versions.forEach { v ->
                        DropdownMenuItem(
                            text = { Text(v) },
                            onClick = {
                                selectedVersion = v
                                versionExpanded = false
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "提示：AI 会根据所选语言和版本生成对应代码，确保语法和 API 兼容。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (currentSelection != null) {
                    TextButton(shape = MaterialTheme.shapes.small, onClick = { onRemove(env.name) }) {
                        Text("移除", color = MaterialTheme.colorScheme.error)
                    }
                }
                Button(shape = MaterialTheme.shapes.small, onClick = { onConfirm(env.name, selectedVersion) }) {
                    Text(if (currentSelection != null) "更新" else "添加")
                }
            }
        },
        dismissButton = {
            TextButton(shape = MaterialTheme.shapes.small, onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@Composable
fun EnvManagerDialog(envSelections: MutableList<EnvSelection>, onDismiss: () -> Unit) {
    var editingEnv by remember { mutableStateOf<LangEnvironment?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("配置开发环境") },
        text = {
            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                if (envSelections.isNotEmpty()) {
                    item {
                        Text(
                            "已选环境 (${envSelections.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    items(envSelections.toList()) { sel ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${allEnvironments.find { it.name == sel.name }?.icon ?: ""}  ${sel.name} ${sel.version}",
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { envSelections.removeAll { it.name == sel.name } },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "移除", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(12.dp)) }
                }

                item {
                    Text(
                        "所有语言环境",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }

                categoryOrder.forEach { category ->
                    val envs = allEnvironments.filter { it.category == category }
                    if (envs.isNotEmpty()) {
                        item {
                            Text(
                                text = category,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                            )
                        }
                        items(envs) { env ->
                            val selected = envSelections.find { it.name == env.name }
                            Card(
                                onClick = { editingEnv = env },
                                modifier = Modifier.fillMaxWidth().padding(start = 8.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (selected != null)
                                        MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${env.icon}  ${env.name}", modifier = Modifier.weight(1f))
                                    Text(
                                        if (selected != null) selected.version else "添加",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (selected != null) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(8.dp)) }
            }
        },
        confirmButton = {
            Button(shape = MaterialTheme.shapes.small, onClick = onDismiss) { Text("完成") }
        }
    )

    if (editingEnv != null) {
        EnvConfigDialog(
            env = editingEnv!!,
            currentSelection = envSelections.find { it.name == editingEnv!!.name },
            onDismiss = { editingEnv = null },
            onConfirm = { name, version ->
                val existing = envSelections.indexOfFirst { it.name == name }
                if (existing >= 0) {
                    envSelections[existing] = EnvSelection(name, version)
                } else {
                    envSelections.add(EnvSelection(name, version))
                }
                editingEnv = null
            },
            onRemove = { name ->
                envSelections.removeAll { it.name == name }
                editingEnv = null
            }
        )
    }
}
