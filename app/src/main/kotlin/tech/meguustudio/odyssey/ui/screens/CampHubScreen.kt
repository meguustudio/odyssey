package tech.meguustudio.odyssey.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tech.meguustudio.odyssey.R
import tech.meguustudio.odyssey.engine.character.CharacterBuilder
import tech.meguustudio.odyssey.engine.character.LevelUpChoices
import tech.meguustudio.odyssey.engine.rules.SrdMath
import tech.meguustudio.odyssey.ui.components.LevelUpWizardModal
import tech.meguustudio.odyssey.ui.components.QuartermasterBottomSheet
import tech.meguustudio.odyssey.ui.components.SpellPrepAndMasteryBottomSheet
import tech.meguustudio.odyssey.ui.theme.GrimoireColors
import tech.meguustudio.odyssey.ui.theme.GrimoireTypeTokens
import tech.meguustudio.odyssey.viewmodel.CampPrepMode
import tech.meguustudio.odyssey.viewmodel.OdysseyUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampHubScreen(
    state: OdysseyUiState,
    onOpenDrawer: () -> Unit,
    onOpenCodex: () -> Unit,
    onReturnToSlots: () -> Unit,
    onDescend: () -> Unit,
    onLongRest: () -> Unit,
    onOpenLevelUpModal: (String?) -> Unit,
    onCloseLevelUpModal: () -> Unit,
    onConfirmLevelUp: (String, LevelUpChoices) -> Unit,
    onOpenShop: () -> Unit,
    onCloseShop: () -> Unit,
    onSelectShopHero: (String) -> Unit,
    onBuyConsumable: (String, String) -> Unit,
    onBuyWeapon: (String, String) -> Unit,
    onBuyArmor: (String, String) -> Unit,
    onBuyShield: (String) -> Unit,
    onEquipWeapon: (String, String, Boolean) -> Unit,
    onEquipArmor: (String, String?) -> Unit,
    onToggleShield: (String, Boolean) -> Unit,
    onOpenSpellPrep: (CampPrepMode) -> Unit,
    onCloseSpellPrep: () -> Unit,
    onSelectSpellPrepMode: (CampPrepMode) -> Unit,
    onSelectSpellPrepHero: (String) -> Unit,
    onSaveSpells: (String, Set<String>) -> Unit,
    onSaveMasteries: (String, Set<String>) -> Unit,
    onRecruitCompanion: (String) -> Unit,
    onDismissCompanion: (String) -> Unit,
    onToggleAutoAlly: (String, Boolean) -> Unit,
) {
    val pack = state.pack
    val lead = state.leadHero ?: return
    var showTavernSheet by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = GrimoireColors.InkBg,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = GrimoireColors.ParchmentSurface),
                    title = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_campfire),
                                contentDescription = "Torchlit Camp",
                                tint = GrimoireColors.BrassGold,
                                modifier = Modifier.size(20.dp),
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.arena_camp_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = GrimoireColors.ParchmentText,
                                )
                                Text(
                                    text = "Slot ${state.activeSlotId} · Fl ${state.floorNumber} · ${lead.goldGp} GP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GrimoireColors.MutedInk,
                                )
                            }
                        }
                    },
                    actions = {
                        TextButton(onClick = onReturnToSlots, contentPadding = PaddingValues(horizontal = 8.dp)) {
                            Text(stringResource(R.string.arena_runs), style = MaterialTheme.typography.labelLarge, color = GrimoireColors.MutedInk)
                        }
                        TextButton(onClick = onOpenCodex, contentPadding = PaddingValues(horizontal = 8.dp)) {
                            Text(stringResource(R.string.arena_codex), style = MaterialTheme.typography.labelLarge, color = GrimoireColors.ParchmentText)
                        }
                        TextButton(onClick = onOpenDrawer, contentPadding = PaddingValues(horizontal = 8.dp)) {
                            Text(stringResource(R.string.arena_sheet), style = MaterialTheme.typography.labelLarge, color = GrimoireColors.BrassGold)
                        }
                    },
                )
                HorizontalDivider(color = GrimoireColors.DividerLine)
            }
        },
        bottomBar = {
            Surface(color = GrimoireColors.ParchmentSurface) {
                Button(
                    onClick = onDescend,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.arena_camp_enter_floor, state.floorNumber),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
        ) {
            state.statusBanner?.let { banner ->
                item {
                    Text(
                        text = banner,
                        style = MaterialTheme.typography.bodyMedium,
                        color = GrimoireColors.BrassGold,
                    )
                    Spacer(Modifier.height(14.dp))
                }
            }

            if (state.anyHeroCanLevelUp) {
                val readyHero = state.party.first { it.canLevelUp() }
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = GrimoireColors.EmeraldTint,
                        onClick = { onOpenLevelUpModal(readyHero.id) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_level_up),
                                    contentDescription = "Level up",
                                    tint = GrimoireColors.EmeraldHeal,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.arena_camp_level_up_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = GrimoireColors.EmeraldHeal,
                                    )
                                    Text(
                                        text = stringResource(R.string.arena_camp_level_up_body, readyHero.name, readyHero.level + 1),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = GrimoireColors.ParchmentText,
                                    )
                                }
                            }
                            TextButton(onClick = { onOpenLevelUpModal(readyHero.id) }) {
                                Text(stringResource(R.string.arena_camp_level_up_cta), style = MaterialTheme.typography.labelLarge, color = GrimoireColors.EmeraldHeal)
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }

            item {
                Text(
                    text = stringResource(R.string.arena_camp_party, state.party.size),
                    style = MaterialTheme.typography.headlineSmall,
                    color = GrimoireColors.ParchmentText,
                )
                Spacer(Modifier.height(8.dp))
            }

            items(state.party, key = { it.id }) { hero ->
                val idx = state.party.indexOf(hero)
                val cls = pack.classes.getValue(hero.classId)
                val subName = hero.subclassId?.let { sid -> cls.subclasses.find { it.id == sid }?.name }
                val nextXp = SrdMath.xpThresholdForLevel((hero.level + 1).coerceAtMost(5))
                val isLead = hero.id == lead.id

                Column {
                    if (idx > 0) HorizontalDivider(color = GrimoireColors.DividerLine)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${hero.name} · Lv ${hero.level} ${cls.name}${if (subName != null) " ($subName)" else ""}",
                                style = MaterialTheme.typography.titleMedium,
                                color = GrimoireColors.ParchmentText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (isLead) {
                                Text(
                                    text = stringResource(R.string.arena_camp_lead),
                                    style = GrimoireTypeTokens.UiCaption,
                                    color = GrimoireColors.BrassGold,
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                        Text(
                            text = "HP ${hero.currentHp}/${hero.maxHp} · AC ${hero.armorClass(pack)} · HD ${hero.hitDiceRemaining}/${hero.level} · XP ${hero.xp}/$nextXp",
                            style = MaterialTheme.typography.labelSmall,
                            color = GrimoireColors.MutedInk,
                        )

                        val resourceSummary = buildList {
                            if (hero.spellSlotsRemaining.isNotEmpty()) {
                                add("Slots " + hero.spellSlotsRemaining.entries.sortedBy { it.key }.joinToString(" ") { "Lv${it.key}:${it.value}" })
                            }
                            if (hero.classId == "srd:class.barbarian") {
                                add("Rage ${hero.rageUsesRemaining}/${SrdMath.barbarianMaxRages(hero.level)}")
                            }
                            if (hero.classId == "srd:class.monk" && hero.level >= 2) {
                                add("Focus ${hero.focusPointsRemaining}/${SrdMath.monkFocusPointsMax(hero.level)}")
                            }
                            if (hero.classId == "srd:class.paladin") {
                                add("LoH ${hero.layOnHandsPool}")
                            }
                            if (hero.classId == "srd:class.ranger") {
                                add("Mark ${hero.favoredEnemyFreeCasts}")
                            }
                            if (hero.classId == "srd:class.bard") {
                                val maxBi = SrdMath.bardicInspirationMax(hero.abilityMod(tech.meguustudio.odyssey.engine.rules.Ability.CHA))
                                add("BI ${hero.bardicInspirationRemaining}/$maxBi (${SrdMath.bardicInspirationDie(hero.level)})")
                            }
                            if (hero.classId == "srd:class.sorcerer" && hero.level >= 2) {
                                add("SP ${hero.sorceryPointsRemaining}/${SrdMath.sorceryPointsMax(hero.level)}")
                            }
                            if (hero.classId == "srd:class.warlock") {
                                val slotLvl = SrdMath.pactMagicSlots(hero.level).keys.firstOrNull() ?: 1
                                add("Pact ${hero.pactSlotsRemaining}/${SrdMath.pactMagicSlotCount(hero.level)} (Lv$slotLvl)")
                            }
                            if (hero.classId == "srd:class.druid" && hero.level >= 2) {
                                add("WS ${hero.wildShapeUsesRemaining}/${SrdMath.wildShapeUsesMax(hero.level)}")
                            }
                        }.joinToString(" · ")
                        if (resourceSummary.isNotEmpty()) {
                            Text(
                                text = resourceSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = GrimoireColors.ArcaneBlue,
                            )
                        }

                        if (!isLead) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = GrimoireColors.ParchmentSurface,
                                ) {
                                    Row(modifier = Modifier.padding(2.dp)) {
                                        SegmentedModeButton(
                                            label = stringResource(R.string.arena_camp_manual),
                                            selected = !hero.autoAlly,
                                            onClick = { onToggleAutoAlly(hero.id, false) },
                                        )
                                        SegmentedModeButton(
                                            label = stringResource(R.string.arena_camp_auto),
                                            selected = hero.autoAlly,
                                            onClick = { onToggleAutoAlly(hero.id, true) },
                                        )
                                    }
                                }
                                TextButton(onClick = { onDismissCompanion(hero.id) }) {
                                    Text(
                                        text = stringResource(R.string.arena_camp_dismiss),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = GrimoireColors.MutedInk,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(22.dp))
                Text(
                    text = stringResource(R.string.arena_camp_services),
                    style = MaterialTheme.typography.headlineSmall,
                    color = GrimoireColors.ParchmentText,
                )
                Spacer(Modifier.height(10.dp))

                val hasCaster = state.party.any { SrdMath.preparedSpellLimit(it.classId, it.level) > 0 }
                val hasMasteryUser = state.party.any {
                    (pack.classes[it.classId]?.weaponMasteryCountByLevel?.get(it.level) ?: 0) > 0
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CampServiceTile(
                            label = stringResource(R.string.arena_camp_long_rest),
                            iconRes = R.drawable.ic_campfire,
                            accent = GrimoireColors.BrassGold,
                            onClick = onLongRest,
                            modifier = Modifier.weight(1f),
                        )
                        CampServiceTile(
                            label = stringResource(R.string.arena_camp_quartermaster),
                            iconRes = R.drawable.ic_bag_gear,
                            accent = GrimoireColors.BrassGold,
                            onClick = onOpenShop,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (hasCaster || hasMasteryUser) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (hasCaster) {
                                CampServiceTile(
                                    label = stringResource(R.string.arena_camp_prepare_spells),
                                    iconRes = R.drawable.ic_spark,
                                    accent = GrimoireColors.ArcaneBlue,
                                    onClick = { onOpenSpellPrep(CampPrepMode.SPELLS) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (hasMasteryUser) {
                                CampServiceTile(
                                    label = stringResource(R.string.arena_camp_swap_masteries),
                                    iconRes = R.drawable.ic_sword,
                                    accent = GrimoireColors.BrassGold,
                                    onClick = { onOpenSpellPrep(CampPrepMode.MASTERIES) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (hasCaster xor hasMasteryUser) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                    CampServiceTile(
                        label = if (state.party.size == 1) {
                            stringResource(R.string.arena_camp_recruit_solo)
                        } else {
                            stringResource(R.string.arena_camp_recruit_party, state.party.size)
                        },
                        iconRes = R.drawable.ic_auto_ally,
                        accent = GrimoireColors.EmeraldHeal,
                        onClick = { showTavernSheet = true },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (showTavernSheet) {
        TavernRosterBottomSheet(
            state = state,
            onDismiss = { showTavernSheet = false },
            onRecruit = { pregenId ->
                onRecruitCompanion(pregenId)
                showTavernSheet = false
            },
        )
    }

    state.levelUpTargetHeroId?.let { heroId ->
        val targetHero = state.party.find { it.id == heroId }
        if (targetHero != null && targetHero.canLevelUp()) {
            LevelUpWizardModal(
                hero = targetHero,
                pack = pack,
                difficulty = state.difficulty,
                onDismiss = onCloseLevelUpModal,
                onConfirm = { choices -> onConfirmLevelUp(heroId, choices) },
            )
        }
    }

    if (state.showShopSheet) {
        QuartermasterBottomSheet(
            state = state,
            onDismiss = onCloseShop,
            onSelectHero = onSelectShopHero,
            onBuyConsumable = onBuyConsumable,
            onBuyWeapon = onBuyWeapon,
            onBuyArmor = onBuyArmor,
            onBuyShield = onBuyShield,
            onEquipWeapon = onEquipWeapon,
            onEquipArmor = onEquipArmor,
            onToggleShield = onToggleShield,
        )
    }

    if (state.showSpellPrepSheet) {
        SpellPrepAndMasteryBottomSheet(
            state = state,
            onDismiss = onCloseSpellPrep,
            onSelectMode = onSelectSpellPrepMode,
            onSelectHero = onSelectSpellPrepHero,
            onSaveSpells = onSaveSpells,
            onSaveMasteries = onSaveMasteries,
        )
    }
}

@Composable
private fun SegmentedModeButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (selected) GrimoireColors.VellumElevated else GrimoireColors.ParchmentSurface,
        onClick = onClick,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) GrimoireColors.ParchmentText else GrimoireColors.MutedInk,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun CampServiceTile(
    label: String,
    iconRes: Int,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = GrimoireColors.VellumCard,
        onClick = onClick,
        modifier = modifier.height(52.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = GrimoireColors.ParchmentText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TavernRosterBottomSheet(
    state: OdysseyUiState,
    onDismiss: () -> Unit,
    onRecruit: (String) -> Unit,
) {
    val pack = state.pack
    val canRecruit = state.party.size < 4
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = GrimoireColors.ParchmentSurface,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(bottom = 28.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.arena_camp_recruit_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = GrimoireColors.ParchmentText,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (canRecruit) {
                        stringResource(R.string.arena_camp_recruit_desc, state.party.size)
                    } else {
                        stringResource(R.string.arena_camp_recruit_full)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = GrimoireColors.MutedInk,
                )
                Spacer(Modifier.height(12.dp))
            }

            items(pack.encounters.pregenHeroes, key = { it.id }) { pregen ->
                val idx = pack.encounters.pregenHeroes.indexOf(pregen)
                val preview = CharacterBuilder.fromPregen(pregen.id, pack)
                val cls = pack.classes.getValue(pregen.classId)
                val sp = pack.species.getValue(pregen.speciesId)
                val displayHp = (preview.maxHp * state.difficulty.heroHpMultiplier).roundToInt()
                Column {
                    if (idx > 0) HorizontalDivider(color = GrimoireColors.DividerLine)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = canRecruit) { onRecruit(pregen.id) }
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painterResource(classIconRes(cls.id)),
                            contentDescription = cls.name,
                            tint = if (canRecruit) GrimoireColors.BrassGold else GrimoireColors.DisabledInk,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${pregen.name} · ${cls.name} (${sp.name})",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (canRecruit) GrimoireColors.ParchmentText else GrimoireColors.DisabledInk,
                            )
                            Text(
                                text = pregenHook(cls.id),
                                style = MaterialTheme.typography.bodyMedium,
                                color = GrimoireColors.MutedInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "HP $displayHp",
                                style = MaterialTheme.typography.labelSmall,
                                color = GrimoireColors.MutedInk,
                            )
                            Text(
                                text = stringResource(R.string.common_add),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (canRecruit) GrimoireColors.BrassGold else GrimoireColors.DisabledInk,
                            )
                        }
                    }
                }
            }
        }
    }
}
