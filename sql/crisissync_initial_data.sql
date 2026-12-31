-- =====================================================================
-- CrisisSync - Initial Data (Group 13)
-- Loads users, crew members and equipment items into the schema crisissync.
-- Run once, AFTER crisissync_schema.sql, while the tables are empty.
-- If the data is already loaded, the first INSERT fails and nothing changes.
-- All people are fictional. Only bcrypt hashes (cost 10) of the passwords are stored.
-- =====================================================================

USE crisissync;

START TRANSACTION;

-- 1. Users: all five roles, two Dispatchers for the concurrent reservation demo
INSERT INTO User (user_id, username, password_hash, full_name, role) VALUES
(1, 'admin', '$2a$10$KPnmKXtV1qEe0WGgFxSgsuMHlL98bazxa0pDRGYTTZ.bXRZwddsre', 'Dana Levi', 'SYSTEM_ADMINISTRATOR'),
(2, 'logistics', '$2a$10$VKPlb5Mx9YmzWseV2tSOS.V734xKQ0pAQX/SnYqQTNNyEd2ObLhNW', 'Yossi Mizrahi', 'LOGISTICS_OFFICER'),
(3, 'dispatcher1', '$2a$10$zH9xbSQH1s7GqmiF7BjDaOPOLF0QTP87eGldqkXyHeMewi2.fENLG', 'Noa Cohen', 'DISPATCHER'),
(4, 'dispatcher2', '$2a$10$D7Sr1mVFZQ6qcoNjLrjDd.0ZVQUecVnXtmS0I5/CJxqjeveClZhfa', 'Eitan Peretz', 'DISPATCHER'),
(5, 'commander1', '$2a$10$ee3xrcabLzs1I43gPpXOb.P9FluePHv8hPCX0WQp8ySjF5niFxOg6', 'Avi Biton', 'FIELD_COMMANDER'),
(6, 'commander2', '$2a$10$KIR9xBCj4ezoOvQJw5nK9essadbGO1ITgh0WUFMRUrEZXNVZ0uAYq', 'Michal Friedman', 'FIELD_COMMANDER'),
(7, 'commander3', '$2a$10$Pu9eMfo/s8VbzSqHol4uqOHseN48iuGtJFIIcypeo51wVkdq2Vno6', 'Ronen Dahan', 'FIELD_COMMANDER'),
(8, 'commander4', '$2a$10$wJhjZdYygOaLH5Wf8smfzep.bSMT/MoXd4OitHWPN.JrgWpDLMBN.', 'Tamar Katz', 'FIELD_COMMANDER'),
(9, 'paramedic1', '$2a$10$.ZKuukFx0BuNKAkMBy7zuu5t6lCkmQlvZs4j4I4Ymr/zx8ZJxOhoO', 'Yael Azulay', 'FIELD_CREW_MEMBER'),
(10, 'paramedic2', '$2a$10$sMDEAPG2YYl9kiEptzpK4ehlX2grj/ze57mmbHGgHdk9te9euIhMS', 'Omer Gabay', 'FIELD_CREW_MEMBER'),
(11, 'paramedic3', '$2a$10$tq7mDrGoJfuJVNBMpesQ2uT/nIUFQImoRqj9tBoswhe.MEnmZIdt2', 'Shira Malka', 'FIELD_CREW_MEMBER'),
(12, 'operator1', '$2a$10$TQRRqo7irSuj.GbEnPehTe6qiPYb2gz4hqT3nD4lFSIP8aQ6vsYoW', 'Moshe Hadad', 'FIELD_CREW_MEMBER'),
(13, 'operator2', '$2a$10$rTCLg18KT1QXQXXBQ6n6quVZzsXtBt4sRw4gW8SliWVfqDbpdRAPG', 'Igor Petrov', 'FIELD_CREW_MEMBER'),
(14, 'operator3', '$2a$10$pvl5wLe9VL91V2MZbSWGhOui3h04qmKz5dUQS5hWcBM1vkVVt5r8K', 'Samir Khoury', 'FIELD_CREW_MEMBER'),
(15, 'firefighter1', '$2a$10$O91YB91A2aC4ICLDQmDC3eFTHEohAiVbXf/6UrEqvT7Ac8zJIY7qe', 'Daniel Amar', 'FIELD_CREW_MEMBER'),
(16, 'firefighter2', '$2a$10$5MmGLUw3Qq109AGNHqnXSeIoR5cI/zQM.46aJkSrzyeuYcHDgNnkK', 'Rami Nasser', 'FIELD_CREW_MEMBER'),
(17, 'firefighter3', '$2a$10$kOjtF7qBS87XSyZ7FDWnYuZM9z9wtOYb26l2stYtc0z6a.ilkk4eG', 'Gal Shapira', 'FIELD_CREW_MEMBER'),
(18, 'hazmat1', '$2a$10$LyYxEdLevdmvgkn2IuYg/.wV.qCd.NKLJZ0Yil15km.qj4.Zb4ORC', 'Maya Rosen', 'FIELD_CREW_MEMBER'),
(19, 'hazmat2', '$2a$10$YjTWHGmDIEWgpDAZlZeIoe4wu8McGMwmTzN4eJ8wCTnrgD6K34d4i', 'Oren Vaknin', 'FIELD_CREW_MEMBER'),
(20, 'hazmat3', '$2a$10$ZDRBWJUR2tJgZ183DBYEpOj.e7RhvDmgeu2EURwZOWwiiMIb.ll1S', 'Lina Haddad', 'FIELD_CREW_MEMBER'),
(21, 'rescuer1', '$2a$10$x7SfnFJp.QxwGv9KnSKpAuC73pnEav2eY1AU73aVbiHDY.xTsgKUy', 'Itay Golan', 'FIELD_CREW_MEMBER'),
(22, 'rescuer2', '$2a$10$Huj1x8sLkGX0.5VzN/FwYucQXZwk5MpgiUK/XWyXuBO15zlAAT16W', 'Hila Ohana', 'FIELD_CREW_MEMBER'),
(23, 'rescuer3', '$2a$10$yBH9BrK6AZVjVV8xIXQPseyLZQpfNfAkdaGoiKn5ZV6PE3B1MLuvG', 'Nadav Segal', 'FIELD_CREW_MEMBER');

-- 2. Crew members: every one has a user account
--    One Rescuer is UNAVAILABLE (vacation or illness)
INSERT INTO Resource (resource_id, resource_type, status, latitude, longitude, address) VALUES
(1, 'CREW_MEMBER', 'AVAILABLE', '32.794000', '34.989600', 'Haifa Station'),
(2, 'CREW_MEMBER', 'AVAILABLE', '32.085300', '34.781800', 'Tel Aviv Station'),
(3, 'CREW_MEMBER', 'AVAILABLE', '31.768300', '35.213700', 'Jerusalem Station'),
(4, 'CREW_MEMBER', 'AVAILABLE', '31.252000', '34.791500', 'Beer Sheva Station'),
(5, 'CREW_MEMBER', 'AVAILABLE', '32.794000', '34.989600', 'Haifa Station'),
(6, 'CREW_MEMBER', 'AVAILABLE', '32.085300', '34.781800', 'Tel Aviv Station'),
(7, 'CREW_MEMBER', 'AVAILABLE', '31.768300', '35.213700', 'Jerusalem Station'),
(8, 'CREW_MEMBER', 'AVAILABLE', '32.794000', '34.989600', 'Haifa Station'),
(9, 'CREW_MEMBER', 'AVAILABLE', '32.085300', '34.781800', 'Tel Aviv Station'),
(10, 'CREW_MEMBER', 'AVAILABLE', '31.768300', '35.213700', 'Jerusalem Station'),
(11, 'CREW_MEMBER', 'AVAILABLE', '32.794000', '34.989600', 'Haifa Station'),
(12, 'CREW_MEMBER', 'AVAILABLE', '32.085300', '34.781800', 'Tel Aviv Station'),
(13, 'CREW_MEMBER', 'AVAILABLE', '31.768300', '35.213700', 'Jerusalem Station'),
(14, 'CREW_MEMBER', 'AVAILABLE', '32.794000', '34.989600', 'Haifa Station'),
(15, 'CREW_MEMBER', 'AVAILABLE', '32.085300', '34.781800', 'Tel Aviv Station'),
(16, 'CREW_MEMBER', 'AVAILABLE', '31.768300', '35.213700', 'Jerusalem Station'),
(17, 'CREW_MEMBER', 'AVAILABLE', '32.794000', '34.989600', 'Haifa Station'),
(18, 'CREW_MEMBER', 'AVAILABLE', '32.085300', '34.781800', 'Tel Aviv Station'),
(19, 'CREW_MEMBER', 'UNAVAILABLE', '31.768300', '35.213700', 'Jerusalem Station');

INSERT INTO CrewMember (resource_id, name, crew_role, user_id) VALUES
(1, 'Avi Biton', 'FIELD_COMMANDER', 5),
(2, 'Michal Friedman', 'FIELD_COMMANDER', 6),
(3, 'Ronen Dahan', 'FIELD_COMMANDER', 7),
(4, 'Tamar Katz', 'FIELD_COMMANDER', 8),
(5, 'Yael Azulay', 'PARAMEDIC', 9),
(6, 'Omer Gabay', 'PARAMEDIC', 10),
(7, 'Shira Malka', 'PARAMEDIC', 11),
(8, 'Moshe Hadad', 'HEAVY_EQUIPMENT_OPERATOR', 12),
(9, 'Igor Petrov', 'HEAVY_EQUIPMENT_OPERATOR', 13),
(10, 'Samir Khoury', 'HEAVY_EQUIPMENT_OPERATOR', 14),
(11, 'Daniel Amar', 'FIREFIGHTER', 15),
(12, 'Rami Nasser', 'FIREFIGHTER', 16),
(13, 'Gal Shapira', 'FIREFIGHTER', 17),
(14, 'Maya Rosen', 'HAZMAT_SPECIALIST', 18),
(15, 'Oren Vaknin', 'HAZMAT_SPECIALIST', 19),
(16, 'Lina Haddad', 'HAZMAT_SPECIALIST', 20),
(17, 'Itay Golan', 'RESCUER', 21),
(18, 'Hila Ohana', 'RESCUER', 22),
(19, 'Nadav Segal', 'RESCUER', 23);

-- 3. Equipment: at least three available items of every type, so automatic
--    allocation has alternatives. Bulldozer 103 is OUT_OF_SERVICE.
--    Stations: 1 = Haifa, 2 = Tel Aviv, 3 = Jerusalem, 4 = Beer Sheva
INSERT INTO Resource (resource_id, resource_type, status, latitude, longitude, address) VALUES
(101, 'EQUIPMENT', 'AVAILABLE', '32.794000', '34.989600', 'Haifa Station'),
(102, 'EQUIPMENT', 'AVAILABLE', '32.794000', '34.989600', 'Haifa Station'),
(103, 'EQUIPMENT', 'OUT_OF_SERVICE', '32.085300', '34.781800', 'Tel Aviv Station'),
(104, 'EQUIPMENT', 'AVAILABLE', '31.768300', '35.213700', 'Jerusalem Station'),
(105, 'EQUIPMENT', 'AVAILABLE', '32.085300', '34.781800', 'Tel Aviv Station'),
(106, 'EQUIPMENT', 'AVAILABLE', '32.085300', '34.781800', 'Tel Aviv Station'),
(107, 'EQUIPMENT', 'AVAILABLE', '32.085300', '34.781800', 'Tel Aviv Station'),
(108, 'EQUIPMENT', 'AVAILABLE', '32.794000', '34.989600', 'Haifa Station'),
(109, 'EQUIPMENT', 'AVAILABLE', '32.794000', '34.989600', 'Haifa Station'),
(110, 'EQUIPMENT', 'AVAILABLE', '32.794000', '34.989600', 'Haifa Station'),
(111, 'EQUIPMENT', 'AVAILABLE', '31.768300', '35.213700', 'Jerusalem Station'),
(112, 'EQUIPMENT', 'AVAILABLE', '31.768300', '35.213700', 'Jerusalem Station'),
(113, 'EQUIPMENT', 'AVAILABLE', '31.768300', '35.213700', 'Jerusalem Station'),
(114, 'EQUIPMENT', 'AVAILABLE', '32.085300', '34.781800', 'Tel Aviv Station'),
(115, 'EQUIPMENT', 'AVAILABLE', '31.252000', '34.791500', 'Beer Sheva Station'),
(116, 'EQUIPMENT', 'AVAILABLE', '31.252000', '34.791500', 'Beer Sheva Station');

INSERT INTO Equipment (resource_id, equipment_type, current_station_id, engine_hours) VALUES
(101, 'AMBULANCE', 1, 420),
(102, 'FIRE_TRUCK', 1, 890),
(103, 'BULLDOZER', 2, 1540),
(104, 'DECONTAMINATION_TENT', 3, 110),
(105, 'GENERATOR', 2, 630),
(106, 'AMBULANCE', 2, 310),
(107, 'FIRE_TRUCK', 2, 1210),
(108, 'BULLDOZER', 1, 760),
(109, 'DECONTAMINATION_TENT', 1, 95),
(110, 'GENERATOR', 1, 480),
(111, 'AMBULANCE', 3, 655),
(112, 'FIRE_TRUCK', 3, 540),
(113, 'BULLDOZER', 3, 1105),
(114, 'DECONTAMINATION_TENT', 2, 140),
(115, 'GENERATOR', 4, 275),
(116, 'BULLDOZER', 4, 930);

COMMIT;

-- Check: 23 users, 19 crew members, 16 equipment items
SELECT (SELECT COUNT(*) FROM User)       AS users,
       (SELECT COUNT(*) FROM CrewMember) AS crew_members,
       (SELECT COUNT(*) FROM Equipment)  AS equipment_items;
