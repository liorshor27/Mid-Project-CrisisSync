-- =====================================================================
-- CrisisSync - Full System Database (Group 13)
-- Creates the schema crisissync and all of its tables (MySQL 8.0.16 or later).
-- Run this script in MySQL Workbench on the SERVER computer.
--
-- WARNING: running it again DELETES all the data in the schema crisissync.
-- The prototype schema crisissync_proto is not touched.
--
-- Closed lists are ENUM columns whose values are the names of the Java enums.
-- =====================================================================

CREATE DATABASE IF NOT EXISTS crisissync CHARACTER SET utf8mb4;
USE crisissync;

-- Child tables are dropped before the tables they reference
DROP TABLE IF EXISTS ReportEntry;
DROP TABLE IF EXISTS Report;
DROP TABLE IF EXISTS AuditLogEntry;
DROP TABLE IF EXISTS SettlementRecord;
DROP TABLE IF EXISTS Assignment;
DROP TABLE IF EXISTS ResourceRequirement;
DROP TABLE IF EXISTS ResourcePackage;
DROP TABLE IF EXISTS TaskDependency;
DROP TABLE IF EXISTS Task;
DROP TABLE IF EXISTS EmergencyEvent;
DROP TABLE IF EXISTS Equipment;
DROP TABLE IF EXISTS CrewMember;
DROP TABLE IF EXISTS Resource;
DROP TABLE IF EXISTS User;

-- ---------------------------------------------------------------------
-- 1. Users and permissions
-- ---------------------------------------------------------------------

CREATE TABLE User (
                      user_id               INT AUTO_INCREMENT PRIMARY KEY,
                      username              VARCHAR(50)  NOT NULL UNIQUE,
                      password_hash         CHAR(60)     NOT NULL,            -- bcrypt hash, never plain text
                      full_name             VARCHAR(100) NOT NULL,
                      role                  ENUM('SYSTEM_ADMINISTRATOR', 'LOGISTICS_OFFICER', 'DISPATCHER',
                               'FIELD_COMMANDER', 'FIELD_CREW_MEMBER') NOT NULL,
                      failed_login_attempts INT          NOT NULL DEFAULT 0,
                      locked_until          DATETIME     NULL                 -- NULL = the account is not locked
);

-- ---------------------------------------------------------------------
-- 2. Resource pool
--    Resource holds what crew members and equipment have in common.
--    CrewMember and Equipment extend it and share its primary key.
-- ---------------------------------------------------------------------

CREATE TABLE Resource (
                          resource_id   INT AUTO_INCREMENT PRIMARY KEY,
                          resource_type ENUM('CREW_MEMBER', 'EQUIPMENT') NOT NULL,
                          status        ENUM('AVAILABLE', 'RESERVED', 'UNAVAILABLE', 'OUT_OF_SERVICE')
                  NOT NULL DEFAULT 'AVAILABLE',
                          latitude      DECIMAL(9, 6) NOT NULL,                   -- current location
                          longitude     DECIMAL(9, 6) NOT NULL,
                          address       VARCHAR(200)  NULL,
    -- UNAVAILABLE is only for crew members, OUT_OF_SERVICE is only for equipment
                          CONSTRAINT chk_resource_status CHECK (
                              (resource_type = 'CREW_MEMBER' AND status <> 'OUT_OF_SERVICE') OR
                              (resource_type = 'EQUIPMENT'   AND status <> 'UNAVAILABLE')),
                          INDEX idx_resource_status (status)
);

CREATE TABLE CrewMember (
                            resource_id INT PRIMARY KEY,
                            name        VARCHAR(100) NOT NULL,
                            crew_role   ENUM('PARAMEDIC', 'HEAVY_EQUIPMENT_OPERATOR', 'FIREFIGHTER',
                     'HAZMAT_SPECIALIST', 'RESCUER', 'FIELD_COMMANDER') NOT NULL,
                            user_id     INT NULL UNIQUE,                            -- the login account of this crew member
                            CONSTRAINT fk_crew_resource FOREIGN KEY (resource_id) REFERENCES Resource (resource_id),
                            CONSTRAINT fk_crew_user     FOREIGN KEY (user_id)     REFERENCES User (user_id)
);

CREATE TABLE Equipment (
                           resource_id        INT PRIMARY KEY,
                           equipment_type     ENUM('AMBULANCE', 'FIRE_TRUCK', 'BULLDOZER',
                            'DECONTAMINATION_TENT', 'GENERATOR') NOT NULL,
                           current_station_id INT      NOT NULL,
                           engine_hours       INT      NOT NULL DEFAULT 0,
                           last_status_update DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                           version            INT      NOT NULL DEFAULT 1,         -- update counter
                           CONSTRAINT fk_equipment_resource FOREIGN KEY (resource_id) REFERENCES Resource (resource_id),
                           CONSTRAINT chk_equipment_station CHECK (current_station_id > 0),
                           CONSTRAINT chk_equipment_hours   CHECK (engine_hours >= 0)
);

-- ---------------------------------------------------------------------
-- 3. Events and task trees
-- ---------------------------------------------------------------------

CREATE TABLE EmergencyEvent (
                                event_id     INT AUTO_INCREMENT PRIMARY KEY,
                                name         VARCHAR(100) NOT NULL,
                                type         ENUM('BUILDING_COLLAPSE', 'FIRE', 'ROAD_ACCIDENT',
                      'HAZMAT_LEAK', 'NATURAL_DISASTER') NOT NULL,
                                latitude     DECIMAL(9, 6) NOT NULL,
                                longitude    DECIMAL(9, 6) NOT NULL,
                                address      VARCHAR(200)  NULL,
                                status       ENUM('OPEN', 'CLOSED', 'CANCELLED') NOT NULL DEFAULT 'OPEN',
                                opened_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                cancelled_at DATETIME NULL,
                                closed_at    DATETIME NULL,
    -- The closing / cancelling time exists exactly when the event is closed / cancelled
                                CONSTRAINT chk_event_times CHECK (
                                    (status = 'OPEN'      AND closed_at IS NULL     AND cancelled_at IS NULL) OR
                                    (status = 'CLOSED'    AND closed_at IS NOT NULL AND cancelled_at IS NULL) OR
                                    (status = 'CANCELLED' AND closed_at IS NULL     AND cancelled_at IS NOT NULL)),
                                INDEX idx_event_opened (opened_at),
                                INDEX idx_event_closed (closed_at)
);

CREATE TABLE Task (
                      task_id                    INT AUTO_INCREMENT PRIMARY KEY,
                      event_id                   INT          NOT NULL,
                      name                       VARCHAR(100) NOT NULL,
                      estimated_duration_minutes INT          NOT NULL,
                      status                     ENUM('BLOCKED', 'READY', 'ACTIVE', 'COMPLETED', 'CANCELLED') NOT NULL,
                      activated_at               DATETIME     NULL,
                      completed_at               DATETIME     NULL,
                      CONSTRAINT fk_task_event     FOREIGN KEY (event_id) REFERENCES EmergencyEvent (event_id),
                      CONSTRAINT chk_task_duration CHECK (estimated_duration_minutes > 0)
);

-- One row = "task_id can start only after prerequisite_id is completed".
-- Longer cycles (A -> B -> A) are checked by the server before the insert.
CREATE TABLE TaskDependency (
                                task_id         INT NOT NULL,
                                prerequisite_id INT NOT NULL,
                                PRIMARY KEY (task_id, prerequisite_id),
                                CONSTRAINT fk_dependency_task         FOREIGN KEY (task_id)         REFERENCES Task (task_id),
                                CONSTRAINT fk_dependency_prerequisite FOREIGN KEY (prerequisite_id) REFERENCES Task (task_id),
                                CONSTRAINT chk_dependency_not_self    CHECK (task_id <> prerequisite_id)
);

-- ---------------------------------------------------------------------
-- 4. Resource packages and reservations
-- ---------------------------------------------------------------------

CREATE TABLE ResourcePackage (
                                 package_id INT AUTO_INCREMENT PRIMARY KEY,
                                 task_id    INT NOT NULL UNIQUE,                         -- exactly one package per task
                                 CONSTRAINT fk_package_task FOREIGN KEY (task_id) REFERENCES Task (task_id)
);

-- One row = one required resource: a crew role OR an equipment type.
CREATE TABLE ResourceRequirement (
                                     requirement_id          INT AUTO_INCREMENT PRIMARY KEY,
                                     package_id              INT NOT NULL,
                                     required_crew_role      ENUM('PARAMEDIC', 'HEAVY_EQUIPMENT_OPERATOR', 'FIREFIGHTER',
                                 'HAZMAT_SPECIALIST', 'RESCUER', 'FIELD_COMMANDER') NULL,
                                     required_equipment_type ENUM('AMBULANCE', 'FIRE_TRUCK', 'BULLDOZER',
                                 'DECONTAMINATION_TENT', 'GENERATOR') NULL,
                                     waived                  BOOLEAN NOT NULL DEFAULT FALSE, -- the Dispatcher confirmed it is no longer needed
                                     CONSTRAINT fk_requirement_package FOREIGN KEY (package_id) REFERENCES ResourcePackage (package_id),
                                     CONSTRAINT chk_requirement_one_kind CHECK (
                                         (required_crew_role IS NULL) <> (required_equipment_type IS NULL)),
    -- No second Field Commander in a package (NULL values are not compared by UNIQUE)
                                     UNIQUE INDEX uq_one_commander_per_package
                                         ((CASE WHEN required_crew_role = 'FIELD_COMMANDER' THEN package_id END))
);

-- One row = one reservation of a resource. end_time IS NULL = still reserved.
CREATE TABLE Assignment (
                            assignment_id  INT AUTO_INCREMENT PRIMARY KEY,
                            requirement_id INT      NOT NULL,
                            resource_id    INT      NOT NULL,
                            reserved_by    INT      NOT NULL,                       -- the Dispatcher
                            start_time     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                            end_time       DATETIME NULL,
                            CONSTRAINT fk_assignment_requirement FOREIGN KEY (requirement_id) REFERENCES ResourceRequirement (requirement_id),
                            CONSTRAINT fk_assignment_resource    FOREIGN KEY (resource_id)    REFERENCES Resource (resource_id),
                            CONSTRAINT fk_assignment_user        FOREIGN KEY (reserved_by)    REFERENCES User (user_id),
                            CONSTRAINT chk_assignment_times      CHECK (end_time IS NULL OR end_time >= start_time),
    -- A resource is reserved for at most one task at any moment
                            UNIQUE INDEX uq_one_open_assignment_per_resource
                                ((CASE WHEN end_time IS NULL THEN resource_id END)),
    -- A requirement is filled by at most one resource at any moment
                            UNIQUE INDEX uq_one_open_assignment_per_requirement
                                ((CASE WHEN end_time IS NULL THEN requirement_id END))
);

-- ---------------------------------------------------------------------
-- 5. Settlement
-- ---------------------------------------------------------------------

-- One row = one answer of the external settlement system (approval or rejection).
CREATE TABLE SettlementRecord (
                                  settlement_id     INT AUTO_INCREMENT PRIMARY KEY,
                                  event_id          INT            NOT NULL,
                                  personnel_hours   DECIMAL(10, 2) NOT NULL,
                                  engine_hours      DECIMAL(10, 2) NOT NULL,
                                  consumables_cost  DECIMAL(12, 2) NOT NULL,
                                  approved          BOOLEAN        NOT NULL,
                                  transaction_token VARCHAR(100)   NULL UNIQUE,
                                  responded_at      DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                  CONSTRAINT fk_settlement_event  FOREIGN KEY (event_id) REFERENCES EmergencyEvent (event_id),
                                  CONSTRAINT chk_settlement_token CHECK (approved = FALSE OR transaction_token IS NOT NULL),
                                  CONSTRAINT chk_settlement_costs CHECK (
                                      personnel_hours >= 0 AND engine_hours >= 0 AND consumables_cost >= 0)
);

-- ---------------------------------------------------------------------
-- 6. Audit log
-- ---------------------------------------------------------------------

CREATE TABLE AuditLogEntry (
                               entry_id    INT AUTO_INCREMENT PRIMARY KEY,
                               timestamp   DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
                               user_id     INT          NOT NULL,                      -- who performed the action
                               event_id    INT          NULL,                          -- NULL = not part of an event (e.g. maintenance)
                               action      VARCHAR(50)  NOT NULL,
                               target_type VARCHAR(30)  NOT NULL,                      -- e.g. TASK, RESOURCE, EVENT
                               target_id   INT          NOT NULL,
                               details     VARCHAR(500) NULL,
                               CONSTRAINT fk_audit_user  FOREIGN KEY (user_id)  REFERENCES User (user_id),
                               CONSTRAINT fk_audit_event FOREIGN KEY (event_id) REFERENCES EmergencyEvent (event_id),
                               INDEX idx_audit_timeline (event_id, timestamp)
);

-- ---------------------------------------------------------------------
-- 7. Reports
--    type is VARCHAR and the results are generic rows, so a new kind of
--    report needs no change in the database.
-- ---------------------------------------------------------------------

CREATE TABLE Report (
                        report_id    INT AUTO_INCREMENT PRIMARY KEY,
                        type         VARCHAR(30) NOT NULL,                      -- SLA, UTILIZATION
                        report_month DATE        NOT NULL,                      -- first day of the month
                        generated_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        CONSTRAINT uq_report_type_month UNIQUE (type, report_month),
                        CONSTRAINT chk_report_month     CHECK (DAYOFMONTH(report_month) = 1)
);

-- Examples: (SLA report,         EVENT_TYPE,     FIRE,      180.00)  average minutes
--           (UTILIZATION report, EQUIPMENT_TYPE, BULLDOZER,  42.50)  percent
--           (UTILIZATION report, CREW_ROLE,      PARAMEDIC,  61.00)  percent
CREATE TABLE ReportEntry (
                             report_id      INT            NOT NULL,
                             category_type  VARCHAR(30)    NOT NULL,
                             category       VARCHAR(40)    NOT NULL,
                             measured_value DECIMAL(12, 2) NOT NULL,
                             PRIMARY KEY (report_id, category_type, category),
                             CONSTRAINT fk_entry_report FOREIGN KEY (report_id) REFERENCES Report (report_id)
);

-- Check: 14 tables
SHOW TABLES;
