package Service;

import Domain.CererePrietenie;
import Domain.FriendRequestStatus;
import Domain.Prietenie;
import Domain.Tuple;
import Domain.Utilizator;
import Repository.CererePrietenieDbRepository;
import Repository.Repository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for friend request business logic using JUnit 5 and Mockito (no database used).
 */
@ExtendWith(MockitoExtension.class)
class CererePrietenieServiceTest {

    @Mock
    private Repository<Long, Utilizator> repoUtilizatori;

    @Mock
    private Repository<Tuple<Long, Long>, Prietenie> repoPrietenii;

    @Mock
    private CererePrietenieDbRepository repoCereri;

    private ReteaService service;
    private Utilizator user1;
    private Utilizator user2;

    @BeforeEach
    void setUp() {
        when(repoPrietenii.findAll()).thenReturn(Collections.emptyList());
        service = new ReteaService(repoUtilizatori, repoPrietenii, repoCereri);

        user1 = new Utilizator("Andrei", "Pop");
        user1.setId(1L);

        user2 = new Utilizator("Alin", "Soro");
        user2.setId(2L);
    }

    /**
     * Verifies that sending a friend request to oneself throws IllegalArgumentException.
     */
    @Test
    void trimiteCerereCatreSine_throwsException() {
        assertThrows(IllegalArgumentException.class,
                () -> service.trimiteCererePrietenie(1L, 1L));
        verify(repoCereri, never()).save(any());
    }

    /**
     * Verifies that sending a duplicate PENDING request between the same two users throws IllegalArgumentException.
     */
    @Test
    void trimiteCerereDuplicataPending_throwsException() {
        when(repoUtilizatori.findOne(1L)).thenReturn(Optional.of(user1));
        when(repoUtilizatori.findOne(2L)).thenReturn(Optional.of(user2));
        when(repoPrietenii.findOne(new Tuple<>(1L, 2L))).thenReturn(Optional.empty());
        when(repoCereri.existsPendingBetween(1L, 2L)).thenReturn(true);

        assertThrows(IllegalArgumentException.class,
                () -> service.trimiteCererePrietenie(1L, 2L));
        verify(repoCereri, never()).save(any());
    }

    /**
     * Verifies that approving a PENDING request sets status to APPROVED and saves the friendship.
     */
    @Test
    void acceptareCerere_setsApprovedAndSavesFriendship() {
        CererePrietenie cerere = new CererePrietenie(user1, user2);
        cerere.setId(10L);

        when(repoCereri.findOne(10L)).thenReturn(Optional.of(cerere));
        when(repoCereri.update(cerere)).thenReturn(Optional.empty());
        when(repoUtilizatori.findOne(1L)).thenReturn(Optional.of(user1));
        when(repoUtilizatori.findOne(2L)).thenReturn(Optional.of(user2));
        when(repoPrietenii.save(any(Prietenie.class))).thenReturn(Optional.empty());

        service.raspundeCererePrietenie(10L, 2L, FriendRequestStatus.APPROVED);

        assertEquals(FriendRequestStatus.APPROVED, cerere.getStatus());
        verify(repoCereri).update(cerere);
        verify(repoPrietenii).save(any(Prietenie.class));
    }

    /**
     * Verifies that rejecting a PENDING request sets status to REJECTED and never saves a friendship.
     */
    @Test
    void respingereCerere_setsRejectedAndNeverSavesFriendship() {
        CererePrietenie cerere = new CererePrietenie(user1, user2);
        cerere.setId(11L);

        when(repoCereri.findOne(11L)).thenReturn(Optional.of(cerere));
        when(repoCereri.update(cerere)).thenReturn(Optional.empty());

        service.raspundeCererePrietenie(11L, 2L, FriendRequestStatus.REJECTED);

        assertEquals(FriendRequestStatus.REJECTED, cerere.getStatus());
        verify(repoCereri).update(cerere);
        verify(repoPrietenii, never()).save(any(Prietenie.class));
    }
}