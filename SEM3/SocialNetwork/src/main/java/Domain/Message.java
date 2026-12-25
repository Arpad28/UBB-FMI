package Domain;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * Represents a chat message sent from one user to one or more recipients, optionally replying to another message.
 */
public class Message extends Entity<Long> {
    private final Utilizator from;
    private final List<Utilizator> to;
    private final String text;
    private final LocalDateTime date;
    private final Message reply;

    /**
     * Constructs a new Message.
     *
     * @param from  sender user
     * @param to    non-empty list of recipient users
     * @param text  message text content
     * @param date  timestamp when the message was created
     * @param reply original message being replied to, or null for a new message
     */
    public Message(Utilizator from, List<Utilizator> to, String text, LocalDateTime date, Message reply) {
        this.from = from;
        this.to = to == null ? Collections.emptyList() : List.copyOf(to);
        this.text = text;
        this.date = date;
        this.reply = reply;
    }

    public Utilizator getFrom() {
        return from;
    }

    public List<Utilizator> getTo() {
        return to;
    }

    public String getText() {
        return text;
    }

    public LocalDateTime getDate() {
        return date;
    }

    public Message getReply() {
        return reply;
    }
}