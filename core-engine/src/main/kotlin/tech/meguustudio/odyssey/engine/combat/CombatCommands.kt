package tech.meguustudio.odyssey.engine.combat

import tech.meguustudio.odyssey.engine.rules.ChannelDivinityMode
import tech.meguustudio.odyssey.engine.rules.CunningStrikeOption
import tech.meguustudio.odyssey.engine.rules.DamageType
import tech.meguustudio.odyssey.engine.rules.LayOnHandsMode
import tech.meguustudio.odyssey.engine.rules.MetamagicOption
import tech.meguustudio.odyssey.engine.rules.MonkFocusActionMode
import tech.meguustudio.odyssey.engine.rules.OpenHandTechnique
import tech.meguustudio.odyssey.engine.rules.UnarmedStrikeMode

sealed interface CombatCommand {
    data class WeaponAttack(
        val actorId: String,
        val targetId: String,
        val weaponId: String,
        val isOffhandNick: Boolean = false,
        val cleaveSecondTargetId: String? = null,
        val cunningStrike: CunningStrikeOption = CunningStrikeOption.NONE,
        val useGiantAncestry: Boolean = false,
    ) : CombatCommand

    data class UnarmedStrike(
        val actorId: String,
        val targetId: String,
        val mode: UnarmedStrikeMode = UnarmedStrikeMode.DAMAGE,
        val punchAndGrab: Boolean = false,
        val useGiantAncestry: Boolean = false,
    ) : CombatCommand

    data class EscapeGrapple(val actorId: String) : CombatCommand
    data class ReleaseGrapple(val actorId: String, val targetId: String) : CombatCommand
    data class BreathWeapon(
        val actorId: String,
        val targetIds: List<String> = emptyList(),
        val shape: String = "CONE",
    ) : CombatCommand

    data class DraconicFlight(val actorId: String) : CombatCommand
    data class LargeForm(val actorId: String) : CombatCommand
    data class CloudsJaunt(val actorId: String, val towardEnemy: Boolean = false) : CombatCommand

    data class CastSpell(
        val actorId: String,
        val spellId: String,
        val slotLevel: Int = 0,
        val targetId: String? = null,
        val chosenDamageType: DamageType? = null,
        val metamagic: MetamagicOption? = null,
        val carefulTargetIds: Set<String> = emptySet(),
        val secondaryTargetId: String? = null,
    ) : CombatCommand

    data class MoveZone(val actorId: String, val towardEnemy: Boolean) : CombatCommand
    data class Dash(val actorId: String) : CombatCommand
    data class Disengage(val actorId: String) : CombatCommand
    data class Dodge(val actorId: String) : CombatCommand
    data class StandUp(val actorId: String) : CombatCommand
    data class Hide(val actorId: String) : CombatCommand
    data class SteadyAim(val actorId: String) : CombatCommand
    data class ChannelDivinity(
        val actorId: String,
        val mode: ChannelDivinityMode,
        val targetId: String? = null,
        val useRadiantDamage: Boolean = true,
    ) : CombatCommand

    data class EnterRage(val actorId: String) : CombatCommand
    data class ExtendRage(val actorId: String) : CombatCommand
    data class RecklessAttack(val actorId: String) : CombatCommand
    data class LayOnHands(
        val actorId: String,
        val targetId: String,
        val mode: LayOnHandsMode = LayOnHandsMode.HEAL,
        val amount: Int = 5,
    ) : CombatCommand

    data class TransferHuntersMark(val actorId: String, val newTargetId: String) : CombatCommand
    data class HordeBreakerAttack(val actorId: String, val targetId: String) : CombatCommand
    data class BonusUnarmedStrike(
        val actorId: String,
        val targetId: String,
        val mode: UnarmedStrikeMode = UnarmedStrikeMode.DAMAGE,
        val punchAndGrab: Boolean = false,
        val useGiantAncestry: Boolean = false,
    ) : CombatCommand

    data class MonkFocusAction(
        val actorId: String,
        val mode: MonkFocusActionMode,
        val targetId: String? = null,
        val secondTargetId: String? = null,
        val openHandTechnique: OpenHandTechnique = OpenHandTechnique.NONE,
        val secondOpenHandTechnique: OpenHandTechnique? = null,
    ) : CombatCommand

    data class UncannyMetabolism(val actorId: String) : CombatCommand
    data class RespondDivineSmite(val actorId: String, val useSmite: Boolean, val slotLevel: Int = 0) : CombatCommand
    data class RespondDeflectAttacks(
        val defenderId: String,
        val useDeflect: Boolean,
        val redirectIfZero: Boolean = false,
        val redirectTargetId: String? = null,
    ) : CombatCommand

    data class RespondStunningStrike(val actorId: String, val useStunningStrike: Boolean) : CombatCommand

    data class GrantBardicInspiration(val actorId: String, val targetId: String) : CombatCommand
    data class FontOfInspirationRecover(val actorId: String, val slotLevel: Int) : CombatCommand
    data class RespondCuttingWords(
        val bardId: String,
        val useCuttingWords: Boolean,
        val reduceDamage: Boolean = false,
    ) : CombatCommand
    data class RespondBardicInspiration(val actorId: String, val useInspiration: Boolean) : CombatCommand

    data class ActivateInnateSorcery(val actorId: String) : CombatCommand
    data class FontOfMagicSlotToPoints(val actorId: String, val slotLevel: Int) : CombatCommand
    data class FontOfMagicPointsToSlot(val actorId: String, val slotLevel: Int) : CombatCommand

    data class MagicalCunning(val actorId: String) : CombatCommand
    data class BondPactWeapon(
        val actorId: String,
        val weaponId: String,
        val damageType: DamageType? = null,
    ) : CombatCommand
    data class CastArmorOfShadows(val actorId: String) : CombatCommand
    data class TransferHex(val actorId: String, val newTargetId: String) : CombatCommand

    data class WildShape(val actorId: String, val beastMonsterId: String) : CombatCommand
    data class RevertWildShape(val actorId: String) : CombatCommand
    data class BeastAttack(
        val actorId: String,
        val targetId: String,
        val actionId: String? = null,
    ) : CombatCommand
    data class WildResurgence(
        val actorId: String,
        val slotToShape: Boolean,
        val slotLevel: Int = 1,
    ) : CombatCommand
    data class LandsAid(
        val actorId: String,
        val targetIds: List<String>,
        val healTargetId: String? = null,
    ) : CombatCommand

    data class AdrenalineRush(val actorId: String) : CombatCommand
    data class RollDeathSave(val actorId: String) : CombatCommand
    data class UseConsumable(val actorId: String, val itemId: String, val targetId: String) : CombatCommand
    data class SecondWind(val actorId: String) : CombatCommand
    data class ActionSurge(val actorId: String) : CombatCommand
    data class RespondShieldReaction(val defenderId: String, val castShield: Boolean) : CombatCommand
    data class RespondHeroicInspiration(val actorId: String, val useInspiration: Boolean) : CombatCommand
    data class RespondUncannyDodge(val defenderId: String, val useUncannyDodge: Boolean) : CombatCommand
    data class RespondStonesEndurance(val defenderId: String, val useStonesEndurance: Boolean) : CombatCommand
    data class RespondStormsThunder(val defenderId: String, val useStormsThunder: Boolean) : CombatCommand
    data class RespondHellishRebuke(val defenderId: String, val castHellishRebuke: Boolean, val slotLevel: Int = 0) : CombatCommand
    data class EndTurn(val actorId: String) : CombatCommand
}
