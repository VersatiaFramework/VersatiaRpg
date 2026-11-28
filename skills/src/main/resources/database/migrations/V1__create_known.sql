-- One row per skill a character knows, or a player while VersatiaRpg-Characters is not on the server (the owner is then
-- the player's own UUID): when it was learned, its place on the skill bar (none when every place was taken) and when its
-- cooldown ends, so that cooldowns go on while the player is away.
CREATE TABLE {prefix}known (
    account  {uuid}      NOT NULL,
    owner    {uuid}      NOT NULL,
    skill    VARCHAR(64) NOT NULL,
    learned  {timestamp} NOT NULL,
    place    INT,
    ready_at {timestamp},
    PRIMARY KEY (account, owner, skill)
) {table_options};
