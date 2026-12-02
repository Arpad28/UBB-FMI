package Repository;

import Domain.CererePrietenie;
import Domain.FriendRequestStatus;
import Domain.Utilizator;
import Domain.validators.Validator;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC repository implementation for CererePrietenie entities persisted in PostgreSQL.
 */
public class CererePrietenieDbRepository implements Repository<Long, CererePrietenie> {
    private final Validator<CererePrietenie> validator;
    private final String url;
    private final String user;
    private final String password;

    private static final String BASE_SELECT = """
            SELECT fr.id, fr.status, fr.date,
                   u1.id AS from_id, u1.first_name AS from_first, u1.last_name AS from_last,
                   u2.id AS to_id, u2.first_name AS to_first, u2.last_name AS to_last
            FROM friend_requests fr
            JOIN users u1 ON fr.from_id = u1.id
            JOIN users u2 ON fr.to_id = u2.id
            """;

    /**
     * Constructs a CererePrietenieDbRepository with database connection parameters.
     *
     * @param validator validator for CererePrietenie entities
     * @param url       JDBC connection URL
     * @param user      database username
     * @param password  database password
     */
    public CererePrietenieDbRepository(Validator<CererePrietenie> validator, String url, String user, String password) {
        this.validator = validator;
        this.url = url;
        this.user = user;
        this.password = password;
    }

    /**
     * Reconstructs a CererePrietenie entity from the current ResultSet row.
     *
     * @param rs active ResultSet
     * @return reconstructed CererePrietenie
     * @throws SQLException if a database access error occurs
     */
    private CererePrietenie extractRequest(ResultSet rs) throws SQLException {
        Long id = rs.getLong("id");
        FriendRequestStatus status = FriendRequestStatus.valueOf(rs.getString("status"));
        LocalDateTime date = rs.getTimestamp("date").toLocalDateTime();

        Utilizator from = new Utilizator(rs.getString("from_first"), rs.getString("from_last"));
        from.setId(rs.getLong("from_id"));

        Utilizator to = new Utilizator(rs.getString("to_first"), rs.getString("to_last"));
        to.setId(rs.getLong("to_id"));

        CererePrietenie req = new CererePrietenie(from, to, status, date);
        req.setId(id);
        return req;
    }

    /**
     * Finds a friend request by its ID.
     *
     * @param id the ID of the friend request
     * @return an Optional containing the request if found
     */
    @Override
    public Optional<CererePrietenie> findOne(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("ID-ul cererii nu poate fi null!");
        }
        String sql = BASE_SELECT + " WHERE fr.id = ?";
        try (Connection conn = DriverManager.getConnection(url, user, password);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(extractRequest(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new RepositoryException("Eroare DB la cautarea cererii: " + e.getMessage(), e);
        }
    }

    /**
     * Retrieves all friend requests from the database.
     *
     * @return an Iterable of all friend requests
     */
    @Override
    public Iterable<CererePrietenie> findAll() {
        List<CererePrietenie> list = new ArrayList<>();
        String sql = BASE_SELECT + " ORDER BY fr.date DESC";
        try (Connection conn = DriverManager.getConnection(url, user, password);
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(extractRequest(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new RepositoryException("Eroare DB la incarcarea cererilor: " + e.getMessage(), e);
        }
    }

    /**
     * Persists a new friend request and populates its generated ID.
     *
     * @param entity the friend request to save
     * @return Optional.empty() if saved successfully
     */
    @Override
    public Optional<CererePrietenie> save(CererePrietenie entity) {
        if (entity == null) {
            throw new IllegalArgumentException("Cererea nu poate fi null!");
        }
        validator.validate(entity);

        String sql = "INSERT INTO friend_requests (from_id, to_id, status, date) VALUES (?, ?, ?, ?)";
        try (Connection conn = DriverManager.getConnection(url, user, password);
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, entity.getFrom().getId());
            ps.setLong(2, entity.getTo().getId());
            ps.setString(3, entity.getStatus().name());
            ps.setTimestamp(4, Timestamp.valueOf(entity.getDate()));

            int affected = ps.executeUpdate();
            if (affected == 0) {
                return Optional.of(entity);
            }
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    entity.setId(keys.getLong(1));
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new RepositoryException("Eroare DB la salvarea cererii: " + e.getMessage(), e);
        }
    }

    /**
     * Deletes a friend request by its ID.
     *
     * @param id the ID of the request to delete
     * @return an Optional containing the deleted request if it existed
     */
    @Override
    public Optional<CererePrietenie> delete(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("ID-ul cererii nu poate fi null!");
        }
        Optional<CererePrietenie> existing = findOne(id);
        if (existing.isEmpty()) {
            return Optional.empty();
        }
        String sql = "DELETE FROM friend_requests WHERE id = ?";
        try (Connection conn = DriverManager.getConnection(url, user, password);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            int affected = ps.executeUpdate();
            return affected > 0 ? existing : Optional.empty();
        } catch (SQLException e) {
            throw new RepositoryException("Eroare DB la stergerea cererii: " + e.getMessage(), e);
        }
    }

    /**
     * Updates the status of an existing friend request.
     *
     * @param entity the friend request with updated fields
     * @return Optional.empty() if updated, or Optional.of(entity) if not found
     */
    @Override
    public Optional<CererePrietenie> update(CererePrietenie entity) {
        if (entity == null || entity.getId() == null) {
            throw new IllegalArgumentException("Cererea si ID-ul nu pot fi null!");
        }
        validator.validate(entity);

        String sql = "UPDATE friend_requests SET status = ? WHERE id = ?";
        try (Connection conn = DriverManager.getConnection(url, user, password);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, entity.getStatus().name());
            ps.setLong(2, entity.getId());
            int affected = ps.executeUpdate();
            return affected > 0 ? Optional.empty() : Optional.of(entity);
        } catch (SQLException e) {
            throw new RepositoryException("Eroare DB la actualizarea cererii: " + e.getMessage(), e);
        }
    }

    /**
     * Retrieves all friend requests received by a specific user.
     *
     * @param userId the ID of the recipient user
     * @return list of received friend requests ordered by newest first
     */
    public List<CererePrietenie> findReceivedByUser(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("ID-ul utilizatorului nu poate fi null!");
        }
        List<CererePrietenie> list = new ArrayList<>();
        String sql = BASE_SELECT + " WHERE fr.to_id = ? ORDER BY fr.date DESC";
        try (Connection conn = DriverManager.getConnection(url, user, password);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(extractRequest(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new RepositoryException("Eroare DB la incarcarea cererilor primite: " + e.getMessage(), e);
        }
    }

    /**
     * Checks whether a PENDING friend request already exists between two users in either direction.
     *
     * @param userId1 first user ID
     * @param userId2 second user ID
     * @return true if a PENDING request exists between the two users, false otherwise
     */
    public boolean existsPendingBetween(Long userId1, Long userId2) {
        String sql = """
                SELECT COUNT(*) AS cnt
                FROM friend_requests
                WHERE status = 'PENDING'
                  AND ((from_id = ? AND to_id = ?) OR (from_id = ? AND to_id = ?))
                """;
        try (Connection conn = DriverManager.getConnection(url, user, password);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId1);
            ps.setLong(2, userId2);
            ps.setLong(3, userId2);
            ps.setLong(4, userId1);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt("cnt") > 0;
            }
        } catch (SQLException e) {
            throw new RepositoryException("Eroare DB la verificarea cererii PENDING: " + e.getMessage(), e);
        }
    }
}