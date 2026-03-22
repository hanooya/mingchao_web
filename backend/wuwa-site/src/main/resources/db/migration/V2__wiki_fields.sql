ALTER TABLE characters
  ADD COLUMN wiki_entry_id VARCHAR(32) NULL AFTER source_hash,
  ADD COLUMN wiki_raw_json MEDIUMTEXT NULL AFTER wiki_entry_id;

CREATE UNIQUE INDEX uq_characters_wiki_entry_id ON characters (wiki_entry_id);
