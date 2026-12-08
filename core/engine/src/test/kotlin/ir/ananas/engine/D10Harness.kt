package ir.ananas.engine

import ir.ananas.model.*
import java.io.File

/**
 * Phase 1 exit-gate harness: 10,000 deterministic lives played JVM-side against the authored
 * pack (plus nothing else) to print the D10 report. This is an engineering probe, not a CI gate —
 * its numbers are recorded in docs/IMPLEMENTATION_MAP.md, not enforced.
 *
 * Policy (deliberately simple, same for every life): at each year take the first of
 * ["continue", "study", "serve", "consider", "play"] present in the event's choices,
 * else the event's first choice. Konkur is always attempted; marriage is always considered.
 *
 * Run it with: ./gradlew :core:engine:d10Harness
 */
object D10Harness {

    private val POLICY = listOf("continue", "study", "serve", "consider", "play")

    data class Report(
        val lives: Int,
        val deaths: Int,
        val medianAgeAtDeath: Int,
        val censoredAt80: Int,
        val konkurAdmissions: Int,
        val konkurAttempts: Int,
        val marriedBy35: Int,
        val marriedEver: Int,
        val medianEducation: Int,
        val medianDebtAtDeath: Int,
        val causeHistogram: Map<String, Int>,
    )

    @JvmStatic
    fun main(args: Array<String>) {
        val liveSet = File(System.getProperty("user.dir")).let { dir ->
            if (File(dir, "settings.gradle.kts").exists()) dir else dir.parentFile.parentFile
        }
        val eventsFile = liveSet.resolve("app/src/main/assets/content/events.json")
        val events = MiniJson.parseEvents(eventsFile.readText())
        require(events.isNotEmpty()) { "no events parsed from $eventsFile" }
        println("D10-HARNESS lives=10000 pack=${events.size} events (authored pack, unmodified)")

        val engine = SimulationEngine(events)
        val ages = mutableListOf<Int>()
        var censored = 0
        var konkurAttempts = 0
        var konkurAdmissions = 0
        var marriedBy35 = 0
        var marriedEver = 0
        val educations = mutableListOf<Int>()
        val debts = mutableListOf<Int>()
        val causes = sortedMapOf<String, Int>()

        repeat(10_000) { index ->
            val seed = "d10-harness-$index"
            val profile = CharacterProfile(
                name = "harness",
                sex = if (index % 2 == 0) Sex.FEMALE else Sex.MALE,
                cityTier = CityTier.entries[index % CityTier.entries.size],
                familyBand = FamilyBand.entries[(index * 7 + 3) % FamilyBand.entries.size],
                startingTrait = Trait.entries[index % Trait.entries.size],
                birthYear = 1405, lifeIndex = 1,
            )
            val qualities = mapOf(
                Quality.HEALTH to 78, Quality.ENERGY to 72, Quality.MOOD to 58,
                Quality.EDUCATION to 40, Quality.INTELLIGENCE to 50,
                Quality.REPUTATION to 0, Quality.FAMILY_OPINION to 15,
                Quality.MONEY to 800, Quality.DEBT to 0,
                Quality.STUDENT to 1, Quality.EMPLOYED to 0, Quality.SERVING to 0, Quality.SERVICE_YEARS to 0,
                Quality.FLAG_STUDIED to 0, Quality.FLAG_PLAYED_OUTSIDE to 0,
            )
            var state = GameState(
                saveId = "d10-$index", rngSalt = seed, profile = profile,
                age = 0, introStage = 3, currentYear = 1405,
                qualities = qualities, world = EraPresets.worldState("e5", 1405),
            )
            var marriedAt: Int? = null
            while (state.profile.alive && state.age < 80) {
                val pending = engine.beginYear(state)
                val choice = POLICY.firstOrNull { key -> pending.event.choices.any { it.key == key } }
                    ?: pending.event.choices.first().key
                if (pending.event.id == "edu.konkur.result" && choice == "continue") {
                    konkurAttempts++
                    val (next, _) = engine.resolveChoice(state, pending, choice)
                    if ((next.qualities[Quality.KONKUR_TIER] ?: 4) in 1..3) konkurAdmissions++
                    state = next
                } else {
                    state = engine.resolveChoice(state, pending, choice).first
                }
                if ((state.qualities[Quality.MARRIED] ?: 0) == 1 && marriedAt == null) marriedAt = state.age
            }
            if (state.profile.alive) censored++
            ages += state.age
            if (marriedAt != null) {
                marriedEver++
                if (marriedAt!! <= 35) marriedBy35++
            }
            educations += state.qualities[Quality.EDUCATION] ?: 0
            debts += state.qualities[Quality.DEBT] ?: 0
            val cause = state.profile.deathCause ?: "censored_at_80"
            causes[cause] = (causes[cause] ?: 0) + 1
        }

        val sorted = ages.sorted()
        val medianAge = sorted[sorted.size / 2]
        val medEdu = educations.sorted()[educations.size / 2]
        val medDebt = debts.sorted()[debts.size / 2]
        println("D10-HARNESS median-age-at-death-or-censored=$medianAge")
        println("D10-HARNESS censored-at-80=$censored")
        println("D10-HARNESS konkur-attempts=$konkurAttempts admissions=$konkurAdmissions rate=${if (konkurAttempts == 0) "n/a" else "%.1f%%".format(100.0 * konkurAdmissions / konkurAttempts)}")
        println("D10-HARNESS married-ever=$marriedEver married-by-35=$marriedBy35")
        println("D10-HARNESS median-education-capital=$medEdu")
        println("D10-HARNESS median-debt-at-end=$medDebt")
        println("D10-HARNESS deaths-by-cause=" + causes.entries.joinToString(", ") { "${it.key}=${it.value}" })
        println("D10-HARNESS done")
    }
}

/** Minimal dependency-free JSON reader — the harness must not add a parser dependency to the module. */
private object MiniJson {
    private var i = 0
    private lateinit var s: String

    fun parseEvents(text: String): List<GameEvent> {
        s = text; i = 0
        skipWs()
        expect('[')
        val out = mutableListOf<GameEvent>()
        skipWs()
        if (peek() == ']') { i++; return out }
        while (true) {
            out += parseEvent()
            skipWs()
            if (peek() == ',') { i++; skipWs(); continue }
            expect(']'); break
        }
        return out
    }

    private fun parseEvent(): GameEvent {
        val obj = parseObject()
        @Suppress("UNCHECKED_CAST")
        fun list(name: String): List<Map<String, Any?>> = (obj[name] as? List<Any?>)?.map { it as Map<String, Any?> }.orEmpty()
        fun strList(name: String): List<String> = (obj[name] as? List<Any?>)?.map { it.toString() }.orEmpty()
        fun effects(name: String): List<Effect> = list(name).map { e ->
            Effect(
                target = e["target"].toString(),
                op = EffectOp.valueOf(e["op"].toString()),
                value = (e["value"] as Number).toInt(),
                min = (e["min"] as? Number)?.toInt() ?: Int.MIN_VALUE,
                max = (e["max"] as? Number)?.toInt() ?: Int.MAX_VALUE,
            )
        }
        val choices = list("choices").map { choice ->
            val outcome = (choice["outcome"] as? Map<*, *>)?.let { raw ->
                val o = raw as Map<String, Any?>
                OutcomeTable(
                    chancePermille = (o["chancePermille"] as? Number)?.toInt() ?: 0,
                    successEffects = (o["successEffects"]?.let { (it as List<Any?>).map { e -> e as Map<String, Any?> } })
                        ?.map { e -> Effect(e["target"].toString(), EffectOp.valueOf(e["op"].toString()), (e["value"] as Number).toInt()) }.orEmpty(),
                    failureEffects = (o["failureEffects"]?.let { (it as List<Any?>).map { e -> e as Map<String, Any?> } })
                        ?.map { e -> Effect(e["target"].toString(), EffectOp.valueOf(e["op"].toString()), (e["value"] as Number).toInt()) }.orEmpty(),
                    successFactorKeys = (o["successFactors"] as? List<Any?>)?.map { it.toString() }.orEmpty(),
                    failureFactorKeys = (o["failureFactors"] as? List<Any?>)?.map { it.toString() }.orEmpty(),
                    stream = RngStream.valueOf(o["stream"]?.toString() ?: "OUTCOME"),
                    branches = (o["branches"] as? List<Any?>)?.map { b ->
                        val br = b as Map<String, Any?>
                        OutcomeBranch(
                            permille = (br["permille"] as Number).toInt(),
                            effects = (br["effects"]?.let { (it as List<Any?>).map { e -> e as Map<String, Any?> } })
                                ?.map { e -> Effect(e["target"].toString(), EffectOp.valueOf(e["op"].toString()), (e["value"] as Number).toInt()) }.orEmpty(),
                            factorKeys = (br["factors"] as? List<Any?>)?.map { it.toString() }.orEmpty(),
                        )
                    }.orEmpty(),
                )
            }
            GameChoice(
                key = choice["key"].toString(),
                labelKey = choice["label"].toString(),
                effects = (choice["effects"]?.let { (it as List<Any?>).map { e -> e as Map<String, Any?> } })
                    ?.map { e -> Effect(e["target"].toString(), EffectOp.valueOf(e["op"].toString()), (e["value"] as Number).toInt(),
                        (e["min"] as? Number)?.toInt() ?: Int.MIN_VALUE, (e["max"] as? Number)?.toInt() ?: Int.MAX_VALUE) }.orEmpty(),
                consequenceBand = choice["band"]?.toString() ?: "medium",
                outcome = outcome,
            )
        }
        val conditions = list("conditions").map { c ->
            Condition(
                quality = c["quality"]?.toString()?.takeIf { it.isNotBlank() },
                minimum = (c["minimum"] as? Number)?.toInt(),
                maximum = (c["maximum"] as? Number)?.toInt(),
                sex = c["sex"]?.toString()?.takeIf { it.isNotBlank() }?.let(Sex::valueOf),
            )
        }
        return GameEvent(
            id = obj["id"].toString(),
            version = (obj["version"] as Number).toInt(),
            pack = obj["pack"].toString(),
            ageFrom = (obj["ageFrom"] as Number).toInt(),
            ageTo = (obj["ageTo"] as Number).toInt(),
            priority = (obj["priority"] as Number).toInt(),
            weight = (obj["weight"] as Number).toInt(),
            titleKey = obj["title"].toString(),
            bodyKey = obj["body"].toString(),
            previewKey = obj["preview"].toString(),
            choices = choices,
            conditions = conditions,
            maturityTags = strList("maturity").toSet(),
            calendarTag = obj["calendar"]?.toString()?.let { if (it == "null" || it.isBlank()) null else it },
            causalFactorKeys = strList("causal"),
            audience = obj["audience"]?.toString() ?: "primary",
            ambientEffects = effects("ambientEffects"),
            pathTags = emptySet(),
        )
    }

    private fun parseObject(): Map<String, Any?> {
        expect('{')
        val out = LinkedHashMap<String, Any?>()
        skipWs()
        if (peek() == '}') { i++; return out }
        while (true) {
            skipWs()
            val key = parseString()
            skipWs(); expect(':')
            out[key] = parseValue()
            skipWs()
            if (peek() == ',') { i++; continue }
            expect('}'); break
        }
        return out
    }

    private fun parseValue(): Any? {
        skipWs()
        return when (val c = peek()) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't' -> literal("true", true)
            'f' -> literal("false", false)
            'n' -> literal("null", null)
            else -> parseNumber()
        }
    }

    private fun parseArray(): List<Any?> {
        expect('[')
        val out = mutableListOf<Any?>()
        skipWs()
        if (peek() == ']') { i++; return out }
        while (true) {
            out += parseValue()
            skipWs()
            if (peek() == ',') { i++; continue }
            expect(']'); break
        }
        return out
    }

    private fun parseString(): String {
        expect('"')
        val sb = StringBuilder()
        while (true) {
            val c = s[i++]
            when (c) {
                '"' -> return sb.toString()
                '\\' -> when (val e = s[i++]) {
                    '"' -> sb.append('"'); '\\' -> sb.append('\\'); '/' -> sb.append('/')
                    'b' -> sb.append('\b'); 'f' -> sb.append(''); 'n' -> sb.append('\n')
                    'r' -> sb.append('\r'); 't' -> sb.append('\t')
                    'u' -> { sb.append(s.substring(i, i + 4).toInt(16).toChar()); i += 4 }
                    else -> error("bad escape \\$e")
                }
                else -> sb.append(c)
            }
        }
    }

    private fun parseNumber(): Number {
        val start = i
        while (i < s.length && (s[i].isDigit() || s[i] in "-+.eE")) i++
        val raw = s.substring(start, i)
        return raw.toLongOrNull() ?: raw.toDouble()
    }

    private fun <T> literal(word: String, value: T): T {
        require(s.startsWith(word, i)) { "expected '$word' at $i" }
        i += word.length
        return value
    }

    private fun peek(): Char = s[i]
    private fun skipWs() { while (i < s.length && s[i].isWhitespace()) i++ }
    private fun expect(c: Char) {
        skipWs()
        require(i < s.length && s[i] == c) { "expected '$c' at $i in: ${s.substring(maxOf(0, i - 40), minOf(s.length, i + 40))}" }
        i++
    }
}
