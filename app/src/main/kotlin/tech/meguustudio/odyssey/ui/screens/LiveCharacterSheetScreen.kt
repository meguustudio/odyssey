package tech.meguustudio.odyssey.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tech.meguustudio.odyssey.R
import tech.meguustudio.odyssey.engine.character.CharacterSheet
import tech.meguustudio.odyssey.engine.character.CurrencyPouch
import tech.meguustudio.odyssey.engine.character.CustomFeatureEntry
import tech.meguustudio.odyssey.engine.character.CustomRecharge
import tech.meguustudio.odyssey.engine.character.CustomSpellEntry
import tech.meguustudio.odyssey.engine.character.CustomWeaponEntry
import tech.meguustudio.odyssey.engine.character.LevelUpChoices
import tech.meguustudio.odyssey.engine.character.TabletopCharacterRecord
import tech.meguustudio.odyssey.engine.character.TabletopRollRecord
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.rules.Ability
import tech.meguustudio.odyssey.engine.rules.Condition
import tech.meguustudio.odyssey.engine.rules.Skill
import tech.meguustudio.odyssey.engine.rules.SrdMath
import tech.meguustudio.odyssey.engine.rules.displayName
import tech.meguustudio.odyssey.ui.theme.GrimoireTypeTokens
import tech.meguustudio.odyssey.ui.theme.LocalGrimoireColors
import tech.meguustudio.odyssey.viewmodel.CompendiumViewModel

private data class ResourceTrackerRow(
    val key: String,
    val label: String,
    val current: Int,
    val max: Int,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveCharacterSheetScreen(
    pack: ContentPack,
    record: TabletopCharacterRecord,
    diceLog: List<TabletopRollRecord>,
    errorMessage: String?,
    onDismissError: () -> Unit,
    onBack: () -> Unit,
    onOpenCompendium: () -> Unit,
    onTestDriveArena: (TabletopCharacterRecord) -> Unit,
    onDeleteCharacter: (String) -> Unit,
    onApplyDamage: (Int) -> Unit,
    onApplyHealing: (Int) -> Unit,
    onSetTempHp: (Int) -> Unit,
    onToggleCondition: (Condition) -> Unit,
    onToggleInspiration: () -> Unit,
    onSetExhaustion: (Int) -> Unit,
    onAdjustSpellSlot: (Int, Int) -> Unit,
    onTogglePreparedSpell: (String) -> Unit,
    onAdjustResource: (String, Int, Int) -> Unit,
    onAddCustomWeapon: (CustomWeaponEntry) -> Unit,
    onRemoveCustomWeapon: (String) -> Unit,
    onAddCustomFeature: (CustomFeatureEntry) -> Unit,
    onRemoveCustomFeature: (String) -> Unit,
    onSpendCustomFeature: (String) -> Unit,
    onRestoreCustomFeature: (String) -> Unit,
    onAddCustomSpell: (CustomSpellEntry) -> Unit,
    onRemoveCustomSpell: (String) -> Unit,
    onUpdateCurrency: (CurrencyPouch) -> Unit,
    onToggleAttunement: (String) -> Unit,
    onAddInventoryItem: (String) -> Unit,
    onAdjustInventoryQty: (String, Int) -> Unit,
    onEquipWeapon: (String, Boolean) -> Unit,
    onEquipArmor: (String?) -> Unit,
    onToggleShield: (Boolean) -> Unit,
    onUpdateNotes: (String) -> Unit,
    onShortRest: (Int) -> Unit,
    onLongRest: () -> Unit,
    onLevelUp: (LevelUpChoices) -> Unit,
    onRollAbility: (Ability) -> Unit,
    onRollSave: (Ability) -> Unit,
    onRollSkill: (Skill) -> Unit,
    onRollInitiative: () -> Unit,
    onRollDeathSave: () -> Unit,
    onRollWeapon: (String) -> Unit,
    onRollCustomWeapon: (CustomWeaponEntry) -> Unit,
    onRollCustomDice: (String) -> Unit,
    onClearDiceLog: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val sheet = record.sheet
    val cls = pack.classes[sheet.classId]
    val className = cls?.name ?: CompendiumViewModel.formatTitleCase(sheet.classId.substringAfterLast('.'))

    var activeTab by remember { mutableIntStateOf(0) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showHpSheet by remember { mutableStateOf(false) }
    var showDiceSheet by remember { mutableStateOf(false) }
    var showRestSheet by remember { mutableStateOf(false) }
    var showLevelUpSheet by remember { mutableStateOf(false) }
    var showCustomWeaponModal by remember { mutableStateOf(false) }
    var showCustomFeatureModal by remember { mutableStateOf(false) }
    var showCustomSpellModal by remember { mutableStateOf(false) }
    var showAddItemSheet by remember { mutableStateOf(false) }

    val ac = runCatching { sheet.armorClass(pack) }.getOrDefault(10)
    val initBonus = sheet.initiativeBonus()
    val initText = if (initBonus >= 0) "+$initBonus" else "$initBonus"
    val pbText = "+${sheet.proficiencyBonus}"
    val tabs = listOf(
        stringResource(R.string.sheet_tab_combat),
        stringResource(R.string.sheet_tab_spells),
        stringResource(R.string.sheet_tab_features),
        stringResource(R.string.sheet_tab_gear),
    )

    Scaffold(
        containerColor = colors.inkBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.parchmentSurface,
                    titleContentColor = colors.parchmentText,
                    navigationIconContentColor = colors.parchmentText,
                    actionIconContentColor = colors.parchmentText,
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
                    Column {
                        Text(
                            text = sheet.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.parchmentText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Lv ${sheet.level} $className",
                            style = GrimoireTypeTokens.UiCaption,
                            color = colors.mutedInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenCompendium) {
                        Icon(
                            painter = painterResource(R.drawable.ic_book_codex),
                            contentDescription = stringResource(R.string.compendium_title),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    TextButton(onClick = { showRestSheet = true }) {
                        Text(
                            text = stringResource(R.string.sheet_rest),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.brassGold,
                        )
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = stringResource(R.string.common_more),
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = colors.vellumCard,
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.sheet_level_up), color = colors.parchmentText) },
                                enabled = sheet.level < CharacterSheet.TABLETOP_MAX_LEVEL,
                                onClick = {
                                    menuExpanded = false
                                    showLevelUpSheet = true
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (record.canTestDriveInArena) {
                                            stringResource(R.string.sheet_test_drive_title)
                                        } else {
                                            stringResource(R.string.sheet_test_drive_disabled)
                                        },
                                        color = if (record.canTestDriveInArena) colors.parchmentText else colors.disabledInk,
                                    )
                                },
                                enabled = record.canTestDriveInArena,
                                onClick = {
                                    menuExpanded = false
                                    onTestDriveArena(record)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.common_delete), color = colors.crimsonHp) },
                                onClick = {
                                    menuExpanded = false
                                    onDeleteCharacter(record.id)
                                },
                            )
                        }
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
            TransparentDicePill(
                latestRoll = diceLog.firstOrNull(),
                onClick = { showDiceSheet = true },
            )

            if (errorMessage != null) {
                Surface(
                    color = colors.crimsonTint,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.crimsonHp,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onDismissError, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.common_close), tint = colors.crimsonHp, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    color = colors.vellumCard,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 60.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        VitalCell(
                            label = stringResource(R.string.sheet_hp_label),
                            value = "${sheet.currentHp}/${sheet.maxHp}",
                            subValue = if (sheet.tempHp > 0) "+${sheet.tempHp}" else null,
                            valueColor = when {
                                sheet.currentHp == 0 -> colors.crimsonHp
                                sheet.currentHp <= sheet.maxHp / 2 -> colors.amberWarn
                                else -> colors.parchmentText
                            },
                            subColor = colors.emeraldHeal,
                            onClick = { showHpSheet = true },
                            modifier = Modifier.weight(1.35f),
                        )
                        VerticalDivider(modifier = Modifier.height(34.dp), color = colors.dividerLine)
                        VitalCell(
                            label = stringResource(R.string.sheet_ac_label),
                            value = "$ac",
                            modifier = Modifier.weight(0.9f),
                        )
                        VerticalDivider(modifier = Modifier.height(34.dp), color = colors.dividerLine)
                        VitalCell(
                            label = stringResource(R.string.sheet_init_label),
                            value = initText,
                            onClick = onRollInitiative,
                            modifier = Modifier.weight(0.9f),
                        )
                        VerticalDivider(modifier = Modifier.height(34.dp), color = colors.dividerLine)
                        VitalCell(
                            label = stringResource(R.string.sheet_pb_label),
                            value = pbText,
                            modifier = Modifier.weight(0.9f),
                        )
                    }
                }

                if (sheet.currentHp == 0) {
                    DeathSavesStrip(
                        successes = sheet.deathSaveSuccesses,
                        failures = sheet.deathSaveFailures,
                        onRoll = onRollDeathSave,
                    )
                }

                if (record.canTestDriveInArena && activeTab == 0) {
                    Surface(
                        color = colors.parchmentSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onTestDriveArena(record) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.sheet_test_drive_title),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.brassGold,
                                )
                                Text(
                                    text = stringResource(R.string.sheet_test_drive_body),
                                    style = GrimoireTypeTokens.UiCaption,
                                    color = colors.mutedInk,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                painter = painterResource(R.drawable.ic_sword),
                                contentDescription = null,
                                tint = colors.brassGold,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            SecondaryTabRow(
                selectedTabIndex = activeTab,
                containerColor = colors.inkBg,
                contentColor = colors.brassGold,
                indicator = {
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(activeTab, matchContentSize = false),
                        color = colors.brassGold,
                    )
                },
                divider = { HorizontalDivider(color = colors.dividerLine, thickness = 1.dp) },
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = activeTab == index,
                        onClick = { activeTab = index },
                        text = {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (activeTab == index) colors.brassGold else colors.mutedInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }

            when (activeTab) {
                0 -> CombatSheetTab(
                    pack = pack,
                    sheet = sheet,
                    onRollAbility = onRollAbility,
                    onRollSave = onRollSave,
                    onRollSkill = onRollSkill,
                    onRollWeapon = onRollWeapon,
                    onRollCustomWeapon = onRollCustomWeapon,
                    onRemoveCustomWeapon = onRemoveCustomWeapon,
                    onToggleCondition = onToggleCondition,
                    onToggleInspiration = onToggleInspiration,
                    onSetExhaustion = onSetExhaustion,
                    onOpenCustomWeapon = { showCustomWeaponModal = true },
                )
                1 -> SpellsSheetTab(
                    pack = pack,
                    sheet = sheet,
                    onAdjustSlot = onAdjustSpellSlot,
                    onTogglePrepared = onTogglePreparedSpell,
                    onRemoveCustomSpell = onRemoveCustomSpell,
                    onOpenCustomSpell = { showCustomSpellModal = true },
                )
                2 -> FeaturesSheetTab(
                    pack = pack,
                    sheet = sheet,
                    onAdjustResource = onAdjustResource,
                    onSpendCustomFeature = onSpendCustomFeature,
                    onRestoreCustomFeature = onRestoreCustomFeature,
                    onRemoveCustomFeature = onRemoveCustomFeature,
                    onOpenCustomFeature = { showCustomFeatureModal = true },
                )
                3 -> GearSheetTab(
                    pack = pack,
                    record = record,
                    onUpdateCurrency = onUpdateCurrency,
                    onToggleAttunement = onToggleAttunement,
                    onAdjustInventoryQty = onAdjustInventoryQty,
                    onEquipWeapon = onEquipWeapon,
                    onEquipArmor = onEquipArmor,
                    onToggleShield = onToggleShield,
                    onUpdateNotes = onUpdateNotes,
                    onOpenAddItem = { showAddItemSheet = true },
                )
            }
        }
    }

    if (showHpSheet) {
        AdjustHpSheet(
            title = stringResource(R.string.sheet_adjust_hp),
            currentHp = sheet.currentHp,
            maxHp = sheet.maxHp,
            tempHp = sheet.tempHp,
            onApplyDamage = {
                onApplyDamage(it)
                showHpSheet = false
            },
            onApplyHealing = {
                onApplyHealing(it)
                showHpSheet = false
            },
            onSetTempHp = {
                onSetTempHp(it)
                showHpSheet = false
            },
            onDismiss = { showHpSheet = false },
        )
    }

    if (showDiceSheet) {
        TabletopDiceLogSheet(
            log = diceLog,
            onRollCustom = onRollCustomDice,
            onClear = onClearDiceLog,
            onDismiss = { showDiceSheet = false },
        )
    }

    if (showRestSheet) {
        RestModalSheet(
            sheet = sheet,
            onShortRest = { dice ->
                onShortRest(dice)
                showRestSheet = false
            },
            onLongRest = {
                onLongRest()
                showRestSheet = false
            },
            onDismiss = { showRestSheet = false },
        )
    }

    if (showLevelUpSheet) {
        LevelUpModalSheet(
            pack = pack,
            sheet = sheet,
            onConfirm = { choices ->
                onLevelUp(choices)
                showLevelUpSheet = false
            },
            onDismiss = { showLevelUpSheet = false },
        )
    }

    if (showCustomWeaponModal) {
        CustomWeaponModal(
            onSave = {
                onAddCustomWeapon(it)
                showCustomWeaponModal = false
            },
            onDismiss = { showCustomWeaponModal = false },
        )
    }

    if (showCustomFeatureModal) {
        CustomFeatureModal(
            onSave = {
                onAddCustomFeature(it)
                showCustomFeatureModal = false
            },
            onDismiss = { showCustomFeatureModal = false },
        )
    }

    if (showCustomSpellModal) {
        CustomSpellModal(
            onSave = {
                onAddCustomSpell(it)
                showCustomSpellModal = false
            },
            onDismiss = { showCustomSpellModal = false },
        )
    }

    if (showAddItemSheet) {
        AddInventoryItemSheet(
            pack = pack,
            onSelectItem = { itemId ->
                onAddInventoryItem(itemId)
                showAddItemSheet = false
            },
            onDismiss = { showAddItemSheet = false },
        )
    }
}

@Composable
internal fun TransparentDicePill(
    latestRoll: TabletopRollRecord?,
    onClick: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    Surface(
        color = colors.parchmentSurface,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 38.dp)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_d20),
                        contentDescription = null,
                        tint = colors.brassGold,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = latestRoll?.breakdown ?: stringResource(R.string.sheet_dice_empty),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (latestRoll != null) colors.parchmentText else colors.mutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.common_log),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.brassGold,
                )
            }
            HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
        }
    }
}

@Composable
private fun VitalCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    subValue: String? = null,
    valueColor: androidx.compose.ui.graphics.Color? = null,
    subColor: androidx.compose.ui.graphics.Color? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = LocalGrimoireColors.current
    Column(
        modifier = modifier
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = GrimoireTypeTokens.UiCaption,
            color = colors.mutedInk,
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = valueColor ?: colors.parchmentText,
            maxLines = 1,
        )
        if (subValue != null) {
            Text(
                text = subValue,
                style = GrimoireTypeTokens.MicroBadge,
                color = subColor ?: colors.emeraldHeal,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun DeathSavesStrip(
    successes: Int,
    failures: Int,
    onRoll: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    Surface(
        color = colors.crimsonTint,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.sheet_death_saves),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.crimsonHp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.sheet_death_passes), style = GrimoireTypeTokens.UiCaption, color = colors.mutedInk)
                        repeat(3) { i ->
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(if (i < successes) colors.emeraldHeal else colors.vellumElevated),
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.sheet_death_fails), style = GrimoireTypeTokens.UiCaption, color = colors.mutedInk)
                        repeat(3) { i ->
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(if (i < failures) colors.crimsonHp else colors.vellumElevated),
                            )
                        }
                    }
                }
            }
            Button(
                onClick = onRoll,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.crimsonHp, contentColor = colors.onCrimson),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(stringResource(R.string.common_roll), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CombatSheetTab(
    pack: ContentPack,
    sheet: CharacterSheet,
    onRollAbility: (Ability) -> Unit,
    onRollSave: (Ability) -> Unit,
    onRollSkill: (Skill) -> Unit,
    onRollWeapon: (String) -> Unit,
    onRollCustomWeapon: (CustomWeaponEntry) -> Unit,
    onRemoveCustomWeapon: (String) -> Unit,
    onToggleCondition: (Condition) -> Unit,
    onToggleInspiration: () -> Unit,
    onSetExhaustion: (Int) -> Unit,
    onOpenCustomWeapon: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val cls = pack.classes[sheet.classId]
    val ownedWeapons = sheet.effectiveOwnedWeaponIds().mapNotNull { pack.weapons[it] }.sortedBy { it.name }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(stringResource(R.string.sheet_abilities_section), style = MaterialTheme.typography.titleMedium, color = colors.parchmentText)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Ability.entries.forEach { ab ->
                    val score = sheet.abilityScore(ab)
                    val mod = sheet.abilityMod(ab)
                    val modStr = if (mod >= 0) "+$mod" else "$mod"
                    Surface(
                        color = colors.vellumCard,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onRollAbility(ab) },
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(ab.name, style = GrimoireTypeTokens.MicroBadge, color = colors.mutedInk)
                            Text(modStr, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = colors.brassGold)
                            Text("$score", style = GrimoireTypeTokens.UiCaption, color = colors.parchmentText)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Ability.entries.forEach { ab ->
                    val prof = cls?.savingThrows?.contains(ab) == true
                    val bonus = runCatching { sheet.savingThrowBonus(ab, pack) }.getOrDefault(sheet.abilityMod(ab))
                    val text = "${ab.name} Save ${if (bonus >= 0) "+$bonus" else "$bonus"}"
                    SelectableTonalChip(label = text, selected = prof, onClick = { onRollSave(ab) })
                }
            }
        }

        item {
            HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.sheet_attacks_section), style = MaterialTheme.typography.titleMedium, color = colors.parchmentText)
                TextButton(onClick = onOpenCustomWeapon) {
                    Text(stringResource(R.string.custom_weapon_cta), style = MaterialTheme.typography.labelMedium, color = colors.brassGold)
                }
            }
            if (ownedWeapons.isEmpty() && sheet.customWeapons.isEmpty()) {
                Text(stringResource(R.string.sheet_no_attacks), style = MaterialTheme.typography.bodyMedium, color = colors.mutedInk)
            } else {
                ownedWeapons.forEach { w ->
                    val hit = runCatching { sheet.weaponAttackBonus(w.id, pack) }.getOrDefault(0)
                    val hitStr = if (hit >= 0) "+$hit" else "$hit"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable { onRollWeapon(w.id) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(w.name, style = MaterialTheme.typography.bodyLarge, color = colors.parchmentText)
                            Text(
                                text = "${w.damageDice} ${w.damageType.displayName()} · ${w.mastery.displayName()}",
                                style = GrimoireTypeTokens.UiCaption,
                                color = colors.mutedInk,
                            )
                        }
                        Text(hitStr, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = colors.brassGold)
                    }
                    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                }
                sheet.customWeapons.forEach { cw ->
                    val hit = sheet.customWeaponAttackBonus(cw)
                    val hitStr = if (hit >= 0) "+$hit" else "$hit"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable { onRollCustomWeapon(cw) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cw.name, style = MaterialTheme.typography.bodyLarge, color = colors.parchmentText)
                            Text(
                                text = "${cw.damageDice} ${cw.damageType.displayName()}" + if (cw.notes.isNotBlank()) " · ${cw.notes}" else "",
                                style = GrimoireTypeTokens.UiCaption,
                                color = colors.mutedInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(hitStr, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = colors.brassGold)
                        IconButton(onClick = { onRemoveCustomWeapon(cw.id) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.common_remove), tint = colors.mutedInk, modifier = Modifier.size(16.dp))
                        }
                    }
                    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SelectableTonalChip(
                    label = stringResource(R.string.sheet_inspiration),
                    selected = sheet.heroicInspiration,
                    onClick = onToggleInspiration,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.sheet_exhaustion, sheet.exhaustionLevel),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (sheet.exhaustionLevel > 0) colors.amberWarn else colors.mutedInk,
                    )
                    IconButton(onClick = { onSetExhaustion(sheet.exhaustionLevel - 1) }, modifier = Modifier.size(32.dp)) {
                        Text("-", color = colors.parchmentText)
                    }
                    IconButton(onClick = { onSetExhaustion(sheet.exhaustionLevel + 1) }, modifier = Modifier.size(32.dp)) {
                        Text("+", color = colors.parchmentText)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.sheet_conditions_section), style = MaterialTheme.typography.labelMedium, color = colors.mutedInk)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Condition.entries.forEach { cond ->
                    SelectableTonalChip(
                        label = cond.displayName(),
                        selected = cond in sheet.activeConditions,
                        onClick = { onToggleCondition(cond) },
                    )
                }
            }
        }

        item {
            HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.sheet_skills_section), style = MaterialTheme.typography.titleMedium, color = colors.parchmentText)
            Spacer(Modifier.height(6.dp))
            Skill.entries.forEach { skill ->
                val bonus = sheet.skillBonus(skill)
                val bonusStr = if (bonus >= 0) "+$bonus" else "$bonus"
                val marker = when {
                    skill in sheet.skillExpertise -> "E"
                    skill in sheet.skillProficiencies -> "P"
                    else -> ""
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .clickable { onRollSkill(skill) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = skill.displayName(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.parchmentText,
                        )
                        Text(
                            text = skill.ability.name,
                            style = GrimoireTypeTokens.UiCaption,
                            color = colors.mutedInk,
                        )
                        if (marker.isNotEmpty()) {
                            Text(
                                text = marker,
                                style = GrimoireTypeTokens.MicroBadge,
                                color = colors.brassGold,
                            )
                        }
                    }
                    Text(
                        text = bonusStr,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (marker.isNotEmpty()) colors.brassGold else colors.parchmentText,
                    )
                }
                HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpellsSheetTab(
    pack: ContentPack,
    sheet: CharacterSheet,
    onAdjustSlot: (Int, Int) -> Unit,
    onTogglePrepared: (String) -> Unit,
    onRemoveCustomSpell: (String) -> Unit,
    onOpenCustomSpell: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val saveDc = runCatching { sheet.spellSaveDc(pack) }.getOrNull()
    val atkBonus = runCatching { sheet.spellAttackBonus(pack) }.getOrNull()
    val maxSlots = runCatching { sheet.maxSpellSlots(pack) }.getOrDefault(emptyMap())
    val isWarlock = sheet.classId == "srd:class.warlock"
    val preparedIds = sheet.preparedSpellIds + sheet.alwaysPreparedSubclassSpells(pack) + sheet.alwaysPreparedFeatureSpells(pack)
    val preparedSpells = preparedIds.mapNotNull { pack.spells[it] }
        .sortedWith(compareBy<tech.meguustudio.odyssey.engine.pack.SpellDef> { it.level }.thenBy { it.name })
    val maxCastable = runCatching { sheet.maxCastableSpellLevel(pack) }.getOrDefault(0)
    val addableSpells = remember(sheet.classId, maxCastable, pack, preparedIds) {
        if (sheet.spellcastingAbility(pack) == null) emptyList()
        else pack.spells.values
            .filter { sheet.classId in it.classes && it.level <= maxCastable && it.id !in preparedIds }
            .sortedWith(compareBy<tech.meguustudio.odyssey.engine.pack.SpellDef> { it.level }.thenBy { it.name })
            .take(30)
    }
    var showSpellPicker by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (saveDc != null || atkBonus != null) {
            item {
                Surface(color = colors.vellumCard, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        VitalCell(
                            label = stringResource(R.string.sheet_spell_dc),
                            value = "${saveDc ?: 10}",
                            valueColor = colors.arcaneBlue,
                            modifier = Modifier.weight(1f),
                        )
                        VerticalDivider(modifier = Modifier.height(32.dp), color = colors.dividerLine)
                        VitalCell(
                            label = stringResource(R.string.sheet_spell_attack),
                            value = atkBonus?.let { if (it >= 0) "+$it" else "$it" } ?: "+0",
                            valueColor = colors.arcaneBlue,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        if (maxSlots.isNotEmpty()) {
            item {
                Text(
                    text = if (isWarlock) stringResource(R.string.sheet_pact_slots) else stringResource(R.string.sheet_spell_slots),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.parchmentText,
                )
                Spacer(Modifier.height(8.dp))
                maxSlots.entries.sortedBy { it.key }.forEach { (lvl, max) ->
                    val cur = sheet.spellSlotsRemaining[lvl] ?: 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Level $lvl",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.parchmentText,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconButton(onClick = { onAdjustSlot(lvl, -1) }, modifier = Modifier.size(36.dp)) {
                                Text("-", style = MaterialTheme.typography.titleMedium, color = colors.parchmentText)
                            }
                            Text(
                                text = "$cur/$max",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.arcaneBlue,
                            )
                            IconButton(onClick = { onAdjustSlot(lvl, 1) }, modifier = Modifier.size(36.dp)) {
                                Text("+", style = MaterialTheme.typography.titleMedium, color = colors.parchmentText)
                            }
                        }
                    }
                    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.sheet_prepared_spells), style = MaterialTheme.typography.titleMedium, color = colors.parchmentText)
                Row {
                    if (addableSpells.isNotEmpty()) {
                        TextButton(onClick = { showSpellPicker = !showSpellPicker }) {
                            Text(stringResource(R.string.common_add), style = MaterialTheme.typography.labelMedium, color = colors.arcaneBlue)
                        }
                    }
                    TextButton(onClick = onOpenCustomSpell) {
                        Text(stringResource(R.string.custom_spell_cta), style = MaterialTheme.typography.labelMedium, color = colors.brassGold)
                    }
                }
            }
            if (showSpellPicker && addableSpells.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    addableSpells.forEach { sp ->
                        val tag = if (sp.level == 0) "C" else "L${sp.level}"
                        SelectableTonalChip(
                            label = "$tag ${sp.name}",
                            selected = false,
                            onClick = { onTogglePrepared(sp.id) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            if (preparedSpells.isEmpty() && sheet.customSpells.isEmpty()) {
                Text(stringResource(R.string.sheet_no_spells), style = MaterialTheme.typography.bodyMedium, color = colors.mutedInk)
            } else {
                preparedSpells.forEach { sp ->
                    val lvlTag = if (sp.level == 0) "Cantrip" else "Level ${sp.level}"
                    val meta = buildList {
                        add(lvlTag)
                        add(CompendiumViewModel.formatTitleCase(sp.school.name))
                        if (sp.concentration) add("Conc.")
                        if (sp.ritual) add("Ritual")
                    }.joinToString(" · ")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sp.name, style = MaterialTheme.typography.bodyLarge, color = colors.parchmentText)
                            Text(meta, style = GrimoireTypeTokens.UiCaption, color = colors.mutedInk)
                        }
                        IconButton(onClick = { onTogglePrepared(sp.id) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.common_remove), tint = colors.mutedInk, modifier = Modifier.size(16.dp))
                        }
                    }
                    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                }
                sheet.customSpells.forEach { cs ->
                    val lvlTag = if (cs.level == 0) "Cantrip" else "Level ${cs.level}"
                    val meta = buildList {
                        add(lvlTag)
                        add(cs.castingTime)
                        add(cs.range)
                        if (cs.concentration) add("Conc.")
                        if (cs.ritual) add("Ritual")
                    }.joinToString(" · ")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cs.name, style = MaterialTheme.typography.bodyLarge, color = colors.parchmentText)
                            Text(meta, style = GrimoireTypeTokens.UiCaption, color = colors.mutedInk)
                            if (cs.description.isNotBlank()) {
                                Text(cs.description, style = MaterialTheme.typography.bodyMedium, color = colors.mutedInk)
                            }
                        }
                        IconButton(onClick = { onRemoveCustomSpell(cs.id) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.common_remove), tint = colors.mutedInk, modifier = Modifier.size(16.dp))
                        }
                    }
                    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                }
            }
        }
    }
}

@Composable
private fun FeaturesSheetTab(
    pack: ContentPack,
    sheet: CharacterSheet,
    onAdjustResource: (String, Int, Int) -> Unit,
    onSpendCustomFeature: (String) -> Unit,
    onRestoreCustomFeature: (String) -> Unit,
    onRemoveCustomFeature: (String) -> Unit,
    onOpenCustomFeature: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val resources = remember(sheet) { buildResourceTrackers(sheet) }
    val cls = pack.classes[sheet.classId]
    val species = pack.species[sheet.speciesId]
    val classFeatures = remember(cls, sheet.level, sheet.subclassId) {
        buildList {
            if (cls != null) {
                cls.featuresByLevel.filterKeys { it <= sheet.level }.toSortedMap().forEach { (lv, ids) ->
                    ids.forEach { fid ->
                        val desc = cls.featureDescriptions[fid]
                        if (desc != null) add("Lv $lv · ${desc.name}" to desc.description)
                    }
                }
                val sub = cls.subclasses.firstOrNull { it.id == sheet.subclassId }
                sub?.featuresByLevel?.filterKeys { it <= sheet.level }?.toSortedMap()?.forEach { (lv, ids) ->
                    ids.forEach { fid ->
                        val desc = sub.featureDescriptions[fid]
                        if (desc != null) add("Lv $lv · ${desc.name}" to desc.description)
                    }
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (resources.isNotEmpty()) {
            item {
                Text(stringResource(R.string.sheet_resources_section), style = MaterialTheme.typography.titleMedium, color = colors.parchmentText)
                Spacer(Modifier.height(6.dp))
                resources.forEach { res ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(res.label, style = MaterialTheme.typography.bodyMedium, color = colors.parchmentText)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconButton(onClick = { onAdjustResource(res.key, -1, res.max) }, modifier = Modifier.size(36.dp)) {
                                Text("-", color = colors.parchmentText)
                            }
                            Text(
                                text = "${res.current}/${res.max}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.brassGold,
                            )
                            IconButton(onClick = { onAdjustResource(res.key, 1, res.max) }, modifier = Modifier.size(36.dp)) {
                                Text("+", color = colors.parchmentText)
                            }
                        }
                    }
                    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.sheet_custom_features), style = MaterialTheme.typography.titleMedium, color = colors.parchmentText)
                TextButton(onClick = onOpenCustomFeature) {
                    Text(stringResource(R.string.custom_feature_cta), style = MaterialTheme.typography.labelMedium, color = colors.brassGold)
                }
            }
            sheet.customFeatures.forEach { cf ->
                val rechargeTag = when (cf.rechargeOn) {
                    CustomRecharge.SHORT_REST -> "Short Rest"
                    CustomRecharge.LONG_REST -> "Long Rest"
                    CustomRecharge.NONE -> "Manual"
                }
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cf.name, style = MaterialTheme.typography.bodyLarge, color = colors.parchmentText)
                            Text("${cf.source} · $rechargeTag", style = GrimoireTypeTokens.UiCaption, color = colors.mutedInk)
                        }
                        if (cf.hasUsesTracker) {
                            IconButton(onClick = { onSpendCustomFeature(cf.id) }, modifier = Modifier.size(32.dp)) {
                                Text("-", color = colors.parchmentText)
                            }
                            Text("${cf.usesRemaining}/${cf.maxUses}", style = MaterialTheme.typography.labelSmall, color = colors.brassGold)
                            IconButton(onClick = { onRestoreCustomFeature(cf.id) }, modifier = Modifier.size(32.dp)) {
                                Text("+", color = colors.parchmentText)
                            }
                        }
                        IconButton(onClick = { onRemoveCustomFeature(cf.id) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.common_remove), tint = colors.mutedInk, modifier = Modifier.size(16.dp))
                        }
                    }
                    if (cf.description.isNotBlank()) {
                        Text(cf.description, style = MaterialTheme.typography.bodyMedium, color = colors.mutedInk)
                    }
                }
                HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
            }
        }

        if (sheet.featIds.isNotEmpty()) {
            item {
                Text(stringResource(R.string.sheet_feats_section), style = MaterialTheme.typography.titleMedium, color = colors.parchmentText)
                Spacer(Modifier.height(6.dp))
                sheet.featIds.mapNotNull { pack.feats[it] }.forEach { feat ->
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text(feat.name, style = MaterialTheme.typography.bodyLarge, color = colors.parchmentText)
                        if (feat.summary.isNotBlank()) {
                            Text(feat.summary, style = MaterialTheme.typography.bodyMedium, color = colors.mutedInk)
                        }
                    }
                    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                }
            }
        }

        item {
            Text(stringResource(R.string.sheet_features_section), style = MaterialTheme.typography.titleMedium, color = colors.parchmentText)
            Spacer(Modifier.height(6.dp))
            species?.traits?.forEach { tr ->
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Text(tr.name, style = MaterialTheme.typography.bodyLarge, color = colors.parchmentText)
                    if (tr.description.isNotBlank()) {
                        Text(tr.description, style = MaterialTheme.typography.bodyMedium, color = colors.mutedInk)
                    }
                }
                HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
            }
            classFeatures.forEach { (title, desc) ->
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.parchmentText)
                    if (desc.isNotBlank()) {
                        Text(desc, style = MaterialTheme.typography.bodyMedium, color = colors.mutedInk, maxLines = 4, overflow = TextOverflow.Ellipsis)
                    }
                }
                HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
            }
        }
    }
}

@Composable
private fun GearSheetTab(
    pack: ContentPack,
    record: TabletopCharacterRecord,
    onUpdateCurrency: (CurrencyPouch) -> Unit,
    onToggleAttunement: (String) -> Unit,
    onAdjustInventoryQty: (String, Int) -> Unit,
    onEquipWeapon: (String, Boolean) -> Unit,
    onEquipArmor: (String?) -> Unit,
    onToggleShield: (Boolean) -> Unit,
    onUpdateNotes: (String) -> Unit,
    onOpenAddItem: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val sheet = record.sheet
    var notesDraft by remember(record.id) { mutableStateOf(record.notes) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(stringResource(R.string.sheet_currency_section), style = MaterialTheme.typography.titleMedium, color = colors.parchmentText)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CurrencyCell("CP", sheet.copperPieces, { onUpdateCurrency(sheet.currency.copy(cp = it)) }, Modifier.weight(1f))
                CurrencyCell("SP", sheet.silverPieces, { onUpdateCurrency(sheet.currency.copy(sp = it)) }, Modifier.weight(1f))
                CurrencyCell("GP", sheet.goldGp, { onUpdateCurrency(sheet.currency.copy(gp = it)) }, Modifier.weight(1f))
                CurrencyCell("PP", sheet.platinumPieces, { onUpdateCurrency(sheet.currency.copy(pp = it)) }, Modifier.weight(1f))
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.sheet_weapons_armor_section), style = MaterialTheme.typography.titleMedium, color = colors.parchmentText)
                TextButton(onClick = onOpenAddItem) {
                    Text(stringResource(R.string.sheet_add_item), style = MaterialTheme.typography.labelMedium, color = colors.brassGold)
                }
            }
            sheet.effectiveOwnedWeaponIds().mapNotNull { pack.weapons[it] }.forEach { w ->
                val equipped = sheet.mainWeaponId == w.id || sheet.offhandWeaponId == w.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { onEquipWeapon(w.id, false) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(w.name, style = MaterialTheme.typography.bodyLarge, color = colors.parchmentText)
                    Text(
                        text = if (equipped) stringResource(R.string.sheet_equipped) else "Equip",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (equipped) colors.brassGold else colors.mutedInk,
                    )
                }
                HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
            }
            sheet.effectiveOwnedArmorIds().mapNotNull { pack.armor[it] }.forEach { ar ->
                val equipped = sheet.equippedArmorId == ar.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { onEquipArmor(if (equipped) null else ar.id) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("${ar.name} (AC ${ar.baseAc})", style = MaterialTheme.typography.bodyLarge, color = colors.parchmentText)
                    Text(
                        text = if (equipped) stringResource(R.string.sheet_equipped) else "Equip",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (equipped) colors.brassGold else colors.mutedInk,
                    )
                }
                HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
            }
            if (sheet.effectiveOwnsShield()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { onToggleShield(!sheet.equippedShield) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Shield (+2 AC)", style = MaterialTheme.typography.bodyLarge, color = colors.parchmentText)
                    Text(
                        text = if (sheet.equippedShield) stringResource(R.string.sheet_equipped) else "Equip",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (sheet.equippedShield) colors.brassGold else colors.mutedInk,
                    )
                }
                HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
            }
        }

        item {
            Text(
                text = stringResource(R.string.sheet_attunement_section, sheet.attunedItemIds.size, CharacterSheet.MAX_ATTUNED_ITEMS),
                style = MaterialTheme.typography.titleMedium,
                color = colors.parchmentText,
            )
            Spacer(Modifier.height(6.dp))
            sheet.inventory.entries.forEach { (itemId, qty) ->
                val magicItem = pack.magicItems[itemId]
                val name = magicItem?.name
                    ?: pack.consumables[itemId]?.name
                    ?: pack.gear[itemId]?.name
                    ?: pack.tools[itemId]?.name
                    ?: CompendiumViewModel.formatTitleCase(itemId.substringAfterLast('.'))
                val attuned = itemId in sheet.attunedItemIds
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.bodyMedium, color = colors.parchmentText)
                        if (magicItem?.requiresAttunement == true) {
                            Text(
                                text = if (attuned) "Attuned" else "Requires attunement",
                                style = GrimoireTypeTokens.UiCaption,
                                color = if (attuned) colors.arcaneBlue else colors.mutedInk,
                                modifier = Modifier.clickable { onToggleAttunement(itemId) },
                            )
                        }
                    }
                    IconButton(onClick = { onAdjustInventoryQty(itemId, -1) }, modifier = Modifier.size(32.dp)) {
                        Text("-", color = colors.parchmentText)
                    }
                    Text("$qty", style = MaterialTheme.typography.labelSmall, color = colors.parchmentText)
                    IconButton(onClick = { onAdjustInventoryQty(itemId, 1) }, modifier = Modifier.size(32.dp)) {
                        Text("+", color = colors.parchmentText)
                    }
                }
                HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
            }
        }

        item {
            Text(stringResource(R.string.sheet_notes_section), style = MaterialTheme.typography.titleMedium, color = colors.parchmentText)
            Spacer(Modifier.height(6.dp))
            GrimoireTextField(
                value = notesDraft,
                onValueChange = {
                    notesDraft = it
                    onUpdateNotes(it)
                },
                label = stringResource(R.string.sheet_notes_hint),
                singleLine = false,
            )
        }
    }
}

@Composable
private fun CurrencyCell(
    label: String,
    value: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalGrimoireColors.current
    Surface(color = colors.vellumCard, shape = RoundedCornerShape(10.dp), modifier = modifier) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(label, style = GrimoireTypeTokens.MicroBadge, color = colors.mutedInk)
            Text("$value", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = colors.brassGold)
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "-",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.parchmentText,
                    modifier = Modifier
                        .clickable { onChange((value - 1).coerceAtLeast(0)) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
                Text(
                    text = "+",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.parchmentText,
                    modifier = Modifier
                        .clickable { onChange(value + 1) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AdjustHpSheet(
    title: String,
    currentHp: Int,
    maxHp: Int,
    tempHp: Int,
    onApplyDamage: (Int) -> Unit,
    onApplyHealing: (Int) -> Unit,
    onSetTempHp: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    var amountText by remember { mutableStateOf("5") }
    val amount = amountText.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.parchmentSurface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = colors.parchmentText)
            Text(
                text = "HP $currentHp/$maxHp" + if (tempHp > 0) " · Temp $tempHp" else "",
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedInk,
            )
            GrimoireTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = "Amount",
                keyboardType = KeyboardType.Number,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onApplyDamage(amount) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.crimsonHp, contentColor = colors.onCrimson),
                ) {
                    Text(stringResource(R.string.sheet_damage))
                }
                Button(
                    onClick = { onApplyHealing(amount) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeal, contentColor = colors.onEmerald),
                ) {
                    Text(stringResource(R.string.sheet_heal))
                }
            }
            OutlinedButton(
                onClick = { onSetTempHp(amount) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.borderSubtle),
            ) {
                Text(stringResource(R.string.sheet_set_temp_hp), color = colors.parchmentText)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TabletopDiceLogSheet(
    log: List<TabletopRollRecord>,
    onRollCustom: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var expr by remember { mutableStateOf("1d20") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.parchmentSurface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.sheet_dice_log), style = MaterialTheme.typography.headlineSmall, color = colors.parchmentText)
                if (log.isNotEmpty()) {
                    TextButton(onClick = onClear) {
                        Text(stringResource(R.string.sheet_clear_log), color = colors.mutedInk)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GrimoireTextField(
                    value = expr,
                    onValueChange = { expr = it },
                    label = stringResource(R.string.sheet_custom_roll_hint),
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { onRollCustom(expr) },
                    modifier = Modifier.heightIn(min = 52.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.brassGold, contentColor = colors.onBrass),
                ) {
                    Text(stringResource(R.string.common_roll))
                }
            }
            if (log.isEmpty()) {
                Text(
                    text = stringResource(R.string.sheet_dice_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedInk,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                ) {
                    items(log) { item ->
                        Text(
                            text = item.breakdown,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.parchmentText,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                        HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RestModalSheet(
    sheet: CharacterSheet,
    onShortRest: (Int) -> Unit,
    onLongRest: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    var diceToSpend by remember { mutableIntStateOf(if (sheet.hitDiceRemaining > 0) 1 else 0) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.parchmentSurface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.sheet_rest_title), style = MaterialTheme.typography.headlineSmall, color = colors.parchmentText)
            Text(stringResource(R.string.sheet_short_rest_desc), style = MaterialTheme.typography.bodyMedium, color = colors.mutedInk)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.sheet_hit_dice_spend, sheet.hitDiceRemaining), style = MaterialTheme.typography.bodyMedium, color = colors.parchmentText)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(onClick = { diceToSpend = (diceToSpend - 1).coerceAtLeast(0) }) { Text("-", color = colors.parchmentText) }
                    Text("$diceToSpend", style = MaterialTheme.typography.labelSmall, color = colors.brassGold)
                    IconButton(onClick = { diceToSpend = (diceToSpend + 1).coerceAtMost(sheet.hitDiceRemaining) }) { Text("+", color = colors.parchmentText) }
                }
            }
            OutlinedButton(
                onClick = { onShortRest(diceToSpend) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.borderSubtle),
            ) {
                Text(stringResource(R.string.sheet_short_rest), color = colors.parchmentText)
            }
            HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
            Text(stringResource(R.string.sheet_long_rest_desc), style = MaterialTheme.typography.bodyMedium, color = colors.mutedInk)
            Button(
                onClick = onLongRest,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeal, contentColor = colors.onEmerald),
            ) {
                Text(stringResource(R.string.sheet_long_rest))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun LevelUpModalSheet(
    pack: ContentPack,
    sheet: CharacterSheet,
    onConfirm: (LevelUpChoices) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val nextLevel = sheet.level + 1
    val cls = pack.classes[sheet.classId]
    val unlockLevel = cls?.subclasses?.firstOrNull()?.unlockLevel ?: 3
    val needsSubclass = sheet.subclassId == null && nextLevel >= unlockLevel && !cls?.subclasses.isNullOrEmpty()
    val isAsi = SrdMath.isAsiLevel(sheet.classId, nextLevel)
    var useFixedHp by remember { mutableStateOf(true) }
    var chosenSubclassId by remember { mutableStateOf(cls?.subclasses?.firstOrNull()?.id) }
    var asiAbility by remember { mutableStateOf(cls?.primaryAbilities?.firstOrNull() ?: Ability.STR) }
    val fixedGain = ((cls?.fixedHpPerLevel ?: 5) + sheet.abilityMod(Ability.CON)).coerceAtLeast(1)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.parchmentSurface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.sheet_level_up_title, sheet.level, nextLevel), style = MaterialTheme.typography.headlineSmall, color = colors.parchmentText)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectableTonalChip(
                    label = stringResource(R.string.sheet_level_up_fixed_hp, fixedGain),
                    selected = useFixedHp,
                    onClick = { useFixedHp = true },
                )
                SelectableTonalChip(
                    label = stringResource(R.string.sheet_level_up_roll_hp, cls?.hitDie ?: 8),
                    selected = !useFixedHp,
                    onClick = { useFixedHp = false },
                )
            }
            if (needsSubclass) {
                Text(stringResource(R.string.sheet_builder_subclass), style = MaterialTheme.typography.labelMedium, color = colors.mutedInk)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    cls.subclasses.forEach { sub ->
                        SelectableTonalChip(label = sub.name, selected = sub.id == chosenSubclassId, onClick = { chosenSubclassId = sub.id })
                    }
                }
            }
            if (isAsi) {
                Text(stringResource(R.string.sheet_builder_milestone_asi, nextLevel), style = MaterialTheme.typography.labelMedium, color = colors.mutedInk)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Ability.entries.forEach { ab ->
                        SelectableTonalChip(label = "+2 ${ab.name}", selected = asiAbility == ab, onClick = { asiAbility = ab })
                    }
                }
            }
            Button(
                onClick = {
                    onConfirm(
                        LevelUpChoices(
                            useFixedHp = useFixedHp,
                            chosenSubclassId = if (needsSubclass) chosenSubclassId else null,
                            asiBonuses = if (isAsi) mapOf(asiAbility to 2) else emptyMap(),
                        ),
                    )
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.brassGold, contentColor = colors.onBrass),
            ) {
                Text(stringResource(R.string.sheet_level_up_confirm, nextLevel))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddInventoryItemSheet(
    pack: ContentPack,
    onSelectItem: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    val allItems = remember(pack) {
        buildList {
            pack.weapons.values.forEach { add(Triple(it.id, it.name, "Weapon")) }
            pack.armor.values.forEach { add(Triple(it.id, it.name, "Armor")) }
            pack.consumables.values.forEach { add(Triple(it.id, it.name, "Consumable")) }
            pack.gear.values.forEach { add(Triple(it.id, it.name, "Gear")) }
            pack.tools.values.forEach { add(Triple(it.id, it.name, "Tool")) }
            pack.magicItems.values.forEach { add(Triple(it.id, it.name, it.rarity)) }
        }.sortedBy { it.second.lowercase() }
    }
    val filtered = remember(query, allItems) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) allItems.take(60) else allItems.filter { it.second.lowercase().contains(q) }.take(60)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.parchmentSurface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.sheet_add_item), style = MaterialTheme.typography.headlineSmall, color = colors.parchmentText)
            GrimoireTextField(value = query, onValueChange = { query = it }, label = "Search items...")
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                items(filtered, key = { it.first }) { (id, name, tag) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onSelectItem(id) }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(name, style = MaterialTheme.typography.bodyMedium, color = colors.parchmentText)
                        Text(tag, style = GrimoireTypeTokens.UiCaption, color = colors.mutedInk)
                    }
                    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                }
            }
        }
    }
}

private fun buildResourceTrackers(sheet: CharacterSheet): List<ResourceTrackerRow> = buildList {
    val lv = sheet.level
    when (sheet.classId) {
        "srd:class.barbarian" -> add(ResourceTrackerRow("rage", "Rage", sheet.rageUsesRemaining, SrdMath.barbarianMaxRages(lv)))
        "srd:class.fighter" -> {
            add(ResourceTrackerRow("second_wind", "Second Wind", sheet.featureUsesRemaining["second_wind"] ?: 0, SrdMath.fighterSecondWindMax(lv)))
            if (lv >= 2) add(ResourceTrackerRow("action_surge", "Action Surge", sheet.featureUsesRemaining["action_surge"] ?: 0, SrdMath.fighterActionSurgeMax(lv)))
            if (lv >= 9) add(ResourceTrackerRow("indomitable", "Indomitable", sheet.featureUsesRemaining["indomitable"] ?: 0, SrdMath.fighterIndomitableMax(lv)))
        }
        "srd:class.cleric" -> if (lv >= 2) {
            add(ResourceTrackerRow("channel_divinity", "Channel Divinity", sheet.featureUsesRemaining["channel_divinity"] ?: 0, SrdMath.clericChannelDivinityMax(lv)))
        }
        "srd:class.paladin" -> {
            add(ResourceTrackerRow("lay_on_hands", "Lay on Hands", sheet.layOnHandsPool, SrdMath.paladinLayOnHandsPool(lv)))
            if (lv >= 3) add(ResourceTrackerRow("channel_divinity", "Channel Divinity", sheet.featureUsesRemaining["channel_divinity"] ?: 0, SrdMath.paladinChannelDivinityMax(lv)))
        }
        "srd:class.ranger" -> add(ResourceTrackerRow("favored_enemy", "Hunter's Mark (Free)", sheet.favoredEnemyFreeCasts, SrdMath.rangerFavoredEnemyCasts(lv)))
        "srd:class.monk" -> if (lv >= 2) {
            add(ResourceTrackerRow("focus", "Focus Points", sheet.focusPointsRemaining, SrdMath.monkFocusPointsMax(lv)))
            add(ResourceTrackerRow("uncanny_metabolism", "Uncanny Metabolism", sheet.featureUsesRemaining["uncanny_metabolism"] ?: 0, 1))
        }
        "srd:class.wizard" -> add(ResourceTrackerRow("arcane_recovery", "Arcane Recovery", sheet.featureUsesRemaining["arcane_recovery"] ?: 0, 1))
        "srd:class.bard" -> add(ResourceTrackerRow("bardic_inspiration", "Bardic Inspiration", sheet.bardicInspirationRemaining, SrdMath.bardicInspirationMax(sheet.abilityMod(Ability.CHA))))
        "srd:class.sorcerer" -> {
            add(ResourceTrackerRow("innate_sorcery", "Innate Sorcery", sheet.innateSorceryUsesRemaining, SrdMath.innateSorceryMaxUses()))
            if (lv >= 2) add(ResourceTrackerRow("sorcery_points", "Sorcery Points", sheet.sorceryPointsRemaining, SrdMath.sorceryPointsMax(lv)))
        }
        "srd:class.warlock" -> if (lv >= 2) {
            add(ResourceTrackerRow("magical_cunning", "Magical Cunning", sheet.featureUsesRemaining["magical_cunning"] ?: 0, 1))
        }
        "srd:class.druid" -> if (lv >= 2) {
            add(ResourceTrackerRow("wild_shape", "Wild Shape", sheet.wildShapeUsesRemaining, SrdMath.wildShapeUsesMax(lv)))
        }
    }
    if (sheet.speciesId == "srd:species.orc") {
        add(ResourceTrackerRow("adrenaline_rush", "Adrenaline Rush", sheet.featureUsesRemaining["adrenaline_rush"] ?: 0, sheet.proficiencyBonus))
        add(ResourceTrackerRow("relentless_endurance", "Relentless Endurance", sheet.featureUsesRemaining["relentless_endurance"] ?: 0, 1))
    }
    if (sheet.speciesId == "srd:species.dragonborn") {
        add(ResourceTrackerRow("species_trait", "Breath Weapon", sheet.speciesTraitUsesRemaining, sheet.proficiencyBonus))
        if (lv >= 5) add(ResourceTrackerRow("draconic_flight", "Draconic Flight", sheet.featureUsesRemaining["draconic_flight"] ?: 0, 1))
    }
    if (sheet.speciesId == "srd:species.goliath") {
        add(ResourceTrackerRow("species_trait", "Giant Ancestry", sheet.speciesTraitUsesRemaining, sheet.proficiencyBonus))
        if (lv >= 5) add(ResourceTrackerRow("large_form", "Large Form", sheet.largeFormUsesRemaining, 1))
    }
}
