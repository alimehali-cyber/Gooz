package ir.ananas.engine

import ir.ananas.model.*

/** Deterministic, locale-free yearly simulation. No Android types or localized strings live here. */
class SimulationEngine(private val events: List<GameEvent>) {
    private val eventsByAge: Array<List<GameEvent>> = Array(101) { age ->
        events.filter { it.id != SimulationEngine.FALLBACK_EVENT_ID && age in it.ageFrom..it.ageTo }
    }

    fun beginYear(state: GameState, familyMode: Boolean = false): PendingYear {
        require(state.profile.alive) { "Cannot advance a finished life" }
        val ageBucket = eventsByAge[state.age.coerceIn(0, 100)]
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

    fun resolveChoice(state: GameState, pending: PendingYear, choiceKey: String): Pair<GameState, YearResult> {
        require(pending.year == state.currentYear && pending.age == state.age) { "Pending year does not match save" }
        val choice = pending.event.choices.firstOrNull { it.key == choiceKey }
            ?: throw IllegalArgumentException("Unknown choice: $choiceKey")
        val outcome = choice.outcome?.let { table ->
            require(table.chancePermille in 0..1_000)
            val roll = DeterministicRng(state.rngSalt, state.profile.lifeIndex, pending.year, table.stream, "${pending.event.id}:${choice.key}").nextBounded(1_000)
            if (roll < table.chancePermille) table.successEffects to table.successFactorKeys
            else table.failureEffects to table.failureFactorKeys
        }
        val updated = state.qualities.toMutableMap()
        (choice.effects + outcome?.first.orEmpty()).forEach { effect ->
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
        applyAnnualEconomy(state.age, updated)
        val deltas = updated.mapNotNull { (quality, after) ->
            val before = state.qualities[quality] ?: 0
            if (before == after) null else Delta(quality, before, after)
        }

        val nextAge = state.age + 1
        val nextYear = state.currentYear + 1
        val deathCause = deathCause(state, nextAge, pending.event.id)
        val died = deathCause != null
        val profile = if (died) state.profile.copy(alive = false, deathYear = nextYear, deathCause = deathCause) else state.profile
        val world = state.world.copy(year = nextYear)
        val npcs = updateClosestNpcs(state, pending, updated)
        val result = YearResult(
            year = pending.year,
            age = pending.age,
            eventId = pending.event.id,
            bodyKey = pending.event.bodyKey, eventVersion = pending.event.version,
            choiceKey = choice.key,
            traceFactorKeys = outcome?.second?.take(3) ?: pending.event.causalFactorKeys.take(3),
            deltas = deltas,
            previewKey = pending.event.previewKey,
            died = died,
            deathCauseClass = deathCause,
        )
        val next = state.copy(
            profile = profile,
            age = nextAge,
            currentYear = nextYear,
            qualities = updated,
            firedEvents = state.firedEvents + (pending.event.id to pending.year),
            npcs = npcs,
            world = world,
            yearResults = (state.yearResults + result).takeLast(MAX_LOGGED_YEARS),
            choiceLog = state.choiceLog + ChoiceRecord(pending.year, pending.event.id, choice.key, pending.event.version),
        )
        return next to result
    }

    private fun weightedPick(candidates: List<GameEvent>, state: GameState, stream: RngStream): GameEvent? {
        if (candidates.isEmpty()) return null
        val weights = candidates.map { event ->
            val yearsSince = state.currentYear - (state.firedEvents[event.id] ?: Int.MIN_VALUE / 2)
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
        // Fixed-point hazards per million, deliberately low in youth and age-shaped in later life.
        val illness = when {
            nextAge < 30 -> 20
            nextAge < 50 -> 80
            nextAge < 65 -> 420
            nextAge < 80 -> 3_500
            else -> 18_000 + ((nextAge - 80).coerceAtMost(20) * 1_500)
        } + (100 - health).coerceAtLeast(0) * 80
        val traffic = if (nextAge in 18..29) 2_500 + roadRisk * 20 else if (nextAge in 30..59) 900 + roadRisk * 10 else 150
        val roll = DeterministicRng(state.rngSalt, state.profile.lifeIndex, state.currentYear, RngStream.DEATH, eventId)
            .nextBounded(1_000_000)
        return when {
            roll < traffic -> "traffic"
            roll < traffic + illness -> "illness"
            else -> null
        }
    }

    private fun updateClosestNpcs(state: GameState, pending: PendingYear, qualities: Map<String, Int>): List<Npc> {
        if (state.npcs.isEmpty()) return emptyList()
        val activeIds = state.npcs.filter { it.alive }.sortedByDescending { it.opinion }.take(8).map { it.id }.toSet()
        val relationshipDelta = (qualities[Quality.FAMILY_OPINION] ?: 0) - (state.qualities[Quality.FAMILY_OPINION] ?: 0)
        return state.npcs.map { npc ->
            if (npc.id !in activeIds) return@map npc
            val elapsed = (pending.year - npc.lastUpdatedYear).coerceIn(1, 5)
            val age = (pending.year - npc.birthYear).coerceAtLeast(0)
            val decayedOpinion = when {
                relationshipDelta != 0 -> npc.opinion + relationshipDelta
                npc.opinion > 0 -> (npc.opinion - elapsed).coerceAtLeast(0)
                npc.opinion < 0 -> (npc.opinion + elapsed).coerceAtMost(0)
                else -> 0
            }.coerceIn(-100, 100)
            val healthLoss = if (age > 50) ((age - 50) / 12).coerceAtLeast(1) else 0
            val health = (npc.health - healthLoss).coerceIn(0, 100)
            val deathThreshold = when {
                age < 50 -> 10
                age < 65 -> 80
                age < 80 -> 700
                else -> 2_500 + ((age - 80).coerceAtMost(20) * 1_000)
            } + (100 - health) * 25
            val deathRoll = DeterministicRng(state.rngSalt, state.profile.lifeIndex, pending.year, RngStream.NPC, "npc:${npc.id}").nextBounded(1_000_000)
            val memories = (if (relationshipDelta != 0) npc.memories + NpcMemory(pending.year, pending.event.id, relationshipDelta) else npc.memories)
                .filter { pending.year - it.year <= 15 }.takeLast(5)
            npc.copy(
                opinion = decayedOpinion, health = health, alive = npc.alive && deathRoll >= deathThreshold,
                lastUpdatedYear = pending.year, memories = memories,
            )
        }
    }

    private fun applyAnnualEconomy(age: Int, qualities: MutableMap<String, Int>) {
        if (age < 20) return
        val cash = qualities[Quality.MONEY] ?: 0
        val serviceYears = qualities[Quality.SERVICE_YEARS] ?: 0
        // DESIGN tuning knob: employed life nets +2.4 WA per year; uninvested cash decays by 35%.
        // Values remain centi-WA integers; no Toman conversion is implied.
        val next = when {
            serviceYears > 0 -> {
                val remaining = serviceYears - 1
                qualities[Quality.SERVICE_YEARS] = remaining
                if (remaining == 0) qualities[Quality.SERVING] = 0
                cash.toLong() * 65L / 100L
            }
            (qualities[Quality.EMPLOYED] ?: 0) == 1 -> {
                val income = 240L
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
    }
}

/** A stream must always be explicitly named at the call site (SELECT, DEATH, etc.). */
private class DeterministicRng(
    salt: String,
    private val life: Int,
    private val year: Int,
    private val stream: RngStream,
    private val eventId: String,
) {
    private var state = fnv1a64(salt) xor mix(life.toLong()) xor mix(year.toLong()) xor
        mix(stream.name.hashCode().toLong()) xor mix(fnv1a64(eventId))

    fun nextBounded(bound: Long): Long {
        require(bound > 0)
        return java.lang.Long.remainderUnsigned(nextLong(), bound)
    }

    private fun nextLong(): Long {
        state += -7046029254386353131L
        return mix(state)
    }

    private fun mix(input: Long): Long {
        var z = input
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return z xor (z ushr 31)
    }

    private fun fnv1a64(value: String): Long {
        var hash = -3750763034362895579L
        value.toByteArray(Charsets.UTF_8).forEach { byte ->
            hash = hash xor (byte.toLong() and 0xff)
            hash *= 1099511628211L
        }
        return hash
    }
}

private fun fnv1a64(value: String): Long {
    var hash = -3750763034362895579L
    value.toByteArray(Charsets.UTF_8).forEach { byte ->
        hash = hash xor (byte.toLong() and 0xff)
        hash *= 1099511628211L
    }
    return hash
}

private fun mix(input: Long): Long {
    var z = input
    z = (z xor (z ushr 30)) * -4658895280553007687L
    z = (z xor (z ushr 27)) * -7723592293110705685L
    return z xor (z ushr 31)
}
