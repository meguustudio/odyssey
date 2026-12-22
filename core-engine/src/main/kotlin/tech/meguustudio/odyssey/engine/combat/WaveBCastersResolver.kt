package tech.meguustudio.odyssey.engine.combat

import tech.meguustudio.odyssey.engine.character.CharacterSheet
import tech.meguustudio.odyssey.engine.dice.D20Outcome
import tech.meguustudio.odyssey.engine.dice.D20RollBreakdown
import tech.meguustudio.odyssey.engine.dice.D20TestKind
import tech.meguustudio.odyssey.engine.dice.DiceExpr
import tech.meguustudio.odyssey.engine.dice.DiceRollResult
import tech.meguustudio.odyssey.engine.pack.ApplyConditionEffect
import tech.meguustudio.odyssey.engine.pack.DamageEffect
import tech.meguustudio.odyssey.engine.pack.SpellDef
import tech.meguustudio.odyssey.engine.rules.*

internal fun syncWarlockPactSlots(sheet: CharacterSheet): CharacterSheet =
    if (sheet.classId == "srd:class.warlock") {
        sheet.copy(pactSlotsRemaining = sheet.spellSlotsRemaining.values.sum())
    } else {
        sheet
    }

internal fun ZoneCombatEngine.resolveGrantBardicInspiration(
    state: CombatState,
    cmd: CombatCommand.GrantBardicInspiration,
): ResolutionResult {
    val actor = state.combatants.getValue(cmd.actorId)
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Only character combatants use Bardic Inspiration.")
    if (sheet.classId != "srd:class.bard") {
        return ResolutionResult(state, emptyList(), "Bardic Inspiration requires the Bard class.")
    }
    if (sheet.bardicInspirationRemaining <= 0) {
        return ResolutionResult(state, emptyList(), "No Bardic Inspiration uses remaining.")
    }
    if (actor.economy.bonusActionsRemaining < 1 || isSlowBlocked(actor)) {
        return ResolutionResult(state, emptyList(), "Your Bonus Action is already spent this turn.")
    }
    val target = state.combatants[cmd.targetId]
        ?: return ResolutionResult(state, emptyList(), "Select a living ally first.")
    if (target.id == actor.id || target.faction != actor.faction || !target.isAlive) {
        return ResolutionResult(state, emptyList(), "Bardic Inspiration must target another living ally.")
    }
    val die = SrdMath.bardicInspirationDie(sheet.level)
    val updatedActor = actor.copy(
        economy = actor.economy.copy(
            bonusActionsRemaining = actor.economy.bonusActionsRemaining - 1,
            actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
        ),
        sheet = sheet.copy(bardicInspirationRemaining = sheet.bardicInspirationRemaining - 1),
    )
    val updatedTarget = target.copy(bardicInspirationDie = die)
    return ResolutionResult(
        state.copy(combatants = state.combatants + (updatedActor.id to updatedActor) + (updatedTarget.id to updatedTarget)),
        listOf(
            CombatEvent(
                narrative = "${actor.name} inspires ${target.name} with Bardic Inspiration ($die).",
                glossaryRefs = listOf("srd:glossary.bonus_action"),
                tone = CombatEventTone.RECOVERY,
            )
        ),
    )
}

internal fun resolveFontOfInspirationRecover(
    state: CombatState,
    cmd: CombatCommand.FontOfInspirationRecover,
): ResolutionResult {
    val actor = state.combatants.getValue(cmd.actorId)
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Only character combatants use Font of Inspiration.")
    if (sheet.classId != "srd:class.bard" || sheet.level < 5) {
        return ResolutionResult(state, emptyList(), "Font of Inspiration requires Bard Level 5+.")
    }
    val maxBi = SrdMath.bardicInspirationMax(sheet.abilityMod(Ability.CHA))
    if (sheet.bardicInspirationRemaining >= maxBi) {
        return ResolutionResult(state, emptyList(), "Bardic Inspiration is already at maximum ($maxBi).")
    }
    if (cmd.slotLevel < 1 || (sheet.spellSlotsRemaining[cmd.slotLevel] ?: 0) <= 0) {
        return ResolutionResult(state, emptyList(), "No Level ${cmd.slotLevel} spell slot remaining.")
    }
    val updatedSheet = sheet.copy(
        spellSlotsRemaining = sheet.spellSlotsRemaining + (cmd.slotLevel to ((sheet.spellSlotsRemaining[cmd.slotLevel] ?: 1) - 1)),
        bardicInspirationRemaining = sheet.bardicInspirationRemaining + 1,
    )
    val updated = actor.copy(sheet = updatedSheet)
    return ResolutionResult(
        state.copy(combatants = state.combatants + (updated.id to updated)),
        listOf(
            CombatEvent(
                narrative = "${actor.name} expends a Level ${cmd.slotLevel} slot to regain 1 Bardic Inspiration use (${updatedSheet.bardicInspirationRemaining}/$maxBi).",
                tone = CombatEventTone.MAGIC,
            )
        ),
    )
}

internal fun findCuttingWordsBard(state: CombatState, attackerId: String): Combatant? =
    state.partyMembers.firstOrNull { member ->
        member.isAlive &&
            member.canTakeReaction &&
            member.id != attackerId &&
            member.sheet?.classId == "srd:class.bard" &&
            member.sheet.subclassId == "srd:subclass.lore" &&
            member.sheet.level >= 3 &&
            member.sheet.bardicInspirationRemaining > 0
    }

internal fun ZoneCombatEngine.resolveCuttingWords(
    state: CombatState,
    cmd: CombatCommand.RespondCuttingWords,
): ResolutionResult {
    val prompt = state.pendingPrompt as? InterruptPrompt.CuttingWordsPrompt
        ?: return ResolutionResult(state, emptyList(), "No Cutting Words prompt pending.")
    val bard = state.combatants.getValue(prompt.bardId)
    val bardSheet = bard.sheet!!
    val defender = state.combatants.getValue(prompt.defenderId)
    val events = mutableListOf<CombatEvent>()
    var curState = state.copy(pendingPrompt = null)
    val chunks = listOf(PendingDamageChunk(prompt.pendingDamage, prompt.damageType)) + prompt.extraDamageChunks

    if (cmd.useCuttingWords) {
        val dieExpr = SrdMath.bardicInspirationDie(bardSheet.level)
        val roll = roller.rollExpression(dieExpr)
        val spentBard = bard.copy(
            economy = bard.economy.copy(reactionAvailable = false),
            sheet = bardSheet.copy(bardicInspirationRemaining = (bardSheet.bardicInspirationRemaining - 1).coerceAtLeast(0)),
        )
        curState = curState.copy(combatants = curState.combatants + (spentBard.id to spentBard))

        if (!cmd.reduceDamage) {
            val reducedTotal = prompt.incomingAttackTotal - roll.total
            if (reducedTotal < prompt.currentAc) {
                events += CombatEvent(
                    narrative = "${bard.name} uses Cutting Words ($dieExpr = -${roll.total}), turning ${prompt.attackName} ($reducedTotal vs AC ${prompt.currentAc}) into a miss.",
                    damageRoll = roll,
                    glossaryRefs = listOf("srd:glossary.reaction"),
                    tone = CombatEventTone.RECOVERY,
                )
                return finishInterruptAndResumeMultiattack(curState, prompt.resumeContext, events)
            }
            events += CombatEvent(
                narrative = "${bard.name} uses Cutting Words ($dieExpr = -${roll.total}), lowering ${prompt.attackName} to $reducedTotal, but it still hits AC ${prompt.currentAc}.",
                damageRoll = roll,
                glossaryRefs = listOf("srd:glossary.reaction"),
            )
            val beforeHp = curState.combatants.getValue(defender.id).currentHp
            chunks.forEach { chunk ->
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
        } else {
            val reducedPrimary = (prompt.pendingDamage - roll.total).coerceAtLeast(0)
            events += CombatEvent(
                narrative = "${bard.name} uses Cutting Words ($dieExpr = -${roll.total}) to reduce ${prompt.attackName}'s damage to ${reducedPrimary + prompt.extraDamageChunks.sumOf { it.amount }}.",
                damageRoll = roll,
                glossaryRefs = listOf("srd:glossary.reaction"),
                tone = CombatEventTone.RECOVERY,
            )
            val beforeHp = curState.combatants.getValue(defender.id).currentHp
            if (reducedPrimary > 0) {
                val (ds, de) = applyDamageInState(curState, defender.id, reducedPrimary, prompt.damageType, prompt.attackName)
                curState = ds
                events += de
            }
            prompt.extraDamageChunks.forEach { chunk ->
                val (dsExtra, deExtra) = applyDamageInState(curState, defender.id, chunk.amount, chunk.damageType, prompt.attackName)
                curState = dsExtra
                events += deExtra
            }
            curState = applyMonsterOnHitConditions(curState, defender.id, prompt.onHitConditions, prompt.attackName, prompt.attackerId, events)
            val actualTaken = (beforeHp - curState.combatants.getValue(defender.id).currentHp).coerceAtLeast(0)
            if (actualTaken > 0) {
                val reactionPrompt = tryPostDamageReactionPrompt(curState, defender.id, prompt.attackerId, actualTaken, prompt.attackName, prompt.resumeContext, events)
                if (reactionPrompt != null) return reactionPrompt
            }
        }
    } else {
        val beforeHp = curState.combatants.getValue(defender.id).currentHp
        events += CombatEvent("${bard.name} declines Cutting Words.")
        chunks.forEach { chunk ->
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

internal fun ZoneCombatEngine.resolveBardicInspirationBoost(
    state: CombatState,
    cmd: CombatCommand.RespondBardicInspiration,
): ResolutionResult {
    val prompt = state.pendingPrompt as? InterruptPrompt.BardicInspirationPrompt
        ?: return ResolutionResult(state, emptyList(), "No Bardic Inspiration prompt pending.")
    val actor = state.combatants.getValue(prompt.actorId)
    val sheet = actor.sheet!!
    val target = state.combatants.getValue(prompt.targetId)
    val weapon = pack.weapons.getValue(prompt.weaponId)
    val attackAbility = sheet.weaponAttackAbility(weapon.id, pack)
    val abilityMod = sheet.abilityMod(attackAbility)
    val masteryActive = sheet.hasMasteryFor(weapon.id)
    val events = mutableListOf<CombatEvent>()
    var nextState = state.copy(pendingPrompt = null)

    if (!cmd.useInspiration) {
        if (masteryActive && weapon.mastery == WeaponMastery.GRAZE && abilityMod > 0) {
            val (ds, de) = applyDamageInState(nextState, target.id, abilityMod, weapon.damageType, "Graze (${weapon.name})")
            nextState = ds
            events += CombatEvent("${actor.name} keeps Bardic Inspiration; Graze deals $abilityMod ${weapon.damageType.displayName()} damage.")
            events += de
        } else {
            events += CombatEvent("${actor.name} keeps Bardic Inspiration. The attack misses.")
        }
        return ResolutionResult(checkVictoryOrDefeat(nextState), events)
    }

    val biRoll = roller.rollExpression(prompt.dieExpr)
    val boostedTotal = prompt.previousRoll.total + biRoll.total
    val hit = boostedTotal >= prompt.previousRoll.targetNumber
    val boostedBreakdown = prompt.previousRoll.copy(
        bonusDiceExpr = prompt.dieExpr,
        bonusDiceTotal = prompt.previousRoll.bonusDiceTotal + biRoll.total,
        total = boostedTotal,
        outcome = if (hit) D20Outcome.HIT else D20Outcome.MISS,
    )
    val updatedActor = actor.copy(bardicInspirationDie = null)
    nextState = nextState.copy(combatants = nextState.combatants + (updatedActor.id to updatedActor))

    if (!hit) {
        if (masteryActive && weapon.mastery == WeaponMastery.GRAZE && abilityMod > 0) {
            val (ds, de) = applyDamageInState(nextState, target.id, abilityMod, weapon.damageType, "Graze (${weapon.name})")
            nextState = ds
            events += CombatEvent("${actor.name} adds Bardic Inspiration (+${biRoll.total} to $boostedTotal) and still misses; Graze deals $abilityMod ${weapon.damageType.displayName()} damage.", roll = boostedBreakdown, damageRoll = biRoll)
            events += de
        } else {
            events += CombatEvent("${actor.name} adds Bardic Inspiration (+${biRoll.total} to $boostedTotal), still missing ${target.name}.", roll = boostedBreakdown, damageRoll = biRoll)
        }
        return ResolutionResult(checkVictoryOrDefeat(nextState), events)
    }

    events += CombatEvent("${actor.name} spends Bardic Inspiration (+${biRoll.total} to $boostedTotal) and turns a miss into a hit.", roll = boostedBreakdown, damageRoll = biRoll, tone = CombatEventTone.CRIT_MOMENT)
    return applyWeaponHitResolution(
        state = nextState,
        actorId = updatedActor.id,
        targetId = target.id,
        weapon = weapon,
        atkRoll = boostedBreakdown,
        isOffhandNick = prompt.isOffhandNick,
        cunningStrike = prompt.cunningStrike,
        cleaveSecondTargetId = prompt.cleaveSecondTargetId,
        priorEvents = events,
    )
}

internal fun ZoneCombatEngine.resolveActivateInnateSorcery(
    state: CombatState,
    actor: Combatant,
): ResolutionResult {
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Only character combatants use Innate Sorcery.")
    if (sheet.classId != "srd:class.sorcerer") {
        return ResolutionResult(state, emptyList(), "Innate Sorcery requires the Sorcerer class.")
    }
    if (actor.innateSorceryActive) {
        return ResolutionResult(state, emptyList(), "Innate Sorcery is already active.")
    }
    if (sheet.innateSorceryUsesRemaining <= 0) {
        return ResolutionResult(state, emptyList(), "No Innate Sorcery uses remaining.")
    }
    if (actor.economy.bonusActionsRemaining < 1 || isSlowBlocked(actor)) {
        return ResolutionResult(state, emptyList(), "Your Bonus Action is already spent this turn.")
    }
    val updated = actor.copy(
        innateSorceryActive = true,
        innateSorceryRoundsRemaining = 10,
        economy = actor.economy.copy(
            bonusActionsRemaining = actor.economy.bonusActionsRemaining - 1,
            actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
        ),
        sheet = sheet.copy(innateSorceryUsesRemaining = sheet.innateSorceryUsesRemaining - 1),
    )
    return ResolutionResult(
        state.copy(combatants = state.combatants + (updated.id to updated)),
        listOf(CombatEvent("${actor.name} unleashes Innate Sorcery (+1 Sorcerer spell DC and Advantage on Sorcerer spell attacks).", tone = CombatEventTone.MAGIC)),
    )
}

internal fun resolveFontOfMagicSlotToPoints(
    state: CombatState,
    cmd: CombatCommand.FontOfMagicSlotToPoints,
): ResolutionResult {
    val actor = state.combatants.getValue(cmd.actorId)
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Only character combatants use Font of Magic.")
    if (sheet.classId != "srd:class.sorcerer" || sheet.level < 2) {
        return ResolutionResult(state, emptyList(), "Font of Magic requires Sorcerer Level 2+.")
    }
    if (cmd.slotLevel < 1 || (sheet.spellSlotsRemaining[cmd.slotLevel] ?: 0) <= 0) {
        return ResolutionResult(state, emptyList(), "No Level ${cmd.slotLevel} spell slot remaining.")
    }
    val maxSp = SrdMath.sorceryPointsMax(sheet.level)
    val nextSp = (sheet.sorceryPointsRemaining + cmd.slotLevel).coerceAtMost(maxSp)
    val nextSlots = sheet.spellSlotsRemaining + (cmd.slotLevel to ((sheet.spellSlotsRemaining[cmd.slotLevel] ?: 1) - 1))
    val updated = actor.copy(sheet = sheet.copy(spellSlotsRemaining = nextSlots, sorceryPointsRemaining = nextSp))
    return ResolutionResult(
        state.copy(combatants = state.combatants + (updated.id to updated)),
        listOf(CombatEvent("${actor.name} converts a Level ${cmd.slotLevel} slot into Sorcery Points ($nextSp/$maxSp).", tone = CombatEventTone.MAGIC)),
    )
}

internal fun ZoneCombatEngine.resolveFontOfMagicPointsToSlot(
    state: CombatState,
    cmd: CombatCommand.FontOfMagicPointsToSlot,
): ResolutionResult {
    val actor = state.combatants.getValue(cmd.actorId)
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Only character combatants use Font of Magic.")
    if (sheet.classId != "srd:class.sorcerer" || sheet.level < 2) {
        return ResolutionResult(state, emptyList(), "Font of Magic requires Sorcerer Level 2+.")
    }
    if (actor.economy.bonusActionsRemaining < 1 || isSlowBlocked(actor)) {
        return ResolutionResult(state, emptyList(), "Your Bonus Action is already spent this turn.")
    }
    val minLevel = when (cmd.slotLevel) {
        1 -> 2
        2 -> 3
        3 -> 5
        4 -> 7
        5 -> 9
        else -> return ResolutionResult(state, emptyList(), "Cannot create a Level ${cmd.slotLevel} spell slot.")
    }
    if (sheet.level < minLevel) {
        return ResolutionResult(state, emptyList(), "Creating a Level ${cmd.slotLevel} slot requires Sorcerer Level $minLevel+.")
    }
    val cost = SrdMath.sorceryPointSlotCost(cmd.slotLevel)
    if (sheet.sorceryPointsRemaining < cost) {
        return ResolutionResult(state, emptyList(), "Need $cost Sorcery Points to create a Level ${cmd.slotLevel} slot.")
    }
    val nextSlots = sheet.spellSlotsRemaining + (cmd.slotLevel to ((sheet.spellSlotsRemaining[cmd.slotLevel] ?: 0) + 1))
    val updated = actor.copy(
        economy = actor.economy.copy(
            bonusActionsRemaining = actor.economy.bonusActionsRemaining - 1,
            actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
        ),
        sheet = sheet.copy(
            spellSlotsRemaining = nextSlots,
            sorceryPointsRemaining = sheet.sorceryPointsRemaining - cost,
        ),
    )
    return ResolutionResult(
        state.copy(combatants = state.combatants + (updated.id to updated)),
        listOf(CombatEvent("${actor.name} spends $cost Sorcery Points to create a Level ${cmd.slotLevel} spell slot.", tone = CombatEventTone.MAGIC)),
    )
}

internal fun validateMetamagic(
    actor: Combatant,
    sheet: CharacterSheet,
    spell: SpellDef,
    metamagic: MetamagicOption?,
    usesSlot: Boolean,
): String? {
    if (metamagic == null) return null
    if (sheet.classId != "srd:class.sorcerer" || sheet.level < 2) {
        return "Metamagic requires Sorcerer Level 2+."
    }
    if (metamagic !in sheet.metamagicChoices) {
        return "${metamagic.displayName} is not a known Metamagic option."
    }
    if (sheet.sorceryPointsRemaining < metamagic.sorceryPointCost) {
        return "Need ${metamagic.sorceryPointCost} Sorcery Point(s) for ${metamagic.displayName}."
    }
    if (metamagic == MetamagicOption.QUICKENED) {
        if (spell.castingTime != ActionType.ACTION) {
            return "Quickened Spell only modifies spells with a casting time of 1 Action."
        }
        if (usesSlot && actor.economy.slottedSpellCastThisTurn) {
            return "Quickened Spell cannot be used after casting a slotted spell this turn."
        }
    }
    if (metamagic == MetamagicOption.TWINNED && spell.level < 1) {
        return "Twinned Spell requires a leveled spell."
    }
    return null
}

internal fun ZoneCombatEngine.applyEmpoweredReroll(
    original: DiceRollResult,
    chaMod: Int,
): DiceRollResult {
    val maxRerolls = maxOf(1, chaMod).coerceAtMost(original.rolls.size)
    if (maxRerolls == 0 || original.rolls.isEmpty()) return original
    val parsed = DiceExpr.parse(original.expression)
    val sortedIndices = original.rolls.indices.sortedBy { original.rolls[it] }.take(maxRerolls)
    val newRolls = original.rolls.toMutableList()
    sortedIndices.forEach { idx ->
        newRolls[idx] = roller.rollDie(parsed.sides)
    }
    return original.copy(
        rolls = newRolls,
        total = (newRolls.sum() + original.flatBonus).coerceAtLeast(0),
    )
}

internal fun resolveMagicalCunning(state: CombatState, actor: Combatant): ResolutionResult {
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Only character combatants use Magical Cunning.")
    if (sheet.classId != "srd:class.warlock" || sheet.level < 2) {
        return ResolutionResult(state, emptyList(), "Magical Cunning requires Warlock Level 2+.")
    }
    val uses = sheet.featureUsesRemaining["magical_cunning"] ?: 0
    if (uses <= 0) {
        return ResolutionResult(state, emptyList(), "Magical Cunning already used since last Long Rest.")
    }
    val maxMap = SrdMath.pactMagicSlots(sheet.level)
    val (slotLvl, maxCount) = maxMap.entries.single()
    val current = sheet.spellSlotsRemaining[slotLvl] ?: 0
    if (current >= maxCount) {
        return ResolutionResult(state, emptyList(), "Pact Magic slots are already full.")
    }
    val regain = ((maxCount + 1) / 2).coerceAtLeast(1)
    val nextCount = (current + regain).coerceAtMost(maxCount)
    val updatedSheet = sheet.copy(
        spellSlotsRemaining = mapOf(slotLvl to nextCount),
        pactSlotsRemaining = nextCount,
        featureUsesRemaining = sheet.featureUsesRemaining + ("magical_cunning" to 0),
    )
    val updated = actor.copy(sheet = updatedSheet)
    return ResolutionResult(
        state.copy(combatants = state.combatants + (updated.id to updated)),
        listOf(CombatEvent("${actor.name} invokes Magical Cunning, restoring Pact Magic slots ($nextCount/$maxCount at Level $slotLvl).", tone = CombatEventTone.MAGIC)),
    )
}

internal fun ZoneCombatEngine.resolveBondPactWeapon(
    state: CombatState,
    cmd: CombatCommand.BondPactWeapon,
): ResolutionResult {
    val actor = state.combatants.getValue(cmd.actorId)
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Only character combatants use Pact of the Blade.")
    if (sheet.classId != "srd:class.warlock" || EldritchInvocation.PACT_OF_THE_BLADE !in sheet.invocationChoices) {
        return ResolutionResult(state, emptyList(), "Requires the Pact of the Blade invocation.")
    }
    if (actor.economy.bonusActionsRemaining < 1 || isSlowBlocked(actor)) {
        return ResolutionResult(state, emptyList(), "Your Bonus Action is already spent this turn.")
    }
    val weapon = pack.weapons[cmd.weaponId]
        ?: return ResolutionResult(state, emptyList(), "Unknown weapon '${cmd.weaponId}'.")
    if (weapon.attackRange != AttackRange.MELEE) {
        return ResolutionResult(state, emptyList(), "Pact of the Blade requires a melee weapon.")
    }
    val allowedTypes = setOf(DamageType.NECROTIC, DamageType.PSYCHIC, DamageType.RADIANT)
    val chosenType = cmd.damageType?.takeIf { it in allowedTypes }
    val updatedSheet = sheet.copy(
        pactWeaponId = weapon.id,
        pactWeaponDamageType = chosenType,
        ownedWeaponIds = sheet.effectiveOwnedWeaponIds() + weapon.id,
        mainWeaponId = weapon.id,
    )
    val updated = actor.copy(
        economy = actor.economy.copy(
            bonusActionsRemaining = actor.economy.bonusActionsRemaining - 1,
            actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
        ),
        sheet = updatedSheet,
    )
    val dmgNote = chosenType?.let { " (${it.displayName()} damage)" } ?: ""
    return ResolutionResult(
        state.copy(combatants = state.combatants + (updated.id to updated)),
        listOf(CombatEvent("${actor.name} bonds ${weapon.name} as a Pact Weapon$dmgNote.", tone = CombatEventTone.MAGIC)),
    )
}

internal fun ZoneCombatEngine.resolveCastArmorOfShadows(state: CombatState, actor: Combatant): ResolutionResult {
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Only character combatants use Armor of Shadows.")
    if (sheet.classId != "srd:class.warlock" || EldritchInvocation.ARMOR_OF_SHADOWS !in sheet.invocationChoices) {
        return ResolutionResult(state, emptyList(), "Requires the Armor of Shadows invocation.")
    }
    val econ = consumeStandardAction(actor)
        ?: return ResolutionResult(state, emptyList(), "Your Action is already spent this turn.")
    val newAc = sheet.armorClass(pack, mageArmorActive = true)
    val updated = actor.copy(mageArmorActive = true, ac = newAc, economy = econ)
    return ResolutionResult(
        state.copy(combatants = state.combatants + (updated.id to updated)),
        listOf(CombatEvent("${actor.name} casts Mage Armor via Armor of Shadows (AC is now ${updated.effectiveAc}).", tone = CombatEventTone.MAGIC)),
    )
}

internal fun resolveTransferHex(
    state: CombatState,
    cmd: CombatCommand.TransferHex,
): ResolutionResult {
    val actor = state.combatants.getValue(cmd.actorId)
    if (actor.concentration?.spellId != "srd:spell.hex") {
        return ResolutionResult(state, emptyList(), "${actor.name} is not concentrating on Hex.")
    }
    if (actor.economy.bonusActionsRemaining < 1 || (actor.slowSpellActive && actor.economy.actionOrBonusUsedUnderSlow)) {
        return ResolutionResult(state, emptyList(), "Your Bonus Action is already spent this turn.")
    }
    val prev = actor.hexTargetId?.let { state.combatants[it] }
    if (prev != null && prev.isAlive) {
        return ResolutionResult(state, emptyList(), "Hex can only be transferred after the cursed target drops to 0 HP.")
    }
    val nextTarget = state.combatants[cmd.newTargetId]
        ?: return ResolutionResult(state, emptyList(), "Select a living enemy first.")
    if (nextTarget.faction == actor.faction || !nextTarget.isAlive) {
        return ResolutionResult(state, emptyList(), "${nextTarget.name} must be a living enemy.")
    }
    val updated = actor.copy(
        hexTargetId = nextTarget.id,
        concentration = actor.concentration.copy(targetIds = listOf(nextTarget.id)),
        economy = actor.economy.copy(
            bonusActionsRemaining = actor.economy.bonusActionsRemaining - 1,
            actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
        ),
    )
    return ResolutionResult(
        state.copy(combatants = state.combatants + (updated.id to updated)),
        listOf(CombatEvent("${actor.name} shifts Hex onto ${nextTarget.name}.", tone = CombatEventTone.MAGIC)),
    )
}

internal fun ZoneCombatEngine.applyHexDamage(
    state: CombatState,
    actorId: String,
    targetId: String,
    isCrit: Boolean,
    events: MutableList<CombatEvent>,
): CombatState {
    val actor = state.combatants[actorId] ?: return state
    val target = state.combatants[targetId] ?: return state
    if (actor.concentration?.spellId != "srd:spell.hex" || actor.hexTargetId != targetId || !target.isAlive) {
        return state
    }
    val hexRoll = roller.rollExpression("1d6", criticalHit = isCrit)
    val (ds, de) = applyDamageInState(state, targetId, hexRoll.total, DamageType.NECROTIC, "Hex", isCriticalHit = isCrit)
    events += CombatEvent(
        narrative = "${actor.name}'s Hex deals ${hexRoll.total} Necrotic damage to ${target.name}.",
        damageRoll = hexRoll,
        tone = CombatEventTone.MAGIC,
    )
    events += de
    return ds
}

internal fun applyDarkOnesBlessingIfTriggered(
    combatants: Map<String, Combatant>,
    defeatedId: String,
    events: MutableList<CombatEvent>,
): Map<String, Combatant> {
    val defeated = combatants[defeatedId] ?: return combatants
    if (defeated.faction != Faction.ENEMY) return combatants
    var next = combatants
    combatants.values.forEach { ally ->
        val sheet = ally.sheet ?: return@forEach
        if (ally.faction == Faction.PARTY &&
            ally.isAlive &&
            sheet.classId == "srd:class.warlock" &&
            sheet.subclassId == "srd:subclass.fiend" &&
            sheet.level >= 3 &&
            defeated.zone == Zone.ENGAGED
        ) {
            val blessing = maxOf(1, sheet.abilityMod(Ability.CHA) + sheet.level)
            if (blessing > ally.tempHp) {
                val blessedAlly = ally.copy(tempHp = blessing)
                next = next + (blessedAlly.id to blessedAlly)
                events += CombatEvent(
                    narrative = "${ally.name} gains $blessing Temp HP from Dark One's Blessing.",
                    tone = CombatEventTone.RECOVERY,
                )
            }
        }
    }
    return next
}

internal fun ZoneCombatEngine.resolveWildShape(
    state: CombatState,
    cmd: CombatCommand.WildShape,
): ResolutionResult {
    val actor = state.combatants.getValue(cmd.actorId)
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Only character combatants use Wild Shape.")
    if (sheet.classId != "srd:class.druid" || sheet.level < 2) {
        return ResolutionResult(state, emptyList(), "Wild Shape requires Druid Level 2+.")
    }
    if (sheet.wildShapeUsesRemaining <= 0) {
        return ResolutionResult(state, emptyList(), "No Wild Shape uses remaining.")
    }
    if (actor.economy.bonusActionsRemaining < 1 || isSlowBlocked(actor)) {
        return ResolutionResult(state, emptyList(), "Your Bonus Action is already spent this turn.")
    }
    val beast = pack.monsters[cmd.beastMonsterId]
        ?: return ResolutionResult(state, emptyList(), "Unknown beast '${cmd.beastMonsterId}'.")
    if (beast.creatureType != CreatureType.BEAST || beast.combatSpec == null) {
        return ResolutionResult(state, emptyList(), "${beast.name} is not a playable Wild Shape Beast form.")
    }
    val maxCr = SrdMath.wildShapeMaxCr(sheet.level)
    if (SrdMath.parseChallengeRating(beast.cr) > maxCr) {
        return ResolutionResult(state, emptyList(), "${beast.name} (CR ${beast.cr}) exceeds Wild Shape CR limit ($maxCr).")
    }

    val baseAbilities = actor.preWildShapeAbilities ?: actor.abilities
    val mergedAbilities = mapOf(
        Ability.STR to (beast.abilities[Ability.STR] ?: baseAbilities[Ability.STR] ?: 10),
        Ability.DEX to (beast.abilities[Ability.DEX] ?: baseAbilities[Ability.DEX] ?: 10),
        Ability.CON to (beast.abilities[Ability.CON] ?: baseAbilities[Ability.CON] ?: 10),
        Ability.INT to (baseAbilities[Ability.INT] ?: 10),
        Ability.WIS to (baseAbilities[Ability.WIS] ?: 10),
        Ability.CHA to (baseAbilities[Ability.CHA] ?: 10),
    )
    val gainedTemp = sheet.level
    val updatedSheet = sheet.copy(
        wildShapeUsesRemaining = sheet.wildShapeUsesRemaining - 1,
        activeWildShapeBeastId = beast.id,
        wildShapeTempHp = maxOf(actor.tempHp, gainedTemp),
    )
    val updated = actor.copy(
        tempHp = maxOf(actor.tempHp, gainedTemp),
        ac = beast.ac,
        speedFt = beast.speedFt,
        size = beast.size,
        abilities = mergedAbilities,
        activeWildShapeBeastId = beast.id,
        preWildShapeAc = actor.preWildShapeAc ?: actor.ac,
        preWildShapeSpeedFt = actor.preWildShapeSpeedFt ?: actor.speedFt,
        preWildShapeSize = actor.preWildShapeSize ?: actor.size,
        preWildShapeAbilities = baseAbilities,
        economy = actor.economy.copy(
            bonusActionsRemaining = actor.economy.bonusActionsRemaining - 1,
            actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
        ),
        sheet = updatedSheet,
    )
    return ResolutionResult(
        state.copy(combatants = state.combatants + (updated.id to updated)),
        listOf(
            CombatEvent(
                narrative = "${actor.name} shapeshifts into a ${beast.name} (+$gainedTemp Temp HP, AC ${beast.ac}).",
                glossaryRefs = listOf("srd:glossary.concentration"),
                tone = CombatEventTone.MAGIC,
            )
        ),
    )
}

internal fun resolveRevertWildShape(
    state: CombatState,
    actor: Combatant,
    freeRevert: Boolean = false,
): ResolutionResult {
    if (actor.activeWildShapeBeastId == null) {
        return ResolutionResult(state, emptyList(), "${actor.name} is not in Wild Shape.")
    }
    if (!freeRevert && (actor.economy.bonusActionsRemaining < 1 || (actor.slowSpellActive && actor.economy.actionOrBonusUsedUnderSlow))) {
        return ResolutionResult(state, emptyList(), "Your Bonus Action is already spent this turn.")
    }
    val restored = restoreFromWildShape(actor).let { c ->
        if (freeRevert) c else c.copy(
            economy = c.economy.copy(
                bonusActionsRemaining = c.economy.bonusActionsRemaining - 1,
                actionOrBonusUsedUnderSlow = c.economy.actionOrBonusUsedUnderSlow || c.slowSpellActive,
            ),
        )
    }
    return ResolutionResult(
        state.copy(combatants = state.combatants + (restored.id to restored)),
        listOf(CombatEvent("${actor.name} reverts from Wild Shape.")),
    )
}

internal fun restoreFromWildShape(actor: Combatant): Combatant =
    actor.copy(
        ac = actor.preWildShapeAc ?: actor.ac,
        speedFt = actor.preWildShapeSpeedFt ?: actor.speedFt,
        size = actor.preWildShapeSize ?: actor.size,
        abilities = actor.preWildShapeAbilities ?: actor.abilities,
        activeWildShapeBeastId = null,
        preWildShapeAc = null,
        preWildShapeSpeedFt = null,
        preWildShapeSize = null,
        preWildShapeAbilities = null,
        sheet = actor.sheet?.copy(activeWildShapeBeastId = null, wildShapeTempHp = 0),
    )

internal fun revertWildShapeIfIncapacitated(
    combatants: Map<String, Combatant>,
    actorId: String,
    events: MutableList<CombatEvent>,
): Map<String, Combatant> {
    val cur = combatants[actorId] ?: return combatants
    if (cur.activeWildShapeBeastId == null) return combatants
    if (!cur.isAlive || cur.isIncapacitated || cur.isDead) {
        events += CombatEvent("${cur.name} reverts from Wild Shape upon falling Incapacitated.")
        return combatants + (cur.id to restoreFromWildShape(cur))
    }
    return combatants
}

internal fun ZoneCombatEngine.resolveBeastAttack(
    state: CombatState,
    cmd: CombatCommand.BeastAttack,
): ResolutionResult {
    val actor = state.combatants.getValue(cmd.actorId)
    val beastId = actor.activeWildShapeBeastId
        ?: return ResolutionResult(state, emptyList(), "${actor.name} is not in Wild Shape.")
    val beast = pack.monsters[beastId]
        ?: return ResolutionResult(state, emptyList(), "Unknown Wild Shape beast '$beastId'.")
    val target = state.combatants[cmd.targetId]
        ?: return ResolutionResult(state, emptyList(), "Select a living target first.")
    if (!target.isAlive) {
        return ResolutionResult(state, emptyList(), "${target.name} is already defeated.")
    }
    val action = cmd.actionId?.let { id -> beast.actions.find { it.id == id } }
        ?: beast.actions.firstOrNull { it.attackType != "SAVING_THROW" }
        ?: return ResolutionResult(state, emptyList(), "${beast.name} has no available attack action.")
    if (!target.zone.withinRange(action.rangeZone)) {
        return ResolutionResult(state, emptyList(), "${target.name} is out of ${action.name}'s range.")
    }
    val nextEconomy = consumeAttackInAction(actor)
        ?: return ResolutionResult(state, emptyList(), "Your Action is already spent this turn.")

    var adv = 0
    var disadv = 0
    val hasPackTactics = beast.traits.any { it.id == "pack_tactics" } &&
        state.partyMembers.any { it.id != actor.id && it.isAlive && !it.isIncapacitated && target.zone == Zone.ENGAGED }
    if (hasPackTactics) adv++
    if (target.faerieFireMarked) adv++
    if (Condition.PRONE in target.conditions) {
        if (target.zone == Zone.ENGAGED) adv++ else disadv++
    }
    if (actor.sapped) disadv++
    if (target.economy.dodgingUntilNextTurn) disadv++

    val updatedActor = actor.copy(economy = nextEconomy, sapped = false)
    var curState = state.copy(combatants = state.combatants + (updatedActor.id to updatedActor))
    val events = mutableListOf<CombatEvent>()

    val atkRoll = roller.rollD20Test(
        label = "${actor.name} (${beast.name}) ${action.name}",
        kind = D20TestKind.ATTACK_ROLL,
        modifier = action.toHitBonus,
        targetNumber = target.effectiveAc,
        advantageSources = adv,
        disadvantageSources = disadv,
        bonusDiceExpr = when {
            actor.blessed -> "1d4"
            actor.baned -> "-1d4"
            else -> null
        },
        halflingLuck = actor.sheet?.speciesId == "srd:species.halfling",
    )
    if (!atkRoll.isSuccess) {
        events += CombatEvent("${actor.name} (${beast.name}) misses ${target.name} with ${action.name}.", roll = atkRoll)
        return ResolutionResult(checkVictoryOrDefeat(curState), events)
    }

    val isCrit = atkRoll.isCriticalHit
    val dmgEffs = action.effects.filterIsInstance<DamageEffect>()
    var primaryRoll: DiceRollResult? = null
    val totalDmgList = mutableListOf<Pair<Int, DamageType>>()
    dmgEffs.forEach { eff ->
        val r = roller.rollExpression(eff.dice, extraFlatBonus = eff.flatBonus, criticalHit = isCrit)
        if (primaryRoll == null) primaryRoll = r
        totalDmgList += r.total to eff.damageType
    }
    val totalRaw = totalDmgList.sumOf { it.first }
    val primaryType = totalDmgList.firstOrNull()?.second ?: DamageType.BLUDGEONING
    events += CombatEvent(
        narrative = "${actor.name} (${beast.name}) hits ${target.name} with ${action.name} for $totalRaw ${primaryType.displayName()} damage.",
        roll = atkRoll,
        damageRoll = primaryRoll,
        tone = if (isCrit) CombatEventTone.CRIT_MOMENT else CombatEventTone.STANDARD,
    )
    totalDmgList.forEach { (amt, dt) ->
        val (ds, de) = applyDamageInState(curState, target.id, amt, dt, action.name, isCriticalHit = isCrit)
        curState = ds
        events += de
    }
    val onHitConds = action.effects.filterIsInstance<ApplyConditionEffect>()
    curState = applyMonsterOnHitConditions(curState, target.id, onHitConds, action.name, actor.id, events)
    return ResolutionResult(checkVictoryOrDefeat(curState), events)
}

internal fun resolveWildResurgence(
    state: CombatState,
    cmd: CombatCommand.WildResurgence,
): ResolutionResult {
    val actor = state.combatants.getValue(cmd.actorId)
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Only character combatants use Wild Resurgence.")
    if (sheet.classId != "srd:class.druid" || sheet.level < 5) {
        return ResolutionResult(state, emptyList(), "Wild Resurgence requires Druid Level 5+.")
    }
    if (cmd.slotToShape) {
        if (actor.economy.wildResurgenceUsedThisTurn) {
            return ResolutionResult(state, emptyList(), "Wild Resurgence slot-to-shape already used this turn.")
        }
        if (sheet.wildShapeUsesRemaining > 0) {
            return ResolutionResult(state, emptyList(), "Can only convert a spell slot when you have 0 Wild Shape uses remaining.")
        }
        if (cmd.slotLevel < 1 || (sheet.spellSlotsRemaining[cmd.slotLevel] ?: 0) <= 0) {
            return ResolutionResult(state, emptyList(), "No Level ${cmd.slotLevel} spell slot remaining.")
        }
        val updated = actor.copy(
            economy = actor.economy.copy(wildResurgenceUsedThisTurn = true),
            sheet = sheet.copy(
                spellSlotsRemaining = sheet.spellSlotsRemaining + (cmd.slotLevel to ((sheet.spellSlotsRemaining[cmd.slotLevel] ?: 1) - 1)),
                wildShapeUsesRemaining = 1,
            ),
        )
        return ResolutionResult(
            state.copy(combatants = state.combatants + (updated.id to updated)),
            listOf(CombatEvent("${actor.name} uses Wild Resurgence, trading a Level ${cmd.slotLevel} slot for 1 Wild Shape use.", tone = CombatEventTone.MAGIC)),
        )
    } else {
        if ((sheet.featureUsesRemaining["wild_resurgence_slot"] ?: 0) <= 0) {
            return ResolutionResult(state, emptyList(), "Wild Resurgence shape-to-slot already used since last Long Rest.")
        }
        if (sheet.wildShapeUsesRemaining < 1) {
            return ResolutionResult(state, emptyList(), "No Wild Shape uses remaining.")
        }
        val updated = actor.copy(
            sheet = sheet.copy(
                wildShapeUsesRemaining = sheet.wildShapeUsesRemaining - 1,
                spellSlotsRemaining = sheet.spellSlotsRemaining + (1 to ((sheet.spellSlotsRemaining[1] ?: 0) + 1)),
                featureUsesRemaining = sheet.featureUsesRemaining + ("wild_resurgence_slot" to 0),
            ),
        )
        return ResolutionResult(
            state.copy(combatants = state.combatants + (updated.id to updated)),
            listOf(CombatEvent("${actor.name} uses Wild Resurgence, trading 1 Wild Shape use for a Level 1 spell slot.", tone = CombatEventTone.MAGIC)),
        )
    }
}

internal fun ZoneCombatEngine.resolveLandsAid(
    state: CombatState,
    cmd: CombatCommand.LandsAid,
): ResolutionResult {
    val actor = state.combatants.getValue(cmd.actorId)
    val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Only character combatants use Land's Aid.")
    if (sheet.classId != "srd:class.druid" || sheet.subclassId != "srd:subclass.land" || sheet.level < 3) {
        return ResolutionResult(state, emptyList(), "Land's Aid requires Circle of the Land Druid Level 3+.")
    }
    if (actor.activeWildShapeBeastId != null) {
        return ResolutionResult(state, emptyList(), "Revert from Wild Shape before using Land's Aid.")
    }
    if (sheet.wildShapeUsesRemaining < 1) {
        return ResolutionResult(state, emptyList(), "No Wild Shape uses remaining for Land's Aid.")
    }
    val econ = consumeStandardAction(actor)
        ?: return ResolutionResult(state, emptyList(), "Your Action is already spent this turn.")

    val updatedActor = actor.copy(
        economy = econ,
        sheet = sheet.copy(wildShapeUsesRemaining = sheet.wildShapeUsesRemaining - 1),
    )
    var curState = state.copy(combatants = state.combatants + (updatedActor.id to updatedActor))
    val events = mutableListOf<CombatEvent>()
    val dc = sheet.spellSaveDc(pack) ?: 10
    val diceCount = when {
        sheet.level >= 14 -> 4
        sheet.level >= 10 -> 3
        else -> 2
    }
    val dmgRoll = roller.rollExpression("${diceCount}d6")
    val targets = if (cmd.targetIds.isNotEmpty()) {
        cmd.targetIds.mapNotNull { curState.combatants[it] }.filter { it.faction != actor.faction && it.isAlive }
    } else {
        curState.enemies.filter { it.isAlive && it.zone.withinRange(Zone.FAR) }
    }
    events += CombatEvent("${actor.name} invokes Land's Aid (CON save DC $dc).", damageRoll = dmgRoll, tone = CombatEventTone.MAGIC)
    targets.forEach { raw ->
        val t = curState.combatants.getValue(raw.id)
        if (!t.isAlive) return@forEach
        val save = rollCombatantSave(t, Ability.CON, dc, "${t.name} CON Save vs Land's Aid")
        val finalDmg = if (save.isSuccess) dmgRoll.total / 2 else dmgRoll.total
        val (ds, de) = applyDamageInState(curState, t.id, finalDmg, DamageType.NECROTIC, "Land's Aid")
        curState = ds
        events += CombatEvent("${t.name} ${if (save.isSuccess) "saves for half" else "fails the save"} against Land's Aid ($finalDmg Necrotic).", roll = save)
        events += de
    }
    val healTarget = cmd.healTargetId?.let { curState.combatants[it] }
        ?.takeIf { it.faction == actor.faction && !it.isDead }
        ?: curState.partyMembers.filter { !it.isDead }.minByOrNull { it.currentHp }
    if (healTarget != null) {
        val healRoll = roller.rollExpression("${diceCount}d6")
        val healedHp = (healTarget.currentHp + healRoll.total).coerceAtMost(healTarget.maxHp)
        val healed = healTarget.copy(
            currentHp = healedHp,
            conditions = healTarget.conditions - Condition.UNCONSCIOUS,
            deathSaveSuccesses = 0,
            deathSaveFailures = 0,
            isStabilized = false,
        )
        curState = curState.copy(combatants = curState.combatants + (healed.id to healed))
        events += CombatEvent("Land's Aid restores ${healRoll.total} HP to ${healTarget.name}.", damageRoll = healRoll, tone = CombatEventTone.RECOVERY)
    }
    return ResolutionResult(checkVictoryOrDefeat(curState), events)
}

internal fun handleWaveBStartOfTurn(
    state: CombatState,
    candidate: Combatant,
    events: MutableList<CombatEvent>,
): Combatant {
    var updated = candidate
    val heroismSrcId = updated.heroismSourceActorId
    if (heroismSrcId != null && updated.isAlive) {
        val caster = state.combatants[heroismSrcId]
        val mod = caster?.sheet?.let { s -> s.abilityMod(s.spellcastingAbility(packOrNull = null) ?: Ability.CHA) } ?: 0
        val tempGain = mod.coerceAtLeast(1)
        if (caster != null && caster.concentration?.spellId == "srd:spell.heroism" && tempGain > updated.tempHp) {
            updated = updated.copy(tempHp = tempGain)
            events += CombatEvent("${updated.name} refreshes $tempGain Temp HP from Heroism.", tone = CombatEventTone.RECOVERY)
        }
    }
    return updated
}

private fun CharacterSheet.spellcastingAbility(packOrNull: Nothing?): Ability? = when (classId) {
    "srd:class.bard", "srd:class.paladin", "srd:class.sorcerer", "srd:class.warlock" -> Ability.CHA
    "srd:class.cleric", "srd:class.druid", "srd:class.ranger" -> Ability.WIS
    "srd:class.wizard" -> Ability.INT
    else -> null
}

internal fun handleWaveBEndOfTurn(cur: Combatant, events: MutableList<CombatEvent>): Combatant {
    if (!cur.innateSorceryActive) return cur
    val nextRounds = cur.innateSorceryRoundsRemaining - 1
    return if (nextRounds <= 0) {
        events += CombatEvent("${cur.name}'s Innate Sorcery fades.")
        cur.copy(innateSorceryActive = false, innateSorceryRoundsRemaining = 0)
    } else {
        cur.copy(innateSorceryRoundsRemaining = nextRounds)
    }
}
