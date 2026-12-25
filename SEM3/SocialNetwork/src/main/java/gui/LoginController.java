package gui;

import Domain.Utilizator;
import Repository.RepositoryException;
import Service.AuthService;
import Service.MessageService;
import Service.RaportService;
import Service.ReteaService;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.io.IOException;

/**
 * Controller for the login window. Stays open so multiple users can log in simultaneously.
 */
public class LoginController {

    @FXML private TextField txtUsername;
    @FXML private PasswordField txtPassword;

    private AuthService authService;
    private ReteaService reteaService;
    private MessageService messageService;
    private RaportService raportService;
    private Stage loginStage;
    private int pageSize;

    /**
     * Injects required services and configuration into the login controller.
     */
    public void setServices(AuthService authService,
                            ReteaService reteaService,
                            MessageService messageService,
                            RaportService raportService,
                            Stage loginStage,
                            int pageSize) {
        this.authService = authService;
        this.reteaService = reteaService;
        this.messageService = messageService;
        this.raportService = raportService;
        this.loginStage = loginStage;
        this.pageSize = pageSize;
    }

    /**
     * Authenticates the user via AuthService and opens a dedicated user window.
     */
    @FXML
    private void handleLogin() {
        String username = txtUsername.getText();
        String password = txtPassword.getText();
        try {
            Utilizator user = authService.authenticate(username, password);
            txtPassword.clear();
            openUserWindow(user);
        } catch (IllegalArgumentException | RepositoryException e) {
            MessageAlert.showErrorMessage(loginStage, e.getMessage());
        }
    }

    private void openUserWindow(Utilizator user) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/user-window-view.fxml"));
            Stage userStage = new Stage();
            userStage.setTitle(user.getFirstName() + " " + user.getLastName() + " (@" + user.getUsername() + ")");
            userStage.setScene(new Scene(loader.load()));

            UserWindowController controller = loader.getController();
            controller.setServices(user, reteaService, messageService, raportService, userStage, pageSize);

            userStage.show();
        } catch (IOException e) {
            MessageAlert.showErrorMessage(loginStage, "Nu s-a putut deschide fereastra utilizatorului: " + e.getMessage());
        }
    }

    /**
     * Opens the Lab 7/8 main management window (optional helper for managing users/reports).
     */
    @FXML
    private void handleOpenAdmin() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/main-view.fxml"));
            Stage adminStage = new Stage();
            adminStage.setTitle("Administrare Retea - Lab 8");
            adminStage.setScene(new Scene(loader.load()));

            MainController controller = loader.getController();
            controller.setService(reteaService, raportService, adminStage, pageSize);

            adminStage.show();
        } catch (IOException e) {
            MessageAlert.showErrorMessage(loginStage, "Nu s-a putut deschide fereastra de administrare: " + e.getMessage());
        }
    }
}