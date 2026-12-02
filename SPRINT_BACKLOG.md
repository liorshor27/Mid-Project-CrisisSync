# CrisisSync – Sprint Backlog (Group 13)

**Course:** 61756 Engineering Methods for Software Systems Development, Braude College
**Group:** 13
**Repository:** https://github.com/liorshor27/Mid-Project-CrisisSync

| Full name | College email |
|-----------|----|---------------|
| Lior Shor | `lior.shor@e.braude.ac.il` |
| Guy Gabi Kikozashvili | `guy.gabi.Kikozashvil@e.braude.ac.il` |
| Amir Kosover | `amir.kosover@e.braude.ac.il` |
| Osher Amsalem | `osher.amsalem@e.braude.ac.il` |

---

## 1. Roles and Areas of Responsibility

| Scrum role | Team member |
|------------|-------------|
| Product Owner | `Osher Amsalem` |
| Scrum Master | `Lior Shor` |

| Team member | Area of responsibility |
|-------------|------------------------|
| Lior Shor | Architecture and UML model (Activity diagrams, model synchronization), prototype infrastructure (Maven modules, OCSF, JAR packaging, SQL script) |
| Guy Gabi Kikozashvili | ECB Class Diagram and Package Diagram, OCSF communication and broadcast (request routing, `sendToAllClients`) |
| Amir Kosover | Server, database and concurrency (`ResourceDAO`, `ResourceController`, pessimistic locking), JavaFX resource management screen, diagram exports and verification |
| Osher Amsalem | Sequence Diagrams, SLA activity diagram, 4-station testing and sprint documentation |

---

## 2. Product Backlog

Derived from the use cases and requirements of Assignment 1 (`REQUIREMENTS.md`).
Priority: **H** = needed for Assignment 2, **M** = core of the final system (Assignment 3), **L** = after the core works.

| ID | Item | Source | Priority | Estimate (h) | Sprint |
|----|------|--------|----------|--------------|--------|
| PB-01 | Activity diagrams: AD1 reserve resource package, AD2 SLA report | UC-01, UC-03, UC-04–06 | H | 10 | 1 |
| PB-02 | Package diagram and layered ECB architecture | Assignment 2, Part A.4 | H | 5 | 1 |
| PB-03 | ECB Class Diagram with OCSF, JavaFX, JDBC layers | Assignment 2, Part A.2 | H | 14 | 2 |
| PB-04 | Strategy design pattern for automatic allocation | FR-04 | H | 3 | 2 |
| PB-05 | Sequence diagrams: SD1 reservation with Race Condition, SD2 SLA report | UC-01, UC-03, UC-04, UC-05 | H | 10 | 2 |
| PB-06 | Prototype database: schema `crisissync_proto`, table `Equipment` with `version` | Assignment 2, Part B.2 | H | 2 | 3 |
| PB-07 | Prototype infrastructure: two separate JARs, login screen with server IP and port, DB access only through the server DAO | Assignment 2, Part B.1 | H | 8 | 3 |
| PB-08 | Concurrency control for equipment reservation (exactly one client wins) | FR-12, NFR-11 | H | 8 | 3 |
| PB-09 | Live sync between clients with OCSF broadcast | NFR-03 | H | 5 | 3 |
| PB-10 | JavaFX client: live equipment table, update form, success and conflict feedback | Assignment 2, Part B.3 | H | 8 | 4 |
| PB-11 | Server monitor: connected clients and concurrency log | Assignment 2, Part B.3 | H | 4 | 4 |
| PB-12 | 4-station test (connect/disconnect, read, write, Race Condition) | Assignment 2, Part B.4 | H | 4 | 4 |
| PB-13 | Documentation: `ARCHITECTURE.md`, `SPRINT_BACKLOG.md`, submission package | Assignment 2, Part C | H | 6 | 4 |
| PB-14 | Full database schema (users, events, tasks, resources, assignments, audit log, reports) | All UCs | M | 8 | 5 |
| PB-15 | Log in, session timeout and account lockout, bcrypt passwords | UC-07, NFR-04, NFR-10 | M | 8 | 5 |
| PB-16 | Manual reservation of a resource package, all-or-nothing, only for a Ready task | UC-01, FR-01–FR-03, FR-12 | M | 12 | 5 |
| PB-17 | Automatic allocation by criterion with up to 2 fallback attempts | UC-02, FR-04, FR-13 | M | 10 | 5 |
| PB-18 | Report task completion, release resources, promote dependent tasks | UC-03, FR-05, FR-06, FR-14 | M | 10 | 5 |
| PB-19 | Audit log of reservations, status changes and task transitions | FR-07 | M | 5 | 5 |
| PB-20 | Equipment malfunction and replacement resource | UC-31, UC-23, FR-15 | M | 8 | – |
| PB-21 | Monthly and on-demand SLA reports, read-only, Administrator only | UC-04–UC-06, FR-08–FR-11, NFR-06–NFR-09 | M | 12 | – |
| PB-22 | Reliability: confirmed operations survive a server crash, clients reconnect within 10 s | NFR-01, NFR-07 | L | 8 | – |
| PB-23 | Performance and usability checks with 10 client stations | NFR-02, NFR-03, NFR-05 | L | 6 | – |

---

## 3. Sprint Backlog

Status at the end of each sprint: **Done** or **Carried over** (to the next sprint).

### Sprint 1 · 20.11 – 26.11
**Sprint Goal:** Model the two business processes as Activity diagrams and define the ECB layered architecture.

| Task | PB | Owner | Estimate (h) | Status |
|------|----|-------|--------------|--------|
| AD1 – Reserve resource package, with swimlanes for actors and controllers | PB-01 | Lior Shor | 5 | Done |
| AD2 – Generate and view SLA report (PlantUML draft) | PB-01 | Osher Amsalem | 4 | Done |
| Set up the Assignment 2 Visual Paradigm project and the `diagrams/` folder | PB-01 | Lior Shor | 1 | Done |
| First UML draft of the ECB layers | PB-02 | Guy Gabi Kikozashvili | 3 | Done |
| Package diagram | PB-02 | Guy Gabi Kikozashvili | 3 | Carried over |

### Sprint 2 · 27.11 – 03.12
**Sprint Goal:** Complete the ECB Class Diagram with a design pattern, and the Sequence diagrams that match it.

| Task | PB | Owner | Estimate (h) | Status |
|------|----|-------|--------------|--------|
| Package diagram (carried over from Sprint 1) | PB-02 | Guy Gabi Kikozashvili | 3 | Done |
| AD2 review fixes: guards, scheduler authorization, fork branches | PB-01 | Lior Shor | 2 | Done |
| ECB Class Diagram (PlantUML source and VP model) | PB-03 | Lior Shor, Guy Gabi Kikozashvili | 10 | Done |
| Class diagram review fixes: response path to screens, controller–DAO links | PB-03 | Lior Shor | 3 | Done |
| Strategy pattern (`AllocationStrategy`, `NearestLocationStrategy`) and its note | PB-04 | Lior Shor | 3 | Done |
| SD1 and SD2 sequence diagrams in the VP project | PB-05 | Osher Amsalem, Lior Shor | 10 | Done |
| PNG exports of all diagrams and verification against the project story | PB-03, PB-05 | Amir Kosover | 4 | Done |
| `ARCHITECTURE.md` sections 1–3 | PB-13 | Amir Kosover | 2 | Done |
| `.gitignore` for IDE and build files | PB-13 | Lior Shor | 0.5 | Done |

### Sprint 3 · 04.12 – 10.12
**Sprint Goal:** A working server connected to MySQL, with OCSF communication and Race Condition prevention.

Most of this sprint was pulled forward and finished on 02.12.

| Task | PB | Owner | Estimate (h) | Status |
|------|----|-------|--------------|--------|
| SQL script `sql/crisissync_proto.sql` (schema, table `Equipment`, sample data) | PB-06 | Lior Shor | 1 | Done |
| Maven multi-module project, OCSF core classes, two runnable JARs | PB-07 | Lior Shor | 4 | Done |
| Client login screen with server IP and port; server monitor with MySQL settings | PB-07 | Lior Shor | 3 | Done |
| `GET_RESOURCES` request type and class diagram update | PB-08 | Guy Gabi Kikozashvili | 1 | Done |
| `ResourceDAO` and `ResourceController` with pessimistic locking (`SELECT ... FOR UPDATE`) | PB-08 | Amir Kosover | 6 | Done |
| Request routing in `CrisisSyncServer` and broadcast with `sendToAllClients` | PB-09 | Guy Gabi Kikozashvili | 4 | Done |
| `ARCHITECTURE.md` section 4 – Race Condition prevention | PB-13 | Lior Shor | 2 | Done |
### Sprint 4 · 11.12 – 17.12
**Sprint Goal:** Live JavaFX client and server monitor, a successful 4-station test, and the Assignment 2 submission.

| Task | PB | Owner | Estimate (h) | Status |
|------|----|-------|--------------|--------|
| `ResourceManagementScreen`: live table, status and station update, conflict alert | PB-10 | Amir Kosover | 6 | Done |
| Server monitor: client list with CONNECTED / DISCONNECTED, concurrency log | PB-11 | Lior Shor | 2 | Done |
| Update the class diagram in the VP model and re-export the PNG | PB-03 | Osher Amsalem | 2 | Done |
| 4-station test: connect/disconnect, READ, WRITE with live sync, Race Condition on item 101 | PB-12 | Osher Amsalem (all members) | 3 | Done |
| `SPRINT_BACKLOG.md` | PB-13 | Osher Amsalem | 3 | `<Done / Carried over>` |
| Build the final JARs and the `G13_Assignment2.zip` package | PB-13 | `<name>` | 1 | `<Done / Carried over>` |
| Defense preparation: every member explains and changes their own code live | PB-12 | All members | 4 | `<Done / Carried over>` |

### Sprint 5 · Assignment 3 (dates to be set)
**Sprint Goal:** Replace the prototype table with the full data model and deliver log in, manual reservation and task completion.

| Task | PB | Owner | Estimate (h) | Status |
|------|----|-------|--------------|--------|
| Full database schema and DAO classes | PB-14 | `<name>` | 8 | Planned |
| Log in with session timeout and lockout | PB-15 | `<name>` | 8 | Planned |
| Manual reservation of a resource package (all-or-nothing) | PB-16 | `<name>` | 12 | Planned |
| Automatic allocation with the Strategy pattern | PB-17 | `<name>` | 10 | Planned |
| Report task completion and promote dependent tasks | PB-18 | `<name>` | 10 | Planned |
| Audit log | PB-19 | `<name>` | 5 | Planned |
