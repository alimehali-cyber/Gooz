package ir.ananas.engine

import ir.ananas.model.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class SimulationEngineTest {
    private val school = GameEvent(
        id = "test.school", version = 1, pack = "core", ageFrom = 7, ageTo = 7,
        priority = 50, weight = 100, titleKey = "title", bodyKey = "body",
        choices = listOf(
            GameChoice("study", "study", listOf(Effect(Quality.EDUCATION, EffectOp.ADD, 5))),
            GameChoice("play", "play", listOf(Effect(Quality.MOOD, EffectOp.ADD, 4))),
        ), causalFactorKeys = listOf("cause.one", "cause.two"), previewKey = "preview",
    )
    private val quiet = school.copy(
        id = SimulationEngine.FALLBACK_EVENT_ID, ageFrom = 0, ageTo = 100, priority = 0,
        choices = school.choices,
    )

    private fun state(sex: Sex = Sex.FEMALE, salt: String = "01".repeat(32)) = GameState(
        saveId = "test", rngSalt = salt,
        profile = CharacterProfile("آزمایش", sex, CityTier.SMALL_CITY, FamilyBand.MIDDLE, Trait.CURIOUS, 1398),
        age = 7, introStage = 3, currentYear = 1405,
        qualities = mapOf(Quality.HEALTH to 80, Quality.EDUCATION to 40, Quality.MOOD to 50, Quality.MONEY to 100),
        world = WorldState(1405),
    )

    @Test fun priorityEventIsSelectedAndChoiceChangesIntegerQuality() {
        val engine = SimulationEngine(listOf(quiet, school))
        val before = state()
        val pending = engine.beginYear(before)
        assertEquals("test.school", pending.event.id)
        val (after, result) = engine.resolveChoice(before, pending, "study")
        assertEquals(45, after.qualities[Quality.EDUCATION])
        assertEquals(1, after.choiceLog.size)
        assertEquals("test.school", result.eventId)
        assertEquals(5, result.deltas.single().amount)
        assertEquals(1406, after.currentYear)
    }

    @Test fun firstLifeCannotDieBeforeAgeTwelve() {
        val gate = GameEvent(
            id = "test.gate", version = 1, pack = "core", ageFrom = 0, ageTo = 100,
            priority = 1, weight = 100, titleKey = "t", bodyKey = "b",
            choices = school.choices, causalFactorKeys = listOf("a", "b"), previewKey = "p",
        )
        val engine = SimulationEngine(listOf(quiet, gate))
        var current = state().copy(age = 8, currentYear = 1406, qualities = mapOf(Quality.HEALTH to 0))
        repeat(3) {
            val pending = engine.beginYear(current)
            current = engine.resolveChoice(current, pending, "study").first
            assertTrue(current.profile.alive)
        }
        assertEquals(11, current.age)
    }

    @Test fun moneyShortfallBecomesDebtAndLaterIncomePaysItFirst() {
        val costEvent = school.copy(ageFrom = 0, ageTo = 100, priority = 1, choices = listOf(
            GameChoice("cost", "cost", listOf(Effect(Quality.MONEY, EffectOp.SUBTRACT, 20))),
            GameChoice("skip", "skip", listOf(Effect(Quality.MOOD, EffectOp.ADD, 1))),
        ))
        val engine = SimulationEngine(listOf(quiet, costEvent))
        val before = state().copy(qualities = state().qualities + (Quality.MONEY to 5) + (Quality.DEBT to 10))
        val (afterCost, _) = engine.resolveChoice(before, engine.beginYear(before), "cost")
        assertEquals(0, afterCost.qualities[Quality.MONEY])
        assertEquals(25, afterCost.qualities[Quality.DEBT])

        val incomeEvent = school.copy(ageFrom = 0, ageTo = 100, priority = 1, choices = listOf(
            GameChoice("income", "income", listOf(Effect(Quality.MONEY, EffectOp.ADD, 50))),
            GameChoice("skip", "skip", listOf(Effect(Quality.MOOD, EffectOp.ADD, 1))),
        ))
        val afterIncome = SimulationEngine(listOf(quiet, incomeEvent)).resolveChoice(afterCost, SimulationEngine(listOf(quiet, incomeEvent)).beginYear(afterCost), "income").first
        assertEquals(0, afterIncome.qualities[Quality.DEBT])
        assertEquals(25, afterIncome.qualities[Quality.MONEY])
    }

    @Test fun sameReplayTupleProducesSameResult() {
        val engine = SimulationEngine(listOf(quiet, school))
        val firstState = state(salt = "seed-a")
        val secondState = firstState.copy(qualities = firstState.qualities.toMap())
        val first = engine.resolveChoice(firstState, engine.beginYear(firstState), "play")
        val second = engine.resolveChoice(secondState, engine.beginYear(secondState), "play")
        assertEquals(first, second)
    }

    @Test fun konkurGateIsSeededAndNearTheAuthoredAdmissionBand() {
        val konkur = school.copy(
            id = "edu.konkur.result", ageFrom = 18, ageTo = 18,
            choices = listOf(
                GameChoice(
                    "continue", "continue", listOf(Effect(Quality.MONEY, EffectOp.SUBTRACT, 20)),
                    outcome = OutcomeTable(
                        chancePermille = 460,
                        successEffects = listOf(Effect(Quality.EDUCATION, EffectOp.ADD, 8)),
                        failureEffects = listOf(Effect(Quality.MOOD, EffectOp.SUBTRACT, 8)),
                        successFactorKeys = listOf("preparation", "school"),
                        failureFactorKeys = listOf("school", "luck"),
                        stream = RngStream.KONKUR,
                    ),
                ),
                GameChoice("work", "work", listOf(Effect(Quality.MONEY, EffectOp.ADD, 30))),
            ),
        )
        val engine = SimulationEngine(listOf(quiet, konkur))
        val template = state().copy(age = 18, currentYear = 1416)
        var successful = 0
        repeat(500) { seed ->
            val current = template.copy(rngSalt = "konkur-$seed")
            val result = engine.resolveChoice(current, engine.beginYear(current), "continue").second
            if (result.traceFactorKeys.firstOrNull() == "preparation") successful++
        }
        assertTrue(successful in 190..270, "expected seeded admission share near 46%, got $successful/500")
    }

    @Test fun differentSaltCanChangeWeightedCandidate() {
        val one = school.copy(id = "one", priority = 0, weight = 1)
        val two = school.copy(id = "two", priority = 0, weight = 1)
        val fallback = quiet.copy(ageFrom = 7, ageTo = 7, weight = 1)
        val engine = SimulationEngine(listOf(one, two, fallback))
        val seen = (0..30).map { seed -> engine.beginYear(state(salt = seed.toString())).event.id }.toSet()
        assertTrue(seen.size >= 2)
    }
}
