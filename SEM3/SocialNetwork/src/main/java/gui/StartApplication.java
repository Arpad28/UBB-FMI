package gui;

import Domain.CererePrietenie;
import Domain.Prietenie;
import Domain.Tuple;
import Domain.Utilizator;
import Domain.validators.CererePrietenieValidator;
import Domain.validators.PrietenieValidator;
import Domain.validators.UtilizatorValidator;
import Domain.validators.ValidationException;
import Domain.validators.Validator;
import Repository.MessageDbRepository;
import Repository.Repository;
import Repository.RepositoryException;
import Repository.RepositoryFactory;
import Repository.UtilizatorDbRepository;
import Service.AuthService;
import Service.MessageService;
import Service.RaportService;
import Service.ReteaService;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * JavaFX application entry point. Creates repositories, services, and a shared ExecutorService,
 * then opens the login window.
 */
public class StartApplication extends Application {

    private ExecutorService executor;

    /**
     * Initializes repositories, services, and displays the login stage.
     *
     * @param primaryStage the primary stage provided by JavaFX
     */
    @Override
    public void start(Stage primaryStage) {
        try {
            executor = Executors.newFixedThreadPool(4);

            Validator<Utilizator> userValidator = new UtilizatorValidator()
                    .andThen(u -> {
                        if (u.getFirstName().length() < 2 || u.getLastName().length() < 2) {
                            throw new ValidationException("Numele si prenumele trebuie sa aiba cel putin 2 caractere!");
                        }
                    });
            Validator<Prietenie> prietenieValidator = new PrietenieValidator();
            Validator<CererePrietenie> cerereValidator = new CererePrietenieValidator();

            RepositoryFactory factory = RepositoryFactory.getInstance();
            Repository<Long, Utilizator> repoUtilizatori = factory.createUtilizatorRepository(userValidator);
            Repository<Tuple<Long, Long>, Prietenie> repoPrietenii = factory.createPrietenieRepository(prietenieValidator);
            Repository<Long, CererePrietenie> repoCereri = factory.createCererePrietenieRepository(cerereValidator);
            MessageDbRepository repoMessages = factory.createMessageRepository();

            ReteaService reteaService = new ReteaService(repoUtilizatori, repoPrietenii, repoCereri);
            RaportService raportService = new RaportService(repoUtilizatori, repoPrietenii, repoCereri);
            MessageService messageService = new MessageService(repoMessages, repoUtilizatori, repoPrietenii, executor);
            AuthService authService = new AuthService((UtilizatorDbRepository) repoUtilizatori);

            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/login-view.fxml"));
            Scene scene = new Scene(loader.load());

            LoginController controller = loader.getController();
            controller.setServices(authService, reteaService, messageService, raportService,
                    primaryStage, factory.getPageSize());

            primaryStage.setTitle("Autentificare - Retea de Socializare");
            primaryStage.setScene(scene);
            primaryStage.show();
        } catch (IOException | RepositoryException | IllegalArgumentException e) {
            MessageAlert.showErrorMessage(primaryStage, "Eroare la pornirea aplicatiei: " + e.getMessage());
        }
    }

    /**
     * Shuts down the shared ExecutorService cleanly when the application exits.
     */
    @Override
    public void stop() {
        if (executor != null && !executor.isShutdown()) {
            executor.shutdown();
        }
    }

    /**
     * Launches the JavaFX application.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}