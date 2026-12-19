@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.android5.ai

import com.android5.ai.ui.theme.ThemeActionButton

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android5.ai.ui.theme.ExpressiveButtonShapes

@Composable
internal fun ChatGptConnectionCard(onConnected: (() -> Unit)? = null) {
    val context = LocalContext.current
    val returnTarget = remember(context) {
        var current = context
        while (current is android.content.ContextWrapper && current !is android.app.Activity) current = current.baseContext
        if (current is SetupActivity) ChatGptBrowserReturn.Target.SETUP else ChatGptBrowserReturn.Target.SETTINGS
    }
    val auth = remember { ChatGptAuth.get(context) }
    val revision by auth.revision.collectAsState()
    val busy by auth.busy.collectAsState()
    val error by auth.error.collectAsState()
    val networkProblem by auth.networkProblem.collectAsState()
    val secureDns by auth.secureDns.collectAsState()
    val stage by auth.stage.collectAsState()
    val profiles = remember(revision) { auth.profiles }
    LaunchedEffect(revision, busy) { if (!busy && auth.usable && SettingsManager(context).selectedProvider == ChatGptOAuth.PROVIDER) onConnected?.invoke() }
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ProviderIcon("OpenAI", Modifier.size(30.dp), null)
                Text(stringResource(R.string.chatgpt_connection_title), style = MaterialTheme.typography.titleLargeEmphasized)
            }
            Text(stringResource(R.string.chatgpt_connection_body), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            profiles.forEachIndexed { index, profile ->
                HorizontalDivider()
                Text(stringResource(R.string.chatgpt_account_label, profile.email.ifBlank { stringResource(R.string.chatgpt_connection_title) }, index + 1),
                    style = MaterialTheme.typography.titleSmall)
                Text(stringResource(when {
                    !profile.connected -> R.string.chatgpt_signed_out
                    !profile.planEnabled -> R.string.chatgpt_plan_permission
                    auth.activeClientId == profile.clientId -> R.string.chatgpt_connected
                    else -> R.string.chatgpt_saved_account
                }), style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(enabled = !busy, onClick = {
                        if (!profile.connected || !profile.planEnabled) auth.signIn(profile.clientId, requestPlanConsent = profile.connected && !profile.planEnabled, returnTo = returnTarget, browserHost = context)
                        else auth.select(profile.clientId)
                    }) { Text(stringResource(if (profile.connected && profile.planEnabled) R.string.chatgpt_use_account else R.string.chatgpt_continue)) }
                    if (profile.connected) TextButton(enabled = !busy, onClick = { auth.signIn(profile.clientId, returnTo = returnTarget, browserHost = context) }) {
                        Text(stringResource(R.string.chatgpt_reconnect))
                    }
                    if (profile.connected) TextButton(enabled = !busy, onClick = { auth.signOut(profile.clientId) }) {
                        Text(stringResource(R.string.chatgpt_sign_out))
                    }
                }
            }
            ThemeActionButton(shapes = ExpressiveButtonShapes, enabled = !busy, onClick = { auth.signIn(returnTo = returnTarget, browserHost = context) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_provider_openai), null, Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(stringResource(if (profiles.isEmpty()) R.string.chatgpt_continue else R.string.chatgpt_add_account))
            }
            if (busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(stringResource(when (stage) {
                    ChatGptAuth.Stage.CHECKING_NETWORK -> R.string.chatgpt_checking_network
                    ChatGptAuth.Stage.VERIFYING -> R.string.chatgpt_verifying
                    ChatGptAuth.Stage.LOADING_MODELS -> R.string.chatgpt_loading_models
                    ChatGptAuth.Stage.SIGNING_OUT -> R.string.chatgpt_signing_out
                    else -> R.string.chatgpt_waiting
                }), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { auth.cancelSignIn() }) { Text(stringResource(android.R.string.cancel)) }
            }
            error?.let { Text(stringResource(R.string.chatgpt_signin_detail, it), color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall) }
            if (networkProblem || secureDns) {
                Row(Modifier.fillMaxWidth().toggleable(value = secureDns, enabled = !busy, role = Role.Switch,
                    onValueChange = auth::setSecureDns).padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.chatgpt_secure_dns), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(R.string.chatgpt_secure_dns_description), style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = secureDns, enabled = !busy, onCheckedChange = null)
                }
            }
            if (networkProblem) OutlinedButton(enabled = !busy, onClick = {
                runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_WIRELESS_SETTINGS)) }
                    .recoverCatching { context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) }
            }) { Text(stringResource(R.string.chatgpt_network_settings)) }
            TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://chatgpt.com/settings/usage"))) } }) {
                Text(stringResource(R.string.chatgpt_manage_access))
            }
        }
    }
}
