package tech.meguustudio.odyssey.engine.combat

import kotlinx.serialization.Serializable
import tech.meguustudio.odyssey.engine.character.CharacterSheet
import tech.meguustudio.odyssey.engine.dice.D20RollBreakdown
import tech.meguustudio.odyssey.engine.dice.DiceRollResult
import tech.meguustudio.odyssey.engine.pack.ApplyConditionEffect
import tech.meguustudio.odyssey.engine.rules.*

@Serializable
enum class Faction { PARTY, ENEMY }

@Serializable
enum class CombatStatus { ACTIVE, VICTORY, DEFEAT_RETREAT, DEFEAT_IRONMAN }

@Serializable
data class TurnEconomy(
    val actionsRemaining: Int = 1,
    val bonusActionsRemaining: Int = 1,
    val reactionAvailable: Boolean = true,
    val moveAvailable: Boolean = true,
    val slottedSpellCastThisTurn: Boolean = false,
    val sneakAttackUsedThisTurn: Boolean = false,
    val cleaveUsedThisTurn: Boolean = false,
    val nickUsedThisTurn: Boolean = false,
    val savageAttackerUsedThisTurn: Boolean = false,
    val disengagedThisTurn: Boolean = false,
    val dashingThisTurn: Boolean = false,
    val dodgingUntilNextTurn: Boolean = false,
    val attacksRemainingInAction: Int = 0,
    val hasteActionAvailable: Boolean = false,
    val movedThisTurn: Boolean = false,
    val steadyAimActive: Boolean = false,
    val actionOrBonusUsedUnderSlow: Boolean = false,
    val grapplerPunchAndGrabUsedThisTurn: Boolean = false,
    val attackRollMadeThisTurn: Boolean = false,
    val frenzyUsedThisTurn: Boolean = false,
    val colossusSlayerUsedThisTurn: Boolean = false,
    val hordeBreakerUsedThisTurn: Boolean = false,
    val hordeBreakerAttackedTargetIds: Set<String> = emptySet(),
    val hordeBreakerWeaponId: String? = null,
    val hordeBreakerAnchorZone: Zone? = null,
    val stunningStrikeUsedThisTurn: Boolean = false,
    val quickenedSpellUsedThisTurn: Boolean = false,
    val wildResurgenceUsedThisTurn: Boolean = false,
)

@Serializable
data class ActiveConcentration(
    val spellId: String,
    val targetIds: List<String>,
    val slotLevel: Int = 1,
)

@Serializable
data class PendingDamageChunk(
    val amount: Int,
    val damageType: DamageType,
)

@Serializable
data class MultiattackResumeContext(
    val attackerId: String,
    val actionId: String,
    val targetId: String,
    val remainingAttacksAfterThis: Int,
)

@Serializable
data class FlurryResumeContext(
    val actorId: String,
    val targetId: String,
    val openHandTechnique: OpenHandTechnique = OpenHandTechnique.NONE,
    val remainingStrikes: Int = 1,
)

@Serializable
data class Combatant(
    val id: String,
    val name: String,
    val faction: Faction,
    val zone: Zone,
    val currentHp: Int,
    val maxHp: Int,
    val tempHp: Int = 0,
    val ac: Int,
    val speedFt: Int = 30,
    val abilities: Map<Ability, Int>,
    val proficiencyBonus: Int = 2,
    val hasDarkvision: Boolean = false,
    val conditions: Set<Condition> = emptySet(),
    val timedConditions: List<TimedCondition> = emptyList(),
    val damageResistances: Set<DamageType> = emptySet(),
    val damageVulnerabilities: Set<DamageType> = emptySet(),
    val damageImmunities: Set<DamageType> = emptySet(),
    val conditionImmunities: Set<Condition> = emptySet(),
    val initiative: Int = 0,
    val economy: TurnEconomy = TurnEconomy(),
    val concentration: ActiveConcentration? = null,
    val vexTargetId: String? = null,
    val sapped: Boolean = false,
    val slowed: Boolean = false,
    val blessed: Boolean = false,
    val shieldAcBonus: Int = 0,
    val shieldOfFaithBonus: Int = 0,
    val mageArmorActive: Boolean = false,
    val guidingBoltMarked: Boolean = false,
    val hidden: Boolean = false,
    val deathSaveSuccesses: Int = 0,
    val deathSaveFailures: Int = 0,
    val isDead: Boolean = false,
    val isStabilized: Boolean = false,
    val hasted: Boolean = false,
    val slowSpellActive: Boolean = false,
    val slowSaveDc: Int? = null,
    val slowTurnsRemaining: Int = 0,
    val beaconOfHopeActive: Boolean = false,
    val spiritGuardiansActive: Boolean = false,
    val spiritGuardiansSlotLevel: Int = 3,
    val protectionDamageType: DamageType? = null,
    val temporaryResistances: Set<DamageType> = emptySet(),
    val regenerationBlockedUntilNextTurn: Boolean = false,
    val rechargeUnavailableActions: Set<String> = emptySet(),
    val turnedByActorId: String? = null,
    val autoAlly: Boolean = false,
    val sheet: CharacterSheet? = null,
    val monsterId: String? = null,
    val size: CreatureSize = CreatureSize.MEDIUM,
    val grappledByActorId: String? = null,
    val grappleEscapeDc: Int? = null,
    val speciesFlightActive: Boolean = false,
    val largeFormActive: Boolean = false,
    val raging: Boolean = false,
    val rageRoundsRemaining: Int = 0,
    val rageJustEnteredThisTurn: Boolean = false,
    val rageExtendedThisTurn: Boolean = false,
    val recklessAttackActive: Boolean = false,
    val sacredWeaponId: String? = null,
    val sacredWeaponRadiant: Boolean = false,
    val divineFavorActive: Boolean = false,
    val huntersMarkTargetId: String? = null,
    val cannotMakeOpportunityAttacks: Boolean = false,
    val stunningStrikeGrazedByActorId: String? = null,
    val bardicInspirationDie: String? = null,
    val innateSorceryActive: Boolean = false,
    val innateSorceryRoundsRemaining: Int = 0,
    val activeWildShapeBeastId: String? = null,
    val preWildShapeAc: Int? = null,
    val preWildShapeSpeedFt: Int? = null,
    val preWildShapeSize: CreatureSize? = null,
    val preWildShapeAbilities: Map<Ability, Int>? = null,
    val hexTargetId: String? = null,
    val shillelaghActive: Boolean = false,
    val baned: Boolean = false,
    val faerieFireMarked: Boolean = false,
    val heroismSourceActorId: String? = null,
) {
    val isAlive: Boolean get() = currentHp > 0 && !isDead
    val isBloodied: Boolean get() = currentHp <= maxHp / 2
    val effectiveAc: Int
        get() = ac + shieldAcBonus + shieldOfFaithBonus + (if (hasted) 2 else 0) - (if (slowSpellActive) 2 else 0)
    val effectiveResistances: Set<DamageType>
        get() = damageResistances + temporaryResistances + if (raging) {
            setOf(DamageType.BLUDGEONING, DamageType.PIERCING, DamageType.SLASHING)
        } else {
            emptySet()
        }
    val effectiveSize: CreatureSize get() = if (largeFormActive && size < CreatureSize.LARGE) CreatureSize.LARGE else size
    val effectiveSpeedFt: Int
        get() {
            val base = (speedFt + (if (largeFormActive) 10 else 0) - (if (slowed) 10 else 0)).coerceAtLeast(0)
            return if (stunningStrikeGrazedByActorId != null) base / 2 else base
        }
    val isDying: Boolean get() = faction == Faction.PARTY && currentHp == 0 && !isDead && !isStabilized
    val canTakeReaction: Boolean get() = economy.reactionAvailable && !isIncapacitated && !slowSpellActive && isAlive
    val isIncapacitated: Boolean
        get() = Condition.INCAPACITATED in conditions ||
            Condition.PARALYZED in conditions ||
            Condition.STUNNED in conditions ||
            Condition.UNCONSCIOUS in conditions

    fun abilityMod(ability: Ability): Int = Ability.modifier(abilities[ability] ?: 10)
}

@Serializable
enum class CombatEventTone {
    STANDARD,
    ROUND_DIVIDER,
    CRIT_MOMENT,
    THREAT,
    COLLAPSE,
    RECOVERY,
    MAGIC,
}

@Serializable
data class CombatEvent(
    val narrative: String,
    val roll: D20RollBreakdown? = null,
    val damageRoll: DiceRollResult? = null,
    val glossaryRefs: List<String> = emptyList(),
    val tone: CombatEventTone = CombatEventTone.STANDARD,
)

@Serializable
sealed interface InterruptPrompt {
    @Serializable
    data class ShieldReactionPrompt(
        val defenderId: String,
        val attackerId: String,
        val incomingAttackTotal: Int,
        val currentAc: Int,
        val pendingDamage: Int,
        val damageType: DamageType,
        val attackName: String,
        val extraDamageChunks: List<PendingDamageChunk> = emptyList(),
        val onHitConditions: List<ApplyConditionEffect> = emptyList(),
        val resumeContext: MultiattackResumeContext? = null,
    ) : InterruptPrompt

    @Serializable
    data class HeroicInspirationPrompt(
        val actorId: String,
        val targetId: String,
        val weaponId: String,
        val isOffhandNick: Boolean,
        val previousRoll: D20RollBreakdown,
        val cunningStrike: CunningStrikeOption = CunningStrikeOption.NONE,
        val cleaveSecondTargetId: String? = null,
    ) : InterruptPrompt

    @Serializable
    data class UncannyDodgePrompt(
        val defenderId: String,
        val attackerId: String,
        val incomingDamage: Int,
        val damageType: DamageType,
        val attackName: String,
        val extraDamageChunks: List<PendingDamageChunk> = emptyList(),
        val onHitConditions: List<ApplyConditionEffect> = emptyList(),
        val resumeContext: MultiattackResumeContext? = null,
    ) : InterruptPrompt

    @Serializable
    data class StonesEndurancePrompt(
        val defenderId: String,
        val attackerId: String,
        val incomingDamage: Int,
        val damageType: DamageType,
        val attackName: String,
        val extraDamageChunks: List<PendingDamageChunk> = emptyList(),
        val onHitConditions: List<ApplyConditionEffect> = emptyList(),
        val resumeContext: MultiattackResumeContext? = null,
    ) : InterruptPrompt

    @Serializable
    data class StormsThunderPrompt(
        val defenderId: String,
        val attackerId: String,
        val damageTaken: Int,
        val attackName: String,
        val resumeContext: MultiattackResumeContext? = null,
    ) : InterruptPrompt

    @Serializable
    data class HellishRebukePrompt(
        val defenderId: String,
        val attackerId: String,
        val damageTaken: Int,
        val attackName: String,
        val hasInnateFreeCast: Boolean = true,
        val availableSlotLevels: List<Int> = emptyList(),
        val resumeContext: MultiattackResumeContext? = null,
    ) : InterruptPrompt

    @Serializable
    data class DivineSmitePrompt(
        val actorId: String,
        val targetId: String,
        val isCriticalHit: Boolean,
        val targetIsFiendOrUndead: Boolean,
        val hasFreeCast: Boolean,
        val availableSlotLevels: List<Int>,
    ) : InterruptPrompt

    @Serializable
    data class DeflectAttacksPrompt(
        val defenderId: String,
        val attackerId: String,
        val incomingDamage: Int,
        val damageType: DamageType,
        val attackName: String,
        val isRangedAttack: Boolean,
        val canRedirectWithFocus: Boolean,
        val extraDamageChunks: List<PendingDamageChunk> = emptyList(),
        val onHitConditions: List<ApplyConditionEffect> = emptyList(),
        val resumeContext: MultiattackResumeContext? = null,
    ) : InterruptPrompt

    @Serializable
    data class StunningStrikePrompt(
        val actorId: String,
        val targetId: String,
        val flurryResume: FlurryResumeContext? = null,
    ) : InterruptPrompt

    @Serializable
    data class CuttingWordsPrompt(
        val bardId: String,
        val defenderId: String,
        val attackerId: String,
        val incomingAttackTotal: Int,
        val currentAc: Int,
        val pendingDamage: Int,
        val damageType: DamageType,
        val attackName: String,
        val extraDamageChunks: List<PendingDamageChunk> = emptyList(),
        val onHitConditions: List<ApplyConditionEffect> = emptyList(),
        val resumeContext: MultiattackResumeContext? = null,
    ) : InterruptPrompt

    @Serializable
    data class BardicInspirationPrompt(
        val actorId: String,
        val targetId: String,
        val weaponId: String,
        val isOffhandNick: Boolean,
        val previousRoll: D20RollBreakdown,
        val dieExpr: String,
        val cunningStrike: CunningStrikeOption = CunningStrikeOption.NONE,
        val cleaveSecondTargetId: String? = null,
    ) : InterruptPrompt
}

@Serializable
data class CombatState(
    val round: Int = 1,
    val turnIndex: Int = 0,
    val turnOrder: List<String>,
    val combatants: Map<String, Combatant>,
    val terrainTags: Set<TerrainTag> = emptySet(),
    val soloDeathRule: SoloDeathRule = SoloDeathRule.STANDARD_DELVE,
    val status: CombatStatus = CombatStatus.ACTIVE,
    val pendingPrompt: InterruptPrompt? = null,
    val totalXpEarned: Int = 0,
) {
    val activeActorId: String get() = turnOrder[turnIndex]
    val activeActor: Combatant get() = combatants.getValue(activeActorId)
    val partyMembers: List<Combatant> get() = combatants.values.filter { it.faction == Faction.PARTY }
    val enemies: List<Combatant> get() = combatants.values.filter { it.faction == Faction.ENEMY }
}

data class ResolutionResult(
    val state: CombatState,
    val events: List<CombatEvent>,
    val rejectedReason: String? = null,
)
