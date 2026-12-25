package utils.observer;

import Domain.Message;

/**
 * Typed observer event emitted when a new chat message is persisted.
 */
public class MessageEvent implements Event {
    private final Message message;

    /**
     * Creates a new MessageEvent.
     *
     * @param message the persisted message
     */
    public MessageEvent(Message message) {
        this.message = message;
    }

    /**
     * Returns the message associated with this event.
     *
     * @return the message
     */
    public Message getMessage() {
        return message;
    }
}