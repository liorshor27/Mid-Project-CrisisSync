package common.entity;

/**
 * Status of a resource (crew member or equipment item).
 * The values are stored by name in the column status of the table Resource.
 */
// Enum defining the fixed set of allowed lifecycle states for resources across client and server
public enum ResourceStatus {
    AVAILABLE,       // Ready to be assigned
    RESERVED,        // Assigned or locked for a task
    UNAVAILABLE,     // On vacation or sick (crew members only)
    OUT_OF_SERVICE   // Broken or under maintenance (equipment only)
}