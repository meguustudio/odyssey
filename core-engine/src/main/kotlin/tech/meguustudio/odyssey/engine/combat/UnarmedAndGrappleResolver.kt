package tech.meguustudio.odyssey.engine.combat

import tech.meguustudio.odyssey.engine.dice.D20TestKind
import tech.meguustudio.odyssey.engine.rules.*

internal fun ZoneCombatEngine.consumeAttackInAction(actor: Combatant): TurnEconomy? {
    val sheet = actor.sheet ?: return null
    val hasExtraAttack = SrdMath.hasExtraAttackAtLevel(sheet.classId, sheet.level) && !actor.slowSpellActive
    return when {
        actor.economy.attacksRemainingInAction > 0 -> actor.economy.copy(
            attacksRemainingInAction = actor.economy.attacksRemainingInAction - 1,
        )
        actor.economy.actionsRemaining >= 1 && !isSlowBlocked(actor) -> actor.economy.copy(
            actionsRemaining = actor.economy.actionsRemaining - 1,
            attacksRemainingInAction = if (hasExtraAttack) 1 else actor.economy.attacksRemainingInAction,
            actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
        )
        actor.economy.hasteActionAvailable && !isSlowBlocked(actor) -> actor.economy.copy(
            hasteActionAvailable = false,
            actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
        )
        else -> null
    }
}

internal fun currentGrapplesHeldBy(state: CombatState, grapplerId: String): Int =
    state.combatants.values.count { it.isAlive && it.grappledByActorId == grapplerId && Condition.GRAPPLED in it.conditions }

internal fun releaseGrapplesHeldBy(combatants: Map<String, Combatant>, grapplerId: String): Map<String, Combatant> =
    combatants.mapValues { (_, c) ->
        if (c.grappledByActorId == grapplerId) {
            c.copy(
                conditions = c.conditions - Condition.GRAPPLED,
                grappledByActorId = null,
                grappleEscapeDc = null,
            )
        } else {
            c
        }
    }

internal fun handleIncapacitationSideEffects(
    combatants: Map<String, Combatant>,
    actorId: String,
    events: MutableList<CombatEvent>,
): Map<String, Combatant> {
    val target = combatants[actorId] ?: return combatants
    if (!target.isIncapacitated && target.isAlive) return combatants
    var updated = combatants
    if (target.speciesFlightActive) {
        val grounded = target.copy(
            speciesFlightActive = false,
            sheet = target.sheet?.copy(speciesFlightActive = false),
        )
        updated = updated + (grounded.id to grounded)
        events += CombatEvent("${grounded.name}'s Draconic Flight ends upon becoming Incapacitated.")
    }
    val afterFlight = updated.getValue(actorId)
    updated = revertWildShapeIfIncapacitated(updated, actorId, events)
    val afterWildShape = updated.getValue(actorId)
    if (afterWildShape.raging) {
        val calmed = afterWildShape.copy(
            raging = false,
            rageRoundsRemaining = 0,
            rageJustEnteredThisTurn = false,
            rageExtendedThisTurn = false,
        )
        updated = updated + (calmed.id to calmed)
        events += CombatEvent("${calmed.name}'s Rage fades upon becoming Incapacitated.")
    }
    updated = releaseGrapplesHeldBy(updated, target.id)
    updated = updated.mapValues { (_, c) ->
        if (c.turnedByActorId == target.id) {
            val remainingTimed = c.timedConditions.filterNot { it.sourceSpellId == "turn_undead" }
            val kept = remainingTimed.map { it.condition }.toSet()
            c.copy(
                turnedByActorId = null,
                timedConditions = remainingTimed,
                conditions = (c.conditions - setOf(Condition.FRIGHTENED, Condition.INCAPACITATED)) + kept,
            )
        } else {
            c
        }
    }
    return updated
}

internal fun breakGrapplesOutOfEngaged(combatants: Map<String, Combatant>): Map<String, Combatant> =
    combatants.mapValues { (_, c) ->
        val grapplerId = c.grappledByActorId ?: return@mapValues c
        val grappler = combatants[grapplerId]
        val stillValid = grappler != null &&
            grappler.isAlive &&
            !grappler.isIncapacitated &&
            c.zone == Zone.ENGAGED &&
            grappler.zone == Zone.ENGAGED
        if (!stillValid) {
            c.copy(
                conditions = c.conditions - Condition.GRAPPLED,
                grappledByActorId = null,
                grappleEscapeDc = null,
            )
        } else {
            c
        }
    }

internal fun ZoneCombatEngine.validateUnarmedMode(
    state: CombatState,
    actor: Combatant,
    sheet: tech.meguustudio.odyssey.engine.character.CharacterSheet,
    target: Combatant,
    mode: UnarmedStrikeMode,
    punchAndGrab: Boolean,
): String? = when (mode) {
    UnarmedStrikeMode.DAMAGE -> if (punchAndGrab) {
        when {
            "srd:feat.grappler" !in sheet.featIds -> "Punch and Grab requires the Grappler feat."
            actor.economy.grapplerPunchAndGrabUsedThisTurn -> "Punch and Grab already used this turn."
            target.effectiveSize.ordinal > actor.effectiveSize.ordinal + 1 -> "${target.name} is too large to grapple."
            sheet.freeHandCount(pack) <= currentGrapplesHeldBy(state, actor.id) -> "You need a free hand to grapple."
            else -> null
        }
    } else null
    UnarmedStrikeMode.GRAPPLE -> when {
        target.effectiveSize.ordinal > actor.effectiveSize.ordinal + 1 -> "${target.name} is too large to grapple."
        sheet.freeHandCount(pack) <= currentGrapplesHeldBy(state, actor.id) -> "You need a free hand to grapple."
        else -> null
    }
    UnarmedStrikeMode.SHOVE_PRONE, UnarmedStrikeMode.SHOVE_PUSH ->
        if (target.effectiveSize.ordinal > actor.effectiveSize.ordinal + 1) "${target.name} is too large to shove." else null
}

internal fun ZoneCombatEngine.resolveUnarmedStrike(
    state: CombatState,
    cmd: CombatCommand.UnarmedStrike,
): ResolutionResult {
    val actor = state.combatants.getValue(cmd.actorId)
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Only character combatants use UnarmedStrike.")
    val target = state.combatants[cmd.targetId]
        ?: return ResolutionResult(state, emptyList(), "Select a living target first.")
    if (!target.isAlive) return ResolutionResult(state, emptyList(), "${target.name} is already defeated.")
    if (target.zone != Zone.ENGAGED) {
        return ResolutionResult(state, emptyList(), "${target.name} must be Engaged for an Unarmed Strike.")
    }

    validateUnarmedMode(state, actor, sheet, target, cmd.mode, cmd.punchAndGrab)?.let { reason ->
        return ResolutionResult(state, emptyList(), reason)
    }

    val nextEconomy = consumeAttackInAction(actor)
        ?: return ResolutionResult(state, emptyList(), "Your Action is already spent this turn.")

    val updatedActor = actor.copy(economy = nextEconomy)
    var nextState = state.copy(combatants = state.combatants + (updatedActor.id to updatedActor))
    val events = mutableListOf<CombatEvent>()

    return when (cmd.mode) {
        UnarmedStrikeMode.DAMAGE -> resolveUnarmedDamage(nextState, updatedActor.id, target.id, cmd.punchAndGrab, cmd.useGiantAncestry, events)
        UnarmedStrikeMode.GRAPPLE -> resolveUnarmedGrapple(nextState, updatedActor.id, target.id, events)
        UnarmedStrikeMode.SHOVE_PRONE -> resolveUnarmedShove(nextState, updatedActor.id, target.id, push = false, events = events)
        UnarmedStrikeMode.SHOVE_PUSH -> resolveUnarmedShove(nextState, updatedActor.id, target.id, push = true, events = events)
    }
}

internal fun ZoneCombatEngine.resolveUnarmedDamage(
    state: CombatState,
    actorId: String,
    targetId: String,
    punchAndGrab: Boolean,
    useGiantAncestry: Boolean,
    events: MutableList<CombatEvent>,
    openHandTechnique: OpenHandTechnique = OpenHandTechnique.NONE,
    flurryResume: FlurryResumeContext? = null,
): ResolutionResult {
    var nextState = state
    var actor = nextState.combatants.getValue(actorId)
    var target = nextState.combatants.getValue(targetId)
    val sheet = actor.sheet!!

    if (punchAndGrab) {
        validateUnarmedMode(nextState, actor, sheet, target, UnarmedStrikeMode.DAMAGE, true)?.let { reason ->
            return ResolutionResult(state, emptyList(), reason)
        }
    }

    val strikeAbility = sheet.unarmedStrikeAbility(pack)
    actor = actor.copy(
        economy = actor.economy.copy(attackRollMadeThisTurn = true),
        rageExtendedThisTurn = actor.rageExtendedThisTurn || actor.raging,
    )

    var advSources = 0
    var disadvSources = 0
    if (actor.vexTargetId == target.id) {
        advSources++
        actor = actor.copy(vexTargetId = null)
    }
    if (actor.hidden) {
        advSources++
        actor = actor.copy(hidden = false)
    }
    if (actor.economy.steadyAimActive) {
        advSources++
        actor = actor.copy(economy = actor.economy.copy(steadyAimActive = false))
    }
    if (actor.recklessAttackActive && strikeAbility == Ability.STR) {
        advSources++
    }
    if (target.stunningStrikeGrazedByActorId != null) {
        advSources++
        target = target.copy(stunningStrikeGrazedByActorId = null)
    }
    if (target.guidingBoltMarked) {
        advSources++
        target = target.copy(guidingBoltMarked = false)
    }
    if ("srd:feat.grappler" in sheet.featIds && target.grappledByActorId == actor.id && Condition.GRAPPLED in target.conditions) {
        advSources++
    }
    if (Condition.PRONE in target.conditions) advSources++
    if (Condition.PARALYZED in target.conditions || Condition.RESTRAINED in target.conditions || Condition.STUNNED in target.conditions || Condition.UNCONSCIOUS in target.conditions) {
        advSources++
    }
    if (actor.sapped) {
        disadvSources++
        actor = actor.copy(sapped = false)
    }
    if (Condition.GRAPPLED in actor.conditions && actor.grappledByActorId != null && actor.grappledByActorId != target.id) {
        disadvSources++
    }
    if (Condition.POISONED in actor.conditions || Condition.BLINDED in actor.conditions || Condition.FRIGHTENED in actor.conditions || Condition.PRONE in actor.conditions) {
        disadvSources++
    }
    if (TerrainTag.DIM_LIGHT_OR_DARKNESS in nextState.terrainTags && !actor.hasDarkvision) {
        disadvSources++
    }
    if (target.economy.dodgingUntilNextTurn) disadvSources++

    val atkRoll = roller.rollD20Test(
        label = "${actor.name} Unarmed Strike",
        kind = D20TestKind.ATTACK_ROLL,
        modifier = sheet.unarmedStrikeAttackBonus(pack),
        targetNumber = target.effectiveAc,
        advantageSources = advSources,
        disadvantageSources = disadvSources,
        exhaustionLevel = sheet.exhaustionLevel,
        bonusDiceExpr = if (actor.blessed) "1d4" else null,
        halflingLuck = sheet.speciesId == "srd:species.halfling",
    )
    nextState = nextState.copy(combatants = nextState.combatants + (actor.id to actor) + (target.id to target))

    if (!atkRoll.isSuccess) {
        events += CombatEvent("${actor.name}'s Unarmed Strike misses ${target.name}.", roll = atkRoll)
        return ResolutionResult(checkVictoryOrDefeat(nextState), events)
    }

    val isCrit = atkRoll.isCriticalHit ||
        ((Condition.PARALYZED in target.conditions || Condition.UNCONSCIOUS in target.conditions) && target.zone == Zone.ENGAGED)
    val abilityMod = sheet.abilityMod(strikeAbility)
    val rageBonus = if (actor.raging && strikeAbility == Ability.STR) SrdMath.barbarianRageDamage(sheet.level) else 0
    val useMartialArtsDie = sheet.isMartialArtsActive(pack)
    val dmgRoll = if (useMartialArtsDie) {
        roller.rollExpression(SrdMath.monkMartialArtsDie(sheet.level), extraFlatBonus = abilityMod + rageBonus, criticalHit = isCrit)
    } else {
        null
    }
    var totalDamage = dmgRoll?.total ?: (1 + sheet.abilityMod(Ability.STR) + rageBonus).coerceAtLeast(0)

    var frenzyNote = ""
    if (sheet.subclassId == "srd:subclass.berserker" && sheet.level >= 3 &&
        actor.raging && actor.recklessAttackActive && strikeAbility == Ability.STR &&
        !actor.economy.frenzyUsedThisTurn
    ) {
        val frenzyDice = SrdMath.barbarianRageDamage(sheet.level)
        val frenzyRoll = roller.rollExpression("${frenzyDice}d6", criticalHit = isCrit)
        totalDamage += frenzyRoll.total
        actor = actor.copy(economy = actor.economy.copy(frenzyUsedThisTurn = true))
        nextState = nextState.copy(combatants = nextState.combatants + (actor.id to actor))
        frenzyNote = " (+${frenzyRoll.total} Frenzy)"
    }

    val (afterDmg, dmgEvents) = applyDamageInState(
        nextState,
        target.id,
        totalDamage,
        DamageType.BLUDGEONING,
        "Unarmed Strike",
        isCriticalHit = isCrit,
    )
    nextState = afterDmg
    val rageNote = if (rageBonus > 0) " (+$rageBonus Rage)" else ""
    events += CombatEvent(
        narrative = "${actor.name} strikes ${target.name} unarmed for $totalDamage Bludgeoning damage$rageNote$frenzyNote.",
        roll = atkRoll,
        damageRoll = dmgRoll,
        glossaryRefs = listOf("srd:glossary.unarmed_strike"),
        tone = if (isCrit) CombatEventTone.CRIT_MOMENT else CombatEventTone.STANDARD,
    )
    events += dmgEvents

    if (nextState.combatants.getValue(target.id).isAlive) {
        nextState = applyHuntersMarkDamage(nextState, actor.id, target.id, isCrit, events)
    }

    if (useGiantAncestry && nextState.combatants.getValue(target.id).isAlive) {
        nextState = applyOnHitGiantAncestry(nextState, actor.id, target.id, isCrit, events)
    }

    if (openHandTechnique != OpenHandTechnique.NONE && nextState.combatants.getValue(target.id).isAlive) {
        nextState = applyOpenHandTechnique(nextState, actor.id, target.id, openHandTechnique, events)
    }

    if (punchAndGrab && nextState.combatants.getValue(target.id).isAlive) {
        val grapplerActor = nextState.combatants.getValue(actor.id).let {
            it.copy(economy = it.economy.copy(grapplerPunchAndGrabUsedThisTurn = true))
        }
        nextState = nextState.copy(combatants = nextState.combatants + (grapplerActor.id to grapplerActor))
        return resolveUnarmedGrapple(nextState, actor.id, target.id, events)
    }

    if (nextState.combatants.getValue(target.id).isAlive) {
        maybePromptDivineSmite(nextState, actor.id, target.id, isCrit, events)?.let { return it }
        maybePromptStunningStrike(nextState, actor.id, target.id, flurryResume, events)?.let { return it }
    }

    return ResolutionResult(checkVictoryOrDefeat(nextState), events)
}

internal fun ZoneCombatEngine.resolveUnarmedGrapple(
    state: CombatState,
    actorId: String,
    targetId: String,
    events: MutableList<CombatEvent>,
): ResolutionResult {
    val actor = state.combatants.getValue(actorId)
    val target = state.combatants.getValue(targetId)
    val sheet = actor.sheet!!

    if (target.effectiveSize.ordinal > actor.effectiveSize.ordinal + 1) {
        return ResolutionResult(state, emptyList(), "${target.name} is too large to grapple.")
    }
    if (sheet.freeHandCount(pack) <= currentGrapplesHeldBy(state, actor.id)) {
        return ResolutionResult(state, emptyList(), "You need a free hand to grapple.")
    }

    val dc = sheet.unarmedStrikeSaveDc(pack)
    val saveAbility = bestStrOrDexSaveAbility(target)
    val activeState = markRageActivity(state, actor.id)
    val save = rollCombatantSave(target, saveAbility, dc, "${target.name} $saveAbility Save vs Grapple")
    if (!save.isSuccess && Condition.GRAPPLED !in target.conditionImmunities) {
        val grappled = target.copy(
            conditions = target.conditions + Condition.GRAPPLED,
            grappledByActorId = actor.id,
            grappleEscapeDc = dc,
        )
        val nextState = activeState.copy(combatants = activeState.combatants + (grappled.id to grappled))
        events += CombatEvent(
            narrative = "${actor.name} grapples ${target.name} (DC $dc $saveAbility save failed).",
            roll = save,
            glossaryRefs = listOf("srd:glossary.grappled"),
        )
        return ResolutionResult(nextState, events)
    }

    events += CombatEvent(
        narrative = "${target.name} slips clear of ${actor.name}'s grapple (DC $dc).",
        roll = save,
        glossaryRefs = listOf("srd:glossary.grappled"),
    )
    return ResolutionResult(activeState, events)
}

internal fun ZoneCombatEngine.resolveUnarmedShove(
    state: CombatState,
    actorId: String,
    targetId: String,
    push: Boolean,
    events: MutableList<CombatEvent>,
): ResolutionResult {
    val actor = state.combatants.getValue(actorId)
    val target = state.combatants.getValue(targetId)
    val sheet = actor.sheet!!

    if (target.effectiveSize.ordinal > actor.effectiveSize.ordinal + 1) {
        return ResolutionResult(state, emptyList(), "${target.name} is too large to shove.")
    }

    val dc = sheet.unarmedStrikeSaveDc(pack)
    val saveAbility = bestStrOrDexSaveAbility(target)
    val activeState = markRageActivity(state, actor.id)
    val save = rollCombatantSave(target, saveAbility, dc, "${target.name} $saveAbility Save vs Shove")
    if (save.isSuccess) {
        events += CombatEvent(
            narrative = "${target.name} resists ${actor.name}'s shove (DC $dc).",
            roll = save,
            glossaryRefs = listOf("srd:glossary.unarmed_strike"),
        )
        return ResolutionResult(activeState, events)
    }

    val nextState = if (push) {
        val pushed = target.copy(zone = target.zone.moveFarther())
        val updatedMap = breakGrapplesOutOfEngaged(activeState.combatants + (pushed.id to pushed))
        events += CombatEvent(
            narrative = "${actor.name} shoves ${target.name} back to ${pushed.zone.displayName()} (DC $dc failed).",
            roll = save,
            glossaryRefs = listOf("srd:glossary.unarmed_strike"),
        )
        activeState.copy(combatants = updatedMap)
    } else {
        if (Condition.PRONE in target.conditionImmunities) {
            events += CombatEvent("${target.name} is immune to Prone.", roll = save)
            activeState
        } else {
            val prone = target.copy(conditions = target.conditions + Condition.PRONE)
            events += CombatEvent(
                narrative = "${actor.name} knocks ${target.name} Prone (DC $dc failed).",
                roll = save,
                glossaryRefs = listOf("srd:glossary.unarmed_strike", "srd:glossary.prone"),
            )
            activeState.copy(combatants = activeState.combatants + (prone.id to prone))
        }
    }
    return ResolutionResult(nextState, events)
}

internal fun ZoneCombatEngine.resolveEscapeGrapple(state: CombatState, actor: Combatant): ResolutionResult {
    if (Condition.GRAPPLED !in actor.conditions) {
        return ResolutionResult(state, emptyList(), "${actor.name} is not Grappled.")
    }
    val updatedEcon = consumeStandardAction(actor)
        ?: return ResolutionResult(state, emptyList(), "Your Action is already spent this turn.")

    val dc = actor.grappleEscapeDc ?: 10
    val sheet = actor.sheet
    val athleticsMod = sheet?.skillBonus(Skill.ATHLETICS) ?: actor.abilityMod(Ability.STR)
    val acrobaticsMod = sheet?.skillBonus(Skill.ACROBATICS) ?: actor.abilityMod(Ability.DEX)
    val useAthletics = athleticsMod >= acrobaticsMod
    val mod = if (useAthletics) athleticsMod else acrobaticsMod
    val skillName = if (useAthletics) "Athletics" else "Acrobatics"

    var adv = 0
    if (sheet?.speciesId == "srd:species.goliath") adv++
    if (useAthletics && actor.largeFormActive) adv++
    if (useAthletics && actor.raging) adv++

    val roll = roller.rollD20Test(
        label = "${actor.name} Escape Grapple ($skillName)",
        kind = D20TestKind.ABILITY_CHECK,
        modifier = mod,
        targetNumber = dc,
        advantageSources = adv,
        exhaustionLevel = sheet?.exhaustionLevel ?: 0,
        bonusDiceExpr = if (actor.blessed) "1d4" else null,
        halflingLuck = sheet?.speciesId == "srd:species.halfling",
    )

    val updated = if (roll.isSuccess) {
        actor.copy(
            economy = updatedEcon,
            conditions = actor.conditions - Condition.GRAPPLED,
            grappledByActorId = null,
            grappleEscapeDc = null,
        )
    } else {
        actor.copy(economy = updatedEcon)
    }
    val note = if (roll.isSuccess) {
        "${actor.name} breaks free from the grapple ($skillName vs DC $dc)."
    } else {
        "${actor.name} fails to break the grapple ($skillName vs DC $dc)."
    }
    return ResolutionResult(
        state.copy(combatants = state.combatants + (updated.id to updated)),
        listOf(CombatEvent(note, roll = roll, glossaryRefs = listOf("srd:glossary.grappled"))),
    )
}

internal fun resolveReleaseGrapple(
    state: CombatState,
    cmd: CombatCommand.ReleaseGrapple,
): ResolutionResult {
    val target = state.combatants[cmd.targetId]
        ?: return ResolutionResult(state, emptyList(), "Select a living target first.")
    if (target.grappledByActorId != cmd.actorId || Condition.GRAPPLED !in target.conditions) {
        return ResolutionResult(state, emptyList(), "${target.name} is not grappled by you.")
    }
    val freed = target.copy(
        conditions = target.conditions - Condition.GRAPPLED,
        grappledByActorId = null,
        grappleEscapeDc = null,
    )
    val actor = state.combatants.getValue(cmd.actorId)
    return ResolutionResult(
        state.copy(combatants = state.combatants + (freed.id to freed)),
        listOf(CombatEvent("${actor.name} releases ${target.name} from the grapple.")),
    )
}

private fun ZoneCombatEngine.bestStrOrDexSaveAbility(target: Combatant): Ability {
    val strMod = target.sheet?.savingThrowBonus(Ability.STR, pack) ?: target.abilityMod(Ability.STR)
    val dexMod = target.sheet?.savingThrowBonus(Ability.DEX, pack) ?: target.abilityMod(Ability.DEX)
    return if (strMod >= dexMod) Ability.STR else Ability.DEX
}
