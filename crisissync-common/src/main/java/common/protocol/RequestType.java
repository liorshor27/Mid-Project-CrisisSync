package common.protocol;

/**
 * All request types a client can send to the server.
 */
public enum RequestType {
    LOGIN,
    LOGOUT,
    OPEN_EVENT,
    CANCEL_EVENT,
    CLOSE_EVENT,
    CREATE_TASK,
    ADD_PREREQUISITE,
    RESERVE_PACKAGE,
    AUTO_ALLOCATE,
    ASSIGN_REPLACEMENT,
    WAIVE_REQUIREMENT,
    CANCEL_TASK,
    REPORT_COMPLETION,
    REPORT_MALFUNCTION,
    UPDATE_RESOURCE,
    GET_EVENT_STATUS,
    GET_EVENT_HISTORY,
    GET_REPORT,
    MANAGE_USER,
    LOAD_INITIAL_DATA
}
