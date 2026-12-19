package com.android5.ai

import com.android5.ai.ui.theme.LocalMiuixEnabled
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
internal fun ExpressivePageHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    isError: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    if (LocalMiuixEnabled.current) {
        MiuixCard(
            modifier = modifier.fillMaxWidth(), cornerRadius = 22.dp,
            insideMargin = PaddingValues(20.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(32.dp),
                tint = if (isError) colors.error else colors.primary)
            Spacer(Modifier.height(12.dp))
            MiuixText(title, style = MiuixTheme.textStyles.title1,
                fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(6.dp))
            MiuixText(subtitle, style = MiuixTheme.textStyles.body2,
                color = colors.onSurfaceVariant)
        }
        return
    }
    Surface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp, bottomStart = 24.dp, bottomEnd = 40.dp),
        color = if (isError) colors.errorContainer else colors.primaryContainer,
        contentColor = if (isError) colors.onErrorContainer else colors.onPrimaryContainer
    ) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 32.dp, bottomStart = 32.dp, bottomEnd = 18.dp),
                color = if (isError) colors.error else colors.primary,
                contentColor = if (isError) colors.onError else colors.onPrimary
            ) {
                Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(28.dp))
                }
            }
            Text(title, style = MaterialTheme.typography.headlineMediumEmphasized,
                modifier = Modifier.semantics { heading() })
            Text(subtitle, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
