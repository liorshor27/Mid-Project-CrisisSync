package client.control;

import client.model.ResourceItem;

import java.util.List;
import java.util.function.Supplier;

/**
 * The server's answer to one action.
 *
 * @param success   false when nothing was changed
 * @param message   the text to show the user; **double stars** mark bold words
 * @param taken     resources that someone else reserved first (only after a conflict)
 * @param undo      cancels the action, or null when it cannot be undone
 * @param createdId the ID of the new event, task or user, or 0
 */
public record Result(boolean success, String message, List<ResourceItem> taken, Supplier<Result> undo, int createdId) {

    public static Result ok(String message) {
        return new Result(true, message, List.of(), null, 0);
    }

    public static Result created(int id, String message) {
        return new Result(true, message, List.of(), null, id);
    }

    public static Result undoable(String message, Supplier<Result> undo) {
        return new Result(true, message, List.of(), undo, 0);
    }

    public static Result failed(String message) {
        return new Result(false, message, List.of(), null, 0);
    }

    public static Result conflict(String message, List<ResourceItem> taken) {
        return new Result(false, message, taken, null, 0);
    }
}
