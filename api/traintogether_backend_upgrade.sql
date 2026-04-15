-- Backend upgrade for "РџР»РµС‡РѕРј Рє РїР»РµС‡Сѓ"
-- Apply after base dump: traintogether (2).sql

START TRANSACTION;

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS city VARCHAR(120) NULL AFTER name,
    ADD COLUMN IF NOT EXISTS district VARCHAR(120) NULL AFTER city,
    ADD COLUMN IF NOT EXISTS country VARCHAR(120) NOT NULL DEFAULT 'Р РѕСЃСЃРёСЏ' AFTER district,
    ADD COLUMN IF NOT EXISTS yandex_id VARCHAR(191) NULL AFTER provider,
    ADD COLUMN IF NOT EXISTS vkontakte_id VARCHAR(191) NULL AFTER yandex_id,
    ADD COLUMN IF NOT EXISTS mailru_id VARCHAR(191) NULL AFTER vkontakte_id,
    ADD COLUMN IF NOT EXISTS last_login DATETIME NULL AFTER mailru_id;

ALTER TABLE user_profiles
    ADD COLUMN IF NOT EXISTS empathy_points INT NOT NULL DEFAULT 0 AFTER total_entries,
    ADD COLUMN IF NOT EXISTS reliability_points INT NOT NULL DEFAULT 100 AFTER empathy_points,
    ADD COLUMN IF NOT EXISTS score_points INT NOT NULL DEFAULT 0 AFTER reliability_points,
    ADD COLUMN IF NOT EXISTS streak_days INT NOT NULL DEFAULT 0 AFTER score_points,
    ADD COLUMN IF NOT EXISTS avatar_changed TINYINT(1) NOT NULL DEFAULT 0 AFTER streak_days;

ALTER TABLE map_points
    ADD COLUMN IF NOT EXISTS is_quiet_training TINYINT(1) NOT NULL DEFAULT 0 AFTER point_condition,
    ADD COLUMN IF NOT EXISTS ground_category ENUM('WORKOUT','PULLUP_BARS','RUNNING','STRETCHING') NOT NULL DEFAULT 'WORKOUT' AFTER is_quiet_training,
    ADD COLUMN IF NOT EXISTS noise_level ENUM('LOW','MEDIUM','HIGH') NOT NULL DEFAULT 'MEDIUM' AFTER ground_category,
    ADD COLUMN IF NOT EXISTS has_bench TINYINT(1) NOT NULL DEFAULT 0 AFTER noise_level,
    ADD COLUMN IF NOT EXISTS has_changing_room TINYINT(1) NOT NULL DEFAULT 0 AFTER has_bench,
    ADD COLUMN IF NOT EXISTS discomfort_votes INT NOT NULL DEFAULT 0 AFTER has_changing_room;

ALTER TABLE events
    ADD COLUMN IF NOT EXISTS activity_type ENUM('WORKOUT','PULLUP_BARS','RUNNING','STRETCHING') NOT NULL DEFAULT 'WORKOUT' AFTER status;

CREATE TABLE IF NOT EXISTS event_reviews (
    id INT AUTO_INCREMENT PRIMARY KEY,
    event_id INT NOT NULL,
    map_point_id INT NOT NULL,
    user_id INT NOT NULL,
    review_text TEXT NULL,
    photo_url VARCHAR(500) NULL,
    felt_discomfort TINYINT(1) NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_event_reviews_event FOREIGN KEY (event_id) REFERENCES events(id) ON DELETE CASCADE,
    CONSTRAINT fk_event_reviews_point FOREIGN KEY (map_point_id) REFERENCES map_points(id) ON DELETE CASCADE,
    CONSTRAINT fk_event_reviews_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

ALTER TABLE event_reviews
    ADD COLUMN IF NOT EXISTS checkin_lat DECIMAL(10,7) NULL AFTER photo_url,
    ADD COLUMN IF NOT EXISTS checkin_lng DECIMAL(10,7) NULL AFTER checkin_lat,
    ADD COLUMN IF NOT EXISTS place_lighting_rating TINYINT NULL AFTER felt_discomfort,
    ADD COLUMN IF NOT EXISTS place_condition_rating TINYINT NULL AFTER place_lighting_rating,
    ADD COLUMN IF NOT EXISTS place_noise_rating TINYINT NULL AFTER place_condition_rating,
    ADD COLUMN IF NOT EXISTS participants_feedback_json JSON NULL AFTER place_noise_rating;

CREATE TABLE IF NOT EXISTS awkward_zone_votes (
    id INT AUTO_INCREMENT PRIMARY KEY,
    map_point_id INT NOT NULL,
    user_id INT NOT NULL,
    is_discomfort TINYINT(1) NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_awkward_vote UNIQUE (map_point_id, user_id),
    CONSTRAINT fk_awkward_point FOREIGN KEY (map_point_id) REFERENCES map_points(id) ON DELETE CASCADE,
    CONSTRAINT fk_awkward_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS clubs (
    id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    city VARCHAR(120) NULL,
    owner_user_id INT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_club_owner FOREIGN KEY (owner_user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS club_members (
    club_id INT NOT NULL,
    user_id INT NOT NULL,
    role ENUM('OWNER','MODERATOR','MEMBER') NOT NULL DEFAULT 'MEMBER',
    joined_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (club_id, user_id),
    CONSTRAINT fk_club_members_club FOREIGN KEY (club_id) REFERENCES clubs(id) ON DELETE CASCADE,
    CONSTRAINT fk_club_members_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS moderation_requests (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    reason TEXT NULL,
    status ENUM('PENDING','APPROVED','REJECTED') NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_mod_req_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS walk_together_sessions (
    id INT AUTO_INCREMENT PRIMARY KEY,
    event_id INT NOT NULL,
    user_id INT NOT NULL,
    meeting_time DATETIME NOT NULL,
    meeting_address VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_walk_event FOREIGN KEY (event_id) REFERENCES events(id) ON DELETE CASCADE,
    CONSTRAINT fk_walk_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS friendships (
    id INT AUTO_INCREMENT PRIMARY KEY,
    requester_id INT NOT NULL,
    addressee_id INT NOT NULL,
    status ENUM('PENDING','ACCEPTED','DECLINED','BLOCKED') NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uq_friendship_pair UNIQUE (requester_id, addressee_id),
    CONSTRAINT fk_friendship_requester FOREIGN KEY (requester_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_friendship_addressee FOREIGN KEY (addressee_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS badge_catalog (
    id INT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(80) NOT NULL UNIQUE,
    title VARCHAR(120) NOT NULL,
    tier SMALLINT NOT NULL DEFAULT 1,
    threshold_value INT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS user_badges (
    user_id INT NOT NULL,
    badge_id INT NOT NULL,
    awarded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, badge_id),
    CONSTRAINT fk_user_badges_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_user_badges_badge FOREIGN KEY (badge_id) REFERENCES badge_catalog(id) ON DELETE CASCADE
);

INSERT IGNORE INTO badge_catalog (code, title, tier, threshold_value) VALUES
('avatar_update', 'РћР±РЅРѕРІРёР» РїСЂРѕС„РёР»СЊ', 1, 1),
('add_spot_1', 'РџРµСЂРІР°СЏ РїР»РѕС‰Р°РґРєР°', 1, 1),
('add_spot_10', 'РђСЂС…РёС‚РµРєС‚РѕСЂ СЃРїРѕС‚РѕРІ', 2, 10),
('streak_10', 'РЎС‚Р°Р±РёР»СЊРЅС‹Р№ С‚РµРјРї', 1, 10),
('streak_50', 'Р–РµР»РµР·РЅР°СЏ РґРёСЃС†РёРїР»РёРЅР°', 2, 50),
('likes_10', 'РџРѕРґРґРµСЂР¶РєР° РєРѕРјР°РЅРґС‹', 1, 10),
('likes_25', 'Р“РѕР»РѕСЃ СЃРѕРѕР±С‰РµСЃС‚РІР°', 2, 25),
('guild_join_1', 'Р’СЃС‚СѓРїР»РµРЅРёРµ РІ РіРёР»СЊРґРёСЋ', 1, 1),
('guild_join_2', 'РђРєС‚РёРІРЅС‹Р№ РіРёР»СЊРґРёРµС†', 2, 2),
('newbie_helper_1', 'Р”СЂСѓРі РєРѕРјР°РЅРґС‹', 1, 10),
('newbie_helper_2', 'РџРµСЂРІС‹Р№ С‚СЂРµРЅРµСЂ', 2, 25),
('reliability_1', 'РќР°РґРµР¶РЅС‹Р№ СѓС‡Р°СЃС‚РЅРёРє', 1, 80),
('reliability_2', 'РћРїРѕСЂР° РєРѕРјР°РЅРґС‹', 2, 95),
('event_master_1', 'РћСЂРіР°РЅРёР·Р°С‚РѕСЂ', 1, 5),
('event_master_2', 'РљСѓСЂР°С‚РѕСЂ СЃР±РѕСЂРѕРІ', 2, 25);

COMMIT;

