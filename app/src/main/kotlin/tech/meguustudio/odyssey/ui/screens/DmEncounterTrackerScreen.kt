package tech.meguustudio.odyssey.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tech.meguustudio.odyssey.R
import tech.meguustudio.odyssey.engine.character.TabletopCharacterRecord
import tech.meguustudio.odyssey.engine.character.TabletopRollRecord
import tech.meguustudio.odyssey.engine.dm.DmCombatant
import tech.meguustudio.odyssey.engine.dm.DmCombatantSide
import tech.meguustudio.odyssey.engine.dm.DmEncounter
import tech.meguustudio.odyssey.engine.dm.DmEncounterBudget
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.pack.MonsterDef
import tech.meguustudio.odyssey.engine.rules.Ability
import tech.meguustudio.odyssey.engine.rules.Condition
import tech.meguustudio.odyssey.engine.rules.EncounterDifficulty
import tech.meguustudio.odyssey.engine.rules.displayName
import tech.meguustudio.odyssey.ui.theme.GrimoireTypeTokens
import tech.meguustudio.odyssey.ui.theme.LocalGrimoireColors
import tech.meguustudio.odyssey.viewmodel.CompendiumViewModel
import tech.meguustudio.odyssey.viewmodel.DmConcentrationPrompt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DmEncounterTrackerScreen(
    pack: ContentPack,
    encounter: DmEncounter,
    budget: DmEncounterBudget,
    partyCharacters: List<TabletopCharacterRecord>,
    diceLog: List<TabletopRollRecord>,
    concentrationPrompt: DmConcentrationPrompt?,
    onDismissConcentration: () -> Unit,
    onBack: () -> Unit,
    onOpenCompendium: () -> Unit,
    onAddPartyHero: (TabletopCharacterRecord) -> Unit,
    onAddMonster: (MonsterDef, Boolean) -> Unit,
    onAddCustomCombatant: (String, DmCombatantSide, Int, Int, Int, Int) -> Unit,
    onRemoveCombatant: (String) -> Unit,
    onSetInitiative: (String, Int) -> Unit,
    onRollAllInitiatives: () -> Unit,
    onSortInitiative: () -> Unit,
    onStartEncounter: () -> Unit,
    onNextTurn: () -> Unit,
    onPreviousTurn: () -> Unit,
    onApplyDamage: (String, Int) -> Unit,
    onApplyHealing: (String, Int) -> Unit,
    onSetTempHp: (String, Int) -> Unit,
    onToggleCondition: (String, Condition) -> Unit,
    onSetConcentration: (String, String?) -> Unit,
    onRollMonsterAbility: (MonsterDef, Ability) -> Unit,
    onRollMonsterAction: (MonsterDef, String, String) -> Unit,
    onRollCustomDice: (String) -> Unit,
    onClearDiceLog: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    var showAddSheet by remember { mutableStateOf(false) }
    var showDiceSheet by remember { mutableStateOf(false) }
    var editingCombatantId by remember { mutableStateOf<String?>(null) }
    var inspectingMonster by remember { mutableStateOf<MonsterDef?>(null) }
    val editingCombatant = encounter.combatants.firstOrNull { it.id == editingCombatantId }

    val diffColor = when (budget.difficulty) {
        EncounterDifficulty.LOW -> colors.emeraldHeal
        EncounterDifficulty.MODERATE -> colors.brassGold
        EncounterDifficulty.HIGH -> colors.crimsonHp
        null -> colors.mutedInk
    }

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
                    Text(
                        text = encounter.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    IconButton(onClick = onOpenCompendium) {
                        Icon(
                            painter = painterResource(R.drawable.ic_book_codex),
                            contentDescription = stringResource(R.string.compendium_title),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(onClick = { showAddSheet = true }) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.dm_add_combatant),
                        )
                    }
                },
            )
        },
        bottomBar = {
            Surface(color = colors.parchmentSurface, tonalElevation = 0.dp) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!encounter.started) {
                            OutlinedButton(
                                onClick = onRollAllInitiatives,
                                enabled = encounter.combatants.isNotEmpty(),
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, colors.borderSubtle),
                            ) {
                                Text(stringResource(R.string.dm_roll_initiative), color = colors.parchmentText)
                            }
                            Button(
                                onClick = onStartEncounter,
                                enabled = encounter.combatants.isNotEmpty(),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.brassGold, contentColor = colors.onBrass),
                            ) {
                                Text(stringResource(R.string.dm_start_encounter))
                            }
                        } else {
                            OutlinedButton(
                                onClick = onPreviousTurn,
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, colors.borderSubtle),
                            ) {
                                Text(stringResource(R.string.dm_previous), color = colors.parchmentText)
                            }
                            OutlinedButton(
                                onClick = onSortInitiative,
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, colors.borderSubtle),
                            ) {
                                Text(stringResource(R.string.dm_sort), color = colors.parchmentText)
                            }
                            Button(
                                onClick = onNextTurn,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.brassGold, contentColor = colors.onBrass),
                            ) {
                                Text(stringResource(R.string.dm_next_turn))
                            }
                        }
                    }
                }
            }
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

            Surface(
                color = colors.vellumCard,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.dm_xp_summary, encounter.round, budget.totalMonsterXp, budget.ratingLabel),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = diffColor,
                        )
                        if (budget.partySize > 0) {
                            Text(
                                text = stringResource(R.string.dm_budget_thresholds, budget.lowThreshold, budget.moderateThreshold, budget.highThreshold),
                                style = GrimoireTypeTokens.MicroBadge,
                                color = colors.mutedInk,
                            )
                        }
                    }
                    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                }
            }

            concentrationPrompt?.let { prompt ->
                Surface(
                    color = colors.arcaneTint,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(
                                R.string.dm_conc_prompt,
                                prompt.combatantName,
                                prompt.damageTaken,
                                prompt.dc,
                                prompt.spellName,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.arcaneBlue,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onDismissConcentration, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.common_close), tint = colors.arcaneBlue, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            if (encounter.combatants.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 40.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.dm_empty_roster),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.mutedInk,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(encounter.combatants, key = { _, c -> c.id }) { idx, combatant ->
                        val isActive = encounter.started && idx == encounter.activeIndex
                        val monsterDef = combatant.sourceMonsterId?.let { pack.monsters[it] }
                        CombatantRow(
                            combatant = combatant,
                            isActive = isActive,
                            hasStatBlock = monsterDef != null,
                            onInspectMonster = { monsterDef?.let { inspectingMonster = it } },
                            onEdit = { editingCombatantId = combatant.id },
                        )
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        AddCombatantSheet(
            pack = pack,
            partyCharacters = partyCharacters,
            onAddPartyHero = {
                onAddPartyHero(it)
                showAddSheet = false
            },
            onAddMonster = { monster, rollHp ->
                onAddMonster(monster, rollHp)
            },
            onAddCustom = { name, side, hp, ac, initBonus, xp ->
                onAddCustomCombatant(name, side, hp, ac, initBonus, xp)
                showAddSheet = false
            },
            onDismiss = { showAddSheet = false },
        )
    }

    editingCombatant?.let { c ->
        CombatantControlSheet(
            combatant = c,
            onSetInitiative = { onSetInitiative(c.id, it) },
            onApplyDamage = { onApplyDamage(c.id, it) },
            onApplyHealing = { onApplyHealing(c.id, it) },
            onSetTempHp = { onSetTempHp(c.id, it) },
            onToggleCondition = { onToggleCondition(c.id, it) },
            onSetConcentration = { onSetConcentration(c.id, it) },
            onRemove = {
                onRemoveCombatant(c.id)
                editingCombatantId = null
            },
            onDismiss = { editingCombatantId = null },
        )
    }

    inspectingMonster?.let { m ->
        InlineMonsterStatBlockSheet(
            monster = m,
            latestRoll = diceLog.firstOrNull(),
            onRollAbility = { onRollMonsterAbility(m, it) },
            onRollAction = { name, text -> onRollMonsterAction(m, name, text) },
            onDismiss = { inspectingMonster = null },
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
}

@Composable
private fun CombatantRow(
    combatant: DmCombatant,
    isActive: Boolean,
    hasStatBlock: Boolean,
    onInspectMonster: () -> Unit,
    onEdit: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val hpColor = when {
        combatant.isDefeated -> colors.crimsonHp
        combatant.isBloodied -> colors.amberWarn
        else -> colors.parchmentText
    }
    val subMeta = buildList {
        add("AC ${combatant.ac}")
        combatant.cr?.let { add("CR $it") }
        combatant.concentratingOn?.let { add("Conc: $it") }
        if (combatant.isDefeated) add("Down")
    }.joinToString(" · ")

    Surface(
        color = if (isActive) colors.parchmentSurface else colors.inkBg,
        shape = RoundedCornerShape(10.dp),
        border = if (isActive) BorderStroke(1.5.dp, colors.brassGold) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .clickable(onClick = onEdit)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = combatant.initiative.toString(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isActive) colors.brassGold else colors.mutedInk,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(34.dp),
                )
                Spacer(Modifier.width(8.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .then(if (hasStatBlock) Modifier.clickable(onClick = onInspectMonster) else Modifier),
                ) {
                    Text(
                        text = combatant.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (combatant.isDefeated) colors.disabledInk else colors.parchmentText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subMeta,
                        style = GrimoireTypeTokens.UiCaption,
                        color = colors.mutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (combatant.conditions.isNotEmpty()) {
                        Text(
                            text = combatant.conditions.joinToString(" · ") { it.displayName() },
                            style = GrimoireTypeTokens.MicroBadge,
                            color = colors.amberWarn,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${combatant.currentHp}/${combatant.maxHp}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = hpColor,
                    )
                    if (combatant.tempHp > 0) {
                        Text(
                            text = "+${combatant.tempHp} THP",
                            style = GrimoireTypeTokens.MicroBadge,
                            color = colors.emeraldHeal,
                        )
                    }
                }
            }
            if (!isActive) {
                HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddCombatantSheet(
    pack: ContentPack,
    partyCharacters: List<TabletopCharacterRecord>,
    onAddPartyHero: (TabletopCharacterRecord) -> Unit,
    onAddMonster: (MonsterDef, Boolean) -> Unit,
    onAddCustom: (String, DmCombatantSide, Int, Int, Int, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tab by remember { mutableIntStateOf(0) }
    var monsterQuery by remember { mutableStateOf("") }
    var rollMonsterHp by remember { mutableStateOf(false) }

    val monsters = remember(pack, monsterQuery) {
        val q = monsterQuery.trim().lowercase()
        pack.monsters.values
            .filter { q.isEmpty() || it.name.lowercase().contains(q) }
            .sortedBy { it.name.lowercase() }
            .take(80)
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.dm_add_combatant), style = MaterialTheme.typography.headlineSmall, color = colors.parchmentText)
            SecondaryTabRow(
                selectedTabIndex = tab,
                containerColor = colors.parchmentSurface,
                contentColor = colors.brassGold,
                indicator = { TabRowDefaults.SecondaryIndicator(modifier = Modifier.tabIndicatorOffset(tab, matchContentSize = false), color = colors.brassGold) },
                divider = { HorizontalDivider(color = colors.dividerLine, thickness = 1.dp) },
            ) {
                listOf(
                    stringResource(R.string.dm_add_tab_party),
                    stringResource(R.string.dm_add_tab_monsters),
                    stringResource(R.string.dm_add_tab_custom),
                ).forEachIndexed { idx, title ->
                    Tab(
                        selected = tab == idx,
                        onClick = { tab = idx },
                        text = {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (tab == idx) colors.brassGold else colors.mutedInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }

            when (tab) {
                0 -> {
                    if (partyCharacters.isEmpty()) {
                        Text(stringResource(R.string.dm_no_party_heroes), style = MaterialTheme.typography.bodyMedium, color = colors.mutedInk)
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                            items(partyCharacters, key = { it.id }) { rec ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .clickable { onAddPartyHero(rec) }
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("${rec.sheet.name} (Lv ${rec.sheet.level})", style = MaterialTheme.typography.bodyLarge, color = colors.parchmentText)
                                    Text("HP ${rec.sheet.currentHp}/${rec.sheet.maxHp}", style = MaterialTheme.typography.labelSmall, color = colors.mutedInk)
                                }
                                HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                            }
                        }
                    }
                }
                1 -> {
                    GrimoireTextField(
                        value = monsterQuery,
                        onValueChange = { monsterQuery = it },
                        label = stringResource(R.string.dm_search_monsters),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.dm_roll_hp), style = MaterialTheme.typography.bodyMedium, color = colors.parchmentText)
                        Switch(
                            checked = rollMonsterHp,
                            onCheckedChange = { rollMonsterHp = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = colors.onBrass, checkedTrackColor = colors.brassGold),
                        )
                    }
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp)) {
                        items(monsters, key = { it.id }) { m ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clickable { onAddMonster(m, rollMonsterHp) }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(m.name, style = MaterialTheme.typography.bodyLarge, color = colors.parchmentText)
                                    Text(
                                        text = "CR ${m.cr} · AC ${m.ac} · HP ${m.hpAverage} · ${m.xp} XP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.mutedInk,
                                    )
                                }
                                Text(stringResource(R.string.common_add), style = MaterialTheme.typography.labelMedium, color = colors.brassGold)
                            }
                            HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                        }
                    }
                }
                2 -> {
                    var name by remember { mutableStateOf("") }
                    var side by remember { mutableStateOf(DmCombatantSide.NPC) }
                    var hpText by remember { mutableStateOf("20") }
                    var acText by remember { mutableStateOf("12") }
                    var initText by remember { mutableStateOf("0") }
                    var xpText by remember { mutableStateOf("0") }

                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GrimoireTextField(value = name, onValueChange = { name = it }, label = stringResource(R.string.dm_custom_name))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SelectableTonalChip(stringResource(R.string.dm_custom_side_npc), side == DmCombatantSide.NPC) { side = DmCombatantSide.NPC }
                            SelectableTonalChip(stringResource(R.string.dm_custom_side_monster), side == DmCombatantSide.MONSTER) { side = DmCombatantSide.MONSTER }
                            SelectableTonalChip(stringResource(R.string.dm_custom_side_party), side == DmCombatantSide.PARTY) { side = DmCombatantSide.PARTY }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GrimoireTextField(hpText, { hpText = it }, stringResource(R.string.dm_custom_hp), Modifier.weight(1f), keyboardType = KeyboardType.Number)
                            GrimoireTextField(acText, { acText = it }, stringResource(R.string.dm_custom_ac), Modifier.weight(1f), keyboardType = KeyboardType.Number)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GrimoireTextField(initText, { initText = it }, stringResource(R.string.dm_custom_init), Modifier.weight(1f), keyboardType = KeyboardType.Number)
                            GrimoireTextField(xpText, { xpText = it }, stringResource(R.string.dm_custom_xp), Modifier.weight(1f), keyboardType = KeyboardType.Number)
                        }
                        Button(
                            onClick = {
                                if (name.isNotBlank()) {
                                    onAddCustom(
                                        name.trim(),
                                        side,
                                        hpText.toIntOrNull() ?: 20,
                                        acText.toIntOrNull() ?: 12,
                                        initText.toIntOrNull() ?: 0,
                                        xpText.toIntOrNull() ?: 0,
                                    )
                                }
                            },
                            enabled = name.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.brassGold, contentColor = colors.onBrass),
                        ) {
                            Text(stringResource(R.string.common_add))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CombatantControlSheet(
    combatant: DmCombatant,
    onSetInitiative: (Int) -> Unit,
    onApplyDamage: (Int) -> Unit,
    onApplyHealing: (Int) -> Unit,
    onSetTempHp: (Int) -> Unit,
    onToggleCondition: (Condition) -> Unit,
    onSetConcentration: (String?) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amountText by remember { mutableStateOf("5") }
    var initText by remember(combatant.id, combatant.initiative) { mutableStateOf(combatant.initiative.toString()) }
    var concText by remember(combatant.id, combatant.concentratingOn) { mutableStateOf(combatant.concentratingOn ?: "") }
    val amount = amountText.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(combatant.name, style = MaterialTheme.typography.headlineSmall, color = colors.parchmentText)
                    Text(
                        text = "HP ${combatant.currentHp}/${combatant.maxHp}" + if (combatant.tempHp > 0) " · Temp ${combatant.tempHp}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedInk,
                    )
                }
                IconButton(onClick = onRemove) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.common_remove), tint = colors.crimsonHp)
                }
            }

            GrimoireTextField(amountText, { amountText = it }, "Amount", keyboardType = KeyboardType.Number)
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
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.borderSubtle),
            ) {
                Text(stringResource(R.string.sheet_set_temp_hp), color = colors.parchmentText)
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GrimoireTextField(
                    value = initText,
                    onValueChange = { initText = it },
                    label = stringResource(R.string.dm_set_initiative),
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { initText.trim().toIntOrNull()?.let(onSetInitiative) }) {
                    Text(stringResource(R.string.common_apply), color = colors.brassGold)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GrimoireTextField(
                    value = concText,
                    onValueChange = { concText = it },
                    label = stringResource(R.string.dm_conc_label),
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onSetConcentration(concText.ifBlank { null }) }) {
                    Text(stringResource(R.string.common_save), color = colors.arcaneBlue)
                }
            }

            Text(stringResource(R.string.sheet_conditions_section), style = MaterialTheme.typography.labelMedium, color = colors.mutedInk)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Condition.entries.forEach { cond ->
                    SelectableTonalChip(
                        label = cond.displayName(),
                        selected = cond in combatant.conditions,
                        onClick = { onToggleCondition(cond) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InlineMonsterStatBlockSheet(
    monster: MonsterDef,
    latestRoll: TabletopRollRecord?,
    onRollAbility: (Ability) -> Unit,
    onRollAction: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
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
            Text(monster.name, style = MaterialTheme.typography.headlineSmall, color = colors.parchmentText)
            Text(
                text = "${CompendiumViewModel.formatTitleCase(monster.size.name)} ${CompendiumViewModel.formatTitleCase(monster.creatureType.name)} · AC ${monster.ac} · HP ${monster.hpAverage} (${monster.hpDice}) · CR ${monster.cr} (${monster.xp} XP)",
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedInk,
            )
            Text(
                text = latestRoll?.breakdown ?: stringResource(R.string.dm_stat_block_hint),
                style = MaterialTheme.typography.labelSmall,
                color = if (latestRoll != null) colors.brassGold else colors.mutedInk,
            )

            Surface(color = colors.vellumCard, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Ability.entries.forEachIndexed { idx, ab ->
                        val score = monster.abilities[ab] ?: 10
                        val mod = Ability.modifier(score)
                        val modStr = if (mod >= 0) "+$mod" else "$mod"
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onRollAbility(ab) }
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(ab.name, style = GrimoireTypeTokens.MicroBadge, color = colors.mutedInk)
                            Text(modStr, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = colors.brassGold)
                            Text("$score", style = GrimoireTypeTokens.UiCaption, color = colors.parchmentText)
                        }
                        if (idx < Ability.entries.lastIndex) {
                            VerticalDivider(modifier = Modifier.height(30.dp), color = colors.dividerLine)
                        }
                    }
                }
            }

            if (monster.traitEntries.isNotEmpty()) {
                Text(stringResource(R.string.compendium_detail_traits), style = MaterialTheme.typography.titleMedium, color = colors.parchmentText)
                monster.traitEntries.forEach { tr ->
                    Text("${tr.name}. ${tr.text}", style = MaterialTheme.typography.bodyMedium, color = colors.mutedInk)
                    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                }
            }

            if (monster.actionEntries.isNotEmpty()) {
                Text(stringResource(R.string.compendium_detail_actions), style = MaterialTheme.typography.titleMedium, color = colors.parchmentText)
                monster.actionEntries.forEach { act ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onRollAction(act.name, act.text) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(act.name, style = MaterialTheme.typography.labelLarge, color = colors.parchmentText)
                            Text(act.text, style = MaterialTheme.typography.bodyMedium, color = colors.mutedInk)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.common_roll),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.brassGold,
                        )
                    }
                    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                }
            }
        }
    }
}
