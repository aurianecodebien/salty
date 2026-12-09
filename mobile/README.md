# Salty mobile

Kotlin, Jetpack Compose, Material 3. Single Gradle module `app`, package `com.axelfrache.salty`.

## Structure

```text
core/
  designsystem/   theme and shared UI components
  navigation/     NavHost and destinations
  database/       Room
  network/        Retrofit and OkHttp
  auth/           session, login and sign-up calls, token interceptor
  sync/           WorkManager and pending operations
  di/             dependency injection modules
  model/          models shared between features
feature/
  auth/           ui, domain (login and sign-up forms)
  catalogue/      ui, domain, data
  journal/        ui, domain, data
  cinematch/      ui, domain, data
  profile/        ui
```

## Rules

- A feature may depend on `core`, never on another feature.
- Anything shared between features goes through interfaces and models in `core/model`.
- `ui`: Compose screens and ViewModels. `domain`: use cases and repository interfaces. `data`: implementations (Room, Retrofit). `domain` can be skipped for a simple feature.
- Naming: `XxxScreen`, `XxxViewModel`, `XxxRepository`, `XxxDao`.
- The local database is the source of truth for the UI. Writes go to local storage first, then are synced.
- Changes in `core` go through a pull request reviewed by another member.

## Local database (Room)

- `core/database/SaltyDatabase` is the single Room database; get it from `SaltyApp.database`.
- A feature keeps its `XxxEntity` and `XxxDao` in its `data/local` package (see `feature/catalogue`), adds the entity to `@Database(entities = ...)`, its `XxxDao` as an abstract function, and reads from the DAO (as a `Flow`) in its repository.
- Every write goes to Room first and enqueues a `PendingOperationEntity` in the same transaction; the sync layer replays the queue against the API (see below).
- Any schema change bumps `version`, adds a migration, and commits the schema JSON generated in `app/schemas/` by the build.

## Offline sync (`core/sync`)

1. A repository writes through `SaltyApp.offlineWriter`:
   ```kotlin
   offlineWriter.write("journal_entry", entry.id, OperationType.CREATE, json) {
       journalDao.upsert(entry)
   }
   ```
   The local write and the queued operation share one transaction, then a sync is requested.
2. `SyncWorker` (WorkManager) runs once the device has network, and survives app restarts and reboots.
3. `SyncEngine` replays the queue oldest first through the feature's `SyncHandler`:
   - `Success` removes the operation;
   - `Retry` (or an exception) keeps it, stops the run so order is preserved, and WorkManager retries with exponential backoff;
   - `Rejected` (the API refused it for good) drops it.
4. A feature that enqueues a new `entityType` must add its `SyncHandler` to `syncHandlers` in `SaltyApp`; an operation without a handler fails the run.

Use client-generated ids (UUID) for records so they exist before the API has seen them.

## Ownership

- `feature/catalogue`: Auriane
- `feature/journal`: Nathan
- `feature/cinematch`: Axel

## Network and dependency injection

Hilt wires the app (`core/di`). Retrofit, OkHttp and kotlinx.serialization are shared through `core/network`.

A feature adds its own Hilt module (`@InstallIn(SingletonComponent::class)`):

```kotlin
@Module
@InstallIn(SingletonComponent::class)
abstract class JournalModule {
    @Binds @IntoSet
    abstract fun syncHandler(impl: JournalSyncHandler): SyncHandler   // if it syncs writes

    companion object {
        @Provides @Singleton
        fun journalApi(retrofit: Retrofit): JournalApi = retrofit.create(JournalApi::class.java)
    }
}
```

ViewModels use `@HiltViewModel` and `hiltViewModel()` in Compose.

The API base URL defaults to `http://10.0.2.2:8080/` (local API seen from the emulator). Override it with `./gradlew assembleDebug -Psalty.apiBaseUrl=https://...`. Plain http is only allowed in debug builds.

To test a feature against a fake API, write a `@HiltAndroidTest` that uninstalls `ApiBaseUrlModule` and binds `@ApiBaseUrl` to a `MockWebServer` URL (see `NetworkModuleTest`).

## Authentication (`core/auth`)

The app uses the API's local mode (`POST /v1/auth/register`, `POST /v1/auth/login`, `GET /v1/me`; see `api/README.md`): email + password, the API answers a JWT. Same contract and same reading of the status codes as the web app (`web/src/auth`). The OIDC mode is not supported on mobile.

- `AuthRepository` is the entry point: `user` (works offline, read from the device), `register`, `login`, `checkSession`, `logout`.
- `KeystoreSessionStore` keeps the token, its expiry and the user encrypted (AES-GCM, key in the Android Keystore). Unreadable or expired data means signed out.
- `AuthInterceptor` adds `Authorization: Bearer` to every API call (except `/v1/auth/`) and signs the user out on a `401`. A feature that needs the signed-in user just uses `Retrofit`: nothing to do.
- Signed out, the app only shows the login and sign-up forms (`feature/auth`), without the navigation bar; signed in, it shows the tabs, and the account is in the Profile tab (`feature/profile`). The switch is in `core/navigation/SaltyApp.kt`.

## Build

```bash
./gradlew :app:assembleDebug
```
