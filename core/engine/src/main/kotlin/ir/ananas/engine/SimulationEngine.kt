package ir.ananas.engine

import ir.ananas.model.*

/** Deterministic, locale-free yearly simulation. No Android types or localized strings live here. */
class SimulationEngine(private val events: List<GameEvent>) {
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
        val outcome = resolveOutcome(state, pending, choice)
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
        val ambient = applyAmbient(state, updated, familyMode)
        applyAnnualEconomy(state.age, updated)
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
            rentPressure = (state.world.rentPressure + 2).coerceAtMost(100),
        )
        val (npcs, recallKey) = updateClosestNpcs(state, state.currentYear, eventId, updated)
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

    private fun resolveOutcome(
        state: GameState,
        pending: PendingYear,
        choice: GameChoice,
    ): Pair<List<Effect>, List<String>>? {
        val table = choice.outcome ?: return null
        if (table.branches.isNotEmpty()) {
            val roll = DeterministicRng(state.rngSalt, state.profile.lifeIndex, pending.year, table.stream, "${pending.event.id}:${choice.key}").nextBounded(1_000)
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
        return if (roll < table.chancePermille) table.successEffects to table.successFactorKeys
        else table.failureEffects to table.failureFactorKeys
    }

    /** Shared effect application. Money is centi-WA and integer; shortfalls become debt (D02/D10). */
    private fun applyEffects(updated: MutableMap<String, Int>, effects: List<Effect>) {
        effects.forEach { effect ->
            val before = updated[effect.target] ?: 0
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
            (event.weight.coerceAtLeast(0).toLong() * recencyPercent / 100L).coerceAtLeast(1L)
        }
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
        qualities: Map<String, Int>,
    ): Pair<List<Npc>, String?> {
        if (state.npcs.isEmpty()) return emptyList<Npc>() to null
        val activeIds = state.npcs.filter { it.alive }.sortedByDescending { it.opinion }.take(8).map { it.id }.toSet()
        val relationshipDelta = (qualities[Quality.FAMILY_OPINION] ?: 0) - (state.qualities[Quality.FAMILY_OPINION] ?: 0)
        val updated = state.npcs.map { npc ->
            if (npc.id !in activeIds) return@map npc
            val elapsed = (year - npc.lastUpdatedYear).coerceIn(1, 5)
            val age = (year - npc.birthYear).coerceAtLeast(0)
            val decayedOpinion = when {
                relationshipDelta != 0 -> npc.opinion + relationshipDelta
                npc.opinion > 0 -> (npc.opinion - elapsed).coerceAtLeast(0)
                npc.opinion < 0 -> (npc.opinion + elapsed).coerceAtMost(0)
                else -> 0
            }.coerceIn(-100, 100)
            val healthLoss = if (age > 50) ((age - 50) / 12).coerceAtLeast(1) else 0
            val health = (npc.health - healthLoss).coerceIn(0, 100)
            val deathThreshold = when {
                age < 50 -> 10L
                age < 65 -> 80L
                age < 80 -> 700L
                else -> 2_500L + ((age - 80).coerceAtMost(20) * 1_000L)
            } + (100 - health) * 25L
            val deathRoll = DeterministicRng(state.rngSalt, state.profile.lifeIndex, year, RngStream.NPC, "npc:${npc.id}").nextBounded(1_000_000)
            val memories = (if (relationshipDelta != 0) npc.memories + NpcMemory(year, eventId, relationshipDelta) else npc.memories)
                .filter { year - it.year <= 15 }.takeLast(5)
            npc.copy(
                opinion = decayedOpinion, health = health, alive = npc.alive && deathRoll >= deathThreshold,
                lastUpdatedYear = year, memories = memories,
            )
        }
        val recall = when {
            relationshipDelta > 0 -> "recall.family.positive"
            relationshipDelta < 0 -> "recall.family.negative"
            else -> null
        }
        return updated to recall
    }

    private fun applyAnnualEconomy(age: Int, qualities: MutableMap<String, Int>) {
        if (age < 20) return
        val cash = qualities[Quality.MONEY] ?: 0
        val serviceYears = qualities[Quality.SERVICE_YEARS] ?: 0
        // DESIGN tuning knob (R02/D05): employed life nets +1.8 WA per year; uninvested cash decays by 35%/year
        // (Iran CPI 1404 ≈ 51% face, PARAM-R02-005 keeps −30 to −45%). Values remain centi-WA integers.
        val next = when {
            serviceYears > 0 -> {
                val remaining = serviceYears - 1
                qualities[Quality.SERVICE_YEARS] = remaining
                if (remaining == 0) qualities[Quality.SERVING] = 0
                cash.toLong() * 65L / 100L
            }
            (qualities[Quality.EMPLOYED] ?: 0) == 1 -> {
                val income = 180L
                val debt = (qualities[Quality.DEBT] ?: 0).toLong().coerceAtLeast(0L)
                val paid = minOf(debt, income)
                qualities[Quality.DEBT] = (debt - paid).toInt()
                cash.toLong() + income - paid
            }
            else -> cash.toLong() * 65L / 100L
        }
        qualities[Quality.MONEY] = next.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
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
