-- What each character bought of the entries a shop sells once: a row per character, shop and entry
CREATE TABLE {prefix}purchases (
    character_id {uuid} NOT NULL,
    shop_id      VARCHAR(64) NOT NULL,
    entry_key    VARCHAR(191) NOT NULL,
    bought_at    {timestamp} NOT NULL,
    PRIMARY KEY (character_id, shop_id, entry_key)
) {table_options};
