-- A character no longer belongs to a class from its creation: it lives in a numbered slot of its player (1, 2, 3, ...), and
-- its class, now optional, is given to it later. Existing characters keep their class and get the slot of their order of
-- creation among the characters of their player. The table is rebuilt, since no engine alters a NOT NULL column and a
-- UNIQUE key the same way; the old rows are copied before it is dropped.
CREATE TABLE {prefix}characters_v3 (
    id                  {uuid}           NOT NULL PRIMARY KEY,
    account             {uuid}           NOT NULL,
    slot                INT              NOT NULL,
    class_id            VARCHAR(64),
    created_at          {timestamp}      NOT NULL,
    last_played         {timestamp},
    play_time           BIGINT           NOT NULL DEFAULT 0,
    location            VARCHAR(255),
    respawn             VARCHAR(255),
    inventory           {bytes},
    ender_chest         {bytes},
    health              DOUBLE PRECISION,
    food                INT,
    saturation          DOUBLE PRECISION,
    exhaustion          DOUBLE PRECISION,
    experience_level    INT,
    experience_progress DOUBLE PRECISION,
    total_experience    INT,
    effects             {text},
    playing             BOOLEAN          NOT NULL DEFAULT FALSE,
    UNIQUE (account, slot)
) {table_options};

INSERT INTO {prefix}characters_v3 (
    id, account, slot, class_id, created_at, last_played, play_time, location, respawn, inventory, ender_chest, health, food,
    saturation, exhaustion, experience_level, experience_progress, total_experience, effects, playing
)
SELECT
    id, account, ROW_NUMBER() OVER (PARTITION BY account ORDER BY created_at, id), class_id, created_at, last_played, play_time,
    location, respawn, inventory, ender_chest, health, food, saturation, exhaustion, experience_level, experience_progress,
    total_experience, effects, playing
FROM {prefix}characters;

DROP TABLE {prefix}characters;

ALTER TABLE {prefix}characters_v3 RENAME TO {prefix}characters;
