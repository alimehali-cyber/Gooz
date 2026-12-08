package ir.ananas.content

import ir.ananas.model.Effect
import ir.ananas.model.EffectOp
import ir.ananas.model.GameChoice
import ir.ananas.model.GameEvent
import ir.ananas.model.OutcomeBranch
import ir.ananas.model.OutcomeTable
import ir.ananas.model.RngStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** D10-A/D02 author-time gates introduced in Phase 1 (stat gauge budget, trait ops). */
class ContentRulesPhase1Test {

    private val strings = mapOf(
        "t" to "عنوان", "b" to "متن آزمایشی برای بدنه رویداد", "p" to "پیش‌نمایش کوتاه",
        "go" to "برو", "stay" to "بمان", "cause.one" to "علت یک", "cause.two" to "علت دو",
    )

    private fun event(id: String, choices: List<GameChoice>): GameEvent = GameEvent(
        id = id, version = 1, pack = "core", ageFrom = 0, ageTo = 100,
        priority = 0, weight = 100, titleKey = "t", bodyKey = "b",
        choices = choices, causalFactorKeys = listOf("cause.one", "cause.two"), previewKey = "p",
    )

    @Test fun choiceMovingFourStatGaugesIsRejected() {
        val heavy = event("test.heavy", listOf(
            GameChoice("go", "go", listOf(
                Effect("stat.mood", EffectOp.ADD, 1),
                Effect("stat.health", EffectOp.SUBTRACT, 4),
                Effect("stat.energy", EffectOp.ADD, 2),
                Effect("stat.education_capital", EffectOp.ADD, 3),
            )),
            GameChoice("stay", "stay", listOf(Effect("stat.mood", EffectOp.ADD, 0))),
        ))
        val errors = ContentRules.validate(listOf(heavy), strings)
        assertTrue(errors.any { it.contains("test.heavy/go") && it.contains("stat gauge") }, errors.toString())
    }

    @Test fun statGaugesAcrossOutcomeBranchesAreAlsoCounted() {
        val branched = event("test.branchheavy", listOf(
            GameChoice("go", "go", emptyList(), outcome = OutcomeTable(
                chancePermille = 0, successEffects = emptyList(), failureEffects = emptyList(),
                successFactorKeys = emptyList(), failureFactorKeys = emptyList(),
                stream = RngStream.OUTCOME,
                branches = listOf(
                    OutcomeBranch(1000, listOf(
                        Effect("stat.mood", EffectOp.ADD, 1),
                        Effect("stat.health", EffectOp.ADD, 1),
                        Effect("stat.energy", EffectOp.ADD, 1),
                        Effect("stat.intelligence", EffectOp.ADD, 1),
                    ), listOf("cause.one", "cause.two")),
                ),
            )),
            GameChoice("stay", "stay", listOf(Effect("stat.mood", EffectOp.ADD, 0))),
        ))
        val errors = ContentRules.validate(listOf(branched), strings)
        assertTrue(errors.any { it.contains("test.branchheavy/go") && it.contains("stat gauge") }, errors.toString())
    }

    @Test fun threeGaugesExactlyIsAccepted() {
        val ok = event("test.three", listOf(
            GameChoice("go", "go", listOf(
                Effect("stat.mood", EffectOp.ADD, 1),
                Effect("stat.health", EffectOp.ADD, 1),
                Effect("stat.energy", EffectOp.ADD, 1),
                Effect("money.wa", EffectOp.SUBTRACT, 3), // money is not a gauge
                Effect("social.reputation", EffectOp.ADD, 1), // neither is reputation
            )),
            GameChoice("stay", "stay", listOf(Effect("stat.mood", EffectOp.ADD, 0))),
        ))
        val errors = ContentRules.validate(listOf(ok), strings)
        assertEquals(emptyList(), errors.filter { it.contains("stat gauge") })
    }

    @Test fun traitOpsRequireTraitTargetAndValueOne() {
        val badTarget = event("test.badtrait", listOf(
            GameChoice("go", "go", listOf(Effect("stat.mood", EffectOp.GAIN_TRAIT, 1))),
            GameChoice("stay", "stay", listOf(Effect("stat.mood", EffectOp.ADD, 0))),
        ))
        assertTrue(ContentRules.validate(listOf(badTarget), strings).any { it.contains("trait.*") })
        val badValue = event("test.badvalue", listOf(
            GameChoice("go", "go", listOf(Effect("trait.bold", EffectOp.GAIN_TRAIT, 2))),
            GameChoice("stay", "stay", listOf(Effect("stat.mood", EffectOp.ADD, 0))),
        ))
        assertTrue(ContentRules.validate(listOf(badValue), strings).any { it.contains("value 1") })
        val ok = event("test.oktrait", listOf(
            GameChoice("go", "go", listOf(Effect("trait.bold", EffectOp.GAIN_TRAIT, 1))),
            GameChoice("stay", "stay", listOf(Effect("stat.mood", EffectOp.ADD, 0))),
        ))
        assertEquals(emptyList(), ContentRules.validate(listOf(ok), strings).filter { it.contains("trait") })
    }
}
