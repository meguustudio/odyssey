package tech.meguustudio.odyssey.engine.combat

import tech.meguustudio.odyssey.engine.dice.D20TestKind
import tech.meguustudio.odyssey.engine.rules.*

internal fun ZoneCombatEngine.resolveBreathWeapon(
    state: CombatState,
    cmd: CombatCommand.BreathWeapon,
): ResolutionResult {
    val actor = state.combatants.getValue(cmd.actorId)
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Only character combatants use Breath Weapon.")
    if (sheet.speciesId != "srd:species.dragonborn") {
        return ResolutionResult(state, emptyList(), "Breath Weapon requires Dragonborn species.")
    }
    if (sheet.speciesTraitUsesRemaining <= 0) {
        return ResolutionResult(state, emptyList(), "No Breath Weapon uses remaining.")
    }
    val nextEconomy = consumeAttackInAction(actor)
        ?: return ResolutionResult(state, emptyList(), "Your Action is already spent this turn.")

    val maxZone = if (cmd.shape.equals("LINE", ignoreCase = true)) Zone.NEAR else Zone.ENGAGED
    val eligibleFoes = state.enemies.filter { it.isAlive && it.zone.withinRange(maxZone) }
    val targets = if (cmd.targetIds.isNotEmpty()) {
        eligibleFoes.filter { it.id in cmd.targetIds }
    } else {
        eligibleFoes
    }
    if (targets.isEmpty()) {
        return ResolutionResult(state, emptyList(), "No enemies in range for Breath Weapon (${maxZone.displayName()}).")
    }

    val updatedActor = actor.copy(
        economy = nextEconomy,
        sheet = sheet.copy(speciesTraitUsesRemaining = sheet.speciesTraitUsesRemaining - 1),
    )
    var curState = markRageActivity(state.copy(combatants = state.combatants + (updatedActor.id to updatedActor)), updatedActor.id)
    val dmgType = SpeciesRules.draconicDamageType(sheet.speciesLineageId)
    val dice = SrdMath.breathWeaponDice(sheet.level)
    val dc = sheet.breathWeaponSaveDc()
    val dmgRoll = roller.rollExpression(dice)
    val events = mutableListOf<CombatEvent>()
    val shapeLabel = if (maxZone == Zone.NEAR) "30-ft Line" else "15-ft Cone"
    events += CombatEvent("${actor.name} breathes ${dmgType.displayName()} in a $shapeLabel (DEX save DC $dc).", damageRoll = dmgRoll)

    targets.forEach { rawTarget ->
        val t = curState.combatants.getValue(rawTarget.id)
        if (!t.isAlive) return@forEach
        val save = rollCombatantSave(t, Ability.DEX, dc, "${t.name} DEX Save vs Breath Weapon")
        val finalDmg = if (save.isSuccess) dmgRoll.total / 2 else dmgRoll.total
        val (ds, de) = applyDamageInState(curState, t.id, finalDmg, dmgType, "Breath Weapon")
        curState = ds
        events += CombatEvent(
            narrative = "${t.name} ${if (save.isSuccess) "saves for half" else "fails the save"} against Breath Weapon ($finalDmg ${dmgType.displayName()}).",
            roll = save,
        )
        events += de
    }

    return ResolutionResult(checkVictoryOrDefeat(curState), events)
}

internal fun resolveDraconicFlight(state: CombatState, actor: Combatant): ResolutionResult {
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Not a Dragonborn.")
    if (sheet.speciesId != "srd:species.dragonborn" || sheet.level < 5) {
        return ResolutionResult(state, emptyList(), "Draconic Flight requires Dragonborn Level 5+.")
    }
    val uses = sheet.featureUsesRemaining["draconic_flight"] ?: 0
    if (uses <= 0) return ResolutionResult(state, emptyList(), "Draconic Flight already used since last Long Rest.")
    if (actor.economy.bonusActionsRemaining < 1 || (actor.slowSpellActive && actor.economy.actionOrBonusUsedUnderSlow)) {
        return ResolutionResult(state, emptyList(), "Your Bonus Action is already spent this turn.")
    }
    val updated = actor.copy(
        speciesFlightActive = true,
        economy = actor.economy.copy(
            bonusActionsRemaining = actor.economy.bonusActionsRemaining - 1,
            actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
        ),
        sheet = sheet.copy(
            speciesFlightActive = true,
            featureUsesRemaining = sheet.featureUsesRemaining + ("draconic_flight" to 0),
        ),
    )
    return ResolutionResult(
        state.copy(combatants = state.combatants + (updated.id to updated)),
        listOf(CombatEvent("${actor.name} sprouts spectral wings with Draconic Flight (Fly Speed ${updated.effectiveSpeedFt} ft).")),
    )
}

internal fun resolveLargeForm(state: CombatState, actor: Combatant): ResolutionResult {
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Not a Goliath.")
    if (sheet.speciesId != "srd:species.goliath" || sheet.level < 5) {
        return ResolutionResult(state, emptyList(), "Large Form requires Goliath Level 5+.")
    }
    if (sheet.largeFormUsesRemaining <= 0) {
        return ResolutionResult(state, emptyList(), "Large Form already used since last Long Rest.")
    }
    if (actor.economy.bonusActionsRemaining < 1 || (actor.slowSpellActive && actor.economy.actionOrBonusUsedUnderSlow)) {
        return ResolutionResult(state, emptyList(), "Your Bonus Action is already spent this turn.")
    }
    val updated = actor.copy(
        largeFormActive = true,
        economy = actor.economy.copy(
            bonusActionsRemaining = actor.economy.bonusActionsRemaining - 1,
            actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
        ),
        sheet = sheet.copy(largeFormUsesRemaining = 0),
    )
    return ResolutionResult(
        state.copy(combatants = state.combatants + (updated.id to updated)),
        listOf(CombatEvent("${actor.name} grows to Large size with Large Form.")),
    )
}

internal fun resolveCloudsJaunt(
    state: CombatState,
    cmd: CombatCommand.CloudsJaunt,
): ResolutionResult {
    val actor = state.combatants.getValue(cmd.actorId)
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Not a Goliath.")
    if (sheet.speciesId != "srd:species.goliath" || SpeciesRules.giantAncestryBoon(sheet.speciesLineageId) != GiantAncestryBoon.CLOUDS_JAUNT) {
        return ResolutionResult(state, emptyList(), "Cloud's Jaunt requires Goliath Cloud Giant ancestry.")
    }
    if (sheet.speciesTraitUsesRemaining <= 0) {
        return ResolutionResult(state, emptyList(), "No Giant Ancestry uses remaining.")
    }
    if (actor.economy.bonusActionsRemaining < 1 || (actor.slowSpellActive && actor.economy.actionOrBonusUsedUnderSlow)) {
        return ResolutionResult(state, emptyList(), "Your Bonus Action is already spent this turn.")
    }

    val updatedActor = actor.copy(
        conditions = actor.conditions - Condition.GRAPPLED,
        grappledByActorId = null,
        grappleEscapeDc = null,
        economy = actor.economy.copy(
            bonusActionsRemaining = actor.economy.bonusActionsRemaining - 1,
            actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
        ),
        sheet = sheet.copy(speciesTraitUsesRemaining = sheet.speciesTraitUsesRemaining - 1),
    )
    val shifted = state.combatants.mapValues { (_, c) ->
        when {
            c.id == actor.id -> updatedActor
            c.faction != actor.faction && c.isAlive -> c.copy(
                zone = if (cmd.towardEnemy) c.zone.moveCloser() else c.zone.moveFarther(),
            )
            else -> c
        }
    }
    val cleaned = breakGrapplesOutOfEngaged(shifted)
    return ResolutionResult(
        state.copy(combatants = cleaned),
        listOf(CombatEvent("${actor.name} teleports ${if (cmd.towardEnemy) "closer to" else "away from"} foes with Cloud's Jaunt.")),
    )
}

internal fun ZoneCombatEngine.applyOnHitGiantAncestry(
    state: CombatState,
    actorId: String,
    targetId: String,
    isCrit: Boolean,
    events: MutableList<CombatEvent>,
): CombatState {
    val actor = state.combatants.getValue(actorId)
    val sheet = actor.sheet ?: return state
    if (sheet.speciesId != "srd:species.goliath" || sheet.speciesTraitUsesRemaining <= 0) return state
    val boon = SpeciesRules.giantAncestryBoon(sheet.speciesLineageId) ?: return state
    val target = state.combatants.getValue(targetId)
    if (!target.isAlive) return state

    var curState = state
    when (boon) {
        GiantAncestryBoon.FIRES_BURN -> {
            val spentActor = actor.copy(sheet = sheet.copy(speciesTraitUsesRemaining = sheet.speciesTraitUsesRemaining - 1))
            curState = curState.copy(combatants = curState.combatants + (spentActor.id to spentActor))
            val roll = roller.rollExpression("1d10", criticalHit = isCrit)
            val (ds, de) = applyDamageInState(curState, target.id, roll.total, DamageType.FIRE, "Fire's Burn", isCriticalHit = isCrit)
            curState = ds
            events += CombatEvent("${actor.name} adds ${roll.total} Fire damage with Fire's Burn.", damageRoll = roll)
            events += de
        }
        GiantAncestryBoon.FROSTS_CHILL -> {
            val spentActor = actor.copy(sheet = sheet.copy(speciesTraitUsesRemaining = sheet.speciesTraitUsesRemaining - 1))
            val chilled = target.copy(slowed = true)
            curState = curState.copy(combatants = curState.combatants + (spentActor.id to spentActor) + (chilled.id to chilled))
            val roll = roller.rollExpression("1d6", criticalHit = isCrit)
            val (ds, de) = applyDamageInState(curState, target.id, roll.total, DamageType.COLD, "Frost's Chill", isCriticalHit = isCrit)
            curState = ds
            events += CombatEvent("${actor.name} chills ${target.name} for ${roll.total} Cold damage with Frost's Chill (-10 ft Speed).", damageRoll = roll)
            events += de
        }
        GiantAncestryBoon.HILLS_TUMBLE -> {
            if (target.effectiveSize <= CreatureSize.LARGE && Condition.PRONE !in target.conditionImmunities) {
                val spentActor = actor.copy(sheet = sheet.copy(speciesTraitUsesRemaining = sheet.speciesTraitUsesRemaining - 1))
                val prone = target.copy(conditions = target.conditions + Condition.PRONE)
                curState = curState.copy(combatants = curState.combatants + (spentActor.id to spentActor) + (prone.id to prone))
                events += CombatEvent("${actor.name} knocks ${target.name} Prone with Hill's Tumble.")
            }
        }
        GiantAncestryBoon.CLOUDS_JAUNT,
        GiantAncestryBoon.STONES_ENDURANCE,
        GiantAncestryBoon.STORMS_THUNDER,
        -> Unit
    }
    return curState
}

internal fun ZoneCombatEngine.resolveStonesEndurance(
    state: CombatState,
    cmd: CombatCommand.RespondStonesEndurance,
): ResolutionResult {
    val prompt = state.pendingPrompt as? InterruptPrompt.StonesEndurancePrompt
        ?: return ResolutionResult(state, emptyList(), "No Stone's Endurance prompt pending.")
    val defender = state.combatants.getValue(prompt.defenderId)
    val sheet = defender.sheet!!
    val events = mutableListOf<CombatEvent>()
    var curState = state.copy(pendingPrompt = null)

    var reducedPrimary = prompt.incomingDamage
    if (cmd.useStonesEndurance) {
        val conMod = sheet.abilityMod(Ability.CON)
        val roll = roller.rollExpression("1d12", extraFlatBonus = conMod)
        reducedPrimary = (prompt.incomingDamage - roll.total).coerceAtLeast(0)
        val updatedDefender = defender.copy(
            economy = defender.economy.copy(reactionAvailable = false),
            sheet = sheet.copy(speciesTraitUsesRemaining = (sheet.speciesTraitUsesRemaining - 1).coerceAtLeast(0)),
        )
        curState = curState.copy(combatants = curState.combatants + (updatedDefender.id to updatedDefender))
        events += CombatEvent(
            narrative = "${defender.name} shrugs off ${roll.total} damage with Stone's Endurance ($reducedPrimary remaining).",
            damageRoll = roll,
            glossaryRefs = listOf("srd:glossary.reaction"),
            tone = CombatEventTone.RECOVERY,
        )
    } else {
        events += CombatEvent("${defender.name} declines Stone's Endurance and takes ${prompt.incomingDamage} ${prompt.damageType.displayName()} damage from ${prompt.attackName}.")
    }

    val beforeHp = curState.combatants.getValue(defender.id).currentHp
    val (ds, de) = applyDamageInState(curState, defender.id, reducedPrimary, prompt.damageType, prompt.attackName)
    curState = ds
    events += de
    prompt.extraDamageChunks.forEach { chunk ->
        val (dsExtra, deExtra) = applyDamageInState(curState, defender.id, chunk.amount, chunk.damageType, prompt.attackName)
        curState = dsExtra
        events += deExtra
    }
    curState = applyMonsterOnHitConditions(curState, defender.id, prompt.onHitConditions, prompt.attackName, prompt.attackerId, events)

    val actualTaken = (beforeHp - curState.combatants.getValue(defender.id).currentHp).coerceAtLeast(0)
    if (!cmd.useStonesEndurance && actualTaken > 0) {
        val prompted = tryPostDamageReactionPrompt(curState, defender.id, prompt.attackerId, actualTaken, prompt.attackName, prompt.resumeContext, events)
        if (prompted != null) return prompted
    }

    return finishInterruptAndResumeMultiattack(curState, prompt.resumeContext, events)
}

internal fun ZoneCombatEngine.resolveStormsThunder(
    state: CombatState,
    cmd: CombatCommand.RespondStormsThunder,
): ResolutionResult {
    val prompt = state.pendingPrompt as? InterruptPrompt.StormsThunderPrompt
        ?: return ResolutionResult(state, emptyList(), "No Storm's Thunder prompt pending.")
    val defender = state.combatants.getValue(prompt.defenderId)
    val sheet = defender.sheet!!
    val attacker = state.combatants[prompt.attackerId]
    val events = mutableListOf<CombatEvent>()
    var curState = state.copy(pendingPrompt = null)

    if (cmd.useStormsThunder && attacker != null && attacker.isAlive) {
        val updatedDefender = defender.copy(
            economy = defender.economy.copy(reactionAvailable = false),
            sheet = sheet.copy(speciesTraitUsesRemaining = (sheet.speciesTraitUsesRemaining - 1).coerceAtLeast(0)),
        )
        curState = curState.copy(combatants = curState.combatants + (updatedDefender.id to updatedDefender))
        val roll = roller.rollExpression("1d8")
        val (ds, de) = applyDamageInState(curState, attacker.id, roll.total, DamageType.THUNDER, "Storm's Thunder")
        curState = ds
        events += CombatEvent(
            narrative = "${defender.name} answers with Storm's Thunder for ${roll.total} Thunder damage to ${attacker.name}.",
            damageRoll = roll,
            glossaryRefs = listOf("srd:glossary.reaction"),
        )
        events += de
    } else {
        events += CombatEvent("${defender.name} declines Storm's Thunder.")
    }

    return finishInterruptAndResumeMultiattack(curState, prompt.resumeContext, events)
}

internal fun ZoneCombatEngine.resolveHellishRebuke(
    state: CombatState,
    cmd: CombatCommand.RespondHellishRebuke,
): ResolutionResult {
    val prompt = state.pendingPrompt as? InterruptPrompt.HellishRebukePrompt
        ?: return ResolutionResult(state, emptyList(), "No Hellish Rebuke prompt pending.")
    val defender = state.combatants.getValue(prompt.defenderId)
    val sheet = defender.sheet!!
    val attacker = state.combatants[prompt.attackerId]
    val events = mutableListOf<CombatEvent>()
    var curState = state.copy(pendingPrompt = null)

    if (cmd.castHellishRebuke && attacker != null && attacker.isAlive) {
        val useFree = cmd.slotLevel == 0 && prompt.hasInnateFreeCast
        val slotLevel = if (useFree) 1 else cmd.slotLevel
        if (!useFree && (slotLevel !in prompt.availableSlotLevels || (sheet.spellSlotsRemaining[slotLevel] ?: 0) <= 0)) {
            return ResolutionResult(state, emptyList(), "No Level $slotLevel spell slot available for Hellish Rebuke.")
        }

        val updatedFeatures = if (useFree) {
            sheet.featureUsesRemaining + (SpeciesRules.innateSpellUseKey("srd:spell.hellish_rebuke") to 0)
        } else {
            sheet.featureUsesRemaining
        }
        val updatedSlots = if (useFree) {
            sheet.spellSlotsRemaining
        } else {
            sheet.spellSlotsRemaining + (slotLevel to ((sheet.spellSlotsRemaining[slotLevel] ?: 1) - 1))
        }
        val updatedDefender = defender.copy(
            economy = defender.economy.copy(reactionAvailable = false),
            sheet = sheet.copy(featureUsesRemaining = updatedFeatures, spellSlotsRemaining = updatedSlots),
        )
        curState = curState.copy(combatants = curState.combatants + (updatedDefender.id to updatedDefender))

        val dc = if (useFree) {
            sheet.speciesSpellSaveDc()
        } else {
            sheet.spellSaveDc(pack) ?: sheet.speciesSpellSaveDc()
        }
        val diceCount = 2 + (slotLevel - 1).coerceAtLeast(0)
        val dmgRoll = roller.rollExpression("${diceCount}d10")
        val save = rollCombatantSave(attacker, Ability.DEX, dc, "${attacker.name} DEX Save vs Hellish Rebuke")
        val finalDmg = if (save.isSuccess) dmgRoll.total / 2 else dmgRoll.total
        val (ds, de) = applyDamageInState(curState, attacker.id, finalDmg, DamageType.FIRE, "Hellish Rebuke")
        curState = ds
        events += CombatEvent(
            narrative = "${defender.name} answers with Hellish Rebuke for $finalDmg Fire damage (${if (save.isSuccess) "save for half" else "failed save"}).",
            roll = save,
            damageRoll = dmgRoll,
            glossaryRefs = listOf("srd:glossary.reaction"),
            tone = CombatEventTone.MAGIC,
        )
        events += de
    } else {
        events += CombatEvent("${defender.name} declines Hellish Rebuke.")
    }

    return finishInterruptAndResumeMultiattack(curState, prompt.resumeContext, events)
}

internal fun ZoneCombatEngine.tryPostDamageReactionPrompt(
    state: CombatState,
    defenderId: String,
    attackerId: String,
    damageTaken: Int,
    attackName: String,
    resumeContext: MultiattackResumeContext?,
    events: MutableList<CombatEvent>,
): ResolutionResult? {
    if (damageTaken <= 0) return null
    val defender = state.combatants[defenderId] ?: return null
    val attacker = state.combatants[attackerId] ?: return null
    val sheet = defender.sheet ?: return null
    if (!defender.canTakeReaction || !attacker.isAlive || !attacker.zone.withinRange(Zone.FAR)) return null

    if (sheet.speciesId == "srd:species.goliath" &&
        SpeciesRules.giantAncestryBoon(sheet.speciesLineageId) == GiantAncestryBoon.STORMS_THUNDER &&
        sheet.speciesTraitUsesRemaining > 0
    ) {
        val prompt = InterruptPrompt.StormsThunderPrompt(
            defenderId = defender.id,
            attackerId = attacker.id,
            damageTaken = damageTaken,
            attackName = attackName,
            resumeContext = resumeContext,
        )
        events += CombatEvent(
            narrative = "${defender.name} took $damageTaken damage from ${attacker.name}. Use Storm's Thunder?",
            glossaryRefs = listOf("srd:glossary.reaction"),
            tone = CombatEventTone.THREAT,
        )
        return ResolutionResult(state.copy(pendingPrompt = prompt), events)
    }

    val freeKey = SpeciesRules.innateSpellUseKey("srd:spell.hellish_rebuke")
    val hasInnateFree = "srd:spell.hellish_rebuke" in sheet.innateSpeciesSpellIds() && (sheet.featureUsesRemaining[freeKey] ?: 0) > 0
    val preparedOrInnate = "srd:spell.hellish_rebuke" in sheet.preparedSpellIds || "srd:spell.hellish_rebuke" in sheet.innateSpeciesSpellIds()
    val availableSlots = if (preparedOrInnate) {
        sheet.spellSlotsRemaining.filter { (lvl, count) -> lvl >= 1 && count > 0 }.keys.sorted()
    } else {
        emptyList()
    }
    if (hasInnateFree || availableSlots.isNotEmpty()) {
        val prompt = InterruptPrompt.HellishRebukePrompt(
            defenderId = defender.id,
            attackerId = attacker.id,
            damageTaken = damageTaken,
            attackName = attackName,
            hasInnateFreeCast = hasInnateFree,
            availableSlotLevels = availableSlots,
            resumeContext = resumeContext,
        )
        events += CombatEvent(
            narrative = "${defender.name} took $damageTaken damage from ${attacker.name}. Cast Hellish Rebuke?",
            glossaryRefs = listOf("srd:glossary.reaction"),
            tone = CombatEventTone.THREAT,
        )
        return ResolutionResult(state.copy(pendingPrompt = prompt), events)
    }

    return null
}

internal fun hasNaturallyStealthyCover(state: CombatState, actor: Combatant): Boolean {
    if (actor.sheet?.speciesId != "srd:species.halfling") return false
    return state.partyMembers.any { ally ->
        ally.id != actor.id && ally.isAlive && ally.effectiveSize.ordinal > actor.effectiveSize.ordinal
    }
}
