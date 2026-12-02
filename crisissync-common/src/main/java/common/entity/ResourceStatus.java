package common.entity;

/**
 * Status of a resource (crew member or equipment item).
 * In the prototype table Equipment the values are stored as
 * 'Available', 'Reserved' and 'OutOfService' (see server.dao.ResourceDAO).
 */
public enum ResourceStatus {
    AVAILABLE,
    RESERVED,
    UNAVAILABLE,
    OUT_OF_SERVICE
}
