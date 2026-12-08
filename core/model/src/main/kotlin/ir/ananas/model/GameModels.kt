package ir.ananas.model

/** Pure JVM data contracts shared by the simulation, storage and Android UI. */
enum class Sex { FEMALE, MALE }
enum class CityTier { TEHRAN, LARGE_CITY, SMALL_CITY, RURAL }
enum class FamilyBand { LOW, MIDDLE, HIGH }
enum class Trait { HARD_WORKING, BOLD, SHY, CURIOUS, PATIENT, LUCKY }
enum class EffectOp { ADD, SUBTRACT, SET, CLAMP, GAIN_TRAIT, LOSE_TRAIT }
enum class RngStream { SELECT, OUTCOME, NPC, DEATH, KONKUR, JOB, MARRIAGE, RECALL, AMBIENT, DRAFT, FERTILITY, DISSOLUTION }

data class Effect(
    val target: String,
    val op: EffectOp,
    val value: Int,
    val min: Int = Int.MIN_VALUE,
    val max: Int = Int.MAX_VALUE,
)

/** One branch of a multi-way probabilistic outcome (e.g. the Konkur tiers in D10). */
data class OutcomeBranch(
    val permille: Int,
    val effects: List<Effect>,
    val factorKeys: List<String>,
)

data class OutcomeTable(
    val chancePermille: Int,
    val successEffects: List<Effect>,
    val failureEffects: List<Effect>,
    val successFactorKeys: List<String>,
    val failureFactorKeys: List<String>,
    val stream: RngStream = RngStream.OUTCOME,
    /**
     * Optional multi-branch outcome. When non-empty, [chancePermille], success/failure
     * lists are ignored and exactly one branch is drawn from a single stream draw.
     * Branch permille values must add up to exactly 1_000 (enforced at content import).
     */
    val branches: List<OutcomeBranch> = emptyList(),
)

data class GameChoice(
    val key: String,
    val labelKey: String,
    val effects: List<Effect>,
    val consequenceBand: String = "medium",
    val outcome: OutcomeTable? = null,
)

data class Condition(
    /** Null or blank means "no quality gate" — used for sex-only conditions such as the draft. */
    val quality: String? = null,
    val minimum: Int? = null,
    val maximum: Int? = null,
    val sex: Sex? = null,
) {
    fun matches(qualities: Map<String, Int>, actualSex: Sex): Boolean {
        val key = quality?.takeIf { it.isNotBlank() } ?: return sex == null || sex == actualSex
        val value = qualities[key] ?: 0
        return (minimum == null || value >= minimum) && (maximum == null || value <= maximum) &&
            (sex == null || sex == actualSex)
    }
}

data class GameEvent(
    val id: String,
    val version: Int,
    val pack: String,
    val ageFrom: Int,
    val ageTo: Int,
    val priority: Int,
    val weight: Int,
    val titleKey: String,
    val bodyKey: String,
    val choices: List<GameChoice>,
    val conditions: List<Condition> = emptyList(),
    val maturityTags: Set<String> = emptySet(),
    val calendarTag: String? = null,
    /** Keys are authored; the engine never invents an explanation. */
    val causalFactorKeys: List<String>,
    val previewKey: String,
    /** "primary" = yearly decision event (2–3 choices); "ambient" = calendar flavour line applied automatically (≤120 chars, no choice). */
    val audience: String = "primary",
    /** Effects an ambient event applies with no choice attached. Ignored for primary events. */
    val ambientEffects: List<Effect> = emptyList(),
    /** Internal simulation tags such as education, risk, caution, discovery and marriage; not shown in UI. */
    val pathTags: Set<String> = emptySet(),
)

data class NpcMemory(val year: Int, val eventId: String, val valence: Int)

data class Npc(
    val id: Long,
    val role: String,
    val name: String,
    val sex: Sex,
    val birthYear: Int,
    val traits: List<String> = emptyList(),
    val opinion: Int = 0,
    val health: Int = 80,
    val city: CityTier = CityTier.SMALL_CITY,
    val incomeBand: FamilyBand = FamilyBand.MIDDLE,
    val educationBand: String = "unknown",
    val alive: Boolean = true,
    val lastUpdatedYear: Int,
    val memories: List<NpcMemory> = emptyList(),
)

data class CharacterProfile(
    val name: String,
    val sex: Sex,
    /** Shared surname across a family ledger (D04). Empty for the first life of a line. */
    val familySurname: String = "",
    val cityTier: CityTier,
    val familyBand: FamilyBand,
    val startingTrait: Trait,
    val birthYear: Int,
    val lifeIndex: Int = 1,
    val alive: Boolean = true,
    val deathYear: Int? = null,
    val deathCause: String? = null,
)

data class WorldState(
    val year: Int,
    val eraId: String = "e5",
    val inflation: Int = 0,
    val unemployment: Int = 0,
    val rentPressure: Int = 0,
    val schoolQuality: Int = 50,
    val healthAccess: Int = 50,
    val familyNorms: Int = 50,
    val roadRisk: Int = 10,
    val opportunity: Int = 50,
)

data class Delta(val quality: String, val before: Int, val after: Int) {
    val amount: Int get() = after - before
}

data class PendingYear(
    val event: GameEvent,
    val year: Int,
    val age: Int,
)

data class ChoiceRecord(val year: Int, val eventId: String, val choiceKey: String, val eventVersion: Int)

/** An ambient calendar line (Nowruz, Mehr opening, …) that fired alongside the primary event. */
data class AmbientResult(
    val eventId: String,
    val bodyKey: String,
    val deltas: List<Delta>,
)

data class YearResult(
    val year: Int,
    val age: Int,
    val eventId: String,
    val bodyKey: String,
    val choiceKey: String,
    val traceFactorKeys: List<String>,
    val deltas: List<Delta>,
    val previewKey: String,
    val died: Boolean = false,
    val deathCauseClass: String? = null,
    val eventVersion: Int = 1,
    /** Ambient calendar events that fired this year (usually 0–1). Never carry a choice. */
    val ambient: List<AmbientResult> = emptyList(),
    /** "recall.family.positive" / "recall.family.negative" when a persistent relationship moved this year (D06). */
    val recallKey: String? = null,
    /** Wall time for the result calculation; used for engineering telemetry and never replayed in outcomes. */
    val tickMs: Long = 0,
)

data class GameState(
    val saveId: String,
    /** Hex-encoded install-local seed. Content and choices, not wall time, drive simulation. */
    val rngSalt: String,
    val profile: CharacterProfile,
    val age: Int,
    val introStage: Int,
    val currentYear: Int,
    val qualities: Map<String, Int>,
    val firedEvents: Map<String, Int> = emptyMap(),
    val npcs: List<Npc> = emptyList(),
    val world: WorldState = WorldState(currentYear),
    val yearResults: List<YearResult> = emptyList(),
    val choiceLog: List<ChoiceRecord> = emptyList(),
    val contentVersion: String = "core-1",
    val schemaVersion: Int = 1,
)

object Quality {
    const val HEALTH = "stat.health"
    const val ENERGY = "stat.energy"
    const val MOOD = "stat.mood"
    const val EDUCATION = "stat.education_capital"
    const val INTELLIGENCE = "stat.intelligence"
    const val REPUTATION = "social.reputation"
    const val FAMILY_OPINION = "rel.family.opinion"
    const val MONEY = "money.wa" // integer centi-WA; 100 = one wage unit
    const val DEBT = "money.debt.wa"
    const val STUDENT = "status.student"
    const val FLAG_STUDIED = "flag.studied_hard"
    const val FLAG_PLAYED_OUTSIDE = "flag.played_outside"
    const val EMPLOYED = "status.employed"
    const val SERVING = "status.serving"
    const val SERVICE_YEARS = "status.service_years"
    const val ADDICTED = "status.addicted"
    const val IMPRISONED = "status.imprisoned"
    const val MARRIED = "status.married"
    const val PARENT = "status.parent"
    const val KONKUR_TIER = "edu.konkur_tier" // 0 unset, 1 tier1 top, 2 tier2, 3 mass tier, 4 no admission
    const val SERVICE_MONTHS = "status.service_months"
    const val DRAFT_PENDING = "status.draft_pending"
    const val DRAFT_DELAY_YEARS = "status.draft_delay_years"
    const val DRAFT_DONE = "status.draft_done"
    const val MARRIED_SINCE = "status.married_since"
    const val FIRST_CHILD_YEAR = "status.first_child_year"
    const val CHILDREN = "status.children"
    const val OWN_HOUSEHOLD = "flag.own_household"
    const val DOWER = "money.dower.wa"
    const val ALIMONY_MONTHS = "status.alimony_months"
    const val ALIMONY_MONTHLY = "money.alimony.wa"
    const val DIVORCED = "status.divorced"
    const val REMARRIAGE_READY_YEAR = "status.remarriage_ready_year"
    const val ASSET_GOLD = "asset.gold.wa"
    const val ASSET_PROPERTY = "asset.property.wa"
}

object TraitIds {
    const val HARD_WORKING = "trait.hard_working"
    const val BOLD = "trait.bold"
    const val SHY = "trait.shy"
    const val CURIOUS = "trait.curious"
    const val PATIENT = "trait.patient"
    const val LUCKY = "trait.lucky"
}

fun Trait.qualityId(): String = when (this) {
    Trait.HARD_WORKING -> TraitIds.HARD_WORKING
    Trait.BOLD -> TraitIds.BOLD
    Trait.SHY -> TraitIds.SHY
    Trait.CURIOUS -> TraitIds.CURIOUS
    Trait.PATIENT -> TraitIds.PATIENT
    Trait.LUCKY -> TraitIds.LUCKY
}
