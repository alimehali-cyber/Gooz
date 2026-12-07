package ir.ananas.app

import android.content.Context
import ir.ananas.content.ContentRules
import ir.ananas.model.*
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

internal class GameContent private constructor(
    val events: List<GameEvent>,
    private val strings: Map<String, String>,
    val version: String,
) {
    fun text(key: String): String = strings[key] ?: key
    fun event(id: String): GameEvent? = events.firstOrNull { it.id == id }

    companion object {
        fun load(context: Context): GameContent {
            val stringsBytes = context.assets.open("content/strings-fa.json").use { it.readBytes() }
            val eventBytes = context.assets.open("content/events.json").use { it.readBytes() }
            val stringsJson = JSONObject(stringsBytes.toString(Charsets.UTF_8))
            val strings = stringsJson.keys().asSequence().associateWith { key -> stringsJson.getString(key) }
            val eventsJson = JSONArray(eventBytes.toString(Charsets.UTF_8))
            val events = (0 until eventsJson.length()).map { index -> parseEvent(eventsJson.getJSONObject(index)) }
            ContentRules.requireValid(events, strings)
            val digest = MessageDigest.getInstance("SHA-256").apply {
                update(eventBytes)
                update(0.toByte())
                update(stringsBytes)
            }.digest()
            val hex = digest.joinToString("") { byte ->
                val value = byte.toInt() and 0xff
                "0123456789abcdef"[value ushr 4].toString() + "0123456789abcdef"[value and 0x0f]
            }
            return GameContent(events, strings, "sha256:$hex")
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

            val choices = json.getJSONArray("choices").let { array ->
                (0 until array.length()).map { index ->
                    val choice = array.getJSONObject(index)
                    val outcomeJson = choice.optJSONObject("outcome")
                    val outcome = outcomeJson?.let { value ->
                        OutcomeTable(
                            chancePermille = value.getInt("chancePermille"),
                            successEffects = parseEffects(value.getJSONArray("successEffects")),
                            failureEffects = parseEffects(value.getJSONArray("failureEffects")),
                            successFactorKeys = parseStrings(value.optJSONArray("successFactors")),
                            failureFactorKeys = parseStrings(value.optJSONArray("failureFactors")),
                            stream = RngStream.valueOf(value.optString("stream", "OUTCOME")),
                        )
                    }
                    GameChoice(
                        key = choice.getString("key"), labelKey = choice.getString("label"),
                        effects = parseEffects(choice.getJSONArray("effects")),
                        consequenceBand = choice.optString("band", "medium"), outcome = outcome,
                    )
                }
            }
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
            )
        }
    }
}
