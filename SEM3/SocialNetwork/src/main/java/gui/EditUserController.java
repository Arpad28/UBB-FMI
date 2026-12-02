package gui;

import Domain.Utilizator;
import Domain.validators.ValidationException;
import Repository.RepositoryException;
import Service.ReteaService;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

/**
 * Controller for the Add/Edit User modal window.
 */
public class EditUserController {
    @FXML
    private TextField txtFirstName;
    @FXML
    private TextField txtLastName;

    private ReteaService service;
    private Stage dialogStage;
    private Utilizator user;

    /**
     * Initializes the controller with the service, dialog stage, and optional user to edit.
     *
     * @param service     the social network service
     * @param dialogStage the modal stage
     * @param user        the user to edit, or null when adding a new user
     */
    public void setService(ReteaService service, Stage dialogStage, Utilizator user) {
        this.service = service;
        this.dialogStage = dialogStage;
        this.user = user;
        if (user != null) {
            txtFirstName.setText(user.getFirstName());
            txtLastName.setText(user.getLastName());
        }
    }

    /**
     * Handles the Save button click for either adding or updating a user.
     */
    @FXML
    private void handleSave() {
        String firstName = txtFirstName.getText().trim();
        String lastName = txtLastName.getText().trim();

        try {
            if (user == null) {
                service.addUtilizator(firstName, lastName);
                MessageAlert.showMessage(dialogStage, Alert.AlertType.INFORMATION,
                        "Succes", "Utilizatorul a fost adaugat!");
            } else {
                service.updateUtilizator(user.getId(), firstName, lastName);
                MessageAlert.showMessage(dialogStage, Alert.AlertType.INFORMATION,
                        "Succes", "Utilizatorul a fost modificat!");
            }
            dialogStage.close();
        } catch (ValidationException | RepositoryException | IllegalArgumentException e) {
            MessageAlert.showErrorMessage(dialogStage, e.getMessage());
        }
    }

    /**
     * Closes the dialog without saving changes.
     */
    @FXML
    private void handleCancel() {
        dialogStage.close();
    }
}