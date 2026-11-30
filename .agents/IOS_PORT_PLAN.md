# iOS Port Plan: Toy Collection / Gepetto Toy Database Manager (Living Document)

> **Document Status**: Living Roadmap & Technical Specification  
> **Target Application**: Toy Collection / Gepetto Toy Database Manager (`~/valdetaro/ToyCollection`)  
> **Workspace**: `~/valdetaro`  
> **Document Location**: `~/valdetaro/ToyCollection/.agents/IOS_PORT_PLAN.md`  
> **Last Updated**: 2026-11-30 (Rev 2 — Replaced SFTP stub/gating with full native iOS SFTP support via SwiftNIO/Citadel bridge, matching Android SFTP functionality 100%)  
> **Current Phase**: Phase 1 (Ready to start — Phase 0 shared libraries `GepettoLabs` already have iOS artifacts on Maven Central; Step 0.3 optional cleanup remains open)

---

## Table of Contents
0. [How to Use This Living Document](#0-how-to-use-this-living-document)
1. [Executive Summary & Current Architectural State](#1-executive-summary--current-architectural-state)
2. [Prerequisites & Development Tools Setup](#2-prerequisites--development-tools-setup)
3. [Testing Strategy: Simulator and iPhone 16](#3-testing-strategy-simulator-and-iphone-16)
4. [Apple Developer Account & App Store Approval Process](#4-apple-developer-account--app-store-approval-process)
5. [Architectural Dependency Graph & Feature Matrix](#5-architectural-dependency-graph--feature-matrix)
6. [Detailed Technical Specification](#6-detailed-technical-specification)
   - 6.1 [Step 0: Shared Libraries (`GepettoLabs`) Status & Transitive Resolution](#61-step-0-shared-libraries-gepettolabs-status--transitive-resolution)
   - 6.2 [Step 1: Gradle Configuration (`libs.versions.toml` & `composeApp/build.gradle.kts`)](#62-step-1-gradle-configuration-libsversionstoml--composeappbuildgradlekts)
   - 6.3 [Step 2: Native SQLite Database on iOS (`IosToyDatabase`)](#63-step-2-native-sqlite-database-on-ios-iostoydatabase)
   - 6.4 [Step 3: Platform Helpers (`PlatformHostHelper`, `SettingsStorage`, `LocaleHelper`, `StoragePermission`)](#64-step-3-platform-helpers-platformhosthelper-settingsstorage-localehelper-storagepermission)
   - 6.5 [Step 4: File System, Image Resolution, & Native Photo Picker (`ImageResolver.ios.kt`, `PlatformSupport.ios.kt`)](#65-step-4-file-system-image-resolution--native-photo-picker-imageresolverioskt-platformsupportioskt)
   - 6.6 [Step 5: Streaming ZIP Backup & Restore on iOS (`BackupArchive.ios.kt`, `BackupFileHelper.ios.kt`)](#66-step-5-streaming-zip-backup--restore-on-ios-backuparchiveioskt-backupfilehelperioskt)
   - 6.7 [Step 6: Full SFTP Synchronization & Services on iOS (`IosSftpService`, `ImportExportServiceIos`, `InfoScreen`)](#67-step-6-full-sftp-synchronization--services-on-ios-iossftpservice-importexportserviceios-infoscreen)
   - 6.8 [Step 7: iOS Entry Point (`composeApp/src/iosMain/kotlin/Main.kt`)](#68-step-7-ios-entry-point-composeappsrciosmainkotlinmainkt)
   - 6.9 [Step 8: `iosApp` Xcode Project Wrapper (XcodeGen + Citadel SFTP Package)](#69-step-8-iosapp-xcode-project-wrapper-xcodegen--citadel-sftp-package)
7. [Phase-by-Phase Execution Plan for Agents](#7-phase-by-phase-execution-plan-for-agents)
8. [Living Document Changelog](#8-living-document-changelog)
9. [Bug, Blocker & Issue Tracker](#9-bug-blocker--issue-tracker)

---

## 0. How to Use This Living Document

Any agent picking up or continuing work on the Toy Collection iOS port **MUST** follow these rules:

1. **Read Workspace & Project Rules First**:
   - Read `~/valdetaro/.agents/AGENTS.md` (workspace-wide standards, STE-100 documentation rules, no LaTeX in user markdown/strings, KMP positional string specifiers `%1$s`, never run plain `./gradlew assemble`).
   - Read `~/valdetaro/ToyCollection/.agents/AGENTS.md` (project rules: Dark mode dialogs must have a border, `GcLog` for logging, `sysBackgroundColor()` / `sysTextColor()` / `sysForegroundColor()` for theming).
   - Read `~/valdetaro/ToyCollection/.agents/HOW_IT_WORKS.md` for the full architectural overview of Toy Collection.
2. **Execute Phases Sequentially**:
   - Follow [Section 7 (Phase-by-Phase Execution Plan)](#7-phase-by-phase-execution-plan-for-agents) in order.
   - Check off (`- [x]`) each step only after its verification gate command passes.
3. **Log Every Change and Every Bug (Living Document Rule)**:
   - After every work session or phase completion, add an entry to [Section 8 (Living Document Changelog)](#8-living-document-changelog) and update the header's **Last Updated** and **Current Phase** fields.
   - Whenever you encounter a compiler error, linker error, runtime crash, cinterop subtlety, or UI bug, **log it immediately** in [Section 9 (Bug, Blocker & Issue Tracker)](#9-bug-blocker--issue-tracker) with a new `BUG-XXX` ID, symptom, root cause, and fix/workaround.
4. **Git Hygiene (CRITICAL)**:
   - **NEVER commit, push, or stage changes** (`git commit`, `git push`, `git add`) unless explicitly ordered by the user. The code owner inspects all unstaged changes directly.
   - Update `.gitignore` whenever new transient build outputs or local signing configs are introduced (`iosApp/iosApp.xcodeproj/`, `xcuserdata/`, `iosApp/Configuration/Local.xcconfig`).
5. **Testing & Regression Rule**:
   - If an existing test breaks, assume your new change caused it first (Rule 0 and Rule 15).
   - Never place temporary test files in the module root; use a temporary directory or `testfiles/`.
   - Always verify existing targets (`compileKotlinDesktop`, `compileDebugKotlinAndroid`, `compileKotlinWasmJs`, `desktopTest`) after changes to `commonMain` or `build.gradle.kts`.

---

## 1. Executive Summary & Current Architectural State

**Toy Collection** ("Gepetto Toy Database Manager", located at `~/valdetaro/ToyCollection`) is a single-module (`:composeApp`) Kotlin Multiplatform (KMP) application built with **Compose Multiplatform**. It currently targets:
- **Desktop (JVM 21)**: macOS (Apple Silicon & Intel DMG) and Windows (MSI)
- **Android**: Phones and tablets (`applicationId = "com.gepetto.slotcarscollection"`, `namespace = "com.gepetto.toydb"`)
- **Web (WasmJs)**: Browser WebAssembly with `sql.js` and `IndexedDB`

### Key Application Subsystems
1. **Database Layer (`com.gepetto.toydb.database`)**:
   - Custom synchronous abstraction (`ToyDatabase`, `SqlCursor`) with schema version 9 (`PRAGMA user_version = 9`) and atomic `transaction { }` support.
   - 4 tables: `category_settings`, `makers`, `toys` (34 columns), and `app_settings`.
   - Pre-packaged seed database in `composeResources/files/default_toydb.db`. On initial install (missing or `< 50,000` bytes), the app copies `default_toydb.db`, runs `checkUpgrade(db)`, and clears `toys` and `html_sync_imported_%` while keeping the 198 pre-populated manufacturers and default categories.
2. **Media & Image Hydration (`com.gepetto.toydb.ui.SyncImage`, `utils.ImageResolver`)**:
   - Toy and manufacturer images reside in the configured `data_path` (`ImageResolverConfig.imagesPath`).
   - When an image is missing locally or its local modification timestamp is older than the database timestamp, `SyncImage` downloads it on-demand over HTTP from `base_url` (`https://gepetto.club/database/` by default) using Ktor and caches it on disk.
   - Users can also pick images from their device (`rememberImagePicker`) to attach primary or secondary photos to toys and manufacturers.
3. **Remote Web HTTP Synchronization (`com.gepetto.toydb.service.HtmlSyncService`)**:
   - Runs automatically on startup (and manually from Settings -> Server Sync).
   - Downloads `category_settings.json`, `carmaker.json`, and `{prefix}list.json` over HTTP, verifies SHA-256 hashes (`org.kotlincrypto.hash:sha2`) and dates (`JsonDateParser`), and updates SQLite inside `CollectionWriteLock` and `db.transaction`.
4. **Backup & Restore (`com.gepetto.toydb.service.BackupRestoreService`)**:
   - Streams full collection backups (`.zip` containing `manifest.json`, `photos.json`, `data/*.json`, and `images/*`) without loading the archive into memory (~1.5 GB of photos).
   - Restores collections with archive validation, streaming photo extraction with timestamp restoration, atomic database transaction, and Coil cache eviction.
5. **Static Website HTML Generation (`ImportExportService.exportHtml`)**:
   - Generates static `.html` catalog pages (`{prefix}maker.html`, brand pages, individual toy pages) in `data_path` using `okio.FileSystem`.
6. **Cloud SFTP Synchronization (`com.gepetto.toydb.service.SftpService`)**:
   - Uses `com.hierynomus:sshj` (JVM/Android-only library) to upload/download JSON, photos, and HTML files over SSH/SFTP. On Web, `WebSftpService` is a stub with `isSupported = false`.

### Current Toolchain & Dependencies (Verified 2026-11-30 from `gradle/libs.versions.toml`)
- **App Version**: `versionName = "3.0.41"`, `versionCode = "241"` (iOS version code will be `241 * 10 + 7 = 2417` via `CommonConfig.iosVersionCode`)
- **Java / JDK**: OpenJDK 21
- **Kotlin**: `2.4.21`
- **AGP**: `9.5.3` (`compileSdk = 37.2`, `minSdk = 24`, `targetSdk = 37`)
- **JetBrains Compose Multiplatform**: `1.12.2`
- **Navigation 3**: `androidx.navigation3:navigation3-runtime:1.2.2`, `org.jetbrains.androidx.navigation3:navigation3-ui:1.2.0`, `lifecycle-viewmodel-navigation3:2.11.0`
- **Material3 Adaptive**: `1.3.0`
- **Coil 3**: `3.6.3` (`coil-compose`; note `gepetto-utils` pulls in `coil-network-ktor3`)
- **Ktor**: `3.6.2` (`ktor-client-core`, `ktor-client-content-negotiation`, `ktor-serialization-kotlinx-json`; needs `ktor-client-darwin` for `iosMain`)
- **Okio**: `3.18.2` (`FileSystem.SYSTEM` is available out-of-the-box on Kotlin/Native iOS!)
- **KotlinCrypto SHA2**: `0.8.0` (supports iOS targets natively)
- **kotlinx-serialization-json**: `1.13.0`

### Shared Libraries (`GepettoLabs`) Pin Status
All four `club.gepetto` libraries pinned in `ToyCollection/gradle/libs.versions.toml` **already have iOS (`iosArm64`, `iosSimulatorArm64`) artifacts on Maven Central**:
| Library project | Maven coordinate | ToyCollection pin | Has iOS artifacts on Maven Central? |
|---|---|---|---|
| `GepettoLabs/circum` | `club.gepetto:circum` | `2.1.2` | **Yes** |
| `GepettoLabs/gclog` | `club.gepetto:gclog` | `0.1.2` | **Yes** |
| `GepettoLabs/gepetto-utils` | `club.gepetto:gepetto-utils` | `2.1.3` | **Yes** |
| `GepettoLabs/ads-lib` | `club.gepetto:gcadslib` | `0.4.2` | **Yes** |

And because `ToyCollection/composeApp/build.gradle.kts` directly declares all four in `commonMain.dependencies` (`libs.circum`, `libs.gepetto.utils`, `libs.gepetto.gclog`, `libs.gepetto.adslib`), Gradle automatically upgrades the transitive `circum 2.1.1` / `gclog 0.1.1` references inside `gepetto-utils 2.1.3` and `gcadslib 0.4.2` to `2.1.2` and `0.1.2` (FunHouse BUG-020 workaround is already satisfied in `ToyCollection`!).

---

## 2. Prerequisites & Development Tools Setup

### 2.1 Hardware & macOS Environment
- **Machine**: macOS on Apple Silicon (or Intel Mac).
- **JDK 21**: Required for all Gradle builds. Note that Xcode pre-build scripts do not read your shell profile (`~/.zshrc`), so the Xcode build script must explicitly export `JAVA_HOME="$(/usr/libexec/java_home -v 21)"` (FunHouse lesson learned).
- **Xcode**: Installed at `/Applications/Xcode.app` (Xcode 27.2, iOS 26.5 Simulator runtime with iPhone 17, 17 Pro, 17 Pro Max, iPad simulators).
- **XcodeGen**: Installed via Homebrew (`brew install xcodegen`, verified v2.49.0 installed during FunHouse port). Used to generate `iosApp/iosApp.xcodeproj` cleanly from `iosApp/project.yml` without hand-editing `project.pbxproj` (FunHouse BUG-018).
- **No CocoaPods Needed**: Compose Multiplatform embeds the Kotlin framework directly via `:composeApp:embedAndSignAppleFrameworkForXcode`.

### 2.2 First-Time Setup Verification Commands
Run these on any new Mac before building:
```bash
sudo xcode-select -s /Applications/Xcode.app/Contents/Developer
sudo xcodebuild -license accept
xcodebuild -version
/usr/libexec/java_home -v 21
which xcodegen || brew install xcodegen
```

---

## 3. Testing Strategy: Simulator and iPhone 16

Most development and verification is performed on the **iOS Simulator** (fast, zero signing required, covers iPhone and iPad layouts). Physical device verification is performed on the code owner's **iPhone 16** at the end of Phase 4 and before TestFlight distribution.

### 3.1 Building and Running on the iOS Simulator
1. **Compile and Link Simulator Framework via Gradle**:
   ```bash
   cd ~/valdetaro/ToyCollection
   ./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64
   ```
2. **Generate Xcode Project & Build Simulator App**:
   ```bash
   cd ~/valdetaro/ToyCollection/iosApp
   xcodegen
   xcodebuild -project iosApp.xcodeproj \
              -scheme iosApp \
              -destination 'platform=iOS Simulator,name=iPhone 17' \
              -configuration Debug \
              -derivedDataPath build \
              build
   ```
3. **Boot Simulator, Install, and Launch**:
   ```bash
   xcrun simctl boot "iPhone 17" || true
   open -a Simulator
   xcrun simctl install booted ~/valdetaro/ToyCollection/iosApp/build/Build/Products/Debug-iphonesimulator/iosApp.app
   xcrun simctl launch booted com.gepetto.slotcarscollection
   ```

### 3.2 Testing on the Physical iPhone 16
1. **Signing Setup (`iosApp/Configuration/Local.xcconfig`)**:
   - Create `iosApp/Configuration/Local.xcconfig` (ignored by git):
     ```
     // Local signing settings. Not committed (see .gitignore).
     DEVELOPMENT_TEAM = <your 10-char Apple Team ID>
     ```
   - If using a free Apple ID Personal Team and `com.gepetto.slotcarscollection` conflicts with an existing App ID reservation, add `TOYDB_BUNDLE_ID = com.gepetto.slotcarscollection.dev` to `Local.xcconfig` during local device testing.
2. **Build, Install, and Launch on iPhone 16**:
   ```bash
   cd ~/valdetaro/ToyCollection/iosApp
   xcodegen
   xcodebuild -project iosApp.xcodeproj -scheme iosApp \
              -destination 'platform=iOS,name=<iPhone Name>' \
              -configuration Debug -derivedDataPath build \
              -allowProvisioningUpdates build
   xcrun devicectl device install app --device <iPhone Identifier> \
              build/Build/Products/Debug-iphoneos/iosApp.app
   xcrun devicectl device process launch --device <iPhone Identifier> com.gepetto.slotcarscollection
   ```

---

## 4. Apple Developer Account & App Store Approval Process

### 4.1 Bundle Identifier & Versioning
- **Bundle Identifier**: `com.gepetto.slotcarscollection` (matches Android `applicationId` in `composeApp/build.gradle.kts`).
- **Display Name**: `Toy Collection` (or `Toy Database` / `Gepetto Toy Collection`).
- **Marketing Version (`CFBundleShortVersionString`)**: `3.0.41` (synced from `libs.versions.toml` `versionName`).
- **Build Version (`CFBundleVersion`)**: `2417` (`versionCode * 10 + 7 = CommonConfig.iosVersionCode`).

### 4.2 App Store Review Guidelines & Toy Collection Specifics
1. **Age Rating**:
   - Unlike FunHouse, Toy Collection has no simulated gambling, violence, or mature content. It qualifies for a **4+** rating across all regions.
2. **Photo Library Access (`PHPickerViewController`)**:
   - When the user taps **Add Picture** on a toy or manufacturer, iOS uses `PHPickerViewController` (`PhotosUI` framework).
   - `PHPickerViewController` runs out-of-process and grants read access **only** to the user-selected photo without requiring full photo library permission. However, including `NSPhotoLibraryUsageDescription` in `Info.plist` (localized across `en`, `de`, `es`, `fr`, `it`, `pt`) is best practice and prevents any App Store automated scan warnings.
3. **Files App Integration (`UIDocumentPickerViewController`)**:
   - Used for exporting (`.zip` backup) and importing (`.zip` restore) collection archives. Requires no special entitlements on iOS 16+.
4. **Mandatory `Info.plist` Keys**:
   - `ITSAppUsesNonExemptEncryption = false` (avoids US export compliance delays).
   - `CADisableMinimumFrameDurationOnPhone = true` (**CRITICAL — FunHouse BUG-026**: Compose Multiplatform `ComposeUIViewController` checks for this key at launch and aborts if it is missing).
5. **Mandatory Privacy Manifest (`PrivacyInfo.xcprivacy`)**:
   - Required by Apple since May 2024 (FunHouse BUG-019). Toy Collection uses:
     - `NSUserDefaults` (`SettingsStorage.ios.kt`, `LocaleHelper.ios.kt`, and `gcadslib`) -> `NSPrivacyAccessedAPICategoryUserDefaults`, reason `CA92.1`.
     - File timestamps (`okio.FileSystem.SYSTEM.metadataOrNull`, `PlatformFile.lastModified`, `NSFileModificationDate` in backup/restore and image hydration) -> `NSPrivacyAccessedAPICategoryFileTimestamp`, reason `C617.1`.
     - Disk space APIs (if checking available space before restore) -> `NSPrivacyAccessedAPICategoryDiskSpace`, reason `E174.1`.

---

## 5. Architectural Dependency Graph & Feature Matrix

### 5.1 Lessons Learned from FunHouse Applied Directly to Toy Collection
Every pitfall discovered during the FunHouse iOS port is preemptively solved in this plan:
1. **No `iosX64` target (FunHouse BUG-011)**: Compose 1.12.2 and Lifecycle 2.11.x do not publish `iosX64` artifacts. Declare **only** `iosArm64()` and `iosSimulatorArm64()`.
2. **Dynamic Framework named `composeApp` (FunHouse BUG-032 & BUG-033)**: In Kotlin 2.4.21, `embedAndSignAppleFrameworkForXcode` copies `<GradleProjectName>.framework` into `iosApp.app/Frameworks/`. If `isStatic = true`, the simulator refuses to install the app (`Failed to iterate on macho slices`). If `baseName` differs in case from `"composeApp"`, `dyld` crashes on launch on case-sensitive iOS filesystems. Therefore, `baseName = "composeApp"` and `isStatic = false` are mandatory.
3. **`CADisableMinimumFrameDurationOnPhone: true` (FunHouse BUG-026)**: Included in `iosApp/project.yml` `info.properties` from day one.
4. **Explicit JDK 21 in Xcode Pre-Build Script**: Xcode does not load `~/.zshrc` and defaults to the highest installed JDK (e.g. Zulu 25), breaking Gradle. The XcodeGen `preBuildScripts` explicitly runs `export JAVA_HOME="$(/usr/libexec/java_home -v 21)"`.
5. **Remove `androidx.compose.ui:ui-tooling-preview` from `commonMain` (Web Port ISSUE-07)**: In `ToyCollection/composeApp/build.gradle.kts`, line 186 already moved `libs.androidx.ui.tooling.preview` to `androidMain` and uses `libs.jetbrains.compose.ui.tooling.preview` in `commonMain`, which has iOS artifacts.

### 5.2 iOS Feature Matrix & Parity with Android / Desktop

| Feature / Subsystem | Android | Desktop | Web (`wasmJs`) | iOS (`iosArm64` / `iosSimulatorArm64`) | Implementation Approach on iOS |
|---|---|---|---|---|---|
| **SQLite Database (`toydb.db`)** | `SQLiteDatabase` | `sqlite-jdbc` | `sql.js` + IndexedDB | **Supported** | Direct Kotlin/Native `cinterop` with system `sqlite3` (`platform.sqlite3.*` / `-lsqlite3`) in `IosDatabase.ios.kt`. Zero third-party SQLite driver dependency needed! |
| **Initial DB Unpack (`default_toydb.db`)** | `Res.readBytes` -> `getDatabasePath` | `Res.readBytes` -> `AppSupport` | `Res.readBytes` -> `sql.js` | **Supported** | Unpack `Res.readBytes("files/default_toydb.db")` to `<NSDocumentDirectory>/toydb.db` on initial install, run `checkUpgrade`, clear `toys` & sync markers. |
| **Web HTTP Sync (`HtmlSyncService`)** | Ktor `OkHttp` | Ktor `OkHttp` | Ktor `Js` | **Supported** | Ktor `Darwin` engine via `createPlatformHttpClient` in `gepetto-utils`. |
| **On-Demand Image Hydration (`SyncImage`)** | Local cache + HTTP | Local cache + HTTP | Direct HTTP URL | **Supported** | Stores downloaded photos in `<NSDocumentDirectory>/data/` via `okio.FileSystem.SYSTEM`. |
| **Add / Pick Photo (`rememberImagePicker`)** | `PickVisualMedia` | `java.awt.FileDialog` | Hidden | **Supported** | Native `PHPickerViewController` (PhotosUI) copies picked image to `<NSDocumentDirectory>/tmp_picker/<name>` and invokes `onImagePicked(path)`. |
| **Rename Secondary Images (`ImageRenameDialog`)** | Supported | Supported | Hidden | **Supported** | Works out-of-the-box via `okio.FileSystem.SYSTEM.atomicMove`! |
| **Placeholder Numbers (`textAsBitmap`)** | Android `Canvas` | Skia `Canvas` | HTML `Canvas` -> Skia | **Supported (Fix in Plan)** | Note: `gepetto-utils 2.1.3` has a 1x1 stub for `textAsBitmap` on iOS (`Actuals.ios.kt:48`). We will update `gepetto-utils` (or provide a Skia helper in `ToyCollection`) using `org.jetbrains.skia.Canvas` (identical to Desktop) so toy ref numbers render on cards without photos! |
| **Backup & Restore (`.zip` streaming)** | MediaStore `Downloads/` | Swing `JFileChooser` | Hidden | **Supported** | Streaming ZIP read/write via POSIX/zlib (`platform.zlib.*` raw deflate `-MAX_WBITS` + CRC32) and `UIDocumentPickerViewController` so users can save/restore `.zip` backups to/from iCloud Drive, On My iPhone, or AirDrop! |
| **Reset Database (`DangerZoneCard`)** | Supported | Supported | Hidden | **Supported** | Works out-of-the-box via `DatabaseResetService` (`commonMain`). |
| **Create Website Pages (`exportHtml`)** | Supported | Supported | Hidden | **Supported** | Writes `.html` catalog pages to `<NSDocumentDirectory>/data/` via `okio.FileSystem.SYSTEM`. |
| **SFTP Server Sync (`SftpService`)** | `sshj` + BouncyCastle | `sshj` | Hidden (`isSupported = false`) | **Supported (`isSupported = true`)** | Native iOS SFTP via `IosSftpService` (Kotlin) bridged to Swift `Citadel` (`SwiftNIO` + Apple `CryptoKit`) in `iosApp`: password auth, interactive host-key fingerprint verification, differential upload/download plans, and batch file transfers with progress and `idleTimerDisabled`. |
| **Data Directory Picker (`DataDirectorySettings`)** | Hidden (fixed `filesDir/data`) | Visible | Hidden | **Hidden (fixed `Documents/data`)** | Like Android, iOS uses a fixed sandbox path `<NSDocumentDirectory>/data`. `isDesktopPlatform()` is `false`. |
| **In-App Language Switcher (`LocaleHelper`)** | `LocaleList` | `Locale.setDefault` | Read-only | **Supported** | Reads `NSLocale.preferredLanguages` and updates `NSUserDefaults.standardUserDefaults.setObject(listOf(code), forKey = "AppleLanguages")` so Compose `stringResource` switches language live when `key(languageChoice)` recomposes! |

---

## 6. Detailed Technical Specification

### 6.1 Step 0: Shared Libraries (`GepettoLabs`) Status & Transitive Resolution

As verified in Section 1, `ToyCollection/gradle/libs.versions.toml` already pins:
- `gepettoUtilsVersion = "2.1.3"`
- `circumVersion = "2.1.2"`
- `gcLogVersion = "0.1.2"`
- `gepettoAdsLib = "0.4.2"`

And `ToyCollection/composeApp/build.gradle.kts` already declares all four in `commonMain.dependencies`.

> [!NOTE]
> **Discovery during audit (`textAsBitmap` on iOS — BUG-001)**:
> In `ExplorerScreen.kt:287` and `MakerDirectoryScreen.kt:218`, Toy Collection calls `club.gepetto.composeutils.textAsBitmap(text = ..., textColor = textColor.toArgb())` to generate a fallback image showing the toy's reference number (e.g., `"101"`) or manufacturer name when a toy/maker has no photo.
> In `GepettoLabs/gepetto-utils/gepetto-utils/src/iosMain/kotlin/club/gepetto/composeutils/Actuals.ios.kt:48`, `textAsBitmap` is currently a 1x1 blank stub:
> ```kotlin
> actual fun textAsBitmap(text: String, textSize: Float, textColor: Int): PlatformBitmap {
>     return PlatformBitmap(ImageBitmap(1, 1))
> }
> ```
> Because Compose Multiplatform on iOS uses **Skiko / Skia** (the exact same `org.jetbrains.skia.*` API used in `TextAsBitmap.desktop.kt`), we can either:
> - **Option A (Immediate, zero library republish needed)**: Create a helper function in `ToyCollection` (`createToyTextBitmap(text, textColor)`) or update `gepetto-utils` in Step 0.7. Even better: in `ToyCollection`, add `expect fun renderTextBitmap(text: String, textSize: Float = 64f, textColor: Int): PlatformBitmap` in `commonMain/.../utils/PlatformSupport.kt` where Android/Desktop/Web delegate to `club.gepetto.composeutils.textAsBitmap(text, textSize, textColor)` and `iosMain` renders the text with `org.jetbrains.skia.Bitmap` / `Canvas` / `Font` (the exact 50 lines from `TextAsBitmap.desktop.kt`).
> - **Option B (Library fix in `GepettoLabs/gepetto-utils` during Step 0.7)**: Also replace the 1x1 stub in `GepettoLabs/gepetto-utils/.../Actuals.ios.kt` with the Skia implementation when publishing `gepetto-utils 2.1.4`.
> Implementing **Option A** in `ToyCollection` guarantees that toy reference numbers and maker names render immediately on iOS cards without waiting for a Maven Central publish!

---

### 6.2 Step 1: Gradle Configuration (`libs.versions.toml` & `composeApp/build.gradle.kts`)

#### 6.2.1 Modify `ToyCollection/gradle/libs.versions.toml`
Add `ktor-client-darwin` under `[libraries]` (using the existing `ktorClientCore = "3.6.2"` version ref):
```toml
ktor-client-darwin = { module = "io.ktor:ktor-client-darwin", version.ref = "ktorClientCore" }
```

#### 6.2.2 Modify `ToyCollection/composeApp/build.gradle.kts`
1. **Add `iosVersionCode` to `generateCommonConfig`**:
   In `tasks.register("generateCommonConfig")`, add `const val iosVersionCode = ${vCode * 10 + 7}L`:
   ```kotlin
            object CommonConfig {
                const val versionName = "$vName"
                const val versionCode = ${vCode}L
                const val desktopVersionCodeMac = ${vCode * 10 + 4}L
                const val desktopVersionCodeWindows = ${vCode * 10 + 5}L
                const val desktopVersionCode = ${desktopCode}L
                const val webVersionCode = ${vCode * 10 + 6}L
                const val iosVersionCode = ${vCode * 10 + 7}L
                const val versionCodeString = "$vCode"
            }
   ```
2. **Add iOS Targets (`iosArm64`, `iosSimulatorArm64`) & Dynamic Framework Configuration**:
   Inside `kotlin { ... }`, after `wasmJs { ... }`:
   ```kotlin
    // iosX64 is not supported by Compose 1.12.x / Lifecycle 2.11.x.
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            // Must equal the Gradle project name ("composeApp"): Kotlin 2.4 embedAndSignAppleFrameworkForXcode
            // copies the framework into the app as "<project name>.framework", and iOS is case-sensitive.
            baseName = "composeApp"
            // Must be dynamic (false): a static framework in Frameworks/ fails simulator install.
            isStatic = false
            // Link system SQLite3 and zlib for native database and streaming ZIP support
            linkerOpts("-lsqlite3", "-lz")
        }
        // Also ensure test binaries link sqlite3 and zlib so commonTest/iosTest can link cleanly
        iosTarget.binaries.all {
            linkerOpts("-lsqlite3", "-lz")
        }
    }
   ```
3. **Add `iosMain` Source Set Dependencies**:
   Inside `sourceSets { ... }`, after `wasmJsMain`:
   ```kotlin
        val iosMain by creating {
            dependsOn(commonMain)
            dependencies {
                implementation(libs.ktor.client.darwin)
            }
        }
        val iosArm64Main by getting {
            dependsOn(iosMain)
        }
        val iosSimulatorArm64Main by getting {
            dependsOn(iosMain)
        }
   ```
   *(Note: If `applyDefaultHierarchyTemplate()` is active in Kotlin 2.4.21, `iosMain` is created automatically, so use `val iosMain = sourceSets.maybeCreate("iosMain")` or `applyDefaultHierarchyTemplate()` with `val iosMain by getting { dependencies { implementation(libs.ktor.client.darwin) } }`.)*

---

### 6.3 Step 2: Native SQLite Database on iOS (`IosToyDatabase`)

On iOS, macOS/iOS system libraries include SQLite (`libsqlite3.dylib`) and Kotlin/Native provides built-in bindings or we can use a tiny 20-line `.def` file (or `sqlite3` cinterop) if `platform.sqlite3` is not in the default platform klibs.

> [!IMPORTANT]
> **Verifying `sqlite3` in Kotlin/Native**:
> Kotlin/Native's built-in Apple `platform.*` libraries include `platform.darwin.*`, `platform.Foundation.*`, `platform.posix.*`, `platform.zlib.*`, etc., but **do not** include a pre-built `platform.sqlite3` klib!
> Adding a cinterop `.def` file for system `<sqlite3.h>` takes 5 lines and uses the iOS SDK's built-in `/usr/include/sqlite3.h` and `/usr/lib/libsqlite3.tbd` with zero external dependencies!

#### 6.3.1 Create `ToyCollection/composeApp/src/nativeInterop/cinterop/sqlite3.def`
```def
headers = sqlite3.h
headerFilter = sqlite3.h
package = com.gepetto.toydb.sqlite3
linkerOpts = -lsqlite3
```
And register it in `composeApp/build.gradle.kts` on the iOS targets:
```kotlin
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.compilations.getByName("main") {
            cinterops {
                val sqlite3 by creating {
                    defFile(project.file("src/nativeInterop/cinterop/sqlite3.def"))
                }
            }
        }
        iosTarget.binaries.framework {
            baseName = "composeApp"
            isStatic = false
            linkerOpts("-lsqlite3", "-lz")
        }
    }
```

#### 6.3.2 Create `composeApp/src/iosMain/kotlin/com/gepetto/toydb/database/IosDatabase.ios.kt`
Implement `ToyDatabase` and `SqlCursor` using `com.gepetto.toydb.sqlite3.*`:
- **Thread Safety**: `HtmlSyncService` and `BackupRestoreService` run on `ioDispatcher` (`Dispatchers.Default` worker threads on iOS) while UI reads run on the main thread. Open the database with `SQLITE_OPEN_READWRITE or SQLITE_OPEN_CREATE or SQLITE_OPEN_FULLMUTEX` (serialized mode) AND guard operations with a reentrant lock or synchronize access so concurrent queries and transactions never interleave on the same `sqlite3*` handle.
- **Eager Cursor Materialization (Crucial for Thread Safety & Lock Simplicity)**:
  Just like `WasmToyDatabase` materializes the rows of a `SELECT` into a `List<List<Any?>>` and closes the statement immediately inside `query()`, `IosToyDatabase.query()` should step through the `sqlite3_stmt` while holding the lock, read all rows into memory (`IosSqlCursor(columns, rows)`), call `sqlite3_finalize(stmt)`, and return the cursor!
  Why?
  1. The statement is always finalized immediately even if a caller forgets to close a cursor or throws mid-iteration.
  2. No cursor can hold an open SQLite statement lock while another coroutine starts a write or transaction.
  3. Column lookup in `IosSqlCursor` can match column names case-insensitively (`columns.indexOfFirst { it.equals(columnName, ignoreCase = true) }`), matching JDBC (`DesktopSqlCursor`) and `WasmSqlCursor` for queries like `SELECT COUNT(*)`, `SELECT SUM(value)`, `SELECT MAX(ref_num)`, and `PRAGMA user_version`.

```kotlin
@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
package com.gepetto.toydb.database

import club.gepetto.GcLog
import com.gepetto.toydb.sqlite3.*
import kotlinx.cinterop.*
import platform.Foundation.NSLock
import platform.Foundation.NSRecursiveLock

private const val SQLITE_TRANSIENT_DESTRUCTOR = -1L

class IosSqlCursor(
    private val columns: List<String>,
    private val rows: List<List<Any?>>
) : SqlCursor {
    private var index = -1

    override fun next(): Boolean = ++index < rows.size

    private fun cell(columnName: String): Any? {
        if (index !in rows.indices) return null
        val row = rows[index]
        val colIdx = columns.indexOfFirst { it.equals(columnName, ignoreCase = true) }
        return if (colIdx >= 0) {
            row[colIdx]
        } else if (columns.size == 1 && row.isNotEmpty()) {
            row[0]
        } else {
            null
        }
    }

    override fun getString(columnName: String): String? = when (val v = cell(columnName)) {
        null -> null
        is Double -> if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()
        else -> v.toString()
    }

    override fun getInt(columnName: String): Int? = when (val v = cell(columnName)) {
        null -> null
        is Long -> v.toInt()
        is Int -> v
        is Double -> v.toInt()
        else -> v.toString().toIntOrNull()
    }

    override fun getDouble(columnName: String): Double? = when (val v = cell(columnName)) {
        null -> null
        is Double -> v
        is Long -> v.toDouble()
        is Int -> v.toDouble()
        else -> v.toString().toDoubleOrNull()
    }

    override fun close() {
        // Statement already finalized eagerly in query()
    }
}

class IosToyDatabase(dbPath: String) : ToyDatabase {
    private var db: CPointer<sqlite3>? = null
    private val lock = NSRecursiveLock()

    init {
        memScoped {
            val dbPtr = alloc<CPointerVar<sqlite3>>()
            val flags = SQLITE_OPEN_READWRITE or SQLITE_OPEN_CREATE or SQLITE_OPEN_FULLMUTEX
            val rc = sqlite3_open_v2(dbPath, dbPtr.ptr, flags, null)
            if (rc != SQLITE_OK) {
                val msg = dbPtr.value?.let { sqlite3_errmsg(it)?.toKString() } ?: "rc=$rc"
                sqlite3_close(dbPtr.value)
                throw IllegalStateException("Failed to open SQLite database at $dbPath: $msg")
            }
            db = dbPtr.value
        }
        // Busy timeout 5 seconds
        db?.let { sqlite3_busy_timeout(it, 5000) }
        checkUpgrade(this)
    }

    private inline fun <T> withDbLock(block: (CPointer<sqlite3>) -> T): T {
        lock.lock()
        try {
            val handle = db ?: throw IllegalStateException("Database is closed")
            return block(handle)
        } finally {
            lock.unlock()
        }
    }

    private fun bindValue(stmt: CPointer<sqlite3_stmt>, index: Int, value: Any?) {
        val transient = SQLITE_TRANSIENT_DESTRUCTOR.toCPointer<CFunction<(COpaquePointer?) -> Unit>>()
        when (value) {
            null -> sqlite3_bind_null(stmt, index)
            is Int -> sqlite3_bind_int(stmt, index, value)
            is Long -> sqlite3_bind_int64(stmt, index, value)
            is Double -> sqlite3_bind_double(stmt, index, value)
            is Float -> sqlite3_bind_double(stmt, index, value.toDouble())
            is Boolean -> sqlite3_bind_int(stmt, index, if (value) 1 else 0)
            else -> sqlite3_bind_text(stmt, index, value.toString(), -1, transient)
        }
    }

    override fun execute(sql: String, bindArgs: List<Any?>) = withDbLock { handle ->
        memScoped {
            val stmtPtr = alloc<CPointerVar<sqlite3_stmt>>()
            val rc = sqlite3_prepare_v2(handle, sql, -1, stmtPtr.ptr, null)
            if (rc != SQLITE_OK) {
                val err = sqlite3_errmsg(handle)?.toKString() ?: "rc=$rc"
                throw IllegalStateException("SQLite prepare failed ($err) for SQL: ${sql.take(120)}")
            }
            val stmt = stmtPtr.value ?: return@memScoped
            try {
                bindArgs.forEachIndexed { idx, arg ->
                    bindValue(stmt, idx + 1, arg)
                }
                val stepRc = sqlite3_step(stmt)
                if (stepRc != SQLITE_DONE && stepRc != SQLITE_ROW) {
                    val err = sqlite3_errmsg(handle)?.toKString() ?: "rc=$stepRc"
                    throw IllegalStateException("SQLite step failed ($err) for SQL: ${sql.take(120)}")
                }
            } finally {
                sqlite3_finalize(stmt)
            }
        }
    }

    override fun query(sql: String, bindArgs: List<String>): SqlCursor = withDbLock { handle ->
        memScoped {
            val stmtPtr = alloc<CPointerVar<sqlite3_stmt>>()
            val rc = sqlite3_prepare_v2(handle, sql, -1, stmtPtr.ptr, null)
            if (rc != SQLITE_OK) {
                val err = sqlite3_errmsg(handle)?.toKString() ?: "rc=$rc"
                throw IllegalStateException("SQLite query prepare failed ($err) for SQL: ${sql.take(120)}")
            }
            val stmt = stmtPtr.value ?: return@memScoped IosSqlCursor(emptyList(), emptyList())
            try {
                bindArgs.forEachIndexed { idx, arg ->
                    bindValue(stmt, idx + 1, arg)
                }
                val colCount = sqlite3_column_count(stmt)
                val columns = List(colCount) { col ->
                    sqlite3_column_name(stmt, col)?.toKString() ?: "col_$col"
                }
                val rows = mutableListOf<List<Any?>>()
                while (true) {
                    when (val stepRc = sqlite3_step(stmt)) {
                        SQLITE_ROW -> {
                            val row = List<Any?>(colCount) { col ->
                                when (sqlite3_column_type(stmt, col)) {
                                    SQLITE_NULL -> null
                                    SQLITE_INTEGER -> sqlite3_column_int64(stmt, col)
                                    SQLITE_FLOAT -> sqlite3_column_double(stmt, col)
                                    else -> sqlite3_column_text(stmt, col)?.reinterpret<ByteVar>()?.toKString()
                                }
                            }
                            rows.add(row)
                        }
                        SQLITE_DONE -> break
                        else -> {
                            val err = sqlite3_errmsg(handle)?.toKString() ?: "rc=$stepRc"
                            throw IllegalStateException("SQLite query step failed ($err) for SQL: ${sql.take(120)}")
                        }
                    }
                }
                IosSqlCursor(columns, rows)
            } finally {
                sqlite3_finalize(stmt)
            }
        }
    }

    override fun <T> transaction(block: () -> T): T = withDbLock {
        execute("BEGIN IMMEDIATE")
        return@withDbLock try {
            val result = block()
            execute("COMMIT")
            result
        } catch (e: Throwable) {
            try {
                execute("ROLLBACK")
            } catch (rbEx: Throwable) {
                GcLog.w("IosToyDatabase: Rollback failed: ${rbEx.message}")
            }
            throw e
        }
    }

    override fun close() {
        lock.lock()
        try {
            db?.let { sqlite3_close(it) }
            db = null
        } finally {
            lock.unlock()
        }
    }
}

actual fun createDatabase(platformContext: Any?, dbName: String): ToyDatabase {
    return IosToyDatabase(dbName)
}
```

---

### 6.4 Step 3: Platform Helpers (`PlatformHostHelper`, `SettingsStorage`, `LocaleHelper`, `StoragePermission`)

All files below go in `composeApp/src/iosMain/kotlin/com/gepetto/toydb/platform/`.

#### 6.4.1 `PlatformHostHelper.ios.kt`
```kotlin
package com.gepetto.toydb.platform

import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970

actual object PlatformHostHelper {
    actual fun getPlatformName(): String = "iOS"

    actual fun getOperatingSystem(): String = "iOS"

    actual fun currentTimeMillis(): Long =
        (NSDate().timeIntervalSince1970 * 1000.0).toLong()
}
```
> [!NOTE]
> **Analytics Event Literals (`ToyCollectionAnalytics.kt`)**:
> Update `ToyCollectionAnalytics.getFirstInstallEventLiteral(os)` and `getMainLoadEventLiteral(os)` in `commonMain/.../analytics/ToyCollectionAnalytics.kt` so `"iOS"` maps to `"toy_collection_mobile_new_installation"` (or `"toy_collection_ios_new_installation"`) and `"toy_collection_mobile_home_impression"` (instead of falling into the `else` branch `"toy_collection_desktop_home_impression_MAC"`!). Let's map `"iOS"` -> `"toy_collection_mobile_new_installation"` and `"toy_collection_mobile_home_impression"`, matching `"Android"`, and add unit test assertions in `ToyCollectionAnalyticsTest.kt`.

#### 6.4.2 `SettingsStorage.ios.kt`
Uses `NSUserDefaults.standardUserDefaults`:
```kotlin
package com.gepetto.toydb.platform

import platform.Foundation.NSUserDefaults

actual object SettingsStorage {
    private val defaults: NSUserDefaults
        get() = NSUserDefaults.standardUserDefaults

    actual fun initContext(context: Any?) {
        // No-op on iOS
    }

    actual fun getString(key: String, defaultValue: String): String {
        val obj = defaults.objectForKey(key) ?: return defaultValue
        return defaults.stringForKey(key) ?: defaultValue
    }

    actual fun putString(key: String, value: String) {
        defaults.setObject(value, forKey = key)
    }

    actual fun getInt(key: String, defaultValue: Int): Int {
        val obj = defaults.objectForKey(key) ?: return defaultValue
        return defaults.integerForKey(key).toInt()
    }

    actual fun putInt(key: String, value: Int) {
        defaults.setInteger(value.toLong(), forKey = key)
    }

    actual fun getBoolean(key: String, defaultValue: Boolean): Boolean {
        val obj = defaults.objectForKey(key) ?: return defaultValue
        return defaults.boolForKey(key)
    }

    actual fun putBoolean(key: String, value: Boolean) {
        defaults.setBool(value, forKey = key)
    }

    actual fun remove(key: String) {
        defaults.removeObjectForKey(key)
    }
}
```

#### 6.4.3 `LocaleHelper.ios.kt`
Supports both reading the device's original system language and live in-app locale switching (Compose Multiplatform on iOS reads `NSLocale.preferredLanguages` / `AppleLanguages` in `NSUserDefaults`):
```kotlin
package com.gepetto.toydb.platform

import platform.Foundation.NSLocale
import platform.Foundation.NSUserDefaults
import platform.Foundation.preferredLanguages

actual object LocaleHelper {
    private val initialSystemLanguageCode: String = run {
        // Capture before setAppLocale overrides AppleLanguages
        val first = (NSLocale.preferredLanguages.firstOrNull() as? String) ?: "en"
        first.split('-', '_').firstOrNull()?.lowercase()?.ifEmpty { "en" } ?: "en"
    }

    actual fun getSystemLanguageCode(): String = initialSystemLanguageCode

    actual fun setAppLocale(languageCode: String) {
        val defaults = NSUserDefaults.standardUserDefaults
        if (languageCode.isNotEmpty()) {
            defaults.setObject(listOf(languageCode), forKey = "AppleLanguages")
        } else {
            defaults.removeObjectForKey("AppleLanguages")
        }
        defaults.synchronize()
    }
}
```

#### 6.4.4 `StoragePermission.ios.kt`
iOS uses sandboxed app storage and out-of-process document/photo pickers (`UIDocumentPickerViewController` and `PHPickerViewController`), so no runtime storage permission prompt is needed:
```kotlin
package com.gepetto.toydb.platform

import androidx.compose.runtime.Composable

@Composable
actual fun rememberStoragePermissionRequest(): suspend () -> Boolean = { true }
```

---

### 6.5 Step 4: File System, Image Resolution, & Native Photo Picker (`ImageResolver.ios.kt`, `PlatformSupport.ios.kt`)

#### 6.5.1 `composeApp/src/iosMain/kotlin/com/gepetto/toydb/utils/PlatformSupport.ios.kt`
On Kotlin/Native iOS, Okio provides `FileSystem.SYSTEM` natively!
```kotlin
package com.gepetto.toydb.utils

import okio.FileSystem
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask

actual val systemFileSystem: FileSystem = FileSystem.SYSTEM

actual fun userHomeDirectory(): String? {
    val urls = NSFileManager.defaultManager.URLsForDirectory(NSDocumentDirectory, NSUserDomainMask)
    return (urls.firstOrNull() as? NSURL)?.path
}

actual fun isWebPlatform(): Boolean = false

actual fun getDefaultBaseUrl(): String = "https://gepetto.club/database/"

actual fun createToyHttpClient(block: io.ktor.client.HttpClientConfig<*>.() -> Unit): io.ktor.client.HttpClient {
    return club.gepetto.composeutils.createPlatformHttpClient(block)
}
```

#### 6.5.2 `renderTextBitmap` Fix for Toy Reference Numbers on iOS (`PlatformSupport.kt`)
As noted in Section 6.1 (BUG-001), `gepetto-utils 2.1.3` returns a 1x1 blank bitmap for `textAsBitmap` on iOS. To make sure toy reference number badges and manufacturer fallback badges render crisply on iOS just like Desktop and Android:
- Add `expect fun renderTextBitmap(text: String, textSize: Float = 64f, textColor: Int): club.gepetto.composeutils.PlatformBitmap` to `commonMain/.../utils/PlatformSupport.kt`.
- In `androidMain`, `desktopMain`, and `wasmJsMain` `PlatformSupport*.kt`, delegate directly to `club.gepetto.composeutils.textAsBitmap(text, textSize, textColor)`.
- In `iosMain` `PlatformSupport.ios.kt`, implement `renderTextBitmap` using `org.jetbrains.skia.Bitmap`, `org.jetbrains.skia.Canvas`, `org.jetbrains.skia.Font`, `org.jetbrains.skia.Paint`, and `androidx.compose.ui.graphics.asComposeImageBitmap` (the exact Skia code from `TextAsBitmap.desktop.kt`).
- In `ExplorerScreen.kt:287` and `MakerDirectoryScreen.kt:218`, call `renderTextBitmap(text = ..., textColor = textColor.toArgb())`.

#### 6.5.3 `composeApp/src/iosMain/kotlin/com/gepetto/toydb/utils/ImageResolver.ios.kt`
Implements:
1. `resolveImageUri(prefix, refNum, picture)` and `resolveBitmapUri(filename)` using `ImageResolverConfig.imagesPath` and `okio.FileSystem.SYSTEM` (with case-insensitive fallback on iOS since iOS device filesystems are case-sensitive while legacy DB filenames sometimes differ in extension case like `.JPG` vs `.jpg`!).
2. `selectDirectoryDialog` and `selectFileDialog` -> `null` (only called inside `if (isDesktopPlatform())`).
3. `isDesktopPlatform(): Boolean = false`.
4. `formatTimestamp(timestamp: Long): String` using `NSDateFormatter` (`"yyyy-MM-dd HH:mm:ss"`).
5. `rememberImagePicker(onImagePicked: (String) -> Unit): () -> Unit` using **`PHPickerViewController`** (`platform.PhotosUI.*`):
   - Presents `PHPickerViewController` with `PHPickerFilter.imagesFilter` and `selectionLimit = 1` from the active top `UIViewController`.
   - Keep a strong reference to the `PHPickerViewControllerDelegateProtocol` instance so Kotlin/Native GC does not collect the delegate while the picker is on screen!
   - When the user picks an image, read the image data via `itemProvider.loadDataRepresentationForTypeIdentifier("public.image")` (or `"public.jpeg"` / `"public.png"`), write it to `<NSDocumentDirectory>/tmp_picker/picked_<timestamp>.jpg`, evict any stale Coil cache entry for that path, and dispatch `onImagePicked(tempFilePath)` on the main thread.

```kotlin
@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)
package com.gepetto.toydb.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import club.gepetto.GcLog
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import okio.FileSystem
import okio.Path.Companion.toPath
import platform.Foundation.*
import platform.PhotosUI.*
import platform.UIKit.*
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

actual fun resolveImageUri(prefix: String, refNum: Int, picture: String?): String? {
    val customPath = ImageResolverConfig.imagesPath ?: return null
    val dir = customPath.toPath()
    val fs = FileSystem.SYSTEM
    if (fs.metadataOrNull(dir)?.isDirectory != true) return null

    val extensions = listOf("jpg", "jpeg", "png", "gif", "webp", "JPG", "PNG", "GIF")
    val trimmedPic = picture?.trim()
    if (!trimmedPic.isNullOrEmpty()) {
        val exactFile = dir.div(trimmedPic)
        if (fs.exists(exactFile)) return exactFile.toString()
        // Case-insensitive match on iOS case-sensitive filesystem
        val lower = trimmedPic.lowercase()
        fs.listOrNull(dir)?.firstOrNull { it.name.lowercase() == lower }?.let { return it.toString() }
    }
    for (ext in extensions) {
        val candidate = dir.div("$prefix$refNum.$ext")
        if (fs.exists(candidate)) return candidate.toString()
    }
    val targetPrefix = "$prefix$refNum.".lowercase()
    fs.listOrNull(dir)?.firstOrNull { it.name.lowercase().startsWith(targetPrefix) }?.let {
        return it.toString()
    }
    return null
}

actual fun resolveBitmapUri(filename: String): String? {
    val customPath = ImageResolverConfig.imagesPath ?: return null
    val dir = customPath.toPath()
    val fs = FileSystem.SYSTEM
    if (fs.metadataOrNull(dir)?.isDirectory != true) return null

    val clean = filename.trim()
    if (clean.isEmpty()) return null
    val exact = dir.div(clean)
    if (fs.exists(exact)) return exact.toString()

    val lower = clean.lowercase()
    return fs.listOrNull(dir)?.firstOrNull { it.name.lowercase() == lower }?.toString()
}

actual fun selectDirectoryDialog(title: String): String? = null

actual fun selectFileDialog(title: String, allowedExtensions: List<String>): String? = null

actual fun isDesktopPlatform(): Boolean = false

// Strong reference holder so the delegate is not garbage-collected while PHPickerViewController is presented
private var activeImagePickerDelegate: NSObject? = null

internal fun topViewController(): UIViewController? {
    val scenes = UIApplication.sharedApplication.connectedScenes
    val windowScene = scenes.firstOrNull { it is UIWindowScene } as? UIWindowScene
    val keyWindow = windowScene?.windows?.firstOrNull { (it as? UIWindow)?.isKeyWindow() == true } as? UIWindow
        ?: (windowScene?.windows?.firstOrNull() as? UIWindow)
        ?: UIApplication.sharedApplication.keyWindow
    var top = keyWindow?.rootViewController
    while (top?.presentedViewController != null) {
        top = top.presentedViewController
    }
    return top
}

@Composable
actual fun rememberImagePicker(onImagePicked: (String) -> Unit): () -> Unit {
    return remember(onImagePicked) {
        {
            val presenter = topViewController()
            if (presenter != null) {
                val config = PHPickerConfiguration().apply {
                    selectionLimit = 1
                    filter = PHPickerFilter.imagesFilter
                }
                val picker = PHPickerViewController(configuration = config)
                val delegate = object : NSObject(), PHPickerViewControllerDelegateProtocol {
                    override fun picker(picker: PHPickerViewController, didFinishPicking: List<*>) {
                        picker.dismissViewControllerAnimated(true, completion = null)
                        activeImagePickerDelegate = null
                        val result = didFinishPicking.firstOrNull() as? PHPickerResult ?: return
                        val provider = result.itemProvider
                        val typeId = "public.image"
                        if (provider.hasItemConformingToTypeIdentifier(typeId)) {
                            provider.loadDataRepresentationForTypeIdentifier(typeId) { data, error ->
                                if (data != null && data.length.toInt() > 0) {
                                    val docsUrl = NSFileManager.defaultManager
                                        .URLsForDirectory(NSDocumentDirectory, NSUserDomainMask)
                                        .firstOrNull() as? NSURL
                                    val baseDir = docsUrl?.path ?: return@loadDataRepresentationForTypeIdentifier
                                    val tempDir = "$baseDir/tmp_picker"
                                    NSFileManager.defaultManager.createDirectoryAtPath(
                                        tempDir,
                                        withIntermediateDirectories = true,
                                        attributes = null,
                                        error = null
                                    )
                                    val suggested = provider.suggestedName?.let {
                                        it.replace(Regex("[^A-Za-z0-9._-]"), "_")
                                    } ?: "picked_${(NSDate().timeIntervalSince1970 * 1000).toLong()}"
                                    val fileName = if (suggested.contains('.')) suggested else "$suggested.jpg"
                                    val targetPath = "$tempDir/$fileName"
                                    data.writeToFile(targetPath, atomically = true)
                                    dispatch_async(dispatch_get_main_queue()) {
                                        onImagePicked(targetPath)
                                    }
                                } else if (error != null) {
                                    GcLog.e("IosImagePicker: Failed to load image data: ${error.localizedDescription}")
                                }
                            }
                        }
                    }
                }
                activeImagePickerDelegate = delegate
                picker.delegate = delegate
                presenter.presentViewController(picker, animated = true, completion = null)
            }
        }
    }
}

actual fun formatTimestamp(timestamp: Long): String {
    val date = NSDate.dateWithTimeIntervalSince1970(timestamp / 1000.0)
    val formatter = NSDateFormatter().apply {
        dateFormat = "yyyy-MM-dd HH:mm:ss"
    }
    return formatter.stringFromDate(date)
}
```

#### 6.5.4 `composeApp/src/iosMain/kotlin/com/gepetto/toydb/utils/KeepScreenOn.ios.kt`
Uses `UIApplication.sharedApplication.idleTimerDisabled`:
```kotlin
package com.gepetto.toydb.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import platform.UIKit.UIApplication

@Composable
actual fun KeepScreenOn(enabled: Boolean) {
    DisposableEffect(enabled) {
        UIApplication.sharedApplication.idleTimerDisabled = enabled
        onDispose {
            UIApplication.sharedApplication.idleTimerDisabled = false
        }
    }
}
```

---

### 6.6 Step 5: Streaming ZIP Backup & Restore on iOS (`BackupArchive.ios.kt`, `BackupFileHelper.ios.kt`)

One of Toy Collection's core features (Rule R3 in `IMPORT_EXPORT_PLAN.md`) is **Backup & Restore**: streaming `.zip` archives (~1.5 GB of photos and JSON data) without holding the archive in memory.

On iOS, we have:
- `okio.Sink`, `okio.Source`, `okio.BufferedSink`, `okio.BufferedSource`, `okio.FileHandle` (random-access file reading for the ZIP Central Directory!), and `okio.FileSystem.SYSTEM`.
- Built-in `platform.zlib.*` (`deflateInit2`, `deflate`, `deflateEnd`, `inflateInit2`, `inflate`, `inflateEnd`, `crc32` with `windowBits = -MAX_WBITS` for raw DEFLATE, plus `Z_NO_COMPRESSION` / `STORED` method 0 or `DEFLATED` method 8).
- Native iOS Files sheet (`UIDocumentPickerViewController`) for choosing where to export `toy_collection_backup.zip` and choosing a `.zip` file to restore!

#### 6.6.1 `BackupArchive.ios.kt` — Streaming ZIP Writer & Random-Access Reader
Let's make sure `BackupArchive.ios.kt` is 100% interoperable with standard ZIP files created on Desktop, Android, macOS Finder, or Windows Explorer:
1. **`BackupArchive.write(sink, textEntries, photos, onPhoto)`**:
   - Wraps `sink.buffer()` with a byte-counting writer.
   - For each entry (`textEntries` first using UTF-8 bytes, then `photos` streamed in 8 KB chunks from `FileSystem.SYSTEM.source(photo.source)`):
     - Computes `crc32` (via `platform.zlib.crc32`) and compresses with raw DEFLATE (`deflateInit2` with `-MAX_WBITS`, or writes `STORED` method `0` for photos/entries while tracking offset, CRC32, compressed size, and uncompressed size — note: writing `DEFLATED` method `8` with `Z_BEST_SPEED` or streaming with a Data Descriptor flag `0x0008` or pre-computing CRC32 on the file source in 2 passes is super clean! Even simpler: for `textEntries` (already in memory as `String`) and `photos` (files on disk at `photo.source`), we know the file size and can compute CRC32 or stream with general purpose bit flag `0x0808` (UTF-8 + Data Descriptor) just like `java.util.zip.ZipOutputStream` does!).
     - Converts `photo.modified` (epoch millis) to MS-DOS date/time (`dosTime`, `dosDate`) for the local file header and central directory header.
     - After all entries, writes the Central Directory headers and the End of Central Directory (EOCD) record (or ZIP64 EOCD if `> 4 GB`), flushes, and closes `sink`.
2. **`BackupArchive.readTextEntries(archive: Path): Map<String, String>`**:
   - Opens `FileSystem.SYSTEM.openReadOnly(archive)` (`okio.FileHandle`).
   - Locates the End of Central Directory (EOCD) signature (`0x06054b50`) by scanning the last `min(fileSize, 65557)` bytes (and checks for ZIP64 EOCD locator `0x07064b50` if count/offset is `0xFFFF`/`0xFFFFFFFF`).
   - Reads the Central Directory entries. For entries matching `"manifest.json"`, `"photos.json"`, or direct children `"data/*.json"`:
     - Seeks to the entry's local file header offset, skips the local header (`30 + nameLen + extraLen`), and reads/inflates (`method == 0` STORED or `method == 8` raw DEFLATE via `platform.zlib.inflateInit2` with `-MAX_WBITS`) into a UTF-8 `String`.
     - Does **not** read any `images/*` entries into memory.
3. **`BackupArchive.extractPhotos(archive: Path, targetDir: Path, modifiedTimes: Map<String, Long>, onPhoto)`**:
   - Scans the Central Directory for valid `"images/<photoName>"` entries (using the exact same `isValidPhotoName(photoName)` check as Android/Desktop).
   - For each valid image entry, streams and inflates the entry in 8 KB chunks directly into `targetDir.div("$photoName.partial")`, renames `.partial` to `targetDir.div(photoName)`, and restores the file's modification timestamp via `NSFileManager.defaultManager.setAttributes(mapOf(NSFileModificationDate to NSDate.dateWithTimeIntervalSince1970(time / 1000.0)), ofItemAtPath = targetFile.toString(), error = null)`.

#### 6.6.2 `BackupFileHelper.ios.kt` — Native iOS Document Picker (`UIDocumentPickerViewController`)
- **`saveBackup(suggestedName, dialogTitle, write)`**:
  - Creates a temporary file in `<NSTemporaryDirectory>/$suggestedName`.
  - Runs `write(FileSystem.SYSTEM.sink(tempPath))` to stream the backup `.zip` to the temp file.
  - On the main thread, presents `UIDocumentPickerViewController(forExportingURLs = listOf(NSURL.fileURLWithPath(tempPath.toString())), asCopy = true)` so the user can save it to **Files** (iCloud Drive, On My iPhone, USB drive, etc.).
  - Waits on a `CompletableDeferred<BackupSaveResult>` completed by the `UIDocumentPickerDelegateProtocol` (`didPickDocumentsAtURLs` -> `BackupSaveResult.Saved(url.lastPathComponent ?: suggestedName)`, `documentPickerWasCancelled` -> `BackupSaveResult.Cancelled`), then deletes the temporary file in `finally`.
  - *(Note: Wait — check the contract of `BackupFileHelper.saveBackup` in `BackupFileHelper.kt:26`: "`[write]` is called only after a destination is chosen (so the UI shows its progress dialog only then)". On iOS, `UIDocumentPickerViewController(forExportingURLs:)` requires the file to exist before presenting the export sheet, OR we can call `write(tempSink)` so the user sees the "Saving backup..." progress dialog while the zip is built, and then immediately present the iOS export sheet to save the finished zip! In both cases, `phase = BackupPhase.Saving` shows the progress dialog while `write` runs, and the user picks the destination in Files before `saveBackup` returns `Saved` or `Cancelled`.)*
- **`openBackup(dialogTitle)`**:
  - Presents `UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeZIP), asCopy = true)` on the main thread (`platform.UniformTypeIdentifiers.UTTypeZIP`).
  - Because `asCopy = true` is passed, iOS automatically copies the selected `.zip` into the app's sandbox temporary directory and hands our delegate a readable file URL!
  - Copies or moves that file to `<NSCachesDirectory>/restore_backup.zip` and returns `BackupOpenResult.Opened(tempPath, isTemporary = true)`.
  - If the user cancels the picker, returns `BackupOpenResult.Cancelled`.
- **`release(path: Path)`**:
  - Deletes the temporary file in `Caches` via `FileSystem.SYSTEM.delete(path, mustExist = false)`.

---

### 6.7 Step 6: Full SFTP Synchronization & Services on iOS (`IosSftpService`, `ImportExportServiceIos`, `InfoScreen`)

#### 6.7.1 `composeApp/src/iosMain/kotlin/com/gepetto/toydb/service/ImportExportServiceIos.kt`
Formats the current date in US English (`"MMMM d, yyyy"`, e.g. `"November 30, 2026"`) matching `ImportExportServiceAndroid.kt` and `ImportExportServiceDesktop.kt`:
```kotlin
package com.gepetto.toydb.service

import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale

actual fun getCurrentDateString(): String {
    val formatter = NSDateFormatter().apply {
        locale = NSLocale(localeIdentifier = "en_US_POSIX")
        dateFormat = "MMMM d, yyyy"
    }
    return formatter.stringFromDate(NSDate())
}
```

#### 6.7.2 Full SFTP Support on iOS: `IosSftpService.kt` + Swift `Citadel` Bridge (`IosSftpBridge`)

Desktop and Android use `com.hierynomus:sshj`, which is a JVM-only library. On iOS, we want **full 100% SFTP feature parity with Android**:
- Password authentication (`host`, `port`, `username`, `password`, `remoteDir`)
- Host key fingerprint calculation & interactive user verification dialog (`onHostKeyUnverified(hostname, port, fingerprint)` persisted via `repository.addSftpApprovedFingerprint`)
- **Test SFTP Connection** (`testConnection`)
- **Differential Upload & Download Plans** (`calculateUploadPlan`, `calculateDownloadPlan`) comparing local and remote file presence, byte size (`localSize != remoteSize`), and modification timestamps in seconds (`localMtimeSec > remoteMtimeSec` / `remoteMtimeSec > localMtimeSec`)
- **Selective Batch Upload & Download** (`uploadData`, `downloadData`) with file-by-file progress callbacks, database JSON export/import, and screen-awake protection (`UIApplication.sharedApplication.idleTimerDisabled = true` while transferring, matching Android's `WakeLock` + `FLAG_KEEP_SCREEN_ON`).

##### Architecture: Kotlin `IosSftpService` + Swift `Citadel` (`IosSftpBridge`)
Why a Swift bridge with **Citadel** (`https://github.com/orlandos-nl/Citadel.git`)?
- **Citadel** is a pure-Swift SSHv2 and SFTP client built directly on Apple's official **`SwiftNIO` (`nio-ssh`)** and **`CryptoKit`**. It compiles natively via Swift Package Manager in Xcode for both `iosArm64` and `iosSimulatorArm64` with zero C/OpenSSL cross-compilation issues.
- All business logic (exporting/importing SQLite JSON tables, filtering allowed extensions, computing `"New File"` / `"Size Changed"` / `"Newer Timestamp"` / `"Overwrite (JSON)"` plans, progress calculation) lives in Kotlin inside `IosSftpService.kt`.
- Only the 4 low-level SFTP transport operations (`testConnection`, `listRemoteFiles`, `uploadFiles`, `downloadFiles`) cross the Kotlin <-> Swift bridge (`IosSftpBridge`).

##### Kotlin Implementation: `composeApp/src/iosMain/kotlin/com/gepetto/toydb/service/IosSftpService.kt`
```kotlin
package com.gepetto.toydb.service

import club.gepetto.GcLog
import com.gepetto.toydb.database.ToyDatabase
import com.gepetto.toydb.database.ToyRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path.Companion.toPath
import org.jetbrains.compose.resources.getString
import platform.UIKit.UIApplication
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import toydb.composeapp.generated.resources.*

data class IosRemoteFileInfo(
    val name: String,
    val isRegularFile: Boolean,
    val size: Long,
    val mtimeSec: Long
)

/**
 * Implemented in Swift (iosApp/iosApp/IosSftpBridgeImpl.swift) using Citadel (SwiftNIO SSH + SFTP)
 * and registered at app launch via [registerIosSftpBridge].
 */
interface IosSftpBridge {
    /**
     * Connects to the SFTP server, verifies host key via [verifyHostKey] (returns true if trusted),
     * opens and closes an SFTP session, and calls [onComplete] with null on success or an error message on failure.
     */
    fun testConnection(
        host: String,
        port: Int,
        username: String,
        password: String,
        approvedFingerprints: List<String>,
        verifyHostKey: (hostname: String, port: Int, fingerprint: String, decisionCallback: (Boolean) -> Unit) -> Unit,
        onComplete: (errorMessage: String?) -> Unit
    )

    /**
     * Connects to the SFTP server and lists all entries in [remoteDir].
     * If [remoteDir] does not exist yet and [treatMissingDirAsEmpty] is true, returns an empty list.
     */
    fun listRemoteFiles(
        host: String,
        port: Int,
        username: String,
        password: String,
        remoteDir: String,
        treatMissingDirAsEmpty: Boolean,
        approvedFingerprints: List<String>,
        verifyHostKey: (hostname: String, port: Int, fingerprint: String, decisionCallback: (Boolean) -> Unit) -> Unit,
        onComplete: (files: List<IosRemoteFileInfo>?, errorMessage: String?) -> Unit
    )

    /**
     * Ensures [remoteDir] exists (mkdirs), then uploads each `(localPath, remotePath)` pair in [filePairs]
     * over a single SFTP session, invoking [onFileUploaded] after each file.
     */
    fun uploadFiles(
        host: String,
        port: Int,
        username: String,
        password: String,
        remoteDir: String,
        filePairs: List<Pair<String, String>>,
        approvedFingerprints: List<String>,
        verifyHostKey: (hostname: String, port: Int, fingerprint: String, decisionCallback: (Boolean) -> Unit) -> Unit,
        onFileUploaded: (index: Int, total: Int) -> Unit,
        onComplete: (errorMessage: String?) -> Unit
    )

    /**
     * Downloads each `(remotePath, localPath)` pair in [filePairs] over a single SFTP session,
     * invoking [onFileDownloaded] after each file.
     */
    fun downloadFiles(
        host: String,
        port: Int,
        username: String,
        password: String,
        filePairs: List<Pair<String, String>>,
        approvedFingerprints: List<String>,
        verifyHostKey: (hostname: String, port: Int, fingerprint: String, decisionCallback: (Boolean) -> Unit) -> Unit,
        onFileDownloaded: (index: Int, total: Int) -> Unit,
        onComplete: (errorMessage: String?) -> Unit
    )
}

private var registeredSftpBridge: IosSftpBridge? = null

fun registerIosSftpBridge(bridge: IosSftpBridge) {
    registeredSftpBridge = bridge
}

class IosSftpService : SftpService {
    override val isSupported: Boolean = true

    private val ALLOWED_SYNC_EXTENSIONS = setOf(
        "jpg", "jpeg", "png", "gif", "webp", "bmp",
        "wav", "mp3", "ogg", "m4a", "flac"
    )

    private fun isAllowedFile(fileName: String): Boolean {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return ALLOWED_SYNC_EXTENSIONS.contains(ext)
    }

    private fun setIdleTimerDisabled(disabled: Boolean) {
        dispatch_async(dispatch_get_main_queue()) {
            UIApplication.sharedApplication.idleTimerDisabled = disabled
        }
    }

    private fun makeHostKeyCallback(
        config: SftpConfig,
        onHostKeyUnverified: suspend (hostname: String, port: Int, fingerprint: String) -> Boolean
    ): (String, Int, String, (Boolean) -> Unit) -> Unit = { hostname, port, fingerprint, decisionCallback ->
        if (config.approvedFingerprints.contains(fingerprint)) {
            decisionCallback(true)
        } else {
            GcLog.d("IosSftpService: Host key unverified for $hostname ($fingerprint). Prompting user...")
            val accepted = try {
                runBlocking {
                    onHostKeyUnverified(hostname, port, fingerprint)
                }
            } catch (e: Throwable) {
                false
            }
            decisionCallback(accepted)
        }
    }

    private suspend fun awaitListRemoteFiles(
        bridge: IosSftpBridge,
        config: SftpConfig,
        treatMissingDirAsEmpty: Boolean,
        onHostKeyUnverified: suspend (String, Int, String) -> Boolean
    ): List<IosRemoteFileInfo> {
        val deferred = CompletableDeferred<Result<List<IosRemoteFileInfo>>>()
        bridge.listRemoteFiles(
            host = config.host,
            port = config.port,
            username = config.username,
            password = config.password,
            remoteDir = config.remoteDir,
            treatMissingDirAsEmpty = treatMissingDirAsEmpty,
            approvedFingerprints = config.approvedFingerprints,
            verifyHostKey = makeHostKeyCallback(config, onHostKeyUnverified)
        ) { files, errorMessage ->
            if (errorMessage != null) {
                deferred.complete(Result.failure(Exception(errorMessage)))
            } else {
                deferred.complete(Result.success(files ?: emptyList()))
            }
        }
        return deferred.await().getOrThrow()
    }

    override suspend fun testConnection(
        config: SftpConfig,
        onHostKeyUnverified: suspend (hostname: String, port: Int, fingerprint: String) -> Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val bridge = registeredSftpBridge
            ?: return@withContext Result.failure(IllegalStateException("iOS SFTP bridge is not registered"))
        try {
            GcLog.d("IosSftpService: Testing connection to ${config.host}:${config.port}...")
            val deferred = CompletableDeferred<Result<Unit>>()
            bridge.testConnection(
                host = config.host,
                port = config.port,
                username = config.username,
                password = config.password,
                approvedFingerprints = config.approvedFingerprints,
                verifyHostKey = makeHostKeyCallback(config, onHostKeyUnverified)
            ) { errorMessage ->
                if (errorMessage != null) {
                    deferred.complete(Result.failure(Exception(errorMessage)))
                } else {
                    deferred.complete(Result.success(Unit))
                }
            }
            deferred.await()
        } catch (e: Exception) {
            GcLog.e(e, "IosSftpService: Connection test failed: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun calculateUploadPlan(
        config: SftpConfig,
        db: ToyDatabase,
        onHostKeyUnverified: suspend (hostname: String, port: Int, fingerprint: String) -> Boolean
    ): Result<List<SyncAction>> = withContext(Dispatchers.IO) {
        val bridge = registeredSftpBridge
            ?: return@withContext Result.failure(IllegalStateException("iOS SFTP bridge is not registered"))
        try {
            val plan = mutableListOf<SyncAction>()
            val repository = ToyRepository(db)
            val localDataDir = repository.getDataPathSetting()
                ?: return@withContext Result.failure(Exception("Data directory is not configured."))

            plan.add(SyncAction("carmaker.json", "Upload", "Overwrite (JSON)"))
            plan.add(SyncAction("category_settings.json", "Upload", "Overwrite (JSON)"))
            val categories = repository.getCategorySettings()
            categories.forEach { cat ->
                plan.add(SyncAction("${cat.imagePrefix}list.json", "Upload", "Overwrite (JSON)"))
            }

            val allLocalFiles = mutableListOf<okio.Path>()
            val localDataPath = localDataDir.toPath()
            if (FileSystem.SYSTEM.exists(localDataPath)) {
                allLocalFiles.addAll(
                    FileSystem.SYSTEM.list(localDataPath).filter {
                        val isRegular = FileSystem.SYSTEM.metadataOrNull(it)?.isRegularFile == true
                        isRegular && (isAllowedFile(it.name) || it.name.lowercase().endsWith(".html"))
                    }
                )
            }

            val remoteFiles = awaitListRemoteFiles(bridge, config, treatMissingDirAsEmpty = true, onHostKeyUnverified)
            val remoteFileMap = remoteFiles.associateBy { it.name }

            allLocalFiles.forEach { localFilePath ->
                val fileName = localFilePath.name
                if (fileName.endsWith(".json", ignoreCase = true)) return@forEach

                val localMeta = FileSystem.SYSTEM.metadata(localFilePath)
                val localSize = localMeta.size ?: 0L
                val localMtimeSec = (localMeta.lastModifiedAtMillis ?: 0L) / 1000L

                val remoteInfo = remoteFileMap[fileName]
                if (remoteInfo == null) {
                    plan.add(SyncAction(fileName, "Upload", "New File"))
                } else {
                    if (localSize != remoteInfo.size) {
                        plan.add(SyncAction(fileName, "Upload", "Size Changed"))
                    } else if (localMtimeSec > remoteInfo.mtimeSec) {
                        plan.add(SyncAction(fileName, "Upload", "Newer Timestamp"))
                    }
                }
            }
            Result.success(plan)
        } catch (e: Exception) {
            GcLog.e(e, "IosSftpService: calculateUploadPlan failed: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun calculateDownloadPlan(
        config: SftpConfig,
        db: ToyDatabase,
        onHostKeyUnverified: suspend (hostname: String, port: Int, fingerprint: String) -> Boolean
    ): Result<List<SyncAction>> = withContext(Dispatchers.IO) {
        val bridge = registeredSftpBridge
            ?: return@withContext Result.failure(IllegalStateException("iOS SFTP bridge is not registered"))
        try {
            val plan = mutableListOf<SyncAction>()
            val repository = ToyRepository(db)
            val localDataDir = repository.getDataPathSetting()
                ?: return@withContext Result.failure(Exception("Data directory is not configured."))

            val remoteFiles = awaitListRemoteFiles(bridge, config, treatMissingDirAsEmpty = false, onHostKeyUnverified)
            val localDataPath = localDataDir.toPath()

            remoteFiles.forEach { remoteFile ->
                if (!remoteFile.isRegularFile) return@forEach
                val fileName = remoteFile.name
                val localFilePath = localDataPath.div(fileName)

                if (fileName.endsWith(".json", ignoreCase = true)) {
                    plan.add(SyncAction(fileName, "Download", "Overwrite (JSON)"))
                } else if (isAllowedFile(fileName) || fileName.lowercase().endsWith(".html")) {
                    if (!FileSystem.SYSTEM.exists(localFilePath)) {
                        plan.add(SyncAction(fileName, "Download", "New File"))
                    } else {
                        val localMeta = FileSystem.SYSTEM.metadata(localFilePath)
                        val localSize = localMeta.size ?: 0L
                        val localMtimeSec = (localMeta.lastModifiedAtMillis ?: 0L) / 1000L
                        if (localSize != remoteFile.size) {
                            plan.add(SyncAction(fileName, "Download", "Size Changed"))
                        } else if (remoteFile.mtimeSec > localMtimeSec) {
                            plan.add(SyncAction(fileName, "Download", "Newer Timestamp"))
                        }
                    }
                }
            }
            Result.success(plan)
        } catch (e: Exception) {
            GcLog.e(e, "IosSftpService: calculateDownloadPlan failed: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun uploadData(
        config: SftpConfig,
        db: ToyDatabase,
        onHostKeyUnverified: suspend (hostname: String, port: Int, fingerprint: String) -> Boolean,
        selectedFiles: Set<String>?,
        onProgress: (status: String, progress: Float) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val bridge = registeredSftpBridge
            ?: return@withContext Result.failure(IllegalStateException("iOS SFTP bridge is not registered"))
        setIdleTimerDisabled(true)
        try {
            val repository = ToyRepository(db)
            val localDataDir = repository.getDataPathSetting()
                ?: return@withContext Result.failure(Exception("Data directory is not configured."))

            onProgress("Exporting database to local files...", 0.1f)
            val filesToWrite = mutableListOf<Pair<String, String>>()
            if (selectedFiles == null || selectedFiles.contains("carmaker.json")) {
                filesToWrite.add("carmaker.json" to ImportExportService.exportMakers(db))
            }
            if (selectedFiles == null || selectedFiles.contains("category_settings.json")) {
                filesToWrite.add("category_settings.json" to ImportExportService.exportCategorySettings(db))
            }
            val categories = repository.getCategorySettings()
            categories.forEach { cat ->
                val fileName = "${cat.imagePrefix}list.json"
                if (selectedFiles == null || selectedFiles.contains(fileName)) {
                    filesToWrite.add(fileName to ImportExportService.exportToys(db, cat.category))
                }
            }

            val localDataPath = localDataDir.toPath()
            if (!FileSystem.SYSTEM.exists(localDataPath)) {
                FileSystem.SYSTEM.createDirectories(localDataPath)
            }
            for ((fileName, jsonContent) in filesToWrite) {
                val path = localDataPath.div(fileName)
                FileSystem.SYSTEM.write(path) { writeUtf8(jsonContent) }
            }

            onProgress("Connecting to SFTP server...", 0.3f)
            val remoteFiles = awaitListRemoteFiles(bridge, config, treatMissingDirAsEmpty = true, onHostKeyUnverified)
            val remoteFileMap = remoteFiles.associateBy { it.name }

            val uploadPairs = mutableListOf<Pair<String, String>>()
            fun remotePathFor(fileName: String): String =
                if (config.remoteDir.endsWith("/")) "${config.remoteDir}$fileName" else "${config.remoteDir}/$fileName"

            for ((fileName, _) in filesToWrite) {
                uploadPairs.add(localDataPath.div(fileName).toString() to remotePathFor(fileName))
            }

            val allLocalFiles = if (FileSystem.SYSTEM.exists(localDataPath)) {
                FileSystem.SYSTEM.list(localDataPath).filter {
                    val name = it.name
                    val isRegular = FileSystem.SYSTEM.metadataOrNull(it)?.isRegularFile == true
                    isRegular && !name.endsWith(".json", ignoreCase = true) && (isAllowedFile(name) || name.lowercase().endsWith(".html"))
                }
            } else emptyList()

            val candidateMedia = if (selectedFiles != null) {
                allLocalFiles.filter { selectedFiles.contains(it.name) }
            } else {
                allLocalFiles
            }

            for (localFilePath in candidateMedia) {
                val fileName = localFilePath.name
                val localMeta = FileSystem.SYSTEM.metadata(localFilePath)
                val localSize = localMeta.size ?: 0L
                val localMtimeSec = (localMeta.lastModifiedAtMillis ?: 0L) / 1000L
                val remoteInfo = remoteFileMap[fileName]
                val shouldUpload = if (remoteInfo == null) {
                    true
                } else if (localSize != remoteInfo.size) {
                    true
                } else {
                    localMtimeSec > remoteInfo.mtimeSec
                }
                if (shouldUpload) {
                    uploadPairs.add(localFilePath.toString() to remotePathFor(fileName))
                }
            }

            onProgress(getString(Res.string.sftp_status_uploading_files), 0.5f)
            if (uploadPairs.isNotEmpty()) {
                val deferred = CompletableDeferred<Result<Unit>>()
                bridge.uploadFiles(
                    host = config.host,
                    port = config.port,
                    username = config.username,
                    password = config.password,
                    remoteDir = config.remoteDir,
                    filePairs = uploadPairs,
                    approvedFingerprints = config.approvedFingerprints,
                    verifyHostKey = makeHostKeyCallback(config, onHostKeyUnverified),
                    onFileUploaded = { index, total ->
                        val progressVal = 0.5f + (0.5f * index / total.coerceAtLeast(1))
                        val msg = runBlocking {
                            getString(Res.string.sftp_status_uploading_files_progress, index, total)
                        }
                        onProgress(msg, progressVal)
                    }
                ) { errorMessage ->
                    if (errorMessage != null) {
                        deferred.complete(Result.failure(Exception(errorMessage)))
                    } else {
                        deferred.complete(Result.success(Unit))
                    }
                }
                deferred.await().getOrThrow()
            }

            onProgress("Upload Complete!", 1.0f)
            Result.success(Unit)
        } catch (e: Exception) {
            GcLog.e(e, "IosSftpService: Upload failed: ${e.message}")
            Result.failure(e)
        } finally {
            setIdleTimerDisabled(false)
        }
    }

    override suspend fun downloadData(
        config: SftpConfig,
        db: ToyDatabase,
        onHostKeyUnverified: suspend (hostname: String, port: Int, fingerprint: String) -> Boolean,
        selectedFiles: Set<String>?,
        onProgress: (status: String, progress: Float) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val bridge = registeredSftpBridge
            ?: return@withContext Result.failure(IllegalStateException("iOS SFTP bridge is not registered"))
        setIdleTimerDisabled(true)
        try {
            val repository = ToyRepository(db)
            val localDataDir = repository.getDataPathSetting()
                ?: return@withContext Result.failure(Exception("Data directory is not configured."))

            val localDataPath = localDataDir.toPath()
            if (!FileSystem.SYSTEM.exists(localDataPath)) {
                FileSystem.SYSTEM.createDirectories(localDataPath)
            }

            onProgress("Connecting to SFTP server...", 0.1f)
            val remoteFiles = awaitListRemoteFiles(bridge, config, treatMissingDirAsEmpty = false, onHostKeyUnverified)

            fun remotePathFor(fileName: String): String =
                if (config.remoteDir.endsWith("/")) "${config.remoteDir}$fileName" else "${config.remoteDir}/$fileName"

            val downloadPairs = mutableListOf<Pair<String, String>>()

            // 1. JSON files
            remoteFiles.filter { it.name.endsWith(".json", ignoreCase = true) }.forEach { rf ->
                if (selectedFiles == null || selectedFiles.contains(rf.name)) {
                    downloadPairs.add(remotePathFor(rf.name) to localDataPath.div(rf.name).toString())
                }
            }

            // 2. Media & HTML files
            val allowedRemoteImages = remoteFiles.filter {
                it.isRegularFile && (isAllowedFile(it.name) || it.name.lowercase().endsWith(".html"))
            }
            val imagesToDownload = if (selectedFiles != null) {
                allowedRemoteImages.filter { selectedFiles.contains(it.name) }
            } else {
                allowedRemoteImages
            }

            imagesToDownload.forEach { remoteImg ->
                val fileName = remoteImg.name
                val localFilePath = localDataPath.div(fileName)
                val shouldDownload = if (!FileSystem.SYSTEM.exists(localFilePath)) {
                    true
                } else {
                    val localMeta = FileSystem.SYSTEM.metadata(localFilePath)
                    val localSize = localMeta.size ?: 0L
                    val localMtimeSec = (localMeta.lastModifiedAtMillis ?: 0L) / 1000L
                    if (localSize != remoteImg.size) {
                        true
                    } else {
                        remoteImg.mtimeSec > localMtimeSec
                    }
                }
                if (shouldDownload) {
                    downloadPairs.add(remotePathFor(fileName) to localFilePath.toString())
                }
            }

            onProgress(getString(Res.string.sftp_status_downloading_files), 0.3f)
            if (downloadPairs.isNotEmpty()) {
                val deferred = CompletableDeferred<Result<Unit>>()
                bridge.downloadFiles(
                    host = config.host,
                    port = config.port,
                    username = config.username,
                    password = config.password,
                    filePairs = downloadPairs,
                    approvedFingerprints = config.approvedFingerprints,
                    verifyHostKey = makeHostKeyCallback(config, onHostKeyUnverified),
                    onFileDownloaded = { index, total ->
                        val progressVal = 0.3f + (0.5f * index / total.coerceAtLeast(1))
                        val msg = runBlocking {
                            getString(Res.string.sftp_status_downloading_files_progress, index, total)
                        }
                        onProgress(msg, progressVal)
                    }
                ) { errorMessage ->
                    if (errorMessage != null) {
                        deferred.complete(Result.failure(Exception(errorMessage)))
                    } else {
                        deferred.complete(Result.success(Unit))
                    }
                }
                deferred.await().getOrThrow()
            }

            onProgress("Importing downloaded data to database...", 0.85f)
            fun readLocalJson(fileName: String): String? {
                val file = localDataPath.div(fileName)
                return if (FileSystem.SYSTEM.exists(file)) {
                    FileSystem.SYSTEM.read(file) { readUtf8() }
                } else null
            }

            if (selectedFiles == null || selectedFiles.contains("category_settings.json")) {
                readLocalJson("category_settings.json")?.let {
                    ImportExportService.importCategorySettings(db, it)
                }
            }

            if (selectedFiles == null || selectedFiles.contains("carmaker.json") || selectedFiles.contains("makers.json")) {
                (readLocalJson("carmaker.json") ?: readLocalJson("makers.json"))?.let {
                    ImportExportService.importMakers(db, it)
                }
            }

            val activeCategories = repository.getCategorySettings()
            activeCategories.forEach { cat ->
                val fileName = "${cat.imagePrefix}list.json"
                if (selectedFiles == null || selectedFiles.contains(fileName) ||
                    selectedFiles.contains("${cat.category}s.json") ||
                    selectedFiles.contains("${cat.category}list.json") ||
                    selectedFiles.contains("${cat.category}.json")
                ) {
                    val content = readLocalJson(fileName)
                        ?: readLocalJson("${cat.category}s.json")
                        ?: readLocalJson("${cat.category}list.json")
                        ?: readLocalJson("${cat.category}.json")
                    if (content != null) {
                        ImportExportService.importToys(db, cat.category, content)
                    }
                }
            }

            onProgress("Download Complete!", 1.0f)
            Result.success(Unit)
        } catch (e: Exception) {
            GcLog.e(e, "IosSftpService: Download failed: ${e.message}")
            Result.failure(e)
        } finally {
            setIdleTimerDisabled(false)
        }
    }
}
```

##### Swift Implementation: `ToyCollection/iosApp/iosApp/IosSftpBridgeImpl.swift`
Uses **Citadel** + **NIOSSH** + **CryptoKit** to implement `IosSftpBridge`:
- Host key fingerprint calculation: converts the server's `NIOSSHPublicKey` OpenSSH wire bytes into a `SHA256:<base64>` (or MD5 colon-separated hex, matching `sshj`'s `SecurityUtils.getFingerprint`) fingerprint string and invokes `verifyHostKey(host, port, fingerprint) { accepted in ... }` via a custom `NIOSSHClientServerAuthenticationDelegate`.
- Recursive remote directory creation (`mkdirs`): splits `remoteDir` by `/` and creates any missing path segments before uploading.
- Streaming file upload (`sftp.openFile(filePath: remotePath, flags: [.write, .create, .truncate])`) and streaming file download (`sftp.openFile(filePath: remotePath, flags: [.read])`) in chunks so large collections never spike memory.

#### 6.7.3 `InfoScreen.kt` Platform Filter on iOS
In `InfoScreen.kt:394`:
```kotlin
internal fun filterPlatformContent(
    content: String,
    isDesktop: Boolean = isDesktopPlatform(),
    isWeb: Boolean = isWebPlatform()
): String {
    val isAndroid = !isDesktop && !isWeb
```
Because `isDesktop = false` and `isWeb = false` on iOS, `isAndroid` (representing mobile targets: Android & iOS) evaluates to `true`, which automatically includes the `<!-- !web -->`, `<!-- !desktop -->`, and `<!-- android -->` sections in `en_server_sync.md` (showing **Web Page Creation**, **Web Server URL**, **SFTP Information & Credentials (Username & Password)**, **Cloud Synchronization Actions**, and the **SFTP Server Setup Guide** button!). Zero changes to `ServerSyncSettingsTab.kt` or `InfoScreen.kt` are needed!

#### 6.7.4 `composeApp/src/iosMain/kotlin/com/gepetto/toydb/ui/PlatformScrollbar.ios.kt`
Matches `PlatformScrollbar.android.kt` and `PlatformScrollbar.wasmJs.kt`:
```kotlin
package com.gepetto.toydb.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
actual fun PlatformScrollbar(
    state: LazyListState,
    modifier: Modifier
) {
    // No-op on iOS
}

@Composable
actual fun PlatformGridScrollbar(
    state: LazyGridState,
    modifier: Modifier
) {
    // No-op on iOS
}
```

---

### 6.8 Step 7: iOS Entry Point (`composeApp/src/iosMain/kotlin/Main.kt`)

Creates `MainViewController(): UIViewController` (called from Swift as `MainKt.MainViewController()`), mirroring `AppMainActivity.kt` and `desktopMain/kotlin/Main.kt`:
1. Plants `GcLog.DebugTree()`.
2. Initializes `SettingsStorage.initContext(null)`.
3. Initializes Coil 3 `SingletonImageLoader.setSafe { ImageLoader.Builder(PlatformContext.INSTANCE).build() }`.
4. Resolves the iOS app sandbox `Documents` directory via `NSFileManager.defaultManager.URLsForDirectory(NSDocumentDirectory, NSUserDomainMask)`.
5. Sets `GcAppInfo`:
   - `GcAppInfo.appPackageFolder = "$docsPath/"`
   - `GcAppInfo.versionName = CommonConfig.versionName`
   - `GcAppInfo.versionCode = CommonConfig.iosVersionCode`
   - `GcAppInfo.releaseVersion = true`
6. Unpacks `files/default_toydb.db` to `$docsPath/toydb.db` if missing or `< 50,000` bytes (`isInitialInstall`).
7. Opens `createDatabase(null, dbPath)` (`IosToyDatabase`, which calls `checkUpgrade(this)`).
8. If `isInitialInstall`, runs `DELETE FROM toys` and `DELETE FROM app_settings WHERE key LIKE 'html_sync_imported_%'` (so startup HTTP sync will populate the latest catalog from `base_url`, while keeping the 198 pre-populated makers and default categories).
9. Ensures `$docsPath/data` directory exists, sets `repository.setDataPathSetting(dataDir)` if empty (or updates it if the iOS sandbox container UUID changed after an app update — **CRITICAL iOS SANDBOX GOTCHA, BUG-003**, see warning below!), and sets `ImageResolverConfig.imagesPath`.
10. Applies saved language via `LocaleHelper.setAppLocale(repository.getLanguageSetting())`.
11. Returns `ComposeUIViewController { ToyDbNavigation(db = database, sftpService = sftpService) }`.

> [!WARNING]
> **CRITICAL iOS Sandbox Container UUID Gotcha (BUG-003)**:
> On iOS (both Simulator and physical iPhone), the absolute path to an app's `Documents` directory is:
> `/var/mobile/Containers/Data/Application/<APP-CONTAINER-UUID>/Documents`
> **Every time iOS updates or reinstalls an app (including every Xcode rebuild!), `<APP-CONTAINER-UUID>` changes to a brand new UUID!**
> In `ToyCollection`, `app_settings` stores `data_path` (and `images_path`, `import_export_path`) as an absolute path in SQLite (`toydb.db`).
> If `Main.kt` only did `if (repository.getDataPathSetting().isNullOrEmpty()) repository.setDataPathSetting(dataDir)`, then on the **second build/update**, `toydb.db` would still hold the **old container UUID's path**, which no longer exists (`Permission denied` / `Directory does not exist`), breaking image loading, image picking, and backup/restore!
> **Solution**: On iOS (just like Android's `filesDir/data`), the data directory is always `$docsPath/data`. In `Main.kt` on iOS, **always** set `repository.setDataPathSetting(dataDir)` and `ImageResolverConfig.imagesPath = dataDir` on every launch!

```kotlin
@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)
package com.gepetto.toydb

import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController
import club.gepetto.GcLog
import club.gepetto.utils.GcAppInfo
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.gepetto.toydb.database.ToyRepository
import com.gepetto.toydb.database.createDatabase
import com.gepetto.toydb.platform.LocaleHelper
import com.gepetto.toydb.platform.SettingsStorage
import com.gepetto.toydb.service.IosSftpService
import com.gepetto.toydb.ui.ToyDbNavigation
import com.gepetto.toydb.utils.ImageResolverConfig
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path.Companion.toPath
import platform.Foundation.*
import platform.UIKit.UIViewController
import toydb.composeapp.generated.resources.Res

private var cachedDatabase: com.gepetto.toydb.database.ToyDatabase? = null

// Called from Swift as MainKt.MainViewController() (iosApp/iosApp/iOSApp.swift).
fun MainViewController(): UIViewController {
    GcLog.plant(GcLog.DebugTree())
    SettingsStorage.initContext(null)

    SingletonImageLoader.setSafe {
        ImageLoader.Builder(PlatformContext.INSTANCE).build()
    }

    val fileManager = NSFileManager.defaultManager
    val docUrl = fileManager.URLsForDirectory(NSDocumentDirectory, NSUserDomainMask).first() as NSURL
    val basePath = docUrl.path ?: ""
    val dbPath = "$basePath/toydb.db"
    val dataPath = "$basePath/data"

    fileManager.createDirectoryAtPath(dataPath, withIntermediateDirectories = true, attributes = null, error = null)

    GcAppInfo.appPackageFolder = "$basePath/"
    GcAppInfo.versionName = CommonConfig.versionName
    GcAppInfo.versionCode = CommonConfig.iosVersionCode
    GcAppInfo.releaseVersion = true

    val dbOkioPath = dbPath.toPath()
    val dbSize = FileSystem.SYSTEM.metadataOrNull(dbOkioPath)?.size ?: 0L
    val isInitialInstall = !FileSystem.SYSTEM.exists(dbOkioPath) || dbSize < 50000L

    if (isInitialInstall) {
        try {
            val bytes = runBlocking { Res.readBytes("files/default_toydb.db") }
            FileSystem.SYSTEM.write(dbOkioPath) {
                write(bytes)
            }
            GcLog.d("IosMain: Database successfully initialized from packaged resources.")
        } catch (e: Exception) {
            GcLog.e(e, "IosMain: Failed to initialize database from resources: ${e.message}")
        }
    }

    val database = cachedDatabase ?: createDatabase(null, dbPath).also { cachedDatabase = it }

    if (isInitialInstall) {
        try {
            database.execute("DELETE FROM toys")
            database.execute("DELETE FROM app_settings WHERE key LIKE 'html_sync_imported_%'")
            GcLog.d("IosMain: Initial install detected. Cleared toys table and sync metadata.")
        } catch (e: Exception) {
            GcLog.e(e, "IosMain: Failed to clear toys table on initial install: ${e.message}")
        }
    }

    val repository = ToyRepository(database)
    val savedLang = repository.getLanguageSetting()
    LocaleHelper.setAppLocale(savedLang)

    // Always bind data_path to the current iOS sandbox Documents/data folder (BUG-003: container UUID changes across rebuilds)
    repository.setDataPathSetting(dataPath)
    ImageResolverConfig.imagesPath = dataPath

    return ComposeUIViewController {
        val sftpService = remember { IosSftpService() }
        ToyDbNavigation(
            db = database,
            sftpService = sftpService
        )
    }
}
```

---

### 6.9 Step 8: `iosApp` Xcode Project Wrapper (XcodeGen + Citadel SFTP Package)

Create the `iosApp/` directory at `~/valdetaro/ToyCollection/iosApp/` with the exact structure proven in FunHouse, plus the Swift `Citadel` SFTP bridge (`IosSftpBridgeImpl.swift`):

```
ToyCollection/iosApp/
├── project.yml
├── Configuration/
│   ├── Base.xcconfig              (committed)
│   └── Local.xcconfig             (NOT committed — Team ID; in .gitignore)
└── iosApp/
    ├── iOSApp.swift
    ├── IosSftpBridgeImpl.swift    (Full SFTP client implementation via Citadel + SwiftNIO)
    ├── Info.plist                 (generated/updated by XcodeGen from project.yml)
    ├── PrivacyInfo.xcprivacy
    ├── Assets.xcassets/
    │   ├── Contents.json
    │   └── AppIcon.appiconset/
    │       ├── Contents.json
    │       └── AppIcon-1024.png   (1024x1024 PNG, opaque, no alpha channel)
    ├── en.lproj/InfoPlist.strings
    ├── de.lproj/InfoPlist.strings
    ├── es.lproj/InfoPlist.strings
    ├── fr.lproj/InfoPlist.strings
    ├── it.lproj/InfoPlist.strings
    └── pt.lproj/InfoPlist.strings
```

#### 6.9.1 `ToyCollection/iosApp/project.yml`
Declares the `Citadel` Swift Package (`https://github.com/orlandos-nl/Citadel.git`) for native SSH/SFTP support and links it to the `iosApp` target:
```yaml
# XcodeGen spec for the Toy Collection iOS app. Generate the project with `xcodegen` in this folder.
# The generated iosApp.xcodeproj is not committed. See .agents/IOS_PORT_PLAN.md section 6.9.
name: iosApp
options:
  bundleIdPrefix: com.gepetto
  developmentLanguage: en
  deploymentTarget:
    iOS: "16.0"
packages:
  Citadel:
    url: https://github.com/orlandos-nl/Citadel.git
    from: 0.7.0
settings:
  base:
    MARKETING_VERSION: "3.0.41"        # = versionName in gradle/libs.versions.toml
    CURRENT_PROJECT_VERSION: "2417"    # = CommonConfig.iosVersionCode (versionCode * 10 + 7)
    CODE_SIGN_STYLE: Automatic
configFiles:
  Debug: Configuration/Base.xcconfig
  Release: Configuration/Base.xcconfig
targets:
  iosApp:
    type: application
    platform: iOS
    sources: [iosApp]
    dependencies:
      - package: Citadel
        product: Citadel
    info:
      path: iosApp/Info.plist
      properties:
        CFBundleDisplayName: Toy Collection
        CFBundleShortVersionString: $(MARKETING_VERSION)
        CFBundleVersion: $(CURRENT_PROJECT_VERSION)
        ITSAppUsesNonExemptEncryption: false
        # Required by Compose Multiplatform: ComposeUIViewController checks this key at launch
        # and stops the app if it is missing. It also enables 120 Hz on ProMotion screens.
        CADisableMinimumFrameDurationOnPhone: true
        UILaunchScreen: {}
        NSPhotoLibraryUsageDescription: Toy Collection accesses the photo you select so you can attach it to a toy or manufacturer in your catalog.
        NSLocalNetworkUsageDescription: Toy Collection uses the local network when you synchronize your catalog with a private SFTP or web server on your LAN.
        CFBundleLocalizations: [en, de, es, fr, it, pt]
        UISupportedInterfaceOrientations:
          - UIInterfaceOrientationPortrait
          - UIInterfaceOrientationLandscapeLeft
          - UIInterfaceOrientationLandscapeRight
        UISupportedInterfaceOrientations~ipad:
          - UIInterfaceOrientationPortrait
          - UIInterfaceOrientationPortraitUpsideDown
          - UIInterfaceOrientationLandscapeLeft
          - UIInterfaceOrientationLandscapeRight
    settings:
      base:
        PRODUCT_BUNDLE_IDENTIFIER: $(TOYDB_BUNDLE_ID)   # = com.gepetto.slotcarscollection, set in Base.xcconfig
        TARGETED_DEVICE_FAMILY: "1,2"
        ASSETCATALOG_COMPILER_APPICON_NAME: AppIcon
        FRAMEWORK_SEARCH_PATHS: "$(SRCROOT)/../composeApp/build/xcode-frameworks/$(CONFIGURATION)/$(SDK_NAME)"
        OTHER_LDFLAGS: ["-framework", "composeApp", "-lsqlite3", "-lz"]
        ENABLE_USER_SCRIPT_SANDBOXING: NO
    preBuildScripts:
      - name: Compile Kotlin Framework
        basedOnDependencyAnalysis: false
        script: |
          # Xcode does not read the shell profile: select JDK 21 explicitly so every Mac builds the same way.
          export JAVA_HOME="$(/usr/libexec/java_home -v 21)"
          cd "$SRCROOT/.."
          ./gradlew :composeApp:embedAndSignAppleFrameworkForXcode
```

#### 6.9.2 `ToyCollection/iosApp/Configuration/Base.xcconfig`
```
// Shared settings for iosApp.
TOYDB_BUNDLE_ID = com.gepetto.slotcarscollection

// Optional, not committed: DEVELOPMENT_TEAM, and for a free team only a
// TOYDB_BUNDLE_ID override. See .agents/IOS_PORT_PLAN.md section 3.2. Must stay the last line.
#include? "Local.xcconfig"
```

#### 6.9.3 `ToyCollection/iosApp/iosApp/iOSApp.swift`
Registers `IosSftpBridgeImpl()` with `IosSftpServiceKt.registerIosSftpBridge(...)` at startup before presenting `MainViewController()`:
```swift
import SwiftUI
import composeApp

@main
struct iOSApp: App {
    init() {
        IosSftpServiceKt.registerIosSftpBridge(bridge: IosSftpBridgeImpl())
    }

    var body: some Scene {
        WindowGroup {
            // Compose handles all insets (safe area, keyboard) itself via GcE2eBox & GcAdaptiveScaffold.
            ContentView().ignoresSafeArea(.all)
        }
    }
}

struct ContentView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
```

#### 6.9.4 `ToyCollection/iosApp/iosApp/IosSftpBridgeImpl.swift`
Full native Swift SFTP transport implementation using **Citadel**, **NIOSSH**, and **CryptoKit**:
```swift
import Foundation
import Citadel
import NIO
import NIOSSH
import CryptoKit
import composeApp

/// Custom host-key validator that computes the server public key's fingerprint
/// and delegates trust verification to Kotlin (`onHostKeyUnverified` dialog).
private final class ToyDbHostKeyValidator: NIOSSHClientServerAuthenticationDelegate {
    private let hostname: String
    private let port: Int32
    private let approvedFingerprints: Set<String>
    private let verifyHostKey: (String, KotlinInt, String, @escaping (KotlinBoolean) -> Void) -> Void

    init(
        hostname: String,
        port: Int32,
        approvedFingerprints: [String],
        verifyHostKey: @escaping (String, KotlinInt, String, @escaping (KotlinBoolean) -> Void) -> Void
    ) {
        self.hostname = hostname
        self.port = port
        self.approvedFingerprints = Set(approvedFingerprints)
        self.verifyHostKey = verifyHostKey
    }

    private static func computeFingerprint(hostKey: NIOSSHPublicKey) -> String {
        var buffer = ByteBufferAllocator().buffer(capacity: 256)
        _ = hostKey.write(to: &buffer)
        let bytes = buffer.readableBytesView
        let digest = SHA256.hash(data: Data(bytes))
        let base64 = Data(digest).base64EncodedString().replacingOccurrences(of: "=", with: "")
        return "SHA256:\(base64)"
    }

    func validateHostKey(hostKey: NIOSSHPublicKey, validationCompletePromise: EventLoopPromise<Void>) {
        let fingerprint = Self.computeFingerprint(hostKey: hostKey)
        if approvedFingerprints.contains(fingerprint) {
            validationCompletePromise.succeed(())
            return
        }
        DispatchQueue.global(qos: .userInitiated).async { [hostname, port, verifyHostKey] in
            verifyHostKey(hostname, KotlinInt(int: port), fingerprint) { accepted in
                if accepted.boolValue {
                    validationCompletePromise.succeed(())
                } else {
                    validationCompletePromise.fail(NSError(
                        domain: "ToyDbSftp",
                        code: -1001,
                        userInfo: [NSLocalizedDescriptionKey: "Host key verification rejected for \(hostname)"]
                    ))
                }
            }
        }
    }
}

final class IosSftpBridgeImpl: NSObject, IosSftpBridge {

    private func connectAndRun<T>(
        host: String,
        port: Int32,
        username: String,
        password: String,
        approvedFingerprints: [String],
        verifyHostKey: @escaping (String, KotlinInt, String, @escaping (KotlinBoolean) -> Void) -> Void,
        work: @escaping (SFTPClient) async throws -> T
    ) async throws -> T {
        let validator = ToyDbHostKeyValidator(
            hostname: host,
            port: port,
            approvedFingerprints: approvedFingerprints,
            verifyHostKey: verifyHostKey
        )
        let client = try await SSHClient.connect(
            host: host,
            port: Int(port),
            authenticationMethod: .passwordBased(username: username, password: password),
            hostKeyValidator: .custom(validator),
            reconnect: .never
        )
        do {
            let result = try await client.withSFTP { sftp in
                try await work(sftp)
            }
            try? await client.close()
            return result
        } catch {
            try? await client.close()
            throw error
        }
    }

    private func ensureRemoteDirectory(_ sftp: SFTPClient, remoteDir: String) async {
        let trimmed = remoteDir.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        let isAbsolute = trimmed.hasPrefix("/")
        let parts = trimmed.split(separator: "/").map(String.init)
        var current = isAbsolute ? "" : "."
        for part in parts {
            current = current.isEmpty ? "/\(part)" : (current == "." ? part : "\(current)/\(part)")
            do {
                _ = try await sftp.getAttributes(at: current)
            } catch {
                try? await sftp.createDirectory(atPath: current)
            }
        }
    }

    func testConnection(
        host: String,
        port: Int32,
        username: String,
        password: String,
        approvedFingerprints: [String],
        verifyHostKey: @escaping (String, KotlinInt, String, @escaping (KotlinBoolean) -> Void) -> Void,
        onComplete: @escaping (String?) -> Void
    ) {
        Task.detached {
            do {
                try await self.connectAndRun(
                    host: host,
                    port: port,
                    username: username,
                    password: password,
                    approvedFingerprints: approvedFingerprints,
                    verifyHostKey: verifyHostKey
                ) { _ in () }
                onComplete(nil)
            } catch {
                onComplete(error.localizedDescription)
            }
        }
    }

    func listRemoteFiles(
        host: String,
        port: Int32,
        username: String,
        password: String,
        remoteDir: String,
        treatMissingDirAsEmpty: Bool,
        approvedFingerprints: [String],
        verifyHostKey: @escaping (String, KotlinInt, String, @escaping (KotlinBoolean) -> Void) -> Void,
        onComplete: @escaping ([IosRemoteFileInfo]?, String?) -> Void
    ) {
        Task.detached {
            do {
                let files: [IosRemoteFileInfo] = try await self.connectAndRun(
                    host: host,
                    port: port,
                    username: username,
                    password: password,
                    approvedFingerprints: approvedFingerprints,
                    verifyHostKey: verifyHostKey
                ) { sftp in
                    do {
                        let messages = try await sftp.listDirectory(atPath: remoteDir)
                        var out: [IosRemoteFileInfo] = []
                        for msg in messages {
                            for comp in msg.components {
                                let name = comp.filename
                                if name == "." || name == ".." { continue }
                                let size = Int64(comp.attributes.size ?? 0)
                                let mtime = Int64(comp.attributes.accessModificationTime?.modificationTime.timeIntervalSince1970 ?? 0)
                                let perms = comp.attributes.permissions ?? 0
                                // S_IFDIR = 0o040000 (0x4000). Regular file if not directory.
                                let isDir = (perms & 0x4000) != 0 || comp.longname.hasPrefix("d")
                                out.append(IosRemoteFileInfo(
                                    name: name,
                                    isRegularFile: !isDir,
                                    size: size,
                                    mtimeSec: mtime
                                ))
                            }
                        }
                        return out
                    } catch {
                        if treatMissingDirAsEmpty {
                            return []
                        }
                        throw error
                    }
                }
                onComplete(files, nil)
            } catch {
                onComplete(nil, error.localizedDescription)
            }
        }
    }

    func uploadFiles(
        host: String,
        port: Int32,
        username: String,
        password: String,
        remoteDir: String,
        filePairs: [KotlinPair<NSString, NSString>],
        approvedFingerprints: [String],
        verifyHostKey: @escaping (String, KotlinInt, String, @escaping (KotlinBoolean) -> Void) -> Void,
        onFileUploaded: @escaping (KotlinInt, KotlinInt) -> Void,
        onComplete: @escaping (String?) -> Void
    ) {
        Task.detached {
            do {
                try await self.connectAndRun(
                    host: host,
                    port: port,
                    username: username,
                    password: password,
                    approvedFingerprints: approvedFingerprints,
                    verifyHostKey: verifyHostKey
                ) { sftp in
                    await self.ensureRemoteDirectory(sftp, remoteDir: remoteDir)
                    let total = Int32(filePairs.count)
                    for (idx, pair) in filePairs.enumerated() {
                        let localPath = (pair.first as String?) ?? ""
                        let remotePath = (pair.second as String?) ?? ""
                        let data = try Data(contentsOf: URL(fileURLWithPath: localPath))
                        try await sftp.withFile(
                            filePath: remotePath,
                            flags: [.write, .create, .truncate]
                        ) { file in
                            var buf = ByteBufferAllocator().buffer(capacity: data.count)
                            buf.writeBytes(data)
                            try await file.write(buf)
                        }
                        onFileUploaded(KotlinInt(int: Int32(idx + 1)), KotlinInt(int: total))
                    }
                }
                onComplete(nil)
            } catch {
                onComplete(error.localizedDescription)
            }
        }
    }

    func downloadFiles(
        host: String,
        port: Int32,
        username: String,
        password: String,
        filePairs: [KotlinPair<NSString, NSString>],
        approvedFingerprints: [String],
        verifyHostKey: @escaping (String, KotlinInt, String, @escaping (KotlinBoolean) -> Void) -> Void,
        onFileDownloaded: @escaping (KotlinInt, KotlinInt) -> Void,
        onComplete: @escaping (String?) -> Void
    ) {
        Task.detached {
            do {
                try await self.connectAndRun(
                    host: host,
                    port: port,
                    username: username,
                    password: password,
                    approvedFingerprints: approvedFingerprints,
                    verifyHostKey: verifyHostKey
                ) { sftp in
                    let total = Int32(filePairs.count)
                    for (idx, pair) in filePairs.enumerated() {
                        let remotePath = (pair.first as String?) ?? ""
                        let localPath = (pair.second as String?) ?? ""
                        let buffer = try await sftp.withFile(
                            filePath: remotePath,
                            flags: [.read]
                        ) { file in
                            try await file.readAll()
                        }
                        let data = Data(buffer.readableBytesView)
                        try data.write(to: URL(fileURLWithPath: localPath), options: .atomic)
                        onFileDownloaded(KotlinInt(int: Int32(idx + 1)), KotlinInt(int: total))
                    }
                }
                onComplete(nil)
            } catch {
                onComplete(error.localizedDescription)
            }
        }
    }
}
```

#### 6.9.5 `ToyCollection/iosApp/iosApp/PrivacyInfo.xcprivacy`
```xml
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
    <key>NSPrivacyTracking</key>
    <false/>
    <key>NSPrivacyCollectedDataTypes</key>
    <array/>
    <key>NSPrivacyAccessedAPITypes</key>
    <array>
        <dict>
            <key>NSPrivacyAccessedAPIType</key>
            <string>NSPrivacyAccessedAPICategoryUserDefaults</string>
            <key>NSPrivacyAccessedAPITypeReasons</key>
            <array><string>CA92.1</string></array>
        </dict>
        <dict>
            <key>NSPrivacyAccessedAPIType</key>
            <string>NSPrivacyAccessedAPICategoryFileTimestamp</string>
            <key>NSPrivacyAccessedAPITypeReasons</key>
            <array><string>C617.1</string></array>
        </dict>
    </array>
</dict>
</plist>
```

#### 6.9.6 App Icon (`AppIcon-1024.png`)
Generate `iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/AppIcon-1024.png` (1024x1024 RGB PNG with alpha channel removed, as required by Apple App Store Connect) from `composeApp/src/desktopMain/resources/icons/icon.icns` (or `composeApp/src/commonMain/composeResources/drawable/icon.png`).

---

## 7. Phase-by-Phase Execution Plan for Agents

Execute these phases in strict sequential order. Tick each checkbox (`- [x]`) as soon as it is implemented and verified.

### Phase 0: Shared Libraries (`GepettoLabs`) Verification [COMPLETED]
- [x] 0.1: Verify that `ToyCollection/gradle/libs.versions.toml` pins `circum = 2.1.2`, `gclog = 0.1.2`, `gepetto-utils = 2.1.3`, `gcadslib = 0.4.2`, which all have `iosArm64` and `iosSimulatorArm64` artifacts on Maven Central (Verified 2026-11-30).
- [x] 0.2: Verify that `ToyCollection/composeApp/build.gradle.kts` declares all four libraries in `commonMain.dependencies`, avoiding transitive resolution failure on `circum 2.1.1` / `gclog 0.1.1` (Verified 2026-11-30).
- [ ] 0.3 (Optional, shared with FunHouse Step 0.7): When `GepettoLabs` libraries are next republished (`gepetto-utils 2.1.4`, `gcadslib 0.4.3`), also copy the Skia `textAsBitmap` implementation into `gepetto-utils/src/iosMain/kotlin/club/gepetto/composeutils/Actuals.ios.kt`.

### Phase 1: Gradle Configuration, SQLite C-Interop & Core Platform Actuals
- [ ] 1.1: Add `ktor-client-darwin` to `ToyCollection/gradle/libs.versions.toml`.
- [ ] 1.2: Create `ToyCollection/composeApp/src/nativeInterop/cinterop/sqlite3.def` (Section 6.3.1).
- [ ] 1.3: Update `ToyCollection/composeApp/build.gradle.kts` (Section 6.2.2 & 6.3.1):
  - Add `iosVersionCode` to `generateCommonConfig`.
  - Add `iosArm64()` and `iosSimulatorArm64()` with `cinterops { val sqlite3 by creating ... }`, `baseName = "composeApp"`, `isStatic = false`, and `linkerOpts("-lsqlite3", "-lz")`.
  - Add `iosMain` dependency on `libs.ktor.client.darwin`.
- [ ] 1.4: Implement `IosDatabase.ios.kt` (`IosToyDatabase` and `IosSqlCursor`) in `composeApp/src/iosMain/kotlin/com/gepetto/toydb/database/` (Section 6.3.2).
- [ ] 1.5: Implement `PlatformHostHelper.ios.kt`, `SettingsStorage.ios.kt`, `LocaleHelper.ios.kt`, and `StoragePermission.ios.kt` in `composeApp/src/iosMain/kotlin/com/gepetto/toydb/platform/` (Section 6.4).
- [ ] 1.6: Update `ToyCollectionAnalytics.kt` so `"iOS"` resolves to `"toy_collection_mobile_new_installation"` and `"toy_collection_mobile_home_impression"`, and add `"iOS"` assertions in `ToyCollectionAnalyticsTest.kt` (Section 6.4.1).
- [ ] 1.7: Implement `PlatformSupport.ios.kt`, `ImageResolver.ios.kt`, and `KeepScreenOn.ios.kt` in `composeApp/src/iosMain/kotlin/com/gepetto/toydb/utils/` (Section 6.5).
- [ ] 1.8: Add `renderTextBitmap` to `PlatformSupport.kt` (delegating to `textAsBitmap` on Android/Desktop/Web and using Skia `Canvas`/`Font` on iOS so reference number badges render on iOS — BUG-001, Section 6.5.2), and use it in `ExplorerScreen.kt` and `MakerDirectoryScreen.kt`.

### Phase 2: Streaming ZIP Backup/Restore, Full SFTP Service & iOS Entry Point
- [ ] 2.1: Implement `BackupArchive.ios.kt` (streaming ZIP writer & random-access Central Directory reader using `okio.FileHandle` and `platform.zlib.*`) in `composeApp/src/iosMain/kotlin/com/gepetto/toydb/platform/` (Section 6.6.1).
- [ ] 2.2: Implement `BackupFileHelper.ios.kt` (native `UIDocumentPickerViewController` export and open flows) in `composeApp/src/iosMain/kotlin/com/gepetto/toydb/platform/` (Section 6.6.2).
- [ ] 2.3: Implement `ImportExportServiceIos.kt` (`getCurrentDateString()`) and `IosSftpService.kt` (`isSupported = true`, `IosSftpBridge`, `registerIosSftpBridge`, host-key verification callback, upload/download plan calculation, and batch transfer with `idleTimerDisabled`) in `composeApp/src/iosMain/kotlin/com/gepetto/toydb/service/` (Section 6.7.1 & 6.7.2).
- [ ] 2.4: Implement `PlatformScrollbar.ios.kt` in `composeApp/src/iosMain/kotlin/com/gepetto/toydb/ui/` (Section 6.7.4).
- [ ] 2.5: Implement `composeApp/src/iosMain/kotlin/com/gepetto/toydb/Main.kt` (`MainViewController()`) with `default_toydb.db` unpack, `GcAppInfo` setup, and sandbox `dataPath` re-binding on every launch (BUG-003, Section 6.8).
- [ ] 2.6: Run iOS compilation & unit tests gate:
  ```bash
  cd ~/valdetaro/ToyCollection
  ./gradlew :composeApp:compileKotlinIosSimulatorArm64 :composeApp:compileKotlinIosArm64 :composeApp:iosSimulatorArm64Test
  ```
- [ ] 2.7: Run cross-platform regression gate (Rule 9):
  ```bash
  cd ~/valdetaro/ToyCollection
  ./gradlew :composeApp:compileKotlinDesktop :composeApp:compileDebugKotlinAndroid :composeApp:compileKotlinWasmJs :composeApp:desktopTest
  ```

### Phase 3: `iosApp` Xcode Wrapper, Citadel SFTP Swift Bridge & Framework Linking
- [ ] 3.1: Create `ToyCollection/iosApp/project.yml` (including the `Citadel` Swift Package dependency), `Configuration/Base.xcconfig`, `iosApp/iOSApp.swift`, `iosApp/IosSftpBridgeImpl.swift` (Citadel SSH/SFTP bridge), `iosApp/PrivacyInfo.xcprivacy`, localized `iosApp/<lang>.lproj/InfoPlist.strings` (`en`, `de`, `es`, `fr`, `it`, `pt`), and `Assets.xcassets/AppIcon.appiconset/AppIcon-1024.png` (1024x1024 opaque RGB PNG) (Section 6.9).
- [ ] 3.2: Add `iosApp/iosApp.xcodeproj/`, `xcuserdata/`, and `iosApp/Configuration/Local.xcconfig` to `ToyCollection/.gitignore` (Rule 10).
- [ ] 3.3: Link standalone simulator and device frameworks:
  ```bash
  cd ~/valdetaro/ToyCollection
  ./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64 :composeApp:linkDebugFrameworkIosArm64
  ```
- [ ] 3.4: Run `xcodegen` in `ToyCollection/iosApp` and build the simulator `.app` bundle via `xcodebuild` (resolving the `Citadel` Swift package and compiling `IosSftpBridgeImpl.swift`):
  ```bash
  cd ~/valdetaro/ToyCollection/iosApp
  xcodegen
  xcodebuild -project iosApp.xcodeproj -scheme iosApp \
             -destination 'platform=iOS Simulator,name=iPhone 17' \
             -configuration Debug -derivedDataPath build build
  ```

### Phase 4: Simulator & iPhone 16 Verification
- [ ] 4.1: Boot the iPhone 17 simulator, install `iosApp.app`, and launch `com.gepetto.slotcarscollection`.
- [ ] 4.2: Verify initial database setup and startup HTTP web sync:
  - Confirm `toydb.db` and `data/` exist inside the simulator app container (`xcrun simctl get_app_container booted com.gepetto.slotcarscollection data`).
  - Confirm startup HTTP sync downloads `category_settings.json`, `carmaker.json`, and the 5 category toy lists from `https://gepetto.club/database/` and populates the Dashboard (1,567 active toys, total spent, estimated value, and 5 category cards).
- [ ] 4.3: Verify Navigation & Screens:
  - Home screen banner links (**Your Collection**, **Dashboard**, **Info**).
  - Dashboard -> Category Explorer (Slot Cars, Model Trains, Static Models, Model Kits, Others): verify search bar, maker filter chips, scale filter chips, reference number placeholder badges (`renderTextBitmap`), and lazy on-demand HTTP photo downloads (`SyncImage`).
  - Toy Detail screen: verify primary photo, specifications, secondary photos gallery, full-screen image carousel popup (`GcFullImagePopup`), Edit Toy bottom sheet, and Add Toy screen.
  - Makers Directory & Maker Detail screen: verify 198 manufacturers, maker logo/factory photo hydration, associated toys grid, Edit Maker (including cascading maker rename), and Add Maker.
- [ ] 4.4: Verify Settings Tabs (including Full SFTP Server Sync):
  - **General**: Light / Dark / System theme toggle; live Language selector across all 6 languages (`en`, `pt`, `fr`, `es`, `it`, `de`); Collection Title editing. Verify Data Directory picker is hidden on iOS.
  - **Backup & Restore**: Test **Back Up Collection** (exports `.zip` via iOS Files picker), **Restore Collection** (imports `.zip` via iOS Files picker), and **Reset Database** (`DangerZoneCard`).
  - **Server Sync**:
    - Test **Save & Check Web Updates** and **Create Pages** (`.html` export).
    - Test **SFTP Server Sync**: enter SFTP host, port, username, password, and remote folder; tap **Test SFTP Connection** and verify the interactive host-key fingerprint approval dialog (`ToyDbHostKeyValidator` -> `onHostKeyUnverified`); test **Upload to Cloud** and **Download from Cloud** differential plan calculation and file transfers.
  - **Categories**: Test adding, editing, and deleting a custom category.
- [ ] 4.5: Verify Info Screen Tabs:
  - Check all 8 tabs (`About`, `Your Collection`, `General`, `Backup & Restore`, `Server Sync`, `Categories`, `Privacy Policy`, `Terms of Use`) across languages, including the **SFTP Server Setup Guide** button on the `Server Sync` tab, and confirm no raw HTML comment tags (`<!--`) or broken markdown symbols appear.
- [ ] 4.6: Verify Dark Mode (`Cmd + Shift + A`), Landscape orientation (`Cmd + Left/Right Arrow` — switches bottom bar to side navigation rail), safe-area insets (Dynamic Island & home indicator), software keyboard (`imePadding`), and iPad simulator layout.
- [ ] 4.7: Update `ToyCollection/.agents/HOW_IT_WORKS.md`, `ToyCollection/README.md`, `ToyCollection/.agents/TODO.txt`, and `~/valdetaro/.agents/AGENTS.md` to document the iOS target and build commands.
- [ ] 4.8: Physical **iPhone 16** verification (with code owner):
  - Copy `Local.xcconfig` with `DEVELOPMENT_TEAM` to `ToyCollection/iosApp/Configuration/Local.xcconfig`.
  - Build, install, and launch on the iPhone 16 (Section 3.2).
  - Verify startup sync, photo hydration, photo picker (`PHPickerViewController`), backup/restore document picker, SFTP connection test & sync, dark/light mode, portrait/landscape, and persistence across app restarts.

### Phase 5: Analytics & Monetization (`gcadslib` iOS Bridge — Shared with FunHouse)
- [ ] 5.1: Once `GepettoLabs/ads-lib` adds the `IosAdsBridge` interface (FunHouse plan Phase 5A), wire `FirebaseAnalytics` in `ToyCollection/iosApp` so `ToyCollectionAnalytics` events (`toy_collection_mobile_new_installation`, `toy_collection_mobile_home_impression`) are reported to Firebase on iOS.

### Phase 6: App Store Connect & Distribution
- [ ] 6.1: Register App ID `com.gepetto.slotcarscollection` in the Apple Developer Portal / App Store Connect.
- [ ] 6.2: Capture simulator screenshots (`Cmd + S`) on 6.9" iPhone (iPhone 17 Pro Max) and 13" iPad Pro.
- [ ] 6.3: Complete App Store Connect metadata, Age Rating (4+), Privacy Nutrition Labels, and Privacy Policy URL.
- [ ] 6.4: Create Release Archive in Xcode and upload to TestFlight.

---

## 8. Living Document Changelog

| Date | Author / Agent | Summary of Changes |
|---|---|---|
| 2026-11-30 | Planning Agent | **Rev 1**: Created comprehensive living plan `ToyCollection/.agents/IOS_PORT_PLAN.md` based on a full codebase audit of `ToyCollection` (v3.0.41 / code 241) and lessons learned from `FunHouse/.artifacts/IOS_PORT_PLAN.md` (Revs 1–13). Designed native iOS SQLite cinterop driver (`IosToyDatabase`), streaming zlib ZIP `BackupArchive.ios.kt`, `UIDocumentPickerViewController` `BackupFileHelper.ios.kt`, `PHPickerViewController` `rememberImagePicker`, Skia `renderTextBitmap` fix (BUG-001), iOS sandbox container UUID re-binding (BUG-003), and XcodeGen `iosApp` project specification. |
| 2026-11-30 | Planning Agent | **Rev 2**: Per owner requirement for **full SFTP support on iOS**, replaced the SFTP stub/UI gating with a complete native iOS SFTP implementation: `IosSftpService` (`isSupported = true`) in Kotlin paired with `IosSftpBridgeImpl.swift` using the pure-Swift **Citadel** (`SwiftNIO` SSH + SFTP + Apple `CryptoKit`) package via Swift Package Manager in `iosApp/project.yml`. Supports password authentication, interactive host-key SHA-256 fingerprint verification dialog (`ToyDbHostKeyValidator`), recursive remote directory creation, differential upload/download plan calculation (`calculateUploadPlan` / `calculateDownloadPlan`), and batch upload/download with progress callbacks and `idleTimerDisabled`. |

---

## 9. Bug, Blocker & Issue Tracker

| ID | Module / Component | Description | Status | Workaround / Resolution |
|---|---|---|---|---|
| BUG-001 | `gepetto-utils` / `ExplorerScreen` & `MakerDirectoryScreen` | `club.gepetto.composeutils.textAsBitmap` on iOS (`Actuals.ios.kt:48` in `gepetto-utils 2.1.3`) is a 1x1 blank `ImageBitmap(1, 1)` stub. Toy cards without a photo and maker cards without a logo would show blank squares instead of the reference number or maker name. | Documented & Solved in Plan (Step 1.8) | Implement `renderTextBitmap` in `PlatformSupport.ios.kt` using `org.jetbrains.skia.Bitmap` / `Canvas` / `Font` (the exact Skia code from `TextAsBitmap.desktop.kt`), and use it in `ExplorerScreen.kt` and `MakerDirectoryScreen.kt`. |
| BUG-002 | `IosSftpService` / `sshj` on iOS | `com.hierynomus:sshj` (used by Desktop and Android for SFTP) is a JVM-only library (`java.net.Socket`, `java.security.*`) and cannot compile for Kotlin/Native iOS. | Documented & Solved in Plan (Rev 2, Step 2.3 & 3.1) | Implement `IosSftpService` (`isSupported = true`) in Kotlin with `IosSftpBridge`, backed in Swift (`IosSftpBridgeImpl.swift`) by the pure-Swift **Citadel** (`SwiftNIO` SSH/SFTP + `CryptoKit`) package via Swift Package Manager in `iosApp/project.yml`. |
| BUG-003 | `Main.kt` (iOS Sandbox) | On iOS, the app sandbox container UUID (`/var/mobile/Containers/Data/Application/<UUID>/Documents`) changes on every Xcode rebuild or app update. Storing `data_path` once in SQLite `app_settings` only when empty causes stale paths on subsequent launches. | Documented & Solved in Plan (Step 2.5) | Always update `repository.setDataPathSetting(dataPath)` and `ImageResolverConfig.imagesPath = dataPath` to the current `$basePath/data` directory on every iOS startup in `MainViewController()`. |
| BUG-004 | Preemptive from FunHouse (BUG-011) | Compose Multiplatform 1.12.2 and Lifecycle 2.11.x do not publish `iosX64` artifacts. | Preempted in Plan (Step 1.3) | Declare only `iosArm64()` and `iosSimulatorArm64()`. |
| BUG-005 | Preemptive from FunHouse (BUG-026) | Compose Multiplatform aborts on iOS launch if `CADisableMinimumFrameDurationOnPhone` is missing from `Info.plist`. | Preempted in Plan (Step 3.1) | Include `CADisableMinimumFrameDurationOnPhone: true` in `iosApp/project.yml`. |
| BUG-006 | Preemptive from FunHouse (BUG-032 & BUG-033) | In Kotlin 2.4.21, `embedAndSignAppleFrameworkForXcode` embeds `<project name>.framework` into `Frameworks/`. Setting `isStatic = true` breaks simulator installation (`Failed to iterate on macho slices`), and setting `baseName = "ComposeApp"` breaks `dyld` on case-sensitive iOS filesystems. | Preempted in Plan (Step 1.3 & 3.1) | Use `baseName = "composeApp"` and `isStatic = false`, and `import composeApp` in Swift. |
| BUG-007 | `ToyCollectionAnalytics.kt` | `getFirstInstallEventLiteral("iOS")` and `getMainLoadEventLiteral("iOS")` had no `"iOS"` branch; `getMainLoadEventLiteral` fell back to `"toy_collection_desktop_home_impression_MAC"`. | Documented & Solved in Plan (Step 1.6) | Add `"iOS"` branch mapping to `"toy_collection_mobile_new_installation"` and `"toy_collection_mobile_home_impression"`. |

*(Agents executing this plan: Add new entries above whenever a bug, compiler error, or runtime issue is encountered during implementation!)*
