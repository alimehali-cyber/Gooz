package ir.ananas.engine

import ir.ananas.model.*

/** Deterministic, locale-free yearly simulation. No Android types or localized strings live here. */
class SimulationEngine(
    private val events: List<GameEvent>,
    private val nameTables: Map<String, List<String>> = emptyMap(),
) {
    private val primaryEventsByAge: Array<List<GameEvent>> = Array(101) { age ->
        events.filter {
            it.audience != AUDIENCE_AMBIENT && age in it.ageFrom..it.ageTo
        }
    }
    private val ambientEventsByAge: Array<List<GameEvent>> = Array(101) { age ->
        events.filter { it.audience == AUDIENCE_AMBIENT && age in it.ageFrom..it.ageTo }
    }

    fun beginYear(state: GameState, familyMode: Boolean = false): PendingYear {
        require(state.profile.alive) { "Cannot advance a finished life" }
        val ageBucket = primaryEventsByAge[state.age.coerceIn(0, 100)]
        val candidates = ageBucket.asSequence()
            .filter { it.pack == "core" || it.pack in setOf("teen", "family") }
            .filter { it.conditions.all { condition -> condition.matches(state.qualities, state.profile.sex) } }
            .filter { !familyMode || it.maturityTags.none { tag -> tag in setOf("crime", "addiction", "death", "divorce") } }
            .filter { state.firedEvents[it.id]?.let { lastYear -> state.currentYear - lastYear >= cooldown(it) } ?: true }
            .toList()

        val priority = candidates.filter { it.priority > 0 }.maxByOrNull { it.priority }
        val event = priority ?: weightedPick(candidates, state, RngStream.SELECT)
            ?: events.firstOrNull { it.id == FALLBACK_EVENT_ID }
            ?: error("Content pack has no eligible event or fallback")
        require(event.choices.size in 2..3) { "${event.id} must have two or three choices" }
        return PendingYear(event, state.currentYear, state.age)
    }

    /**
     * The "age up" affordance: the year passes with no authored decision, the deterministic
     * calendar text of the fallback event is shown, and no fired-event cooldown is consumed.
     * The pass is recorded in the choice log as choice_key = "pass" on core.quiet.year, so
     * replay stays exact.
     */
    fun passYear(state: GameState, familyMode: Boolean = false): Pair<GameState, YearResult> {
        require(state.profile.alive) { "Cannot advance a finished life" }
        val fallback = events.firstOrNull { it.id == FALLBACK_EVENT_ID }
            ?: error("Content pack has no fallback year event")
        val updated = state.qualities.toMutableMap()
        return finalizeYear(
            state = state,
            updated = updated,
            bodyKey = fallback.bodyKey,
            choiceKey = PASS_KEY,
            traceFactorKeys = fallback.causalFactorKeys.take(1),
            previewKey = fallback.previewKey,
            eventId = fallback.id,
            eventVersion = fallback.version,
            markFired = false,
            familyMode = familyMode,
        )
    }

    fun resolveChoice(state: GameState, pending: PendingYear, choiceKey: String): Pair<GameState, YearResult> {
        require(pending.year == state.currentYear && pending.age == state.age) { "Pending year does not match save" }
        val choice = pending.event.choices.firstOrNull { it.key == choiceKey }
            ?: throw IllegalArgumentException("Unknown choice: $choiceKey")
        validateChoiceStatBudget(choice)
        val outcome = resolveOutcome(state, pending, choice)
        require(choice.key == choiceKey) { "Engine attempted to override the player's action" }
        val updated = state.qualities.toMutableMap()
        applyEffects(updated, choice.effects)
        outcome?.first?.let { applyEffects(updated, it) }
        return finalizeYear(
            state = state,
            updated = updated,
            bodyKey = pending.event.bodyKey,
            choiceKey = choice.key,
            traceFactorKeys = outcome?.second?.take(3) ?: pending.event.causalFactorKeys.take(3),
            previewKey = pending.event.previewKey,
            eventId = pending.event.id,
            eventVersion = pending.event.version,
            markFired = true,
            familyMode = false,
        )
    }

    private fun finalizeYear(
        state: GameState,
        updated: MutableMap<String, Int>,
        bodyKey: String,
        choiceKey: String,
        traceFactorKeys: List<String>,
        previewKey: String,
        eventId: String,
        eventVersion: Int,
        markFired: Boolean,
        familyMode: Boolean,
    ): Pair<GameState, YearResult> {
        val tickStart = System.nanoTime()
        val createdNpcs = mutableListOf<Npc>()
        applyHouseholdTransitions(state, updated, createdNpcs)
        val ambient = applyAmbient(state, updated, familyMode)
        // Economy runs before the draft tick so a pending->serving conversion never gets its
        // first service year decremented inside the same annual beat.
        applyAnnualEconomy(state, updated)
        applyDraftTick(state, updated)
        applyAnnualStatModel(state, updated)
        applyPositiveStatCap(state, updated)
        val deltas = updated.mapNotNull { (quality, after) ->
            val before = state.qualities[quality] ?: 0
            if (before == after) null else Delta(quality, before, after)
        }

        val nextAge = state.age + 1
        val nextYear = state.currentYear + 1
        val deathCause = deathCause(state, nextAge, eventId)
        val died = deathCause != null
        val profile = if (died) state.profile.copy(alive = false, deathYear = nextYear, deathCause = deathCause) else state.profile
        val world = state.world.copy(
            year = nextYear,
            eraId = if (nextYear >= 1404) "e5" else state.world.eraId,
            rentPressure = (state.world.rentPressure + 1).coerceAtMost(22),
        )
        val (npcs, recallKey) = updateClosestNpcs(state, state.currentYear, eventId, updated, createdNpcs)
        val tickMs = ((System.nanoTime() - tickStart) / 1_000_000L).coerceAtLeast(0L)
        val result = YearResult(
            year = state.currentYear,
            age = state.age,
            eventId = eventId,
            bodyKey = bodyKey, eventVersion = eventVersion,
            choiceKey = choiceKey,
            traceFactorKeys = traceFactorKeys,
            deltas = deltas,
            previewKey = previewKey,
            died = died,
            deathCauseClass = deathCause,
            ambient = ambient,
            recallKey = recallKey,
            tickMs = tickMs,
        )
        val logged = if (markFired) state.firedEvents + (eventId to state.currentYear) else state.firedEvents
        val next = state.copy(
            profile = profile,
            age = nextAge,
            currentYear = nextYear,
            qualities = updated,
            firedEvents = logged,
            npcs = npcs,
            world = world,
            yearResults = (state.yearResults + result).takeLast(MAX_LOGGED_YEARS),
            choiceLog = state.choiceLog + ChoiceRecord(state.currentYear, eventId, choiceKey, eventVersion),
        )
        return next to result
    }

    internal fun resolveOutcome(
        state: GameState,
        pending: PendingYear,
        choice: GameChoice,
    ): Pair<List<Effect>, List<String>>? {
        val table = choice.outcome ?: return null
        val lucky = activeTraits(state, state.qualities).contains(Trait.LUCKY)
        val tags = eventPathTags(pending.event)
        val cautiousAdjust = when {
            "cautious" in tags && activeTraits(state, state.qualities).contains(Trait.PATIENT) -> CAUTIOUS_CHANCE_BONUS
            "cautious" in tags && activeTraits(state, state.qualities).contains(Trait.BOLD) -> -CAUTIOUS_CHANCE_BONUS
            else -> 0
        }
        if (table.branches.isNotEmpty()) {
            val rawRoll = DeterministicRng(state.rngSalt, state.profile.lifeIndex, pending.year, table.stream, "${pending.event.id}:${choice.key}").nextBounded(1_000)
            // Authored branches are ordered from most to least favourable; LUCKY shifts the draw 5% towards the front.
            val roll = (rawRoll - if (lucky) LUCKY_BRANCH_BONUS.toLong() else 0L).coerceAtLeast(0L)
            var cursor = 0L
            for (branch in table.branches) {
                cursor += branch.permille.toLong()
                if (roll < cursor) return branch.effects to branch.factorKeys
            }
            val last = table.branches.last()
            return last.effects to last.factorKeys
        }
        require(table.chancePermille in 0..1_000)
        val roll = DeterministicRng(state.rngSalt, state.profile.lifeIndex, pending.year, table.stream, "${pending.event.id}:${choice.key}").nextBounded(1_000)
        val bonus = (if (lucky) LUCKY_OUTCOME_BONUS else 0) + cautiousAdjust
        val chance = (table.chancePermille + bonus).coerceIn(0, 1_000)
        return if (roll < chance) table.successEffects to table.successFactorKeys
        else table.failureEffects to table.failureFactorKeys
    }

    /** Shared effect application. Money is centi-WA and integer; shortfalls become debt (D02/D10). */
    private fun applyEffects(updated: MutableMap<String, Int>, effects: List<Effect>) {
        effects.forEach { effect ->
            val before = updated[effect.target] ?: 0
            if (effect.op == EffectOp.GAIN_TRAIT || effect.op == EffectOp.LOSE_TRAIT) {
                require(effect.target.startsWith("trait.")) { "Trait effects must target a trait id, got ${effect.target}" }
                updated[effect.target] = if (effect.op == EffectOp.GAIN_TRAIT) 1 else 0
                return@forEach
            }
            if (effect.target == Quality.MONEY && effect.op == EffectOp.SUBTRACT) {
                val cost = effect.value.toLong().coerceAtLeast(0L)
                val paid = minOf(before.toLong().coerceAtLeast(0L), cost)
                updated[Quality.MONEY] = (before.toLong() - paid).coerceAtLeast(0L).toInt()
                if (cost > paid) {
                    val debt = updated[Quality.DEBT] ?: 0
                    updated[Quality.DEBT] = (debt.toLong() + cost - paid).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                }
                return@forEach
            }
            if (effect.target == Quality.MONEY && effect.op == EffectOp.ADD) {
                val income = effect.value.toLong().coerceAtLeast(0L)
                val debt = (updated[Quality.DEBT] ?: 0).toLong().coerceAtLeast(0L)
                val debtPaid = minOf(debt, income)
                updated[Quality.DEBT] = (debt - debtPaid).toInt()
                updated[Quality.MONEY] = (before.toLong() + income - debtPaid).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                return@forEach
            }
            val raw = when (effect.op) {
                EffectOp.ADD -> before.toLong() + effect.value
                EffectOp.SUBTRACT -> before.toLong() - effect.value
                EffectOp.SET -> effect.value.toLong()
                EffectOp.CLAMP -> before.toLong().coerceIn(effect.min.toLong(), effect.max.toLong())
                EffectOp.GAIN_TRAIT, EffectOp.LOSE_TRAIT -> before.toLong()
            }.coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
            val after = clampQuality(effect.target, raw)
            updated[effect.target] = after
        }
    }

    /**
     * The ambient calendar pass (D02 §C, T03 §C): up to [MAX_AMBIENT_PER_YEAR] calendar lines
     * fire alongside the primary event. They are authored ≤120-character strings with no choice;
     * their effects are applied silently and reported in YearResult.ambient. They are never on
     * cooldown — Nowruz is every year.
     */
    private fun applyAmbient(state: GameState, updated: MutableMap<String, Int>, familyMode: Boolean): List<AmbientResult> {
        val bucket = ambientEventsByAge[state.age.coerceIn(0, 100)]
        if (bucket.isEmpty()) return emptyList()
        val candidates = bucket
            .filter { !familyMode || it.maturityTags.none { tag -> tag in setOf("crime", "addiction", "death", "divorce") } }
            .filter { it.conditions.all { condition -> condition.matches(updated, state.profile.sex) } }
        if (candidates.isEmpty()) return emptyList()
        val weights = candidates.map { it.weight.coerceAtLeast(1).toLong() }
        val total = weights.sum()
        val draw = DeterministicRng(state.rngSalt, state.profile.lifeIndex, state.currentYear, RngStream.AMBIENT, "ambient").nextBounded(total)
        var cursor = 0L
        var chosen: GameEvent? = null
        for (index in candidates.indices) {
            cursor += weights[index]
            if (draw < cursor) { chosen = candidates[index]; break }
        }
        val event = chosen ?: return emptyList()
        val before = updated.toMap()
        // The ambient event carries its effects as a single choice-less payload in effects of a pseudo choice-less list.
        applyEffects(updated, event.ambientEffects)
        val deltas = updated.mapNotNull { (quality, after) ->
            val prev = before[quality] ?: 0
            if (prev == after) null else Delta(quality, prev, after)
        }
        return listOf(AmbientResult(event.id, event.bodyKey, deltas))
    }

    /**
     * D06: the birth-time household. Builds mother, father and 0-3 siblings as persistent, named
     * NPCs from the deterministic salt — same salt + life index, same family, every replay.
     * Called by the app at character creation; tests call it directly.
     */
    fun initialFamily(state: GameState): List<Npc> {
        val rng = DeterministicRng(state.rngSalt, state.profile.lifeIndex, state.profile.birthYear, RngStream.NPC, "birth-family")
        val bandQuality = when (state.profile.familyBand) { FamilyBand.LOW -> 2; FamilyBand.MIDDLE -> 10; FamilyBand.HIGH -> 20 }
        val parentHealth = when (state.profile.familyBand) { FamilyBand.LOW -> 72; FamilyBand.MIDDLE -> 82; FamilyBand.HIGH -> 88 }
        val surname = state.profile.familySurname
        val npcs = mutableListOf<Npc>()
        npcs += Npc(
            id = 1, role = "mother", name = pickNpcName("female", surname, rng), sex = Sex.FEMALE,
            birthYear = state.profile.birthYear - 30 - rng.nextBounded(6).toInt(),
            opinion = bandQuality, health = parentHealth, city = state.profile.cityTier,
            incomeBand = state.profile.familyBand, educationBand = "unknown", lastUpdatedYear = state.currentYear,
        )
        npcs += Npc(
            id = 2, role = "father", name = pickNpcName("male", surname, rng), sex = Sex.MALE,
            birthYear = state.profile.birthYear - 34 - rng.nextBounded(6).toInt(),
            opinion = bandQuality + 2, health = parentHealth - 2, city = state.profile.cityTier,
            incomeBand = state.profile.familyBand, educationBand = "unknown", lastUpdatedYear = state.currentYear,
        )
        // Household size at birth: 20% only-child, 35% one sibling, 25% two, 20% three.
        val roll = rng.nextBounded(100).toInt()
        val siblingCount = when { roll < 20 -> 0; roll < 55 -> 1; roll < 80 -> 2; else -> 3 }
        repeat(siblingCount) { index ->
            val sex = if (rng.nextBounded(2) == 0L) Sex.FEMALE else Sex.MALE
            val offset = rng.nextBounded(13).toInt() - 5 // siblings from 5y older to 7y younger
            npcs += Npc(
                id = (3 + index).toLong(), role = "sibling",
                name = pickNpcName(if (sex == Sex.FEMALE) "female" else "male", surname, rng),
                sex = sex, birthYear = state.profile.birthYear + offset,
                opinion = bandQuality, health = parentHealth, city = state.profile.cityTier,
                incomeBand = state.profile.familyBand, educationBand = "unknown", lastUpdatedYear = state.currentYear,
            )
        }
        return npcs
    }

    private fun weightedPick(candidates: List<GameEvent>, state: GameState, stream: RngStream): GameEvent? {
        if (candidates.isEmpty()) return null
        val weights = candidates.map { event ->
            val yearsSince = state.firedEvents[event.id]?.let { state.currentYear - it } ?: Int.MAX_VALUE
            // PDF anti-repetition: 0.15 weight within 5 years, 0.35 within 10, full otherwise.
            val recencyPercent = when {
                yearsSince < 5 -> 15
                yearsSince < 10 -> 35
                else -> 100
            }
            val effective = effectiveWeight(event, state)
            (effective * recencyPercent / 100L).coerceAtLeast(1L)
        }
        if (weights.sum() <= 0L) return null
        val total = weights.sum()
        val draw = DeterministicRng(state.rngSalt, state.profile.lifeIndex, state.currentYear, stream, "primary").nextBounded(total)
        var cursor = 0L
        for (index in candidates.indices) {
            cursor += weights[index]
            if (draw < cursor) return candidates[index]
        }
        return candidates.last()
    }

    private fun deathCause(state: GameState, nextAge: Int, eventId: String): String? {
        if (state.profile.lifeIndex == 1 && nextAge < FIRST_LIFE_DEATH_FLOOR) return null
        val health = state.qualities[Quality.HEALTH] ?: 70
        val roadRisk = state.world.roadRisk.coerceIn(0, 100)
        val addicted = (state.qualities[Quality.ADDICTED] ?: 0) == 1
        val imprisoned = (state.qualities[Quality.IMPRISONED] ?: 0) == 1
        val hazards = DeathHazards.hazards(nextAge, state.profile.sex, health, roadRisk, addicted, imprisoned)
        val roll = DeterministicRng(state.rngSalt, state.profile.lifeIndex, state.currentYear, RngStream.DEATH, eventId)
            .nextBounded(DeathHazards.PER_MILLION)
        return DeathHazards.classForRoll(hazards, roll)
    }

    /** Returns the updated NPC list and a recall key when this year moved a persistent relationship. */
    private fun updateClosestNpcs(
        state: GameState,
        year: Int,
        eventId: String,
        qualities: MutableMap<String, Int>,
        createdNpcs: List<Npc>,
    ): Pair<List<Npc>, String?> {
        val combined = (state.npcs + createdNpcs).distinctBy { it.id }.takeLast(MAX_PERSISTENT_NPCS)
        if (combined.isEmpty()) return emptyList<Npc>() to null
        // Spouse and children always stay in the close ring (D06); the rest rank by opinion.
        val ranked = combined.filter { it.alive }
            .sortedWith(compareBy({ pinRank(it.role) }, { -it.opinion }))
        val closeIds = ranked.take(CLOSEST_UPDATE_CAP).map { it.id }.toSet()
        val relationshipDelta = (qualities[Quality.FAMILY_OPINION] ?: 0) - (state.qualities[Quality.FAMILY_OPINION] ?: 0)
        var spouseDied = false
        var spouseDelta = 0
        val updated = combined.map { npc ->
            val elapsed = (year - npc.lastUpdatedYear).coerceIn(0, 5) // lazy catch-up bounded at five years
            if (npc.id !in closeIds || !npc.alive) {
                // Beyond the ring: decay-only bookkeeping, no RNG rolls (Phase 1 D06 lazy catch-up).
                val age = (year - npc.birthYear).coerceAtLeast(0)
                val healthLoss = if (age > 50) ((age - 50) / 12).coerceAtLeast(0) else 0
                return@map npc.copy(
                    health = (npc.health - healthLoss * elapsed).coerceIn(0, 100),
                    lastUpdatedYear = year,
                )
            }
            val age = (year - npc.birthYear).coerceAtLeast(0)
            val opinionShift = when {
                relationshipDelta != 0 -> relationshipDelta
                npc.opinion > 0 -> -elapsed.coerceAtMost(1)
                npc.opinion < 0 -> elapsed.coerceAtMost(1)
                else -> 0
            }
            val decayedOpinion = (npc.opinion + opinionShift).coerceIn(-100, 100)
            if (npc.role == "spouse") spouseDelta = if (kotlin.math.abs(decayedOpinion) >= 15) decayedOpinion else 0
            val healthLoss = if (age > 50) ((age - 50) / 12).coerceAtLeast(1) else 0
            val health = (npc.health - healthLoss).coerceIn(0, 100)
            val deathThreshold = when {
                age < 50 -> 10L
                age < 65 -> 80L
                age < 80 -> 700L
                else -> 2_500L + ((age - 80).coerceAtMost(20) * 1_000L)
            } + (100 - health) * 25L
            val deathRoll = DeterministicRng(state.rngSalt, state.profile.lifeIndex, year, RngStream.NPC, "npc:${npc.id}").nextBounded(1_000_000)
            // roll below the threshold means the NPC dies this year (per-million rate, as authored)
            val dies = npc.alive && deathRoll < deathThreshold
            if (dies && npc.role == "spouse") spouseDied = true
            val memories = (if (relationshipDelta != 0) npc.memories + NpcMemory(year, eventId, relationshipDelta) else npc.memories)
                .filter { year - it.year <= 15 }.takeLast(5)
            npc.copy(
                opinion = decayedOpinion, health = health, alive = !dies,
                lastUpdatedYear = year, memories = memories,
            )
        }
        if (spouseDied) {
            // Widowhood moves the household out of "married"; remarriage eligibility opens in 1-2 years (R04).
            qualities[Quality.MARRIED] = 0
            qualities[Quality.MARRIED_SINCE] = 0
            qualities[Quality.FIRST_CHILD_YEAR] = 0
            qualities[Quality.REMARRIAGE_READY_YEAR] = year + 1
        }
        val recall = when {
            relationshipDelta > 0 -> "recall.family.positive"
            relationshipDelta < 0 -> "recall.family.negative"
            spouseDelta > 0 -> "recall.spouse.positive"
            spouseDelta < 0 -> "recall.spouse.negative"
            else -> null
        }
        return updated to recall
    }

    private fun pinRank(role: String): Int = when (role) {
        "spouse" -> 0
        "child" -> 1
        "mother", "father" -> 2
        else -> 3
    }

    // R02/D05 economy. All values are centi-WA integers (100 = 1 WA). Every income figure is an
    // explicit monthly rate x12; uninvested cash decays at the era dial (e5 = 35%, PARAM-R02-005
    // band 30..45) and hedges (gold, property) never decay in cash terms.
    private fun applyAnnualEconomy(state: GameState, qualities: MutableMap<String, Int>) {
        // Draft-service counter runs at every age.
        val serviceYears = qualities[Quality.SERVICE_YEARS] ?: 0
        if (serviceYears > 0) {
            val remaining = serviceYears - 1
            qualities[Quality.SERVICE_YEARS] = remaining
            qualities[Quality.SERVICE_MONTHS] = (qualities[Quality.SERVICE_MONTHS] ?: 0) + 12
            if (remaining == 0) {
                qualities[Quality.SERVING] = 0
                qualities[Quality.DRAFT_DONE] = 1
            }
        }
        if (state.age < 18) return // minors run no household ledger; their costs are the family's book

        // D05-E: decay the opening (unspent) balance at the e5 dial before the year's flow lands.
        qualities[Quality.MONEY] = ((qualities[Quality.MONEY] ?: 0).toLong() * (100 - E5_CASH_DECAY_PERCENT) / 100L)
            .coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

        val world = state.world
        val studying = (qualities[Quality.STUDENT] ?: 0) == 1
        val serving = (qualities[Quality.SERVING] ?: 0) == 1
        val employed = (qualities[Quality.EMPLOYED] ?: 0) == 1
        val education = qualities[Quality.EDUCATION] ?: 0
        val health = qualities[Quality.HEALTH] ?: 70
        val addicted = (qualities[Quality.ADDICTED] ?: 0) == 1
        val imprisoned = (qualities[Quality.IMPRISONED] ?: 0) == 1
        val monthly: Long = when {
            serving || imprisoned -> 0L
            studying -> 20L // 0.2 WA/month family allowance
            employed -> when {
                education >= 70 -> 380L // 3.8 WA skilled band
                education >= 45 -> 170L // 1.7 WA trades/clerical band
                else -> 125L // 1.25 WA minimum-wage band
            }
            else -> 0L
        }.let { base ->
            val supported = if (state.profile.familyBand == FamilyBand.HIGH && !employed && !studying && !serving) base + 80L else base
            val addictedCut = if (addicted) supported * 3 / 5 else supported
            if (health < 30) addictedCut * 3 / 5 else addictedCut
        }
        val annualIncome = monthly * 12L

        // R02-verified food figure: 0.36 WA per person per month = 432 units per person-year.
        val members = 1 + (qualities[Quality.CHILDREN] ?: 0) + if ((qualities[Quality.MARRIED] ?: 0) == 1) 1 else 0
        var expenses = 432L * members

        // Rent is a ratcheted share of income, payable only by independent households.
        val independent = (qualities[Quality.OWN_HOUSEHOLD] ?: 0) == 1 || (qualities[Quality.MARRIED] ?: 0) == 1
        val rentShare = (18 + world.rentPressure).coerceIn(18, 40)
        val rent = if (independent) {
            val base = annualIncome * rentShare / 100
            if (base > 0) base else 600L // 6 WA/yr floor for a zero-income independent household
        } else 0L
        expenses += rent

        // Mehr/school spike for school-age children is charged via content events at enrolment; the
        // annual ledger carries the recurring half only (documented, ESTIMATE).
        if (health < 45) expenses += (45 - health).toLong() * 5L // self-pay medical partial

        // R04 dissolution: alimony window paid monthly in 12-month steps per year (36-month default).
        val alimonyMonths = qualities[Quality.ALIMONY_MONTHS] ?: 0
        if (alimonyMonths > 0) {
            expenses += (qualities[Quality.ALIMONY_MONTHLY] ?: 0).toLong() * alimonyMonths.coerceAtMost(12)
            qualities[Quality.ALIMONY_MONTHS] = (alimonyMonths - 12).coerceAtLeast(0)
        }

        val debt = (qualities[Quality.DEBT] ?: 0).toLong().coerceAtLeast(0L)
        val debtService = debt * 12 / 100 // 12%/yr service charge, capped by cash below
        val cash = (qualities[Quality.MONEY] ?: 0).toLong().coerceAtLeast(0L)
        val available = cash + annualIncome
        val expensePaid = minOf(available, expenses)
        var remaining = available - expensePaid
        val debtPaid = minOf(remaining, debtService)
        remaining -= debtPaid
        val shortfall = expenses - expensePaid
        qualities[Quality.MONEY] = remaining.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
        qualities[Quality.DEBT] = (debt - debtPaid + shortfall).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

        // Gold/currency holdings hedge the cash decay; property additionally drifts with a house-price index.
        val property = qualities[Quality.ASSET_PROPERTY] ?: 0
        if (property > 0) qualities[Quality.ASSET_PROPERTY] = (property.toLong() * 110L / 100L)
            .coerceAtMost(Int.MAX_VALUE.toLong()).toInt() // +10%/yr, ESTIMATE (Tehran house-price index shape)
    }

    /** D10-A: annual decay, mean reversion and soft caps. Integer steps keep the JVM model exact. */
    private fun applyAnnualStatModel(state: GameState, qualities: MutableMap<String, Int>) {
        val age = state.age
        // −0.5/yr after 30 and −1.5/yr after 50 (even-year integer steps); addiction doubles the loss.
        if (age >= 30 && age % 2 == 0) {
            val base = if (age >= 50) 3 else 1
            val loss = if ((qualities[Quality.ADDICTED] ?: 0) == 1) base * 2 else base
            qualities[Quality.HEALTH] = ((qualities[Quality.HEALTH] ?: 0) - loss).coerceIn(0, 100)
        }
        // education_capital fades −2/yr while out of the classroom.
        val studying = (qualities[Quality.STUDENT] ?: 0) == 1
        if (!studying && age >= 6) {
            qualities[Quality.EDUCATION] = ((qualities[Quality.EDUCATION] ?: 0) - 2).coerceAtLeast(0)
        }
        // mood mean-reverts toward 50 (±1/yr).
        val mood = qualities[Quality.MOOD] ?: 50
        qualities[Quality.MOOD] = when { mood > 50 -> mood - 1; mood < 50 -> mood + 1; else -> mood }
        // Soft caps: excess above the cap fades by a third per year; nothing is hard-zeroed.
        qualities[Quality.INTELLIGENCE] = softCap(qualities[Quality.INTELLIGENCE] ?: 0, INTELLIGENCE_SOFT_CAP)
        qualities[Quality.EDUCATION] = softCap(qualities[Quality.EDUCATION] ?: 0, EDUCATION_SOFT_CAP)
        qualities[Quality.HEALTH] = softCap(qualities[Quality.HEALTH] ?: 0, HEALTH_SOFT_CAP)
        qualities[Quality.ENERGY] = softCap(qualities[Quality.ENERGY] ?: 0, ENERGY_SOFT_CAP)
    }

    private fun softCap(value: Int, cap: Int): Int = if (value <= cap) value else cap + (value - cap) / 3

    /** D10-A: no stat gauge may grow more than +12 per year from one annual beat (Konkur tier sets are exempt — not gauges). */
    private fun applyPositiveStatCap(state: GameState, qualities: MutableMap<String, Int>) {
        STAT_POSITIVE_CAPS.forEach { stat ->
            val before = state.qualities[stat] ?: 0
            val after = qualities[stat] ?: before
            if (after > before + STAT_ANNUAL_INCREASE_CAP) qualities[stat] = before + STAT_ANNUAL_INCREASE_CAP
        }
    }

    /** R04: marriage/divorce/fertility transitions, driven only by quality deltas the content authored. */
    private fun applyHouseholdTransitions(
        state: GameState,
        qualities: MutableMap<String, Int>,
        createdNpcs: MutableList<Npc>,
    ) {
        val wasMarried = state.qualities[Quality.MARRIED] == 1
        val isMarried = qualities[Quality.MARRIED] == 1
        if (!wasMarried && isMarried) {
            qualities[Quality.MARRIED_SINCE] = state.currentYear
            qualities[Quality.DIVORCED] = 0
            qualities[Quality.REMARRIAGE_READY_YEAR] = 0
            qualities[Quality.CHILDREN] = qualities[Quality.CHILDREN] ?: 0
            val rng = DeterministicRng(state.rngSalt, state.profile.lifeIndex, state.currentYear, RngStream.MARRIAGE, "spouse")
            qualities[Quality.FIRST_CHILD_YEAR] = state.currentYear + 4 + rng.nextBounded(2).toInt()
            createdNpcs += createPartnerNpc(state, rng)
        } else if (wasMarried && !isMarried) {
            // Dissolution settlement (R04): dower liability, even asset split, 36-month alimony window, 2-year void before remarriage.
            val dower = (qualities[Quality.DOWER] ?: state.qualities[Quality.DOWER] ?: 0).coerceAtLeast(0)
            if (dower > 0) qualities[Quality.DEBT] = ((qualities[Quality.DEBT] ?: 0).toLong() + dower)
                .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            qualities[Quality.DOWER] = 0
            qualities[Quality.ASSET_GOLD] = (qualities[Quality.ASSET_GOLD] ?: state.qualities[Quality.ASSET_GOLD] ?: 0) / 2
            qualities[Quality.ASSET_PROPERTY] = (qualities[Quality.ASSET_PROPERTY] ?: state.qualities[Quality.ASSET_PROPERTY] ?: 0) / 2
            if ((qualities[Quality.ALIMONY_MONTHS] ?: 0) == 0) qualities[Quality.ALIMONY_MONTHS] = 36
            if ((qualities[Quality.ALIMONY_MONTHLY] ?: 0) == 0) qualities[Quality.ALIMONY_MONTHLY] = 30
            qualities[Quality.OWN_HOUSEHOLD] = 0
            qualities[Quality.DIVORCED] = 1
            qualities[Quality.MARRIED_SINCE] = 0
            qualities[Quality.FIRST_CHILD_YEAR] = 0
            qualities[Quality.REMARRIAGE_READY_YEAR] = state.currentYear + 2
        }
        // Fertility tick: delay since marriage already folded into FIRST_CHILD_YEAR; both parents must live.
        if (qualities[Quality.MARRIED] == 1) {
            val due = qualities[Quality.FIRST_CHILD_YEAR] ?: 0
            val count = qualities[Quality.CHILDREN] ?: 0
            if (due > 0 && state.currentYear >= due && count < 2) {
                // state.npcs holds last year's roster; a spouse already marked dead blocks births.
                val spouseGone = state.npcs.any { it.role == "spouse" && !it.alive }
                if (!spouseGone) {
                    val rng = DeterministicRng(state.rngSalt, state.profile.lifeIndex, state.currentYear, RngStream.FERTILITY, "birth:$count")
                    val sex = if (rng.nextBounded(2) == 0L) Sex.FEMALE else Sex.MALE
                    createdNpcs += createChildNpc(state, rng, count, sex)
                    qualities[Quality.CHILDREN] = count + 1
                    qualities[Quality.PARENT] = 1
                    qualities[Quality.FIRST_CHILD_YEAR] =
                        if (count + 1 >= 2) 0 else state.currentYear + 2 + rng.nextBounded(2).toInt()
                }
            }
        }
    }

    private fun createPartnerNpc(state: GameState, rng: DeterministicRng): Npc {
        val sex = if (state.profile.sex == Sex.MALE) Sex.FEMALE else Sex.MALE
        val offset = rng.nextBounded(7).toInt() - 3 // partner within +/-3 years of the protagonist
        return Npc(
            id = 1_000_000L + state.profile.lifeIndex * 100L + (state.currentYear % 90),
            role = "spouse",
            name = pickNpcName(if (sex == Sex.FEMALE) "female" else "male", state.profile.familySurname, rng),
            sex = sex,
            birthYear = state.currentYear - state.age - offset,
            opinion = 20,
            health = 84,
            city = state.profile.cityTier,
            incomeBand = state.profile.familyBand,
            educationBand = "unknown",
            lastUpdatedYear = state.currentYear,
        )
    }

    private fun createChildNpc(state: GameState, rng: DeterministicRng, count: Int, sex: Sex): Npc = Npc(
        id = 2_000_000L + state.profile.lifeIndex * 100L + count,
        role = "child",
        name = pickNpcName(if (sex == Sex.FEMALE) "female" else "male", state.profile.familySurname, rng),
        sex = sex,
        birthYear = state.currentYear,
        opinion = 60,
        health = 88,
        city = state.profile.cityTier,
        incomeBand = state.profile.familyBand,
        educationBand = "unknown",
        lastUpdatedYear = state.currentYear,
    )

    private fun pickNpcName(key: String, surname: String, rng: DeterministicRng): String {
        val table = nameTables[key].orEmpty()
        if (table.isEmpty()) return if (surname.isBlank()) key else "$key $surname"
        val name = table[rng.nextBounded(table.size.toLong()).toInt()]
        return if (surname.isBlank()) name else "$name $surname"
    }

    // D10-C: draft obligations are mechanically enforced. draft.next (male, 19, priority 110) is the
    // interactive trigger; anyone still unserved once education ends gets one pending year, then a
    // 2 x 12-month block at reduced income — inside the 14-24 month band.
    private fun applyDraftTick(state: GameState, qualities: MutableMap<String, Int>) {
        if (state.profile.sex != Sex.MALE) return
        if ((qualities[Quality.SERVING] ?: 0) == 1) { qualities[Quality.DRAFT_PENDING] = 0; return }
        if ((qualities[Quality.DRAFT_DONE] ?: 0) == 1) return
        val student = (qualities[Quality.STUDENT] ?: 0) == 1
        if (student || state.age < 19) return
        if ((qualities[Quality.DRAFT_PENDING] ?: 0) == 1) {
            qualities[Quality.DRAFT_PENDING] = 0
            qualities[Quality.SERVING] = 1
            qualities[Quality.SERVICE_YEARS] = 2
            qualities[Quality.EMPLOYED] = 0
            return
        }
        if ((qualities[Quality.DRAFT_DELAY_YEARS] ?: 0) == 0) {
            qualities[Quality.DRAFT_PENDING] = 1
            qualities[Quality.DRAFT_DELAY_YEARS] = 1
        }
    }

    /** D10-B: starting trait + every trait the player holds in the qualities map (gained via GAIN_TRAIT). */
    private fun activeTraits(state: GameState, qualities: Map<String, Int>): Set<Trait> {
        val traits = linkedSetOf(state.profile.startingTrait)
        Trait.entries.forEach { if (qualities[it.qualityId()] == 1) traits += it }
        return traits
    }

    /** D10-B/D10-C: trait and gate modifiers. Trait stacks multiply but stay within +/-20%; gates can zero an offer. */
    internal fun effectiveWeight(event: GameEvent, state: GameState): Long {
        val qualities = state.qualities
        val tags = eventPathTags(event)
        var weight = event.weight.coerceAtLeast(0).toLong()
        if ("marriage" in tags) {
            if ((qualities[Quality.MARRIED] ?: 0) == 1) return 0L
            if ((qualities[Quality.REMARRIAGE_READY_YEAR] ?: 0) > state.currentYear) return 0L
            weight = weight * marriageOfferPermille(state, qualities) / 1_000L
        }
        if ("divorce" in tags) {
            if ((qualities[Quality.MARRIED] ?: 0) != 1) return 0L
            weight = weight * divorcePressurePermille(state, qualities) / 1_000L
        }
        if ("job" in tags) weight = weight * jobAvailabilityPermille(state, qualities) / 1_000L
        val traits = activeTraits(state, qualities)
        var multiplier = 1.0
        if ("education" in tags && Trait.HARD_WORKING in traits) multiplier *= 1.10
        if ("mood_recovery" in tags && Trait.HARD_WORKING in traits) multiplier *= 0.95
        if ("risk" in tags) {
            if (Trait.BOLD in traits) multiplier *= 1.15
            if (Trait.PATIENT in traits) multiplier *= 0.90
        }
        if ("cautious" in tags) {
            if (Trait.PATIENT in traits) multiplier *= 1.10
            if (Trait.BOLD in traits) multiplier *= 0.90
        }
        if ("discovery" in tags && Trait.CURIOUS in traits) multiplier *= 1.08
        multiplier = multiplier.coerceIn(TRAIT_STACK_MIN, TRAIT_STACK_MAX)
        return (weight * (multiplier * 1000.0).toLong() / 1000L).coerceAtLeast(if (weight == 0L) 0L else 1L)
    }

    /** Path tags come from the author when set; inference covers the ids the shipped pack uses. */
    internal fun eventPathTags(event: GameEvent): Set<String> {
        val inferred = mutableSetOf<String>()
        val id = event.id.lowercase()
        if ("marriage" in id || "proposal" in id) inferred += "marriage"
        if ("divorce" in id) inferred += "divorce"
        val jobMarkers = arrayOf("job", "work", "employ", "salary", "promotion", "business", "consult", "civil_service", "summerjob", "career", "fired")
        if (jobMarkers.any { it in id }) inferred += "job"
        val effects = event.choices.flatMap { choice ->
            choice.effects +
                (choice.outcome?.run { successEffects + failureEffects } ?: emptyList()) +
                (choice.outcome?.branches?.flatMap { it.effects } ?: emptyList())
        } + event.ambientEffects
        if (effects.any { it.target == Quality.EDUCATION || it.target == Quality.KONKUR_TIER }) inferred += "education"
        if (effects.any { it.target == Quality.MOOD && it.value > 0 }) inferred += "mood_recovery"
        val bigSubtract = effects.any { it.op == EffectOp.SUBTRACT && (it.target == Quality.HEALTH || it.target == Quality.MONEY) && it.value >= 10 }
        if (bigSubtract || event.maturityTags.any { it in setOf("crime", "addiction", "hardship") }) inferred += "risk"
        return event.pathTags + inferred
    }

    // D10-C: marriage offer-rate curve. FEMALE peaks 22-30, MALE 25-33; city x band x employment x trait
    // scale the base rate; the "chemistry" slice of the decision stays luck-typed in the authored outcome.
    internal fun marriageOfferPermille(state: GameState, qualities: Map<String, Int>): Long {
        val age = state.age
        if (age < 18) return 0L
        val male = state.profile.sex == Sex.MALE
        val peak = if (male) age in 25..33 else age in 22..30
        val shoulder = if (male) age in 22..24 || age in 34..36 else age in 19..21 || age in 31..33
        val mid = if (male) age in 37..44 else age in 34..40
        val curve = when {
            peak -> 1_250L
            shoulder -> 800L
            mid -> 450L
            age <= 44 -> 220L
            else -> 80L
        }
        val city = when (state.profile.cityTier) {
            CityTier.TEHRAN -> 1_150L
            CityTier.LARGE_CITY -> 1_100L
            CityTier.SMALL_CITY -> 950L
            CityTier.RURAL -> 800L
        }
        val band = when (state.profile.familyBand) { FamilyBand.LOW -> 750L; FamilyBand.MIDDLE -> 1_000L; FamilyBand.HIGH -> 1_250L }
        val employed = if ((qualities[Quality.EMPLOYED] ?: 0) == 1) 1_150L else 850L
        val traits = activeTraits(state, qualities)
        val trait = when {
            Trait.HARD_WORKING in traits -> 1_150L
            Trait.BOLD in traits -> 1_100L
            Trait.SHY in traits -> 850L
            else -> 1_000L
        }
        return curve * city / 1_000L * band / 1_000L * employed / 1_000L * trait / 1_000L
    }

    // D10-C: divorce pressure — peaks in years 3..12 of the marriage, scaled by money stress, low mood,
    // hostile family opinion and addiction (each factor documented in the phase report).
    internal fun divorcePressurePermille(state: GameState, qualities: Map<String, Int>): Long {
        if ((qualities[Quality.MARRIED] ?: 0) != 1) return 0L
        val since = qualities[Quality.MARRIED_SINCE] ?: state.currentYear
        val years = (state.currentYear - since).coerceAtLeast(0)
        val curve = when {
            years < 3 -> 250L
            years <= 12 -> (1_000L - kotlin.math.abs(years - 8) * 80L).coerceAtLeast(100L)
            else -> 400L
        }
        var multiplier = 1_000L
        if ((qualities[Quality.DEBT] ?: 0) > 0) multiplier += 150L
        if ((qualities[Quality.MOOD] ?: 50) < 30) multiplier += 200L
        if ((qualities[Quality.FAMILY_OPINION] ?: 0) < 0) multiplier += 150L
        if ((qualities[Quality.ADDICTED] ?: 0) == 1) multiplier += 400L
        return curve * multiplier / 1_000L
    }

    // D10-C: job availability — youth unemployment (e5 ≈ 20%), education band, city tier and reputation.
    internal fun jobAvailabilityPermille(state: GameState, qualities: Map<String, Int>): Long {
        val education = qualities[Quality.EDUCATION] ?: 0
        val reputation = qualities[Quality.REPUTATION] ?: 0
        val educationFactor = when { education >= 70 -> 1_250L; education >= 45 -> 1_100L; else -> 900L }
        val reputationFactor = when { reputation >= 10 -> 1_100L; reputation < -10 -> 800L; else -> 1_000L }
        val youthPenalty = ((state.world.unemployment - 20).coerceIn(0, 40) * 12L).coerceIn(0L, 400L)
        val city = when (state.profile.cityTier) {
            CityTier.TEHRAN -> 1_100L
            CityTier.LARGE_CITY -> 1_050L
            CityTier.SMALL_CITY -> 950L
            CityTier.RURAL -> 800L
        }
        val base = (1_000L - youthPenalty) * educationFactor / 1_000L * reputationFactor / 1_000L * city / 1_000L
        return base.coerceIn(350L, 1_300L)
    }

    /**
     * D10-A/D02: no choice may move more than three D10 stat gauges (stat.*) across any of its
     * effect paths. Statuses, money, tiers, reputation and relationships are not gauges.
     */
    private fun validateChoiceStatBudget(choice: GameChoice) {
        val targets = mutableListOf<String>()
        choice.effects.forEach { targets += it.target }
        choice.outcome?.let { outcome ->
            outcome.successEffects.forEach { targets += it.target }
            outcome.failureEffects.forEach { targets += it.target }
            outcome.branches.forEach { branch -> branch.effects.forEach { targets += it.target } }
        }
        val stats = targets.filter { it.startsWith("stat.") }.toSet()
        require(stats.size <= MAX_STAT_GAUGES_PER_CHOICE) {
            "Choice ${choice.key} moves ${stats.size} stat gauges (${stats.joinToString(", ")}); the cap is $MAX_STAT_GAUGES_PER_CHOICE"
        }
    }

    private fun clampQuality(id: String, value: Int): Int = when (id) {
        Quality.HEALTH, Quality.ENERGY, Quality.MOOD, Quality.EDUCATION,
        Quality.INTELLIGENCE -> value.coerceIn(0, 100)
        Quality.REPUTATION, Quality.FAMILY_OPINION -> value.coerceIn(-100, 100)
        Quality.MONEY, Quality.DEBT -> value.coerceAtLeast(0)
        else -> value
    }

    private fun cooldown(event: GameEvent): Int = if (event.priority > 0) 0 else 5

    companion object {
        const val FIRST_LIFE_DEATH_FLOOR = 12
        const val MAX_LOGGED_YEARS = 100
        const val FALLBACK_EVENT_ID = "core.quiet.year"
        const val PASS_KEY = "pass"
        const val AUDIENCE_AMBIENT = "ambient"
        const val MAX_PERSISTENT_NPCS = 48
        const val CLOSEST_UPDATE_CAP = 8
        const val STAT_ANNUAL_INCREASE_CAP = 12
        const val MAX_STAT_GAUGES_PER_CHOICE = 3
        const val LUCKY_OUTCOME_BONUS = 50 // +5% on two-outcome success chances
        const val LUCKY_BRANCH_BONUS = 50 // shifts branched draws 5% toward the favourable (front) branches
        const val CAUTIOUS_CHANCE_BONUS = 100 // +/-10% on cautious outcomes for PATIENT/BOLD
        const val E5_CASH_DECAY_PERCENT = 35 // PARAM-R02-005 keeps the 30..45 band; e5 only at launch
        const val INTELLIGENCE_SOFT_CAP = 85
        const val EDUCATION_SOFT_CAP = 100
        const val HEALTH_SOFT_CAP = 90
        const val ENERGY_SOFT_CAP = 95
        const val TRAIT_STACK_MIN = 0.80
        const val TRAIT_STACK_MAX = 1.20
        val STAT_POSITIVE_CAPS = listOf(Quality.HEALTH, Quality.MOOD, Quality.EDUCATION, Quality.ENERGY, Quality.INTELLIGENCE)
    }
}

/**
 * The T03 random-number contract, literally implemented: a SplitMix64-family generator whose
 * state is seeded from the replay tuple (install salt, life index, year, stream domain, event).
 * Every draw in the engine is named by a [RngStream] — there is no other source of randomness.
 * [nextBounded] uses unsigned remainder; the distribution is not uniform enough to matter here
 * and the mapping is stable across JVMs (integer-only, no locale, no platform APIs).
 */
internal class DeterministicRng(
    salt: String,
    private val life: Int,
    private val year: Int,
    private val stream: RngStream,
    private val eventId: String,
) {
    private var state: Long = fnv1a64(salt) xor mix64(life.toLong()) xor mix64(year.toLong()) xor
        mix64(fnv1a64(stream.name)) xor mix64(fnv1a64(eventId))

    fun nextBounded(bound: Long): Long {
        require(bound > 0)
        return java.lang.Long.remainderUnsigned(nextLong(), bound)
    }

    private fun nextLong(): Long {
        state += GOLDEN_GAMMA
        var z = state
        z = (z xor (z ushr 30)) * MIX1
        z = (z xor (z ushr 27)) * MIX2
        return z xor (z ushr 31)
    }

    private fun mix64(input: Long): Long {
        var z = input
        z = (z xor (z ushr 30)) * MIX1
        z = (z xor (z ushr 27)) * MIX2
        return z xor (z ushr 31)
    }

    private fun fnv1a64(value: String): Long {
        var hash = -3750763034362895579L // 0xcbf29ce484222325
        value.toByteArray(Charsets.UTF_8).forEach { byte ->
            hash = hash xor (byte.toLong() and 0xff)
            hash *= 1099511628211L // 0x100000001b3
        }
        return hash
    }

    private companion object {
        // SplitMix64 constants: the same ones java.util.SplittableRandom uses internally.
        const val GOLDEN_GAMMA = -7046029254386353131L // 0x9E3779B97F4A7C15
        const val MIX1 = -4658895280553007687L // 0xBF58476D1CE4E5B9
        const val MIX2 = -7723592293110705685L // 0x94D049BB133111EB
    }
}

/**
 * The D10 death-hazard table, in fixed-point per-million-per-year units.
 * [ESTIMATE] derived from R05 aggregates (19,540 road deaths/1404, 80% male, the 18–24 band
 * holding 17.6%, Shahrivar ×1.4 seasonality is NOT modelled here because years have no month).
 * These values must be reconciled against a life table before ship (OQ-R05-01); they are a
 * defensible shape, not citations.
 */
internal object DeathHazards {
    const val PER_MILLION = 1_000_000L

    data class Row(
        val trafficMale: Long,
        val trafficFemale: Long,
        val drugMale: Long,
        val drugFemale: Long,
        val illness: Long,
        val other: Long,
    )

    fun rowFor(age: Int): Row = when {
        age < 15 -> Row(40, 30, 0, 0, 300, 200)
        age < 25 -> Row(600, 140, 100, 5, 200, 100)
        age < 35 -> Row(450, 110, 200, 10, 400, 200)
        age < 50 -> Row(350, 90, 300, 15, 1_200, 400)
        age < 65 -> Row(300, 100, 300, 20, 5_500, 1_000)
        age < 80 -> Row(250, 120, 200, 30, 22_000, 3_000)
        else -> Row(150, 100, 100, 40, 80_000, 12_000)
    }

    /** Lower health worsens the illness hazard (D10: health is a state, not a stat silo). */
    fun illnessBonus(health: Int): Long = (100 - health.coerceIn(0, 100)) * 80L

    /** Hazards per cause in this order: traffic, drug, illness, other. */
    fun hazards(
        age: Int,
        sex: Sex,
        health: Int,
        roadRisk: Int,
        addicted: Boolean,
        imprisoned: Boolean,
    ): LongArray {
        val row = rowFor(age)
        var traffic = (if (sex == Sex.MALE) row.trafficMale else row.trafficFemale) + roadRisk.toLong() * 10L
        var drug = if (sex == Sex.MALE) row.drugMale else row.drugFemale
        var illness = row.illness + illnessBonus(health)
        var other = row.other
        if (addicted) {
            drug = drug * 5 / 2 // D10: addiction ×2.5 drug hazard
            traffic = traffic * 3 / 2
        }
        if (imprisoned) {
            traffic = traffic * 13 / 10 // D10: imprisonment ×1.3 all causes
            drug = drug * 13 / 10
            illness = illness * 13 / 10
            other = other * 13 / 10
        }
        return longArrayOf(traffic, drug, illness, other)
    }

    /** Maps a 0..999_999 roll onto a cause class, or null when no cause's interval contains the roll. */
    fun classForRoll(hazards: LongArray, roll: Long): String? {
        val causes = arrayOf("traffic", "drug", "illness", "other")
        var cursor = 0L
        for (index in causes.indices) {
            cursor += hazards[index]
            if (roll < cursor) return causes[index]
        }
        return null
    }
}
