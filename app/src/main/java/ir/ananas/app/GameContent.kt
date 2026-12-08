package ir.ananas.app

import android.content.Context
import ir.ananas.content.ContentRules
import ir.ananas.model.*
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/** G-049: raised when the authored pack cannot be loaded; the app shows a controlled Persian error screen. */
class ContentLoadException(message: String) : Exception(message)

internal class GameContent private constructor(
    val events: List<GameEvent>,
    private val strings: Map<String, String>,
    val version: String,
    private val nameTables: Map<String, List<String>> = emptyMap(),
) {
    /** PDF D06: deterministic per-life name pool; empty when the asset is absent (UI falls back to role labels). */
    fun nameTable(key: String): List<String> = nameTables[key].orEmpty()
    fun text(key: String): String = strings[key] ?: key
    fun event(id: String): GameEvent? = events.firstOrNull { it.id == id }

    companion object {
        fun load(context: Context): GameContent {
            val assets = runCatching {
                val stringsBytes = context.assets.open("content/strings-fa.json").use { it.readBytes() }
                val eventBytes = context.assets.open("content/events.json").use { it.readBytes() }
                stringsBytes to eventBytes
            }.getOrElse { throw ContentLoadException("missing or unreadable content assets: ${it.message}") }
            val (stringsBytes, eventBytes) = assets
            val namesBytes = runCatching { context.assets.open("content/names-fa.json").use { it.readBytes() } }.getOrNull()
            val nameTables = namesBytes?.let { bytes ->
                runCatching {
                    val namesJson = JSONObject(bytes.toString(Charsets.UTF_8))
                    namesJson.keys().asSequence().associateWith { key ->
                        namesJson.getJSONArray(key).let { array -> (0 until array.length()).map { array.getString(it) } }
                    }
                }.getOrNull()
            }.orEmpty()
            val strings = runCatching {
                val stringsJson = JSONObject(stringsBytes.toString(Charsets.UTF_8))
                stringsJson.keys().asSequence().associateWith { key -> stringsJson.getString(key) }
            }.getOrElse { throw ContentLoadException("strings-fa.json is not valid JSON: ${it.message}") }
            val eventsJson = runCatching { JSONArray(eventBytes.toString(Charsets.UTF_8)) }
                .getOrElse { throw ContentLoadException("events.json is not valid JSON: ${it.message}") }
            val errors = mutableListOf<String>()
            val events = (0 until eventsJson.length()).mapNotNull { index ->
                runCatching { parseEvent(eventsJson.getJSONObject(index)) }
                    .getOrElse { throwable ->
                        val id = runCatching { eventsJson.getJSONObject(index).optString("id", "<unknown>") }.getOrDefault("<unknown>")
                        errors += "event #$index ($id): ${throwable.message}"
                        null
                    }
            }
            // Lint failures are reported the same way as parse failures: one typed exception, all findings.
            errors += ContentRules.validate(events, strings)
            if (errors.isNotEmpty()) throw ContentLoadException(errors.joinToString(separator = "\n"))
            val digest = MessageDigest.getInstance("SHA-256").apply {
                update(eventBytes)
                update(0.toByte())
                update(stringsBytes)
                if (namesBytes != null) {
                    update(0.toByte())
                    update(namesBytes)
                }
            }.digest()
            val hex = digest.joinToString("") { byte ->
                val value = byte.toInt() and 0xff
                "0123456789abcdef"[value ushr 4].toString() + "0123456789abcdef"[value and 0x0f]
            }
            return GameContent(events, strings, "sha256:$hex", nameTables)
        }

        private fun parseEvent(json: JSONObject): GameEvent {
            fun parseEffects(array: JSONArray): List<Effect> = (0 until array.length()).map { index ->
                val effect = array.getJSONObject(index)
                Effect(
                    target = effect.getString("target"), op = EffectOp.valueOf(effect.getString("op")),
                    value = effect.getInt("value"), min = effect.optInt("min", Int.MIN_VALUE), max = effect.optInt("max", Int.MAX_VALUE),
                )
            }
            fun parseStrings(array: JSONArray?): List<String> = array?.let { values -> (0 until values.length()).map { values.getString(it) } }.orEmpty()
            fun parseNamedStrings(name: String): List<String> = parseStrings(json.optJSONArray(name))

            fun parseBranches(outcomeJson: JSONObject): List<OutcomeBranch> =
                outcomeJson.optJSONArray("branches")?.let { array ->
                    (0 until array.length()).map { index ->
                        val branch = array.getJSONObject(index)
                        OutcomeBranch(
                            permille = branch.getInt("permille"),
                            effects = if (branch.has("effects")) parseEffects(branch.getJSONArray("effects")) else emptyList(),
                            factorKeys = parseStrings(branch.optJSONArray("factors")),
                        )
                    }
                }.orEmpty()

            val choicesJson = json.optJSONArray("choices") ?: JSONArray()
            val choices = (0 until choicesJson.length()).map { index ->
                val choice = choicesJson.getJSONObject(index)
                val outcomeJson = choice.optJSONObject("outcome")
                val outcome = outcomeJson?.let { value ->
                    val branches = parseBranches(value)
                    OutcomeTable(
                        chancePermille = value.optInt("chancePermille", 0),
                        successEffects = value.optJSONArray("successEffects")?.let(::parseEffects).orEmpty(),
                        failureEffects = value.optJSONArray("failureEffects")?.let(::parseEffects).orEmpty(),
                        successFactorKeys = parseStrings(value.optJSONArray("successFactors")),
                        failureFactorKeys = parseStrings(value.optJSONArray("failureFactors")),
                        stream = RngStream.valueOf(value.optString("stream", "OUTCOME")),
                        branches = branches,
                    )
                }
                GameChoice(
                    key = choice.getString("key"), labelKey = choice.getString("label"),
                    effects = if (choice.has("effects")) parseEffects(choice.getJSONArray("effects")) else emptyList(),
                    consequenceBand = choice.optString("band", "medium"), outcome = outcome,
                )
            }
            val ambientEffects = if (json.has("ambientEffects")) parseEffects(json.getJSONArray("ambientEffects")) else emptyList()
            val audience = json.optString("audience", "primary")
            val conditionsJson = json.optJSONArray("conditions") ?: JSONArray()
            val conditions = (0 until conditionsJson.length()).map { index ->
                val condition = conditionsJson.getJSONObject(index)
                val sexName = condition.optString("sex").takeIf { it.isNotBlank() }
                Condition(
                    quality = condition.optString("quality"),
                    minimum = if (condition.has("minimum")) condition.getInt("minimum") else null,
                    maximum = if (condition.has("maximum")) condition.getInt("maximum") else null,
                    sex = sexName?.let(Sex::valueOf),
                )
            }
            return GameEvent(
                id = json.getString("id"), version = json.getInt("version"), pack = json.getString("pack"),
                ageFrom = json.getInt("ageFrom"), ageTo = json.getInt("ageTo"), priority = json.getInt("priority"),
                weight = json.getInt("weight"), titleKey = json.getString("title"), bodyKey = json.getString("body"),
                choices = choices, conditions = conditions, maturityTags = parseNamedStrings("maturity").toSet(),
                calendarTag = json.optString("calendar").takeIf { it.isNotBlank() && it != "null" },
                causalFactorKeys = parseNamedStrings("causal"), previewKey = json.getString("preview"),
                audience = audience, ambientEffects = ambientEffects,
            )
        }
    }
}
