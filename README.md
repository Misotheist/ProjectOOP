# UTeM HikmahSpace – design and setup

UTeM HikmahSpace is the room booking system for the Laman Hikmah Library, Main Campus, Universiti Teknikal Malaysia Melaka. Rooms, opening hours and rules follow the library's *Guide Book 2026*.

## 1. Set up the database (XAMPP)
1. Start **Apache** and **MySQL** in the XAMPP Control Panel.
2. Open http://localhost/phpmyadmin, go to **Import**, choose `sql/hikmahspace_schema.sql`, and click **Go**.
   This creates the `laman_hikmah` database with 4 tables and sample data. Re-importing resets everything.
   Sample booking dates are relative to the day you import, so re-import before a demo. The data also includes two weeks of booking history (weekdays only) (for the heatmap and charts). Two days after import, 10:00–12:00 is a busy slot (about 80% of rooms booked) for demoing the peak warning and the floor map.
3. XAMPP's default login is user `root` with an empty password. If yours is different, edit `src/com/hikmahspace/util/DBConnection.java`.

## 2. Open and run in Eclipse
1. **File > Import > General > Existing Projects into Workspace**, select the `HikmahSpace` folder (Eclipse project `HikmahSpace`, Java package `com.hikmahspace`).
2. The four libraries in `lib/` are already on the build path: MySQL Connector/J (JDBC driver),
   **JFreeChart** (charts), **OpenPDF** (PDF export) and **FlatLaf** (modern look and feel; **View > Dark mode** toggles the theme).
3. Run `com.hikmahspace.Main` as a **Java Application** (needs Java 17 or newer).
4. Optional: run `com.hikmahspace.model.UtilizationCalculatorCheck` to self-check the calculation and recommender logic.

Sample logins (change them before submitting if you like):

| Role | ID | Password |
|---|---|---|
| Admin | `ADM001` | `admin123` |
| Lecturer | `STF1001` | `lecturer123` |
| Student | `B032310001` | `student123` |
| Postgraduate student | `M032310001` | `student123` |

The database also has 8 more demo students (B032310002–P032310009, password `student123`) and 2 more lecturers (STF1002, STF1003, password `lecturer123`), so the history, charts and busy slot are spread over realistic users, including evening bookings up to 10 pm.

Everyone lands on a home screen first. Students and lecturers get **Home** (next booking, today's busy times, upcoming bookings, quick buttons to find a room), then **My Bookings** (view, print a slip, or cancel a confirmed booking that hasn't started; bookings can't be edited, so to change one, cancel it and book again), **Floor Map** and **Smart Recommender**. Admins get the **Dashboard** (KPI cards, busiest times, utilization by zone, busiest rooms, equipment needing attention, PDF export), then **All Bookings**, **Floor Map**, **Smart Recommender**, **Rooms** and **Equipment**.
PDFs (`HikmahSpace-Booking-<id>.pdf`, `HikmahSpace-Report-<month>.pdf`) are saved in the user's home folder and opened automatically.

## 3. Database design (4 tables)

| Table | Purpose | Key columns |
|---|---|---|
| `users` | Students, lecturers, admins | `id_number` (matric/staff no.), `role` STUDENT/LECTURER/ADMIN, `password_hash` (SHA-256) |
| `rooms` | 53 bookable library rooms on Levels 2–4 | `room_code` (Zone-Level-No, e.g. `C-3-01`), `room_name` (Malay), `room_name_en`, `zone` A–D, `level` 2–4, `room_type` CARREL/DISCUSSION/POSTGRADUATE/SEMINAR/SMART/TRAINING/VIEWING/MEETING, `capacity`, `min_people`, `max_hours`, `open_hours_per_day`, `polygon_coords` (floor-map polygon) |
| `equipment` | Hardware in each room | `room_id` → rooms, `status` AVAILABLE/MAINTENANCE/BROKEN, `is_core` |
| `bookings` | Room reservations | `user_id` → users, `room_id` → rooms, `booking_date`, `start_time`, `end_time`, `group_size`, `status` |

Every table has `is_deleted` (soft delete): rows are hidden, never removed, so history stays for analytics and can be restored from the archive view.

## 4. Class design (MVC)

```
com.hikmahspace
├── Main                         starts the app (login screen)
├── model        data + business rules, no Swing
│   ├── User, UserDAO            login with SHA-256 password hash
│   ├── Room, RoomDAO            rooms + booked hours for utilization
│   ├── Equipment, EquipmentDAO  equipment, faulty core items
│   ├── Booking, BookingDAO      bookings, clash check, busy rooms, chart data
│   ├── UtilizationCalculator    CALCULATION MODULE: utilization %, congestion level
│   ├── RoomRecommender          smart recommender ranking
│   └── UtilizationCalculatorCheck   self-check for the two classes above
├── view         Swing screens only, no SQL
│   ├── LoginView, MainView (tabs)
│   ├── FloorMapPanel            clickable rooms, inspector, tracer on top of the plan
│   ├── FloorPlan + floorplan.txt  the library plan as vector data, drawn by the system
│   ├── TablePanel               shared list screen: search, archive toggle, table, buttons
│   ├── RecommenderPanel
│   ├── DashboardPanel           admin dashboard / personal home (JFreeChart)
│   ├── StatCard, Pickers, Labels  KPI tile, date/time pickers, friendly labels
│   ├── Theme                    light/dark switch, remembered between runs
├── controller   connects views to the model
│   ├── LoginController          login, builds tabs by role
│   ├── BookingController        booking form + all booking checks, PDF slip
│   ├── FloorMapController       colours rooms by availability, double-click to book
│   ├── RecommenderController, RoomController, EquipmentController, DashboardController
│   └── Inputs                   parses form text
└── util
    ├── DBConnection             JDBC connection to XAMPP MySQL
    └── PdfReportGenerator       OpenPDF booking slip + monthly report
```

## 5. How the spec is covered

| Requirement | Where |
|---|---|
| 4+ tables | users, rooms, equipment, bookings |
| MVC | `model` / `view` / `controller` packages |
| View/Display | tables on every tab |
| Search | search-as-you-type on Bookings (incl. matric no.), Rooms, Equipment |
| Update/Edit | Edit button on Bookings (admin), Rooms, Equipment; students and lecturers cancel their own bookings instead |
| Soft Delete | Delete button + "Show archive" → Restore, on Bookings, Rooms, Equipment |
| Calculation module | `UtilizationCalculator`: utilization % = booked h ÷ open h × 100; congestion = busy rooms ÷ all rooms (LOW < 40%, MODERATE < 75%, PEAK) |
| Third-party libraries | JFreeChart (Dashboard), OpenPDF (booking slip, monthly report), FlatLaf (light/dark theme) |

## 6. Innovative features (from the proposal)
- **Interactive floor map:** the system draws the Laman Hikmah plan for Levels 2–4 itself, with no image files. `FloorPlan` reads
  `view/floorplan.txt`: building outline, the four bookable zones (A seminar/training/viewing/postgraduate rooms, B carrels,
  C discussion rooms, D meeting rooms), the non-bookable areas coloured by kind (collections, reading, leisure, services, galleries)
  with Malay and English names, toilet, lift, prayer-room, stair and entrance symbols, a symbol key, the sheet header with
  ARAS/Level, and each zone's numbered room list (Malay and English).
  The guidebook has no floor plans, so the layout is a schematic placed from its facility lists (which level has which rooms).
  Every bookable room is a clickable `java.awt.Polygon` from `rooms.polygon_coords` drawn on top, tinted with its live status,
  with its number placed in the roomiest spot. The sheet fits the window and follows light/dark mode. Zoom with the mouse wheel
  or the − / + / Fit buttons and drag to move around. Hovering shows a hand cursor, a thicker border and the room's full name.
  - *Availability mode:* pick a day (Today, Tomorrow, …) and a 2-hour slot; the map recolours immediately: green = available, red = booked, yellow = core equipment under maintenance.
  - *Room Inspector:* the card on the right shows the hovered room's details, current booking, utilization and equipment.
  - *Heatmap mode (admin):* rooms shaded by utilization over the last 14 days (blue 0–30%, orange 30–75%, red 75–100%), using `UtilizationCalculator`.
  - *Smart conflict recovery:* clicking a booked room shows the recommender's best free alternative on any level; "Jump to Room & Book" switches level, flashes the room and opens the booking form.
  - *Polygon tracer:* tick it, left-click a room's corners, right-click to print and copy `x1,y1;x2,y2;...` for `polygon_coords`.
  Polygons are stored in fixed map coordinates. One `AffineTransform` maps them to the screen, and its inverse maps the mouse back, so clicks and the tracer stay exact at any window size.
  `floorplan.txt` is plain text (one line per shape); the app only reads it.
- **Smart Recommender:** date, time, group size and need → free rooms ranked by fewest wasted seats; rooms with broken core equipment are ranked last with a warning.
- **Peak-Hour Congestion Forecaster:** shows LOW / MODERATE / PEAK for the slot; at PEAK it suggests the quietest 2-hour block that day. Also warns in the booking form.
- **Utilization analytics:** utilization % column on Rooms, charts on Dashboard, monthly PDF report.
- **Equipment-aware booking:** warns before booking a room whose core equipment is under maintenance or broken.
- **Double-booking prevention:** a booking that overlaps an active booking in the same room is refused.
- **Recoverable archive:** everything deleted can be restored.

## 6a. Sign-up and account settings
- **Create an account** (login screen): choose Student or Lecturer, then enter an email and a password (at least 6 characters).
  Only valid emails are accepted (`UserDAO.isValidEmail`: name@domain.tld, no leading/trailing or double dots, domain parts without
  edge hyphens, a 2+ letter ending, 100 characters at most). The email box turns red with a hint while the address is not valid yet.
  - **Lecturers** get the next staff ID automatically (STF1002, STF1003, ...).
  - **Students** get no ID at sign-up. They sign in with their email and enter their **matric number once** in Account settings.
  The full name starts from the email (ali.ahmad@... becomes "Ali Ahmad"). Admin accounts cannot be created this way.
- Users can sign in with their **ID number or email**.
- **Account settings** (Home tab, students and lecturers; `AccountDialog` + `AccountController`):
  - Profile: full name.
  - Matric no. (students): a warning that it can be entered only once, the format (B/D/M/P + 9 digits, e.g. B032310001),
    typed twice, a final "cannot be changed afterwards" confirmation, and a check that no other account uses it.
    `UserDAO.setMatricOnce` only updates while the column is still empty, so it can never be overwritten. Afterwards it is shown as locked.
  - Staff ID (lecturers): shown read-only.
  - Change password: current password, then the new one twice.
  - Every field shows a hint that turns red while the input is wrong; Save is enabled only when something changed and nothing is red.
- Students without a matric number see a reminder on their Home tab.
- **Database:** `users.id_number` is nullable until the student enters it.

## 6b. Usability

- Dates are picked by clicking a calendar (`DateField`: month view, Today/Tomorrow buttons, past days greyed out for new bookings); nothing is typed. Times are picked from a list limited to opening hours in 30-minute steps.
- Tables hide internal IDs, show a result count, open Edit on double-click and Delete on the Delete key.
- Readable labels ("Discussion room" instead of `DISCUSSION`, "Today"/"Tomorrow" for dates).
- The booking form keeps what you typed when something is wrong and explains the problem in plain words.
- Login fields show hints, and the password field has a show/hide button.
- **Dark mode:** the *Dark mode* button on the top bar, View > Dark mode, or Ctrl+D. The choice is saved (java.util.prefs) and used the next time the app starts (`Theme`). The dark palette is tuned for reading (`Theme.DARK_TWEAKS`): brighter secondary text, striped table rows, a clear blue selection, and status colours (green/amber/red) brightened so they stand out on the dark background. On the floor map the zone colours stay deep so the white room names remain readable.
- The top bar shows who is signed in and has a **Sign out** button.
- Buttons that need a row (Edit, Delete, Print slip) are greyed out until a row is selected, and every button has a tooltip.
- Delete prompts name the item and say that it can be restored from the archive.
- The Smart Recommender shows results as soon as it opens and updates when the date, time, size or room type changes. Double-click a room to book it.
- Keyboard shortcuts (Help > Keyboard shortcuts or F1): Alt+1..6 tabs, Ctrl+F search, Ctrl+N new, Enter edit, Delete delete, Ctrl+D theme.

## 7. Booking rules (BookingController.validate)
From the Laman Hikmah *Guide Book 2026* (semester hours):
- Open Monday–Friday 08:00–22:00 (`Pickers.OPENS`/`CLOSES`). Saturdays and Sundays are closed (`Pickers.isOpenDay`), and the date calendar greys them out.
- Friday prayer break 12:15–14:45: a Friday booking may not overlap it (`Pickers.hitsFridayBreak`).
- Carrel, discussion and postgraduate rooms: at most 2 hours per booking (`rooms.max_hours`).
- Discussion rooms: 4 to 8 people (`rooms.min_people`, `capacity`). Carrels: 1 person.
- Postgraduate rooms: only postgraduate students (matric no. starting with M or P) and admins (`BookingController.canUse`); the recommender hides them for others.
- One person, one room at a time: a new booking may not overlap another active booking by the same user (`BookingDAO.userClash`).
- The booking form only lists rooms the user may book, starts students on a carrel, raises the group size to the room's minimum, and moves the end time with the start time.
- End after start, no past dates for new bookings, group size ≤ room capacity, no overlap:
```sql
start_time < :newEnd AND end_time > :newStart   -- same room, same date, not cancelled/deleted
```

## 8. Assumptions
- Room counts follow the guidebook: 30 carrels (10 each on Levels 2–4), 6 discussion rooms each on Levels 3 and 4, 2 postgraduate rooms, Smart Room and Training Room on Level 2, Viewing Room on Level 3, 2 seminar rooms on Level 4. The guidebook does not say where the meeting rooms (Executive, Main, Meeting Room 2) and the second Viewing Room are, so they are placed in Zone D on Level 4.
- Public holidays and the weekend opening during study/exam weeks are not modelled.
- The pre-revamp FTMK version is kept as `LabPulse_FTMK_version.zip`.
