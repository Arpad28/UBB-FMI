package Service;

import Domain.CererePrietenie;
import Domain.FriendRequestStatus;
import Domain.Prietenie;
import Domain.Tuple;
import Domain.Utilizator;
import Domain.reports.ActivityItem;
import Domain.reports.FriendSuggestion;
import Domain.reports.MonthlyFriendshipStat;
import Domain.reports.NetworkStats;
import Domain.reports.StatusStat;
import Domain.reports.UserStat;
import Repository.Repository;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * Dedicated service for computing social network reports using Java Streams.
 */
public class RaportService {
    private final Repository<Long, Utilizator> repoUtilizatori;
    private final Repository<Tuple<Long, Long>, Prietenie> repoPrietenii;
    private final Repository<Long, CererePrietenie> repoCereri;

    /**
     * Constructs RaportService with the required repositories.
     *
     * @param repoUtilizatori repository for users
     * @param repoPrietenii   repository for friendships
     * @param repoCereri      repository for friend requests
     */
    public RaportService(Repository<Long, Utilizator> repoUtilizatori,
                         Repository<Tuple<Long, Long>, Prietenie> repoPrietenii,
                         Repository<Long, CererePrietenie> repoCereri) {
        this.repoUtilizatori = repoUtilizatori;
        this.repoPrietenii = repoPrietenii;
        this.repoCereri = repoCereri;
    }

    private <T> Stream<T> toStream(Iterable<T> iterable) {
        return StreamSupport.stream(iterable.spliterator(), false);
    }

    /**
     * Loads all friendships once and groups them into an adjacency map (userId -> set of friend IDs).
     *
     * @return map of user IDs to their set of friend IDs
     */
    private Map<Long, Set<Long>> buildFriendsMap() {
        return toStream(repoPrietenii.findAll())
                .flatMap(p -> Stream.of(
                        Map.entry(p.getId().getE1(), p.getId().getE2()),
                        Map.entry(p.getId().getE2(), p.getId().getE1())
                ))
                .collect(Collectors.groupingBy(
                        Map.Entry::getKey,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toSet())
                ));
    }

    /**
     * R1: Computes chronological activity history (friendships and sent/received requests)
     * for a user within the inclusive date interval [from, to].
     *
     * @param userId ID of the current user
     * @param from   start date (inclusive)
     * @param to     end date (inclusive)
     * @return chronologically sorted list of ActivityItem records
     */
    public List<ActivityItem> getActivityHistory(Long userId, LocalDate from, LocalDate to) {
        if (userId == null || from == null || to == null || from.isAfter(to)) {
            throw new IllegalArgumentException("Perioada sau utilizatorul este invalid!");
        }

        Map<Long, Utilizator> usersById = toStream(repoUtilizatori.findAll())
                .collect(Collectors.toMap(Utilizator::getId, Function.identity()));

        Stream<ActivityItem> friendshipItems = toStream(repoPrietenii.findAll())
                .filter(p -> p.getId().getE1().equals(userId) || p.getId().getE2().equals(userId))
                .filter(p -> !p.getDate().toLocalDate().isBefore(from) && !p.getDate().toLocalDate().isAfter(to))
                .map(p -> {
                    Long otherId = p.getId().getE1().equals(userId) ? p.getId().getE2() : p.getId().getE1();
                    Utilizator other = usersById.get(otherId);
                    String name = other != null
                            ? other.getFirstName() + " " + other.getLastName() + " (ID " + otherId + ")"
                            : "Utilizator ID " + otherId;
                    return new ActivityItem(p.getDate(), "Prietenie creata", "Cu: " + name, "ACTIVE");
                });

        Stream<ActivityItem> requestItems = toStream(repoCereri.findAll())
                .filter(r -> r.getFrom().getId().equals(userId) || r.getTo().getId().equals(userId))
                .filter(r -> !r.getDate().toLocalDate().isBefore(from) && !r.getDate().toLocalDate().isAfter(to))
                .map(r -> {
                    boolean sent = r.getFrom().getId().equals(userId);
                    Utilizator other = sent ? r.getTo() : r.getFrom();
                    String type = sent ? "Cerere trimisa" : "Cerere primita";
                    String prefix = sent ? "Catre: " : "De la: ";
                    String details = prefix + other.getFirstName() + " " + other.getLastName()
                            + " (ID " + other.getId() + ")";
                    return new ActivityItem(r.getDate(), type, details, r.getStatus().name());
                });

        return Stream.concat(friendshipItems, requestItems)
                .sorted(Comparator.comparing(ActivityItem::date))
                .collect(Collectors.toList());
    }

    /**
     * R2: Returns the top N users ordered descending by friend count,
     * with ties broken alphabetically by last name and first name.
     *
     * @param n maximum number of users to return
     * @return list of UserStat records
     */
    public List<UserStat> getTopNUsers(int n) {
        if (n <= 0) {
            throw new IllegalArgumentException("Valoarea lui N trebuie sa fie pozitiva!");
        }
        Map<Long, Set<Long>> friendsMap = buildFriendsMap();

        return toStream(repoUtilizatori.findAll())
                .map(u -> new UserStat(u, friendsMap.getOrDefault(u.getId(), Set.of()).size()))
                .sorted(Comparator.comparingLong(UserStat::nrPrieteni).reversed()
                        .thenComparing(s -> s.user().getLastName(), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(s -> s.user().getFirstName(), String.CASE_INSENSITIVE_ORDER))
                .limit(n)
                .collect(Collectors.toList());
    }

    /**
     * R3: Computes friend suggestions (friends of friends not already friends with userId),
     * ordered descending by the number of mutual friends.
     *
     * @param userId ID of the current user
     * @return list of FriendSuggestion records
     */
    public List<FriendSuggestion> getFriendSuggestions(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("ID-ul utilizatorului nu poate fi null!");
        }

        Map<Long, Set<Long>> friendsMap = buildFriendsMap();
        Set<Long> myFriends = friendsMap.getOrDefault(userId, Set.of());

        Map<Long, Utilizator> usersById = toStream(repoUtilizatori.findAll())
                .collect(Collectors.toMap(Utilizator::getId, Function.identity()));

        Map<Long, Long> mutualCounts = myFriends.stream()
                .flatMap(friendId -> friendsMap.getOrDefault(friendId, Set.of()).stream())
                .filter(candidateId -> !candidateId.equals(userId) && !myFriends.contains(candidateId))
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));

        return mutualCounts.entrySet().stream()
                .filter(e -> usersById.containsKey(e.getKey()))
                .map(e -> new FriendSuggestion(usersById.get(e.getKey()), e.getValue()))
                .sorted(Comparator.comparingLong(FriendSuggestion::mutualFriends).reversed()
                        .thenComparing(s -> s.user().getLastName(), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(s -> s.user().getFirstName(), String.CASE_INSENSITIVE_ORDER))
                .collect(Collectors.toList());
    }

    /**
     * R4: Computes global statistics: count of friend requests per status
     * and count of new friendships per month.
     *
     * @return NetworkStats record containing both statistic lists
     */
    public NetworkStats getNetworkStats() {
        Map<FriendRequestStatus, Long> statusCounts = toStream(repoCereri.findAll())
                .collect(Collectors.groupingBy(CererePrietenie::getStatus, Collectors.counting()));

        List<StatusStat> requestStats = Arrays.stream(FriendRequestStatus.values())
                .map(status -> new StatusStat(status, statusCounts.getOrDefault(status, 0L)))
                .collect(Collectors.toList());

        List<MonthlyFriendshipStat> monthlyFriendships = toStream(repoPrietenii.findAll())
                .collect(Collectors.groupingBy(p -> YearMonth.from(p.getDate()), Collectors.counting()))
                .entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(e -> new MonthlyFriendshipStat(e.getKey(), e.getValue()))
                .collect(Collectors.toList());

        return new NetworkStats(requestStats, monthlyFriendships);
    }
}