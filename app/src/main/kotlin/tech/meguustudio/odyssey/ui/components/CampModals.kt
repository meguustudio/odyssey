package tech.meguustudio.odyssey.ui.components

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
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tech.meguustudio.odyssey.R
import tech.meguustudio.odyssey.engine.character.CharacterSheet
import tech.meguustudio.odyssey.engine.character.LevelUpChoices
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.rules.*
import tech.meguustudio.odyssey.ui.theme.GrimoireColors
import tech.meguustudio.odyssey.ui.theme.GrimoireTypeTokens
import tech.meguustudio.odyssey.viewmodel.CampPrepMode
import tech.meguustudio.odyssey.viewmodel.OdysseyUiState
import kotlin.math.roundToInt

private enum class QuartermasterTab { GEAR_BAG, WEAPONS, ARMOR, SUPPLIES }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LevelUpWizardModal(
    hero: CharacterSheet,
    pack: ContentPack,
    difficulty: GameDifficulty,
    onDismiss: () -> Unit,
    onConfirm: (LevelUpChoices) -> Unit,
) {
    val cls = pack.classes.getValue(hero.classId)
    val sp = pack.species.getValue(hero.speciesId)
    val nextLevel = (hero.level + 1).coerceAtMost(5)

    var useFixedHp by remember(hero.id, nextLevel) { mutableStateOf(true) }
    var lv4Mode by remember(hero.id, nextLevel) { mutableIntStateOf(0) } // 0 = ASI, 1 = Origin Feat, 2 = Grappler
    var asiBonuses by remember(hero.id, nextLevel) { mutableStateOf<Map<Ability, Int>>(emptyMap()) }
    val eligibleOriginFeats = remember(hero.id, hero.featIds, pack) {
        pack.feats.values.filter { it.category == "ORIGIN" && (it.repeatable || it.id !in hero.featIds) }
    }
    var selectedFeatId by remember(hero.id, nextLevel) { mutableStateOf(eligibleOriginFeats.firstOrNull()?.id) }
    var skilledPicks by remember(hero.id, nextLevel) { mutableStateOf<Set<Skill>>(emptySet()) }
    val canTakeGrappler = nextLevel == 4 &&
        "srd:feat.grappler" in pack.feats &&
        "srd:feat.grappler" !in hero.featIds &&
        (hero.abilityScore(Ability.STR) >= 13 || hero.abilityScore(Ability.DEX) >= 13)
    var grapplerBonusAbility by remember(hero.id, nextLevel) {
        mutableStateOf(
            if (hero.abilityScore(Ability.STR) >= hero.abilityScore(Ability.DEX) && hero.abilityScore(Ability.STR) < 20) {
                Ability.STR
            } else {
                Ability.DEX
            }
        )
    }

    val fightingStyles = remember(pack) { pack.feats.values.filter { it.category == "FIGHTING_STYLE" } }
    var chosenFightingStyleId by remember(hero.id, nextLevel) {
        mutableStateOf(if (hero.classId == "srd:class.ranger") "srd:feat.archery" else "srd:feat.defense")
    }
    val rangerExpertiseCandidates = remember(hero.id, hero.skillProficiencies, hero.skillExpertise) {
        hero.skillProficiencies.filter { it !in hero.skillExpertise }.sortedBy { it.name }
    }
    var chosenExpertiseSkill by remember(hero.id, nextLevel) {
        mutableStateOf(rangerExpertiseCandidates.firstOrNull())
    }
    val barbSkillCandidates = remember(hero.id, hero.skillProficiencies, cls) {
        cls.skillPool.filter { it !in hero.skillProficiencies }
    }
    var chosenBarbSkill by remember(hero.id, nextLevel) {
        mutableStateOf(barbSkillCandidates.firstOrNull())
    }
    var chosenHunterPrey by remember(hero.id, nextLevel) {
        mutableStateOf(hero.rangerHunterPreyChoice)
    }
    var chosenMetamagic by remember(hero.id, nextLevel) {
        mutableStateOf(
            hero.metamagicChoices.ifEmpty {
                setOf(MetamagicOption.QUICKENED, MetamagicOption.EMPOWERED)
            }
        )
    }
    var chosenInvocations by remember(hero.id, nextLevel) {
        mutableStateOf(
            hero.invocationChoices.ifEmpty {
                setOf(EldritchInvocation.PACT_OF_THE_BLADE)
            }
        )
    }
    var chosenLandTerrain by remember(hero.id, nextLevel) {
        mutableStateOf(hero.landTerrainChoice)
    }

    val maxCastableAtNext = cls.spellSlotsByLevel[nextLevel]?.keys?.maxOrNull() ?: 0
    val knownIds = remember(hero.id, hero.knownSpellIds, hero.preparedSpellIds) {
        hero.effectiveKnownSpellIds(pack)
    }
    val wizardLearnableSpells = remember(hero.id, nextLevel, pack) {
        if (hero.classId == "srd:class.wizard") {
            pack.spells.values
                .filter { hero.classId in it.classes && it.level in 1..maxCastableAtNext && it.id !in knownIds }
                .sortedWith(compareBy({ it.level }, { it.name }))
        } else {
            emptyList()
        }
    }
    var chosenWizardSpells by remember(hero.id, nextLevel) {
        mutableStateOf(wizardLearnableSpells.take(2).map { it.id }.toSet())
    }

    val resolvedSubclass = remember(hero.id, nextLevel, cls) {
        hero.subclassId?.let { sid -> cls.subclasses.find { it.id == sid } } ?: cls.subclasses.firstOrNull()
    }

    val previewAbilities = remember(hero.abilityScores, nextLevel, lv4Mode, asiBonuses, grapplerBonusAbility) {
        when {
            nextLevel == 4 && lv4Mode == 0 -> Ability.entries.associateWith { ab ->
                (hero.abilityScore(ab) + (asiBonuses[ab] ?: 0)).coerceAtMost(20)
            }
            nextLevel == 4 && lv4Mode == 2 -> Ability.entries.associateWith { ab ->
                (hero.abilityScore(ab) + if (ab == grapplerBonusAbility) 1 else 0).coerceAtMost(20)
            }
            else -> hero.abilityScores
        }
    }
    val oldConMod = hero.abilityMod(Ability.CON)
    val newConMod = Ability.modifier(previewAbilities.getValue(Ability.CON))
    val retroactiveCon = (newConMod - oldConMod).coerceAtLeast(0) * hero.level
    val fixedRawGain = (cls.fixedHpPerLevel + newConMod + sp.hpBonusPerLevel).coerceAtLeast(1) + retroactiveCon
    val scaledFixedGain = if (difficulty.heroHpMultiplier > 1.0) {
        (fixedRawGain * difficulty.heroHpMultiplier).roundToInt().coerceAtLeast(fixedRawGain)
    } else {
        fixedRawGain
    }
    val nextPb = SrdMath.proficiencyBonus(nextLevel)
    val nextSpellDc = cls.spellcastingAbility?.let { ab ->
        8 + nextPb + Ability.modifier(previewAbilities.getValue(ab))
    }

    val asiTotal = asiBonuses.values.sum()
    val skilledValid = selectedFeatId != "srd:feat.skilled" || skilledPicks.size == 3
    val lv4Valid = nextLevel != 4 || when (lv4Mode) {
        0 -> asiTotal == 2
        1 -> selectedFeatId != null && skilledValid
        2 -> canTakeGrappler && hero.abilityScore(grapplerBonusAbility) < 20
        else -> false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = GrimoireColors.ParchmentSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.90f)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_level_up),
                    contentDescription = "Level up",
                    tint = GrimoireColors.EmeraldHeal,
                    modifier = Modifier.size(22.dp),
                )
                Column {
                    Text(
                        text = "${hero.name} · Lv ${hero.level} to $nextLevel",
                        style = MaterialTheme.typography.headlineSmall,
                        color = GrimoireColors.ParchmentText,
                    )
                    Text(
                        text = "${cls.name} · ${sp.name}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = GrimoireColors.MutedInk,
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Hit points", style = MaterialTheme.typography.titleMedium, color = GrimoireColors.BrassGold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TonalSelectPill(
                                label = "Fixed (+$scaledFixedGain HP)",
                                selected = useFixedHp,
                                onClick = { useFixedHp = true },
                                modifier = Modifier.weight(1f),
                            )
                            TonalSelectPill(
                                label = "Roll 1d${cls.hitDie} + CON",
                                selected = !useFixedHp,
                                onClick = { useFixedHp = false },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                if (nextLevel == 2 && hero.classId in setOf("srd:class.paladin", "srd:class.ranger")) {
                    item {
                        HorizontalDivider(color = GrimoireColors.DividerLine)
                        Spacer(Modifier.height(14.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Fighting style", style = MaterialTheme.typography.titleMedium, color = GrimoireColors.BrassGold)
                            fightingStyles.forEach { fs ->
                                val picked = chosenFightingStyleId == fs.id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { chosenFightingStyleId = fs.id }
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(fs.name, style = MaterialTheme.typography.labelLarge, color = if (picked) GrimoireColors.BrassGold else GrimoireColors.ParchmentText)
                                        Text(fs.summary, style = MaterialTheme.typography.bodyMedium, color = GrimoireColors.MutedInk)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    SelectionDot(checked = picked, color = GrimoireColors.BrassGold)
                                }
                            }
                            if (hero.classId == "srd:class.ranger" && rangerExpertiseCandidates.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Text("Deft Explorer expertise", style = MaterialTheme.typography.titleMedium, color = GrimoireColors.EmeraldHeal)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(rangerExpertiseCandidates, key = { it.name }) { sk ->
                                        TonalSelectPill(
                                            label = sk.displayName(),
                                            selected = chosenExpertiseSkill == sk,
                                            activeColor = GrimoireColors.EmeraldHeal,
                                            activeBg = GrimoireColors.EmeraldTint,
                                            onClick = { chosenExpertiseSkill = sk },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (nextLevel == 2 && hero.classId in setOf("srd:class.sorcerer", "srd:class.warlock")) {
                    item {
                        HorizontalDivider(color = GrimoireColors.DividerLine)
                        Spacer(Modifier.height(14.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (hero.classId == "srd:class.sorcerer") {
                                Text("Metamagic (${chosenMetamagic.size}/2)", style = MaterialTheme.typography.titleMedium, color = GrimoireColors.ArcaneBlue)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(MetamagicOption.entries) { opt ->
                                        val selected = opt in chosenMetamagic
                                        TonalSelectPill(
                                            label = "${opt.displayName} (${opt.sorceryPointCost} SP)",
                                            selected = selected,
                                            activeColor = GrimoireColors.ArcaneBlue,
                                            activeBg = GrimoireColors.ArcaneTint,
                                            onClick = {
                                                chosenMetamagic = when {
                                                    selected && chosenMetamagic.size > 1 -> chosenMetamagic - opt
                                                    !selected && chosenMetamagic.size < 2 -> chosenMetamagic + opt
                                                    else -> chosenMetamagic
                                                }
                                            },
                                        )
                                    }
                                }
                            } else {
                                Text("Eldritch Invocations (${chosenInvocations.size}/3)", style = MaterialTheme.typography.titleMedium, color = GrimoireColors.ArcaneBlue)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(EldritchInvocation.entries) { inv ->
                                        val selected = inv in chosenInvocations
                                        TonalSelectPill(
                                            label = inv.displayName,
                                            selected = selected,
                                            activeColor = GrimoireColors.ArcaneBlue,
                                            activeBg = GrimoireColors.ArcaneTint,
                                            onClick = {
                                                chosenInvocations = when {
                                                    selected && chosenInvocations.size > 1 -> chosenInvocations - inv
                                                    !selected && chosenInvocations.size < 3 -> chosenInvocations + inv
                                                    else -> chosenInvocations
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (nextLevel == 3 && resolvedSubclass != null) {
                    item {
                        HorizontalDivider(color = GrimoireColors.DividerLine)
                        Spacer(Modifier.height(14.dp))
                        val subFeatures = resolvedSubclass.featuresByLevel[3].orEmpty()
                            .joinToString(", ") { formatFeatureId(it) }
                        val domainSpells = resolvedSubclass.alwaysPreparedSpellsByLevel[3].orEmpty()
                            .mapNotNull { pack.spells[it]?.name }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Subclass: ${resolvedSubclass.name}",
                                style = MaterialTheme.typography.titleMedium,
                                color = GrimoireColors.EmeraldHeal,
                            )
                            if (subFeatures.isNotEmpty()) {
                                Text("Features: $subFeatures", style = MaterialTheme.typography.bodyMedium, color = GrimoireColors.ParchmentText)
                            }
                            if (domainSpells.isNotEmpty()) {
                                Text(
                                    text = "Always prepared: ${domainSpells.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = GrimoireColors.ArcaneBlue,
                                )
                            }
                            if (hero.classId == "srd:class.barbarian" && barbSkillCandidates.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Text("Primal Knowledge skill", style = MaterialTheme.typography.labelLarge, color = GrimoireColors.BrassGold)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(barbSkillCandidates, key = { it.name }) { sk ->
                                        TonalSelectPill(
                                            label = sk.displayName(),
                                            selected = chosenBarbSkill == sk,
                                            onClick = { chosenBarbSkill = sk },
                                        )
                                    }
                                }
                            }
                            if (hero.classId == "srd:class.ranger") {
                                Spacer(Modifier.height(6.dp))
                                Text("Hunter's Prey", style = MaterialTheme.typography.labelLarge, color = GrimoireColors.BrassGold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TonalSelectPill(
                                        label = "Colossus Slayer",
                                        selected = chosenHunterPrey == HunterPreyChoice.COLOSSUS_SLAYER,
                                        onClick = { chosenHunterPrey = HunterPreyChoice.COLOSSUS_SLAYER },
                                        modifier = Modifier.weight(1f),
                                    )
                                    TonalSelectPill(
                                        label = "Horde Breaker",
                                        selected = chosenHunterPrey == HunterPreyChoice.HORDE_BREAKER,
                                        onClick = { chosenHunterPrey = HunterPreyChoice.HORDE_BREAKER },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Text(
                                    text = if (chosenHunterPrey == HunterPreyChoice.COLOSSUS_SLAYER) {
                                        "Add +1d8 damage once per turn against an injured target."
                                    } else {
                                        "Make one extra weapon attack against a different adjacent foe."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = GrimoireColors.MutedInk,
                                )
                            }
                            if (hero.classId == "srd:class.druid") {
                                Spacer(Modifier.height(6.dp))
                                Text("Circle of the Land terrain", style = MaterialTheme.typography.labelLarge, color = GrimoireColors.EmeraldHeal)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(LandTerrainType.entries) { terrain ->
                                        TonalSelectPill(
                                            label = terrain.displayName,
                                            selected = chosenLandTerrain == terrain,
                                            activeColor = GrimoireColors.EmeraldHeal,
                                            activeBg = GrimoireColors.EmeraldTint,
                                            onClick = { chosenLandTerrain = terrain },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (nextLevel == 4) {
                    item {
                        HorizontalDivider(color = GrimoireColors.DividerLine)
                        Spacer(Modifier.height(14.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Level 4 feat", style = MaterialTheme.typography.titleMedium, color = GrimoireColors.BrassGold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TonalSelectPill(
                                    label = "Ability Score +2",
                                    selected = lv4Mode == 0,
                                    onClick = { lv4Mode = 0 },
                                    modifier = Modifier.weight(1f),
                                )
                                TonalSelectPill(
                                    label = "Origin Feat",
                                    selected = lv4Mode == 1,
                                    onClick = { lv4Mode = 1 },
                                    modifier = Modifier.weight(1f),
                                )
                                if (canTakeGrappler) {
                                    TonalSelectPill(
                                        label = "Grappler",
                                        selected = lv4Mode == 2,
                                        onClick = { lv4Mode = 2 },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }

                            when (lv4Mode) {
                                0 -> {
                                    Text(
                                        text = "Allocated: $asiTotal / 2 (max 20 per score)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (asiTotal == 2) GrimoireColors.EmeraldHeal else GrimoireColors.AmberWarn,
                                    )
                                    Ability.entries.forEach { ab ->
                                        val base = hero.abilityScore(ab)
                                        val bonus = asiBonuses[ab] ?: 0
                                        val nextScore = base + bonus
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "${ab.name}: $base → $nextScore (${formatMod(Ability.modifier(nextScore))})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = GrimoireColors.ParchmentText,
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                TextButton(
                                                    onClick = {
                                                        if (bonus > 0) {
                                                            val nextMap = asiBonuses.toMutableMap()
                                                            if (bonus == 1) nextMap.remove(ab) else nextMap[ab] = bonus - 1
                                                            asiBonuses = nextMap
                                                        }
                                                    },
                                                    enabled = bonus > 0,
                                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                                ) { Text("-", style = MaterialTheme.typography.labelSmall) }
                                                Text("+$bonus", style = MaterialTheme.typography.labelSmall, color = GrimoireColors.BrassGold)
                                                TextButton(
                                                    onClick = {
                                                        if (asiTotal < 2 && nextScore < 20) {
                                                            asiBonuses = asiBonuses + (ab to (bonus + 1))
                                                        }
                                                    },
                                                    enabled = asiTotal < 2 && nextScore < 20,
                                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                                ) { Text("+", style = MaterialTheme.typography.labelSmall) }
                                            }
                                        }
                                    }
                                }
                                1 -> {
                                    eligibleOriginFeats.forEach { feat ->
                                        val selected = selectedFeatId == feat.id
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { selectedFeatId = feat.id }
                                                .padding(vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(feat.name, style = MaterialTheme.typography.labelLarge, color = if (selected) GrimoireColors.BrassGold else GrimoireColors.ParchmentText)
                                                Text(feat.summary, style = MaterialTheme.typography.bodyMedium, color = GrimoireColors.MutedInk)
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            SelectionDot(checked = selected, color = GrimoireColors.BrassGold)
                                        }
                                    }
                                    if (selectedFeatId == "srd:feat.skilled") {
                                        val availableSkills = Skill.entries.filter { it !in hero.skillProficiencies }
                                        Text(
                                            text = "Choose 3 skills (${skilledPicks.size}/3)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (skilledValid) GrimoireColors.EmeraldHeal else GrimoireColors.AmberWarn,
                                        )
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(availableSkills, key = { it.name }) { sk ->
                                                val picked = sk in skilledPicks
                                                TonalSelectPill(
                                                    label = sk.displayName(),
                                                    selected = picked,
                                                    onClick = {
                                                        skilledPicks = when {
                                                            picked -> skilledPicks - sk
                                                            skilledPicks.size < 3 -> skilledPicks + sk
                                                            else -> skilledPicks
                                                        }
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                                2 -> {
                                    val grapplerFeat = pack.feats.getValue("srd:feat.grappler")
                                    Text(grapplerFeat.summary, style = MaterialTheme.typography.bodyMedium, color = GrimoireColors.MutedInk)
                                    Text("Choose +1 ability", style = GrimoireTypeTokens.UiCaption, color = GrimoireColors.ParchmentText)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(Ability.STR, Ability.DEX).forEach { ab ->
                                            val canBoost = hero.abilityScore(ab) < 20
                                            TonalSelectPill(
                                                label = "+1 ${ab.name} (${hero.abilityScore(ab)} → ${(hero.abilityScore(ab) + 1).coerceAtMost(20)})",
                                                selected = grapplerBonusAbility == ab,
                                                enabled = canBoost,
                                                onClick = { grapplerBonusAbility = ab },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (hero.classId == "srd:class.wizard" && wizardLearnableSpells.isNotEmpty()) {
                    item {
                        HorizontalDivider(color = GrimoireColors.DividerLine)
                        Spacer(Modifier.height(14.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Spellbook additions (${chosenWizardSpells.size}/2)",
                                style = MaterialTheme.typography.titleMedium,
                                color = GrimoireColors.ArcaneBlue,
                            )
                            wizardLearnableSpells.forEach { spell ->
                                val picked = spell.id in chosenWizardSpells
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            chosenWizardSpells = when {
                                                picked -> chosenWizardSpells - spell.id
                                                chosenWizardSpells.size < 2 -> chosenWizardSpells + spell.id
                                                else -> chosenWizardSpells
                                            }
                                        }
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("${spell.name} (Lv ${spell.level})", style = MaterialTheme.typography.labelLarge, color = GrimoireColors.ParchmentText)
                                        Text(spell.summary, style = MaterialTheme.typography.bodyMedium, color = GrimoireColors.MutedInk, maxLines = 2)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    SelectionDot(checked = picked, color = GrimoireColors.ArcaneBlue)
                                }
                            }
                        }
                    }
                }

                item {
                    HorizontalDivider(color = GrimoireColors.DividerLine)
                    Spacer(Modifier.height(14.dp))
                    val unlockedFeatures = cls.featuresByLevel[nextLevel].orEmpty()
                        .joinToString(", ") { formatFeatureId(it) }
                    val unlockedSubSpells = if (nextLevel == 5) {
                        resolvedSubclass?.alwaysPreparedSpellsByLevel?.get(5).orEmpty()
                            .mapNotNull { pack.spells[it]?.name }
                    } else {
                        emptyList()
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = GrimoireColors.VellumCard,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text("Summary", style = MaterialTheme.typography.titleMedium, color = GrimoireColors.BrassGold)
                            Text(
                                text = if (useFixedHp) {
                                    "Max HP: ${hero.maxHp} → ${hero.maxHp + scaledFixedGain} (+$scaledFixedGain)"
                                } else {
                                    "Max HP: ${hero.maxHp} + 1d${cls.hitDie} + ${newConMod + sp.hpBonusPerLevel + retroactiveCon}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = GrimoireColors.ParchmentText,
                            )
                            Text("PB: +${hero.proficiencyBonus} → +$nextPb", style = MaterialTheme.typography.labelSmall, color = GrimoireColors.ParchmentText)
                            if (nextSpellDc != null) {
                                Text(
                                    text = "Spell DC: ${hero.spellSaveDc(pack)} → $nextSpellDc",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GrimoireColors.ArcaneBlue,
                                )
                            }
                            if (unlockedFeatures.isNotEmpty()) {
                                Text("Features: $unlockedFeatures", style = MaterialTheme.typography.bodyMedium, color = GrimoireColors.ParchmentText)
                            }
                            if (unlockedSubSpells.isNotEmpty()) {
                                Text(
                                    text = "Always prepared: ${unlockedSubSpells.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = GrimoireColors.EmeraldHeal,
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val choices = LevelUpChoices(
                        useFixedHp = useFixedHp,
                        chosenSubclassId = if (nextLevel >= 3 && hero.subclassId == null) resolvedSubclass?.id else null,
                        asiBonuses = if (nextLevel == 4 && lv4Mode == 0) asiBonuses else emptyMap(),
                        chosenFeatId = when {
                            nextLevel == 4 && lv4Mode == 1 -> selectedFeatId
                            nextLevel == 4 && lv4Mode == 2 -> "srd:feat.grappler"
                            else -> null
                        },
                        chosenFeatAbilityBonus = if (nextLevel == 4 && lv4Mode == 2) grapplerBonusAbility else null,
                        chosenSkillProficiencies = when {
                            nextLevel == 4 && lv4Mode == 1 && selectedFeatId == "srd:feat.skilled" -> skilledPicks
                            nextLevel == 3 && hero.classId == "srd:class.barbarian" && chosenBarbSkill != null -> setOf(chosenBarbSkill!!)
                            else -> emptySet()
                        },
                        newlyLearnedSpellIds = chosenWizardSpells,
                        chosenFightingStyleId = if (nextLevel == 2 && hero.classId in setOf("srd:class.paladin", "srd:class.ranger")) chosenFightingStyleId else null,
                        chosenExpertiseSkill = if (nextLevel == 2 && hero.classId == "srd:class.ranger") chosenExpertiseSkill else null,
                        chosenHunterPrey = if (nextLevel == 3 && hero.classId == "srd:class.ranger") chosenHunterPrey else null,
                        chosenMetamagic = if (nextLevel == 2 && hero.classId == "srd:class.sorcerer") chosenMetamagic else emptySet(),
                        chosenInvocations = if (nextLevel == 2 && hero.classId == "srd:class.warlock") chosenInvocations else emptySet(),
                        chosenLandTerrain = if (nextLevel == 3 && hero.classId == "srd:class.druid") chosenLandTerrain else null,
                    )
                    onConfirm(choices)
                },
                enabled = lv4Valid,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("Confirm Level $nextLevel", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuartermasterBottomSheet(
    state: OdysseyUiState,
    onDismiss: () -> Unit,
    onSelectHero: (String) -> Unit,
    onBuyConsumable: (String, String) -> Unit,
    onBuyWeapon: (String, String) -> Unit,
    onBuyArmor: (String, String) -> Unit,
    onBuyShield: (String) -> Unit,
    onEquipWeapon: (String, String, Boolean) -> Unit,
    onEquipArmor: (String, String?) -> Unit,
    onToggleShield: (String, Boolean) -> Unit,
) {
    val pack = state.pack
    val lead = state.leadHero ?: return
    val selectedHero = state.party.find { it.id == state.shopHeroId } ?: lead
    var activeTab by remember { mutableStateOf(QuartermasterTab.GEAR_BAG) }
    val mainWeapon = selectedHero.mainWeaponId?.let { pack.weapons[it] }
    val mainIsTwoHanded = mainWeapon != null && WeaponProperty.TWO_HANDED in mainWeapon.properties
    val tabIndex = QuartermasterTab.entries.indexOf(activeTab)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = GrimoireColors.ParchmentSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_bag_gear),
                        contentDescription = "Quartermaster",
                        tint = GrimoireColors.BrassGold,
                        modifier = Modifier.size(20.dp),
                    )
                    Text("Quartermaster", style = MaterialTheme.typography.headlineSmall, color = GrimoireColors.ParchmentText)
                }
                Text(
                    text = "${lead.goldGp} GP",
                    style = MaterialTheme.typography.labelSmall,
                    color = GrimoireColors.BrassGold,
                )
            }

            if (state.party.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.party, key = { it.id }) { hero ->
                        TonalSelectPill(
                            label = "${hero.name} · AC ${hero.armorClass(pack)}",
                            selected = hero.id == selectedHero.id,
                            onClick = { onSelectHero(hero.id) },
                        )
                    }
                }
            } else {
                Text(
                    text = "${selectedHero.name} · AC ${selectedHero.armorClass(pack)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = GrimoireColors.MutedInk,
                )
            }

            TabRow(
                selectedTabIndex = tabIndex,
                containerColor = GrimoireColors.ParchmentSurface,
                contentColor = GrimoireColors.BrassGold,
                indicator = { tabPositions ->
                    if (tabIndex in tabPositions.indices) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[tabIndex]),
                            color = GrimoireColors.BrassGold,
                            height = 2.dp,
                        )
                    }
                },
                divider = { HorizontalDivider(color = GrimoireColors.DividerLine) },
            ) {
                listOf(
                    QuartermasterTab.GEAR_BAG to "Equipped",
                    QuartermasterTab.WEAPONS to "Weapons",
                    QuartermasterTab.ARMOR to "Armor",
                    QuartermasterTab.SUPPLIES to "Supplies",
                ).forEach { (tab, label) ->
                    val selected = activeTab == tab
                    Tab(
                        selected = selected,
                        onClick = { activeTab = tab },
                        text = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) GrimoireColors.BrassGold else GrimoireColors.MutedInk,
                                maxLines = 1,
                            )
                        },
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
            ) {
                when (activeTab) {
                    QuartermasterTab.GEAR_BAG -> {
                        val ownedWeapons = selectedHero.effectiveOwnedWeaponIds().mapNotNull { pack.weapons[it] }
                        val ownedArmors = selectedHero.effectiveOwnedArmorIds().mapNotNull { pack.armor[it] }
                        val ownsShield = selectedHero.effectiveOwnsShield()

                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = GrimoireColors.VellumCard,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text("Loadout · ${selectedHero.name}", style = MaterialTheme.typography.titleMedium, color = GrimoireColors.BrassGold)
                                    Text(
                                        text = "Main: ${mainWeapon?.name ?: "Unarmed"} · Offhand: ${selectedHero.offhandWeaponId?.let { pack.weapons[it]?.name } ?: "None"}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = GrimoireColors.ParchmentText,
                                    )
                                    Text(
                                        text = "Armor: ${selectedHero.equippedArmorId?.let { pack.armor[it]?.name } ?: "Unarmored"} · Shield: ${if (selectedHero.equippedShield) "+2 AC" else "None"} · AC ${selectedHero.armorClass(pack)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GrimoireColors.MutedInk,
                                    )
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            Text("Weapons", style = MaterialTheme.typography.titleMedium, color = GrimoireColors.ParchmentText)
                            Spacer(Modifier.height(4.dp))
                        }

                        items(ownedWeapons, key = { it.id }) { weapon ->
                            val isMain = selectedHero.mainWeaponId == weapon.id
                            val isOffhand = selectedHero.offhandWeaponId == weapon.id
                            val canOffhand = WeaponProperty.LIGHT in weapon.properties && !mainIsTwoHanded
                            Column {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(weapon.name, style = MaterialTheme.typography.titleMedium, color = GrimoireColors.ParchmentText)
                                            Text(
                                                text = "${weapon.damageDice} ${weapon.damageType.displayName()} · ${weapon.mastery.displayName()} · ${weapon.maxZone.displayName()}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = GrimoireColors.MutedInk,
                                            )
                                        }
                                        if (isMain || isOffhand) {
                                            Text(
                                                text = if (isMain) "Main" else "Offhand",
                                                style = GrimoireTypeTokens.UiCaption,
                                                color = GrimoireColors.EmeraldHeal,
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(
                                            onClick = { onEquipWeapon(selectedHero.id, weapon.id, false) },
                                            enabled = !isMain,
                                        ) { Text(if (isMain) "Main equipped" else "Equip main", style = MaterialTheme.typography.labelMedium) }
                                        if (WeaponProperty.LIGHT in weapon.properties) {
                                            TextButton(
                                                onClick = { onEquipWeapon(selectedHero.id, weapon.id, true) },
                                                enabled = !isOffhand && canOffhand,
                                            ) { Text(if (isOffhand) "Offhand equipped" else "Equip offhand", style = MaterialTheme.typography.labelMedium) }
                                        }
                                    }
                                }
                                HorizontalDivider(color = GrimoireColors.DividerLine)
                            }
                        }

                        item {
                            Spacer(Modifier.height(16.dp))
                            Text("Armor and shield", style = MaterialTheme.typography.titleMedium, color = GrimoireColors.ParchmentText)
                            if (selectedHero.equippedArmorId != null) {
                                TextButton(onClick = { onEquipArmor(selectedHero.id, null) }) {
                                    Text("Remove armor (Unarmored)", style = MaterialTheme.typography.labelMedium, color = GrimoireColors.MutedInk)
                                }
                            }
                        }
                        items(ownedArmors, key = { it.id }) { armor ->
                            val equipped = selectedHero.equippedArmorId == armor.id
                            val previewAc = selectedHero.copy(equippedArmorId = armor.id).armorClass(pack)
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(armor.name, style = MaterialTheme.typography.titleMedium, color = GrimoireColors.ParchmentText)
                                        Text("${armor.category.displayName()} · AC $previewAc", style = MaterialTheme.typography.labelSmall, color = GrimoireColors.MutedInk)
                                    }
                                    TextButton(onClick = { onEquipArmor(selectedHero.id, armor.id) }, enabled = !equipped) {
                                        Text(if (equipped) "Worn" else "Wear", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                                HorizontalDivider(color = GrimoireColors.DividerLine)
                            }
                        }
                        if (ownsShield) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Shield", style = MaterialTheme.typography.titleMedium, color = GrimoireColors.ParchmentText)
                                        Text(
                                            text = if (mainIsTwoHanded) "Blocked by two-handed weapon" else "+2 AC",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = GrimoireColors.MutedInk,
                                        )
                                    }
                                    TextButton(
                                        onClick = { onToggleShield(selectedHero.id, !selectedHero.equippedShield) },
                                        enabled = selectedHero.equippedShield || !mainIsTwoHanded,
                                    ) {
                                        Text(if (selectedHero.equippedShield) "Unequip" else "Equip", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }

                        val consumablesOwned = selectedHero.inventory.filterValues { it > 0 }
                        if (consumablesOwned.isNotEmpty()) {
                            item {
                                Spacer(Modifier.height(16.dp))
                                Text("Supplies", style = MaterialTheme.typography.titleMedium, color = GrimoireColors.ParchmentText)
                            }
                            items(consumablesOwned.entries.toList(), key = { it.key }) { (itemId, qty) ->
                                val itemDef = pack.consumables[itemId]
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(itemDef?.name ?: itemId, style = MaterialTheme.typography.titleMedium, color = GrimoireColors.ParchmentText)
                                            if (itemDef != null) {
                                                Text(itemDef.summary, style = MaterialTheme.typography.bodyMedium, color = GrimoireColors.MutedInk)
                                            }
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text("x$qty", style = MaterialTheme.typography.labelSmall, color = GrimoireColors.BrassGold)
                                    }
                                    HorizontalDivider(color = GrimoireColors.DividerLine)
                                }
                            }
                        }
                    }

                    QuartermasterTab.WEAPONS -> {
                        val ownedWeaponIds = selectedHero.effectiveOwnedWeaponIds()
                        items(pack.weapons.values.sortedBy { it.name }, key = { it.id }) { weapon ->
                            val cost = weapon.costGp.toInt().coerceAtLeast(1)
                            val owned = weapon.id in ownedWeaponIds
                            val isMain = selectedHero.mainWeaponId == weapon.id
                            val props = if (weapon.properties.isEmpty()) "" else " · ${weapon.properties.joinToString(", ") { it.displayName() }}"
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(weapon.name, style = MaterialTheme.typography.titleMedium, color = GrimoireColors.ParchmentText)
                                        Text(
                                            text = "${weapon.damageDice} ${weapon.damageType.displayName()} · ${weapon.mastery.displayName()} · ${weapon.maxZone.displayName()}$props",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = GrimoireColors.MutedInk,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    if (owned) {
                                        TextButton(
                                            onClick = { onEquipWeapon(selectedHero.id, weapon.id, false) },
                                            enabled = !isMain,
                                        ) { Text(if (isMain) "Equipped" else "Equip", style = MaterialTheme.typography.labelLarge) }
                                    } else {
                                        FilledTonalButton(
                                            onClick = { onBuyWeapon(weapon.id, selectedHero.id) },
                                            enabled = lead.goldGp >= cost,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        ) { Text("$cost GP", style = MaterialTheme.typography.labelSmall) }
                                    }
                                }
                                HorizontalDivider(color = GrimoireColors.DividerLine)
                            }
                        }
                    }

                    QuartermasterTab.ARMOR -> {
                        val ownedArmorIds = selectedHero.effectiveOwnedArmorIds()
                        val armors = pack.armor.values.filter { it.category != ArmorCategory.SHIELD }.sortedBy { it.baseAc }
                        items(armors, key = { it.id }) { armor ->
                            val cost = armor.costGp.toInt().coerceAtLeast(1)
                            val owned = armor.id in ownedArmorIds
                            val equipped = selectedHero.equippedArmorId == armor.id
                            val previewAc = selectedHero.copy(equippedArmorId = armor.id).armorClass(pack)
                            val strWarning = armor.minStrength?.let { minStr ->
                                if (selectedHero.abilityScore(Ability.STR) < minStr) " · Min STR $minStr" else ""
                            }.orEmpty()
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(armor.name, style = MaterialTheme.typography.titleMedium, color = GrimoireColors.ParchmentText)
                                        Text(
                                            text = "${armor.category.displayName()} · Base ${armor.baseAc} · AC $previewAc$strWarning",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = GrimoireColors.MutedInk,
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    if (owned) {
                                        TextButton(
                                            onClick = { onEquipArmor(selectedHero.id, armor.id) },
                                            enabled = !equipped,
                                        ) { Text(if (equipped) "Worn" else "Wear", style = MaterialTheme.typography.labelLarge) }
                                    } else {
                                        FilledTonalButton(
                                            onClick = { onBuyArmor(armor.id, selectedHero.id) },
                                            enabled = lead.goldGp >= cost,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        ) { Text("$cost GP", style = MaterialTheme.typography.labelSmall) }
                                    }
                                }
                                HorizontalDivider(color = GrimoireColors.DividerLine)
                            }
                        }
                        pack.armor["srd:armor.shield"]?.let { shield ->
                            item {
                                val cost = shield.costGp.toInt().coerceAtLeast(1)
                                val owns = selectedHero.effectiveOwnsShield()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Shield", style = MaterialTheme.typography.titleMedium, color = GrimoireColors.ParchmentText)
                                        Text("+2 AC · Offhand protection", style = MaterialTheme.typography.bodyMedium, color = GrimoireColors.MutedInk)
                                    }
                                    if (owns) {
                                        TextButton(
                                            onClick = { onToggleShield(selectedHero.id, !selectedHero.equippedShield) },
                                            enabled = selectedHero.equippedShield || !mainIsTwoHanded,
                                        ) { Text(if (selectedHero.equippedShield) "Equipped" else "Equip", style = MaterialTheme.typography.labelLarge) }
                                    } else {
                                        FilledTonalButton(
                                            onClick = { onBuyShield(selectedHero.id) },
                                            enabled = lead.goldGp >= cost,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        ) { Text("$cost GP", style = MaterialTheme.typography.labelSmall) }
                                    }
                                }
                            }
                        }
                    }

                    QuartermasterTab.SUPPLIES -> {
                        items(pack.consumables.values.toList(), key = { it.id }) { item ->
                            val cost = item.costGp.toInt().coerceAtLeast(1)
                            val ownedQty = selectedHero.inventory[item.id] ?: 0
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("${item.name} ($ownedQty)", style = MaterialTheme.typography.titleMedium, color = GrimoireColors.ParchmentText)
                                        Text(item.summary, style = MaterialTheme.typography.bodyMedium, color = GrimoireColors.MutedInk)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    FilledTonalButton(
                                        onClick = { onBuyConsumable(item.id, selectedHero.id) },
                                        enabled = lead.goldGp >= cost,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    ) { Text("$cost GP", style = MaterialTheme.typography.labelSmall) }
                                }
                                HorizontalDivider(color = GrimoireColors.DividerLine)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpellPrepAndMasteryBottomSheet(
    state: OdysseyUiState,
    onDismiss: () -> Unit,
    onSelectMode: (CampPrepMode) -> Unit,
    onSelectHero: (String) -> Unit,
    onSaveSpells: (String, Set<String>) -> Unit,
    onSaveMasteries: (String, Set<String>) -> Unit,
) {
    val pack = state.pack
    val hero = state.party.find { it.id == state.spellPrepHeroId } ?: state.leadHero ?: return
    val modeIdx = if (state.spellPrepMode == CampPrepMode.SPELLS) 0 else 1

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = GrimoireColors.ParchmentSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Spells and masteries",
                style = MaterialTheme.typography.headlineSmall,
                color = GrimoireColors.ParchmentText,
            )

            TabRow(
                selectedTabIndex = modeIdx,
                containerColor = GrimoireColors.ParchmentSurface,
                contentColor = GrimoireColors.BrassGold,
                indicator = { tabPositions ->
                    if (modeIdx in tabPositions.indices) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[modeIdx]),
                            color = GrimoireColors.BrassGold,
                            height = 2.dp,
                        )
                    }
                },
                divider = { HorizontalDivider(color = GrimoireColors.DividerLine) },
            ) {
                Tab(
                    selected = state.spellPrepMode == CampPrepMode.SPELLS,
                    onClick = { onSelectMode(CampPrepMode.SPELLS) },
                    text = {
                        Text(
                            text = "Spells",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (state.spellPrepMode == CampPrepMode.SPELLS) GrimoireColors.BrassGold else GrimoireColors.MutedInk,
                        )
                    },
                )
                Tab(
                    selected = state.spellPrepMode == CampPrepMode.MASTERIES,
                    onClick = { onSelectMode(CampPrepMode.MASTERIES) },
                    text = {
                        Text(
                            text = "Masteries",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (state.spellPrepMode == CampPrepMode.MASTERIES) GrimoireColors.BrassGold else GrimoireColors.MutedInk,
                        )
                    },
                )
            }

            if (state.party.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.party, key = { it.id }) { member ->
                        TonalSelectPill(
                            label = "${member.name} · Lv ${member.level}",
                            selected = member.id == hero.id,
                            onClick = { onSelectHero(member.id) },
                        )
                    }
                }
            }

            when (state.spellPrepMode) {
                CampPrepMode.SPELLS -> SpellPrepSection(
                    hero = hero,
                    pack = pack,
                    onSaveSpells = { onSaveSpells(hero.id, it) },
                    modifier = Modifier.weight(1f),
                )
                CampPrepMode.MASTERIES -> MasterySwapSection(
                    hero = hero,
                    pack = pack,
                    onSaveMasteries = { onSaveMasteries(hero.id, it) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SpellPrepSection(
    hero: CharacterSheet,
    pack: ContentPack,
    onSaveSpells: (Set<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val limit = SrdMath.preparedSpellLimit(hero.classId, hero.level)
    if (limit <= 0) {
        Column(modifier = modifier.padding(vertical = 16.dp)) {
            Text(
                text = "${hero.name} does not prepare spells.",
                style = MaterialTheme.typography.bodyLarge,
                color = GrimoireColors.MutedInk,
            )
        }
        return
    }

    val maxCastable = hero.maxCastableSpellLevel(pack)
    val alwaysPrepared = remember(hero.id, hero.subclassId, hero.level, hero.classId) {
        hero.alwaysPreparedSubclassSpells(pack) + hero.alwaysPreparedFeatureSpells(pack)
    }
    val cantrips = remember(hero.id, hero.preparedSpellIds, hero.knownSpellIds) {
        (hero.preparedSpellIds + hero.knownSpellIds)
            .mapNotNull { pack.spells[it] }
            .filter { it.level == 0 && hero.classId in it.classes }
            .map { it.id }
            .toSet()
    }
    val eligibleLeveledSpells = remember(hero.id, hero.knownSpellIds, hero.preparedSpellIds, hero.level) {
        hero.effectiveKnownSpellIds(pack)
            .mapNotNull { pack.spells[it] }
            .filter { it.level in 1..maxCastable && hero.classId in it.classes }
            .sortedWith(compareBy({ it.level }, { it.name }))
    }

    var selectedSlotted by remember(hero.id, hero.preparedSpellIds, alwaysPrepared) {
        mutableStateOf(
            hero.preparedSpellIds
                .filter { id ->
                    val sp = pack.spells[id]
                    sp != null && sp.level >= 1 && id !in alwaysPrepared
                }
                .toSet()
        )
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Prepared · ${hero.name}", style = MaterialTheme.typography.titleMedium, color = GrimoireColors.ParchmentText)
            Text(
                text = "${selectedSlotted.size}/$limit",
                style = MaterialTheme.typography.labelSmall,
                color = GrimoireColors.ArcaneBlue,
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 12.dp),
        ) {
            items(eligibleLeveledSpells, key = { it.id }) { spell ->
                val isAlways = spell.id in alwaysPrepared
                val isPrepared = isAlways || spell.id in selectedSlotted
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isAlways) GrimoireColors.EmeraldTint else GrimoireColors.ParchmentSurface)
                            .clickable(enabled = !isAlways) {
                                selectedSlotted = when {
                                    spell.id in selectedSlotted -> selectedSlotted - spell.id
                                    selectedSlotted.size < limit -> selectedSlotted + spell.id
                                    else -> selectedSlotted
                                }
                            }
                            .padding(horizontal = if (isAlways) 10.dp else 0.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${spell.name} · Lv ${spell.level}",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isPrepared) GrimoireColors.ParchmentText else GrimoireColors.MutedInk,
                            )
                            val concTag = if (spell.concentration) " · Concentration" else ""
                            val alwaysTag = if (isAlways) " · Always prepared" else ""
                            Text(
                                text = "${spell.castingTime.displayName()}$concTag$alwaysTag. ${spell.summary}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isAlways) GrimoireColors.EmeraldHeal else GrimoireColors.MutedInk,
                                maxLines = 2,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        SelectionDot(
                            checked = isPrepared,
                            color = if (isAlways) GrimoireColors.EmeraldHeal else GrimoireColors.ArcaneBlue,
                        )
                    }
                    HorizontalDivider(color = GrimoireColors.DividerLine)
                }
            }
        }

        Button(
            onClick = { onSaveSpells(cantrips + alwaysPrepared + selectedSlotted) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
                .height(48.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text("Save prepared spells (${selectedSlotted.size}/$limit)", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun MasterySwapSection(
    hero: CharacterSheet,
    pack: ContentPack,
    onSaveMasteries: (Set<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cls = pack.classes.getValue(hero.classId)
    val maxMasteries = cls.weaponMasteryCountByLevel[hero.level] ?: 0
    if (maxMasteries <= 0) {
        Column(modifier = modifier.padding(vertical = 16.dp)) {
            Text(
                text = "${hero.name} does not have Weapon Mastery.",
                style = MaterialTheme.typography.bodyLarge,
                color = GrimoireColors.MutedInk,
            )
        }
        return
    }

    val ownedIds = hero.effectiveOwnedWeaponIds()
    val sortedWeapons = remember(hero.id, ownedIds, pack) {
        pack.weapons.values.sortedWith(
            compareByDescending<tech.meguustudio.odyssey.engine.pack.WeaponDef> { it.id in ownedIds }
                .thenBy { it.name }
        )
    }
    var selectedIds by remember(hero.id, hero.activeMasteryWeaponIds) {
        mutableStateOf(hero.activeMasteryWeaponIds)
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Weapon Masteries · ${hero.name}", style = MaterialTheme.typography.titleMedium, color = GrimoireColors.ParchmentText)
            Text(
                text = "${selectedIds.size}/$maxMasteries",
                style = MaterialTheme.typography.labelSmall,
                color = GrimoireColors.BrassGold,
            )
        }
        Text(
            text = "Swapping masteries completes a Long Rest.",
            style = MaterialTheme.typography.bodyMedium,
            color = GrimoireColors.MutedInk,
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 12.dp),
        ) {
            items(sortedWeapons, key = { it.id }) { weapon ->
                val active = weapon.id in selectedIds
                val owned = weapon.id in ownedIds
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedIds = when {
                                    active -> selectedIds - weapon.id
                                    selectedIds.size < maxMasteries -> selectedIds + weapon.id
                                    else -> selectedIds
                                }
                            }
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (owned) "${weapon.name} (Owned)" else weapon.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (active) GrimoireColors.ParchmentText else GrimoireColors.MutedInk,
                            )
                            Text(
                                text = "${weapon.mastery.displayName()} · ${weapon.damageDice} ${weapon.damageType.displayName()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = GrimoireColors.MutedInk,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        SelectionDot(checked = active, color = GrimoireColors.BrassGold)
                    }
                    HorizontalDivider(color = GrimoireColors.DividerLine)
                }
            }
        }

        Button(
            onClick = { onSaveMasteries(selectedIds) },
            enabled = selectedIds.isNotEmpty() && selectedIds.size <= maxMasteries,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
                .height(48.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text("Apply masteries (Long Rest)", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun TonalSelectPill(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    activeColor: androidx.compose.ui.graphics.Color = GrimoireColors.BrassGold,
    activeBg: androidx.compose.ui.graphics.Color = GrimoireColors.BrassTint,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = when {
            !enabled -> GrimoireColors.InkBg
            selected -> activeBg
            else -> GrimoireColors.VellumCard
        },
        onClick = { if (enabled) onClick() },
        modifier = modifier,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    !enabled -> GrimoireColors.DisabledInk
                    selected -> activeColor
                    else -> GrimoireColors.MutedInk
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SelectionDot(
    checked: Boolean,
    color: androidx.compose.ui.graphics.Color,
) {
    Surface(
        shape = CircleShape,
        color = if (checked) color else GrimoireColors.ParchmentSurface,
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

private fun formatFeatureId(featureId: String): String =
    featureId.substringAfter('.').replace('_', ' ').split(' ')
        .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }

private fun formatMod(mod: Int): String = if (mod >= 0) "+$mod" else "$mod"
