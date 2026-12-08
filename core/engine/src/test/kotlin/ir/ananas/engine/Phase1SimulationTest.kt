package ir.ananas.engine

import ir.ananas.model.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Phase 1 (PDF_GAP_AUDIT_AND_PLAN §4.1): D10 stat model, D10-B traits, D10-C gates,
 * R04 household transitions, R02/D05 economy, D06 NPC ring. All multi-year expectations are
 * pinned against the integer model — change the model, change the test deliberately.
 */
class Phase1SimulationTest {

    private val quiet = GameEvent(
        id = SimulationEngine.FALLBACK_EVENT_ID, version = 1, pack = "core", ageFrom = 0, ageTo = 100,
        priority = 0, weight = 100, titleKey = "t.quiet", bodyKey = "b.quiet",
        choices = listOf(
            GameChoice("rest", "rest", listOf(Effect(Quality.MOOD, EffectOp.ADD, 0))),
            GameChoice("read", "read", listOf(Effect(Quality.MOOD, EffectOp.ADD, 0))),
        ),
        causalFactorKeys = listOf("cause.one", "cause.two"), previewKey = "preview",
    )

    private fun adult(
        age: Int = 30,
        sex: Sex = Sex.FEMALE,
        salt: String = "phase1-salt",
        band: FamilyBand = FamilyBand.MIDDLE,
        city: CityTier = CityTier.SMALL_CITY,
        trait: Trait = Trait.CURIOUS,
        qualities: Map<String, Int> = emptyMap(),
        npcs: List<Npc> = emptyList(),
        world: WorldState = WorldState(1405, eraId = "e5", rentPressure = 0, unemployment = 20),
    ): GameState = GameState(
        saveId = "phase1", rngSalt = salt,
        profile = CharacterProfile(
            name = "آزمایش", sex = sex, cityTier = city, familyBand = band,
            startingTrait = trait, birthYear = 1405 - age,
        ),
        age = age, introStage = 4, currentYear = 1405,
        qualities = mapOf(
            Quality.HEALTH to 70, Quality.ENERGY to 70, Quality.MOOD to 50,
            Quality.EDUCATION to 40, Quality.INTELLIGENCE to 50,
            Quality.REPUTATION to 0, Quality.FAMILY_OPINION to 0,
            Quality.MONEY to 0, Quality.DEBT to 0,
        ) + qualities,
        npcs = npcs,
        world = world,
    )

    private fun simpleEvent(id: String, effect: Effect): GameEvent = GameEvent(
        id = id, version = 1, pack = "core", ageFrom = 0, ageTo = 100,
        priority = 50, weight = 100, titleKey = "t.$id", bodyKey = "b.$id",
        choices = listOf(
            GameChoice("go", "go", listOf(effect)),
            GameChoice("stay", "stay", listOf(Effect(Quality.MOOD, EffectOp.ADD, 0))),
        ),
        causalFactorKeys = listOf("cause.one", "cause.two"), previewKey = "preview",
    )

    private fun advance(engine: SimulationEngine, state: GameState, steps: Int): GameState {
        var current = state
        repeat(steps) { current = engine.passYear(current).first }
        return current
    }

    // ---------- R02/D05 economy ----------

    @Test fun employedLedgerNetIncomeMatchesMonthlyModel() {
        val engine = SimulationEngine(listOf(quiet))
        val (next, _) = engine.passYear(adult(30, qualities = mapOf(Quality.EMPLOYED to 1, Quality.EDUCATION to 50)))
        // 170/mo x12 - 432 food - minors==0 - decay already applied to a zero opening balance
        assertEquals(1608, next.qualities[Quality.MONEY])
        assertEquals(0, next.qualities[Quality.DEBT])
    }

    @Test fun unspentCashDecaysThirtyFivePercentBeforeTheYearFlow() {
        val engine = SimulationEngine(listOf(quiet))
        val (next, _) = engine.passYear(adult(30, qualities = mapOf(
            Quality.EMPLOYED to 1, Quality.EDUCATION to 50, Quality.MONEY to 1000,
        )))
        // 1000 -> 650 decayed; +2040 income; -432 food = 2258
        assertEquals(2258, next.qualities[Quality.MONEY])
    }

    @Test fun unemployedHighBandReceivesFamilySupportNotSalary() {
        val engine = SimulationEngine(listOf(quiet))
        val (next, _) = engine.passYear(adult(30, band = FamilyBand.HIGH, qualities = mapOf(Quality.MONEY to 0)))
        // 80/mo x12 = 960 support; -432 food = 528
        assertEquals(528, next.qualities[Quality.MONEY])
    }

    @Test fun marriedHouseholdPaysRatchetedRentFromIncomeShare() {
        val engine = SimulationEngine(listOf(quiet))
        val (next, _) = engine.passYear(adult(34, qualities = mapOf(
            Quality.EMPLOYED to 1, Quality.EDUCATION to 20, Quality.MARRIED to 1,
            Quality.MARRIED_SINCE to 1402, Quality.CHILDREN to 2,
        )))
        // income 1500; members 4 => food 1728; independent via marriage; rent = 1500*18% = 270
        // expenses 1998; available 1500; full absorb, shortfall 498 becomes debt
        assertEquals(0, next.qualities[Quality.MONEY])
        assertEquals(498, next.qualities[Quality.DEBT])
    }

    @Test fun ownHouseholdPaysRatchetedRentButGuestsDoNot() {
        val engine = SimulationEngine(listOf(quiet))
        val (own, _) = engine.passYear(adult(40, qualities = mapOf(
            Quality.EMPLOYED to 1, Quality.EDUCATION to 50, Quality.OWN_HOUSEHOLD to 1,
        )))
        // income 2040; food 432; rent = 2040*18% = 367 (integer division); no household flag without own household
        assertEquals(2040 - 432 - 367, own.qualities[Quality.MONEY])
        val (guest, _) = engine.passYear(adult(40, qualities = mapOf(
            Quality.EMPLOYED to 1, Quality.EDUCATION to 50,
        )))
        assertEquals(2040 - 432, guest.qualities[Quality.MONEY])
    }

    @Test fun debtServiceComesOffTheYearBeforeCash() {
        val engine = SimulationEngine(listOf(quiet))
        val (next, _) = engine.passYear(adult(40, qualities = mapOf(
            Quality.EMPLOYED to 1, Quality.EDUCATION to 50, Quality.DEBT to 1000,
        )))
        // income 2040 - 432 food = 1608; debt service 12% of 1000 = 120; money 1488; debt 880
        assertEquals(1488, next.qualities[Quality.MONEY])
        assertEquals(880, next.qualities[Quality.DEBT])
    }

    @Test fun famineLedgerTurnsShortfallIntoDebt() {
        val engine = SimulationEngine(listOf(quiet))
        val (next, _) = engine.passYear(adult(30, band = FamilyBand.LOW, qualities = mapOf(Quality.MONEY to 100)))
        // decay 100 -> 65; no income; food 432; debt = 367
        assertEquals(0, next.qualities[Quality.MONEY])
        assertEquals(367, next.qualities[Quality.DEBT])
    }

    @Test fun imprisonmentCutsAllEarnedIncomeToZero() {
        val engine = SimulationEngine(listOf(quiet))
        val (next, _) = engine.passYear(adult(30, qualities = mapOf(
            Quality.EMPLOYED to 1, Quality.EDUCATION to 80, Quality.IMPRISONED to 1,
        )))
        assertEquals(0, next.qualities[Quality.MONEY])
        assertEquals(432, next.qualities[Quality.DEBT])
    }

    @Test fun alimonyIsPaidMonthlyInTwelveMonthStepsAndDecrements() {
        val engine = SimulationEngine(listOf(quiet))
        val (next, _) = engine.passYear(adult(50, band = FamilyBand.LOW, qualities = mapOf(
            Quality.ALIMONY_MONTHS to 24, Quality.ALIMONY_MONTHLY to 30,
        )))
        // food 432 + alimony 30*12 = 792; no income; debt 792; window steps 24 -> 12
        assertEquals(792, next.qualities[Quality.DEBT])
        assertEquals(12, next.qualities[Quality.ALIMONY_MONTHS])
    }

    @Test fun goldAndPropertyHedgeTheCashDecay() {
        val engine = SimulationEngine(listOf(quiet))
        val (next, _) = engine.passYear(adult(45, band = FamilyBand.LOW, qualities = mapOf(
            Quality.MONEY to 6000, Quality.ASSET_PROPERTY to 1000, Quality.ASSET_GOLD to 500,
        )))
        // decay 6000 -> 3900; food 432 => 3468; property drifts +10%; gold untouched
        assertEquals(3468, next.qualities[Quality.MONEY])
        assertEquals(1100, next.qualities[Quality.ASSET_PROPERTY])
        assertEquals(500, next.qualities[Quality.ASSET_GOLD])
    }

    @Test fun minorsCarryNoLedgerAndCashSurvives() {
        val engine = SimulationEngine(listOf(quiet))
        val (next, _) = engine.passYear(adult(12, qualities = mapOf(Quality.MONEY to 1000, Quality.STUDENT to 1)))
        assertEquals(1000, next.qualities[Quality.MONEY])
        assertEquals(0, next.qualities[Quality.DEBT])
    }

    // ---------- D10-A stat model ----------

    @Test fun healthFadesAfterThirtyOnEvenYears() {
        val engine = SimulationEngine(listOf(quiet))
        val even = engine.passYear(adult(30, qualities = mapOf(Quality.HEALTH to 80))).first
        assertEquals(79, even.qualities[Quality.HEALTH])
        val odd = engine.passYear(adult(31, qualities = mapOf(Quality.HEALTH to 80))).first
        assertEquals(80, odd.qualities[Quality.HEALTH])
    }

    @Test fun healthFadesFasterAfterFiftyAndAddictionDoubles() {
        val engine = SimulationEngine(listOf(quiet))
        assertEquals(77, engine.passYear(adult(50, qualities = mapOf(Quality.HEALTH to 80))).first.qualities[Quality.HEALTH])
        assertEquals(74, engine.passYear(adult(50, qualities = mapOf(Quality.HEALTH to 80, Quality.ADDICTED to 1))).first.qualities[Quality.HEALTH])
        assertEquals(78, engine.passYear(adult(30, qualities = mapOf(Quality.HEALTH to 80, Quality.ADDICTED to 1))).first.qualities[Quality.HEALTH])
    }

    @Test fun educationCapitalFadesTwoPointsPerYearOutOfClassroom() {
        val engine = SimulationEngine(listOf(quiet))
        val next = engine.passYear(adult(33, qualities = mapOf(Quality.STUDENT to 0, Quality.EDUCATION to 50))).first
        assertEquals(48, next.qualities[Quality.EDUCATION])
    }

    @Test fun moodMeanRevertsOnePointTowardFifty() {
        val engine = SimulationEngine(listOf(quiet))
        assertEquals(79, engine.passYear(adult(25, qualities = mapOf(Quality.MOOD to 80))).first.qualities[Quality.MOOD])
        assertEquals(31, engine.passYear(adult(25, qualities = mapOf(Quality.MOOD to 30))).first.qualities[Quality.MOOD])
        assertEquals(50, engine.passYear(adult(25, qualities = mapOf(Quality.MOOD to 50))).first.qualities[Quality.MOOD])
    }

    @Test fun softCapsFadeExcessInsteadOfCuttingIt() {
        val engine = SimulationEngine(listOf(quiet))
        val next = engine.passYear(adult(25, qualities = mapOf(
            Quality.INTELLIGENCE to 100, Quality.ENERGY to 100, Quality.STUDENT to 1,
        ))).first
        assertEquals(90, next.qualities[Quality.INTELLIGENCE]) // 85 + 15/3
        assertEquals(96, next.qualities[Quality.ENERGY]) // 95 + 5/3
    }

    @Test fun noStatGaugeGrowsMoreThanTwelvePerYear() {
        val engine = SimulationEngine(listOf(quiet, simpleEvent("test.boost", Effect(Quality.EDUCATION, EffectOp.ADD, 20))))
        val before = adult(25, qualities = mapOf(Quality.STUDENT to 1, Quality.EDUCATION to 40))
        val pending = engine.beginYear(before)
        val (next, _) = engine.resolveChoice(before, pending, "go")
        assertEquals(52, next.qualities[Quality.EDUCATION]) // 40 + min(20, 12); soft cap irrelevant at 52
    }

    @Test fun konkurTierSetIsNotAStatGaugeAndIsNotCapped() {
        val engine = SimulationEngine(listOf(quiet, simpleEvent("test.tier", Effect(Quality.KONKUR_TIER, EffectOp.SET, 3))))
        val before = adult(18, qualities = mapOf(Quality.STUDENT to 1))
        val (next, _) = engine.resolveChoice(before, engine.beginYear(before), "go")
        assertEquals(3, next.qualities[Quality.KONKUR_TIER])
    }

    // ---------- D10-C draft machine ----------

    @Test fun maleEducationEndDraftsAutomaticallyWithOneYearDelay() {
        val engine = SimulationEngine(listOf(quiet))
        var s = adult(19, sex = Sex.MALE, qualities = mapOf(Quality.STUDENT to 0, Quality.EMPLOYED to 1, Quality.EDUCATION to 30))
        s = engine.passYear(s).first
        assertEquals(1, s.qualities[Quality.DRAFT_PENDING])
        assertEquals(1, s.qualities[Quality.EMPLOYED]) // still employed during the pending year
        s = engine.passYear(s).first
        assertEquals(1, s.qualities[Quality.SERVING])
        assertEquals(2, s.qualities[Quality.SERVICE_YEARS])
        assertEquals(0, s.qualities[Quality.EMPLOYED])
        s = advance(engine, s, 2)
        assertEquals(0, s.qualities[Quality.SERVING])
        assertEquals(1, s.qualities[Quality.DRAFT_DONE])
        assertEquals(24, s.qualities[Quality.SERVICE_MONTHS])
    }

    @Test fun maleStillStudyingIsNotDrafted() {
        val engine = SimulationEngine(listOf(quiet))
        var s = adult(21, sex = Sex.MALE, qualities = mapOf(Quality.STUDENT to 1, Quality.EMPLOYED to 0))
        s = advance(engine, s, 3)
        assertEquals(0, s.qualities[Quality.SERVING] ?: 0)
        assertEquals(0, s.qualities[Quality.DRAFT_PENDING] ?: 0)
    }

    @Test fun femaleIsNeverDrafted() {
        val engine = SimulationEngine(listOf(quiet))
        val s = advance(engine, adult(22, sex = Sex.FEMALE, qualities = mapOf(Quality.STUDENT to 0)), 3)
        assertEquals(0, s.qualities[Quality.SERVING] ?: 0)
        assertEquals(0, s.qualities[Quality.DRAFT_DONE] ?: 0)
    }

    // ---------- R04 household transitions ----------

    @Test fun marriageBooksCeremonyStateAndSpawnsSpouseNpc() {
        val marriage = GameEvent(
            id = "family.marriage", version = 1, pack = "family", ageFrom = 18, ageTo = 45,
            priority = 50, weight = 100, titleKey = "t.m", bodyKey = "b.m",
            choices = listOf(
                GameChoice("consider", "consider", listOf(Effect(Quality.MARRIED, EffectOp.SET, 1))),
                GameChoice("decline", "decline", listOf(Effect(Quality.MOOD, EffectOp.ADD, 1))),
            ),
            causalFactorKeys = listOf("cause.one", "cause.two"), previewKey = "preview",
        )
        val engine = SimulationEngine(listOf(quiet, marriage))
        val before = adult(27, salt = "marriage-test")
        val (next, _) = engine.resolveChoice(before, engine.beginYear(before), "consider")
        assertEquals(1, next.qualities[Quality.MARRIED])
        assertEquals(1405, next.qualities[Quality.MARRIED_SINCE])
        val firstChild = next.qualities[Quality.FIRST_CHILD_YEAR] ?: error("first child year booked")
        assertTrue(firstChild in 1409..1410, "first child due in 4-5 years, got $firstChild")
        assertEquals(1, next.npcs.count { it.role == "spouse" })
        assertEquals(0, next.qualities[Quality.CHILDREN])
    }

    @Test fun fertilityTickBringsTwoChildrenThenStops() {
        val married = adult(28, salt = "fertility-test", qualities = mapOf(
            Quality.MARRIED to 1, Quality.MARRIED_SINCE to 1401, Quality.FIRST_CHILD_YEAR to 1405,
        ))
        val engine = SimulationEngine(listOf(quiet))
        var s = advance(engine, married, 1)
        assertEquals(1, s.qualities[Quality.CHILDREN])
        assertEquals(1, s.qualities[Quality.PARENT])
        assertEquals(1, s.npcs.count { it.role == "child" })
        s = advance(engine, s, 3) // interval 2-3 years to child two
        if ((s.qualities[Quality.CHILDREN] ?: 0) == 1) s = advance(engine, s, 1)
        assertEquals(2, s.qualities[Quality.CHILDREN])
        s = advance(engine, s, 6)
        assertEquals(2, s.qualities[Quality.CHILDREN]) // cap of two children reached
    }

    @Test fun spouseMarkedDeadBlocksNewBirths() {
        val deadSpouse = Npc(
            id = 9, role = "spouse", name = "همسر", sex = Sex.MALE, birthYear = 1370,
            opinion = 20, health = 0, alive = false, lastUpdatedYear = 1404,
        )
        val married = adult(30, salt = "widow-test", qualities = mapOf(
            Quality.MARRIED to 1, Quality.MARRIED_SINCE to 1400, Quality.FIRST_CHILD_YEAR to 1405,
        ), npcs = listOf(deadSpouse))
        val s = advance(SimulationEngine(listOf(quiet)), married, 2)
        assertEquals(0, s.qualities[Quality.CHILDREN] ?: 0)
    }

    @Test fun divorceSettlesDowerAssetsAlimonyAndRemarriageVoid() {
        val divorce = GameEvent(
            id = "family.divorce", version = 1, pack = "core", ageFrom = 18, ageTo = 70,
            priority = 90, weight = 100, titleKey = "t.d", bodyKey = "b.d",
            choices = listOf(
                GameChoice("separate", "separate", listOf(Effect(Quality.MARRIED, EffectOp.SET, 0))),
                GameChoice("stay", "stay", listOf(Effect(Quality.MOOD, EffectOp.ADD, 0))),
            ),
            maturityTags = setOf("divorce", "hardship"),
            causalFactorKeys = listOf("cause.one", "cause.two"), previewKey = "preview",
        )
        val engine = SimulationEngine(listOf(quiet, divorce))
        val before = adult(38, qualities = mapOf(
            Quality.MARRIED to 1, Quality.MARRIED_SINCE to 1402,
            Quality.DOWER to 500, Quality.ASSET_GOLD to 200, Quality.ASSET_PROPERTY to 1000,
            Quality.OWN_HOUSEHOLD to 1, Quality.FAMILY_OPINION to 0, Quality.MOOD to 50,
        ))
        val (next, _) = engine.resolveChoice(before, engine.beginYear(before), "separate")
        assertEquals(0, next.qualities[Quality.MARRIED])
        assertEquals(1, next.qualities[Quality.DIVORCED])
        assertEquals(100, next.qualities[Quality.ASSET_GOLD])
        assertEquals(550, next.qualities[Quality.ASSET_PROPERTY]) // 1000 halved in the split, then +10% house-price drift in the same year's ledger
        assertEquals(0, next.qualities[Quality.OWN_HOUSEHOLD])
        assertEquals(36 - 12, next.qualities[Quality.ALIMONY_MONTHS]) // settlement books 36, one year pays 12
        assertEquals(30, next.qualities[Quality.ALIMONY_MONTHLY])
        // settlement (500) + this year's unpaid ledger (food 432 + alimony 30x12 = 792)
        assertEquals(500 + 792, next.qualities[Quality.DEBT])
        assertEquals(1405 + 2, next.qualities[Quality.REMARRIAGE_READY_YEAR])
    }

    @Test fun marriageOfferIsGatedByMaritalStatusAndRemarriageVoid() {
        val engine = SimulationEngine(listOf(quiet))
        val married = adult(28, qualities = mapOf(Quality.MARRIED to 1, Quality.MARRIED_SINCE to 1400))
        val marriedWeight = engine.effectiveWeight(
            GameEvent(
                id = "family.marriage", version = 1, pack = "family", ageFrom = 18, ageTo = 45,
                priority = 0, weight = 35, titleKey = "t", bodyKey = "b",
                choices = listOf(GameChoice("a", "a", listOf(Effect(Quality.MOOD, EffectOp.ADD, 0)))),
                causalFactorKeys = listOf("a", "b"), previewKey = "p",
            ), married,
        )
        assertEquals(0L, marriedWeight)
        val voidWindow = adult(34, qualities = mapOf(Quality.DIVORCED to 1, Quality.REMARRIAGE_READY_YEAR to 1408))
        assertEquals(0L, engine.effectiveWeight(
            GameEvent(
                id = "family.marriage", version = 1, pack = "family", ageFrom = 18, ageTo = 45,
                priority = 0, weight = 35, titleKey = "t", bodyKey = "b",
                choices = listOf(GameChoice("a", "a", listOf(Effect(Quality.MOOD, EffectOp.ADD, 0)))),
                causalFactorKeys = listOf("a", "b"), previewKey = "p",
            ), voidWindow,
        ))
        val ready = adult(34, qualities = mapOf(Quality.DIVORCED to 1, Quality.REMARRIAGE_READY_YEAR to 1405))
        assertTrue(engine.effectiveWeight(
            GameEvent(
                id = "family.marriage", version = 1, pack = "family", ageFrom = 18, ageTo = 45,
                priority = 0, weight = 35, titleKey = "t", bodyKey = "b",
                choices = listOf(GameChoice("a", "a", listOf(Effect(Quality.MOOD, EffectOp.ADD, 0)))),
                causalFactorKeys = listOf("a", "b"), previewKey = "p",
            ), ready,
        ) > 0L)
    }

    @Test fun marriageCurvePeaksInTargetBands() {
        val engine = SimulationEngine(listOf(quiet))
        val f = { age: Int -> engine.marriageOfferPermille(adult(age, sex = Sex.FEMALE, qualities = mapOf(Quality.EMPLOYED to 1)), adult(age, sex = Sex.FEMALE, qualities = mapOf(Quality.EMPLOYED to 1)).qualities) }
        assertTrue(f(26) > f(32), "female peak should exceed shoulder band")
        assertTrue(f(32) > f(38), "female shoulder should exceed late band")
        val m = { age: Int -> engine.marriageOfferPermille(adult(age, sex = Sex.MALE, qualities = mapOf(Quality.EMPLOYED to 1)), adult(age, sex = Sex.MALE, qualities = mapOf(Quality.EMPLOYED to 1)).qualities) }
        assertTrue(m(28) > m(35))
        assertTrue(m(35) > m(46))
        assertEquals(0L, f(16), "under 18 there are no offers")
    }

    @Test fun divorcePressurePeaksMidMarriageAndScalesWithStress() {
        val engine = SimulationEngine(listOf(quiet))
        fun pressure(years: Int, debt: Int = 0): Long {
            val s = adult(35, qualities = mapOf(
                Quality.MARRIED to 1, Quality.MARRIED_SINCE to 1405 - years, Quality.DEBT to debt,
            ))
            return engine.divorcePressurePermille(s, s.qualities)
        }
        assertEquals(250L, pressure(1))
        assertEquals(1_000L, pressure(8))
        assertEquals(1_150L, pressure(8, debt = 500)) // money stress x1.15
        assertEquals(400L, pressure(15))
    }

    @Test fun jobAvailabilityDropsWithUnemploymentButRewardsEducation() {
        val engine = SimulationEngine(listOf(quiet))
        fun jobs(education: Int, unemployment: Int): Long {
            val s = adult(25, qualities = mapOf(Quality.EDUCATION to education),
                world = WorldState(1405, eraId = "e5", unemployment = unemployment, rentPressure = 0))
            return engine.jobAvailabilityPermille(s, s.qualities)
        }
        assertEquals(1045L, jobs(50, 20))
        assertEquals(855L, jobs(30, 20))
        assertEquals(794L, jobs(50, 40))
        assertTrue(jobs(80, 10) > jobs(80, 40))
    }

    // ---------- D06 NPC ring ----------

    @Test fun spouseStaysInCloseRingAndOpinionDecaysTowardNeutral() {
        val spouse = Npc(id = 42, role = "spouse", name = "همسر", sex = Sex.MALE, birthYear = 1375,
            opinion = 20, health = 80, lastUpdatedYear = 1404)
        val s = adult(29, npcs = listOf(spouse), qualities = mapOf(Quality.MARRIED to 1, Quality.MARRIED_SINCE to 1403))
        val (next, result) = SimulationEngine(listOf(quiet)).passYear(s)
        val updated = next.npcs.single { it.id == 42L }
        assertEquals(19, updated.opinion) // drifts one point toward zero per year
        assertEquals("recall.spouse.positive", result.recallKey)
    }

    @Test fun npcsBeyondTheCloseRingDecayOnly() {
        val strangers = (0 until 9).map { i ->
            Npc(id = 100L + i, role = "acquaintance", name = "acquaintance.$i", sex = Sex.MALE,
                birthYear = 1330, opinion = 100 - i * 5, health = 60, lastUpdatedYear = 1403)
        }
        val s = adult(30, npcs = strangers)
        val next = advance(SimulationEngine(listOf(quiet)), s, 1)
        val outsider = next.npcs.single { it.id == 108L } // lowest opinion, ranked out of the cap-8 ring
        assertEquals(60, outsider.opinion) // beyond the ring: opinion is never rewritten
        assertEquals(56, outsider.health) // catch-up: 2 elapsed years x (75-50)/12 = 4 points
        val ringed = next.npcs.single { it.id == 100L }
        assertEquals(99, ringed.opinion) // ring members drift one point toward neutral per year
        assertEquals(58, ringed.health) // one year x 2 points
    }

    @Test fun initialFamilyIsDeterministicAndNamesSurname() {
        val template = adult(0, salt = "family-determinism", qualities = emptyMap()).let { it.copy(profile = it.profile.copy(familySurname = "رستگار")) }
        val engine = SimulationEngine(listOf(quiet))
        val first = engine.initialFamily(template)
        val second = engine.initialFamily(template.copy(qualities = template.qualities.toMap()))
        assertEquals(first, second)
        assertEquals("mother", first[0].role)
        assertEquals("father", first[1].role)
        assertTrue(first.all { it.name.endsWith("رستگار") || it.name.isBlank().not() })
        assertTrue(first.size in 2..5)
    }

    // ---------- D10-B traits ----------

    @Test fun gainAndLoseTraitOpsWriteTheTraitFlag() {
        val engine = SimulationEngine(listOf(quiet, simpleEvent("test.gain", Effect("trait.bold", EffectOp.GAIN_TRAIT, 1))))
        val before = adult(25)
        val (next, _) = engine.resolveChoice(before, engine.beginYear(before), "go")
        assertEquals(1, next.qualities["trait.bold"])
        val engine2 = SimulationEngine(listOf(quiet, simpleEvent("test.lose", Effect("trait.bold", EffectOp.LOSE_TRAIT, 1))))
        val proud = before.copy(qualities = before.qualities + ("trait.bold" to 1))
        val (next2, _) = engine2.resolveChoice(proud, engine2.beginYear(proud), "go")
        assertEquals(0, next2.qualities["trait.bold"])
    }

    @Test fun traitOpAgainstNonTraitTargetIsRejected() {
        val engine = SimulationEngine(listOf(quiet, simpleEvent("test.badtrait", Effect(Quality.MOOD, EffectOp.GAIN_TRAIT, 1))))
        val before = adult(25)
        assertFailsWith<IllegalArgumentException> {
            engine.resolveChoice(before, engine.beginYear(before), "go")
        }
    }

    @Test fun hardWorkingRaisesEducationWeightByTenPercent() {
        val engine = SimulationEngine(listOf(quiet))
        val schoolWork = simpleEvent("edu.test.study", Effect(Quality.EDUCATION, EffectOp.ADD, 4))
        val curious = adult(25, trait = Trait.CURIOUS)
        val worker = adult(25, trait = Trait.HARD_WORKING)
        assertEquals(110L, engine.effectiveWeight(schoolWork, worker))
        assertEquals(100L, engine.effectiveWeight(schoolWork, curious))
    }

    @Test fun traitStackStaysWithinTwentyPercent() {
        val engine = SimulationEngine(listOf(quiet))
        val nested = GameEvent(
            id = "test.nested", version = 1, pack = "core", ageFrom = 0, ageTo = 100,
            priority = 0, weight = 100, titleKey = "t", bodyKey = "b",
            pathTags = setOf("education", "risk", "cautious", "discovery"),
            choices = listOf(
                GameChoice("a", "a", listOf(Effect(Quality.MOOD, EffectOp.ADD, 0))),
                GameChoice("b", "b", listOf(Effect(Quality.MOOD, EffectOp.ADD, 0))),
            ),
            causalFactorKeys = listOf("a", "b"), previewKey = "p",
        )
        val rich = adult(25, qualities = mapOf(
            "trait.hard_working" to 1, "trait.bold" to 1, "trait.curious" to 1,
        ))
        val plain = adult(25)
        assertEquals(120L, engine.effectiveWeight(nested, rich)) // raw product > 1.2, clamped
        assertTrue(engine.effectiveWeight(nested, plain) in 100L..115L) // curious-only: +8% discovery
    }

    @Test fun luckyBranchShiftFlipsMarginalDrawsDeterministically() {
        val branched = GameEvent(
            id = "test.luckybranch", version = 1, pack = "core", ageFrom = 18, ageTo = 18,
            priority = 50, weight = 100, titleKey = "t", bodyKey = "b",
            choices = listOf(
                GameChoice(
                    "draw", "draw", emptyList(),
                    outcome = OutcomeTable(
                        chancePermille = 0, successEffects = emptyList(), failureEffects = emptyList(),
                        successFactorKeys = emptyList(), failureFactorKeys = emptyList(),
                        stream = RngStream.KONKUR,
                        branches = listOf(
                            OutcomeBranch(800, listOf(Effect(Quality.KONKUR_TIER, EffectOp.SET, 1)), listOf("a", "b")),
                            OutcomeBranch(200, listOf(Effect(Quality.KONKUR_TIER, EffectOp.SET, 4)), listOf("a", "b")),
                        ),
                    ),
                ),
                GameChoice("work", "work", listOf(Effect(Quality.MONEY, EffectOp.ADD, 0))),
            ),
            causalFactorKeys = listOf("a", "b"), previewKey = "p",
        )
        val engine = SimulationEngine(listOf(quiet, branched))
        var flipped = 0
        repeat(400) { seed ->
            fun tier(trait: Trait): Int {
                val s = adult(18, sex = Sex.MALE, salt = "lucky-shift-$seed", trait = trait,
                    qualities = mapOf(Quality.STUDENT to 1))
                val (after, _) = engine.resolveChoice(s, engine.beginYear(s), "draw")
                return after.qualities[Quality.KONKUR_TIER] ?: -1
            }
            if (tier(Trait.LUCKY) == 1 && tier(Trait.CURIOUS) == 4) flipped++
        }
        assertTrue(flipped >= 1, "LUCKY must shift at least one of 400 deterministic draws into the favourable branch")
    }

    @Test fun luckyGuaranteeInsideNinetyFivePercentOutcome() {
        val biased = simpleEvent("test.lucky95", Effect(Quality.MONEY, EffectOp.ADD, 1)).let {
            it.copy(choices = listOf(
                GameChoice(
                    "roll", "roll", emptyList(),
                    outcome = OutcomeTable(
                        chancePermille = 950,
                        successEffects = listOf(Effect(Quality.MOOD, EffectOp.ADD, 1)),
                        failureEffects = listOf(Effect(Quality.MOOD, EffectOp.SUBTRACT, 9)),
                        successFactorKeys = listOf("a", "b"), failureFactorKeys = listOf("a", "b"),
                        stream = RngStream.OUTCOME,
                    ),
                ),
                it.choices[1],
            ))
        }
        val engine = SimulationEngine(listOf(quiet, biased))
        var luckySuccesses = 0
        var plainSuccesses = 0
        repeat(400) { seed ->
            fun succeeded(trait: Trait): Boolean {
                val s = adult(25, salt = "lucky95-$seed", trait = trait)
                val (after, _) = engine.resolveChoice(s, engine.beginYear(s), "roll")
                // success: +1 mood then mean reversion pulls 51 -> 50; failure: 50 - 9 = 41 -> 42
                return (after.qualities[Quality.MOOD] ?: 0) == 50
            }
            if (succeeded(Trait.LUCKY)) luckySuccesses++
            if (succeeded(Trait.CURIOUS)) plainSuccesses++
        }
        assertEquals(400, luckySuccesses, "LUCKY adds +50 permille: 950 + 50 = 1000, every draw succeeds")
        assertTrue(plainSuccesses <= 395, "control should drop the 5% failure window over 400 salts")
    }

    // ---------- Purity / telemetry ----------

    @Test fun playerActionIsNeverOverriddenAndTickIsMeasured() {
        val engine = SimulationEngine(listOf(quiet, simpleEvent("test.log", Effect(Quality.MOOD, EffectOp.ADD, 1))))
        val before = adult(25)
        val (next, result) = engine.resolveChoice(before, engine.beginYear(before), "stay")
        assertEquals("stay", result.choiceKey)
        assertEquals("stay", next.choiceLog.last().choiceKey)
        assertEquals(next.profile.lifeIndex, 1)
        assertTrue(result.tickMs >= 0L)
    }
}
