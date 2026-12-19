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
import Repository.Repository;
import Repository.RepositoryException;
import Repository.RepositoryFactory;
import Service.RaportService;
import Service.ReteaService;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

/**
 * JavaFX application entry point. Builds repositories and services via RepositoryFactory
 * and injects them into the main GUI controller.
 */
public class StartApplication extends Application {

    /**
     * Initializes the services and displays the primary JavaFX window.
     *
     * @param primaryStage the primary stage provided by JavaFX
     */
    @Override
    public void start(Stage primaryStage) {
        try {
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

            ReteaService service = new ReteaService(repoUtilizatori, repoPrietenii, repoCereri);
            RaportService raportService = new RaportService(repoUtilizatori, repoPrietenii, repoCereri);

            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/main-view.fxml"));
            Scene scene = new Scene(loader.load());

            MainController controller = loader.getController();
            controller.setService(service, raportService, primaryStage, factory.getPageSize());

            primaryStage.setTitle("Retea de Socializare - Lab 8");
            primaryStage.setScene(scene);
            primaryStage.show();
        } catch (IOException | RepositoryException | IllegalArgumentException e) {
            MessageAlert.showErrorMessage(primaryStage, "Eroare la pornirea aplicatiei: " + e.getMessage());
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