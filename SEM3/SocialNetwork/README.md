# Social Network Desktop Application

![Java](https://img.shields.io/badge/Java-21-orange?style=flat-square)
![JavaFX](https://img.shields.io/badge/JavaFX-21-blue?style=flat-square)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-JDBC-336791?style=flat-square)
![Gradle](https://img.shields.io/badge/Gradle-Kotlin%20DSL-02303A?style=flat-square)
![JUnit 5](https://img.shields.io/badge/Testing-JUnit%205%20%2B%20Mockito-25A162?style=flat-square)

A full-featured desktop social network application built with **Java 21**, **JavaFX**, and **PostgreSQL**. It combines multi-window real-time communication, asynchronous task execution, graph-based community analysis, paginated database queries, interactive analytics charts, and isolated unit testing within a clean layered architecture.

---

## Table of Contents

- [Features](#features)
- [Architecture & Design Patterns](#architecture--design-patterns)
- [Database Schema](#database-schema)
- [Project Structure](#project-structure)
- [Tech Stack](#tech-stack)
- [Getting Started](#getting-started)
- [Running Tests](#running-tests)

---

## Features

### Authentication & Multi-Window Sessions
- **Secure Login:** Authenticates users via unique `username` and **SHA-256** hashed passwords (`MessageDigest` via `PasswordHasher`), strictly validated in `AuthService`.
- **Concurrent Sessions:** The login window remains open after sign-in, allowing multiple users to log in simultaneously in independent windows—each displaying the active user's full name and username in the title bar.

### User, Friendship & Community Management
- **CRUD Operations:** Create, update, delete, and filter users and friendships with composable functional validators (`Validator<T>`).
- **Graph Analytics:** Detects the total number of communities and identifies the **most sociable community** (largest diameter connected component) using Breadth-First Search (BFS).
- **Database Pagination:** Efficiently browses users and friend lists (`Page x of y`) using SQL `LIMIT` and `OFFSET` (`findAllOnPage`, `findFriendsOnPage`) with configurable page size.

### Friend Requests & Real-Time Notifications
- **Request Lifecycle:** Send, approve, or reject friend requests (`PENDING`, `APPROVED`, `REJECTED`) with service-level validation (no self-requests, no duplicates, no requests to existing friends).
- **Live Indicators:** Incoming friend requests appear immediately in the recipient's window with a live pending counter (e.g., `Cereri noi (2)`). Accepting a request automatically refreshes the sender's current friends page.

### Real-Time Chat & Asynchronous Messaging
- **Chronological Conversations:** Loads the complete chat history between two users—including quoted reply metadata—in a **single SQL `SELECT`** query.
- **Multi-Recipient & Replies:** Send messages to one or multiple selected friends (`Ctrl + Click`) and reply directly to received messages, displayed with a custom `ListView` `CellFactory` (sender, status/timestamp, and `Re: ...` quote).
- **Non-Blocking Async Delivery:** Uses `CompletableFuture.supplyAsync(..., executor)` backed by a single shared `ExecutorService` (cleanly shut down in `Application.stop()`):
  - Simulates network latency (3 seconds) without freezing the JavaFX UI thread.
  - Displays the message immediately with a `se trimite...` status, then updates to the persisted timestamp in `thenAccept`.
  - Handles asynchronous failures (e.g., database offline) via `exceptionally`, marking the message as `netrimis` and alerting the user via `MessageAlert`.

### Analytics & Reporting Dashboard
Implemented in a dedicated `RaportService` using **Java Streams** and immutable Java `record` DTOs:
1. **Activity History:** Chronological timeline of friendships and friend requests within a selected date interval.
2. **Top Users:** Ranked leaderboard of the top `N` users by friend count.
3. **Friend Suggestions:** Recommended connections sorted by the number of mutual friends.
4. **Network Statistics:** Visual breakdown of friend request statuses (`PieChart`) and monthly friendship growth (`BarChart`).

---

## Architecture & Design Patterns

The application follows a **Layered Architecture** (`Domain` -> `Repository` -> `Service` -> `GUI`) and applies several core design patterns:

- **Observer Pattern (Typed & Thread-Safe):** Separate typed events (`EntityChangeEvent`, `MessageEvent`, `FriendRequestEvent`) backed by `CopyOnWriteArrayList`. Controllers filter only relevant events, update the UI exclusively via `Platform.runLater`, and unregister themselves on `setOnCloseRequest`.
- **Factory & Singleton Patterns:** `RepositoryFactory` dynamically instantiates `MEMORY`, `FILE`, or `DATABASE` repositories based on `config.properties` using functional creator maps.
- **Repository & Paging Patterns:** Generic `Repository<ID, E>` and `PagingRepository<ID, E>` interfaces decouple business logic from PostgreSQL JDBC persistence.
- **DTO Pattern:** Immutable Java `record` types (`ActivityItem`, `UserStat`, `FriendSuggestion`, `StatusStat`, `MonthlyFriendshipStat`, `NetworkStats`) transfer report data cleanly to the GUI.

---

## Database Schema

The PostgreSQL schema consists of five relational tables with foreign key constraints:

| Table | Description |
| :--- | :--- |
| `users` | Stores `id`, `first_name`, `last_name`, unique `username`, and SHA-256 `parola`. |
| `friendships` | Stores bidirectional friendships with creation timestamps (`date`). |
| `friend_requests` | Tracks `from_id`, `to_id`, `status` (`PENDING`, `APPROVED`, `REJECTED`), and `date`. |
| `messages` | Stores `id`, `from_id`, `text`, `date`, and optional self-referencing `reply_to`. |
| `message_recipients` | Join table mapping `message_id` to one or more recipient `to_id` users. |

---

## Project Structure

```text
src/
├── main/
│   ├── java/
│   │   ├── Domain/
│   │   │   ├── reports/         # Immutable record DTOs for analytics
│   │   │   ├── validators/      # Composable entity validators
│   │   │   └── ...              # Entity, Utilizator, Prietenie, CererePrietenie, Message, Tuple
│   │   ├── Repository/          # RepositoryFactory, InMemory, File, and PostgreSQL JDBC repositories
│   │   ├── Service/             # AuthService, ReteaService, MessageService, RaportService
│   │   ├── gui/                 # StartApplication, LoginController, UserWindowController, MainController, ReportsController
│   │   ├── util/paging/         # Page, Pageable
│   │   ├── utils/               # PasswordHasher, observer (Observable, Observer, Event, MessageEvent, FriendRequestEvent)
│   │   └── module-info.java
│   └── resources/
│       ├── config.example.properties
│       └── views/               # FXML views (login, user-window, main, edit-user, reports)
└── test/
    └── java/Service/
        └── CererePrietenieServiceTest.java
data/
└── migration.sql                # SQL migration for authentication columns and chat tables
```

---

## Tech Stack

- **Language & UI:** Java 21, JavaFX 21 (FXML, Controls, Charts)
- **Database:** PostgreSQL (`org.postgresql:postgresql` JDBC driver)
- **Concurrency:** `CompletableFuture`, `ExecutorService`, `CopyOnWriteArrayList`, `Platform.runLater`
- **Build Tool:** Gradle (Kotlin DSL)
- **Testing:** JUnit 5 (Jupiter), Mockito

---

## Getting Started

### 1. Database Setup
1. Create a PostgreSQL database named `socialnetwork`.
2. Execute `data/migration.sql` against the `socialnetwork` database to add authentication columns to `users` and create the `messages` and `message_recipients` tables.

### 2. Configuration
Copy `src/main/resources/config.example.properties` to `src/main/resources/config.properties` and set your local PostgreSQL credentials:

```properties
repository.type=DATABASE
db.url=jdbc:postgresql://localhost:5432/socialnetwork
db.user=postgres
db.password=YOUR_PASSWORD
page.size=2
```

### 3. Run the Application

```powershell
.\gradlew run
```

### Default Test Accounts
After running `data/migration.sql`, existing users in the `users` table are assigned:
- **Username:** `user1`, `user2`, `user3`, ... (`user` + user ID)
- **Password:** `1234`

---

## Running Tests

Unit tests in `CererePrietenieServiceTest` validate friend request business rules using **JUnit 5** and **Mockito**, completely isolated from the database:

```powershell
.\gradlew clean test
```
