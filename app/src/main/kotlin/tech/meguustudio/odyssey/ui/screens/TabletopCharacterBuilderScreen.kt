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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import tech.meguustudio.odyssey.R
import tech.meguustudio.odyssey.engine.character.CharacterBuilder
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.rules.Ability
import tech.meguustudio.odyssey.engine.rules.EldritchInvocation
import tech.meguustudio.odyssey.engine.rules.HunterPreyChoice
import tech.meguustudio.odyssey.engine.rules.LandTerrainType
import tech.meguustudio.odyssey.engine.rules.MetamagicOption
import tech.meguustudio.odyssey.engine.rules.PrimalOrderChoice
import tech.meguustudio.odyssey.engine.rules.Skill
import tech.meguustudio.odyssey.engine.rules.SrdMath
import tech.meguustudio.odyssey.engine.rules.displayName
import tech.meguustudio.odyssey.ui.theme.LocalGrimoireColors
import tech.meguustudio.odyssey.viewmodel.CharacterAsiMilestoneChoice
import tech.meguustudio.odyssey.viewmodel.CharacterCreationDraft
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TabletopCharacterBuilderScreen(
    pack: ContentPack,
    onRollAbilities: () -> List<Int>,
    onCancel: () -> Unit,
    onCreate: (CharacterCreationDraft) -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val classes = remember(pack) { pack.classes.values.sortedBy { it.name.lowercase() } }
    val speciesList = remember(pack) { pack.species.values.sortedBy { it.name.lowercase() } }
    val backgrounds = remember(pack) { pack.backgrounds.values.sortedBy { it.name.lowercase() } }
    val fightingStyles = remember(pack) { pack.feats.values.filter { it.category.equals("FIGHTING_STYLE", true) } }
    val generalFeats = remember(pack) {
        pack.feats.values.filter {
            it.category.equals("ORIGIN", true) || it.category.equals("GENERAL", true) || it.category.equals("EPIC_BOON", true)
        }.sortedBy { it.name.lowercase() }
    }

    var name by remember { mutableStateOf("") }
    var selectedClassId by remember { mutableStateOf(classes.firstOrNull()?.id ?: "srd:class.fighter") }
    var targetLevel by remember { mutableIntStateOf(1) }
    var selectedSubclassId by remember(selectedClassId) {
        mutableStateOf(pack.classes[selectedClassId]?.subclasses?.firstOrNull()?.id)
    }
    var selectedSpeciesId by remember { mutableStateOf(speciesList.firstOrNull { it.id == "srd:species.human" }?.id ?: speciesList.firstOrNull()?.id ?: "srd:species.human") }
    val selectedSpecies = pack.species[selectedSpeciesId]
    var selectedLineageId by remember(selectedSpeciesId) {
        mutableStateOf(selectedSpecies?.lineages?.firstOrNull()?.id)
    }
    var speciesSpellAbility by remember { mutableStateOf(Ability.INT) }
    var selectedBackgroundId by remember {
        mutableStateOf(backgrounds.firstOrNull { it.id == "srd:background.soldier" }?.id ?: backgrounds.firstOrNull()?.id ?: "srd:background.soldier")
    }
    val selectedBackground = pack.backgrounds[selectedBackgroundId]
    var bgBonusPlus2 by remember(selectedBackgroundId) {
        mutableStateOf(selectedBackground?.abilityScoreOptions?.firstOrNull() ?: Ability.STR)
    }
    var bgBonusPlus1 by remember(selectedBackgroundId) {
        mutableStateOf(selectedBackground?.abilityScoreOptions?.getOrNull(1) ?: Ability.CON)
    }
    var baseAbilities by remember(selectedClassId) {
        mutableStateOf(CharacterBuilder.recommendedAssignment(selectedClassId, CharacterBuilder.STANDARD_ARRAY))
    }
    val selectedClass = pack.classes[selectedClassId]
    var chosenSkills by remember(selectedClassId) {
        mutableStateOf(selectedClass?.skillPool?.take(selectedClass.skillChoiceCount)?.toSet().orEmpty())
    }
    var fightingStyleId by remember { mutableStateOf("srd:feat.defense") }
    var metamagicChoices by remember { mutableStateOf(setOf(MetamagicOption.CAREFUL, MetamagicOption.QUICKENED)) }
    var invocationChoices by remember { mutableStateOf(setOf(EldritchInvocation.PACT_OF_THE_BLADE)) }
    var primalOrderChoice by remember { mutableStateOf(PrimalOrderChoice.MAGICIAN) }
    var landTerrainChoice by remember { mutableStateOf(LandTerrainType.ARID) }
    var hunterPreyChoice by remember { mutableStateOf(HunterPreyChoice.COLOSSUS_SLAYER) }
    var milestoneChoices by remember(selectedClassId) { mutableStateOf<Map<Int, CharacterAsiMilestoneChoice>>(emptyMap()) }

    val maxCastableAtLevel = remember(selectedClassId, targetLevel, pack) {
        val cls = pack.classes[selectedClassId]
        val slots = cls?.spellSlotsByLevel?.get(targetLevel).orEmpty().ifEmpty {
            when (selectedClassId) {
                "srd:class.warlock" -> SrdMath.pactMagicSlots(targetLevel)
                "srd:class.paladin", "srd:class.ranger" -> SrdMath.halfCasterSpellSlots(targetLevel)
                else -> emptyMap()
            }
        }
        slots.keys.maxOrNull() ?: 0
    }
    val eligibleSpells = remember(selectedClassId, maxCastableAtLevel, pack) {
        if (selectedClass?.spellcastingAbility == null) emptyList()
        else pack.spells.values
            .filter { selectedClassId in it.classes && it.level <= maxCastableAtLevel }
            .sortedWith(compareBy<tech.meguustudio.odyssey.engine.pack.SpellDef> { it.level }.thenBy { it.name })
            .take(40)
    }
    var selectedSpellIds by remember(selectedClassId, maxCastableAtLevel) {
        mutableStateOf(eligibleSpells.take(if (selectedClass?.spellcastingAbility != null) 4 else 0).map { it.id }.toSet())
    }

    val backgroundBonuses = remember(bgBonusPlus2, bgBonusPlus1, selectedBackgroundId) {
        val allowed = selectedBackground?.abilityScoreOptions.orEmpty().toSet()
        buildMap {
            if (bgBonusPlus2 in allowed) put(bgBonusPlus2, 2)
            if (bgBonusPlus1 in allowed && bgBonusPlus1 != bgBonusPlus2) put(bgBonusPlus1, 1)
        }
    }
    val unlockLevel = selectedClass?.subclasses?.firstOrNull()?.unlockLevel ?: 3
    val asiLevels = remember(selectedClassId, targetLevel) {
        SrdMath.asiMilestoneLevels(selectedClassId).filter { it <= targetLevel }.sorted()
    }
    val maxInvocations = remember(targetLevel) { SrdMath.warlockInvocationsCount(targetLevel).coerceAtMost(EldritchInvocation.entries.size) }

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
                    IconButton(onClick = onCancel) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_cancel),
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.sheet_builder_title),
                        style = MaterialTheme.typography.headlineSmall,
                    )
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
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = onCancel,
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, colors.borderSubtle),
                        ) {
                            Text(
                                text = stringResource(R.string.common_cancel),
                                color = colors.parchmentText,
                            )
                        }
                        Button(
                            onClick = {
                                onCreate(
                                    CharacterCreationDraft(
                                        name = name.ifBlank { "Adventurer" },
                                        classId = selectedClassId,
                                        targetLevel = targetLevel,
                                        subclassId = if (targetLevel >= unlockLevel) selectedSubclassId else null,
                                        speciesId = selectedSpeciesId,
                                        speciesLineageId = selectedLineageId,
                                        speciesSpellAbility = if (selectedSpeciesId in setOf("srd:species.elf", "srd:species.gnome", "srd:species.tiefling")) {
                                            speciesSpellAbility
                                        } else {
                                            null
                                        },
                                        backgroundId = selectedBackgroundId,
                                        baseAbilities = baseAbilities,
                                        backgroundBonuses = backgroundBonuses,
                                        chosenSkillProficiencies = chosenSkills,
                                        fightingStyleId = if (selectedClassId in setOf("srd:class.fighter", "srd:class.paladin", "srd:class.ranger")) {
                                            fightingStyleId
                                        } else {
                                            null
                                        },
                                        metamagicChoices = metamagicChoices,
                                        invocationChoices = invocationChoices,
                                        primalOrderChoice = primalOrderChoice,
                                        landTerrainChoice = landTerrainChoice,
                                        hunterPreyChoice = hunterPreyChoice,
                                        milestoneChoices = milestoneChoices,
                                        startingPreparedSpellIds = selectedSpellIds.takeIf { eligibleSpells.isNotEmpty() },
                                    ),
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.brassGold,
                                contentColor = colors.onBrass,
                            ),
                        ) {
                            Text(
                                text = stringResource(R.string.sheet_builder_create_cta),
                                style = MaterialTheme.typography.labelLarge,
                            )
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
            contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BuilderSectionTitle(stringResource(R.string.sheet_builder_name))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = { Text(stringResource(R.string.sheet_builder_name_hint), color = colors.mutedInk) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.brassGold,
                            unfocusedBorderColor = colors.borderSubtle,
                            focusedTextColor = colors.parchmentText,
                            unfocusedTextColor = colors.parchmentText,
                            focusedContainerColor = colors.vellumCard,
                            unfocusedContainerColor = colors.vellumCard,
                        ),
                    )
                }
            }

            item {
                HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                Spacer(Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BuilderSectionTitle(stringResource(R.string.sheet_builder_level))
                        Text(
                            text = stringResource(R.string.sheet_builder_level_value, targetLevel),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.brassGold,
                        )
                    }
                    Slider(
                        value = targetLevel.toFloat(),
                        onValueChange = { targetLevel = it.roundToInt().coerceIn(1, 20) },
                        valueRange = 1f..20f,
                        steps = 18,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.brassGold,
                            activeTrackColor = colors.brassGold,
                            inactiveTrackColor = colors.vellumElevated,
                        ),
                    )
                }
            }

            item {
                HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                Spacer(Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BuilderSectionTitle(stringResource(R.string.sheet_builder_class))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        classes.forEach { cls ->
                            SelectableTonalChip(
                                label = cls.name,
                                selected = cls.id == selectedClassId,
                                onClick = { selectedClassId = cls.id },
                            )
                        }
                    }
                    if (selectedClass != null && targetLevel >= unlockLevel && selectedClass.subclasses.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        BuilderSubLabel(stringResource(R.string.sheet_builder_subclass))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            selectedClass.subclasses.forEach { sub ->
                                SelectableTonalChip(
                                    label = sub.name,
                                    selected = sub.id == selectedSubclassId,
                                    onClick = { selectedSubclassId = sub.id },
                                )
                            }
                        }
                    }
                }
            }

            if (selectedClassId in setOf("srd:class.fighter", "srd:class.paladin", "srd:class.ranger") && fightingStyles.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BuilderSubLabel(stringResource(R.string.sheet_builder_fighting_style))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            fightingStyles.forEach { style ->
                                SelectableTonalChip(
                                    label = style.name,
                                    selected = style.id == fightingStyleId,
                                    onClick = { fightingStyleId = style.id },
                                )
                            }
                        }
                    }
                }
            }

            if (selectedClassId == "srd:class.sorcerer" && targetLevel >= 2) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BuilderSubLabel(stringResource(R.string.sheet_builder_metamagic, metamagicChoices.size, 2))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetamagicOption.entries.forEach { opt ->
                                val selected = opt in metamagicChoices
                                SelectableTonalChip(
                                    label = "${opt.displayName} (${opt.sorceryPointCost})",
                                    selected = selected,
                                    onClick = {
                                        metamagicChoices = when {
                                            selected -> metamagicChoices - opt
                                            metamagicChoices.size < 2 -> metamagicChoices + opt
                                            else -> metamagicChoices
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (selectedClassId == "srd:class.warlock") {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BuilderSubLabel(stringResource(R.string.sheet_builder_invocations, invocationChoices.size, maxInvocations))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            EldritchInvocation.entries.forEach { inv ->
                                val selected = inv in invocationChoices
                                SelectableTonalChip(
                                    label = inv.displayName,
                                    selected = selected,
                                    onClick = {
                                        invocationChoices = when {
                                            selected && invocationChoices.size > 1 -> invocationChoices - inv
                                            !selected && invocationChoices.size < maxInvocations -> invocationChoices + inv
                                            else -> invocationChoices
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (selectedClassId == "srd:class.druid") {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BuilderSubLabel(stringResource(R.string.sheet_builder_primal_order))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimalOrderChoice.entries.forEach { order ->
                                SelectableTonalChip(
                                    label = order.displayName,
                                    selected = order == primalOrderChoice,
                                    onClick = { primalOrderChoice = order },
                                )
                            }
                        }
                        if (targetLevel >= 3) {
                            Spacer(Modifier.height(4.dp))
                            BuilderSubLabel(stringResource(R.string.sheet_builder_land_terrain))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                LandTerrainType.entries.forEach { terrain ->
                                    SelectableTonalChip(
                                        label = terrain.displayName,
                                        selected = terrain == landTerrainChoice,
                                        onClick = { landTerrainChoice = terrain },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (selectedClassId == "srd:class.ranger" && targetLevel >= 3) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BuilderSubLabel("Hunter's Prey")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SelectableTonalChip(
                                label = "Colossus Slayer",
                                selected = hunterPreyChoice == HunterPreyChoice.COLOSSUS_SLAYER,
                                onClick = { hunterPreyChoice = HunterPreyChoice.COLOSSUS_SLAYER },
                            )
                            SelectableTonalChip(
                                label = "Horde Breaker",
                                selected = hunterPreyChoice == HunterPreyChoice.HORDE_BREAKER,
                                onClick = { hunterPreyChoice = HunterPreyChoice.HORDE_BREAKER },
                            )
                        }
                    }
                }
            }

            item {
                HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                Spacer(Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BuilderSectionTitle(stringResource(R.string.sheet_builder_species))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        speciesList.forEach { sp ->
                            SelectableTonalChip(
                                label = sp.name,
                                selected = sp.id == selectedSpeciesId,
                                onClick = { selectedSpeciesId = sp.id },
                            )
                        }
                    }
                    if (selectedSpecies != null && selectedSpecies.lineages.isNotEmpty()) {
                        BuilderSubLabel(stringResource(R.string.sheet_builder_lineage))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            selectedSpecies.lineages.forEach { lin ->
                                SelectableTonalChip(
                                    label = lin.name,
                                    selected = lin.id == selectedLineageId,
                                    onClick = { selectedLineageId = lin.id },
                                )
                            }
                        }
                    }
                    if (selectedSpeciesId in setOf("srd:species.elf", "srd:species.gnome", "srd:species.tiefling")) {
                        BuilderSubLabel(stringResource(R.string.sheet_builder_innate_ability))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(Ability.INT, Ability.WIS, Ability.CHA).forEach { ab ->
                                SelectableTonalChip(
                                    label = ab.name,
                                    selected = ab == speciesSpellAbility,
                                    onClick = { speciesSpellAbility = ab },
                                )
                            }
                        }
                    }
                }
            }

            item {
                HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                Spacer(Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BuilderSectionTitle(stringResource(R.string.sheet_builder_background))
                    Text(
                        text = stringResource(R.string.sheet_builder_background_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedInk,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        backgrounds.forEach { bg ->
                            SelectableTonalChip(
                                label = bg.name,
                                selected = bg.id == selectedBackgroundId,
                                onClick = { selectedBackgroundId = bg.id },
                            )
                        }
                    }
                    if (selectedBackground != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("+2:", style = MaterialTheme.typography.labelSmall, color = colors.mutedInk)
                            selectedBackground.abilityScoreOptions.forEach { ab ->
                                SelectableTonalChip(
                                    label = ab.name,
                                    selected = ab == bgBonusPlus2,
                                    onClick = {
                                        bgBonusPlus2 = ab
                                        if (bgBonusPlus1 == ab) {
                                            bgBonusPlus1 = selectedBackground.abilityScoreOptions.firstOrNull { it != ab } ?: ab
                                        }
                                    },
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("+1:", style = MaterialTheme.typography.labelSmall, color = colors.mutedInk)
                            selectedBackground.abilityScoreOptions.filter { it != bgBonusPlus2 }.forEach { ab ->
                                SelectableTonalChip(
                                    label = ab.name,
                                    selected = ab == bgBonusPlus1,
                                    onClick = { bgBonusPlus1 = ab },
                                )
                            }
                        }
                    }
                }
            }

            item {
                HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                Spacer(Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BuilderSectionTitle(stringResource(R.string.sheet_builder_abilities))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SelectableTonalChip(
                                label = stringResource(R.string.sheet_builder_standard_array),
                                selected = false,
                                onClick = {
                                    baseAbilities = CharacterBuilder.recommendedAssignment(selectedClassId, CharacterBuilder.STANDARD_ARRAY)
                                },
                            )
                            SelectableTonalChip(
                                label = stringResource(R.string.sheet_builder_roll_4d6),
                                selected = false,
                                onClick = {
                                    baseAbilities = CharacterBuilder.recommendedAssignment(selectedClassId, onRollAbilities())
                                },
                            )
                        }
                    }
                    Surface(
                        color = colors.vellumCard,
                        shape = RoundedCornerShape(12.dp),
                        tonalElevation = 0.dp,
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Ability.entries.forEachIndexed { idx, ab ->
                                val base = baseAbilities[ab] ?: 10
                                val bgBonus = backgroundBonuses[ab] ?: 0
                                val total = (base + bgBonus).coerceIn(3, 20)
                                val mod = Ability.modifier(total)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = ab.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.parchmentText,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = if (bgBonus > 0) "$base+$bgBonus" else "$base",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.mutedInk,
                                        )
                                        Text(
                                            text = "$total (${if (mod >= 0) "+$mod" else "$mod"})",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = colors.brassGold,
                                        )
                                        IconButton(
                                            onClick = {
                                                baseAbilities = baseAbilities + (ab to (base - 1).coerceAtLeast(3))
                                            },
                                            modifier = Modifier.size(36.dp),
                                        ) {
                                            Text("-", style = MaterialTheme.typography.titleMedium, color = colors.parchmentText)
                                        }
                                        IconButton(
                                            onClick = {
                                                baseAbilities = baseAbilities + (ab to (base + 1).coerceAtMost(20))
                                            },
                                            modifier = Modifier.size(36.dp),
                                        ) {
                                            Text("+", style = MaterialTheme.typography.titleMedium, color = colors.parchmentText)
                                        }
                                    }
                                }
                                if (idx < Ability.entries.lastIndex) {
                                    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                                }
                            }
                        }
                    }
                }
            }

            if (selectedClass != null && selectedClass.skillPool.isNotEmpty()) {
                item {
                    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                    Spacer(Modifier.height(14.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BuilderSectionTitle(
                            stringResource(R.string.sheet_builder_skills, chosenSkills.size, selectedClass.skillChoiceCount),
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            selectedClass.skillPool.forEach { skill ->
                                val selected = skill in chosenSkills
                                SelectableTonalChip(
                                    label = skill.displayName(),
                                    selected = selected,
                                    onClick = {
                                        chosenSkills = when {
                                            selected -> chosenSkills - skill
                                            chosenSkills.size < selectedClass.skillChoiceCount -> chosenSkills + skill
                                            else -> chosenSkills
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (asiLevels.isNotEmpty()) {
                item {
                    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                    Spacer(Modifier.height(14.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        BuilderSectionTitle(stringResource(R.string.sheet_builder_milestones))
                        asiLevels.forEach { lv ->
                            val choice = milestoneChoices[lv] ?: CharacterAsiMilestoneChoice(asiAbility = selectedClass?.primaryAbilities?.firstOrNull() ?: Ability.STR)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                BuilderSubLabel(stringResource(R.string.sheet_builder_milestone_asi, lv))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Ability.entries.forEach { ab ->
                                        SelectableTonalChip(
                                            label = stringResource(R.string.sheet_builder_milestone_asi_option, ab.name),
                                            selected = choice.featId == null && choice.asiAbility == ab,
                                            onClick = {
                                                milestoneChoices = milestoneChoices + (lv to CharacterAsiMilestoneChoice(asiAbility = ab))
                                            },
                                        )
                                    }
                                    generalFeats.take(6).forEach { feat ->
                                        SelectableTonalChip(
                                            label = feat.name,
                                            selected = choice.featId == feat.id,
                                            onClick = {
                                                milestoneChoices = milestoneChoices + (lv to CharacterAsiMilestoneChoice(featId = feat.id))
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (eligibleSpells.isNotEmpty()) {
                item {
                    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                    Spacer(Modifier.height(14.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BuilderSectionTitle(stringResource(R.string.sheet_builder_spells))
                        Text(
                            text = stringResource(R.string.sheet_builder_spells_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.mutedInk,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            eligibleSpells.forEach { sp ->
                                val tag = if (sp.level == 0) "C" else "L${sp.level}"
                                SelectableTonalChip(
                                    label = "$tag ${sp.name}",
                                    selected = sp.id in selectedSpellIds,
                                    onClick = {
                                        selectedSpellIds = if (sp.id in selectedSpellIds) {
                                            selectedSpellIds - sp.id
                                        } else {
                                            selectedSpellIds + sp.id
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BuilderSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = LocalGrimoireColors.current.parchmentText,
    )
}

@Composable
private fun BuilderSubLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = LocalGrimoireColors.current.mutedInk,
    )
}

@Composable
internal fun SelectableTonalChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = colors.vellumElevated,
            labelColor = colors.mutedInk,
            selectedContainerColor = colors.brassTint,
            selectedLabelColor = colors.brassGold,
        ),
        border = if (selected) {
            FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = true,
                selectedBorderColor = colors.brassMuted,
                selectedBorderWidth = 1.dp,
            )
        } else {
            null
        },
    )
}
