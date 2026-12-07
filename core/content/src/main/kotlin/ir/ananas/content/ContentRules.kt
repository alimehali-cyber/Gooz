package ir.ananas.content

import ir.ananas.model.GameEvent
import ir.ananas.text.Fa

/** Build/runtime gate for the authored pack, mirroring the shared text budget in the suite. */
object ContentRules {
    fun validate(events: List<GameEvent>, strings: Map<String, String>): List<String> = buildList {
        if (events.none { it.id == "core.quiet.year" }) add("Missing generic-year fallback")
        if (events.map { it.id }.distinct().size != events.size) add("Duplicate event id")
        events.forEach { event ->
            if (event.id.isBlank()) add("Event id cannot be blank")
            if (event.choices.size !in 2..3) add("${event.id}: expected 2–3 choices")
            if (event.causalFactorKeys.size !in 2..3) add("${event.id}: expected 2–3 authored causal factors")
            if (event.ageFrom !in 0..100 || event.ageTo !in event.ageFrom..100) add("${event.id}: invalid age range")
            if (event.weight <= 0) add("${event.id}: weight must be positive")
            val body = strings[event.bodyKey]
            val title = strings[event.titleKey]
            val preview = strings[event.previewKey]
            if (title == null) add("${event.id}: missing title key ${event.titleKey}")
            if (body == null) add("${event.id}: missing body key ${event.bodyKey}")
            if (preview == null) add("${event.id}: missing preview key ${event.previewKey}")
            if (body != null) {
                val bodyLimit = if (event.choices.size == 3) 240 else 300
                if (Fa.measure(body) > bodyLimit) add("${event.id}: body exceeds $bodyLimit graphemes")
            }
            if (preview != null && Fa.measure(preview) > 40) add("${event.id}: preview exceeds 40 graphemes")
            var total = (body?.let(Fa::measure) ?: 0) + 60 // authored trace allowance
            event.choices.forEach { choice ->
                val label = strings[choice.labelKey]
                if (label == null) add("${event.id}: missing choice key ${choice.labelKey}")
                else {
                    val count = Fa.measure(label)
                    if (count > 60) add("${event.id}/${choice.key}: label exceeds 60 graphemes")
                    total += count
                }
                if (choice.effects.isEmpty() && choice.outcome == null) add("${event.id}/${choice.key}: choice needs an effect or outcome")
                choice.outcome?.let { outcome ->
                    if (outcome.chancePermille !in 0..1_000) add("${event.id}/${choice.key}: probability outside 0..1000 permille")
                    if (outcome.successEffects.isEmpty() || outcome.failureEffects.isEmpty()) add("${event.id}/${choice.key}: outcome needs both paths")
                    (outcome.successFactorKeys + outcome.failureFactorKeys).forEach { key ->
                        if (key !in strings) add("${event.id}/${choice.key}: missing outcome factor $key")
                    }
                    if (outcome.successFactorKeys.size !in 2..3 || outcome.failureFactorKeys.size !in 2..3) {
                        add("${event.id}/${choice.key}: outcome traces need 2–3 authored causes")
                    }
                }
            }
            if (total > 480) add("${event.id}: body + choices + trace exceeds 480 graphemes")
            event.causalFactorKeys.forEach { key ->
                val factor = strings[key]
                if (factor == null) add("${event.id}: missing causal factor key $key")
                else if (Fa.measure(factor) > 40) add("${event.id}: causal factor exceeds 40 graphemes")
            }
            if (event.maturityTags.any { it in setOf("crime", "addiction", "death", "divorce") }) {
                // The engine suppresses all tagged events in family mode.
            }
        }
        strings.forEach { (key, text) ->
            if (!Fa.hasPersianDigitsOnly(text)) add("$key: non-Persian digits in Persian copy")
            if (containsPictograph(text)) add("$key: emoji/pictograph is prohibited")
        }
    }

    private fun containsPictograph(text: String): Boolean = text.codePoints().toArray().any { codePoint ->
        codePoint in 0x1F000..0x1FAFF || codePoint in 0x2600..0x27FF
    }

    fun requireValid(events: List<GameEvent>, strings: Map<String, String>) {
        val errors = validate(events, strings)
        check(errors.isEmpty()) { errors.joinToString(separator = "\n", prefix = "Invalid content pack:\n") }
    }
}
