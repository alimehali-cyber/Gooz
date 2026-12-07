package ir.ananas.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import ir.ananas.model.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class LedgerItem(val lifeIndex: Int, val birthYear: Int, val deathYear: Int?, val cause: String?, val inheritedTrait: String)

sealed interface SaveLoadResult {
    data object Missing : SaveLoadResult
    data class Ready(val state: GameState) : SaveLoadResult
    data class ContentMismatch(val savedVersion: String) : SaveLoadResult
}

/** Hand-written SQLite persistence. One committed year is one IMMEDIATE transaction. */
class AnanasDatabase(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {
    private val appContext = context.applicationContext

    init { setWriteAheadLoggingEnabled(true) }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        SCHEMA.forEach { statement -> db.execSQL(statement) }
        db.execSQL("INSERT INTO world_state(id, year, era_id) VALUES(1, 1404, 'e5')")
        db.execSQL("INSERT INTO save_meta(id, save_id, schema_version, content_version, pack_set, created_at, app_version, rng_salt, write_counter) VALUES(1, '', 1, '', 'core', 0, '0.1.0', '', 0)")
        db.execSQL("INSERT INTO migrations(version, applied_at, checksum) VALUES(1, ${System.currentTimeMillis()}, 'schema-v1')")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Forward-only, explicit migrations. Never silently discard a player's life.
        throw IllegalStateException("No reviewed save migration from schema $oldVersion to $newVersion")
    }

    fun createSave(state: GameState) {
        writableDatabase.beginTransaction()
        try {
            clearSaveRows(writableDatabase)
            writeState(writableDatabase, state, null)
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
    }

    fun saveProgress(state: GameState) {
        writableDatabase.beginTransaction()
        try {
            writeState(writableDatabase, state, null)
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
    }

    fun startNextLife(state: GameState) {
        writableDatabase.beginTransaction()
        try {
            clearSaveRows(writableDatabase, keepFamilyHistory = true)
            writeState(writableDatabase, state, null)
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
    }

    fun commitYear(state: GameState, result: YearResult) {
        writableDatabase.beginTransactionNonExclusive()
        try {
            writeState(writableDatabase, state, result)
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
    }

    fun load(expectedContentVersion: String): SaveLoadResult {
        val db = readableDatabase
        val meta = db.rawQuery("SELECT save_id, schema_version, content_version, rng_salt FROM save_meta WHERE id=1", null).use { cursor ->
            if (!cursor.moveToFirst() || cursor.getString(0).isNullOrBlank()) return SaveLoadResult.Missing
            Meta(cursor.getString(0), cursor.getInt(1), cursor.getString(2), cursor.getString(3))
        }
        if (meta.contentVersion != expectedContentVersion) return SaveLoadResult.ContentMismatch(meta.contentVersion)
        val profile = db.rawQuery("SELECT name, sex, city_tier, family_band, starting_trait, birth_year, life_index, alive, death_year, death_cause, age, intro_stage FROM character WHERE id=1", null).use { c ->
            if (!c.moveToFirst()) return SaveLoadResult.Missing
            CharacterProfile(
                name = c.getString(0), sex = Sex.valueOf(c.getString(1)), cityTier = CityTier.valueOf(c.getString(2)),
                familyBand = FamilyBand.valueOf(c.getString(3)), startingTrait = Trait.valueOf(c.getString(4)),
                birthYear = c.getInt(5), lifeIndex = c.getInt(6), alive = c.getInt(7) == 1,
                deathYear = c.nullableInt(8), deathCause = c.getString(9),
            ) to (c.getInt(10) to c.getInt(11))
        }
        val qualities = mutableMapOf<String, Int>()
        db.rawQuery("SELECT name, value FROM qualities", null).use { c -> while (c.moveToNext()) qualities[c.getString(0)] = c.getInt(1) }
        val npcMemories = mutableMapOf<Long, MutableList<NpcMemory>>()
        db.rawQuery("SELECT npc_id, year, event_id, valence FROM npc_memory ORDER BY year", null).use { c ->
            while (c.moveToNext()) npcMemories.getOrPut(c.getLong(0)) { mutableListOf() }.add(NpcMemory(c.getInt(1), c.getString(2), c.getInt(3)))
        }
        val npcs = mutableListOf<Npc>()
        db.rawQuery("SELECT id, role, name, sex, birth_year, traits, opinion, health, city, income_band, education_band, alive, last_updated_year FROM npcs", null).use { c ->
            while (c.moveToNext()) {
                val traitsJson = JSONArray(c.getString(5))
                val traits = (0 until traitsJson.length()).map { traitsJson.getString(it) }
                npcs += Npc(
                    id = c.getLong(0), role = c.getString(1), name = c.getString(2), sex = Sex.valueOf(c.getString(3)),
                    birthYear = c.getInt(4), traits = traits, opinion = c.getInt(6), health = c.getInt(7),
                    city = CityTier.valueOf(c.getString(8)), incomeBand = FamilyBand.valueOf(c.getString(9)),
                    educationBand = c.getString(10), alive = c.getInt(11) == 1, lastUpdatedYear = c.getInt(12),
                    memories = npcMemories[c.getLong(0)].orEmpty().takeLast(5),
                )
            }
        }
        val fired = mutableMapOf<String, Int>()
        db.rawQuery("SELECT event_id, year_fired FROM fired_events", null).use { c -> while (c.moveToNext()) fired[c.getString(0)] = c.getInt(1) }
        val world = db.rawQuery("SELECT year, era_id, inflation, unemployment, rent_pressure, school_quality, health_access, family_norms, road_risk, opportunity FROM world_state WHERE id=1", null).use { c ->
            if (c.moveToFirst()) WorldState(c.getInt(0), c.getString(1), c.getInt(2), c.getInt(3), c.getInt(4), c.getInt(5), c.getInt(6), c.getInt(7), c.getInt(8), c.getInt(9)) else WorldState(1404)
        }
        val (loadedProfile, progression) = profile
        val choices = mutableListOf<ChoiceRecord>()
        db.rawQuery("SELECT payload FROM year_log WHERE life_index=? ORDER BY year", arrayOf(loadedProfile.lifeIndex.toString())).use { c ->
            while (c.moveToNext()) {
                runCatching {
                    val payload = JSONObject(c.getString(0))
                    val eventId = payload.optString("event")
                    val choiceKey = payload.optString("choice")
                    if (eventId.isNotBlank() && choiceKey.isNotBlank()) {
                        choices += ChoiceRecord(payload.optInt("year", 0), eventId, choiceKey, payload.optInt("version", 1))
                    }
                }
            }
        }
        return SaveLoadResult.Ready(
            GameState(
                saveId = meta.saveId, rngSalt = meta.rngSalt, profile = loadedProfile,
                age = progression.first, introStage = progression.second, currentYear = world.year,
                qualities = qualities, firedEvents = fired, npcs = npcs, world = world, choiceLog = choices,
                contentVersion = meta.contentVersion, schemaVersion = meta.schemaVersion,
            ),
        )
    }

    fun deleteAllLocalData() {
        writableDatabase.beginTransaction()
        try {
            clearSaveRows(writableDatabase)
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
        File(appContext.filesDir, "autosave.db").delete()
        File(appContext.filesDir, "autosave.db-wal").delete()
        File(appContext.filesDir, "autosave.db-shm").delete()
    }

    fun loadLedger(): List<LedgerItem> {
        val rows = mutableListOf<LedgerItem>()
        readableDatabase.rawQuery("SELECT life_index, born, died, cause, inherited_trait FROM ledger ORDER BY life_index DESC", null).use { c ->
            while (c.moveToNext()) rows += LedgerItem(c.getInt(0), c.getInt(1), c.nullableInt(2), c.getString(3), c.getString(4))
        }
        return rows
    }

    /** Preserve the previous known-good save before destructive reset. */
    fun snapshotToAutosave(): Boolean {
        val source = appContext.getDatabasePath(DATABASE_NAME)
        if (!source.exists()) return false
        return runCatching {
            readableDatabase.rawQuery("PRAGMA wal_checkpoint(FULL)", null).use { }
            val destination = File(appContext.filesDir, "autosave.db")
            source.inputStream().use { input -> destination.outputStream().use { output -> input.copyTo(output) } }
            true
        }.getOrDefault(false)
    }

    private fun clearSaveRows(db: SQLiteDatabase, keepFamilyHistory: Boolean = false) {
        val perLifeTables = mutableListOf("npc_memory", "npcs", "character", "qualities", "fired_events", "cooldowns")
        if (!keepFamilyHistory) perLifeTables += listOf("ledger", "achievements", "year_log")
        perLifeTables.forEach { db.delete(it, null, null) }
        db.execSQL("UPDATE save_meta SET save_id='', rng_salt='', content_version='', write_counter=0 WHERE id=1")
        db.execSQL("UPDATE world_state SET year=1404, era_id='e5', inflation=0, unemployment=0, rent_pressure=0, school_quality=50, health_access=50, family_norms=50, road_risk=10, opportunity=50 WHERE id=1")
    }

    private fun writeState(db: SQLiteDatabase, state: GameState, latest: YearResult?) {
        val hadNoSave = db.rawQuery("SELECT save_id FROM save_meta WHERE id=1", null).use { c -> !c.moveToFirst() || c.getString(0).isNullOrBlank() }
        val meta = ContentValues().apply {
            put("save_id", state.saveId); put("schema_version", state.schemaVersion); put("content_version", state.contentVersion)
            put("pack_set", "core,teen,family"); put("rng_salt", state.rngSalt); put("write_counter", state.choiceLog.size)
            if (hadNoSave) put("created_at", System.currentTimeMillis())
        }
        db.update("save_meta", meta, "id=1", null)
        val p = state.profile
        val character = ContentValues().apply {
            put("id", 1); put("name", p.name); put("sex", p.sex.name); put("city_tier", p.cityTier.name)
            put("family_band", p.familyBand.name); put("starting_trait", p.startingTrait.name); put("birth_year", p.birthYear)
            put("life_index", p.lifeIndex); put("alive", if (p.alive) 1 else 0); putNullable("death_year", p.deathYear)
            put("death_cause", p.deathCause); put("age", state.age); put("intro_stage", state.introStage)
        }
        db.insertWithOnConflict("character", null, character, SQLiteDatabase.CONFLICT_REPLACE)
        db.delete("npc_memory", null, null)
        db.delete("npcs", null, null)
        state.npcs.forEach { npc ->
            db.insertOrThrow("npcs", null, ContentValues().apply {
                put("id", npc.id); put("role", npc.role); put("name", npc.name); put("sex", npc.sex.name)
                put("birth_year", npc.birthYear); put("traits", JSONArray(npc.traits).toString()); put("opinion", npc.opinion)
                put("health", npc.health); put("city", npc.city.name); put("income_band", npc.incomeBand.name)
                put("education_band", npc.educationBand); put("alive", if (npc.alive) 1 else 0); put("last_updated_year", npc.lastUpdatedYear)
            })
            npc.memories.takeLast(5).forEach { memory ->
                db.insertOrThrow("npc_memory", null, ContentValues().apply {
                    put("npc_id", npc.id); put("year", memory.year); put("event_id", memory.eventId); put("valence", memory.valence)
                })
            }
        }
        db.delete("qualities", null, null)
        state.qualities.forEach { (name, value) ->
            db.insertOrThrow("qualities", null, ContentValues().apply { put("name", name); put("value", value); put("type", qualityType(name)) })
        }
        db.delete("fired_events", null, null)
        db.delete("cooldowns", null, null)
        state.firedEvents.forEach { (id, year) ->
            val lastChoice = state.choiceLog.lastOrNull { it.eventId == id }
            val count = state.choiceLog.count { it.eventId == id }
            db.insertOrThrow("fired_events", null, ContentValues().apply {
                put("event_id", id); put("version", lastChoice?.eventVersion ?: 1); put("year_fired", year)
                put("choice_key", lastChoice?.choiceKey ?: ""); put("count", count.coerceAtLeast(1))
            })
            db.insertOrThrow("cooldowns", null, ContentValues().apply { put("event_id", id); put("last_year", year) })
        }
        val w = state.world
        db.insertWithOnConflict("world_state", null, ContentValues().apply {
            put("id", 1); put("year", state.currentYear); put("era_id", w.eraId); put("inflation", w.inflation)
            put("unemployment", w.unemployment); put("rent_pressure", w.rentPressure); put("school_quality", w.schoolQuality)
            put("health_access", w.healthAccess); put("family_norms", w.familyNorms); put("road_risk", w.roadRisk); put("opportunity", w.opportunity)
        }, SQLiteDatabase.CONFLICT_REPLACE)
        state.choiceLog.forEach { record ->
            val choicePayload = JSONObject().apply {
                put("event", record.eventId); put("choice", record.choiceKey); put("version", record.eventVersion); put("year", record.year)
            }
            db.insertWithOnConflict("year_log", null, ContentValues().apply {
                put("life_index", p.lifeIndex); put("year", record.year); put("payload", choicePayload.toString())
            }, SQLiteDatabase.CONFLICT_IGNORE)
        }
        if (latest != null) {
            val payload = JSONObject().apply {
                put("event", latest.eventId); put("version", latest.eventVersion); put("year", latest.year); put("body", latest.bodyKey); put("choice", latest.choiceKey)
                put("factors", JSONArray(latest.traceFactorKeys))
                put("deltas", JSONArray().apply { latest.deltas.forEach { put(JSONObject().put("q", it.quality).put("before", it.before).put("after", it.after)) } })
                put("preview", latest.previewKey); put("died", latest.died); put("cause", latest.deathCauseClass)
            }
            db.insertWithOnConflict("year_log", null, ContentValues().apply {
                put("life_index", p.lifeIndex); put("year", latest.year); put("payload", payload.toString())
            }, SQLiteDatabase.CONFLICT_REPLACE)
            db.insertWithOnConflict("fired_events", null, ContentValues().apply {
                put("event_id", latest.eventId); put("version", latest.eventVersion); put("year_fired", latest.year); put("choice_key", latest.choiceKey); put("count", state.choiceLog.count { it.eventId == latest.eventId }.coerceAtLeast(1))
            }, SQLiteDatabase.CONFLICT_REPLACE)
            if (latest.died) {
                db.insertWithOnConflict("ledger", null, ContentValues().apply {
                    put("life_index", p.lifeIndex); put("surname", p.name.substringAfterLast(' ').takeIf { it != p.name })
                    put("born", p.birthYear); putNullable("died", p.deathYear); put("cause", p.deathCause)
                    put("headline_events", "[]"); put("inherited_trait", p.startingTrait.name); put("inherited_flag", ""); put("estate_wa", state.qualities[Quality.MONEY] ?: 0)
                }, SQLiteDatabase.CONFLICT_REPLACE)
            }
        }
    }

    private fun qualityType(name: String): String = when {
        name.startsWith("money.") -> "money"
        name.startsWith("flag.") -> "flag"
        name.startsWith("status.") -> "status"
        else -> "stat"
    }

    private fun ContentValues.putNullable(key: String, value: Int?) { if (value == null) putNull(key) else put(key, value) }
    private fun ContentValues.putNullable(key: String, value: String?) { if (value == null) putNull(key) else put(key, value) }
    private fun android.database.Cursor.nullableInt(column: Int): Int? = if (isNull(column)) null else getInt(column)

    private data class Meta(val saveId: String, val schemaVersion: Int, val contentVersion: String, val rngSalt: String)

    companion object {
        private const val DATABASE_NAME = "save.db"
        private const val DATABASE_VERSION = 1
        private val SCHEMA = listOf(
            "CREATE TABLE save_meta(id INTEGER PRIMARY KEY CHECK(id=1), save_id TEXT NOT NULL, schema_version INTEGER NOT NULL, content_version TEXT NOT NULL, pack_set TEXT NOT NULL, created_at INTEGER NOT NULL, app_version TEXT NOT NULL, rng_salt TEXT NOT NULL, write_counter INTEGER NOT NULL)",
            "CREATE TABLE character(id INTEGER PRIMARY KEY CHECK(id=1), name TEXT NOT NULL, sex TEXT NOT NULL, city_tier TEXT NOT NULL, family_band TEXT NOT NULL, starting_trait TEXT NOT NULL, birth_year INTEGER NOT NULL, life_index INTEGER NOT NULL, alive INTEGER NOT NULL, death_year INTEGER, death_cause TEXT, age INTEGER NOT NULL, intro_stage INTEGER NOT NULL)",
            "CREATE TABLE qualities(name TEXT PRIMARY KEY, value INTEGER NOT NULL, type TEXT NOT NULL)",
            "CREATE TABLE npcs(id INTEGER PRIMARY KEY, role TEXT NOT NULL, name TEXT NOT NULL, sex TEXT NOT NULL, birth_year INTEGER NOT NULL, traits TEXT NOT NULL, opinion INTEGER NOT NULL, health INTEGER NOT NULL, city TEXT NOT NULL, income_band TEXT NOT NULL, education_band TEXT NOT NULL, alive INTEGER NOT NULL, last_updated_year INTEGER NOT NULL)",
            "CREATE TABLE npc_memory(npc_id INTEGER NOT NULL, year INTEGER NOT NULL, event_id TEXT NOT NULL, valence INTEGER NOT NULL, PRIMARY KEY(npc_id, year, event_id), FOREIGN KEY(npc_id) REFERENCES npcs(id) ON DELETE CASCADE)",
            "CREATE TABLE fired_events(event_id TEXT PRIMARY KEY, version INTEGER NOT NULL, year_fired INTEGER NOT NULL, choice_key TEXT NOT NULL, count INTEGER NOT NULL)",
            "CREATE TABLE cooldowns(event_id TEXT PRIMARY KEY, last_year INTEGER NOT NULL)",
            "CREATE TABLE world_state(id INTEGER PRIMARY KEY CHECK(id=1), year INTEGER NOT NULL, era_id TEXT NOT NULL, inflation INTEGER NOT NULL, unemployment INTEGER NOT NULL, rent_pressure INTEGER NOT NULL, school_quality INTEGER NOT NULL, health_access INTEGER NOT NULL, family_norms INTEGER NOT NULL, road_risk INTEGER NOT NULL, opportunity INTEGER NOT NULL)",
            "CREATE TABLE ledger(life_index INTEGER PRIMARY KEY, surname TEXT, born INTEGER NOT NULL, died INTEGER, cause TEXT, headline_events TEXT NOT NULL, inherited_trait TEXT NOT NULL, inherited_flag TEXT NOT NULL, estate_wa INTEGER NOT NULL)",
            "CREATE TABLE achievements(id TEXT PRIMARY KEY, unlocked_year INTEGER NOT NULL, life_index INTEGER NOT NULL)",
            "CREATE TABLE year_log(life_index INTEGER NOT NULL, year INTEGER NOT NULL, payload TEXT NOT NULL, PRIMARY KEY(life_index, year))",
            "CREATE TABLE migrations(version INTEGER PRIMARY KEY, applied_at INTEGER NOT NULL, checksum TEXT NOT NULL)",
        )
    }
}
