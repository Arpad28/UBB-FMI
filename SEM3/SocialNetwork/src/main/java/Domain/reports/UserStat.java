package Domain.reports;

import Domain.Utilizator;

/**
 * Holds a user and their total number of friends for report R2.
 *
 * @param user       the user entity
 * @param nrPrieteni the total count of friends
 */
public record UserStat(Utilizator user, long nrPrieteni) {
}