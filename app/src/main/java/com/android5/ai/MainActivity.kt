@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.android5.ai

import com.android5.ai.ui.theme.ThemeSearchField
import com.android5.ai.ui.theme.ThemeIconButton
import com.android5.ai.ui.theme.ThemeActionButton
import com.android5.ai.ui.theme.ThemeTonalButton
import top.yukonga.miuix.kmp.basic.SmallTopAppBar as MiuixSmallTopAppBar
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.BasicComponent as MiuixBasicComponent
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.android5.ai.ui.theme.LocalMiuixEnabled
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.utils.G2RoundedCornerShape


import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.compose.ui.unit.sp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import coil.compose.AsyncImage
import com.android5.ai.ui.theme.AIChatTheme
import com.android5.ai.ui.theme.ExpressiveButtonShapes
import com.android5.ai.ui.theme.ExpressiveIconButtonShapes
import com.mikepenz.markdown.coil2.Coil2ImageTransformerImpl
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException

class MainActivity : ComponentActivity() {
    private lateinit var viewModel: ChatViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        val settingsManager = SettingsManager(this)
        setTheme(settingsManager.activityThemeStyle())

        // Check for updates in the background on every launch.
        lifecycleScope.launch {
            UpdateChecker.checkInBackground(this@MainActivity, this)
        }

        if (!settingsManager.isSetupComplete) {
            startActivity(Intent(this, SetupActivity::class.java))
            finish()
            return
        }

        viewModel = androidx.lifecycle.ViewModelProvider(
            this,
            ChatViewModelFactory(application, settingsManager)
        )[ChatViewModel::class.java]

        enableEdgeToEdge()

        setContent {
            AIChatTheme(themeMode = settingsManager.themeMode, legacyChatShapes = true) {
                ChatScreen(
                    viewModel = viewModel,
                    settingsManager = settingsManager,
                    onNavigateToSettings = {
                        startActivity(Intent(this, SettingsActivity::class.java))

                        if (
                            android.os.Build.VERSION.SDK_INT >=
                            android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE
                        ) {
                            overrideActivityTransition(
                                OVERRIDE_TRANSITION_OPEN,
                                android.R.anim.fade_in,
                                android.R.anim.fade_out
                            )
                        } else {
                            @Suppress("DEPRECATION")
                            overridePendingTransition(
                                android.R.anim.fade_in,
                                android.R.anim.fade_out
                            )
                        }
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()

        if (::viewModel.isInitialized) {
            viewModel.fetchModels()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    settingsManager: SettingsManager,
    onNavigateToSettings: () -> Unit
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val conversationId = viewModel.currentConversation?.id
    val inputText = viewModel.draftFor(conversationId)
    val composerFocus = remember { FocusRequester() }
    var conversationSearch by rememberSaveable { mutableStateOf("") }
    var renameId by rememberSaveable { mutableStateOf<String?>(null) }
    var renameTitle by rememberSaveable { mutableStateOf("") }
    var renameFailed by remember { mutableStateOf(false) }
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    var exportId by rememberSaveable { mutableStateOf<String?>(null) }
    var followLatest by rememberSaveable(conversationId) { mutableStateOf(true) }

    val listState = rememberLazyListState()

    var showMenu by remember { mutableStateOf(false) }
    var showModelSheet by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    // Derived from the persisted setting so a toggle changed in Settings is
    // reflected here immediately (a remember{} copy went stale until restart).
    val webSearchOn = settingsManager.webSearchEnabled
    var menuExpanded by remember { mutableStateOf(false) }

    val resources = androidx.compose.ui.platform.LocalResources.current
    val context = LocalContext.current
    val webSearchDescription = stringResource(R.string.desc_web_search)
    val modelPickerDescription = stringResource(R.string.menu_change_model)
    val updateAvailable = UpdateChecker.isUpdateAvailable(context)
    val listOffset = if (updateAvailable) 1 else 0

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) viewModel.selectedImageUri = uri
    }

    val transcriptExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        val id = exportId
        exportId = null
        if (uri != null && id != null) {
            scope.launch {
                val saved = try {
                    val conversation = viewModel.transcriptFor(id)
                    if (conversation == null) false else withContext(Dispatchers.IO) {
                        val text = ConversationTranscript.format(
                            conversation,
                            resources.getString(R.string.chat_transcript_user),
                            resources.getString(R.string.chat_transcript_assistant),
                            resources.getString(R.string.chat_transcript_image)
                        )
                        context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use {
                            it.write(text)
                        } != null
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    false
                }
                android.widget.Toast.makeText(context,
                    if (saved) R.string.chat_export_success else R.string.chat_export_failed,
                    android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    // Only user scrolling changes follow mode. Growing content or an opening
    // keyboard must not be mistaken for a deliberate scroll away from the tail.
    val lastMessage = viewModel.messages.lastOrNull()
    LaunchedEffect(listState, conversationId) {
        snapshotFlow { listState.isScrollInProgress to listState.canScrollForward }
            .collect { (scrolling, canScrollForward) ->
                if (scrolling) followLatest = !canScrollForward
            }
    }
    LaunchedEffect(
        conversationId, viewModel.messages.size, lastMessage?.content,
        lastMessage?.reasoning, lastMessage?.tools, lastMessage?.isStreaming,
        listOffset, listState.layoutInfo.viewportEndOffset, followLatest
    ) {
        if (followLatest && !listState.isScrollInProgress && viewModel.messages.isNotEmpty()) {
            listState.requestScrollToItem(listOffset + viewModel.messages.lastIndex, Int.MAX_VALUE)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerShape = if (LocalMiuixEnabled.current) G2RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)
                    else RoundedCornerShape(topEnd = 32.dp, bottomEnd = 32.dp),
                drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                drawerTonalElevation = 2.dp,
                modifier = Modifier.widthIn(max = 320.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Spacer(Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppLogo(
                            size = 38.dp,
                            contentDescription = stringResource(R.string.app_name)
                        )

                        Spacer(Modifier.width(10.dp))

                        Column {
                            Text(
                                stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Text(
                                stringResource(R.string.label_conversations),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    ThemeTonalButton(
                        onClick = {
                            // Only start a new chat when the current one actually has
                            // content, so repeated taps do not pile up empties.
                            if (viewModel.messages.isNotEmpty()) {
                                viewModel.createNewConversation()
                            }
                            scope.launch {
                                drawerState.close()
                            }
                        },
                        shapes = ExpressiveButtonShapes,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.NoteAdd,
                            contentDescription = null,
                            Modifier.size(18.dp)
                        )

                        Spacer(Modifier.width(8.dp))

                        Text(
                            stringResource(R.string.desc_new_chat),
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )

                    Spacer(Modifier.height(8.dp))

                    ThemeSearchField(
                        value = conversationSearch,
                        onValueChange = { conversationSearch = it },
                        modifier = Modifier.fillMaxWidth().testTag("conversation-search"),
                        shape = MaterialTheme.shapes.large,
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        placeholder = stringResource(R.string.chat_search_history),
                        trailingIcon = if (conversationSearch.isNotEmpty()) {
                            { IconButton(onClick = { conversationSearch = "" }) {
                                Icon(Icons.Rounded.Clear, stringResource(R.string.chat_clear_search))
                            } }
                        } else null
                    )
                    Spacer(Modifier.height(10.dp))
                    val matchingChats = viewModel.conversations.filter {
                        it.title.contains(conversationSearch.trim(), ignoreCase = true)
                    }.sortedWith(compareByDescending<Conversation> { it.pinned }.thenByDescending { it.lastUpdated }.thenBy { it.id })
                    if (matchingChats.isEmpty()) {
                        Text(stringResource(R.string.chat_no_matches),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp))
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        items(matchingChats, key = { it.id }) { conv ->
                            val selected =
                                viewModel.currentConversation?.id == conv.id

                            Surface(
                                onClick = {
                                    viewModel.selectConversation(conv)
                                    scope.launch {
                                        drawerState.close()
                                    }
                                },
                                shape = MaterialTheme.shapes.small,
                                color =
                                    if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                            .copy(alpha = 0.65f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                border =
                                    if (selected) {
                                        BorderStroke(
                                            1.5.dp,
                                            MaterialTheme.colorScheme.primary
                                        )
                                    } else {
                                        BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant
                                                .copy(alpha = 0.3f)
                                        )
                                    },
                                tonalElevation = if (selected) 2.dp else 0.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics(mergeDescendants = true) {
                                        this.selected = selected
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            horizontal = 12.dp,
                                            vertical = 6.dp
                                        ),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        if (conv.pinned) Icons.Rounded.PushPin else Icons.Rounded.ChatBubbleOutline,
                                        contentDescription = if (conv.pinned) stringResource(R.string.chat_pinned) else null,
                                        Modifier.size(20.dp),
                                        tint =
                                            if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                    )

                                    Spacer(Modifier.width(12.dp))

                                    Text(
                                        conv.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight =
                                            if (selected) {
                                                FontWeight.Bold
                                            } else {
                                                FontWeight.Normal
                                            },
                                        style = MaterialTheme.typography.bodyMedium
                                    )

                                    // Keep destructive actions behind an explicit menu and confirmation.
                                    Box {
                                        var expanded by remember { mutableStateOf(false) }
                                        IconButton(
                                            onClick = { expanded = true },
                                            shapes = ExpressiveIconButtonShapes,
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.Rounded.MoreVert,
                                                stringResource(R.string.chat_actions_for, conv.title))
                                        }
                                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                            DropdownMenuItem(
                                                text = { Text(stringResource(if (conv.pinned) R.string.chat_unpin else R.string.chat_pin)) },
                                                leadingIcon = { Icon(Icons.Rounded.PushPin, null) },
                                                onClick = {
                                                    expanded = false
                                                    if (!viewModel.setConversationPinned(conv.id, !conv.pinned)) {
                                                        android.widget.Toast.makeText(context, R.string.chat_pin_failed,
                                                            android.widget.Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(stringResource(R.string.chat_rename)) },
                                                leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                                onClick = {
                                                    expanded = false
                                                    renameId = conv.id
                                                    renameTitle = conv.title
                                                    renameFailed = false
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(stringResource(R.string.chat_share_transcript)) },
                                                leadingIcon = { Icon(Icons.Rounded.Share, null) },
                                                enabled = !selected || !viewModel.isLoading,
                                                onClick = {
                                                    expanded = false
                                                    viewModel.transcriptFor(conv.id)?.let { transcript ->
                                                        val shareText = ConversationTranscript.format(
                                                            transcript,
                                                            resources.getString(R.string.chat_transcript_user),
                                                            resources.getString(R.string.chat_transcript_assistant),
                                                            resources.getString(R.string.chat_transcript_image)
                                                        )
                                                        // Android's Binder has a size limit. Do not truncate
                                                        // the transcript or crash on an exceptionally long chat.
                                                        if (shareText.length > 100_000) {
                                                            android.widget.Toast.makeText(context,
                                                                R.string.chat_transcript_too_long,
                                                                android.widget.Toast.LENGTH_LONG).show()
                                                        } else {
                                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                                type = "text/plain"
                                                                putExtra(Intent.EXTRA_TEXT, shareText)
                                                            }
                                                            context.startActivity(Intent.createChooser(intent, null))
                                                        }
                                                    }
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(stringResource(R.string.chat_export_markdown)) },
                                                leadingIcon = { Icon(Icons.Rounded.SaveAlt, null) },
                                                enabled = (!selected || !viewModel.isLoading) && exportId == null,
                                                onClick = {
                                                    expanded = false
                                                    exportId = conv.id
                                                    try {
                                                        transcriptExporter.launch("AIChat-transcript.md")
                                                    } catch (_: Exception) {
                                                        exportId = null
                                                        android.widget.Toast.makeText(context, R.string.chat_export_failed,
                                                            android.widget.Toast.LENGTH_LONG).show()
                                                    }
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(stringResource(R.string.chat_delete)) },
                                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) },
                                                colors = MenuDefaults.itemColors(textColor = MaterialTheme.colorScheme.error,
                                                    leadingIconColor = MaterialTheme.colorScheme.error),
                                                onClick = { expanded = false; deleteId = conv.id }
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
    ) {
        renameId?.let { id ->
            AlertDialog(
                onDismissRequest = { renameId = null },
                icon = { Icon(Icons.Rounded.Edit, null) },
                title = { Text(stringResource(R.string.chat_rename)) },
                text = {
                    OutlinedTextField(
                        value = renameTitle,
                        onValueChange = { renameTitle = it.take(120); renameFailed = false },
                        modifier = Modifier.testTag("conversation-rename"),
                        isError = renameFailed,
                        supportingText = if (renameFailed) {
                            { Text(stringResource(R.string.chat_rename_failed)) }
                        } else null,
                        singleLine = true,
                        label = { Text(stringResource(R.string.chat_name)) },
                        shape = MaterialTheme.shapes.medium
                    )
                },
                confirmButton = {
                    ThemeActionButton(onClick = {
                        if (viewModel.renameConversation(id, renameTitle)) renameId = null
                        else renameFailed = true
                    }, enabled = renameTitle.isNotBlank()) { Text(stringResource(R.string.chat_save)) }
                },
                dismissButton = { TextButton(onClick = { renameId = null }) {
                    Text(stringResource(R.string.btn_cancel))
                } }
            )
        }

        deleteId?.let { id ->
            val conversation = viewModel.conversations.firstOrNull { it.id == id }
            if (conversation != null) {
                AlertDialog(
                    onDismissRequest = { deleteId = null },
                    icon = { Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
                    title = { Text(stringResource(R.string.chat_delete_title)) },
                    text = { Text(stringResource(R.string.chat_delete_message, conversation.title)) },
                    confirmButton = { Button(
                        onClick = { viewModel.deleteConversation(conversation); deleteId = null },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError)
                    ) { Text(stringResource(R.string.chat_delete)) } },
                    dismissButton = { TextButton(onClick = { deleteId = null }) {
                        Text(stringResource(R.string.btn_cancel))
                    } }
                )
            }
        }

        if (showClearConfirm) {
            AlertDialog(
                onDismissRequest = {
                    showClearConfirm = false
                },
                icon = {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                },
                title = {
                    Text(
                        stringResource(R.string.dialog_clear_title),
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(stringResource(R.string.dialog_clear_text))
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.clearHistory()
                            showClearConfirm = false
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        shapes = ExpressiveButtonShapes
                    ) {
                        Text(stringResource(R.string.btn_clear))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showClearConfirm = false
                        },
                        shapes = ExpressiveButtonShapes
                    ) {
                        Text(stringResource(R.string.btn_cancel))
                    }
                }
            )
        }

        Scaffold(
            containerColor = if (LocalMiuixEnabled.current) MiuixTheme.colorScheme.background else MaterialTheme.colorScheme.surface,
            topBar = {
                val modelName = viewModel.availableModels.find { it.id == settingsManager.selectedModel }
                    ?.displayName ?: stringResource(R.string.label_select_model)
                val selector: @Composable () -> Unit = {
                    CompactModelSelector(modelName, settingsManager.selectedProvider, modelPickerDescription,
                        onClick = { showModelSheet = true })
                }
                val navigation: @Composable () -> Unit = {
                    ThemeIconButton(onClick = { scope.launch { drawerState.open() } }) {
                        Icon(Icons.Rounded.Menu, stringResource(R.string.desc_open_menu))
                    }
                }
                val overflowMenu: @Composable () -> Unit = {
                        Box {
                            ThemeIconButton(onClick = { showMenu = true }) {
                                Icon(
                                    Icons.Rounded.MoreVert,
                                    stringResource(R.string.menu_more)
                                )
                            }

                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = {
                                    showMenu = false
                                },
                                shape = MaterialTheme.shapes.medium,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(R.string.menu_change_model),
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        showModelSheet = true
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.AutoAwesome,
                                            null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                )

                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(R.string.menu_settings),
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        onNavigateToSettings()
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.Settings,
                                            null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                )

                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )

                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(R.string.menu_clear_history),
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        showClearConfirm = true
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            null
                                        )
                                    },
                                    colors = MenuDefaults.itemColors(
                                        textColor = MaterialTheme.colorScheme.error,
                                        leadingIconColor = MaterialTheme.colorScheme.error
                                    )
                                )
                            }
                        }

                }
                if (LocalMiuixEnabled.current) {
                    MiuixSmallTopAppBar(
                        title = stringResource(R.string.app_name),
                        horizontalPadding = 4.dp,
                        navigationIcon = navigation,
                        actions = { selector(); overflowMenu() }
                    )
                } else {
                    CenterAlignedTopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        navigationIcon = navigation,
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                AppLogo(size = 30.dp)
                                Text(stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 82.dp))
                                selector()
                            }
                        },
                        actions = { overflowMenu() }
                    )
                }
            },
            bottomBar = {
                // On some Android builds the animated IME inset can remain nonzero
                // after the keyboard has disappeared. Only reserve its space when
                // it is visible AND its animation is targeting an open keyboard.
                // Union with navigation bars so their space is never added twice.
                val ime = if (WindowInsets.isImeVisible &&
                    WindowInsets.imeAnimationTarget.getBottom(LocalDensity.current) > 0) {
                    WindowInsets.ime
                } else {
                    WindowInsets(0, 0, 0, 0)
                }
                val bottomInsets = WindowInsets.navigationBars.union(ime)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(bottomInsets)
                        .padding(
                            horizontal = 12.dp,
                            vertical = 6.dp
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth().testTag("chat-composer-surface"),
                        shape = if (LocalMiuixEnabled.current) G2RoundedCornerShape(20.dp) else MaterialTheme.shapes.extraLarge,
                        color = if (LocalMiuixEnabled.current) MiuixTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = if (LocalMiuixEnabled.current) null else BorderStroke(
                            1.dp,
                            if (inputText.isNotBlank()) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = 12.dp,
                                    vertical = 8.dp
                                )
                        ) {
                            if (viewModel.selectedImageUri != null) {
                                Box(
                                    modifier = Modifier.padding(
                                        start = 6.dp,
                                        top = 4.dp,
                                        bottom = 8.dp
                                    )
                                ) {
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        border = BorderStroke(
                                            1.5.dp,
                                            MaterialTheme.colorScheme.primary
                                        )
                                    ) {
                                        AsyncImage(
                                            model = viewModel.selectedImageUri,
                                            contentDescription = stringResource(R.string.desc_attached_image),
                                            modifier = Modifier
                                                .size(72.dp)
                                                .clip(
                                                    MaterialTheme.shapes.small
                                                ),
                                            contentScale = ContentScale.Crop
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            viewModel.selectedImageUri = null
                                        },
                                        shapes = ExpressiveIconButtonShapes,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(
                                                x = 8.dp,
                                                y = (-8).dp
                                            )
                                            .size(48.dp),
                                        colors = IconButtonDefaults.filledIconButtonColors(
                                            containerColor = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.desc_remove_image),
                                            Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            if (LocalMiuixEnabled.current) {
                                MiuixTextField(
                                    value = inputText,
                                    onValueChange = { viewModel.updateDraft(conversationId, it) },
                                    modifier = Modifier.fillMaxWidth().testTag("chat-composer").focusRequester(composerFocus),
                                    label = stringResource(R.string.placeholder_message),
                                    useLabelAsPlaceholder = true,
                                    maxLines = 5,
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    backgroundColor = MiuixTheme.colorScheme.secondaryContainer,
                                    insideMargin = androidx.compose.ui.unit.DpSize(14.dp, 12.dp)
                                )
                            } else OutlinedTextField(
                                value = inputText,
                                onValueChange = {
                                    viewModel.updateDraft(conversationId, it)
                                },
                                modifier = Modifier.fillMaxWidth().testTag("chat-composer").focusRequester(composerFocus),
                                placeholder = {
                                    Text(
                                        stringResource(
                                            R.string.placeholder_message
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                shape = MaterialTheme.shapes.large,
                                maxLines = 5,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color.Transparent,
                                    unfocusedBorderColor = Color.Transparent,
                                    disabledBorderColor = Color.Transparent,
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    cursorColor = MaterialTheme.colorScheme.primary,
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                                )
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                if (LocalMiuixEnabled.current) {
                                    val toggleContent: @Composable RowScope.() -> Unit = {
                                        Icon(Icons.Rounded.Public, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.setting_web_search), maxLines = 1,
                                            overflow = TextOverflow.Ellipsis)
                                    }
                                    val modifier = Modifier.weight(1f, fill = false).semantics {
                                        contentDescription = webSearchDescription; selected = webSearchOn
                                    }
                                    if (webSearchOn) ThemeActionButton(
                                        onClick = { settingsManager.webSearchEnabled = false },
                                        modifier = modifier, content = toggleContent
                                    ) else ThemeTonalButton(
                                        onClick = { settingsManager.webSearchEnabled = true },
                                        modifier = modifier, content = toggleContent
                                    )
                                } else {
                                ToggleButton(
                                    checked = webSearchOn,
                                    onCheckedChange = { settingsManager.webSearchEnabled = it },
                                    modifier = Modifier.weight(1f, fill = false).semantics { contentDescription = webSearchDescription },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Rounded.Public, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.setting_web_search), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                }
                                Spacer(Modifier.width(8.dp))

                                val moreActions: @Composable () -> Unit = {
                                        Box {
                                            if (LocalMiuixEnabled.current) {
                                                ThemeTonalButton(onClick = { menuExpanded = !menuExpanded }) {
                                                    Icon(Icons.Rounded.Add,
                                                        stringResource(if (menuExpanded) R.string.tool_collapse else R.string.desc_more_actions),
                                                        Modifier.size(20.dp))
                                                }
                                            } else SplitButtonDefaults.TonalTrailingButton(
                                                checked = menuExpanded,
                                                onCheckedChange = { menuExpanded = it }
                                            ) {
                                                Icon(
                                                    if (menuExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                                    stringResource(if (menuExpanded) R.string.tool_collapse else R.string.desc_more_actions),
                                                    Modifier.size(20.dp)
                                                )
                                            }

                                            DropdownMenu(
                                                expanded = menuExpanded,
                                                onDismissRequest = {
                                                    menuExpanded = false
                                                },
                                                shape = MaterialTheme.shapes.medium,
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                            ) {
                                                DropdownMenuItem(
                                                    leadingIcon = {
                                                        Icon(
                                                            Icons.Rounded.AddPhotoAlternate,
                                                            null,
                                                            tint = MaterialTheme.colorScheme.primary
                                                        )
                                                    },
                                                    text = {
                                                        Text(
                                                            stringResource(R.string.desc_add_image),
                                                            fontWeight = FontWeight.Medium
                                                        )
                                                    },
                                                    onClick = {
                                                        menuExpanded = false
                                                        imagePicker.launch("image/*")
                                                    }
                                                )

                                                DropdownMenuItem(
                                                    leadingIcon = {
                                                        Icon(
                                                            Icons.Rounded.Public,
                                                            null,
                                                            tint = MaterialTheme.colorScheme.primary
                                                        )
                                                    },
                                                    text = {
                                                        Text(
                                                            stringResource(R.string.desc_web_search),
                                                            fontWeight = FontWeight.Medium
                                                        )
                                                    },
                                                    trailingIcon = {
                                                        if (webSearchOn) {
                                                            Icon(
                                                                Icons.Rounded.Check,
                                                                null,
                                                                tint = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                    },
                                                    onClick = {
                                                        settingsManager.webSearchEnabled =
                                                            !settingsManager.webSearchEnabled
                                                        menuExpanded = false
                                                    }
                                                )
                                            }
                                        }
                                }
                                if (LocalMiuixEnabled.current) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        moreActions()
                                        val canSend = inputText.isNotBlank() || viewModel.selectedImageUri != null
                                        ThemeActionButton(
                                            enabled = viewModel.isLoading || canSend,
                                            onClick = {
                                                if (viewModel.isLoading) viewModel.stopGeneration()
                                                else if (canSend && viewModel.sendMessage(inputText, context)) {
                                                    followLatest = true
                                                    viewModel.updateDraft(conversationId, "")
                                                }
                                            }
                                        ) {
                                            Icon(if (viewModel.isLoading) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send,
                                                stringResource(if (viewModel.isLoading) R.string.desc_stop else R.string.desc_send),
                                                Modifier.size(20.dp))
                                        }
                                    }
                                } else {
                                // Expressive split button: the leading half sends (or
                                // stops), the trailing half opens the attach menu.
                                SplitButtonLayout(
                                    leadingButton = {
                                        if (viewModel.isLoading) {
                                            SplitButtonDefaults.LeadingButton(
                                                onClick = {
                                                    viewModel.stopGeneration()
                                                },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.error,
                                                    contentColor = MaterialTheme.colorScheme.onError
                                                )
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Stop,
                                                    stringResource(R.string.desc_stop),
                                                    Modifier.size(20.dp)
                                                )
                                            }
                                        } else {
                                            val canSend =
                                                inputText.isNotBlank() ||
                                                    viewModel.selectedImageUri != null

                                            SplitButtonDefaults.LeadingButton(
                                                onClick = {
                                                    if (canSend && viewModel.sendMessage(inputText, context)) {
                                                        followLatest = true
                                                        viewModel.updateDraft(conversationId, "")
                                                    }
                                                },
                                                enabled = canSend
                                            ) {
                                                Icon(
                                                    Icons.AutoMirrored.Rounded.Send,
                                                    stringResource(R.string.desc_send),
                                                    Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    },
                                    trailingButton = { moreActions() }
                                )
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
            ) {
                if (viewModel.messages.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Row(
                            Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(vertical = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            AppLogo(size = 56.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(stringResource(R.string.empty_greeting), style = MaterialTheme.typography.headlineMediumEmphasized)
                                Text(stringResource(R.string.empty_suggestions_hint), style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        val suggestions = listOf(
                            Triple(stringResource(R.string.suggestion_explain_title),
                                stringResource(R.string.suggestion_explain_prompt), Icons.Rounded.School),
                            Triple(stringResource(R.string.suggestion_debug_title),
                                stringResource(R.string.suggestion_debug_prompt), Icons.Rounded.Code),
                            Triple(stringResource(R.string.suggestion_email_title),
                                stringResource(R.string.suggestion_email_prompt), Icons.Rounded.Email),
                            Triple(stringResource(R.string.suggestion_ideas_title),
                                stringResource(R.string.suggestion_ideas_prompt), Icons.Rounded.Lightbulb)
                        )

                        BoxWithConstraints(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(bottom = 16.dp)) {
                            val columns = if (maxWidth >= 360.dp && androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.3f) 2 else 1
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                suggestions.chunked(columns).forEach { group ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        group.forEach { (title, prompt, icon) ->
                                            if (LocalMiuixEnabled.current) {
                                                MiuixCard(modifier = Modifier.weight(1f), cornerRadius = 16.dp) {
                                                    MiuixBasicComponent(title = title,
                                                        leftAction = { Icon(icon, null, Modifier.size(22.dp),
                                                            tint = MiuixTheme.colorScheme.primary) },
                                                        onClick = {
                                                            viewModel.updateDraft(conversationId,
                                                                if (inputText.isBlank()) prompt else inputText + "\n\n" + prompt)
                                                            composerFocus.requestFocus()
                                                        })
                                                }
                                            } else {
                                            Surface(
                                                onClick = {
                                                    // Starter prompts are editable before sending.
                                                    viewModel.updateDraft(conversationId,
                                                        if (inputText.isBlank()) prompt else inputText + "\n\n" + prompt)
                                                    composerFocus.requestFocus()
                                                },
                                                modifier = Modifier.weight(1f).semantics { role = Role.Button },
                                                shape = MaterialTheme.shapes.large,
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                                            ) {
                                                Column(Modifier.heightIn(min = 96.dp).padding(14.dp),
                                                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    Icon(icon, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
                                                    Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
                                                }
                                            }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            horizontal = 14.dp,
                            vertical = 10.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (updateAvailable) {
                            item(key = "update_banner") {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Rounded.SystemUpdate,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                stringResource(R.string.update_available_title),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            Text(
                                                stringResource(R.string.update_available_sub, UpdateChecker.latestAvailableName(context).orEmpty()),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                            )
                                        }
                                        TextButton(onClick = {
                                            context.startActivity(Intent(context, UpdateActivity::class.java))
                                        }) {
                                            Text(stringResource(R.string.btn_install_update))
                                        }
                                    }
                                }
                            }
                        }
                        items(viewModel.messages, key = { it.id }) { message ->
                            MessageBubble(
                                message = message,
                                settingsManager = settingsManager,
                                actionsEnabled = !viewModel.isLoading,
                                activity = viewModel.loadingStatus.takeIf { viewModel.isLoading && message.id == viewModel.messages.lastOrNull()?.id },
                                activityTool = viewModel.activeToolName,
                                retryIn = viewModel.rateLimitRetryIn,
                                onRetry = if (message.id == lastMessage?.id && viewModel.messages.any { it.role == "user" })
                                    viewModel::regenerateLast else null,
                                onEdit = { content ->
                                    viewModel.updateDraft(conversationId, content)
                                    composerFocus.requestFocus()
                                }
                            )
                        }
                    }
                }

                if (viewModel.messages.isNotEmpty() && listState.canScrollForward) {
                    SmallFloatingActionButton(
                        onClick = {
                            scope.launch {
                                if (viewModel.messages.isNotEmpty()) {
                                    followLatest = true
                                    listState.requestScrollToItem(
                                        listOffset + viewModel.messages.lastIndex, Int.MAX_VALUE
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(
                                end = 20.dp,
                                bottom = 12.dp
                            ),
                        shape = ExpressiveIconButtonShapes.shape,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ) {
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.desc_scroll_to_bottom)
                        )
                    }
                }
            }
        }
    }

    if (showModelSheet) {
        ModelPickerSheet(
            settingsManager = settingsManager,
            models = viewModel.availableModels,
            onDismiss = {
                showModelSheet = false
            },
            onSelect = { modelId ->
                settingsManager.selectedModel = modelId
                showModelSheet = false
                viewModel.fetchModels()
            },
            onProviderChange = { viewModel.fetchModels() }
        )
    }
}

@Composable
fun ThinkingIndicator(status: LoadingStatus, rateLimitRetryIn: Int = 0) {
    val statusText =
        when (status) {
            LoadingStatus.SEARCHING ->
                stringResource(R.string.status_searching)

            LoadingStatus.RATE_LIMITED ->
                if (rateLimitRetryIn > 0) {
                    stringResource(R.string.status_rate_limited_in, rateLimitRetryIn)
                } else {
                    stringResource(R.string.status_rate_limited)
                }

            LoadingStatus.EXECUTING ->
                stringResource(R.string.status_executing)

            else -> stringResource(R.string.status_working)
        }

    // A rate limit is a wait rather than progress, so it gets its own tint.
    val throttled = status == LoadingStatus.RATE_LIMITED
    val containerColor = if (throttled) {
        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
    }
    val contentColor = if (throttled) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.primary
    }
    val outlineColor = if (throttled) {
        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
        border = BorderStroke(1.dp, outlineColor)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(
                horizontal = 14.dp,
                vertical = 8.dp
            )
        ) {
            // The expressive loading indicator morphs between shapes, which reads
            // as "working" without a spinner or a pulsing container.
            LoadingIndicator(
                modifier = Modifier.size(18.dp),
                color = contentColor
            )

            Spacer(Modifier.width(8.dp))

            Text(
                text = statusText,
                style = MaterialTheme.typography.labelLargeEmphasized,
                color = contentColor
            )
        }
    }
}

@Composable
fun BlinkingCursorBar(
    width: Dp = 2.dp,
    height: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    val infiniteTransition =
        rememberInfiniteTransition(label = "cursor")

    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.05f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                500,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursor_alpha"
    )

    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .alpha(alpha)
            .background(
                MaterialTheme.colorScheme.primary,
                RoundedCornerShape(1.dp)
            )
    )
}

@Composable
fun TypingIndicatorRow() {
    Box(
        modifier = Modifier
            .widthIn(max = 340.dp)
            .padding(
                horizontal = 16.dp,
                vertical = 10.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        LoadingIndicator(
            modifier = Modifier.size(20.dp),
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
fun StreamingText(
    content: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val cursorTag = "\uFFFC"

    // Material typography already gives us a TextUnit.
    // Placeholder.width/height require TextUnit, NOT Dp.
    val fontSize = MaterialTheme.typography.bodyLarge.fontSize

    Text(
        text = buildAnnotatedString {
            append(content)
            appendInlineContent(cursorTag, " ")
        },
        inlineContent = mapOf(
            cursorTag to InlineTextContent(
                Placeholder(
                    width = 4.sp,
                    height = fontSize,
                    placeholderVerticalAlign =
                        PlaceholderVerticalAlign.TextCenter
                )
            ) {
                BlinkingCursorBar(
                    width = 2.5.dp,
                    height = with(
                        androidx.compose.ui.platform.LocalDensity.current
                    ) {
                        fontSize.toDp()
                    }
                )
            }
        ),
        style = MaterialTheme.typography.bodyLarge,
        color = color,
        modifier = modifier.padding(
            horizontal = 16.dp,
            vertical = 12.dp
        )
    )
}

@Composable
fun MessageBubble(
    message: Message,
    settingsManager: SettingsManager,
    actionsEnabled: Boolean = true,
    activity: LoadingStatus? = null,
    activityTool: String? = null,
    retryIn: Int = 0,
    onRetry: (() -> Unit)? = null,
    onEdit: (String) -> Unit = {}
) {
    val isUser = message.role == "user"

    val alignment =
        if (isUser) Alignment.End else Alignment.Start

    val visuals = bubbleVisuals(settingsManager.bubbleStyle, isUser, message.isError)
    val bubbleColor = visuals.color
    val contentColor = visuals.content
    val shape = visuals.shape

    val clipboardManager =
        LocalClipboardManager.current
    val resources = androidx.compose.ui.platform.LocalResources.current
    val context = LocalContext.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        Row(
            verticalAlignment = Alignment.Bottom
        ) {
            Column(
                horizontalAlignment = alignment
            ) {
                if (
                    !isUser &&
                    settingsManager.showThinking &&
                    message.content.isNotBlank() &&
                    !message.reasoning.isNullOrBlank()
                ) {
                    var showThinking by remember(message.id) {
                        mutableStateOf(false)
                    }

                    Surface(
                        modifier = Modifier
                            .padding(bottom = 6.dp)
                            .animateContentSize(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant
                                .copy(alpha = 0.4f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.widthIn(max = 340.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clickable {
                                        showThinking = !showThinking
                                    }
                                    .padding(
                                        horizontal = 14.dp,
                                        vertical = 10.dp
                                    )
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Notes,
                                    null,
                                    Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )

                                Spacer(Modifier.width(8.dp))

                                Text(
                                    text =
                                        if (showThinking) {
                                            stringResource(R.string.desc_hide_thoughts)
                                        } else {
                                            stringResource(R.string.desc_show_thoughts)
                                        },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                Spacer(Modifier.weight(1f))

                                Icon(
                                    if (showThinking) {
                                        Icons.Rounded.ExpandLess
                                    } else {
                                        Icons.Rounded.ExpandMore
                                    },
                                    contentDescription = null,
                                    Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }

                            AnimatedVisibility(
                                visible = showThinking
                            ) {
                                Text(
                                    text = message.reasoning.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontStyle = FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(
                                        start = 14.dp,
                                        end = 14.dp,
                                        bottom = 14.dp
                                    )
                                )
                            }
                        }
                    }
                }

                if (message.localImageUrl != null) {
                    Surface(
                        modifier = Modifier
                            .padding(bottom = 6.dp)
                            .widthIn(max = 260.dp),
                        shape = MaterialTheme.shapes.large,
                        color = bubbleColor,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant
                                .copy(alpha = 0.5f)
                        )
                    ) {
                        AsyncImage(
                            model = message.localImageUrl,
                            contentDescription = stringResource(R.string.desc_user_image),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium),
                            contentScale = ContentScale.Fit
                        )
                    }
                }

                if (message.content.isNotBlank() || (!isUser && (activity != null || !message.tools.isNullOrEmpty()))) {
                    Surface(
                        color = bubbleColor,
                        contentColor = contentColor,
                        shape = shape,
                        border = visuals.border,
                        tonalElevation = 1.dp,
                        modifier = Modifier.widthIn(max = 340.dp)
                    ) {
                        Column {
                            val content = message.content
                            if (!isUser && activity != null) ReplyActivity(activity,
                                activityTool?.let { stringResource(toolTitleRes(it)) }, retryIn)
                            if (!isUser && !message.tools.isNullOrEmpty()) {
                                ToolRunRow(message.tools, Alignment.Start, settingsManager.showToolOutput)
                            }

                            if (content.isNotBlank()) {
                            if (!isUser && message.isStreaming) {
                                StreamingText(
                                    content = content,
                                    color = contentColor
                                )
                            } else if (!isUser && content.trimStart().startsWith("<svg") && content.trimEnd().endsWith("</svg>")) {
                                ReplySvg(content)
                            } else if (content.contains("```")) {
                                val parts =
                                    content.split("```")

                                parts.forEachIndexed { index, part ->
                                    if (index % 2 == 1) {
                                        val trimmedPart =
                                            part.trim()

                                        val lang =
                                            trimmedPart
                                                .substringBefore("\n")
                                                .trim()

                                        val code =
                                            trimmedPart
                                                .substringAfter("\n", "")
                                                .trim()

                                        if (!isUser && (lang.equals("svg", true) || code.startsWith("<svg")) &&
                                            code.contains("<svg") && code.endsWith("</svg>")) ReplySvg(code)

                                        Surface(
                                            modifier = Modifier
                                                .padding(8.dp)
                                                .fillMaxWidth(),
                                            shape = MaterialTheme.shapes.small,
                                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                            border = BorderStroke(
                                                1.dp,
                                                MaterialTheme.colorScheme.outlineVariant
                                                    .copy(alpha = 0.4f)
                                            )
                                        ) {
                                            Column {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .background(
                                                            MaterialTheme.colorScheme.surfaceContainerHighest
                                                        )
                                                        .padding(
                                                            horizontal = 12.dp,
                                                            vertical = 6.dp
                                                        ),
                                                    horizontalArrangement =
                                                        Arrangement.SpaceBetween,
                                                    verticalAlignment =
                                                        Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text =
                                                            if (
                                                                lang.isNotEmpty() &&
                                                                !lang.contains(" ")
                                                            ) {
                                                                lang.uppercase()
                                                            } else {
                                                                stringResource(
                                                                    R.string.label_code_block
                                                                ).uppercase()
                                                            },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )

                                                    IconButton(
                                                        onClick = {
                                                            clipboardManager.setText(
                                                                AnnotatedString(
                                                                    code
                                                                )
                                                            )
                                                            android.widget.Toast.makeText(
                                                                context,
                                                                resources.getString(R.string.action_copied),
                                                                android.widget.Toast.LENGTH_SHORT
                                                            ).show()
                                                        },
                                                        modifier = Modifier.size(48.dp),
                                                        shapes = ExpressiveIconButtonShapes
                                                    ) {
                                                        Icon(
                                                            Icons.Rounded.ContentCopy,
                                                            contentDescription = stringResource(R.string.desc_copy_code),
                                                            Modifier.size(18.dp),
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }

                                                Markdown(
                                                    content = "```$part```",
                                                    modifier = Modifier.padding(
                                                        horizontal = 12.dp,
                                                        vertical = 8.dp
                                                    ),
                                                    colors = markdownColor(
                                                        text = MaterialTheme.colorScheme.onSurface,
                                                        codeBackground = Color.Transparent
                                                    ),
                                                    typography = markdownTypography(
                                                        text = MaterialTheme.typography.bodyMedium
                                                    ),
                                                    imageTransformer =
                                                        Coil2ImageTransformerImpl
                                                )
                                            }
                                        }
                                    } else if (part.isNotBlank()) {
                                        Markdown(
                                            content = if (isUser) part else remember(part) { ReplyImages.displayText(part, java.io.File(context.filesDir, ToolFiles.DIR)) },
                                            modifier = Modifier.padding(
                                                horizontal = 14.dp,
                                                vertical = 8.dp
                                            ),
                                            colors = markdownColor(
                                                text = contentColor
                                            ),
                                            typography = markdownTypography(
                                                text = MaterialTheme.typography.bodyLarge
                                            ),
                                            imageTransformer =
                                                Coil2ImageTransformerImpl
                                        )
                                    }
                                }
                            } else {
                                Markdown(
                                    content = if (isUser) content else remember(content) { ReplyImages.displayText(content, java.io.File(context.filesDir, ToolFiles.DIR)) },
                                    modifier = Modifier.padding(
                                        horizontal = 14.dp,
                                        vertical = 10.dp
                                    ),
                                    colors = markdownColor(
                                        text = contentColor
                                    ),
                                    typography = markdownTypography(
                                        text = MaterialTheme.typography.bodyLarge
                                    ),
                                    imageTransformer =
                                        Coil2ImageTransformerImpl
                                )
                            }

                            }
                            if (content.isNotBlank() && activity == null) {
                            val resources = androidx.compose.ui.platform.LocalResources.current
                            val context = LocalContext.current
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        horizontal = 4.dp,
                                        vertical = 0.dp
                                    ),
                                horizontalArrangement = if (isUser) Arrangement.Start else Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // 1. Copy Action
                                IconButton(
                                    onClick = {
                                        clipboardManager.setText(
                                            AnnotatedString(message.content)
                                        )
                                        android.widget.Toast.makeText(
                                            context,
                                            resources.getString(R.string.action_copied),
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    modifier = Modifier.size(48.dp),
                                    shapes = ExpressiveIconButtonShapes
                                ) {
                                    Icon(
                                        Icons.Rounded.ContentCopy,
                                        contentDescription = stringResource(R.string.desc_action_copy),
                                        modifier = Modifier.size(17.dp),
                                        tint = LocalContentColor.current.copy(alpha = 0.8f)
                                    )
                                }

                                // 2. Share Action
                                IconButton(
                                    onClick = {
                                        val sendIntent = Intent().apply {
                                            action = Intent.ACTION_SEND
                                            putExtra(Intent.EXTRA_TEXT, message.content)
                                            type = "text/plain"
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, null))
                                    },
                                    modifier = Modifier.size(48.dp),
                                    shapes = ExpressiveIconButtonShapes
                                ) {
                                    Icon(
                                        Icons.Rounded.Share,
                                        contentDescription = stringResource(R.string.desc_action_share),
                                        modifier = Modifier.size(17.dp),
                                        tint = LocalContentColor.current.copy(alpha = 0.8f)
                                    )
                                }

                                if (!isUser && onRetry != null) {
                                    // 3. Retry / Regenerate Action for AI Responses
                                    IconButton(
                                        onClick = onRetry,
                                        enabled = actionsEnabled,
                                        modifier = Modifier.size(48.dp),
                                        shapes = ExpressiveIconButtonShapes
                                    ) {
                                        Icon(
                                            Icons.Rounded.Refresh,
                                            contentDescription = stringResource(R.string.desc_action_retry),
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                        )
                                    }
                                } else if (isUser) {
                                    // 4. Edit Action for User Messages
                                    IconButton(
                                        onClick = { onEdit(message.content) },
                                        enabled = actionsEnabled,
                                        modifier = Modifier.size(48.dp),
                                        shapes = ExpressiveIconButtonShapes
                                    ) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = stringResource(R.string.desc_action_edit),
                                            modifier = Modifier.size(17.dp),
                                            tint = LocalContentColor.current.copy(alpha = 0.8f)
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

/** Icon shown on the pill for each tool the assistant can run. */
private fun toolIcon(name: String) = when (name) {
    "read" -> Icons.Rounded.Description
    "write" -> Icons.Rounded.Save
    "list" -> Icons.AutoMirrored.Rounded.FormatListBulleted
    "delete" -> Icons.Rounded.DeleteOutline
    "search" -> Icons.Rounded.Search
    "memory" -> Icons.AutoMirrored.Rounded.Notes
    "compact" -> Icons.Rounded.Compress
    "websearch" -> Icons.Rounded.Public
    "time" -> Icons.Rounded.Schedule
    "shell", "exec" -> Icons.Rounded.Terminal
    else -> Icons.Rounded.Build
}

internal fun toolTitleRes(name: String): Int = when (name) {
    "mcp_list" -> R.string.mcp_list
    "mcp_call" -> R.string.mcp_call
    "read" -> R.string.tool_title_read
    "cat" -> R.string.tool_title_cat
    "write" -> R.string.tool_title_write
    "append" -> R.string.tool_title_append
    "edit" -> R.string.tool_title_edit
    "replace" -> R.string.tool_title_replace
    "list" -> R.string.tool_title_list
    "search" -> R.string.tool_title_search
    "find" -> R.string.tool_title_find
    "stat" -> R.string.tool_title_stat
    "tail" -> R.string.tool_title_tail
    "delete" -> R.string.tool_title_delete
    "mkdir" -> R.string.tool_title_mkdir
    "move" -> R.string.tool_title_move
    "copy" -> R.string.tool_title_copy
    "download" -> R.string.tool_title_download
    "fetch" -> R.string.tool_title_fetch
    "upload" -> R.string.tool_title_upload
    "open" -> R.string.tool_title_open
    "storage" -> R.string.tool_title_storage
    "memory" -> R.string.tool_title_memory
    "compact" -> R.string.tool_title_compact
    "websearch" -> R.string.tool_title_websearch
    "time" -> R.string.tool_title_time
    "shell" -> R.string.tool_title_shell
    "exec" -> R.string.tool_title_exec
    else -> R.string.label_tool_result
}

/**
 * The tools a reply used, as pills above its bubble. Tool activity is shown
 * rather than hidden: running on the device is the whole point of it.
 */
@Composable
fun ToolRunRow(tools: List<ToolRun>, alignment: Alignment.Horizontal, showOutput: Boolean = true) {
    var expandedIndex by remember { mutableStateOf(-1) }
    var copiedIndex by remember { mutableStateOf(-1) }
    val resources = androidx.compose.ui.platform.LocalResources.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
        horizontalAlignment = alignment,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        tools.forEachIndexed { index, tool ->
            val expanded = showOutput && expandedIndex == index
            val running = tool.state == "running"
            val queued = tool.state == "queued"
            val cancelled = tool.state == "cancelled"
            val inspectable = showOutput && (!tool.path.isNullOrBlank() || !tool.result.isNullOrBlank())
            val stateLabel = stringResource(if (expanded) R.string.tool_collapse else R.string.tool_expand)
            val statusColor = if (tool.ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, if (tool.ok) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().animateContentSize()
            ) {
                Column {
                    Surface(
                        onClick = { expandedIndex = if (expanded) -1 else index; copiedIndex = -1 },
                        enabled = inspectable,
                        color = Color.Transparent,
                        modifier = Modifier.fillMaxWidth().semantics {
                            if (inspectable) stateDescription = stateLabel
                        }
                    ) {
                        Row(
                            modifier = Modifier.heightIn(min = 48.dp).padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(shape = MaterialTheme.shapes.extraSmall,
                                color = if (tool.ok) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer) {
                                Icon(toolIcon(tool.name), null, Modifier.padding(6.dp).size(18.dp), tint = statusColor)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(stringResource(if (tool.ok && !running && !queued && !cancelled) when (tool.name) {
                                    "list", "find" -> R.string.tool_done_list
                                    "read", "cat", "tail" -> R.string.tool_title_read
                                    "write", "append" -> R.string.tool_done_write
                                    "open" -> R.string.tool_done_open
                                    "edit", "replace" -> R.string.tool_done_edit
                                    "delete" -> R.string.tool_done_delete
                                    "mkdir" -> R.string.tool_done_mkdir
                                    "move" -> R.string.tool_done_move
                                    "copy" -> R.string.tool_done_copy
                                    "download" -> R.string.tool_done_download
                                    else -> toolTitleRes(tool.name)
                                } else toolTitleRes(tool.name)), style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val statusText = stringResource(when {
                                    running -> R.string.tool_status_running
                                    queued -> R.string.tool_status_queued
                                    cancelled -> R.string.tool_status_cancelled
                                    tool.ok -> R.string.tool_status_completed
                                    else -> R.string.tool_status_failed
                                })
                                if (running) ShiningActivityText(statusText)
                                else if (queued || cancelled || !tool.ok) Text(statusText, style = MaterialTheme.typography.labelSmall, color = statusColor)
                            }
                            if (running) LoadingIndicator(Modifier.size(18.dp), color = statusColor)
                            else Icon(when {
                                queued -> Icons.Rounded.Schedule
                                cancelled -> Icons.Rounded.Stop
                                tool.ok -> Icons.Rounded.CheckCircle
                                else -> Icons.Rounded.ErrorOutline
                            }, null, Modifier.size(18.dp), tint = statusColor)
                            if (inspectable) Icon(if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    AnimatedVisibility(visible = expanded) {
                        Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.label_tool_result),
                                    style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                                if (!tool.result.isNullOrBlank()) TextButton(onClick = {
                                    clipboard.setText(AnnotatedString(tool.result))
                                    copiedIndex = index
                                }) {
                                    Icon(if (copiedIndex == index) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                        null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(if (copiedIndex == index) R.string.tool_output_copied else R.string.tool_copy_output))
                                }
                            }
                            Surface(shape = MaterialTheme.shapes.extraSmall, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
                                SelectionContainer {
                                    Text(tool.result?.takeIf { it.isNotBlank() } ?: stringResource(R.string.tool_no_output),
                                        modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)
                                            .verticalScroll(rememberScrollState()).padding(12.dp),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = if (tool.name in setOf("shell", "exec")) FontFamily.Monospace else FontFamily.Default)
                                }
                            }
                            val viewable = remember(tool.path, tool.ok) {
                                tool.ok && tool.path?.let { ToolFiles.resolve(context, it)?.isFile } == true
                            }
                            if (viewable) TextButton(onClick = {
                                context.startActivity(Intent(context, ToolFilesActivity::class.java)
                                    .putExtra(ToolFilesActivity.EXTRA_FILE, tool.path))
                            }) { Text(stringResource(R.string.btn_view_file)) }
                        }
                    }
                }
            }
        }
    }
}

class ChatViewModelFactory(
    private val application: android.app.Application,
    private val settingsManager: SettingsManager
) : androidx.lifecycle.ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : androidx.lifecycle.ViewModel> create(
        modelClass: Class<T>
    ): T {
        return ChatViewModel(
            application,
            settingsManager
        ) as T
    }
}

@Composable
private fun ReplySvg(svg: String) {
    AsyncImage(
        model = remember(svg) { svg.toByteArray(Charsets.UTF_8) },
        contentDescription = stringResource(R.string.desc_reply_image),
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp, max = 320.dp).padding(8.dp)
    )
}
