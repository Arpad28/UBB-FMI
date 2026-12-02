package Domain;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Represents a friend request sent from one user to another.
 */
public class CererePrietenie extends Entity<Long> {
    private final Utilizator from;
    private final Utilizator to;
    private FriendRequestStatus status;
    private final LocalDateTime date;

    /**
     * Constructs a new CererePrietenie with PENDING status and current timestamp.
     *
     * @param from the user sending the request
     * @param to   the user receiving the request
     */
    public CererePrietenie(Utilizator from, Utilizator to) {
        this(from, to, FriendRequestStatus.PENDING, LocalDateTime.now());
    }

    /**
     * Constructs a CererePrietenie with all fields specified.
     *
     * @param from   the sender
     * @param to     the recipient
     * @param status the request status
     * @param date   the creation timestamp
     */
    public CererePrietenie(Utilizator from, Utilizator to, FriendRequestStatus status, LocalDateTime date) {
        this.from = from;
        this.to = to;
        this.status = status;
        this.date = date;
    }

    /**
     * @return the user who sent the request
     */
    public Utilizator getFrom() {
        return from;
    }

    /**
     * @return the user who received the request
     */
    public Utilizator getTo() {
        return to;
    }

    /**
     * @return the current status of the request
     */
    public FriendRequestStatus getStatus() {
        return status;
    }

    /**
     * Updates the status of the request.
     *
     * @param status the new status
     */
    public void setStatus(FriendRequestStatus status) {
        this.status = status;
    }

    /**
     * @return the timestamp when the request was created
     */
    public LocalDateTime getDate() {
        return date;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CererePrietenie that)) return false;
        return Objects.equals(getId(), that.getId());
    }

    @Override
    public int hashCode() {
        return Objects.hash(getId());
    }
}