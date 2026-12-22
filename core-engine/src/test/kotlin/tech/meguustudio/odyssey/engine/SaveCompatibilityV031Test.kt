package tech.meguustudio.odyssey.engine

import org.junit.Assert.*
import org.junit.Test
import tech.meguustudio.odyssey.engine.combat.CombatCommand
import tech.meguustudio.odyssey.engine.combat.ZoneCombatEngine
import tech.meguustudio.odyssey.engine.dice.DiceRoller
import tech.meguustudio.odyssey.engine.pack.ContentPackLoader
import tech.meguustudio.odyssey.engine.rules.CreatureSize
import tech.meguustudio.odyssey.engine.rules.UnarmedStrikeMode
import tech.meguustudio.odyssey.engine.save.SavedRunSnapshot

class SaveCompatibilityV031Test {

    private val pack = ContentPackLoader.loadFromClasspath("pack_srd_5_2_1_core")

    @Test
    fun `verbatim v0_3_1-alpha v2 save fixture deserializes cleanly and resumes combat`() {
        val v031Fixture = """
        {
          "schemaVersion": 2,
          "slotId": 2,
          "savedAtEpochMs": 1797600000000,
          "difficulty": "BALANCED",
          "turnCoachEnabled": true,
          "party": [
            {
              "id": "srd:pregen.kael_fighter",
              "name": "Kael",
              "level": 3,
              "xp": 1150,
              "classId": "srd:class.fighter",
              "subclassId": "srd:subclass.champion",
              "speciesId": "srd:species.human",
              "backgroundId": "srd:background.soldier",
              "abilityScores": {"STR": 17, "DEX": 12, "CON": 15, "INT": 10, "WIS": 13, "CHA": 8},
              "skillProficiencies": ["ATHLETICS", "INTIMIDATION", "PERCEPTION"],
              "skillExpertise": [],
              "featIds": ["srd:feat.savage_attacker", "srd:feat.defense", "srd:feat.skilled"],
              "equippedArmorId": "srd:armor.chain_mail",
              "equippedShield": true,
              "mainWeaponId": "srd:weapon.longsword",
              "ownedWeaponIds": ["srd:weapon.longsword", "srd:weapon.greatsword"],
              "ownedArmorIds": ["srd:armor.chain_mail"],
              "ownsShield": true,
              "activeMasteryWeaponIds": ["srd:weapon.longsword", "srd:weapon.greatsword"],
              "knownSpellIds": [],
              "preparedSpellIds": [],
              "currentHp": 24,
              "maxHp": 28,
              "tempHp": 0,
              "hitDiceRemaining": 3,
              "spellSlotsRemaining": {},
              "featureUsesRemaining": {"second_wind": 2, "action_surge": 1},
              "heroicInspiration": true,
              "exhaustionLevel": 0,
              "goldGp": 120,
              "inventory": {"srd:item.potion_of_healing": 1},
              "autoAlly": false
            }
          ],
          "floorNumber": 3,
          "roomNumber": 2,
          "shortRestsUsedThisFloor": 1,
          "activeScreenName": "COMBAT",
          "combatState": {
            "round": 2,
            "turnIndex": 0,
            "turnOrder": ["srd:pregen.kael_fighter", "enemy_1_bandit"],
            "combatants": {
              "srd:pregen.kael_fighter": {
                "id": "srd:pregen.kael_fighter",
                "name": "Kael",
                "faction": "PARTY",
                "zone": "ENGAGED",
                "currentHp": 24,
                "maxHp": 28,
                "ac": 19,
                "speedFt": 30,
                "abilities": {"STR": 17, "DEX": 12, "CON": 15, "INT": 10, "WIS": 13, "CHA": 8},
                "proficiencyBonus": 2,
                "economy": {
                  "actionsRemaining": 1,
                  "bonusActionsRemaining": 1,
                  "reactionAvailable": true,
                  "moveAvailable": true
                },
                "sheet": {
                  "id": "srd:pregen.kael_fighter",
                  "name": "Kael",
                  "level": 3,
                  "xp": 1150,
                  "classId": "srd:class.fighter",
                  "subclassId": "srd:subclass.champion",
                  "speciesId": "srd:species.human",
                  "backgroundId": "srd:background.soldier",
                  "abilityScores": {"STR": 17, "DEX": 12, "CON": 15, "INT": 10, "WIS": 13, "CHA": 8},
                  "skillProficiencies": ["ATHLETICS", "INTIMIDATION", "PERCEPTION"],
                  "featIds": ["srd:feat.savage_attacker", "srd:feat.defense", "srd:feat.skilled"],
                  "equippedArmorId": "srd:armor.chain_mail",
                  "equippedShield": true,
                  "mainWeaponId": "srd:weapon.longsword",
                  "ownedWeaponIds": ["srd:weapon.longsword", "srd:weapon.greatsword"],
                  "ownedArmorIds": ["srd:armor.chain_mail"],
                  "ownsShield": true,
                  "currentHp": 24,
                  "maxHp": 28,
                  "hitDiceRemaining": 3,
                  "featureUsesRemaining": {"second_wind": 2, "action_surge": 1},
                  "heroicInspiration": true
                }
              },
              "enemy_1_bandit": {
                "id": "enemy_1_bandit",
                "name": "Bandit",
                "faction": "ENEMY",
                "zone": "ENGAGED",
                "currentHp": 11,
                "maxHp": 11,
                "ac": 12,
                "speedFt": 30,
                "abilities": {"STR": 11, "DEX": 12, "CON": 12, "INT": 10, "WIS": 10, "CHA": 10},
                "monsterId": "srd:monster.bandit"
              }
            }
          },
          "journalTail": [
            {
              "narrative": "Kael rolls Initiative (14).",
              "roll": {
                "label": "Kael Initiative",
                "kind": "ABILITY_CHECK",
                "advantageState": "STRAIGHT",
                "rawRolls": [13],
                "chosenD20": 13,
                "modifier": 1,
                "total": 14,
                "targetNumber": 0,
                "outcome": "SUCCESS",
                "rerolledWithInspiration": false
              }
            }
          ]
        }
        """.trimIndent()

        val decoded = SavedRunSnapshot.decodeOrNull(v031Fixture)
        assertNotNull(decoded)
        val snapshot = decoded!!
        assertEquals(2, snapshot.schemaVersion)
        assertEquals(2, snapshot.slotId)

        val hero = snapshot.party.single()
        assertNull(hero.speciesLineageId)
        assertNull(hero.speciesSpellAbility)
        assertEquals(0, hero.speciesTraitUsesRemaining)
        assertFalse(hero.speciesFlightActive)
        assertEquals(0, hero.largeFormUsesRemaining)

        val combat = snapshot.combatState!!
        val combatHero = combat.combatants.getValue(hero.id)
        assertEquals(CreatureSize.MEDIUM, combatHero.size)
        assertNull(combatHero.grappledByActorId)
        assertFalse(combatHero.largeFormActive)
        assertFalse(combatHero.speciesFlightActive)
        assertFalse(combatHero.economy.grapplerPunchAndGrabUsedThisTurn)
        assertFalse(snapshot.journalTail.single().roll!!.rerolledWithHalflingLuck)
        assertEquals(tech.meguustudio.odyssey.engine.combat.CombatEventTone.STANDARD, snapshot.journalTail.single().tone)

        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 42L))
        val strike = engine.execute(
            combat,
            CombatCommand.UnarmedStrike(hero.id, "enemy_1_bandit", mode = UnarmedStrikeMode.DAMAGE),
        )
        assertNull(strike.rejectedReason)
        val ended = engine.execute(strike.state, CombatCommand.EndTurn(hero.id))
        assertNull(ended.rejectedReason)
        assertEquals("enemy_1_bandit", ended.state.activeActorId)
    }
}
