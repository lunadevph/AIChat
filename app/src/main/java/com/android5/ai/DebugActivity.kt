package com.android5.ai

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android5.ai.ui.theme.AIChatTheme
import com.android5.ai.ui.theme.ExpressiveButtonShapes
import com.android5.ai.ui.theme.ExpressiveIconButtonShapes
import kotlinx.coroutines.launch
import java.io.IOException

class DebugActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settingsManager = SettingsManager(this)
        setTheme(settingsManager.activityThemeStyle())

        setContent {
            AIChatTheme(themeMode = settingsManager.themeMode) {
                DebugScreen(settingsManager = settingsManager, onBack = { finish() })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DebugScreen(settingsManager: SettingsManager, onBack: () -> Unit) {
    val resources = androidx.compose.ui.platform.LocalResources.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val official = AppSigning.isOfficial(context)
    val fingerprint = AppSigning.shortFingerprint(context)
    val convCount = remember { ConversationStore(context).listConversations().size }
    val storageRoots = remember { DeviceStorage.roots(context) }
    val granted = remember { DeviceStorage.granted(context) }

    val releaseNotes = remember {
        try {
            context.assets.open("changelog.txt").bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            null
        }
    }

    var status by remember { mutableStateOf<String?>(null) }

    var backupUri by remember { mutableStateOf<Uri?>(null) }
    var exporting by remember { mutableStateOf(false) }
    var backupBusy by remember { mutableStateOf(false) }
    if (backupUri != null) BackupPasswordDialog(exporting, onDismiss = { backupUri = null }) { password ->
        val uri = backupUri!!
        backupUri = null
        backupBusy = true
        scope.launch {
            try {
                val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    if (exporting) BackupManager.export(context, uri, password) else BackupManager.import(context, uri, password)
                }
                status = resources.getString(if (exporting) {
                    if (ok) R.string.backup_export_ok else R.string.backup_export_failed
                } else {
                    if (ok) R.string.backup_import_ok else R.string.backup_import_failed
                })
            } finally { password.fill('\u0000'); backupBusy = false }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        exporting = true
        backupUri = uri
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        exporting = false
        backupUri = uri
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                title = { Text(stringResource(R.string.diagnostics_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, shapes = ExpressiveIconButtonShapes) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.desc_back))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Build status
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = if (official) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                contentColor = if (official) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        if (official) {
                            if (BuildConfig.DEBUG) "Official build (debug)" else "Official build"
                        } else "Unofficial build",
                        style = MaterialTheme.typography.headlineSmallEmphasized
                    )
                    Text(
                        "Signing fingerprint: $fingerprint",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Official builds are signed with the LunaDevPH upload key.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Version
            DebugCard(title = "Version") {
                DebugRow("Version name", BuildConfig.VERSION_NAME)
                DebugRow(resources.getString(R.string.updates_build_label), BuildConfig.BUILD_NUMBER)
                DebugRow("Build date", BuildConfig.BUILD_DATE)
            }

            AppLoggerCard()

            // Provider / model
            DebugCard(title = "AI") {
                DebugRow("Provider", settingsManager.selectedProvider)
                DebugRow("Model", settingsManager.selectedModel)
                DebugRow("API key present", if (settingsManager.hasApiKey(settingsManager.selectedProvider)) "yes" else "no")
                DebugRow("Streaming", if (settingsManager.streamingEnabled) "on" else "off")
                DebugRow("Tools", if (settingsManager.toolsEnabled) "on" else "off")
                DebugRow("Web search", if (settingsManager.webSearchEnabled) "on" else "off")
            }

            // Storage
            DebugCard(title = "Storage") {
                DebugRow("Granted", if (granted) "yes" else "no")
                DebugRow("Roots", if (storageRoots.isEmpty()) "(none)" else storageRoots.joinToString { it.absolutePath })
                DebugRow("Workspace", java.io.File(context.filesDir, "workspace").absolutePath)
                DebugRow("Conversations", convCount.toString())
            }

            // Backup
            DebugCard(title = "Backup & restore") {
                Text(
                    androidx.compose.ui.res.stringResource(R.string.backup_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        enabled = !backupBusy,
                        onClick = {
                            exportLauncher.launch("aichat-backup-${System.currentTimeMillis()}.ai")
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Upload, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export")
                    }
                    OutlinedButton(
                        enabled = !backupBusy,
                        onClick = {
                            importLauncher.launch(arrayOf("*/*"))
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Download, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import")
                    }
                }
                if (status != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(status!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }

            // Release notes
            if (!releaseNotes.isNullOrBlank()) {
                DebugCard(title = "Release notes") {
                    Text(
                        releaseNotes,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Copy diagnostics
            val diagnostics = remember(official, fingerprint, settingsManager.selectedProvider, settingsManager.selectedModel) {
                buildString {
                    appendLine("AI Chat diagnostics")
                    appendLine("Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.BUILD_NUMBER})")
                    appendLine("Build date: ${BuildConfig.BUILD_DATE}")
                    appendLine("Official: $official")
                    appendLine("Fingerprint: $fingerprint")
                    appendLine("Provider: ${settingsManager.selectedProvider}")
                    appendLine("Model: ${settingsManager.selectedModel}")
                    appendLine("Key present: ${settingsManager.hasApiKey(settingsManager.selectedProvider)}")
                    appendLine("Storage granted: $granted")
                    appendLine("Storage roots: ${storageRoots.joinToString { it.absolutePath }}")
                    appendLine("Conversations: $convCount")
                    appendLine("Theme: ${settingsManager.themeMode}")
                }
            }
            OutlinedButton(
                onClick = {
                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("diagnostics", diagnostics))
                    android.widget.Toast.makeText(context, "Copied", android.widget.Toast.LENGTH_SHORT).show()
                },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Copy diagnostics")
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun DebugCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun DebugRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
