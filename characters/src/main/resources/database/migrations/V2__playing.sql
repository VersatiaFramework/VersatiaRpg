-- Which character its player plays: the row of at most one character of an account, none while they play no character.
-- From this version on, the state of that character is in its row too, saved when its player leaves, by autosave and at
-- every switch, so that no state of a character lives in a player file.
ALTER TABLE {prefix}characters ADD COLUMN playing BOOLEAN NOT NULL DEFAULT FALSE;
