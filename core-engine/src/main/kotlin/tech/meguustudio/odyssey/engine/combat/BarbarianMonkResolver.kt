package tech.meguustudio.odyssey.engine.combat

import tech.meguustudio.odyssey.engine.character.CharacterSheet
import tech.meguustudio.odyssey.engine.dice.D20TestKind
import tech.meguustudio.odyssey.engine.dice.DiceExpr
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.pack.WeaponDef
import tech.meguustudio.odyssey.engine.rules.*

internal fun markRageActivity(state: CombatState, actorId: String): CombatState {
    val actor = state.combatants[actorId] ?: return state
    if (!actor.raging) return state
    val updated = actor.copy(rageExtendedThisTurn = true)
    return state.copy(combatants = state.combatants + (updated.id to updated))
}

internal fun handleEndOfTurnRage(cur: Combatant, events: MutableList<CombatEvent>): Combatant {
    if (!cur.raging) return cur
    val nextRounds = cur.rageRoundsRemaining - 1
    return if ((!cur.rageJustEnteredThisTurn && !cur.rageExtendedThisTurn) || nextRounds <= 0) {
        events += CombatEvent("${cur.name}'s Rage fades.")
        cur.copy(raging = false, rageRoundsRemaining = 0, rageJustEnteredThisTurn = false, rageExtendedThisTurn = false)
    } else {
        cur.copy(rageRoundsRemaining = nextRounds)
    }
}

internal fun ZoneCombatEngine.resolveEnterRage(state: CombatState, actor: Combatant): ResolutionResult {
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Only character combatants can Rage.")
    if (sheet.classId != "srd:class.barbarian") {
        return ResolutionResult(state, emptyList(), "Rage requires the Barbarian class.")
    }
    if (actor.raging) {
        return ResolutionResult(state, emptyList(), "${actor.name} is already Raging.")
    }
    if (sheet.rageUsesRemaining <= 0) {
        return ResolutionResult(state, emptyList(), "No Rage uses remaining.")
    }
    val armorCategory = sheet.equippedArmorId?.let { pack.armor[it]?.category }
    if (armorCategory == ArmorCategory.HEAVY) {
        return ResolutionResult(state, emptyList(), "Unequip Heavy armor before entering Rage.")
    }
    if (actor.economy.bonusActionsRemaining < 1 || isSlowBlocked(actor)) {
        return ResolutionResult(state, emptyList(), "Your Bonus Action is already spent this turn.")
    }

    val events = mutableListOf<CombatEvent>()
    var combatants = state.combatants
    actor.concentration?.let { conc ->
        val (cleared, dropEvents) = endConcentrationEffects(combatants, conc)
        combatants = cleared
        events += CombatEvent(
            narrative = "${actor.name}'s Concentration ends upon entering Rage.",
            glossaryRefs = listOf("srd:glossary.concentration"),
            tone = CombatEventTone.MAGIC,
        )
        events += dropEvents
    }
    val refreshed = combatants.getValue(actor.id)
    val updated = refreshed.copy(
        raging = true,
        rageRoundsRemaining = 100,
        rageJustEnteredThisTurn = true,
        rageExtendedThisTurn = true,
        concentration = null,
        economy = refreshed.economy.copy(
            bonusActionsRemaining = refreshed.economy.bonusActionsRemaining - 1,
            actionOrBonusUsedUnderSlow = refreshed.economy.actionOrBonusUsedUnderSlow || refreshed.slowSpellActive,
        ),
        sheet = sheet.copy(rageUsesRemaining = sheet.rageUsesRemaining - 1),
    )
    events += CombatEvent(
        narrative = "${actor.name} enters Rage (+${SrdMath.barbarianRageDamage(sheet.level)} melee damage, resistance to physical hits).",
        glossaryRefs = listOf("srd:glossary.rage"),
    )
    return ResolutionResult(
        state.copy(combatants = combatants + (updated.id to updated)),
        events,
    )
}

internal fun ZoneCombatEngine.resolveExtendRage(state: CombatState, actor: Combatant): ResolutionResult {
    if (!actor.raging) {
        return ResolutionResult(state, emptyList(), "${actor.name} is not Raging.")
    }
    if (actor.economy.bonusActionsRemaining < 1 || isSlowBlocked(actor)) {
        return ResolutionResult(state, emptyList(), "Your Bonus Action is already spent this turn.")
    }
    val updated = actor.copy(
        rageExtendedThisTurn = true,
        economy = actor.economy.copy(
            bonusActionsRemaining = actor.economy.bonusActionsRemaining - 1,
            actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
        ),
    )
    return ResolutionResult(
        state.copy(combatants = state.combatants + (updated.id to updated)),
        listOf(CombatEvent("${actor.name} spends a Bonus Action to keep Rage going.")),
    )
}

internal fun resolveRecklessAttack(state: CombatState, actor: Combatant): ResolutionResult {
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Only character combatants use Reckless Attack.")
    if (sheet.classId != "srd:class.barbarian" || sheet.level < 2) {
        return ResolutionResult(state, emptyList(), "Reckless Attack requires Barbarian Level 2+.")
    }
    if (actor.recklessAttackActive) {
        return ResolutionResult(state, emptyList(), "Reckless Attack is already active this turn.")
    }
    if (actor.economy.attackRollMadeThisTurn) {
        return ResolutionResult(state, emptyList(), "Reckless Attack must be declared before making your first attack roll.")
    }
    val updated = actor.copy(recklessAttackActive = true)
    return ResolutionResult(
        state.copy(combatants = state.combatants + (updated.id to updated)),
        listOf(CombatEvent("${actor.name} attacks recklessly, trading open defense for Advantage.")),
    )
}

internal fun effectiveMonkWeaponDamageDice(
    weapon: WeaponDef,
    sheet: CharacterSheet,
    pack: ContentPack,
): String {
    if (!sheet.isMartialArtsActive(pack) || !sheet.isMonkWeapon(weapon.id, pack)) {
        return weapon.damageDice
    }
    val base = DiceExpr.parse(weapon.damageDice)
    val ma = DiceExpr.parse(SrdMath.monkMartialArtsDie(sheet.level))
    return if (base.count == 1 && ma.sides > base.sides) {
        SrdMath.monkMartialArtsDie(sheet.level)
    } else {
        weapon.damageDice
    }
}

internal fun ZoneCombatEngine.resolveBonusUnarmedStrike(
    state: CombatState,
    cmd: CombatCommand.BonusUnarmedStrike,
): ResolutionResult {
    val actor = state.combatants.getValue(cmd.actorId)
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Only character combatants use BonusUnarmedStrike.")
    if (sheet.classId != "srd:class.monk" || !sheet.isMartialArtsActive(pack)) {
        return ResolutionResult(state, emptyList(), "Bonus Unarmed Strike requires Monk Martial Arts (unarmored, no shield, Monk weapons).")
    }
    val target = state.combatants[cmd.targetId]
        ?: return ResolutionResult(state, emptyList(), "Select a living target first.")
    if (!target.isAlive) return ResolutionResult(state, emptyList(), "${target.name} is already defeated.")
    if (target.zone != Zone.ENGAGED) {
        return ResolutionResult(state, emptyList(), "${target.name} must be Engaged for an Unarmed Strike.")
    }
    if (actor.economy.bonusActionsRemaining < 1 || isSlowBlocked(actor)) {
        return ResolutionResult(state, emptyList(), "Your Bonus Action is already spent this turn.")
    }

    validateUnarmedMode(state, actor, sheet, target, cmd.mode, cmd.punchAndGrab)?.let { reason ->
        return ResolutionResult(state, emptyList(), reason)
    }

    val updatedActor = actor.copy(
        economy = actor.economy.copy(
            bonusActionsRemaining = actor.economy.bonusActionsRemaining - 1,
            actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
        ),
    )
    val nextState = state.copy(combatants = state.combatants + (updatedActor.id to updatedActor))
    val events = mutableListOf<CombatEvent>()
    return when (cmd.mode) {
        UnarmedStrikeMode.DAMAGE -> resolveUnarmedDamage(
            nextState, updatedActor.id, target.id, cmd.punchAndGrab, cmd.useGiantAncestry, events,
        )
        UnarmedStrikeMode.GRAPPLE -> resolveUnarmedGrapple(nextState, updatedActor.id, target.id, events)
        UnarmedStrikeMode.SHOVE_PRONE -> resolveUnarmedShove(nextState, updatedActor.id, target.id, push = false, events = events)
        UnarmedStrikeMode.SHOVE_PUSH -> resolveUnarmedShove(nextState, updatedActor.id, target.id, push = true, events = events)
    }
}

internal fun ZoneCombatEngine.resolveMonkFocusAction(
    state: CombatState,
    cmd: CombatCommand.MonkFocusAction,
): ResolutionResult {
    val actor = state.combatants.getValue(cmd.actorId)
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Only character combatants use Monk Focus.")
    if (sheet.classId != "srd:class.monk" || sheet.level < 2) {
        return ResolutionResult(state, emptyList(), "Monk's Focus requires Monk Level 2+.")
    }
    if (actor.economy.bonusActionsRemaining < 1 || isSlowBlocked(actor)) {
        return ResolutionResult(state, emptyList(), "Your Bonus Action is already spent this turn.")
    }

    val baseEcon = actor.economy.copy(
        bonusActionsRemaining = actor.economy.bonusActionsRemaining - 1,
        actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
    )

    return when (cmd.mode) {
        MonkFocusActionMode.PATIENT_DEFENSE_FREE -> {
            val updated = actor.copy(economy = baseEcon.copy(disengagedThisTurn = true))
            ResolutionResult(
                state.copy(combatants = state.combatants + (updated.id to updated)),
                listOf(CombatEvent("${actor.name} uses Patient Defense to Disengage.")),
            )
        }
        MonkFocusActionMode.PATIENT_DEFENSE_FOCUS -> {
            if (sheet.focusPointsRemaining < 1) {
                return ResolutionResult(state, emptyList(), "Not enough Focus Points for Patient Defense.")
            }
            val updated = actor.copy(
                economy = baseEcon.copy(disengagedThisTurn = true, dodgingUntilNextTurn = true),
                sheet = sheet.copy(focusPointsRemaining = sheet.focusPointsRemaining - 1),
            )
            ResolutionResult(
                state.copy(combatants = state.combatants + (updated.id to updated)),
                listOf(CombatEvent("${actor.name} spends 1 Focus to Disengage and Dodge.")),
            )
        }
        MonkFocusActionMode.STEP_OF_THE_WIND_FREE -> {
            val updated = actor.copy(economy = baseEcon.copy(moveAvailable = true, dashingThisTurn = true))
            ResolutionResult(
                state.copy(combatants = state.combatants + (updated.id to updated)),
                listOf(CombatEvent("${actor.name} uses Step of the Wind to Dash.")),
            )
        }
        MonkFocusActionMode.STEP_OF_THE_WIND_FOCUS -> {
            if (sheet.focusPointsRemaining < 1) {
                return ResolutionResult(state, emptyList(), "Not enough Focus Points for Step of the Wind.")
            }
            val updated = actor.copy(
                economy = baseEcon.copy(moveAvailable = true, dashingThisTurn = true, disengagedThisTurn = true),
                sheet = sheet.copy(focusPointsRemaining = sheet.focusPointsRemaining - 1),
            )
            ResolutionResult(
                state.copy(combatants = state.combatants + (updated.id to updated)),
                listOf(CombatEvent("${actor.name} spends 1 Focus to Dash and Disengage.")),
            )
        }
        MonkFocusActionMode.FLURRY_OF_BLOWS -> {
            if (!sheet.isMartialArtsActive(pack)) {
                return ResolutionResult(state, emptyList(), "Flurry of Blows requires Monk Martial Arts active.")
            }
            if (sheet.focusPointsRemaining < 1) {
                return ResolutionResult(state, emptyList(), "Not enough Focus Points for Flurry of Blows.")
            }
            val targetId = cmd.targetId
                ?: return ResolutionResult(state, emptyList(), "Select a living target first.")
            val firstTarget = state.combatants[targetId]
                ?: return ResolutionResult(state, emptyList(), "Select a living target first.")
            if (!firstTarget.isAlive || firstTarget.zone != Zone.ENGAGED) {
                return ResolutionResult(state, emptyList(), "${firstTarget.name} must be alive and Engaged for Flurry of Blows.")
            }
            val secondTargetId = cmd.secondTargetId ?: targetId
            val secondTech = cmd.secondOpenHandTechnique ?: cmd.openHandTechnique

            val updatedActor = actor.copy(
                economy = baseEcon,
                sheet = sheet.copy(focusPointsRemaining = sheet.focusPointsRemaining - 1),
            )
            val events = mutableListOf<CombatEvent>(
                CombatEvent("${actor.name} spends 1 Focus for Flurry of Blows."),
            )
            var curState = state.copy(combatants = state.combatants + (updatedActor.id to updatedActor))

            val resumeCtx = FlurryResumeContext(
                actorId = actor.id,
                targetId = secondTargetId,
                openHandTechnique = secondTech,
                remainingStrikes = 1,
            )
            val strike1 = executeMonkFlurryStrike(
                state = curState,
                actorId = actor.id,
                targetId = targetId,
                technique = cmd.openHandTechnique,
                resumeForNextStrike = resumeCtx,
                events = events,
            )
            if (strike1.state.pendingPrompt != null || strike1.state.status != CombatStatus.ACTIVE) {
                return strike1
            }
            curState = strike1.state

            val secondTarget = curState.combatants[secondTargetId]
                ?.takeIf { it.isAlive && it.zone == Zone.ENGAGED }
                ?: curState.enemies.firstOrNull { it.isAlive && it.zone == Zone.ENGAGED }
            if (secondTarget != null) {
                return executeMonkFlurryStrike(
                    state = curState,
                    actorId = actor.id,
                    targetId = secondTarget.id,
                    technique = secondTech,
                    resumeForNextStrike = null,
                    events = events,
                )
            }
            return ResolutionResult(checkVictoryOrDefeat(curState), events)
        }
    }
}

internal fun ZoneCombatEngine.executeMonkFlurryStrike(
    state: CombatState,
    actorId: String,
    targetId: String,
    technique: OpenHandTechnique,
    resumeForNextStrike: FlurryResumeContext?,
    events: MutableList<CombatEvent>,
): ResolutionResult {
    val strikeRes = resolveUnarmedDamage(
        state = state,
        actorId = actorId,
        targetId = targetId,
        punchAndGrab = false,
        useGiantAncestry = false,
        events = events,
        openHandTechnique = technique,
        flurryResume = resumeForNextStrike,
    )
    return strikeRes
}

internal fun ZoneCombatEngine.applyOpenHandTechnique(
    state: CombatState,
    actorId: String,
    targetId: String,
    technique: OpenHandTechnique,
    events: MutableList<CombatEvent>,
): CombatState {
    if (technique == OpenHandTechnique.NONE) return state
    val actor = state.combatants.getValue(actorId)
    val sheet = actor.sheet ?: return state
    if (sheet.subclassId != "srd:subclass.open_hand" || sheet.level < 3) return state
    val target = state.combatants[targetId] ?: return state
    if (!target.isAlive) return state
    val dc = sheet.monkFocusSaveDc()

    return when (technique) {
        OpenHandTechnique.NONE -> state
        OpenHandTechnique.ADDLE -> {
            val addled = target.copy(cannotMakeOpportunityAttacks = true)
            events += CombatEvent("${target.name} cannot take Opportunity Attacks until its next turn.")
            state.copy(combatants = state.combatants + (addled.id to addled))
        }
        OpenHandTechnique.PUSH -> {
            val save = rollCombatantSave(target, Ability.STR, dc, "${target.name} STR Save vs Open Hand Push")
            if (!save.isSuccess && target.zone != Zone.FAR) {
                val pushed = target.copy(zone = target.zone.moveFarther())
                val cleaned = breakGrapplesOutOfEngaged(state.combatants + (pushed.id to pushed))
                events += CombatEvent("${actor.name} drives ${target.name} back to ${pushed.zone.displayName()} (DC $dc failed).", roll = save)
                state.copy(combatants = cleaned)
            } else {
                events += CombatEvent("${target.name} resists Open Hand Push (DC $dc).", roll = save)
                state
            }
        }
        OpenHandTechnique.TOPPLE -> {
            val save = rollCombatantSave(target, Ability.DEX, dc, "${target.name} DEX Save vs Open Hand Topple")
            if (!save.isSuccess && Condition.PRONE !in target.conditionImmunities) {
                val prone = target.copy(conditions = target.conditions + Condition.PRONE)
                events += CombatEvent("${actor.name} sweeps ${target.name} Prone (DC $dc failed).", roll = save, glossaryRefs = listOf("srd:glossary.prone"))
                state.copy(combatants = state.combatants + (prone.id to prone))
            } else {
                events += CombatEvent("${target.name} resists Open Hand Topple (DC $dc).", roll = save)
                state
            }
        }
    }
}

internal fun ZoneCombatEngine.resolveUncannyMetabolism(state: CombatState, actor: Combatant): ResolutionResult {
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Only character combatants use Uncanny Metabolism.")
    if (sheet.classId != "srd:class.monk" || sheet.level < 2) {
        return ResolutionResult(state, emptyList(), "Uncanny Metabolism requires Monk Level 2+.")
    }
    if (state.round != 1) {
        return ResolutionResult(state, emptyList(), "Uncanny Metabolism can only be triggered when rolling Initiative (Round 1).")
    }
    if ((sheet.featureUsesRemaining["uncanny_metabolism"] ?: 0) <= 0) {
        return ResolutionResult(state, emptyList(), "Uncanny Metabolism already used since last Long Rest.")
    }
    val maxFocus = SrdMath.monkFocusPointsMax(sheet.level)
    val healRoll = roller.rollExpression(SrdMath.monkMartialArtsDie(sheet.level), extraFlatBonus = sheet.level)
    val nextHp = (actor.currentHp + healRoll.total).coerceAtMost(actor.maxHp)
    val updated = actor.copy(
        currentHp = nextHp,
        sheet = sheet.copy(
            focusPointsRemaining = maxFocus,
            featureUsesRemaining = sheet.featureUsesRemaining + ("uncanny_metabolism" to 0),
        ),
    )
    return ResolutionResult(
        state.copy(combatants = state.combatants + (updated.id to updated)),
        listOf(
            CombatEvent(
                narrative = "${actor.name} regains all Focus Points and ${healRoll.total} HP with Uncanny Metabolism.",
                damageRoll = healRoll,
                tone = CombatEventTone.RECOVERY,
            )
        ),
    )
}

internal fun maybePromptStunningStrike(
    state: CombatState,
    actorId: String,
    targetId: String,
    flurryResume: FlurryResumeContext?,
    events: MutableList<CombatEvent>,
): ResolutionResult? {
    val actor = state.combatants[actorId] ?: return null
    val sheet = actor.sheet ?: return null
    val target = state.combatants[targetId] ?: return null
    if (sheet.classId != "srd:class.monk" || sheet.level < 5) return null
    if (sheet.focusPointsRemaining < 1 || actor.economy.stunningStrikeUsedThisTurn || !target.isAlive) return null

    val prompt = InterruptPrompt.StunningStrikePrompt(
        actorId = actor.id,
        targetId = target.id,
        flurryResume = flurryResume,
    )
    events += CombatEvent(
        narrative = "${actor.name} hits ${target.name}. Spend 1 Focus for Stunning Strike?",
        tone = CombatEventTone.THREAT,
    )
    return ResolutionResult(state.copy(pendingPrompt = prompt), events)
}

internal fun ZoneCombatEngine.resolveStunningStrike(
    state: CombatState,
    cmd: CombatCommand.RespondStunningStrike,
): ResolutionResult {
    val prompt = state.pendingPrompt as? InterruptPrompt.StunningStrikePrompt
        ?: return ResolutionResult(state, emptyList(), "No Stunning Strike prompt pending.")
    val actor = state.combatants.getValue(prompt.actorId)
    val sheet = actor.sheet!!
    val events = mutableListOf<CombatEvent>()
    var curState = state.copy(pendingPrompt = null)

    if (cmd.useStunningStrike) {
        if (sheet.focusPointsRemaining < 1) {
            return ResolutionResult(state, emptyList(), "Not enough Focus Points for Stunning Strike.")
        }
        val target = curState.combatants.getValue(prompt.targetId)
        val updatedActor = actor.copy(
            economy = actor.economy.copy(stunningStrikeUsedThisTurn = true),
            sheet = sheet.copy(focusPointsRemaining = sheet.focusPointsRemaining - 1),
        )
        curState = curState.copy(combatants = curState.combatants + (updatedActor.id to updatedActor))

        val dc = sheet.monkFocusSaveDc()
        val save = rollCombatantSave(target, Ability.CON, dc, "${target.name} CON Save vs Stunning Strike")
        if (!save.isSuccess && Condition.STUNNED !in target.conditionImmunities) {
            val timed = TimedCondition(
                condition = Condition.STUNNED,
                remainingTurns = 2,
                sourceSpellId = "stunning_strike",
                sourceActorId = actor.id,
            )
            var stunned = target.copy(
                conditions = target.conditions + Condition.STUNNED,
                timedConditions = target.timedConditions + timed,
            )
            var combatants = curState.combatants + (stunned.id to stunned)
            stunned.concentration?.let { conc ->
                stunned = stunned.copy(concentration = null)
                combatants = combatants + (stunned.id to stunned)
                val (cleared, dropEvents) = endConcentrationEffects(combatants, conc)
                combatants = cleared
                events += CombatEvent(
                    narrative = "${stunned.name} loses Concentration while Stunned.",
                    glossaryRefs = listOf("srd:glossary.concentration"),
                    tone = CombatEventTone.MAGIC,
                )
                events += dropEvents
            }
            combatants = handleIncapacitationSideEffects(combatants, stunned.id, events)
            curState = curState.copy(combatants = combatants)
            events += CombatEvent(
                narrative = "${actor.name} spends 1 Focus on Stunning Strike. ${target.name} is Stunned (DC $dc failed).",
                roll = save,
                glossaryRefs = listOf("srd:glossary.stunned"),
            )
        } else {
            val grazed = target.copy(stunningStrikeGrazedByActorId = actor.id)
            curState = curState.copy(combatants = curState.combatants + (grazed.id to grazed))
            events += CombatEvent(
                narrative = "${target.name} resists Stunning Strike (DC $dc). Its Speed is halved and the next attack has Advantage.",
                roll = save,
                glossaryRefs = listOf("srd:glossary.stunning_strike"),
            )
        }
    } else {
        events += CombatEvent("${actor.name} declines Stunning Strike.")
    }

    val resume = prompt.flurryResume
    if (resume != null && curState.status == CombatStatus.ACTIVE) {
        val monkNow = curState.combatants[resume.actorId]
        val secondTarget = curState.combatants[resume.targetId]
            ?.takeIf { it.isAlive && it.zone == Zone.ENGAGED }
            ?: curState.enemies.firstOrNull { it.isAlive && it.zone == Zone.ENGAGED }
        if (monkNow != null && monkNow.isAlive && !monkNow.isIncapacitated && secondTarget != null) {
            return executeMonkFlurryStrike(
                state = curState,
                actorId = monkNow.id,
                targetId = secondTarget.id,
                technique = resume.openHandTechnique,
                resumeForNextStrike = null,
                events = events,
            )
        }
    }

    return ResolutionResult(checkVictoryOrDefeat(curState), events)
}

internal fun ZoneCombatEngine.resolveDeflectAttacks(
    state: CombatState,
    cmd: CombatCommand.RespondDeflectAttacks,
): ResolutionResult {
    val prompt = state.pendingPrompt as? InterruptPrompt.DeflectAttacksPrompt
        ?: return ResolutionResult(state, emptyList(), "No Deflect Attacks prompt pending.")
    val defender = state.combatants.getValue(prompt.defenderId)
    val sheet = defender.sheet!!
    val events = mutableListOf<CombatEvent>()
    var curState = state.copy(pendingPrompt = null)
    val allChunks = listOf(PendingDamageChunk(prompt.incomingDamage, prompt.damageType)) + prompt.extraDamageChunks

    if (cmd.useDeflect) {
        val dexMod = sheet.abilityMod(Ability.DEX)
        val roll = roller.rollExpression("1d10", extraFlatBonus = dexMod + sheet.level)
        var remainingReduction = roll.total
        val reducedChunks = allChunks.map { chunk ->
            val absorbed = minOf(chunk.amount, remainingReduction)
            remainingReduction -= absorbed
            chunk.copy(amount = chunk.amount - absorbed)
        }
        val totalRemaining = reducedChunks.sumOf { it.amount }
        val spentDefender = defender.copy(economy = defender.economy.copy(reactionAvailable = false))
        curState = curState.copy(combatants = curState.combatants + (spentDefender.id to spentDefender))
        events += CombatEvent(
            narrative = "${defender.name} uses Deflect Attacks (Reaction), reducing ${prompt.attackName} by ${roll.total} ($totalRemaining taken).",
            damageRoll = roll,
            glossaryRefs = listOf("srd:glossary.reaction"),
            tone = CombatEventTone.RECOVERY,
        )
        reducedChunks.filter { it.amount > 0 }.forEach { chunk ->
            val (ds, de) = applyDamageInState(curState, defender.id, chunk.amount, chunk.damageType, prompt.attackName)
            curState = ds
            events += de
        }
        curState = applyMonsterOnHitConditions(curState, defender.id, prompt.onHitConditions, prompt.attackName, prompt.attackerId, events)

        val currentDefender = curState.combatants.getValue(defender.id)
        val currentSheet = currentDefender.sheet!!
        if (totalRemaining == 0 && cmd.redirectIfZero && currentSheet.focusPointsRemaining >= 1) {
            val maxRange = if (prompt.isRangedAttack) Zone.FAR else Zone.ENGAGED
            val redirectTarget = (cmd.redirectTargetId ?: prompt.attackerId)
                .let { curState.combatants[it] }
                ?.takeIf { it.isAlive && it.zone.withinRange(maxRange) }
            if (redirectTarget != null) {
                val paidDefender = currentDefender.copy(
                    sheet = currentSheet.copy(focusPointsRemaining = currentSheet.focusPointsRemaining - 1),
                )
                curState = curState.copy(combatants = curState.combatants + (paidDefender.id to paidDefender))
                val maParsed = DiceExpr.parse(SrdMath.monkMartialArtsDie(currentSheet.level))
                val redirRoll = roller.rollExpression("${maParsed.count * 2}d${maParsed.sides}", extraFlatBonus = dexMod)
                val dc = currentSheet.monkFocusSaveDc()
                val save = rollCombatantSave(redirectTarget, Ability.DEX, dc, "${redirectTarget.name} DEX Save vs Deflect Redirect")
                if (!save.isSuccess) {
                    val (ds, de) = applyDamageInState(curState, redirectTarget.id, redirRoll.total, prompt.damageType, "Deflect Attacks")
                    curState = ds
                    events += CombatEvent(
                        narrative = "${defender.name} spends 1 Focus to redirect ${redirRoll.total} ${prompt.damageType.displayName()} damage at ${redirectTarget.name}.",
                        roll = save,
                        damageRoll = redirRoll,
                    )
                    events += de
                } else {
                    events += CombatEvent("${redirectTarget.name} dodges ${defender.name}'s redirected attack (DC $dc).", roll = save)
                }
            }
        }
    } else {
        val beforeHp = curState.combatants.getValue(defender.id).currentHp
        events += CombatEvent("${defender.name} declines Deflect Attacks and takes ${allChunks.sumOf { it.amount }} damage from ${prompt.attackName}.")
        allChunks.forEach { chunk ->
            val (ds, de) = applyDamageInState(curState, defender.id, chunk.amount, chunk.damageType, prompt.attackName)
            curState = ds
            events += de
        }
        curState = applyMonsterOnHitConditions(curState, defender.id, prompt.onHitConditions, prompt.attackName, prompt.attackerId, events)
        val actualTaken = (beforeHp - curState.combatants.getValue(defender.id).currentHp).coerceAtLeast(0)
        if (actualTaken > 0) {
            val reactionPrompt = tryPostDamageReactionPrompt(curState, defender.id, prompt.attackerId, actualTaken, prompt.attackName, prompt.resumeContext, events)
            if (reactionPrompt != null) return reactionPrompt
        }
    }

    return finishInterruptAndResumeMultiattack(curState, prompt.resumeContext, events)
}

internal fun clearMonkTurnEffects(
    state: CombatState,
    startingActorId: String,
    events: MutableList<CombatEvent>,
): CombatState {
    val updated = state.combatants.mapValues { (_, c) ->
        var next = c
        if (next.stunningStrikeGrazedByActorId == startingActorId) {
            next = next.copy(stunningStrikeGrazedByActorId = null)
        }
        if (next.timedConditions.any { it.sourceSpellId == "stunning_strike" && it.sourceActorId == startingActorId }) {
            val remainingTimed = next.timedConditions.filterNot {
                it.sourceSpellId == "stunning_strike" && it.sourceActorId == startingActorId
            }
            val stillStunned = remainingTimed.any { it.condition == Condition.STUNNED }
            next = next.copy(
                timedConditions = remainingTimed,
                conditions = if (stillStunned) next.conditions else next.conditions - Condition.STUNNED,
            )
            if (!stillStunned) {
                events += CombatEvent("${next.name} is no longer Stunned.")
            }
        }
        next
    }
    return state.copy(combatants = updated)
}
