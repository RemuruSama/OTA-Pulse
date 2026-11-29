# OTA Pulse Architecture

## Purpose

This document describes the current OTA Pulse codebase as it exists in the repository today.

> A practical map of how OTA Pulse is organized right now, with emphasis on ownership, clean modular boundaries, runtime flow, and key architectural decisions.

It is meant to help with:

- onboarding
- feature placement
- refactors
- avoiding package drift
- understanding architectural decisions and trade-offs

## Repository Shape

This repository contains three distinct pieces:

1. the Android product in [app](file:///c:/Users/abhin/AndroidStudioProjects/Otaupdater/app)
2. a static landing page in [index.html](file:///c:/Users/abhin/AndroidStudioProjects/Otaupdater/index.html) with assets in [OTAPulse](file:///c:/Users/abhin/AndroidStudioProjects/Otaupdater/OTAPulse)
3. a JSON-driven device catalog in [devices](file:///c:/Users/abhin/AndroidStudioProjects/Otaupdater/devices)

The rest of this document focuses on the Android app, because that is where the runtime and package boundaries matter most.

## Build Snapshot

From [app/build.gradle.kts](file:///c:/Users/abhin/AndroidStudioProjects/Otaupdater/app/build.gradle.kts) and [gradle/libs.versions.toml](file:///c:/Users/abhin/AndroidStudioProjects/Otaupdater/gradle/libs.versions.toml):

- single Android application module
- namespace `com.abhinav.otapulse`
- Kotlin 2.4.21 + Java 17
- Android Gradle Plugin 9.5.1 + Gradle 8.13 wrapper
- `minSdk = 29`
- `targetSdk = 37`
- `compileSdk = 37`
- `versionCode = 35`
- `versionName = 6.0.0`
- Jetpack Compose 100% UI (`composeBom = 2026.09.00`, Material 3 `1.5.0-rc01`, Material Kolor `5.0.1`)
- ViewBinding disabled (`buildFeatures { viewBinding = false; buildConfig = true; compose = true }`)
- Hilt 2.60.1 + KSP 2.3.13 (kapt completely pruned)
- WorkManager 2.12.0 (with Hilt integration)
- OkHttp 5.5.1 (networking + custom download engine)
- Room 2.8.5 (database persistence)
- Markwon 4.6.2 (core)
- Gson 2.15.0
- Protobuf Lite 4.36.2 (with protobuf Gradle plugin 0.10.0)
- XZ 1.12, Brotli 0.1.2, and Commons Compress 1.28.0 for OTA payload / extraction work
- AndroidX Navigation Compose 2.10.2
- AndroidX Lifecycle Compose 2.11.0
- Coroutines 1.11.0
- Dynamic Animation (`androidx.dynamicanimation.ktx 1.1.0`)
- Timber 5.0.1 (structured logging)

**Important Nuances**

- **100% Jetpack Compose Presentation & Legacy View Pruning**: The app has completed its migration from XML fragments and ViewBinding to a pure Jetpack Compose presentation layer. ViewBinding is explicitly disabled (`viewBinding = false`), and all legacy View/Fragment dependencies (`glide`, `flexbox`, `constraintlayout`, `recyclerview`, `fragment-ktx`, `kapt`) have been pruned. Presentation is driven by [OtaPulseApp.kt](file:///c:/Users/abhin/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/app/OtaPulseApp.kt) (`setContent { OtaPulseApp() }`) and [OtaPulseNavGraph.kt](file:///c:/Users/abhin/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/navigation/OtaPulseNavGraph.kt).
- **Navigation State Preservation & Physics Motion**: Navigation Compose bottom bar navigation preserves scroll positions, page state, and entered form inputs across destinations (`saveState = true`, `restoreState = true`). AndroidX 2.10.2 predictive pop card shrink effects (`scaleOut(0.7f)`) are overridden with smooth slide and fade transitions. The bottom bar utilizes an expandable floating pill layout with active tab labels and physics-tuned spring motion.
- **Custom OkHttp Download Engine & Streaming Range ZIP Parsing**: The app uses a custom high-performance download engine built directly on OkHttp in `core/download` with pause/resume capabilities, foreground service supervision, Wi-Fi-only constraints, bandwidth throttling, custom download location support, and ZIP64 extra field parsing (0x0001) with 64-bit disk offset alignment and extent safety.
- **Multi-Device Watchlist Subsystem**: Users can monitor firmware update status across arbitrary combinations of models and regional variants in the background via `core/watchlist` and `feature/watchlist`, executed via throttled concurrency matrix scans, with JSON import/export via the top bar overflow menu.
- **Hardened Networking & Self-Update Security**: `res/xml/network_security_config.xml` enforces HTTPS-only traffic (`cleartextTrafficPermitted="false"`), while `core/network/AppUpdateSecurity.kt` validates trusted GitHub release URLs, sanitizes downloaded APK filenames, and verifies APK signing certificates against the installed app before installation.
- **In-Memory Changelog Extraction & Machine Translation**: Remote BBK release notes panels and HTML snippets are fetched, cached in memory, parsed into clean Markdown with Markwon, and translated on demand from Chinese to English via `ota/changelog`.
- **Decoupled Home Screen Widget & Quick Settings Tile**: Standalone `RemoteViews` widgets (4x2 and 2x2) and a Quick Settings Tile provide at-a-glance status and one-tap OTA checks, decoupled from the Compose UI hierarchy via `OtaStatusStore`.
- **Offline Bundled JSON Catalog**: 150+ built-in device definitions across OnePlus, Realme, and OPPO are bundled as JSON assets in `devices/` and parsed asynchronously at runtime on `Dispatchers.IO`, supplemented by local user custom devices and favorites in Room.
- **Pre-Extraction Anti-Rollback (ARB) Protection**: Qualcomm XBL binary headers are inspected directly to extract rollback indices and prevent device bricks before firmware extraction or flashing.

## Architectural Decisions

### ADR-001: Pure Jetpack Compose Migration and Removal of Legacy Views / ViewBinding
- **Status**: Accepted
- **Context**: The app originally used a hybrid UI architecture combining traditional XML layouts, ViewBinding, and Fragments alongside Compose. Maintaining two concurrent UI models created substantial maintenance friction, required heavy legacy dependencies (`glide`, `flexbox`, `constraintlayout`, `recyclerview`, `fragment-ktx`), and complicated dynamic color extraction.
- **Decision**: Migrate all presentation exclusively to 100% Jetpack Compose (`OtaPulseApp`, Material Design 3, MaterialKolor), disable ViewBinding (`viewBinding = false`), prune legacy view dependencies and `kapt`, and route navigation through AndroidX Navigation Compose.
- **Consequences**: Unified declarative UI architecture, reduced APK and DEX overhead, streamlined dynamic theming with single-source color palettes, and zero XML layout maintenance for feature screens.

### ADR-002: Custom OkHttp Download Engine with HTTP Range-Based Remote ZIP and Partition Extraction
- **Status**: Accepted
- **Context**: OEM OTA packages are massive (4 GB – 8 GB+). Users frequently need to inspect payload manifests, verify ARB indices, or extract individual critical partitions (e.g. `boot.img`, `init_boot.img`, `vendor_boot.img`) without downloading the entire archive. Android system `DownloadManager` lacks byte-range random access, custom headers, and mid-stream payload extraction hooks.
- **Decision**: Implement a custom streaming download engine (`core/download/OkHttpDownloadEngine.kt`) with `RangeHttpClient` and `ZipRemoteParser`, supporting random-access central directory parsing, selective partition extraction over HTTP range requests, ZIP64 64-bit disk offset support, and pause/resume lifecycle in `DownloadForegroundService`.
- **Consequences**: Instant partition extraction without full ZIP download; robust resume support across app restarts; requires maintaining custom range request logic, foreground service state, and buffer safety.

### ADR-003: Offline Bundled JSON Device Catalog with Local User Overrides
- **Status**: Accepted
- **Context**: Device models, regional variants, and NV identifier mappings are numerous (150+ models) and change with new device launches. Relying on an external cloud API adds hosting costs, potential downtime, and tracking concerns.
- **Decision**: Bundle device definitions as static JSON asset files in `devices/` (`oneplus.json`, `oppo.json`, `realme.json`) packaged via Gradle `sourceSets`, parsed at runtime by `DeviceCatalogParser` on `Dispatchers.IO`, and layered with Room-backed custom devices (`CustomDeviceManager`) and favorites (`FavoritesManager`).
- **Consequences**: 100% offline functionality, effortless contribution of new devices via simple PRs to JSON files, zero hosting dependency; requires background JSON parsing off the main thread during cold start.

### ADR-004: Pre-Extraction Anti-Rollback (ARB) Protection & XBL Parsing
- **Status**: Accepted
- **Context**: Flashing firmware with an older Anti-Rollback index can permanently hard-brick Qualcomm-based devices. Users extracting boot or firmware partitions need immediate, proactive verification of rollback indices before extraction or flashing.
- **Decision**: Build a dedicated `arb` subsystem (`XblConfigParser`, `ArbChecker`, `ArbCheckerScreen`) that directly parses Qualcomm XBL / ELF headers from remote or local payloads to surface the rollback index and warn users before extraction.
- **Consequences**: High user safety; prevents bricked devices; operates locally without external database lookups; requires maintaining binary structure parsers.

### ADR-005: Multi-Device Background Watchlist & Matrix Scanner
- **Status**: Accepted
- **Context**: Power users and developers monitor update rollouts across diverse device fleets and multiple regional variations (e.g., India, Europe, Global, North America). The existing single-device Home update check only targeted local device hardware or a single selected model. Running manual queries across dozens of variants is cumbersome, and unthrottled concurrent requests risk OEM server rate-limiting and thread pool exhaustion.
- **Decision**: Introduce a dedicated Device Watchlist subsystem (`core/watchlist` and `feature/watchlist`) backed by `WatchlistRepository` (atomic DataStore JSON persistence) and `WatchlistScanner`. Implement throttled, concurrency-controlled background batch scanning with individual device/region error isolation, custom device parameters, and aggregated notifications, integrated into `SoftwareUpdateScheduler` and WorkManager periodic execution.
- **Consequences**: Users can monitor arbitrary matrices of models and regions without disrupting the primary device check. Background scans are resilient to individual network or server failures. Requires maintaining matrix scheduling, state storage, and notification channels.

### ADR-006: In-Memory Cached OTA Changelog Extraction with Inline Markdown Rendering and Dynamic Machine Translation
- **Status**: Accepted
- **Context**: BBK OTA update server responses deliver changelogs as arbitrary HTML snippets, raw strings, or remote panel URLs (`panelUrl`, `realmeUI` changelogs) predominantly in Chinese (`zh-CN`) for Chinese models. Displaying unformatted HTML or untranslated Chinese text degrades user experience, while downloading external HTML pages on every bottom sheet inspection causes redundant network calls and slow rendering.
- **Decision**: Implement an asynchronous multi-stage changelog processing pipeline in `ota/changelog`:
  1. Remote panel URL fetching via `OtaChangelogFetcher` backed by an in-memory OkHttp cache.
  2. Clean HTML-to-Markdown parsing via `OtaChangelogParser` removing web boilerplate and extracting structured bullet points.
  3. On-demand Chinese-to-English machine translation via `OtaTranslator` using Google Translate REST endpoint with caching and fallback.
  4. Native Markwon integration in Jetpack Compose via `OtaChangelogCard` with collapsible cards, raw/markdown toggling, and clipboard actions.
- **Consequences**: Fast, readable, and localized release notes displayed directly inside the native Compose UI without WebView overhead; resilient fallback to raw text or untranslated content if translation fails; zero additional paid API dependencies.

### ADR-007: App Widget & Quick Settings Integration with Decoupled State Broadcasting via `OtaStatusStore`
- **Status**: Accepted
- **Context**: Users need at-a-glance visibility into update availability and the ability to trigger checks immediately without opening the application. Android App Widgets and Quick Settings Tiles run in separate process lifecycles and need fast, non-blocking access to the latest check results without instantiating heavy Compose ViewModels or Hilt navigation graphs.
- **Decision**: Build a decoupled broadcast and persistence mechanism centered around `OtaStatusStore` (thread-safe preferences store). `OtaAppWidgetProvider` (responsive 4x2 / 2x2 RemoteViews with Material 3 Monet dynamic coloring and AMOLED black styling) and `OtaQuickTileService` (one-tap Quick Settings Tile) read and write to `OtaStatusStore`. Update checks triggered from widgets or tiles dispatch WorkManager tasks or direct background coroutines, updating widget/tile states via atomic broadcast intents.
- **Consequences**: Instantaneous widget rendering and Quick Settings toggling with zero cold-start delay into the Compose app; supports both Monet dynamic colors and pure black AMOLED theming; requires maintaining RemoteViews XML layouts alongside Compose.

### ADR-008: Navigation Compose State Preservation and Expandable Physics-Driven Navigation Bar
- **Status**: Accepted
- **Context**: In Navigation Compose, switching bottom navigation tabs or navigating to sub-tools and back previously recreated composable hierarchies, destroying scroll positions, form inputs (such as complex manual query parameters or partition filter inputs), and transient search filters. Additionally, standard Navigation Compose 2.10 introduced predictive back scale-out animations (`scaleOut(0.7f)`) that shrank the entire screen card awkwardly, and standard bottom bars lacked visual hierarchy and feedback.
- **Decision**:
  1. Adopt `saveState = true` / `restoreState = true` with `popUpTo(startDestination) { saveState = true }` across bottom navigation routes, combined with `rememberSaveable` for input fields.
  2. Override Navigation Compose 2.10 predictive pop scale-down with slide-in/slide-out and fade transitions (`NavigationAnimations.kt`).
  3. Introduce an expandable pill bottom navigation bar with spring-based motion physics (`Motion.kt`), dynamic active tab labels, tactile press pop, and dynamic bottom bar height broadcasting (`LocalNavBarHeight`).
- **Consequences**: Seamless navigation without lost user input or scroll reset; fluid tactile UI matching modern Android physics standards; requires careful tracking of inset heights to prevent content overlap.

## App Entry Points

**From** [AndroidManifest.xml](file:///c:/Users/abhin/AndroidStudioProjects/Otaupdater/app/src/main/AndroidManifest.xml):

- application class: [OtaPulseApplication.kt](file:///c:/Users/abhin/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/app/OtaPulseApplication.kt)
- launcher activity: [MainActivity.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/app/MainActivity.kt) — exported, launcher intent (`setContent { OtaPulseApp() }`)
- secondary activity: [InAppBrowserActivity.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/feature/browser/InAppBrowserActivity.kt)
- secondary activity: [JsonOutputActivity.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/feature/otatools/ui/JsonOutputActivity.kt)
- receiver: [DownloadActionReceiver.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/core/receiver/DownloadActionReceiver.kt) (not exported)
- receiver: [BootCompletedReceiver.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/core/receiver/BootCompletedReceiver.kt) (exported, handles `BOOT_COMPLETED` + `LOCKED_BOOT_COMPLETED` to reschedule checks via `SoftwareUpdateScheduler`)
- receiver: [OtaAppWidgetProvider.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/feature/widget/OtaAppWidgetProvider.kt) (exported, handles `APPWIDGET_UPDATE` + `WIDGET_CHECK_NOW`)
- service: [OtaQuickTileService.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/feature/quicktile/OtaQuickTileService.kt) (exported, permission `BIND_QUICK_SETTINGS_TILE`)
- service: [DownloadForegroundService.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/core/download/DownloadForegroundService.kt) (`foregroundServiceType=dataSync`)
- service: `SystemForegroundService` (WorkManager foreground, `foregroundServiceType=dataSync`)
- provider: `FileProvider` with `@xml/file_paths`
- provider: `InitializationProvider` (removes `WorkManagerInitializer` for custom init)
- locale service: `AppLocalesMetadataHolderService` (disabled, auto locale storage)

[OtaPulseApplication.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/app/OtaPulseApplication.kt) wires Hilt and WorkManager, schedules periodic checks via [SoftwareUpdateScheduler.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/core/worker/SoftwareUpdateScheduler.kt), and applies Dynamic Color / locale configurations when available.

**Manifest Permissions:**

- `INTERNET`, `ACCESS_NETWORK_STATE`
- `WRITE_EXTERNAL_STORAGE` (`maxSdkVersion 29`), `READ_EXTERNAL_STORAGE` (`maxSdkVersion 29`)
- `MANAGE_EXTERNAL_STORAGE`
- `POST_NOTIFICATIONS`
- `VIBRATE`
- `WAKE_LOCK`
- `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`
- `RECEIVE_BOOT_COMPLETED`
- `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`
- `REQUEST_INSTALL_PACKAGES`

## Top-Level Source Layout

**Main Package Root**

```text
app/src/main/java/com/abhinav/otapulse/
├─ app/
├─ arb/
├─ catalog/
├─ core/
├─ di/
├─ feature/
├─ navigation/
└─ ota/
```

This layout represents a modern, modularized Android codebase separating app startup shell, Compose navigation, feature-specific UI and business logic, domain device catalogs, engine primitives (`ota`/`arb`), and shared `core` utilities.

## Package Ownership

### `app`

This package is the application shell and Compose root container.

Key files:

- [MainActivity.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/app/MainActivity.kt)
- [MainViewModel.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/app/MainViewModel.kt)
- [OtaPulseApp.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/app/OtaPulseApp.kt)
- [OtaPulseApplication.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/app/OtaPulseApplication.kt)

What it owns:

- app startup, WorkManager initialization, and Hilt wiring (`OtaPulseApplication`)
- periodic update scheduling registration (`SoftwareUpdateScheduler`)
- splash screen installation (`installSplashScreen()`)
- edge-to-edge window decor and first-launch permission flows (`MainActivity`)
- Compose root `Scaffold`, expandable floating pill bottom navigation bar with active tab labels and physics motion, global top app bar, search bar state, and dialog coordination (`OtaPulseApp`)
- navigation state preservation across bottom navigation bar clicks (`saveState = true`, `restoreState = true`)

Current reality:

- `MainActivity` is minimal and delegates presentation logic directly to `OtaPulseApp()`.
- `OtaPulseApp` orchestrates bottom navigation items (`Home`, `Devices`, `Watchlist`, `Downloads`, `History`, `Tools`, `Settings`), wires dynamic bottom bar height through `LocalNavBarHeight`, and coordinates global haptic feedback and sheet dialogs.

### `navigation`

This package owns global Jetpack Compose navigation definitions, transition animations, and insets.

Structure:

```text
navigation/
├─ LocalNavBarHeight.kt
├─ NavigationAnimations.kt
├─ OtaPulseNavGraph.kt
└─ Screen.kt
```

Responsibilities:

- strong/typed route declarations via sealed class `Screen` (`Screen.HomeUpdate`, `Screen.Devices`, `Screen.Watchlist`, `Screen.Downloads`, `Screen.History`, `Screen.OtaTools`, `Screen.Settings`, `Screen.About`, `Screen.Libraries`, `Screen.ManualQuery`, `Screen.PartitionExtraction`, `Screen.LinkResolver`, `Screen.ArbChecker`, `Screen.InAppBrowser`)
- `NavHost` setup connecting every `Screen` route to its corresponding `@Composable` feature screen (`OtaPulseNavGraph`)
- customized enter/exit slide and fade animation transitions across screen boundaries, overriding AndroidX Navigation Compose 2.10 predictive pop scale-down with slide transitions (`NavigationAnimations`)
- dynamic bottom bar height broadcasting across composition scopes via `LocalNavBarHeight`

### `feature`

This package owns user-facing product flows and `@Composable` screens. Current feature directories are:

- `about`
- `browser`
- `devicecatalog`
- `devices`
- `downloads`
- `history`
- `otatools`
- `quicktile`
- `settings`
- `updates`
- `watchlist`
- `widget`

#### `feature/watchlist`

Monitors firmware releases across a personalized device matrix with throttled background scans.

Structure:

```text
feature/watchlist/
└─ ui/
   ├─ AddCustomWatchlistDialog.kt
   ├─ WatchlistScreen.kt
   └─ WatchlistViewModel.kt
```

Responsibilities:

- browsing and managing watched devices with region variant badges, status chips, target version tracking, and JSON import/export in the top bar overflow menu (`WatchlistScreen.kt`)
- adding custom devices with model, name, brand, NV identifier, server URL, and multiple region selections (`AddCustomWatchlistDialog.kt`)
- manual and background trigger of batch matrix scans with per-card progress and error isolation (`WatchlistViewModel.kt`)

#### `feature/devicecatalog` & `feature/devices`

The device catalog browsing flow is split across two specialized feature packages:

**Presentation (`feature/devicecatalog/ui/`)**:

- [DeviceCatalogScreen.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/feature/devicecatalog/ui/DeviceCatalogScreen.kt) — searchable, filterable grid/list presentation of supported devices and favorites
- [AddDeviceScreen.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/feature/devicecatalog/ui/AddDeviceScreen.kt) — custom device definition creation screen
- [OtaDetailsSheet.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/feature/devicecatalog/ui/OtaDetailsSheet.kt) — rich bottom sheet displaying full OTA metadata, direct link options, unified action buttons (Copy Link, Share, Download), and partition extraction controls
- [OtaChangelogCard.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/feature/devicecatalog/ui/OtaChangelogCard.kt) — Markwon-rendered changelog card supporting expand/collapse, raw toggle, one-tap Chinese-to-English translation, and clipboard actions
- [WatchlistRegionPickerDialog.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/feature/devicecatalog/ui/WatchlistRegionPickerDialog.kt) — dialog allowing users to add catalog devices directly to the Watchlist across specified regions

**Domain & ViewModels (`feature/devices/`)**:

- `domain/` — `FetchOtaDetailsUseCase`, `FetchOtaUpdateUseCase`, `GetDevicesUseCase`, `ToggleFavoriteUseCase`
- `ui/` — `DevicesViewModel.kt`, `AddDeviceViewModel.kt`

Responsibilities:

- device browsing, search, and region/variant filtering
- favorites management
- custom device creation and persistence
- OTA details presentation, changelog parsing/translation, and extraction preparation

#### `feature/widget` & `feature/quicktile`

At-a-glance home screen widgets and Quick Settings integration.

Structure:

```text
feature/
├─ quicktile/
│  └─ OtaQuickTileService.kt
└─ widget/
   └─ OtaAppWidgetProvider.kt
```

Responsibilities:

- responsive 4x2 and 2x2 home screen widgets with Material 3 dynamic Monet coloring, Pure Black AMOLED synchronization, tactile ripple feedback, and manual check button (`OtaAppWidgetProvider.kt`)
- one-tap Quick Settings Tile check from the Android notification shade (`OtaQuickTileService.kt`)
- communicating with `core/preferences/OtaStatusStore.kt` to broadcast and persist check states with zero cold-start Compose overhead

#### `feature/downloads`

This owns the download queue presentation and file lifecycle management.

Structure:

```text
feature/downloads/
├─ data/
│  └─ DownloadManager.kt
├─ domain/
│  ├─ DeleteFileUseCase.kt
│  ├─ DownloadRepository.kt
│  ├─ EnqueueDownloadUseCase.kt
│  ├─ GetDownloadsUseCase.kt
│  └─ GetTargetFileUseCase.kt
└─ ui/
   ├─ DownloadsScreen.kt
   └─ DownloadsViewModel.kt
```

Responsibilities:

- enqueue, pause, resume, retry, cancel, and delete download records
- target file path generation and canonical path traversal validation
- exposing download-state flows to Compose (`DownloadsScreen.kt`) with staggered entrance animations
- orchestrating download operations through domain use cases and `DownloadManager.kt`

#### `feature/history`

This feature tracks and displays past OTA query lookups.

Structure:

```text
feature/history/
├─ data/
│  ├─ local/
│  │  ├─ OtaHistoryDao.kt
│  │  └─ OtaHistoryEntity.kt
│  ├─ OtaHistoryRepository.kt
│  └─ OtaHistoryRepositoryImpl.kt
└─ ui/
   ├─ HistoryScreen.kt
   └─ OtaHistoryViewModel.kt
```

Responsibilities:

- persisting query history locally via Room database (`OtaHistoryDao`, `OtaHistoryEntity`)
- displaying past query cards (`HistoryScreen.kt`) with one-click re-query support, canonical search query filtering, and animated empty states

#### `feature/updates`

This feature powers the Home Screen update experience.

Structure:

```text
feature/updates/
└─ ui/
   ├─ HomeUpdateScreen.kt
   ├─ HomeUpdateUiState.kt
   └─ HomeUpdateViewModel.kt
```

Responsibilities:

- Home screen discovery card (`HomeUpdateScreen.kt`) showing hardware model, SoC details, device codename, region/variant, equalized spec card heights, and software update status
- background check trigger, state management, and synchronization with `OtaStatusStore` (`HomeUpdateViewModel.kt`)

#### `feature/otatools`

This is the central hub for advanced OTA diagnostic and extraction utilities.

Structure:

```text
feature/otatools/
├─ data/
│  └─ ArbLookupService.kt
└─ ui/
   ├─ ArbCheckerScreen.kt
   ├─ JsonOutputActivity.kt
   ├─ LinkResolverScreen.kt
   ├─ ManualQueryScreen.kt
   ├─ OtaToolsScreen.kt
   ├─ OtaToolsViewModel.kt
   └─ PartitionExtractionScreen.kt
```

Included tools:

- **Manual Query** (`ManualQueryScreen.kt`) — custom parameter querying, region name display, dropdown hints, state preservation, and direct JSON sharing
- **Partition Extraction** (`PartitionExtractionScreen.kt`) — payload manifest inspection and selective partition extraction
- **Link Resolver** (`LinkResolverScreen.kt`) — direct OTA link validation and resolution
- **ARB Checker** (`ArbCheckerScreen.kt` & `ArbLookupService.kt`) — Anti-Rollback index inspection and safety verification
- **JSON Output** (`JsonOutputActivity.kt`) — raw JSON display and share actions
- **Hub Navigation** (`OtaToolsScreen.kt` & `OtaToolsViewModel.kt`) — unified card grid with staggered entrance animations linking to all tools and the Device Watchlist

#### `feature/browser`

In-app WebView browser flow.

Files:

- [InAppBrowserActivity.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/feature/browser/InAppBrowserActivity.kt) (fallback activity)
- [InAppBrowserScreen.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/feature/browser/ui/InAppBrowserScreen.kt) (Compose screen)

Responsibilities:

- edge-to-edge in-app browsing for OTA links and documentation
- hardened security policies (`MIXED_CONTENT_NEVER_ALLOW`, disabled local file and content access)
- desktop-mode toggle, share/copy controls, and external browser handover

#### `feature/settings`

Owns app preferences, data import/export, app updates, and open-source licenses display.

Structure:

```text
feature/settings/
├─ AppUpdateRepository.kt
├─ AppUpdateRepositoryImpl.kt
├─ CheckAppUpdateUseCase.kt
├─ SettingsViewModel.kt
├─ libraries/
│  └─ ui/
│     └─ LibrariesScreen.kt
└─ ui/
   ├─ AppUpdateScreen.kt
   ├─ CheckIntervalDialog.kt
   ├─ SettingsDialogs.kt
   └─ SettingsScreen.kt
```

Responsibilities:

- theme selection (`Holographic`, `Monochrome`, light/dark, dynamic colors, AMOLED black) via `SettingsScreen.kt` and `SettingsDialogs.kt`
- redesigned check interval cadence selector (15 min – 24 h in 15-minute steps via `CheckIntervalDialog.kt`) for background update checks
- download management preferences (Wi-Fi-only downloads, bandwidth throttling, and custom download location picker)
- browser preferences and ARB detection toggle
- SAF-based import/export of custom device backups
- hardened app self-updating (`AppUpdateScreen.kt`, `CheckAppUpdateUseCase`, and `AppUpdateSecurity`)
- open-source libraries listing (`LibrariesScreen.kt`)

#### `feature/about`

Project info, developer profiles, and release notes screen.

Files:

- [AboutScreen.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/feature/about/ui/AboutScreen.kt)
- [WhatsNewSheet.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/feature/about/ui/WhatsNewSheet.kt)

Responsibilities:

- displays developer profile links (GitHub/LinkedIn), project links, version information, and release changelog.

### `catalog`

This package owns device catalog parsing and user persistence (favorites, custom devices).

Structure:

```text
catalog/
├─ model/
│  ├─ PredefinedDevice.kt
│  ├─ Region.kt
│  └─ RegionData.kt
└─ repository/
   ├─ CustomDeviceManager.kt
   ├─ DeviceCatalogParser.kt
   ├─ DeviceRepository.kt
   ├─ DeviceRepositoryImpl.kt
   └─ FavoritesManager.kt
```

Architectural rules:

- all built-in device definitions are stored in the top-level `devices/` directory (`oneplus.json`, `oppo.json`, `realme.json`).
- `DeviceCatalogParser` parses asset JSONs asynchronously off the main thread (`Dispatchers.IO`), generating firmware group trees and region definitions.
- `catalog/repository` owns user persistence (`FavoritesManager`, `CustomDeviceManager`).

### `ota`

This package owns the core OTA engine behavior, changelog handling, and streaming extraction.

Structure:

```text
ota/
├─ changelog/
│  ├─ OtaChangelogFetcher.kt
│  ├─ OtaChangelogParser.kt
│  └─ OtaTranslator.kt
├─ engine/
│  ├─ LocalOtaAccess.kt
│  ├─ OtaExtractor.kt
│  ├─ OtaRepository.kt
│  └─ OtaRepositoryImpl.kt
├─ network/
│  ├─ OtaApi.kt
│  ├─ RangeHttpClient.kt
│  └─ ServerCapabilityChecker.kt
├─ payload/
│  ├─ PayloadExtractor.kt
│  └─ PayloadManifest.kt
├─ resume/
│  └─ ExtractionState.kt
├─ utils/
│  └─ BsDiffApplier.kt
└─ zip/
   └─ ZipRemoteParser.kt
```

Responsibilities:

- server query execution (`OtaApi`, `OtaRepository`)
- range-request HTTP support and capability detection (`RangeHttpClient`, `ServerCapabilityChecker`)
- remote ZIP inspection with ZIP64 extra field (0x0001) parsing, 64-bit disk offset alignment, and buffer safety (`ZipRemoteParser`)
- payload manifest extraction with extent alignment and buffer limits (`PayloadExtractor`, `PayloadManifest`)
- differential patch application with safety bounds (`BsDiffApplier`)
- extraction state tracking (`ExtractionState`, `OtaExtractor`)
- changelog fetching with in-memory cache, HTML-to-Markdown parsing, and Chinese-to-English translation (`OtaChangelogFetcher`, `OtaChangelogParser`, `OtaTranslator`)

### `arb`

Anti-Rollback and extraction-safety verification subsystem.

Structure:

```text
arb/
├─ parser/
│  ├─ ArbChecker.kt
│  └─ XblConfigParser.kt
└─ worker/
   └─ PartitionExtractorWorker.kt
```

Responsibilities:

- XBL binary parsing and ARB index extraction (`XblConfigParser`, `ArbChecker`)
- background extraction execution via `PartitionExtractorWorker` with canonical destination directory validation

### `core`

This package owns shared infrastructure across the application.

Subpackages:

- `common` — utilities (`AnimationUtils`, `Crypto`, `DeviceUtils`, `FormatUtils`, `HapticUtils`, `InAppBrowser`, `LocaleHelper`, `Mappers`, `Md5Verifier`, `OtaUtils`, `PendingOtaDetailsHolder`, `PermissionHelper`), plus UI card/JSON/share generation helpers (`OtaCardGenerator.kt`, `OtaJsonOutputHelper.kt`, `OtaShareHelper.kt`)
- `database` — Room database setup (`AppDatabase`, `Converters`)
- `download` — custom OkHttp download engine (`OkHttpDownloadEngine.kt`, `DownloadForegroundService.kt`, `DownloadRecord`, `DownloadListener`, `DownloadStatus`, `DownloadError`)
- `model` — shared domain models (`AppUpdateInfo`, `Device`, `DownloadInfo`, `OtaError`, `OtaHistoryEntry`, `OtaRequest`, `OtaUpdate`, `RegionVariant`, `WatchlistDevice.kt`)
- `network` — networking primitives (`AppUpdateDownloader.kt`, `AppUpdateSecurity.kt`, `Component`, `CustomOtaRequest`, `Data`, `GitHubUpdater`, `OtaResolver`, `Request.kt`)
- `notifications` — notification helpers (`DownloadNotificationHelper.kt`)
- `preferences` — datastore preferences (`AppSettingsPreferences.kt`, `ThemePreferences.kt`, `OtaStatusStore.kt`)
- `receiver` — broadcast receivers (`BootCompletedReceiver.kt`, `DownloadActionReceiver.kt`)
- `ui` — shared Compose design system (`DialogEffects`, `WavyCircularProgressIndicator`), `components/` (17 reusable composables including `BentoGridLayout`, `EmptyState`, `ErrorState`, `FloatingSearchBar`, `HolographicSurface`, `LoadingState`, `OtaAnimations`, `OtaButton`, `OtaCard`, `OtaDialogs`, `OtaSwitch`, `OtaTextField`, `OtaTopAppBar`, `ProgressSheet`, `ShimmerSkeleton`, `StackListAnimations`, `WavyProgressComposable`), and `theme/` (`Color`, `HolographicTheme`, `Motion.kt` spring physics, `Shape`, `Theme`, `ThemeMode`, `Type` with Fire OS font fallback)
- `watchlist` — `WatchlistRepository.kt` (atomic DataStore JSON persistence) and `WatchlistScanner.kt` (throttled multi-device matrix scan engine)
- `worker` — WorkManager workers and schedulers (`DownloadWorker`, `SoftwareUpdateCheckWorker.kt`, `SoftwareUpdateScheduler.kt`)

### `di`

Hilt dependency injection modules.

Files:

- [AppModule.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/di/AppModule.kt)
- [DatabaseModule.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/di/DatabaseModule.kt)
- [RepositoryModule.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/di/RepositoryModule.kt)
- [Qualifiers.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/di/Qualifiers.kt)

Provides:

- Room database and DAOs
- OkHttpClient singletons and network qualifiers
- `OtaExtractor` and repository interface bindings (`OtaRepository`, `DeviceRepository`, `DownloadRepository`, `OtaHistoryRepository`, `AppUpdateRepository`)

## Runtime Flow

The runtime flow proceeds as follows:

1. [OtaPulseApplication.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/app/OtaPulseApplication.kt) initializes Hilt and WorkManager, and invokes `SoftwareUpdateScheduler` to schedule periodic update checks.
2. [MainActivity.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/app/MainActivity.kt) launches, installs the splash screen, checks permissions, and delegates presentation to `setContent { OtaPulseApp() }`.
3. [OtaPulseApp.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/app/OtaPulseApp.kt) renders the root Compose `Scaffold`, wires the expandable pill navigation bar, broadcasts `LocalNavBarHeight`, and delegates screen routing to [OtaPulseNavGraph.kt](file:///c:/Users/abhinav/AndroidStudioProjects/Otaupdater/app/src/main/java/com/abhinav/otapulse/navigation/OtaPulseNavGraph.kt).
4. Feature screens (`feature/*/ui/*.kt`) consume data flows from ViewModels, which coordinate with use cases or repository interfaces. Tab switching preserves scroll and form state via `saveState = true`.
5. Device definitions flow from `catalog/repository/DeviceRepository` parsing the `devices/*.json` files on `Dispatchers.IO`.
6. OTA requests and payload extractions run through `ota/engine/OtaRepository`.
7. Release notes and changelogs are fetched, parsed to Markdown, and translated on demand via `ota/changelog` (`OtaChangelogFetcher`, `OtaChangelogParser`, `OtaTranslator`).
8. Watchlist devices and multi-region scan operations run through `core/watchlist` (`WatchlistRepository`, `WatchlistScanner`).
9. ARB checks and partition safety operations run through `arb/`.
10. Downloads are managed by `DownloadManager` in `feature/downloads/data`, which controls the `OkHttpDownloadEngine` and `DownloadForegroundService` in `core/download`.
11. Home screen widgets (`OtaAppWidgetProvider`) and Quick Settings tile (`OtaQuickTileService`) read and write check states via `OtaStatusStore`.
12. `BootCompletedReceiver` wakes after device reboot to reschedule background firmware update checks and watchlist scans via `SoftwareUpdateScheduler`.

## Resource Layer & Localization

The resource tree (`app/src/main/res/`) supports comprehensive layout, drawable, widget, and localization assets:

- **Localization (25 regional locales)**: `values-ar`, `values-bn`, `values-de`, `values-es`, `values-fil`, `values-fr`, `values-hi`, `values-id`, `values-in`, `values-it`, `values-ja`, `values-ms`, `values-pt`, `values-pt-rBR`, `values-pt-rPT`, `values-ru`, `values-th`, `values-tl`, `values-tr`, `values-ur`, `values-vi`, `values-zh`, `values-zh-rCN`, `values-zh-rTW`, plus default English (`values`).
- **Theming**: Compose `HolographicTheme` and `MaterialKolor` drive dynamic colors, while `values` / `values-night` provide baseline window attributes and splash decor.
- **Home Screen Widget Layouts & Monet Sync**: `widget_ota_pulse.xml` (4x2) and `widget_ota_pulse_compact.xml` (2x2) with Monet system color resources in `values-v31` / `values-night-v31` and Pure Black AMOLED drawables.
- **Drawables & Mipmaps**: Density-qualified vector icons, adaptive app icons, and background shapes across `anydpi`, `hdpi` through `xxxhdpi` buckets.
- **Security Config**: `xml/network_security_config.xml` enforces HTTPS-only network traffic (`cleartextTrafficPermitted="false"`).

## Testing Reality

Automated tests cover shared utilities, logging/crash handling, data parsers, network payloads, search logic, changelog parsing, translation, watchlist operations, animations, and core primitives:

- **Unit tests (`app/src/test/java/`)** — 18 suites:
  1. `ExampleUnitTest.kt` — Baseline sanity check
  2. `app/LoggingAndCrashTest.kt` — Logging initialization and uncaught crash handling verification
  3. `catalog/repository/DeviceCatalogParserTest.kt` — Device JSON parsing, model integrity, and region validation
  4. `core/common/OtaUtilsTest.kt` — Region resolution, query parameter mapping, and URL validation
  5. `core/network/ColorOs17SupportTest.kt` — ColorOS 17 / Android 17 branch payload verification
  6. `core/preferences/OtaStatusStoreTest.kt` — Widget and Quick Settings Tile preference persistence, serialization, and state broadcast
  7. `core/ui/theme/OtaPulseMotionTest.kt` — Motion specifications, spring animations, and easing curves
  8. `core/watchlist/WatchlistRepositoryTest.kt` — Watchlist persistence, device addition/removal, and update state tracking
  9. `feature/history/HistorySearchFilterTest.kt` — Search query filtering, fuzzy matches, and query canonicalization
  10. `navigation/NavigationAnimationsTest.kt` — Enter/exit route transition specs and predictive pop transition overrides
  11. `ota/changelog/OtaChangelogFetcherTest.kt` — Asynchronous remote changelog fetching and in-memory cache validation
  12. `ota/changelog/OtaChangelogParserTest.kt` — BBK HTML panel and release notes parsing into clean Markdown
  13. `ota/changelog/OtaTranslatorTest.kt` — Chinese to English translation parsing, escaping, and fallback handling
  14. `ota/utils/BsDiffApplierTest.kt` — Differential patch application and boundary safety checks
  15. `ota/zip/ZipRemoteParserTest.kt` — ZIP64 extra field parsing, central directory offsets, and buffer boundary validation
  16. `util/CryptoTest.kt` — AES cryptographic routines and decryption bounds
  17. `util/FormatUtilsTest.kt` — Data size formatting, timestamp parsing, and string transformations
  18. `util/RequestTest.kt` — OTA request serialization and response body error tolerance
- **Instrumented tests (`app/src/androidTest/java/`)**:
  - `ExampleInstrumentedTest.kt` — Android package context verification

## Current Pressure Points

The following files carry substantial layout, dialog, and business logic, and represent candidates for continued modularization:

1. **`ManualQueryScreen.kt` (64.9 KB)**: Handles comprehensive manual parameters, region drop-downs, validation, state preservation, and direct JSON sharing.
2. **`WatchlistScreen.kt` (64.4 KB)**: Multi-device watchlist grid/list, region chips, scan triggers, import/export actions, error states, and contextual actions.
3. **`HomeUpdateScreen.kt` (62.8 KB)**: Device discovery card, SoC details, animations, equalized build type & region spec cards, and update status cards.
4. **`AboutScreen.kt` (57.0 KB)**: Rich presentation of developer cards, project information, changelogs, and donation links.
5. **`ArbCheckerScreen.kt` (55.4 KB)**: Anti-Rollback index inspection, ELF header verification, and danger warning displays.
6. **`OtaDetailsSheet.kt` (53.2 KB)**: Deep OTA metadata presentation, changelog card hosting, partition selector, and unified action controls.
7. **`SettingsScreen.kt` (51.1 KB)**: Preference categories, theme switches, download preferences, backup import/export, and dialog hooks.
8. **`DownloadsScreen.kt` (50.8 KB)**: Download progress cards, pause/resume actions, retry states, and delete confirmations.
9. **`DeviceCatalogScreen.kt` (48.6 KB)**: Searchable/filterable device grid, category tabs, and favorite toggles.
10. **`HistoryScreen.kt` (43.8 KB)**: Searchable history list, swipe actions, filter chips, and re-query actions.
11. **`PartitionExtractionScreen.kt` (43.2 KB)**: Manifest inspection, selective partition extraction controls, and bottom extraction status card with auto-scroll.
12. **`AddDeviceScreen.kt` (33.6 KB)**: Custom device entry form with validation and region definitions.
13. **`LocalOtaAccess.kt` (32.7 KB)**: Local storage access routines and SAF file bindings.
14. **`AddCustomWatchlistDialog.kt` (32.1 KB)**: Multi-region custom watchlist device entry dialog.
15. **`OtaToolsViewModel.kt` (30.8 KB)**: State coordination for all OTA tool operations.
16. **`OkHttpDownloadEngine.kt` (28.4 KB) & `DownloadManager.kt` (27.5 KB)**: Range requests, file stream safety, storage paths, bandwidth throttling, atomic state updates, and notification synchronization.
17. **`InAppBrowserScreen.kt` (26.0 KB)**: Hardened Compose WebView browser with desktop-mode toggle and share/copy controls.
18. **`OtaPulseApp.kt` (25.7 KB)**: Root scaffold, expandable pill bottom navigation bar, dynamic insets, and state preservation.
19. **`SettingsDialogs.kt` (24.5 KB) & `CheckIntervalDialog.kt` (20.9 KB)**: Preference dialogs and background check cadence selection.
20. **`AppUpdateScreen.kt` (23.3 KB) & `OtaChangelogCard.kt` (21.1 KB)**: Self-update presentation with signature verification and Markwon changelog rendering with translation toggling.

## Placement Rules

When contributing code:

1. Put user-facing Compose screens in the owning `feature/*/ui/` directory.
2. Put navigation routes and `NavHost` declarations in `navigation/`.
3. Put new device definitions in the `devices/` top-level JSON files, and catalog logic/persistence in `catalog/`.
4. Put OTA engine logic in `ota/`, changelog parsing and translation in `ota/changelog/`, and rollback/safety logic in `arb/`.
5. Put multi-device watchlist persistence and batch scanning logic in `core/watchlist/`, and its presentation in `feature/watchlist/`.
6. Put app widget and Quick Settings logic in `feature/widget/` and `feature/quicktile/`, using `core/preferences/OtaStatusStore.kt` for state synchronization.
7. Put app shell coordination in `app/`.
8. Put shared infrastructure in `core/` only when actually used across multiple feature boundaries.
9. Keep `di/` focused on wiring singletons and qualifiers.
10. Document significant architectural changes or library migrations under Architectural Decisions in this document.
11. Treat `index.html` and `OTAPulse/` as static web assets outside the Android runtime.

## Final Principle

OTA Pulse stays maintainable when ownership is obvious:

- `app` runs the shell, Compose root, and bottom navigation bar
- `navigation` owns routes, insets (`LocalNavBarHeight`), and navigation transitions
- `feature` owns product screens (`about`, `browser`, `devicecatalog`, `devices`, `downloads`, `history`, `otatools`, `quicktile`, `settings`, `updates`, `watchlist`, `widget`)
- `catalog` owns parsing supported devices and user persistence
- `ota` owns OTA engine behavior, remote ZIP inspection, and changelog/translation pipelines
- `arb` owns rollback and extraction safety
- `core` owns shared utilities, preferences (`OtaStatusStore`), download engine, watchlist repository/scanner, worker schedulers, and shared UI design system (`core/ui/components`)
- `di` wires dependencies together

If new code does not clearly belong to one of those owners, stop and decide before adding it.
