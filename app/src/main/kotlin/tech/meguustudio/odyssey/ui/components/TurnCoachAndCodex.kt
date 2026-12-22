package tech.meguustudio.odyssey.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tech.meguustudio.odyssey.R
import tech.meguustudio.odyssey.engine.combat.Combatant
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.rules.*
import tech.meguustudio.odyssey.ui.theme.GrimoireColors
import tech.meguustudio.odyssey.ui.theme.GrimoireTypeTokens
import tech.meguustudio.odyssey.viewmodel.OdysseyUiState

data class TurnCoachHint(
    val title: String,
    val message: String,
    val glossaryRef: String? = null,
)

fun computeTurnCoachHint(
    state: OdysseyUiState,
    actor: Combatant,
    pack: ContentPack,
): TurnCoachHint? {
    val combat = state.combatState ?: return null
    if (combat.pendingPrompt != null || actor.isDying) return null

    val sheet = actor.sheet ?: return null
    if (Condition.PRONE in actor.conditions && actor.economy.moveAvailable) {
        return TurnCoachHint(
            title = "You are Prone",
            message = "Attacks have Disadvantage while Prone. Tap Tactics, then Stand up first.",
            glossaryRef = "srd:glossary.prone",
        )
    }

    if (actor.grappledByActorId != null && actor.economy.actionsRemaining > 0) {
        return TurnCoachHint(
            title = "You are Grappled",
            message = "Your Speed is 0. Attack the grappler, or tap Tactics, then Escape grapple.",
            glossaryRef = "srd:glossary.grappled",
        )
    }

    val torchCount = sheet.inventory["srd:item.torch"] ?: 0
    if (TerrainTag.DIM_LIGHT_OR_DARKNESS in combat.terrainTags &&
        !actor.hasDarkvision &&
        torchCount > 0 &&
        (actor.economy.actionsRemaining > 0 || actor.economy.hasteActionAvailable)
    ) {
        return TurnCoachHint(
            title = "Room is dark",
            message = "Attacks suffer Disadvantage in Darkness. Tap Tactics, then Light torch.",
            glossaryRef = "srd:glossary.terrain_darkness",
        )
    }

    if (actor.economy.attacksRemainingInAction > 0) {
        val count = actor.economy.attacksRemainingInAction
        val noun = if (count == 1) "strike" else "strikes"
        return TurnCoachHint(
            title = "Extra Attack ready",
            message = "You have $count weapon $noun left in this Attack action.",
            glossaryRef = "srd:glossary.extra_attack",
        )
    }

    if (actor.economy.actionsRemaining == 0 && actor.economy.hasteActionAvailable) {
        return TurnCoachHint(
            title = "Haste action ready",
            message = "Spend your Haste action on one weapon strike, Dash, Disengage, or Hide.",
            glossaryRef = "srd:glossary.action",
        )
    }

    val livingFoes = combat.enemies.filter { it.isAlive }
    val target = state.selectedTargetId?.let { combat.combatants[it] }?.takeIf { it.isAlive }
        ?: livingFoes.firstOrNull()
    val mainWeapon = sheet.mainWeaponId?.let { pack.weapons[it] }
    val offhandWeapon = sheet.offhandWeaponId?.let { pack.weapons[it] }
    val hasNickReady = offhandWeapon != null &&
        offhandWeapon.mastery == WeaponMastery.NICK &&
        sheet.hasMasteryFor(offhandWeapon.id) &&
        !actor.economy.nickUsedThisTurn

    if (sheet.classId == "srd:class.cleric") {
        val deadAlly = combat.partyMembers.firstOrNull { it.isDead }
        if (deadAlly != null &&
            actor.economy.actionsRemaining > 0 &&
            !actor.economy.slottedSpellCastThisTurn &&
            "srd:spell.revivify" in sheet.preparedSpellIds &&
            (sheet.spellSlotsRemaining[3] ?: 0) > 0
        ) {
            return TurnCoachHint(
                title = "Revive fallen ally",
                message = "${deadAlly.name} is dead. Select them in the party strip and cast Revivify from Magic.",
                glossaryRef = "srd:glossary.death_saving_throws",
            )
        }
    }

    if (sheet.classId == "srd:class.cleric" || sheet.classId == "srd:class.paladin") {
        val dyingAlly = combat.partyMembers.firstOrNull { it.isDying }
        if (dyingAlly != null) {
            val hasHealingWord = sheet.classId == "srd:class.cleric" &&
                actor.economy.bonusActionsRemaining > 0 &&
                !actor.economy.slottedSpellCastThisTurn &&
                "srd:spell.healing_word" in sheet.preparedSpellIds &&
                (sheet.spellSlotsRemaining[1] ?: 0) > 0
            val hasCd = sheet.classId == "srd:class.cleric" &&
                actor.economy.actionsRemaining > 0 &&
                sheet.level >= 2 &&
                (sheet.featureUsesRemaining["channel_divinity"] ?: 0) > 0
            val hasLoh = sheet.classId == "srd:class.paladin" &&
                actor.economy.bonusActionsRemaining > 0 &&
                sheet.layOnHandsPool > 0
            if (hasHealingWord || hasCd || hasLoh) {
                return TurnCoachHint(
                    title = "Ally at 0 HP",
                    message = "${dyingAlly.name} is dying. Heal them with Healing Word, Divine Spark, or Lay on Hands.",
                    glossaryRef = "srd:glossary.death_saving_throws",
                )
            }
        }
    }

    if (actor.economy.actionsRemaining > 0 && target != null && mainWeapon != null && !target.zone.withinRange(mainWeapon.maxZone)) {
        val isCaster = sheet.preparedSpellIds.isNotEmpty()
        return if (isCaster) {
            TurnCoachHint(
                title = "Foe at ${target.zone.displayName()} range",
                message = "${target.name} is ${target.zone.displayName()}. Cast a ranged spell from Magic, or close in from Tactics.",
                glossaryRef = "srd:glossary.zones",
            )
        } else if (actor.economy.moveAvailable) {
            TurnCoachHint(
                title = "Close into melee",
                message = "${target.name} is ${target.zone.displayName()} for ${mainWeapon.name}. Tap Tactics, then Close in before attacking.",
                glossaryRef = "srd:glossary.zones",
            )
        } else {
            TurnCoachHint(
                title = "Target still out of reach",
                message = "Your movement is spent. Tap Tactics, then Dash to reach ${target.name}, or end turn.",
                glossaryRef = "srd:glossary.dash",
            )
        }
    }

    if (sheet.classId == "srd:class.barbarian") {
        if (!actor.raging && sheet.rageUsesRemaining > 0 && actor.economy.bonusActionsRemaining > 0) {
            val bonus = SrdMath.barbarianRageDamage(sheet.level)
            return TurnCoachHint(
                title = "Start Rage first",
                message = "Tap Tactics, then Rage as a Bonus Action for physical resistance and +$bonus damage.",
                glossaryRef = "srd:glossary.damage_resistance",
            )
        }
        if (actor.raging && !actor.economy.attackRollMadeThisTurn && !actor.rageExtendedThisTurn && actor.economy.bonusActionsRemaining > 0 && actor.economy.actionsRemaining == 0) {
            return TurnCoachHint(
                title = "Keep Rage active",
                message = "Attack a foe or tap Tactics, then Extend Rage so Rage does not end.",
                glossaryRef = "srd:glossary.bonus_action",
            )
        }
        if (sheet.level >= 2 && actor.raging && !actor.recklessAttackActive && !actor.economy.attackRollMadeThisTurn && actor.economy.actionsRemaining > 0) {
            return TurnCoachHint(
                title = "Reckless opening",
                message = "Toggle Reckless in Attack for Advantage, at the cost of open defense.",
                glossaryRef = "srd:glossary.d20_test",
            )
        }
    }

    if (sheet.classId == "srd:class.paladin" &&
        sheet.level >= 3 &&
        sheet.subclassId == "srd:subclass.oath_of_devotion" &&
        actor.sacredWeaponId == null &&
        actor.economy.actionsRemaining > 0 &&
        (sheet.featureUsesRemaining["channel_divinity"] ?: 0) > 0
    ) {
        return TurnCoachHint(
            title = "Sacred Weapon ready",
            message = "Tap Tactics, then Sacred Weapon to add your CHA bonus to attack rolls.",
            glossaryRef = "srd:glossary.channel_divinity",
        )
    }

    if (sheet.classId == "srd:class.ranger") {
        val currentMark = actor.huntersMarkTargetId?.let { combat.combatants[it] }
        if (actor.huntersMarkTargetId != null && (currentMark == null || !currentMark.isAlive) && actor.economy.bonusActionsRemaining > 0 && livingFoes.isNotEmpty()) {
            return TurnCoachHint(
                title = "Move Hunter's Mark",
                message = "Your previous mark fell. Tap Tactics, then Transfer Mark as a Bonus Action.",
                glossaryRef = "srd:glossary.concentration",
            )
        }
        if (actor.huntersMarkTargetId == null && actor.concentration == null && sheet.favoredEnemyFreeCasts > 0 && actor.economy.bonusActionsRemaining > 0) {
            return TurnCoachHint(
                title = "Mark your quarry",
                message = "Cast Hunter's Mark from Magic for +1d6 Force on hits (${sheet.favoredEnemyFreeCasts} free left).",
                glossaryRef = "srd:glossary.bonus_action",
            )
        }
        if (sheet.level >= 3 &&
            sheet.subclassId == "srd:subclass.hunter" &&
            sheet.rangerHunterPreyChoice == HunterPreyChoice.HORDE_BREAKER &&
            !actor.economy.hordeBreakerUsedThisTurn &&
            actor.economy.hordeBreakerAnchorZone != null &&
            target != null &&
            livingFoes.any { it.id !in actor.economy.hordeBreakerAttackedTargetIds && it.zone == actor.economy.hordeBreakerAnchorZone }
        ) {
            return TurnCoachHint(
                title = "Horde Breaker ready",
                message = "Another foe stands beside ${target.name}. Tap Horde Breaker in Attack for a free strike.",
                glossaryRef = "srd:glossary.action_economy",
            )
        }
    }

    if (sheet.classId == "srd:class.monk" && sheet.level >= 2) {
        if (actor.isBloodied && actor.economy.bonusActionsRemaining > 0) {
            return TurnCoachHint(
                title = "Defend with Focus",
                message = "You are Bloodied. Tap Tactics, then Patient Defense to Disengage or Dodge.",
                glossaryRef = "srd:glossary.disengage",
            )
        }
        if (combat.round == 1 && sheet.focusPointsRemaining == 0 && (sheet.featureUsesRemaining["uncanny_metabolism"] ?: 0) > 0) {
            return TurnCoachHint(
                title = "Recover Focus",
                message = "Low on Focus. Tap Tactics, then Uncanny Metabolism to refill Focus and heal.",
                glossaryRef = "srd:glossary.bonus_action",
            )
        }
        if (sheet.focusPointsRemaining > 0 && actor.economy.bonusActionsRemaining > 0 && target != null && target.zone == Zone.ENGAGED) {
            return TurnCoachHint(
                title = "Flurry of Blows ready",
                message = "Spend 1 Focus in Attack for two Bonus Action strikes.",
                glossaryRef = "srd:glossary.bonus_action",
            )
        }
    }

    if (sheet.classId == "srd:class.bard" &&
        sheet.bardicInspirationRemaining > 0 &&
        actor.economy.bonusActionsRemaining > 0 &&
        combat.partyMembers.any { it.id != actor.id && it.isAlive && it.bardicInspirationDie == null }
    ) {
        val die = SrdMath.bardicInspirationDie(sheet.level)
        return TurnCoachHint(
            title = "Inspire an ally",
            message = "Spend a Bonus Action in Tactics to grant a $die Bardic Inspiration die.",
            glossaryRef = "srd:glossary.bonus_action",
        )
    }

    if (sheet.classId == "srd:class.sorcerer") {
        if (!actor.innateSorceryActive && sheet.innateSorceryUsesRemaining > 0 && actor.economy.bonusActionsRemaining > 0) {
            return TurnCoachHint(
                title = "Awaken Innate Sorcery",
                message = "Tap Tactics, then Innate Sorcery for +1 Spell DC and spell attack Advantage.",
                glossaryRef = "srd:glossary.bonus_action",
            )
        }
        if (sheet.level >= 2 && sheet.metamagicChoices.isNotEmpty() && sheet.sorceryPointsRemaining > 0 && actor.economy.actionsRemaining > 0) {
            return TurnCoachHint(
                title = "Shape your spell",
                message = "Pick Metamagic above your spells in Magic before casting.",
                glossaryRef = "srd:glossary.spell_slot",
            )
        }
    }

    if (sheet.classId == "srd:class.warlock" &&
        sheet.level >= 2 &&
        sheet.pactSlotsRemaining == 0 &&
        (sheet.featureUsesRemaining["magical_cunning"] ?: 0) > 0
    ) {
        return TurnCoachHint(
            title = "Reclaim Pact slots",
            message = "Tap Tactics, then Magical Cunning to restore Pact Magic slots once per Long Rest.",
            glossaryRef = "srd:glossary.short_rest",
        )
    }

    if (sheet.classId == "srd:class.druid" &&
        sheet.level >= 2 &&
        actor.activeWildShapeBeastId == null &&
        sheet.wildShapeUsesRemaining > 0 &&
        actor.economy.bonusActionsRemaining > 0
    ) {
        return TurnCoachHint(
            title = "Shift into beast form",
            message = "Tap Tactics, then Wild Shape as a Bonus Action for Temporary HP and beast attacks.",
            glossaryRef = "srd:glossary.bonus_action",
        )
    }

    if (sheet.speciesId == "srd:species.dragonborn" &&
        sheet.speciesTraitUsesRemaining > 0 &&
        actor.economy.actionsRemaining > 0 &&
        livingFoes.groupBy { it.zone }.values.any { it.size >= 2 }
    ) {
        return TurnCoachHint(
            title = "Breath Weapon ready",
            message = "Multiple foes stand together. Tap Breath Weapon in Attack to replace one strike.",
            glossaryRef = "srd:glossary.action",
        )
    }

    if (actor.vexTargetId != null && hasNickReady && target != null && target.zone == Zone.ENGAGED) {
        return TurnCoachHint(
            title = "Vex and Nick ready",
            message = "Vex gave you Advantage. Tap ${offhandWeapon!!.name} in Attack to trigger Sneak Attack.",
            glossaryRef = "srd:glossary.sneak_attack",
        )
    }

    val hasAdvSource = actor.vexTargetId == target?.id || actor.hidden || actor.economy.steadyAimActive
    if (sheet.classId == "srd:class.rogue" &&
        sheet.level >= 5 &&
        hasAdvSource &&
        !actor.economy.sneakAttackUsedThisTurn &&
        (actor.economy.actionsRemaining > 0 || hasNickReady)
    ) {
        return TurnCoachHint(
            title = "Cunning Strike ready",
            message = "You have Advantage. Pick Trip or Withdraw in Attack to trade 1d6 for control.",
            glossaryRef = "srd:glossary.cunning_strike",
        )
    }

    if (sheet.classId == "srd:class.rogue" &&
        !hasAdvSource &&
        actor.economy.bonusActionsRemaining > 0 &&
        actor.economy.actionsRemaining > 0
    ) {
        if (sheet.level >= 3 && !actor.economy.movedThisTurn && !actor.economy.steadyAimActive) {
            return TurnCoachHint(
                title = "Take Steady Aim",
                message = "You have not moved. Tap Tactics, then Steady Aim for Advantage on your next shot.",
                glossaryRef = "srd:glossary.steady_aim",
            )
        }
        if (sheet.level >= 2 && !actor.hidden) {
            return TurnCoachHint(
                title = "Hide for Advantage",
                message = "Tap Tactics, then Hide as a Bonus Action to roll Stealth (DC 15).",
                glossaryRef = "srd:glossary.hide",
            )
        }
    }

    if (sheet.classId == "srd:class.cleric" &&
        sheet.level >= 2 &&
        actor.economy.actionsRemaining > 0 &&
        (sheet.featureUsesRemaining["channel_divinity"] ?: 0) > 0
    ) {
        val hasUndeadInNear = livingFoes.any { foe ->
            foe.zone.withinRange(Zone.NEAR) &&
                foe.monsterId?.let { pack.monsters[it]?.creatureType } == CreatureType.UNDEAD
        }
        if (hasUndeadInNear) {
            return TurnCoachHint(
                title = "Turn Undead opening",
                message = "Undead are within Near range. Tap Tactics, then Turn Undead to scatter them.",
                glossaryRef = "srd:glossary.turn_undead",
            )
        }
        if (sheet.subclassId == "srd:subclass.life_domain" &&
            sheet.level >= 3 &&
            combat.partyMembers.any { it.isAlive && it.isBloodied }
        ) {
            return TurnCoachHint(
                title = "Preserve Life ready",
                message = "An ally is Bloodied. Tap Tactics, then Preserve Life to restore up to ${sheet.level * 5} HP.",
                glossaryRef = "srd:glossary.channel_divinity",
            )
        }
    }

    if (actor.economy.actionsRemaining > 0 &&
        !actor.economy.slottedSpellCastThisTurn &&
        (sheet.spellSlotsRemaining[3] ?: 0) > 0
    ) {
        val clusteredZone = livingFoes.groupBy { it.zone }.values.any { it.size >= 2 }
        if (sheet.classId == "srd:class.wizard" &&
            clusteredZone &&
            ("srd:spell.fireball" in sheet.preparedSpellIds || "srd:spell.lightning_bolt" in sheet.preparedSpellIds)
        ) {
            return TurnCoachHint(
                title = "Area spell ready",
                message = "Multiple foes share a Zone. Cast Fireball or Lightning Bolt from Magic.",
                glossaryRef = "srd:glossary.upcasting",
            )
        }
        if (sheet.classId == "srd:class.cleric" &&
            actor.concentration == null &&
            "srd:spell.spirit_guardians" in sheet.preparedSpellIds &&
            livingFoes.any { it.zone == Zone.ENGAGED }
        ) {
            return TurnCoachHint(
                title = "Spirit Guardians ready",
                message = "Foes are Engaged. Cast Spirit Guardians from Magic for 3d8 Radiant each round.",
                glossaryRef = "srd:glossary.concentration",
            )
        }
    }

    val potions = sheet.inventory["srd:item.potion_of_healing"] ?: 0
    val hasSecondWind = sheet.classId == "srd:class.fighter" && (sheet.featureUsesRemaining["second_wind"] ?: 0) > 0
    if (actor.isBloodied && actor.economy.bonusActionsRemaining > 0 && (potions > 0 || hasSecondWind)) {
        val tool = if (hasSecondWind) "Second Wind" else "Healing Potion"
        return TurnCoachHint(
            title = "You are Bloodied",
            message = "Tap Tactics, then $tool to heal with a Bonus Action and keep your Action free.",
            glossaryRef = "srd:glossary.bonus_action",
        )
    }

    if (actor.economy.actionsRemaining > 0) {
        return if (sheet.preparedSpellIds.isNotEmpty() && sheet.classId in setOf(
                "srd:class.wizard",
                "srd:class.cleric",
                "srd:class.bard",
                "srd:class.sorcerer",
                "srd:class.warlock",
                "srd:class.druid",
            )
        ) {
            TurnCoachHint(
                title = "Action ready",
                message = "Cast a free cantrip or leveled spell from Magic, or strike from Attack.",
                glossaryRef = "srd:glossary.spell_slot",
            )
        } else {
            val weaponName = mainWeapon?.name ?: "Unarmed"
            val mastery = mainWeapon?.mastery?.displayName() ?: "Weapon"
            TurnCoachHint(
                title = "Target in reach",
                message = "Tap $weaponName in Attack. Its $mastery mastery applies automatically.",
                glossaryRef = mainWeapon?.glossaryRefs?.firstOrNull() ?: "srd:glossary.weapon_mastery",
            )
        }
    }

    return TurnCoachHint(
        title = if (actor.economy.bonusActionsRemaining > 0) "Action spent" else "Turn complete",
        message = if (actor.economy.bonusActionsRemaining > 0) {
            "Check Tactics or Magic for a Bonus Action, or tap End turn."
        } else {
            "Nothing left to spend this turn. Tap End turn to continue."
        },
        glossaryRef = "srd:glossary.action_economy",
    )
}

@Composable
fun TurnCoachBanner(
    hint: TurnCoachHint,
    onTapLearn: (String) -> Unit,
) {
    Surface(
        color = GrimoireColors.ParchmentSurface,
        shape = RoundedCornerShape(10.dp),
        onClick = { hint.glossaryRef?.let(onTapLearn) },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .heightIn(max = 58.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_book_codex),
                contentDescription = null,
                tint = GrimoireColors.BrassGold,
                modifier = Modifier.size(16.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = hint.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = GrimoireColors.BrassGold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = hint.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = GrimoireColors.ParchmentText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun CodexContent(
    pack: ContentPack,
    modifier: Modifier = Modifier,
) {
    val allEntries = remember(pack) { pack.glossary.values.sortedBy { it.term } }
    val categories = remember(allEntries) {
        listOf("ALL") + listOf("BASICS", "COMBAT", "WEAPON_MASTERY", "MAGIC", "CONDITION", "TERRAIN", "RECOVERY", "SPECIES")
            .filter { cat -> allEntries.any { it.category == cat } }
    }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }

    val filtered = remember(selectedCategory, searchQuery, allEntries) {
        allEntries.filter { entry ->
            val catOk = selectedCategory == "ALL" || entry.category == selectedCategory
            val q = searchQuery.trim()
            val qOk = q.isEmpty() ||
                entry.term.contains(q, ignoreCase = true) ||
                entry.shortTooltip.contains(q, ignoreCase = true) ||
                entry.tabletopTip.contains(q, ignoreCase = true)
            catOk && qOk
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.arena_combat_rules_codex),
                style = MaterialTheme.typography.headlineSmall,
                color = GrimoireColors.BrassGold,
            )
            Text(
                text = "Search ${allEntries.size} tabletop rules and terms.",
                style = MaterialTheme.typography.bodyMedium,
                color = GrimoireColors.MutedInk,
            )
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search rules (AC, Vex, Rage, Grapple)...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(categories) { cat ->
                val selected = selectedCategory == cat
                val count = if (cat == "ALL") allEntries.size else allEntries.count { it.category == cat }
                Surface(
                    shape = RoundedCornerShape(100.dp),
                    color = if (selected) GrimoireColors.BrassTint else GrimoireColors.VellumCard,
                    onClick = { selectedCategory = cat },
                ) {
                    Text(
                        text = "${formatGlossaryCategory(cat)} ($count)",
                        style = GrimoireTypeTokens.UiCaption,
                        color = if (selected) GrimoireColors.BrassGold else GrimoireColors.MutedInk,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            items(filtered, key = { it.id }) { entry ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = entry.term,
                            style = MaterialTheme.typography.titleMedium,
                            color = GrimoireColors.BrassGold,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = formatGlossaryCategory(entry.category),
                            style = GrimoireTypeTokens.UiCaption,
                            color = GrimoireColors.MutedInk,
                        )
                    }
                    Text(
                        text = entry.shortTooltip,
                        style = MaterialTheme.typography.bodyMedium,
                        color = GrimoireColors.ParchmentText,
                    )
                    if (entry.tabletopTip.isNotBlank()) {
                        Text(
                            text = "At the table: ${entry.tabletopTip}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GrimoireColors.EmeraldHeal,
                        )
                    }
                    Text(
                        text = entry.srdReference,
                        style = GrimoireTypeTokens.UiCaption,
                        color = GrimoireColors.MutedInk,
                    )
                }
                HorizontalDivider(color = GrimoireColors.DividerLine)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodexBottomSheet(
    pack: ContentPack,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = GrimoireColors.ParchmentSurface,
    ) {
        CodexContent(
            pack = pack,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .padding(horizontal = 16.dp),
        )
    }
}

internal fun formatGlossaryCategory(category: String): String =
    category.lowercase().split('_').joinToString(" ") { part ->
        part.replaceFirstChar { it.uppercase() }
    }
