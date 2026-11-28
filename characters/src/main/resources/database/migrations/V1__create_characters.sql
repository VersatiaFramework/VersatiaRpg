-- One row per character, in the slot of its class: at most one character of a class per player.
-- The columns from location on hold the character's state while nobody plays it; they stay empty for a character
-- whose state never left its player's file.
CREATE TABLE {prefix}characters (
    id                  {uuid}           NOT NULL PRIMARY KEY,
    account             {uuid}           NOT NULL,
    class_id            VARCHAR(64)      NOT NULL,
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
    UNIQUE (account, class_id)
) {table_options};
