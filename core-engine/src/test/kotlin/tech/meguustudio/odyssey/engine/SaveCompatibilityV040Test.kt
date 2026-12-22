package tech.meguustudio.odyssey.engine

import org.junit.Assert.*
import org.junit.Test
import tech.meguustudio.odyssey.engine.rules.Ability
import tech.meguustudio.odyssey.engine.rules.LandTerrainType
import tech.meguustudio.odyssey.engine.rules.PrimalOrderChoice
import tech.meguustudio.odyssey.engine.save.SavedRunSnapshot

class SaveCompatibilityV040Test {

    @Test
    fun `v0_4_0-beta snapshot deserializes cleanly with defaults for all Mode B fields`() {
        val v040Fixture = """
        {
          "schemaVersion": 2,
          "slotId": 1,
          "savedAtEpochMs": 1797900000000,
          "difficulty": "EXPLORER",
          "turnCoachEnabled": true,
          "party": [
            {
              "id": "srd:pregen.kael_fighter",
              "name": "Kael",
              "level": 5,
              "xp": 6500,
              "classId": "srd:class.fighter",
              "subclassId": "srd:subclass.champion",
              "speciesId": "srd:species.human",
              "backgroundId": "srd:background.soldier",
              "abilityScores": {"STR": 18, "DEX": 12, "CON": 16, "INT": 10, "WIS": 13, "CHA": 8},
              "skillProficiencies": ["ATHLETICS", "INTIMIDATION", "PERCEPTION"],
              "featIds": ["srd:feat.savage_attacker", "srd:feat.defense", "srd:feat.skilled"],
              "equippedArmorId": "srd:armor.chain_mail",
              "equippedShield": true,
              "mainWeaponId": "srd:weapon.longsword",
              "ownedWeaponIds": ["srd:weapon.longsword", "srd:weapon.greatsword"],
              "ownedArmorIds": ["srd:armor.chain_mail"],
              "ownsShield": true,
              "activeMasteryWeaponIds": ["srd:weapon.longsword"],
              "currentHp": 44,
              "maxHp": 49,
              "hitDiceRemaining": 5,
              "goldGp": 240,
              "inventory": {"srd:item.potion_of_healing": 2},
              "rageUsesRemaining": 0,
              "layOnHandsPool": 0,
              "focusPointsRemaining": 0,
              "favoredEnemyFreeCasts": 0,
              "paladinFreeSmiteUsed": false,
              "rangerHunterPreyChoice": "COLOSSUS_SLAYER"
            }
          ],
          "floorNumber": 4,
          "roomNumber": 1,
          "activeScreenName": "CAMP_HUB"
        }
        """.trimIndent()

        val decoded = SavedRunSnapshot.decodeOrNull(v040Fixture)
        assertNotNull(decoded)
        val hero = decoded!!.party.single()

        assertEquals("srd-5.2.1", hero.rulesetVersion)
        assertEquals(mapOf("srd:class.fighter" to 5), hero.effectiveClassLevels())
        assertTrue(hero.attunedItemIds.isEmpty())
        assertEquals(0, hero.deathSaveSuccesses)
        assertEquals(0, hero.deathSaveFailures)
        assertEquals(0, hero.copperPieces)
        assertEquals(0, hero.silverPieces)
        assertEquals(240, hero.goldGp)
        assertEquals(0, hero.platinumPieces)
        assertTrue(hero.activeConditions.isEmpty())
        assertTrue(hero.customWeapons.isEmpty())
        assertTrue(hero.customFeatures.isEmpty())
        assertTrue(hero.customSpells.isEmpty())
        assertEquals(18, hero.abilityScore(Ability.STR))
        assertEquals(LandTerrainType.ARID, hero.landTerrainChoice)
        assertEquals(PrimalOrderChoice.MAGICIAN, hero.primalOrderChoice)
    }
}
