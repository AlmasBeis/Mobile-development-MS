# MyCompany HR app (Endterm)

An Android app in Kotlin and Jetpack Compose: org structure, learning, leave requests with approval, notifications.

| Guest | Leave | Offline request | Notification |
|---|---|---|---|
| ![](docs/screenshots/home-guest.png) | ![](docs/screenshots/leave.png) | ![](docs/screenshots/leave-queued.png) | ![](docs/screenshots/notification.png) |

| Company (end of list) | Form offline | Request | Learning | Profile |
|---|---|---|---|---|
| ![](docs/screenshots/org-list-end.png) | ![](docs/screenshots/leave-form-offline.png) | ![](docs/screenshots/leave-detail.png) | ![](docs/screenshots/courses.png) | ![](docs/screenshots/profile.png) |

## Running

1. Backend (Docker):
   ```bash
   cd "../../Web Dev/Endterm" && docker compose up -d --build db api
   ```
   The API starts on `http://localhost:4014`; migrations and reference data are applied on startup.
2. App: open the folder in Android Studio and run `app` on an emulator (API 26+, tested on API 37). The emulator reaches the backend at `http://10.0.2.2:4014/`. For a phone on the same network:
   ```bash
   ./gradlew installDebug -PapiBaseUrl=http://192.168.1.10:4014/
   ```
   On Android 17 the app asks once for local network access. Without it, requests to an address on the local network won't go through.


## Architecture

MVVM + Repository, manual DI in `AppContainer`. Room is the single source of data for the screens: a repository fetches data from the server and writes it to the database, and the screen gets it through a `Flow` from the DAO.

```
ui/            Compose screens, ViewModels (StateFlow, collectAsStateWithLifecycle), navigation, components
domain/        domain models, leave request validator, directory logic (plain Kotlin)
data/remote/   Retrofit APIs, DTOs, ApiException (network / 4xx with field errors / 5xx), AuthInterceptor
data/local/    Room: entities, DAOs, relations (@Relation), converters, migrations
data/repo/     repositories: TTL cache, offline queue, sync
data/realtime/ WebSocket client with reconnect
work/          WorkManager: sending the queue, periodic sync
core/          DataStore session, connectivity observer, notifications
```

Models are separated: `*Dto` (network) → `*Entity` (Room) → domain models (UI). The conversions are in `data/Mappers.kt`.

**Screen states.**
- `Loadable` = cached data + loading status.
- An empty cache before the first load shows a skeleton, not "empty".
- An error with an empty cache shows an error screen with "Retry". With a non-empty cache it shows a Snackbar, and the data stays.
- All lists have pull-to-refresh. Opening a screen refreshes the data if the cache is older than 5 minutes.

**Room.** 11 tables: departments, employees (FK to department, manager/report relations), courses and enrollments, leave requests, balance and ledger, profile, summary, notifications, sync timestamps.

**Offline.**
- Everything that has been loaded can be read without a network.
- A leave request can be created, edited or cancelled offline. The change is saved in Room as "waiting to send", and `OutboxSyncWorker` sends the queue once connected (constraint: network available; exponential backoff).
- Creation is idempotent by `clientId`, so a retry after a dropped connection doesn't create a duplicate.
- If the server rejects a change (for example, the dates are already taken), the request is marked "Not sent" with the reason. It can be retried or reverted to the server version.
- Queued changes are never overwritten by data from the server.

**Background and realtime.** While the app is open it uses a WebSocket. In the background, a periodic `NotificationSyncWorker` (every 15 minutes, needs a network) fetches new notifications and request changes. Channels: "Approvals", "My requests", "Sync". The `POST_NOTIFICATIONS` permission is requested with an explanation.

**Design.** Material 3 (dynamic colors on Android 12+) and a floating "island" tab bar with an animated indicator and the user's avatar on the "Profile" tab. The island doesn't hide on scroll. Lists have bottom padding for it, so at the end of a scroll the last item is fully visible above the bar.
