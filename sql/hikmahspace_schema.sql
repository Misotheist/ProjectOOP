-- UTeM HikmahSpace (Perpustakaan Laman Hikmah), Universiti Teknikal Malaysia Melaka: database schema
-- Run in XAMPP: phpMyAdmin > Import this file (or the SQL tab). It creates the database laman_hikmah.
-- Every table has is_deleted so rows are soft-deleted, never removed.
-- Rooms, capacities and rules come from the Laman Hikmah Library Guidebook 2026/2027 (Main Campus).

DROP DATABASE IF EXISTS laman_hikmah;
CREATE DATABASE laman_hikmah CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE laman_hikmah;

CREATE TABLE users (
    user_id       INT AUTO_INCREMENT PRIMARY KEY,
    id_number     VARCHAR(20)  NULL UNIQUE,          -- matric no. (entered once by the student) or staff no.; NULL until set
    full_name     VARCHAR(100) NOT NULL,
    email         VARCHAR(100) NOT NULL UNIQUE,
    password_hash CHAR(64)     NOT NULL,             -- SHA-256 hex
    role          ENUM('STUDENT','LECTURER','ADMIN') NOT NULL DEFAULT 'STUDENT',
    is_deleted    TINYINT(1)   NOT NULL DEFAULT 0,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE rooms (
    room_id            INT AUTO_INCREMENT PRIMARY KEY,
    room_code          VARCHAR(20)  NOT NULL UNIQUE,      -- Zone-Level-Number, e.g. B-3-07 = Carrel Room 7 on Level 3
    room_name          VARCHAR(100) NOT NULL,             -- Malay name, as on the floor map
    room_name_en       VARCHAR(100) NOT NULL,             -- English name
    zone               ENUM('A','B','C','D') NOT NULL,    -- A north-west, B north-east, C south-west, D south-east
    level              TINYINT      NOT NULL CHECK (level BETWEEN 2 AND 4),
    room_type          ENUM('CARREL','DISCUSSION','POSTGRADUATE','SEMINAR','SMART','TRAINING','VIEWING','MEETING') NOT NULL,
    capacity           INT          NOT NULL CHECK (capacity > 0),
    min_people         INT          NOT NULL DEFAULT 1,   -- discussion rooms need at least 4 users
    max_hours          DECIMAL(3,1) NULL,                 -- longest booking allowed (2 hours per use); NULL = no limit
    open_hours_per_day DECIMAL(4,1) NOT NULL DEFAULT 14.0,  -- 08:00-22:00; used by utilization %
    polygon_coords     VARCHAR(255),                      -- floor map polygon "x1,y1;x2,y2;..." in the 1280 x 905 sheet
    is_deleted         TINYINT(1)   NOT NULL DEFAULT 0,
    CHECK (min_people <= capacity)
);

CREATE TABLE equipment (
    equipment_id  INT AUTO_INCREMENT PRIMARY KEY,
    room_id       INT          NOT NULL,
    asset_tag     VARCHAR(30)  NOT NULL UNIQUE,
    name          VARCHAR(100) NOT NULL,
    status        ENUM('AVAILABLE','MAINTENANCE','BROKEN') NOT NULL DEFAULT 'AVAILABLE',
    is_core       TINYINT(1)   NOT NULL DEFAULT 0,   -- 1 = room is flagged if this is not AVAILABLE
    is_deleted    TINYINT(1)   NOT NULL DEFAULT 0,
    FOREIGN KEY (room_id) REFERENCES rooms(room_id)
);

CREATE TABLE bookings (
    booking_id    INT AUTO_INCREMENT PRIMARY KEY,
    user_id       INT          NOT NULL,
    room_id       INT          NOT NULL,
    booking_date  DATE         NOT NULL,
    start_time    TIME         NOT NULL,
    end_time      TIME         NOT NULL,
    group_size    INT          NOT NULL CHECK (group_size > 0),
    purpose       VARCHAR(200),
    status        ENUM('CONFIRMED','CANCELLED','COMPLETED') NOT NULL DEFAULT 'CONFIRMED',
    is_deleted    TINYINT(1)   NOT NULL DEFAULT 0,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (end_time > start_time),
    FOREIGN KEY (user_id) REFERENCES users(user_id),
    FOREIGN KEY (room_id) REFERENCES rooms(room_id),
    INDEX idx_room_slot (room_id, booking_date, start_time),
    INDEX idx_date_slot (booking_date, start_time)   -- slot lookups across all rooms (floor map, congestion)
);

-- ---------- Sample data ----------
-- Guidebook facts: 30 carrel rooms on Levels 2-4 (1 user, 2 hours); discussion rooms on Levels 3 and 4 (4-8 users,
-- 2 hours); postgraduate room on Level 2 (up to 10, postgraduates only, 2 hours); Smart Room (20) and Training Room (40)
-- on Level 2; Viewing Room (80) on Level 3; 2 Seminar Rooms (30) on Level 4; Executive (15), Main (30) and Meeting
-- Room 2 (20). The number of discussion and postgraduate rooms, the Level 4 viewing room and where the meeting rooms
-- are, are assumptions for the demo: correct them to match the library.
-- Booking dates are relative to today (weekdays only) so the demo always has data.

INSERT INTO users (id_number, full_name, email, password_hash, role) VALUES
('ADM001',     'Library Admin',        'admin@lamanhikmah.test',    SHA2('admin123',256),    'ADMIN'),
('STF1001',    'Dr. Sample Lecturer',  'lecturer@lamanhikmah.test', SHA2('lecturer123',256), 'LECTURER'),
('B032310001', 'Sample Student',       'student@lamanhikmah.test',  SHA2('student123',256),  'STUDENT'),
('M032310001', 'Sample Postgraduate',  'postgrad@lamanhikmah.test', SHA2('student123',256),  'STUDENT'),
-- more demo users (password student123 / lecturer123), so bookings and charts are spread over real-looking people
('B032310002', 'Nur Aisyah binti Rahman',   'aisyah@lamanhikmah.test',  SHA2('student123',256),  'STUDENT'),
('B032310003', 'Muhammad Haziq bin Azman',  'haziq@lamanhikmah.test',   SHA2('student123',256),  'STUDENT'),
('B032310004', 'Tan Wei Ling',              'weiling@lamanhikmah.test', SHA2('student123',256),  'STUDENT'),
('B032310005', 'Arvind a/l Ramasamy',       'arvind@lamanhikmah.test',  SHA2('student123',256),  'STUDENT'),
('D032310006', 'Siti Nurhaliza binti Omar', 'siti@lamanhikmah.test',    SHA2('student123',256),  'STUDENT'),
('D032310007', 'Lim Jun Hao',               'junhao@lamanhikmah.test',  SHA2('student123',256),  'STUDENT'),
('M032310008', 'Ahmad Faris bin Kamal',     'faris@lamanhikmah.test',   SHA2('student123',256),  'STUDENT'),
('P032310009', 'Nurul Izzah binti Yusof',   'izzah@lamanhikmah.test',   SHA2('student123',256),  'STUDENT'),
('STF1002',    'Dr. Farah binti Hassan',    'farah@lamanhikmah.test',   SHA2('lecturer123',256), 'LECTURER'),
('STF1003',    'Encik Rizal bin Mahmud',    'rizal@lamanhikmah.test',   SHA2('lecturer123',256), 'LECTURER');

INSERT INTO rooms (room_code, room_name, room_name_en, zone, level, room_type, capacity, min_people, max_hours, polygon_coords) VALUES
('A-2-01', 'Bilik Latihan', 'Training Room', 'A', 2, 'TRAINING', 40, 1, NULL, '372,262;500,262;500,368;372,368'),
('A-2-02', 'Bilik Pintar', 'Smart Room', 'A', 2, 'SMART', 20, 1, NULL, '504,262;608,262;608,368;504,368'),
('A-2-03', 'Bilik Pascasiswazah 1', 'Postgraduate Room 1', 'A', 2, 'POSTGRADUATE', 10, 1, 2.0, '372,374;488,374;488,440;372,440'),
('A-2-04', 'Bilik Pascasiswazah 2', 'Postgraduate Room 2', 'A', 2, 'POSTGRADUATE', 10, 1, 2.0, '492,374;608,374;608,440;492,440'),
('B-2-01', 'Bilik Karel 1', 'Carrel Room 1', 'B', 2, 'CARREL', 1, 1, 2.0, '732,262;778,262;778,320;732,320'),
('B-2-02', 'Bilik Karel 2', 'Carrel Room 2', 'B', 2, 'CARREL', 1, 1, 2.0, '780,262;825,262;825,320;780,320'),
('B-2-03', 'Bilik Karel 3', 'Carrel Room 3', 'B', 2, 'CARREL', 1, 1, 2.0, '827,262;873,262;873,320;827,320'),
('B-2-04', 'Bilik Karel 4', 'Carrel Room 4', 'B', 2, 'CARREL', 1, 1, 2.0, '875,262;920,262;920,320;875,320'),
('B-2-05', 'Bilik Karel 5', 'Carrel Room 5', 'B', 2, 'CARREL', 1, 1, 2.0, '922,262;968,262;968,320;922,320'),
('B-2-06', 'Bilik Karel 6', 'Carrel Room 6', 'B', 2, 'CARREL', 1, 1, 2.0, '732,380;778,380;778,438;732,438'),
('B-2-07', 'Bilik Karel 7', 'Carrel Room 7', 'B', 2, 'CARREL', 1, 1, 2.0, '780,380;825,380;825,438;780,438'),
('B-2-08', 'Bilik Karel 8', 'Carrel Room 8', 'B', 2, 'CARREL', 1, 1, 2.0, '827,380;873,380;873,438;827,438'),
('B-2-09', 'Bilik Karel 9', 'Carrel Room 9', 'B', 2, 'CARREL', 1, 1, 2.0, '875,380;920,380;920,438;875,438'),
('B-2-10', 'Bilik Karel 10', 'Carrel Room 10', 'B', 2, 'CARREL', 1, 1, 2.0, '922,380;968,380;968,438;922,438'),
('A-3-01', 'Bilik Tayangan', 'Viewing Room', 'A', 3, 'VIEWING', 80, 1, NULL, '372,262;608,262;608,404;372,404'),
('B-3-01', 'Bilik Karel 1', 'Carrel Room 1', 'B', 3, 'CARREL', 1, 1, 2.0, '732,262;778,262;778,320;732,320'),
('B-3-02', 'Bilik Karel 2', 'Carrel Room 2', 'B', 3, 'CARREL', 1, 1, 2.0, '780,262;825,262;825,320;780,320'),
('B-3-03', 'Bilik Karel 3', 'Carrel Room 3', 'B', 3, 'CARREL', 1, 1, 2.0, '827,262;873,262;873,320;827,320'),
('B-3-04', 'Bilik Karel 4', 'Carrel Room 4', 'B', 3, 'CARREL', 1, 1, 2.0, '875,262;920,262;920,320;875,320'),
('B-3-05', 'Bilik Karel 5', 'Carrel Room 5', 'B', 3, 'CARREL', 1, 1, 2.0, '922,262;968,262;968,320;922,320'),
('B-3-06', 'Bilik Karel 6', 'Carrel Room 6', 'B', 3, 'CARREL', 1, 1, 2.0, '732,380;778,380;778,438;732,438'),
('B-3-07', 'Bilik Karel 7', 'Carrel Room 7', 'B', 3, 'CARREL', 1, 1, 2.0, '780,380;825,380;825,438;780,438'),
('B-3-08', 'Bilik Karel 8', 'Carrel Room 8', 'B', 3, 'CARREL', 1, 1, 2.0, '827,380;873,380;873,438;827,438'),
('B-3-09', 'Bilik Karel 9', 'Carrel Room 9', 'B', 3, 'CARREL', 1, 1, 2.0, '875,380;920,380;920,438;875,438'),
('B-3-10', 'Bilik Karel 10', 'Carrel Room 10', 'B', 3, 'CARREL', 1, 1, 2.0, '922,380;968,380;968,438;922,438'),
('C-3-01', 'Bilik Perbincangan 1', 'Discussion Room 1', 'C', 3, 'DISCUSSION', 8, 4, 2.0, '372,662;449,662;449,752;372,752'),
('C-3-02', 'Bilik Perbincangan 2', 'Discussion Room 2', 'C', 3, 'DISCUSSION', 8, 4, 2.0, '451,662;528,662;528,752;451,752'),
('C-3-03', 'Bilik Perbincangan 3', 'Discussion Room 3', 'C', 3, 'DISCUSSION', 8, 4, 2.0, '530,662;607,662;607,752;530,752'),
('C-3-04', 'Bilik Perbincangan 4', 'Discussion Room 4', 'C', 3, 'DISCUSSION', 8, 4, 2.0, '372,758;449,758;449,848;372,848'),
('C-3-05', 'Bilik Perbincangan 5', 'Discussion Room 5', 'C', 3, 'DISCUSSION', 8, 4, 2.0, '451,758;528,758;528,848;451,848'),
('C-3-06', 'Bilik Perbincangan 6', 'Discussion Room 6', 'C', 3, 'DISCUSSION', 8, 4, 2.0, '530,758;607,758;607,848;530,848'),
('A-4-01', 'Bilik Seminar 1', 'Seminar Room 1', 'A', 4, 'SEMINAR', 30, 1, NULL, '372,262;488,262;488,380;372,380'),
('A-4-02', 'Bilik Seminar 2', 'Seminar Room 2', 'A', 4, 'SEMINAR', 30, 1, NULL, '492,262;608,262;608,380;492,380'),
('B-4-01', 'Bilik Karel 1', 'Carrel Room 1', 'B', 4, 'CARREL', 1, 1, 2.0, '732,262;778,262;778,320;732,320'),
('B-4-02', 'Bilik Karel 2', 'Carrel Room 2', 'B', 4, 'CARREL', 1, 1, 2.0, '780,262;825,262;825,320;780,320'),
('B-4-03', 'Bilik Karel 3', 'Carrel Room 3', 'B', 4, 'CARREL', 1, 1, 2.0, '827,262;873,262;873,320;827,320'),
('B-4-04', 'Bilik Karel 4', 'Carrel Room 4', 'B', 4, 'CARREL', 1, 1, 2.0, '875,262;920,262;920,320;875,320'),
('B-4-05', 'Bilik Karel 5', 'Carrel Room 5', 'B', 4, 'CARREL', 1, 1, 2.0, '922,262;968,262;968,320;922,320'),
('B-4-06', 'Bilik Karel 6', 'Carrel Room 6', 'B', 4, 'CARREL', 1, 1, 2.0, '732,380;778,380;778,438;732,438'),
('B-4-07', 'Bilik Karel 7', 'Carrel Room 7', 'B', 4, 'CARREL', 1, 1, 2.0, '780,380;825,380;825,438;780,438'),
('B-4-08', 'Bilik Karel 8', 'Carrel Room 8', 'B', 4, 'CARREL', 1, 1, 2.0, '827,380;873,380;873,438;827,438'),
('B-4-09', 'Bilik Karel 9', 'Carrel Room 9', 'B', 4, 'CARREL', 1, 1, 2.0, '875,380;920,380;920,438;875,438'),
('B-4-10', 'Bilik Karel 10', 'Carrel Room 10', 'B', 4, 'CARREL', 1, 1, 2.0, '922,380;968,380;968,438;922,438'),
('C-4-01', 'Bilik Perbincangan 1', 'Discussion Room 1', 'C', 4, 'DISCUSSION', 8, 4, 2.0, '372,662;449,662;449,752;372,752'),
('C-4-02', 'Bilik Perbincangan 2', 'Discussion Room 2', 'C', 4, 'DISCUSSION', 8, 4, 2.0, '451,662;528,662;528,752;451,752'),
('C-4-03', 'Bilik Perbincangan 3', 'Discussion Room 3', 'C', 4, 'DISCUSSION', 8, 4, 2.0, '530,662;607,662;607,752;530,752'),
('C-4-04', 'Bilik Perbincangan 4', 'Discussion Room 4', 'C', 4, 'DISCUSSION', 8, 4, 2.0, '372,758;449,758;449,848;372,848'),
('C-4-05', 'Bilik Perbincangan 5', 'Discussion Room 5', 'C', 4, 'DISCUSSION', 8, 4, 2.0, '451,758;528,758;528,848;451,848'),
('C-4-06', 'Bilik Perbincangan 6', 'Discussion Room 6', 'C', 4, 'DISCUSSION', 8, 4, 2.0, '530,758;607,758;607,848;530,848'),
('D-4-01', 'Bilik Tayangan 2', 'Viewing Room 2', 'D', 4, 'VIEWING', 80, 1, NULL, '732,660;968,660;968,766;732,766'),
('D-4-02', 'Bilik Mesyuarat Eksekutif', 'Executive Meeting Room', 'D', 4, 'MEETING', 15, 1, NULL, '732,772;808,772;808,848;732,848'),
('D-4-03', 'Bilik Mesyuarat Utama', 'Main Meeting Room', 'D', 4, 'MEETING', 30, 1, NULL, '812,772;888,772;888,848;812,848'),
('D-4-04', 'Bilik Mesyuarat 2', 'Meeting Room 2', 'D', 4, 'MEETING', 20, 1, NULL, '892,772;968,772;968,848;892,848');

INSERT INTO equipment (room_id, asset_tag, name, status, is_core) VALUES
((SELECT room_id FROM rooms WHERE room_code = 'A-2-01'), 'LH-TV-A201', 'Smart TV', 'AVAILABLE', 1),
((SELECT room_id FROM rooms WHERE room_code = 'A-2-01'), 'LH-PC-A201', 'Computers (40)', 'AVAILABLE', 1),
((SELECT room_id FROM rooms WHERE room_code = 'A-2-01'), 'LH-PA-A201', 'Audio / PA System', 'AVAILABLE', 0),
((SELECT room_id FROM rooms WHERE room_code = 'A-2-02'), 'LH-TV-A202', 'Smart TV', 'AVAILABLE', 1),
((SELECT room_id FROM rooms WHERE room_code = 'A-2-02'), 'LH-PC-A202', 'Computers (20)', 'BROKEN', 1),
((SELECT room_id FROM rooms WHERE room_code = 'A-2-03'), 'LH-TV-A203', 'Smart TV', 'AVAILABLE', 1),
((SELECT room_id FROM rooms WHERE room_code = 'A-2-04'), 'LH-TV-A204', 'Smart TV', 'AVAILABLE', 1),
((SELECT room_id FROM rooms WHERE room_code = 'A-3-01'), 'LH-TV-A301', 'Smart TV', 'AVAILABLE', 1),
((SELECT room_id FROM rooms WHERE room_code = 'A-3-01'), 'LH-PA-A301', 'Audio / PA System', 'MAINTENANCE', 0),
((SELECT room_id FROM rooms WHERE room_code = 'A-3-01'), 'LH-CH-A301', 'Flip Chairs', 'AVAILABLE', 0),
((SELECT room_id FROM rooms WHERE room_code = 'C-3-01'), 'LH-TV-C301', 'Smart TV', 'AVAILABLE', 1),
((SELECT room_id FROM rooms WHERE room_code = 'C-3-02'), 'LH-TV-C302', 'Smart TV', 'MAINTENANCE', 1),
((SELECT room_id FROM rooms WHERE room_code = 'C-3-03'), 'LH-TV-C303', 'Smart TV', 'AVAILABLE', 1),
((SELECT room_id FROM rooms WHERE room_code = 'C-3-04'), 'LH-TV-C304', 'Smart TV', 'AVAILABLE', 1),
((SELECT room_id FROM rooms WHERE room_code = 'C-3-05'), 'LH-TV-C305', 'Smart TV', 'AVAILABLE', 1),
((SELECT room_id FROM rooms WHERE room_code = 'C-3-06'), 'LH-TV-C306', 'Smart TV', 'AVAILABLE', 1),
((SELECT room_id FROM rooms WHERE room_code = 'A-4-01'), 'LH-TV-A401', 'Smart TV', 'AVAILABLE', 1),
((SELECT room_id FROM rooms WHERE room_code = 'A-4-02'), 'LH-TV-A402', 'Smart TV', 'AVAILABLE', 1),
((SELECT room_id FROM rooms WHERE room_code = 'C-4-01'), 'LH-TV-C401', 'Smart TV', 'AVAILABLE', 1),
((SELECT room_id FROM rooms WHERE room_code = 'C-4-02'), 'LH-TV-C402', 'Smart TV', 'AVAILABLE', 1),
((SELECT room_id FROM rooms WHERE room_code = 'C-4-03'), 'LH-TV-C403', 'Smart TV', 'AVAILABLE', 1),
((SELECT room_id FROM rooms WHERE room_code = 'C-4-04'), 'LH-TV-C404', 'Smart TV', 'AVAILABLE', 1),
((SELECT room_id FROM rooms WHERE room_code = 'C-4-05'), 'LH-TV-C405', 'Smart TV', 'AVAILABLE', 1),
((SELECT room_id FROM rooms WHERE room_code = 'C-4-06'), 'LH-TV-C406', 'Smart TV', 'AVAILABLE', 1),
((SELECT room_id FROM rooms WHERE room_code = 'D-4-01'), 'LH-TV-D401', 'Smart TV', 'AVAILABLE', 1),
((SELECT room_id FROM rooms WHERE room_code = 'D-4-01'), 'LH-PA-D401', 'Audio / PA System', 'AVAILABLE', 0),
((SELECT room_id FROM rooms WHERE room_code = 'D-4-01'), 'LH-CH-D401', 'Flip Chairs', 'AVAILABLE', 0),
((SELECT room_id FROM rooms WHERE room_code = 'D-4-02'), 'LH-TV-D402', 'Smart TV', 'AVAILABLE', 1),
((SELECT room_id FROM rooms WHERE room_code = 'D-4-03'), 'LH-TV-D403', 'Smart TV', 'AVAILABLE', 1),
((SELECT room_id FROM rooms WHERE room_code = 'D-4-04'), 'LH-TV-D404', 'Smart TV', 'AVAILABLE', 1);

-- Next weekdays (the library is closed on Saturday and Sunday during the semester)
SET @d0 = CURDATE() + INTERVAL (CASE DAYOFWEEK(CURDATE()) WHEN 7 THEN 2 WHEN 1 THEN 1 ELSE 0 END) DAY;
SET @d1 = @d0 + INTERVAL (CASE DAYOFWEEK(@d0) WHEN 6 THEN 3 ELSE 1 END) DAY;
SET @d2 = @d1 + INTERVAL (CASE DAYOFWEEK(@d1) WHEN 6 THEN 3 ELSE 1 END) DAY;

INSERT INTO bookings (user_id, room_id, booking_date, start_time, end_time, group_size, purpose, status) VALUES
(3, (SELECT room_id FROM rooms WHERE room_code = 'C-3-01'), @d0, '14:00', '16:00', 5, 'FYP discussion', 'CONFIRMED'),
(3, (SELECT room_id FROM rooms WHERE room_code = 'B-3-04'), @d1, '08:00', '10:00', 1, 'Revision', 'CONFIRMED'),
(4, (SELECT room_id FROM rooms WHERE room_code = 'A-2-03'), @d1, '10:00', '12:00', 6, 'Thesis group meeting', 'CONFIRMED'),
(2, (SELECT room_id FROM rooms WHERE room_code = 'A-2-01'), @d0, '08:00', '10:00', 35, 'Information literacy class', 'CONFIRMED'),
(2, (SELECT room_id FROM rooms WHERE room_code = 'A-4-01'), @d1, '14:00', '16:00', 25, 'Research seminar', 'CONFIRMED'),
(2, (SELECT room_id FROM rooms WHERE room_code = 'A-3-01'), @d1, '16:00', '18:00', 60, 'Documentary screening', 'CANCELLED');

-- Two weeks of history (weekdays, 2-hour slots 08:00-22:00, quieter in the evening, no slot over the Friday prayer break).
-- Students 5-10 book carrels and discussion rooms, postgraduates 11-12 the postgraduate rooms, lecturers 2/13/14 the rest.
-- room_id % 10 decides how busy each room is, so the heatmap and charts show real variation.
INSERT INTO bookings (user_id, room_id, booking_date, start_time, end_time, group_size, purpose, status)
SELECT CASE WHEN r.room_type IN ('CARREL','DISCUSSION') THEN 5 + (r.room_id + d.n + h.n) % 6
            WHEN r.room_type = 'POSTGRADUATE' THEN 11 + (d.n + h.n) % 2
            ELSE ELT(1 + (r.room_id + d.n) % 3, 2, 13, 14) END, r.room_id, CURDATE() - INTERVAL d.n DAY,
       MAKETIME(h.n, 0, 0), MAKETIME(h.n + 2, 0, 0), GREATEST(r.min_people, LEAST(r.capacity, 6)),
       CASE r.room_type WHEN 'CARREL' THEN ELT(1 + (d.n + h.n) % 3, 'Revision', 'Assignment', 'Exam preparation')
            WHEN 'DISCUSSION' THEN ELT(1 + (d.n + h.n) % 3, 'Group assignment', 'FYP discussion', 'Study group')
            WHEN 'POSTGRADUATE' THEN 'Thesis writing' WHEN 'MEETING' THEN 'Meeting'
            ELSE ELT(1 + (d.n + h.n) % 3, 'Information literacy class', 'Training session', 'Talk') END, 'COMPLETED'
FROM rooms r
CROSS JOIN (SELECT 1 n UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5
            UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9 UNION ALL SELECT 10
            UNION ALL SELECT 11 UNION ALL SELECT 12 UNION ALL SELECT 13 UNION ALL SELECT 14) d
CROSS JOIN (SELECT 8 n UNION ALL SELECT 10 UNION ALL SELECT 12 UNION ALL SELECT 14 UNION ALL SELECT 16
            UNION ALL SELECT 18 UNION ALL SELECT 20) h
WHERE (r.room_id * 7 + d.n * 3 + h.n) % 10 < r.room_id % 10 - (CASE WHEN h.n >= 18 THEN 3 ELSE 0 END)
  AND DAYOFWEEK(CURDATE() - INTERVAL d.n DAY) NOT IN (1, 7)
  AND NOT (DAYOFWEEK(CURDATE() - INTERVAL d.n DAY) = 6 AND h.n IN (12, 14));

-- Busy slot on the second weekday from today: about 80% of rooms booked 10:00-12:00, to demo the congestion warning
INSERT INTO bookings (user_id, room_id, booking_date, start_time, end_time, group_size, purpose)
SELECT CASE room_type WHEN 'CARREL' THEN 5 + room_id % 6 WHEN 'DISCUSSION' THEN 5 + room_id % 6
            WHEN 'POSTGRADUATE' THEN 11 ELSE 13 END, room_id, @d2, '10:00', '12:00', GREATEST(min_people, LEAST(capacity, 6)), 'Exam week study'
FROM rooms WHERE room_id % 5 <> 0
  AND NOT EXISTS (SELECT 1 FROM bookings b WHERE b.room_id = rooms.room_id AND b.booking_date = @d2
                  AND b.start_time < '12:00' AND b.end_time > '10:00');
