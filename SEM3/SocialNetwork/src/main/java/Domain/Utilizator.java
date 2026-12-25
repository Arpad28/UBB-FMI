package Domain;

import java.util.Objects;

/**
 * Represents a social network user with authentication credentials.
 */
public class Utilizator extends Entity<Long> {
    private String firstName;
    private String lastName;
    private String username;
    private String parola;

    public Utilizator(String firstName, String lastName) {
        this(firstName, lastName, null, null);
    }

    public Utilizator(String firstName, String lastName, String username, String parola) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.username = username;
        this.parola = parola;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getParola() {
        return parola;
    }

    public void setParola(String parola) {
        this.parola = parola;
    }

    @Override
    public String toString() {
        return firstName + " " + lastName + (username != null ? " (@" + username + ")" : "");
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Utilizator that)) return false;
        return Objects.equals(getId(), that.getId())
                && Objects.equals(firstName, that.firstName)
                && Objects.equals(lastName, that.lastName);
    }

    @Override
    public int hashCode() {
        return Objects.hash(getId(), firstName, lastName);
    }
}