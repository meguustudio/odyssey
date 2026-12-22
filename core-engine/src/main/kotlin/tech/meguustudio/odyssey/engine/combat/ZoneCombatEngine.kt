package tech.meguustudio.odyssey.engine.combat

import tech.meguustudio.odyssey.engine.character.CharacterSheet
import tech.meguustudio.odyssey.engine.dice.*
import tech.meguustudio.odyssey.engine.pack.*
import tech.meguustudio.odyssey.engine.rules.*

class ZoneCombatEngine(
    internal val pack: ContentPack,
    internal val roller: DiceRoller,
) {
    fun startCombat(
        party: List<CharacterSheet>,
        monsterIds: List<String>,
        terrainPreset: TerrainPresetDef = pack.encounters.terrainPresets.first(),
        soloDeathRule: SoloDeathRule = SoloDeathRule.STANDARD_DELVE,
    ): ResolutionResult {
        require(party.isNotEmpty() && party.size <= 4) { "Party size must be 1..4" }
        require(monsterIds.isNotEmpty()) { "Encounter must contain at least 1 monster" }

        val events = mutableListOf<CombatEvent>()
        val combatants = linkedMapOf<String, Combatant>()

        party.forEach { hero ->
            val initRoll = roller.rollD20Test(
                label = "${hero.name} Initiative",
                kind = D20TestKind.ABILITY_CHECK,
                modifier = hero.initiativeBonus(),
                targetNumber = 0,
                exhaustionLevel = hero.exhaustionLevel,
                halflingLuck = hero.speciesId == "srd:species.halfling",
            )
            val c = Combatant(
                id = hero.id,
                name = hero.name,
                faction = Faction.PARTY,
                zone = Zone.ENGAGED,
                currentHp = hero.currentHp,
                maxHp = hero.maxHp,
                tempHp = hero.tempHp,
                ac = hero.armorClass(pack),
                speedFt = hero.effectiveSpeedFt(pack),
                abilities = hero.abilityScores,
                proficiencyBonus = hero.proficiencyBonus,
                hasDarkvision = hero.hasDarkvision(pack),
                damageResistances = hero.effectiveDamageResistances(pack),
                initiative = initRoll.total,
                autoAlly = hero.autoAlly,
                sheet = hero,
                size = hero.effectiveSpeciesSize(pack),
                speciesFlightActive = hero.speciesFlightActive,
            )
            combatants[c.id] = c
            events += CombatEvent("${c.name} rolls Initiative (${initRoll.total}).", roll = initRoll)
        }

        monsterIds.forEachIndexed { idx, mId ->
            val mon = pack.monsters.getValue(mId)
            val initMod = Ability.modifier(mon.abilities[Ability.DEX] ?: 10)
            val initRoll = roller.rollD20Test(
                label = "${mon.name} #${idx + 1} Initiative",
                kind = D20TestKind.ABILITY_CHECK,
                modifier = initMod,
                targetNumber = 0,
            )
            val c = Combatant(
                id = "enemy_${idx + 1}_${mId.substringAfterLast('.')}",
                name = if (monsterIds.count { it == mId } > 1) "${mon.name} #${idx + 1}" else mon.name,
                faction = Faction.ENEMY,
                zone = terrainPreset.startingEnemyZone,
                currentHp = mon.hpAverage,
                maxHp = mon.hpAverage,
                ac = mon.ac,
                speedFt = mon.speedFt,
                abilities = mon.abilities,
                proficiencyBonus = mon.proficiencyBonus,
                hasDarkvision = true,
                damageResistances = mon.damageResistances.toSet(),
                damageVulnerabilities = mon.damageVulnerabilities.toSet(),
                damageImmunities = mon.damageImmunities.toSet(),
                conditionImmunities = mon.conditionImmunities.toSet(),
                initiative = initRoll.total,
                monsterId = mId,
                size = mon.size,
            )
            combatants[c.id] = c
            events += CombatEvent("${c.name} enters at ${c.zone.displayName()} (Initiative ${initRoll.total}).", roll = initRoll)
        }

        val order = combatants.values
            .sortedWith(
                compareByDescending<Combatant> { it.initiative }
                    .thenByDescending { it.abilities[Ability.DEX] ?: 10 }
                    .thenBy { it.faction.ordinal },
            )
            .map { it.id }

        val state = CombatState(
            round = 1,
            turnIndex = 0,
            turnOrder = order,
            combatants = combatants,
            terrainTags = terrainPreset.terrainTags.toSet(),
            soloDeathRule = soloDeathRule,
        )
        return ResolutionResult(state, events)
    }

    fun execute(state: CombatState, command: CombatCommand): ResolutionResult {
        if (state.status != CombatStatus.ACTIVE) {
            return ResolutionResult(state, emptyList(), rejectedReason = "Combat is already over (${state.status}).")
        }

        if (state.pendingPrompt != null) {
            return when (command) {
                is CombatCommand.RespondShieldReaction -> resolveShieldReaction(state, command)
                is CombatCommand.RespondHeroicInspiration -> resolveHeroicInspiration(state, command)
                is CombatCommand.RespondUncannyDodge -> resolveUncannyDodge(state, command)
                is CombatCommand.RespondStonesEndurance -> resolveStonesEndurance(state, command)
                is CombatCommand.RespondStormsThunder -> resolveStormsThunder(state, command)
                is CombatCommand.RespondHellishRebuke -> resolveHellishRebuke(state, command)
                is CombatCommand.RespondDivineSmite -> resolveDivineSmite(state, command)
                is CombatCommand.RespondDeflectAttacks -> resolveDeflectAttacks(state, command)
                is CombatCommand.RespondStunningStrike -> resolveStunningStrike(state, command)
                is CombatCommand.RespondCuttingWords -> resolveCuttingWords(state, command)
                is CombatCommand.RespondBardicInspiration -> resolveBardicInspirationBoost(state, command)
                else -> ResolutionResult(state, emptyList(), rejectedReason = "Resolve the active prompt before taking another action.")
            }
        }

        val actorId = when (command) {
            is CombatCommand.WeaponAttack -> command.actorId
            is CombatCommand.UnarmedStrike -> command.actorId
            is CombatCommand.EscapeGrapple -> command.actorId
            is CombatCommand.ReleaseGrapple -> command.actorId
            is CombatCommand.BreathWeapon -> command.actorId
            is CombatCommand.DraconicFlight -> command.actorId
            is CombatCommand.LargeForm -> command.actorId
            is CombatCommand.CloudsJaunt -> command.actorId
            is CombatCommand.CastSpell -> command.actorId
            is CombatCommand.MoveZone -> command.actorId
            is CombatCommand.Dash -> command.actorId
            is CombatCommand.Disengage -> command.actorId
            is CombatCommand.Dodge -> command.actorId
            is CombatCommand.StandUp -> command.actorId
            is CombatCommand.Hide -> command.actorId
            is CombatCommand.SteadyAim -> command.actorId
            is CombatCommand.ChannelDivinity -> command.actorId
            is CombatCommand.AdrenalineRush -> command.actorId
            is CombatCommand.RollDeathSave -> command.actorId
            is CombatCommand.UseConsumable -> command.actorId
            is CombatCommand.SecondWind -> command.actorId
            is CombatCommand.ActionSurge -> command.actorId
            is CombatCommand.EnterRage -> command.actorId
            is CombatCommand.ExtendRage -> command.actorId
            is CombatCommand.RecklessAttack -> command.actorId
            is CombatCommand.LayOnHands -> command.actorId
            is CombatCommand.TransferHuntersMark -> command.actorId
            is CombatCommand.HordeBreakerAttack -> command.actorId
            is CombatCommand.BonusUnarmedStrike -> command.actorId
            is CombatCommand.MonkFocusAction -> command.actorId
            is CombatCommand.UncannyMetabolism -> command.actorId
            is CombatCommand.GrantBardicInspiration -> command.actorId
            is CombatCommand.FontOfInspirationRecover -> command.actorId
            is CombatCommand.ActivateInnateSorcery -> command.actorId
            is CombatCommand.FontOfMagicSlotToPoints -> command.actorId
            is CombatCommand.FontOfMagicPointsToSlot -> command.actorId
            is CombatCommand.MagicalCunning -> command.actorId
            is CombatCommand.BondPactWeapon -> command.actorId
            is CombatCommand.CastArmorOfShadows -> command.actorId
            is CombatCommand.TransferHex -> command.actorId
            is CombatCommand.WildShape -> command.actorId
            is CombatCommand.RevertWildShape -> command.actorId
            is CombatCommand.BeastAttack -> command.actorId
            is CombatCommand.WildResurgence -> command.actorId
            is CombatCommand.LandsAid -> command.actorId
            is CombatCommand.EndTurn -> command.actorId
            is CombatCommand.RespondShieldReaction,
            is CombatCommand.RespondHeroicInspiration,
            is CombatCommand.RespondUncannyDodge,
            is CombatCommand.RespondStonesEndurance,
            is CombatCommand.RespondStormsThunder,
            is CombatCommand.RespondHellishRebuke,
            is CombatCommand.RespondDivineSmite,
            is CombatCommand.RespondDeflectAttacks,
            is CombatCommand.RespondStunningStrike,
            is CombatCommand.RespondCuttingWords,
            is CombatCommand.RespondBardicInspiration,
            -> return ResolutionResult(state, emptyList(), "No pending prompt.")
        }

        if (actorId != state.activeActorId) {
            return ResolutionResult(state, emptyList(), rejectedReason = "It is currently ${state.activeActor.name}'s turn.")
        }
        val actor = state.activeActor

        if (actor.isDying) {
            return if (command is CombatCommand.RollDeathSave) {
                resolveRollDeathSave(state, actor)
            } else {
                ResolutionResult(state, emptyList(), rejectedReason = "${actor.name} is unconscious at 0 HP and must roll a Death Saving Throw.")
            }
        }

        if (actor.isIncapacitated && command !is CombatCommand.EndTurn) {
            return ResolutionResult(state, emptyList(), rejectedReason = "${actor.name} is Incapacitated and cannot act.")
        }

        return when (command) {
            is CombatCommand.WeaponAttack -> resolveWeaponAttack(state, command)
            is CombatCommand.UnarmedStrike -> resolveUnarmedStrike(state, command)
            is CombatCommand.EscapeGrapple -> resolveEscapeGrapple(state, actor)
            is CombatCommand.ReleaseGrapple -> resolveReleaseGrapple(state, command)
            is CombatCommand.BreathWeapon -> resolveBreathWeapon(state, command)
            is CombatCommand.DraconicFlight -> resolveDraconicFlight(state, actor)
            is CombatCommand.LargeForm -> resolveLargeForm(state, actor)
            is CombatCommand.CloudsJaunt -> resolveCloudsJaunt(state, command)
            is CombatCommand.CastSpell -> resolveCastSpell(state, command)
            is CombatCommand.MoveZone -> resolveMoveZone(state, command)
            is CombatCommand.Dash -> resolveDash(state, actor)
            is CombatCommand.Disengage -> resolveDisengage(state, actor)
            is CombatCommand.Dodge -> resolveDodge(state, actor)
            is CombatCommand.StandUp -> resolveStandUp(state, actor)
            is CombatCommand.Hide -> resolveHide(state, actor)
            is CombatCommand.SteadyAim -> resolveSteadyAim(state, actor)
            is CombatCommand.ChannelDivinity -> resolveChannelDivinity(state, command)
            is CombatCommand.AdrenalineRush -> resolveAdrenalineRush(state, actor)
            is CombatCommand.RollDeathSave -> ResolutionResult(state, emptyList(), "${actor.name} is not at 0 HP.")
            is CombatCommand.UseConsumable -> resolveConsumable(state, command)
            is CombatCommand.SecondWind -> resolveSecondWind(state, actor)
            is CombatCommand.ActionSurge -> resolveActionSurge(state, actor)
            is CombatCommand.EnterRage -> resolveEnterRage(state, actor)
            is CombatCommand.ExtendRage -> resolveExtendRage(state, actor)
            is CombatCommand.RecklessAttack -> resolveRecklessAttack(state, actor)
            is CombatCommand.LayOnHands -> resolveLayOnHands(state, command)
            is CombatCommand.TransferHuntersMark -> resolveTransferHuntersMark(state, command)
            is CombatCommand.HordeBreakerAttack -> resolveHordeBreakerAttack(state, command)
            is CombatCommand.BonusUnarmedStrike -> resolveBonusUnarmedStrike(state, command)
            is CombatCommand.MonkFocusAction -> resolveMonkFocusAction(state, command)
            is CombatCommand.UncannyMetabolism -> resolveUncannyMetabolism(state, actor)
            is CombatCommand.GrantBardicInspiration -> resolveGrantBardicInspiration(state, command)
            is CombatCommand.FontOfInspirationRecover -> resolveFontOfInspirationRecover(state, command)
            is CombatCommand.ActivateInnateSorcery -> resolveActivateInnateSorcery(state, actor)
            is CombatCommand.FontOfMagicSlotToPoints -> resolveFontOfMagicSlotToPoints(state, command)
            is CombatCommand.FontOfMagicPointsToSlot -> resolveFontOfMagicPointsToSlot(state, command)
            is CombatCommand.MagicalCunning -> resolveMagicalCunning(state, actor)
            is CombatCommand.BondPactWeapon -> resolveBondPactWeapon(state, command)
            is CombatCommand.CastArmorOfShadows -> resolveCastArmorOfShadows(state, actor)
            is CombatCommand.TransferHex -> resolveTransferHex(state, command)
            is CombatCommand.WildShape -> resolveWildShape(state, command)
            is CombatCommand.RevertWildShape -> resolveRevertWildShape(state, actor)
            is CombatCommand.BeastAttack -> resolveBeastAttack(state, command)
            is CombatCommand.WildResurgence -> resolveWildResurgence(state, command)
            is CombatCommand.LandsAid -> resolveLandsAid(state, command)
            is CombatCommand.EndTurn -> advanceTurn(state)
            is CombatCommand.RespondShieldReaction,
            is CombatCommand.RespondHeroicInspiration,
            is CombatCommand.RespondUncannyDodge,
            is CombatCommand.RespondStonesEndurance,
            is CombatCommand.RespondStormsThunder,
            is CombatCommand.RespondHellishRebuke,
            is CombatCommand.RespondDivineSmite,
            is CombatCommand.RespondDeflectAttacks,
            is CombatCommand.RespondStunningStrike,
            is CombatCommand.RespondCuttingWords,
            is CombatCommand.RespondBardicInspiration,
            -> ResolutionResult(state, emptyList(), "No pending prompt.")
        }
    }

    internal fun isSlowBlocked(actor: Combatant): Boolean =
        actor.slowSpellActive && actor.economy.actionOrBonusUsedUnderSlow

    internal fun consumeStandardAction(actor: Combatant): TurnEconomy? {
        if (isSlowBlocked(actor)) return null
        return when {
            actor.economy.actionsRemaining >= 1 -> actor.economy.copy(
                actionsRemaining = actor.economy.actionsRemaining - 1,
                actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
            )
            actor.economy.hasteActionAvailable -> actor.economy.copy(
                hasteActionAvailable = false,
                actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
            )
            else -> null
        }
    }

    private fun resolveWeaponAttack(state: CombatState, cmd: CombatCommand.WeaponAttack): ResolutionResult {
        val actor = state.combatants.getValue(cmd.actorId)
        val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Only character combatants use WeaponAttack.")
        val target = state.combatants[cmd.targetId]
            ?: return ResolutionResult(state, emptyList(), "Select a living target first.")
        if (!target.isAlive) return ResolutionResult(state, emptyList(), "${target.name} is already defeated.")

        val weapon = pack.weapons[cmd.weaponId]
            ?: return ResolutionResult(state, emptyList(), "Unknown weapon '${cmd.weaponId}'.")

        if (cmd.cunningStrike != CunningStrikeOption.NONE) {
            if (sheet.classId != "srd:class.rogue" || sheet.level < 5 || SrdMath.sneakAttackDiceCount(sheet.level) < 2) {
                return ResolutionResult(state, emptyList(), "Cunning Strike requires Rogue Level 5+.")
            }
        }

        val isNickAttack = cmd.isOffhandNick
        val nextEconomy: TurnEconomy
        if (isNickAttack) {
            if (actor.slowSpellActive) {
                return ResolutionResult(state, emptyList(), "Slow limits you to a single attack per turn.")
            }
            val hasNick = weapon.mastery == WeaponMastery.NICK && sheet.hasMasteryFor(weapon.id)
            if (!hasNick || WeaponProperty.LIGHT !in weapon.properties) {
                return ResolutionResult(state, emptyList(), "${weapon.name} does not qualify for a Nick offhand attack.")
            }
            if (actor.economy.nickUsedThisTurn) {
                return ResolutionResult(state, emptyList(), "Nick offhand attack already used this turn.")
            }
            nextEconomy = actor.economy.copy(nickUsedThisTurn = true)
        } else {
            nextEconomy = consumeAttackInAction(actor)
                ?: return ResolutionResult(state, emptyList(), "Your Action is already spent this turn.")
        }

        if (!target.zone.withinRange(weapon.maxZone)) {
            return ResolutionResult(state, emptyList(), "${target.name} is at ${target.zone.displayName()}, out of ${weapon.name}'s range (${weapon.maxZone.displayName()}).")
        }

        return executeWeaponAttackWithEconomy(
            state = state,
            actor = actor,
            target = target,
            weapon = weapon,
            nextEconomy = nextEconomy,
            isNickAttack = isNickAttack,
            cunningStrike = cmd.cunningStrike,
            cleaveSecondTargetId = cmd.cleaveSecondTargetId,
            useGiantAncestry = cmd.useGiantAncestry,
        )
    }

    internal fun executeWeaponAttackWithEconomy(
        state: CombatState,
        actor: Combatant,
        target: Combatant,
        weapon: WeaponDef,
        nextEconomy: TurnEconomy,
        isNickAttack: Boolean,
        cunningStrike: CunningStrikeOption,
        cleaveSecondTargetId: String?,
        useGiantAncestry: Boolean,
    ): ResolutionResult {
        val sheet = actor.sheet!!
        val events = mutableListOf<CombatEvent>()
        val trackedEconomy = nextEconomy.copy(
            attackRollMadeThisTurn = true,
            hordeBreakerAttackedTargetIds = nextEconomy.hordeBreakerAttackedTargetIds + target.id,
            hordeBreakerWeaponId = nextEconomy.hordeBreakerWeaponId ?: weapon.id,
            hordeBreakerAnchorZone = nextEconomy.hordeBreakerAnchorZone ?: target.zone,
        )
        var updatedActor = actor.copy(
            economy = trackedEconomy,
            rageExtendedThisTurn = actor.rageExtendedThisTurn || actor.raging,
        )
        var updatedTarget = target

        val shillelaghApplies = actor.shillelaghActive && weapon.id in setOf("srd:weapon.club", "srd:weapon.quarterstaff")
        val attackAbility = if (shillelaghApplies) {
            sheet.spellcastingAbility(pack) ?: Ability.WIS
        } else {
            sheet.weaponAttackAbility(weapon.id, pack)
        }
        var advSources = 0
        var disadvSources = 0
        if (actor.vexTargetId == target.id) {
            advSources++
            updatedActor = updatedActor.copy(vexTargetId = null)
        }
        if (target.faerieFireMarked) {
            advSources++
        }
        if (actor.hidden) {
            advSources++
            updatedActor = updatedActor.copy(hidden = false)
        }
        if (actor.economy.steadyAimActive) {
            advSources++
            updatedActor = updatedActor.copy(economy = updatedActor.economy.copy(steadyAimActive = false))
        }
        if (actor.recklessAttackActive && attackAbility == Ability.STR) {
            advSources++
        }
        if (updatedTarget.stunningStrikeGrazedByActorId != null) {
            advSources++
            updatedTarget = updatedTarget.copy(stunningStrikeGrazedByActorId = null)
        }
        if (target.guidingBoltMarked) {
            advSources++
            updatedTarget = updatedTarget.copy(guidingBoltMarked = false)
        }
        if (Condition.PRONE in target.conditions) {
            if (target.zone == Zone.ENGAGED) advSources++ else disadvSources++
        }
        if ("srd:feat.grappler" in sheet.featIds && target.grappledByActorId == actor.id && Condition.GRAPPLED in target.conditions) {
            advSources++
        }
        if (Condition.PARALYZED in target.conditions || Condition.RESTRAINED in target.conditions || Condition.STUNNED in target.conditions || Condition.UNCONSCIOUS in target.conditions) {
            advSources++
        }
        if (actor.sapped) {
            disadvSources++
            updatedActor = updatedActor.copy(sapped = false)
        }
        if (Condition.GRAPPLED in actor.conditions && actor.grappledByActorId != null && actor.grappledByActorId != target.id) {
            disadvSources++
        }
        if (Condition.POISONED in actor.conditions || Condition.BLINDED in actor.conditions || Condition.FRIGHTENED in actor.conditions || Condition.PRONE in actor.conditions) {
            disadvSources++
        }
        if (TerrainTag.DIM_LIGHT_OR_DARKNESS in state.terrainTags && !actor.hasDarkvision && actor.sacredWeaponId == null) {
            disadvSources++
        }
        if (target.economy.dodgingUntilNextTurn) disadvSources++

        val coverBonus = if (TerrainTag.HALF_COVER in state.terrainTags && weapon.attackRange == AttackRange.RANGED) 2 else 0
        val targetAc = target.effectiveAc + coverBonus

        val critThreshold = if (sheet.subclassId == "srd:subclass.champion" && sheet.level >= 3) 19 else 20
        val sacredBonus = if (actor.sacredWeaponId == weapon.id) maxOf(1, sheet.abilityMod(Ability.CHA)) else 0
        val attackBonus = sheet.abilityMod(attackAbility) + sheet.proficiencyBonus +
            (if (weapon.attackRange == AttackRange.RANGED && "srd:feat.archery" in sheet.featIds) 2 else 0) +
            sacredBonus
        val bonusDiceExpr = when {
            actor.blessed && !actor.baned -> "1d4"
            actor.baned && !actor.blessed -> "-1d4"
            else -> null
        }

        val atkRoll = roller.rollD20Test(
            label = "${actor.name} ${weapon.name}",
            kind = D20TestKind.ATTACK_ROLL,
            modifier = attackBonus,
            targetNumber = targetAc,
            advantageSources = advSources,
            disadvantageSources = disadvSources,
            exhaustionLevel = sheet.exhaustionLevel,
            bonusDiceExpr = bonusDiceExpr,
            critThreshold = critThreshold,
            halflingLuck = sheet.speciesId == "srd:species.halfling",
        )

        val abilityMod = sheet.abilityMod(attackAbility)
        val masteryActive = sheet.hasMasteryFor(weapon.id)

        var nextState = state.copy(
            combatants = state.combatants + (updatedActor.id to updatedActor) + (updatedTarget.id to updatedTarget),
        )

        if (!atkRoll.isSuccess) {
            if (sheet.heroicInspiration) {
                val prompt = InterruptPrompt.HeroicInspirationPrompt(
                    actorId = updatedActor.id,
                    targetId = updatedTarget.id,
                    weaponId = weapon.id,
                    isOffhandNick = isNickAttack,
                    previousRoll = atkRoll,
                    cunningStrike = cunningStrike,
                    cleaveSecondTargetId = cleaveSecondTargetId,
                )
                events += CombatEvent(
                    narrative = "${actor.name}'s ${weapon.name} misses (${atkRoll.total} vs AC $targetAc). Spend Heroic Inspiration to reroll?",
                    roll = atkRoll,
                    glossaryRefs = listOf("srd:glossary.heroic_inspiration"),
                    tone = CombatEventTone.THREAT,
                )
                return ResolutionResult(nextState.copy(pendingPrompt = prompt), events)
            }
            val biDie = updatedActor.bardicInspirationDie
            if (biDie != null) {
                val prompt = InterruptPrompt.BardicInspirationPrompt(
                    actorId = updatedActor.id,
                    targetId = updatedTarget.id,
                    weaponId = weapon.id,
                    isOffhandNick = isNickAttack,
                    previousRoll = atkRoll,
                    dieExpr = biDie,
                    cunningStrike = cunningStrike,
                    cleaveSecondTargetId = cleaveSecondTargetId,
                )
                events += CombatEvent(
                    narrative = "${actor.name}'s ${weapon.name} misses (${atkRoll.total} vs AC $targetAc). Spend Bardic Inspiration ($biDie)?",
                    roll = atkRoll,
                    tone = CombatEventTone.THREAT,
                )
                return ResolutionResult(nextState.copy(pendingPrompt = prompt), events)
            }
            if (masteryActive && weapon.mastery == WeaponMastery.GRAZE && abilityMod > 0) {
                val (damagedState, dmgEvents) = applyDamageInState(nextState, updatedTarget.id, abilityMod, weapon.damageType, "Graze (${weapon.name})")
                nextState = damagedState
                events += CombatEvent(
                    narrative = "${actor.name} misses ${target.name} with ${weapon.name}, dealing $abilityMod ${weapon.damageType.displayName()} damage with Graze.",
                    roll = atkRoll,
                    glossaryRefs = listOf("srd:glossary.mastery_graze"),
                )
                events += dmgEvents
            } else {
                events += CombatEvent(
                    narrative = "${actor.name} misses ${target.name} with ${weapon.name}.",
                    roll = atkRoll,
                )
            }
            return ResolutionResult(checkVictoryOrDefeat(nextState), events)
        }

        return applyWeaponHitResolution(
            state = nextState,
            actorId = updatedActor.id,
            targetId = updatedTarget.id,
            weapon = weapon,
            atkRoll = atkRoll,
            isOffhandNick = isNickAttack,
            cunningStrike = cunningStrike,
            cleaveSecondTargetId = cleaveSecondTargetId,
            priorEvents = events,
            useGiantAncestry = useGiantAncestry,
        )
    }

    internal fun applyWeaponHitResolution(
        state: CombatState,
        actorId: String,
        targetId: String,
        weapon: WeaponDef,
        atkRoll: D20RollBreakdown,
        isOffhandNick: Boolean,
        cunningStrike: CunningStrikeOption,
        cleaveSecondTargetId: String?,
        priorEvents: List<CombatEvent>,
        useGiantAncestry: Boolean = false,
    ): ResolutionResult {
        var nextState = state
        var updatedActor = nextState.combatants.getValue(actorId)
        val sheet = updatedActor.sheet!!
        var updatedTarget = nextState.combatants.getValue(targetId)
        val events = priorEvents.toMutableList()

        val shillelaghApplies = updatedActor.shillelaghActive && weapon.id in setOf("srd:weapon.club", "srd:weapon.quarterstaff")
        val attackAbility = if (shillelaghApplies) {
            sheet.spellcastingAbility(pack) ?: Ability.WIS
        } else {
            sheet.weaponAttackAbility(weapon.id, pack)
        }
        val abilityMod = sheet.abilityMod(attackAbility)
        val sacredBonus = if (updatedActor.sacredWeaponId == weapon.id) maxOf(1, sheet.abilityMod(Ability.CHA)) else 0
        val attackBonus = abilityMod + sheet.proficiencyBonus +
            (if (weapon.attackRange == AttackRange.RANGED && "srd:feat.archery" in sheet.featIds) 2 else 0) +
            sacredBonus
        val masteryActive = sheet.hasMasteryFor(weapon.id)
        val targetWasInjuredBeforeHit = updatedTarget.currentHp < updatedTarget.maxHp

        val isCrit = atkRoll.isCriticalHit ||
            ((Condition.PARALYZED in updatedTarget.conditions || Condition.UNCONSCIOUS in updatedTarget.conditions) && updatedTarget.zone == Zone.ENGAGED)

        val gwf = "srd:feat.great_weapon_fighting" in sheet.featIds &&
            (WeaponProperty.TWO_HANDED in weapon.properties || WeaponProperty.VERSATILE in weapon.properties)
        val addModToDamage = !isOffhandNick || "srd:feat.two_weapon_fighting" in sheet.featIds || abilityMod < 0
        val rageBonus = if (updatedActor.raging && attackAbility == Ability.STR) SrdMath.barbarianRageDamage(sheet.level) else 0
        val flatDmg = (if (addModToDamage) abilityMod else 0) + rageBonus
        val effectiveDice = if (shillelaghApplies) "1d8" else effectiveMonkWeaponDamageDice(weapon, sheet, pack)

        var dmgRoll = roller.rollExpression(effectiveDice, extraFlatBonus = flatDmg, criticalHit = isCrit, greatWeaponFighting = gwf)
        if ("srd:feat.savage_attacker" in sheet.featIds && !updatedActor.economy.savageAttackerUsedThisTurn) {
            val secondRoll = roller.rollExpression(effectiveDice, extraFlatBonus = flatDmg, criticalHit = isCrit, greatWeaponFighting = gwf)
            if (secondRoll.total > dmgRoll.total) dmgRoll = secondRoll
            updatedActor = updatedActor.copy(economy = updatedActor.economy.copy(savageAttackerUsedThisTurn = true))
        }

        var totalDamage = dmgRoll.total
        var sneakTriggered = false
        var cunningStrikeUsed = CunningStrikeOption.NONE
        val bonusDamageNotes = mutableListOf<String>()
        if (rageBonus > 0) bonusDamageNotes += "+$rageBonus Rage"

        if (sheet.subclassId == "srd:subclass.berserker" && sheet.level >= 3 &&
            updatedActor.raging && updatedActor.recklessAttackActive && attackAbility == Ability.STR &&
            !updatedActor.economy.frenzyUsedThisTurn
        ) {
            val frenzyDice = SrdMath.barbarianRageDamage(sheet.level)
            val frenzyRoll = roller.rollExpression("${frenzyDice}d6", criticalHit = isCrit)
            totalDamage += frenzyRoll.total
            bonusDamageNotes += "+${frenzyRoll.total} Frenzy"
            updatedActor = updatedActor.copy(economy = updatedActor.economy.copy(frenzyUsedThisTurn = true))
        }

        if (sheet.classId == "srd:class.ranger" && sheet.subclassId == "srd:subclass.hunter" && sheet.level >= 3 &&
            sheet.rangerHunterPreyChoice == HunterPreyChoice.COLOSSUS_SLAYER &&
            targetWasInjuredBeforeHit && !updatedActor.economy.colossusSlayerUsedThisTurn
        ) {
            val colossusRoll = roller.rollExpression("1d8", criticalHit = isCrit)
            totalDamage += colossusRoll.total
            bonusDamageNotes += "+${colossusRoll.total} Colossus Slayer"
            updatedActor = updatedActor.copy(economy = updatedActor.economy.copy(colossusSlayerUsedThisTurn = true))
        }

        if (sheet.classId == "srd:class.rogue" && !updatedActor.economy.sneakAttackUsedThisTurn) {
            val qualifiesWeapon = WeaponProperty.FINESSE in weapon.properties || weapon.attackRange == AttackRange.RANGED
            val allyAdjacent = nextState.partyMembers.any { it.id != updatedActor.id && it.isAlive && !it.isIncapacitated && updatedTarget.zone == Zone.ENGAGED }
            val qualifiesCondition = atkRoll.advantageState == AdvantageState.ADVANTAGE ||
                (allyAdjacent && atkRoll.advantageState != AdvantageState.DISADVANTAGE)
            if (qualifiesWeapon && qualifiesCondition) {
                val baseDiceCount = SrdMath.sneakAttackDiceCount(sheet.level)
                val useCs = cunningStrike != CunningStrikeOption.NONE && sheet.level >= 5 && baseDiceCount >= 2
                val effectiveDiceCount = if (useCs) baseDiceCount - 1 else baseDiceCount
                val saRoll = roller.rollExpression("${effectiveDiceCount}d6", criticalHit = isCrit)
                totalDamage += saRoll.total
                sneakTriggered = true
                if (useCs) cunningStrikeUsed = cunningStrike
                updatedActor = updatedActor.copy(economy = updatedActor.economy.copy(sneakAttackUsedThisTurn = true))
            }
        }

        val resolvedDamageType = when {
            updatedActor.sacredWeaponId == weapon.id && updatedActor.sacredWeaponRadiant -> DamageType.RADIANT
            shillelaghApplies -> DamageType.FORCE
            sheet.pactWeaponId == weapon.id && sheet.pactWeaponDamageType != null -> sheet.pactWeaponDamageType
            else -> weapon.damageType
        }

        nextState = nextState.copy(combatants = nextState.combatants + (updatedActor.id to updatedActor))
        val (damagedState, dmgEvents) = applyDamageInState(
            nextState,
            updatedTarget.id,
            totalDamage,
            resolvedDamageType,
            weapon.name,
            isCriticalHit = isCrit,
        )
        nextState = damagedState
        updatedActor = nextState.combatants.getValue(actorId)
        updatedTarget = nextState.combatants.getValue(targetId)

        val masteryRefs = mutableListOf<String>()
        val masteryNotes = mutableListOf<String>()

        if (masteryActive && updatedTarget.isAlive) {
            when (weapon.mastery) {
                WeaponMastery.VEX -> {
                    updatedActor = updatedActor.copy(vexTargetId = updatedTarget.id)
                    masteryNotes += "[Vex] grants Advantage on next attack vs ${updatedTarget.name}"
                    masteryRefs += "srd:glossary.mastery_vex"
                }
                WeaponMastery.SAP -> {
                    updatedTarget = updatedTarget.copy(sapped = true)
                    masteryNotes += "[Sap] imposes Disadvantage on ${updatedTarget.name}'s next attack"
                    masteryRefs += "srd:glossary.mastery_sap"
                }
                WeaponMastery.SLOW -> {
                    updatedTarget = updatedTarget.copy(slowed = true)
                    masteryNotes += "${updatedTarget.name}'s Speed drops by 10 ft"
                    masteryRefs += "srd:glossary.mastery_slow"
                }
                WeaponMastery.PUSH -> {
                    if (updatedTarget.zone != Zone.FAR) {
                        updatedTarget = updatedTarget.copy(zone = updatedTarget.zone.moveFarther())
                        masteryNotes += "${updatedTarget.name} is pushed back to ${updatedTarget.zone.displayName()}"
                        masteryRefs += "srd:glossary.mastery_push"
                    }
                }
                WeaponMastery.TOPPLE -> {
                    val dc = 8 + sheet.proficiencyBonus + abilityMod
                    val save = rollCombatantSave(updatedTarget, Ability.CON, dc, "${updatedTarget.name} Topple CON Save")
                    if (!save.isSuccess && Condition.PRONE !in updatedTarget.conditionImmunities) {
                        updatedTarget = updatedTarget.copy(conditions = updatedTarget.conditions + Condition.PRONE)
                        masteryNotes += "${updatedTarget.name} falls Prone (DC $dc failed)"
                    } else {
                        masteryNotes += "Topple resisted (DC $dc)"
                    }
                    masteryRefs += "srd:glossary.mastery_topple"
                }
                WeaponMastery.NICK -> {
                    masteryRefs += "srd:glossary.mastery_nick"
                }
                WeaponMastery.CLEAVE, WeaponMastery.GRAZE -> Unit
            }
        }

        nextState = nextState.copy(
            combatants = breakGrapplesOutOfEngaged(
                nextState.combatants + (updatedActor.id to updatedActor) + (updatedTarget.id to updatedTarget),
            ),
        )

        val csNotes = mutableListOf<String>()
        if (cunningStrikeUsed == CunningStrikeOption.TRIP && updatedTarget.isAlive) {
            val monSize = updatedTarget.monsterId?.let { pack.monsters[it]?.size } ?: CreatureSize.MEDIUM
            if (monSize <= CreatureSize.LARGE && Condition.PRONE !in updatedTarget.conditionImmunities) {
                val csDc = 8 + sheet.abilityMod(Ability.DEX) + sheet.proficiencyBonus
                val save = rollCombatantSave(updatedTarget, Ability.DEX, csDc, "${updatedTarget.name} Cunning Strike Trip DEX Save")
                if (!save.isSuccess) {
                    updatedTarget = updatedTarget.copy(conditions = updatedTarget.conditions + Condition.PRONE)
                    nextState = nextState.copy(combatants = nextState.combatants + (updatedTarget.id to updatedTarget))
                    csNotes += "Cunning Strike Trip knocks ${updatedTarget.name} Prone (DC $csDc)"
                } else {
                    csNotes += "Cunning Strike Trip resisted (DC $csDc)"
                }
            }
        } else if (cunningStrikeUsed == CunningStrikeOption.WITHDRAW) {
            val shifted = nextState.combatants.mapValues { (_, c) ->
                if (c.faction == Faction.ENEMY && c.isAlive) c.copy(zone = c.zone.moveFarther()) else c
            }
            nextState = nextState.copy(combatants = breakGrapplesOutOfEngaged(shifted))
            csNotes += "Cunning Strike Withdraw shifts safely out of melee"
        }

        val sneakNote = if (sneakTriggered) " (+Sneak Attack)" else ""
        val extraTag = if (bonusDamageNotes.isNotEmpty()) " (${bonusDamageNotes.joinToString(", ")})" else ""
        val extraSuffixParts = masteryNotes + csNotes
        val suffix = if (extraSuffixParts.isNotEmpty()) ". ${extraSuffixParts.joinToString("; ")}." else "."
        val hitVerb = if (isCrit) "lands a Critical Hit on" else "hits"

        events += CombatEvent(
            narrative = "${updatedActor.name} $hitVerb ${updatedTarget.name} with ${weapon.name} for $totalDamage ${resolvedDamageType.displayName()} damage$sneakNote$extraTag$suffix",
            roll = atkRoll,
            damageRoll = dmgRoll,
            glossaryRefs = masteryRefs,
            tone = if (isCrit) CombatEventTone.CRIT_MOMENT else CombatEventTone.STANDARD,
        )
        events += dmgEvents

        if (updatedActor.divineFavorActive && nextState.combatants.getValue(targetId).isAlive) {
            val dfRoll = roller.rollExpression("1d4", criticalHit = isCrit)
            val (ds, de) = applyDamageInState(nextState, targetId, dfRoll.total, DamageType.RADIANT, "Divine Favor", isCriticalHit = isCrit)
            nextState = ds
            events += CombatEvent(
                narrative = "${updatedActor.name}'s Divine Favor adds ${dfRoll.total} Radiant damage.",
                damageRoll = dfRoll,
                tone = CombatEventTone.MAGIC,
            )
            events += de
        }

        if (nextState.combatants.getValue(targetId).isAlive) {
            nextState = applyHuntersMarkDamage(nextState, actorId, targetId, isCrit, events)
        }

        if (nextState.combatants.getValue(targetId).isAlive) {
            nextState = applyHexDamage(nextState, actorId, targetId, isCrit, events)
        }

        if (useGiantAncestry && nextState.combatants.getValue(targetId).isAlive) {
            nextState = applyOnHitGiantAncestry(nextState, actorId, targetId, isCrit, events)
        }

        if (masteryActive && weapon.mastery == WeaponMastery.CLEAVE && !updatedActor.economy.cleaveUsedThisTurn && cleaveSecondTargetId != null) {
            val second = nextState.combatants[cleaveSecondTargetId]
            if (second != null && second.isAlive && second.id != updatedTarget.id && second.zone == Zone.ENGAGED) {
                updatedActor = nextState.combatants.getValue(actorId).let {
                    it.copy(economy = it.economy.copy(cleaveUsedThisTurn = true))
                }
                nextState = nextState.copy(combatants = nextState.combatants + (updatedActor.id to updatedActor))
                val cleaveAtk = roller.rollD20Test("${updatedActor.name} Cleave", D20TestKind.ATTACK_ROLL, attackBonus, second.effectiveAc)
                if (cleaveAtk.isSuccess) {
                    val cleaveDmg = roller.rollExpression(effectiveDice, extraFlatBonus = minOf(0, abilityMod), criticalHit = cleaveAtk.isCriticalHit)
                    val (afterCleave, secondEvents) = applyDamageInState(nextState, second.id, cleaveDmg.total, resolvedDamageType, "Cleave", isCriticalHit = cleaveAtk.isCriticalHit)
                    nextState = afterCleave
                    events += CombatEvent(
                        narrative = "${updatedActor.name} cleaves into ${second.name} for ${cleaveDmg.total} ${resolvedDamageType.displayName()} damage.",
                        roll = cleaveAtk,
                        damageRoll = cleaveDmg,
                        glossaryRefs = listOf("srd:glossary.mastery_cleave"),
                        tone = if (cleaveAtk.isCriticalHit) CombatEventTone.CRIT_MOMENT else CombatEventTone.STANDARD,
                    )
                    events += secondEvents
                } else {
                    events += CombatEvent("${updatedActor.name}'s Cleave misses ${second.name}.", roll = cleaveAtk, glossaryRefs = listOf("srd:glossary.mastery_cleave"))
                }
            }
        }

        if (nextState.combatants.getValue(targetId).isAlive) {
            if (weapon.attackRange == AttackRange.MELEE) {
                maybePromptDivineSmite(nextState, actorId, targetId, isCrit, events)?.let { return it }
            }
            if (sheet.isMonkWeapon(weapon.id, pack)) {
                maybePromptStunningStrike(nextState, actorId, targetId, flurryResume = null, events = events)?.let { return it }
            }
        }

        return ResolutionResult(checkVictoryOrDefeat(nextState), events)
    }

    private fun resolveCastSpell(state: CombatState, cmd: CombatCommand.CastSpell): ResolutionResult {
        val actor = state.combatants.getValue(cmd.actorId)
        val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Actor has no character sheet.")
        if (actor.raging) {
            return ResolutionResult(state, emptyList(), "Cannot cast spells while Raging.")
        }
        if (actor.activeWildShapeBeastId != null) {
            return ResolutionResult(state, emptyList(), "Cannot cast spells while in Wild Shape.")
        }
        val spell = pack.spells[cmd.spellId] ?: return ResolutionResult(state, emptyList(), "Unknown spell '${cmd.spellId}'.")
        if (spell.id == "srd:spell.divine_smite") {
            return ResolutionResult(state, emptyList(), "Divine Smite is cast immediately after hitting with a melee attack or Unarmed Strike.")
        }

        val isVampiricTouchRepeat = spell.id == "srd:spell.vampiric_touch" &&
            actor.concentration?.spellId == "srd:spell.vampiric_touch" &&
            cmd.slotLevel == 0

        val isInnateSpell = spell.id in sheet.innateSpeciesSpellIds()
        val innateFreeKey = SpeciesRules.innateSpellUseKey(spell.id)
        val useInnateFreeCast = isInnateSpell &&
            spell.level > 0 &&
            cmd.slotLevel == 0 &&
            (sheet.featureUsesRemaining[innateFreeKey] ?: 0) > 0
        val useFavoredEnemyFreeCast = spell.id == "srd:spell.hunters_mark" &&
            cmd.slotLevel == 0 &&
            sheet.classId == "srd:class.ranger" &&
            sheet.favoredEnemyFreeCasts > 0

        if (!isVampiricTouchRepeat && spell.id !in sheet.preparedSpellIds && !isInnateSpell) {
            return ResolutionResult(state, emptyList(), "${spell.name} is not prepared.")
        }

        if (isSlowBlocked(actor)) {
            return ResolutionResult(state, emptyList(), "Slow prevents taking both an Action and Bonus Action on this turn.")
        }

        val usesSlot = spell.level > 0 && !isVampiricTouchRepeat && !useInnateFreeCast && !useFavoredEnemyFreeCast
        val effectiveSlotLevel = when {
            isVampiricTouchRepeat -> actor.concentration?.slotLevel ?: spell.level
            useInnateFreeCast || useFavoredEnemyFreeCast -> spell.level
            usesSlot -> maxOf(spell.level, cmd.slotLevel)
            else -> 0
        }

        if (usesSlot && actor.economy.slottedSpellCastThisTurn) {
            return ResolutionResult(state, emptyList(), "You can only expend one spell slot per turn.")
        }

        val metamagic = cmd.metamagic
        validateMetamagic(actor, sheet, spell, metamagic, usesSlot)?.let { reason ->
            return ResolutionResult(state, emptyList(), reason)
        }
        if (usesSlot && actor.economy.quickenedSpellUsedThisTurn) {
            return ResolutionResult(state, emptyList(), "Cannot cast a leveled spell after using Quickened Spell this turn.")
        }
        if (usesSlot) {
            val remaining = sheet.spellSlotsRemaining[effectiveSlotLevel] ?: 0
            if (remaining <= 0) {
                return ResolutionResult(state, emptyList(), "No Level $effectiveSlotLevel spell slots remaining.")
            }
        }

        val effectiveCastingTime = if (metamagic == MetamagicOption.QUICKENED) {
            ActionType.BONUS_ACTION
        } else {
            spell.castingTime
        }
        val updatedEconomy = when (effectiveCastingTime) {
            ActionType.ACTION -> {
                if (actor.economy.actionsRemaining < 1) {
                    return ResolutionResult(state, emptyList(), "Your Action is already spent this turn.")
                }
                actor.economy.copy(
                    actionsRemaining = actor.economy.actionsRemaining - 1,
                    slottedSpellCastThisTurn = actor.economy.slottedSpellCastThisTurn || usesSlot,
                    actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
                )
            }
            ActionType.BONUS_ACTION -> {
                if (actor.economy.bonusActionsRemaining < 1) {
                    return ResolutionResult(state, emptyList(), "Your Bonus Action is already spent this turn.")
                }
                actor.economy.copy(
                    bonusActionsRemaining = actor.economy.bonusActionsRemaining - 1,
                    slottedSpellCastThisTurn = actor.economy.slottedSpellCastThisTurn || usesSlot,
                    quickenedSpellUsedThisTurn = actor.economy.quickenedSpellUsedThisTurn || (metamagic == MetamagicOption.QUICKENED && usesSlot),
                    actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
                )
            }
            else -> return ResolutionResult(state, emptyList(), "${spell.name} cannot be cast proactively.")
        }

        var combatants = state.combatants
        val events = mutableListOf<CombatEvent>()

        val targets: List<Combatant> = when (spell.targetType) {
            "SELF" -> listOf(actor)
            "SINGLE_ALLY_OR_SELF" -> {
                val t = combatants[cmd.targetId ?: actor.id] ?: actor
                if (t.isDead && spell.id != "srd:spell.revivify") {
                    return ResolutionResult(state, emptyList(), "${t.name} is dead and requires Revivify.")
                }
                listOf(t)
            }
            "DEAD_ALLY" -> {
                val t = cmd.targetId?.let { combatants[it] }
                    ?: return ResolutionResult(state, emptyList(), "Spell ${spell.name} requires a valid target.")
                if (t.faction != actor.faction || t.currentHp > 0) {
                    return ResolutionResult(state, emptyList(), "${t.name} must be a fallen ally at 0 HP.")
                }
                listOf(t)
            }
            "ALL_ALLIES_UP_TO_3" -> combatants.values.filter { it.faction == actor.faction && it.isAlive }.take(3)
            "ALL_ALLIES" -> combatants.values.filter { it.faction == actor.faction && it.isAlive }
            "ALL_ENEMIES_IN_ZONE" -> combatants.values.filter { it.faction != actor.faction && it.isAlive && it.zone == Zone.ENGAGED }
            "ALL_ENEMIES" -> combatants.values.filter { it.faction != actor.faction && it.isAlive }
            "ALL_ENEMIES_IN_TARGET_ZONE" -> {
                val targetZone = cmd.targetId?.let { combatants[it]?.zone } ?: Zone.ENGAGED
                combatants.values.filter { it.faction != actor.faction && it.isAlive && it.zone == targetZone }
            }
            else -> {
                val t = cmd.targetId?.let { combatants[it] }
                    ?: return ResolutionResult(state, emptyList(), "Spell ${spell.name} requires a valid target.")
                if (!t.isAlive) return ResolutionResult(state, emptyList(), "${t.name} is already defeated.")
                listOf(t)
            }
        }

        if (spell.targetCreatureTypes.isNotEmpty()) {
            val invalid = targets.firstOrNull { t ->
                val cType = t.monsterId?.let { pack.monsters[it]?.creatureType }
                    ?: t.sheet?.let { pack.species[it.speciesId]?.creatureType }
                cType == null || cType !in spell.targetCreatureTypes
            }
            if (invalid != null) {
                return ResolutionResult(state, emptyList(), "${spell.name} does not affect ${invalid.name}'s creature type.")
            }
        }

        val newSlots = if (usesSlot) {
            sheet.spellSlotsRemaining + (effectiveSlotLevel to ((sheet.spellSlotsRemaining[effectiveSlotLevel] ?: 1) - 1))
        } else {
            sheet.spellSlotsRemaining
        }
        val newFeatures = if (useInnateFreeCast) {
            sheet.featureUsesRemaining + (innateFreeKey to ((sheet.featureUsesRemaining[innateFreeKey] ?: 1) - 1))
        } else {
            sheet.featureUsesRemaining
        }
        val newFavoredCasts = if (useFavoredEnemyFreeCast) {
            (sheet.favoredEnemyFreeCasts - 1).coerceAtLeast(0)
        } else {
            sheet.favoredEnemyFreeCasts
        }
        val newSorceryPoints = if (metamagic != null) {
            (sheet.sorceryPointsRemaining - metamagic.sorceryPointCost).coerceAtLeast(0)
        } else {
            sheet.sorceryPointsRemaining
        }
        val updatedSheet = syncWarlockPactSlots(
            sheet.copy(
                spellSlotsRemaining = newSlots,
                featureUsesRemaining = newFeatures,
                favoredEnemyFreeCasts = newFavoredCasts,
                sorceryPointsRemaining = newSorceryPoints,
            )
        )
        var updatedActor = actor.copy(economy = updatedEconomy, sheet = updatedSheet)
        combatants = combatants + (updatedActor.id to updatedActor)
        if (metamagic != null) {
            events += CombatEvent(
                narrative = "${actor.name} shapes ${spell.name} with ${metamagic.displayName} (-${metamagic.sorceryPointCost} SP).",
                tone = CombatEventTone.MAGIC,
            )
        }

        if (spell.concentration && !isVampiricTouchRepeat) {
            actor.concentration?.let { old ->
                val (cleared, dropEvents) = endConcentrationEffects(combatants, old)
                combatants = cleared
                events += CombatEvent("${actor.name} drops Concentration on ${pack.spells[old.spellId]?.name ?: old.spellId}.", glossaryRefs = listOf("srd:glossary.concentration"), tone = CombatEventTone.MAGIC)
                events += dropEvents
            }
        }

        val castWithSpeciesAbility = isInnateSpell && (useInnateFreeCast || spell.id !in sheet.preparedSpellIds)
        val spellMod = if (castWithSpeciesAbility) {
            sheet.abilityMod(sheet.speciesSpellAbility ?: Ability.CHA)
        } else {
            sheet.abilityMod(sheet.spellcastingAbility(pack) ?: Ability.INT)
        }
        val innateDcBonus = if (!castWithSpeciesAbility && actor.innateSorceryActive && "srd:class.sorcerer" in spell.classes) 1 else 0
        val spellDc = if (castWithSpeciesAbility) {
            sheet.speciesSpellSaveDc()
        } else {
            (sheet.spellSaveDc(pack) ?: 10) + innateDcBonus
        }
        val spellAtkBonus = if (castWithSpeciesAbility) {
            sheet.speciesSpellAttackBonus()
        } else {
            sheet.spellAttackBonus(pack) ?: 2
        }
        val extraSlots = (if (usesSlot || isVampiricTouchRepeat) (effectiveSlotLevel - spell.level).coerceAtLeast(0) else 0) +
            (if (metamagic == MetamagicOption.TWINNED) 1 else 0)
        val potentCantrip = spell.level == 0 && sheet.subclassId == "srd:subclass.evoker" && sheet.level >= 3
        val discipleOfLifeBonus = if (spell.level >= 1 && sheet.subclassId == "srd:subclass.life_domain" && sheet.level >= 3) 2 + effectiveSlotLevel else 0

        val concentratedTargets = mutableListOf<String>()
        var tempState = state.copy(combatants = combatants)

        targets.forEach { rawTarget ->
            var t = tempState.combatants.getValue(rawTarget.id)
            when (spell.resolution.kind) {
                "AUTOMATIC" -> {
                    spell.effects.forEach { eff ->
                        when (eff) {
                            is HealEffect -> {
                                val bonus = eff.flatBonus + (if (eff.addAbilityMod) spellMod else 0) + discipleOfLifeBonus
                                if (eff.targetTempHp && (eff.dice == "0" || eff.dice.isBlank())) {
                                    val tempGain = bonus.coerceAtLeast(1)
                                    t = t.copy(
                                        tempHp = maxOf(t.tempHp, tempGain),
                                        heroismSourceActorId = if (spell.id == "srd:spell.heroism") actor.id else t.heroismSourceActorId,
                                    )
                                    tempState = tempState.copy(combatants = tempState.combatants + (t.id to t))
                                    if (spell.concentration) concentratedTargets += t.id
                                    events += CombatEvent("${actor.name} casts ${spell.name} on ${t.name} (+$tempGain Temp HP).", glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.RECOVERY)
                                } else {
                                    val scaledDice = scaleDiceExpr(eff.dice, eff.upcastDicePerSlot, extraSlots, cantripScales = false, casterLevel = sheet.level)
                                    val healRoll = if (t.beaconOfHopeActive && !eff.targetTempHp) {
                                        maxDiceRoll(scaledDice, bonus)
                                    } else {
                                        roller.rollExpression(scaledDice, extraFlatBonus = bonus)
                                    }
                                    if (eff.targetTempHp) {
                                        t = t.copy(tempHp = maxOf(t.tempHp, healRoll.total))
                                        tempState = tempState.copy(combatants = tempState.combatants + (t.id to t))
                                        events += CombatEvent("${actor.name} casts ${spell.name} on ${t.name}, granting ${healRoll.total} Temp HP.", damageRoll = healRoll, glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.RECOVERY)
                                    } else {
                                        val newHp = (t.currentHp + healRoll.total).coerceAtMost(t.maxHp)
                                        t = t.copy(
                                            currentHp = newHp,
                                            conditions = t.conditions - Condition.UNCONSCIOUS,
                                            deathSaveSuccesses = 0,
                                            deathSaveFailures = 0,
                                            isStabilized = false,
                                        )
                                        tempState = tempState.copy(combatants = tempState.combatants + (t.id to t))
                                        events += CombatEvent("${actor.name} casts ${spell.name} on ${t.name}, restoring ${healRoll.total} HP.", damageRoll = healRoll, glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.RECOVERY)
                                    }
                                }
                            }
                            is ModifyAcEffect -> {
                                t = if (eff.mode == "BASE_FORMULA" && eff.formula == "13+DEX") {
                                    t.copy(mageArmorActive = true, ac = t.sheet?.armorClass(pack, mageArmorActive = true) ?: (13 + t.abilityMod(Ability.DEX)))
                                } else {
                                    t.copy(shieldOfFaithBonus = maxOf(t.shieldOfFaithBonus, eff.value))
                                }
                                tempState = tempState.copy(combatants = tempState.combatants + (t.id to t))
                                events += CombatEvent("${actor.name} casts ${spell.name} on ${t.name} (AC is now ${t.effectiveAc}).", glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.MAGIC)
                            }
                            is ModifyRollEffect -> {
                                if (spell.id == "srd:spell.bless") {
                                    t = t.copy(blessed = true)
                                    tempState = tempState.copy(combatants = tempState.combatants + (t.id to t))
                                    concentratedTargets += t.id
                                    events += CombatEvent("${t.name} is Blessed (+1d4 to Attacks and Saves).", glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.MAGIC)
                                }
                            }
                            is RemoveConditionEffect -> {
                                val removedSet = eff.conditions.toSet()
                                t = t.copy(
                                    conditions = t.conditions - removedSet,
                                    timedConditions = t.timedConditions.filterNot { it.condition in removedSet },
                                )
                                tempState = tempState.copy(combatants = tempState.combatants + (t.id to t))
                                events += CombatEvent("${actor.name} casts ${spell.name}, cleansing conditions from ${t.name}.", glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.RECOVERY)
                            }
                            is MoveZoneEffect -> {
                                if (eff.direction == "TELEPORT") {
                                    val movedMap = tempState.combatants.mapValues { (_, c) ->
                                        if (c.faction != actor.faction && c.isAlive) c.copy(zone = c.zone.moveFarther()) else c
                                    }
                                    tempState = tempState.copy(combatants = breakGrapplesOutOfEngaged(movedMap))
                                    t = tempState.combatants.getValue(t.id)
                                    events += CombatEvent("${actor.name} casts ${spell.name}, teleporting safely out of melee.", glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.MAGIC)
                                }
                            }
                            is RuleHookEffect -> {
                                when (eff.hookId) {
                                    "magic_missile_darts" -> {
                                        val darts = (eff.params["baseDarts"]?.toIntOrNull() ?: 3) + extraSlots
                                        val dmgRoll = roller.rollExpression("${darts}d4", extraFlatBonus = darts)
                                        val (ds, de) = applyDamageInState(tempState, t.id, dmgRoll.total, DamageType.FORCE, spell.name)
                                        tempState = ds
                                        t = tempState.combatants.getValue(t.id)
                                        events += CombatEvent("${actor.name} fires $darts Magic Missiles at ${t.name} for ${dmgRoll.total} Force damage.", damageRoll = dmgRoll, glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.MAGIC)
                                        events += de
                                    }
                                    "aid_max_hp_boost" -> {
                                        val baseAmt = eff.params["amount"]?.toIntOrNull() ?: 5
                                        val amt = baseAmt + (5 * extraSlots)
                                        t = t.copy(maxHp = t.maxHp + amt, currentHp = t.currentHp + amt)
                                        tempState = tempState.copy(combatants = tempState.combatants + (t.id to t))
                                        events += CombatEvent("${actor.name} casts Aid. ${t.name}'s Max and Current HP increase by $amt.", glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.RECOVERY)
                                    }
                                    "spirit_guardians_aura" -> {
                                        val curCaster = tempState.combatants.getValue(actor.id).copy(
                                            spiritGuardiansActive = true,
                                            spiritGuardiansSlotLevel = effectiveSlotLevel,
                                        )
                                        tempState = tempState.copy(combatants = tempState.combatants + (curCaster.id to curCaster))
                                        concentratedTargets += curCaster.id
                                        events += CombatEvent("${actor.name} summons Spirit Guardians (Level $effectiveSlotLevel).", glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.MAGIC)
                                        val engagedFoes = tempState.combatants.values.filter { it.faction != actor.faction && it.isAlive && it.zone == Zone.ENGAGED }
                                        engagedFoes.forEach { foe ->
                                            val (afterAura, auraEvents) = applySpiritGuardiansTick(tempState, curCaster, foe.id)
                                            tempState = afterAura
                                            events += auraEvents
                                        }
                                        t = tempState.combatants.getValue(t.id)
                                    }
                                    "haste_buff" -> {
                                        t = t.copy(
                                            hasted = true,
                                            economy = if (t.id == actor.id) t.economy.copy(hasteActionAvailable = true) else t.economy,
                                        )
                                        tempState = tempState.copy(combatants = tempState.combatants + (t.id to t))
                                        concentratedTargets += t.id
                                        events += CombatEvent("${t.name} is Hasted (+2 AC, Advantage on DEX Saves, +1 Haste Action).", glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.MAGIC)
                                    }
                                    "revivify" -> {
                                        t = t.copy(
                                            currentHp = 1,
                                            isDead = false,
                                            isStabilized = false,
                                            deathSaveSuccesses = 0,
                                            deathSaveFailures = 0,
                                            conditions = t.conditions - Condition.UNCONSCIOUS,
                                        )
                                        tempState = tempState.copy(combatants = tempState.combatants + (t.id to t))
                                        events += CombatEvent("${actor.name} casts Revivify. ${t.name} returns to life with 1 HP.", glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.RECOVERY)
                                    }
                                    "beacon_of_hope" -> {
                                        t = t.copy(beaconOfHopeActive = true)
                                        tempState = tempState.copy(combatants = tempState.combatants + (t.id to t))
                                        concentratedTargets += t.id
                                        events += CombatEvent("${t.name} gains Beacon of Hope (Advantage on WIS and Death Saves, max healing).", glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.MAGIC)
                                    }
                                    "protection_from_energy" -> {
                                        val allowed = setOf(DamageType.ACID, DamageType.COLD, DamageType.FIRE, DamageType.LIGHTNING, DamageType.THUNDER)
                                        val chosen = cmd.chosenDamageType?.takeIf { it in allowed }
                                            ?: eff.params["damageType"]?.let { runCatching { DamageType.valueOf(it) }.getOrNull() }?.takeIf { it in allowed }
                                            ?: DamageType.FIRE
                                        val prevType = t.protectionDamageType
                                        val updatedRes = (t.temporaryResistances - setOfNotNull(prevType)) + chosen
                                        t = t.copy(protectionDamageType = chosen, temporaryResistances = updatedRes)
                                        tempState = tempState.copy(combatants = tempState.combatants + (t.id to t))
                                        concentratedTargets += t.id
                                        events += CombatEvent("${t.name} gains Resistance to ${chosen.displayName()} from Protection from Energy.", glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.MAGIC)
                                    }
                                    "hunters_mark" -> {
                                        val curCaster = tempState.combatants.getValue(actor.id).copy(huntersMarkTargetId = t.id)
                                        tempState = tempState.copy(combatants = tempState.combatants + (curCaster.id to curCaster))
                                        concentratedTargets += t.id
                                        val loreSuffix = if (sheet.subclassId == "srd:subclass.hunter" && sheet.level >= 3) {
                                            ". ${formatHuntersLore(t)}"
                                        } else ""
                                        val freeTag = if (useFavoredEnemyFreeCast) " (Favored Enemy)" else ""
                                        events += CombatEvent("${actor.name} marks ${t.name} with Hunter's Mark$freeTag (+1d6 Force on hit)$loreSuffix.", glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.MAGIC)
                                    }
                                    "divine_favor" -> {
                                        val curCaster = tempState.combatants.getValue(actor.id).copy(divineFavorActive = true)
                                        tempState = tempState.copy(combatants = tempState.combatants + (curCaster.id to curCaster))
                                        events += CombatEvent("${actor.name} casts Divine Favor (+1d4 Radiant on weapon hits).", glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.MAGIC)
                                    }
                                    "hex_curse" -> {
                                        val curCaster = tempState.combatants.getValue(actor.id).copy(hexTargetId = t.id)
                                        tempState = tempState.copy(combatants = tempState.combatants + (curCaster.id to curCaster))
                                        concentratedTargets += t.id
                                        events += CombatEvent("${actor.name} curses ${t.name} with Hex (+1d6 Necrotic on hits).", glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.MAGIC)
                                    }
                                    "shillelagh" -> {
                                        val curCaster = tempState.combatants.getValue(actor.id).copy(shillelaghActive = true)
                                        tempState = tempState.copy(combatants = tempState.combatants + (curCaster.id to curCaster))
                                        events += CombatEvent("${actor.name} imbues their weapon with Shillelagh (1d8 Force using spellcasting ability).", glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.MAGIC)
                                    }
                                }
                            }
                            else -> Unit
                        }
                    }
                }
                "SPELL_ATTACK" -> {
                    val isEldritchBlast = spell.id == "srd:spell.eldritch_blast"
                    val isWarlockCantrip = spell.level == 0 && "srd:class.warlock" in spell.classes
                    val hasAgonizing = isWarlockCantrip && isEldritchBlast &&
                        EldritchInvocation.AGONIZING_BLAST in sheet.invocationChoices
                    val hasRepelling = isWarlockCantrip && isEldritchBlast &&
                        EldritchInvocation.REPELLING_BLAST in sheet.invocationChoices
                    val rays = when {
                        isEldritchBlast -> SrdMath.eldritchBlastBeamCount(sheet.level)
                        spell.id == "srd:spell.scorching_ray" -> spell.resolution.rayCount + extraSlots
                        else -> spell.resolution.rayCount
                    }
                    val beamTargets = List(rays) { idx ->
                        if (idx == 1 && cmd.secondaryTargetId != null) cmd.secondaryTargetId else rawTarget.id
                    }
                    beamTargets.forEachIndexed { rayIdx, beamTargetId ->
                        t = tempState.combatants[beamTargetId]?.takeIf { it.isAlive }
                            ?: tempState.combatants[rawTarget.id]?.takeIf { it.isAlive }
                            ?: tempState.enemies.firstOrNull { it.isAlive }
                            ?: return@forEachIndexed
                        val curCaster = tempState.combatants.getValue(actor.id)
                        val spellAdv = (if (curCaster.innateSorceryActive && !castWithSpeciesAbility && "srd:class.sorcerer" in spell.classes) 1 else 0) +
                            (if (t.faerieFireMarked) 1 else 0) +
                            (if (t.guidingBoltMarked) 1 else 0)
                        val spellBonusDice = when {
                            curCaster.blessed && !curCaster.baned -> "1d4"
                            curCaster.baned && !curCaster.blessed -> "-1d4"
                            else -> null
                        }
                        val atkRoll = roller.rollD20Test(
                            label = "${actor.name} ${spell.name}${if (rays > 1) " #${rayIdx + 1}" else ""}",
                            kind = D20TestKind.ATTACK_ROLL,
                            modifier = spellAtkBonus,
                            targetNumber = t.effectiveAc,
                            advantageSources = spellAdv,
                            bonusDiceExpr = spellBonusDice,
                            halflingLuck = sheet.speciesId == "srd:species.halfling",
                        )
                        if (t.guidingBoltMarked) {
                            t = t.copy(guidingBoltMarked = false)
                            tempState = tempState.copy(combatants = tempState.combatants + (t.id to t))
                        }
                        if (atkRoll.isSuccess) {
                            spell.effects.forEach { eff ->
                                when (eff) {
                                    is DamageEffect -> {
                                        val scaledDice = scaleDiceExpr(eff.dice, eff.upcastDicePerSlot, extraSlots, eff.cantripScales, sheet.level)
                                        val agonizingBonus = if (hasAgonizing) maxOf(0, sheet.abilityMod(Ability.CHA)) else 0
                                        var dmgRoll = roller.rollExpression(
                                            scaledDice,
                                            extraFlatBonus = eff.flatBonus + (if (eff.addAbilityMod) spellMod else 0) + agonizingBonus,
                                            criticalHit = atkRoll.isCriticalHit,
                                        )
                                        if (metamagic == MetamagicOption.EMPOWERED) {
                                            dmgRoll = applyEmpoweredReroll(dmgRoll, sheet.abilityMod(Ability.CHA))
                                        }
                                        val resolvedType = if (spell.id == "srd:spell.chromatic_orb" && cmd.chosenDamageType != null) {
                                            cmd.chosenDamageType
                                        } else {
                                            eff.damageType
                                        }
                                        val beforeHp = t.currentHp
                                        val (ds, de) = applyDamageInState(tempState, t.id, dmgRoll.total, resolvedType, spell.name, isCriticalHit = atkRoll.isCriticalHit)
                                        tempState = ds
                                        t = tempState.combatants.getValue(t.id)
                                        val actualDealt = (beforeHp - t.currentHp).coerceAtLeast(0)
                                        events += CombatEvent("${actor.name} hits ${t.name} with ${spell.name} for ${dmgRoll.total} ${resolvedType.displayName()} damage.", roll = atkRoll, damageRoll = dmgRoll, glossaryRefs = spell.glossaryRefs, tone = if (atkRoll.isCriticalHit) CombatEventTone.CRIT_MOMENT else CombatEventTone.MAGIC)
                                        events += de
                                        if (t.isAlive && hasRepelling && t.effectiveSize <= CreatureSize.LARGE && t.zone != Zone.FAR) {
                                            val pushed = t.copy(zone = t.zone.moveFarther())
                                            tempState = tempState.copy(combatants = breakGrapplesOutOfEngaged(tempState.combatants + (pushed.id to pushed)))
                                            t = tempState.combatants.getValue(pushed.id)
                                            events += CombatEvent("Repelling Blast pushes ${t.name} back to ${t.zone.displayName()}.")
                                        }
                                        if (t.isAlive) {
                                            tempState = applyHuntersMarkDamage(tempState, actor.id, t.id, atkRoll.isCriticalHit, events)
                                            tempState = applyHexDamage(tempState, actor.id, t.id, atkRoll.isCriticalHit, events)
                                            t = tempState.combatants.getValue(t.id)
                                        }
                                        if (spell.effects.any { it is RuleHookEffect && it.hookId == "vampiric_touch" } && actualDealt > 0) {
                                            val drainHeal = actualDealt / 2
                                            if (drainHeal > 0) {
                                                val cNow = tempState.combatants.getValue(actor.id)
                                                val healedHp = (cNow.currentHp + drainHeal).coerceAtMost(cNow.maxHp)
                                                tempState = tempState.copy(combatants = tempState.combatants + (cNow.id to cNow.copy(currentHp = healedHp)))
                                                events += CombatEvent("${actor.name} siphons $drainHeal HP with Vampiric Touch.", tone = CombatEventTone.RECOVERY)
                                            }
                                        }
                                    }
                                    is ModifyRollEffect -> {
                                        if (eff.appliesTo == "NEXT_ATTACK_AGAINST_TARGET") {
                                            t = t.copy(guidingBoltMarked = true)
                                            tempState = tempState.copy(combatants = tempState.combatants + (t.id to t))
                                        }
                                    }
                                    is RuleHookEffect -> {
                                        if (eff.hookId == "slow_target_10ft") {
                                            t = t.copy(slowed = true)
                                            tempState = tempState.copy(combatants = tempState.combatants + (t.id to t))
                                        }
                                    }
                                    else -> Unit
                                }
                            }
                        } else if (potentCantrip) {
                            val dmgEff = spell.effects.filterIsInstance<DamageEffect>().firstOrNull()
                            if (dmgEff != null) {
                                val scaledDice = scaleDiceExpr(dmgEff.dice, dmgEff.upcastDicePerSlot, 0, dmgEff.cantripScales, sheet.level)
                                val dmgRoll = roller.rollExpression(scaledDice)
                                val half = dmgRoll.total / 2
                                val (ds, de) = applyDamageInState(tempState, t.id, half, dmgEff.damageType, "${spell.name} (Potent Cantrip)")
                                tempState = ds
                                t = tempState.combatants.getValue(t.id)
                                events += CombatEvent("${actor.name} misses ${t.name} with ${spell.name}, but Evoker Potent Cantrip deals $half ${dmgEff.damageType.displayName()} damage.", roll = atkRoll, damageRoll = dmgRoll, tone = CombatEventTone.MAGIC)
                                events += de
                            }
                        } else {
                            events += CombatEvent("${actor.name}'s ${spell.name} misses ${t.name}.", roll = atkRoll)
                        }
                    }
                    if (spell.concentration) concentratedTargets += t.id
                }
                "SAVING_THROW" -> {
                    val saveAb = spell.resolution.ability ?: Ability.DEX
                    val coverBonus = if (saveAb == Ability.DEX && TerrainTag.HALF_COVER in state.terrainTags && !spell.resolution.ignoresCover) 2 else 0
                    val condHint = spell.effects.filterIsInstance<ApplyConditionEffect>().firstOrNull()?.condition
                        ?: if (spell.id == "srd:spell.sleep") Condition.CHARMED else null
                    val protectedByCareful = metamagic == MetamagicOption.CAREFUL && t.id in cmd.carefulTargetIds
                    val saveRoll = if (protectedByCareful) {
                        D20RollBreakdown(
                            label = "${t.name} Careful Spell Auto-Save",
                            kind = D20TestKind.SAVING_THROW,
                            advantageState = AdvantageState.STRAIGHT,
                            rawRolls = listOf(20),
                            chosenD20 = 20,
                            modifier = 0,
                            targetNumber = spellDc,
                            total = spellDc,
                            outcome = D20Outcome.SUCCESS,
                        )
                    } else {
                        rollCombatantSave(t, saveAb, spellDc, "${t.name} $saveAb Save vs ${spell.name}", extraBonus = coverBonus, saveAgainstCondition = condHint)
                    }

                    spell.effects.forEach { eff ->
                        t = tempState.combatants.getValue(rawTarget.id)
                        when (eff) {
                            is DamageEffect -> {
                                val scaledDice = scaleDiceExpr(eff.dice, eff.upcastDicePerSlot, extraSlots, eff.cantripScales, sheet.level)
                                var dmgRoll = roller.rollExpression(scaledDice)
                                if (metamagic == MetamagicOption.EMPOWERED) {
                                    dmgRoll = applyEmpoweredReroll(dmgRoll, sheet.abilityMod(Ability.CHA))
                                }
                                val finalDmg = when {
                                    protectedByCareful && eff.halfOnSave -> 0
                                    !saveRoll.isSuccess -> dmgRoll.total
                                    eff.halfOnSave || potentCantrip -> dmgRoll.total / 2
                                    else -> 0
                                }
                                if (finalDmg > 0) {
                                    val (ds, de) = applyDamageInState(tempState, t.id, finalDmg, eff.damageType, spell.name)
                                    tempState = ds
                                    t = tempState.combatants.getValue(t.id)
                                    events += CombatEvent("${t.name} ${if (saveRoll.isSuccess) "saves for half" else "fails the save"} against ${spell.name} ($finalDmg ${eff.damageType.displayName()}).", roll = saveRoll, damageRoll = dmgRoll, glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.MAGIC)
                                    events += de
                                } else {
                                    events += CombatEvent("${t.name} avoids ${spell.name} completely.", roll = saveRoll)
                                }
                            }
                            is ModifyRollEffect -> {
                                if (!saveRoll.isSuccess) {
                                    when {
                                        spell.id == "srd:spell.bane" -> {
                                            t = t.copy(baned = true)
                                            tempState = tempState.copy(combatants = tempState.combatants + (t.id to t))
                                            if (spell.concentration) concentratedTargets += t.id
                                            events += CombatEvent("${t.name} is afflicted by Bane (-1d4 to attacks and saves).", roll = saveRoll, glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.MAGIC)
                                        }
                                        spell.id == "srd:spell.faerie_fire" -> {
                                            t = t.copy(faerieFireMarked = true)
                                            tempState = tempState.copy(combatants = tempState.combatants + (t.id to t))
                                            if (spell.concentration) concentratedTargets += t.id
                                            events += CombatEvent("${t.name} is outlined by Faerie Fire (attacks against it have Advantage).", roll = saveRoll, glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.MAGIC)
                                        }
                                        eff.advantageState == "DISADVANTAGE" && eff.appliesTo == "ATTACK" -> {
                                            t = t.copy(sapped = true)
                                            tempState = tempState.copy(combatants = tempState.combatants + (t.id to t))
                                            events += CombatEvent("${t.name} has Disadvantage on its next attack roll.", roll = saveRoll, tone = CombatEventTone.MAGIC)
                                        }
                                    }
                                } else {
                                    events += CombatEvent("${t.name} resists ${spell.name}.", roll = saveRoll)
                                }
                            }
                            is ApplyConditionEffect -> {
                                if (!saveRoll.isSuccess && eff.condition !in t.conditionImmunities) {
                                    val timed = TimedCondition(
                                        condition = eff.condition,
                                        remainingTurns = eff.durationTurns,
                                        repeatSaveAbility = eff.repeatSaveAbility,
                                        saveDc = spellDc,
                                        sourceSpellId = spell.id,
                                        sourceActorId = actor.id,
                                    )
                                    t = t.copy(
                                        conditions = t.conditions + eff.condition,
                                        timedConditions = t.timedConditions + timed,
                                    )
                                    tempState = tempState.copy(combatants = handleIncapacitationSideEffects(tempState.combatants + (t.id to t), t.id, events))
                                    if (spell.concentration) concentratedTargets += t.id
                                    events += CombatEvent("${t.name} fails the save against ${spell.name} and becomes ${eff.condition.displayName()}.", roll = saveRoll, glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.MAGIC)
                                } else {
                                    events += CombatEvent("${t.name} resists ${spell.name}.", roll = saveRoll)
                                }
                            }
                            is MoveZoneEffect -> {
                                if ((!eff.onlyOnFailedSave || !saveRoll.isSuccess) && t.zone != Zone.FAR) {
                                    t = t.copy(zone = t.zone.moveFarther())
                                    tempState = tempState.copy(combatants = breakGrapplesOutOfEngaged(tempState.combatants + (t.id to t)))
                                    events += CombatEvent("${t.name} is pushed back to ${t.zone.displayName()}.", glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.MAGIC)
                                }
                            }
                            is RuleHookEffect -> {
                                when (eff.hookId) {
                                    "sleep_2024" -> {
                                        val isElf = t.sheet?.speciesId == "srd:species.elf"
                                        val isImmuneType = t.monsterId?.let { pack.monsters[it]?.creatureType } in setOf(CreatureType.UNDEAD, CreatureType.CONSTRUCT)
                                        val immune = isElf || isImmuneType || Condition.INCAPACITATED in t.conditionImmunities || Condition.UNCONSCIOUS in t.conditionImmunities
                                        if (!immune && !saveRoll.isSuccess) {
                                            val timed = TimedCondition(
                                                condition = Condition.INCAPACITATED,
                                                remainingTurns = 10,
                                                repeatSaveAbility = Ability.WIS,
                                                saveDc = spellDc,
                                                sourceSpellId = spell.id,
                                                sourceActorId = actor.id,
                                                sleepStage = 1,
                                            )
                                            t = t.copy(
                                                conditions = t.conditions + Condition.INCAPACITATED,
                                                timedConditions = t.timedConditions + timed,
                                            )
                                            tempState = tempState.copy(combatants = handleIncapacitationSideEffects(tempState.combatants + (t.id to t), t.id, events))
                                            concentratedTargets += t.id
                                            events += CombatEvent("${t.name} falls under Sleep and becomes Incapacitated.", roll = saveRoll, glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.MAGIC)
                                        } else {
                                            events += CombatEvent("${t.name} resists Sleep.", roll = saveRoll)
                                        }
                                    }
                                    "slow_debuff" -> {
                                        if (!saveRoll.isSuccess) {
                                            t = t.copy(slowSpellActive = true, slowSaveDc = spellDc, slowTurnsRemaining = 10)
                                            tempState = tempState.copy(combatants = tempState.combatants + (t.id to t))
                                            concentratedTargets += t.id
                                            events += CombatEvent("${t.name} fails the save against Slow (-2 AC and DEX saves, no Reactions, 1 action per turn).", roll = saveRoll, glossaryRefs = spell.glossaryRefs, tone = CombatEventTone.MAGIC)
                                        } else {
                                            events += CombatEvent("${t.name} resists Slow.", roll = saveRoll)
                                        }
                                    }
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }

        if (spell.concentration && !isVampiricTouchRepeat) {
            val actorNow = tempState.combatants.getValue(actor.id)
            if (actorNow.isAlive && !actorNow.isIncapacitated) {
                val trackedTargets = concentratedTargets.distinct().ifEmpty { targets.map { it.id } }
                val withConc = actorNow.copy(
                    concentration = ActiveConcentration(spell.id, trackedTargets, slotLevel = effectiveSlotLevel),
                )
                tempState = tempState.copy(combatants = tempState.combatants + (withConc.id to withConc))
            }
        }

        return ResolutionResult(checkVictoryOrDefeat(tempState), events)
    }

    private fun resolveMoveZone(state: CombatState, cmd: CombatCommand.MoveZone): ResolutionResult {
        val actor = state.combatants.getValue(cmd.actorId)
        if (Condition.GRAPPLED in actor.conditions) {
            return ResolutionResult(state, emptyList(), "${actor.name} is Grappled (Speed 0) and cannot move until escaping.")
        }
        if (actor.economy.steadyAimActive) {
            return ResolutionResult(state, emptyList(), "Cannot move after using Steady Aim this turn.")
        }
        if (!actor.economy.moveAvailable) {
            return ResolutionResult(state, emptyList(), "Movement already used this turn (use Dash to move again).")
        }
        if (TerrainTag.DIFFICULT_TERRAIN in state.terrainTags && !actor.economy.dashingThisTurn && actor.slowed) {
            return ResolutionResult(state, emptyList(), "Difficult Terrain + Slow prevents shifting Zone without Dash.")
        }

        val events = mutableListOf<CombatEvent>()
        var tempState = state
        var updatedActor = actor.copy(economy = actor.economy.copy(moveAvailable = false, movedThisTurn = true))
        tempState = tempState.copy(combatants = tempState.combatants + (updatedActor.id to updatedActor))

        if (actor.faction == Faction.PARTY) {
            if (!cmd.towardEnemy && !actor.economy.disengagedThisTurn) {
                val engagedFoes = tempState.combatants.values.filter {
                    it.faction == Faction.ENEMY &&
                        it.isAlive &&
                        !it.isIncapacitated &&
                        !it.cannotMakeOpportunityAttacks &&
                        it.zone == Zone.ENGAGED &&
                        it.canTakeReaction
                }
                engagedFoes.forEach { foe ->
                    updatedActor = tempState.combatants.getValue(actor.id)
                    val mon = foe.monsterId?.let { pack.monsters[it] }
                    val melee = mon?.actions?.firstOrNull { it.rangeZone == Zone.ENGAGED && it.attackType != "SAVING_THROW" }
                    if (melee != null && updatedActor.isAlive) {
                        val oaRoll = roller.rollD20Test(
                            "${foe.name} Opportunity Attack",
                            D20TestKind.ATTACK_ROLL,
                            melee.toHitBonus,
                            updatedActor.effectiveAc,
                            advantageSources = if (updatedActor.recklessAttackActive) 1 else 0,
                        )
                        tempState = tempState.copy(combatants = tempState.combatants + (foe.id to foe.copy(economy = foe.economy.copy(reactionAvailable = false))))
                        if (oaRoll.isSuccess) {
                            val dmgEff = melee.effects.filterIsInstance<DamageEffect>().firstOrNull()
                            if (dmgEff != null) {
                                val dmg = roller.rollExpression(dmgEff.dice, extraFlatBonus = dmgEff.flatBonus, criticalHit = oaRoll.isCriticalHit)
                                val (ds, de) = applyDamageInState(tempState, updatedActor.id, dmg.total, dmgEff.damageType, "Opportunity Attack", isCriticalHit = oaRoll.isCriticalHit)
                                tempState = ds
                                events += CombatEvent("${foe.name} hits ${actor.name} with an Opportunity Attack for ${dmg.total} ${dmgEff.damageType.displayName()} damage.", roll = oaRoll, damageRoll = dmg, glossaryRefs = listOf("srd:glossary.reaction"), tone = CombatEventTone.THREAT)
                                events += de
                            }
                        } else {
                            events += CombatEvent("${foe.name}'s Opportunity Attack misses ${actor.name}.", roll = oaRoll, glossaryRefs = listOf("srd:glossary.reaction"), tone = CombatEventTone.THREAT)
                        }
                    }
                }
            }
            val shifted = tempState.combatants.mapValues { (_, c) ->
                if (c.faction == Faction.ENEMY && c.isAlive) {
                    if (c.grappledByActorId == actor.id && Condition.GRAPPLED in c.conditions) {
                        c
                    } else {
                        c.copy(zone = if (cmd.towardEnemy) c.zone.moveCloser() else c.zone.moveFarther())
                    }
                } else c
            }
            tempState = tempState.copy(combatants = breakGrapplesOutOfEngaged(shifted))
            events += CombatEvent("${actor.name} shifts ${if (cmd.towardEnemy) "closer toward" else "away from"} the enemy line.", glossaryRefs = listOf("srd:glossary.zones"))
        } else {
            val newZone = if (cmd.towardEnemy) actor.zone.moveCloser() else actor.zone.moveFarther()
            updatedActor = updatedActor.copy(zone = newZone)
            tempState = tempState.copy(combatants = breakGrapplesOutOfEngaged(tempState.combatants + (updatedActor.id to updatedActor)))
            events += CombatEvent("${actor.name} moves to ${newZone.displayName()}.", glossaryRefs = listOf("srd:glossary.zones"))
        }

        return ResolutionResult(checkVictoryOrDefeat(tempState), events)
    }

    private fun resolveStandUp(state: CombatState, actor: Combatant): ResolutionResult {
        if (Condition.PRONE !in actor.conditions) {
            return ResolutionResult(state, emptyList(), "${actor.name} is not Prone.")
        }
        if (Condition.GRAPPLED in actor.conditions) {
            return ResolutionResult(state, emptyList(), "${actor.name} is Grappled (Speed 0) and cannot Stand Up.")
        }
        if (!actor.economy.moveAvailable) {
            return ResolutionResult(state, emptyList(), "No Movement available to Stand Up.")
        }
        val updated = actor.copy(
            conditions = actor.conditions - Condition.PRONE,
            timedConditions = actor.timedConditions.filterNot { it.condition == Condition.PRONE },
            economy = actor.economy.copy(moveAvailable = false, movedThisTurn = true),
        )
        return ResolutionResult(
            state.copy(combatants = state.combatants + (updated.id to updated)),
            listOf(CombatEvent("${actor.name} spends half movement to Stand Up from Prone.")),
        )
    }

    private fun resolveDash(state: CombatState, actor: Combatant): ResolutionResult {
        val isRogueCunning = actor.sheet?.classId == "srd:class.rogue" && actor.sheet.level >= 2
        val updatedEcon = when {
            isRogueCunning && actor.economy.bonusActionsRemaining >= 1 && !isSlowBlocked(actor) ->
                actor.economy.copy(
                    bonusActionsRemaining = actor.economy.bonusActionsRemaining - 1,
                    moveAvailable = true,
                    dashingThisTurn = true,
                    actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
                )
            else -> consumeStandardAction(actor)?.copy(moveAvailable = true, dashingThisTurn = true)
                ?: return ResolutionResult(state, emptyList(), "No Action remaining.")
        }
        val updated = actor.copy(economy = updatedEcon)
        val tag = if (isRogueCunning && updatedEcon.bonusActionsRemaining < actor.economy.bonusActionsRemaining) " (Cunning Action)" else ""
        return ResolutionResult(
            state.copy(combatants = state.combatants + (updated.id to updated)),
            listOf(CombatEvent("${actor.name} takes the Dash action$tag (movement refreshed).")),
        )
    }

    private fun resolveDisengage(state: CombatState, actor: Combatant): ResolutionResult {
        val isRogueCunning = actor.sheet?.classId == "srd:class.rogue" && actor.sheet.level >= 2
        val updatedEcon = when {
            isRogueCunning && actor.economy.bonusActionsRemaining >= 1 && !isSlowBlocked(actor) ->
                actor.economy.copy(
                    bonusActionsRemaining = actor.economy.bonusActionsRemaining - 1,
                    disengagedThisTurn = true,
                    actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
                )
            else -> consumeStandardAction(actor)?.copy(disengagedThisTurn = true)
                ?: return ResolutionResult(state, emptyList(), "No Action or Cunning Action remaining.")
        }
        val updated = actor.copy(economy = updatedEcon)
        val tag = if (isRogueCunning && updatedEcon.bonusActionsRemaining < actor.economy.bonusActionsRemaining) " (Cunning Action)" else ""
        return ResolutionResult(
            state.copy(combatants = state.combatants + (updated.id to updated)),
            listOf(CombatEvent("${actor.name} Disengages safely$tag.")),
        )
    }

    private fun resolveHide(state: CombatState, actor: Combatant): ResolutionResult {
        val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Only character combatants use Hide.")
        val isRogueCunning = sheet.classId == "srd:class.rogue" && sheet.level >= 2
        val updatedEcon = when {
            isRogueCunning && actor.economy.bonusActionsRemaining >= 1 && !isSlowBlocked(actor) ->
                actor.economy.copy(
                    bonusActionsRemaining = actor.economy.bonusActionsRemaining - 1,
                    actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
                )
            else -> consumeStandardAction(actor)
                ?: return ResolutionResult(state, emptyList(), "No Action or Cunning Action remaining.")
        }
        val usedCunning = isRogueCunning && updatedEcon.bonusActionsRemaining < actor.economy.bonusActionsRemaining
        val stealthRoll = roller.rollD20Test(
            label = "${actor.name} Hide (Stealth)",
            kind = D20TestKind.ABILITY_CHECK,
            modifier = sheet.skillBonus(Skill.STEALTH),
            targetNumber = 15,
            exhaustionLevel = sheet.exhaustionLevel,
            halflingLuck = sheet.speciesId == "srd:species.halfling",
        )
        val naturallyStealthy = hasNaturallyStealthyCover(state, actor)
        val nowHidden = actor.hidden || stealthRoll.isSuccess
        val updated = actor.copy(economy = updatedEcon, hidden = nowHidden)
        val stealthyTag = if (naturallyStealthy) " with Naturally Stealthy" else ""
        val note = if (stealthRoll.isSuccess) {
            "${actor.name} hides${if (usedCunning) " (Cunning Action)" else ""}$stealthyTag and becomes Hidden."
        } else {
            "${actor.name} tries to hide${if (usedCunning) " (Cunning Action)" else ""}$stealthyTag but misses Stealth DC 15."
        }
        return ResolutionResult(
            state.copy(combatants = state.combatants + (updated.id to updated)),
            listOf(CombatEvent(note, roll = stealthRoll)),
        )
    }

    private fun resolveSteadyAim(state: CombatState, actor: Combatant): ResolutionResult {
        val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Not a Rogue.")
        if (sheet.classId != "srd:class.rogue" || sheet.level < 3) {
            return ResolutionResult(state, emptyList(), "Steady Aim requires Rogue Level 3+.")
        }
        if (actor.economy.movedThisTurn) {
            return ResolutionResult(state, emptyList(), "Cannot use Steady Aim after moving this turn.")
        }
        if (actor.economy.bonusActionsRemaining < 1 || isSlowBlocked(actor)) {
            return ResolutionResult(state, emptyList(), "No Bonus Action remaining.")
        }
        val updated = actor.copy(
            economy = actor.economy.copy(
                bonusActionsRemaining = actor.economy.bonusActionsRemaining - 1,
                steadyAimActive = true,
                moveAvailable = false,
                actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
            ),
        )
        return ResolutionResult(
            state.copy(combatants = state.combatants + (updated.id to updated)),
            listOf(CombatEvent("${actor.name} uses Steady Aim for Advantage on the next attack (Speed is 0 this turn).")),
        )
    }

    private fun resolveDodge(state: CombatState, actor: Combatant): ResolutionResult {
        val updatedEcon = consumeStandardAction(actor)?.copy(dodgingUntilNextTurn = true)
            ?: return ResolutionResult(state, emptyList(), "No Action remaining.")
        val updated = actor.copy(economy = updatedEcon)
        return ResolutionResult(
            state.copy(combatants = state.combatants + (updated.id to updated)),
            listOf(CombatEvent("${actor.name} takes the Dodge action (incoming attacks have Disadvantage).")),
        )
    }

    private fun resolveChannelDivinity(state: CombatState, cmd: CombatCommand.ChannelDivinity): ResolutionResult {
        if (cmd.mode == ChannelDivinityMode.SACRED_WEAPON) {
            return resolvePaladinSacredWeapon(state, cmd)
        }
        val actor = state.combatants.getValue(cmd.actorId)
        val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Not a Cleric.")
        if (sheet.classId != "srd:class.cleric" || sheet.level < 2) {
            return ResolutionResult(state, emptyList(), "Channel Divinity requires Cleric Level 2+.")
        }
        val uses = sheet.featureUsesRemaining["channel_divinity"] ?: 0
        if (uses <= 0) {
            return ResolutionResult(state, emptyList(), "No Channel Divinity uses remaining.")
        }
        if (actor.economy.actionsRemaining < 1 || isSlowBlocked(actor)) {
            return ResolutionResult(state, emptyList(), "No Action remaining.")
        }

        val updatedEcon = actor.economy.copy(
            actionsRemaining = actor.economy.actionsRemaining - 1,
            actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
        )
        val updatedSheet = sheet.copy(featureUsesRemaining = sheet.featureUsesRemaining + ("channel_divinity" to (uses - 1)))
        var tempState = state.copy(combatants = state.combatants + (actor.id to actor.copy(economy = updatedEcon, sheet = updatedSheet)))
        val events = mutableListOf<CombatEvent>()
        val wisMod = sheet.abilityMod(Ability.WIS)
        val spellDc = sheet.spellSaveDc(pack) ?: 10

        when (cmd.mode) {
            ChannelDivinityMode.DIVINE_SPARK_HEAL -> {
                val target = tempState.combatants[cmd.targetId ?: actor.id]
                    ?: return ResolutionResult(state, emptyList(), "Invalid heal target.")
                if (target.isDead) return ResolutionResult(state, emptyList(), "${target.name} is dead.")
                val healRoll = if (target.beaconOfHopeActive) maxDiceRoll("1d8", wisMod) else roller.rollExpression("1d8", extraFlatBonus = wisMod)
                val newHp = (target.currentHp + healRoll.total).coerceAtMost(target.maxHp)
                val healed = target.copy(
                    currentHp = newHp,
                    conditions = target.conditions - Condition.UNCONSCIOUS,
                    deathSaveSuccesses = 0,
                    deathSaveFailures = 0,
                    isStabilized = false,
                )
                tempState = tempState.copy(combatants = tempState.combatants + (healed.id to healed))
                events += CombatEvent("${actor.name} channels Divine Spark to heal ${target.name} for ${healRoll.total} HP.", damageRoll = healRoll, tone = CombatEventTone.RECOVERY)
            }
            ChannelDivinityMode.DIVINE_SPARK_RADIANT, ChannelDivinityMode.DIVINE_SPARK_NECROTIC -> {
                val target = cmd.targetId?.let { tempState.combatants[it] }
                    ?: return ResolutionResult(state, emptyList(), "Divine Spark damage requires a target.")
                if (!target.isAlive) return ResolutionResult(state, emptyList(), "${target.name} is already defeated.")
                if (!target.zone.withinRange(Zone.NEAR)) {
                    return ResolutionResult(state, emptyList(), "${target.name} is out of Divine Spark range (Near).")
                }
                val dmgType = if (cmd.mode == ChannelDivinityMode.DIVINE_SPARK_RADIANT) DamageType.RADIANT else DamageType.NECROTIC
                val save = rollCombatantSave(target, Ability.CON, spellDc, "${target.name} CON Save vs Divine Spark")
                val dmgRoll = roller.rollExpression("1d8", extraFlatBonus = wisMod)
                val finalDmg = if (save.isSuccess) dmgRoll.total / 2 else dmgRoll.total
                val (ds, de) = applyDamageInState(tempState, target.id, finalDmg, dmgType, "Divine Spark")
                tempState = ds
                events += CombatEvent("${actor.name} channels Divine Spark at ${target.name} (${if (save.isSuccess) "save for half" else "failed save"}) for $finalDmg ${dmgType.displayName()} damage.", roll = save, damageRoll = dmgRoll, tone = CombatEventTone.MAGIC)
                events += de
            }
            ChannelDivinityMode.TURN_UNDEAD -> {
                val undeadTargets = tempState.combatants.values.filter { foe ->
                    foe.faction == Faction.ENEMY &&
                        foe.isAlive &&
                        foe.zone.withinRange(Zone.NEAR) &&
                        foe.monsterId?.let { pack.monsters[it]?.creatureType } == CreatureType.UNDEAD
                }
                events += CombatEvent("${actor.name} presents a holy symbol for Turn Undead (DC $spellDc).", tone = CombatEventTone.MAGIC)
                val searDiceCount = if (sheet.level >= 5) maxOf(1, wisMod) else 0
                val searRoll = if (searDiceCount > 0) roller.rollExpression("${searDiceCount}d8") else null

                undeadTargets.forEach { foe ->
                    val currentFoe = tempState.combatants.getValue(foe.id)
                    val save = rollCombatantSave(currentFoe, Ability.WIS, spellDc, "${currentFoe.name} WIS Save vs Turn Undead", saveAgainstCondition = Condition.FRIGHTENED)
                    if (!save.isSuccess) {
                        val timed = listOf(
                            TimedCondition(Condition.FRIGHTENED, 10, sourceSpellId = "turn_undead", sourceActorId = actor.id),
                            TimedCondition(Condition.INCAPACITATED, 10, sourceSpellId = "turn_undead", sourceActorId = actor.id),
                        )
                        val turned = currentFoe.copy(
                            conditions = currentFoe.conditions + setOf(Condition.FRIGHTENED, Condition.INCAPACITATED) - currentFoe.conditionImmunities,
                            timedConditions = currentFoe.timedConditions + timed,
                            turnedByActorId = actor.id,
                            zone = currentFoe.zone.moveFarther(),
                        )
                        tempState = tempState.copy(combatants = tempState.combatants + (turned.id to turned))
                        events += CombatEvent("${turned.name} fails the save and is Turned to ${turned.zone.displayName()}.", roll = save, tone = CombatEventTone.MAGIC)
                        if (searRoll != null) {
                            val (ds, de) = applyDamageInState(tempState, turned.id, searRoll.total, DamageType.RADIANT, "Sear Undead", breaksTurnUndead = false)
                            tempState = ds
                            events += CombatEvent("Sear Undead burns ${turned.name} for ${searRoll.total} Radiant damage.", damageRoll = searRoll, tone = CombatEventTone.MAGIC)
                            events += de
                        }
                    } else {
                        events += CombatEvent("${currentFoe.name} resists Turn Undead.", roll = save)
                    }
                }
            }
            ChannelDivinityMode.PRESERVE_LIFE -> {
                if (sheet.subclassId != "srd:subclass.life_domain" || sheet.level < 3) {
                    return ResolutionResult(state, emptyList(), "Preserve Life requires Life Domain Level 3+.")
                }
                val bloodiedAllies = tempState.combatants.values
                    .filter { it.faction == Faction.PARTY && it.isAlive && it.isBloodied }
                    .sortedByDescending { it.id == cmd.targetId }
                if (bloodiedAllies.isEmpty()) {
                    return ResolutionResult(state, emptyList(), "No Bloodied allies to heal with Preserve Life.")
                }
                var pool = sheet.level * 5
                bloodiedAllies.forEach { ally ->
                    if (pool <= 0) return@forEach
                    val cap = ally.maxHp / 2
                    val missingToCap = (cap - ally.currentHp).coerceAtLeast(0)
                    val healAmt = minOf(pool, missingToCap)
                    if (healAmt > 0) {
                        pool -= healAmt
                        val healed = ally.copy(currentHp = ally.currentHp + healAmt)
                        tempState = tempState.copy(combatants = tempState.combatants + (healed.id to healed))
                        events += CombatEvent("Preserve Life restores $healAmt HP to ${ally.name} (cap $cap HP).", tone = CombatEventTone.RECOVERY)
                    }
                }
            }
            ChannelDivinityMode.SACRED_WEAPON -> return resolvePaladinSacredWeapon(state, cmd)
        }

        return ResolutionResult(checkVictoryOrDefeat(tempState), events)
    }

    private fun resolveAdrenalineRush(state: CombatState, actor: Combatant): ResolutionResult {
        val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Not an Orc.")
        if (sheet.speciesId != "srd:species.orc") {
            return ResolutionResult(state, emptyList(), "Adrenaline Rush requires Orc species.")
        }
        val uses = sheet.featureUsesRemaining["adrenaline_rush"] ?: 0
        if (uses <= 0) return ResolutionResult(state, emptyList(), "No Adrenaline Rush uses remaining.")
        if (actor.economy.bonusActionsRemaining < 1 || isSlowBlocked(actor)) {
            return ResolutionResult(state, emptyList(), "No Bonus Action remaining.")
        }
        val gainedTemp = sheet.proficiencyBonus
        val updated = actor.copy(
            tempHp = maxOf(actor.tempHp, gainedTemp),
            economy = actor.economy.copy(
                bonusActionsRemaining = actor.economy.bonusActionsRemaining - 1,
                moveAvailable = true,
                dashingThisTurn = true,
                actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
            ),
            sheet = sheet.copy(featureUsesRemaining = sheet.featureUsesRemaining + ("adrenaline_rush" to (uses - 1))),
        )
        return ResolutionResult(
            state.copy(combatants = state.combatants + (updated.id to updated)),
            listOf(CombatEvent("${actor.name} uses Adrenaline Rush to Dash and gain $gainedTemp Temp HP.", tone = CombatEventTone.RECOVERY)),
        )
    }

    private fun resolveRollDeathSave(state: CombatState, actor: Combatant): ResolutionResult {
        val advSources = if (actor.beaconOfHopeActive) 1 else 0
        val roll = roller.rollD20Test(
            label = "${actor.name} Death Saving Throw",
            kind = D20TestKind.SAVING_THROW,
            modifier = 0,
            targetNumber = 10,
            advantageSources = advSources,
            halflingLuck = actor.sheet?.speciesId == "srd:species.halfling",
        )
        val d20 = roll.chosenD20
        val events = mutableListOf<CombatEvent>()

        when {
            d20 == 20 -> {
                val revived = actor.copy(
                    currentHp = 1,
                    deathSaveSuccesses = 0,
                    deathSaveFailures = 0,
                    isStabilized = false,
                    conditions = actor.conditions - Condition.UNCONSCIOUS,
                )
                events += CombatEvent("${actor.name} rolls a natural 20 and rises with 1 HP.", roll = roll, tone = CombatEventTone.RECOVERY)
                return ResolutionResult(state.copy(combatants = state.combatants + (revived.id to revived)), events)
            }
            d20 == 1 -> {
                val failures = (actor.deathSaveFailures + 2).coerceAtMost(3)
                val dead = failures >= 3
                val updated = actor.copy(deathSaveFailures = failures, isDead = dead)
                val msg = if (dead) "${actor.name} rolls a natural 1 (+2 failures, 3/3) and dies." else "${actor.name} rolls a natural 1 (+2 failures, $failures/3)."
                events += CombatEvent(msg, roll = roll, tone = CombatEventTone.COLLAPSE)
                val checked = checkVictoryOrDefeat(state.copy(combatants = state.combatants + (updated.id to updated)))
                if (checked.status != CombatStatus.ACTIVE) return ResolutionResult(checked, events)
                val adv = advanceTurn(checked)
                return ResolutionResult(adv.state, events + adv.events)
            }
            d20 >= 10 -> {
                val successes = (actor.deathSaveSuccesses + 1).coerceAtMost(3)
                val stabilized = successes >= 3
                val updated = if (stabilized) {
                    actor.copy(deathSaveSuccesses = 0, deathSaveFailures = 0, isStabilized = true)
                } else {
                    actor.copy(deathSaveSuccesses = successes)
                }
                val msg = if (stabilized) "${actor.name} stabilizes at 0 HP." else "${actor.name} passes a Death Saving Throw ($successes/3)."
                events += CombatEvent(msg, roll = roll, tone = if (stabilized) CombatEventTone.RECOVERY else CombatEventTone.STANDARD)
                val nextState = state.copy(combatants = state.combatants + (updated.id to updated))
                val adv = advanceTurn(nextState)
                return ResolutionResult(adv.state, events + adv.events)
            }
            else -> {
                val failures = (actor.deathSaveFailures + 1).coerceAtMost(3)
                val dead = failures >= 3
                val updated = actor.copy(deathSaveFailures = failures, isDead = dead)
                val msg = if (dead) "${actor.name} fails a Death Saving Throw (3/3) and dies." else "${actor.name} fails a Death Saving Throw ($failures/3)."
                events += CombatEvent(msg, roll = roll, tone = CombatEventTone.COLLAPSE)
                val checked = checkVictoryOrDefeat(state.copy(combatants = state.combatants + (updated.id to updated)))
                if (checked.status != CombatStatus.ACTIVE) return ResolutionResult(checked, events)
                val adv = advanceTurn(checked)
                return ResolutionResult(adv.state, events + adv.events)
            }
        }
    }

    private fun resolveConsumable(state: CombatState, cmd: CombatCommand.UseConsumable): ResolutionResult {
        val actor = state.combatants.getValue(cmd.actorId)
        val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "No character sheet.")
        val item = pack.consumables[cmd.itemId] ?: return ResolutionResult(state, emptyList(), "Unknown consumable '${cmd.itemId}'.")
        val qty = sheet.inventory[item.id] ?: 0
        if (qty <= 0) return ResolutionResult(state, emptyList(), "No ${item.name} remaining in inventory.")
        if (isSlowBlocked(actor)) return ResolutionResult(state, emptyList(), "Slow prevents taking another action this turn.")

        val econ = when (item.actionType) {
            ActionType.BONUS_ACTION -> {
                if (actor.economy.bonusActionsRemaining < 1) return ResolutionResult(state, emptyList(), "No Bonus Action remaining.")
                actor.economy.copy(
                    bonusActionsRemaining = actor.economy.bonusActionsRemaining - 1,
                    actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
                )
            }
            else -> consumeStandardAction(actor) ?: return ResolutionResult(state, emptyList(), "No Action remaining.")
        }

        val target = state.combatants[cmd.targetId] ?: actor
        if (target.isDead) return ResolutionResult(state, emptyList(), "${target.name} is dead.")

        var updatedTarget = target
        var updatedTerrain = state.terrainTags
        val events = mutableListOf<CombatEvent>()
        item.effects.forEach { eff ->
            when (eff) {
                is HealEffect -> {
                    val roll = if (updatedTarget.beaconOfHopeActive) {
                        maxDiceRoll(eff.dice, eff.flatBonus)
                    } else {
                        roller.rollExpression(eff.dice, extraFlatBonus = eff.flatBonus)
                    }
                    updatedTarget = updatedTarget.copy(
                        currentHp = (updatedTarget.currentHp + roll.total).coerceAtMost(updatedTarget.maxHp),
                        conditions = updatedTarget.conditions - Condition.UNCONSCIOUS,
                        deathSaveSuccesses = 0,
                        deathSaveFailures = 0,
                        isStabilized = false,
                    )
                    events += CombatEvent("${actor.name} uses ${item.name}, restoring ${roll.total} HP.", damageRoll = roll, glossaryRefs = item.glossaryRefs, tone = CombatEventTone.RECOVERY)
                }
                is RuleHookEffect -> {
                    if (eff.hookId == "illuminate_zone") {
                        updatedTerrain = updatedTerrain - TerrainTag.DIM_LIGHT_OR_DARKNESS
                        events += CombatEvent("${actor.name} lights a torch, clearing the darkness.", glossaryRefs = item.glossaryRefs, tone = CombatEventTone.RECOVERY)
                    }
                }
                else -> Unit
            }
        }
        val newSheet = sheet.copy(inventory = sheet.inventory + (item.id to (qty - 1)))
        val updatedActor = (if (updatedTarget.id == actor.id) updatedTarget else actor).copy(economy = econ, sheet = newSheet)
        val map = state.combatants + (updatedTarget.id to updatedTarget) + (updatedActor.id to updatedActor)
        return ResolutionResult(state.copy(combatants = map, terrainTags = updatedTerrain), events)
    }

    private fun resolveSecondWind(state: CombatState, actor: Combatant): ResolutionResult {
        val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Not a Fighter.")
        val uses = sheet.featureUsesRemaining["second_wind"] ?: 0
        if (uses <= 0) return ResolutionResult(state, emptyList(), "No Second Wind uses remaining.")
        if (actor.economy.bonusActionsRemaining < 1 || isSlowBlocked(actor)) {
            return ResolutionResult(state, emptyList(), "No Bonus Action remaining.")
        }

        val heal = if (actor.beaconOfHopeActive) maxDiceRoll("1d10", sheet.level) else roller.rollExpression("1d10", extraFlatBonus = sheet.level)
        val tacticalShift = sheet.classId == "srd:class.fighter" && sheet.level >= 5
        val updated = actor.copy(
            currentHp = (actor.currentHp + heal.total).coerceAtMost(actor.maxHp),
            economy = actor.economy.copy(
                bonusActionsRemaining = actor.economy.bonusActionsRemaining - 1,
                moveAvailable = if (tacticalShift) true else actor.economy.moveAvailable,
                disengagedThisTurn = if (tacticalShift) true else actor.economy.disengagedThisTurn,
                actionOrBonusUsedUnderSlow = actor.economy.actionOrBonusUsedUnderSlow || actor.slowSpellActive,
            ),
            sheet = sheet.copy(featureUsesRemaining = sheet.featureUsesRemaining + ("second_wind" to (uses - 1))),
        )
        val shiftNote = if (tacticalShift) " and moves safely with Tactical Shift." else "."
        return ResolutionResult(
            state.copy(combatants = state.combatants + (updated.id to updated)),
            listOf(CombatEvent("${actor.name} recovers ${heal.total} HP with Second Wind$shiftNote", damageRoll = heal, tone = CombatEventTone.RECOVERY)),
        )
    }

    private fun resolveActionSurge(state: CombatState, actor: Combatant): ResolutionResult {
        val sheet = actor.sheet ?: return ResolutionResult(state, emptyList(), "Not a Fighter.")
        val uses = sheet.featureUsesRemaining["action_surge"] ?: 0
        if (uses <= 0) return ResolutionResult(state, emptyList(), "No Action Surge uses remaining.")
        val updated = actor.copy(
            economy = actor.economy.copy(actionsRemaining = actor.economy.actionsRemaining + 1),
            sheet = sheet.copy(featureUsesRemaining = sheet.featureUsesRemaining + ("action_surge" to (uses - 1))),
        )
        return ResolutionResult(
            state.copy(combatants = state.combatants + (updated.id to updated)),
            listOf(CombatEvent("${actor.name} triggers Action Surge (+1 Action this turn).")),
        )
    }

    fun executeEnemyTurn(state: CombatState): ResolutionResult {
        val enemy = state.activeActor
        if (enemy.faction != Faction.ENEMY || !enemy.isAlive || enemy.isIncapacitated) {
            if (enemy.turnedByActorId != null && enemy.isAlive) {
                val moved = enemy.copy(zone = enemy.zone.moveFarther(), economy = enemy.economy.copy(moveAvailable = false))
                val updatedState = state.copy(combatants = state.combatants + (moved.id to moved))
                val adv = advanceTurn(updatedState)
                return ResolutionResult(adv.state, listOf(CombatEvent("${enemy.name} flees to ${moved.zone.displayName()} (Turned Undead).")) + adv.events)
            }
            return advanceTurn(state)
        }

        val mon = pack.monsters.getValue(enemy.monsterId!!)
        val target = MonsterAiPlanner.selectTarget(state) ?: return ResolutionResult(checkVictoryOrDefeat(state), emptyList())

        val events = mutableListOf<CombatEvent>()
        var curState = state
        var curEnemy = enemy

        if (Condition.PRONE in curEnemy.conditions && curEnemy.economy.moveAvailable && Condition.GRAPPLED !in curEnemy.conditions) {
            curEnemy = curEnemy.copy(
                conditions = curEnemy.conditions - Condition.PRONE,
                timedConditions = curEnemy.timedConditions.filterNot { it.condition == Condition.PRONE },
                economy = curEnemy.economy.copy(moveAvailable = false, movedThisTurn = true),
            )
            curState = curState.copy(combatants = curState.combatants + (curEnemy.id to curEnemy))
            events += CombatEvent("${curEnemy.name} stands up from Prone.")
        }

        val availableActions = mon.actions.filter { it.id !in curEnemy.rechargeUnavailableActions }
        val chosenPlan = MonsterAiPlanner.choosePlan(curState, curEnemy, mon, availableActions, target)

        if (chosenPlan.moveDirection != 0 && curEnemy.economy.moveAvailable && Condition.GRAPPLED !in curEnemy.conditions) {
            val shouldDisengage = chosenPlan.usesNimbleEscapeDisengage
            val newZone = if (chosenPlan.moveDirection < 0) curEnemy.zone.moveCloser() else curEnemy.zone.moveFarther()
            val enteredEngaged = curEnemy.zone != Zone.ENGAGED && newZone == Zone.ENGAGED
            curEnemy = curEnemy.copy(
                zone = newZone,
                economy = curEnemy.economy.copy(
                    moveAvailable = false,
                    movedThisTurn = true,
                    disengagedThisTurn = curEnemy.economy.disengagedThisTurn || shouldDisengage,
                ),
            )
            curState = curState.copy(combatants = curState.combatants + (curEnemy.id to curEnemy))
            val escapeTag = if (shouldDisengage) " (Nimble Escape Disengage)" else ""
            events += CombatEvent("${curEnemy.name} shifts to ${curEnemy.zone.displayName()}$escapeTag.")

            if (enteredEngaged) {
                val (afterAura, auraEvents) = triggerSpiritGuardiansOnEntry(curState, curEnemy.id)
                curState = afterAura
                events += auraEvents
                curEnemy = curState.combatants.getValue(enemy.id)
                if (!curEnemy.isAlive || curEnemy.isIncapacitated) {
                    val checked = checkVictoryOrDefeat(curState)
                    if (checked.status != CombatStatus.ACTIVE) return ResolutionResult(checked, events)
                    val adv = advanceTurn(checked)
                    return ResolutionResult(adv.state, events + adv.events)
                }
            }
        }

        val action = chosenPlan.action?.takeIf { curEnemy.zone.withinRange(it.rangeZone) }
            ?: availableActions.firstOrNull { curEnemy.zone.withinRange(it.rangeZone) }

        if (action != null) {
            if (action.rechargeMin != null) {
                curEnemy = curState.combatants.getValue(curEnemy.id).let {
                    it.copy(rechargeUnavailableActions = it.rechargeUnavailableActions + action.id)
                }
                curState = curState.copy(combatants = curState.combatants + (curEnemy.id to curEnemy))
            }

            if (action.attackType == "SAVING_THROW") {
                val saveTargets = if (action.targetType == "ALL_PARTY_IN_ZONE") {
                    curState.partyMembers.filter { !it.isDead && it.zone.withinRange(action.rangeZone) }
                } else {
                    listOf(curState.combatants.getValue(target.id))
                }
                val saveAb = action.saveAbility ?: Ability.DEX
                val dc = action.saveDc ?: 12
                saveTargets.forEach { st ->
                    val currentSt = curState.combatants.getValue(st.id)
                    val condHint = action.effects.filterIsInstance<ApplyConditionEffect>().firstOrNull()?.condition
                    val save = rollCombatantSave(currentSt, saveAb, dc, "${currentSt.name} $saveAb Save vs ${action.name}", saveAgainstCondition = condHint)
                    action.effects.forEach { eff ->
                        when (eff) {
                            is DamageEffect -> {
                                val dmgRoll = roller.rollExpression(eff.dice, extraFlatBonus = eff.flatBonus)
                                val finalDmg = when {
                                    !save.isSuccess -> dmgRoll.total
                                    eff.halfOnSave -> dmgRoll.total / 2
                                    else -> 0
                                }
                                if (finalDmg > 0) {
                                    val (ds, de) = applyDamageInState(curState, currentSt.id, finalDmg, eff.damageType, action.name)
                                    curState = ds
                                    events += CombatEvent("${curEnemy.name}'s ${action.name} hits ${currentSt.name} (${if (save.isSuccess) "save for half" else "failed save"}) for $finalDmg ${eff.damageType.displayName()} damage.", roll = save, damageRoll = dmgRoll)
                                    events += de
                                } else {
                                    events += CombatEvent("${currentSt.name} avoids ${curEnemy.name}'s ${action.name}.", roll = save)
                                }
                            }
                            is ApplyConditionEffect -> {
                                val latestSt = curState.combatants.getValue(currentSt.id)
                                if (!save.isSuccess && eff.condition !in latestSt.conditionImmunities) {
                                    val timed = TimedCondition(
                                        condition = eff.condition,
                                        remainingTurns = eff.durationTurns,
                                        repeatSaveAbility = eff.repeatSaveAbility ?: saveAb,
                                        saveDc = dc,
                                        sourceActorId = curEnemy.id,
                                    )
                                    val updatedSt = latestSt.copy(
                                        conditions = latestSt.conditions + eff.condition,
                                        timedConditions = latestSt.timedConditions + timed,
                                    )
                                    curState = curState.copy(combatants = curState.combatants + (updatedSt.id to updatedSt))
                                    events += CombatEvent("${updatedSt.name} fails the save against ${action.name} and becomes ${eff.condition.displayName()}.", roll = save)
                                } else {
                                    events += CombatEvent("${latestSt.name} resists ${action.name}.", roll = save)
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            } else {
                val attacks = if (curEnemy.slowSpellActive) 1 else mon.multiattackCount.coerceAtLeast(1)
                return runMonsterAttackSequence(curState, curEnemy.id, action, target.id, attacks, events)
            }
        }

        val checked = checkVictoryOrDefeat(curState)
        if (checked.status != CombatStatus.ACTIVE) return ResolutionResult(checked, events)
        val advanced = advanceTurn(checked)
        return ResolutionResult(advanced.state, events + advanced.events)
    }

    private fun runMonsterAttackSequence(
        initialState: CombatState,
        attackerId: String,
        action: MonsterActionDef,
        initialTargetId: String,
        remainingAttacks: Int,
        events: MutableList<CombatEvent>,
    ): ResolutionResult {
        val (endState, pausedResult) = executeMonsterAttacks(initialState, attackerId, action, initialTargetId, remainingAttacks, events)
        return pausedResult ?: run {
            val checked = checkVictoryOrDefeat(endState)
            if (checked.status != CombatStatus.ACTIVE) return ResolutionResult(checked, events)
            val advanced = advanceTurn(checked)
            ResolutionResult(advanced.state, events + advanced.events)
        }
    }

    private fun executeMonsterAttacks(
        initialState: CombatState,
        attackerId: String,
        action: MonsterActionDef,
        initialTargetId: String,
        attackCount: Int,
        events: MutableList<CombatEvent>,
    ): Pair<CombatState, ResolutionResult?> {
        var curState = initialState
        for (i in 0 until attackCount) {
            var curEnemy = curState.combatants.getValue(attackerId)
            if (!curEnemy.isAlive || curEnemy.isIncapacitated) break
            var curTarget = curState.combatants[initialTargetId]?.takeIf { !it.isDead }
                ?: MonsterAiPlanner.selectTarget(curState)
                ?: break
            if (curTarget.currentHp == 0 && curState.partyMembers.any { it.isAlive }) {
                curTarget = MonsterAiPlanner.selectTarget(curState) ?: break
            }

            val mon = pack.monsters.getValue(curEnemy.monsterId!!)
            val hasPackTactics = (mon.aiArchetype == AiArchetype.PACK_HUNTER || mon.traits.any { it.id == "pack_tactics" }) &&
                curState.enemies.any { it.id != curEnemy.id && it.isAlive && !it.isIncapacitated && it.zone == Zone.ENGAGED }

            var adv = 0
            var disadv = 0
            if (hasPackTactics) adv++
            if (curEnemy.hidden) {
                adv++
                curEnemy = curEnemy.copy(hidden = false)
            }
            if (Condition.PRONE in curTarget.conditions) {
                if (action.rangeZone == Zone.ENGAGED) adv++ else disadv++
            }
            if (Condition.PARALYZED in curTarget.conditions || Condition.RESTRAINED in curTarget.conditions || Condition.STUNNED in curTarget.conditions || Condition.UNCONSCIOUS in curTarget.conditions) {
                adv++
            }
            if (curEnemy.sapped) {
                disadv++
                curEnemy = curEnemy.copy(sapped = false)
            }
            if (Condition.GRAPPLED in curEnemy.conditions && curEnemy.grappledByActorId != null && curEnemy.grappledByActorId != curTarget.id) {
                disadv++
            }
            if (Condition.POISONED in curEnemy.conditions || Condition.BLINDED in curEnemy.conditions || Condition.FRIGHTENED in curEnemy.conditions || Condition.PRONE in curEnemy.conditions) {
                disadv++
            }
            if (curTarget.economy.dodgingUntilNextTurn) disadv++
            if (curTarget.recklessAttackActive) adv++
            curState = curState.copy(combatants = curState.combatants + (curEnemy.id to curEnemy))

            val atkRoll = roller.rollD20Test(
                label = "${curEnemy.name} ${action.name}",
                kind = D20TestKind.ATTACK_ROLL,
                modifier = action.toHitBonus,
                targetNumber = curTarget.effectiveAc,
                advantageSources = adv,
                disadvantageSources = disadv,
                bonusDiceExpr = if (curEnemy.baned) "-1d4" else null,
            )

            if (!atkRoll.isSuccess) {
                events += CombatEvent("${curEnemy.name}'s ${action.name} misses ${curTarget.name}.", roll = atkRoll)
                continue
            }

            val isCrit = atkRoll.isCriticalHit ||
                ((Condition.PARALYZED in curTarget.conditions || Condition.UNCONSCIOUS in curTarget.conditions) && curEnemy.zone == Zone.ENGAGED)

            val chunks = mutableListOf<PendingDamageChunk>()
            var primaryRoll: DiceRollResult? = null
            action.effects.filterIsInstance<DamageEffect>().forEach { dmgEff ->
                val roll = roller.rollExpression(dmgEff.dice, extraFlatBonus = dmgEff.flatBonus, criticalHit = isCrit)
                if (primaryRoll == null) primaryRoll = roll
                var totalChunk = roll.total
                if (atkRoll.advantageState == AdvantageState.ADVANTAGE && dmgEff.bonusDiceIfAdvantage != null) {
                    totalChunk += roller.rollExpression(dmgEff.bonusDiceIfAdvantage, criticalHit = isCrit).total
                }
                chunks += PendingDamageChunk(totalChunk, dmgEff.damageType)
            }
            val onHitConditions = action.effects.filterIsInstance<ApplyConditionEffect>()
            val remainingAfter = attackCount - 1 - i
            val resumeCtx = if (remainingAfter > 0) {
                MultiattackResumeContext(curEnemy.id, action.id, curTarget.id, remainingAfter)
            } else null

            val primaryChunk = chunks.firstOrNull()
            val extraChunks = if (chunks.size > 1) chunks.drop(1) else emptyList()

            if (primaryChunk != null) {
                val canShield = curTarget.canTakeReaction &&
                    !atkRoll.isCriticalHit &&
                    curTarget.sheet != null &&
                    "srd:spell.shield" in curTarget.sheet.preparedSpellIds &&
                    (curTarget.sheet.spellSlotsRemaining[1] ?: 0) > 0 &&
                    atkRoll.total < curTarget.effectiveAc + 5

                if (canShield) {
                    val prompt = InterruptPrompt.ShieldReactionPrompt(
                        defenderId = curTarget.id,
                        attackerId = curEnemy.id,
                        incomingAttackTotal = atkRoll.total,
                        currentAc = curTarget.effectiveAc,
                        pendingDamage = primaryChunk.amount,
                        damageType = primaryChunk.damageType,
                        attackName = action.name,
                        extraDamageChunks = extraChunks,
                        onHitConditions = onHitConditions,
                        resumeContext = resumeCtx,
                    )
                    events += CombatEvent("${curEnemy.name}'s ${action.name} (${atkRoll.total} vs AC ${curTarget.effectiveAc}) hits ${curTarget.name}. Cast Shield?", roll = atkRoll, glossaryRefs = listOf("srd:glossary.reaction"), tone = CombatEventTone.THREAT)
                    return curState to ResolutionResult(curState.copy(pendingPrompt = prompt), events)
                }

                val canUncannyDodge = curTarget.canTakeReaction &&
                    curTarget.sheet != null &&
                    curTarget.sheet.classId == "srd:class.rogue" &&
                    curTarget.sheet.level >= 5

                if (canUncannyDodge) {
                    val prompt = InterruptPrompt.UncannyDodgePrompt(
                        defenderId = curTarget.id,
                        attackerId = curEnemy.id,
                        incomingDamage = primaryChunk.amount,
                        damageType = primaryChunk.damageType,
                        attackName = action.name,
                        extraDamageChunks = extraChunks,
                        onHitConditions = onHitConditions,
                        resumeContext = resumeCtx,
                    )
                    events += CombatEvent("${curEnemy.name}'s ${action.name} hits ${curTarget.name} for ${chunks.sumOf { it.amount }} damage. Use Uncanny Dodge?", roll = atkRoll, glossaryRefs = listOf("srd:glossary.reaction"), tone = CombatEventTone.THREAT)
                    return curState to ResolutionResult(curState.copy(pendingPrompt = prompt), events)
                }

                val hasPhysicalDamage = chunks.any { it.damageType in setOf(DamageType.BLUDGEONING, DamageType.PIERCING, DamageType.SLASHING) }
                val canDeflectAttacks = curTarget.canTakeReaction &&
                    curTarget.sheet != null &&
                    curTarget.sheet.classId == "srd:class.monk" &&
                    curTarget.sheet.level >= 3 &&
                    hasPhysicalDamage

                if (canDeflectAttacks) {
                    val isRanged = action.attackType.contains("RANGED", ignoreCase = true) || action.rangeZone != Zone.ENGAGED
                    val prompt = InterruptPrompt.DeflectAttacksPrompt(
                        defenderId = curTarget.id,
                        attackerId = curEnemy.id,
                        incomingDamage = primaryChunk.amount,
                        damageType = primaryChunk.damageType,
                        attackName = action.name,
                        isRangedAttack = isRanged,
                        canRedirectWithFocus = curTarget.sheet.focusPointsRemaining >= 1,
                        extraDamageChunks = extraChunks,
                        onHitConditions = onHitConditions,
                        resumeContext = resumeCtx,
                    )
                    events += CombatEvent("${curEnemy.name}'s ${action.name} hits ${curTarget.name} for ${chunks.sumOf { it.amount }} damage. Use Deflect Attacks?", roll = atkRoll, glossaryRefs = listOf("srd:glossary.reaction"), tone = CombatEventTone.THREAT)
                    return curState to ResolutionResult(curState.copy(pendingPrompt = prompt), events)
                }

                val cuttingBard = findCuttingWordsBard(curState, curEnemy.id)
                if (cuttingBard != null && curTarget.faction == Faction.PARTY) {
                    val prompt = InterruptPrompt.CuttingWordsPrompt(
                        bardId = cuttingBard.id,
                        defenderId = curTarget.id,
                        attackerId = curEnemy.id,
                        incomingAttackTotal = atkRoll.total,
                        currentAc = curTarget.effectiveAc,
                        pendingDamage = primaryChunk.amount,
                        damageType = primaryChunk.damageType,
                        attackName = action.name,
                        extraDamageChunks = extraChunks,
                        onHitConditions = onHitConditions,
                        resumeContext = resumeCtx,
                    )
                    events += CombatEvent(
                        narrative = "${curEnemy.name}'s ${action.name} (${atkRoll.total} vs AC ${curTarget.effectiveAc}) hits ${curTarget.name}. Use Cutting Words?",
                        roll = atkRoll,
                        glossaryRefs = listOf("srd:glossary.reaction"),
                        tone = CombatEventTone.THREAT,
                    )
                    return curState to ResolutionResult(curState.copy(pendingPrompt = prompt), events)
                }

                val canStonesEndurance = curTarget.canTakeReaction &&
                    curTarget.sheet != null &&
                    curTarget.sheet.speciesId == "srd:species.goliath" &&
                    SpeciesRules.giantAncestryBoon(curTarget.sheet.speciesLineageId) == GiantAncestryBoon.STONES_ENDURANCE &&
                    curTarget.sheet.speciesTraitUsesRemaining > 0

                if (canStonesEndurance) {
                    val prompt = InterruptPrompt.StonesEndurancePrompt(
                        defenderId = curTarget.id,
                        attackerId = curEnemy.id,
                        incomingDamage = primaryChunk.amount,
                        damageType = primaryChunk.damageType,
                        attackName = action.name,
                        extraDamageChunks = extraChunks,
                        onHitConditions = onHitConditions,
                        resumeContext = resumeCtx,
                    )
                    events += CombatEvent("${curEnemy.name}'s ${action.name} hits ${curTarget.name} for ${chunks.sumOf { it.amount }} damage. Use Stone's Endurance?", roll = atkRoll, glossaryRefs = listOf("srd:glossary.reaction"), tone = CombatEventTone.THREAT)
                    return curState to ResolutionResult(curState.copy(pendingPrompt = prompt), events)
                }
            }

            val totalRaw = chunks.sumOf { it.amount }
            val summaryType = primaryChunk?.damageType ?: DamageType.BLUDGEONING
            val beforeHp = curState.combatants.getValue(curTarget.id).currentHp
            events += CombatEvent(
                narrative = "${curEnemy.name} ${if (isCrit) "lands a Critical Hit on" else "hits"} ${curTarget.name} with ${action.name} for $totalRaw ${summaryType.displayName()} damage.",
                roll = atkRoll,
                damageRoll = primaryRoll,
                tone = if (isCrit) CombatEventTone.CRIT_MOMENT else CombatEventTone.STANDARD,
            )
            chunks.forEach { chunk ->
                val (ds, de) = applyDamageInState(curState, curTarget.id, chunk.amount, chunk.damageType, action.name, isCriticalHit = isCrit)
                curState = ds
                events += de
            }
            curState = applyMonsterOnHitConditions(curState, curTarget.id, onHitConditions, action.name, curEnemy.id, events)

            val actualDamageTaken = (beforeHp - curState.combatants.getValue(curTarget.id).currentHp).coerceAtLeast(0)
            if (actualDamageTaken > 0) {
                val reactionPrompt = tryPostDamageReactionPrompt(curState, curTarget.id, curEnemy.id, actualDamageTaken, action.name, resumeCtx, events)
                if (reactionPrompt != null) return curState to reactionPrompt
            }
        }
        return curState to null
    }

    private fun resolveShieldReaction(state: CombatState, cmd: CombatCommand.RespondShieldReaction): ResolutionResult {
        val prompt = state.pendingPrompt as? InterruptPrompt.ShieldReactionPrompt
            ?: return ResolutionResult(state, emptyList(), "No Shield Reaction prompt pending.")
        val defender = state.combatants.getValue(prompt.defenderId)
        val events = mutableListOf<CombatEvent>()
        var curState = state.copy(pendingPrompt = null)

        if (cmd.castShield) {
            val sheet = defender.sheet!!
            val newSlots = sheet.spellSlotsRemaining + (1 to ((sheet.spellSlotsRemaining[1] ?: 1) - 1))
            val updatedDefender = defender.copy(
                shieldAcBonus = 5,
                economy = defender.economy.copy(reactionAvailable = false),
                sheet = sheet.copy(spellSlotsRemaining = newSlots),
            )
            curState = curState.copy(combatants = curState.combatants + (updatedDefender.id to updatedDefender))
            events += CombatEvent("${defender.name} casts Shield (+5 AC to ${updatedDefender.effectiveAc}), deflecting ${prompt.attackName} (${prompt.incomingAttackTotal}).", glossaryRefs = listOf("srd:glossary.reaction"), tone = CombatEventTone.MAGIC)
        } else {
            val beforeHp = curState.combatants.getValue(defender.id).currentHp
            events += CombatEvent("${defender.name} declines Shield and takes ${prompt.pendingDamage} ${prompt.damageType.displayName()} damage from ${prompt.attackName}.")
            val (ds, de) = applyDamageInState(curState, defender.id, prompt.pendingDamage, prompt.damageType, prompt.attackName)
            curState = ds
            events += de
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

        return finishInterruptAndResumeMultiattack(curState, prompt.resumeContext, events)
    }

    private fun resolveUncannyDodge(state: CombatState, cmd: CombatCommand.RespondUncannyDodge): ResolutionResult {
        val prompt = state.pendingPrompt as? InterruptPrompt.UncannyDodgePrompt
            ?: return ResolutionResult(state, emptyList(), "No Uncanny Dodge prompt pending.")
        val defender = state.combatants.getValue(prompt.defenderId)
        val events = mutableListOf<CombatEvent>()
        var curState = state.copy(pendingPrompt = null)

        val chunks = listOf(PendingDamageChunk(prompt.incomingDamage, prompt.damageType)) + prompt.extraDamageChunks
        if (cmd.useUncannyDodge) {
            val spent = defender.copy(economy = defender.economy.copy(reactionAvailable = false))
            curState = curState.copy(combatants = curState.combatants + (spent.id to spent))
            val totalHalved = chunks.sumOf { it.amount / 2 }
            events += CombatEvent("${defender.name} uses Uncanny Dodge (Reaction), halving damage from ${prompt.attackName} to $totalHalved.", glossaryRefs = listOf("srd:glossary.reaction"), tone = CombatEventTone.RECOVERY)
            chunks.forEach { chunk ->
                val (ds, de) = applyDamageInState(curState, defender.id, chunk.amount / 2, chunk.damageType, prompt.attackName)
                curState = ds
                events += de
            }
        } else {
            val beforeHp = curState.combatants.getValue(defender.id).currentHp
            events += CombatEvent("${defender.name} declines Uncanny Dodge and takes ${chunks.sumOf { it.amount }} damage from ${prompt.attackName}.")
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
            return finishInterruptAndResumeMultiattack(curState, prompt.resumeContext, events)
        }
        curState = applyMonsterOnHitConditions(curState, defender.id, prompt.onHitConditions, prompt.attackName, prompt.attackerId, events)
        return finishInterruptAndResumeMultiattack(curState, prompt.resumeContext, events)
    }

    internal fun finishInterruptAndResumeMultiattack(
        state: CombatState,
        resumeContext: MultiattackResumeContext?,
        events: MutableList<CombatEvent>,
    ): ResolutionResult {
        var curState = checkVictoryOrDefeat(state)
        if (curState.status != CombatStatus.ACTIVE) return ResolutionResult(curState, events)

        if (resumeContext != null && resumeContext.remainingAttacksAfterThis > 0) {
            val attacker = curState.combatants[resumeContext.attackerId]
            val mon = attacker?.monsterId?.let { pack.monsters[it] }
            val action = mon?.actions?.find { it.id == resumeContext.actionId }
            if (attacker != null && attacker.isAlive && !attacker.isIncapacitated && action != null) {
                val (afterRest, paused) = executeMonsterAttacks(
                    curState,
                    attacker.id,
                    action,
                    resumeContext.targetId,
                    resumeContext.remainingAttacksAfterThis,
                    events,
                )
                if (paused != null) return paused
                curState = checkVictoryOrDefeat(afterRest)
                if (curState.status != CombatStatus.ACTIVE) return ResolutionResult(curState, events)
            }
        }

        val advanced = advanceTurn(curState)
        return ResolutionResult(advanced.state, events + advanced.events)
    }

    private fun resolveHeroicInspiration(state: CombatState, cmd: CombatCommand.RespondHeroicInspiration): ResolutionResult {
        val prompt = state.pendingPrompt as? InterruptPrompt.HeroicInspirationPrompt
            ?: return ResolutionResult(state, emptyList(), "No Heroic Inspiration prompt pending.")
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
                events += CombatEvent("${actor.name} keeps Heroic Inspiration; Graze still deals $abilityMod ${weapon.damageType.displayName()} damage.", glossaryRefs = listOf("srd:glossary.mastery_graze"))
                events += de
            } else {
                events += CombatEvent("${actor.name} saves Heroic Inspiration. The attack misses.")
            }
            return ResolutionResult(checkVictoryOrDefeat(nextState), events)
        }

        val critThreshold = if (sheet.subclassId == "srd:subclass.champion" && sheet.level >= 3) 19 else 20
        val reroll = roller.rerollD20WithHeroicInspiration(prompt.previousRoll, critThreshold = critThreshold)
        val updatedActor = actor.copy(sheet = sheet.copy(heroicInspiration = false))
        nextState = nextState.copy(combatants = nextState.combatants + (updatedActor.id to updatedActor))

        if (!reroll.isSuccess) {
            if (masteryActive && weapon.mastery == WeaponMastery.GRAZE && abilityMod > 0) {
                val (ds, de) = applyDamageInState(nextState, target.id, abilityMod, weapon.damageType, "Graze (${weapon.name})")
                nextState = ds
                events += CombatEvent("${actor.name} spends Heroic Inspiration and still misses, but Graze deals $abilityMod ${weapon.damageType.displayName()} damage.", roll = reroll, glossaryRefs = listOf("srd:glossary.heroic_inspiration", "srd:glossary.mastery_graze"))
                events += de
            } else {
                events += CombatEvent("${actor.name} spends Heroic Inspiration; the reroll (${reroll.total}) misses ${target.name}.", roll = reroll, glossaryRefs = listOf("srd:glossary.heroic_inspiration"))
            }
            return ResolutionResult(checkVictoryOrDefeat(nextState), events)
        }

        events += CombatEvent("${actor.name} spends Heroic Inspiration and turns a miss into a hit.", roll = reroll, glossaryRefs = listOf("srd:glossary.heroic_inspiration"), tone = CombatEventTone.CRIT_MOMENT)
        return applyWeaponHitResolution(
            state = nextState,
            actorId = updatedActor.id,
            targetId = target.id,
            weapon = weapon,
            atkRoll = reroll,
            isOffhandNick = prompt.isOffhandNick,
            cunningStrike = prompt.cunningStrike,
            cleaveSecondTargetId = prompt.cleaveSecondTargetId,
            priorEvents = events,
        )
    }

    fun executeAllyTurn(state: CombatState): ResolutionResult {
        if (state.status != CombatStatus.ACTIVE || state.pendingPrompt != null) {
            return ResolutionResult(state, emptyList(), "Cannot run Auto-Ally turn right now.")
        }
        val startActor = state.activeActor
        if (startActor.faction != Faction.PARTY || !startActor.autoAlly) {
            return ResolutionResult(state, emptyList(), "Active actor is not an Auto-Ally companion.")
        }

        if (startActor.isDying) {
            return execute(state, CombatCommand.RollDeathSave(startActor.id))
        }
        if (startActor.isIncapacitated || !startActor.isAlive) {
            return execute(state, CombatCommand.EndTurn(startActor.id))
        }

        var curState = state
        val events = mutableListOf<CombatEvent>()
        val actorId = startActor.id

        for (step in 0 until 12) {
            if (curState.status != CombatStatus.ACTIVE) break
            if (curState.pendingPrompt is InterruptPrompt.HeroicInspirationPrompt) {
                val insp = execute(curState, CombatCommand.RespondHeroicInspiration(actorId, useInspiration = true))
                curState = insp.state
                events += insp.events
                continue
            }
            if (curState.pendingPrompt is InterruptPrompt.DivineSmitePrompt) {
                val sp = curState.pendingPrompt as InterruptPrompt.DivineSmitePrompt
                val target = curState.combatants[sp.targetId]
                val smiteCmd = when {
                    sp.hasFreeCast -> CombatCommand.RespondDivineSmite(actorId, useSmite = true, slotLevel = 0)
                    sp.availableSlotLevels.isNotEmpty() && target != null && (sp.targetIsFiendOrUndead || target.currentHp > 15) ->
                        CombatCommand.RespondDivineSmite(actorId, useSmite = true, slotLevel = sp.availableSlotLevels.first())
                    else -> CombatCommand.RespondDivineSmite(actorId, useSmite = false)
                }
                val smiteRes = execute(curState, smiteCmd)
                curState = smiteRes.state
                events += smiteRes.events
                continue
            }
            if (curState.pendingPrompt is InterruptPrompt.StunningStrikePrompt) {
                val ssp = curState.pendingPrompt as InterruptPrompt.StunningStrikePrompt
                val target = curState.combatants[ssp.targetId]
                val useStun = (curState.combatants[actorId]?.sheet?.focusPointsRemaining ?: 0) >= 1 &&
                    target != null && Condition.STUNNED !in target.conditions
                val stunRes = execute(curState, CombatCommand.RespondStunningStrike(actorId, useStunningStrike = useStun))
                curState = stunRes.state
                events += stunRes.events
                continue
            }
            if (curState.pendingPrompt is InterruptPrompt.BardicInspirationPrompt) {
                val bip = curState.pendingPrompt as InterruptPrompt.BardicInspirationPrompt
                val biRes = execute(curState, CombatCommand.RespondBardicInspiration(bip.actorId, useInspiration = true))
                curState = biRes.state
                events += biRes.events
                continue
            }
            if (curState.pendingPrompt is InterruptPrompt.CuttingWordsPrompt) {
                val cwp = curState.pendingPrompt as InterruptPrompt.CuttingWordsPrompt
                val cwRes = execute(curState, CombatCommand.RespondCuttingWords(cwp.bardId, useCuttingWords = true))
                curState = cwRes.state
                events += cwRes.events
                continue
            }
            if (curState.pendingPrompt != null) break
            if (curState.activeActorId != actorId) break
            val actor = curState.activeActor
            if (!actor.isAlive || actor.isIncapacitated) break

            val cmd = AllyAiPlanner.pickCommand(curState, actor, pack, ::isSlowBlocked) ?: break
            val res = execute(curState, cmd)
            if (res.rejectedReason != null) break
            curState = res.state
            events += res.events
        }

        if (curState.status == CombatStatus.ACTIVE && curState.pendingPrompt == null && curState.activeActorId == actorId) {
            val endRes = execute(curState, CombatCommand.EndTurn(actorId))
            curState = endRes.state
            events += endRes.events
        }
        return ResolutionResult(curState, events)
    }

    private fun advanceTurn(state: CombatState): ResolutionResult {
        val events = mutableListOf<CombatEvent>()
        var workingState = processEndOfTurnEffects(state, state.activeActorId, events)
        workingState = checkVictoryOrDefeat(workingState)
        if (workingState.status != CombatStatus.ACTIVE) {
            return ResolutionResult(workingState, events)
        }

        var nextIndex = workingState.turnIndex
        var nextRound = workingState.round
        val deathSavesActive = isDeathSavesActive(workingState)

        repeat(workingState.turnOrder.size) {
            nextIndex++
            if (nextIndex >= workingState.turnOrder.size) {
                nextIndex = 0
                nextRound++
            }
            val candidateId = workingState.turnOrder[nextIndex]
            var candidate = workingState.combatants.getValue(candidateId)
            val eligibleForTurn = candidate.isAlive || (deathSavesActive && candidate.isDying)
            if (!eligibleForTurn) return@repeat

            candidate = processStartOfTurnForCombatant(candidate, events)
            candidate = handleWaveBStartOfTurn(workingState, candidate, events)
            workingState = workingState.copy(combatants = workingState.combatants + (candidate.id to candidate))
            workingState = clearMonkTurnEffects(workingState, candidate.id, events)
            candidate = workingState.combatants.getValue(candidateId)

            if (candidate.faction == Faction.ENEMY && candidate.isAlive && candidate.zone == Zone.ENGAGED) {
                val (afterAura, auraEvents) = triggerSpiritGuardiansOnEntry(workingState, candidate.id)
                workingState = afterAura
                events += auraEvents
                candidate = workingState.combatants.getValue(candidateId)
                if (!candidate.isAlive) {
                    workingState = checkVictoryOrDefeat(workingState)
                    if (workingState.status != CombatStatus.ACTIVE) {
                        return ResolutionResult(workingState, events)
                    }
                    return@repeat
                }
            }

            events += CombatEvent("Round $nextRound · ${candidate.name}", tone = CombatEventTone.ROUND_DIVIDER)
            return ResolutionResult(
                workingState.copy(round = nextRound, turnIndex = nextIndex),
                events,
            )
        }
        return ResolutionResult(checkVictoryOrDefeat(workingState), events)
    }

    private fun processEndOfTurnEffects(
        state: CombatState,
        actorId: String,
        events: MutableList<CombatEvent>,
    ): CombatState {
        var cur = state.combatants[actorId] ?: return state
        if (cur.isDead) return state

        val remainingTimed = mutableListOf<TimedCondition>()
        cur.timedConditions.forEach { tc ->
            var keep = true
            var updatedTc = tc
            if (tc.sleepStage == 1 && tc.saveDc != null) {
                val save = rollCombatantSave(cur, Ability.WIS, tc.saveDc, "${cur.name} Sleep Repeat WIS Save")
                if (save.isSuccess) {
                    keep = false
                    events += CombatEvent("${cur.name} shakes off Sleep.", roll = save)
                } else {
                    updatedTc = tc.copy(condition = Condition.UNCONSCIOUS, sleepStage = 2, repeatSaveAbility = null)
                    events += CombatEvent("${cur.name} falls Unconscious from Sleep.", roll = save, tone = CombatEventTone.COLLAPSE)
                }
            } else if (tc.repeatSaveAbility != null && tc.saveDc != null) {
                val save = rollCombatantSave(
                    cur,
                    tc.repeatSaveAbility,
                    tc.saveDc,
                    "${cur.name} ${tc.repeatSaveAbility} Save vs ${tc.condition}",
                    saveAgainstCondition = tc.condition,
                )
                if (save.isSuccess) {
                    keep = false
                    events += CombatEvent("${cur.name} saves and shakes off ${tc.condition.displayName()}.", roll = save)
                }
            }
            if (keep) {
                val nextTurns = updatedTc.remainingTurns - 1
                if (nextTurns > 0) {
                    remainingTimed += updatedTc.copy(remainingTurns = nextTurns)
                } else {
                    events += CombatEvent("${cur.name}'s ${updatedTc.condition.displayName()} expires.")
                }
            }
        }

        val activeConditionSet = remainingTimed.map { it.condition }.toSet()
        val expiredConditions = cur.timedConditions.map { it.condition }.toSet() - activeConditionSet
        var updatedConditions = (cur.conditions - expiredConditions) + activeConditionSet
        if (cur.currentHp == 0) updatedConditions = updatedConditions + Condition.UNCONSCIOUS
        cur = cur.copy(conditions = updatedConditions, timedConditions = remainingTimed)

        if (cur.slowSpellActive && cur.slowSaveDc != null) {
            val save = rollCombatantSave(cur, Ability.WIS, cur.slowSaveDc!!, "${cur.name} WIS Save vs Slow")
            if (save.isSuccess || cur.slowTurnsRemaining <= 1) {
                cur = cur.copy(slowSpellActive = false, slowSaveDc = null, slowTurnsRemaining = 0)
                events += CombatEvent("${cur.name} shakes off Slow.", roll = save)
            } else {
                cur = cur.copy(slowTurnsRemaining = cur.slowTurnsRemaining - 1)
            }
        }

        cur = handleEndOfTurnRage(cur, events)
        cur = handleWaveBEndOfTurn(cur, events)

        return state.copy(combatants = state.combatants + (cur.id to cur))
    }

    private fun processStartOfTurnForCombatant(
        candidate: Combatant,
        events: MutableList<CombatEvent>,
    ): Combatant {
        var updated = candidate.copy(
            economy = TurnEconomy(hasteActionAvailable = candidate.hasted),
            shieldAcBonus = 0,
            slowed = false,
            recklessAttackActive = false,
            cannotMakeOpportunityAttacks = false,
            rageJustEnteredThisTurn = false,
            rageExtendedThisTurn = false,
        )

        val mon = updated.monsterId?.let { pack.monsters[it] }
        if (mon != null) {
            val regenTrait = mon.traits.find { it.id == "regeneration" }
            if (regenTrait != null && updated.currentHp > 0) {
                if (!updated.regenerationBlockedUntilNextTurn && updated.currentHp < updated.maxHp) {
                    val amt = regenTrait.params["amount"]?.toIntOrNull() ?: 10
                    val newHp = (updated.currentHp + amt).coerceAtMost(updated.maxHp)
                    updated = updated.copy(currentHp = newHp)
                    events += CombatEvent("${updated.name} Regenerates ${newHp - candidate.currentHp} HP ($newHp/${updated.maxHp}).")
                }
                updated = updated.copy(regenerationBlockedUntilNextTurn = false)
            }

            if (updated.rechargeUnavailableActions.isNotEmpty()) {
                val stillUnavailable = mutableSetOf<String>()
                updated.rechargeUnavailableActions.forEach { actionId ->
                    val act = mon.actions.find { it.id == actionId }
                    val minRoll = act?.rechargeMin
                    if (minRoll != null) {
                        val d6 = roller.rollDie(6)
                        if (d6 >= minRoll) {
                            events += CombatEvent("${updated.name}'s ${act.name} recharges (rolled $d6 vs $minRoll+).")
                        } else {
                            stillUnavailable += actionId
                        }
                    }
                }
                updated = updated.copy(rechargeUnavailableActions = stillUnavailable)
            }
        }
        return updated
    }

    private fun triggerSpiritGuardiansOnEntry(
        state: CombatState,
        enemyId: String,
    ): Pair<CombatState, List<CombatEvent>> {
        var curState = state
        val events = mutableListOf<CombatEvent>()
        val clerics = curState.partyMembers.filter { it.isAlive && !it.isIncapacitated && it.spiritGuardiansActive }
        clerics.forEach { cleric ->
            val foe = curState.combatants.getValue(enemyId)
            if (!foe.isAlive) return@forEach
            val (after, tickEvents) = applySpiritGuardiansTick(curState, cleric, foe.id)
            curState = after
            events += tickEvents
        }
        return curState to events
    }

    private fun applySpiritGuardiansTick(
        state: CombatState,
        caster: Combatant,
        targetId: String,
    ): Pair<CombatState, List<CombatEvent>> {
        val target = state.combatants.getValue(targetId)
        val dc = caster.sheet?.spellSaveDc(pack) ?: 13
        val diceCount = 3 + (caster.spiritGuardiansSlotLevel - 3).coerceAtLeast(0)
        val save = rollCombatantSave(target, Ability.WIS, dc, "${target.name} WIS Save vs Spirit Guardians")
        val dmgRoll = roller.rollExpression("${diceCount}d8")
        val finalDmg = if (save.isSuccess) dmgRoll.total / 2 else dmgRoll.total
        val (ds, de) = applyDamageInState(state, target.id, finalDmg, DamageType.RADIANT, "Spirit Guardians")
        val ev = CombatEvent("${target.name} ${if (save.isSuccess) "saves for half" else "fails the save"} against Spirit Guardians ($finalDmg Radiant).", roll = save, damageRoll = dmgRoll, tone = CombatEventTone.MAGIC)
        return ds to (listOf(ev) + de)
    }

    internal fun applyDamageInState(
        state: CombatState,
        targetId: String,
        rawAmount: Int,
        damageType: DamageType,
        sourceName: String,
        isCriticalHit: Boolean = false,
        breaksTurnUndead: Boolean = true,
    ): Pair<CombatState, List<CombatEvent>> {
        val target = state.combatants.getValue(targetId)
        val events = mutableListOf<CombatEvent>()
        val deathSavesActive = isDeathSavesActive(state)

        val adjusted = SrdMath.applyDamageModifiers(
            rawAmount = rawAmount,
            damageType = damageType,
            resistances = target.effectiveResistances,
            vulnerabilities = target.damageVulnerabilities,
            immunities = target.damageImmunities,
        )

        if (target.faction == Faction.PARTY && target.currentHp == 0 && !target.isDead && deathSavesActive) {
            if (adjusted >= target.maxHp) {
                val deadTarget = target.copy(deathSaveFailures = 3, isDead = true, isStabilized = false)
                events += CombatEvent("${target.name} takes massive damage ($adjusted) at 0 HP and dies.", tone = CombatEventTone.COLLAPSE)
                return state.copy(combatants = state.combatants + (target.id to deadTarget)) to events
            } else if (adjusted > 0) {
                val added = if (isCriticalHit) 2 else 1
                val newFailures = (target.deathSaveFailures + added).coerceAtMost(3)
                val nowDead = newFailures >= 3
                val updated = target.copy(
                    deathSaveFailures = newFailures,
                    isStabilized = false,
                    isDead = nowDead,
                )
                val msg = if (nowDead) {
                    "${target.name} takes damage at 0 HP (+$added failures, 3/3) and dies."
                } else {
                    "${target.name} takes damage at 0 HP (+$added failures, $newFailures/3)."
                }
                events += CombatEvent(msg, tone = CombatEventTone.COLLAPSE)
                return state.copy(combatants = state.combatants + (target.id to updated)) to events
            }
            return state to events
        }

        val absorbed = minOf(target.tempHp, adjusted)
        val afterTemp = (adjusted - absorbed).coerceAtLeast(0)
        val hpLoss = afterTemp.coerceAtLeast(0)
        var newHp = (target.currentHp - hpLoss).coerceAtLeast(0)
        val excessDamage = (afterTemp - target.currentHp).coerceAtLeast(0)
        val killedOutright = target.faction == Faction.PARTY && deathSavesActive && newHp == 0 && excessDamage >= target.maxHp
        var updatedSheet = target.sheet

        if (newHp == 0 && !killedOutright && updatedSheet != null && updatedSheet.speciesId == "srd:species.orc") {
            val uses = updatedSheet.featureUsesRemaining["relentless_endurance"] ?: 0
            if (uses > 0) {
                newHp = 1
                updatedSheet = updatedSheet.copy(featureUsesRemaining = updatedSheet.featureUsesRemaining + ("relentless_endurance" to 0))
                events += CombatEvent("${target.name} stays standing at 1 HP with Relentless Endurance.", tone = CombatEventTone.RECOVERY)
            }
        }

        var regenBlocked = target.regenerationBlockedUntilNextTurn
        if (hpLoss > 0 && target.monsterId != null) {
            val mon = pack.monsters[target.monsterId]
            val regenTrait = mon?.traits?.find { it.id == "regeneration" }
            if (regenTrait != null) {
                val blockedBy = regenTrait.params["blockedBy"]
                    ?.split(",")
                    ?.mapNotNull { runCatching { DamageType.valueOf(it.trim()) }.getOrNull() }
                    ?.toSet()
                    ?: setOf(DamageType.FIRE, DamageType.ACID)
                if (damageType in blockedBy) {
                    regenBlocked = true
                }
            }
        }

        var updatedConditions = if (newHp == 0) target.conditions + Condition.UNCONSCIOUS else target.conditions
        var updatedTimed = target.timedConditions
        var updatedTurnedBy = target.turnedByActorId

        if (hpLoss > 0 && updatedTimed.any { it.sourceSpellId == "srd:spell.sleep" }) {
            updatedTimed = updatedTimed.filterNot { it.sourceSpellId == "srd:spell.sleep" }
            updatedConditions = updatedConditions - Condition.INCAPACITATED
            if (newHp > 0) updatedConditions = updatedConditions - Condition.UNCONSCIOUS
            events += CombatEvent("${target.name} wakes up upon taking damage.")
        }

        if (hpLoss > 0 && updatedTimed.any { it.sourceSpellId == "srd:spell.hypnotic_pattern" }) {
            updatedTimed = updatedTimed.filterNot { it.sourceSpellId == "srd:spell.hypnotic_pattern" }
            val retained = updatedTimed.map { it.condition }.toSet()
            updatedConditions = (updatedConditions - setOf(Condition.CHARMED, Condition.INCAPACITATED)) + retained
            events += CombatEvent("${target.name} snaps out of Hypnotic Pattern upon taking damage.")
        }

        if (hpLoss > 0 && breaksTurnUndead && updatedTurnedBy != null) {
            updatedTurnedBy = null
            updatedTimed = updatedTimed.filterNot { it.sourceSpellId == "turn_undead" }
            val retained = updatedTimed.map { it.condition }.toSet()
            updatedConditions = (updatedConditions - setOf(Condition.FRIGHTENED, Condition.INCAPACITATED)) + retained
            events += CombatEvent("${target.name} snaps out of Turn Undead upon taking damage.")
        }

        var updated = target.copy(
            currentHp = newHp,
            tempHp = target.tempHp - absorbed,
            conditions = updatedConditions,
            timedConditions = updatedTimed,
            regenerationBlockedUntilNextTurn = regenBlocked,
            turnedByActorId = updatedTurnedBy,
            isDead = target.isDead || killedOutright,
            deathSaveFailures = if (killedOutright) 3 else target.deathSaveFailures,
            sheet = updatedSheet,
        )

        var combatants = state.combatants + (updated.id to updated)

        if (hpLoss > 0 && updated.concentration != null) {
            val lostConc = updated.concentration!!
            if (!updated.isAlive) {
                updated = updated.copy(concentration = null)
                combatants = combatants + (updated.id to updated)
                val (clearedMap, dropEvents) = endConcentrationEffects(combatants, lostConc)
                combatants = clearedMap
                events += CombatEvent("${target.name} loses Concentration upon falling unconscious.", glossaryRefs = listOf("srd:glossary.concentration"), tone = CombatEventTone.MAGIC)
                events += dropEvents
            } else {
                val dc = SrdMath.concentrationSaveDc(hpLoss)
                val conSave = rollCombatantSave(updated, Ability.CON, dc, "${target.name} Concentration Save")
                if (!conSave.isSuccess) {
                    updated = updated.copy(concentration = null)
                    combatants = combatants + (updated.id to updated)
                    val (clearedMap, dropEvents) = endConcentrationEffects(combatants, lostConc)
                    combatants = clearedMap
                    events += CombatEvent("${target.name} loses Concentration (DC $dc failed from $sourceName).", roll = conSave, glossaryRefs = listOf("srd:glossary.concentration"), tone = CombatEventTone.MAGIC)
                    events += dropEvents
                } else {
                    events += CombatEvent("${target.name} keeps Concentration (DC $dc).", roll = conSave, glossaryRefs = listOf("srd:glossary.concentration"), tone = CombatEventTone.MAGIC)
                }
            }
        }

        combatants = handleIncapacitationSideEffects(combatants, updated.id, events)
        if (newHp == 0) {
            combatants = applyDarkOnesBlessingIfTriggered(combatants, updated.id, events)
        }
        val finalTarget = combatants.getValue(updated.id)

        if (newHp == 0) {
            events += CombatEvent("${target.name} drops to 0 HP.", tone = CombatEventTone.COLLAPSE)
        } else if (!target.isBloodied && finalTarget.isBloodied) {
            events += CombatEvent("${target.name} is Bloodied (${finalTarget.currentHp}/${finalTarget.maxHp} HP).")
        }

        return state.copy(combatants = combatants) to events
    }

    internal fun endConcentrationEffects(
        combatants: Map<String, Combatant>,
        conc: ActiveConcentration,
    ): Pair<Map<String, Combatant>, List<CombatEvent>> {
        val events = mutableListOf<CombatEvent>()
        val updated = combatants.mapValues { (_, c) ->
            var next = c
            if (conc.spellId == "srd:spell.hunters_mark" && next.huntersMarkTargetId != null && next.huntersMarkTargetId in conc.targetIds) {
                next = next.copy(huntersMarkTargetId = null)
            }
            if (conc.spellId == "srd:spell.hex" && next.hexTargetId != null && next.hexTargetId in conc.targetIds) {
                next = next.copy(hexTargetId = null)
            }
            if (next.id !in conc.targetIds) {
                next
            } else {
                when (conc.spellId) {
                    "srd:spell.bless" -> next.copy(blessed = false)
                    "srd:spell.bane" -> next.copy(baned = false)
                    "srd:spell.faerie_fire" -> next.copy(faerieFireMarked = false)
                    "srd:spell.heroism" -> next.copy(heroismSourceActorId = null)
                    "srd:spell.shield_of_faith" -> next.copy(shieldOfFaithBonus = 0)
                    "srd:spell.hold_person" -> {
                        val rem = next.timedConditions.filterNot { it.sourceSpellId == "srd:spell.hold_person" }
                        next.copy(conditions = (next.conditions - Condition.PARALYZED) + rem.map { it.condition }, timedConditions = rem)
                    }
                    "srd:spell.hypnotic_pattern" -> {
                        val rem = next.timedConditions.filterNot { it.sourceSpellId == "srd:spell.hypnotic_pattern" }
                        next.copy(conditions = (next.conditions - setOf(Condition.CHARMED, Condition.INCAPACITATED)) + rem.map { it.condition }, timedConditions = rem)
                    }
                    "srd:spell.sleep" -> {
                        val rem = next.timedConditions.filterNot { it.sourceSpellId == "srd:spell.sleep" }
                        val cleaned = next.conditions - setOf(Condition.INCAPACITATED, Condition.UNCONSCIOUS)
                        next.copy(
                            conditions = (if (next.currentHp == 0) cleaned + Condition.UNCONSCIOUS else cleaned) + rem.map { it.condition },
                            timedConditions = rem,
                        )
                    }
                    "srd:spell.haste" -> {
                        events += CombatEvent("${next.name} suffers Haste lethargy and is Incapacitated until its next turn.", tone = CombatEventTone.THREAT)
                        val lethargy = TimedCondition(Condition.INCAPACITATED, 1, sourceSpellId = "haste_lethargy")
                        next.copy(
                            hasted = false,
                            economy = next.economy.copy(hasteActionAvailable = false),
                            conditions = next.conditions + Condition.INCAPACITATED,
                            timedConditions = next.timedConditions + lethargy,
                        )
                    }
                    "srd:spell.slow" -> next.copy(slowSpellActive = false, slowSaveDc = null, slowTurnsRemaining = 0)
                    "srd:spell.spirit_guardians" -> next.copy(spiritGuardiansActive = false)
                    "srd:spell.beacon_of_hope" -> next.copy(beaconOfHopeActive = false)
                    "srd:spell.protection_from_energy" -> next.copy(
                        temporaryResistances = next.temporaryResistances - setOfNotNull(next.protectionDamageType),
                        protectionDamageType = null,
                    )
                    else -> next
                }
            }
        }
        return updated to events
    }

    internal fun applyMonsterOnHitConditions(
        state: CombatState,
        targetId: String,
        conditions: List<ApplyConditionEffect>,
        actionName: String,
        attackerId: String,
        events: MutableList<CombatEvent>,
    ): CombatState {
        var curState = state
        conditions.forEach { condEff ->
            val t = curState.combatants.getValue(targetId)
            if (t.isDead || condEff.condition in t.conditionImmunities) return@forEach
            val passed = if (condEff.saveAbility != null && condEff.saveDc != null) {
                val save = rollCombatantSave(
                    t,
                    condEff.saveAbility,
                    condEff.saveDc,
                    "${t.name} ${condEff.saveAbility} Save vs $actionName",
                    saveAgainstCondition = condEff.condition,
                )
                if (save.isSuccess) {
                    events += CombatEvent("${t.name} resists ${condEff.condition.displayName()} from $actionName.", roll = save)
                    true
                } else {
                    events += CombatEvent("${t.name} becomes ${condEff.condition.displayName()} from $actionName.", roll = save)
                    false
                }
            } else {
                events += CombatEvent("${t.name} becomes ${condEff.condition.displayName()} from $actionName.")
                false
            }
            if (!passed) {
                val timed = TimedCondition(
                    condition = condEff.condition,
                    remainingTurns = condEff.durationTurns,
                    repeatSaveAbility = condEff.repeatSaveAbility ?: condEff.saveAbility,
                    saveDc = condEff.saveDc,
                    sourceActorId = attackerId,
                )
                val updated = t.copy(
                    conditions = t.conditions + condEff.condition,
                    timedConditions = t.timedConditions + timed,
                )
                curState = curState.copy(combatants = handleIncapacitationSideEffects(curState.combatants + (updated.id to updated), updated.id, events))
            }
        }
        return curState
    }

    internal fun rollCombatantSave(
        combatant: Combatant,
        ability: Ability,
        dc: Int,
        label: String,
        extraBonus: Int = 0,
        saveAgainstCondition: Condition? = null,
    ): D20RollBreakdown {
        val sheet = combatant.sheet
        val baseMod = (sheet?.savingThrowBonus(ability, pack) ?: combatant.abilityMod(ability)) +
            (if (ability == Ability.DEX && combatant.slowSpellActive) -2 else 0) +
            extraBonus
        var adv = 0
        if (ability == Ability.WIS && combatant.beaconOfHopeActive) adv++
        if (ability == Ability.DEX && combatant.hasted) adv++
        if (sheet?.speciesId == "srd:species.gnome" && ability in setOf(Ability.INT, Ability.WIS, Ability.CHA)) adv++
        if (sheet?.speciesId == "srd:species.halfling" && saveAgainstCondition == Condition.FRIGHTENED) adv++
        if (sheet?.speciesId == "srd:species.elf" && saveAgainstCondition == Condition.CHARMED) adv++
        if (sheet?.speciesId == "srd:species.dwarf" && saveAgainstCondition == Condition.POISONED) adv++
        if (combatant.raging && ability == Ability.STR) adv++
        if (sheet?.classId == "srd:class.barbarian" && sheet.level >= 2 && ability == Ability.DEX && !combatant.isIncapacitated) adv++
        val saveBonusDice = when {
            combatant.blessed && !combatant.baned -> "1d4"
            combatant.baned && !combatant.blessed -> "-1d4"
            else -> null
        }
        return roller.rollD20Test(
            label = label,
            kind = D20TestKind.SAVING_THROW,
            modifier = baseMod,
            targetNumber = dc,
            advantageSources = adv,
            exhaustionLevel = sheet?.exhaustionLevel ?: 0,
            bonusDiceExpr = saveBonusDice,
            halflingLuck = sheet?.speciesId == "srd:species.halfling",
        )
    }

    private fun isDeathSavesActive(state: CombatState): Boolean =
        state.partyMembers.size >= 2 || state.soloDeathRule == SoloDeathRule.IRONMAN_RAW

    internal fun checkVictoryOrDefeat(state: CombatState): CombatState {
        val allEnemiesDead = state.enemies.none { it.isAlive }
        if (allEnemiesDead) {
            val xp = state.enemies.sumOf { e -> e.monsterId?.let { pack.monsters[it]?.xp } ?: 0 }
            return state.copy(status = CombatStatus.VICTORY, totalXpEarned = xp)
        }
        val deathSavesActive = isDeathSavesActive(state)
        val defeated = if (deathSavesActive) {
            state.partyMembers.all { it.isDead }
        } else {
            state.partyMembers.none { it.isAlive }
        }
        if (defeated) {
            val defeatStatus = if (state.soloDeathRule == SoloDeathRule.IRONMAN_RAW) {
                CombatStatus.DEFEAT_IRONMAN
            } else {
                CombatStatus.DEFEAT_RETREAT
            }
            return state.copy(status = defeatStatus)
        }
        return state
    }

    private fun scaleDiceExpr(
        baseDice: String,
        upcastPerSlot: String?,
        extraSlots: Int,
        cantripScales: Boolean,
        casterLevel: Int,
    ): String {
        val base = DiceExpr.parse(baseDice)
        var count = if (cantripScales && casterLevel >= 5) base.count * 2 else base.count
        if (upcastPerSlot != null && extraSlots > 0) {
            val up = DiceExpr.parse(upcastPerSlot)
            if (up.sides == base.sides) {
                count += up.count * extraSlots
            }
        }
        val bonusStr = when {
            base.flatBonus > 0 -> "+${base.flatBonus}"
            base.flatBonus < 0 -> "${base.flatBonus}"
            else -> ""
        }
        return if (count > 0) "${count}d${base.sides}$bonusStr" else "${base.flatBonus}"
    }

    private fun maxDiceRoll(expr: String, extraFlatBonus: Int = 0): DiceRollResult {
        val parsed = DiceExpr.parse(expr)
        val rolls = List(parsed.count) { parsed.sides }
        val totalBonus = parsed.flatBonus + extraFlatBonus
        return DiceRollResult(
            expression = expr,
            rolls = rolls,
            flatBonus = totalBonus,
            total = (rolls.sum() + totalBonus).coerceAtLeast(0),
        )
    }
}
