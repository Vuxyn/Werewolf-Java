-- =====================================================================
-- Skema Database Werewolf: Hollow Night
-- Bagian 1: Tabel inti yang aktif digunakan oleh DAO saat ini
--   (player_accounts, roles, matches, player_statistics,
--    match_participants, player_profile_preferences)
-- Bagian 2: Tabel audit/replay lanjutan (disiapkan untuk fitur replay)
--   (game_phases, night_actions, day_votes, chat_messages, death_events)
-- =====================================================================

CREATE DATABASE IF NOT EXISTS werewolf
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE werewolf;

CREATE TABLE IF NOT EXISTS player_accounts (
    account_id INT NOT NULL AUTO_INCREMENT,
    username VARCHAR(50) NOT NULL,
    display_name VARCHAR(80) NOT NULL,
    password_hash VARBINARY(32) NOT NULL,
    password_salt VARBINARY(16) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    is_active TINYINT(1) GENERATED ALWAYS AS (status = 'ACTIVE') STORED,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (account_id),
    UNIQUE KEY uq_player_accounts_username (username)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS roles (
    role_code VARCHAR(30) NOT NULL,
    role_name VARCHAR(50) NOT NULL,
    faction VARCHAR(20) NOT NULL,
    target_rule VARCHAR(120) NOT NULL,
    action_type VARCHAR(20) NOT NULL,
    access_chat_ww TINYINT(1) NOT NULL DEFAULT 0,
    PRIMARY KEY (role_code)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS matches (
    match_id INT NOT NULL AUTO_INCREMENT,
    source_match_id INT NOT NULL,
    room_code CHAR(6) NULL,
    room_name VARCHAR(80) NULL,
    host_account_id INT NULL,
    host_ip VARCHAR(45) NULL,
    tcp_port SMALLINT UNSIGNED NULL,
    room_status VARCHAR(20) NOT NULL DEFAULT 'CLOSED',
    winner VARCHAR(20) NULL,
    outcome VARCHAR(20) NOT NULL,
    started_at DATETIME NOT NULL,
    finished_at DATETIME NOT NULL,
    total_rounds INT UNSIGNED NOT NULL DEFAULT 0,
    duration_seconds BIGINT UNSIGNED NOT NULL DEFAULT 0,
    PRIMARY KEY (match_id),
    KEY idx_matches_room_code (room_code),
    KEY idx_matches_host_account (host_account_id),
    KEY idx_matches_finished_at (finished_at),
    CONSTRAINT fk_matches_host_account
        FOREIGN KEY (host_account_id) REFERENCES player_accounts(account_id)
        ON DELETE SET NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS player_statistics (
    account_id INT NOT NULL,
    statistic_id INT NOT NULL AUTO_INCREMENT,
    total_matches INT UNSIGNED NOT NULL DEFAULT 0,
    wins INT UNSIGNED NOT NULL DEFAULT 0,
    losses INT UNSIGNED NOT NULL DEFAULT 0,
    draws INT UNSIGNED NOT NULL DEFAULT 0,
    hero_wins INT UNSIGNED NOT NULL DEFAULT 0,
    villain_wins INT UNSIGNED NOT NULL DEFAULT 0,
    win_rate DECIMAL(5,2) GENERATED ALWAYS AS (
        CASE WHEN total_matches = 0 THEN 0
             ELSE (wins * 100.0) / total_matches
        END
    ) STORED,
    PRIMARY KEY (account_id),
    UNIQUE KEY uq_player_statistics_id (statistic_id),
    KEY idx_player_statistics_leaderboard (wins, total_matches),
    CONSTRAINT fk_stats_account
        FOREIGN KEY (account_id) REFERENCES player_accounts(account_id)
        ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS match_participants (
    match_id INT NOT NULL,
    account_id INT NOT NULL,
    player_match_id INT NOT NULL AUTO_INCREMENT,
    seat_number TINYINT UNSIGNED NULL,
    role_type VARCHAR(30) NOT NULL,
    faction VARCHAR(20) NOT NULL,
    ready_status TINYINT(1) NOT NULL DEFAULT 0,
    connection_status VARCHAR(20) NOT NULL DEFAULT 'CONNECTED',
    life_status VARCHAR(20) NOT NULL DEFAULT 'ALIVE',
    individual_result VARCHAR(10) NOT NULL,
    PRIMARY KEY (match_id, account_id),
    UNIQUE KEY uq_match_participants_player_id (player_match_id),
    UNIQUE KEY uq_match_participants_seat (match_id, seat_number),
    KEY idx_match_participants_account (account_id),
    KEY idx_match_participants_role (role_type),
    CONSTRAINT fk_part_match
        FOREIGN KEY (match_id) REFERENCES matches(match_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_part_account
        FOREIGN KEY (account_id) REFERENCES player_accounts(account_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_part_role
        FOREIGN KEY (role_type) REFERENCES roles(role_code)
        ON UPDATE CASCADE
) ENGINE=InnoDB;

-- =====================================================================
-- Bagian 2: Tabel Audit / Replay Lanjutan (Opsional untuk fitur replay)
-- =====================================================================

CREATE TABLE IF NOT EXISTS game_phases (
    phase_id INT NOT NULL AUTO_INCREMENT,
    match_id INT NOT NULL,
    round_number INT UNSIGNED NOT NULL DEFAULT 0,
    phase_type VARCHAR(30) NOT NULL,
    elimination_status VARCHAR(30) NULL,
    time_limit_seconds INT UNSIGNED NOT NULL DEFAULT 0,
    no_death_streak INT UNSIGNED NOT NULL DEFAULT 0,
    PRIMARY KEY (phase_id),
    UNIQUE KEY uq_game_phases_round_type (match_id, round_number, phase_type),
    CONSTRAINT fk_game_phases_match
        FOREIGN KEY (match_id) REFERENCES matches(match_id)
        ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS night_actions (
    action_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    request_id INT UNSIGNED NOT NULL,
    actor_player_id INT NOT NULL,
    phase_id INT NOT NULL,
    target_player_id INT NULL,
    night_phase_id INT NOT NULL,
    action_type VARCHAR(20) NOT NULL,
    seer_result VARCHAR(30) NULL,
    is_locked TINYINT(1) NOT NULL DEFAULT 0,
    repeated_target TINYINT(1) NOT NULL DEFAULT 0,
    PRIMARY KEY (action_id),
    UNIQUE KEY uq_night_action_request (actor_player_id, phase_id, request_id),
    KEY idx_night_actions_target (target_player_id),
    CONSTRAINT fk_night_actions_actor
        FOREIGN KEY (actor_player_id) REFERENCES match_participants(player_match_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_night_actions_target
        FOREIGN KEY (target_player_id) REFERENCES match_participants(player_match_id)
        ON DELETE SET NULL,
    CONSTRAINT fk_night_actions_phase
        FOREIGN KEY (phase_id) REFERENCES game_phases(phase_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_night_actions_night_phase
        FOREIGN KEY (night_phase_id) REFERENCES game_phases(phase_id)
        ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS day_votes (
    vote_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    phase_id INT NOT NULL,
    player_id INT NOT NULL,
    candidate_id INT NULL,
    day_phase_id INT NOT NULL,
    interaction_count INT UNSIGNED NOT NULL DEFAULT 0,
    is_abstain TINYINT(1) NOT NULL DEFAULT 0,
    is_locked TINYINT(1) NOT NULL DEFAULT 0,
    repeated_target TINYINT(1) NOT NULL DEFAULT 0,
    PRIMARY KEY (vote_id),
    UNIQUE KEY uq_day_vote_player_phase (phase_id, player_id),
    KEY idx_day_votes_candidate (candidate_id),
    CONSTRAINT fk_day_votes_player
        FOREIGN KEY (player_id) REFERENCES match_participants(player_match_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_day_votes_candidate
        FOREIGN KEY (candidate_id) REFERENCES match_participants(player_match_id)
        ON DELETE SET NULL,
    CONSTRAINT fk_day_votes_phase
        FOREIGN KEY (phase_id) REFERENCES game_phases(phase_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_day_votes_day_phase
        FOREIGN KEY (day_phase_id) REFERENCES game_phases(phase_id)
        ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS chat_messages (
    message_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    player_match_id INT NULL,
    channel VARCHAR(20) NOT NULL,
    content VARCHAR(500) NOT NULL,
    sent_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (message_id),
    KEY idx_chat_messages_player_time (player_match_id, sent_at),
    KEY idx_chat_messages_channel_time (channel, sent_at),
    CONSTRAINT fk_chat_messages_player
        FOREIGN KEY (player_match_id) REFERENCES match_participants(player_match_id)
        ON DELETE SET NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS death_events (
    event_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    player_match_id INT NOT NULL,
    night_phase_id INT NULL,
    day_phase_id INT NULL,
    queue_order INT UNSIGNED NOT NULL DEFAULT 0,
    cause VARCHAR(30) NOT NULL,
    chronicle_text VARCHAR(500) NULL,
    blocked_by_guardian TINYINT(1) NOT NULL DEFAULT 0,
    PRIMARY KEY (event_id),
    KEY idx_death_events_player (player_match_id),
    KEY idx_death_events_night_phase (night_phase_id),
    KEY idx_death_events_day_phase (day_phase_id),
    CONSTRAINT fk_death_events_player
        FOREIGN KEY (player_match_id) REFERENCES match_participants(player_match_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_death_events_night_phase
        FOREIGN KEY (night_phase_id) REFERENCES game_phases(phase_id)
        ON DELETE SET NULL,
    CONSTRAINT fk_death_events_day_phase
        FOREIGN KEY (day_phase_id) REFERENCES game_phases(phase_id)
        ON DELETE SET NULL
) ENGINE=InnoDB;

INSERT IGNORE INTO roles (role_code, role_name, faction, target_rule, action_type, access_chat_ww) VALUES
    ('WEREWOLF', 'Werewolf', 'VILLAIN', 'Pilih pemain hidup selain rekan Werewolf', 'KILL', 1),
    ('VILLAGER', 'Villager', 'HERO', 'Tidak memiliki target aksi malam', 'NONE', 0),
    ('SEER', 'Seer', 'HERO', 'Pilih pemain hidup untuk diperiksa', 'INSPECT', 0),
    ('FRAMER', 'Framer', 'VILLAIN', 'Pilih pemain untuk ditandai', 'FRAME', 0),
    ('GUARDIAN', 'Guardian', 'HERO', 'Pilih pemain untuk dilindungi', 'PROTECT', 0),
    ('HUNTER', 'Hunter', 'HERO', 'Pilih target balasan', 'MARK', 0);


CREATE TABLE IF NOT EXISTS player_profile_preferences (
    account_id INT NOT NULL,
    avatar_index TINYINT UNSIGNED NOT NULL DEFAULT 1,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (account_id),
    CONSTRAINT fk_profile_preferences_account
        FOREIGN KEY (account_id) REFERENCES player_accounts(account_id)
        ON DELETE CASCADE,
    CONSTRAINT chk_profile_avatar_index CHECK (avatar_index BETWEEN 1 AND 12)
) ENGINE=InnoDB;
