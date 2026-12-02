# Salty mobile

Kotlin, Jetpack Compose, Material 3. Single Gradle module `app`, package `com.axelfrache.salty`.

## Structure

```text
core/
  designsystem/   theme and shared UI components
  navigation/     NavHost and destinations
  database/       Room
  network/        Retrofit and OkHttp
  sync/           WorkManager and pending operations
  di/             dependency injection modules
  model/          models shared between features
feature/
  catalogue/      ui, domain, data
  journal/        ui, domain, data
  cinematch/      ui, domain, data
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
- A feature adds its `XxxEntity` to `@Database(entities = ...)`, its `XxxDao` as an abstract function, and reads from the DAO (as a `Flow`) in its repository.
- Every write goes to Room first and enqueues a `PendingOperationEntity` in the same transaction; the sync layer replays the queue against the API.
- Any schema change bumps `version`, adds a migration, and commits the schema JSON generated in `app/schemas/` by the build.

## Ownership

- `feature/catalogue`: Auriane
- `feature/journal`: Nathan
- `feature/cinematch`: Axel

## Build

```bash
./gradlew :app:assembleDebug
```
