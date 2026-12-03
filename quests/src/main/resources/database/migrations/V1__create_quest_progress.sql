-- The quests each owner started, by account: the player, or each character of theirs when a plugin keeps characters
-- (the owner is then the character's UUID). The objective is the one an active quest is at, or the ending it reached;
-- changed_at is when the quest last moved, so when it ended once its status is completed or failed; counts holds what
-- the quest counted for the conditions of its objective, such as kills, by their position: "0=3,2=5".
CREATE TABLE {prefix}quest_progress (
    account    {uuid}       NOT NULL,
    owner      {uuid}       NOT NULL,
    quest      VARCHAR(100) NOT NULL,
    objective  VARCHAR(64)  NOT NULL,
    status     VARCHAR(16)  NOT NULL,
    started_at {timestamp}  NOT NULL,
    changed_at {timestamp}  NOT NULL,
    counts     VARCHAR(200) NOT NULL,
    PRIMARY KEY (account, owner, quest)
) {table_options};
