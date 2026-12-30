package common.entity;

/**
 * Status of a resource (crew member or equipment item).
 * In the prototype table Equipment the values are stored as
 * 'Available', 'Reserved' and 'OutOfService' (see server.dao.ResourceDAO).
 */
// Enum defining the fixed set of allowed lifecycle states for resources across client and server
public enum ResourceStatus {
    AVAILABLE,       // Ready to be assigned (maps to 'Available' in the database)
    RESERVED,        // Assigned or locked for a task (maps to 'Reserved' in the database)
    UNAVAILABLE,     // Temporarily unavailable (used for crew/future extensions; not stored in prototype Equipment table)
    OUT_OF_SERVICE   // Broken or under maintenance (maps to 'OutOfService' in the database)
}