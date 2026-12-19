package com.android5.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android5.ai.ui.theme.LocalMiuixEnabled
import top.yukonga.miuix.kmp.basic.Surface as MiuixSurface
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.G2RoundedCornerShape

/** Separate the 48dp touch target from the smaller visible selector. */
@Composable
internal fun CompactModelSelector(
    modelName: String,
    provider: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val native = LocalMiuixEnabled.current
    Box(
        modifier = modifier.heightIn(min = 48.dp).testTag("model-selector")
            .semantics { contentDescription = description }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        val body = @Composable {
            Row(
                Modifier.heightIn(min = 32.dp).padding(horizontal = 6.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProviderIcon(provider = provider, contentDescription = null, modifier = Modifier.size(18.dp))
                if (native) {
                    MiuixText(modelName, modifier = Modifier.widthIn(max = 88.dp),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MiuixTheme.textStyles.footnote1, fontWeight = FontWeight.Medium)
                } else {
                    Text(modelName, modifier = Modifier.widthIn(max = 88.dp),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
                }
                Icon(Icons.Rounded.KeyboardArrowDown, null, Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (native) {
            MiuixSurface(
                modifier = Modifier.testTag("model-selector-pill"),
                shape = G2RoundedCornerShape(12.dp),
                color = MiuixTheme.colorScheme.secondaryContainer,
                contentColor = MiuixTheme.colorScheme.onSurface,
                content = body
            )
        } else {
            Surface(
                modifier = Modifier.testTag("model-selector-pill"),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f)),
                content = body
            )
        }
    }
}
