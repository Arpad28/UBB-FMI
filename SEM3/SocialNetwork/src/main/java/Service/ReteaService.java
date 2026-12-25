package Service;

import Domain.CererePrietenie;
import Domain.FriendRequestStatus;
import Domain.Prietenie;
import Domain.Tuple;
import Domain.Utilizator;
import Repository.CererePrietenieDbRepository;
import Repository.PagingRepository;
import Repository.PrietenieDbRepository;
import Repository.Repository;
import Repository.RepositoryException;
import util.paging.Page;
import util.paging.Pageable;
import utils.observer.ChangeEventType;
import utils.observer.EntityChangeEvent;
import utils.observer.FriendRequestEvent;
import utils.observer.Observable;
import utils.observer.Observer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * Service class handling business logic for the social network.
 * Implements Observable to notify GUI controllers whenever entities or friend requests change.
 */
public class ReteaService implements Observable<EntityChangeEvent> {
    private final Repository<Long, Utilizator> repoUtilizatori;
    private final Repository<Tuple<Long, Long>, Prietenie> repoPrietenii;
    private final Repository<Long, CererePrietenie> repoCereri;
    private final List<Observer<EntityChangeEvent>> observers = new CopyOnWriteArrayList<>();
    private final List<Observer<FriendRequestEvent>> friendRequestObservers = new CopyOnWriteArrayList<>();

    /**
     * Constructs the ReteaService with user, friendship, and friend request repositories.
     *
     * @param repoUtilizatori the repository of users
     * @param repoPrietenii   the repository of friendships
     * @param repoCereri      the repository of friend requests
     */
    public ReteaService(Repository<Long, Utilizator> repoUtilizatori,
                        Repository<Tuple<Long, Long>, Prietenie> repoPrietenii,
                        Repository<Long, CererePrietenie> repoCereri) {
        this.repoUtilizatori = repoUtilizatori;
        this.repoPrietenii = repoPrietenii;
        this.repoCereri = repoCereri;
        curataPrieteniiOrfane();
    }

    @Override
    public void addObserver(Observer<EntityChangeEvent> e) {
        observers.add(e);
    }

    @Override
    public void removeObserver(Observer<EntityChangeEvent> e) {
        observers.remove(e);
    }

    @Override
    public void notifyObservers(EntityChangeEvent t) {
        observers.forEach(obs -> obs.update(t));
    }

    /**
     * Registers an observer for typed friend request events.
     *
     * @param observer the observer to register
     */
    public void addFriendRequestObserver(Observer<FriendRequestEvent> observer) {
        friendRequestObservers.add(observer);
    }

    /**
     * Unregisters an observer for typed friend request events.
     *
     * @param observer the observer to remove
     */
    public void removeFriendRequestObserver(Observer<FriendRequestEvent> observer) {
        friendRequestObservers.remove(observer);
    }

    private void notifyFriendRequestObservers(FriendRequestEvent event) {
        for (Observer<FriendRequestEvent> obs : friendRequestObservers) {
            obs.update(event);
        }
    }

    private <T> Stream<T> toStream(Iterable<T> iterable) {
        return StreamSupport.stream(iterable.spliterator(), false);
    }

    private void curataPrieteniiOrfane() {
        try {
            List<Tuple<Long, Long>> deSters = toStream(repoPrietenii.findAll())
                    .filter(p -> repoUtilizatori.findOne(p.getId().getE1()).isEmpty()
                            || repoUtilizatori.findOne(p.getId().getE2()).isEmpty())
                    .map(Prietenie::getId)
                    .collect(Collectors.toList());

            deSters.forEach(id -> {
                System.err.println("Prietenie ignorata/stearsa (utilizator inexistent): " + id);
                repoPrietenii.delete(id);
            });
        } catch (RepositoryException e) {
            System.err.println("Atentie la initializare: " + e.getMessage());
        }
    }

    /**
     * Finds a user by ID.
     *
     * @param id the ID of the user
     * @return an Optional containing the user if found
     * @throws RepositoryException if a persistence error occurs
     */
    public Optional<Utilizator> findUtilizator(Long id) {
        return repoUtilizatori.findOne(id);
    }

    /**
     * Adds a new user to the network; the ID is generated automatically by the storage layer.
     *
     * @param firstName the user's first name
     * @param lastName  the user's last name
     * @return the saved Utilizator with its generated ID populated
     * @throws RepositoryException if a database error occurs
     */
    public Utilizator addUtilizator(String firstName, String lastName) {
        Utilizator u = new Utilizator(firstName, lastName);
        repoUtilizatori.save(u).ifPresent(existing -> {
            throw new IllegalArgumentException("Utilizatorul nu a putut fi salvat!");
        });
        notifyObservers(new EntityChangeEvent(ChangeEventType.ADD, u));
        return u;
    }

    /**
     * Updates an existing user's first and last name.
     *
     * @param id        the ID of the user to update
     * @param firstName the new first name
     * @param lastName  the new last name
     * @throws IllegalArgumentException if no user with the given ID exists
     * @throws RepositoryException      if a database error occurs
     */
    public void updateUtilizator(Long id, String firstName, String lastName) {
        Utilizator u = new Utilizator(firstName, lastName);
        u.setId(id);
        repoUtilizatori.update(u).ifPresent(notFound -> {
            throw new IllegalArgumentException("Nu exista niciun utilizator cu ID-ul " + id + "!");
        });
        notifyObservers(new EntityChangeEvent(ChangeEventType.UPDATE, u));
    }

    /**
     * Removes a user and ensures all of their friendships are removed.
     *
     * @param id the ID of the user to remove
     * @throws IllegalArgumentException if the user does not exist
     * @throws RepositoryException      if a database error occurs
     */
    public void removeUtilizator(Long id) {
        Utilizator deleted = repoUtilizatori.delete(id)
                .orElseThrow(() -> new IllegalArgumentException("Nu exista niciun utilizator cu ID-ul " + id + "!"));

        // Pentru MEMORY si FILE stergem si din repoPrietenii; in DB sunt sterse deja de ON DELETE CASCADE
        List<Tuple<Long, Long>> prieteniiDeSters = repoPrietenii
                .findAll(p -> p.getId().getE1().equals(id) || p.getId().getE2().equals(id))
                .stream()
                .map(Prietenie::getId)
                .collect(Collectors.toList());

        prieteniiDeSters.forEach(repoPrietenii::delete);
        notifyObservers(new EntityChangeEvent(ChangeEventType.DELETE, deleted));
    }

    /**
     * Adds a friendship between two existing users.
     *
     * @param id1 the first user's ID
     * @param id2 the second user's ID
     * @throws IllegalArgumentException if either user does not exist or friendship already exists
     * @throws RepositoryException      if a database error occurs
     */
    public void addPrietenie(Long id1, Long id2) {
        repoUtilizatori.findOne(id1)
                .orElseThrow(() -> new IllegalArgumentException("Utilizatorul cu ID-ul " + id1 + " nu exista!"));
        repoUtilizatori.findOne(id2)
                .orElseThrow(() -> new IllegalArgumentException("Utilizatorul cu ID-ul " + id2 + " nu exista!"));

        Prietenie p = new Prietenie(id1, id2);
        repoPrietenii.save(p).ifPresent(existing -> {
            throw new IllegalArgumentException("Prietenia dintre acesti utilizatori exista deja!");
        });
        notifyObservers(new EntityChangeEvent(ChangeEventType.ADD, p));
    }

    /**
     * Removes a friendship between two users.
     *
     * @param id1 the first user's ID
     * @param id2 the second user's ID
     * @throws IllegalArgumentException if the friendship does not exist
     * @throws RepositoryException      if a database error occurs
     */
    public void removePrietenie(Long id1, Long id2) {
        Prietenie dummy = new Prietenie(id1, id2);
        Prietenie deleted = repoPrietenii.delete(dummy.getId())
                .orElseThrow(() -> new IllegalArgumentException("Prietenia specificata nu exista!"));
        notifyObservers(new EntityChangeEvent(ChangeEventType.DELETE, deleted));
    }

    public List<Utilizator> getAllUtilizatori() {
        return toStream(repoUtilizatori.findAll())
                .sorted(Comparator.comparing(Utilizator::getLastName)
                        .thenComparing(Utilizator::getFirstName))
                .collect(Collectors.toList());
    }

    public List<Prietenie> getAllPrietenii() {
        return toStream(repoPrietenii.findAll())
                .collect(Collectors.toList());
    }

    public List<Utilizator> getPrieteniUtilizator(Long userId) {
        repoUtilizatori.findOne(userId)
                .orElseThrow(() -> new IllegalArgumentException("Utilizatorul cu ID-ul " + userId + " nu exista!"));

        return toStream(repoPrietenii.findAll())
                .filter(p -> p.getId().getE1().equals(userId) || p.getId().getE2().equals(userId))
                .map(p -> p.getId().getE1().equals(userId) ? p.getId().getE2() : p.getId().getE1())
                .map(repoUtilizatori::findOne)
                .flatMap(Optional::stream)
                .sorted(Comparator.comparing(Utilizator::getLastName)
                        .thenComparing(Utilizator::getFirstName))
                .collect(Collectors.toList());
    }

    public List<Utilizator> filtreazaUtilizatori(Predicate<Utilizator> criteriu) {
        return repoUtilizatori.findAll(criteriu)
                .stream()
                .sorted(Comparator.comparing(Utilizator::getLastName)
                        .thenComparing(Utilizator::getFirstName))
                .collect(Collectors.toList());
    }

    private Map<Long, List<Long>> construiesteListaAdiacenta() {
        Map<Long, List<Long>> adj = toStream(repoUtilizatori.findAll())
                .collect(Collectors.toMap(
                        Utilizator::getId,
                        u -> new ArrayList<>()
                ));

        toStream(repoPrietenii.findAll()).forEach(p -> {
            Long u1 = p.getId().getE1();
            Long u2 = p.getId().getE2();
            if (adj.containsKey(u1) && adj.containsKey(u2)) {
                adj.get(u1).add(u2);
                adj.get(u2).add(u1);
            }
        });
        return adj;
    }

    private Map<Long, Integer> bfs(Long startId, Map<Long, List<Long>> adj) {
        Queue<Long> coada = new LinkedList<>();
        Map<Long, Integer> distante = new HashMap<>();

        coada.add(startId);
        distante.put(startId, 0);

        while (!coada.isEmpty()) {
            Long curent = coada.poll();
            int distantaCurenta = distante.get(curent);

            Optional.ofNullable(adj.get(curent))
                    .orElseGet(ArrayList::new)
                    .stream()
                    .filter(prietenId -> !distante.containsKey(prietenId))
                    .forEach(prietenId -> {
                        distante.put(prietenId, distantaCurenta + 1);
                        coada.add(prietenId);
                    });
        }
        return distante;
    }

    public int nrComunitati() {
        Map<Long, List<Long>> adj = construiesteListaAdiacenta();
        Set<Long> vizitat = new HashSet<>();

        return (int) adj.keySet().stream()
                .filter(id -> !vizitat.contains(id))
                .peek(id -> vizitat.addAll(bfs(id, adj).keySet()))
                .count();
    }

    public List<Long> ceaMaiSociabilaComunitate() {
        Map<Long, List<Long>> adj = construiesteListaAdiacenta();

        return adj.keySet().stream()
                .map(startNode -> bfs(startNode, adj))
                .max(Comparator.comparingInt(distante ->
                        distante.values().stream().mapToInt(Integer::intValue).max().orElse(0)))
                .map(Map::keySet)
                .map(ArrayList::new)
                .orElseGet(ArrayList::new);
    }

    /**
     * Retrieves a page of users from the repository.
     *
     * @param pageable pagination parameters (page number and page size)
     * @return a Page of Utilizator entities
     * @throws IllegalArgumentException      if pageable is null
     * @throws UnsupportedOperationException if the active repository does not support paging
     */
    public Page<Utilizator> getUtilizatoriOnPage(Pageable pageable) {
        if (pageable == null) {
            throw new IllegalArgumentException("Pageable nu poate fi null!");
        }
        if (repoUtilizatori instanceof PagingRepository<Long, Utilizator> pagingRepo) {
            return pagingRepo.findAllOnPage(pageable);
        }
        throw new UnsupportedOperationException("Paginarea este disponibila doar pentru repository.type=DATABASE.");
    }

    /**
     * Retrieves a page of friends for a given user.
     *
     * @param userId   the ID of the user
     * @param pageable pagination parameters (page number and page size)
     * @return a Page of Utilizator representing the user's friends
     * @throws IllegalArgumentException      if userId or pageable is null, or if the user does not exist
     * @throws UnsupportedOperationException if the active repository does not support DB friend paging
     */
    public Page<Utilizator> getPrieteniOnPage(Long userId, Pageable pageable) {
        if (userId == null || pageable == null) {
            throw new IllegalArgumentException("ID-ul utilizatorului si Pageable nu pot fi null!");
        }
        repoUtilizatori.findOne(userId)
                .orElseThrow(() -> new IllegalArgumentException("Utilizatorul cu ID " + userId + " nu exista."));

        if (repoPrietenii instanceof PrietenieDbRepository prietenieDbRepo) {
            return prietenieDbRepo.findFriendsOnPage(userId, pageable);
        }
        throw new UnsupportedOperationException("Paginarea prietenilor este disponibila doar pentru repository.type=DATABASE.");
    }

    /**
     * Sends a friend request from one user to another, enforcing all business rules:
     * cannot send to self, to an existing friend, or if a PENDING request already exists in either direction.
     *
     * @param fromId ID of the sender
     * @param toId   ID of the recipient
     * @throws IllegalArgumentException if any business rule is violated
     */
    public void trimiteCererePrietenie(Long fromId, Long toId) {
        if (fromId == null || toId == null) {
            throw new IllegalArgumentException("ID-urile utilizatorilor nu pot fi null!");
        }
        if (fromId.equals(toId)) {
            throw new IllegalArgumentException("Nu iti poti trimite cerere de prietenie tie insuti!");
        }

        Utilizator from = repoUtilizatori.findOne(fromId)
                .orElseThrow(() -> new IllegalArgumentException("Expeditorul cu ID " + fromId + " nu exista!"));
        Utilizator to = repoUtilizatori.findOne(toId)
                .orElseThrow(() -> new IllegalArgumentException("Destinatarul cu ID " + toId + " nu exista!"));

        Long minId = Math.min(fromId, toId);
        Long maxId = Math.max(fromId, toId);
        if (repoPrietenii.findOne(new Tuple<>(minId, maxId)).isPresent()) {
            throw new IllegalArgumentException("Acesti utilizatori sunt deja prieteni!");
        }

        if (repoCereri instanceof CererePrietenieDbRepository cereriDbRepo) {
            if (cereriDbRepo.existsPendingBetween(fromId, toId)) {
                throw new IllegalArgumentException("Exista deja o cerere de prietenie PENDING intre acesti utilizatori!");
            }
        }

        CererePrietenie cerere = new CererePrietenie(from, to);
        repoCereri.save(cerere);
        notifyObservers(new EntityChangeEvent(ChangeEventType.ADD, cerere));
        notifyFriendRequestObservers(new FriendRequestEvent(FriendRequestEvent.Type.SENT, cerere));
    }

    /**
     * Allows the recipient of a PENDING friend request to approve or reject it once.
     * If approved, the corresponding friendship is saved and observers are notified.
     *
     * @param requestId   ID of the friend request
     * @param responderId ID of the user attempting to respond (must be the recipient)
     * @param newStatus   APPROVED or REJECTED
     * @throws IllegalArgumentException if rules are violated
     */
    public void raspundeCererePrietenie(Long requestId, Long responderId, FriendRequestStatus newStatus) {
        if (requestId == null || responderId == null || newStatus == null) {
            throw new IllegalArgumentException("Parametrii raspunsului nu pot fi null!");
        }
        if (newStatus == FriendRequestStatus.PENDING) {
            throw new IllegalArgumentException("Raspunsul trebuie sa fie APPROVED sau REJECTED!");
        }

        CererePrietenie cerere = repoCereri.findOne(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Cererea de prietenie nu exista!"));

        if (!cerere.getTo().getId().equals(responderId)) {
            throw new IllegalArgumentException("Doar destinatarul cererii poate raspunde la aceasta!");
        }

        if (cerere.getStatus() != FriendRequestStatus.PENDING) {
            throw new IllegalArgumentException("Aceasta cerere a primit deja un raspuns (" + cerere.getStatus() + ")!");
        }

        cerere.setStatus(newStatus);
        repoCereri.update(cerere);

        if (newStatus == FriendRequestStatus.APPROVED) {
            addPrietenie(cerere.getFrom().getId(), cerere.getTo().getId());
        } else {
            notifyObservers(new EntityChangeEvent(ChangeEventType.UPDATE, cerere));
        }

        FriendRequestEvent.Type evType = (newStatus == FriendRequestStatus.APPROVED)
                ? FriendRequestEvent.Type.APPROVED
                : FriendRequestEvent.Type.REJECTED;
        notifyFriendRequestObservers(new FriendRequestEvent(evType, cerere));
    }

    /**
     * Retrieves all friend requests received by a specific user.
     *
     * @param userId ID of the recipient user
     * @return list of received friend requests
     */
    public List<CererePrietenie> getCereriPrimite(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("ID-ul utilizatorului nu poate fi null!");
        }
        if (repoCereri instanceof CererePrietenieDbRepository cereriDbRepo) {
            return cereriDbRepo.findReceivedByUser(userId);
        }
        throw new UnsupportedOperationException("Cererile de prietenie sunt disponibile doar pentru DATABASE.");
    }
}