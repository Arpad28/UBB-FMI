package Service;

import Domain.Message;
import Domain.Prietenie;
import Domain.Tuple;
import Domain.Utilizator;
import Repository.MessageDbRepository;
import Repository.Repository;
import utils.observer.MessageEvent;
import utils.observer.Observable;
import utils.observer.Observer;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;

/**
 * Service handling chat conversations, validation rules, asynchronous message sending,
 * and real-time Observer notifications.
 */
public class MessageService implements Observable<MessageEvent> {
    private final MessageDbRepository repoMessages;
    private final Repository<Long, Utilizator> repoUtilizatori;
    private final Repository<Tuple<Long, Long>, Prietenie> repoPrietenii;
    private final ExecutorService executor;
    private final List<Observer<MessageEvent>> observers = new CopyOnWriteArrayList<>();

    /**
     * Constructs MessageService with repositories and a shared ExecutorService.
     *
     * @param repoMessages    repository for messages
     * @param repoUtilizatori repository for users
     * @param repoPrietenii   repository for friendships
     * @param executor        shared ExecutorService for async message delivery
     */
    public MessageService(MessageDbRepository repoMessages,
                          Repository<Long, Utilizator> repoUtilizatori,
                          Repository<Tuple<Long, Long>, Prietenie> repoPrietenii,
                          ExecutorService executor) {
        this.repoMessages = repoMessages;
        this.repoUtilizatori = repoUtilizatori;
        this.repoPrietenii = repoPrietenii;
        this.executor = executor;
    }

    /**
     * Returns the chronological conversation between two users.
     *
     * @param user1Id first user ID
     * @param user2Id second user ID
     * @return chronological list of messages
     */
    public List<Message> getConversation(Long user1Id, Long user2Id) {
        return repoMessages.findConversation(user1Id, user2Id);
    }

    /**
     * Validates business rules and sends a message asynchronously (simulating a 3-second delay).
     * Rules: non-empty text, recipients must be friends with sender, reply only to a message received by sender.
     *
     * @param fromId    ID of the sender
     * @param toIds     list of recipient user IDs
     * @param text      message content
     * @param replyToId ID of the message being replied to, or null
     * @return CompletableFuture resolving to the persisted Message
     */
    public CompletableFuture<Message> sendMessageAsync(Long fromId, List<Long> toIds, String text, Long replyToId) {
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("Textul mesajului nu poate fi gol!");
        }
        if (toIds == null || toIds.isEmpty()) {
            throw new IllegalArgumentException("Selecteaza cel putin un prieten destinatar!");
        }

        Utilizator sender = repoUtilizatori.findOne(fromId)
                .orElseThrow(() -> new IllegalArgumentException("Expeditorul nu exista!"));

        Set<Long> uniqueToIds = new LinkedHashSet<>(toIds);
        List<Utilizator> recipients = new ArrayList<>();
        for (Long toId : uniqueToIds) {
            if (toId.equals(fromId)) {
                throw new IllegalArgumentException("Nu iti poti trimite mesaje tie insuti!");
            }
            Utilizator rec = repoUtilizatori.findOne(toId)
                    .orElseThrow(() -> new IllegalArgumentException("Destinatarul cu ID " + toId + " nu exista!"));

            Tuple<Long, Long> friendshipKey = new Tuple<>(Math.min(fromId, toId), Math.max(fromId, toId));
            if (repoPrietenii.findOne(friendshipKey).isEmpty()) {
                throw new IllegalArgumentException(
                        "Poti trimite mesaje doar catre prieteni! (" + rec.getFirstName() + " " + rec.getLastName() + ")");
            }
            recipients.add(rec);
        }

        Message replyTarget = null;
        if (replyToId != null) {
            replyTarget = repoMessages.findOne(replyToId)
                    .orElseThrow(() -> new IllegalArgumentException("Mesajul la care raspunzi nu exista!"));
            boolean wasReceivedBySender = replyTarget.getTo().stream()
                    .anyMatch(u -> u.getId().equals(fromId));
            if (!wasReceivedBySender) {
                throw new IllegalArgumentException("Poti da reply doar la un mesaj primit de tine!");
            }
        }

        final String cleanText = text.trim();
        final Message finalReply = replyTarget;

        return CompletableFuture.supplyAsync(() -> {
            try {
                Thread.sleep(3000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("Trimiterea mesajului a fost intrerupta!", e);
            }
            Message messageToSave = new Message(sender, recipients, cleanText, LocalDateTime.now(), finalReply);
            Message saved = repoMessages.save(messageToSave);
            notifyObservers(new MessageEvent(saved));
            return saved;
        }, executor);
    }

    @Override
    public void addObserver(Observer<MessageEvent> observer) {
        observers.add(observer);
    }

    @Override
    public void removeObserver(Observer<MessageEvent> observer) {
        observers.remove(observer);
    }

    @Override
    public void notifyObservers(MessageEvent event) {
        for (Observer<MessageEvent> observer : observers) {
            observer.update(event);
        }
    }
}