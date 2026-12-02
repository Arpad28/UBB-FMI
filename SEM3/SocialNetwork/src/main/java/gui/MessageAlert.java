package gui;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.stage.Stage;

import java.util.Optional;

/**
 * Utility class for displaying JavaFX Alert dialogs (info, error, confirmation).
 */
public class MessageAlert {

    /**
     * Shows an informational or warning alert dialog.
     *
     * @param owner  owner window (may be null)
     * @param type   alert type
     * @param header header title
     * @param text   message body
     */
    public static void showMessage(Stage owner, Alert.AlertType type, String header, String text) {
        Alert alert = new Alert(type);
        alert.setHeaderText(header);
        alert.setContentText(text);
        if (owner != null) {
            alert.initOwner(owner);
        }
        alert.showAndWait();
    }

    /**
     * Shows an error alert dialog with a specific message.
     *
     * @param owner owner window (may be null)
     * @param text  error message
     */
    public static void showErrorMessage(Stage owner, String text) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Eroare");
        alert.setHeaderText("A aparut o eroare");
        alert.setContentText(text);
        if (owner != null) {
            alert.initOwner(owner);
        }
        alert.showAndWait();
    }

    /**
     * Shows a confirmation dialog and returns true if the user clicked OK.
     *
     * @param owner  owner window (may be null)
     * @param header header title
     * @param text   confirmation prompt
     * @return true if confirmed, false otherwise
     */
    public static boolean showConfirmation(Stage owner, String header, String text) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirmare");
        alert.setHeaderText(header);
        alert.setContentText(text);
        if (owner != null) {
            alert.initOwner(owner);
        }
        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == ButtonType.OK;
    }
}