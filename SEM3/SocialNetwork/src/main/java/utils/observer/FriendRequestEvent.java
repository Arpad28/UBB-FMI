package utils.observer;

import Domain.CererePrietenie;

/**
 * Typed observer event emitted when a friend request is sent, approved, or rejected.
 */
public class FriendRequestEvent implements Event {

    /**
     * Type of friend request lifecycle event.
     */
    public enum Type {
        SENT,
        APPROVED,
        REJECTED
    }

    private final Type type;
    private final CererePrietenie request;

    /**
     * Creates a new FriendRequestEvent.
     *
     * @param type    the event type
     * @param request the affected friend request
     */
    public FriendRequestEvent(Type type, CererePrietenie request) {
        this.type = type;
        this.request = request;
    }

    public Type getType() {
        return type;
    }

    public CererePrietenie getRequest() {
        return request;
    }
}