package utils.observer;

/**
 * Observable subject interface for registering and notifying observers.
 *
 * @param <E> the type of event emitted
 */
public interface Observable<E extends Event> {
    /**
     * Registers a new observer.
     *
     * @param e the observer to add
     */
    void addObserver(Observer<E> e);

    /**
     * Unregisters an existing observer.
     *
     * @param e the observer to remove
     */
    void removeObserver(Observer<E> e);

    /**
     * Notifies all registered observers about an event.
     *
     * @param t the event to broadcast
     */
    void notifyObservers(E t);
}