package com.android5.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.android5.ai.ui.theme.ExpressiveSheetShape
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.BasicComponent as MiuixBasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults as MiuixComponentDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider as MiuixDivider
import top.yukonga.miuix.kmp.basic.SmallTitle as MiuixSmallTitle
import top.yukonga.miuix.kmp.basic.TabRowWithContour as MiuixTabRow
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.android5.ai.ui.theme.LocalMiuixEnabled

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppearanceSheet(settingsManager: SettingsManager, onDismiss: () -> Unit) {
    val theme = settingsManager.themeMode
    val style = settingsManager.bubbleStyle
    val isMiuix = AppearanceOptions.isMiuix(theme)
    val options = if (isMiuix) listOf(
        Triple("miuix", R.string.theme_miuix_system, Color(0xFF3482FF)),
        Triple("miuix_light", R.string.theme_light, Color(0xFFF7F7F7)),
        Triple("miuix_dark", R.string.theme_dark, Color(0xFF121212))
    ) else listOf(
        Triple("dynamic", R.string.theme_dynamic, MaterialTheme.colorScheme.primary),
        Triple("light", R.string.theme_light, Color(0xFFE3E8F4)),
        Triple("dark", R.string.theme_dark, Color(0xFF252733)),
        Triple("amoled", R.string.theme_amoled, Color.Black),
        Triple("midnight", R.string.theme_midnight, Color(0xFFB9A5FF)),
        Triple("ocean", R.string.theme_ocean, Color(0xFF71CBF4)),
        Triple("forest", R.string.theme_forest, Color(0xFF8EC79B)),
        Triple("sunset", R.string.theme_sunset, Color(0xFFE59A8E))
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (isMiuix) MiuixTheme.colorScheme.background else MaterialTheme.colorScheme.surfaceContainerLow,
        shape = ExpressiveSheetShape
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = if (maxWidth >= 400.dp && androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.3f) 2 else 1
            LazyColumn(
                Modifier.fillMaxWidth().heightIn(max = 760.dp).testTag("appearance-options"),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    if (isMiuix) {
                        MiuixText(stringResource(R.string.settings_appearance_title), style = MiuixTheme.textStyles.title1)
                        Spacer(Modifier.height(6.dp))
                        MiuixText(stringResource(R.string.appearance_intro), style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceSecondary)
                    } else {
                        Text(stringResource(R.string.settings_appearance_title), style = MaterialTheme.typography.headlineMediumEmphasized)
                        Text(stringResource(R.string.appearance_intro), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                item {
                    AppearanceSectionTitle(stringResource(R.string.appearance_design_system))
                    Spacer(Modifier.height(8.dp))
                    ThemeFamilyTile(
                        title = stringResource(R.string.theme_material_expressive),
                        description = stringResource(R.string.theme_material_description),
                        color = Color(0xFF8E77CB), chosen = !isMiuix,
                        tag = "theme-family-material", onClick = {
                            if (isMiuix) settingsManager.themeMode = "dynamic"
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    ThemeFamilyTile(
                        title = stringResource(R.string.theme_miuix),
                        description = stringResource(R.string.theme_miuix_description),
                        color = Color(0xFF3482FF), chosen = isMiuix,
                        tag = "theme-family-miuix", onClick = {
                            if (!isMiuix) settingsManager.themeMode = "miuix"
                        }
                    )
                }
                item {
                    AppearanceSectionTitle(stringResource(R.string.appearance_colors))
                }
                if (isMiuix) {
                    item {
                        MiuixCard(modifier = Modifier.fillMaxWidth()) {
                            options.forEachIndexed { index, (key, label, color) ->
                                if (index != 0) MiuixDivider(Modifier.padding(start = 48.dp, end = 16.dp))
                                val chosen = theme == key
                                MiuixBasicComponent(
                                    title = stringResource(label),
                                    modifier = Modifier.testTag("theme-mode-$key")
                                        .semantics { role = Role.RadioButton; selected = chosen },
                                    titleColor = MiuixComponentDefaults.titleColor(
                                        if (chosen) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface),
                                    leftAction = { Box(Modifier.size(24.dp).background(color, CircleShape)) },
                                    rightActions = { SelectionIndicator(chosen, size = 20.dp) },
                                    onClick = { settingsManager.themeMode = key }
                                )
                            }
                        }
                    }
                } else {
                options.chunked(columns).forEach { row ->
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { (key, label, color) ->
                                val chosen = theme == key
                                Surface(
                                    onClick = { settingsManager.themeMode = key },
                                    modifier = Modifier.weight(1f).testTag("theme-mode-$key")
                                        .semantics { role = Role.RadioButton; selected = chosen },
                                    shape = MaterialTheme.shapes.medium,
                                    color = if (chosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(if (chosen) 2.dp else 1.dp, if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(Modifier.heightIn(min = 62.dp).padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Box(Modifier.size(24.dp).background(color, CircleShape))
                                        Text(stringResource(label), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                                        if (chosen) SelectionIndicator(true, size = 18.dp)
                                    }
                                }
                            }
                            if (row.size < columns) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                }
                item {
                    AppearanceSectionTitle(stringResource(R.string.bubble_style_title))
                    val bubbleOptions = listOf("outlined" to R.string.bubble_outlined, "filled" to R.string.bubble_filled,
                        "tonal" to R.string.bubble_tonal, "classic" to R.string.bubble_classic)
                    if (isMiuix) {
                        MiuixTabRow(tabs = bubbleOptions.map { stringResource(it.second) },
                            selectedTabIndex = bubbleOptions.indexOfFirst { it.first == style }.coerceAtLeast(0),
                            height = 48.dp, minWidth = 80.dp,
                            onTabSelected = { settingsManager.bubbleStyle = bubbleOptions[it].first })
                    } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        bubbleOptions.forEach { (key, label) ->
                            FilterChip(selected = style == key, onClick = { settingsManager.bubbleStyle = key },
                                label = { Text(stringResource(label)) })
                        }
                    }
                    }
                }
                item {
                    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            val user = bubbleVisuals(style, true)
                            Surface(Modifier.align(Alignment.End).widthIn(max = 230.dp), shape = user.shape,
                                color = user.color, contentColor = user.content, border = user.border) {
                                Text(stringResource(R.string.bubble_preview_user), Modifier.padding(14.dp))
                            }
                            val assistant = bubbleVisuals(style, false)
                            Surface(Modifier.align(Alignment.Start).widthIn(max = 250.dp), shape = assistant.shape,
                                color = assistant.color, contentColor = assistant.content, border = assistant.border) {
                                Text(stringResource(R.string.bubble_preview_assistant), Modifier.padding(14.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeFamilyTile(title: String, description: String, color: Color, chosen: Boolean,
                            tag: String, onClick: () -> Unit) {
    if (LocalMiuixEnabled.current) {
        MiuixCard(modifier = Modifier.fillMaxWidth()) {
            MiuixBasicComponent(
                title = title, summary = description,
                modifier = Modifier.testTag(tag).semantics { role = Role.RadioButton; selected = chosen },
                titleColor = MiuixComponentDefaults.titleColor(
                    if (chosen) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface),
                leftAction = { Box(Modifier.size(28.dp).background(color, MaterialTheme.shapes.small)) },
                rightActions = { SelectionIndicator(chosen, size = 20.dp) },
                onClick = onClick
            )
        }
        return
    }
    Surface(onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag(tag).semantics { role = Role.RadioButton; selected = chosen },
        shape = MaterialTheme.shapes.large,
        color = if (chosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(if (chosen) 2.dp else 1.dp,
            if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(38.dp).background(color, MaterialTheme.shapes.medium))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
                Text(description, style = MaterialTheme.typography.bodySmall)
            }
            if (chosen) SelectionIndicator(true, size = 20.dp)
        }
    }
}

@Composable
private fun AppearanceSectionTitle(title: String) {
    if (LocalMiuixEnabled.current) {
        MiuixSmallTitle(title, insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp))
    } else {
        Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
    }
}
