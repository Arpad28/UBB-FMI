package Domain.reports;

import Domain.Utilizator;

/**
 * Represents a friend suggestion along with the number of mutual friends for report R3.
 *
 * @param user          the suggested user
 * @param mutualFriends the number of mutual friends with the current user
 */
public record FriendSuggestion(Utilizator user, long mutualFriends) {
}