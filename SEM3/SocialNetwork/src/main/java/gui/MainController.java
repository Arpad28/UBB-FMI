package gui;

import Domain.CererePrietenie;
import Domain.FriendRequestStatus;
import Domain.Utilizator;
import Domain.validators.ValidationException;
import Repository.RepositoryException;
import Service.RaportService;
import Service.ReteaService;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.Modality;
import javafx.stage.Stage;
import util.paging.Page;
import util.paging.Pageable;
import utils.observer.EntityChangeEvent;
import utils.observer.Observer;

import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.StreamSupport;

/**
 * Main GUI controller managing paginated users, friends, friend requests, and reports navigation.
 */
public class MainController implements Observer<EntityChangeEvent> {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @FXML private TableView<Utilizator> usersTable;
    @FXML private TableColumn<Utilizator, Long> colUserId;
    @FXML private TableColumn<Utilizator, String> colUserFirstName;
    @FXML private TableColumn<Utilizator, String> colUserLastName;
    @FXML private Button btnPrevUsers;
    @FXML private Button btnNextUsers;
    @FXML private Label lblUsersPage;

    @FXML private Label lblSelectedUser;

    @FXML private TableView<Utilizator> friendsTable;
    @FXML private TableColumn<Utilizator, Long> colFriendId;
    @FXML private TableColumn<Utilizator, String> colFriendFirstName;
    @FXML private TableColumn<Utilizator, String> colFriendLastName;
    @FXML private Button btnPrevFriends;
    @FXML private Button btnNextFriends;
    @FXML private Label lblFriendsPage;

    @FXML private TextField txtTargetUserId;

    @FXML private TableView<CererePrietenie> requestsTable;
    @FXML private TableColumn<CererePrietenie, Long> colReqId;
    @FXML private TableColumn<CererePrietenie, String> colReqFrom;
    @FXML private TableColumn<CererePrietenie, String> colReqStatus;
    @FXML private TableColumn<CererePrietenie, String> colReqDate;

    private final ObservableList<Utilizator> usersModel = FXCollections.observableArrayList();
    private final ObservableList<Utilizator> friendsModel = FXCollections.observableArrayList();
    private final ObservableList<CererePrietenie> requestsModel = FXCollections.observableArrayList();

    private ReteaService service;
    private RaportService raportService;
    private Stage primaryStage;
    private int pageSize = 2;

    private int currentUsersPage = 0;
    private int totalUsersPages = 0;

    private int currentFriendsPage = 0;
    private int totalFriendsPages = 0;

    private Utilizator selectedUser;

    /**
     * Configures table columns and selection listeners after FXML injection.
     */
    @FXML
    public void initialize() {
        colUserId.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().getId()));
        colUserFirstName.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getFirstName()));
        colUserLastName.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getLastName()));
        usersTable.setItems(usersModel);

        colFriendId.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().getId()));
        colFriendFirstName.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getFirstName()));
        colFriendLastName.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getLastName()));
        friendsTable.setItems(friendsModel);

        colReqId.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().getId()));
        colReqFrom.setCellValueFactory(cell -> {
            Utilizator from = cell.getValue().getFrom();
            return new SimpleStringProperty(from.getFirstName() + " " + from.getLastName() + " (ID " + from.getId() + ")");
        });
        colReqStatus.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getStatus().name()));
        colReqDate.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getDate().format(DATE_FORMATTER)));
        requestsTable.setItems(requestsModel);

        usersTable.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                selectedUser = newVal;
                currentFriendsPage = 0;
                lblSelectedUser.setText("Utilizator curent: " + selectedUser.getFirstName() + " "
                        + selectedUser.getLastName() + " (ID " + selectedUser.getId() + ")");
                loadFriendsPage();
                loadRequests();
            }
        });
    }

    /**
     * Injects the services, primary stage, and page size, then registers as observer and loads data.
     *
     * @param service       the social network service
     * @param raportService the reports service
     * @param primaryStage  the main application stage
     * @param pageSize      number of items per page from config.properties
     */
    public void setService(ReteaService service, RaportService raportService, Stage primaryStage, int pageSize) {
        this.service = service;
        this.raportService = raportService;
        this.primaryStage = primaryStage;
        this.pageSize = pageSize;
        this.service.addObserver(this);
        loadUsersPage();
    }

    /**
     * Called automatically when the service emits a change event.
     *
     * @param event the change event
     */
    @Override
    public void update(EntityChangeEvent event) {
        loadUsersPage();
        if (selectedUser != null) {
            loadFriendsPage();
            loadRequests();
        }
    }

    private void loadUsersPage() {
        try {
            Page<Utilizator> page = service.getUtilizatoriOnPage(new Pageable(currentUsersPage, pageSize));
            int totalElements = page.getTotalNumberOfElements();
            totalUsersPages = (int) Math.ceil((double) totalElements / pageSize);

            if (totalUsersPages > 0 && currentUsersPage >= totalUsersPages) {
                currentUsersPage = totalUsersPages - 1;
                page = service.getUtilizatoriOnPage(new Pageable(currentUsersPage, pageSize));
            }

            List<Utilizator> list = StreamSupport.stream(page.getElementsOnPage().spliterator(), false).toList();
            usersModel.setAll(list);

            int shownPage = totalUsersPages == 0 ? 0 : currentUsersPage + 1;
            lblUsersPage.setText(String.format("Pagina %d din %d", shownPage, totalUsersPages));
            btnPrevUsers.setDisable(currentUsersPage <= 0);
            btnNextUsers.setDisable(currentUsersPage + 1 >= totalUsersPages);
        } catch (RepositoryException | IllegalArgumentException | UnsupportedOperationException e) {
            MessageAlert.showErrorMessage(primaryStage, e.getMessage());
        }
    }

    private void loadFriendsPage() {
        if (selectedUser == null) {
            friendsModel.clear();
            lblFriendsPage.setText("Pagina 0 din 0");
            return;
        }
        try {
            Page<Utilizator> page = service.getPrieteniOnPage(selectedUser.getId(), new Pageable(currentFriendsPage, pageSize));
            int totalElements = page.getTotalNumberOfElements();
            totalFriendsPages = (int) Math.ceil((double) totalElements / pageSize);

            if (totalFriendsPages > 0 && currentFriendsPage >= totalFriendsPages) {
                currentFriendsPage = totalFriendsPages - 1;
                page = service.getPrieteniOnPage(selectedUser.getId(), new Pageable(currentFriendsPage, pageSize));
            }

            List<Utilizator> list = StreamSupport.stream(page.getElementsOnPage().spliterator(), false).toList();
            friendsModel.setAll(list);

            int shownPage = totalFriendsPages == 0 ? 0 : currentFriendsPage + 1;
            lblFriendsPage.setText(String.format("Pagina %d din %d", shownPage, totalFriendsPages));
            btnPrevFriends.setDisable(currentFriendsPage <= 0);
            btnNextFriends.setDisable(currentFriendsPage + 1 >= totalFriendsPages);
        } catch (RepositoryException | IllegalArgumentException | UnsupportedOperationException e) {
            friendsModel.clear();
            lblFriendsPage.setText("Pagina 0 din 0");
        }
    }

    private void loadRequests() {
        if (selectedUser == null) {
            requestsModel.clear();
            return;
        }
        try {
            requestsModel.setAll(service.getCereriPrimite(selectedUser.getId()));
        } catch (RepositoryException | IllegalArgumentException | UnsupportedOperationException e) {
            MessageAlert.showErrorMessage(primaryStage, e.getMessage());
        }
    }

    @FXML
    private void handlePrevUsers() {
        if (currentUsersPage > 0) {
            currentUsersPage--;
            loadUsersPage();
        }
    }

    @FXML
    private void handleNextUsers() {
        if (currentUsersPage + 1 < totalUsersPages) {
            currentUsersPage++;
            loadUsersPage();
        }
    }

    @FXML
    private void handlePrevFriends() {
        if (currentFriendsPage > 0) {
            currentFriendsPage--;
            loadFriendsPage();
        }
    }

    @FXML
    private void handleNextFriends() {
        if (currentFriendsPage + 1 < totalFriendsPages) {
            currentFriendsPage++;
            loadFriendsPage();
        }
    }

    @FXML
    private void handleAddUser() {
        openEditUserDialog(null);
    }

    @FXML
    private void handleEditUser() {
        Utilizator selected = usersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            MessageAlert.showErrorMessage(primaryStage, "Selecteaza un utilizator din tabel pentru modificare!");
            return;
        }
        openEditUserDialog(selected);
    }

    @FXML
    private void handleDeleteUser() {
        Utilizator selected = usersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            MessageAlert.showErrorMessage(primaryStage, "Selecteaza un utilizator din tabel pentru stergere!");
            return;
        }
        boolean confirmed = MessageAlert.showConfirmation(
                primaryStage,
                "Confirmare stergere",
                "Sigur doresti sa stergi utilizatorul " + selected.getFirstName() + " " + selected.getLastName() + "?"
        );
        if (!confirmed) {
            return;
        }
        try {
            service.removeUtilizator(selected.getId());
            if (selectedUser != null && selectedUser.getId().equals(selected.getId())) {
                selectedUser = null;
                lblSelectedUser.setText("Utilizator curent: niciunul selectat");
                friendsModel.clear();
                requestsModel.clear();
                lblFriendsPage.setText("Pagina 0 din 0");
            }
            MessageAlert.showMessage(primaryStage, Alert.AlertType.INFORMATION, "Succes", "Utilizatorul a fost sters!");
        } catch (ValidationException | RepositoryException | IllegalArgumentException e) {
            MessageAlert.showErrorMessage(primaryStage, e.getMessage());
        }
    }

    private void openEditUserDialog(Utilizator user) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/edit-user-view.fxml"));
            Stage dialogStage = new Stage();
            dialogStage.setTitle(user == null ? "Adauga utilizator" : "Modifica utilizator");
            dialogStage.initModality(Modality.WINDOW_MODAL);
            dialogStage.initOwner(primaryStage);
            dialogStage.setScene(new Scene(loader.load()));

            EditUserController controller = loader.getController();
            controller.setService(service, dialogStage, user);

            dialogStage.showAndWait();
        } catch (IOException e) {
            MessageAlert.showErrorMessage(primaryStage, "Nu s-a putut deschide fereastra de editare: " + e.getMessage());
        }
    }

    /**
     * Opens the Reports modal window for the currently selected user.
     */
    @FXML
    private void handleOpenReports() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/reports-view.fxml"));
            Stage reportsStage = new Stage();
            reportsStage.setTitle("Rapoarte Retea de Socializare");
            reportsStage.initModality(Modality.WINDOW_MODAL);
            reportsStage.initOwner(primaryStage);
            reportsStage.setScene(new Scene(loader.load()));

            ReportsController controller = loader.getController();
            controller.setService(raportService, selectedUser, reportsStage);

            reportsStage.showAndWait();
        } catch (IOException e) {
            MessageAlert.showErrorMessage(primaryStage, "Nu s-a putut deschide fereastra de rapoarte: " + e.getMessage());
        }
    }

    @FXML
    private void handleSendRequest() {
        if (selectedUser == null) {
            MessageAlert.showErrorMessage(primaryStage, "Selecteaza mai intai utilizatorul curent din tabel!");
            return;
        }
        try {
            Long targetId = Long.parseLong(txtTargetUserId.getText().trim());
            service.trimiteCererePrietenie(selectedUser.getId(), targetId);
            txtTargetUserId.clear();
            MessageAlert.showMessage(primaryStage, Alert.AlertType.INFORMATION, "Succes", "Cererea de prietenie a fost trimisa!");
        } catch (NumberFormatException e) {
            MessageAlert.showErrorMessage(primaryStage, "ID-ul destinatarului trebuie sa fie un numar intreg valid!");
        } catch (ValidationException | RepositoryException | IllegalArgumentException e) {
            MessageAlert.showErrorMessage(primaryStage, e.getMessage());
        }
    }

    @FXML
    private void handleApproveRequest() {
        respondToSelectedRequest(FriendRequestStatus.APPROVED);
    }

    @FXML
    private void handleRejectRequest() {
        respondToSelectedRequest(FriendRequestStatus.REJECTED);
    }

    private void respondToSelectedRequest(FriendRequestStatus status) {
        if (selectedUser == null) {
            MessageAlert.showErrorMessage(primaryStage, "Selecteaza mai intai utilizatorul curent!");
            return;
        }
        CererePrietenie selectedReq = requestsTable.getSelectionModel().getSelectedItem();
        if (selectedReq == null) {
            MessageAlert.showErrorMessage(primaryStage, "Selecteaza o cerere din tabelul de cereri primite!");
            return;
        }
        try {
            service.raspundeCererePrietenie(selectedReq.getId(), selectedUser.getId(), status);
            MessageAlert.showMessage(primaryStage, Alert.AlertType.INFORMATION,
                    "Succes", "Cererea a fost marcata ca " + status.name() + "!");
        } catch (ValidationException | RepositoryException | IllegalArgumentException e) {
            MessageAlert.showErrorMessage(primaryStage, e.getMessage());
        }
    }
}