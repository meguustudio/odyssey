package tech.meguustudio.odyssey.engine

import org.junit.Assert.*
import org.junit.Test
import tech.meguustudio.odyssey.engine.character.CharacterBuilder
import tech.meguustudio.odyssey.engine.combat.ZoneCombatEngine
import tech.meguustudio.odyssey.engine.dice.DiceRoller
import tech.meguustudio.odyssey.engine.pack.ContentPackLoader
import tech.meguustudio.odyssey.engine.rules.GameDifficulty
import tech.meguustudio.odyssey.engine.save.SavedRunSnapshot

class SaveMigrationV2Test {

    private val pack = ContentPackLoader.loadFromClasspath("pack_srd_5_2_1_core")

    @Test
    fun `verbatim v1 JSON fixture including mid-combat snapshot migrates cleanly to schema v2`() {
        val v1Fixture = """
        {
          "schemaVersion": 1,
          "savedAtEpochMs": 1764400000000,
          "difficulty": "BALANCED",
          "turnCoachEnabled": true,
          "party": [
            {
              "id": "srd:pregen.kael_fighter",
              "name": "Kael",
              "level": 2,
              "xp": 350,
              "classId": "srd:class.fighter",
              "speciesId": "srd:species.human",
              "backgroundId": "srd:background.soldier",
              "abilityScores": {"STR": 17, "DEX": 12, "CON": 15, "INT": 10, "WIS": 13, "CHA": 8},
              "skillProficiencies": ["ATHLETICS", "INTIMIDATION", "PERCEPTION"],
              "featIds": ["srd:feat.savage_attacker", "srd:feat.defense", "srd:feat.skilled"],
              "equippedArmorId": "srd:armor.chain_mail",
              "equippedShield": true,
              "mainWeaponId": "srd:weapon.longsword",
              "activeMasteryWeaponIds": ["srd:weapon.longsword", "srd:weapon.greatsword", "srd:weapon.javelin"],
              "preparedSpellIds": [],
              "currentHp": 18,
              "maxHp": 20,
              "hitDiceRemaining": 2,
              "goldGp": 75
            }
          ],
          "floorNumber": 2,
          "roomNumber": 3,
          "activeScreenName": "COMBAT",
          "combatState": {
            "round": 1,
            "turnIndex": 0,
            "turnOrder": ["srd:pregen.kael_fighter", "enemy_1_bandit"],
            "combatants": {
              "srd:pregen.kael_fighter": {
                "id": "srd:pregen.kael_fighter",
                "name": "Kael",
                "faction": "PARTY",
                "zone": "ENGAGED",
                "currentHp": 18,
                "maxHp": 20,
                "ac": 19,
                "abilities": {"STR": 17, "DEX": 12, "CON": 15, "INT": 10, "WIS": 13, "CHA": 8},
                "sheet": {
                  "id": "srd:pregen.kael_fighter",
                  "name": "Kael",
                  "level": 2,
                  "xp": 350,
                  "classId": "srd:class.fighter",
                  "speciesId": "srd:species.human",
                  "backgroundId": "srd:background.soldier",
                  "abilityScores": {"STR": 17, "DEX": 12, "CON": 15, "INT": 10, "WIS": 13, "CHA": 8},
                  "skillProficiencies": ["ATHLETICS", "INTIMIDATION"],
                  "equippedArmorId": "srd:armor.chain_mail",
                  "equippedShield": true,
                  "mainWeaponId": "srd:weapon.longsword",
                  "currentHp": 18,
                  "maxHp": 20,
                  "hitDiceRemaining": 2
                }
              },
              "enemy_1_bandit": {
                "id": "enemy_1_bandit",
                "name": "Bandit",
                "faction": "ENEMY",
                "zone": "NEAR",
                "currentHp": 11,
                "maxHp": 11,
                "ac": 12,
                "abilities": {"STR": 11, "DEX": 12, "CON": 12, "INT": 10, "WIS": 10, "CHA": 10},
                "monsterId": "srd:monster.bandit"
              }
            }
          }
        }
        """.trimIndent()

        val migrated = SavedRunSnapshot.decodeOrNull(v1Fixture)
        assertNotNull(migrated)
        assertEquals(2, migrated!!.schemaVersion)
        assertEquals(1, migrated.slotId)
        val partyHero = migrated.party.first()
        assertTrue("srd:weapon.longsword" in partyHero.ownedWeaponIds)
        assertTrue("srd:armor.chain_mail" in partyHero.ownedArmorIds)
        assertTrue(partyHero.ownsShield)

        val combatHeroSheet = migrated.combatState!!.combatants.getValue("srd:pregen.kael_fighter").sheet!!
        assertTrue("srd:weapon.longsword" in combatHeroSheet.ownedWeaponIds)
        assertTrue(combatHeroSheet.ownsShield)
    }

    @Test
    fun `v2 snapshot preserves slotId across round-trip and rejects invalid schema versions`() {
        val hero = CharacterBuilder.fromPregen("srd:pregen.lyra_rogue", pack)
        val combat = ZoneCombatEngine(pack, DiceRoller(seed = 12L)).startCombat(listOf(hero), listOf("srd:monster.bandit")).state
        val v2 = SavedRunSnapshot(
            slotId = 3,
            difficulty = GameDifficulty.TACTICIAN,
            party = listOf(hero),
            combatState = combat,
        )

        val decoded = SavedRunSnapshot.decodeOrNull(SavedRunSnapshot.encode(v2))
        assertEquals(v2, decoded)
        assertEquals(3, decoded?.slotId)
        assertNull(SavedRunSnapshot.decodeOrNull("""{"schemaVersion":0,"party":[]}"""))
        assertNull(SavedRunSnapshot.decodeOrNull("""{"schemaVersion":99,"party":[]}"""))
        assertNull(SavedRunSnapshot.decodeOrNull("not-json"))
    }
}
