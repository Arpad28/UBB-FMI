package Domain.reports;

import Domain.FriendRequestStatus;

/**
 * Holds the count of friend requests for a specific status (report R4).
 *
 * @param status the friend request status
 * @param count  the number of requests having this status
 */
public record StatusStat(FriendRequestStatus status, long count) {
}