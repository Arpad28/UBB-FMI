package Domain.reports;

import java.time.YearMonth;

/**
 * Holds the number of new friendships created in a specific year-month (report R4).
 *
 * @param month the year and month
 * @param count the number of friendships created in that month
 */
public record MonthlyFriendshipStat(YearMonth month, long count) {
}