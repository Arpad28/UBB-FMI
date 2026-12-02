package utils.observer;

/**
 * Event emitted when an entity (user, friendship, or friend request) changes.
 */
public class EntityChangeEvent implements Event {
    private final ChangeEventType type;
    private final Object data;

    /**
     * Constructs a new EntityChangeEvent.
     *
     * @param type the type of change
     * @param data the affected entity or payload
     */
    public EntityChangeEvent(ChangeEventType type, Object data) {
        this.type = type;
        this.data = data;
    }

    /**
     * @return the type of change
     */
    public ChangeEventType getType() {
        return type;
    }

    /**
     * @return the event payload
     */
    public Object getData() {
        return data;
    }
}