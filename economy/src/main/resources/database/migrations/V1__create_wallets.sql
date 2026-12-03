-- One row per wallet holding money: a character's, or a player's own while VersatiaRpg-Characters is not on the server
-- (the owner is then the player's UUID). An empty wallet has no row.
CREATE TABLE {prefix}wallets (
    account {uuid} NOT NULL,
    owner   {uuid} NOT NULL,
    balance BIGINT NOT NULL,
    PRIMARY KEY (account, owner)
) {table_options};
