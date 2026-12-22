package tech.meguustudio.odyssey.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import tech.meguustudio.odyssey.R
import tech.meguustudio.odyssey.engine.character.CharacterBuilder
import tech.meguustudio.odyssey.engine.dice.DiceRoller
import tech.meguustudio.odyssey.engine.rules.*
import tech.meguustudio.odyssey.ui.theme.GrimoireColors
import tech.meguustudio.odyssey.ui.theme.GrimoireTypeTokens
import tech.meguustudio.odyssey.viewmodel.OdysseyUiState
import kotlin.math.roundToInt

private data class LineageOption(
    val id: String,
    val label: String,
    val detail: String,
)

private val draconicAncestries = listOf(
    LineageOption("brass", "Brass", "Fire"),
    LineageOption("gold", "Gold", "Fire"),
    LineageOption("red", "Red", "Fire"),
    LineageOption("silver", "Silver", "Cold"),
    LineageOption("white", "White", "Cold"),
    LineageOption("black", "Black", "Acid"),
    LineageOption("copper", "Copper", "Acid"),
    LineageOption("blue", "Blue", "Lightning"),
    LineageOption("bronze", "Bronze", "Lightning"),
    LineageOption("green", "Green", "Poison"),
)

private val elvenLineages = listOf(
    LineageOption("drow", "Drow", "120 ft Darkvision · Dancing Lights · Faerie Fire Lv 3 · Darkness Lv 5"),
    LineageOption("high_elf", "High Elf", "Prestidigitation · Detect Magic Lv 3 · Misty Step Lv 5"),
    LineageOption("wood_elf", "Wood Elf", "35 ft Speed · Druidcraft · Longstrider Lv 3 · Pass without Trace Lv 5"),
)

private val gnomishLineages = listOf(
    LineageOption("forest_gnome", "Forest Gnome", "Minor Illusion · Speak with Animals (PB/Long Rest)"),
    LineageOption("rock_gnome", "Rock Gnome", "Mending · Prestidigitation"),
)

private val giantAncestries = listOf(
    LineageOption("CLOUDS_JAUNT", "Cloud's Jaunt", "Bonus Action teleport between Zones"),
    LineageOption("FIRES_BURN", "Fire's Burn", "Add +1d10 Fire damage on hit"),
    LineageOption("FROSTS_CHILL", "Frost's Chill", "Add +1d6 Cold damage and reduce Speed by 10 ft"),
    LineageOption("HILLS_TUMBLE", "Hill's Tumble", "Knock a Large or smaller target Prone on hit"),
    LineageOption("STONES_ENDURANCE", "Stone's Endurance", "Reaction to reduce damage by 1d12 + CON"),
    LineageOption("STORMS_THUNDER", "Storm's Thunder", "Reaction to deal 1d8 Thunder after taking damage"),
)

private val fiendishLegacies = listOf(
    LineageOption("abyssal", "Abyssal", "Poison res · Poison Spray · Ray of Sickness Lv 3 · Hold Person Lv 5"),
    LineageOption("chthonic", "Chthonic", "Necrotic res · Chill Touch · False Life Lv 3 · Ray of Enfeeblement Lv 5"),
    LineageOption("infernal", "Infernal", "Fire res · Fire Bolt · Hellish Rebuke Lv 3 · Darkness Lv 5"),
)

private fun defaultLineageFor(speciesId: String): String? = when (speciesId) {
    "srd:species.dragonborn" -> "gold"
    "srd:species.elf" -> "high_elf"
    "srd:species.gnome" -> "forest_gnome"
    "srd:species.goliath" -> "STONES_ENDURANCE"
    "srd:species.tiefling" -> "infernal"
    else -> null
}

private fun lineageUsesSpellAbility(speciesId: String): Boolean =
    speciesId in setOf("srd:species.elf", "srd:species.gnome", "srd:species.tiefling")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharacterCreatorScreen(
    state: OdysseyUiState,
    onBack: () -> Unit,
    onOpenGlossary: (String) -> Unit,
    onFinish: (
        name: String,
        classId: String,
        speciesId: String,
        backgroundId: String,
        baseAbilities: Map<Ability, Int>,
        backgroundBonuses: Map<Ability, Int>,
        fightingStyleId: String?,
        speciesLineageId: String?,
        speciesSpellAbility: Ability?,
        startingPreparedSpellIds: Set<String>?,
        invocationChoices: Set<EldritchInvocation>,
        landTerrainChoice: LandTerrainType,
        primalOrderChoice: PrimalOrderChoice,
    ) -> Unit,
) {
    val pack = state.pack
    val classes = remember(pack) { pack.classes.values.toList() }
    val backgrounds = remember(pack) { pack.backgrounds.values.toList() }
    val speciesList = remember(pack) { pack.species.values.toList() }
    val fightingStyles = remember(pack) { pack.feats.values.filter { it.category == "FIGHTING_STYLE" } }

    var step by remember { mutableIntStateOf(1) }
    var heroName by remember { mutableStateOf("Aria") }
    var selectedClassId by remember { mutableStateOf("srd:class.fighter") }
    var selectedBackgroundId by remember { mutableStateOf("srd:background.soldier") }
    var selectedSpeciesId by remember { mutableStateOf("srd:species.human") }
    var selectedLineageId by remember(selectedSpeciesId) { mutableStateOf(defaultLineageFor(selectedSpeciesId)) }
    var selectedSpellAbility by remember { mutableStateOf(Ability.INT) }
    var selectedFightingStyleId by remember { mutableStateOf("srd:feat.defense") }
    var selectedInvocation by remember { mutableStateOf(EldritchInvocation.PACT_OF_THE_BLADE) }
    var selectedPrimalOrder by remember { mutableStateOf(PrimalOrderChoice.MAGICIAN) }
    var selectedLandTerrain by remember { mutableStateOf(LandTerrainType.ARID) }

    val hasStep5 = selectedClassId in setOf(
        "srd:class.fighter",
        "srd:class.cleric",
        "srd:class.wizard",
        "srd:class.paladin",
        "srd:class.ranger",
        "srd:class.bard",
        "srd:class.sorcerer",
        "srd:class.warlock",
        "srd:class.druid",
    )
    val totalSteps = if (hasStep5) 6 else 5
    val isReviewStep = step == totalSteps

    val currentBg = pack.backgrounds.getValue(selectedBackgroundId)
    var plusTwoAbility by remember(selectedBackgroundId) { mutableStateOf(currentBg.abilityScoreOptions[0]) }
    var plusOneAbility by remember(selectedBackgroundId) { mutableStateOf(currentBg.abilityScoreOptions[1]) }

    var currentArray by remember { mutableStateOf(CharacterBuilder.STANDARD_ARRAY) }
    var baseAbilities by remember(selectedClassId, currentArray) {
        mutableStateOf(CharacterBuilder.recommendedAssignment(selectedClassId, currentArray))
    }

    val backgroundBonuses = remember(plusTwoAbility, plusOneAbility, currentBg) {
        if (plusTwoAbility == plusOneAbility) {
            val fallback = currentBg.abilityScoreOptions.first { it != plusTwoAbility }
            mapOf(plusTwoAbility to 2, fallback to 1)
        } else {
            mapOf(plusTwoAbility to 2, plusOneAbility to 1)
        }
    }

    val classDef = pack.classes.getValue(selectedClassId)
    val isHalfCaster = selectedClassId in setOf("srd:class.paladin", "srd:class.ranger")
    val isFullCaster = selectedClassId in setOf(
        "srd:class.cleric",
        "srd:class.wizard",
        "srd:class.bard",
        "srd:class.sorcerer",
        "srd:class.warlock",
        "srd:class.druid",
    )
    val lv1CantripLimit = classDef.cantripsKnownByLevel[1] ?: 0
    val lv1SpellLimit = SrdMath.preparedSpellLimit(selectedClassId, 1)

    val classCantrips = remember(selectedClassId, pack) {
        pack.spells.values.filter { selectedClassId in it.classes && it.level == 0 }.sortedBy { it.name }
    }
    val classLv1Spells = remember(selectedClassId, pack) {
        pack.spells.values.filter { selectedClassId in it.classes && it.level == 1 }.sortedBy { it.name }
    }
    val alwaysStartingSpells = remember(selectedClassId, pack) {
        if (selectedClassId == "srd:class.ranger" && "srd:spell.hunters_mark" in pack.spells) {
            setOf("srd:spell.hunters_mark")
        } else {
            emptySet()
        }
    }
    var pickedCantrips by remember(selectedClassId) {
        mutableStateOf(classCantrips.take(lv1CantripLimit).map { it.id }.toSet())
    }
    var pickedLv1Spells by remember(selectedClassId) {
        mutableStateOf(
            classLv1Spells
                .filter { it.id !in alwaysStartingSpells }
                .take(lv1SpellLimit)
                .map { it.id }
                .toSet()
        )
    }

    val chosenStartingSpells: Set<String>? = if (isHalfCaster || isFullCaster) {
        pickedCantrips + pickedLv1Spells + alwaysStartingSpells
    } else {
        null
    }

    val step5Valid = when {
        step != 5 || !hasStep5 -> true
        isHalfCaster -> pickedLv1Spells.size == lv1SpellLimit
        isFullCaster -> pickedCantrips.size >= minOf(lv1CantripLimit, classCantrips.size) &&
            pickedLv1Spells.size == minOf(lv1SpellLimit, classLv1Spells.size)
        else -> true
    }

    Scaffold(
        containerColor = GrimoireColors.InkBg,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = GrimoireColors.ParchmentSurface),
                    navigationIcon = {
                        TextButton(onClick = { if (step > 1) step-- else onBack() }) {
                            Text(
                                text = if (step > 1) stringResource(R.string.common_back) else stringResource(R.string.common_cancel),
                                style = MaterialTheme.typography.labelLarge,
                                color = GrimoireColors.ParchmentText,
                            )
                        }
                    },
                    title = {
                        Text(
                            text = stringResource(R.string.arena_creator_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = GrimoireColors.ParchmentText,
                        )
                    },
                    actions = {
                        Text(
                            text = "$step / $totalSteps",
                            style = MaterialTheme.typography.labelSmall,
                            color = GrimoireColors.BrassGold,
                            modifier = Modifier.padding(end = 16.dp),
                        )
                    },
                )
                LinearProgressIndicator(
                    progress = { step.toFloat() / totalSteps.toFloat() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = GrimoireColors.BrassGold,
                    trackColor = GrimoireColors.DividerLine,
                )
            }
        },
        bottomBar = {
            Surface(color = GrimoireColors.ParchmentSurface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    if (!isReviewStep) {
                        Button(
                            onClick = { step++ },
                            enabled = step5Valid,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(stringResource(R.string.arena_creator_continue), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Button(
                            onClick = {
                                onFinish(
                                    heroName,
                                    selectedClassId,
                                    selectedSpeciesId,
                                    selectedBackgroundId,
                                    baseAbilities,
                                    backgroundBonuses,
                                    if (selectedClassId == "srd:class.fighter") selectedFightingStyleId else null,
                                    selectedLineageId,
                                    if (lineageUsesSpellAbility(selectedSpeciesId)) selectedSpellAbility else null,
                                    chosenStartingSpells,
                                    if (selectedClassId == "srd:class.warlock") setOf(selectedInvocation) else emptySet(),
                                    selectedLandTerrain,
                                    selectedPrimalOrder,
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(stringResource(R.string.arena_creator_start_delve), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 18.dp, bottom = 24.dp),
        ) {
            when {
                step == 1 -> {
                    item {
                        Text(stringResource(R.string.arena_creator_name_class), style = MaterialTheme.typography.headlineSmall, color = GrimoireColors.ParchmentText)
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = heroName,
                            onValueChange = { heroName = it },
                            label = { Text(stringResource(R.string.arena_creator_hero_name)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(20.dp))
                    }
                    classes.forEachIndexed { idx, cls ->
                        item(key = cls.id) {
                            if (idx > 0) HorizontalDivider(color = GrimoireColors.DividerLine)
                            val sub = cls.subclasses.firstOrNull()?.name.orEmpty()
                            val masteryCount = cls.weaponMasteryCountByLevel[1] ?: 0
                            val meta = buildList {
                                add("d${cls.hitDie} HP")
                                add(cls.primaryAbilities.joinToString("/"))
                                if (sub.isNotEmpty()) add("Lv 3 $sub")
                                if (masteryCount > 0) add("$masteryCount Masteries")
                            }.joinToString(" · ")
                            HairlineSelectRow(
                                selected = cls.id == selectedClassId,
                                title = cls.name,
                                subtitle = meta,
                                leadingIconRes = classIconRes(cls.id),
                                onClick = { selectedClassId = cls.id },
                            )
                        }
                    }
                }

                step == 2 -> {
                    item {
                        Text(stringResource(R.string.arena_creator_background), style = MaterialTheme.typography.headlineSmall, color = GrimoireColors.ParchmentText)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.arena_creator_background_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = GrimoireColors.MutedInk,
                        )
                        Spacer(Modifier.height(14.dp))
                    }
                    backgrounds.forEachIndexed { idx, bg ->
                        item(key = bg.id) {
                            if (idx > 0) HorizontalDivider(color = GrimoireColors.DividerLine)
                            val feat = pack.feats.getValue(bg.originFeatId)
                            HairlineSelectRow(
                                selected = bg.id == selectedBackgroundId,
                                title = bg.name,
                                subtitle = "${feat.name} · ${bg.skillProficiencies.joinToString(", ") { it.displayName() }}",
                                onClick = { selectedBackgroundId = bg.id },
                            )
                        }
                    }
                    item {
                        Spacer(Modifier.height(22.dp))
                        HorizontalDivider(color = GrimoireColors.DividerLine)
                        Spacer(Modifier.height(14.dp))
                        Text("Ability bonuses", style = MaterialTheme.typography.titleMedium, color = GrimoireColors.ParchmentText)
                        Spacer(Modifier.height(10.dp))
                        Text("+2 bonus", style = GrimoireTypeTokens.UiCaption, color = GrimoireColors.MutedInk)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            currentBg.abilityScoreOptions.forEach { ab ->
                                MinimalChoiceChip(
                                    label = "+2 ${ab.name}",
                                    selected = plusTwoAbility == ab,
                                    onClick = {
                                        plusTwoAbility = ab
                                        if (plusOneAbility == ab) {
                                            plusOneAbility = currentBg.abilityScoreOptions.first { it != ab }
                                        }
                                    },
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("+1 bonus", style = GrimoireTypeTokens.UiCaption, color = GrimoireColors.MutedInk)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            currentBg.abilityScoreOptions.filter { it != plusTwoAbility }.forEach { ab ->
                                MinimalChoiceChip(
                                    label = "+1 ${ab.name}",
                                    selected = plusOneAbility == ab,
                                    onClick = { plusOneAbility = ab },
                                )
                            }
                        }
                    }
                }

                step == 3 -> {
                    item {
                        Text(stringResource(R.string.arena_creator_species), style = MaterialTheme.typography.headlineSmall, color = GrimoireColors.ParchmentText)
                        Spacer(Modifier.height(10.dp))
                    }
                    speciesList.forEachIndexed { idx, sp ->
                        item(key = sp.id) {
                            if (idx > 0) HorizontalDivider(color = GrimoireColors.DividerLine)
                            val selected = sp.id == selectedSpeciesId
                            val vision = if (sp.darkvisionFt > 0) "Darkvision ${sp.darkvisionFt} ft" else "Normal vision"
                            val speed = "${sp.speedFt} ft"
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (selected) GrimoireColors.ParchmentSurface else GrimoireColors.InkBg),
                            ) {
                                HairlineSelectRow(
                                    selected = selected,
                                    title = sp.name,
                                    subtitle = "$speed · $vision",
                                    onClick = {
                                        selectedSpeciesId = sp.id
                                        selectedLineageId = defaultLineageFor(sp.id)
                                    },
                                )
                                if (selected) {
                                    Text(
                                        text = sp.summary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = GrimoireColors.MutedInk,
                                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                                    )
                                    SpeciesLineageInlinePicker(
                                        speciesId = sp.id,
                                        selectedLineageId = selectedLineageId,
                                        selectedSpellAbility = selectedSpellAbility,
                                        onSelectLineage = { selectedLineageId = it },
                                        onSelectSpellAbility = { selectedSpellAbility = it },
                                    )
                                }
                            }
                        }
                    }
                }

                step == 4 -> {
                    item {
                        Text(stringResource(R.string.arena_creator_abilities), style = MaterialTheme.typography.headlineSmall, color = GrimoireColors.ParchmentText)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    currentArray = CharacterBuilder.STANDARD_ARRAY
                                    baseAbilities = CharacterBuilder.recommendedAssignment(selectedClassId, currentArray)
                                },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = GrimoireColors.VellumElevated,
                                    contentColor = GrimoireColors.ParchmentText,
                                ),
                                modifier = Modifier.weight(1f),
                            ) { Text(stringResource(R.string.arena_creator_standard_array), style = MaterialTheme.typography.labelLarge) }
                            FilledTonalButton(
                                onClick = {
                                    currentArray = CharacterBuilder.rollAbilityArray(DiceRoller(System.currentTimeMillis()))
                                    baseAbilities = CharacterBuilder.recommendedAssignment(selectedClassId, currentArray)
                                },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = GrimoireColors.VellumElevated,
                                    contentColor = GrimoireColors.ParchmentText,
                                ),
                                modifier = Modifier.weight(1f),
                            ) { Text(stringResource(R.string.arena_creator_roll_4d6), style = MaterialTheme.typography.labelLarge) }
                        }
                        TextButton(onClick = { onOpenGlossary("srd:glossary.ability_scores") }) {
                            Text(stringResource(R.string.arena_creator_about_abilities), style = MaterialTheme.typography.labelMedium, color = GrimoireColors.BrassGold)
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    Ability.entries.forEachIndexed { idx, ab ->
                        item(key = ab.name) {
                            if (idx > 0) HorizontalDivider(color = GrimoireColors.DividerLine)
                            val base = baseAbilities[ab] ?: 10
                            val bgBonus = backgroundBonuses[ab] ?: 0
                            val total = (base + bgBonus).coerceAtMost(20)
                            val mod = Ability.modifier(total)
                            val sign = if (mod >= 0) "+$mod" else "$mod"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = if (bgBonus > 0) "${ab.name} (+$bgBonus)" else ab.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (bgBonus > 0) GrimoireColors.BrassGold else GrimoireColors.ParchmentText,
                                    )
                                    Text(
                                        text = "Base $base · Final $total ($sign)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GrimoireColors.MutedInk,
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        val other = Ability.entries[(idx + 1) % 6]
                                        val aVal = baseAbilities[ab] ?: 10
                                        val bVal = baseAbilities[other] ?: 10
                                        baseAbilities = baseAbilities + (ab to bVal) + (other to aVal)
                                    },
                                ) {
                                    Text(stringResource(R.string.arena_creator_swap), style = MaterialTheme.typography.labelLarge, color = GrimoireColors.BrassGold)
                                }
                            }
                        }
                    }
                }

                step == 5 && hasStep5 -> {
                    if (selectedClassId == "srd:class.fighter") {
                        item {
                            Text(stringResource(R.string.arena_creator_fighting_style), style = MaterialTheme.typography.headlineSmall, color = GrimoireColors.ParchmentText)
                            Spacer(Modifier.height(10.dp))
                        }
                        fightingStyles.forEachIndexed { idx, fs ->
                            item(key = fs.id) {
                                if (idx > 0) HorizontalDivider(color = GrimoireColors.DividerLine)
                                HairlineSelectRow(
                                    selected = fs.id == selectedFightingStyleId,
                                    title = fs.name,
                                    subtitle = fs.summary,
                                    onClick = { selectedFightingStyleId = fs.id },
                                )
                            }
                        }
                    } else {
                        item {
                            Text(stringResource(R.string.arena_creator_starting_spells), style = MaterialTheme.typography.headlineSmall, color = GrimoireColors.ParchmentText)
                            Spacer(Modifier.height(4.dp))
                            val subtitle = if (isHalfCaster) {
                                "Prepare $lv1SpellLimit Level 1 spells · 2 Level 1 Spell Slots"
                            } else {
                                "Choose cantrips and Level 1 spells (${pickedLv1Spells.size}/$lv1SpellLimit prepared)"
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = GrimoireColors.MutedInk,
                            )
                            Spacer(Modifier.height(14.dp))
                        }

                        if (selectedClassId == "srd:class.warlock") {
                            item {
                                Text(
                                    text = stringResource(R.string.sheet_builder_invocations, 1, 1),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = GrimoireColors.BrassGold,
                                )
                                Spacer(Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(EldritchInvocation.entries) { inv ->
                                        MinimalChoiceChip(
                                            label = inv.displayName,
                                            selected = selectedInvocation == inv,
                                            onClick = { selectedInvocation = inv },
                                        )
                                    }
                                }
                                Spacer(Modifier.height(16.dp))
                            }
                        }

                        if (selectedClassId == "srd:class.druid") {
                            item {
                                Text(
                                    text = stringResource(R.string.sheet_builder_primal_order),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = GrimoireColors.BrassGold,
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PrimalOrderChoice.entries.forEach { order ->
                                        MinimalChoiceChip(
                                            label = order.displayName,
                                            selected = selectedPrimalOrder == order,
                                            onClick = { selectedPrimalOrder = order },
                                        )
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = stringResource(R.string.sheet_builder_land_terrain),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = GrimoireColors.EmeraldHeal,
                                )
                                Spacer(Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(LandTerrainType.entries) { terrain ->
                                        MinimalChoiceChip(
                                            label = terrain.displayName,
                                            selected = selectedLandTerrain == terrain,
                                            onClick = { selectedLandTerrain = terrain },
                                        )
                                    }
                                }
                                Spacer(Modifier.height(16.dp))
                            }
                        }

                        if (alwaysStartingSpells.isNotEmpty()) {
                            alwaysStartingSpells.mapNotNull { pack.spells[it] }.forEach { spell ->
                                item(key = "always_${spell.id}") {
                                    Surface(
                                        color = GrimoireColors.EmeraldTint,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(spell.name, style = MaterialTheme.typography.titleMedium, color = GrimoireColors.ParchmentText)
                                                Text(
                                                    text = "Always prepared · 2 free casts",
                                                    style = GrimoireTypeTokens.UiCaption,
                                                    color = GrimoireColors.EmeraldHeal,
                                                )
                                            }
                                            CheckCircle(checked = true, activeColor = GrimoireColors.EmeraldHeal)
                                        }
                                    }
                                    Spacer(Modifier.height(12.dp))
                                }
                            }
                        }

                        if (isFullCaster && classCantrips.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Cantrips (${pickedCantrips.size}/$lv1CantripLimit)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = GrimoireColors.ArcaneBlue,
                                )
                                Spacer(Modifier.height(6.dp))
                            }
                            classCantrips.forEachIndexed { idx, spell ->
                                item(key = "cantrip_${spell.id}") {
                                    if (idx > 0) HorizontalDivider(color = GrimoireColors.DividerLine)
                                    val checked = spell.id in pickedCantrips
                                    SpellCheckRow(
                                        title = spell.name,
                                        summary = spell.summary,
                                        checked = checked,
                                        onClick = {
                                            pickedCantrips = when {
                                                checked -> pickedCantrips - spell.id
                                                pickedCantrips.size < lv1CantripLimit -> pickedCantrips + spell.id
                                                else -> pickedCantrips
                                            }
                                        },
                                    )
                                }
                            }
                            item { Spacer(Modifier.height(18.dp)) }
                        }

                        item {
                            Text(
                                text = "Level 1 spells (${pickedLv1Spells.size}/$lv1SpellLimit)",
                                style = MaterialTheme.typography.titleMedium,
                                color = GrimoireColors.ParchmentText,
                            )
                            Spacer(Modifier.height(6.dp))
                        }
                        val selectableLv1 = classLv1Spells.filter { it.id !in alwaysStartingSpells }
                        selectableLv1.forEachIndexed { idx, spell ->
                            item(key = "lv1_${spell.id}") {
                                if (idx > 0) HorizontalDivider(color = GrimoireColors.DividerLine)
                                val checked = spell.id in pickedLv1Spells
                                SpellCheckRow(
                                    title = spell.name,
                                    summary = spell.summary,
                                    checked = checked,
                                    onClick = {
                                        pickedLv1Spells = when {
                                            checked -> pickedLv1Spells - spell.id
                                            pickedLv1Spells.size < lv1SpellLimit -> pickedLv1Spells + spell.id
                                            else -> pickedLv1Spells
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                else -> {
                    val preview = CharacterBuilder.createCustom(
                        name = heroName,
                        classId = selectedClassId,
                        speciesId = selectedSpeciesId,
                        backgroundId = selectedBackgroundId,
                        baseAbilities = baseAbilities,
                        backgroundBonuses = backgroundBonuses,
                        pack = pack,
                        fightingStyleId = if (selectedClassId == "srd:class.fighter") selectedFightingStyleId else null,
                        speciesLineageId = selectedLineageId,
                        speciesSpellAbility = if (lineageUsesSpellAbility(selectedSpeciesId)) selectedSpellAbility else null,
                        startingPreparedSpellIds = chosenStartingSpells,
                        invocationChoices = if (selectedClassId == "srd:class.warlock") setOf(selectedInvocation) else emptySet(),
                        landTerrainChoice = selectedLandTerrain,
                        primalOrderChoice = selectedPrimalOrder,
                    )
                    val displayHp = (preview.maxHp * state.difficulty.heroHpMultiplier).roundToInt()

                    item {
                        Text(
                            text = stringResource(R.string.arena_creator_review, preview.name),
                            style = MaterialTheme.typography.headlineSmall,
                            color = GrimoireColors.ParchmentText,
                        )
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = GrimoireColors.ParchmentSurface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Lv 1 ${pack.classes.getValue(preview.classId).name} · ${pack.species.getValue(preview.speciesId).name} · ${pack.backgrounds.getValue(preview.backgroundId).name}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = GrimoireColors.BrassGold,
                                )
                                Text(
                                    text = "HP $displayHp (${state.difficulty.displayName}) · AC ${preview.armorClass(pack)} · Init +${preview.initiativeBonus()} · ${preview.goldGp} GP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GrimoireColors.ParchmentText,
                                )
                                preview.speciesLineageId?.let { lin ->
                                    Text(
                                        text = "Lineage: ${formatLineageDisplay(lin)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = GrimoireColors.MutedInk,
                                    )
                                }
                                HorizontalDivider(color = GrimoireColors.DividerLine)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Ability.entries.forEach { ab ->
                                        val m = preview.abilityMod(ab)
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(ab.name, style = GrimoireTypeTokens.UiCaption, color = GrimoireColors.MutedInk)
                                            Text(if (m >= 0) "+$m" else "$m", style = MaterialTheme.typography.labelSmall, color = GrimoireColors.BrassGold)
                                            Text("${preview.abilityScore(ab)}", style = MaterialTheme.typography.labelSmall, color = GrimoireColors.ParchmentText)
                                        }
                                    }
                                }
                                if (preview.activeMasteryWeaponIds.isNotEmpty()) {
                                    HorizontalDivider(color = GrimoireColors.DividerLine)
                                    Text(
                                        text = "Masteries: " + preview.activeMasteryWeaponIds.mapNotNull { pack.weapons[it] }.joinToString { "${it.name} (${it.mastery.displayName()})" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = GrimoireColors.ParchmentText,
                                    )
                                }
                                if (preview.preparedSpellIds.isNotEmpty()) {
                                    Text(
                                        text = "Spells: " + preview.preparedSpellIds.mapNotNull { pack.spells[it]?.name }.sorted().joinToString(", "),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = GrimoireColors.ParchmentText,
                                    )
                                }
                                val innate = preview.innateSpeciesSpellIds().mapNotNull { pack.spells[it]?.name }
                                if (innate.isNotEmpty()) {
                                    Text(
                                        text = "Innate: ${innate.joinToString(", ")}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = GrimoireColors.ArcaneBlue,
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

@Composable
private fun SpeciesLineageInlinePicker(
    speciesId: String,
    selectedLineageId: String?,
    selectedSpellAbility: Ability,
    onSelectLineage: (String) -> Unit,
    onSelectSpellAbility: (Ability) -> Unit,
) {
    val (heading, options) = when (speciesId) {
        "srd:species.dragonborn" -> "Draconic ancestry" to draconicAncestries
        "srd:species.elf" -> "Elven lineage" to elvenLineages
        "srd:species.gnome" -> "Gnomish lineage" to gnomishLineages
        "srd:species.goliath" -> "Giant ancestry" to giantAncestries
        "srd:species.tiefling" -> "Fiendish legacy" to fiendishLegacies
        else -> return
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(heading, style = GrimoireTypeTokens.UiCaption, color = GrimoireColors.BrassGold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(options, key = { it.id }) { opt ->
                MinimalChoiceChip(
                    label = opt.label,
                    selected = selectedLineageId == opt.id,
                    onClick = { onSelectLineage(opt.id) },
                )
            }
        }
        val activeOpt = options.find { it.id == selectedLineageId }
        if (activeOpt != null) {
            val preview = if (speciesId == "srd:species.dragonborn") {
                "Resistance: ${activeOpt.detail} · Breath: 1d10 ${activeOpt.detail}"
            } else {
                activeOpt.detail
            }
            Text(preview, style = MaterialTheme.typography.bodyMedium, color = GrimoireColors.ParchmentText)
        }
        if (lineageUsesSpellAbility(speciesId)) {
            Text(
                text = "Innate spellcasting ability",
                style = GrimoireTypeTokens.UiCaption,
                color = GrimoireColors.MutedInk,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Ability.INT, Ability.WIS, Ability.CHA).forEach { ab ->
                    MinimalChoiceChip(
                        label = ab.name,
                        selected = selectedSpellAbility == ab,
                        onClick = { onSelectSpellAbility(ab) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HairlineSelectRow(
    selected: Boolean,
    title: String,
    subtitle: String,
    leadingIconRes: Int? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(if (selected) GrimoireColors.ParchmentSurface else GrimoireColors.InkBg)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIconRes != null) {
            Icon(
                painter = painterResource(leadingIconRes),
                contentDescription = null,
                tint = if (selected) GrimoireColors.BrassGold else GrimoireColors.MutedInk,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) GrimoireColors.BrassGold else GrimoireColors.ParchmentText,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = GrimoireColors.MutedInk,
            )
        }
        CheckCircle(checked = selected, activeColor = GrimoireColors.BrassGold)
    }
}

@Composable
private fun SpellCheckRow(
    title: String,
    summary: String,
    checked: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (checked) GrimoireColors.ParchmentText else GrimoireColors.MutedInk,
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = GrimoireColors.MutedInk,
                maxLines = 2,
            )
        }
        CheckCircle(checked = checked, activeColor = GrimoireColors.ArcaneBlue)
    }
}

@Composable
private fun MinimalChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) GrimoireColors.BrassTint else GrimoireColors.VellumCard,
        onClick = onClick,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) GrimoireColors.BrassGold else GrimoireColors.MutedInk,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun CheckCircle(
    checked: Boolean,
    activeColor: androidx.compose.ui.graphics.Color,
) {
    Surface(
        shape = CircleShape,
        color = if (checked) activeColor else GrimoireColors.InkBg,
        border = if (checked) null else BorderStroke(1.5.dp, GrimoireColors.BorderSubtle),
        modifier = Modifier.size(20.dp),
    ) {
        if (checked) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(GrimoireColors.InkBg),
                )
            }
        }
    }
}

internal fun formatLineageDisplay(lineageId: String): String =
    lineageId.lowercase().split('_').joinToString(" ") { part ->
        part.replaceFirstChar { it.uppercase() }
    }
