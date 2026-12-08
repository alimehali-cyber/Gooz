package ir.ananas.content

import ir.ananas.model.*

/** Minimal dependency-free JSON reader — the harness must not add a parser dependency to the module. */
internal object MiniJson {
    private var i = 0
    private lateinit var s: String

    fun parseObject(text: String): Map<String, Any?> {
        s = text; i = 0
        skipWs()
        val out = parseObject()
        skipWs()
        return out
    }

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
