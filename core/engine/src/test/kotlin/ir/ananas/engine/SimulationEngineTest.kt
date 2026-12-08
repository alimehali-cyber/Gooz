package ir.ananas.engine

import ir.ananas.model.*
import java.io.File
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
        profile = CharacterProfile(
            name = "آزمایش", sex = sex, cityTier = CityTier.SMALL_CITY,
            familyBand = FamilyBand.MIDDLE, startingTrait = Trait.CURIOUS, birthYear = 1398,
        ),
        age = 7, introStage = 3, currentYear = 1405,
        qualities = mapOf(Quality.HEALTH to 80, Quality.EDUCATION to 40, Quality.MOOD to 50, Quality.MONEY to 100, Quality.STUDENT to 1),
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

    @Test fun deterministicRngMatchesSplitMix64ReferenceVector() {
        // Reference outputs computed from the T03 contract formula (SplitMix64, FNV-1a string mix);
        // pinning them keeps the replay contract stable across refactors and JVMs.
        val rng = DeterministicRng("golden-seed", 1, 1405, RngStream.KONKUR, "edu.konkur.result:continue")
        assertEquals(371_982L, rng.nextBounded(1_000_000))
        assertEquals(995_012L, rng.nextBounded(1_000_000))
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

    private fun authoredKonkurBranchPermille(): List<OutcomeBranch> {
        // Gradle runs JVM tests from the module directory; keep a root fallback for IDE runners.
        val root = File(System.getProperty("user.dir")).let { dir -> if (File(dir, "settings.gradle.kts").exists()) dir else dir.parentFile.parentFile }
        val events = root.resolve("app/src/main/assets/content/events.json").readText()
        val start = events.indexOf("\"id\": \"edu.konkur.result\"").takeIf { it >= 0 } ?: error("edu.konkur.result missing from the authored pack")
        val end = Regex("\"id\":").find(events, start + 1)?.range?.first ?: events.length
        val block = events.substring(start, end)
        val permille = Regex("""\"permille\":\s*(\d+),""").findAll(block).map { it.groupValues[1].toInt() }.toList()
        require(permille.size == 4) { "edu.konkur.result must have four authored branches" }
        return permille.mapIndexed { index, permille ->
            OutcomeBranch(permille, listOf(Effect(Quality.KONKUR_TIER, EffectOp.SET, index + 1)), listOf("authored", "content"))
        }
    }

    @Test fun konkurAuthoredBranchesProduceAtLeastFortyThreePercentAdmissionAcross1000Lives() {
        val branched = school.copy(
            id = "edu.konkur.result", ageFrom = 18, ageTo = 18,
            choices = listOf(
                GameChoice(
                    "continue", "continue", emptyList(),
                    outcome = OutcomeTable(
                        chancePermille = 0, successEffects = emptyList(), failureEffects = emptyList(),
                        successFactorKeys = emptyList(), failureFactorKeys = emptyList(),
                        stream = RngStream.KONKUR, branches = authoredKonkurBranchPermille(),
                    ),
                ),
                GameChoice("work", "work", emptyList()),
            ),
        )
        val engine = SimulationEngine(listOf(quiet, branched))
        val template = state().copy(age = 18, currentYear = 1416)
        var admitted = 0
        repeat(1_000) { seed ->
            val current = template.copy(rngSalt = "konkur-authored-$seed")
            val (after, _) = engine.resolveChoice(current, engine.beginYear(current), "continue")
            if ((after.qualities[Quality.KONKUR_TIER] ?: 4) in 1..3) admitted++
        }
        assertTrue(admitted in 430..490, "authored Konkur distribution must admit 43-49% across 1000 salts, got $admitted/1000")
    }

    @Test fun passYearAdvancesTheCalendarWithoutConsumingCooldown() {
        val engine = SimulationEngine(listOf(quiet, school))
        val before = state()
        val (after, result) = engine.passYear(before)
        assertEquals(before.age + 1, after.age)
        assertEquals(before.currentYear + 1, after.currentYear)
        assertEquals(SimulationEngine.PASS_KEY, after.choiceLog.last().choiceKey)
        assertEquals(SimulationEngine.FALLBACK_EVENT_ID, after.choiceLog.last().eventId)
        assertEquals(emptyMap(), after.firedEvents) // passing never marks the fallback as fired
        assertEquals("core.quiet.year", result.eventId)
        assertTrue(after.profile.alive)
    }

    @Test fun outcomeBranchesResolveDeterministicallyFromSalt() {
        val branched = school.copy(
            id = "test.branch", ageFrom = 7, ageTo = 7,
            choices = listOf(
                GameChoice(
                    "draw", "draw", listOf(Effect(Quality.MOOD, EffectOp.ADD, 1)),
                    outcome = OutcomeTable(
                        chancePermille = 0,
                        successEffects = emptyList(),
                        failureEffects = emptyList(),
                        successFactorKeys = emptyList(),
                        failureFactorKeys = emptyList(),
                        stream = RngStream.KONKUR,
                        branches = listOf(
                            OutcomeBranch(1000, listOf(Effect(Quality.EDUCATION, EffectOp.ADD, 9)), listOf("a", "b")),
                        ),
                    ),
                ),
                GameChoice("work", "work", listOf(Effect(Quality.MOOD, EffectOp.ADD, 1))),
            ),
        )
        val engine = SimulationEngine(listOf(quiet, branched))
        val before = state(salt = "branch-seed")
        val first = engine.resolveChoice(before, engine.beginYear(before), "draw")
        val second = engine.resolveChoice(before.copy(qualities = before.qualities.toMap()), engine.beginYear(before), "draw")
        assertEquals(first.first.qualities[Quality.EDUCATION], second.first.qualities[Quality.EDUCATION])
        assertEquals(49, first.first.qualities[Quality.EDUCATION])
    }

    @Test fun ambientLineFiresAlongsideThePrimaryEventWithoutChoice() {
        val ambient = GameEvent(
            id = "ambient.test", version = 1, pack = "ambient", ageFrom = 7, ageTo = 7,
            priority = 0, weight = 100, titleKey = "t", bodyKey = "b",
            choices = emptyList(), causalFactorKeys = emptyList(), previewKey = "",
            audience = "ambient",
            ambientEffects = listOf(Effect(Quality.MOOD, EffectOp.ADD, 2)),
        )
        val engine = SimulationEngine(listOf(quiet, school, ambient))
        val (after, result) = engine.resolveChoice(state(), engine.beginYear(state()), "study")
        assertEquals(1, result.ambient.size)
        assertEquals("ambient.test", result.ambient.single().eventId)
        assertTrue(result.ambient.single().deltas.any { it.quality == Quality.MOOD })
        // 50 base + 2 ambient, then annual mean-reversion pulls mood one point back toward 50
        assertEquals(51, after.qualities[Quality.MOOD])
    }

    @Test fun familyModeSuppressesMatureEvents() {
        val crimeScene = school.copy(id = "test.crime", priority = 99, ageFrom = 7, ageTo = 7, maturityTags = setOf("crime"))
        val engine = SimulationEngine(listOf(quiet, crimeScene))
        val suppressed = engine.beginYear(state(), familyMode = true)
        assertEquals(SimulationEngine.FALLBACK_EVENT_ID, suppressed.event.id)
        val allowed = engine.beginYear(state(), familyMode = false)
        assertEquals("test.crime", allowed.event.id)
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
