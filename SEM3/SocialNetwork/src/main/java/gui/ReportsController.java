package gui;

import Domain.Utilizator;
import Domain.reports.ActivityItem;
import Domain.reports.FriendSuggestion;
import Domain.reports.MonthlyFriendshipStat;
import Domain.reports.NetworkStats;
import Domain.reports.StatusStat;
import Domain.reports.UserStat;
import Repository.RepositoryException;
import Service.RaportService;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Alert;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.stage.Stage;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Controller for the Reports window containing four tabs (R1-R4).
 */
public class ReportsController {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @FXML private Label lblCurrentUser;

    // R1
    @FXML private DatePicker dpFrom;
    @FXML private DatePicker dpTo;
    @FXML private TableView<ActivityItem> r1Table;
    @FXML private TableColumn<ActivityItem, String> colR1Date;
    @FXML private TableColumn<ActivityItem, String> colR1Type;
    @FXML private TableColumn<ActivityItem, String> colR1Details;
    @FXML private TableColumn<ActivityItem, String> colR1Status;

    // R2
    @FXML private Spinner<Integer> spinnerTopN;
    @FXML private TableView<UserStat> r2Table;
    @FXML private TableColumn<UserStat, Long> colR2Id;
    @FXML private TableColumn<UserStat, String> colR2Name;
    @FXML private TableColumn<UserStat, Long> colR2Count;

    // R3
    @FXML private TableView<FriendSuggestion> r3Table;
    @FXML private TableColumn<FriendSuggestion, Long> colR3Id;
    @FXML private TableColumn<FriendSuggestion, String> colR3Name;
    @FXML private TableColumn<FriendSuggestion, Long> colR3Mutual;

    // R4
    @FXML private PieChart pieRequests;
    @FXML private BarChart<String, Number> barFriendships;

    private final ObservableList<ActivityItem> r1Model = FXCollections.observableArrayList();
    private final ObservableList<UserStat> r2Model = FXCollections.observableArrayList();
    private final ObservableList<FriendSuggestion> r3Model = FXCollections.observableArrayList();

    private RaportService raportService;
    private Utilizator currentUser;
    private Stage stage;

    /**
     * Initializes table columns and spinner controls.
     */
    @FXML
    public void initialize() {
        colR1Date.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().date().format(DATE_FORMATTER)));
        colR1Type.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().type()));
        colR1Details.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().details()));
        colR1Status.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().status()));
        r1Table.setItems(r1Model);

        spinnerTopN.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 100, 3));
        colR2Id.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().user().getId()));
        colR2Name.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().user().getFirstName() + " " + c.getValue().user().getLastName()));
        colR2Count.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().nrPrieteni()));
        r2Table.setItems(r2Model);

        colR3Id.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().user().getId()));
        colR3Name.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().user().getFirstName() + " " + c.getValue().user().getLastName()));
        colR3Mutual.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().mutualFriends()));
        r3Table.setItems(r3Model);

        dpFrom.setValue(LocalDate.now().minusMonths(1));
        dpTo.setValue(LocalDate.now());
    }

    /**
     * Injects dependencies into the reports controller.
     *
     * @param raportService the report service
     * @param currentUser   the currently selected user (may be null for global reports)
     * @param stage         the reports window stage
     */
    public void setService(RaportService raportService, Utilizator currentUser, Stage stage) {
        this.raportService = raportService;
        this.currentUser = currentUser;
        this.stage = stage;
        if (currentUser != null) {
            lblCurrentUser.setText("Utilizator curent: " + currentUser.getFirstName() + " "
                    + currentUser.getLastName() + " (ID " + currentUser.getId() + ")");
        } else {
            lblCurrentUser.setText("Utilizator curent: niciunul selectat (doar rapoartele globale R2/R4 sunt disponibile)");
        }
    }

    /**
     * Generates report R1 (chronological activity history within selected dates).
     */
    @FXML
    private void handleGenerateR1() {
        if (currentUser == null) {
            MessageAlert.showErrorMessage(stage, "Selecteaza un utilizator curent in fereastra principala!");
            return;
        }
        LocalDate from = dpFrom.getValue();
        LocalDate to = dpTo.getValue();
        if (from == null || to == null) {
            MessageAlert.showErrorMessage(stage, "Selecteaza ambele date (De la si Pana la)!");
            return;
        }
        if (from.isAfter(to)) {
            MessageAlert.showErrorMessage(stage, "Data 'De la' nu poate fi dupa data 'Pana la'!");
            return;
        }
        try {
            List<ActivityItem> items = raportService.getActivityHistory(currentUser.getId(), from, to);
            r1Model.setAll(items);
            if (items.isEmpty()) {
                MessageAlert.showMessage(stage, Alert.AlertType.INFORMATION,
                        "Raport gol", "Nu exista activitate pentru utilizatorul curent in perioada selectata.");
            }
        } catch (RepositoryException | IllegalArgumentException e) {
            MessageAlert.showErrorMessage(stage, e.getMessage());
        }
    }

    /**
     * Generates report R2 (Top N users by number of friends).
     */
    @FXML
    private void handleGenerateR2() {
        Integer n = spinnerTopN.getValue();
        if (n == null || n <= 0) {
            MessageAlert.showErrorMessage(stage, "Introdu o valoare valida pentru N!");
            return;
        }
        try {
            List<UserStat> stats = raportService.getTopNUsers(n);
            r2Model.setAll(stats);
            if (stats.isEmpty()) {
                MessageAlert.showMessage(stage, Alert.AlertType.INFORMATION,
                        "Raport gol", "Nu exista utilizatori in baza de date.");
            }
        } catch (RepositoryException | IllegalArgumentException e) {
            MessageAlert.showErrorMessage(stage, e.getMessage());
        }
    }

    /**
     * Generates report R3 (friend suggestions ordered by mutual friends).
     */
    @FXML
    private void handleGenerateR3() {
        if (currentUser == null) {
            MessageAlert.showErrorMessage(stage, "Selecteaza un utilizator curent in fereastra principala!");
            return;
        }
        try {
            List<FriendSuggestion> suggestions = raportService.getFriendSuggestions(currentUser.getId());
            r3Model.setAll(suggestions);
            if (suggestions.isEmpty()) {
                MessageAlert.showMessage(stage, Alert.AlertType.INFORMATION,
                        "Raport gol", "Nu exista sugestii de prietenie pentru acest utilizator.");
            }
        } catch (RepositoryException | IllegalArgumentException e) {
            MessageAlert.showErrorMessage(stage, e.getMessage());
        }
    }

    /**
     * Generates report R4 (PieChart for requests per status and BarChart for monthly friendships).
     */
    @FXML
    private void handleGenerateR4() {
        try {
            NetworkStats stats = raportService.getNetworkStats();

            ObservableList<PieChart.Data> pieData = FXCollections.observableArrayList();
            long totalRequests = 0;
            for (StatusStat st : stats.requestStats()) {
                totalRequests += st.count();
                pieData.add(new PieChart.Data(st.status().name() + " (" + st.count() + ")", st.count()));
            }
            pieRequests.setData(pieData);

            barFriendships.getData().clear();
            XYChart.Series<String, Number> series = new XYChart.Series<>();
            for (MonthlyFriendshipStat ms : stats.monthlyFriendships()) {
                series.getData().add(new XYChart.Data<>(ms.month().toString(), ms.count()));
            }
            barFriendships.getData().add(series);

            if (totalRequests == 0 && stats.monthlyFriendships().isEmpty()) {
                MessageAlert.showMessage(stage, Alert.AlertType.INFORMATION,
                        "Raport gol", "Nu exista date pentru statistici.");
            }
        } catch (RepositoryException | IllegalArgumentException e) {
            MessageAlert.showErrorMessage(stage, e.getMessage());
        }
    }
}