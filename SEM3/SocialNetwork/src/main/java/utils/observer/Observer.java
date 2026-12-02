package utils.observer;

/**
 * Observer interface for components listening to service updates.
 *
 * @param <E> the type of event observed
 */
public interface Observer<E extends Event> {
    /**
     * Called when an observed subject emits an event.
     *
     * @param e the emitted event
     */
    void update(E e);
}