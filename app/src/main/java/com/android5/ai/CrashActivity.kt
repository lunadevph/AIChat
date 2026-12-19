package com.android5.ai

import com.android5.ai.ui.theme.ThemeActionButton
import com.android5.ai.ui.theme.ThemeTonalButton

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android5.ai.ui.theme.AIChatTheme
import com.android5.ai.ui.theme.ExpressiveButtonShapes
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import kotlin.system.exitProcess

private const val EXTRA_STACK_TRACE = "stack_trace"
private const val EXTRA_MESSAGE = "message"

class CrashActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setTheme(SettingsManager(this).activityThemeStyle())

        val stackTrace = intent.getStringExtra(EXTRA_STACK_TRACE) ?: "Unknown error"
        val message = intent.getStringExtra(EXTRA_MESSAGE)

        setContent {
            val settingsManager = SettingsManager(this)
            val clipboard = LocalClipboardManager.current
            AIChatTheme(themeMode = settingsManager.themeMode) {
                CrashScreen(
                    message = message,
                    stackTrace = stackTrace,
                    onCopy = {
                        clipboard.setText(AnnotatedString(stackTrace))
                    },
                    onRestart = {
                        val intent = Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        }
                        startActivity(intent)
                        finish()
                    }
                )
            }
        }
    }

    companion object {
        const val CRASH_DIR = "crashes"
        const val CRASH_FILE = "last_crash.txt"

        fun buildStackTrace(throwable: Throwable): String {
            val sw = StringWriter()
            val pw = PrintWriter(sw)
            throwable.printStackTrace(pw)
            val cause = throwable.cause
            if (cause != null) {
                pw.println()
                pw.println("Caused by:")
                cause.printStackTrace(pw)
            }
            pw.flush()
            return sw.toString()
        }

        fun saveCrash(context: android.content.Context, stackTrace: String, message: String?) {
            try {
                val dir = File(context.filesDir, CRASH_DIR)
                dir.mkdirs()
                val file = File(dir, CRASH_FILE)
                file.writeText(
                    buildString {
                        appendLine("=== AI Chat Crash Report ===")
                        appendLine("Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                        appendLine("Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
                        appendLine("Android: ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})")
                        appendLine("Time: ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date())}")
                        appendLine()
                        if (message != null) {
                            appendLine("Message: $message")
                            appendLine()
                        }
                        append(stackTrace)
                    }
                )
            } catch (_: Exception) {
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CrashScreen(
    message: String?,
    stackTrace: String,
    onCopy: () -> Unit,
    onRestart: () -> Unit
) {
    val error = MaterialTheme.colorScheme.error

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = 680.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ExpressivePageHeader(
                stringResource(R.string.crash_title),
                message?.takeIf { it.isNotBlank() } ?: stringResource(R.string.crash_default_message),
                Icons.Rounded.BugReport,
                isError = true
            )

            ThemeActionButton(
                onClick = onRestart,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shapes = ExpressiveButtonShapes
            ) {
                Icon(Icons.Rounded.Refresh, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.crash_restart), style = MaterialTheme.typography.titleMediumEmphasized)
            }
            ThemeTonalButton(
                onClick = onCopy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shapes = ExpressiveButtonShapes
            ) {
                Icon(Icons.Rounded.ContentCopy, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.crash_copy))
            }

            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 360.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            Modifier.size(16.dp),
                            tint = error
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.crash_stack_trace),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    SelectionContainer {
                        Text(
                            text = stackTrace,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}