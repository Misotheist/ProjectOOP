# UTeM HikmahSpace

**Smart room booking and space utilization system for the Laman Hikmah Library, Universiti Teknikal Malaysia Melaka**

BITP 3113 Object-Oriented Programming, group project. A Java Swing desktop application with a MySQL database, built with the MVC pattern.

Students and lecturers find and book library rooms on a live floor map. Library staff manage bookings, rooms and equipment, and see how well each room is used. Rooms, opening hours and booking rules follow the library's guidebook.

**Contents:** [Screenshots](#screenshots) · [Project requirements](#project-requirements) · [Innovative features](#innovative-features) · [How to run](#how-to-run) · [Code structure](#code-structure) · [Database](#database)

## Screenshots

| Interactive floor map | Conflict recovery |
|---|---|
| ![Floor map of Level 2 with rooms coloured by availability](docs/screenshots/floor-map.png) | ![A booked room with a suggested free alternative](docs/screenshots/conflict-recovery.png) |
| Green = free, red = booked, yellow = equipment under maintenance | Clicking a booked room suggests the best free alternative |

| Admin dashboard | Smart Recommender |
|---|---|
| ![Admin dashboard with key figures and charts](docs/screenshots/dashboard.png) | ![Free rooms ranked by fit](docs/screenshots/recommender.png) |
| Key figures, charts and equipment that needs attention | Free rooms ranked by how well they fit the group |

| Student home | All bookings (admin) |
|---|---|
| ![Student home screen with upcoming bookings](docs/screenshots/home.png) | ![Bookings table with search and archive](docs/screenshots/bookings.png) |
| Next booking, today's busy times and upcoming bookings | Search, edit, soft delete and restore |

<details>
<summary>Login screen and PDF booking slip</summary>

![Login screen](docs/screenshots/login.png)

![PDF booking slip](docs/screenshots/booking-slip.png)

</details>

## Project requirements

| Requirement | How it is met | Where in the code |
|---|---|---|
| At least 4 database tables | `users`, `rooms`, `equipment`, `bookings` | [hikmahspace_schema.sql](sql/hikmahspace_schema.sql) |
| MVC architecture | Separate `model`, `view` and `controller` packages | [src/com/hikmahspace](src/com/hikmahspace) |
| Graphical user interface | Java Swing, with light and dark mode | [view](src/com/hikmahspace/view) |
| Search | Search-as-you-type on Bookings, Rooms and Equipment | [TablePanel.java](src/com/hikmahspace/view/TablePanel.java) |
| Soft delete | Deleted records are hidden, and can be restored from the archive | [RoomDAO.java](src/com/hikmahspace/model/RoomDAO.java), [BookingDAO.java](src/com/hikmahspace/model/BookingDAO.java), [EquipmentDAO.java](src/com/hikmahspace/model/EquipmentDAO.java) |
| Update / edit | Admins edit bookings, rooms and equipment | [BookingController.java](src/com/hikmahspace/controller/BookingController.java), [RoomController.java](src/com/hikmahspace/controller/RoomController.java), [EquipmentController.java](src/com/hikmahspace/controller/EquipmentController.java) |
| View / display data | Tables, floor map, dashboard charts | [view](src/com/hikmahspace/view) |
| Calculation module | Room utilization % and congestion level | [UtilizationCalculator.java](src/com/hikmahspace/model/UtilizationCalculator.java) |
| Third-party libraries | JFreeChart (charts), OpenPDF (PDF slips and reports), FlatLaf (look and feel) | [lib](lib) |

## Innovative features

- **Interactive floor map:** every bookable room on Levels 2–4 is clickable and coloured by its status for the chosen day and time.
- **Smart Recommender:** ranks free rooms by fewest wasted seats, so small groups do not take large rooms.
- **Conflict recovery:** clicking a booked room suggests the best free alternative on any level.
- **Congestion forecast:** rates each time slot LOW, MODERATE or PEAK and suggests a quieter time.
- **Booking rules checked automatically:** opening hours, the Friday prayer break, the 2-hour limit, group sizes and double bookings.
- **Utilization analytics:** a dashboard, a floor-map heatmap and a monthly PDF report.

## How to run

You need Java 17 or newer, Eclipse and XAMPP. The libraries are already included in `lib/`.

1. **Get the code:** click **Code > Download ZIP** on this page and unzip it.
2. **Start the database:** start **Apache** and **MySQL** in the XAMPP Control Panel.
3. **Import the data:** open http://localhost/phpmyadmin, go to **Import**, choose `sql/hikmahspace_schema.sql` and click **Go**. This creates the `laman_hikmah` database with sample data. If that database already exists, importing resets it.
4. **Open the project:** in Eclipse, choose **File > Import > General > Existing Projects into Workspace** and select the unzipped folder.
5. **Run it:** right-click `src/com/hikmahspace/Main.java` and choose **Run As > Java Application**.

Sign in with one of these demo accounts:

| Role | ID | Password |
|---|---|---|
| Admin | `ADM001` | `admin123` |
| Lecturer | `STF1001` | `lecturer123` |
| Student | `B032310001` | `student123` |
| Postgraduate student | `M032310001` | `student123` |

The app connects to XAMPP's default MySQL login (user `root`, no password). If yours is different, change it in [DBConnection.java](src/com/hikmahspace/util/DBConnection.java).

## Code structure

```
src/com/hikmahspace
├── Main.java      starts the app
├── model          data, database access, rules
├── view           Swing screens
├── controller     links screens to the model
└── util           database connection and PDF generation
sql/               database schema and sample data
lib/               third-party libraries
docs/              design notes and screenshots
```

Good places to start reading: [BookingController.java](src/com/hikmahspace/controller/BookingController.java) for the booking rules, [UtilizationCalculator.java](src/com/hikmahspace/model/UtilizationCalculator.java) for the calculations, and [RoomRecommender.java](src/com/hikmahspace/model/RoomRecommender.java) for the recommender.

## Database

| Table | What it stores | Linked to |
|---|---|---|
| `users` | Students, lecturers and admins | |
| `rooms` | 53 bookable library rooms | |
| `equipment` | Equipment in each room and its condition | `rooms` |
| `bookings` | Who booked which room, and when | `users`, `rooms` |

Every table has an `is_deleted` column for soft delete. The columns, class design and full booking rules are in the [design notes](docs/DESIGN.md).
