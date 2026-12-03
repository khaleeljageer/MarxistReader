# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Marxist Reader — an offline-first Android app (Kotlin, Jetpack Compose, Material 3) for reading Marxist/leftist content (Tamil-oriented). Content is fetched from a WordPress REST API, stored in Room, and the UI reads only from local storage. Licensed GPL-3.0.

## Build & run

```bash
./gradlew assembleDebug
./gradlew installDebug
```

Or run the **app** configuration in Android Studio. Requires JDK 17, min SDK 26, target/compile SDK 36/37.

Each module's `build.gradle.kts` should read `compileSdk` via `libs.versions.compileSdk.get().toInt()` rather than hardcoding a number — a module left on a stale hardcoded value will fail `checkDebugAarMetadata` once another module it depends on (or an AndroidX library) requires a newer one.

## Testing

```bash
./gradlew test                                   # all unit tests (JVM)
./gradlew :feature:feed:testDebugUnitTest         # single module
./gradlew :feature:feed:testDebugUnitTest --tests "*.FeedViewModelTest"   # single class
./gradlew connectedAndroidTest                    # instrumented tests (needs device/emulator)
```

Unit tests use JUnit4 + MockK + `kotlinx-coroutines-test`. `feature/feed` has a `MainCoroutineRule` for swapping `Dispatchers.Main` in tests — reuse that pattern for other ViewModel tests rather than reinventing it. Test coverage today is thin (`use-cases`, `data` repository, `feature:feed` ViewModel); most other modules only have the default template test.

There is no configured linter/formatter (no ktlint/detekt) and no CI workflow in this repo — verify changes by building and running tests locally.

## Module architecture (Clean Architecture, enforced by dependency direction)

This is a multi-module Gradle project. **Dependency direction is a hard rule, not a suggestion** — see `docs/MODULE_DEPENDENCIES.md` for the authoritative table. Summary:

```
app ──> navigation, data, ui:theme, feature:*
navigation ──> core, ui:theme            (NEVER feature modules, data, domain)
feature:* ──> domain, use-cases, core, ui:theme   (NEVER data, network, other features)
data ──> domain, use-cases, network, core
use-cases ──> domain
network ──> core
domain ──> (nothing but stdlib/coroutines — pure Kotlin JVM module, no Android)
```

Key implication: **feature modules never talk to `data` or `network` directly** — they inject use cases from `use-cases`, which depend only on repository interfaces defined in `domain`. `app` is the only module allowed to wire concrete implementations together (via Hilt) and is the only place a new feature's `NavHost` route gets registered (`app/.../MainScreensNavHost.kt`), so that `navigation` stays feature-agnostic.

Modules:
- `app` — application shell, Hilt setup, root `NavHost` (`App.kt` → `Route.Root`/`Welcome`/`Main`/`ArticleDetail`), `MainScreensNavHost.kt` composes each feature screen onto a tab route.
- `core` — no-dependency shared utilities: `ResultState`, `AppConfig` (base URL, sync page size — centralize config changes here), image/error models.
- `domain` — pure Kotlin: domain models, repository *interfaces* (`PostRepository`, `SavedPostRepository`, etc.), `SyncResult`/`SyncStatus`.
- `use-cases` — one class per user-facing action (`GetPostsFlowUseCase`, `SyncPostsUseCase`, `SavePostUseCase`, …), each depends only on a domain repository interface. Trivial one-line wrappers around a single repo call are intentionally skipped (see `docs/ARCHITECTURE_ROADMAP.md` Phase 2.4) — don't add a use case for something that doesn't need one.
- `data` — repository implementations, Room (`AppDatabase`, DAOs, entities, mappers in `source/local/database`), DataStore-backed repos (`source/local/datastore`), remote data sources wrapping Retrofit (`source/remote`), WorkManager sync (`worker/SyncWorker`, `worker/Sync`), Hilt modules in `data/di/`.
- `network` — Retrofit/OkHttp/kotlinx-serialization API client (`WPApiService`) and DTOs; must not know about `domain` or `data`.
- `navigation` — `Route`/`Screen` sealed classes, `MainAppState`, `MainScreen` scaffold (bottom nav/top bar). Takes feature content as a lambda slot so it never imports a `feature:*` module.
- `ui:theme` / `ui:common` — Compose theme (Material 3) and shared composables (article list item, skeleton, status message).
- `feature/*` — `feed`, `feeddetails`, `books`, `saved`, `search`, `settings`, `more`, `welcome`. Each follows `Screen`/`ViewModel`/`UiState` — see `docs/FEATURE_TEMPLATE.md` for the exact pattern to copy when adding a new feature.
- **EPUB reader** — not a module in this repo. It's the external library `com.jskaleel.epub:reader` (version `epubReader` in `gradle/libs.versions.toml`), built from the separate SampleEpub project (Readium + Compose) and published to `mavenLocal()` (`./gradlew :reader:publishToMavenLocal` there). `settings.gradle.kts` adds `mavenLocal()` restricted to the `com.jskaleel.epub` group. Only `app` depends on it. It brings its own Hilt modules, Room DB (`epub_reader.db`), settings, `EpubReaderActivity` and read-aloud media service, all merged in from its AAR, so the app manifest declares none of them. Flow: `feature:books` → tapping a book calls `OpenBookViewModel.openBook(bookId)` (`app/.../OpenBookViewModel.kt`), which resolves the downloaded epub's path and emits `EpubReaderConfig(EpubSource.FromFile(path), bookId = <catalog book id>)`. `App.kt` then calls `EpubReader.open(context, config)`. The catalog book id doubles as the reader's book id, so there's no id mapping to keep. Deleting a download goes through the `ReaderLibrary` port (`domain`), implemented in `app` by `ReaderLibraryImpl` on the library's injected `EpubLibrary.delete(bookId)`.
  - Compose 1.13+ and the library need **compileSdk 37.1**, so every module also sets `compileSdkMinor = libs.versions.compileSdkMinor.get().toInt()` next to `compileSdk`.
  - The 1.1.0 build is published without natural (ONNX) voices, so `app/proguard-rules.pro` has `-dontwarn ai.onnxruntime.**`. If it's republished with natural voices, add `androidResources { noCompress += "onnx" }` to `app` (see the SampleEpub README).
  - After republishing the same version to `~/.m2`, build with `--refresh-dependencies` so Gradle doesn't reuse its cached copy.
  - `LegacyReaderCleanup` (`app/.../LegacyReaderCleanup.kt`) deletes the old in-repo reader's leftover database, covers and preferences on start. The catalog DB's `book_reader_links` table was dropped in migration 6→7.

### Package/namespace convention

Everything lives under the `org.cpimtn.marxist` root: `org.cpimtn.marxist.android.*` for app/data/domain/feature modules, `org.cpimtn.marxist.<module>` for library modules with no Android-specific API (`network`, `core`, `navigation`), `org.cpimtn.marxist.android.ui` for `ui:theme`/`ui:common`. (The external reader library's `com.jskaleel.epub` package is its own and isn't covered by this convention.)

## Offline-first / sync behavior

- Room is the single source of truth; ViewModels never call the network directly.
- `PostRepositoryImpl.fullSync()` (`data/.../repository/PostRepositoryImpl.kt`) paginates through the WordPress API and only calls `postDao.replaceAll()` once the full fetch succeeds — a failed or partial sync never wipes existing local data. Follow this "fetch fully, then replace in one transaction" pattern for any new syncable entity.
- Background sync runs via Hilt-injected `SyncWorker` (WorkManager, `NetworkType.CONNECTED` constraint, exponential backoff), triggered from `MarxistReaderApp.onCreate()` through `Sync.initialize()`.
- Errors surface as a `SyncResult` sealed type (`Success` / `NetworkError` / `ServerError` / `UnknownError`); UI-facing `*UiState` types should map these rather than swallowing them.

## Localization (Tamil default, English secondary)

- Every module with UI strings ships two resource sets: default `values/strings.xml` (Tamil — the app's default language) and `values-en/strings.xml` (English). There is no `values-ta/` folder; Tamil lives in the default `values/` since it doubles as the fallback.
- Strings not yet translated are marked `TODO_TA: <english text>` (Tamil file missing a translation) or `TODO_EN: <tamil text>` (English file missing one) — grep for these before shipping.
- `feature/welcome`'s onboarding carousel intentionally shows Tamil + English text side by side on every card (`*_title_en` / `*_desc_en` keys) regardless of the active app locale — that's a deliberate design choice, not part of the values/values-en split, so don't fold those keys into it.
- The active language (`AppLanguage`, `domain/.../model/AppLanguage.kt`) is persisted via `SettingsRepository`/DataStore (`UserSettingsRepositoryImpl`) and changed from Settings → Language (`feature/settings`). Actually applying it goes through `LocaleController` (`app/.../app/LocaleController.kt`), a thin wrapper around `AppCompatDelegate.setApplicationLocales()`: called once at cold start in `MarxistReaderApp.onCreate()` (blocking read of the persisted preference before the first UI frame) and reactively in `MainActivity`'s `LaunchedEffect(settings.language)` whenever the user changes it. `feature/settings` never calls `AppCompatDelegate` directly — that would violate the feature → app dependency rule.

## Adding a new feature module

Follow `docs/FEATURE_TEMPLATE.md` and `docs/MODULE_DEPENDENCIES.md` exactly:
1. New `feature/<name>` module, namespace `org.cpimtn.marxist.android.feature.<name>`, depending on `:domain` and `:use-cases` only (plus `:core`/`:ui:theme` as needed) — never `:data` or `:network`.
2. `<Name>Screen.kt` (Compose, no business logic), `<Name>ViewModel.kt` (single `StateFlow<*UiState>`, injects use cases only), `<Name>UiState.kt` (sealed: `Loading`/`Success`/`Empty`/`Error`).
3. Register the route in `app/.../MainScreensNavHost.kt` (or `App.kt` for a top-level route) — `navigation` module itself stays unmodified.
4. Add the module to `settings.gradle.kts` and as an `implementation(project(":feature:<name>"))` in `app/build.gradle.kts`.

`docs/ARCHITECTURE_ROADMAP.md` tracks the longer-term architecture plan (phased SOLID/Clean Architecture migration) and what's already landed vs. still open — check it before assuming a described gap is still real, since it's a living plan and some phases are already implemented (noted inline under each phase's "Outcome").
