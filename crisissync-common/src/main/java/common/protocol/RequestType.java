package common.protocol;

/**
 * All request types a client can send to the server.
 */
// Enum defining every command/action the client can request from the server
public enum RequestType {
    // Authentication
    LOGIN,
    LOGOUT,

    // Event lifecycle management
    OPEN_EVENT,
    CANCEL_EVENT,
    CLOSE_EVENT,

    // Task creation and dependency management
    CREATE_TASK,
    ADD_PREREQUISITE,
    CANCEL_TASK,

    // Resource allocation and exception handling
    RESERVE_PACKAGE,
    AUTO_ALLOCATE,
    ASSIGN_REPLACEMENT,
    WAIVE_REQUIREMENT,

    // Field reporting and updates
    REPORT_COMPLETION,
    REPORT_MALFUNCTION,

    // Resource management (active in the prototype)
    UPDATE_RESOURCE,
    GET_RESOURCES,

    // Queries and reporting
    GET_EVENT_STATUS,
    GET_EVENT_HISTORY,
    GET_REPORT,

    // Administration and system initialization
    MANAGE_USER,
    LOAD_INITIAL_DATA
}