#!/usr/bin/env python3
"""Execute the app's SQLite schema, seed SQL, and backup row-copy plan with stdlib SQLite."""
from __future__ import annotations

import re
import sqlite3
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "core/data/src/main/java/ir/ananas/data/AnanasDatabase.kt"
EXPECTED_TABLES = {
    "save_meta", "character", "qualities", "npcs", "npc_memory", "fired_events",
    "cooldowns", "world_state", "ledger", "achievements", "year_log", "migrations",
}


def kotlin_list(source: str, name: str) -> list[str]:
    match = re.search(rf"private val {name} = listOf\((.*?)\n        \)", source, re.DOTALL)
    if not match:
        raise SystemExit(f"Could not find Kotlin table list {name}")
    return re.findall(r'"([^"\n]+)"', match.group(1))


def create_schema(connection: sqlite3.Connection, schema: list[str], seed: list[str]) -> None:
    for statement in schema + seed:
        connection.execute(statement)


def seed_save(connection: sqlite3.Connection, save_id: str, name: str) -> None:
    connection.execute(
        "UPDATE save_meta SET save_id=?, content_version='v1', rng_salt=?, write_counter=1 WHERE id=1",
        (save_id, "01" * 32),
    )
    connection.execute(
        "INSERT INTO character VALUES(1, ?, 'FEMALE', 'TEHRAN', 'MIDDLE', 'CURIOUS', 1398, 1, 1, NULL, NULL, 7, 3, 'پسوند')",
        (name,),
    )
    connection.execute("INSERT INTO qualities VALUES('stat.health', 80, 'stat')")
    connection.execute(
        "INSERT INTO npcs VALUES(1, 'mother', 'مادر', 'FEMALE', 1373, '[]', 10, 82, 'TEHRAN', 'MIDDLE', 'unknown', 1, 1398)"
    )
    connection.execute("INSERT INTO npc_memory VALUES(1, 1405, 'test.event', 1)")
    connection.execute("INSERT INTO fired_events VALUES('test.event', 1, 1405, 'choice', 1)")
    connection.execute("INSERT INTO cooldowns VALUES('test.event', 1405)")
    connection.execute(
        "UPDATE world_state SET year=1405, inflation=2, unemployment=3 WHERE id=1"
    )
    connection.execute("INSERT INTO ledger VALUES(1, 'نام', 1398, 1405, 'illness', '[]', 'CURIOUS', '', 10)")
    connection.execute("INSERT INTO achievements VALUES('first', 1405, 1)")
    connection.execute("INSERT INTO year_log VALUES(1, 1405, '{\"event\":\"test.event\",\"choice\":\"choice\"}')")


def main() -> int:
    source = SOURCE.read_text(encoding="utf-8")
    schema = re.findall(r'^\s*"(CREATE TABLE [^"\n]+)"[,]?$', source, re.MULTILINE)
    seed = re.findall(r'db\.execSQL\("(INSERT INTO [^"\n]+)"\)', source)
    if len(schema) != len(EXPECTED_TABLES):
        raise SystemExit(f"Expected 12 schema tables, found {len(schema)}")
    if len(seed) != 3:
        raise SystemExit(f"Expected 3 initial seed statements, found {len(seed)}")
    seed = [statement.replace("${System.currentTimeMillis()}", "0") for statement in seed]

    delete_tables = kotlin_list(source, "DELETE_TABLES_FOR_REPLACE")
    copy_tables = kotlin_list(source, "COPY_TABLES_FOR_REPLACE")
    if set(delete_tables) != EXPECTED_TABLES or len(delete_tables) != len(EXPECTED_TABLES):
        raise SystemExit("Backup delete list must cover each schema table exactly once")
    if set(copy_tables) != EXPECTED_TABLES or len(copy_tables) != len(EXPECTED_TABLES):
        raise SystemExit("Backup copy list must cover each schema table exactly once")
    if delete_tables.index("npc_memory") > delete_tables.index("npcs"):
        raise SystemExit("Backup delete order violates the NPC memory foreign key")
    if copy_tables.index("npcs") > copy_tables.index("npc_memory"):
        raise SystemExit("Backup copy order violates the NPC memory foreign key")

    live = sqlite3.connect(":memory:")
    live.execute("PRAGMA foreign_keys=ON")
    try:
        create_schema(live, schema, seed)
        actual_tables = {
            row[0] for row in live.execute("SELECT name FROM sqlite_master WHERE type='table'")
        }
        if not EXPECTED_TABLES.issubset(actual_tables):
            raise SystemExit(f"Missing schema tables: {sorted(EXPECTED_TABLES - actual_tables)}")
        world = live.execute(
            "SELECT year, era_id, inflation, unemployment, rent_pressure, school_quality, "
            "health_access, family_norms, road_risk, opportunity FROM world_state WHERE id=1"
        ).fetchone()
        if world != (1405, "e5", 0, 0, 0, 50, 50, 50, 10, 50):
            raise SystemExit(f"Unexpected initial world state: {world}")
        if live.execute("PRAGMA quick_check").fetchone() != ("ok",):
            raise SystemExit("SQLite integrity check failed")
        seed_save(live, "old", "Old Save")
        live.commit()

        with tempfile.TemporaryDirectory(prefix="ananas-sqlite-check-") as directory:
            candidate_path = Path(directory) / "candidate.db"
            candidate = sqlite3.connect(candidate_path)
            candidate.execute("PRAGMA foreign_keys=ON")
            try:
                create_schema(candidate, schema, seed)
                seed_save(candidate, "new", "Backup Save")
                candidate.commit()
            finally:
                candidate.close()

            source_db = sqlite3.connect(candidate_path)
            try:
                live.execute("BEGIN IMMEDIATE")
                for table in delete_tables:
                    live.execute(f"DELETE FROM {table}")
                for table in copy_tables:
                    rows = source_db.execute(f"SELECT * FROM {table}")
                    columns = [column[0] for column in rows.description]
                    names = ",".join(columns)
                    marks = ",".join("?" for _ in columns)
                    live.executemany(f"INSERT INTO {table} ({names}) VALUES ({marks})", rows.fetchall())
                live.commit()
            except Exception:
                live.rollback()
                raise
            finally:
                source_db.close()
            if live.execute("SELECT save_id FROM save_meta WHERE id=1").fetchone() != ("new",):
                raise SystemExit("Backup copy did not replace save metadata")
            if live.execute("SELECT name FROM character WHERE id=1").fetchone() != ("Backup Save",):
                raise SystemExit("Backup copy did not replace character data")
            if live.execute("SELECT COUNT(*) FROM npc_memory").fetchone() != (1,):
                raise SystemExit("Backup copy lost NPC memories")
            if live.execute("SELECT COUNT(*) FROM ledger").fetchone() != (1,):
                raise SystemExit("Backup copy lost lineage")
            if live.execute("PRAGMA foreign_key_check").fetchone() is not None:
                raise SystemExit("Backup copy broke a foreign key")
            if live.execute("PRAGMA quick_check").fetchone() != ("ok",):
                raise SystemExit("Imported SQLite database failed integrity check")
    finally:
        live.close()

    print("SQLite schema/backup smoke passed: 12 tables, initial seeds, atomic row copy, history, FK/integrity")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
