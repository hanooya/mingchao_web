CREATE TABLE IF NOT EXISTS dict_nations (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(64) NOT NULL UNIQUE,
  name_zh VARCHAR(64) NOT NULL,
  name_en VARCHAR(64) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS dict_elements (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(64) NOT NULL UNIQUE,
  name_zh VARCHAR(64) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS dict_weapon_types (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(64) NOT NULL UNIQUE,
  name_zh VARCHAR(64) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS dict_factions (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(64) NOT NULL UNIQUE,
  name_zh VARCHAR(64) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS characters (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  slug VARCHAR(128) NOT NULL UNIQUE,
  name_zh VARCHAR(64) NOT NULL,
  name_en VARCHAR(64) NULL,
  rarity INT NOT NULL,
  nation_id BIGINT NULL,
  faction_id BIGINT NULL,
  element_id BIGINT NOT NULL,
  weapon_type_id BIGINT NOT NULL,
  intro TEXT NULL,
  profile MEDIUMTEXT NULL,
  avatar_url VARCHAR(512) NULL,
  cover_url VARCHAR(512) NULL,
  is_published TINYINT(1) NOT NULL DEFAULT 1,
  source_url VARCHAR(512) NULL,
  source_hash CHAR(64) NULL,
  last_crawled_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_filter (is_published, nation_id, element_id, weapon_type_id, rarity),
  INDEX idx_name (name_zh)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS character_aliases (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  character_id BIGINT NOT NULL,
  alias VARCHAR(64) NOT NULL,
  UNIQUE KEY uq_alias (character_id, alias),
  INDEX idx_alias (alias)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS character_images (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  character_id BIGINT NOT NULL,
  type VARCHAR(32) NOT NULL,
  url VARCHAR(512) NOT NULL,
  sort INT NOT NULL DEFAULT 0,
  INDEX idx_img (character_id, type, sort)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS character_skills (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  character_id BIGINT NOT NULL,
  type VARCHAR(32) NOT NULL,
  name VARCHAR(64) NOT NULL,
  icon_url VARCHAR(512) NULL,
  desc_md MEDIUMTEXT NULL,
  sort INT NOT NULL DEFAULT 0,
  INDEX idx_skill (character_id, type, sort)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS character_chains (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  character_id BIGINT NOT NULL,
  chain_idx INT NOT NULL,
  name VARCHAR(64) NOT NULL,
  icon_url VARCHAR(512) NULL,
  desc_md MEDIUMTEXT NULL,
  UNIQUE KEY uq_chain (character_id, chain_idx),
  INDEX idx_chain (character_id, chain_idx)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS materials (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(64) NOT NULL UNIQUE,
  name_zh VARCHAR(64) NOT NULL,
  icon_url VARCHAR(512) NULL,
  source_md TEXT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS character_ascensions (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  character_id BIGINT NOT NULL,
  phase INT NOT NULL,
  UNIQUE KEY uq_asc (character_id, phase),
  INDEX idx_asc (character_id, phase)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS character_ascension_costs (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  ascension_id BIGINT NOT NULL,
  material_id BIGINT NOT NULL,
  amount INT NOT NULL,
  INDEX idx_cost (ascension_id),
  UNIQUE KEY uq_cost (ascension_id, material_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS admin_users (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  username VARCHAR(64) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS crawl_jobs (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  mode VARCHAR(16) NOT NULL,
  status VARCHAR(16) NOT NULL,
  started_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  finished_at DATETIME NULL,
  summary TEXT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS crawl_logs (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  job_id BIGINT NOT NULL,
  character_slug VARCHAR(128) NULL,
  level VARCHAR(16) NOT NULL,
  message TEXT NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_job (job_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO dict_elements (code, name_zh) VALUES
  ('spectro', '谱相'),
  ('fusion', '融焰'),
  ('glacio', '寒霜'),
  ('electro', '霆霓'),
  ('aero', '气动'),
  ('havoc', '衍射')
ON DUPLICATE KEY UPDATE name_zh = VALUES(name_zh);

