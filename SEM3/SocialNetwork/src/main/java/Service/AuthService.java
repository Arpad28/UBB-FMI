package Service;

import Domain.Utilizator;
import Repository.UtilizatorDbRepository;
import utils.PasswordHasher;

/**
 * Service responsible for authenticating users by username and SHA-256 hashed password.
 */
public class AuthService {
    private final UtilizatorDbRepository repoUtilizatori;

    /**
     * Constructs AuthService.
     *
     * @param repoUtilizatori database repository for users
     */
    public AuthService(UtilizatorDbRepository repoUtilizatori) {
        this.repoUtilizatori = repoUtilizatori;
    }

    /**
     * Verifies user credentials against the database.
     *
     * @param username      the username entered by the user
     * @param plainPassword the raw password entered by the user
     * @return the authenticated Utilizator entity
     * @throws IllegalArgumentException if credentials are empty or invalid
     */
    public Utilizator authenticate(String username, String plainPassword) {
        if (username == null || username.isBlank() || plainPassword == null || plainPassword.isBlank()) {
            throw new IllegalArgumentException("Introdu username-ul si parola!");
        }
        Utilizator user = repoUtilizatori.findByUsername(username.trim())
                .orElseThrow(() -> new IllegalArgumentException("Username sau parola incorecta!"));

        String hashedInput = PasswordHasher.hash(plainPassword);
        if (!hashedInput.equals(user.getParola())) {
            throw new IllegalArgumentException("Username sau parola incorecta!");
        }
        return user;
    }
}