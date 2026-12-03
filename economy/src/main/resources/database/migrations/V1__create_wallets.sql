CREATE TABLE {prefix}wallets (
    character_id {uuid} NOT NULL PRIMARY KEY,
    balance      BIGINT NOT NULL DEFAULT 0
) {table_options};
