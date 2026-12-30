# CrisisSync – Architecture (Group 13)

## 1. Team and Responsibilities
| Name | Role | Area of responsibility |
|------|------|------------------------|
| Lior Shor | Team Lead | Activity diagrams, final model synchronization, prototype infrastructure (Maven modules, OCSF, JAR packaging, SQL script) |
| Guy Gabi Kikozashvili | Team Member | ECB Class Diagram, Package Diagram, OCSF request routing and broadcast |
| Amir Kosover | Team Member | Diagram exports and model verification, server concurrency (ResourceDAO, ResourceController), JavaFX resource management screen |
| Osher Amsalem | Team Member | Sequence diagrams, SLA activity diagram, 4-station testing, sprint documentation |
## 2. UML Model
### 2.1 Activity Diagrams
![AD1 – Reserve Resource Package](diagrams/Photos/AD1_Reserve_Resource_Package.png)
![AD2 – SLA Report](diagrams/Photos/AD2_SLA_Report.png)

### 2.2 ECB Class Diagram
![ECB Class Diagram](diagrams/Photos/ECB%20Class%20Diagram.png)

### 2.3 Sequence Diagrams
![SD1 – Reserve Resource Package](diagrams/Photos/SD1_Reserve_Resource_Package.png)
![SD2 – SLA Report](diagrams/Photos/SD2_SLA_Report.png)

### 2.4 Package Diagram
![Package Diagram](diagrams/Photos/Package%20Diagram.png)

## 3. Design Pattern – Strategy

**Where it is implemented.** `ReservationController` (the *Context*) holds a reference to the
abstract class `AllocationStrategy` (the *Strategy*), which declares a single operation:
`selectBest(requirement, eventLocation, candidates): Resource`.
`NearestLocationStrategy` is the *Concrete Strategy*: it returns the available resource that is
closest to the event location (`Location.distanceTo()`).
When the Dispatcher requests automatic allocation, `ReservationController.autoAllocate(taskId,
criterion, dispatcherId)` calls `getStrategy(criterion)`, which returns the strategy that matches
the `AllocationCriterion` the Dispatcher selected, and then asks it to choose a resource for each
`ResourceRequirement` of the task's package.

**Which requirement it serves.** FR-04 (automatic allocation of a resource package by a selected
criterion) and the project story's demand that *new allocation criteria can be added in the
future*. Adding a criterion means adding one new subclass of `AllocationStrategy` and one new
value to the `AllocationCriterion` enum; `ReservationController`, the reservation transaction and
the client screens do not change (Open/Closed principle).

**Why not a conditional.** Without the pattern, `autoAllocate()` would contain a growing
`switch` on the criterion, and every new criterion would change and re-test the most critical
class in the server (the one that runs the reservation transaction).

## 4. Race Condition Prevention

**Option implemented: pessimistic locking (Option B).** The server runs every equipment update
as one explicit JDBC transaction and locks the row with `SELECT ... FOR UPDATE` before it checks
or changes anything. We chose this option because it is the mechanism our model already describes:
sequence diagram SD1 shows `ReservationController` calling `ResourceDAO.lockForUpdate(conn, sortedIds)`
and then `updateStatus(conn, resourceId, RESERVED)` inside a transaction managed by
`DBConnectionManager`. SD1 describes the full system, which reserves a package of resources for a task.
The prototype updates a single equipment item, so `ResourceController.updateEquipmentStatus(...)` runs
the same locking sequence through the same DAO and transaction methods.

**Where it is implemented.**

| Layer | Class | Role |
|-------|-------|------|
| `server.control` | `CrisisSyncServer` | Receives `UPDATE_RESOURCE` over OCSF, routes it to `ResourceController`, logs the result, broadcasts on success |
| `server.control` | `ResourceController.updateEquipmentStatus(...)` | Runs the transaction: begin → lock → check → update → commit / rollback |
| `server.dao` | `ResourceDAO.lockForUpdate(...)`, `updateStatus(...)`, `updateStation(...)` | The SQL, always through `PreparedStatement` |
| `server.dao` | `DBConnectionManager` | `beginTransaction` (`setAutoCommit(false)`), `commit`, `rollback` |

**The exact SQL (one transaction per request).**

```sql
-- 1. conn.setAutoCommit(false)
-- 2. Lock the row; a second transaction on the same row WAITS here
SELECT equipment_id, equipment_type, status, current_station_id,
       engine_hours, last_status_update, version
FROM Equipment WHERE equipment_id IN (?) ORDER BY equipment_id FOR UPDATE;

-- 3. Only if the rule below passes:
UPDATE Equipment SET status = ?, last_status_update = NOW(), version = version + 1
WHERE equipment_id = ?;
UPDATE Equipment SET current_station_id = ? WHERE equipment_id = ?;

-- 4. conn.commit()   (or conn.rollback() on conflict or error)
```

**The rule.** An item can move to `RESERVED` only if it is still `AVAILABLE` *after* the
transaction holds the row lock. If it is not, the transaction is rolled back and the client
receives a `Response` whose message starts with `CONFLICT`.

**What happens when three clients reserve item 101 at the same time.**
1. OCSF serves each client on its own `ConnectionToClient` thread, and
   `handleMessageFromClient` is not synchronized, so the three requests really run in parallel.
   Each request opens its own JDBC connection, so each one is a separate MySQL transaction.
2. The first transaction to reach `SELECT ... FOR UPDATE` gets the InnoDB row lock on 101.
   The other two block inside `lockForUpdate`.
3. The winner sees `AVAILABLE`, runs both `UPDATE`s and commits. The commit releases the lock.
4. The next waiting transaction now gets the lock. A locking read in InnoDB always returns the
   latest committed row, so it sees `RESERVED` (not the stale `AVAILABLE` its client saw on screen),
   rolls back, and returns `CONFLICT`. The third transaction does the same.
5. Result: exactly one update is stored, `version` goes from 1 to 2, and no update is overwritten.

**Winner and losers on screen.**
- The winning client shows a green confirmation:
  `✔ Equipment 101 is now RESERVED at station N`.
- Each losing client shows a **Conflict Alert**:
  *Update rejected - another client changed this item first*, with the server's message.

**Live sync (OCSF broadcast).** After a successful commit, `CrisisSyncServer` calls
`broadcastUpdate(UpdateNotification)`, which uses `sendToAllClients`. Every connected client
receives the notification in `ResourceManagementScreen.onUpdate`, requests the table again
(`GET_RESOURCES`), and redraws it. All three screens therefore show the same state that is stored
in MySQL, without a manual Refresh. Only successful writes are broadcast; a rejected update changes
nothing, so nothing is pushed.

**Audit and concurrency log on the server.** The Server Monitor screen shows every step in real
time, with the client's IP address and host name:

| Log entry | Meaning |
|-----------|---------|
| `REQUEST_RECEIVED` | A request arrived from a client |
| `DB_READ` | `SELECT ... FROM Equipment` for a client, with the number of rows |
| `LOCK_WON + DB_WRITE` | This client got the row lock; the `UPDATE` was committed |
| `BLOCKED (CONFLICT)` | This client waited for the lock, then was rejected; the transaction was rolled back |
| `BROADCAST` | `sendToAllClients` was sent to all connected clients |

**Why not optimistic locking.** Optimistic locking with `WHERE version = ?` would also prevent
the race, and the `version` column is kept up to date (`version = version + 1` on every update),
so the table supports both options. We kept the pessimistic option because it matches SD1, and
because the full system must reserve a *package* of several resources as one all-or-nothing
operation (FR-02). Locking all rows of the package in ascending id order (`ORDER BY equipment_id`)
lets the server check them all before it changes any of them, and the fixed lock order prevents
deadlocks between two packages that share resources.

**Scope and limits.** The availability check protects the reservation (`AVAILABLE → RESERVED`),
which is the case the assignment requires. Other changes, such as `RESERVED → AVAILABLE` or a move
to `OUT_OF_SERVICE`, still run under the row lock, so two such writes never interleave. However,
they are not compared with what the client saw, so the last one wins.