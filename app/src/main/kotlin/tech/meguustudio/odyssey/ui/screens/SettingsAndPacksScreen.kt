package tech.meguustudio.odyssey.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tech.meguustudio.odyssey.R
import tech.meguustudio.odyssey.data.InstalledPackRecord
import tech.meguustudio.odyssey.engine.pack.PackManifest
import tech.meguustudio.odyssey.engine.pack.PackType
import tech.meguustudio.odyssey.ui.theme.GrimoireTypeTokens
import tech.meguustudio.odyssey.ui.theme.LocalGrimoireColors
import tech.meguustudio.odyssey.ui.theme.OdysseyThemePreference

data class PackBannerMessage(
    val text: String,
    val isError: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsAndPacksScreen(
    appVersionName: String,
    themePreference: OdysseyThemePreference,
    coreManifest: PackManifest,
    coreEntryCount: Int,
    installedPacks: List<InstalledPackRecord>,
    isImporting: Boolean,
    bannerMessage: PackBannerMessage?,
    onBack: () -> Unit,
    onSelectTheme: (OdysseyThemePreference) -> Unit,
    onImportPackClick: () -> Unit,
    onTogglePack: (String, Boolean) -> Unit,
    onRemovePack: (String) -> Unit,
    onDismissBanner: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val uriHandler = LocalUriHandler.current
    var inspectingPack by remember { mutableStateOf<InstalledPackRecord?>(null) }
    var pendingRemovePack by remember { mutableStateOf<InstalledPackRecord?>(null) }

    Scaffold(
        containerColor = colors.inkBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.parchmentSurface,
                    titleContentColor = colors.parchmentText,
                    navigationIconContentColor = colors.parchmentText,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 20.dp, bottom = 36.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.settings_appearance),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.parchmentText,
                )
                Spacer(Modifier.height(12.dp))
                ThemeSegmentedControl(
                    selected = themePreference,
                    onSelect = onSelectTheme,
                )
                Spacer(Modifier.height(28.dp))
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.packs_section_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.parchmentText,
                    )
                }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onImportPackClick,
                    enabled = !isImporting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.borderSubtle),
                ) {
                    if (isImporting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = colors.brassGold,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.packs_importing),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.parchmentText,
                        )
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_pack_import),
                            contentDescription = null,
                            tint = colors.brassGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.packs_import_button),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.parchmentText,
                        )
                    }
                }
            }

            bannerMessage?.let { msg ->
                item {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = if (msg.isError) colors.crimsonTint else colors.emeraldTint,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (msg.isError) colors.crimsonHp else colors.emeraldHeal,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onDismissBanner) {
                                Text(
                                    text = stringResource(R.string.common_close),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (msg.isError) colors.crimsonHp else colors.emeraldHeal,
                                )
                            }
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.packs_core_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.parchmentText,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.packs_core_subtitle, coreEntryCount),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.mutedInk,
                        )
                    }
                    Text(
                        text = stringResource(R.string.packs_core_locked),
                        style = GrimoireTypeTokens.UiCaption,
                        color = colors.mutedInk,
                    )
                }
                HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
            }

            if (installedPacks.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.packs_empty_custom),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedInk,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                }
            } else {
                items(installedPacks, key = { it.packId }) { pack ->
                    val typeLabel = when (pack.packType) {
                        PackType.LOCALE_OVERLAY -> stringResource(R.string.packs_type_locale, pack.locale)
                        PackType.STORY_CAMPAIGN -> stringResource(R.string.packs_type_campaign)
                        else -> stringResource(R.string.packs_type_homebrew)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 68.dp)
                            .clickable { inspectingPack = pack }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pack.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.parchmentText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "$typeLabel · ${pack.entryCount} entries",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.mutedInk,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = pack.enabled,
                            onCheckedChange = { checked -> onTogglePack(pack.packId, checked) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.onBrass,
                                checkedTrackColor = colors.brassGold,
                                uncheckedThumbColor = colors.mutedInk,
                                uncheckedTrackColor = colors.vellumElevated,
                                uncheckedBorderColor = colors.borderSubtle,
                            ),
                        )
                    }
                    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                }
            }

            item {
                Spacer(Modifier.height(28.dp))
                Text(
                    text = stringResource(R.string.about_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.parchmentText,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_odyssey_emblem),
                        contentDescription = null,
                        tint = colors.brassGold,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = stringResource(R.string.about_identity, appVersionName),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.parchmentText,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.about_summary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedInk,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.about_licenses),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedInk,
                )
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = coreManifest.attribution.ifBlank {
                        stringResource(R.string.about_srd_attribution_fallback)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedInk,
                )
                Spacer(Modifier.height(16.dp))
                val githubUrl = stringResource(R.string.about_support_github_url)
                val sociabuzzUrl = stringResource(R.string.about_support_sociabuzz_url)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { runCatching { uriHandler.openUri(githubUrl) } },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.about_support_github),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.brassGold,
                    )
                }
                HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { runCatching { uriHandler.openUri(sociabuzzUrl) } },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.about_support_sociabuzz),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.brassGold,
                    )
                }
            }
        }
    }

    inspectingPack?.let { pack ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { inspectingPack = null },
            sheetState = sheetState,
            containerColor = colors.parchmentSurface,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = pack.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.parchmentText,
                )
                PackMetaRow(stringResource(R.string.packs_detail_author), pack.author)
                PackMetaRow(stringResource(R.string.packs_detail_version), pack.version)
                PackMetaRow(stringResource(R.string.packs_detail_license), pack.license)
                PackMetaRow(stringResource(R.string.packs_detail_ruleset), pack.rulesetVersion)
                PackMetaRow(stringResource(R.string.packs_detail_locale), pack.locale)
                if (pack.countsByCategory.isNotEmpty()) {
                    val summary = pack.countsByCategory.entries.joinToString(" · ") { "${it.value} ${it.key}" }
                    PackMetaRow(stringResource(R.string.packs_detail_entries), summary)
                }
                if (pack.attribution.isNotBlank()) {
                    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                    Text(
                        text = stringResource(R.string.packs_detail_attribution),
                        style = GrimoireTypeTokens.UiCaption,
                        color = colors.mutedInk,
                    )
                    Text(
                        text = pack.attribution,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.parchmentText,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton(
                        onClick = {
                            inspectingPack = null
                            pendingRemovePack = pack
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = colors.crimsonHp),
                    ) {
                        Text(stringResource(R.string.common_remove))
                    }
                    TextButton(onClick = { inspectingPack = null }) {
                        Text(
                            text = stringResource(R.string.common_close),
                            color = colors.parchmentText,
                        )
                    }
                }
            }
        }
    }

    pendingRemovePack?.let { pack ->
        AlertDialog(
            onDismissRequest = { pendingRemovePack = null },
            containerColor = colors.parchmentSurface,
            title = {
                Text(
                    text = stringResource(R.string.packs_remove_title, pack.name),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.crimsonHp,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.packs_remove_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.parchmentText,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemovePack(pack.packId)
                        pendingRemovePack = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.crimsonHp),
                ) {
                    Text(stringResource(R.string.common_remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemovePack = null }) {
                    Text(
                        text = stringResource(R.string.common_cancel),
                        color = colors.parchmentText,
                    )
                }
            },
        )
    }
}

@Composable
private fun ThemeSegmentedControl(
    selected: OdysseyThemePreference,
    onSelect: (OdysseyThemePreference) -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val options = listOf(
        Triple(OdysseyThemePreference.SYSTEM, R.string.settings_theme_system, null),
        Triple(OdysseyThemePreference.DARK, R.string.settings_theme_dark, R.drawable.ic_theme_moon),
        Triple(OdysseyThemePreference.LIGHT, R.string.settings_theme_light, R.drawable.ic_theme_sun),
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = colors.vellumElevated,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { (pref, labelRes, iconRes) ->
                val isSelected = selected == pref
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .clickable { onSelect(pref) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelected) colors.parchmentSurface else colors.vellumElevated,
                    border = if (isSelected) BorderStroke(1.dp, colors.brassGold) else null,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (iconRes != null) {
                            Icon(
                                painter = painterResource(iconRes),
                                contentDescription = null,
                                tint = if (isSelected) colors.brassGold else colors.mutedInk,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) colors.parchmentText else colors.mutedInk,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PackMetaRow(label: String, value: String) {
    val colors = LocalGrimoireColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.mutedInk,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = colors.parchmentText,
        )
    }
}
