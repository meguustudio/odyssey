package tech.meguustudio.odyssey.engine.character

import kotlinx.serialization.Serializable
import tech.meguustudio.odyssey.engine.rules.Ability
import tech.meguustudio.odyssey.engine.rules.DamageType

@Serializable
enum class CustomRecharge {
    NONE,
    SHORT_REST,
    LONG_REST,
}

@Serializable
data class CustomWeaponEntry(
    val id: String,
    val name: String,
    val damageDice: String,
    val damageType: DamageType = DamageType.SLASHING,
    val attackAbility: Ability? = Ability.STR,
    val flatAttackBonus: Int = 0,
    val flatDamageBonus: Int = 0,
    val notes: String = "",
)

@Serializable
data class CustomFeatureEntry(
    val id: String,
    val name: String,
    val source: String = "Custom",
    val description: String = "",
    val maxUses: Int = 0,
    val usesRemaining: Int = 0,
    val rechargeOn: CustomRecharge = CustomRecharge.NONE,
) {
    val hasUsesTracker: Boolean get() = maxUses > 0

    fun spendUse(): CustomFeatureEntry =
        if (maxUses > 0 && usesRemaining > 0) copy(usesRemaining = usesRemaining - 1) else this

    fun restoreUse(): CustomFeatureEntry =
        if (maxUses > 0 && usesRemaining < maxUses) copy(usesRemaining = usesRemaining + 1) else this

    fun resetOnShortRest(): CustomFeatureEntry =
        if (maxUses > 0 && rechargeOn == CustomRecharge.SHORT_REST) copy(usesRemaining = maxUses) else this

    fun resetOnLongRest(): CustomFeatureEntry =
        if (maxUses > 0 && (rechargeOn == CustomRecharge.SHORT_REST || rechargeOn == CustomRecharge.LONG_REST)) {
            copy(usesRemaining = maxUses)
        } else {
            this
        }
}

@Serializable
data class CustomSpellEntry(
    val id: String,
    val name: String,
    val level: Int = 0,
    val castingTime: String = "1 Action",
    val range: String = "60 ft",
    val concentration: Boolean = false,
    val ritual: Boolean = false,
    val description: String = "",
) {
    init {
        require(level in 0..9) { "Custom spell level must be between 0 and 9: $level" }
    }
}

@Serializable
data class CurrencyPouch(
    val cp: Int = 0,
    val sp: Int = 0,
    val gp: Int = 0,
    val pp: Int = 0,
) {
    val totalGpEquivalent: Double
        get() = (cp / 100.0) + (sp / 10.0) + gp + (pp * 10.0)
}

@Serializable
data class DeathSaveTrack(
    val successes: Int = 0,
    val failures: Int = 0,
) {
    val isStabilized: Boolean get() = successes >= 3
    val isDead: Boolean get() = failures >= 3
}
