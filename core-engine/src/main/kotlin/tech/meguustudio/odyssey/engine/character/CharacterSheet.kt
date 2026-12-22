package tech.meguustudio.odyssey.engine.character

import kotlinx.serialization.Serializable
import tech.meguustudio.odyssey.engine.dice.DiceRoller
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.rules.*

@Serializable
data class LevelUpChoices(
    val useFixedHp: Boolean = true,
    val chosenSubclassId: String? = null,
    val asiBonuses: Map<Ability, Int> = emptyMap(),
    val chosenFeatId: String? = null,
    val chosenFeatAbilityBonus: Ability? = null,
    val chosenSkillProficiencies: Set<Skill> = emptySet(),
    val newlyLearnedSpellIds: Set<String> = emptySet(),
    val newPreparedSpellIds: Set<String>? = null,
    val chosenFightingStyleId: String? = null,
    val chosenExpertiseSkill: Skill? = null,
    val chosenHunterPrey: HunterPreyChoice? = null,
    val chosenMetamagic: Set<MetamagicOption> = emptySet(),
    val chosenInvocations: Set<EldritchInvocation> = emptySet(),
    val chosenLandTerrain: LandTerrainType? = null,
    val chosenPrimalOrder: PrimalOrderChoice? = null,
)

@Serializable
data class CharacterSheet(
    val id: String,
    val name: String,
    val level: Int,
    val xp: Int,
    val classId: String,
    val subclassId: String? = null,
    val speciesId: String,
    val backgroundId: String,
    val abilityScores: Map<Ability, Int>,
    val skillProficiencies: Set<Skill>,
    val skillExpertise: Set<Skill> = emptySet(),
    val featIds: Set<String> = emptySet(),
    val equippedArmorId: String? = null,
    val equippedShield: Boolean = false,
    val mainWeaponId: String? = null,
    val offhandWeaponId: String? = null,
    val ownedWeaponIds: Set<String> = emptySet(),
    val ownedArmorIds: Set<String> = emptySet(),
    val ownsShield: Boolean = false,
    val activeMasteryWeaponIds: Set<String> = emptySet(),
    val knownSpellIds: Set<String> = emptySet(),
    val preparedSpellIds: Set<String> = emptySet(),
    val currentHp: Int,
    val maxHp: Int,
    val tempHp: Int = 0,
    val hitDiceRemaining: Int,
    val spellSlotsRemaining: Map<Int, Int> = emptyMap(),
    val featureUsesRemaining: Map<String, Int> = emptyMap(),
    val heroicInspiration: Boolean = false,
    val exhaustionLevel: Int = 0,
    val goldGp: Int = 0,
    val inventory: Map<String, Int> = emptyMap(),
    val autoAlly: Boolean = false,
    val speciesLineageId: String? = null,
    val speciesSpellAbility: Ability? = null,
    val speciesTraitUsesRemaining: Int = 0,
    val speciesFlightActive: Boolean = false,
    val largeFormUsesRemaining: Int = 0,
    val rageUsesRemaining: Int = 0,
    val layOnHandsPool: Int = 0,
    val focusPointsRemaining: Int = 0,
    val favoredEnemyFreeCasts: Int = 0,
    val paladinFreeSmiteUsed: Boolean = false,
    val rangerHunterPreyChoice: HunterPreyChoice = HunterPreyChoice.COLOSSUS_SLAYER,
    val bardicInspirationRemaining: Int = 0,
    val sorceryPointsRemaining: Int = 0,
    val innateSorceryUsesRemaining: Int = 0,
    val pactSlotsRemaining: Int = 0,
    val wildShapeUsesRemaining: Int = 0,
    val activeWildShapeBeastId: String? = null,
    val wildShapeTempHp: Int = 0,
    val metamagicChoices: Set<MetamagicOption> = emptySet(),
    val invocationChoices: Set<EldritchInvocation> = emptySet(),
    val landTerrainChoice: LandTerrainType = LandTerrainType.ARID,
    val primalOrderChoice: PrimalOrderChoice = PrimalOrderChoice.MAGICIAN,
    val pactWeaponId: String? = null,
    val pactWeaponDamageType: DamageType? = null,
    val rulesetVersion: String = "srd-5.2.1",
    val classLevels: Map<String, Int> = emptyMap(),
    val attunedItemIds: Set<String> = emptySet(),
    val deathSaveSuccesses: Int = 0,
    val deathSaveFailures: Int = 0,
    val copperPieces: Int = 0,
    val silverPieces: Int = 0,
    val platinumPieces: Int = 0,
    val activeConditions: Set<Condition> = emptySet(),
    val customWeapons: List<CustomWeaponEntry> = emptyList(),
    val customFeatures: List<CustomFeatureEntry> = emptyList(),
    val customSpells: List<CustomSpellEntry> = emptyList(),
) {
    companion object {
        const val ARENA_MAX_LEVEL = 5
        const val TABLETOP_MAX_LEVEL = 20
        const val MAX_ATTUNED_ITEMS = 3
    }

    val proficiencyBonus: Int get() = SrdMath.proficiencyBonus(level)
    val isBloodied: Boolean get() = currentHp <= maxHp / 2
    val isAlive: Boolean get() = currentHp > 0
    val currency: CurrencyPouch get() = CurrencyPouch(cp = copperPieces, sp = silverPieces, gp = goldGp, pp = platinumPieces)
    val deathSaves: DeathSaveTrack get() = DeathSaveTrack(successes = deathSaveSuccesses, failures = deathSaveFailures)

    fun effectiveClassLevels(): Map<String, Int> =
        if (classLevels.isNotEmpty()) classLevels else mapOf(classId to level)

    fun totalLevel(): Int =
        if (classLevels.isNotEmpty()) classLevels.values.sum() else level

    fun withCurrency(pouch: CurrencyPouch): CharacterSheet = copy(
        copperPieces = pouch.cp.coerceAtLeast(0),
        silverPieces = pouch.sp.coerceAtLeast(0),
        goldGp = pouch.gp.coerceAtLeast(0),
        platinumPieces = pouch.pp.coerceAtLeast(0),
    )

    fun recordDeathSave(d20Roll: Int): Pair<CharacterSheet, DeathSaveOutcome> {
        val nextSuccesses = deathSaveSuccesses.coerceIn(0, 3)
        val nextFailures = deathSaveFailures.coerceIn(0, 3)
        return when {
            d20Roll == 20 -> copy(
                currentHp = 1,
                deathSaveSuccesses = 0,
                deathSaveFailures = 0,
                activeConditions = activeConditions - Condition.UNCONSCIOUS,
            ) to DeathSaveOutcome.NATURAL_20_REVIVE
            d20Roll == 1 -> {
                val fail = (nextFailures + 2).coerceAtMost(3)
                copy(deathSaveFailures = fail) to if (fail >= 3) DeathSaveOutcome.DEAD else DeathSaveOutcome.NATURAL_1_TWO_FAILURES
            }
            d20Roll >= 10 -> {
                val succ = (nextSuccesses + 1).coerceAtMost(3)
                copy(deathSaveSuccesses = succ) to if (succ >= 3) DeathSaveOutcome.STABILIZED else DeathSaveOutcome.SUCCESS
            }
            else -> {
                val fail = (nextFailures + 1).coerceAtMost(3)
                copy(deathSaveFailures = fail) to if (fail >= 3) DeathSaveOutcome.DEAD else DeathSaveOutcome.FAILURE
            }
        }
    }

    fun resetDeathSaves(): CharacterSheet = copy(deathSaveSuccesses = 0, deathSaveFailures = 0)

    fun attuneItem(itemId: String): CharacterSheet {
        if (itemId in attunedItemIds) return this
        require(attunedItemIds.size < MAX_ATTUNED_ITEMS) {
            "Maximum of $MAX_ATTUNED_ITEMS attuned items reached"
        }
        return copy(attunedItemIds = attunedItemIds + itemId)
    }

    fun unattuneItem(itemId: String): CharacterSheet = copy(attunedItemIds = attunedItemIds - itemId)

    fun customWeaponAttackBonus(entry: CustomWeaponEntry): Int {
        val abilityBonus = entry.attackAbility?.let { abilityMod(it) } ?: 0
        return abilityBonus + proficiencyBonus + entry.flatAttackBonus
    }

    fun addCustomWeapon(entry: CustomWeaponEntry): CharacterSheet =
        copy(customWeapons = customWeapons.filterNot { it.id == entry.id } + entry)

    fun removeCustomWeapon(entryId: String): CharacterSheet =
        copy(customWeapons = customWeapons.filterNot { it.id == entryId })

    fun addCustomFeature(entry: CustomFeatureEntry): CharacterSheet =
        copy(customFeatures = customFeatures.filterNot { it.id == entry.id } + entry)

    fun removeCustomFeature(entryId: String): CharacterSheet =
        copy(customFeatures = customFeatures.filterNot { it.id == entryId })

    fun spendCustomFeatureUse(entryId: String): CharacterSheet =
        copy(customFeatures = customFeatures.map { if (it.id == entryId) it.spendUse() else it })

    fun restoreCustomFeatureUse(entryId: String): CharacterSheet =
        copy(customFeatures = customFeatures.map { if (it.id == entryId) it.restoreUse() else it })

    fun addCustomSpell(entry: CustomSpellEntry): CharacterSheet =
        copy(customSpells = customSpells.filterNot { it.id == entry.id } + entry)

    fun removeCustomSpell(entryId: String): CharacterSheet =
        copy(customSpells = customSpells.filterNot { it.id == entryId })

    fun abilityScore(ability: Ability): Int = abilityScores[ability] ?: 10
    fun abilityMod(ability: Ability): Int = Ability.modifier(abilityScore(ability))

    fun skillBonus(skill: Skill): Int {
        val base = abilityMod(skill.ability)
        val prof = when {
            skill in skillExpertise -> proficiencyBonus * 2
            skill in skillProficiencies -> proficiencyBonus
            classId == "srd:class.bard" && level >= 2 -> proficiencyBonus / 2
            else -> 0
        }
        val magicianBonus = if (
            classId == "srd:class.druid" &&
            primalOrderChoice == PrimalOrderChoice.MAGICIAN &&
            skill in setOf(Skill.ARCANA, Skill.NATURE)
        ) {
            maxOf(1, abilityMod(Ability.WIS))
        } else {
            0
        }
        return base + prof + magicianBonus
    }

    fun savingThrowBonus(ability: Ability, pack: ContentPack): Int {
        val cls = pack.classes.getValue(classId)
        val prof = if (ability in cls.savingThrows) proficiencyBonus else 0
        return abilityMod(ability) + prof
    }

    fun initiativeBonus(): Int {
        val dex = abilityMod(Ability.DEX)
        val alert = if ("srd:feat.alert" in featIds) proficiencyBonus else 0
        return dex + alert
    }

    fun armorClass(
        pack: ContentPack,
        mageArmorActive: Boolean = false,
        bonusAc: Int = 0,
    ): Int {
        val dexMod = abilityMod(Ability.DEX)
        val armor = equippedArmorId?.let { pack.armor[it] }
        val base = when {
            armor != null -> when (armor.category) {
                ArmorCategory.LIGHT -> armor.baseAc + dexMod
                ArmorCategory.MEDIUM -> armor.baseAc + minOf(dexMod, armor.maxDexBonus ?: 2)
                ArmorCategory.HEAVY -> armor.baseAc
                ArmorCategory.SHIELD -> 10 + dexMod
            }
            else -> {
                val unarmoredBase = when {
                    classId == "srd:class.barbarian" -> 10 + dexMod + abilityMod(Ability.CON)
                    classId == "srd:class.monk" && !equippedShield -> 10 + dexMod + abilityMod(Ability.WIS)
                    classId == "srd:class.sorcerer" && subclassId == "srd:subclass.draconic" && level >= 3 ->
                        10 + dexMod + abilityMod(Ability.CHA)
                    else -> 10 + dexMod
                }
                if (mageArmorActive) maxOf(13 + dexMod, unarmoredBase) else unarmoredBase
            }
        }
        val shieldBonus = if (equippedShield) 2 else 0
        val defenseBonus = if (armor != null && "srd:feat.defense" in featIds) 1 else 0
        return base + shieldBonus + defenseBonus + bonusAc
    }

    fun spellcastingAbility(pack: ContentPack): Ability? = pack.classes.getValue(classId).spellcastingAbility

    fun spellSaveDc(pack: ContentPack): Int? {
        val ab = spellcastingAbility(pack) ?: return null
        return 8 + proficiencyBonus + abilityMod(ab)
    }

    fun spellAttackBonus(pack: ContentPack): Int? {
        val ab = spellcastingAbility(pack) ?: return null
        return proficiencyBonus + abilityMod(ab)
    }

    fun maxSpellSlots(pack: ContentPack): Map<Int, Int> {
        val packSlots = pack.classes.getValue(classId).spellSlotsByLevel[level].orEmpty()
        return when {
            packSlots.isNotEmpty() -> packSlots
            classId == "srd:class.warlock" -> SrdMath.pactMagicSlots(level)
            classId in setOf("srd:class.paladin", "srd:class.ranger") -> SrdMath.halfCasterSpellSlots(level)
            else -> emptyMap()
        }
    }

    fun effectiveSpeedFt(pack: ContentPack): Int {
        var speed = SpeciesRules.speedFt(speciesId, speciesLineageId, pack.species.getValue(speciesId).speedFt)
        val armorCategory = equippedArmorId?.let { pack.armor[it]?.category }
        if (classId == "srd:class.barbarian" && level >= 5 && armorCategory != ArmorCategory.HEAVY) {
            speed += 10
        }
        if (classId == "srd:class.monk" && equippedArmorId == null && !equippedShield) {
            speed += SrdMath.monkUnarmoredMovementBonusFt(level)
        }
        return speed
    }

    fun effectiveDarkvisionFt(pack: ContentPack): Int =
        SpeciesRules.darkvisionFt(speciesId, speciesLineageId, pack.species.getValue(speciesId).darkvisionFt)

    fun hasDarkvision(pack: ContentPack): Boolean = effectiveDarkvisionFt(pack) > 0

    fun effectiveDamageResistances(pack: ContentPack): Set<DamageType> =
        SpeciesRules.damageResistances(speciesId, speciesLineageId, pack.species.getValue(speciesId).damageResistances)

    fun effectiveSpeciesSize(pack: ContentPack): CreatureSize = pack.species.getValue(speciesId).size

    fun innateSpeciesSpellIds(): Set<String> =
        SpeciesRules.innateSpellsAtLevel(speciesId, speciesLineageId, level)

    fun speciesSpellSaveDc(): Int = 8 + proficiencyBonus + abilityMod(speciesSpellAbility ?: Ability.CHA)

    fun speciesSpellAttackBonus(): Int = proficiencyBonus + abilityMod(speciesSpellAbility ?: Ability.CHA)

    fun isMonkWeapon(weaponId: String, pack: ContentPack): Boolean {
        val w = pack.weapons[weaponId] ?: return false
        return w.attackRange == AttackRange.MELEE && (
            w.category == WeaponCategory.SIMPLE ||
                (w.category == WeaponCategory.MARTIAL && WeaponProperty.LIGHT in w.properties)
            )
    }

    fun isMartialArtsActive(pack: ContentPack): Boolean =
        classId == "srd:class.monk" &&
            equippedArmorId == null &&
            !equippedShield &&
            (mainWeaponId == null || isMonkWeapon(mainWeaponId, pack)) &&
            (offhandWeaponId == null || isMonkWeapon(offhandWeaponId, pack))

    fun monkFocusSaveDc(): Int = 8 + proficiencyBonus + abilityMod(Ability.WIS)

    fun unarmedStrikeAbility(pack: ContentPack? = null): Ability {
        val martialArts = if (pack != null) {
            isMartialArtsActive(pack)
        } else {
            classId == "srd:class.monk" && equippedArmorId == null && !equippedShield
        }
        return if (martialArts && abilityMod(Ability.DEX) >= abilityMod(Ability.STR)) {
            Ability.DEX
        } else {
            Ability.STR
        }
    }

    fun unarmedStrikeAttackBonus(pack: ContentPack? = null): Int =
        abilityMod(unarmedStrikeAbility(pack)) + proficiencyBonus

    fun unarmedStrikeSaveDc(pack: ContentPack? = null): Int =
        8 + abilityMod(unarmedStrikeAbility(pack)) + proficiencyBonus

    fun breathWeaponSaveDc(): Int = 8 + abilityMod(Ability.CON) + proficiencyBonus

    fun freeHandCount(pack: ContentPack): Int {
        val mainIsTwoHanded = mainWeaponId?.let {
            WeaponProperty.TWO_HANDED in pack.weapons.getValue(it).properties
        } == true
        val mainUsed = when {
            mainIsTwoHanded -> 2
            mainWeaponId != null -> 1
            else -> 0
        }
        val offUsed = if (offhandWeaponId != null || equippedShield) 1 else 0
        return (2 - mainUsed - offUsed).coerceAtLeast(0)
    }

    fun weaponAttackAbility(weaponId: String, pack: ContentPack): Ability {
        val weapon = pack.weapons.getValue(weaponId)
        return when {
            classId == "srd:class.warlock" &&
                EldritchInvocation.PACT_OF_THE_BLADE in invocationChoices &&
                pactWeaponId == weaponId -> Ability.CHA
            weapon.attackRange == AttackRange.RANGED -> Ability.DEX
            isMartialArtsActive(pack) && isMonkWeapon(weaponId, pack) ->
                if (abilityMod(Ability.DEX) >= abilityMod(Ability.STR)) Ability.DEX else Ability.STR
            WeaponProperty.FINESSE in weapon.properties ->
                if (abilityMod(Ability.DEX) >= abilityMod(Ability.STR)) Ability.DEX else Ability.STR
            else -> Ability.STR
        }
    }

    fun weaponAttackBonus(weaponId: String, pack: ContentPack): Int {
        val weapon = pack.weapons.getValue(weaponId)
        val mod = abilityMod(weaponAttackAbility(weaponId, pack))
        val archery = if (weapon.attackRange == AttackRange.RANGED && "srd:feat.archery" in featIds) 2 else 0
        return mod + proficiencyBonus + archery
    }

    fun hasMasteryFor(weaponId: String): Boolean = weaponId in activeMasteryWeaponIds

    fun effectiveOwnedWeaponIds(): Set<String> = ownedWeaponIds + listOfNotNull(mainWeaponId, offhandWeaponId)

    fun effectiveOwnedArmorIds(): Set<String> = ownedArmorIds + listOfNotNull(equippedArmorId)

    fun effectiveOwnsShield(): Boolean = ownsShield || equippedShield

    fun maxCastableSpellLevel(pack: ContentPack): Int = maxSpellSlots(pack).keys.maxOrNull() ?: 0

    fun alwaysPreparedSubclassSpells(pack: ContentPack): Set<String> {
        val sid = subclassId ?: return emptySet()
        val packSpells = pack.classes.getValue(classId).subclasses
            .find { it.id == sid }
            ?.alwaysPreparedSpellsByLevel
            ?.filterKeys { it <= level }
            ?.values
            ?.flatten()
            ?.toSet()
            .orEmpty()
        val circleSpells = if (classId == "srd:class.druid" && sid == "srd:subclass.land" && level >= 3) {
            landTerrainChoice.spellsByLevel(level).filter { it in pack.spells }.toSet()
        } else {
            emptySet()
        }
        return packSpells + circleSpells
    }

    fun alwaysPreparedFeatureSpells(pack: ContentPack): Set<String> = buildSet {
        if (classId == "srd:class.paladin") {
            if (level >= 2 && "srd:spell.divine_smite" in pack.spells) add("srd:spell.divine_smite")
            if (level >= 5 && "srd:spell.find_steed" in pack.spells) add("srd:spell.find_steed")
        }
        if (classId == "srd:class.ranger" && "srd:spell.hunters_mark" in pack.spells) {
            add("srd:spell.hunters_mark")
        }
    }

    fun effectiveKnownSpellIds(pack: ContentPack): Set<String> {
        if (classId in setOf("srd:class.cleric", "srd:class.paladin", "srd:class.ranger", "srd:class.druid")) {
            val maxLvl = maxCastableSpellLevel(pack)
            val classSpells = pack.spells.values
                .filter { classId in it.classes && it.level <= maxLvl }
                .map { it.id }
                .toSet()
            return classSpells + preparedSpellIds + knownSpellIds
        }
        return knownSpellIds + preparedSpellIds
    }

    fun prepareSpells(newPreparedIds: Set<String>, pack: ContentPack): CharacterSheet {
        val maxCastable = maxCastableSpellLevel(pack)
        val known = effectiveKnownSpellIds(pack)
        newPreparedIds.forEach { id ->
            val spell = pack.spells[id] ?: throw IllegalArgumentException("Unknown spell '$id'")
            require(classId in spell.classes) { "${spell.name} is not on the $classId spell list" }
            require(spell.level <= maxCastable) { "${spell.name} (Lv ${spell.level}) exceeds max castable level $maxCastable" }
            if (classId == "srd:class.wizard" && spell.level >= 1) {
                require(id in known) { "${spell.name} is not in Wizard's spellbook" }
            }
        }
        val alwaysPrepared = alwaysPreparedSubclassSpells(pack) + alwaysPreparedFeatureSpells(pack)
        val slottedCount = (newPreparedIds - alwaysPrepared).count { pack.spells.getValue(it).level >= 1 }
        val limit = SrdMath.preparedSpellLimit(classId, level)
        require(slottedCount <= limit) { "Prepared leveled spells ($slottedCount) exceed limit ($limit)" }
        return copy(preparedSpellIds = newPreparedIds + alwaysPrepared)
    }

    fun equipWeapon(weaponId: String, offhand: Boolean = false, pack: ContentPack): CharacterSheet {
        val owned = effectiveOwnedWeaponIds()
        require(weaponId in owned) { "Weapon '$weaponId' is not owned" }
        val weapon = pack.weapons[weaponId] ?: throw IllegalArgumentException("Unknown weapon '$weaponId'")
        return if (offhand) {
            require(WeaponProperty.LIGHT in weapon.properties) { "${weapon.name} must have the Light property to equip offhand" }
            val mainIsTwoHanded = mainWeaponId?.let { WeaponProperty.TWO_HANDED in pack.weapons.getValue(it).properties } == true
            require(!mainIsTwoHanded) { "Cannot equip offhand weapon while wielding a Two-Handed main weapon" }
            copy(offhandWeaponId = weaponId, equippedShield = false, ownedWeaponIds = owned)
        } else {
            val isTwoHanded = WeaponProperty.TWO_HANDED in weapon.properties
            copy(
                mainWeaponId = weaponId,
                offhandWeaponId = if (isTwoHanded) null else offhandWeaponId,
                equippedShield = if (isTwoHanded) false else equippedShield,
                ownedWeaponIds = owned,
            )
        }
    }

    fun equipArmor(armorId: String?, pack: ContentPack): CharacterSheet {
        val owned = effectiveOwnedArmorIds()
        if (armorId == null) {
            return copy(equippedArmorId = null, ownedArmorIds = owned)
        }
        require(armorId in owned) { "Armor '$armorId' is not owned" }
        val armor = pack.armor[armorId] ?: throw IllegalArgumentException("Unknown armor '$armorId'")
        require(armor.category != ArmorCategory.SHIELD) { "Use toggleShield for shields" }
        return copy(equippedArmorId = armorId, ownedArmorIds = owned)
    }

    fun toggleShield(equip: Boolean, pack: ContentPack): CharacterSheet {
        val owns = effectiveOwnsShield()
        if (!equip) {
            return copy(equippedShield = false, ownsShield = owns)
        }
        require(owns) { "Hero does not own a Shield" }
        val mainIsTwoHanded = mainWeaponId?.let { WeaponProperty.TWO_HANDED in pack.weapons.getValue(it).properties } == true
        require(!mainIsTwoHanded) { "Cannot equip a Shield while wielding a Two-Handed weapon" }
        return copy(equippedShield = true, offhandWeaponId = null, ownsShield = true)
    }

    fun canLevelUp(maxLevel: Int = ARENA_MAX_LEVEL): Boolean =
        level < maxLevel && xp >= SrdMath.xpThresholdForLevel(level + 1)

    fun shortRest(
        hitDiceToSpend: Int,
        roller: DiceRoller,
        pack: ContentPack,
        newHunterPreyChoice: HunterPreyChoice? = null,
        useSorcerousRestoration: Boolean = false,
        useMagicalCunning: Boolean = false,
    ): CharacterSheet {
        val cls = pack.classes.getValue(classId)
        val spend = hitDiceToSpend.coerceIn(0, hitDiceRemaining)
        var healed = 0
        repeat(spend) {
            val roll = roller.rollDie(cls.hitDie) + abilityMod(Ability.CON)
            healed += roll.coerceAtLeast(1)
        }
        val refreshed = featureUsesRemaining.toMutableMap()
        if (classId == "srd:class.fighter") {
            refreshed["second_wind"] = SrdMath.fighterSecondWindMax(level)
            if (level >= 2) refreshed["action_surge"] = SrdMath.fighterActionSurgeMax(level)
        }
        if (classId == "srd:class.cleric" && level >= 2) {
            refreshed["channel_divinity"] = ((refreshed["channel_divinity"] ?: 0) + 1)
                .coerceAtMost(SrdMath.clericChannelDivinityMax(level))
        }
        if (classId == "srd:class.paladin" && level >= 3) {
            refreshed["channel_divinity"] = ((refreshed["channel_divinity"] ?: 0) + 1)
                .coerceAtMost(SrdMath.paladinChannelDivinityMax(level))
        }
        if (speciesId == "srd:species.orc") {
            refreshed["adrenaline_rush"] = proficiencyBonus
        }
        val nextRages = if (classId == "srd:class.barbarian") {
            (rageUsesRemaining + 1).coerceAtMost(SrdMath.barbarianMaxRages(level))
        } else {
            rageUsesRemaining
        }
        val nextFocus = if (classId == "srd:class.monk" && level >= 2) {
            SrdMath.monkFocusPointsMax(level)
        } else {
            focusPointsRemaining
        }
        val nextHunterPrey = if (classId == "srd:class.ranger" && level >= 3 && newHunterPreyChoice != null) {
            newHunterPreyChoice
        } else {
            rangerHunterPreyChoice
        }
        val nextBi = if (classId == "srd:class.bard" && level >= 5) {
            SrdMath.bardicInspirationMax(abilityMod(Ability.CHA))
        } else {
            bardicInspirationRemaining
        }
        var nextSp = sorceryPointsRemaining
        if (classId == "srd:class.sorcerer" && level >= 5 && useSorcerousRestoration && (refreshed["sorcerous_restoration"] ?: 0) > 0) {
            nextSp = (nextSp + (level / 2)).coerceAtMost(SrdMath.sorceryPointsMax(level))
            refreshed["sorcerous_restoration"] = 0
        }
        var nextSlots = spellSlotsRemaining
        var nextPactSlots = pactSlotsRemaining
        if (classId == "srd:class.warlock") {
            nextSlots = maxSpellSlots(pack)
            nextPactSlots = SrdMath.pactMagicSlotCount(level)
            if (useMagicalCunning && level >= 2 && (refreshed["magical_cunning"] ?: 0) > 0) {
                refreshed["magical_cunning"] = 0
            }
        }
        val nextWildShape = if (classId == "srd:class.druid" && level >= 2) {
            (wildShapeUsesRemaining + 1).coerceAtMost(SrdMath.wildShapeUsesMax(level))
        } else {
            wildShapeUsesRemaining
        }
        return copy(
            currentHp = (currentHp + healed).coerceAtMost(maxHp),
            hitDiceRemaining = hitDiceRemaining - spend,
            spellSlotsRemaining = nextSlots,
            featureUsesRemaining = refreshed,
            rageUsesRemaining = nextRages,
            focusPointsRemaining = nextFocus,
            rangerHunterPreyChoice = nextHunterPrey,
            bardicInspirationRemaining = nextBi,
            sorceryPointsRemaining = nextSp,
            pactSlotsRemaining = nextPactSlots,
            wildShapeUsesRemaining = nextWildShape,
            customFeatures = customFeatures.map { it.resetOnShortRest() },
        )
    }

    fun arcaneRecovery(slotLevelsToRecover: List<Int>, pack: ContentPack): CharacterSheet {
        require(classId == "srd:class.wizard") { "Only Wizards can use Arcane Recovery" }
        val uses = featureUsesRemaining["arcane_recovery"] ?: 0
        require(uses >= 1) { "Arcane Recovery already used since last Long Rest" }
        require(slotLevelsToRecover.isNotEmpty()) { "Must choose at least one spell slot to recover" }
        require(slotLevelsToRecover.all { it in 1..5 }) { "Arcane Recovery only recovers Level 1-5 spell slots" }
        val maxLevels = SrdMath.arcaneRecoveryMaxSlotLevels(level)
        require(slotLevelsToRecover.sum() <= maxLevels) { "Combined recovered slot levels cannot exceed $maxLevels" }

        val maxSlots = maxSpellSlots(pack)
        val updatedSlots = spellSlotsRemaining.toMutableMap()
        slotLevelsToRecover.forEach { slotLvl ->
            val current = updatedSlots[slotLvl] ?: 0
            val max = maxSlots[slotLvl] ?: 0
            require(current < max) { "Level $slotLvl spell slots are already full" }
            updatedSlots[slotLvl] = current + 1
        }
        return copy(
            spellSlotsRemaining = updatedSlots,
            featureUsesRemaining = featureUsesRemaining + ("arcane_recovery" to 0),
        )
    }

    fun longRest(
        pack: ContentPack,
        newMasteryWeaponIds: Set<String>? = null,
        newHunterPreyChoice: HunterPreyChoice? = null,
        newLandTerrainChoice: LandTerrainType? = null,
    ): CharacterSheet {
        val cls = pack.classes.getValue(classId)
        val maxMasteries = cls.weaponMasteryCountByLevel[level] ?: 0
        val updatedMasteries = if (newMasteryWeaponIds != null && newMasteriesAllowed(newMasteryWeaponIds, maxMasteries, pack)) {
            newMasteryWeaponIds
        } else {
            activeMasteryWeaponIds
        }
        val nextTerrain = if (classId == "srd:class.druid" && newLandTerrainChoice != null) {
            newLandTerrainChoice
        } else {
            landTerrainChoice
        }
        val updatedPrepared = if (classId == "srd:class.druid" && subclassId == "srd:subclass.land" && newLandTerrainChoice != null && level >= 3) {
            val oldTerrainSpells = landTerrainChoice.spellsByLevel(level)
            val newTerrainSpells = nextTerrain.spellsByLevel(level).filter { it in pack.spells }.toSet()
            (preparedSpellIds - oldTerrainSpells) + newTerrainSpells
        } else {
            preparedSpellIds
        }
        return copy(
            currentHp = maxHp,
            tempHp = 0,
            hitDiceRemaining = level, // 2024 RAW restores all spent Hit Point Dice on Long Rest
            spellSlotsRemaining = maxSpellSlots(pack),
            preparedSpellIds = updatedPrepared,
            featureUsesRemaining = CharacterBuilder.defaultFeatureUses(classId, speciesId, level, speciesLineageId),
            exhaustionLevel = (exhaustionLevel - 1).coerceAtLeast(0),
            heroicInspiration = heroicInspiration || (speciesId == "srd:species.human"),
            activeMasteryWeaponIds = updatedMasteries,
            speciesTraitUsesRemaining = CharacterBuilder.defaultSpeciesTraitUses(speciesId, level, speciesLineageId),
            speciesFlightActive = false,
            largeFormUsesRemaining = if (speciesId == "srd:species.goliath" && level >= 5) 1 else 0,
            rageUsesRemaining = if (classId == "srd:class.barbarian") SrdMath.barbarianMaxRages(level) else 0,
            layOnHandsPool = if (classId == "srd:class.paladin") SrdMath.paladinLayOnHandsPool(level) else 0,
            focusPointsRemaining = if (classId == "srd:class.monk") SrdMath.monkFocusPointsMax(level) else 0,
            favoredEnemyFreeCasts = if (classId == "srd:class.ranger") SrdMath.rangerFavoredEnemyCasts(level) else 0,
            paladinFreeSmiteUsed = false,
            rangerHunterPreyChoice = if (classId == "srd:class.ranger" && level >= 3 && newHunterPreyChoice != null) {
                newHunterPreyChoice
            } else {
                rangerHunterPreyChoice
            },
            bardicInspirationRemaining = if (classId == "srd:class.bard") SrdMath.bardicInspirationMax(abilityMod(Ability.CHA)) else 0,
            sorceryPointsRemaining = if (classId == "srd:class.sorcerer") SrdMath.sorceryPointsMax(level) else 0,
            innateSorceryUsesRemaining = if (classId == "srd:class.sorcerer") SrdMath.innateSorceryMaxUses() else 0,
            pactSlotsRemaining = if (classId == "srd:class.warlock") SrdMath.pactMagicSlotCount(level) else 0,
            wildShapeUsesRemaining = if (classId == "srd:class.druid") SrdMath.wildShapeUsesMax(level) else 0,
            activeWildShapeBeastId = null,
            wildShapeTempHp = 0,
            landTerrainChoice = nextTerrain,
            deathSaveSuccesses = 0,
            deathSaveFailures = 0,
            customFeatures = customFeatures.map { it.resetOnLongRest() },
        )
    }

    private fun newMasteriesAllowed(ids: Set<String>, maxCount: Int, pack: ContentPack): Boolean =
        ids.size <= maxCount && ids.all { it in pack.weapons }

    fun levelUp(
        pack: ContentPack,
        useFixedHp: Boolean = true,
        roller: DiceRoller? = null,
        chosenSubclassId: String? = null,
        choices: LevelUpChoices? = null,
        maxLevel: Int = TABLETOP_MAX_LEVEL,
    ): CharacterSheet {
        require(level < maxLevel) { "Maximum supported level is $maxLevel" }
        val nextLevel = level + 1
        val cls = pack.classes.getValue(classId)
        val sp = pack.species.getValue(speciesId)

        val effectiveUseFixed = choices?.useFixedHp ?: useFixedHp
        val hpDieGain = if (effectiveUseFixed || roller == null) {
            cls.fixedHpPerLevel
        } else {
            roller.rollDie(cls.hitDie)
        }

        var updatedAbilities = abilityScores
        var updatedFeats = featIds
        var updatedSkills = skillProficiencies
        var updatedExpertise = skillExpertise
        var updatedHunterPrey = rangerHunterPreyChoice
        var updatedMetamagic = metamagicChoices
        var updatedInvocations = invocationChoices
        var updatedLandTerrain = landTerrainChoice

        if (nextLevel == 2) {
            if (classId == "srd:class.paladin") {
                val styleId = choices?.chosenFightingStyleId?.takeIf { it in pack.feats }
                    ?: "srd:feat.defense".takeIf { it in pack.feats }
                if (styleId != null) updatedFeats = updatedFeats + styleId
            }
            if (classId == "srd:class.ranger") {
                val styleId = choices?.chosenFightingStyleId?.takeIf { it in pack.feats }
                    ?: "srd:feat.archery".takeIf { it in pack.feats }
                if (styleId != null) updatedFeats = updatedFeats + styleId
                val expertPick = choices?.chosenExpertiseSkill
                    ?.takeIf { it in updatedSkills && it !in updatedExpertise }
                    ?: updatedSkills.firstOrNull { it !in updatedExpertise }
                if (expertPick != null) updatedExpertise = updatedExpertise + expertPick
            }
            if (classId == "srd:class.bard") {
                val firstPick = choices?.chosenExpertiseSkill
                    ?.takeIf { it in updatedSkills && it !in updatedExpertise }
                    ?: updatedSkills.firstOrNull { it !in updatedExpertise }
                if (firstPick != null) updatedExpertise = updatedExpertise + firstPick
                val secondPick = updatedSkills.firstOrNull { it !in updatedExpertise }
                if (secondPick != null) updatedExpertise = updatedExpertise + secondPick
            }
            if (classId == "srd:class.sorcerer") {
                val picked = choices?.chosenMetamagic.orEmpty()
                updatedMetamagic = (updatedMetamagic + picked).take(2).toSet().ifEmpty {
                    setOf(MetamagicOption.QUICKENED, MetamagicOption.EMPOWERED)
                }
            }
            if (classId == "srd:class.warlock") {
                val desired = choices?.chosenInvocations.orEmpty()
                val defaults = listOf(
                    EldritchInvocation.AGONIZING_BLAST,
                    EldritchInvocation.REPELLING_BLAST,
                    EldritchInvocation.ARMOR_OF_SHADOWS,
                    EldritchInvocation.PACT_OF_THE_BLADE,
                )
                updatedInvocations = (updatedInvocations + desired + defaults)
                    .take(SrdMath.warlockInvocationsCount(nextLevel))
                    .toSet()
            }
        }

        if (nextLevel == 3) {
            if (classId == "srd:class.barbarian") {
                val extraSkill = choices?.chosenSkillProficiencies
                    ?.firstOrNull { it in cls.skillPool && it !in updatedSkills }
                    ?: cls.skillPool.firstOrNull { it !in updatedSkills }
                if (extraSkill != null) updatedSkills = updatedSkills + extraSkill
            }
            if (classId == "srd:class.ranger" && choices?.chosenHunterPrey != null) {
                updatedHunterPrey = choices.chosenHunterPrey
            }
            if (classId == "srd:class.bard") {
                val requested = choices?.chosenSkillProficiencies?.filter { it !in updatedSkills }.orEmpty()
                val fallback = Skill.entries.filter { it !in updatedSkills && it !in requested }
                updatedSkills = updatedSkills + (requested + fallback).take(3)
            }
            if (classId == "srd:class.druid" && choices?.chosenLandTerrain != null) {
                updatedLandTerrain = choices.chosenLandTerrain
            }
        }

        if (nextLevel in setOf(5, 7, 9, 12, 15, 18) && classId == "srd:class.warlock") {
            val desired = choices?.chosenInvocations.orEmpty()
            val defaults = listOf(
                EldritchInvocation.AGONIZING_BLAST,
                EldritchInvocation.REPELLING_BLAST,
                EldritchInvocation.ARMOR_OF_SHADOWS,
                EldritchInvocation.PACT_OF_THE_BLADE,
            )
            updatedInvocations = (updatedInvocations + desired + defaults)
                .take(SrdMath.warlockInvocationsCount(nextLevel))
                .toSet()
        }

        if (nextLevel == 10 && classId == "srd:class.sorcerer" && choices?.chosenMetamagic?.isNotEmpty() == true) {
            updatedMetamagic = (updatedMetamagic + choices.chosenMetamagic).take(4).toSet()
        }
        if (nextLevel == 17 && classId == "srd:class.sorcerer" && choices?.chosenMetamagic?.isNotEmpty() == true) {
            updatedMetamagic = (updatedMetamagic + choices.chosenMetamagic).take(6).toSet()
        }

        if (SrdMath.isAsiLevel(classId, nextLevel) && choices != null) {
            require(!(choices.asiBonuses.isNotEmpty() && choices.chosenFeatId != null)) {
                "Level $nextLevel ASI and Feat selection are mutually exclusive"
            }
            if (choices.asiBonuses.isNotEmpty()) {
                require(choices.asiBonuses.values.sum() == 2 && choices.asiBonuses.values.all { it in 1..2 }) {
                    "ASI bonuses must total +2 (each +1 or +2)"
                }
                val nextScores = updatedAbilities.toMutableMap()
                choices.asiBonuses.forEach { (ab, bonus) ->
                    val current = nextScores[ab] ?: 10
                    require(current + bonus <= 20) { "ASI cannot raise $ab above 20" }
                    nextScores[ab] = current + bonus
                }
                updatedAbilities = nextScores
            }
            if (choices.chosenFeatId != null) {
                val feat = pack.feats[choices.chosenFeatId]
                    ?: throw IllegalArgumentException("Unknown feat '${choices.chosenFeatId}'")
                val allowedCategories = if (nextLevel == 19) {
                    setOf("ORIGIN", "GENERAL", "EPIC_BOON")
                } else {
                    setOf("ORIGIN", "GENERAL")
                }
                require(feat.category in allowedCategories) {
                    "${feat.name} is not eligible at Level $nextLevel"
                }
                require(feat.repeatable || feat.id !in updatedFeats) {
                    "${feat.name} is not repeatable and is already taken"
                }
                updatedFeats = updatedFeats + feat.id
                if (feat.id == "srd:feat.skilled") {
                    updatedSkills = updatedSkills + choices.chosenSkillProficiencies.take(3)
                }
                if (feat.category == "EPIC_BOON" && choices.chosenFeatAbilityBonus != null) {
                    val ab = choices.chosenFeatAbilityBonus
                    val current = updatedAbilities[ab] ?: 10
                    require(current + 1 <= 30) { "${feat.name} cannot raise $ab above 30" }
                    updatedAbilities = updatedAbilities + (ab to (current + 1))
                }
                if (feat.id == "srd:feat.grappler") {
                    val strScore = updatedAbilities[Ability.STR] ?: 10
                    val dexScore = updatedAbilities[Ability.DEX] ?: 10
                    require(strScore >= 13 || dexScore >= 13) {
                        "Grappler requires Strength or Dexterity 13+"
                    }
                    val bonusAbility = choices.chosenFeatAbilityBonus ?: if (strScore >= dexScore && strScore < 20) {
                        Ability.STR
                    } else {
                        Ability.DEX
                    }
                    require(bonusAbility in setOf(Ability.STR, Ability.DEX)) {
                        "Grappler ability bonus must be Strength or Dexterity"
                    }
                    val current = updatedAbilities[bonusAbility] ?: 10
                    require(current + 1 <= 20) { "Grappler cannot raise $bonusAbility above 20" }
                    updatedAbilities = updatedAbilities + (bonusAbility to (current + 1))
                }
            }
        }

        if (nextLevel == 20 && classId == "srd:class.barbarian") {
            val str = ((updatedAbilities[Ability.STR] ?: 10) + 4).coerceAtMost(25)
            val con = ((updatedAbilities[Ability.CON] ?: 10) + 4).coerceAtMost(25)
            updatedAbilities = updatedAbilities + (Ability.STR to str) + (Ability.CON to con)
        }

        val resolvedSubclassId = when {
            subclassId != null -> subclassId
            nextLevel >= 3 -> choices?.chosenSubclassId ?: chosenSubclassId ?: cls.subclasses.firstOrNull()?.id
            else -> null
        }

        val draconicHpBonus = if (classId == "srd:class.sorcerer" && resolvedSubclassId == "srd:subclass.draconic") {
            when {
                nextLevel == 3 -> 3
                nextLevel > 3 -> 1
                else -> 0
            }
        } else {
            0
        }

        val oldConMod = abilityMod(Ability.CON)
        val newConMod = Ability.modifier(updatedAbilities[Ability.CON] ?: 10)
        val retroactiveConHp = (newConMod - oldConMod).coerceAtLeast(0) * level
        val hpGain = (hpDieGain + newConMod + sp.hpBonusPerLevel).coerceAtLeast(1) + retroactiveConHp + draconicHpBonus

        val nextSlots = cls.spellSlotsByLevel[nextLevel].orEmpty().ifEmpty {
            when (classId) {
                "srd:class.warlock" -> SrdMath.pactMagicSlots(nextLevel)
                "srd:class.paladin", "srd:class.ranger" -> SrdMath.halfCasterSpellSlots(nextLevel)
                else -> emptyMap()
            }
        }
        val maxCastableAtNext = nextSlots.keys.maxOrNull() ?: 0
        val newlyLearned = choices?.newlyLearnedSpellIds.orEmpty()
        newlyLearned.forEach { spellId ->
            val spell = pack.spells[spellId] ?: throw IllegalArgumentException("Unknown spell '$spellId'")
            require(classId in spell.classes) { "${spell.name} is not on the $classId spell list" }
            require(spell.level <= maxCastableAtNext) { "${spell.name} (Lv ${spell.level}) exceeds Level $nextLevel max castable level $maxCastableAtNext" }
        }

        val packBonusSpells = resolvedSubclassId
            ?.let { sid -> cls.subclasses.find { it.id == sid } }
            ?.alwaysPreparedSpellsByLevel
            ?.filterKeys { it <= nextLevel }
            ?.values
            ?.flatten()
            ?.toSet()
            .orEmpty()
        val landBonusSpells = if (classId == "srd:class.druid" && resolvedSubclassId == "srd:subclass.land" && nextLevel >= 3) {
            updatedLandTerrain.spellsByLevel(nextLevel).filter { it in pack.spells }.toSet()
        } else {
            emptySet()
        }
        val bonusSpells = packBonusSpells + landBonusSpells

        val featureSpells = copy(level = nextLevel).alwaysPreparedFeatureSpells(pack)
        val updatedKnown = knownSpellIds + preparedSpellIds + newlyLearned + bonusSpells + featureSpells
        val nextChaMod = Ability.modifier(updatedAbilities[Ability.CHA] ?: 10)

        val baseSheet = copy(
            level = nextLevel,
            classLevels = mapOf(classId to nextLevel),
            subclassId = resolvedSubclassId,
            abilityScores = updatedAbilities,
            skillProficiencies = updatedSkills,
            skillExpertise = updatedExpertise,
            featIds = updatedFeats,
            maxHp = maxHp + hpGain,
            currentHp = currentHp + hpGain,
            hitDiceRemaining = hitDiceRemaining + 1,
            spellSlotsRemaining = nextSlots,
            knownSpellIds = updatedKnown,
            preparedSpellIds = preparedSpellIds + bonusSpells + featureSpells + newlyLearned,
            featureUsesRemaining = CharacterBuilder.defaultFeatureUses(classId, speciesId, nextLevel, speciesLineageId),
            speciesTraitUsesRemaining = CharacterBuilder.defaultSpeciesTraitUses(speciesId, nextLevel, speciesLineageId),
            largeFormUsesRemaining = if (speciesId == "srd:species.goliath" && nextLevel >= 5) 1 else 0,
            rageUsesRemaining = if (classId == "srd:class.barbarian") SrdMath.barbarianMaxRages(nextLevel) else 0,
            layOnHandsPool = if (classId == "srd:class.paladin") SrdMath.paladinLayOnHandsPool(nextLevel) else 0,
            focusPointsRemaining = if (classId == "srd:class.monk") SrdMath.monkFocusPointsMax(nextLevel) else 0,
            favoredEnemyFreeCasts = if (classId == "srd:class.ranger") SrdMath.rangerFavoredEnemyCasts(nextLevel) else 0,
            paladinFreeSmiteUsed = false,
            rangerHunterPreyChoice = updatedHunterPrey,
            bardicInspirationRemaining = if (classId == "srd:class.bard") SrdMath.bardicInspirationMax(nextChaMod) else 0,
            sorceryPointsRemaining = if (classId == "srd:class.sorcerer") SrdMath.sorceryPointsMax(nextLevel) else 0,
            innateSorceryUsesRemaining = if (classId == "srd:class.sorcerer") SrdMath.innateSorceryMaxUses() else 0,
            pactSlotsRemaining = if (classId == "srd:class.warlock") SrdMath.pactMagicSlotCount(nextLevel) else 0,
            wildShapeUsesRemaining = if (classId == "srd:class.druid") SrdMath.wildShapeUsesMax(nextLevel) else 0,
            metamagicChoices = updatedMetamagic,
            invocationChoices = updatedInvocations,
            landTerrainChoice = updatedLandTerrain,
        )

        val customPrepared = choices?.newPreparedSpellIds
        return if (customPrepared != null) {
            baseSheet.prepareSpells(customPrepared, pack)
        } else {
            baseSheet
        }
    }
}

object CharacterBuilder {
    val STANDARD_ARRAY: List<Int> = listOf(15, 14, 13, 12, 10, 8)

    fun rollAbilityArray(roller: DiceRoller): List<Int> = List(6) {
        val dice = List(4) { roller.rollDie(6) }.sortedDescending()
        dice.take(3).sum()
    }.sortedDescending()

    fun recommendedAssignment(classId: String, array: List<Int>): Map<Ability, Int> {
        val sorted = array.sortedDescending()
        val order = when (classId) {
            "srd:class.fighter" -> listOf(Ability.STR, Ability.CON, Ability.DEX, Ability.WIS, Ability.CHA, Ability.INT)
            "srd:class.barbarian" -> listOf(Ability.STR, Ability.CON, Ability.DEX, Ability.WIS, Ability.CHA, Ability.INT)
            "srd:class.paladin" -> listOf(Ability.STR, Ability.CHA, Ability.CON, Ability.WIS, Ability.DEX, Ability.INT)
            "srd:class.ranger" -> listOf(Ability.DEX, Ability.WIS, Ability.CON, Ability.STR, Ability.INT, Ability.CHA)
            "srd:class.monk" -> listOf(Ability.DEX, Ability.WIS, Ability.CON, Ability.STR, Ability.INT, Ability.CHA)
            "srd:class.rogue" -> listOf(Ability.DEX, Ability.CON, Ability.INT, Ability.WIS, Ability.CHA, Ability.STR)
            "srd:class.cleric" -> listOf(Ability.WIS, Ability.CON, Ability.STR, Ability.CHA, Ability.DEX, Ability.INT)
            "srd:class.wizard" -> listOf(Ability.INT, Ability.DEX, Ability.CON, Ability.WIS, Ability.CHA, Ability.STR)
            "srd:class.bard" -> listOf(Ability.CHA, Ability.DEX, Ability.CON, Ability.WIS, Ability.INT, Ability.STR)
            "srd:class.sorcerer" -> listOf(Ability.CHA, Ability.CON, Ability.DEX, Ability.WIS, Ability.INT, Ability.STR)
            "srd:class.warlock" -> listOf(Ability.CHA, Ability.CON, Ability.DEX, Ability.WIS, Ability.INT, Ability.STR)
            "srd:class.druid" -> listOf(Ability.WIS, Ability.CON, Ability.DEX, Ability.INT, Ability.CHA, Ability.STR)
            else -> Ability.entries
        }
        return order.zip(sorted).toMap()
    }

    fun createCustom(
        name: String,
        classId: String,
        speciesId: String,
        backgroundId: String,
        baseAbilities: Map<Ability, Int>,
        backgroundBonuses: Map<Ability, Int>,
        pack: ContentPack,
        fightingStyleId: String? = null,
        chosenSkillProficiencies: Set<Skill>? = null,
        instanceId: String = "hero_custom",
        speciesLineageId: String? = null,
        speciesSpellAbility: Ability? = null,
        startingPreparedSpellIds: Set<String>? = null,
        invocationChoices: Set<EldritchInvocation> = emptySet(),
        landTerrainChoice: LandTerrainType = LandTerrainType.ARID,
        primalOrderChoice: PrimalOrderChoice = PrimalOrderChoice.MAGICIAN,
    ): CharacterSheet {
        val cls = pack.classes.getValue(classId)
        val species = pack.species.getValue(speciesId)
        val bg = pack.backgrounds.getValue(backgroundId)
        require(speciesSpellAbility == null || speciesSpellAbility in setOf(Ability.INT, Ability.WIS, Ability.CHA)) {
            "Species spellcasting ability must be INT, WIS, or CHA"
        }

        // Validate 2024 Background ASI rule: total bonus <= 3, each bonus in 1..2, only on allowed abilities
        require(backgroundBonuses.values.sum() <= 3) { "Background ability bonuses cannot exceed +3 total" }
        backgroundBonuses.forEach { (ab, bonus) ->
            require(ab in bg.abilityScoreOptions) { "$ab is not an allowed ability for ${bg.name}" }
            require(bonus in 0..2) { "Single ability bonus must be 0..2" }
        }

        val finalAbilities = Ability.entries.associateWith { ab ->
            ((baseAbilities[ab] ?: 10) + (backgroundBonuses[ab] ?: 0)).coerceIn(3, 20)
        }
        val conMod = Ability.modifier(finalAbilities.getValue(Ability.CON))
        val level1Hp = (cls.hitDie + conMod + species.hpBonusPerLevel).coerceAtLeast(1)

        val classSkills = chosenSkillProficiencies
            ?.filter { it in cls.skillPool }
            ?.take(cls.skillChoiceCount)
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
            ?: cls.skillPool.take(cls.skillChoiceCount).toSet()
        val skills = (bg.skillProficiencies + classSkills).toSet()
        val expertise = if (cls.id == "srd:class.rogue") skills.take(2).toSet() else emptySet()

        val resolvedFightingStyle = if (cls.id == "srd:class.fighter") {
            fightingStyleId?.takeIf { it in pack.feats } ?: "srd:feat.defense"
        } else null

        val feats = buildSet {
            add(bg.originFeatId)
            if (resolvedFightingStyle != null) add(resolvedFightingStyle)
            if (species.id == "srd:species.human") add("srd:feat.skilled")
        }

        val allGear = cls.startingEquipmentIds + bg.startingEquipmentIds
        val ownedArmor = allGear.filter { id -> pack.armor[id]?.category != ArmorCategory.SHIELD && id in pack.armor }.toSet()
        val armorId = ownedArmor.firstOrNull()
        val hasShield = "srd:armor.shield" in allGear
        val weapons = allGear.filter { it in pack.weapons }
        val mainWeapon = weapons.firstOrNull()
        val offhandWeapon = if (!hasShield) {
            weapons.drop(1).firstOrNull { WeaponProperty.LIGHT in pack.weapons.getValue(it).properties }
        } else null

        val maxMasteries = cls.weaponMasteryCountByLevel[1] ?: 0
        val activeMasteries = weapons.distinct().take(maxMasteries).toSet()

        val isHalfCaster = cls.id in setOf("srd:class.paladin", "srd:class.ranger")
        val alwaysFeatureSpells = buildSet {
            if (cls.id == "srd:class.ranger" && "srd:spell.hunters_mark" in pack.spells) {
                add("srd:spell.hunters_mark")
            }
        }
        val startingSpells = if (startingPreparedSpellIds != null && cls.spellcastingAbility != null) {
            val valid = startingPreparedSpellIds.filter { id ->
                val sp = pack.spells[id]
                sp != null && cls.id in sp.classes && sp.level <= 1
            }.toSet()
            valid + alwaysFeatureSpells
        } else if (isHalfCaster) {
            val picked = pack.spells.values
                .filter { cls.id in it.classes && it.level == 1 && it.id !in alwaysFeatureSpells }
                .sortedBy { it.id }
                .take(SrdMath.preparedSpellLimit(cls.id, 1))
                .map { it.id }
                .toSet()
            picked + alwaysFeatureSpells
        } else {
            pack.spells.values
                .filter { cls.id in it.classes && it.level <= 1 }
                .sortedBy { it.level }
                .take(if (cls.spellcastingAbility != null) 6 else 0)
                .map { it.id }
                .toSet()
        }
        val startingSlots = cls.spellSlotsByLevel[1].orEmpty().ifEmpty {
            when {
                cls.id == "srd:class.warlock" -> SrdMath.pactMagicSlots(1)
                isHalfCaster -> SrdMath.halfCasterSpellSlots(1)
                else -> emptyMap()
            }
        }
        val chaMod = Ability.modifier(finalAbilities.getValue(Ability.CHA))
        val initialInvocations = if (cls.id == "srd:class.warlock") {
            invocationChoices.take(1).toSet().ifEmpty { setOf(EldritchInvocation.PACT_OF_THE_BLADE) }
        } else {
            emptySet()
        }

        return CharacterSheet(
            id = instanceId,
            name = name.trim().ifEmpty { "Adventurer" },
            level = 1,
            xp = 0,
            classId = cls.id,
            classLevels = mapOf(cls.id to 1),
            subclassId = null,
            speciesId = species.id,
            backgroundId = bg.id,
            abilityScores = finalAbilities,
            skillProficiencies = skills,
            skillExpertise = expertise,
            featIds = feats,
            equippedArmorId = armorId,
            equippedShield = hasShield,
            mainWeaponId = mainWeapon,
            offhandWeaponId = offhandWeapon,
            ownedWeaponIds = weapons.toSet(),
            ownedArmorIds = ownedArmor,
            ownsShield = hasShield,
            activeMasteryWeaponIds = activeMasteries,
            knownSpellIds = startingSpells,
            preparedSpellIds = startingSpells,
            currentHp = level1Hp,
            maxHp = level1Hp,
            hitDiceRemaining = 1,
            spellSlotsRemaining = startingSlots,
            featureUsesRemaining = defaultFeatureUses(cls.id, species.id, 1, speciesLineageId),
            heroicInspiration = (species.id == "srd:species.human"),
            goldGp = bg.startingGoldGp,
            inventory = mapOf("srd:item.potion_of_healing" to 1, "srd:item.torch" to 2),
            speciesLineageId = speciesLineageId,
            speciesSpellAbility = speciesSpellAbility,
            speciesTraitUsesRemaining = defaultSpeciesTraitUses(species.id, 1, speciesLineageId),
            largeFormUsesRemaining = 0,
            rageUsesRemaining = if (cls.id == "srd:class.barbarian") SrdMath.barbarianMaxRages(1) else 0,
            layOnHandsPool = if (cls.id == "srd:class.paladin") SrdMath.paladinLayOnHandsPool(1) else 0,
            focusPointsRemaining = if (cls.id == "srd:class.monk") SrdMath.monkFocusPointsMax(1) else 0,
            favoredEnemyFreeCasts = if (cls.id == "srd:class.ranger") SrdMath.rangerFavoredEnemyCasts(1) else 0,
            paladinFreeSmiteUsed = false,
            rangerHunterPreyChoice = HunterPreyChoice.COLOSSUS_SLAYER,
            bardicInspirationRemaining = if (cls.id == "srd:class.bard") SrdMath.bardicInspirationMax(chaMod) else 0,
            sorceryPointsRemaining = 0,
            innateSorceryUsesRemaining = if (cls.id == "srd:class.sorcerer") SrdMath.innateSorceryMaxUses() else 0,
            pactSlotsRemaining = if (cls.id == "srd:class.warlock") SrdMath.pactMagicSlotCount(1) else 0,
            wildShapeUsesRemaining = 0,
            invocationChoices = initialInvocations,
            landTerrainChoice = landTerrainChoice,
            primalOrderChoice = primalOrderChoice,
        )
    }

    fun fromPregen(pregenId: String, pack: ContentPack, instanceId: String = pregenId): CharacterSheet {
        val pregen = pack.encounters.pregenHeroes.find { it.id == pregenId }
            ?: throw IllegalArgumentException("Unknown pregen hero '$pregenId'")
        val cls = pack.classes.getValue(pregen.classId)
        val species = pack.species.getValue(pregen.speciesId)
        val bg = pack.backgrounds.getValue(pregen.backgroundId)

        val finalAbilities = Ability.entries.associateWith { ab ->
            ((pregen.baseAbilities[ab] ?: 10) + (pregen.backgroundBonuses[ab] ?: 0)).coerceAtMost(20)
        }
        val conMod = Ability.modifier(finalAbilities.getValue(Ability.CON))
        val level1Hp = (cls.hitDie + conMod + species.hpBonusPerLevel).coerceAtLeast(1)

        val skills = (bg.skillProficiencies + cls.skillPool.take(cls.skillChoiceCount)).toSet()
        val expertise = if (cls.id == "srd:class.rogue") setOf(Skill.STEALTH, Skill.SLEIGHT_OF_HAND) else emptySet()

        val feats = buildSet {
            add(bg.originFeatId)
            if (pregen.fightingStyleId != null) add(pregen.fightingStyleId)
            if (species.id == "srd:species.human") add("srd:feat.skilled")
        }

        val allGear = cls.startingEquipmentIds + bg.startingEquipmentIds
        val ownedArmor = allGear.filter { id -> pack.armor[id]?.category != ArmorCategory.SHIELD && id in pack.armor }.toSet()
        val armorId = ownedArmor.firstOrNull()
        val hasShield = "srd:armor.shield" in allGear
        val weapons = allGear.filter { it in pack.weapons }
        val mainWeapon = weapons.firstOrNull()
        val offhandWeapon = if (!hasShield) {
            weapons.drop(1).firstOrNull { WeaponProperty.LIGHT in pack.weapons.getValue(it).properties }
        } else {
            null
        }

        val startingSlots = cls.spellSlotsByLevel[1].orEmpty().ifEmpty {
            when (cls.id) {
                "srd:class.warlock" -> SrdMath.pactMagicSlots(1)
                "srd:class.paladin", "srd:class.ranger" -> SrdMath.halfCasterSpellSlots(1)
                else -> emptyMap()
            }
        }
        val chaMod = Ability.modifier(finalAbilities.getValue(Ability.CHA))
        val alwaysFeatureSpells = if (cls.id == "srd:class.ranger" && "srd:spell.hunters_mark" in pack.spells) {
            setOf("srd:spell.hunters_mark")
        } else {
            emptySet()
        }
        val prepared = pregen.preparedSpellIds.toSet() + alwaysFeatureSpells

        return CharacterSheet(
            id = instanceId,
            name = pregen.name,
            level = 1,
            xp = 0,
            classId = cls.id,
            classLevels = mapOf(cls.id to 1),
            subclassId = null,
            speciesId = species.id,
            backgroundId = bg.id,
            abilityScores = finalAbilities,
            skillProficiencies = skills,
            skillExpertise = expertise,
            featIds = feats,
            equippedArmorId = armorId,
            equippedShield = hasShield,
            mainWeaponId = mainWeapon,
            offhandWeaponId = offhandWeapon,
            ownedWeaponIds = weapons.toSet(),
            ownedArmorIds = ownedArmor,
            ownsShield = hasShield,
            activeMasteryWeaponIds = pregen.activeMasteryWeapons.toSet(),
            knownSpellIds = prepared,
            preparedSpellIds = prepared,
            currentHp = level1Hp,
            maxHp = level1Hp,
            hitDiceRemaining = 1,
            spellSlotsRemaining = startingSlots,
            featureUsesRemaining = defaultFeatureUses(cls.id, species.id, 1, pregen.speciesLineageId),
            heroicInspiration = (species.id == "srd:species.human"),
            goldGp = bg.startingGoldGp,
            inventory = mapOf("srd:item.potion_of_healing" to 1, "srd:item.torch" to 2),
            speciesLineageId = pregen.speciesLineageId,
            speciesSpellAbility = pregen.speciesSpellAbility,
            speciesTraitUsesRemaining = defaultSpeciesTraitUses(species.id, 1, pregen.speciesLineageId),
            largeFormUsesRemaining = 0,
            rageUsesRemaining = if (cls.id == "srd:class.barbarian") SrdMath.barbarianMaxRages(1) else 0,
            layOnHandsPool = if (cls.id == "srd:class.paladin") SrdMath.paladinLayOnHandsPool(1) else 0,
            focusPointsRemaining = if (cls.id == "srd:class.monk") SrdMath.monkFocusPointsMax(1) else 0,
            favoredEnemyFreeCasts = if (cls.id == "srd:class.ranger") SrdMath.rangerFavoredEnemyCasts(1) else 0,
            paladinFreeSmiteUsed = false,
            rangerHunterPreyChoice = HunterPreyChoice.COLOSSUS_SLAYER,
            bardicInspirationRemaining = if (cls.id == "srd:class.bard") SrdMath.bardicInspirationMax(chaMod) else 0,
            sorceryPointsRemaining = 0,
            innateSorceryUsesRemaining = if (cls.id == "srd:class.sorcerer") SrdMath.innateSorceryMaxUses() else 0,
            pactSlotsRemaining = if (cls.id == "srd:class.warlock") SrdMath.pactMagicSlotCount(1) else 0,
            wildShapeUsesRemaining = 0,
            invocationChoices = if (cls.id == "srd:class.warlock") setOf(EldritchInvocation.PACT_OF_THE_BLADE) else emptySet(),
        )
    }

    fun defaultSpeciesTraitUses(
        speciesId: String,
        level: Int,
        speciesLineageId: String? = null,
    ): Int = when (speciesId) {
        "srd:species.dragonborn", "srd:species.goliath", "srd:species.dwarf" -> SrdMath.proficiencyBonus(level)
        "srd:species.gnome" -> if (speciesLineageId?.lowercase() == "forest_gnome") SrdMath.proficiencyBonus(level) else 0
        else -> 0
    }

    fun defaultFeatureUses(
        classId: String,
        speciesId: String,
        level: Int,
        speciesLineageId: String? = null,
    ): Map<String, Int> = buildMap {
        if (classId == "srd:class.fighter") {
            put("second_wind", SrdMath.fighterSecondWindMax(level))
            if (level >= 2) put("action_surge", SrdMath.fighterActionSurgeMax(level))
            if (level >= 9) put("indomitable", SrdMath.fighterIndomitableMax(level))
        }
        if (classId == "srd:class.cleric" && level >= 2) {
            put("channel_divinity", SrdMath.clericChannelDivinityMax(level))
        }
        if (classId == "srd:class.paladin" && level >= 3) {
            put("channel_divinity", SrdMath.paladinChannelDivinityMax(level))
        }
        if (classId == "srd:class.monk" && level >= 2) {
            put("uncanny_metabolism", 1)
        }
        if (classId == "srd:class.wizard") {
            put("arcane_recovery", 1)
        }
        if (classId == "srd:class.warlock" && level >= 2) {
            put("magical_cunning", 1)
        }
        if (classId == "srd:class.sorcerer" && level >= 5) {
            put("sorcerous_restoration", 1)
        }
        if (classId == "srd:class.druid" && level >= 5) {
            put("wild_resurgence_slot", 1)
        }
        if (speciesId == "srd:species.orc") {
            put("adrenaline_rush", SrdMath.proficiencyBonus(level))
            put("relentless_endurance", 1)
        }
        if (speciesId == "srd:species.dragonborn" && level >= 5) {
            put("draconic_flight", 1)
        }
        SpeciesRules.innateLeveledSpells(speciesId, speciesLineageId, level).forEach { (spellId, uses) ->
            put(SpeciesRules.innateSpellUseKey(spellId), uses)
        }
    }
}
