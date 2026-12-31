# CrisisSync client UI (JavaFX)

The approved prototype, written in JavaFX: sign-in and the screens of all five roles.

## Running
Needs the same JDK as the project: BellSoft Liberica **Full** JDK 25 (JavaFX is included in it).

- IntelliJ: open this folder as a Maven project and run `client.boundary.ClientApp`.
- Or from a terminal: `java -jar CrisisSync_UI.jar` (after `mvn package` the file is in `target`).

Press Connect (any valid IP address and port), then sign in. The password of every sample user is `demo1234`.

| User name | Role |
|---|---|
| dispatcher, dispatcher2 | Dispatcher |
| commander | Field Commander |
| crew, crew2 | Field Crew Member |
| logistics | Logistics Officer |
| admin | System Administrator |

A second, purple window opens for demonstrations. It opens more client windows on the same data and creates
situations such as a reservation conflict, a rejected settlement or a lost connection. It is not part of the system.

## Structure
| Package | Content |
|---|---|
| `client.boundary` | The screens. Names follow the class diagram: `ClientApp`, `LoginScreen`, `DispatcherScreen`, `EventStatusScreen`, `ResourceManagementScreen`, `CrewMemberScreen`, `AdminScreen`, `ReportScreen` |
| `client.control` | `CrisisSyncService`: everything the screens ask from the server, as one interface |
| `client.model` | The data that the screens show |
| `client.demo` | Sample data in memory. It implements `CrisisSyncService` and is lost when the program closes |

Colours, text sizes and styles are in one file: `src/main/resources/client/crisissync.css`.

## Window sizes
The screens rearrange themselves by the size of the window, from 480 x 420 up to large monitors: `WrapRow` moves fields
and cards to the next row, `MainAndSide` moves the details below the table or the task tree, and `ClientWindow` fits the
first window to the screen and enlarges the text a little in very large windows.

## Connecting to the real server
The current server supports only reading and updating resources, so this module works with sample data.
When the server supports the other operations: write a class that implements `CrisisSyncService` with OCSF,
create it in `ClientApp` instead of `DemoService`, and delete the `client.demo` package.

This module is separate, so the existing client keeps working. At that stage the screens move into
`crisissync-client`, where `ClientApp`, `LoginScreen` and `ResourceManagementScreen` replace the existing classes.

## Font
IBM Plex Sans, SIL Open Font License (`src/main/resources/client/fonts/LICENSE.txt`).
