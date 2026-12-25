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
as one explicit Hibernate transaction and locks the row with `SELECT ... FOR UPDATE` before it checks
or changes anything. We chose this option because it is the mechanism our model already describes:
sequence diagram SD1 shows `ReservationController` calling `ResourceDAO.lockForUpdate(em, sortedIds)`
and then `updateStatus(em, resourceId, RESERVED)` inside a transaction managed by
`DBConnectionManager`. SD1 describes the full system, which reserves a package of resources for a task.
The prototype updates a single equipment item, so `ResourceController.updateEquipmentStatus(...)` runs
the same locking sequence through the same DAO and transaction methods.

**Where it is implemented.**

| Layer | Class | Role |
|-------|-------|------|
| `server.control` | `CrisisSyncServer` | Receives `UPDATE_RESOURCE` over OCSF+, routes it to `ResourceController`, logs the result, broadcasts on success |
| `server.control` | `ResourceController.updateEquipmentStatus(...)` | Runs the transaction: begin → lock → check → update → commit / rollback |
| `server.dao` | `ResourceDAO.lockForUpdate(...)`, `updateStatus(...)`, `updateStation(...)` | The locking query (JPQL with a `PESSIMISTIC_WRITE` lock, named parameters only) and the changes to the locked entity |
| `server.dao` | `DBConnectionManager` | Opens an `EntityManager` per request; `beginTransaction`, `commit`, `rollback` |

**The SQL that Hibernate sends to MySQL (one transaction per request).**
Recorded in the MySQL general log while item 101 was reserved; only the column lists are shortened.

```sql
-- 1. beginTransaction(em)
SET autocommit=0;

-- 2. lockForUpdate(em, [101]): a second transaction on the same row WAITS here
SELECT r.resource_id, r.resource_type, r.status, ..., e.current_station_id, e.version
FROM Resource r
LEFT JOIN CrewMember c ON r.resource_id = c.resource_id
LEFT JOIN Equipment  e ON r.resource_id = e.resource_id
WHERE r.resource_id IN (101) ORDER BY r.resource_id
FOR UPDATE OF r, c, e;

-- 3. Only if the rule below passes. updateStatus and updateStation change the locked object;
--    Hibernate detects the changes and sends the UPDATEs when commit(em) is called:
UPDATE Resource  SET status = 'RESERVED', ... WHERE resource_id = 101;
UPDATE Equipment SET current_station_id = 2, last_status_update = ..., version = ...
WHERE resource_id = 101;
COMMIT;          -- or ROLLBACK, on conflict or error
```

**The rule.** An item can move to `RESERVED` only if it is still `AVAILABLE` *after* the
transaction holds the row lock. If it is not, the transaction is rolled back and the client
receives a `Response` whose message starts with `CONFLICT`.

**What happens when three clients reserve item 101 at the same time.**
1. OCSF serves each client on its own `ConnectionToClient` thread, and
   `handleMessageFromClient` is not synchronized, so the three requests really run in parallel.
   Each request opens its own `EntityManager`, which takes its own connection from the pool,
   so each one is a separate MySQL transaction.
2. The first transaction to reach `SELECT ... FOR UPDATE` gets the InnoDB row lock on 101.
   The other two block inside `lockForUpdate`.
3. The winner sees `AVAILABLE`, changes the item and commits. The commit releases the lock.
4. The next waiting transaction now gets the lock. A locking read in InnoDB always returns the
   latest committed row, so it sees `RESERVED` (not the stale `AVAILABLE` its client saw on screen),
   rolls back, and returns `CONFLICT`. The third transaction does the same.
5. Result: exactly one update is stored, `version` goes up by 1, and no update is overwritten.

**Winner and losers on screen.**
- The winning client shows a green confirmation:
  `✔ Equipment 101 is now RESERVED at station N`.
- Each losing client shows a **Conflict Alert**:
  *Update rejected - another client changed this item first*, with the server's message.

**Live sync (OCSF+ broadcast).** After a successful commit, `CrisisSyncServer` calls
`broadcastUpdate(UpdateNotification)`, which packs the notification in a push `MessageEnvelope`
(`PushType.DATA_UPDATED`) and calls `sendToAllClients`. Every connected client
receives the notification in `ResourceManagementScreen.onUpdate`, requests the table again
(`GET_RESOURCES`), and redraws it. All three screens therefore show the same state that is stored
in MySQL, without a manual Refresh. Only successful writes are broadcast; a rejected update changes
nothing, so nothing is pushed.

**Audit and concurrency log on the server.** The Server Monitor screen shows every step in real
time, with the client's IP address and host name:

| Log entry | Meaning |
|-----------|---------|
| `REQUEST_RECEIVED` | A request arrived from a client |
| `DB_READ` | `SELECT ... FROM Resource` for a client, with the number of rows |
| `LOCK_WON + DB_WRITE` | This client got the row lock; the `UPDATE` was committed |
| `BLOCKED (CONFLICT)` | This client waited for the lock, then was rejected; the transaction was rolled back |
| `BROADCAST` | `sendToAllClients` was sent to all connected clients |

**Why not optimistic locking.** Optimistic locking with `WHERE version = ?` would also prevent
the race, and the `version` column is kept up to date (it goes up by 1 on every update),
so the table supports both options. We kept the pessimistic option because it matches SD1, and
because the full system must reserve a *package* of several resources as one all-or-nothing
operation (FR-02). Locking all rows of the package in ascending id order (`ORDER BY resource_id`)
lets the server check them all before it changes any of them, and the fixed lock order prevents
deadlocks between two packages that share resources.

**Scope and limits.** The availability check protects the reservation (`AVAILABLE → RESERVED`),
which is the case the assignment requires. Other changes, such as `RESERVED → AVAILABLE` or a move
to `OUT_OF_SERVICE`, still run under the row lock, so two such writes never interleave. However,
they are not compared with what the client saw, so the last one wins.

## 5. Client-Server Communication (braude-ocsf-plus)

The project uses the course framework `braude-ocsf-plus` as a separate Maven module. Its classes
are external reuse and are not edited; our classes extend them.

| Class | Extends | What it adds |
|-------|---------|--------------|
| `CrisisSyncServer` | `EnhancedServer` | Registers one handler per `RequestType`, logs every supported request, converts the `Response` to an envelope status |
| `CrisisSyncClient` | `EnhancedClient` | Sends requests without blocking the screen and notifies the screens through `UpdateListener` |

**Messages.** Every message travels inside a `MessageEnvelope`; our own `Request`, `Response` and
`UpdateNotification` objects are its payload.

| Direction | Envelope | Payload |
|-----------|----------|---------|
| Client → server | Action = the `RequestType`, with a new correlation id | `Request` |
| Server → client, success | Status `OK`, the same correlation id | `Response` |
| Server → client, rejected | Status `CONFLICT` or `ERROR`, the same correlation id | none, only the error message |
| Server → all clients | Push, action `PushType.DATA_UPDATED`, no correlation id | `UpdateNotification` |

**Adding a request type.** One new handler is registered in the `CrisisSyncServer` constructor.
There is no central `switch`. `EnhancedServer` answers a type without a handler with `ERROR`.

**Errors.** `EnhancedServer` catches an exception thrown by a handler and answers `ERROR`, so one
malformed request does not disconnect the client. If the connection is lost while a client waits
for an answer, the client shows an error message instead of waiting forever.

## 6. Data Access (Hibernate ORM)

- **Where.** Only the server contains Hibernate and the MySQL driver. The entity classes in
  `common.entity` carry the mapping annotations of `jakarta.persistence`; the client has these
  annotations, but no Hibernate, no JDBC driver and no database credentials.
- **Mapping.** `Resource` is mapped with `JOINED` inheritance: the common fields are in the table
  `Resource`, and the rest are in `CrewMember` and `Equipment`, which share its primary key.
  `Location` is embedded as columns of the owning row. Enums are stored by name.
- **Schema.** The tables are created only by `sql/crisissync_schema.sql`. At startup Hibernate
  compares them with the entity classes and the server does not start if they do not match.
- **Current scope.** The resource classes are mapped. Users, events, tasks, assignments, the audit
  log and reports have tables in the schema, but their entity classes and DAOs are not written yet.
- **Audit log.** The table `AuditLogEntry` has a nullable `event_id`, so the timeline of one event
  can be read directly. It is empty for actions outside an event, such as maintenance.
- **Reports.** The tables `Report` and `ReportEntry` store every kind of report as generic rows
  (category type, category, value), so a new report type needs no change in the database.
