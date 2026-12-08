package ir.ananas.content

import ir.ananas.model.GameEvent
import ir.ananas.text.Fa

/** Build/runtime gate for the authored pack, mirroring the shared text budget in the suite. */
object ContentRules {
    /** Known maturity vocabulary. Family mode suppresses every event carrying one of these tags. */
    val KNOWN_MATURITY_TAGS = setOf("crime", "addiction", "death", "divorce", "hardship")
    private val FAMILY_MODE_BLOCKED = setOf("crime", "addiction", "death", "divorce")
    private val KNOWN_PREFIXES = listOf("stat.", "social.", "rel.", "money.", "status.", "flag.", "edu.", "asset.", "trait.")
    /** D10-A/D02: the five gauges the annual stat model owns; a choice may move at most three. */
    private val STAT_GAUGE_PREFIX = "stat."
    private const val MAX_STAT_GAUGES_PER_CHOICE = 3

    private fun knownTarget(target: String): Boolean = KNOWN_PREFIXES.any(target::startsWith)

    fun validate(events: List<GameEvent>, strings: Map<String, String>): List<String> = buildList {
        if (events.none { it.id == "core.quiet.year" }) add("Missing generic-year fallback")
        if (events.map { it.id }.distinct().size != events.size) add("Duplicate event id")
        events.forEach { event ->
            if (event.id.isBlank()) add("Event id cannot be blank")
            if (event.audience !in setOf("primary", "ambient")) add("${event.id}: audience must be primary or ambient")
            if (event.audience == "ambient") {
                if (event.choices.isNotEmpty()) add("${event.id}: ambient events carry no choices")
                if (event.ambientEffects.isEmpty()) add("${event.id}: ambient events need ambientEffects")
                val body = strings[event.bodyKey]
                if (body != null && Fa.measure(body) > 120) add("${event.id}: ambient body exceeds 120 graphemes")
            } else if (event.choices.size !in 2..3) {
                add("${event.id}: expected 2–3 choices")
            }
            // D02: 2–3 authored causal factors on decision events; ambient lines carry none.
            if (event.audience == "primary" && event.causalFactorKeys.size !in 2..3) add("${event.id}: expected 2–3 authored causal factors")
            val unknownTags = event.maturityTags - KNOWN_MATURITY_TAGS
            if (unknownTags.isNotEmpty()) add("${event.id}: unknown maturity tag(s) ${unknownTags.joinToString(", ")}")
            if (event.ageFrom !in 0..100 || event.ageTo !in event.ageFrom..100) add("${event.id}: invalid age range")
            if (event.weight <= 0) add("${event.id}: weight must be positive")
            val body = strings[event.bodyKey]
            val title = strings[event.titleKey]
            val preview = strings[event.previewKey]
            if (title == null) add("${event.id}: missing title key ${event.titleKey}")
            if (body == null) add("${event.id}: missing body key ${event.bodyKey}")
            if (event.audience == "primary" && preview == null) add("${event.id}: missing preview key ${event.previewKey}")
            if (body != null && event.audience != "ambient") {
                val bodyLimit = if (event.choices.size == 3) 240 else 300
                if (Fa.measure(body) > bodyLimit) add("${event.id}: body exceeds $bodyLimit graphemes")
            }
            if (preview != null && Fa.measure(preview) > 40) add("${event.id}: preview exceeds 40 graphemes")
            val allEffects = event.ambientEffects + event.choices.flatMap { it.effects } +
                event.choices.flatMap { it.outcome?.run { successEffects + failureEffects } ?: emptyList() } +
                event.choices.flatMap { it.outcome?.branches?.flatMap { branch -> branch.effects } ?: emptyList() }
            allEffects.forEach { effect ->
                if (!knownTarget(effect.target)) add("${event.id}: unknown effect target ${effect.target}")
                if (effect.op == ir.ananas.model.EffectOp.GAIN_TRAIT || effect.op == ir.ananas.model.EffectOp.LOSE_TRAIT) {
                    if (!effect.target.startsWith("trait.")) add("${event.id}: trait op ${effect.op} must target a trait.* id, got ${effect.target}")
                    if (effect.value != 1) add("${event.id}: trait op ${effect.op} expects value 1, got ${effect.value}")
                }
            }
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
                // D10-A: at most three D10 stat gauges (stat.*) across every effect path of the choice.
                val gaugeTargets = buildList {
                    choice.effects.forEach { add(it.target) }
                    choice.outcome?.let { outcome ->
                        outcome.successEffects.forEach { add(it.target) }
                        outcome.failureEffects.forEach { add(it.target) }
                        outcome.branches.forEach { branch -> branch.effects.forEach { add(it.target) } }
                    }
                }.filter { it.startsWith(STAT_GAUGE_PREFIX) }.toSet()
                if (gaugeTargets.size > MAX_STAT_GAUGES_PER_CHOICE) {
                    add("${event.id}/${choice.key}: moves more than $MAX_STAT_GAUGES_PER_CHOICE stat gauges (${gaugeTargets.joinToString(", ")})")
                }
                choice.outcome?.let { outcome ->
                    if (outcome.branches.isNotEmpty()) {
                        val sum = outcome.branches.sumOf { it.permille }
                        if (sum != 1_000) add("${event.id}/${choice.key}: outcome branches must add to 1000 permille, got $sum")
                        outcome.branches.forEach { branch ->
                            if (branch.permille !in 0..1_000) add("${event.id}/${choice.key}: branch permille out of range")
                            if (branch.factorKeys.size !in 2..3) add("${event.id}/${choice.key}: branch needs 2–3 authored causes")
                            branch.factorKeys.forEach { key -> if (key !in strings) add("${event.id}/${choice.key}: missing branch factor $key") }
                        }
                    } else {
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
            }
            if (event.audience == "primary" && total > 480) add("${event.id}: body + choices + trace exceeds 480 graphemes")
            event.causalFactorKeys.forEach { key ->
                val factor = strings[key]
                if (factor == null) add("${event.id}: missing causal factor key $key")
                else if (Fa.measure(factor) > 40) add("${event.id}: causal factor exceeds 40 graphemes")
            }
        }
        strings.forEach { (key, text) ->
            if (!Fa.hasNoNonPersianDigits(text)) add("$key: non-Persian digits in Persian copy")
            if (containsPictograph(text)) add("$key: emoji/pictograph is prohibited")
        }
    }

    /** The engine suppresses these in family mode; kept public so the UI can explain why. */
    fun isSuppressedInFamilyMode(event: GameEvent): Boolean = event.maturityTags.any { it in FAMILY_MODE_BLOCKED }

    private fun containsPictograph(text: String): Boolean = text.codePoints().toArray().any { codePoint ->
        codePoint in 0x1F000..0x1FAFF || codePoint in 0x2600..0x27FF || codePoint in 0x2B00..0x2BFF
    }

    fun requireValid(events: List<GameEvent>, strings: Map<String, String>) {
        val errors = validate(events, strings)
        check(errors.isEmpty()) { errors.joinToString(separator = "\n", prefix = "Invalid content pack:\n") }
    }
}
