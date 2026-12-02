package Domain.validators;

import Domain.CererePrietenie;

/**
 * Validator for CererePrietenie entities.
 */
public class CererePrietenieValidator implements Validator<CererePrietenie> {

    /**
     * Validates a friend request entity.
     *
     * @param entity the friend request to validate
     * @throws ValidationException if sender, recipient, status, or date are invalid
     */
    @Override
    public void validate(CererePrietenie entity) throws ValidationException {
        if (entity == null) {
            throw new ValidationException("Cererea de prietenie nu poate fi null!");
        }
        if (entity.getFrom() == null || entity.getFrom().getId() == null) {
            throw new ValidationException("Expeditorul cererii este invalid!");
        }
        if (entity.getTo() == null || entity.getTo().getId() == null) {
            throw new ValidationException("Destinatarul cererii este invalid!");
        }
        if (entity.getFrom().getId().equals(entity.getTo().getId())) {
            throw new ValidationException("Nu poti trimite o cerere de prietenie tie insuti!");
        }
        if (entity.getStatus() == null) {
            throw new ValidationException("Statusul cererii nu poate fi null!");
        }
        if (entity.getDate() == null) {
            throw new ValidationException("Data cererii nu poate fi null!");
        }
    }
}