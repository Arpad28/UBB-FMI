package gui;

import Domain.CererePrietenie;
import Domain.FriendRequestStatus;
import Domain.Message;
import Domain.Utilizator;
import Domain.validators.ValidationException;
import Repository.RepositoryException;
import Service.MessageService;
import Service.RaportService;
import Service.ReteaService;
import javafx.application.Platform;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import util.paging.Page;
import util.paging.Pageable;
import utils.observer.FriendRequestEvent;
import utils.observer.MessageEvent;
import utils.observer.Observer;

import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.StreamSupport;

/**
 * Controller for an authenticated user's window: paginated friends, real-time friend requests,
 * and asynchronous chat with reply and multi-recipient support.
 */
public class UserWindowController {

    private static final DateTimeFormatter FULL_DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    @FXML private Label lblUserHeader;
    @FXML private Label lblNotification;

    @FXML private TableView<Utilizator> friendsTable;
    @FXML private TableColumn<Utilizator, Long> colFriendId;
    @FXML private TableColumn<Utilizator, String> colFriendFirstName;
    @FXML private TableColumn<Utilizator, String> colFriendLastName;
    @FXML private Button btnPrevFriends;
    @FXML private Button btnNextFriends;
    @FXML private Label lblFriendsPage;

    @FXML private TextField txtRequestTargetId;
    @FXML private Label lblRequestsHeader;
    @FXML private TableView<CererePrietenie> requestsTable;
    @FXML private TableColumn<CererePrietenie, String> colReqFrom;
    @FXML private TableColumn<CererePrietenie, String> colReqStatus;
    @FXML private TableColumn<CererePrietenie, String> colReqDate;

    @FXML private Label lblChatPartner;
    @FXML private ListView<ChatMessageItem> chatListView;
    @FXML private HBox replyBox;
    @FXML private Label lblReplyPreview;
    @FXML private TextField txtMessage;

    private final ObservableList<Utilizator> friendsModel = FXCollections.observableArrayList();
    private final ObservableList<CererePrietenie> requestsModel = FXCollections.observableArrayList();
    private final ObservableList<ChatMessageItem> chatModel = FXCollections.observableArrayList();

    private Utilizator currentUser;
    private Utilizator activeChatFriend;
    private Message selectedReplyMessage;

    private ReteaService reteaService;
    private MessageService messageService;
    private RaportService raportService;
    private Stage stage;
    private int pageSize = 2;

    private int currentFriendsPage = 0;
    private int totalFriendsPages = 0;

    private Observer<MessageEvent> messageObserver;
    private Observer<FriendRequestEvent> friendRequestObserver;

    /**
     * Initializes tables, custom ListView CellFactory, and selection listeners.
     */
    @FXML
    public void initialize() {
        colFriendId.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getId()));
        colFriendFirstName.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getFirstName()));
        colFriendLastName.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getLastName()));
        friendsTable.setItems(friendsModel);
        friendsTable.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);

        colReqFrom.setCellValueFactory(c -> {
            Utilizator from = c.getValue().getFrom();
            return new SimpleStringProperty(from.getFirstName() + " " + from.getLastName() + " (ID " + from.getId() + ")");
        });
        colReqStatus.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatus().name()));
        colReqDate.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDate().format(FULL_DATE_FMT)));
        requestsTable.setItems(requestsModel);

        chatListView.setItems(chatModel);
        configureChatCellFactory();

        friendsTable.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                activeChatFriend = newVal;
                clearReplySelection();
                lblChatPartner.setText("Chat cu: " + activeChatFriend.getFirstName() + " "
                        + activeChatFriend.getLastName() + " (ID " + activeChatFriend.getId() + ")");
                lblNotification.setText("");
                loadConversation();
            }
        });

        chatListView.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null && newVal.getMessage() != null
                    && newVal.getState() == ChatMessageItem.DeliveryState.SENT) {
                Message msg = newVal.getMessage();
                boolean receivedByMe = msg.getTo().stream()
                        .anyMatch(u -> u.getId().equals(currentUser.getId()));
                if (receivedByMe) {
                    selectedReplyMessage = msg;
                    String snippet = msg.getText().length() > 45
                            ? msg.getText().substring(0, 45) + "..."
                            : msg.getText();
                    lblReplyPreview.setText("Re: " + msg.getFrom().getFirstName() + ": " + snippet);
                    replyBox.setVisible(true);
                    replyBox.setManaged(true);
                }
            }
        });
    }

    private void configureChatCellFactory() {
        chatListView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(ChatMessageItem item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }

                VBox container = new VBox(3);
                container.setPadding(new Insets(6, 10, 6, 10));

                boolean isMine = currentUser != null && item.getSender().getId().equals(currentUser.getId());
                String bgColor = isMine ? "#e3f2fd" : "#f5f5f5";
                container.setStyle("-fx-background-color: " + bgColor + "; -fx-background-radius: 6;");

                String statusText = switch (item.getState()) {
                    case SENDING -> "se trimite...";
                    case FAILED -> "netrimis";
                    case SENT -> item.getTimestamp() != null ? item.getTimestamp().format(TIME_FMT) : "";
                };

                Label header = new Label(item.getSender().getFirstName() + " " + item.getSender().getLastName()
                        + "  •  " + statusText);
                header.setStyle(item.getState() == ChatMessageItem.DeliveryState.FAILED
                        ? "-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #c62828;"
                        : "-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #455a64;");
                container.getChildren().add(header);

                if (item.getReply() != null) {
                    Message r = item.getReply();
                    String rAuthor = r.getFrom() != null ? r.getFrom().getFirstName() : "?";
                    String rText = r.getText() != null ? r.getText() : "";
                    if (rText.length() > 50) {
                        rText = rText.substring(0, 50) + "...";
                    }
                    Label replyLbl = new Label("Re: " + rAuthor + ": " + rText);
                    replyLbl.setStyle("-fx-font-size: 11px; -fx-font-style: italic; -fx-text-fill: #616161;");
                    container.getChildren().add(replyLbl);
                }

                Label body = new Label(item.getText());
                body.setWrapText(true);
                body.setStyle("-fx-font-size: 13px;");
                container.getChildren().add(body);

                setGraphic(container);
            }
        });
    }

    /**
     * Injects dependencies, registers typed observers, loads initial data, and configures close cleanup.
     */
    public void setServices(Utilizator currentUser,
                            ReteaService reteaService,
                            MessageService messageService,
                            RaportService raportService,
                            Stage stage,
                            int pageSize) {
        this.currentUser = currentUser;
        this.reteaService = reteaService;
        this.messageService = messageService;
        this.raportService = raportService;
        this.stage = stage;
        this.pageSize = pageSize;

        lblUserHeader.setText(currentUser.getFirstName() + " " + currentUser.getLastName()
                + " (ID " + currentUser.getId() + ", @" + currentUser.getUsername() + ")");

        this.messageObserver = this::handleMessageEvent;
        this.friendRequestObserver = this::handleFriendRequestEvent;
        this.messageService.addObserver(messageObserver);
        this.reteaService.addFriendRequestObserver(friendRequestObserver);

        // Unregister observers when window is closed
        stage.setOnCloseRequest(e -> {
            messageService.removeObserver(messageObserver);
            reteaService.removeFriendRequestObserver(friendRequestObserver);
        });

        loadFriendsPage();
        loadRequests();
    }

    /**
     * Handles incoming MessageEvent from a background thread via Platform.runLater.
     * Appends the new message directly to chatModel without re-querying the database.
     */
    private void handleMessageEvent(MessageEvent event) {
        Message msg = event.getMessage();
        boolean isFromMe = msg.getFrom().getId().equals(currentUser.getId());
        boolean isToMe = msg.getTo().stream().anyMatch(u -> u.getId().equals(currentUser.getId()));
        if (!isFromMe && !isToMe) {
            return;
        }

        Platform.runLater(() -> {
            if (isFromMe) {
                // Sender's placeholder is updated directly in thenAccept callback
                return;
            }
            if (activeChatFriend != null && msg.getFrom().getId().equals(activeChatFriend.getId())) {
                chatModel.add(ChatMessageItem.sent(msg));
                chatListView.scrollTo(chatModel.size() - 1);
            } else {
                lblNotification.setText("Mesaj nou de la " + msg.getFrom().getFirstName() + " "
                        + msg.getFrom().getLastName() + "!");
            }
        });
    }

    /**
     * Handles FriendRequestEvent only when it involves the logged-in user.
     * Reloads only the current page of friends when a friendship is accepted.
     */
    private void handleFriendRequestEvent(FriendRequestEvent event) {
        CererePrietenie req = event.getRequest();
        boolean isFromMe = req.getFrom().getId().equals(currentUser.getId());
        boolean isToMe = req.getTo().getId().equals(currentUser.getId());
        if (!isFromMe && !isToMe) {
            return;
        }

        Platform.runLater(() -> {
            if (isToMe) {
                loadRequests();
            }
            if (event.getType() == FriendRequestEvent.Type.APPROVED) {
                // Reload ONLY the current page of friends
                loadFriendsPage();
                if (isFromMe) {
                    lblNotification.setText(req.getTo().getFirstName() + " ti-a acceptat cererea de prietenie!");
                }
            }
        });
    }

    private void loadFriendsPage() {
        try {
            Page<Utilizator> page = reteaService.getPrieteniOnPage(
                    currentUser.getId(), new Pageable(currentFriendsPage, pageSize));
            int totalElements = page.getTotalNumberOfElements();
            totalFriendsPages = (int) Math.ceil((double) totalElements / pageSize);

            if (totalFriendsPages > 0 && currentFriendsPage >= totalFriendsPages) {
                currentFriendsPage = totalFriendsPages - 1;
                page = reteaService.getPrieteniOnPage(
                        currentUser.getId(), new Pageable(currentFriendsPage, pageSize));
            }

            List<Utilizator> list = StreamSupport.stream(page.getElementsOnPage().spliterator(), false).toList();
            friendsModel.setAll(list);

            int shownPage = totalFriendsPages == 0 ? 0 : currentFriendsPage + 1;
            lblFriendsPage.setText(String.format("Pagina %d din %d", shownPage, totalFriendsPages));
            btnPrevFriends.setDisable(currentFriendsPage <= 0);
            btnNextFriends.setDisable(currentFriendsPage + 1 >= totalFriendsPages);
        } catch (RepositoryException | IllegalArgumentException | UnsupportedOperationException e) {
            MessageAlert.showErrorMessage(stage, e.getMessage());
        }
    }

    private void loadRequests() {
        try {
            List<CererePrietenie> requests = reteaService.getCereriPrimite(currentUser.getId());
            requestsModel.setAll(requests);
            long pendingCount = requests.stream()
                    .filter(r -> r.getStatus() == FriendRequestStatus.PENDING)
                    .count();
            if (pendingCount > 0) {
                lblRequestsHeader.setText("Cereri noi (" + pendingCount + ")");
                lblRequestsHeader.setStyle("-fx-font-weight: bold; -fx-text-fill: #c62828;");
            } else {
                lblRequestsHeader.setText("Cereri primite");
                lblRequestsHeader.setStyle("-fx-font-weight: bold;");
            }
        } catch (RepositoryException | IllegalArgumentException | UnsupportedOperationException e) {
            MessageAlert.showErrorMessage(stage, e.getMessage());
        }
    }

    private void loadConversation() {
        if (activeChatFriend == null) {
            chatModel.clear();
            return;
        }
        try {
            List<Message> messages = messageService.getConversation(currentUser.getId(), activeChatFriend.getId());
            List<ChatMessageItem> items = messages.stream()
                    .map(ChatMessageItem::sent)
                    .toList();
            chatModel.setAll(items);
            if (!chatModel.isEmpty()) {
                chatListView.scrollTo(chatModel.size() - 1);
            }
        } catch (RepositoryException e) {
            MessageAlert.showErrorMessage(stage, e.getMessage());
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
    private void handleSendRequest() {
        try {
            Long targetId = Long.parseLong(txtRequestTargetId.getText().trim());
            reteaService.trimiteCererePrietenie(currentUser.getId(), targetId);
            txtRequestTargetId.clear();
            MessageAlert.showMessage(stage, Alert.AlertType.INFORMATION, "Succes", "Cererea a fost trimisa!");
        } catch (NumberFormatException e) {
            MessageAlert.showErrorMessage(stage, "ID-ul trebuie sa fie un numar intreg valid!");
        } catch (ValidationException | RepositoryException | IllegalArgumentException e) {
            MessageAlert.showErrorMessage(stage, e.getMessage());
        }
    }

    @FXML
    private void handleApproveRequest() {
        respondToRequest(FriendRequestStatus.APPROVED);
    }

    @FXML
    private void handleRejectRequest() {
        respondToRequest(FriendRequestStatus.REJECTED);
    }

    private void respondToRequest(FriendRequestStatus status) {
        CererePrietenie selected = requestsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            MessageAlert.showErrorMessage(stage, "Selecteaza o cerere din lista!");
            return;
        }
        try {
            reteaService.raspundeCererePrietenie(selected.getId(), currentUser.getId(), status);
            loadRequests();
        } catch (ValidationException | RepositoryException | IllegalArgumentException e) {
            MessageAlert.showErrorMessage(stage, e.getMessage());
        }
    }

    /**
     * Sends a message asynchronously to one or more selected friends without blocking the UI.
     */
    @FXML
    private void handleSendMessage() {
        List<Utilizator> selectedFriends = List.copyOf(friendsTable.getSelectionModel().getSelectedItems());
        if (selectedFriends.isEmpty() && activeChatFriend != null) {
            selectedFriends = List.of(activeChatFriend);
        }
        if (selectedFriends.isEmpty()) {
            MessageAlert.showErrorMessage(stage, "Selecteaza cel putin un prieten caruia sa ii trimiti mesajul!");
            return;
        }

        String text = txtMessage.getText();
        List<Long> recipientIds = selectedFriends.stream().map(Utilizator::getId).toList();
        Message replyMsg = selectedReplyMessage;
        Long replyId = replyMsg != null ? replyMsg.getId() : null;

        ChatMessageItem placeholder = ChatMessageItem.sending(currentUser, text != null ? text.trim() : "", replyMsg);

        try {
            var future = messageService.sendMessageAsync(currentUser.getId(), recipientIds, text, replyId);
            txtMessage.clear();
            clearReplySelection();

            // Show immediately with "se trimite..."
            chatModel.add(placeholder);
            chatListView.scrollTo(chatModel.size() - 1);

            future.thenAccept(savedMsg -> Platform.runLater(() -> {
                placeholder.markSent(savedMsg);
                chatListView.refresh();
            })).exceptionally(ex -> {
                Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                Platform.runLater(() -> {
                    placeholder.markFailed();
                    chatListView.refresh();
                    MessageAlert.showErrorMessage(stage, "Mesajul nu a putut fi trimis: " + cause.getMessage());
                });
                return null;
            });
        } catch (IllegalArgumentException | RepositoryException e) {
            MessageAlert.showErrorMessage(stage, e.getMessage());
        }
    }

    @FXML
    private void handleCancelReply() {
        clearReplySelection();
    }

    private void clearReplySelection() {
        selectedReplyMessage = null;
        replyBox.setVisible(false);
        replyBox.setManaged(false);
    }

    @FXML
    private void handleOpenReports() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/reports-view.fxml"));
            Stage reportsStage = new Stage();
            reportsStage.setTitle("Rapoarte - " + currentUser.getFirstName() + " " + currentUser.getLastName());
            reportsStage.initModality(Modality.WINDOW_MODAL);
            reportsStage.initOwner(stage);
            reportsStage.setScene(new Scene(loader.load()));

            ReportsController controller = loader.getController();
            controller.setService(raportService, currentUser, reportsStage);

            reportsStage.showAndWait();
        } catch (IOException e) {
            MessageAlert.showErrorMessage(stage, "Nu s-a putut deschide fereastra de rapoarte: " + e.getMessage());
        }
    }
}