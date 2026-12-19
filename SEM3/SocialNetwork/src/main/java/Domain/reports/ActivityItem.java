package Domain.reports;

import java.time.LocalDateTime;

/**
 * Represents a single chronological activity entry (friendship or friend request) for report R1.
 *
 * @param date    the timestamp of the activity
 * @param type    the activity type (e.g., "Prietenie", "Cerere trimisa", "Cerere primita")
 * @param details human-readable description of the other user involved
 * @param status  the status of the request, or "ACTIVE" for friendships
 */
public record ActivityItem(LocalDateTime date, String type, String details, String status) {
}