package tech.meguustudio.odyssey.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tech.meguustudio.odyssey.R
import tech.meguustudio.odyssey.engine.compendium.CompendiumCategory
import tech.meguustudio.odyssey.engine.compendium.EquipmentKind
import tech.meguustudio.odyssey.engine.rules.CreatureSize
import tech.meguustudio.odyssey.engine.rules.CreatureType
import tech.meguustudio.odyssey.engine.rules.SpellSchool
import tech.meguustudio.odyssey.ui.theme.GrimoireTypeTokens
import tech.meguustudio.odyssey.ui.theme.LocalGrimoireColors
import tech.meguustudio.odyssey.viewmodel.CompendiumRowItem
import tech.meguustudio.odyssey.viewmodel.CompendiumUiState
import tech.meguustudio.odyssey.viewmodel.CompendiumViewModel
import tech.meguustudio.odyssey.viewmodel.MonsterCrBand

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompendiumScreen(
    state: CompendiumUiState,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSelectCategory: (CompendiumCategory) -> Unit,
    onToggleBookmarksOnly: () -> Unit,
    onSetSpellLevel: (Int?) -> Unit,
    onSetSpellSchool: (SpellSchool?) -> Unit,
    onSetSpellClass: (String?) -> Unit,
    onToggleSpellRitual: () -> Unit,
    onToggleSpellConcentration: () -> Unit,
    onSetMonsterCrBand: (MonsterCrBand?) -> Unit,
    onSetMonsterType: (CreatureType?) -> Unit,
    onSetMonsterSize: (CreatureSize?) -> Unit,
    onToggleMonsterAnimals: () -> Unit,
    onSetMagicItemRarity: (String?) -> Unit,
    onSetMagicItemAttunement: (Boolean?) -> Unit,
    onSetEquipmentKind: (EquipmentKind) -> Unit,
    onSetGlossaryCategory: (String?) -> Unit,
    onClearFilters: () -> Unit,
    onOpenDetail: (CompendiumCategory, String) -> Unit,
    onDismissDetail: () -> Unit,
    onToggleBookmark: (CompendiumCategory, String) -> Unit,
) {
    val colors = LocalGrimoireColors.current

    Scaffold(
        containerColor = colors.inkBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.parchmentSurface,
                    titleContentColor = colors.parchmentText,
                    navigationIconContentColor = colors.parchmentText,
                    actionIconContentColor = colors.mutedInk,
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
                        text = stringResource(R.string.compendium_title),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                },
                actions = {
                    IconButton(onClick = onToggleBookmarksOnly) {
                        Icon(
                            painter = painterResource(R.drawable.ic_book_codex),
                            contentDescription = stringResource(R.string.compendium_bookmarks),
                            tint = if (state.bookmarksOnly) colors.brassGold else colors.mutedInk,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                shape = RoundedCornerShape(10.dp),
                color = colors.vellumCard,
                border = BorderStroke(1.dp, colors.borderSubtle),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = colors.mutedInk,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (state.query.isEmpty()) {
                            Text(
                                text = stringResource(R.string.compendium_search_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.mutedInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = state.query,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.parchmentText),
                            cursorBrush = SolidColor(colors.brassGold),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (state.query.isNotEmpty()) {
                        IconButton(
                            onClick = { onQueryChange("") },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.common_clear),
                                tint = colors.mutedInk,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(CompendiumCategory.entries) { cat ->
                    TonalChip(
                        label = categoryLabel(cat),
                        selected = state.category == cat,
                        onClick = { onSelectCategory(cat) },
                    )
                }
            }

            when (state.category) {
                CompendiumCategory.SPELLS -> {
                    Spacer(Modifier.height(8.dp))
                    SpellFilterStrip(
                        state = state,
                        onSetLevel = onSetSpellLevel,
                        onSetSchool = onSetSpellSchool,
                        onSetClass = onSetSpellClass,
                        onToggleRitual = onToggleSpellRitual,
                        onToggleConcentration = onToggleSpellConcentration,
                    )
                }
                CompendiumCategory.MONSTERS -> {
                    Spacer(Modifier.height(8.dp))
                    MonsterFilterStrip(
                        state = state,
                        onSetCrBand = onSetMonsterCrBand,
                        onSetType = onSetMonsterType,
                        onSetSize = onSetMonsterSize,
                        onToggleAnimals = onToggleMonsterAnimals,
                    )
                }
                CompendiumCategory.MAGIC_ITEMS -> {
                    Spacer(Modifier.height(8.dp))
                    MagicItemFilterStrip(
                        state = state,
                        onSetRarity = onSetMagicItemRarity,
                        onSetAttunement = onSetMagicItemAttunement,
                    )
                }
                CompendiumCategory.EQUIPMENT -> {
                    Spacer(Modifier.height(8.dp))
                    EquipmentFilterStrip(
                        selected = state.equipmentFilter.kind,
                        onSelect = onSetEquipmentKind,
                    )
                }
                CompendiumCategory.GLOSSARY -> {
                    if (state.availableGlossaryCategories.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        GlossaryFilterStrip(
                            selected = state.glossaryFilter.category,
                            categories = state.availableGlossaryCategories,
                            onSelect = onSetGlossaryCategory,
                        )
                    }
                }
                else -> Unit
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)

            val showDirectory = state.category == CompendiumCategory.ALL &&
                state.query.isBlank() &&
                !state.bookmarksOnly

            if (showDirectory) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                ) {
                    item {
                        Text(
                            text = stringResource(R.string.compendium_quick_categories),
                            style = GrimoireTypeTokens.UiCaption,
                            color = colors.mutedInk,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    items(CompendiumCategory.entries.filter { it != CompendiumCategory.ALL }) { cat ->
                        val count = state.categoryCounts[cat] ?: 0
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clickable { onSelectCategory(cat) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = categoryLabel(cat),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.parchmentText,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.mutedInk,
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = colors.disabledInk,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                    }
                }
            } else if (state.results.isEmpty()) {
                CompendiumEmptyState(
                    bookmarksOnly = state.bookmarksOnly,
                    query = state.query,
                    hasActiveFilters = state.hasActiveFilters,
                    onClearFilters = onClearFilters,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                ) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.compendium_results_count, state.results.size),
                                style = GrimoireTypeTokens.UiCaption,
                                color = colors.mutedInk,
                            )
                            if (state.hasActiveFilters) {
                                TextButton(onClick = onClearFilters) {
                                    Text(
                                        text = stringResource(R.string.common_clear_filters),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.brassGold,
                                    )
                                }
                            }
                        }
                    }
                    items(
                        items = state.results,
                        key = { "${it.category.name}:${it.id}" },
                    ) { row ->
                        CompendiumResultRow(
                            item = row,
                            onClick = { onOpenDetail(row.category, row.id) },
                        )
                        HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                    }
                }
            }
        }
    }

    state.selectedDetail?.let { selection ->
        CompendiumDetailSheet(
            selection = selection,
            pack = state.mergedPack.content,
            isBookmarked = selection.bookmarkKey in state.bookmarkedKeys,
            onToggleBookmark = { onToggleBookmark(selection.category, selection.id) },
            onDismiss = onDismissDetail,
        )
    }
}

@Composable
private fun CompendiumResultRow(
    item: CompendiumRowItem,
    onClick: () -> Unit,
) {
    val colors = LocalGrimoireColors.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.parchmentText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (item.isCustomPack) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(colors.brassGold),
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (item.isBookmarked) {
            Spacer(Modifier.width(8.dp))
            Icon(
                painter = painterResource(R.drawable.ic_book_codex),
                contentDescription = stringResource(R.string.compendium_bookmarks),
                tint = colors.brassGold,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun CompendiumEmptyState(
    bookmarksOnly: Boolean,
    query: String,
    hasActiveFilters: Boolean,
    onClearFilters: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val message = when {
        bookmarksOnly && query.isBlank() -> stringResource(R.string.compendium_empty_bookmarks)
        query.isNotBlank() -> stringResource(R.string.compendium_empty_search, query.trim())
        else -> stringResource(R.string.compendium_empty_filters)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 40.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.mutedInk,
        )
        if (hasActiveFilters) {
            OutlinedButton(
                onClick = onClearFilters,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.borderSubtle),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = stringResource(R.string.common_clear_filters),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.parchmentText,
                )
            }
        }
    }
}

@Composable
private fun TonalChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    compact: Boolean = false,
) {
    val colors = LocalGrimoireColors.current
    Surface(
        modifier = Modifier
            .heightIn(min = if (compact) 34.dp else 38.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = if (selected) colors.brassTint else colors.vellumElevated,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = if (compact) 6.dp else 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) colors.brassGold else colors.mutedInk,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun <T> FilterDropdownChip(
    label: String,
    activeValueText: String?,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
) {
    val colors = LocalGrimoireColors.current
    var expanded by remember { mutableStateOf(false) }
    val selected = activeValueText != null

    Box {
        TonalChip(
            label = activeValueText ?: label,
            selected = selected,
            compact = true,
            onClick = { expanded = true },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = colors.parchmentSurface,
        ) {
            options.forEach { (value, optionLabel) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = optionLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.parchmentText,
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    },
                )
            }
        }
    }
}

@Composable
private fun SpellFilterStrip(
    state: CompendiumUiState,
    onSetLevel: (Int?) -> Unit,
    onSetSchool: (SpellSchool?) -> Unit,
    onSetClass: (String?) -> Unit,
    onToggleRitual: () -> Unit,
    onToggleConcentration: () -> Unit,
) {
    val anyLabel = stringResource(R.string.compendium_filter_all_levels)
    val cantripLabel = stringResource(R.string.compendium_filter_cantrip)
    val levelOptions = buildList<Pair<Int?, String>> {
        add(null to anyLabel)
        add(0 to cantripLabel)
        for (lvl in 1..9) add(lvl to "Level $lvl")
    }
    val activeLevelLabel = state.spellFilter.level?.let { if (it == 0) cantripLabel else "Lv $it" }

    val schoolOptions = listOf(null to stringResource(R.string.compendium_filter_any)) +
        SpellSchool.entries.map { it to CompendiumViewModel.formatTitleCase(it.name) }
    val activeSchoolLabel = state.spellFilter.school?.let { CompendiumViewModel.formatTitleCase(it.name) }

    val classOptions = listOf(null to stringResource(R.string.compendium_filter_any)) +
        state.availableClasses
    val activeClassLabel = state.spellFilter.classId?.let { id ->
        state.availableClasses.firstOrNull { it.first == id }?.second
    }

    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterDropdownChip(
                label = stringResource(R.string.compendium_filter_level),
                activeValueText = activeLevelLabel,
                options = levelOptions,
                onSelect = onSetLevel,
            )
        }
        item {
            FilterDropdownChip(
                label = stringResource(R.string.compendium_filter_school),
                activeValueText = activeSchoolLabel,
                options = schoolOptions,
                onSelect = onSetSchool,
            )
        }
        item {
            FilterDropdownChip(
                label = stringResource(R.string.compendium_filter_class),
                activeValueText = activeClassLabel,
                options = classOptions,
                onSelect = onSetClass,
            )
        }
        item {
            TonalChip(
                label = stringResource(R.string.compendium_filter_ritual),
                selected = state.spellFilter.ritualOnly,
                compact = true,
                onClick = onToggleRitual,
            )
        }
        item {
            TonalChip(
                label = stringResource(R.string.compendium_filter_concentration),
                selected = state.spellFilter.concentrationOnly,
                compact = true,
                onClick = onToggleConcentration,
            )
        }
    }
}

@Composable
private fun MonsterFilterStrip(
    state: CompendiumUiState,
    onSetCrBand: (MonsterCrBand?) -> Unit,
    onSetType: (CreatureType?) -> Unit,
    onSetSize: (CreatureSize?) -> Unit,
    onToggleAnimals: () -> Unit,
) {
    val anyText = stringResource(R.string.compendium_filter_any)
    val bandOptions = listOf(
        null to anyText,
        MonsterCrBand.LOW to stringResource(R.string.compendium_filter_cr_band_low),
        MonsterCrBand.TIER_1 to stringResource(R.string.compendium_filter_cr_band_tier1),
        MonsterCrBand.TIER_2 to stringResource(R.string.compendium_filter_cr_band_tier2),
        MonsterCrBand.TIER_3 to stringResource(R.string.compendium_filter_cr_band_tier3),
        MonsterCrBand.TIER_4 to stringResource(R.string.compendium_filter_cr_band_tier4),
    )
    val activeBandLabel = state.monsterCrBand?.let { band ->
        bandOptions.firstOrNull { it.first == band }?.second
    }

    val typeOptions = listOf(null to anyText) +
        CreatureType.entries.map { it to CompendiumViewModel.formatTitleCase(it.name) }
    val sizeOptions = listOf(null to anyText) +
        CreatureSize.entries.map { it to CompendiumViewModel.formatTitleCase(it.name) }

    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterDropdownChip(
                label = stringResource(R.string.compendium_filter_cr),
                activeValueText = activeBandLabel,
                options = bandOptions,
                onSelect = onSetCrBand,
            )
        }
        item {
            FilterDropdownChip(
                label = stringResource(R.string.compendium_filter_type),
                activeValueText = state.monsterFilter.creatureType?.let { CompendiumViewModel.formatTitleCase(it.name) },
                options = typeOptions,
                onSelect = onSetType,
            )
        }
        item {
            FilterDropdownChip(
                label = stringResource(R.string.compendium_filter_size),
                activeValueText = state.monsterFilter.size?.let { CompendiumViewModel.formatTitleCase(it.name) },
                options = sizeOptions,
                onSelect = onSetSize,
            )
        }
        item {
            TonalChip(
                label = stringResource(R.string.compendium_filter_beasts),
                selected = state.monsterFilter.animalsOnly,
                compact = true,
                onClick = onToggleAnimals,
            )
        }
    }
}

@Composable
private fun MagicItemFilterStrip(
    state: CompendiumUiState,
    onSetRarity: (String?) -> Unit,
    onSetAttunement: (Boolean?) -> Unit,
) {
    val anyText = stringResource(R.string.compendium_filter_any)
    val rarityOptions = listOf(null to anyText) + state.availableRarities.map { it to it }
    val attuneOptions = listOf(
        null to anyText,
        true to stringResource(R.string.compendium_filter_attune_yes),
        false to stringResource(R.string.compendium_filter_attune_no),
    )
    val activeAttune = state.magicItemFilter.requiresAttunement?.let {
        if (it) stringResource(R.string.compendium_filter_attune_yes) else stringResource(R.string.compendium_filter_attune_no)
    }

    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterDropdownChip(
                label = stringResource(R.string.compendium_filter_rarity),
                activeValueText = state.magicItemFilter.rarity,
                options = rarityOptions,
                onSelect = onSetRarity,
            )
        }
        item {
            FilterDropdownChip(
                label = stringResource(R.string.compendium_filter_attunement),
                activeValueText = activeAttune,
                options = attuneOptions,
                onSelect = onSetAttunement,
            )
        }
    }
}

@Composable
private fun EquipmentFilterStrip(
    selected: EquipmentKind,
    onSelect: (EquipmentKind) -> Unit,
) {
    val options = listOf(
        EquipmentKind.ALL to R.string.compendium_equip_all,
        EquipmentKind.WEAPONS to R.string.compendium_equip_weapons,
        EquipmentKind.ARMOR to R.string.compendium_equip_armor,
        EquipmentKind.CONSUMABLES to R.string.compendium_equip_consumables,
        EquipmentKind.GEAR to R.string.compendium_equip_gear,
        EquipmentKind.TOOLS to R.string.compendium_equip_tools,
    )
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(options) { (kind, labelRes) ->
            TonalChip(
                label = stringResource(labelRes),
                selected = selected == kind,
                compact = true,
                onClick = { onSelect(kind) },
            )
        }
    }
}

@Composable
private fun GlossaryFilterStrip(
    selected: String?,
    categories: List<String>,
    onSelect: (String?) -> Unit,
) {
    val anyText = stringResource(R.string.compendium_filter_any)
    val options = listOf(null to anyText) + categories.map { it to CompendiumViewModel.formatTitleCase(it) }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterDropdownChip(
                label = stringResource(R.string.compendium_detail_category),
                activeValueText = selected?.let { CompendiumViewModel.formatTitleCase(it) },
                options = options,
                onSelect = onSelect,
            )
        }
    }
}

@Composable
private fun categoryLabel(cat: CompendiumCategory): String = when (cat) {
    CompendiumCategory.ALL -> stringResource(R.string.compendium_cat_all)
    CompendiumCategory.SPELLS -> stringResource(R.string.compendium_cat_spells)
    CompendiumCategory.MONSTERS -> stringResource(R.string.compendium_cat_monsters)
    CompendiumCategory.MAGIC_ITEMS -> stringResource(R.string.compendium_cat_magic_items)
    CompendiumCategory.EQUIPMENT -> stringResource(R.string.compendium_cat_equipment)
    CompendiumCategory.CLASSES -> stringResource(R.string.compendium_cat_classes)
    CompendiumCategory.SPECIES -> stringResource(R.string.compendium_cat_species)
    CompendiumCategory.BACKGROUNDS -> stringResource(R.string.compendium_cat_backgrounds)
    CompendiumCategory.FEATS -> stringResource(R.string.compendium_cat_feats)
    CompendiumCategory.GLOSSARY -> stringResource(R.string.compendium_cat_glossary)
}
