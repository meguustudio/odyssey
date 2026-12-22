package tech.meguustudio.odyssey.engine.combat

import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.rules.ChannelDivinityMode
import tech.meguustudio.odyssey.engine.rules.Condition
import tech.meguustudio.odyssey.engine.rules.EldritchInvocation
import tech.meguustudio.odyssey.engine.rules.HunterPreyChoice
import tech.meguustudio.odyssey.engine.rules.LayOnHandsMode
import tech.meguustudio.odyssey.engine.rules.MetamagicOption
import tech.meguustudio.odyssey.engine.rules.MonkFocusActionMode
import tech.meguustudio.odyssey.engine.rules.OpenHandTechnique
import tech.meguustudio.odyssey.engine.rules.SrdMath
import tech.meguustudio.odyssey.engine.rules.UnarmedStrikeMode
import tech.meguustudio.odyssey.engine.rules.WeaponMastery
import tech.meguustudio.odyssey.engine.rules.Zone

internal object AllyAiPlanner {
    fun pickCommand(
        state: CombatState,
        actor: Combatant,
        pack: ContentPack,
        isSlowBlocked: (Combatant) -> Boolean,
    ): CombatCommand? {
        val sheet = actor.sheet ?: return null
        if (Condition.PRONE in actor.conditions && actor.economy.moveAvailable) {
            return CombatCommand.StandUp(actor.id)
        }
        val livingFoes = state.enemies.filter { it.isAlive }
        if (livingFoes.isEmpty()) return null
        val targetFoe = livingFoes.minByOrNull { it.currentHp } ?: livingFoes.first()
        val hasAction = actor.economy.actionsRemaining >= 1 && !isSlowBlocked(actor)
        val hasBonus = actor.economy.bonusActionsRemaining >= 1 && !isSlowBlocked(actor)

        when (sheet.classId) {
            "srd:class.cleric" -> {
                val deadAlly = state.partyMembers.firstOrNull { it.isDead }
                if (hasAction && deadAlly != null && !actor.economy.slottedSpellCastThisTurn &&
                    "srd:spell.revivify" in sheet.preparedSpellIds && (sheet.spellSlotsRemaining[3] ?: 0) > 0
                ) {
                    return CombatCommand.CastSpell(actor.id, "srd:spell.revivify", slotLevel = 3, targetId = deadAlly.id)
                }
                val urgentAlly = state.partyMembers.filter { !it.isDead && (it.currentHp == 0 || it.isBloodied) }.minByOrNull { it.currentHp }
                if (urgentAlly != null && hasBonus && !actor.economy.slottedSpellCastThisTurn &&
                    "srd:spell.healing_word" in sheet.preparedSpellIds && (sheet.spellSlotsRemaining[1] ?: 0) > 0
                ) {
                    return CombatCommand.CastSpell(actor.id, "srd:spell.healing_word", slotLevel = 1, targetId = urgentAlly.id)
                }
                if (urgentAlly != null && hasAction && (sheet.featureUsesRemaining["channel_divinity"] ?: 0) > 0 && sheet.level >= 2) {
                    return CombatCommand.ChannelDivinity(actor.id, ChannelDivinityMode.DIVINE_SPARK_HEAL, urgentAlly.id)
                }
                if (hasAction && !actor.economy.slottedSpellCastThisTurn && actor.concentration == null) {
                    if ("srd:spell.spirit_guardians" in sheet.preparedSpellIds && (sheet.spellSlotsRemaining[3] ?: 0) > 0 && livingFoes.any { it.zone == Zone.ENGAGED }) {
                        return CombatCommand.CastSpell(actor.id, "srd:spell.spirit_guardians", slotLevel = 3)
                    }
                    if ("srd:spell.bless" in sheet.preparedSpellIds && (sheet.spellSlotsRemaining[1] ?: 0) > 0) {
                        return CombatCommand.CastSpell(actor.id, "srd:spell.bless", slotLevel = 1)
                    }
                }
                if (hasAction && "srd:spell.sacred_flame" in sheet.preparedSpellIds) {
                    return CombatCommand.CastSpell(actor.id, "srd:spell.sacred_flame", targetId = targetFoe.id)
                }
                val wId = sheet.mainWeaponId
                if (hasAction && wId != null) {
                    if (!targetFoe.zone.withinRange(pack.weapons.getValue(wId).maxZone) && actor.economy.moveAvailable) {
                        return CombatCommand.MoveZone(actor.id, towardEnemy = true)
                    }
                    if (targetFoe.zone.withinRange(pack.weapons.getValue(wId).maxZone)) {
                        return CombatCommand.WeaponAttack(actor.id, targetFoe.id, wId)
                    }
                }
            }
            "srd:class.wizard" -> {
                if (hasBonus && livingFoes.any { it.zone == Zone.ENGAGED } && !actor.economy.slottedSpellCastThisTurn &&
                    "srd:spell.misty_step" in sheet.preparedSpellIds && (sheet.spellSlotsRemaining[2] ?: 0) > 0
                ) {
                    return CombatCommand.CastSpell(actor.id, "srd:spell.misty_step", slotLevel = 2)
                }
                if (hasAction && !actor.mageArmorActive && !actor.economy.slottedSpellCastThisTurn &&
                    "srd:spell.mage_armor" in sheet.preparedSpellIds && (sheet.spellSlotsRemaining[1] ?: 0) > 0
                ) {
                    return CombatCommand.CastSpell(actor.id, "srd:spell.mage_armor", slotLevel = 1, targetId = actor.id)
                }
                if (hasAction && !actor.economy.slottedSpellCastThisTurn &&
                    livingFoes.count { it.zone == Zone.ENGAGED } >= 2 &&
                    "srd:spell.burning_hands" in sheet.preparedSpellIds && (sheet.spellSlotsRemaining[1] ?: 0) > 0
                ) {
                    return CombatCommand.CastSpell(actor.id, "srd:spell.burning_hands", slotLevel = 1)
                }
                if (hasAction && !actor.economy.slottedSpellCastThisTurn &&
                    "srd:spell.magic_missile" in sheet.preparedSpellIds && (sheet.spellSlotsRemaining[1] ?: 0) > 0
                ) {
                    return CombatCommand.CastSpell(actor.id, "srd:spell.magic_missile", slotLevel = 1, targetId = targetFoe.id)
                }
                if (hasAction) {
                    val cantrip = listOf("srd:spell.fire_bolt", "srd:spell.ray_of_frost").firstOrNull { it in sheet.preparedSpellIds }
                    if (cantrip != null) {
                        return CombatCommand.CastSpell(actor.id, cantrip, targetId = targetFoe.id)
                    }
                }
            }
            "srd:class.rogue" -> {
                val mainId = sheet.mainWeaponId
                val offId = sheet.offhandWeaponId
                val mainWeapon = mainId?.let { pack.weapons[it] }
                if (mainWeapon != null && !targetFoe.zone.withinRange(mainWeapon.maxZone) && actor.economy.moveAvailable && !actor.economy.steadyAimActive) {
                    return CombatCommand.MoveZone(actor.id, towardEnemy = true)
                }
                if (hasBonus && sheet.level >= 3 && !actor.economy.movedThisTurn && !actor.economy.steadyAimActive && hasAction) {
                    return CombatCommand.SteadyAim(actor.id)
                }
                if ((hasAction || actor.economy.hasteActionAvailable) && mainWeapon != null && targetFoe.zone.withinRange(mainWeapon.maxZone)) {
                    return CombatCommand.WeaponAttack(actor.id, targetFoe.id, mainWeapon.id)
                }
                if (offId != null && !actor.economy.nickUsedThisTurn && !actor.slowSpellActive) {
                    val offW = pack.weapons.getValue(offId)
                    if (offW.mastery == WeaponMastery.NICK && sheet.hasMasteryFor(offW.id) && targetFoe.zone.withinRange(offW.maxZone)) {
                        return CombatCommand.WeaponAttack(actor.id, targetFoe.id, offW.id, isOffhandNick = true)
                    }
                }
                if (hasBonus && sheet.level >= 2 && !actor.hidden) {
                    return CombatCommand.Hide(actor.id)
                }
            }
            "srd:class.barbarian" -> {
                if (hasBonus && !actor.raging && sheet.rageUsesRemaining > 0) {
                    val armorCat = sheet.equippedArmorId?.let { pack.armor[it]?.category }
                    if (armorCat != tech.meguustudio.odyssey.engine.rules.ArmorCategory.HEAVY) {
                        return CombatCommand.EnterRage(actor.id)
                    }
                }
                val mainWeapon = sheet.mainWeaponId?.let { pack.weapons[it] }
                if (mainWeapon != null && !targetFoe.zone.withinRange(mainWeapon.maxZone) && actor.economy.moveAvailable) {
                    return CombatCommand.MoveZone(actor.id, towardEnemy = true)
                }
                if (sheet.level >= 2 && !actor.recklessAttackActive && !actor.economy.attackRollMadeThisTurn &&
                    (actor.economy.attacksRemainingInAction > 0 || hasAction) &&
                    mainWeapon != null && targetFoe.zone.withinRange(mainWeapon.maxZone) &&
                    (actor.raging || !actor.isBloodied)
                ) {
                    return CombatCommand.RecklessAttack(actor.id)
                }
                if ((actor.economy.attacksRemainingInAction > 0 || hasAction || actor.economy.hasteActionAvailable) &&
                    mainWeapon != null && targetFoe.zone.withinRange(mainWeapon.maxZone)
                ) {
                    val cleaveTarget = if (mainWeapon.mastery == WeaponMastery.CLEAVE && sheet.hasMasteryFor(mainWeapon.id) && !actor.economy.cleaveUsedThisTurn) {
                        livingFoes.firstOrNull { it.id != targetFoe.id && it.zone == Zone.ENGAGED }?.id
                    } else null
                    return CombatCommand.WeaponAttack(actor.id, targetFoe.id, mainWeapon.id, cleaveSecondTargetId = cleaveTarget)
                }
                if (hasBonus && actor.raging && !actor.rageExtendedThisTurn) {
                    return CombatCommand.ExtendRage(actor.id)
                }
            }
            "srd:class.paladin" -> {
                val urgentAlly = state.partyMembers.filter { !it.isDead && (it.currentHp == 0 || it.isBloodied) }.minByOrNull { it.currentHp }
                if (hasBonus && urgentAlly != null && sheet.layOnHandsPool > 0) {
                    val needed = (urgentAlly.maxHp - urgentAlly.currentHp).coerceAtLeast(1)
                    val amt = minOf(sheet.layOnHandsPool, maxOf(5, needed))
                    return CombatCommand.LayOnHands(actor.id, urgentAlly.id, LayOnHandsMode.HEAL, amt)
                }
                val poisonedAlly = state.partyMembers.firstOrNull { it.isAlive && Condition.POISONED in it.conditions }
                if (hasBonus && poisonedAlly != null && sheet.layOnHandsPool >= 5) {
                    return CombatCommand.LayOnHands(actor.id, poisonedAlly.id, LayOnHandsMode.CLEANSE_POISONED, 5)
                }
                val mainWeapon = sheet.mainWeaponId?.let { pack.weapons[it] }
                if (sheet.subclassId == "srd:subclass.devotion" && sheet.level >= 3 &&
                    actor.sacredWeaponId == null && (sheet.featureUsesRemaining["channel_divinity"] ?: 0) > 0 &&
                    mainWeapon != null && mainWeapon.attackRange == tech.meguustudio.odyssey.engine.rules.AttackRange.MELEE
                ) {
                    return CombatCommand.ChannelDivinity(actor.id, ChannelDivinityMode.SACRED_WEAPON, useRadiantDamage = true)
                }
                if (mainWeapon != null) {
                    if (!targetFoe.zone.withinRange(mainWeapon.maxZone) && actor.economy.moveAvailable) {
                        return CombatCommand.MoveZone(actor.id, towardEnemy = true)
                    }
                    if ((actor.economy.attacksRemainingInAction > 0 || hasAction || actor.economy.hasteActionAvailable) &&
                        targetFoe.zone.withinRange(mainWeapon.maxZone)
                    ) {
                        return CombatCommand.WeaponAttack(actor.id, targetFoe.id, mainWeapon.id)
                    }
                }
            }
            "srd:class.ranger" -> {
                val markedAlive = actor.huntersMarkTargetId?.let { state.combatants[it] }?.isAlive == true
                if (hasBonus && actor.concentration?.spellId == "srd:spell.hunters_mark" && !markedAlive) {
                    return CombatCommand.TransferHuntersMark(actor.id, targetFoe.id)
                }
                if (hasBonus && actor.concentration == null && "srd:spell.hunters_mark" in sheet.preparedSpellIds) {
                    if (sheet.favoredEnemyFreeCasts > 0) {
                        return CombatCommand.CastSpell(actor.id, "srd:spell.hunters_mark", slotLevel = 0, targetId = targetFoe.id)
                    }
                    if (!actor.economy.slottedSpellCastThisTurn && (sheet.spellSlotsRemaining[1] ?: 0) > 0) {
                        return CombatCommand.CastSpell(actor.id, "srd:spell.hunters_mark", slotLevel = 1, targetId = targetFoe.id)
                    }
                }
                if (sheet.subclassId == "srd:subclass.hunter" && sheet.level >= 3 &&
                    sheet.rangerHunterPreyChoice == HunterPreyChoice.HORDE_BREAKER &&
                    !actor.economy.hordeBreakerUsedThisTurn && !actor.slowSpellActive &&
                    actor.economy.hordeBreakerWeaponId != null
                ) {
                    val hbWeapon = pack.weapons[actor.economy.hordeBreakerWeaponId]
                    val hbTarget = hbWeapon?.let { w ->
                        livingFoes.firstOrNull {
                            it.id !in actor.economy.hordeBreakerAttackedTargetIds &&
                                it.zone == actor.economy.hordeBreakerAnchorZone &&
                                it.zone.withinRange(w.maxZone)
                        }
                    }
                    if (hbTarget != null) {
                        return CombatCommand.HordeBreakerAttack(actor.id, hbTarget.id)
                    }
                }
                val mainWeapon = sheet.mainWeaponId?.let { pack.weapons[it] }
                if (mainWeapon != null) {
                    if (!targetFoe.zone.withinRange(mainWeapon.maxZone) && actor.economy.moveAvailable) {
                        return CombatCommand.MoveZone(actor.id, towardEnemy = true)
                    }
                    if ((actor.economy.attacksRemainingInAction > 0 || hasAction || actor.economy.hasteActionAvailable) &&
                        targetFoe.zone.withinRange(mainWeapon.maxZone)
                    ) {
                        return CombatCommand.WeaponAttack(actor.id, targetFoe.id, mainWeapon.id)
                    }
                }
            }
            "srd:class.monk" -> {
                if (state.round == 1 && sheet.level >= 2 &&
                    (sheet.featureUsesRemaining["uncanny_metabolism"] ?: 0) > 0 &&
                    sheet.focusPointsRemaining < sheet.level / 2
                ) {
                    return CombatCommand.UncannyMetabolism(actor.id)
                }
                if (targetFoe.zone != Zone.ENGAGED && actor.economy.moveAvailable) {
                    return CombatCommand.MoveZone(actor.id, towardEnemy = true)
                }
                val engagedFoe = livingFoes.firstOrNull { it.zone == Zone.ENGAGED }
                if ((actor.economy.attacksRemainingInAction > 0 || hasAction || actor.economy.hasteActionAvailable) && engagedFoe != null) {
                    val mainWeapon = sheet.mainWeaponId?.let { pack.weapons[it] }
                    return if (mainWeapon != null && sheet.isMonkWeapon(mainWeapon.id, pack)) {
                        CombatCommand.WeaponAttack(actor.id, engagedFoe.id, mainWeapon.id)
                    } else {
                        CombatCommand.UnarmedStrike(actor.id, engagedFoe.id, UnarmedStrikeMode.DAMAGE)
                    }
                }
                if (hasBonus && sheet.level >= 2 && actor.isBloodied && sheet.focusPointsRemaining >= 1 && !actor.economy.dodgingUntilNextTurn) {
                    return CombatCommand.MonkFocusAction(actor.id, MonkFocusActionMode.PATIENT_DEFENSE_FOCUS)
                }
                if (hasBonus && sheet.level >= 2 && sheet.focusPointsRemaining >= 1 && sheet.isMartialArtsActive(pack) && engagedFoe != null) {
                    val tech = if (sheet.subclassId == "srd:subclass.open_hand" && sheet.level >= 3) {
                        OpenHandTechnique.TOPPLE
                    } else {
                        OpenHandTechnique.NONE
                    }
                    return CombatCommand.MonkFocusAction(
                        actorId = actor.id,
                        mode = MonkFocusActionMode.FLURRY_OF_BLOWS,
                        targetId = engagedFoe.id,
                        openHandTechnique = tech,
                    )
                }
                if (hasBonus && sheet.isMartialArtsActive(pack) && engagedFoe != null) {
                    return CombatCommand.BonusUnarmedStrike(actor.id, engagedFoe.id, UnarmedStrikeMode.DAMAGE)
                }
            }
            "srd:class.bard" -> {
                val urgentAlly = state.partyMembers.filter { !it.isDead && (it.currentHp == 0 || it.isBloodied) }.minByOrNull { it.currentHp }
                if (urgentAlly != null && hasBonus && !actor.economy.slottedSpellCastThisTurn &&
                    "srd:spell.healing_word" in sheet.preparedSpellIds && (sheet.spellSlotsRemaining[1] ?: 0) > 0
                ) {
                    return CombatCommand.CastSpell(actor.id, "srd:spell.healing_word", slotLevel = 1, targetId = urgentAlly.id)
                }
                val uninspiredAlly = state.partyMembers.firstOrNull { it.id != actor.id && it.isAlive && it.bardicInspirationDie == null }
                if (hasBonus && uninspiredAlly != null && sheet.bardicInspirationRemaining > 0) {
                    return CombatCommand.GrantBardicInspiration(actor.id, uninspiredAlly.id)
                }
                if (hasAction && !actor.economy.slottedSpellCastThisTurn && actor.concentration == null) {
                    if ("srd:spell.faerie_fire" in sheet.preparedSpellIds && (sheet.spellSlotsRemaining[1] ?: 0) > 0 && livingFoes.size >= 2) {
                        return CombatCommand.CastSpell(actor.id, "srd:spell.faerie_fire", slotLevel = 1, targetId = targetFoe.id)
                    }
                    if ("srd:spell.bane" in sheet.preparedSpellIds && (sheet.spellSlotsRemaining[1] ?: 0) > 0) {
                        return CombatCommand.CastSpell(actor.id, "srd:spell.bane", slotLevel = 1)
                    }
                }
                if (hasAction && !actor.economy.slottedSpellCastThisTurn &&
                    "srd:spell.shatter" in sheet.preparedSpellIds && (sheet.spellSlotsRemaining[2] ?: 0) > 0 &&
                    livingFoes.count { it.zone == Zone.ENGAGED } >= 2
                ) {
                    return CombatCommand.CastSpell(actor.id, "srd:spell.shatter", slotLevel = 2)
                }
                if (hasAction && !actor.economy.slottedSpellCastThisTurn &&
                    "srd:spell.dissonant_whispers" in sheet.preparedSpellIds && (sheet.spellSlotsRemaining[1] ?: 0) > 0
                ) {
                    return CombatCommand.CastSpell(actor.id, "srd:spell.dissonant_whispers", slotLevel = 1, targetId = targetFoe.id)
                }
                if (hasAction && "srd:spell.vicious_mockery" in sheet.preparedSpellIds) {
                    return CombatCommand.CastSpell(actor.id, "srd:spell.vicious_mockery", targetId = targetFoe.id)
                }
                val mainWeapon = sheet.mainWeaponId?.let { pack.weapons[it] }
                if (hasAction && mainWeapon != null && targetFoe.zone.withinRange(mainWeapon.maxZone)) {
                    return CombatCommand.WeaponAttack(actor.id, targetFoe.id, mainWeapon.id)
                }
            }
            "srd:class.sorcerer" -> {
                if (hasBonus && !actor.innateSorceryActive && sheet.innateSorceryUsesRemaining > 0) {
                    return CombatCommand.ActivateInnateSorcery(actor.id)
                }
                val canEmpowered = MetamagicOption.EMPOWERED in sheet.metamagicChoices && sheet.sorceryPointsRemaining >= 1
                if (hasAction && !actor.economy.slottedSpellCastThisTurn &&
                    "srd:spell.fireball" in sheet.preparedSpellIds && (sheet.spellSlotsRemaining[3] ?: 0) > 0 &&
                    livingFoes.size >= 2
                ) {
                    return CombatCommand.CastSpell(actor.id, "srd:spell.fireball", slotLevel = 3, targetId = targetFoe.id, metamagic = if (canEmpowered) MetamagicOption.EMPOWERED else null)
                }
                if (hasAction && !actor.economy.slottedSpellCastThisTurn &&
                    "srd:spell.chromatic_orb" in sheet.preparedSpellIds && (sheet.spellSlotsRemaining[1] ?: 0) > 0
                ) {
                    return CombatCommand.CastSpell(actor.id, "srd:spell.chromatic_orb", slotLevel = 1, targetId = targetFoe.id, metamagic = if (canEmpowered) MetamagicOption.EMPOWERED else null)
                }
                if (hasAction && !actor.economy.slottedSpellCastThisTurn &&
                    "srd:spell.magic_missile" in sheet.preparedSpellIds && (sheet.spellSlotsRemaining[1] ?: 0) > 0
                ) {
                    return CombatCommand.CastSpell(actor.id, "srd:spell.magic_missile", slotLevel = 1, targetId = targetFoe.id)
                }
                if (hasAction) {
                    val cantrip = listOf("srd:spell.sorcerous_burst", "srd:spell.fire_bolt", "srd:spell.ray_of_frost").firstOrNull { it in sheet.preparedSpellIds }
                    if (cantrip != null) {
                        return CombatCommand.CastSpell(actor.id, cantrip, targetId = targetFoe.id)
                    }
                }
            }
            "srd:class.warlock" -> {
                if (hasAction && !actor.mageArmorActive && EldritchInvocation.ARMOR_OF_SHADOWS in sheet.invocationChoices) {
                    return CombatCommand.CastArmorOfShadows(actor.id)
                }
                val hexAlive = actor.hexTargetId?.let { state.combatants[it] }?.isAlive == true
                if (hasBonus && actor.concentration?.spellId == "srd:spell.hex" && !hexAlive) {
                    return CombatCommand.TransferHex(actor.id, targetFoe.id)
                }
                val highestSlot = sheet.spellSlotsRemaining.filterValues { it > 0 }.keys.maxOrNull()
                if (hasBonus && actor.concentration == null && !actor.economy.slottedSpellCastThisTurn &&
                    "srd:spell.hex" in sheet.preparedSpellIds && highestSlot != null
                ) {
                    return CombatCommand.CastSpell(actor.id, "srd:spell.hex", slotLevel = highestSlot, targetId = targetFoe.id)
                }
                if (hasAction && !actor.economy.slottedSpellCastThisTurn &&
                    "srd:spell.scorching_ray" in sheet.preparedSpellIds && highestSlot != null && highestSlot >= 2
                ) {
                    return CombatCommand.CastSpell(actor.id, "srd:spell.scorching_ray", slotLevel = highestSlot, targetId = targetFoe.id)
                }
                if (hasAction && "srd:spell.eldritch_blast" in sheet.preparedSpellIds) {
                    return CombatCommand.CastSpell(actor.id, "srd:spell.eldritch_blast", targetId = targetFoe.id)
                }
                if (hasAction && "srd:spell.chill_touch" in sheet.preparedSpellIds) {
                    return CombatCommand.CastSpell(actor.id, "srd:spell.chill_touch", targetId = targetFoe.id)
                }
                val mainWeapon = sheet.mainWeaponId?.let { pack.weapons[it] }
                if (hasAction && mainWeapon != null && targetFoe.zone.withinRange(mainWeapon.maxZone)) {
                    return CombatCommand.WeaponAttack(actor.id, targetFoe.id, mainWeapon.id)
                }
            }
            "srd:class.druid" -> {
                if (actor.activeWildShapeBeastId != null) {
                    val engagedFoe = livingFoes.firstOrNull { it.zone == Zone.ENGAGED }
                    if (engagedFoe == null && actor.economy.moveAvailable) {
                        return CombatCommand.MoveZone(actor.id, towardEnemy = true)
                    }
                    if (hasAction && engagedFoe != null) {
                        return CombatCommand.BeastAttack(actor.id, engagedFoe.id)
                    }
                    return null
                }
                val urgentAlly = state.partyMembers.filter { !it.isDead && (it.currentHp == 0 || it.isBloodied) }.minByOrNull { it.currentHp }
                if (urgentAlly != null && hasBonus && !actor.economy.slottedSpellCastThisTurn &&
                    "srd:spell.healing_word" in sheet.preparedSpellIds && (sheet.spellSlotsRemaining[1] ?: 0) > 0
                ) {
                    return CombatCommand.CastSpell(actor.id, "srd:spell.healing_word", slotLevel = 1, targetId = urgentAlly.id)
                }
                if (hasAction && sheet.subclassId == "srd:subclass.land" && sheet.level >= 3 &&
                    sheet.wildShapeUsesRemaining > 0 && urgentAlly != null && livingFoes.isNotEmpty()
                ) {
                    return CombatCommand.LandsAid(actor.id, livingFoes.take(2).map { it.id }, urgentAlly.id)
                }
                if (hasAction && !actor.economy.slottedSpellCastThisTurn && actor.concentration == null &&
                    "srd:spell.entangle" in sheet.preparedSpellIds && (sheet.spellSlotsRemaining[1] ?: 0) > 0
                ) {
                    return CombatCommand.CastSpell(actor.id, "srd:spell.entangle", slotLevel = 1, targetId = targetFoe.id)
                }
                if (hasBonus && sheet.level >= 2 && sheet.wildShapeUsesRemaining > 0 && actor.isBloodied) {
                    val beastId = if (SrdMath.wildShapeMaxCr(sheet.level) >= 0.5 && "srd:monster.black_bear" in pack.monsters) {
                        "srd:monster.black_bear"
                    } else {
                        "srd:monster.wolf"
                    }
                    if (beastId in pack.monsters) {
                        return CombatCommand.WildShape(actor.id, beastId)
                    }
                }
                if (hasAction) {
                    val cantrip = listOf("srd:spell.starry_wisp", "srd:spell.produce_flame", "srd:spell.poison_spray").firstOrNull { it in sheet.preparedSpellIds }
                    if (cantrip != null) {
                        return CombatCommand.CastSpell(actor.id, cantrip, targetId = targetFoe.id)
                    }
                }
                val mainWeapon = sheet.mainWeaponId?.let { pack.weapons[it] }
                if (hasAction && mainWeapon != null && targetFoe.zone.withinRange(mainWeapon.maxZone)) {
                    return CombatCommand.WeaponAttack(actor.id, targetFoe.id, mainWeapon.id)
                }
            }
            else -> {
                if (hasBonus && actor.isBloodied && (sheet.featureUsesRemaining["second_wind"] ?: 0) > 0) {
                    return CombatCommand.SecondWind(actor.id)
                }
                if (hasBonus && sheet.speciesId == "srd:species.orc" && (sheet.featureUsesRemaining["adrenaline_rush"] ?: 0) > 0 && !actor.economy.dashingThisTurn) {
                    return CombatCommand.AdrenalineRush(actor.id)
                }
                val mainId = sheet.mainWeaponId
                val mainWeapon = mainId?.let { pack.weapons[it] }
                if (mainWeapon != null) {
                    if (!targetFoe.zone.withinRange(mainWeapon.maxZone) && actor.economy.moveAvailable) {
                        return CombatCommand.MoveZone(actor.id, towardEnemy = true)
                    }
                    if ((actor.economy.attacksRemainingInAction > 0 || hasAction || actor.economy.hasteActionAvailable) &&
                        targetFoe.zone.withinRange(mainWeapon.maxZone)
                    ) {
                        val cleaveTarget = if (mainWeapon.mastery == WeaponMastery.CLEAVE && sheet.hasMasteryFor(mainWeapon.id) && !actor.economy.cleaveUsedThisTurn) {
                            livingFoes.firstOrNull { it.id != targetFoe.id && it.zone == Zone.ENGAGED }?.id
                        } else null
                        return CombatCommand.WeaponAttack(actor.id, targetFoe.id, mainWeapon.id, cleaveSecondTargetId = cleaveTarget)
                    }
                }
                if (!hasAction && actor.economy.attacksRemainingInAction == 0 && (sheet.featureUsesRemaining["action_surge"] ?: 0) > 0 && livingFoes.isNotEmpty()) {
                    return CombatCommand.ActionSurge(actor.id)
                }
            }
        }
        return null
    }
}
