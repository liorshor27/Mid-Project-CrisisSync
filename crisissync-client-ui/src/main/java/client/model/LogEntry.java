package client.model;

import java.time.LocalDateTime;

/** One line in the timeline of an event: when, who and what. */
public record LogEntry(LocalDateTime at, String who, String text) {
}
