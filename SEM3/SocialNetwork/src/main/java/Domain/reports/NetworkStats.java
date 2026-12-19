package Domain.reports;

import java.util.List;

/**
 * Aggregates all network statistics for report R4.
 *
 * @param requestStats        counts of friend requests grouped by status
 * @param monthlyFriendships  counts of new friendships grouped by month
 */
public record NetworkStats(List<StatusStat> requestStats, List<MonthlyFriendshipStat> monthlyFriendships) {
}