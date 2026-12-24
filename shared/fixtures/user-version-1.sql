-- Rows of a phone that still has version 1 of the user database. Both apps upgrade them, see shared/db/user.
-- The third khatma was deleted: its number is never given again.
INSERT INTO user (id, display_name, email, password_hash, password_salt, password_iterations) VALUES
  (1, 'Sara', 'sara@example.org', x'01', x'02', 600000), (2, 'Omar', 'omar@example.org', x'01', x'02', 600000);
INSERT INTO khatma_group (id, name, leader_id) VALUES (1, 'Family', 1);
INSERT INTO membership (group_id, user_id) VALUES (1, 2);
INSERT INTO khatma (id, owner_id, group_id, name, start_date, nights, rakaat, status, note) VALUES
  (1, 1, NULL, 'Alone', '2027-02-07', 29, 8, 'PAUSED', 'At home'), (2, NULL, 1, 'Ours', '2026-02-18', 30, 20, 'ACTIVE', NULL),
  (3, 1, NULL, 'Deleted', '2027-02-07', 29, 8, 'ACTIVE', NULL);
INSERT INTO night_log (id, khatma_id, user_id, night, start_verse, end_verse, minutes) VALUES
  (1, 1, 1, 1, 0, 153, 45), (2, 1, 1, 30, 153, 200, NULL), (3, 2, 2, 2, 0, 90, NULL);
INSERT INTO rakaa_log (night_log_id, rakaa, end_verse, confirmed) VALUES (1, 1, 80, 1), (1, 2, 153, 1), (3, 1, 90, 0);
DELETE FROM khatma WHERE id = 3;
