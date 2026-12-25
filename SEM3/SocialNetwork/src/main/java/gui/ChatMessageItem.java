package gui;

import Domain.Message;
import Domain.Utilizator;

import java.time.LocalDateTime;

/**
 * UI model wrapper for a chat message displayed in the ListView, tracking delivery status
 * ("se trimite...", sent time, or "netrimis").
 */
public class ChatMessageItem {

    /**
     * Delivery state of a chat message in the UI.
     */
    public enum DeliveryState {
        SENDING,
        SENT,
        FAILED
    }

    private Message message;
    private DeliveryState state;
    private final Utilizator sender;
    private final String text;
    private final Message reply;
    private LocalDateTime timestamp;

    private ChatMessageItem(Message message, Utilizator sender, String text,
                            Message reply, LocalDateTime timestamp, DeliveryState state) {
        this.message = message;
        this.sender = sender;
        this.text = text;
        this.reply = reply;
        this.timestamp = timestamp;
        this.state = state;
    }

    /**
     * Creates a placeholder item immediately shown while sending asynchronously.
     */
    public static ChatMessageItem sending(Utilizator sender, String text, Message reply) {
        return new ChatMessageItem(null, sender, text, reply, null, DeliveryState.SENDING);
    }

    /**
     * Creates an item for an already persisted message.
     */
    public static ChatMessageItem sent(Message message) {
        return new ChatMessageItem(message, message.getFrom(), message.getText(),
                message.getReply(), message.getDate(), DeliveryState.SENT);
    }

    /**
     * Marks this item as successfully persisted and updates its timestamp.
     */
    public void markSent(Message persistedMessage) {
        this.message = persistedMessage;
        this.timestamp = persistedMessage.getDate();
        this.state = DeliveryState.SENT;
    }

    /**
     * Marks this item as failed to send.
     */
    public void markFailed() {
        this.state = DeliveryState.FAILED;
    }

    public Message getMessage() {
        return message;
    }

    public DeliveryState getState() {
        return state;
    }

    public Utilizator getSender() {
        return sender;
    }

    public String getText() {
        return text;
    }

    public Message getReply() {
        return reply;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }
}