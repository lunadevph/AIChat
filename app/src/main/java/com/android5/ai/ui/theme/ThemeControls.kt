@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.android5.ai.ui.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ThemeActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shapes: ButtonShapes = ExpressiveButtonShapes,
    content: @Composable RowScope.() -> Unit
) {
    if (LocalMiuixEnabled.current) {
        NativeMiuixButton(onClick, modifier, enabled, true, content)
    } else {
        Button(onClick = onClick, modifier = modifier, enabled = enabled, shapes = shapes, content = content)
    }
}

@Composable
internal fun ThemeTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shapes: ButtonShapes = ExpressiveButtonShapes,
    content: @Composable RowScope.() -> Unit
) {
    if (LocalMiuixEnabled.current) {
        NativeMiuixButton(onClick, modifier, enabled, false, content)
    } else {
        FilledTonalButton(onClick = onClick, modifier = modifier, enabled = enabled, shapes = shapes, content = content)
    }
}

@Composable
private fun NativeMiuixButton(
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    primary: Boolean,
    content: @Composable RowScope.() -> Unit
) {
    val c = MiuixTheme.colorScheme
    val color = if (primary) {
        if (enabled) c.onPrimary else c.disabledOnPrimaryButton
    } else {
        if (enabled) c.onSecondaryVariant else c.disabledOnSecondaryVariant
    }
    MiuixButton(
        onClick = onClick, modifier = modifier, enabled = enabled,
        minHeight = 48.dp, cornerRadius = 16.dp,
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 9.dp),
        colors = if (primary) MiuixButtonDefaults.buttonColorsPrimary() else MiuixButtonDefaults.buttonColors()
    ) {
        val row = this
        CompositionLocalProvider(LocalContentColor provides color) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) { row.content() }
        }
    }
}

@Composable
internal fun ThemeSearchField(
    value: String, onValueChange: (String) -> Unit, placeholder: String,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null
) {
    if (LocalMiuixEnabled.current) {
        MiuixTextField(
            value = value, onValueChange = onValueChange, modifier = modifier,
            label = placeholder, useLabelAsPlaceholder = true, singleLine = true,
            insideMargin = DpSize(14.dp, 12.dp),
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            leadingIcon = leadingIcon, trailingIcon = trailingIcon
        )
    } else {
        OutlinedTextField(
            value = value, onValueChange = onValueChange, modifier = modifier,
            placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) }, singleLine = true, shape = shape,
            leadingIcon = leadingIcon, trailingIcon = trailingIcon
        )
    }
}

/** Native Miuix icon controls, with the same accessible minimum as Material. */
@Composable
internal fun ThemeIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    if (LocalMiuixEnabled.current) {
        MiuixIconButton(onClick = onClick, modifier = modifier, enabled = enabled,
            minHeight = 48.dp, minWidth = 48.dp, cornerRadius = 14.dp, content = content)
    } else {
        IconButton(onClick = onClick, modifier = modifier, enabled = enabled,
            shapes = ExpressiveIconButtonShapes, content = content)
    }
}
