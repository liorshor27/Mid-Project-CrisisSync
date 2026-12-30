package client.control;

import client.model.ResourceItem;
import client.model.UserRole;

/**
 * A message about something that another user did.
 *
 * @param role   who should see it
 * @param person the one person it is for, or null for everyone with this role
 * @param urgent true when the user has to act
 * @param taskId the task to go to, or 0
 */
public record Alert(UserRole role, ResourceItem person, boolean urgent, String text, int taskId) {
}
