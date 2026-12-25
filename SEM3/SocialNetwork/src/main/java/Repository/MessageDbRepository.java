package Repository;

import Domain.Message;
import Domain.Utilizator;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * PostgreSQL JDBC repository for chat messages and their recipients.
 */
public class MessageDbRepository {
    private final String url;
    private final String username;
    private final String password;

    /**
     * Constructs a MessageDbRepository.
     *
     * @param url      JDBC connection URL
     * @param username database username
     * @param password database password
     */
    public MessageDbRepository(String url, String username, String password) {
        this.url = url;
        this.username = username;
        this.password = password;
    }

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, username, password);
    }

    /**
     * Persists a message and all of its recipients in a single database transaction.
     *
     * @param message message to save
     * @return the saved message with its generated ID populated
     */
    public Message save(Message message) {
        String insertMsgSql = "INSERT INTO messages (from_id, text, date, reply_to) VALUES (?, ?, ?, ?)";
        String insertRecSql = "INSERT INTO message_recipients (message_id, to_id) VALUES (?, ?)";

        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement psMsg = conn.prepareStatement(insertMsgSql, Statement.RETURN_GENERATED_KEYS)) {
                psMsg.setLong(1, message.getFrom().getId());
                psMsg.setString(2, message.getText());
                psMsg.setTimestamp(3, Timestamp.valueOf(message.getDate()));
                if (message.getReply() != null && message.getReply().getId() != null) {
                    psMsg.setLong(4, message.getReply().getId());
                } else {
                    psMsg.setNull(4, Types.BIGINT);
                }
                psMsg.executeUpdate();

                try (ResultSet keys = psMsg.getGeneratedKeys()) {
                    if (keys.next()) {
                        message.setId(keys.getLong(1));
                    } else {
                        throw new RepositoryException("Nu s-a putut obtine ID-ul mesajului salvat!");
                    }
                }

                try (PreparedStatement psRec = conn.prepareStatement(insertRecSql)) {
                    for (Utilizator recipient : message.getTo()) {
                        psRec.setLong(1, message.getId());
                        psRec.setLong(2, recipient.getId());
                        psRec.addBatch();
                    }
                    psRec.executeBatch();
                }

                conn.commit();
                return message;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RepositoryException("Eroare la salvarea mesajului in baza de date: " + e.getMessage());
        }
    }

    /**
     * Finds a single message by ID along with its sender, recipients, and optional reply target.
     *
     * @param messageId the message ID
     * @return Optional containing the message if found
     */
    public Optional<Message> findOne(Long messageId) {
        String sql = """
                SELECT m.id AS m_id, m.text AS m_text, m.date AS m_date, m.reply_to AS m_reply_to,
                       fu.id AS f_id, fu.first_name AS f_fn, fu.last_name AS f_ln, fu.username AS f_un,
                       tu.id AS t_id, tu.first_name AS t_fn, tu.last_name AS t_ln, tu.username AS t_un,
                       rm.text AS r_text, rm.date AS r_date,
                       rfu.id AS rf_id, rfu.first_name AS rf_fn, rfu.last_name AS rf_ln, rfu.username AS rf_un
                FROM messages m
                JOIN users fu ON m.from_id = fu.id
                JOIN message_recipients mr ON m.id = mr.message_id
                JOIN users tu ON mr.to_id = tu.id
                LEFT JOIN messages rm ON m.reply_to = rm.id
                LEFT JOIN users rfu ON rm.from_id = rfu.id
                WHERE m.id = ?
                """;

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, messageId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Message> list = extractMessages(rs);
                return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
            }
        } catch (SQLException e) {
            throw new RepositoryException("Eroare la cautarea mesajului: " + e.getMessage());
        }
    }

    /**
     * Loads the chronological conversation between two users using a single SQL SELECT.
     *
     * @param user1Id first user ID
     * @param user2Id second user ID
     * @return list of messages exchanged between the two users, ordered chronologically
     */
    public List<Message> findConversation(Long user1Id, Long user2Id) {
        String sql = """
                SELECT m.id AS m_id, m.text AS m_text, m.date AS m_date, m.reply_to AS m_reply_to,
                       fu.id AS f_id, fu.first_name AS f_fn, fu.last_name AS f_ln, fu.username AS f_un,
                       tu.id AS t_id, tu.first_name AS t_fn, tu.last_name AS t_ln, tu.username AS t_un,
                       rm.text AS r_text, rm.date AS r_date,
                       rfu.id AS rf_id, rfu.first_name AS rf_fn, rfu.last_name AS rf_ln, rfu.username AS rf_un
                FROM messages m
                JOIN users fu ON m.from_id = fu.id
                JOIN message_recipients mr ON m.id = mr.message_id
                JOIN users tu ON mr.to_id = tu.id
                LEFT JOIN messages rm ON m.reply_to = rm.id
                LEFT JOIN users rfu ON rm.from_id = rfu.id
                WHERE (m.from_id = ? AND mr.to_id = ?)
                   OR (m.from_id = ? AND mr.to_id = ?)
                ORDER BY m.date ASC, m.id ASC
                """;

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, user1Id);
            ps.setLong(2, user2Id);
            ps.setLong(3, user2Id);
            ps.setLong(4, user1Id);
            try (ResultSet rs = ps.executeQuery()) {
                return extractMessages(rs);
            }
        } catch (SQLException e) {
            throw new RepositoryException("Eroare la incarcarea conversatiei: " + e.getMessage());
        }
    }

    private List<Message> extractMessages(ResultSet rs) throws SQLException {
        Map<Long, MessageBuilder> builders = new LinkedHashMap<>();
        while (rs.next()) {
            Long msgId = rs.getLong("m_id");
            MessageBuilder builder = builders.get(msgId);
            if (builder == null) {
                Utilizator from = new Utilizator(
                        rs.getString("f_fn"),
                        rs.getString("f_ln"),
                        rs.getString("f_un"),
                        null
                );
                from.setId(rs.getLong("f_id"));

                Message replyMsg = null;
                long replyId = rs.getLong("m_reply_to");
                if (!rs.wasNull()) {
                    Utilizator replyFrom = new Utilizator(
                            rs.getString("rf_fn"),
                            rs.getString("rf_ln"),
                            rs.getString("rf_un"),
                            null
                    );
                    replyFrom.setId(rs.getLong("rf_id"));
                    Timestamp rTs = rs.getTimestamp("r_date");
                    LocalDateTime rDate = rTs != null ? rTs.toLocalDateTime() : null;
                    replyMsg = new Message(replyFrom, List.of(), rs.getString("r_text"), rDate, null);
                    replyMsg.setId(replyId);
                }

                LocalDateTime date = rs.getTimestamp("m_date").toLocalDateTime();
                builder = new MessageBuilder(msgId, from, rs.getString("m_text"), date, replyMsg);
                builders.put(msgId, builder);
            }

            Utilizator to = new Utilizator(
                    rs.getString("t_fn"),
                    rs.getString("t_ln"),
                    rs.getString("t_un"),
                    null
            );
            to.setId(rs.getLong("t_id"));
            builder.recipients.add(to);
        }

        List<Message> result = new ArrayList<>();
        for (MessageBuilder b : builders.values()) {
            Message msg = new Message(b.from, b.recipients, b.text, b.date, b.reply);
            msg.setId(b.id);
            result.add(msg);
        }
        return result;
    }

    private static class MessageBuilder {
        final Long id;
        final Utilizator from;
        final String text;
        final LocalDateTime date;
        final Message reply;
        final List<Utilizator> recipients = new ArrayList<>();

        MessageBuilder(Long id, Utilizator from, String text, LocalDateTime date, Message reply) {
            this.id = id;
            this.from = from;
            this.text = text;
            this.date = date;
            this.reply = reply;
        }
    }
}