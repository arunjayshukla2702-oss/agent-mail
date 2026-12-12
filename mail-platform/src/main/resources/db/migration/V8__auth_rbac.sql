-- =============================================================================
--  V8 — Built-in RBAC (interim until the external RBAC product is integrated;
--       same contract: username / password / rolename).
--
--  Demo password for every seeded user: Geniusmail@123  (BCrypt, cost 10).
--  Roles per §16.6: MONITORING · SEMI_TECH · TECH · COMPLIANCE · ADMIN · AUDITOR
-- =============================================================================

ALTER TABLE user_account ADD COLUMN IF NOT EXISTS password_hash VARCHAR(100);

UPDATE user_account SET password_hash = '$2a$10$4eI0DbFJ/ER1gGWs1drzGOwVY7jb331r22NN1nsA0JueOLm5l9Bjq';

INSERT INTO user_account (id, username, email, full_name, role, level, active, password_hash) VALUES
 ('00000000-0000-0000-0000-000000000004', 'semitech',   'semitech@bank.local',   'Sameer (Semi-Tech)',   'SEMI_TECH',  'SEMI_TECH', true, '$2a$10$4eI0DbFJ/ER1gGWs1drzGOwVY7jb331r22NN1nsA0JueOLm5l9Bjq'),
 ('00000000-0000-0000-0000-000000000005', 'compliance', 'compliance@bank.local', 'Kavya (Compliance)',   'COMPLIANCE', NULL,        true, '$2a$10$4eI0DbFJ/ER1gGWs1drzGOwVY7jb331r22NN1nsA0JueOLm5l9Bjq'),
 ('00000000-0000-0000-0000-000000000006', 'admin',      'admin@bank.local',      'Arjun (Admin)',        'ADMIN',      'TECH',      true, '$2a$10$4eI0DbFJ/ER1gGWs1drzGOwVY7jb331r22NN1nsA0JueOLm5l9Bjq'),
 ('00000000-0000-0000-0000-000000000007', 'auditor',    'auditor@bank.local',    'Vikrant (Auditor)',    'AUDITOR',    NULL,        true, '$2a$10$4eI0DbFJ/ER1gGWs1drzGOwVY7jb331r22NN1nsA0JueOLm5l9Bjq')
ON CONFLICT (username) DO NOTHING;

-- Friendlier operator usernames for the demo login page.
UPDATE user_account SET username = 'monitoring' WHERE username = 'priya.m';
UPDATE user_account SET username = 'tech'       WHERE username = 'raghav.t';
