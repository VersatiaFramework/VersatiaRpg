-- One row per character that has points of the five stats: the pool of points to give out is derived from the
-- character's level (points.starting and points.per-level in stats.yml), never stored. A character without a row has none.
CREATE TABLE {prefix}character_stats (
    id           {uuid} NOT NULL PRIMARY KEY,
    dexterity    INT    NOT NULL DEFAULT 0,
    agility      INT    NOT NULL DEFAULT 0,
    constitution INT    NOT NULL DEFAULT 0,
    strength     INT    NOT NULL DEFAULT 0,
    intelligence INT    NOT NULL DEFAULT 0
) {table_options};
