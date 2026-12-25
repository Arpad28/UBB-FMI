# Social Network Application (JavaFX & PostgreSQL)

A desktop social network application built with **Java 21** and **JavaFX**, featuring **PostgreSQL** persistence, **Java Streams** analytics, **JUnit 5 + Mockito** unit testing, real-time notifications via a typed **Observer** pattern, and asynchronous messaging using **`CompletableFuture`**.

---

## Key Features

### 1. Multi-Window Authentication
* Secure authentication using a unique `username` and **SHA-256** hashed passwords (`PasswordHasher` / `MessageDigest`), validated strictly in `AuthService`.
* The login window remains open, allowing multiple users to sign in simultaneously in independent windows (each displaying the authenticated user's name in the title bar).

### 2. Friends, Requests & Community Analysis
* Full user and friendship management, including graph-based community detection (number of communities and most sociable community via BFS).
* Paginated friend lists (`Page x of y`) powered by SQL `LIMIT` / `OFFSET` (`findFriendsOnPage`).
* Friend request workflow (`PENDING` / `APPROVED` / `REJECTED`) with service-level business rules and real-time pending request indicators.

### 3. Real-Time Chat & Asynchronous Delivery
* Chronological conversations loaded in a **single SQL `SELECT`** across `messages` and `message_recipients` with foreign key constraints.
* Support for multi-recipient messaging (`Ctrl + Click`) and message **replies** (restricted to received messages), rendered with a custom `ListView` `CellFactory` showing sender, timestamp/status, and quoted reply (`Re: ...`).
* **Asynchronous message sending** using `CompletableFuture.supplyAsync(..., executor)` on a shared `ExecutorService` initialized at startup and shut down cleanly in `stop()`:
  * simulated 3-second delivery latency without blocking the JavaFX Application Thread;
  * messages appear immediately in the sender's chat with a sending status, then update with the delivery timestamp inside `thenAccept`;
  * asynchronous failures (e.g., database unavailable) are caught via `exceptionally`, marking the message as failed and displaying an error alert.

### 4. Typed Observer Pattern
* Dedicated typed events (`MessageEvent` and `FriendRequestEvent`) with thread-safe observer lists (`CopyOnWriteArrayList`).
* Each user window filters only relevant events and updates UI state exclusively via `Platform.runLater`:
  * incoming messages are appended directly to the `ObservableList` without re-querying the conversation;
  * accepted friend requests reload only the current page of friends.
* Automatic observer cleanup (`removeObserver`) on window close (`setOnCloseRequest`).

### 5. Analytics Reports & Unit Testing
* Dedicated `RaportService` implemented with **Java Streams** and immutable DTOs (`record`):
  * **Activity History:** chronological timeline of friendships and requests within a date range;
  * **Top Users:** top `N` users ranked by friend count;
  * **Friend Suggestions:** recommended connections sorted by mutual friends;
  * **Network Statistics:** visual summaries using JavaFX `PieChart` and `BarChart`.
* Database-isolated unit tests in `CererePrietenieServiceTest` (**JUnit 5 + Mockito**).

---

## Project Structure

```text
src/
├── main/
│   ├── java/
│   │   ├── Domain/              # Utilizator, Prietenie, CererePrietenie, Message, validators, reports (records)
│   │   ├── Repository/          # RepositoryFactory, *DbRepository (PostgreSQL JDBC)
│   │   ├── Service/             # AuthService, ReteaService, MessageService, RaportService
│   │   ├── gui/                 # StartApplication, LoginController, UserWindowController, ReportsController, MainController
│   │   ├── util/paging/         # Page, Pageable
│   │   ├── utils/               # PasswordHasher, observer (Observable, Observer, Event, MessageEvent, FriendRequestEvent)
│   │   └── module-info.java
│   └── resources/
│       ├── config.example.properties
│       └── views/               # login-view.fxml, user-window-view.fxml, main-view.fxml, reports-view.fxml
└── test/
    └── java/Service/
        └── CererePrietenieServiceTest.java
data/
└── migration.sql                # SQL migration script for authentication columns and chat tables
```

---

## Tech Stack

* **Java 21** & **JavaFX 21**
* **PostgreSQL** (`org.postgresql:postgresql` JDBC driver)
* **Gradle** (Kotlin DSL)
* **JUnit 5** & **Mockito**

---

## Setup & Running

### 1. PostgreSQL Database
1. Create a PostgreSQL database named `socialnetwork`.
2. Run the migration script in `data/migration.sql` to add `username` and `parola` columns to `users` and create the `messages` and `message_recipients` tables.

### 2. Local Configuration
Copy `src/main/resources/config.example.properties` to `src/main/resources/config.properties` and update your local database credentials:

```properties
repository.type=DATABASE
db.url=jdbc:postgresql://localhost:5432/socialnetwork
db.user=postgres
db.password=YOUR_PASSWORD
page.size=2
```

### 3. Run Application & Tests

```powershell
# Launch the JavaFX application
.\gradlew run

# Execute unit tests (JUnit 5 + Mockito)
.\gradlew clean test
```

### Default Test Accounts (after running `migration.sql`)
* **Username:** `user1`, `user2`, `user3`, ... (`user` + user ID from the `users` table)
* **Password:** `1234`