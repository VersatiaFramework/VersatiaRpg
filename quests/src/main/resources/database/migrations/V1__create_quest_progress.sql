-- The quests each owner started, by account: the player, or each character of theirs when a plugin keeps characters
-- (the owner is then the character's UUID). The objective is the one an active quest is at, or the ending it reached;
-- changed_at is when the quest last moved, so when it ended once its status is completed or failed.
CREATE TABLE {prefix}quest_progress (
    account    {uuid}       NOT NULL,
    owner      {uuid}       NOT NULL,
    quest      VARCHAR(100) NOT NULL,
    objective  VARCHAR(64)  NOT NULL,
    status     VARCHAR(16)  NOT NULL,
    started_at {timestamp}  NOT NULL,
    changed_at {timestamp}  NOT NULL,
    PRIMARY KEY (account, owner, quest)
) {table_options};
