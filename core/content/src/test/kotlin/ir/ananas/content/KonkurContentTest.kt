package ir.ananas.content

import ir.ananas.model.EffectOp
import ir.ananas.model.GameEvent
import ir.ananas.model.RngStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import java.io.File

/**
 * D10-C Konkur 4-branch table, pinned against the authored pack:
 * 80 / 250 / 130 / 540 permille for tiers 1 / 2 / 3 / 4 => 46.0% admissions overall.
 * The engine draws these branches with RngStream.KONKUR; the test fails if the authored
 * content drifts from the D10 specification.
 */
class KonkurContentTest {

    private fun repoRoot(): File = File(System.getProperty("user.dir")).let { dir ->
        if (File(dir, "settings.gradle.kts").exists()) dir else dir.parentFile.parentFile
    }

    private fun loadEvents(): List<GameEvent> =
        MiniJson.parseEvents(repoRoot().resolve("app/src/main/assets/content/events.json").readText())

    private fun loadStrings(): Map<String, String> =
        (MiniJson.parseObject(repoRoot().resolve("app/src/main/assets/content/strings-fa.json").readText()) as Map<*, *>)
            .entries.associate { (k, v) -> k.toString() to v.toString() }

    @Test fun konkurEventIsAuthoredExactlyOnceAtEighteen() {
        val events = loadEvents()
        val konkur = events.filter { it.id == "edu.konkur.result" }
        assertEquals(1, konkur.size, "expected exactly one edu.konkur.result event")
        assertEquals(18, konkur[0].ageFrom)
        assertEquals(18, konkur[0].ageTo)
        assertEquals(120, konkur[0].priority)
    }

    @Test fun konkurContinueChoiceDrawsFourBranchesSummingToOneThousand() {
        val events = loadEvents()
        val konkur = events.single { it.id == "edu.konkur.result" }
        val choice = konkur.choices.single { it.key == "continue" }
        val outcome = assertNotNull(choice.outcome, "continue choice must draw a KONKUR outcome")
        assertEquals(RngStream.KONKUR, outcome.stream)
        assertEquals(4, outcome.branches.size, "tier 1, tier 2, mass tier, no admission")
        assertEquals(1000, outcome.branches.sumOf { it.permille })
        outcome.branches.forEach { branch ->
            assertTrue(branch.factorKeys.isNotEmpty(), "every branch carries authored explanation keys")
        }
    }

    @Test fun konkurBranchTableIsTheD10Pinned8025130540() {
        val events = loadEvents()
        val konkur = events.single { it.id == "edu.konkur.result" }
        val byTier = konkur.choices.single { it.key == "continue" }.outcome!!.branches
            .associateBy { branch -> branch.effects.single { it.target == "edu.konkur_tier" }.value }
        assertEquals(80, byTier.getValue(1).permille)
        assertEquals(250, byTier.getValue(2).permille)
        assertEquals(130, byTier.getValue(3).permille)
        assertEquals(540, byTier.getValue(4).permille)
        assertEquals(460, listOf(1, 2, 3).sumOf { byTier.getValue(it).permille }, "46.0% admission rate")
    }

    @Test fun konkurBranchesSetTierIdempotentlyAndStayWithinTheModel() {
        val events = loadEvents()
        val konkur = events.single { it.id == "edu.konkur.result" }
        konkur.choices.single { it.key == "continue" }.outcome!!.branches.forEach { branch ->
            val tierSets = branch.effects.filter { it.target == "edu.konkur_tier" }
            assertEquals(1, tierSets.size, "each branch sets the tier exactly once")
            assertEquals(EffectOp.SET, tierSets[0].op)
        }
    }

    @Test fun konkurWorkChoiceIsTheAuthoredJumpOutPath() {
        val events = loadEvents()
        val konkur = events.single { it.id == "edu.konkur.result" }
        val work = konkur.choices.single { it.key == "work" }
        assertEquals(1, work.effects.single { it.target == "status.employed" }.value)
        assertEquals(0, work.effects.single { it.target == "status.student" }.value)
    }

    @Test fun authoredPackContainingKonkurLintsCleanForThatEvent() {
        val events = loadEvents()
        val strings = loadStrings()
        val errors = ContentRules.validate(events, strings)
        assertTrue(errors.none { it.contains("edu.konkur.result") }, errors.filter { it.contains("edu.konkur.result") }.toString())
    }
}
