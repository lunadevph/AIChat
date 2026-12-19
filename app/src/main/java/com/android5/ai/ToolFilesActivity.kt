@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.android5.ai

import com.android5.ai.ui.theme.ThemeTonalButton
import com.android5.ai.ui.theme.LocalMiuixEnabled
import com.android5.ai.ui.theme.ThemeIconButton
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.BasicComponent as MiuixBasicComponent
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.ui.platform.testTag

import android.os.Bundle
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.android5.ai.ui.theme.AIChatTheme
import com.android5.ai.ui.theme.ExpressiveIconButtonShapes
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Everything the assistant has written with its file tools, with a preview and a
 * per-file delete. It is the same folder the tools work in ([ToolFiles]), so what
 * is listed here is exactly what the model can read on its next turn.
 */
class ToolFilesActivity : ComponentActivity() {

    companion object {
        /** Optional workspace-relative path to open straight into its preview. */
        const val EXTRA_FILE = "extra_file"
    }

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settingsManager = SettingsManager(this)
        setTheme(settingsManager.activityThemeStyle())
        val initialFile = intent.getStringExtra(EXTRA_FILE)

        setContent {
            AIChatTheme(themeMode = settingsManager.themeMode) {
                ToolFilesScreen(
                    initialFile = initialFile,
                    onBack = { finish() }
                )
            }
        }
    }
}

/** A directory result is published atomically; loading and entries cannot disagree. */
private sealed interface DirectoryListing {
    data object Loading : DirectoryListing
    data class Ready(val entries: List<ManagedFiles.Entry>) : DirectoryListing
    data object Failed : DirectoryListing
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ToolFilesScreen(initialFile: String?, onBack: () -> Unit) {
    val context = LocalContext.current
    val resources = androidx.compose.ui.platform.LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var busy by remember { mutableStateOf(false) }
    var folder by rememberSaveable { mutableStateOf(ManagedFiles.WORKSPACE) }
    var refreshRequest by remember { mutableStateOf(0) }
    // Each folder/reload has its own state. Older asynchronous requests cannot
    // overwrite the active folder even if a device storage operation finishes late.
    var listing by remember(folder, refreshRequest) { mutableStateOf<DirectoryListing>(DirectoryListing.Loading) }
    val entries = (listing as? DirectoryListing.Ready)?.entries.orEmpty()
    val loading = listing is DirectoryListing.Loading
    val loadFailed = listing is DirectoryListing.Failed
    var editing by remember { mutableStateOf<ManagedFiles.Entry?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    fun manager() = ManagedFiles(ToolFiles.root(context), DeviceStorage.roots(context).firstOrNull())
    fun refresh() { refreshRequest++ }
    fun navigate(path: String) {
        if (busy) return
        if (path == folder) refresh() else folder = path
    }
    fun back() = ManagedFiles.parent(folder)?.let { navigate(it) } ?: onBack()
    BackHandler(enabled = folder != ManagedFiles.WORKSPACE && !busy) {
        ManagedFiles.parent(folder)?.let { navigate(it) } ?: navigate(ManagedFiles.WORKSPACE)
    }
    var previewing by remember { mutableStateOf(initialFile?.takeIf { it.isNotBlank() }?.let { if (it.startsWith("/")) it else "/workspace/$it" }) }
    var confirmClear by remember { mutableStateOf(false) }

    fun mutate(operation: () -> Boolean) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val ok = withContext(Dispatchers.IO) { runCatching(operation).getOrDefault(false) }
                if (!ok) snackbar.showSnackbar(resources.getString(R.string.workspace_operation_failed))
                refresh()
            } finally { busy = false }
        }
    }
    LaunchedEffect(folder, refreshRequest) {
        val path = folder
        val result = try {
            // Workspace listing does not require checking shared storage permission.
            val files = withContext(Dispatchers.IO) {
                val browser = if (ManagedFiles.isWorkspace(path)) ManagedFiles(ToolFiles.root(context), null) else manager()
                browser.list(path)
            }
            DirectoryListing.Ready(files)
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { DirectoryListing.Failed }
        listing = result
    }

    Scaffold(
        containerColor = if (LocalMiuixEnabled.current) MiuixTheme.colorScheme.background else MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Spacer(Modifier.width(12.dp))

                        Text(
                            stringResource(R.string.title_tool_files),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                navigationIcon = {
                    IconButton(shapes = ExpressiveIconButtonShapes, onClick = { if (folder == ManagedFiles.SHARED) navigate(ManagedFiles.WORKSPACE) else back() }) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.desc_back)
                        )
                    }
                },
                actions = {
                    IconButton(enabled = !busy, shapes = ExpressiveIconButtonShapes,
                        onClick = { refresh() }) {
                        Icon(Icons.Rounded.Refresh, stringResource(R.string.file_refresh))
                    }
                    IconButton(enabled = !busy && !loading && !loadFailed, shapes = ExpressiveIconButtonShapes,
                        onClick = { name = ""; creating = true }) {
                        Icon(Icons.Rounded.CreateNewFolder, stringResource(R.string.file_new_folder))
                    }
                    if (folder == ManagedFiles.WORKSPACE && entries.isNotEmpty()) {
                        IconButton(enabled = !busy, shapes = ExpressiveIconButtonShapes, onClick = { confirmClear = true }) {
                            Icon(Icons.Rounded.DeleteSweep, stringResource(R.string.desc_delete_all_files),
                                tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeTonalButton(onClick = { navigate(ManagedFiles.WORKSPACE) },
                    enabled = !busy && !loading && !ManagedFiles.isWorkspace(folder), modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.file_workspace_root))
                }
                ThemeTonalButton(onClick = { navigate(ManagedFiles.SHARED) },
                    enabled = !busy && !loading && ManagedFiles.isWorkspace(folder), modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.file_device_root))
                }
            }
            Surface(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (ManagedFiles.parent(folder) != null) {
                        IconButton(enabled = !busy, onClick = { ManagedFiles.parent(folder)?.let { navigate(it) } }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.file_parent))
                        }
                    }
                    SelectionContainer {
                        Text(folder, Modifier.padding(8.dp), style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace)
                    }
                }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        LoadingIndicator(Modifier.size(48.dp))
                        Text(stringResource(R.string.workspace_loading))
                    }
                    loadFailed -> Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(if (!ManagedFiles.isWorkspace(folder) && !DeviceStorage.granted(context))
                            R.string.file_storage_permission else R.string.workspace_operation_failed),
                            textAlign = TextAlign.Center)
                        Spacer(Modifier.height(14.dp))
                        ThemeTonalButton(onClick = { refresh() }) { Text(stringResource(R.string.btn_retry)) }
                        if (!ManagedFiles.isWorkspace(folder) && !DeviceStorage.granted(context)) {
                            ThemeTonalButton(onClick = {
                                runCatching { context.startActivity(DeviceStorage.settingsIntent(context)) }
                            }) { Text(stringResource(R.string.file_storage_settings)) }
                        }
                    }
                    entries.isEmpty() -> EmptyToolFiles()
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 960.dp).testTag("file-browser-list"),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            Text(stringResource(R.string.file_folder_summary, entries.size,
                                Formatter.formatShortFileSize(context, entries.sumOf { it.size })),
                                style = MaterialTheme.typography.labelLarge)
                        }
                        items(entries, key = { it.path }) { entry ->
                            ToolFileRow(entry, onOpen = {
                                if (!busy) {
                                    if (entry.directory) navigate(entry.path) else previewing = entry.path
                                }
                            }, onRename = { if (!busy) { name = entry.name; editing = entry } },
                                onDelete = { if (!busy) deleting = entry.path })
                        }
                    }
                }
            }
        }
    }

    if (creating || editing != null) {
        AlertDialog(
            onDismissRequest = { creating = false; editing = null },
            title = { Text(stringResource(if (creating) R.string.file_new_folder else R.string.file_rename)) },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true,
                label = { Text(stringResource(R.string.file_name)) }) },
            confirmButton = {
                TextButton(enabled = ManagedFiles.validName(name), onClick = {
                    val entry = editing
                    val current = folder
                    val newName = name
                    creating = false; editing = null
                    mutate { if (entry != null) manager().rename(entry.path, newName) else manager().mkdir(current, newName) }
                }) { Text(stringResource(R.string.file_save)) }
            },
            dismissButton = { TextButton(onClick = { creating = false; editing = null }) { Text(stringResource(R.string.btn_cancel)) } }
        )
    }
    deleting?.let { path ->
        AlertDialog(onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.file_confirm_delete)) },
            text = { Text(stringResource(R.string.file_delete_message, path)) },
            confirmButton = { TextButton(onClick = {
                deleting = null
                mutate { manager().delete(path) }
            }) { Text(stringResource(R.string.desc_delete_file), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.btn_cancel)) } })
    }

    previewing?.let { relPath ->
        FilePreviewDialog(
            relPath = relPath,
            onDismiss = { previewing = null },
            onDelete = {
                previewing = null
                deleting = if (relPath.startsWith("/")) relPath else "/workspace/$relPath"
            }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.title_delete_all_files)) },
            text = { Text(stringResource(R.string.msg_delete_all_files)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        mutate { ToolFiles.clear(context) }
                    }
                ) {
                    Text(
                        stringResource(R.string.btn_delete_all),
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            }
        )
    }
}

@Composable
private fun EmptyToolFiles() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(
                    MaterialTheme.colorScheme.primaryContainer,
                    MaterialTheme.shapes.extraLarge
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.FolderOpen,
                contentDescription = null,
                modifier = Modifier.size(30.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }

        Spacer(Modifier.height(14.dp))

        Text(
            stringResource(R.string.empty_tool_files_title),
            style = MaterialTheme.typography.headlineSmallEmphasized,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(6.dp))

        Text(
            stringResource(R.string.empty_tool_files_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ToolFileRow(
    entry: ManagedFiles.Entry,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    if (LocalMiuixEnabled.current) {
        MiuixCard(Modifier.fillMaxWidth()) {
            MiuixBasicComponent(
                title = entry.name,
                summary = if (entry.directory) stringResource(R.string.file_folder) else fileMeta(context, entry),
                modifier = Modifier.testTag("file-entry-${entry.path}"),
                onClick = onOpen,
                leftAction = {
                    Icon(if (entry.directory) Icons.Rounded.FolderOpen else Icons.Rounded.Description,
                        null, Modifier.size(24.dp), tint = MiuixTheme.colorScheme.primary)
                },
                rightActions = {
                    ThemeIconButton(onClick = onRename) { Icon(Icons.Rounded.Edit, stringResource(R.string.file_rename)) }
                    ThemeIconButton(onClick = onDelete) { Icon(Icons.Rounded.DeleteOutline,
                        stringResource(R.string.desc_delete_file), tint = MaterialTheme.colorScheme.error) }
                }
            )
        }
        return
    }

    Surface(
        onClick = onOpen,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth().testTag("file-entry-${entry.path}")
            .semantics { this.role = Role.Button }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerHighest,
                        MaterialTheme.shapes.extraSmall
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (entry.directory) Icons.Rounded.FolderOpen else Icons.Rounded.Description,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    entry.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(1.dp))

                Text(
                    text = if (entry.directory) stringResource(R.string.file_folder) else fileMeta(context, entry),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onRename, modifier = Modifier.size(48.dp), shapes = ExpressiveIconButtonShapes) {
                Icon(Icons.Rounded.Edit, stringResource(R.string.file_rename), modifier = Modifier.size(20.dp))
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(48.dp),
                shapes = ExpressiveIconButtonShapes
            ) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.desc_delete_file),
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun FilePreviewDialog(
    relPath: String,
    onDismiss: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    // Read off the main thread: a preview can be a couple of hundred kB.
    val preview by produceState<PreviewState?>(initialValue = null, relPath) {
        value = withContext(Dispatchers.IO) {
            val file = ToolFiles.resolve(context, relPath)
            val exists = file?.isFile == true
            PreviewState(exists = exists, text = if (exists) ToolFiles.read(context, relPath) else null)
        }
    }
    val name = relPath.substringAfterLast('/')

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.shapes.extraSmall
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Description,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            relPath,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 80.dp, max = 360.dp)
                ) {
                    when (val loaded = preview) {
                        null -> Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            LoadingIndicator(
                                modifier = Modifier.size(24.dp),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        else -> {
                            val body = loaded.text
                            if (!loaded.exists || body == null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        stringResource(R.string.error_file_missing),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            } else {
                                SelectionContainer {
                                    Text(
                                        body,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .verticalScroll(rememberScrollState())
                                            .padding(14.dp),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 12.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (preview?.exists == true) {
                        TextButton(onClick = onDelete) {
                            Text(
                                stringResource(R.string.desc_delete_file),
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.btn_close))
                    }
                }
            }
        }
    }
}

private data class PreviewState(val exists: Boolean, val text: String?)

private fun fileMeta(context: android.content.Context, entry: ManagedFiles.Entry): String {
    val size = Formatter.formatFileSize(context, entry.size)
    val whenText = DateUtils.getRelativeTimeSpanString(
        entry.modified,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS
    ).toString()
    return context.getString(R.string.label_file_meta, size, whenText)
}
