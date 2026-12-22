package tech.meguustudio.odyssey.engine.combat

import tech.meguustudio.odyssey.engine.rules.*

internal fun ZoneCombatEngine.resolveLayOnHands(
    state: CombatState,
    cmd: CombatCommand.LayOnHands,
): ResolutionResult {
    val actor = state.combatants.getValue(cmd.actorId)
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Only character combatants use Lay on Hands.")
    if (sheet.classId != "srd:class.paladin") {
        return ResolutionResult(state, emptyList(), "Lay on Hands requires the Paladin class.")
    }
    if (actor.economy.bonusActionsRemaining < 1 || isSlowBlocked(actor)) {
        return ResolutionResult(state, emptyList(), "Your Bonus Action is already spent this turn.")
    }
    if (sheet.layOnHandsPool <= 0) {
        return ResolutionResult(state, emptyList(), "Lay on Hands pool is empty.")
    }
    val target = state.combatants[cmd.targetId]
        ?: return ResolutionResult(state, emptyList(), "Select a living target first.")
    if (target.faction != actor.faction || target.isDead) {
        return ResolutionResult(state, emptyList(), "${target.name} is not a valid living or dying ally.")
    }

    val updatedEcon = actor.economy.copy(
        bonusActionsRemaining = actor.economy.bonusActionsRemaining - 1,
        actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
    )

    return when (cmd.mode) {
        LayOnHandsMode.HEAL -> {
            if (cmd.amount <= 0) {
                return ResolutionResult(state, emptyList(), "Lay on Hands heal amount must be positive.")
            }
            val spend = minOf(cmd.amount, sheet.layOnHandsPool)
            val healedHp = (target.currentHp + spend).coerceAtMost(target.maxHp)
            val healedTarget = target.copy(
                currentHp = healedHp,
                conditions = target.conditions - Condition.UNCONSCIOUS,
                deathSaveSuccesses = 0,
                deathSaveFailures = 0,
                isStabilized = false,
            )
            val updatedSheet = sheet.copy(layOnHandsPool = sheet.layOnHandsPool - spend)
            val updatedActor = (if (healedTarget.id == actor.id) healedTarget else actor).copy(
                economy = updatedEcon,
                sheet = updatedSheet,
            )
            val map = state.combatants + (healedTarget.id to healedTarget) + (updatedActor.id to updatedActor)
            ResolutionResult(
                state.copy(combatants = map),
                listOf(
                    CombatEvent(
                        narrative = "${actor.name} restores $spend HP to ${target.name} with Lay on Hands (${updatedSheet.layOnHandsPool} left).",
                        tone = CombatEventTone.RECOVERY,
                    )
                ),
            )
        }
        LayOnHandsMode.CLEANSE_POISONED -> {
            if (sheet.layOnHandsPool < 5) {
                return ResolutionResult(state, emptyList(), "Cleansing Poisoned requires 5 HP from Lay on Hands pool.")
            }
            if (Condition.POISONED !in target.conditions) {
                return ResolutionResult(state, emptyList(), "${target.name} is not Poisoned.")
            }
            val cleansedTarget = target.copy(
                conditions = target.conditions - Condition.POISONED,
                timedConditions = target.timedConditions.filterNot { it.condition == Condition.POISONED },
            )
            val updatedSheet = sheet.copy(layOnHandsPool = sheet.layOnHandsPool - 5)
            val updatedActor = (if (cleansedTarget.id == actor.id) cleansedTarget else actor).copy(
                economy = updatedEcon,
                sheet = updatedSheet,
            )
            val map = state.combatants + (cleansedTarget.id to cleansedTarget) + (updatedActor.id to updatedActor)
            ResolutionResult(
                state.copy(combatants = map),
                listOf(
                    CombatEvent(
                        narrative = "${actor.name} cleanses Poisoned from ${target.name} with Lay on Hands (${updatedSheet.layOnHandsPool} left).",
                        tone = CombatEventTone.RECOVERY,
                    )
                ),
            )
        }
    }
}

internal fun ZoneCombatEngine.resolvePaladinSacredWeapon(
    state: CombatState,
    cmd: CombatCommand.ChannelDivinity,
): ResolutionResult {
    val actor = state.combatants.getValue(cmd.actorId)
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Not a Paladin.")
    if (sheet.classId != "srd:class.paladin" || sheet.subclassId != "srd:subclass.devotion" || sheet.level < 3) {
        return ResolutionResult(state, emptyList(), "Sacred Weapon requires Oath of Devotion Paladin Level 3+.")
    }
    val uses = sheet.featureUsesRemaining["channel_divinity"] ?: 0
    if (uses <= 0) {
        return ResolutionResult(state, emptyList(), "No Channel Divinity uses remaining.")
    }
    val weaponId = sheet.mainWeaponId
        ?: return ResolutionResult(state, emptyList(), "Sacred Weapon requires holding a melee weapon.")
    val weapon = pack.weapons[weaponId]
        ?: return ResolutionResult(state, emptyList(), "Unknown weapon '$weaponId'.")
    if (weapon.attackRange != AttackRange.MELEE) {
        return ResolutionResult(state, emptyList(), "Sacred Weapon requires a Melee weapon.")
    }
    val chaBonus = maxOf(1, sheet.abilityMod(Ability.CHA))
    val updated = actor.copy(
        sacredWeaponId = weaponId,
        sacredWeaponRadiant = cmd.useRadiantDamage,
        sheet = sheet.copy(featureUsesRemaining = sheet.featureUsesRemaining + ("channel_divinity" to (uses - 1))),
    )
    val dmgNote = if (cmd.useRadiantDamage) "Radiant damage option" else "normal damage"
    return ResolutionResult(
        state.copy(combatants = state.combatants + (updated.id to updated)),
        listOf(
            CombatEvent(
                narrative = "${actor.name} imbues ${weapon.name} with Sacred Weapon (+$chaBonus to hit, $dmgNote).",
                tone = CombatEventTone.MAGIC,
            )
        ),
    )
}

internal fun ZoneCombatEngine.maybePromptDivineSmite(
    state: CombatState,
    actorId: String,
    targetId: String,
    isCrit: Boolean,
    events: MutableList<CombatEvent>,
): ResolutionResult? {
    val actor = state.combatants[actorId] ?: return null
    val sheet = actor.sheet ?: return null
    val target = state.combatants[targetId] ?: return null
    if (!target.isAlive || actor.raging) return null
    if (actor.economy.bonusActionsRemaining < 1 || isSlowBlocked(actor)) return null
    val knowsSmite = "srd:spell.divine_smite" in sheet.preparedSpellIds ||
        (sheet.classId == "srd:class.paladin" && sheet.level >= 2)
    if (!knowsSmite) return null

    val hasFreeCast = sheet.classId == "srd:class.paladin" && sheet.level >= 2 && !sheet.paladinFreeSmiteUsed
    val availableSlots = if (actor.economy.slottedSpellCastThisTurn) {
        emptyList()
    } else {
        sheet.spellSlotsRemaining.filter { (lvl, count) -> lvl >= 1 && count > 0 }.keys.sorted()
    }
    if (!hasFreeCast && availableSlots.isEmpty()) return null

    val targetType = target.monsterId?.let { pack.monsters[it]?.creatureType }
        ?: target.sheet?.let { pack.species[it.speciesId]?.creatureType }
    val isFiendOrUndead = targetType == CreatureType.FIEND || targetType == CreatureType.UNDEAD

    val prompt = InterruptPrompt.DivineSmitePrompt(
        actorId = actor.id,
        targetId = target.id,
        isCriticalHit = isCrit,
        targetIsFiendOrUndead = isFiendOrUndead,
        hasFreeCast = hasFreeCast,
        availableSlotLevels = availableSlots,
    )
    events += CombatEvent(
        narrative = "${actor.name} hits ${target.name}. Cast Divine Smite as a Bonus Action?",
        tone = CombatEventTone.MAGIC,
    )
    return ResolutionResult(state.copy(pendingPrompt = prompt), events)
}

internal fun ZoneCombatEngine.resolveDivineSmite(
    state: CombatState,
    cmd: CombatCommand.RespondDivineSmite,
): ResolutionResult {
    val prompt = state.pendingPrompt as? InterruptPrompt.DivineSmitePrompt
        ?: return ResolutionResult(state, emptyList(), "No Divine Smite prompt pending.")
    val actor = state.combatants.getValue(prompt.actorId)
    val sheet = actor.sheet!!
    val events = mutableListOf<CombatEvent>()
    var curState = state.copy(pendingPrompt = null)

    if (cmd.useSmite) {
        val useFree = cmd.slotLevel == 0 && prompt.hasFreeCast
        val effectiveSlot = if (useFree) 1 else cmd.slotLevel
        if (!useFree) {
            if (actor.economy.slottedSpellCastThisTurn) {
                return ResolutionResult(state, emptyList(), "You can only expend one spell slot per turn.")
            }
            if (effectiveSlot !in prompt.availableSlotLevels || (sheet.spellSlotsRemaining[effectiveSlot] ?: 0) <= 0) {
                return ResolutionResult(state, emptyList(), "No Level $effectiveSlot spell slot available for Divine Smite.")
            }
        }
        val nextSlots = if (useFree) {
            sheet.spellSlotsRemaining
        } else {
            sheet.spellSlotsRemaining + (effectiveSlot to ((sheet.spellSlotsRemaining[effectiveSlot] ?: 1) - 1))
        }
        val updatedActor = actor.copy(
            economy = actor.economy.copy(
                bonusActionsRemaining = actor.economy.bonusActionsRemaining - 1,
                slottedSpellCastThisTurn = actor.economy.slottedSpellCastThisTurn || !useFree,
                actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
            ),
            sheet = sheet.copy(
                spellSlotsRemaining = nextSlots,
                paladinFreeSmiteUsed = sheet.paladinFreeSmiteUsed || useFree,
            ),
        )
        curState = curState.copy(combatants = curState.combatants + (updatedActor.id to updatedActor))

        val target = curState.combatants.getValue(prompt.targetId)
        val diceCount = 2 + (effectiveSlot - 1).coerceAtLeast(0) + (if (prompt.targetIsFiendOrUndead) 1 else 0)
        val smiteRoll = roller.rollExpression("${diceCount}d8", criticalHit = prompt.isCriticalHit)
        val (ds, de) = applyDamageInState(curState, target.id, smiteRoll.total, DamageType.RADIANT, "Divine Smite", isCriticalHit = prompt.isCriticalHit)
        curState = ds
        val tag = if (useFree) " (free Paladin's Smite)" else " (Lv $effectiveSlot slot)"
        events += CombatEvent(
            narrative = "${actor.name} channels Divine Smite into ${target.name}$tag for ${smiteRoll.total} Radiant damage.",
            damageRoll = smiteRoll,
            tone = if (prompt.isCriticalHit) CombatEventTone.CRIT_MOMENT else CombatEventTone.MAGIC,
        )
        events += de
    } else {
        events += CombatEvent("${actor.name} declines Divine Smite.")
    }

    return ResolutionResult(checkVictoryOrDefeat(curState), events)
}

internal fun ZoneCombatEngine.resolveTransferHuntersMark(
    state: CombatState,
    cmd: CombatCommand.TransferHuntersMark,
): ResolutionResult {
    val actor = state.combatants.getValue(cmd.actorId)
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Only character combatants use Hunter's Mark.")
    if (actor.concentration?.spellId != "srd:spell.hunters_mark") {
        return ResolutionResult(state, emptyList(), "${actor.name} is not concentrating on Hunter's Mark.")
    }
    if (actor.economy.bonusActionsRemaining < 1 || isSlowBlocked(actor)) {
        return ResolutionResult(state, emptyList(), "Your Bonus Action is already spent this turn.")
    }
    val previousTarget = actor.huntersMarkTargetId?.let { state.combatants[it] }
    if (previousTarget != null && previousTarget.isAlive) {
        return ResolutionResult(state, emptyList(), "Hunter's Mark can only be transferred after the marked target drops to 0 HP.")
    }
    val newTarget = state.combatants[cmd.newTargetId]
        ?: return ResolutionResult(state, emptyList(), "Select a living target first.")
    if (newTarget.faction == actor.faction || !newTarget.isAlive) {
        return ResolutionResult(state, emptyList(), "${newTarget.name} must be a living enemy.")
    }

    val updated = actor.copy(
        huntersMarkTargetId = newTarget.id,
        concentration = actor.concentration.copy(targetIds = listOf(newTarget.id)),
        economy = actor.economy.copy(
            bonusActionsRemaining = actor.economy.bonusActionsRemaining - 1,
            actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
        ),
    )
    val lore = if (sheet.subclassId == "srd:subclass.hunter" && sheet.level >= 3) {
        ". ${formatHuntersLore(newTarget)}"
    } else ""
    return ResolutionResult(
        state.copy(combatants = state.combatants + (updated.id to updated)),
        listOf(
            CombatEvent(
                narrative = "${actor.name} shifts Hunter's Mark onto ${newTarget.name}$lore.",
                tone = CombatEventTone.MAGIC,
            )
        ),
    )
}

internal fun ZoneCombatEngine.resolveHordeBreakerAttack(
    state: CombatState,
    cmd: CombatCommand.HordeBreakerAttack,
): ResolutionResult {
    val actor = state.combatants.getValue(cmd.actorId)
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Not a Ranger.")
    if (sheet.classId != "srd:class.ranger" || sheet.subclassId != "srd:subclass.hunter" || sheet.level < 3) {
        return ResolutionResult(state, emptyList(), "Horde Breaker requires Hunter Ranger Level 3+.")
    }
    if (sheet.rangerHunterPreyChoice != HunterPreyChoice.HORDE_BREAKER) {
        return ResolutionResult(state, emptyList(), "Hunter's Prey is not set to Horde Breaker.")
    }
    if (actor.economy.hordeBreakerUsedThisTurn) {
        return ResolutionResult(state, emptyList(), "Horde Breaker already used this turn.")
    }
    if (actor.slowSpellActive) {
        return ResolutionResult(state, emptyList(), "Slow limits you to a single attack per turn.")
    }
    val weaponId = actor.economy.hordeBreakerWeaponId
        ?: return ResolutionResult(state, emptyList(), "Make a weapon attack first to trigger Horde Breaker.")
    val weapon = pack.weapons[weaponId]
        ?: return ResolutionResult(state, emptyList(), "Unknown weapon '$weaponId'.")
    val target = state.combatants[cmd.targetId]
        ?: return ResolutionResult(state, emptyList(), "Select a living target first.")
    if (!target.isAlive) {
        return ResolutionResult(state, emptyList(), "${target.name} is already defeated.")
    }
    if (target.id in actor.economy.hordeBreakerAttackedTargetIds) {
        return ResolutionResult(state, emptyList(), "Horde Breaker must target a different creature you haven't attacked this turn.")
    }
    if (target.zone != actor.economy.hordeBreakerAnchorZone) {
        return ResolutionResult(state, emptyList(), "${target.name} must be in the same zone as your original Horde Breaker target.")
    }
    if (!target.zone.withinRange(weapon.maxZone)) {
        return ResolutionResult(state, emptyList(), "${target.name} is out of ${weapon.name}'s range.")
    }

    val updatedEcon = actor.economy.copy(
        hordeBreakerUsedThisTurn = true,
        hordeBreakerAttackedTargetIds = actor.economy.hordeBreakerAttackedTargetIds + target.id,
    )
    return executeWeaponAttackWithEconomy(
        state = state,
        actor = actor,
        target = target,
        weapon = weapon,
        nextEconomy = updatedEcon,
        isNickAttack = false,
        cunningStrike = CunningStrikeOption.NONE,
        cleaveSecondTargetId = null,
        useGiantAncestry = false,
    )
}

internal fun ZoneCombatEngine.applyHuntersMarkDamage(
    state: CombatState,
    actorId: String,
    targetId: String,
    isCrit: Boolean,
    events: MutableList<CombatEvent>,
): CombatState {
    val actor = state.combatants[actorId] ?: return state
    val target = state.combatants[targetId] ?: return state
    if (actor.concentration?.spellId != "srd:spell.hunters_mark" || actor.huntersMarkTargetId != targetId || !target.isAlive) {
        return state
    }
    val hmRoll = roller.rollExpression("1d6", criticalHit = isCrit)
    val (ds, de) = applyDamageInState(state, targetId, hmRoll.total, DamageType.FORCE, "Hunter's Mark", isCriticalHit = isCrit)
    events += CombatEvent(
        narrative = "${actor.name}'s Hunter's Mark deals ${hmRoll.total} Force damage to ${target.name}.",
        damageRoll = hmRoll,
        tone = CombatEventTone.MAGIC,
    )
    events += de
    return ds
}

internal fun formatHuntersLore(target: Combatant): String {
    val parts = buildList {
        if (target.effectiveResistances.isNotEmpty()) add("Res: ${target.effectiveResistances.joinToString { it.displayName() }}")
        if (target.damageImmunities.isNotEmpty()) add("Imm: ${target.damageImmunities.joinToString { it.displayName() }}")
        if (target.damageVulnerabilities.isNotEmpty()) add("Vuln: ${target.damageVulnerabilities.joinToString { it.displayName() }}")
    }
    return if (parts.isEmpty()) {
        "Hunter's Lore: no special resistances, immunities, or vulnerabilities"
    } else {
        "Hunter's Lore: ${parts.joinToString(" · ")}"
    }
}
