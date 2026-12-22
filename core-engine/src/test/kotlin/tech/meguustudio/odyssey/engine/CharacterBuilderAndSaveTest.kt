package tech.meguustudio.odyssey.engine

import org.junit.Assert.*
import org.junit.Test
import tech.meguustudio.odyssey.engine.character.CharacterBuilder
import tech.meguustudio.odyssey.engine.combat.*
import tech.meguustudio.odyssey.engine.dice.DiceRoller
import tech.meguustudio.odyssey.engine.pack.ContentPackLoader
import tech.meguustudio.odyssey.engine.rules.*
import tech.meguustudio.odyssey.engine.save.SavedRunSnapshot

class CharacterBuilderAndSaveTest {

    private val pack = ContentPackLoader.loadFromClasspath("pack_srd_5_2_1_core")

    @Test
    fun `SavedRunSnapshot round-trips party, difficulty, and active combat state cleanly and rejects corrupt JSON`() {
        val hero = CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack).copy(xp = 320, goldGp = 95)
        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 42L))
        val combat = engine.startCombat(listOf(hero), listOf("srd:monster.goblin_warrior")).state

        val original = SavedRunSnapshot(
            savedAtEpochMs = 1_764_400_000_000L,
            difficulty = GameDifficulty.EXPLORER,
            turnCoachEnabled = true,
            party = listOf(hero),
            floorNumber = 3,
            roomNumber = 2,
            shortRestsUsedThisFloor = 1,
            activeScreenName = "COMBAT",
            combatState = combat,
            journalTail = listOf(CombatEvent("Round 1 begins.")),
        )

        val encoded = SavedRunSnapshot.encode(original)
        val decoded = SavedRunSnapshot.decodeOrNull(encoded)
        assertNotNull(decoded)
        assertEquals(original, decoded)
        assertNull(SavedRunSnapshot.decodeOrNull("{corrupt json"))
        assertNull(SavedRunSnapshot.decodeOrNull("""{"schemaVersion":99,"party":[]}"""))
    }

    @Test
    fun `2024 Custom Character Builder creates valid Orc Fighter with Background +2+1 and enforces rules`() {
        val base = CharacterBuilder.recommendedAssignment("srd:class.fighter", CharacterBuilder.STANDARD_ARRAY)
        val grom = CharacterBuilder.createCustom(
            name = "Grom",
            classId = "srd:class.fighter",
            speciesId = "srd:species.orc",
            backgroundId = "srd:background.soldier",
            baseAbilities = base,
            backgroundBonuses = mapOf(Ability.STR to 2, Ability.CON to 1),
            pack = pack,
            fightingStyleId = "srd:feat.great_weapon_fighting",
        )

        assertEquals("Grom", grom.name)
        assertEquals(17, grom.abilityScore(Ability.STR))
        assertEquals(15, grom.abilityScore(Ability.CON))
        assertEquals(12, grom.maxHp)
        assertTrue("srd:feat.savage_attacker" in grom.featIds)
        assertTrue("srd:feat.great_weapon_fighting" in grom.featIds)
        assertEquals(1, grom.featureUsesRemaining["relentless_endurance"])
        assertEquals(2, grom.featureUsesRemaining["adrenaline_rush"])
        assertEquals(3, grom.activeMasteryWeaponIds.size)
    }

    @Test
    fun `Heroic Inspiration prompts on missed weapon attack and consumes inspiration on reroll`() {
        val kael = CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack)
        assertTrue(kael.heroicInspiration)

        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 77L))
        val terrain = pack.encounters.terrainPresets.first().copy(startingEnemyZone = Zone.ENGAGED)
        var state = engine.startCombat(listOf(kael), listOf("srd:monster.bandit"), terrain).state
        val foeId = state.enemies.first().id
        state = state.copy(
            turnOrder = listOf(kael.id, foeId),
            turnIndex = 0,
            combatants = state.combatants + (foeId to state.combatants.getValue(foeId).copy(ac = 30)),
        )

        val missed = engine.execute(state, CombatCommand.WeaponAttack(kael.id, foeId, "srd:weapon.longsword"))
        assertTrue(missed.state.pendingPrompt is InterruptPrompt.HeroicInspirationPrompt)

        val rerolled = engine.execute(missed.state, CombatCommand.RespondHeroicInspiration(kael.id, useInspiration = true))
        assertNull(rerolled.rejectedReason)
        assertNull(rerolled.state.pendingPrompt)
        assertFalse(rerolled.state.combatants.getValue(kael.id).sheet!!.heroicInspiration)
        assertTrue(rerolled.events.any { it.roll?.rerolledWithInspiration == true })
    }
}
