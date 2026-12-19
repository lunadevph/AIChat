package com.android5.ai

import com.android5.ai.ui.theme.ThemeSearchField
import com.android5.ai.ui.theme.LocalMiuixEnabled
import com.android5.ai.ui.theme.ThemeIconButton
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.BasicComponent as MiuixBasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults as MiuixComponentDefaults
import top.yukonga.miuix.kmp.basic.TabRowWithContour as MiuixTabRow
import top.yukonga.miuix.kmp.extra.SuperDropdown as MiuixSuperDropdown
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android5.ai.ui.theme.ExpressiveIconButtonShapes

/**
 * The model picker.
 *
 * Its shape follows the update screen — hero mark, title, a pill stating what is
 * currently chosen — over a deliberately dense list: one line for the model and
 * one for its description, so more of the catalogue fits on screen at once.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ModelPickerSheet(
    settingsManager: SettingsManager,
    models: List<ModelInfo>,
    onSelect: (String) -> Unit,
    onProviderChange: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    var visionOnly by remember { mutableStateOf(false) }
    var favoriteOnly by remember { mutableStateOf(false) }
    var favorites by remember { mutableStateOf(settingsManager.favoriteModels) }
    val provider = settingsManager.selectedProvider
    val native = LocalMiuixEnabled.current
    var searchQuery by remember { mutableStateOf("") }
    var providerExpanded by remember { mutableStateOf(false) }

    val currentModelId = settingsManager.selectedModel
    val currentModel = models.find { it.id == currentModelId }
    val customProviders = settingsManager.customProviders

    val filteredModels = models.filter { model ->
        val matchesSearch =
            model.name?.contains(searchQuery, ignoreCase = true) == true ||
                model.displayName.contains(searchQuery, ignoreCase = true) ||
                model.id.contains(searchQuery, ignoreCase = true) ||
                model.description?.contains(searchQuery, ignoreCase = true) == true

        val matchesVision = !visionOnly || model.capabilities.contains("vision")

        matchesSearch && matchesVision &&
            (!favoriteOnly || ModelFavorites.key(provider, model.id) in favorites)
    }.sortedByDescending { ModelFavorites.key(provider, it.id) in favorites }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (native) MiuixTheme.colorScheme.background else MaterialTheme.colorScheme.surfaceContainerLow,
        shape = com.android5.ai.ui.theme.ExpressiveSheetShape
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(bottom = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (native) {
                    MiuixText(stringResource(R.string.menu_change_model),
                        modifier = Modifier.fillMaxWidth(), style = MiuixTheme.textStyles.title2,
                        fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    MiuixText(currentModel?.displayName ?: stringResource(R.string.label_select_model),
                        modifier = Modifier.fillMaxWidth(), style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceSecondary, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                } else {
                Surface(
                    modifier = Modifier.size(58.dp),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.primaryContainer
                        .copy(alpha = 0.8f),
                    tonalElevation = 2.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        ProviderIcon(
                            provider = settingsManager.selectedProvider,
                            contentDescription = null,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    stringResource(R.string.menu_change_model),
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(6.dp))

                // What is in use right now, in the same pill the update screen uses
                // for the running version.
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                ) {
                    Text(
                        text = currentModel?.displayName
                            ?: stringResource(R.string.label_select_model),
                        modifier = Modifier.padding(
                            horizontal = 14.dp,
                            vertical = 5.dp
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                }
                Spacer(Modifier.height(14.dp))

                // Provider selector, so switching providers does not require a trip
                // to Settings. Changing it re-fetches the catalog.
                if (native) {
                    val providers = Providers.all(customProviders)
                    val selectedIndex = providers.indexOfFirst { it.name == provider }.coerceAtLeast(0)
                    MiuixCard(modifier = Modifier.fillMaxWidth()) {
                        MiuixSuperDropdown(
                            title = stringResource(R.string.label_provider),
                            items = providers.map { it.name }, selectedIndex = selectedIndex,
                            maxHeight = 340.dp, onSelectedIndexChange = { index ->
                                val next = providers[index].name
                                if (next != provider) {
                                    settingsManager.selectedProvider = next
                                    onProviderChange(next)
                                }
                            }
                        )
                    }
                } else {
                Text(
                    stringResource(R.string.label_provider),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                )
                androidx.compose.foundation.lazy.LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(Providers.all(customProviders)) { info ->
                        FilterChip(
                            selected = info.name == settingsManager.selectedProvider,
                            onClick = {
                                if (info.name != settingsManager.selectedProvider) {
                                    settingsManager.selectedProvider = info.name
                                    onProviderChange(info.name)
                                }
                            },
                            label = { Text(info.name) },
                            leadingIcon = {
                                ProviderIcon(
                                    provider = info.name,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            shape = MaterialTheme.shapes.extraSmall
                        )
                    }
                }

                }
                Spacer(Modifier.height(14.dp))

                ThemeSearchField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = stringResource(R.string.placeholder_search_models),
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                shapes = ExpressiveIconButtonShapes
                            ) {
                                Icon(
                                    Icons.Rounded.Clear,
                                    contentDescription = stringResource(R.string.btn_clear_text),
                                    Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    shape = MaterialTheme.shapes.medium
                )

                Spacer(Modifier.height(8.dp))

                if (native) {
                    MiuixTabRow(
                        tabs = listOf(stringResource(R.string.label_all_models),
                            stringResource(R.string.label_vision), stringResource(R.string.model_favorites)),
                        selectedTabIndex = when { favoriteOnly -> 2; visionOnly -> 1; else -> 0 },
                        modifier = Modifier.fillMaxWidth(),
                        height = 48.dp, minWidth = 72.dp,
                        onTabSelected = { index -> visionOnly = index == 1; favoriteOnly = index == 2 }
                    )
                    Spacer(Modifier.height(8.dp))
                } else {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = !visionOnly && !favoriteOnly,
                        onClick = { visionOnly = false; favoriteOnly = false },
                        label = {
                            Text(
                                stringResource(R.string.label_all_models),
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        leadingIcon = if (!visionOnly && !favoriteOnly) {
                            {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = null,
                                    Modifier.size(16.dp)
                                )
                            }
                        } else {
                            null
                        },
                        shape = MaterialTheme.shapes.extraSmall
                    )

                    FilterChip(
                        selected = visionOnly,
                        onClick = { visionOnly = true },
                        label = {
                            Text(
                                stringResource(R.string.label_vision),
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        leadingIcon = if (visionOnly) {
                            {
                                Icon(
                                    Icons.Rounded.Visibility,
                                    contentDescription = null,
                                    Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        shape = MaterialTheme.shapes.extraSmall
                    )

                    FilterChip(
                        selected = favoriteOnly,
                        onClick = { favoriteOnly = !favoriteOnly },
                        label = { Text(stringResource(R.string.model_favorites)) },
                        shape = MaterialTheme.shapes.extraSmall
                    )
                }
                }
                Text(
                        text = pluralStringResource(
                            R.plurals.label_model_count,
                            filteredModels.size,
                            filteredModels.size
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
            }

            Spacer(Modifier.height(8.dp))

            if (filteredModels.isEmpty()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        Icons.Rounded.SearchOff,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        stringResource(R.string.empty_models_found),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp)
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(bottom = 20.dp)
                ) {
                    items(filteredModels, key = { it.id }) { model ->
                        val selected = model.id == currentModelId
                        val favorite = ModelFavorites.key(provider, model.id) in favorites

                        if (native) {
                            val summary = model.description?.removePrefix("models/")?.takeIf { it.isNotBlank() }
                                ?: model.cleanId.takeIf { !model.id.equals(model.displayName, ignoreCase = true) }
                            MiuixCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                                MiuixBasicComponent(
                                    title = model.displayName,
                                    summary = listOfNotNull(summary, stringResource(R.string.label_vision)
                                        .takeIf { model.capabilities.contains("vision") }).joinToString(" · ").ifBlank { null },
                                    titleColor = MiuixComponentDefaults.titleColor(
                                        color = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface),
                                    modifier = Modifier.semantics {
                                        role = Role.RadioButton; this.selected = selected
                                    },
                                    onClick = { onSelect(model.id) },
                                    rightActions = {
                                        SelectionIndicator(selected, size = 20.dp)
                                        ThemeIconButton(onClick = {
                                            favorites = ModelFavorites.toggle(favorites, provider, model.id)
                                            settingsManager.favoriteModels = favorites
                                        }) {
                                            Icon(if (favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                                stringResource(if (favorite) R.string.model_remove_favorite else R.string.model_add_favorite),
                                                tint = if (favorite) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceSecondary)
                                        }
                                    }
                                )
                            }
                        } else {
                        Surface(
                            onClick = { onSelect(model.id) },
                            shape = MaterialTheme.shapes.medium,
                            color =
                                if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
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
                                            .copy(alpha = 0.35f)
                                    )
                                },
                            tonalElevation = if (selected) 2.dp else 0.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics {
                                    this.role = Role.RadioButton
                                    this.selected = selected
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            model.displayName,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                            style = MaterialTheme.typography.titleMediumEmphasized,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )

                                        if (model.capabilities.contains("vision")) {
                                            Spacer(Modifier.width(6.dp))

                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                                    .copy(alpha = 0.8f)
                                            ) {
                                                Text(
                                                    stringResource(R.string.label_vision),
                                                    modifier = Modifier.padding(
                                                        horizontal = 6.dp,
                                                        vertical = 1.dp
                                                    ),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                        }
                                    }

                                    // One secondary line: the description when the
                                    // provider gives one, otherwise the raw id.
                                    val cleanDesc = model.description?.removePrefix("models/")
                                    val secondary = when {
                                        !cleanDesc.isNullOrBlank() -> cleanDesc
                                        !model.id.equals(model.displayName, ignoreCase = true) ->
                                            model.cleanId
                                        else -> null
                                    }

                                    if (secondary != null) {
                                        Text(
                                            secondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Spacer(Modifier.width(10.dp))

                                SelectionIndicator(selected, size = 20.dp)
                                IconButton(onClick = {
                                    favorites = ModelFavorites.toggle(favorites, provider, model.id)
                                    settingsManager.favoriteModels = favorites
                                }) {
                                    Icon(
                                        if (favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                        stringResource(if (favorite) R.string.model_remove_favorite else R.string.model_add_favorite),
                                        tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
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
