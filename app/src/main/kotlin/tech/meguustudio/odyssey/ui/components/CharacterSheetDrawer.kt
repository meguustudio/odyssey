package tech.meguustudio.odyssey.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import tech.meguustudio.odyssey.R
import tech.meguustudio.odyssey.engine.rules.Ability
import tech.meguustudio.odyssey.engine.rules.HunterPreyChoice
import tech.meguustudio.odyssey.engine.rules.Skill
import tech.meguustudio.odyssey.engine.rules.SrdMath
import tech.meguustudio.odyssey.engine.rules.displayName
import tech.meguustudio.odyssey.ui.screens.formatLineageDisplay
import tech.meguustudio.odyssey.ui.theme.GrimoireColors
import tech.meguustudio.odyssey.ui.theme.GrimoireTypeTokens
import tech.meguustudio.odyssey.viewmodel.OdysseyUiState

@Composable
fun CharacterSheetDrawerContent(
    state: OdysseyUiState,
    onSelectHero: (String) -> Unit,
    onOpenGlossary: (String) -> Unit,
    onOpenCodex: () -> Unit,
    onOpenCredits: () -> Unit,
) {
    val pack = state.pack
    val hero = state.party.find { it.id == state.drawerHeroId } ?: state.leadHero
    ModalDrawerSheet(
        drawerContainerColor = GrimoireColors.ParchmentSurface,
        modifier = Modifier
            .widthIn(max = 328.dp)
            .fillMaxWidth(0.86f),
    ) {
        if (hero == null) {
            Text(
                text = "Select a hero to view their sheet.",
                modifier = Modifier.padding(20.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = GrimoireColors.MutedInk,
            )
            return@ModalDrawerSheet
        }

        val cls = pack.classes.getValue(hero.classId)
        val sp = pack.species.getValue(hero.speciesId)
        val bg = pack.backgrounds.getValue(hero.backgroundId)
        val subName = hero.subclassId?.let { sid -> cls.subclasses.find { it.id == sid }?.name }
        val lineageLabel = hero.speciesLineageId?.let { formatLineageDisplay(it) }
        val resistances = hero.effectiveDamageResistances(pack)
        val innateSpells = hero.innateSpeciesSpellIds().mapNotNull { pack.spells[it]?.name }.sorted()

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.party.size > 1) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(state.party, key = { it.id }) { member ->
                            val selected = member.id == hero.id
                            val suffix = if (member.autoAlly) " · Auto" else ""
                            Surface(
                                shape = RoundedCornerShape(100.dp),
                                color = if (selected) GrimoireColors.BrassTint else GrimoireColors.VellumCard,
                                onClick = { onSelectHero(member.id) },
                            ) {
                                Text(
                                    text = "${member.name}$suffix",
                                    style = GrimoireTypeTokens.UiCaption,
                                    color = if (selected) GrimoireColors.BrassGold else GrimoireColors.MutedInk,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = hero.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = GrimoireColors.BrassGold,
                    )
                    val speciesDisplay = if (lineageLabel != null) "${sp.name} ($lineageLabel)" else sp.name
                    Text(
                        text = "Lv ${hero.level} ${cls.name}${if (subName != null) " ($subName)" else ""} · $speciesDisplay · ${bg.name}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = GrimoireColors.MutedInk,
                    )
                    Spacer(Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { StatTapTile("HP ${hero.currentHp}/${hero.maxHp}") { onOpenGlossary("srd:glossary.hp") } }
                        item { StatTapTile("AC ${hero.armorClass(pack)}") { onOpenGlossary("srd:glossary.ac") } }
                        item { StatTapTile("PB +${hero.proficiencyBonus}") { onOpenGlossary("srd:glossary.pb") } }
                        item { StatTapTile("Init +${hero.initiativeBonus()}") { onOpenGlossary("srd:glossary.initiative") } }
                        hero.spellSaveDc(pack)?.let { dc ->
                            item { StatTapTile("DC $dc") { onOpenGlossary("srd:glossary.spell_slot") } }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Ability.entries.forEach { ab ->
                        val score = hero.abilityScore(ab)
                        val mod = hero.abilityMod(ab)
                        val sign = if (mod >= 0) "+$mod" else "$mod"
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = GrimoireColors.VellumCard,
                            onClick = { onOpenGlossary("srd:glossary.ability_scores") },
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                Text(
                                    text = ab.name,
                                    style = GrimoireTypeTokens.UiCaption,
                                    color = GrimoireColors.MutedInk,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = sign,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = GrimoireColors.BrassGold,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = "$score",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GrimoireColors.ParchmentText,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }

            item {
                val resourceLines = buildList {
                    when (hero.classId) {
                        "srd:class.barbarian" -> add("Rage: ${hero.rageUsesRemaining}/${SrdMath.barbarianMaxRages(hero.level)}")
                        "srd:class.monk" -> if (hero.level >= 2) {
                            add("Focus: ${hero.focusPointsRemaining}/${SrdMath.monkFocusPointsMax(hero.level)}")
                        }
                        "srd:class.paladin" -> add("Lay on Hands: ${hero.layOnHandsPool}/${SrdMath.paladinLayOnHandsPool(hero.level)} HP")
                        "srd:class.bard" -> {
                            val maxBi = SrdMath.bardicInspirationMax(hero.abilityMod(Ability.CHA))
                            add("Bardic Inspiration: ${hero.bardicInspirationRemaining}/$maxBi (${SrdMath.bardicInspirationDie(hero.level)})")
                        }
                        "srd:class.sorcerer" -> {
                            add("Innate Sorcery: ${hero.innateSorceryUsesRemaining}/${SrdMath.innateSorceryMaxUses()}")
                            if (hero.level >= 2) {
                                add("Sorcery Points: ${hero.sorceryPointsRemaining}/${SrdMath.sorceryPointsMax(hero.level)}")
                            }
                            if (hero.metamagicChoices.isNotEmpty()) {
                                add("Metamagic: ${hero.metamagicChoices.joinToString(", ") { it.displayName }}")
                            }
                        }
                        "srd:class.warlock" -> {
                            val slotLvl = SrdMath.pactMagicSlots(hero.level).keys.firstOrNull() ?: 1
                            add("Pact Magic: ${hero.pactSlotsRemaining}/${SrdMath.pactMagicSlotCount(hero.level)} (Lv $slotLvl)")
                            if (hero.invocationChoices.isNotEmpty()) {
                                add("Invocations: ${hero.invocationChoices.joinToString(", ") { it.displayName }}")
                            }
                        }
                        "srd:class.druid" -> {
                            add("Primal Order: ${hero.primalOrderChoice.displayName}")
                            if (hero.level >= 2) {
                                add("Wild Shape: ${hero.wildShapeUsesRemaining}/${SrdMath.wildShapeUsesMax(hero.level)}")
                            }
                            if (hero.level >= 3) {
                                add("Land Terrain: ${hero.landTerrainChoice.displayName}")
                            }
                        }
                        "srd:class.ranger" -> {
                            add("Favored Enemy: ${hero.favoredEnemyFreeCasts}/${SrdMath.rangerFavoredEnemyCasts(hero.level)} free casts")
                            if (hero.level >= 3 && hero.subclassId == "srd:subclass.hunter") {
                                val prey = if (hero.rangerHunterPreyChoice == HunterPreyChoice.HORDE_BREAKER) {
                                    "Horde Breaker"
                                } else {
                                    "Colossus Slayer"
                                }
                                add("Hunter's Prey: $prey")
                            }
                        }
                    }
                    if (hero.speciesId == "srd:species.dragonborn" || hero.speciesId == "srd:species.goliath") {
                        add("Ancestry uses: ${hero.speciesTraitUsesRemaining}/${hero.proficiencyBonus}")
                    }
                    if (lineageLabel != null) {
                        val abilityNote = hero.speciesSpellAbility?.let { " (${it.name})" }.orEmpty()
                        add("Lineage: $lineageLabel$abilityNote")
                    }
                    if (resistances.isNotEmpty()) {
                        add("Resistance: ${resistances.sortedBy { it.name }.joinToString(", ") { it.displayName() }}")
                    }
                    if (innateSpells.isNotEmpty()) {
                        add("Innate spells: ${innateSpells.joinToString(", ")}")
                    }
                }
                if (resourceLines.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Resources and traits",
                            style = MaterialTheme.typography.titleMedium,
                            color = GrimoireColors.BrassGold,
                        )
                        resourceLines.forEach { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodyMedium,
                                color = GrimoireColors.ParchmentText,
                            )
                        }
                        HorizontalDivider(
                            color = GrimoireColors.DividerLine,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }

            item {
                val mainName = hero.mainWeaponId?.let { pack.weapons[it]?.name } ?: "Unarmed"
                val offhandName = hero.offhandWeaponId?.let { pack.weapons[it]?.name } ?: "None"
                val armorName = hero.equippedArmorId?.let { pack.armor[it]?.name } ?: "Unarmored"
                val shieldLabel = when {
                    hero.equippedShield -> "Equipped (+2)"
                    hero.effectiveOwnsShield() -> "Stowed"
                    else -> "None"
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Equipped gear",
                        style = MaterialTheme.typography.titleMedium,
                        color = GrimoireColors.BrassGold,
                    )
                    Text("Main: $mainName · Offhand: $offhandName", style = MaterialTheme.typography.bodyMedium)
                    Text("Armor: $armorName · Shield: $shieldLabel", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "${hero.effectiveOwnedWeaponIds().size} weapons · ${hero.effectiveOwnedArmorIds().size} armor · ${hero.goldGp} GP",
                        style = MaterialTheme.typography.labelSmall,
                        color = GrimoireColors.MutedInk,
                    )
                    HorizontalDivider(
                        color = GrimoireColors.DividerLine,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }

            if (hero.activeMasteryWeaponIds.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Weapon Masteries",
                            style = MaterialTheme.typography.titleMedium,
                            color = GrimoireColors.BrassGold,
                            modifier = Modifier.clickable { onOpenGlossary("srd:glossary.weapon_mastery") },
                        )
                        hero.activeMasteryWeaponIds.mapNotNull { pack.weapons[it] }.forEach { w ->
                            Text(
                                text = "${w.name}: ${w.mastery.displayName()} (${w.damageDice} ${w.damageType.displayName()})",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { w.glossaryRefs.firstOrNull()?.let(onOpenGlossary) }
                                    .padding(vertical = 2.dp),
                            )
                        }
                        HorizontalDivider(
                            color = GrimoireColors.DividerLine,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }

            item {
                val classFeatures = cls.featuresByLevel
                    .filterKeys { it <= hero.level }
                    .entries
                    .sortedBy { it.key }
                    .flatMap { (lvl, list) -> list.map { "Lv $lvl: ${formatDrawerFeature(it)}" } }
                val subFeatures = hero.subclassId?.let { sid ->
                    cls.subclasses.find { it.id == sid }?.featuresByLevel
                        ?.filterKeys { it <= hero.level }
                        ?.entries
                        ?.sortedBy { it.key }
                        ?.flatMap { (lvl, list) -> list.map { "Lv $lvl ($subName): ${formatDrawerFeature(it)}" } }
                }.orEmpty()
                val feats = hero.featIds.mapNotNull { pack.feats[it] }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Features and feats",
                        style = MaterialTheme.typography.titleMedium,
                        color = GrimoireColors.BrassGold,
                    )
                    (classFeatures + subFeatures).forEach { line ->
                        Text(line, style = MaterialTheme.typography.bodyMedium, color = GrimoireColors.ParchmentText)
                    }
                    feats.forEach { feat ->
                        Text(
                            text = "${feat.name}: ${feat.summary}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GrimoireColors.MutedInk,
                        )
                    }
                    HorizontalDivider(
                        color = GrimoireColors.DividerLine,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }

            item {
                Text(
                    text = "Skills",
                    style = MaterialTheme.typography.titleMedium,
                    color = GrimoireColors.BrassGold,
                )
            }

            items(Skill.entries, key = { it.name }) { skill ->
                val bonus = hero.skillBonus(skill)
                val sign = if (bonus >= 0) "+$bonus" else "$bonus"
                val tag = when {
                    skill in hero.skillExpertise -> "Exp"
                    skill in hero.skillProficiencies -> "Pro"
                    else -> null
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = skill.displayName(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (tag != null) GrimoireColors.ParchmentText else GrimoireColors.MutedInk,
                        )
                        if (tag != null) {
                            Text(
                                text = tag,
                                style = GrimoireTypeTokens.UiCaption,
                                color = GrimoireColors.BrassMuted,
                            )
                        }
                    }
                    Text(
                        text = sign,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (tag != null) GrimoireColors.BrassGold else GrimoireColors.MutedInk,
                    )
                }
            }

            item {
                HorizontalDivider(color = GrimoireColors.DividerLine)
                Spacer(Modifier.height(6.dp))
                FilledTonalButton(
                    onClick = onOpenCodex,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.arena_combat_open_codex))
                }
                TextButton(
                    onClick = onOpenCredits,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.arena_about_licenses), color = GrimoireColors.MutedInk)
                }
            }
        }
    }
}

@Composable
private fun StatTapTile(text: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = GrimoireColors.VellumCard,
        onClick = onClick,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall,
            color = GrimoireColors.ParchmentText,
        )
    }
}

private fun formatDrawerFeature(featureId: String): String =
    featureId.substringAfter('.').replace('_', ' ').split(' ')
        .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
