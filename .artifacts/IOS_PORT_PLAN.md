# iOS Port Plan: Toy Collection / Gepetto Toy Database Manager (Living Document)

> **Document Status**: Living Roadmap & Technical Specification  
> **Target Application**: Toy Collection / Gepetto Toy Database Manager (`~/valdetaro/ToyCollection`)  
> **Workspace**: `~/valdetaro`  
> **Document Location**: `~/valdetaro/ToyCollection/.agents/IOS_PORT_PLAN.md`  
> **Last Updated**: 2026-12-03 (Rev 8 — accuracy fixes after review against `a07e30b`: version bumps are committed, `updateDaemonJvm` for the daemon JDK, concrete Step 3.3 partial-linkage check, code-verification note in Rule 6, TOC link, carousel/popup names, analytics test path, `BUG-028` source. See Section 8.)  
> **Current Phase**: Phase 4 (Simulator & iPhone 16 Verification). Phases 0–3 are done and their gates pass (see the 2026-12-03 Execution Agent changelog entry). All owner decisions (OD-1, OD-2, and OD-3) are answered (Section 4.3).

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
   - 6.2 [Step 1: Gradle Configuration (`../settings.gradle.kts`, `gradle-daemon-jvm.properties`, `libs.versions.toml` & `composeApp/build.gradle.kts`)](#62-step-1-gradle-configuration-settingsgradlekts-gradle-daemon-jvmproperties-libsversionstoml--composeappbuildgradlekts)
   - 6.3 [Step 2: Native SQLite Database on iOS (`IosToyDatabase`)](#63-step-2-native-sqlite-database-on-ios-iostoydatabase)
   - 6.4 [Step 3: Platform Helpers (`PlatformHostHelper`, `SettingsStorage`, `LocaleHelper`, `StoragePermission`)](#64-step-3-platform-helpers-platformhosthelper-settingsstorage-localehelper-storagepermission)
   - 6.5 [Step 4: File System, Image Resolution, & Native Photo Picker (`ImageResolver.ios.kt`, `PlatformSupport.ios.kt`)](#65-step-4-file-system-image-resolution--native-photo-picker-imageresolverioskt-platformsupportioskt)
   - 6.6 [Step 5: Streaming ZIP Backup & Restore on iOS (`BackupArchive.ios.kt`, `BackupFileHelper.ios.kt`)](#66-step-5-streaming-zip-backup--restore-on-ios-backuparchiveioskt-backupfilehelperioskt)
   - 6.7 [Step 6: Full SFTP Synchronization & Services on iOS (`IosSftpService`, `ImportExportServiceIos`, `InfoScreen`)](#67-step-6-full-sftp-synchronization--services-on-ios-iossftpservice-importexportserviceios-infoscreen)
   - 6.8 [Step 7: iOS Entry Point (`../composeApp/src/iosMain/kotlin/Main.kt`)](#68-step-7-ios-entry-point-composeappsrciosmainkotlinmainkt)
   - 6.9 [Step 8: `iosApp` Xcode Project Wrapper (XcodeGen + Citadel SFTP Package)](#69-step-8-iosapp-xcode-project-wrapper-xcodegen--citadel-sftp-package)
   - 6.10 [Step 9: iOS Unit Tests (`../composeApp/src/iosTest`)](#610-step-9-ios-unit-tests-composeappsrciostest)
7. [Phase-by-Phase Execution Plan for Agents](#7-phase-by-phase-execution-plan-for-agents)
8. [Living Document Changelog](#8-living-document-changelog)
9. [Bug, Blocker & Issue Tracker](#9-bug-blocker--issue-tracker)

---

## 0. How to Use This Living Document

Any agent picking up or continuing work on the Toy Collection iOS port **MUST** follow these rules:

1. **Read Workspace & Project Rules First**:
   - Read `~/valdetaro/.agents/AGENTS.md` (workspace-wide standards, STE-100 documentation rules, no LaTeX in user markdown/strings, KMP positional string specifiers `%1$s`, never run plain `./gradlew assemble`).
   - Read `~/valdetaro/ToyCollection/.agents/AGENTS.md` (project rules: Dark mode dialogs must have a border, `GcLog` for logging, `sysBackgroundColor()` / `sysTextColor()` / `sysForegroundColor()` for theming).
   - Read `~/valdetaro/ToyCollection/.docs/HOW_IT_WORKS.md` for the full architectural overview of Toy Collection.
2. **Execute Phases Sequentially**:
   - Follow [Section 7 (Phase-by-Phase Execution Plan)](#7-phase-by-phase-execution-plan-for-agents) in order.
   - Check off (`- [x]`) each step only after its verification gate command passes.
3. **Log Every Change and Every Bug (Living Document Rule)**:
   - After every work session or phase completion, add an entry to [Section 8 (Living Document Changelog)](#8-living-document-changelog) and update the header's **Last Updated** and **Current Phase** fields.
   - Whenever you encounter a compiler error, linker error, runtime crash, cinterop subtlety, or UI bug, **log it immediately** in [Section 9 (Bug, Blocker & Issue Tracker)](#9-bug-blocker--issue-tracker) with a new `BUG-XXX` ID, symptom, root cause, and fix/workaround.
4. **Git Hygiene (CRITICAL)**:
   - **NEVER commit, push, or stage changes** (`git commit`, `git push`, `git add`) unless explicitly ordered by the user. The code owner inspects all unstaged changes directly.
   - Update `../.gitignore` whenever new transient build outputs or local signing configs are introduced (`iosApp/iosApp.xcodeproj/`, `xcuserdata/`, `iosApp/Configuration/Local.xcconfig`).
5. **Testing & Regression Rule**:
   - If an existing test breaks, assume your new change caused it first (Rule 0 and Rule 15).
   - Never place temporary test files in the module root; use a temporary directory or `testfiles/`.
   - Always verify existing targets (`compileKotlinDesktop`, `compileDebugKotlinAndroid`, `compileKotlinWasmJs`, `desktopTest`) after changes to `commonMain` or `../build.gradle.kts`.
6. **Code Snippets Are Specifications, Not Verified Code**:
   - Most Kotlin and Swift code in Section 6 was written during planning and has **not** been compiled. Exceptions (Rev 7): `BackupArchive.ios.kt` (Section 6.6.1) was checked with `kotlinc-native 2.4.21`, and `IosSftpBridgeImpl.swift` with `swiftc -typecheck`. These checks were standalone, not in the Gradle/Xcode build, so they can still fail there. Treat all code as the required behavior. If an API name or signature does not compile, fix it against the real API, keep the behavior, and log the difference in Section 9.
7. **Owner Decisions**:
   - [Section 4.3](#43-open-owner-decisions) records decisions that belong to the code owner (OD-1, OD-2, and OD-3 are all answered). If a new decision of this kind comes up, do not guess: add it to Section 4.3, ask the code owner, then record the answer there and in the changelog.

---

## 1. Executive Summary & Current Architectural State

**Toy Collection** ("Gepetto Toy Database Manager", located at `~/valdetaro/ToyCollection`) is a single-module (`:composeApp`) Kotlin Multiplatform (KMP) application built with **Compose Multiplatform**. It currently targets:
- **Desktop (JVM 21)**: macOS (Apple Silicon & Intel DMG) and Windows (MSI)
- **Android**: Phones and tablets (`applicationId = "com.gepetto.slotcarscollection"`, `namespace = "com.gepetto.toydb"`)
- **Web (WasmJs)**: Browser WebAssembly with `sql.js` and `IndexedDB`

### Key Application Subsystems
1. **Database Layer (`com.gepetto.toydb.database`)**:
   - Custom synchronous abstraction (`ToyDatabase`, `SqlCursor`) with schema version 9 (`PRAGMA user_version = 9`) and atomic `transaction { }` support.
   - 4 tables: `category_settings`, `makers`, `toys` (38 columns), and `app_settings`.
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

### Current Toolchain & Dependencies (Verified 2026-12-03 from `../gradle/libs.versions.toml`)
- **App Version**: `versionName = "3.0.41"`, `versionCode = "241"` (iOS version code will be `241 * 10 + 7 = 2417` via `CommonConfig.iosVersionCode`)
- **Gradle Wrapper**: `9.9.3`
- **Java / JDK**: OpenJDK 21 (JetBrains Runtime 21 via `gradle-daemon-jvm.properties` `toolchainVendor=JETBRAINS`)
- **Kotlin**: `2.4.21`
- **AGP**: `9.5.3` (`compileSdk = 37.2`, `minSdk = 24`, `targetSdk = 37`)
- **JetBrains Compose Multiplatform**: `1.12.2` (AndroidX `ui-tooling` / `ui-tooling-preview`: `1.13.1`)
- **Navigation 3**: `androidx.navigation3:navigation3-runtime:1.2.2`, `org.jetbrains.androidx.navigation3:navigation3-ui:1.2.0`, `lifecycle-viewmodel-navigation3:2.11.0`
- **Material3 Adaptive**: `1.3.0`
- **Coil 3**: `3.6.3` (`coil-compose`; note `gepetto-utils` pulls in `coil-network-ktor3`)
- **Ktor**: `3.6.2` (`ktor-client-core`, `ktor-client-content-negotiation`, `ktor-serialization-kotlinx-json`). The iOS engine `ktor-client-darwin` already comes in transitively: `gepetto-utils` declares it in its own `iosMain` and `createPlatformHttpClient` uses `HttpClient(Darwin)`. FunHouse runs on iOS without declaring it. Toy Collection declares it explicitly only to make the engine visible in its own catalog (Step 1.1).
- **Okio**: `3.18.2` (`FileSystem.SYSTEM` is available out-of-the-box on Kotlin/Native iOS!)
- **KotlinCrypto SHA2**: `0.8.0` (supports iOS targets natively)
- **kotlinx-serialization-json**: `1.13.0`

### Shared Libraries (`GepettoLabs`) Pin Status
All four `club.gepetto` libraries pinned in `ToyCollection/gradle/libs.versions.toml` **already have iOS (`iosArm64`, `iosSimulatorArm64`) artifacts on Maven Central**:
| Library project | Maven coordinate | ToyCollection pin | Has iOS artifacts on Maven Central? |
|---|---|---|---|
| `GepettoLabs/circum` | `club.gepetto:circum` | `2.1.2` | **Yes** |
| `GepettoLabs/gclog` | `club.gepetto:gclog` | `0.1.2` | **Yes** |
| `GepettoLabs/gepetto-utils` | `club.gepetto:gepetto-utils` | `2.1.4` | **Yes** (fixes klib `unique_name` space crash — `BUG-028`) |
| `GepettoLabs/ads-lib` | `club.gepetto:gcadslib` | `0.4.5` | **Yes** (recompiled against `gepetto-utils 2.1.4` — `BUG-028`) |

> [!IMPORTANT]
> **Why `gepetto-utils 2.1.4` and `gcadslib 0.4.5` are mandatory (`BUG-028`, found during FunHouse device testing on 2026-12-02 and fixed in `GepettoLabs` `37ddcfcf6a`; FunHouse's own plan has no tracker entry for it)**:
> - In `gepetto-utils 2.1.3`, `rootProject.name` was `"Gepetto Utils"` (with a space). Kotlin/Native caches klibs downloaded from Maven Central (`~/.gradle`) and resolves dependencies via the space-separated `depends=` list in each klib's `manifest`. Because `"Gepetto Utils:gepetto-utils"` contained a space, cross-library calls from `gcadslib` into `gepetto-utils` turned into partial-linkage stubs and crashed on the iPhone with `IrLinkageError` (`Function 'isDark' can not be called`). `gepetto-utils 2.1.4` (`rootProject.name = "GepettoUtils"`) and `gcadslib 0.4.5` fix this, and are **already committed** in `ToyCollection/gradle/libs.versions.toml` (`a07e30b`) — **do not revert them**.
> - Note: the published `.module` files for `gepetto-utils 2.1.4` and `gcadslib 0.4.5` on Maven Central **still** declare `circum 2.1.1` and `gclog 0.1.1` internally. Because `ToyCollection/composeApp/build.gradle.kts` directly declares all four libraries in `commonMain.dependencies` (`libs.circum` `2.1.2`, `libs.gepetto.utils` `2.1.4`, `libs.gepetto.gclog` `0.1.2`, `libs.gepetto.adslib` `0.4.5`), Gradle automatically upgrades those transitive references to `2.1.2` and `0.1.2` (keep all four declared directly!).

---

## 2. Prerequisites & Development Tools Setup

### 2.1 Hardware & macOS Environment
- **Machine**: macOS on Apple Silicon (or Intel Mac).
- **JDK 21 (matching host CPU architecture — CRITICAL for `cinterop` and Rosetta avoidance)**: Required for all Gradle builds. Both the Gradle **daemon** (`../gradle/gradle-daemon-jvm.properties`, which must specify `toolchainVendor=JETBRAINS` — `BUG-029`) and the Xcode **launcher** (`JAVA_HOME` in `preBuildScripts`, `BUG-017`) must use a JDK matching the Mac's native architecture (`arm64` on Apple Silicon). Unlike FunHouse (which has no `cinterop` blocks), Toy Collection compiles `sqlite3.def` via Kotlin/Native `cinterop`, which loads `libkotlinxcinteropjvmcallbacks.dylib` (`arm64` on Apple Silicon) via JNI; an `x86_64` Rosetta JVM (such as `/Library/Java/JavaVirtualMachines/zulu-21.jdk`) either runs the whole build slowly under Rosetta or crashes `cinterop` with `UnsatisfiedLinkError: incompatible architecture (have 'arm64', need 'x86_64')`. See Sections 2.3, 6.2.0, and 6.9.1.
- **Xcode**: Installed at `/Applications/Xcode.app` (Xcode 27.2, iOS 26.5 Simulator runtime with iPhone 17, 17 Pro, 17 Pro Max, iPad simulators).
- **XcodeGen**: Installed via Homebrew (`brew install xcodegen`, verified v2.49.0 installed during FunHouse port). Used to generate `../iosApp/iosApp.xcodeproj` cleanly from `iosApp/project.yml` without hand-editing `project.pbxproj` (FunHouse BUG-018).
- **No CocoaPods Needed**: Compose Multiplatform embeds the Kotlin framework directly via `:composeApp:embedAndSignAppleFrameworkForXcode`.

### 2.2 First-Time Setup Verification Commands
Run these on any new Mac before building:
```bash
sudo xcode-select -s /Applications/Xcode.app/Contents/Developer
sudo xcodebuild -license accept
xcodebuild -version
# Verify a native-architecture (arm64 on Apple Silicon, x86_64 on Intel) JDK 21 exists (macOS JDK paths are depth 5-6)
find "$HOME/.gradle/jdks" /Library/Java/JavaVirtualMachines -maxdepth 6 -name java -type f 2>/dev/null
which xcodegen || brew install xcodegen
# Which JDK the terminal Gradle launcher uses (Section 2.3)
echo "$JAVA_HOME"; "$JAVA_HOME/bin/java" -version 2>&1 | head -1; file "$JAVA_HOME/bin/java"
```

### 2.3 JDKs on the Code Owner's Mac (checked 2026-12-03)
- **Gradle Daemon Toolchain (`../gradle/gradle-daemon-jvm.properties` — `BUG-029`)**: Currently pins only `toolchainVersion=21` without `toolchainVendor`. As discovered in FunHouse (`a15f15f`, 2026-12-02), with "any vendor" Gradle can pick `/Library/Java/JavaVirtualMachines/zulu-21.jdk` (`x86_64` Rosetta, ignoring `JAVA_HOME`), running builds under Rosetta and downloading a duplicate `x86_64` Kotlin/Native compiler. Step 1.0 updates `../gradle/gradle-daemon-jvm.properties` to `toolchainVendor=JETBRAINS` (`toolchainVersion=21`) and adds `foojay-resolver-convention` to `settings.gradle.kts` (matching FunHouse), so Gradle always uses the native `arm64` JetBrains Runtime 21 (`jetbrains_s_r_o_-21-aarch64`) and shares the same daemon as FunHouse.
- **Terminal** (`./gradlew` in Sections 3 and 7): the shell sets `JAVA_HOME` to Android Studio's bundled JBR (`/Applications/Android Studio.app/Contents/jbr/Contents/Home`, **JDK 25, arm64**). The owner builds Desktop, Android and Web with it every day; Gradle's daemon JVM toolchain hands the build to the `arm64` JetBrains JDK 21 daemon, so `cinterop` (`BUG-017`) works cleanly. Do not change the owner's `JAVA_HOME`.
- **`/usr/libexec/java_home -v 21`** returns `zulu-21.jdk` (**JDK 21, x86_64**), and **`/usr/libexec/java_home -a arm64 -v 21`** returns `zulu-25.jdk` (**JDK 25, arm64**, because macOS `java_home -v 21` matches `21+` when no `arm64` JDK 21 is in `/Library/Java/JavaVirtualMachines` — `BUG-025`). Do **not** trust `java_home -v 21` without also checking `'version "21\.'`.
- **arm64 JDK 21 installations in `~/.gradle/jdks/`**: `~/.gradle/jdks/jetbrains_s_r_o_-21-aarch64-os_x.2/jbrsdk_jcef-21.0.10-osx-aarch64-b1163.105/Contents/Home` and `~/.gradle/jdks/eclipse_adoptium-21-aarch64-os_x.2/jdk-21.0.7+6/Contents/Home`. The Xcode pre-build script (`pick_jdk21`, Section 6.9.1) uses `find` (avoiding `zsh` `no matches found` glob failures), checks both CPU architecture (`uname -m`) and `'version "21\.'`, and prefers `jetbrains_s_r_o_-21` first so terminal and Xcode builds use the exact same `arm64` JDK 21.

---

## 3. Testing Strategy: Simulator and iPhone 16

Most development and verification is performed on the **iOS Simulator** (fast, zero signing required, covers iPhone and iPad layouts). Physical device verification is performed on the code owner's **iPhone 16** at the end of Phase 4 and before TestFlight distribution.

### 3.1 Building and Running on the iOS Simulator
1. **Compile and Link Simulator Framework via Gradle**:
   ```bash
   cd ~/valdetaro/ToyCollection
   ./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64
   ```
   > [!NOTE]
   > **First-link Kotlin/Native cache duration (FunHouse `a15f15f`)**: The first framework link on a machine (or the first link for `iosArm64` vs `iosSimulatorArm64`, or after upgrading a KMP dependency) compiles Kotlin/Native library caches and **can run for 10–20 minutes without printing anything**. Agents must set generous command timeouts and never kill `:composeApp:linkDebugFrameworkIos*` or `xcodebuild` prematurely!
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
1. **Signing Setup (`../iosApp/Configuration/Local.xcconfig`)**:
   - The FunHouse port already has this file with the owner's Team ID and nothing else. Copy it (it is ignored by git in both projects):
     ```bash
     cp ~/valdetaro/FunHouse/iosApp/Configuration/Local.xcconfig ~/valdetaro/ToyCollection/iosApp/Configuration/Local.xcconfig
     ```
     If it is missing, create it with:
     ```
     // Local signing settings. Not committed (see .gitignore).
     DEVELOPMENT_TEAM = <your 10-char Apple Team ID>
     ```
   - If using a free Apple ID Personal Team and `com.gepetto.slotcarscollection` conflicts with an existing App ID reservation, add `TOYDB_BUNDLE_ID = com.gepetto.slotcarscollection.dev` to `Local.xcconfig` during local device testing.
2. **Prepare the iPhone (once)**:
   - Connect the iPhone 16 with a USB cable (or use the same Wi-Fi after the first pairing), unlock it, and tap **Trust** when it asks to trust this Mac.
   - Turn on **Settings -> Privacy & Security -> Developer Mode** on the iPhone, then restart it when it asks. The option shows only after Xcode has seen the device once.
   - Check connected devices:
     ```bash
     xcrun devicectl list devices
     ```
   - With a free Personal Team only: after the first install, open **Settings -> General -> VPN & Device Management** on the iPhone and trust the developer certificate.
3. **Build, Install, and Launch on iPhone 16 (`./run-on-device.sh`)**:
   - Preferred one-command workflow (modeled on `FunHouse/run-on-device.sh`, Section 6.9.8 — auto-detects the first connected physical iPhone UDID, re-runs `xcodegen` when `project.yml` changed, builds with `-allowProvisioningUpdates -allowProvisioningDeviceRegistration`, streams `[MM:SS]` progress while logging to `../iosApp/build/device-build.log`, installs, and launches):
     ```bash
     cd ~/valdetaro/ToyCollection
     ./run-on-device.sh
     ```
   - Equivalent manual commands (using UDID `<Device UDID>` from `xcrun devicectl list devices`):
     ```bash
     cd ~/valdetaro/ToyCollection/iosApp
     xcodegen
     xcodebuild -project iosApp.xcodeproj -scheme iosApp \
                -destination "id=<Device UDID>" \
                -configuration Debug -derivedDataPath build/dd \
                -allowProvisioningUpdates -allowProvisioningDeviceRegistration build
     xcrun devicectl device install app --device <Device UDID> \
                build/dd/Build/Products/Debug-iphoneos/iosApp.app
     xcrun devicectl device process launch --device <Device UDID> com.gepetto.slotcarscollection
     ```

---

## 4. Apple Developer Account & App Store Approval Process

### 4.1 Bundle Identifier & Versioning
- **Bundle Identifier**: `com.gepetto.slotcarscollection` (matches Android `applicationId` in `../composeApp/build.gradle.kts`).
- **Display Name (`CFBundleDisplayName`)**: **`Toy Collection`** (owner decision OD-1, Section 4.3). Android uses `app_name` = `Gepetto Toy Database Manager`, which is too long for the iPhone home screen.
- **Marketing Version (`CFBundleShortVersionString`)**: `3.0.41` (synced from `libs.versions.toml` `versionName`).
- **Build Version (`CFBundleVersion`)**: `2417` (`versionCode * 10 + 7 = CommonConfig.iosVersionCode`).
- **Version Sync (manual)**: `MARKETING_VERSION` and `CURRENT_PROJECT_VERSION` are hard-coded in `../iosApp/project.yml` (same as FunHouse). Every time `versionName` or `versionCode` changes in `gradle/libs.versions.toml`, update both values in `project.yml` (`CURRENT_PROJECT_VERSION = versionCode * 10 + 7`). App Store Connect rejects an upload whose build number is not higher than the last one.
- **Minimum iOS Version**: **17.0** (not 16.0 as in FunHouse). Citadel 0.12.1 (the SFTP package, Section 6.7.2) declares `.iOS(.v17)` in its `Package.swift`; with a 16.0 deployment target, Swift Package Manager cannot use it. The code owner's iPhone 16 runs iOS 18 or later.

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
     - Disk space APIs (if checking available space before restore) -> `NSPrivacyAccessedAPICategoryDiskSpace`, reason `E174.1`. Add this entry only if the code calls a disk-space API (for example `NSURLVolumeAvailableCapacityKey`).
6. **App Transport Security (ATS)**:
   - The default `base_url` is `https://gepetto.club/database/`. Users can also enter any custom **Web Server URL** in Settings -> Server Sync (or restore one from a Desktop/Android backup via `BackupRestoreService.isPortableSettingKey`, such as `http://valdetaro.com/database/` or a local HTTP server).
   - Per owner decision **OD-3 = (C)** (Section 4.3), allow `http://` for everything via `NSAppTransportSecurity` -> `NSAllowsArbitraryLoads: true` (Section 6.9.1).
   - **CRITICAL Apple ATS rule (do NOT combine with `NSAllowsLocalNetworking`)**: On iOS 10 and later, if `NSAllowsLocalNetworking` (or `NSAllowsArbitraryLoadsInWebContent` / `NSAllowsArbitraryLoadsForMedia`) is present anywhere inside `NSAppTransportSecurity`, **iOS silently ignores `NSAllowsArbitraryLoads: true` and blocks all remote `http://` URLs (`NSURLErrorDomain -1022`)**! Keep **only** `NSAllowsArbitraryLoads: true` under `NSAppTransportSecurity`. Note: during App Store submission (Step 6.4), App Store Connect / App Review asks for a brief justification for `NSAllowsArbitraryLoads` (for example: *"Users configure their own self-hosted HTTP or LAN web servers in Settings to sync and load catalog photos."*).
7. **Privacy Policy and Terms**:
   - `composeResources/files/<lang>_privacypolicy.md` (6 languages) mention only the Google Play platform and Android applications. Before App Store submission (Phase 6), update all 6 languages to cover the App Store and iOS (ASD-STE100, no LaTeX). The same text must be on the Privacy Policy URL given to App Store Connect.
8. **Data Storage and iCloud Backup**: Decided in OD-2 (Section 4.3): data lives in `Library/Application Support/`, and the `data/` photo folder is excluded from iCloud backup, as Apple's iOS Data Storage Guidelines require for content that can be downloaded again.

### 4.3 Open Owner Decisions
These decisions belong to the code owner. Do not choose for the owner. Ask before Phase 3 starts and record the answer here.

| ID | Question | Options | Planning default (used until answered) |
|---|---|---|---|
| OD-1 | Which name shows under the app icon on the iPhone home screen (`CFBundleDisplayName`)? | `Toy Collection`, `Toy Database`, `Gepetto Toys`, or another short name (about 12 characters show without cutting). The full name can still be the App Store name. | `Toy Collection` |
| OD-2 | Where does iOS store `toydb.db` and the `data/` photo folder? | **(A)** `Documents/` (plan default): iCloud device backup includes about 1.5 GB of photos. Most photos can be downloaded again from `base_url`, and Apple's iOS Data Storage Guidelines say that data that can be downloaded again must not be in iCloud backup. This is a known App Store review rejection reason. **(B)** `Library/Application Support/` with the `data/` folder marked `NSURLIsExcludedFromBackupKey = true`: no review risk, but photos the user added on the device are lost on a device restore unless the user made an in-app Backup (`.zip`) or SFTP upload. `toydb.db` stays in iCloud backup in both options. | **Decided: (B).** See the answers below. |
| OD-3 | Can the iOS app use a Web Server URL (`base_url`) that is a public `http://` address (for example `http://valdetaro.com/database/`)? iOS blocks these by default (App Transport Security, Section 4.2 item 6). | **(A)** No: allow `http://` only on the local network (`NSAllowsLocalNetworking`); the help text tells iOS users to use `https://`. **(B)** Allow only the owner's own domains with an `NSExceptionDomains` entry in `project.yml` (owner names the domains). **(C)** Allow all `http://` traffic (`NSAllowsArbitraryLoads: true`); App Review asks for a reason. | **Decided: (C).** Allow `http://` for everything (`NSAllowsArbitraryLoads: true`, without `NSAllowsLocalNetworking`). |

> [!NOTE]
> **Answers**:
> - **OD-1** = **`Toy Collection`** (decided by the code owner, 2026-11-30).
> - **OD-2** = **(B) `Library/Application Support/`** with the `data/` folder excluded from iCloud backup (decided by the code owner, 2026-11-30). Sections 5.2, 6.5.1 and 6.8 already use this layout:
>   - `<Application Support>/toydb.db` — included in iCloud device backup (small; holds the catalog and settings).
>   - `<Application Support>/data/` — photos and generated `.html` pages; `NSURLIsExcludedFromBackupKey = true` is set on every launch (the flag can be lost when the folder is recreated, so set it each time).
>   - Users protect photos that they added on the device with the in-app **Back Up Collection** (`.zip`) or **SFTP Upload**. The existing `<lang>_backup_restore.md` help already tells users to keep the backup file in a safe place; no help change is required.
> - **OD-3** = **(C) Allow `http://` for everything** (`NSAllowsArbitraryLoads: true` in `../iosApp/project.yml` `NSAppTransportSecurity`, decided by the code owner, 2026-11-30). Do **not** include `NSAllowsLocalNetworking` alongside `NSAllowsArbitraryLoads` (Section 4.2 item 6).

---

## 5. Architectural Dependency Graph & Feature Matrix

### 5.1 Lessons Learned from FunHouse Applied Directly to Toy Collection
Every pitfall discovered during the FunHouse iOS port is preemptively solved in this plan:
1. **No `iosX64` target (FunHouse BUG-011)**: Compose 1.12.2 and Lifecycle 2.11.x do not publish `iosX64` artifacts. Declare **only** `iosArm64()` and `iosSimulatorArm64()`.
2. **Dynamic Framework named `composeApp` (FunHouse BUG-032 & BUG-033)**: In Kotlin 2.4.21, `embedAndSignAppleFrameworkForXcode` copies `<GradleProjectName>.framework` into `iosApp.app/Frameworks/`. If `isStatic = true`, the simulator refuses to install the app (`Failed to iterate on macho slices`). If `baseName` differs in case from `"composeApp"`, `dyld` crashes on launch on case-sensitive iOS filesystems. Therefore, `baseName = "composeApp"` and `isStatic = false` are mandatory.
3. **`CADisableMinimumFrameDurationOnPhone: true` (FunHouse BUG-026)**: Included in `../iosApp/project.yml` `info.properties` from day one.
4. **Native-Architecture JDK 21 in Xcode Pre-Build Script (`BUG-017`)**: Xcode does not load `~/.zshrc`, so it does not get the terminal's `JAVA_HOME` and uses whatever `java` it finds first; furthermore, `/usr/libexec/java_home -v 21` can return an `x86_64` Rosetta JDK on Apple Silicon, crashing Kotlin/Native `cinterop` JNI (`libkotlinxcinteropjvmcallbacks.dylib`). The XcodeGen `preBuildScripts` explicitly selects a JDK 21 matching `uname -m` (Section 6.9.1).
5. **Remove `androidx.compose.ui:ui-tooling-preview` from `commonMain` (Web Port ISSUE-07)**: Already done. In `ToyCollection/composeApp/build.gradle.kts`, `libs.androidx.ui.tooling.preview` is in `androidMain.dependencies` (about line 186), and `commonMain` uses `libs.jetbrains.compose.ui.tooling.preview`, which has iOS artifacts.
6. **Use the default source set hierarchy (FunHouse)**: FunHouse does not create `iosMain` by hand. Kotlin 2.4 applies the default hierarchy template, which creates `iosMain` automatically. `val iosMain by creating { dependsOn(commonMain) }` fails with "source set already exists".
7. **`SwiftUI` can create the view controller more than once (FunHouse BUG-009)**: One-time setup in `MainViewController()` (logging, database) must be guarded so it runs only once (Section 6.8).
8. **`iosSimulatorArm64Test` runs `commonTest` (FunHouse BUG-030)**: Adding iOS targets makes the 3 existing `commonTest` classes (`HtmlSyncServiceHashTest`, `LanguageModelTest`, `JsonDateParserTest`) run in the simulator. They must not read files by relative path or use JVM-only APIs. Check them in Step 2.6.
9. **Keep the iOS compile green from Phase 1 (Rev 5)**: FunHouse found most iOS problems only when it first compiled iOS. Step 1.3a creates placeholder `actual` declarations so `:composeApp:compileKotlinIosSimulatorArm64` passes before any real iOS code exists; every later step must keep it passing.
10. **Library klib `unique_name` spaces & `-Xpartial-linkage-loglevel=ERROR` (`GepettoLabs` `37ddcfcf6a`, `BUG-028`)**: Kotlin/Native caches klibs from Maven Central (`~/.gradle`) and parses their `depends=` manifest list by spaces. `gepetto-utils 2.1.3` had `rootProject.name = "Gepetto Utils"`, turning calls from `gcadslib` into `gepetto-utils` into `IrLinkageError` runtime crash stubs on the iPhone. Use `gepetto-utils 2.1.4` (`GepettoUtils`) and `gcadslib 0.4.5`, and check framework linking with `-Xpartial-linkage-loglevel=ERROR` (Section 6.2.2 / Step 3.3).
11. **`toolchainVendor=JETBRAINS` in `../gradle/gradle-daemon-jvm.properties` (FunHouse `a15f15f`, `BUG-029`)**: Without a vendor constraint, Gradle can pick an installed Intel (`x86_64`) JDK 21 on Apple Silicon (ignoring `JAVA_HOME`), running builds slowly under Rosetta and risking `cinterop` JNI mismatches. Pin `toolchainVendor=JETBRAINS` in `../gradle/gradle-daemon-jvm.properties` and `foojay-resolver-convention` in `settings.gradle.kts` (Section 6.2.0).
12. **No AdMob in Toy Collection & never `export(libs.gepetto.adslib)` (FunHouse `21646b4` / Section 6.7.5.1)**: `gcadslib 0.4.5` added `IosAdsBridge` for AdMob banners/native ads in FunHouse (Phase 5B). Toy Collection displays **no ads**, so do **not** add `GoogleMobileAds`, `GoogleUserMessagingPlatform`, `GADApplicationIdentifier`, `NSUserTrackingUsageDescription`, `SKAdNetworkItems`, or `AdsBridge.swift`. And when Phase 5A (Firebase Analytics) is later wired, **never** add `export(libs.gepetto.adslib)` to `../composeApp/build.gradle.kts` (it fails `linkDebugFrameworkIos*` with `Undefined symbols` on `Context`-taking functions); expose a small Kotlin registration function in `composeApp/src/iosMain/kotlin/` instead.

### 5.2 iOS Feature Matrix & Parity with Android / Desktop

| Feature / Subsystem | Android | Desktop | Web (`wasmJs`) | iOS (`iosArm64` / `iosSimulatorArm64`) | Implementation Approach on iOS |
|---|---|---|---|---|---|
| **SQLite Database (`toydb.db`)** | `SQLiteDatabase` | `sqlite-jdbc` | `sql.js` + IndexedDB | **Supported** | Direct Kotlin/Native `cinterop` with system `sqlite3` (`platform.sqlite3.*` / `-lsqlite3`) in `IosDatabase.ios.kt`. Zero third-party SQLite driver dependency needed! |
| **Initial DB Unpack (`default_toydb.db`)** | `Res.readBytes` -> `getDatabasePath` | `Res.readBytes` -> `AppSupport` | `Res.readBytes` -> `sql.js` | **Supported** | Unpack `Res.readBytes("files/default_toydb.db")` to `<Application Support>/toydb.db` on initial install, run `checkUpgrade`, clear `toys` & sync markers. |
| **Web HTTP Sync (`HtmlSyncService`)** | Ktor `OkHttp` | Ktor `OkHttp` | Ktor `Js` | **Supported** | Ktor `Darwin` engine via `createPlatformHttpClient` in `gepetto-utils`. |
| **On-Demand Image Hydration (`SyncImage`)** | Local cache + HTTP | Local cache + HTTP | Direct HTTP URL | **Supported** | Stores downloaded photos in `<Application Support>/data/` (excluded from iCloud backup, OD-2) via `okio.FileSystem.SYSTEM`. |
| **Add / Pick Photo (`rememberImagePicker`)** | `PickVisualMedia` | `java.awt.FileDialog` | Hidden | **Supported** | Native `PHPickerViewController` (PhotosUI) requests a **JPEG** representation (`public.jpeg`, so iOS converts HEIC photos), writes it to `NSTemporaryDirectory()/picker/<name>.jpg`, and invokes `onImagePicked(path)`. `ToyForm` / `MakerDetailScreen` then copy it into `data/`. |
| **Rename Secondary Images (`ImageRenameDialog`)** | Supported | Supported | Hidden | **Supported** | Works out-of-the-box via `okio.FileSystem.SYSTEM.atomicMove`! |
| **Placeholder Numbers (`textAsBitmap`)** | Android `Canvas` | Skia `Canvas` | HTML `Canvas` -> Skia | **Supported (Fix in Plan)** | Note: `gepetto-utils 2.1.4` still has a 1x1 stub for `textAsBitmap` on iOS (`Actuals.ios.kt:48`). We provide a Skia helper (`renderTextBitmap`) in `ToyCollection` using `org.jetbrains.skia.Canvas` (identical to Desktop) so toy ref numbers render on cards without photos! |
| **Backup & Restore (`.zip` streaming)** | MediaStore `Downloads/` | Swing `JFileChooser` | Hidden | **Supported** | Streaming ZIP read/write with `okio` + `platform.zlib.*` (raw DEFLATE `-MAX_WBITS`, `crc32`), design fixed in Section 6.6.1, and `UIDocumentPickerViewController` so users can save/restore `.zip` backups to/from iCloud Drive, On My iPhone, or AirDrop. Must read `.zip` files written by Android/Desktop `ZipOutputStream`. |
| **Reset Database (`DangerZoneCard`)** | Supported | Supported | Hidden | **Supported** | Works out-of-the-box via `DatabaseResetService` (`commonMain`). |
| **Create Website Pages (`exportHtml`)** | Supported | Supported | Hidden | **Supported** | Writes `.html` catalog pages to `<Application Support>/data/` via `okio.FileSystem.SYSTEM`. |
| **SFTP Server Sync (`SftpService`)** | `sshj` + BouncyCastle | `sshj` | Hidden (`isSupported = false`) | **Supported (`isSupported = true`)** | Native iOS SFTP via `IosSftpService` (Kotlin) bridged to Swift `Citadel` (`SwiftNIO` + Apple `CryptoKit`) in `iosApp`: password auth, interactive host-key fingerprint verification (MD5 colon-hex, same format as `sshj` on Android/Desktop), differential upload/download plans, batch file transfers with progress and `idleTimerDisabled`, and file modification times kept on both sides (same as `sshj` `put`/`get`). |
| **Data Directory Picker (`DataDirectorySettings`)** | Hidden (fixed `filesDir/data`) | Visible | Hidden | **Hidden (fixed `Application Support/data`)** | Like Android, iOS uses a fixed sandbox path `<Application Support>/data` (OD-2). `isDesktopPlatform()` is `false`. |
| **In-App Language Switcher (`LocaleHelper`)** | `LocaleList` | `Locale.setDefault` | Read-only | **Supported** | Reads `NSLocale.preferredLanguages` and updates `NSUserDefaults.standardUserDefaults.setObject(listOf(code), forKey = "AppleLanguages")` so Compose `stringResource` switches language live when `key(languageChoice)` recomposes! |

### 5.3 Intentional iOS Differences from Android (Not Bugs)
The iOS code in this plan does some things differently from `AndroidSftpService.kt`, `BackupFileHelper.android.kt` and `AppMainActivity.kt` on purpose. Reviewers must not "fix" these back to the Android behavior:

| Area | Android / Desktop | iOS (this plan) | Why |
|---|---|---|---|
| SFTP download import | `importCategorySettings`/`importMakers`/`importToys` run one by one, without `CollectionWriteLock` | One `db.transaction { }` inside `CollectionWriteLock.mutex.withLock` | No race with Restore/Reset/Web sync; ~1,600 inserts in one transaction (BUG-019). The import functions do not open their own transactions or take the lock, so nothing nests. |
| SFTP download cache | Coil caches are not cleared | Coil memory and disk caches are cleared after files download | Updated photos show at once (BUG-019). |
| SFTP transfers | JSON and photos in separate `sftp.put` loops on one connection | One `uploadFiles`/`downloadFiles` bridge call per list; progress counts only files that are transferred | Each bridge call is one Citadel session. |
| SFTP modification times | `sshj` keeps them (`preserveAttributes`) | Set explicitly after each transfer | Same result as `sshj` (BUG-010). |
| `data_path` | Set only when empty | Set on every launch | iOS container path can change (BUG-003). |
| Backup save | Destination first, then `write` | `write` to a temporary file first, then the iOS export sheet | iOS can export only an existing file (Section 6.6.2). |
| Picked photo | Copied with its original name | Saved as `picked_<timestamp>.<png/jpg/gif>`, HEIC converted to JPEG | BUG-009 & BUG-018. |
| Analytics `"iOS"` | Android -> `toy_collection_mobile_*` | iOS -> the same `toy_collection_mobile_*` events | The event bundle already has `os = "iOS"`, so the platforms stay separable (BUG-007). |

---

## 6. Detailed Technical Specification

### 6.1 Step 0: Shared Libraries (`GepettoLabs`) Status & Transitive Resolution

As verified in Section 1, `ToyCollection/gradle/libs.versions.toml` (committed in `a07e30b`) already pins:
- `gepettoUtilsVersion = "2.1.4"` (mandatory `rootProject.name = "GepettoUtils"` fix for `IrLinkageError` — `BUG-028`)
- `circumVersion = "2.1.2"`
- `gcLogVersion = "0.1.2"`
- `gepettoAdsLib = "0.4.5"` (recompiled against `gepetto-utils 2.1.4` — `BUG-028`; note its `IosAdsBridge` is for AdMob ads in FunHouse, whereas Toy Collection has **no ads** and only uses `AnalyticsTracker` / `Bundle`)
- `uiToolingPreview = "1.13.1"` and `uiToolingVersion = "1.13.1"`

And `ToyCollection/composeApp/build.gradle.kts` already declares all four `club.gepetto` libraries in `commonMain.dependencies` (keep all four declared directly because the `.module` metadata of `2.1.4` and `0.4.5` still specifies `circum 2.1.1` and `gclog 0.1.1`).

> [!NOTE]
> **Discovery during audit (`textAsBitmap` on iOS — BUG-001)**:
> In `ExplorerScreen.kt:287` and `MakerDirectoryScreen.kt:218`, Toy Collection calls `club.gepetto.composeutils.textAsBitmap(text = ..., textColor = textColor.toArgb())` to generate a fallback image showing the toy's reference number (e.g., `"101"`) or manufacturer name when a toy/maker has no photo.
> In `GepettoLabs/gepetto-utils/gepetto-utils/src/iosMain/kotlin/club/gepetto/composeutils/Actuals.ios.kt:48` (checked in `2.1.4`), `textAsBitmap` is still a 1x1 blank stub:
> ```kotlin
> actual fun textAsBitmap(text: String, textSize: Float, textColor: Int): PlatformBitmap {
>     return PlatformBitmap(ImageBitmap(1, 1))
> }
> ```
> Because Compose Multiplatform on iOS uses **Skiko / Skia** (the exact same `org.jetbrains.skia.*` API used in `TextAsBitmap.desktop.kt`), we can either:
> - **Option A (Immediate, zero library republish needed — CHOSEN)**: In `ToyCollection`, add `expect fun renderTextBitmap(text: String, textSize: Float = 120f, textColor: Int = 0xFF000000.toInt()): PlatformBitmap` in `commonMain/.../utils/PlatformSupport.kt` where Android/Desktop/Web delegate to `club.gepetto.composeutils.textAsBitmap(text, textSize, textColor)` and `iosMain` renders the text with `org.jetbrains.skia.Bitmap` / `Canvas` / `Font` (the exact code from `GepettoLabs/gepetto-utils/gepetto-utils/src/desktopMain/kotlin/club/gepetto/composeutils/TextAsBitmap.desktop.kt`). **The defaults must be `120f` and `0xFF000000` — the same as the library's `expect fun textAsBitmap`.** Both call sites pass no `textSize`, so any other default changes the badge size on Android, Desktop and Web.
> - **Option B (Optional future library cleanup in `GepettoLabs/gepetto-utils`, Step 0.3)**: Also replace the 1x1 stub in `GepettoLabs/gepetto-utils/.../Actuals.ios.kt` with the Skia implementation when next publishing `gepetto-utils 2.1.5+`.
> Implementing **Option A** in `ToyCollection` guarantees that toy reference numbers and maker names render immediately on iOS cards without waiting for a Maven Central publish!

---

### 6.2 Step 1: Gradle Configuration (`../settings.gradle.kts`, `gradle-daemon-jvm.properties`, `libs.versions.toml` & `composeApp/build.gradle.kts`)

#### 6.2.0 Pin Native JetBrains JDK 21 for the Gradle Daemon (`BUG-029`, from FunHouse `a15f15f`)
1. In `ToyCollection/settings.gradle.kts`, add the foojay toolchain resolver plugin between `pluginManagement { ... }` and `dependencyResolutionManagement { ... }` (identical to `FunHouse/settings.gradle.kts`):
   ```kotlin
   plugins {
       id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
   }
   ```
2. Regenerate `ToyCollection/gradle/gradle-daemon-jvm.properties` with:
   ```bash
   cd ~/valdetaro/ToyCollection
   ./gradlew updateDaemonJvm --jvm-version=21 --jvm-vendor=jetbrains
   ```
   Do not edit the file by hand. Expected result: the file contains `toolchainVendor=JETBRAINS` and `toolchainVersion=21`. Gradle may also write `toolchainUrl.*` lines; keep whatever it writes (FunHouse's file has none, which is also valid). Gradle then never selects an Intel `x86_64` JDK under Rosetta on Apple Silicon.
   Gate: `./gradlew :composeApp:compileKotlinDesktop` passes, and `./gradlew --status` shows a daemon that runs on a JetBrains JDK 21.

#### 6.2.1 Modify `ToyCollection/gradle/libs.versions.toml`
**Keep the committed versions** in `ToyCollection/gradle/libs.versions.toml` (`gepettoUtilsVersion = "2.1.4"`, `gepettoAdsLib = "0.4.5"`, `uiToolingPreview = "1.13.1"`, `uiToolingVersion = "1.13.1"`), and add `ktor-client-darwin` under `[libraries]` (using the existing `ktorClientCore = "3.6.2"` version ref). It is already a transitive dependency through `gepetto-utils` (Section 1); the explicit entry only keeps its version aligned with `ktor-client-core`:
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
2. **Add iOS Targets (`iosArm64`, `iosSimulatorArm64`), the SQLite cinterop, and the Dynamic Framework** (this is the **only** iOS target block; Section 6.3.1 refers to it):
   Inside `kotlin { ... }`, after `wasmJs { ... }`:
   ```kotlin
    // iosX64 is not supported by Compose 1.12.x / Lifecycle 2.11.x (FunHouse BUG-011).
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        // System SQLite bindings (Section 6.3.1). The .def file's linkerOpts (-lsqlite3) apply to every
        // binary that uses the cinterop, including the iosSimulatorArm64Test executable.
        iosTarget.compilations.getByName("main") {
            cinterops {
                val sqlite3 by creating {
                    defFile(project.file("src/nativeInterop/cinterop/sqlite3.def"))
                }
            }
        }
        iosTarget.binaries.framework {
            // Must equal the Gradle project name ("composeApp"): Kotlin 2.4 embedAndSignAppleFrameworkForXcode
            // copies the framework into the app as "<project name>.framework", and iOS is case-sensitive (FunHouse BUG-033).
            baseName = "composeApp"
            // Must be dynamic (false): a static framework in Frameworks/ fails simulator install (FunHouse BUG-032).
            isStatic = false
            // No export(...): Swift only uses MainViewController(), registerIosSftpBridge() and IosSftpBridge,
            // which are declared in this module (FunHouse BUG-015; never export libs.gepetto.adslib!).
        }
    }
   ```
   `platform.zlib` is a built-in Kotlin/Native platform library and links `libz` by itself. No extra `linkerOpts` are needed. If the test executable fails to link with `Undefined symbols: _sqlite3_*`, add `iosTarget.binaries.all { linkerOpts("-lsqlite3") }` and log it in Section 9. In Step 3.3, add `freeCompilerArgs += "-Xpartial-linkage-loglevel=ERROR"` inside `iosTarget.binaries.framework { ... }` so any unresolved cross-klib stub (`BUG-028`) fails at link time instead of crashing at runtime. Keep the flag if both frameworks link (see Step 3.3 for the pass/fail rule).
3. **Add `iosMain` Source Set Dependencies**:
   Kotlin 2.4 applies the default hierarchy template, which creates `iosMain` (shared by `iosArm64Main` and `iosSimulatorArm64Main`) and `iosTest` lazily. Use the `iosMain` accessor, as FunHouse does: `sourceSets.getByName("iosMain")` fails with "KotlinSourceSet with name 'iosMain' not found" (BUG-033). **Do not** use `by creating` or `dependsOn` (it fails with "source set already exists", and a manual `dependsOn` turns off the default template). Inside `sourceSets { ... }`, after `wasmJsMain`, use the same style as the rest of the file:
   ```kotlin
        // Accessor, not getByName: the default hierarchy template creates iosMain lazily (BUG-033).
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
   ```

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
The cinterop is registered in the single iOS target block in Section 6.2.2 item 2. Do not add a second `listOf(iosArm64(), iosSimulatorArm64())` block.

#### 6.3.2 Create `../composeApp/src/iosMain/kotlin/com/gepetto/toydb/database/IosDatabase.ios.kt`
Implement `ToyDatabase` and `SqlCursor` using `com.gepetto.toydb.sqlite3.*` **plus `cnames.structs.sqlite3` and `cnames.structs.sqlite3_stmt`** (`BUG-015`: in `<sqlite3.h>`, `sqlite3` and `sqlite3_stmt` are incomplete/opaque C structs, which Kotlin/Native `cinterop` places in `cnames.structs.*` rather than `com.gepetto.toydb.sqlite3`):
- **Thread Safety**: `HtmlSyncService` and `BackupRestoreService` run on `ioDispatcher` (`Dispatchers.Default` worker threads on iOS) while UI reads run on the main thread. Open the database with `SQLITE_OPEN_READWRITE or SQLITE_OPEN_CREATE or SQLITE_OPEN_FULLMUTEX` (serialized mode) AND guard operations with a reentrant lock or synchronize access so concurrent queries and transactions never interleave on the same `sqlite3*` handle.
- **Values match Android/Desktop**: `getString` on a REAL column returns `"5.0"` (not `"5"` as on Web). No code reads a REAL column with `getString` today, but keep the platforms the same.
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
import cnames.structs.sqlite3
import cnames.structs.sqlite3_stmt
import com.gepetto.toydb.sqlite3.*
import kotlinx.cinterop.*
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

    // Same as Android/Desktop: a REAL 5.0 reads as "5.0". (WasmSqlCursor drops ".0" only because
    // sql.js returns every number as a JS Double; SQLite on iOS keeps INTEGER and REAL apart.)
    override fun getString(columnName: String): String? = cell(columnName)?.toString()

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
    private var transactionDepth = 0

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

    // Supports nested transactions via SQLite SAVEPOINTs (matching Android's SQLiteDatabase.beginTransaction()),
    // because lock is reentrant (NSRecursiveLock) and a second BEGIN IMMEDIATE would fail (`BUG-032`).
    override fun <T> transaction(block: () -> T): T = withDbLock {
        val depth = transactionDepth
        val savepoint = "sp_$depth"
        if (depth == 0) {
            execute("BEGIN IMMEDIATE")
        } else {
            execute("SAVEPOINT $savepoint")
        }
        transactionDepth = depth + 1
        return@withDbLock try {
            val result = block()
            transactionDepth = depth
            if (depth == 0) {
                execute("COMMIT")
            } else {
                execute("RELEASE SAVEPOINT $savepoint")
            }
            result
        } catch (e: Throwable) {
            transactionDepth = depth
            try {
                if (depth == 0) {
                    execute("ROLLBACK")
                } else {
                    execute("ROLLBACK TO SAVEPOINT $savepoint")
                    execute("RELEASE SAVEPOINT $savepoint")
                }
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

All files below go in `../composeApp/src/iosMain/kotlin/com/gepetto/toydb/platform`.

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
> Today `"iOS"` has no branch: `getMainLoadEventLiteral` falls into `else` and returns `"toy_collection_desktop_home_impression_MAC"`. In `commonMain/.../analytics/ToyCollectionAnalytics.kt`, add an `"iOS"` branch to both functions: `getFirstInstallEventLiteral("iOS")` = `"toy_collection_mobile_new_installation"` and `getMainLoadEventLiteral("iOS")` = `"toy_collection_mobile_home_impression"` (the same events as `"Android"`; the event bundle's `os` field tells the platforms apart, Section 5.3). Add `"iOS"` assertions to `desktopTest/.../analytics/ToyCollectionAnalyticsTest.kt`.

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
Supports both reading the device's system language and live in-app locale switching (Compose Multiplatform resources on iOS read `NSLocale.preferredLanguages`, which follows the app's `AppleLanguages` value in `NSUserDefaults`; this is the approach in the JetBrains "custom app locale" sample, and `key(languageChoice)` in `ToyDbNavigation.kt` recomposes the UI).

> [!WARNING]
> **`AppleLanguages` persists across launches (BUG-008)**: `setAppLocale("de")` writes `AppleLanguages = ["de"]` into the app's `NSUserDefaults`, which is saved to disk. On the next launch, `NSLocale.preferredLanguages.first()` returns `"de"` even when the device language is English. `getSystemLanguageCode()` is used by `Language.kt` (the "System" language entry), `InfoScreen.kt` and `SftpSetupScreen.kt` when the saved language is empty, so reading `preferredLanguages` would show the last in-app language instead of the device language.
> **Solution**: Read the device language from the **global** domain (`NSGlobalDomain`), which the app's override does not change. Use `NSLocale.preferredLanguages` only as a fallback.

```kotlin
package com.gepetto.toydb.platform

import platform.Foundation.NSGlobalDomain
import platform.Foundation.NSLocale
import platform.Foundation.NSUserDefaults
import platform.Foundation.preferredLanguages

actual object LocaleHelper {
    private fun toLanguageCode(tag: String?): String =
        tag?.split('-', '_')?.firstOrNull()?.lowercase()?.ifEmpty { null } ?: "en"

    actual fun getSystemLanguageCode(): String {
        // The device language list, not the app's AppleLanguages override (BUG-008).
        val global = NSUserDefaults.standardUserDefaults.persistentDomainForName(NSGlobalDomain)
        val deviceFirst = (global?.get("AppleLanguages") as? List<*>)?.firstOrNull() as? String
        return toLanguageCode(deviceFirst ?: (NSLocale.preferredLanguages.firstOrNull() as? String))
    }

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

#### 6.5.1 `../composeApp/src/iosMain/kotlin/com/gepetto/toydb/utils/PlatformSupport.ios.kt`
On Kotlin/Native iOS, Okio provides `FileSystem.SYSTEM` natively!
```kotlin
package com.gepetto.toydb.utils

import androidx.compose.ui.graphics.asComposeImageBitmap
import club.gepetto.composeutils.PlatformBitmap
import okio.FileSystem
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontEdging
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import platform.Foundation.NSHomeDirectory

actual val systemFileSystem: FileSystem = FileSystem.SYSTEM

// The app sandbox root. Only used as a desktop-style fallback in SyncImage.resolveImagesDir();
// on iOS ImageResolverConfig.imagesPath is always set in Main.kt, so this is not reached.
actual fun userHomeDirectory(): String? = NSHomeDirectory()

actual fun isWebPlatform(): Boolean = false

actual fun getDefaultBaseUrl(): String = "https://gepetto.club/database/"

actual fun createToyHttpClient(block: io.ktor.client.HttpClientConfig<*>.() -> Unit): io.ktor.client.HttpClient {
    return club.gepetto.composeutils.createPlatformHttpClient(block)
}

actual fun renderTextBitmap(
    text: String,
    textSize: Float,
    textColor: Int,
): PlatformBitmap {
    val width = 300
    val height = 200

    val bitmap = Bitmap()
    bitmap.allocN32Pixels(width, height)
    val canvas = Canvas(bitmap)

    val colorVal = textColor.toLong() and 0xFFFFFFFFL
    val r = ((colorVal shr 16) and 0xFFL).toInt()
    val g = ((colorVal shr 8) and 0xFFL).toInt()
    val b = (colorVal and 0xFFL).toInt()
    val luminance = 0.299 * r + 0.587 * g + 0.114 * b
    val isDarkText = luminance < 128
    val bgColor = if (isDarkText) 0xFFE0E0E0.toInt() else 0xFF242424.toInt()
    val finalTextColor = if (isDarkText) textColor else 0xFFFFFFFE.toInt()

    val bgPaint = Paint().apply {
        color = bgColor
        alpha = 255
    }
    canvas.drawRect(Rect.makeWH(width.toFloat(), height.toFloat()), bgPaint)

    val paint = Paint().apply {
        color = finalTextColor
        alpha = 255
        isAntiAlias = true
    }

    val typeface = try {
        val fm = FontMgr.default
        fm.matchFamilyStyle("Helvetica", FontStyle.NORMAL)
            ?: fm.matchFamilyStyle("Arial", FontStyle.NORMAL)
            ?: fm.matchFamilyStyle("sans-serif", FontStyle.NORMAL)
    } catch (_: Exception) {
        null
    }
    val font = Font(typeface, textSize).apply {
        edging = FontEdging.ANTI_ALIAS
    }
    var textWidth = font.measureTextWidth(text)
    val maxTextWidth = width - 40f
    var finalFont = font
    if (textWidth > maxTextWidth && textWidth > 0f) {
        val scale = maxTextWidth / textWidth
        finalFont = Font(typeface, textSize * scale).apply {
            edging = FontEdging.ANTI_ALIAS
        }
        textWidth = finalFont.measureTextWidth(text)
    }
    val x = (width - textWidth) / 2f
    val y = (height + finalFont.size) / 2f - (finalFont.size * 0.15f)

    canvas.drawString(text, x, y, finalFont, paint)

    return PlatformBitmap(bitmap.asComposeImageBitmap())
}
```

#### 6.5.2 `renderTextBitmap` Fix for Toy Reference Numbers on iOS (`PlatformSupport.kt`)
As noted in Section 6.1 (BUG-001), `gepetto-utils 2.1.4` still returns a 1x1 blank bitmap for `textAsBitmap` on iOS (`Actuals.ios.kt:48`). To make sure toy reference number badges and manufacturer fallback badges render crisply on iOS just like Desktop and Android:
- Add `expect fun renderTextBitmap(text: String, textSize: Float = 120f, textColor: Int = 0xFF000000.toInt()): club.gepetto.composeutils.PlatformBitmap` to `commonMain/.../utils/PlatformSupport.kt`. **Keep `120f`**: it is the `gepetto-utils` default that the current call sites use (Section 6.1).
- In `androidMain`, `desktopMain`, and `wasmJsMain` `PlatformSupport*.kt`, delegate directly to `club.gepetto.composeutils.textAsBitmap(text, textSize, textColor)`.
- In `iosMain` `PlatformSupport.ios.kt`, implement `renderTextBitmap` using `org.jetbrains.skia.Bitmap`, `org.jetbrains.skia.Canvas`, `org.jetbrains.skia.Font`, `org.jetbrains.skia.Paint`, and `androidx.compose.ui.graphics.asComposeImageBitmap` (the exact Skia code from `TextAsBitmap.desktop.kt`).
- In `ExplorerScreen.kt:287` and `MakerDirectoryScreen.kt:218`, call `renderTextBitmap(text = ..., textColor = textColor.toArgb())`.

#### 6.5.3 `../composeApp/src/iosMain/kotlin/com/gepetto/toydb/utils/ImageResolver.ios.kt`
Implements:
1. `resolveImageUri(prefix, refNum, picture)` and `resolveBitmapUri(filename)` using `ImageResolverConfig.imagesPath` and `okio.FileSystem.SYSTEM`, with **the same lookup as `ImageResolver.android.kt`**: the exact `picture` name, then `"$prefix$refNum.$ext"` for each extension in the list (the list already has `JPG`, `PNG`, `GIF`). **Do not list the folder** (Rev 5, BUG-022): `data/` holds thousands of photos, and on a new install almost every lookup misses because `SyncImage` downloads photos on demand. A directory listing on each miss would read the whole folder for every card in a grid. Android's file system is case-sensitive too and has no such fallback.
2. `selectDirectoryDialog` and `selectFileDialog` -> `null` (only called inside `if (isDesktopPlatform())`).
3. `isDesktopPlatform(): Boolean = false`.
4. `formatTimestamp(timestamp: Long): String` using `NSDateFormatter` (`"yyyy-MM-dd HH:mm:ss"`).
5. `rememberImagePicker(onImagePicked: (String) -> Unit): () -> Unit` using **`PHPickerViewController`** (`platform.PhotosUI.*`):
   - Presents `PHPickerViewController` with `PHPickerFilter.imagesFilter` and `selectionLimit = 1` from the active top `UIViewController`.
   - Keep a strong reference to the `PHPickerViewControllerDelegateProtocol` instance so Kotlin/Native GC does not collect the delegate while the picker is on screen!
   - When the user picks an image, select the representation in this order (`BUG-009` & `BUG-018`):
     1. `provider.hasItemConformingToTypeIdentifier("public.png")` -> load `"public.png"` with `.png` (preserves PNG screenshots in the Simulator and transparent manufacturer logos).
     2. `provider.hasItemConformingToTypeIdentifier("public.jpeg")` -> load `"public.jpeg"` with `.jpg` (iOS Photos advertises `"public.jpeg"` for camera **HEIC** assets and automatically transcodes HEIC -> JPEG).
     3. `provider.hasItemConformingToTypeIdentifier("com.compuserve.gif")` -> load `"com.compuserve.gif"` with `.gif`.
     4. Fallback (or if step 1–3 returns null/error): load `"public.image"`, decode via `UIImage.imageWithData(rawData)`, and encode via `UIImageJPEGRepresentation(uiImage, 0.92)` as `.jpg`.
     - **Why not save raw `"public.image"` bytes directly (`BUG-009`)**: iPhone cameras save photos as **HEIC**, which Coil/Skia on Android/Desktop and web browsers showing generated `.html` pages cannot reliably display. And why not request **only** `"public.jpeg"` (`BUG-018`): PNGs and GIFs do not conform to `"public.jpeg"` on `NSItemProvider`, failing with `NSItemProviderUnavailableCoercionError`.
   - Write the file to **`NSTemporaryDirectory()/picker/picked_<timestamp>.<ext>`** (`.jpg`, `.png`, or `.gif`), not to `Documents/`. `ToyForm.performCopyImage`, `ToyDetailScreen`, and `MakerDetailScreen` copy the picked file into `data/` and evict the Coil cache entries themselves, so the picker does not need to evict anything. Files in `Documents/` are kept and backed up to iCloud; temporary files are not. Delete older files in `NSTemporaryDirectory()/picker/` before writing a new one.
   - Dispatch `onImagePicked(tempFilePath)` on the main thread.

```kotlin
@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)
package com.gepetto.toydb.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import club.gepetto.GcLog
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

    // Same lookup as ImageResolver.android.kt. No folder listing (BUG-022).
    val extensions = listOf("jpg", "jpeg", "png", "gif", "webp", "JPG", "PNG", "GIF")
    val trimmedPic = picture?.trim()
    if (!trimmedPic.isNullOrEmpty()) {
        val exactFile = dir.div(trimmedPic)
        if (fs.exists(exactFile)) return exactFile.toString()
    }
    for (ext in extensions) {
        val candidate = dir.div("$prefix$refNum.$ext")
        if (fs.exists(candidate)) return candidate.toString()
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
    // Same as ImageResolver.android.kt: exact name only (BUG-022).
    return if (fs.exists(exact)) exact.toString() else null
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
    val currentOnImagePicked by rememberUpdatedState(onImagePicked)
    return remember {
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

                        fun savePickedData(nsData: NSData, ext: String) {
                            val tempDir = NSTemporaryDirectory().trimEnd('/') + "/picker"
                            val fm = NSFileManager.defaultManager
                            // Remove files from earlier picks; ToyForm/ToyDetailScreen/MakerDetailScreen copy into data/.
                            fm.removeItemAtPath(tempDir, error = null)
                            fm.createDirectoryAtPath(
                                tempDir,
                                withIntermediateDirectories = true,
                                attributes = null,
                                error = null
                            )
                            val fileName = "picked_${(NSDate().timeIntervalSince1970 * 1000).toLong()}.$ext"
                            val targetPath = "$tempDir/$fileName"
                            if (nsData.writeToFile(targetPath, atomically = true)) {
                                dispatch_async(dispatch_get_main_queue()) {
                                    currentOnImagePicked(targetPath)
                                }
                            } else {
                                GcLog.e("IosImagePicker: Failed to write picked image to $targetPath")
                            }
                        }

                        fun loadTranscodedJpegFallback() {
                            if (!provider.hasItemConformingToTypeIdentifier("public.image")) return
                            provider.loadDataRepresentationForTypeIdentifier("public.image") { rawData, error ->
                                if (rawData != null && rawData.length > 0uL) {
                                    val uiImage = UIImage.imageWithData(rawData)
                                    val jpegData = uiImage?.let { UIImageJPEGRepresentation(it, 0.92) }
                                    if (jpegData != null && jpegData.length > 0uL) {
                                        savePickedData(jpegData, "jpg")
                                    } else {
                                        GcLog.e("IosImagePicker: Failed to transcode image data to JPEG")
                                    }
                                } else if (error != null) {
                                    GcLog.e("IosImagePicker: Fallback image load failed: ${error.localizedDescription}")
                                }
                            }
                        }

                        // Preserve PNGs/GIFs directly; convert HEIC camera photos via "public.jpeg" (BUG-009 & BUG-018).
                        val preferred: Pair<String, String>? = when {
                            provider.hasItemConformingToTypeIdentifier("public.png") -> "public.png" to "png"
                            provider.hasItemConformingToTypeIdentifier("public.jpeg") -> "public.jpeg" to "jpg"
                            provider.hasItemConformingToTypeIdentifier("com.compuserve.gif") -> "com.compuserve.gif" to "gif"
                            else -> null
                        }

                        if (preferred != null) {
                            val (typeId, ext) = preferred
                            provider.loadDataRepresentationForTypeIdentifier(typeId) { data, error ->
                                if (data != null && data.length > 0uL) {
                                    savePickedData(data, ext)
                                } else {
                                    if (error != null) {
                                        GcLog.w("IosImagePicker: Preferred type $typeId failed (${error.localizedDescription}), trying JPEG transcode fallback")
                                    }
                                    loadTranscodedJpegFallback()
                                }
                            }
                        } else {
                            loadTranscodedJpegFallback()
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

#### 6.5.4 `../composeApp/src/iosMain/kotlin/com/gepetto/toydb/utils/KeepScreenOn.ios.kt`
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

One of Toy Collection's core features is **Backup & Restore**: streaming `.zip` archives (~1.5 GB of photos and JSON data) without holding the archive in memory. The contract is in `commonMain/.../platform/BackupArchive.kt` and `BackupFileHelper.kt`; the reference implementations are `BackupArchive.android.kt` / `BackupArchive.desktop.kt` (both use `java.util.zip`) and `BackupFileHelper.android.kt` / `BackupFileHelper.desktop.kt`.

On iOS, we have:
- `okio.Sink`, `okio.BufferedSink`, `okio.FileHandle` (random-access reads for the ZIP Central Directory), and `okio.FileSystem.SYSTEM`.
- Built-in `platform.zlib.*` (`deflateInit2`, `deflate`, `deflateEnd`, `inflateInit2`, `inflate`, `inflateEnd`, `crc32`; `windowBits = -MAX_WBITS` selects raw DEFLATE as used inside ZIP files).
- The native iOS Files sheet (`UIDocumentPickerViewController`) to choose where to export `toy_collection_backup.zip` and to choose a `.zip` file to restore.

#### 6.6.0 Shared preparation: move `isValidPhotoName` (and `SftpRemotePathTest`) to `commonMain` / `commonTest`
`internal fun isValidPhotoName(name: String): Boolean` is copied in `BackupArchive.android.kt:15` and `BackupArchive.desktop.kt:15` (the copies are the same; `desktopTest/.../BackupRestoreServiceTest.kt` imports it from `com.gepetto.toydb.platform`). Move it to `commonMain/.../platform/BackupArchive.kt` (same package, still `internal`), delete the two copies, and use it from `BackupArchive.ios.kt`. Also move pure-Kotlin `desktopTest/kotlin/com/gepetto/toydb/service/SftpRemotePathTest.kt` (added in commit `385276d`) to `commonTest/kotlin/com/gepetto/toydb/service/SftpRemotePathTest.kt` so `iosSimulatorArm64Test` runs it too. Run `desktopTest` to confirm `BackupRestoreServiceTest` and `SftpRemotePathTest` still pass.

#### 6.6.1 `BackupArchive.ios.kt` — Streaming ZIP Writer & Random-Access Reader (fixed design)
The iOS archive must be readable by Android/Desktop `java.util.zip.ZipFile`, macOS Finder and Windows Explorer, and the iOS reader must read archives written by Android/Desktop `ZipOutputStream`. Use this design (it is the same layout that `ZipOutputStream` writes, so one format covers both directions):

1. **`BackupArchive.write(sink, textEntries, photos, onPhoto)`** — single pass, no temporary files:
   - Write entries in this order: all `textEntries` (UTF-8 bytes of the `String`), then all `photos` in list order (file at `photo.source`, read in 64 KB chunks).
   - For **every** entry: compression method **8 (DEFLATED)**, raw DEFLATE (`deflateInit2(strm, Z_DEFAULT_COMPRESSION, Z_DEFLATED, -MAX_WBITS, 8, Z_DEFAULT_STRATEGY)`), general purpose flag **`0x0808`** (bit 11 = UTF-8 names, bit 3 = sizes and CRC in a data descriptor after the data).
   - **Local File Header (`BUG-030` — CRITICAL)**: CRC, compressed size and uncompressed size = 0 (bit 3 is set); DOS time/date from `photo.modified` for photos and from the current time for text entries; **`versionNeededToExtract` MUST stay `20` (never `45`) with `extraFieldLength = 0`** (no local `0x0001` extra field). Per PKWARE APPNOTE 4.3.9.2, setting `versionNeededToExtract = 45` or attaching a local `0x0001` extra field tells readers (`java.util.zip`, Finder, 7-Zip) to expect a **24-byte** (8-byte-size) Data Descriptor instead of the **16-byte** (4-byte-size) Data Descriptor written below!
   - After the data: 16-byte Data Descriptor `0x08074b50`, CRC-32 (`platform.zlib.crc32`, updated per chunk), compressed size, uncompressed size (4 bytes each). A single entry is never 4 GB or larger; guard **both** `uncompressedTotal >= 0xFFFFFFFFL` and `compressedTotal >= 0xFFFFFFFFL` (`IllegalStateException`).
   - Count bytes written (`ZipWriter.position`) to know each entry's exact local header offset without flushing per entry. Close `deflate` streams in `finally` (`deflateEnd`) so native memory is always freed.
   - Call `onPhoto(done, photos.size)` after each photo.
   - Central Directory: one record per entry with the real CRC and sizes, the same flag and DOS time, and the local header offset. In the **Central Directory** only, if an entry's `localHeaderOffset >= 0xFFFFFFFFL`, set `versionMadeBy = 45` and `versionNeededToExtract = 45` (otherwise `20`), set its 4-byte `localHeaderOffset` field to `0xFFFFFFFF` (`-1`), and attach a 12-byte **ZIP64** extra field (`0x0001`, size `8`, containing only the 8-byte `localHeaderOffset` per PKWARE APPNOTE 4.5.3). If `entries.size >= 0xFFFF`, `cdSize >= 0xFFFFFFFFL`, or `cdStartOffset >= 0xFFFFFFFFL`, write the 56-byte ZIP64 End of Central Directory record (`0x06064b50`, `versionNeeded = 45`) and 20-byte locator (`0x07064b50`) before the 22-byte standard EOCD (`0x06054b50`). This matches what `ZipOutputStream` writes for archives above 4 GB.
   - Flush and close `sink` in `finally` (the contract says `write` closes `sink`).
2. **`BackupArchive.readTextEntries(archive: Path): Map<String, String>`**:
   - Opens `FileSystem.SYSTEM.openReadOnly(archive)` (`okio.FileHandle`).
   - Finds the EOCD signature `0x06054b50` by scanning backwards in the last `min(fileSize, 65557)` bytes. If the entry count is `0xFFFF` or the Central Directory offset/size is `0xFFFFFFFF`, read the ZIP64 locator (`0x07064b50`, 20 bytes before the EOCD) and the ZIP64 EOCD record.
   - Reads every Central Directory record (`0x02014b50`). Takes compressed size, uncompressed size and local header offset from the record; if any of those 4-byte fields equals `0xFFFFFFFF`, reads its 8-byte value sequentially from the record's ZIP64 extra field (`0x0001`) **in strict PKWARE APPNOTE 4.5.3 conditional order**: `[uncompressedSize (only if CD uncompressedSize == 0xFFFFFFFF), compressedSize (only if CD compressedSize == 0xFFFFFFFF), localHeaderOffset (only if CD localHeaderOffset == 0xFFFFFFFF)]` (note: in a >4 GB archive of <4 GB photos, `0x0001` is only 8 bytes long with `localHeaderOffset` at byte 0!). **Never trust sizes in the local header** — they are 0 when bit 3 is set (Android/Desktop archives). Do **not** use `FileSystem.openZip` here because `openZip` normalizes `..` segments instead of letting `isValidPhotoName` reject `"images/../evil.jpg"`, and does not check CRC-32.
   - For entries named `"manifest.json"`, `"photos.json"`, or direct children `"data/<name>.json"` (no further `/`): seek to `entry.localHeaderOffset`, read **that local header's own** `nameLen` and `extraLen` (they can differ from the Central Directory values), skip `30 + localNameLen + localExtraLen`, then stream **strictly at most `entry.compressedSize` bytes** (`BUG-030` — bounding `readCompressedChunk` to `remaining = entry.compressedSize` so `inflateStreamRaw` never reads past the payload into the trailing Data Descriptor or next header), decode with method 0 (STORED, including 0-byte STORED entries) or method 8 (raw DEFLATE, `inflateInit2(-MAX_WBITS)`), verify both uncompressed byte count and CRC-32 against the Central Directory, and decode UTF-8. Any other method -> throw an exception with the method number.
   - Does **not** read any `images/*` entries.
3. **`BackupArchive.extractPhotos(archive: Path, targetDir: Path, modifiedTimes: Map<String, Long>, onPhoto): Int`**:
   - **Create `targetDir` first** via `FileSystem.SYSTEM.createDirectories(targetDir)` (`BUG-030` — Okio's POSIX `sink()` does not create missing parent directories and fails with `ENOENT` on fresh directories or in `BackupArchiveIosTest`).
   - From the Central Directory, takes entries named `"images/<photoName>"` where `isValidPhotoName(photoName)` is true (Section 6.6.0). `total` for `onPhoto` = the number of these entries.
   - For each one, streams and inflates the entry in 64 KB chunks into `targetDir / "$photoName.partial"`, checks both uncompressed size and CRC-32, then renames it to `targetDir / photoName` (`FileSystem.SYSTEM.atomicMove`, replacing an existing file).
   - Sets the modification time to `modifiedTimes[photoName]`. If the name is missing, uses the entry's DOS date/time from the Central Directory when it is > 0 (same fallback as `BackupArchive.desktop.kt`). Use `NSFileManager.defaultManager.setAttributes(mapOf(NSFileModificationDate to NSDate.dateWithTimeIntervalSince1970(millis / 1000.0)), ofItemAtPath = target.toString(), error = null)`.
   - On any exception, deletes the current `.partial` file before rethrowing. Returns the number of photos written.
4. **Kotlin/Native `platform.zlib` & Okio C-Interop Rules (`BUG-020` & `BUG-030` — Mandatory)**:
   - **Avoid wildcard `import kotlinx.cinterop.*` alongside `import platform.zlib.*` (`BUG-030`)**: Both packages export `ByteVar`, causing a compile-time `overload resolution ambiguity` if `ByteVar` is referenced. Import explicit `kotlinx.cinterop` symbols (`UByteVar`, `addressOf`, `alloc`, `memScoped`, `ptr`, `reinterpret`, `usePinned`) as shown below.
   - **Never call `addressOf(0)` on an empty `ByteArray`**: In Kotlin/Native, `ByteArray(0).usePinned { it.addressOf(0) }` throws `ArrayIndexOutOfBoundsException`! When deflating an empty file or empty string (`Z_FINISH`), set `strm.next_in = null` and `strm.avail_in = 0u` without pinning the input array (`BackupArchiveIosTest` explicitly tests a 0-byte photo!).
   - **`crc32` uses 64-bit `uLong` (`ULong`) and `UByteVar` on 64-bit iOS (`LP64`)**: Initialize with `var crc = crc32(0uL, null, 0u)`, update with `crc = crc32(crc, pinned.addressOf(offset).reinterpret<UByteVar>(), len.toUInt())`, and convert to 32-bit `crc.toUInt().toInt()` when writing ZIP headers / descriptors.
   - **Always use Little-Endian Okio methods**: Okio's `writeShort` / `writeInt` / `writeLong` are **big-endian**. Every ZIP signature, version, flag, method, time, date, CRC, size, and offset **must** use `writeShortLe` / `writeIntLe` / `writeLongLe` and `readShortLe` / `readIntLe` / `readLongLe`.
   - **MS-DOS Date/Time without `java.util.Calendar`**: Convert between epoch `millis: Long` and MS-DOS 16-bit time/date using `NSCalendar(calendarIdentifier = NSCalendarIdentifierGregorian)`.
   - **Screen sleep protection (`BUG-030`)**: Because `BackupArchive.extractPhotos` is a **non-`suspend`** function (`commonMain` contract), toggle `UIApplication.sharedApplication.idleTimerDisabled` via `dispatch_async(dispatch_get_main_queue())` in `try` / `finally` (do **not** call `withContext(Dispatchers.Main)` inside `extractPhotos`). `BackupFileHelper.saveBackup` is `suspend` and toggles `idleTimerDisabled` via `withContext(Dispatchers.Main)` while `write(...)` streams.
5. **Tests**: see Section 6.10 (round trip, 0-byte photo, and reading a JVM-written fixture).

Complete, compiler-verified `../composeApp/src/iosMain/kotlin/com/gepetto/toydb/platform/BackupArchive.ios.kt` (compiled cleanly with `kotlinc-native 2.4.21 -target ios_simulator_arm64` against `okio 3.18.2` and `platform.zlib`; `BackupPhoto` and `isValidPhotoName` live in `commonMain/.../platform/BackupArchive.kt` per Step 6.6.0):

```kotlin
@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)
package com.gepetto.toydb.platform

import club.gepetto.GcLog
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import okio.Buffer
import okio.BufferedSink
import okio.FileHandle
import okio.FileSystem
import okio.Path
import okio.Sink
import okio.buffer
import okio.use
import platform.Foundation.*
import platform.UIKit.UIApplication
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.zlib.*

actual object BackupArchive {

    private const val SIG_LOCAL_FILE_HEADER = 0x04034b50
    private const val SIG_DATA_DESCRIPTOR = 0x08074b50
    private const val SIG_CENTRAL_DIR_HEADER = 0x02014b50
    private const val SIG_ZIP64_EOCD = 0x06064b50
    private const val SIG_ZIP64_LOCATOR = 0x07064b50
    private const val SIG_EOCD = 0x06054b50

    private const val FLAG_DATA_DESCRIPTOR_UTF8 = 0x0808
    private const val METHOD_STORED = 0
    private const val METHOD_DEFLATED = 8
    private const val VERSION_DEFLATE = 20
    private const val VERSION_ZIP64 = 45
    private const val EXTRA_ID_ZIP64 = 0x0001

    actual fun write(
        sink: Sink,
        textEntries: Map<String, String>,
        photos: List<BackupPhoto>,
        onPhoto: (done: Int, total: Int) -> Unit
    ) {
        val writer = ZipWriter(sink)
        val centralEntries = ArrayList<WrittenZipEntry>(textEntries.size + photos.size)
        try {
            val nowMillis = (NSDate().timeIntervalSince1970 * 1000.0).toLong()
            for ((name, text) in textEntries) {
                val utf8 = text.encodeToByteArray()
                var offset = 0
                centralEntries.add(
                    writeDeflatedEntry(writer, name, nowMillis) { buf ->
                        if (offset >= utf8.size) {
                            -1
                        } else {
                            val toCopy = minOf(buf.size, utf8.size - offset)
                            utf8.copyInto(buf, destinationOffset = 0, startIndex = offset, endIndex = offset + toCopy)
                            offset += toCopy
                            toCopy
                        }
                    }
                )
            }

            val totalPhotos = photos.size
            photos.forEachIndexed { index, photo ->
                val isRegularFile = FileSystem.SYSTEM.metadataOrNull(photo.source)?.isRegularFile == true
                if (isRegularFile) {
                    FileSystem.SYSTEM.source(photo.source).buffer().use { src ->
                        centralEntries.add(
                            writeDeflatedEntry(writer, photo.entryName, photo.modified) { buf ->
                                src.read(buf)
                            }
                        )
                    }
                } else {
                    centralEntries.add(writeDeflatedEntry(writer, photo.entryName, photo.modified) { -1 })
                }
                onPhoto(index + 1, totalPhotos)
            }

            val cdStartOffset = writer.position
            for (entry in centralEntries) {
                val needsZip64Offset = entry.localHeaderOffset >= 0xFFFFFFFFL
                val version = if (needsZip64Offset) VERSION_ZIP64 else VERSION_DEFLATE
                val extraLen = if (needsZip64Offset) 12 else 0

                writer.writeIntLe(SIG_CENTRAL_DIR_HEADER)
                writer.writeShortLe(version)
                writer.writeShortLe(version)
                writer.writeShortLe(FLAG_DATA_DESCRIPTOR_UTF8)
                writer.writeShortLe(METHOD_DEFLATED)
                writer.writeShortLe(entry.dosTime)
                writer.writeShortLe(entry.dosDate)
                writer.writeIntLe(entry.crc32)
                writer.writeIntLe(entry.compressedSize.toInt())
                writer.writeIntLe(entry.uncompressedSize.toInt())
                writer.writeShortLe(entry.nameBytes.size)
                writer.writeShortLe(extraLen)
                writer.writeShortLe(0) // comment length
                writer.writeShortLe(0) // disk number start
                writer.writeShortLe(0) // internal file attributes
                writer.writeIntLe(0)   // external file attributes
                writer.writeIntLe(if (needsZip64Offset) -1 else entry.localHeaderOffset.toInt())
                writer.writeBytes(entry.nameBytes)
                if (needsZip64Offset) {
                    writer.writeShortLe(EXTRA_ID_ZIP64)
                    writer.writeShortLe(8)
                    writer.writeLongLe(entry.localHeaderOffset)
                }
            }
            val cdSize = writer.position - cdStartOffset

            val needsZip64Eocd = centralEntries.size >= 0xFFFF ||
                cdSize >= 0xFFFFFFFFL ||
                cdStartOffset >= 0xFFFFFFFFL

            if (needsZip64Eocd) {
                val zip64EocdOffset = writer.position
                writer.writeIntLe(SIG_ZIP64_EOCD)
                writer.writeLongLe(44L)
                writer.writeShortLe(VERSION_ZIP64)
                writer.writeShortLe(VERSION_ZIP64)
                writer.writeIntLe(0)
                writer.writeIntLe(0)
                writer.writeLongLe(centralEntries.size.toLong())
                writer.writeLongLe(centralEntries.size.toLong())
                writer.writeLongLe(cdSize)
                writer.writeLongLe(cdStartOffset)

                writer.writeIntLe(SIG_ZIP64_LOCATOR)
                writer.writeIntLe(0)
                writer.writeLongLe(zip64EocdOffset)
                writer.writeIntLe(1)
            }

            val count16 = if (centralEntries.size >= 0xFFFF) 0xFFFF else centralEntries.size
            val cdSize32 = if (cdSize >= 0xFFFFFFFFL) -1 else cdSize.toInt()
            val cdOffset32 = if (cdStartOffset >= 0xFFFFFFFFL) -1 else cdStartOffset.toInt()

            writer.writeIntLe(SIG_EOCD)
            writer.writeShortLe(0)
            writer.writeShortLe(0)
            writer.writeShortLe(count16)
            writer.writeShortLe(count16)
            writer.writeIntLe(cdSize32)
            writer.writeIntLe(cdOffset32)
            writer.writeShortLe(0)
        } finally {
            runCatching { writer.close() }
            runCatching { sink.close() }
        }
    }

    actual fun readTextEntries(archive: Path): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        FileSystem.SYSTEM.openReadOnly(archive).use { handle ->
            val entries = parseCentralDirectory(handle)
            for (entry in entries) {
                if (entry.isDirectory) continue
                val name = entry.name
                val isDataChild = name.startsWith("data/") &&
                    name.endsWith(".json") &&
                    !name.removePrefix("data/").contains('/')
                if (name == "manifest.json" || name == "photos.json" || isDataChild) {
                    val out = Buffer()
                    streamEntryPayload(handle, entry) { chunk, len ->
                        out.write(chunk, 0, len)
                    }
                    result[name] = out.readUtf8()
                }
            }
        }
        return result
    }

    actual fun extractPhotos(
        archive: Path,
        targetDir: Path,
        modifiedTimes: Map<String, Long>,
        onPhoto: (done: Int, total: Int) -> Unit
    ): Int {
        val fs = FileSystem.SYSTEM
        fs.createDirectories(targetDir)
        setIdleTimerOnMain(true)
        try {
            var extractedCount = 0
            fs.openReadOnly(archive).use { handle ->
                val photoEntries = ArrayList<Pair<CentralDirEntry, String>>()
                for (entry in parseCentralDirectory(handle)) {
                    if (!entry.isDirectory && entry.name.startsWith("images/")) {
                        val photoName = entry.name.removePrefix("images/")
                        if (isValidPhotoName(photoName)) {
                            photoEntries.add(entry to photoName)
                        } else {
                            GcLog.w("BackupArchive.ios: Skipping invalid image entry: ${entry.name}")
                        }
                    }
                }

                val total = photoEntries.size
                val fm = NSFileManager.defaultManager
                for ((index, pair) in photoEntries.withIndex()) {
                    val (entry, photoName) = pair
                    val targetPath = targetDir.div(photoName)
                    val partialPath = targetDir.div("$photoName.partial")
                    fs.delete(partialPath, mustExist = false)
                    try {
                        fs.sink(partialPath).buffer().use { outSink ->
                            streamEntryPayload(handle, entry) { chunk, len ->
                                outSink.write(chunk, 0, len)
                            }
                        }
                        fs.atomicMove(partialPath, targetPath)

                        val fallbackMillis = dosDateTimeToMillis(entry.dosTime, entry.dosDate)
                        val mtimeMillis = modifiedTimes[photoName] ?: (if (fallbackMillis > 0L) fallbackMillis else -1L)
                        if (mtimeMillis > 0L) {
                            val nsDate = NSDate.dateWithTimeIntervalSince1970(mtimeMillis / 1000.0)
                            val ok = fm.setAttributes(
                                mapOf<Any?, Any?>(NSFileModificationDate to nsDate),
                                ofItemAtPath = targetPath.toString(),
                                error = null
                            )
                            if (!ok) {
                                GcLog.w("BackupArchive.ios: Could not set mtime for $photoName")
                            }
                        }
                        extractedCount++
                        onPhoto(index + 1, total)
                    } catch (t: Throwable) {
                        runCatching { fs.delete(partialPath, mustExist = false) }
                        throw t
                    }
                }
            }
            return extractedCount
        } finally {
            setIdleTimerOnMain(false)
        }
    }

    private fun setIdleTimerOnMain(disabled: Boolean) {
        dispatch_async(dispatch_get_main_queue()) {
            UIApplication.sharedApplication.idleTimerDisabled = disabled
        }
    }

    private class ZipWriter(sink: Sink) {
        private val out: BufferedSink = sink.buffer()
        var position: Long = 0L
            private set

        fun writeShortLe(value: Int) {
            out.writeShortLe(value)
            position += 2L
        }

        fun writeIntLe(value: Int) {
            out.writeIntLe(value)
            position += 4L
        }

        fun writeLongLe(value: Long) {
            out.writeLongLe(value)
            position += 8L
        }

        fun writeBytes(bytes: ByteArray, offset: Int = 0, byteCount: Int = bytes.size - offset) {
            if (byteCount > 0) {
                out.write(bytes, offset, byteCount)
                position += byteCount.toLong()
            }
        }

        fun close() {
            out.flush()
            out.close()
        }
    }

    private class WrittenZipEntry(
        val nameBytes: ByteArray,
        val dosTime: Int,
        val dosDate: Int,
        val crc32: Int,
        val compressedSize: Long,
        val uncompressedSize: Long,
        val localHeaderOffset: Long
    )

    private class CentralDirEntry(
        val name: String,
        val method: Int,
        val dosTime: Int,
        val dosDate: Int,
        val crc32: Int,
        val compressedSize: Long,
        val uncompressedSize: Long,
        val localHeaderOffset: Long,
        val isDirectory: Boolean
    )

    private fun writeDeflatedEntry(
        writer: ZipWriter,
        entryName: String,
        modifiedMillis: Long,
        readChunk: (ByteArray) -> Int
    ): WrittenZipEntry {
        val localHeaderOffset = writer.position
        val nameBytes = entryName.encodeToByteArray()
        val (dosTime, dosDate) = millisToDosDateTime(modifiedMillis)

        // Local File Header MUST keep versionNeededToExtract = 20 (never 45) with no local 0x0001 extra field
        // so the 16-byte (4-byte-size) Data Descriptor below remains valid per PKWARE APPNOTE 4.3.9.2 (BUG-030).
        writer.writeIntLe(SIG_LOCAL_FILE_HEADER)
        writer.writeShortLe(VERSION_DEFLATE)
        writer.writeShortLe(FLAG_DATA_DESCRIPTOR_UTF8)
        writer.writeShortLe(METHOD_DEFLATED)
        writer.writeShortLe(dosTime)
        writer.writeShortLe(dosDate)
        writer.writeIntLe(0) // crc-32 (in data descriptor)
        writer.writeIntLe(0) // compressed size (in data descriptor)
        writer.writeIntLe(0) // uncompressed size (in data descriptor)
        writer.writeShortLe(nameBytes.size)
        writer.writeShortLe(0) // extra length
        writer.writeBytes(nameBytes)

        val (crc32Int, compressedSize, uncompressedSize) = deflateStreamRaw(
            readChunk = readChunk,
            onCompressedChunk = { chunk, len -> writer.writeBytes(chunk, 0, len) }
        )

        writer.writeIntLe(SIG_DATA_DESCRIPTOR)
        writer.writeIntLe(crc32Int)
        writer.writeIntLe(compressedSize.toInt())
        writer.writeIntLe(uncompressedSize.toInt())

        return WrittenZipEntry(
            nameBytes = nameBytes,
            dosTime = dosTime,
            dosDate = dosDate,
            crc32 = crc32Int,
            compressedSize = compressedSize,
            uncompressedSize = uncompressedSize,
            localHeaderOffset = localHeaderOffset
        )
    }

    private fun parseCentralDirectory(handle: FileHandle): List<CentralDirEntry> {
        val fileSize = handle.size()
        if (fileSize < 22L) {
            throw IllegalArgumentException("Invalid ZIP archive (size $fileSize < 22 bytes)")
        }
        val tailSize = minOf(fileSize, 65557L).toInt()
        val tailOffset = fileSize - tailSize.toLong()
        val tail = readExactBytes(handle, tailOffset, tailSize)

        var eocdPos = -1
        for (i in (tailSize - 22) downTo 0) {
            if (readIntLe(tail, i) == SIG_EOCD) {
                val commentLen = readUShortLe(tail, i + 20)
                if (i + 22 + commentLen == tailSize) {
                    eocdPos = i
                    break
                }
                if (eocdPos < 0) eocdPos = i
            }
        }
        if (eocdPos < 0) {
            throw IllegalArgumentException("Invalid ZIP archive: End of Central Directory record not found")
        }

        val eocdAbsOffset = tailOffset + eocdPos.toLong()
        var totalEntries = readUShortLe(tail, eocdPos + 10).toLong()
        var cdSize = readUIntLe(tail, eocdPos + 12)
        var cdOffset = readUIntLe(tail, eocdPos + 16)

        if (totalEntries == 0xFFFFL || cdSize == 0xFFFFFFFFL || cdOffset == 0xFFFFFFFFL) {
            if (eocdAbsOffset < 20L) {
                throw IllegalArgumentException("Corrupt ZIP64 archive: missing EOCD locator")
            }
            val locator = readExactBytes(handle, eocdAbsOffset - 20L, 20)
            if (readIntLe(locator, 0) != SIG_ZIP64_LOCATOR) {
                throw IllegalArgumentException("Corrupt ZIP64 archive: invalid EOCD locator signature")
            }
            val zip64EocdOffset = readLongLe(locator, 8)
            val zip64Eocd = readExactBytes(handle, zip64EocdOffset, 56)
            if (readIntLe(zip64Eocd, 0) != SIG_ZIP64_EOCD) {
                throw IllegalArgumentException("Corrupt ZIP64 archive: invalid ZIP64 EOCD signature")
            }
            totalEntries = readLongLe(zip64Eocd, 32)
            cdSize = readLongLe(zip64Eocd, 40)
            cdOffset = readLongLe(zip64Eocd, 48)
        }

        val entries = ArrayList<CentralDirEntry>(minOf(totalEntries, 131072L).toInt())
        handle.source(cdOffset).buffer().use { cdSource ->
            for (idx in 0L until totalEntries) {
                val sig = cdSource.readIntLe()
                if (sig != SIG_CENTRAL_DIR_HEADER) {
                    throw IllegalArgumentException("Invalid Central Directory header signature at index $idx")
                }
                cdSource.readShortLe() // version made by
                cdSource.readShortLe() // version needed
                cdSource.readShortLe() // flags
                val method = cdSource.readShortLe().toInt() and 0xFFFF
                val dosTime = cdSource.readShortLe().toInt() and 0xFFFF
                val dosDate = cdSource.readShortLe().toInt() and 0xFFFF
                val crc32 = cdSource.readIntLe()
                var compSize = cdSource.readIntLe().toLong() and 0xFFFFFFFFL
                var uncompSize = cdSource.readIntLe().toLong() and 0xFFFFFFFFL
                val nameLen = cdSource.readShortLe().toInt() and 0xFFFF
                val extraLen = cdSource.readShortLe().toInt() and 0xFFFF
                val commentLen = cdSource.readShortLe().toInt() and 0xFFFF
                cdSource.skip(8L) // diskNumberStart (2) + internalAttrs (2) + externalAttrs (4)
                var localOffset = cdSource.readIntLe().toLong() and 0xFFFFFFFFL

                val name = cdSource.readUtf8(nameLen.toLong())
                val extra = if (extraLen > 0) cdSource.readByteArray(extraLen.toLong()) else ByteArray(0)
                if (commentLen > 0) cdSource.skip(commentLen.toLong())

                if (uncompSize == 0xFFFFFFFFL || compSize == 0xFFFFFFFFL || localOffset == 0xFFFFFFFFL) {
                    var pos = 0
                    while (pos + 4 <= extra.size) {
                        val headerId = readUShortLe(extra, pos)
                        val dataSize = readUShortLe(extra, pos + 2)
                        val dataStart = pos + 4
                        if (dataStart + dataSize > extra.size) break
                        if (headerId == EXTRA_ID_ZIP64) {
                            // Conditional order per PKWARE APPNOTE 4.5.3: uncompressed, compressed, localHeaderOffset.
                            var cursor = dataStart
                            if (uncompSize == 0xFFFFFFFFL && cursor + 8 <= dataStart + dataSize) {
                                uncompSize = readLongLe(extra, cursor)
                                cursor += 8
                            }
                            if (compSize == 0xFFFFFFFFL && cursor + 8 <= dataStart + dataSize) {
                                compSize = readLongLe(extra, cursor)
                                cursor += 8
                            }
                            if (localOffset == 0xFFFFFFFFL && cursor + 8 <= dataStart + dataSize) {
                                localOffset = readLongLe(extra, cursor)
                            }
                            break
                        }
                        pos = dataStart + dataSize
                    }
                }

                entries.add(
                    CentralDirEntry(
                        name = name,
                        method = method,
                        dosTime = dosTime,
                        dosDate = dosDate,
                        crc32 = crc32,
                        compressedSize = compSize,
                        uncompressedSize = uncompSize,
                        localHeaderOffset = localOffset,
                        isDirectory = name.endsWith("/")
                    )
                )
            }
        }
        return entries
    }

    private fun streamEntryPayload(
        handle: FileHandle,
        entry: CentralDirEntry,
        onUncompressedChunk: (ByteArray, Int) -> Unit
    ) {
        handle.source(entry.localHeaderOffset).buffer().use { src ->
            val sig = src.readIntLe()
            if (sig != SIG_LOCAL_FILE_HEADER) {
                throw IllegalArgumentException("Invalid Local File Header signature for ${entry.name}")
            }
            src.skip(22L) // versionNeeded(2) + flags(2) + method(2) + time(2) + date(2) + crc(4) + comp(4) + uncomp(4)
            val localNameLen = src.readShortLe().toInt() and 0xFFFF
            val localExtraLen = src.readShortLe().toInt() and 0xFFFF
            src.skip((localNameLen + localExtraLen).toLong())

            val (actualCrc, actualSize) = when (entry.method) {
                METHOD_STORED -> {
                    var remaining = entry.compressedSize
                    val buf = ByteArray(65536)
                    var crc = crc32(0uL, null, 0u)
                    var total = 0L
                    while (remaining > 0L) {
                        val toRead = minOf(buf.size.toLong(), remaining).toInt()
                        val read = src.read(buf, 0, toRead)
                        if (read <= 0) {
                            throw IllegalStateException("Unexpected EOF in STORED entry ${entry.name}")
                        }
                        crc = updateCrc32(crc, buf, 0, read)
                        onUncompressedChunk(buf, read)
                        remaining -= read.toLong()
                        total += read.toLong()
                    }
                    crc.toUInt().toInt() to total
                }
                METHOD_DEFLATED -> {
                    if (entry.compressedSize == 0L && entry.uncompressedSize == 0L) {
                        0 to 0L
                    } else {
                        var remaining = entry.compressedSize
                        inflateStreamRaw(
                            readCompressedChunk = { buf ->
                                if (remaining <= 0L) {
                                    -1
                                } else {
                                    val toRead = minOf(buf.size.toLong(), remaining).toInt()
                                    val read = src.read(buf, 0, toRead)
                                    if (read > 0) remaining -= read.toLong()
                                    read
                                }
                            },
                            onUncompressedChunk = onUncompressedChunk
                        )
                    }
                }
                else -> throw IllegalStateException("Unsupported ZIP compression method ${entry.method} for ${entry.name}")
            }

            if (actualSize != entry.uncompressedSize) {
                throw IllegalStateException(
                    "Uncompressed size mismatch for ${entry.name}: expected ${entry.uncompressedSize}, got $actualSize"
                )
            }
            if (actualCrc != entry.crc32) {
                throw IllegalStateException(
                    "CRC-32 mismatch for ${entry.name}: expected 0x${entry.crc32.toUInt().toString(16)}, got 0x${actualCrc.toUInt().toString(16)}"
                )
            }
        }
    }

    private fun readExactBytes(handle: FileHandle, offset: Long, byteCount: Int): ByteArray {
        val out = ByteArray(byteCount)
        var pos = 0
        while (pos < byteCount) {
            val read = handle.read(offset + pos.toLong(), out, pos, byteCount - pos)
            if (read <= 0) {
                throw IllegalStateException("Unexpected EOF reading ZIP structure at offset ${offset + pos}")
            }
            pos += read
        }
        return out
    }

    private fun readUShortLe(buf: ByteArray, offset: Int): Int =
        (buf[offset].toInt() and 0xFF) or ((buf[offset + 1].toInt() and 0xFF) shl 8)

    private fun readIntLe(buf: ByteArray, offset: Int): Int =
        (buf[offset].toInt() and 0xFF) or
            ((buf[offset + 1].toInt() and 0xFF) shl 8) or
            ((buf[offset + 2].toInt() and 0xFF) shl 16) or
            ((buf[offset + 3].toInt() and 0xFF) shl 24)

    private fun readUIntLe(buf: ByteArray, offset: Int): Long =
        readIntLe(buf, offset).toLong() and 0xFFFFFFFFL

    private fun readLongLe(buf: ByteArray, offset: Int): Long =
        (readIntLe(buf, offset).toLong() and 0xFFFFFFFFL) or
            (readIntLe(buf, offset + 4).toLong() shl 32)
}

private fun millisToDosDateTime(millis: Long): Pair<Int, Int> {
    val effectiveMillis = if (millis > 0L) millis else (NSDate().timeIntervalSince1970 * 1000.0).toLong()
    val cal = NSCalendar(calendarIdentifier = NSCalendarIdentifierGregorian)
    val units = NSCalendarUnitYear or NSCalendarUnitMonth or NSCalendarUnitDay or
        NSCalendarUnitHour or NSCalendarUnitMinute or NSCalendarUnitSecond
    val comps = cal.components(units, fromDate = NSDate.dateWithTimeIntervalSince1970(effectiveMillis / 1000.0))
    val year = comps.year.toInt().coerceIn(1980, 2107)
    val month = comps.month.toInt().coerceIn(1, 12)
    val day = comps.day.toInt().coerceIn(1, 31)
    val hour = comps.hour.toInt().coerceIn(0, 23)
    val minute = comps.minute.toInt().coerceIn(0, 59)
    val second = comps.second.toInt().coerceIn(0, 59)
    val dosTime = (hour shl 11) or (minute shl 5) or (second / 2)
    val dosDate = ((year - 1980) shl 9) or (month shl 5) or day
    return dosTime to dosDate
}

private fun dosDateTimeToMillis(dosTime: Int, dosDate: Int): Long {
    if (dosDate == 0 && dosTime == 0) return -1L
    val year = ((dosDate ushr 9) and 0x7F) + 1980
    val month = ((dosDate ushr 5) and 0x0F).coerceIn(1, 12)
    val day = (dosDate and 0x1F).coerceIn(1, 31)
    val hour = ((dosTime ushr 11) and 0x1F).coerceIn(0, 23)
    val minute = ((dosTime ushr 5) and 0x3F).coerceIn(0, 59)
    val second = ((dosTime and 0x1F) * 2).coerceIn(0, 59)
    val comps = NSDateComponents().apply {
        this.year = year.toLong()
        this.month = month.toLong()
        this.day = day.toLong()
        this.hour = hour.toLong()
        this.minute = minute.toLong()
        this.second = second.toLong()
    }
    val cal = NSCalendar(calendarIdentifier = NSCalendarIdentifierGregorian)
    val date = cal.dateFromComponents(comps) ?: return -1L
    return (date.timeIntervalSince1970 * 1000.0).toLong()
}

private fun updateCrc32(currentCrc: ULong, buf: ByteArray, offset: Int, length: Int): ULong {
    if (length <= 0) return currentCrc
    return buf.usePinned { pinned ->
        crc32(currentCrc, pinned.addressOf(offset).reinterpret<UByteVar>(), length.toUInt())
    }
}

/**
 * Streams raw DEFLATE (windowBits = -MAX_WBITS) from [readChunk] (returns bytes read into a 64 KB buffer, or -1 on EOF)
 * into [onCompressedChunk], returning Triple(crc32Int, compressedBytes, uncompressedBytes).
 * Handles 0-byte inputs safely without calling addressOf(0) on an empty ByteArray!
 */
private fun deflateStreamRaw(
    readChunk: (ByteArray) -> Int,
    onCompressedChunk: (ByteArray, Int) -> Unit
): Triple<Int, Long, Long> = memScoped {
    val strm = alloc<z_stream>()
    val initRc = deflateInit2(strm.ptr, Z_DEFAULT_COMPRESSION, Z_DEFLATED, -MAX_WBITS, 8, Z_DEFAULT_STRATEGY)
    if (initRc != Z_OK) throw IllegalStateException("deflateInit2 failed: $initRc")

    val inBuf = ByteArray(65536)
    val outBuf = ByteArray(65536)
    var crc = crc32(0uL, null, 0u)
    var compressedTotal = 0L
    var uncompressedTotal = 0L

    try {
        inBuf.usePinned { inPinned ->
            outBuf.usePinned { outPinned ->
                while (true) {
                    val read = readChunk(inBuf)
                    val flushMode = if (read <= 0) Z_FINISH else Z_NO_FLUSH
                    if (read > 0) {
                        crc = crc32(crc, inPinned.addressOf(0).reinterpret<UByteVar>(), read.toUInt())
                        uncompressedTotal += read
                        if (uncompressedTotal >= 0xFFFFFFFFL) {
                            throw IllegalStateException("Single ZIP entry >= 4 GB is not supported")
                        }
                        strm.next_in = inPinned.addressOf(0).reinterpret<UByteVar>()
                        strm.avail_in = read.toUInt()
                    } else {
                        strm.next_in = null
                        strm.avail_in = 0u
                    }
                    do {
                        strm.next_out = outPinned.addressOf(0).reinterpret<UByteVar>()
                        strm.avail_out = outBuf.size.toUInt()
                        val rc = deflate(strm.ptr, flushMode)
                        if (rc != Z_OK && rc != Z_STREAM_END) {
                            throw IllegalStateException("deflate failed: $rc")
                        }
                        val produced = outBuf.size - strm.avail_out.toInt()
                        if (produced > 0) {
                            onCompressedChunk(outBuf, produced)
                            compressedTotal += produced
                            if (compressedTotal >= 0xFFFFFFFFL) {
                                throw IllegalStateException("Single compressed ZIP entry >= 4 GB is not supported")
                            }
                        }
                    } while (strm.avail_out == 0u)

                    if (flushMode == Z_FINISH) break
                }
            }
        }
    } finally {
        deflateEnd(strm.ptr)
    }
    Triple(crc.toUInt().toInt(), compressedTotal, uncompressedTotal)
}

/**
 * Streams raw DEFLATE decompression (windowBits = -MAX_WBITS) from [readCompressedChunk]
 * into [onUncompressedChunk], returning Pair(crc32Int, uncompressedBytes).
 * Verified across 0-byte, 1-byte, exact 64 KB buffer-boundary, and multi-chunk inputs.
 */
private fun inflateStreamRaw(
    readCompressedChunk: (ByteArray) -> Int,
    onUncompressedChunk: (ByteArray, Int) -> Unit
): Pair<Int, Long> = memScoped {
    val strm = alloc<z_stream>()
    val initRc = inflateInit2(strm.ptr, -MAX_WBITS)
    if (initRc != Z_OK) throw IllegalStateException("inflateInit2 failed: $initRc")

    val inBuf = ByteArray(65536)
    val outBuf = ByteArray(65536)
    var crc = crc32(0uL, null, 0u)
    var uncompressedTotal = 0L

    try {
        inBuf.usePinned { inPinned ->
            outBuf.usePinned { outPinned ->
                var streamEnded = false
                while (!streamEnded) {
                    val read = readCompressedChunk(inBuf)
                    if (read <= 0) {
                        throw IllegalStateException("Truncated DEFLATE stream before Z_STREAM_END")
                    }
                    strm.next_in = inPinned.addressOf(0).reinterpret<UByteVar>()
                    strm.avail_in = read.toUInt()

                    do {
                        strm.next_out = outPinned.addressOf(0).reinterpret<UByteVar>()
                        strm.avail_out = outBuf.size.toUInt()
                        val rc = inflate(strm.ptr, Z_NO_FLUSH)
                        if (rc != Z_OK && rc != Z_STREAM_END && rc != Z_BUF_ERROR) {
                            throw IllegalStateException("inflate failed: $rc")
                        }
                        val produced = outBuf.size - strm.avail_out.toInt()
                        if (produced > 0) {
                            crc = crc32(crc, outPinned.addressOf(0).reinterpret<UByteVar>(), produced.toUInt())
                            uncompressedTotal += produced
                            onUncompressedChunk(outBuf, produced)
                        }
                        if (rc == Z_STREAM_END) {
                            streamEnded = true
                        } else if (rc == Z_BUF_ERROR && strm.avail_out != 0u) {
                            break
                        }
                    } while (!streamEnded && (strm.avail_out == 0u || strm.avail_in > 0u))
                }
            }
        }
    } finally {
        inflateEnd(strm.ptr)
    }
    crc.toUInt().toInt() to uncompressedTotal
}
```

#### 6.6.2 `BackupFileHelper.ios.kt` — Native iOS Document Picker (`UIDocumentPickerViewController`)
> [!IMPORTANT]
> **Threading & UIKit Z-Order**: `BackupRestoreCard.kt` calls `saveBackup` and `openBackup` inside `withContext(ioDispatcher)`. UIKit view controllers must be created and presented on the main thread, so wrap every UIKit call in `withContext(Dispatchers.Main)` and keep a strong reference to the delegate object until it completes (same rule as the photo picker delegate). Note: verified against Compose Multiplatform `1.12.2` (`ComposeLayersViewController.ios.kt`), Compose `AlertDialog` overlays attach inside the root view's `UITransitionView`, **underneath** any modally presented `UIViewController`, so presenting `UIDocumentPickerViewController` while `BackupPhase.Saving` or `BackupPhase.Opening` is active renders cleanly above the dialog.

> [!NOTE]
> **Contract difference on iOS (document it in the KDoc of `BackupFileHelper.ios.kt`)**: The common KDoc says "`[write]` is called only after a destination is chosen". On iOS this is not possible: `UIDocumentPickerViewController(forExportingURLs:)` can only export a file that already exists. iOS therefore calls `write` first (to a temporary file) and shows the export sheet after. This is safe for the UI: `write` sets `phase = BackupPhase.Saving`, so the progress dialog shows while the `.zip` is built, and `saveBackup` returns only after the user saves or cancels.

- **`saveBackup(suggestedName, dialogTitle, write)`**:
  - Temporary file: `NSTemporaryDirectory()/backup/<suggestedName>` (**create parent directory `NSTemporaryDirectory()/backup` first** with `FileSystem.SYSTEM.createDirectories(tempDir)` — Okio's POSIX `sink()` does not create parent folders and throws `ENOENT` otherwise, BUG-026; delete any old file first).
  - Sets `UIApplication.sharedApplication.idleTimerDisabled = true` on the main thread while `write(...)` runs (and restores `false` in `finally`) so the screen does not lock mid-backup.
  - Runs `write(FileSystem.SYSTEM.sink(tempPath))` in the caller's coroutine (it can suspend on `CollectionWriteLock`).
  - On `Dispatchers.Main`, presents `UIDocumentPickerViewController(forExportingURLs = listOf(NSURL.fileURLWithPath(tempPath.toString())), asCopy = true)` from `topViewController()` (returning `BackupSaveResult.Failed("No active view controller")` if null), so the user can save to **Files** (iCloud Drive, On My iPhone, USB drive, and so on).
  - Waits on a `CompletableDeferred<BackupSaveResult>` completed by a delegate implementing **both** `UIDocumentPickerDelegateProtocol` and `UIAdaptivePresentationControllerDelegateProtocol` (`presentationControllerDidDismiss` -> `BackupSaveResult.Cancelled`, so interactive swipe-down / tap-outside dismissal of the centered form sheet on iPadOS never hangs `isWorking = true` — BUG-026).
  - Exceptions from `write` or the picker (for example "No space left on device") -> `BackupSaveResult.Failed(message)`. Rethrow `CancellationException`.
  - Deletes the temporary file in `finally`.
  - **Disk space**: exporting needs about 2 times the archive size free (temporary file + the copy that the export sheet makes). No extra check is required; the failure message from the write is shown by the existing `SaveFailed` phase.
- **`openBackup(dialogTitle)`**:
  - On `Dispatchers.Main`, presents `UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeZIP), asCopy = true)` (`platform.UniformTypeIdentifiers.UTTypeZIP`), also attaching `presentationController?.delegate` for iPadOS swipe-dismissal safety (BUG-026).
  - With `asCopy = true`, iOS copies the selected `.zip` into the app's sandbox (`tmp/<bundle id>-Inbox/`) and gives the delegate a readable file URL.
  - **Ensure `NSCachesDirectory` exists first** (`createDirectoryAtURL(..., withIntermediateDirectories = true)` — BUG-026), delete any old `restore_backup.zip`, and **move** (do not copy) the picked file to `NSCachesDirectory/restore_backup.zip` with `NSFileManager.defaultManager.moveItemAtURL(pickedUrl, toURL = targetUrl, error = ...)`. A copy would put a third copy of a 1.5 GB file on the device.
  - Returns `BackupOpenResult.Opened(path, isTemporary = true)`. Cancel -> `BackupOpenResult.Cancelled`. Errors -> `BackupOpenResult.Failed(message)`. `NotFound` and `NoSpace` are Android-only and are not used on iOS.
- **`release(path: Path)`**:
  - Deletes the file via `FileSystem.SYSTEM.delete(path, mustExist = false)`.
- **Long operations and app switching**: if the user leaves the app during a long backup, restore or SFTP transfer, iOS can suspend the app after a short time. Wrap `saveBackup`'s `write`, `BackupRestoreService` restore and SFTP transfers in `UIApplication.beginBackgroundTaskWithExpirationHandler` / `endBackgroundTask` (optional, Phase 4 improvement; log as a known limitation if not done).

```kotlin
@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)
package com.gepetto.toydb.platform

import club.gepetto.GcLog
import com.gepetto.toydb.utils.topViewController
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.Sink
import platform.Foundation.*
import platform.UIKit.*
import platform.UniformTypeIdentifiers.UTTypeZIP
import platform.darwin.NSObject

/**
 * iOS document picker implementation for Backup & Restore.
 * Note on contract difference vs Desktop/Android: on iOS, `UIDocumentPickerViewController(forExportingURLs:)`
 * requires an existing file URL, so [saveBackup] invokes [write] to a temporary file first (which triggers
 * `BackupPhase.Saving` progress UI) and then presents the export sheet.
 */
actual object BackupFileHelper {
    // Strong reference so Kotlin/Native GC does not collect the delegate while the modal sheet is visible.
    private var activeDocumentPickerDelegate: NSObject? = null

    actual suspend fun saveBackup(
        suggestedName: String,
        dialogTitle: String,
        write: suspend (Sink) -> Unit
    ): BackupSaveResult {
        val tempDir = (NSTemporaryDirectory().trimEnd('/') + "/backup").toPath()
        val tempPath = tempDir.div(suggestedName.ifBlank { "toy_collection_backup.zip" })
        try {
            FileSystem.SYSTEM.createDirectories(tempDir)
            FileSystem.SYSTEM.delete(tempPath, mustExist = false)

            withContext(Dispatchers.Main) {
                UIApplication.sharedApplication.idleTimerDisabled = true
            }
            try {
                val sink = FileSystem.SYSTEM.sink(tempPath)
                try {
                    write(sink)
                } finally {
                    runCatching { sink.close() }
                }
            } finally {
                withContext(Dispatchers.Main) {
                    UIApplication.sharedApplication.idleTimerDisabled = false
                }
            }

            val deferred = CompletableDeferred<BackupSaveResult>()
            val presented = withContext(Dispatchers.Main) {
                val presenter = topViewController() ?: return@withContext false
                val fileUrl = NSURL.fileURLWithPath(tempPath.toString())
                val picker = UIDocumentPickerViewController(forExportingURLs = listOf(fileUrl), asCopy = true)
                val delegate = object : NSObject(), UIDocumentPickerDelegateProtocol, UIAdaptivePresentationControllerDelegateProtocol {
                    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
                        activeDocumentPickerDelegate = null
                        val name = (didPickDocumentsAtURLs.firstOrNull() as? NSURL)?.lastPathComponent ?: suggestedName
                        deferred.complete(BackupSaveResult.Saved(name))
                    }

                    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
                        activeDocumentPickerDelegate = null
                        deferred.complete(BackupSaveResult.Cancelled)
                    }

                    override fun presentationControllerDidDismiss(presentationController: UIPresentationController) {
                        activeDocumentPickerDelegate = null
                        deferred.complete(BackupSaveResult.Cancelled)
                    }
                }
                activeDocumentPickerDelegate = delegate
                picker.delegate = delegate
                picker.presentationController?.delegate = delegate
                presenter.presentViewController(picker, animated = true, completion = null)
                true
            }
            if (!presented) {
                return BackupSaveResult.Failed("Unable to present document export sheet")
            }
            return deferred.await()
        } catch (c: CancellationException) {
            throw c
        } catch (e: Throwable) {
            GcLog.e(e, "BackupFileHelper.ios: saveBackup failed: ${e.message}")
            return BackupSaveResult.Failed(e.message ?: "Failed to save backup")
        } finally {
            runCatching { FileSystem.SYSTEM.delete(tempPath, mustExist = false) }
        }
    }

    actual suspend fun openBackup(dialogTitle: String): BackupOpenResult {
        try {
            val pickedUrlDeferred = CompletableDeferred<NSURL?>()
            val presented = withContext(Dispatchers.Main) {
                val presenter = topViewController() ?: return@withContext false
                val picker = UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeZIP), asCopy = true)
                val delegate = object : NSObject(), UIDocumentPickerDelegateProtocol, UIAdaptivePresentationControllerDelegateProtocol {
                    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
                        activeDocumentPickerDelegate = null
                        pickedUrlDeferred.complete(didPickDocumentsAtURLs.firstOrNull() as? NSURL)
                    }

                    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
                        activeDocumentPickerDelegate = null
                        pickedUrlDeferred.complete(null)
                    }

                    override fun presentationControllerDidDismiss(presentationController: UIPresentationController) {
                        activeDocumentPickerDelegate = null
                        pickedUrlDeferred.complete(null)
                    }
                }
                activeDocumentPickerDelegate = delegate
                picker.delegate = delegate
                picker.presentationController?.delegate = delegate
                presenter.presentViewController(picker, animated = true, completion = null)
                true
            }
            if (!presented) {
                return BackupOpenResult.Failed("Unable to present document picker")
            }

            val pickedUrl = pickedUrlDeferred.await() ?: return BackupOpenResult.Cancelled

            val fm = NSFileManager.defaultManager
            val cachesUrl = fm.URLsForDirectory(NSCachesDirectory, NSUserDomainMask).firstOrNull() as? NSURL
                ?: return BackupOpenResult.Failed("Unable to locate Caches directory")
            val cachesPath = cachesUrl.path ?: return BackupOpenResult.Failed("Invalid Caches directory path")
            fm.createDirectoryAtPath(cachesPath, withIntermediateDirectories = true, attributes = null, error = null)

            val targetPathStr = "$cachesPath/restore_backup.zip"
            fm.removeItemAtPath(targetPathStr, error = null)
            val targetUrl = NSURL.fileURLWithPath(targetPathStr)

            memScoped {
                val errPtr = alloc<ObjCObjectVar<NSError?>>()
                val moved = fm.moveItemAtURL(pickedUrl, toURL = targetUrl, error = errPtr.ptr)
                if (!moved) {
                    val errMsg = errPtr.value?.localizedDescription ?: "Failed to stage selected backup archive"
                    return BackupOpenResult.Failed(errMsg)
                }
            }
            return BackupOpenResult.Opened(targetPathStr.toPath(), isTemporary = true)
        } catch (c: CancellationException) {
            throw c
        } catch (e: Throwable) {
            GcLog.e(e, "BackupFileHelper.ios: openBackup failed: ${e.message}")
            return BackupOpenResult.Failed(e.message ?: "Failed to open backup")
        }
    }

    actual fun release(path: Path) {
        runCatching { FileSystem.SYSTEM.delete(path, mustExist = false) }
    }
}
```

---

### 6.7 Step 6: Full SFTP Synchronization & Services on iOS (`IosSftpService`, `ImportExportServiceIos`, `InfoScreen`)

#### 6.7.1 `../composeApp/src/iosMain/kotlin/com/gepetto/toydb/service/ImportExportServiceIos.kt`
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
- **Keep file modification times without extra round-trips or fatal `SETSTAT` errors (CRITICAL — BUG-010 & BUG-031)**: Desktop and Android use `sshj` `sftp.put(...)` / `sftp.get(...)`, whose default `preserveAttributes = true` copies the modification time to the destination. The upload/download plans compare these times. If iOS does not keep them, every uploaded file gets the server's current time (next download plan: "Newer Timestamp" for every file) and every downloaded file gets the device's current time (next upload plan: every file again). After each upload, the Swift bridge sets the remote file's modification time to the local file's time (`try? await sftp.setAttributes(at:to:)` — non-fatal `try?` so `SSH_FXP_SETSTAT`-restricted NAS/chroot SFTP servers do not abort a 1,500-file upload after the file bytes succeeded, `BUG-031`). For downloads, pass `IosDownloadItem(remotePath, localPath, mtimeSec)` from `listRemoteFiles` into `downloadFiles` so Swift sets the local `modificationDate` (`try? FileManager.default.setAttributes(...)`) directly from `item.mtimeSec` instead of making ~1,500 redundant `sftp.getAttributes(at:)` network round-trips (`BUG-031`).
- **Fingerprint format (BUG-011)**: `sshj` `SecurityUtils.getFingerprint(key)` returns the **MD5** digest of the SSH public key blob as lowercase hex pairs joined by `:` (for example `3a:9f:...:c1`). iOS must produce the same format so the host-key dialog shows the same value on all platforms and in the SFTP setup guide. Do not use the OpenSSH `SHA256:<base64>` format.
- **Kotlin/Native ObjC callback interop (CRITICAL — BUG-016)**: In Kotlin/Native 2.4.21 Objective-C export, a nested Kotlin function parameter `(Boolean) -> Unit` inside another function parameter `verifyHostKey: (String, Int, String, (Boolean) -> Unit) -> Unit` exports to Objective-C/Swift with return type `ComposeAppKotlinUnit *` instead of `Void`, causing Swift's `@escaping (KotlinBoolean) -> Void` to fail `IosSftpBridge` protocol conformance (`swiftc` error). Define a small Kotlin interface `IosHostKeyDecision { fun decide(accepted: Boolean) }` and pass `decision: IosHostKeyDecision` instead of a nested closure, launching a non-blocking coroutine (`CoroutineScope(Dispatchers.Main).launch`) to await the Compose host-key dialog.
- **Citadel 0.12.1 runtime edge cases (BUG-019, BUG-024 & BUG-031)**:
  1. Pass `algorithms: .all` in `SSHClient.connect(...)` so RSA host keys (`Insecure.RSA`), `DiffieHellmanGroup14Sha1`/`Sha256`, and `AES128CTR` (common on NAS / home Linux SFTP servers) are enabled alongside Ed25519/ECDSA.
  2. **Blank `remoteDir`**: Use the shared `sftpRemotePath(config.remoteDir, fileName)` and `sftpRemoteListDir(config.remoteDir)` helpers in `commonMain/.../service/SftpService.kt` (added in commit `385276d`, BUG-021) so a blank `remoteDir` resolves to bare `fileName` and `"."` (the SFTP home directory — NOT `"/$fileName"`).
  3. **10-second SSH handshake timeout during interactive host-key prompt (`promptJob.join()` & `promptJob?.cancel()` required — BUG-024 & BUG-031)**: Citadel 0.12.1 (`ClientSession.swift:170`) hardcodes `loginTimeout: .seconds(10)` on the SSH handshake channel. If the user takes longer than 10 seconds to read and tap **Accept** on an unfamiliar server's host-key dialog, Citadel closes the channel at `t = 10s` **while `onHostKeyUnverified` is still suspended awaiting user input**. `IosSftpService.withHostKeyRetry` must retain the `Job` of the launched prompt coroutine, call `promptJob?.cancel()` if the outer coroutine is cancelled (`CancellationException`, `BUG-031`), `join()` that `Job` on non-cancellation errors so it waits for the user's decision and DB save to finish, and then automatically retry once with the newly approved fingerprint included in `approvedFingerprints` (and read `repository.getSftpApprovedFingerprintsSetting()` — NOT a non-existent `getSftpConfig()` — before the second connection in `uploadData`/`downloadData` so the user is never prompted twice).
  4. **Main-thread `getString(...)` & non-blocking progress callbacks (`BUG-024`)**: On iOS, Compose Multiplatform's `getString(...)` (`ResourceEnvironment.ios.kt`) reads `UIScreen.mainScreen.traitCollection()` and `UIScreen.mainScreen.scale` (main-thread UIKit APIs), and `onFileUploaded`/`onFileDownloaded` run on Swift Concurrency's fixed-size cooperative pool (`Task.detached`). Resolve localized status strings and progress templates once on `Dispatchers.Main` (`withContext(Dispatchers.Main)`) and substitute `(index, total)` in memory instead of calling `runBlocking { getString(...) }` ~1,500 times on Swift's cooperative pool.
  5. **Transactional DB import & Coil cache eviction**: `IosSftpService.downloadData` wraps the JSON imports (`importCategorySettings`, `importMakers`, `importToys`) inside `CollectionWriteLock.mutex.withLock { db.transaction { ... } }` (preventing concurrent reset/restore races and batching ~1,567 row inserts into one SQLite transaction) and clears Coil's memory/disk caches when files were downloaded so updated photos appear immediately.

##### Architecture: Kotlin `IosSftpService` + Swift `Citadel` (`IosSftpBridge`)
Why a Swift bridge with **Citadel** (`https://github.com/orlandos-nl/Citadel.git`)?
- **Citadel** is a pure-Swift SSHv2 and SFTP client built directly on Apple's official **`SwiftNIO` (`nio-ssh`)** and **`CryptoKit`**. It compiles natively via Swift Package Manager in Xcode for both `iosArm64` and `iosSimulatorArm64` with zero C/OpenSSL cross-compilation issues.
- All business logic (exporting/importing SQLite JSON tables, filtering allowed extensions, computing `"New File"` / `"Size Changed"` / `"Newer Timestamp"` / `"Overwrite (JSON)"` plans, progress calculation) lives in Kotlin inside `IosSftpService.kt`.
- Only the 4 low-level SFTP transport operations (`testConnection`, `listRemoteFiles`, `uploadFiles`, `downloadFiles`) cross the Kotlin <-> Swift bridge (`IosSftpBridge`).

##### Kotlin Implementation: `../composeApp/src/iosMain/kotlin/com/gepetto/toydb/service/IosSftpService.kt`
```kotlin
package com.gepetto.toydb.service

import club.gepetto.GcLog
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.gepetto.toydb.database.ToyDatabase
import com.gepetto.toydb.database.ToyRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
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

data class IosDownloadItem(
    val remotePath: String,
    val localPath: String,
    val mtimeSec: Long
)

/**
 * Callback object passed from Swift into Kotlin's `verifyHostKey` closure so Objective-C/Swift
 * interop exports `decide(accepted: Bool)` with `Void` return type instead of `KotlinUnit` (BUG-016).
 */
interface IosHostKeyDecision {
    fun decide(accepted: Boolean)
}

/**
 * Implemented in Swift (iosApp/iosApp/IosSftpBridgeImpl.swift) using Citadel (SwiftNIO SSH + SFTP)
 * and registered at app launch via [registerIosSftpBridge].
 */
interface IosSftpBridge {
    /**
     * Connects to the SFTP server, verifies host key via [verifyHostKey] (calls [IosHostKeyDecision.decide]),
     * opens and closes an SFTP session, and calls [onComplete] with null on success or an error message on failure.
     */
    fun testConnection(
        host: String,
        port: Int,
        username: String,
        password: String,
        approvedFingerprints: List<String>,
        verifyHostKey: (hostname: String, port: Int, fingerprint: String, decision: IosHostKeyDecision) -> Unit,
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
        verifyHostKey: (hostname: String, port: Int, fingerprint: String, decision: IosHostKeyDecision) -> Unit,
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
        verifyHostKey: (hostname: String, port: Int, fingerprint: String, decision: IosHostKeyDecision) -> Unit,
        onFileUploaded: (index: Int, total: Int) -> Unit,
        onComplete: (errorMessage: String?) -> Unit
    )

    /**
     * Downloads each [IosDownloadItem] in [items] over a single SFTP session, setting the local
     * modification time from `item.mtimeSec` without extra `STAT` round-trips (BUG-031), and invoking
     * [onFileDownloaded] after each file.
     */
    fun downloadFiles(
        host: String,
        port: Int,
        username: String,
        password: String,
        items: List<IosDownloadItem>,
        approvedFingerprints: List<String>,
        verifyHostKey: (hostname: String, port: Int, fingerprint: String, decision: IosHostKeyDecision) -> Unit,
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

    private fun readApprovedFingerprints(repository: ToyRepository): List<String> =
        repository.getSftpApprovedFingerprintsSetting()
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()

    private fun setIdleTimerDisabled(disabled: Boolean) {
        dispatch_async(dispatch_get_main_queue()) {
            UIApplication.sharedApplication.idleTimerDisabled = disabled
        }
    }

    /**
     * Runs an SFTP bridge call with non-blocking host-key verification (BUG-016).
     * Citadel 0.12.1 enforces a 10-second SSH handshake timeout (`ClientSession.swift:170`); if the user
     * takes >10s to accept a new host key in the UI dialog, the first connection times out while
     * [onHostKeyUnverified] is still suspended. We join [promptJob] before inspecting [newlyApproved]
     * so we wait for the user's decision and then automatically retry once with the approved fingerprint (BUG-019 & BUG-024).
     */
    private suspend fun <T> withHostKeyRetry(
        config: SftpConfig,
        onHostKeyUnverified: suspend (hostname: String, port: Int, fingerprint: String) -> Boolean,
        block: suspend (effectiveConfig: SftpConfig, verifyCb: (String, Int, String, IosHostKeyDecision) -> Unit) -> T
    ): T {
        var newlyApproved: String? = null
        var promptJob: Job? = null
        fun makeCb(cfg: SftpConfig): (String, Int, String, IosHostKeyDecision) -> Unit =
            { hostname, port, fingerprint, decision ->
                if (cfg.approvedFingerprints.contains(fingerprint)) {
                    decision.decide(true)
                } else {
                    GcLog.d("IosSftpService: Host key unverified for $hostname ($fingerprint). Prompting user...")
                    promptJob = CoroutineScope(Dispatchers.Main).launch {
                        val accepted = try {
                            onHostKeyUnverified(hostname, port, fingerprint)
                        } catch (_: Throwable) {
                            false
                        }
                        if (accepted) {
                            newlyApproved = fingerprint
                        }
                        decision.decide(accepted)
                    }
                }
            }
        return try {
            block(config, makeCb(config))
        } catch (firstError: Exception) {
            if (firstError is CancellationException) {
                promptJob?.cancel()
                throw firstError
            }
            // Wait if the host-key prompt dialog is still on screen when Citadel's 10s handshake timer fires (BUG-024).
            promptJob?.join()
            val approved = newlyApproved ?: throw firstError
            GcLog.d("IosSftpService: Retrying SFTP connection after user approved host key $approved (${firstError.message})")
            val updatedConfig = config.copy(
                approvedFingerprints = (config.approvedFingerprints + approved).distinct()
            )
            newlyApproved = null
            promptJob = null
            block(updatedConfig, makeCb(updatedConfig))
        }
    }

    private suspend fun awaitListRemoteFiles(
        bridge: IosSftpBridge,
        config: SftpConfig,
        treatMissingDirAsEmpty: Boolean,
        onHostKeyUnverified: suspend (String, Int, String) -> Boolean
    ): List<IosRemoteFileInfo> = withHostKeyRetry(config, onHostKeyUnverified) { effectiveConfig, verifyCb ->
        val deferred = CompletableDeferred<Result<List<IosRemoteFileInfo>>>()
        bridge.listRemoteFiles(
            host = effectiveConfig.host,
            port = effectiveConfig.port,
            username = effectiveConfig.username,
            password = effectiveConfig.password,
            remoteDir = sftpRemoteListDir(effectiveConfig.remoteDir),
            treatMissingDirAsEmpty = treatMissingDirAsEmpty,
            approvedFingerprints = effectiveConfig.approvedFingerprints,
            verifyHostKey = verifyCb
        ) { files, errorMessage ->
            if (errorMessage != null) {
                deferred.complete(Result.failure(Exception(errorMessage)))
            } else {
                deferred.complete(Result.success(files ?: emptyList()))
            }
        }
        deferred.await().getOrThrow()
    }

    override suspend fun testConnection(
        config: SftpConfig,
        onHostKeyUnverified: suspend (hostname: String, port: Int, fingerprint: String) -> Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val bridge = registeredSftpBridge
            ?: return@withContext Result.failure(IllegalStateException("iOS SFTP bridge is not registered"))
        try {
            GcLog.d("IosSftpService: Testing connection to ${config.host}:${config.port}...")
            withHostKeyRetry(config, onHostKeyUnverified) { effectiveConfig, verifyCb ->
                val deferred = CompletableDeferred<Result<Unit>>()
                bridge.testConnection(
                    host = effectiveConfig.host,
                    port = effectiveConfig.port,
                    username = effectiveConfig.username,
                    password = effectiveConfig.password,
                    approvedFingerprints = effectiveConfig.approvedFingerprints,
                    verifyHostKey = verifyCb
                ) { errorMessage ->
                    if (errorMessage != null) {
                        deferred.complete(Result.failure(Exception(errorMessage)))
                    } else {
                        deferred.complete(Result.success(Unit))
                    }
                }
                deferred.await().getOrThrow()
            }
            Result.success(Unit)
        } catch (c: CancellationException) {
            throw c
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
        } catch (c: CancellationException) {
            throw c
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
        } catch (c: CancellationException) {
            throw c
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
            for ((fileName, _) in filesToWrite) {
                uploadPairs.add(localDataPath.div(fileName).toString() to sftpRemotePath(config.remoteDir, fileName))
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
                    uploadPairs.add(localFilePath.toString() to sftpRemotePath(config.remoteDir, fileName))
                }
            }

            // Resolve Compose resource strings on the main thread (UIScreen access in ResourceEnvironment.ios.kt)
            // and avoid blocking Swift's cooperative pool with runBlocking per file (BUG-024).
            val (uploadingMsg, uploadingProgressTemplate) = withContext(Dispatchers.Main) {
                getString(Res.string.sftp_status_uploading_files) to
                    getString(Res.string.sftp_status_uploading_files_progress, -111111, -222222)
            }
            onProgress(uploadingMsg, 0.5f)
            if (uploadPairs.isNotEmpty()) {
                // Include any host key approved during awaitListRemoteFiles so we don't prompt twice.
                val uploadConfig = config.copy(
                    approvedFingerprints = (config.approvedFingerprints + readApprovedFingerprints(repository)).distinct()
                )
                withHostKeyRetry(uploadConfig, onHostKeyUnverified) { effectiveConfig, verifyCb ->
                    val deferred = CompletableDeferred<Result<Unit>>()
                    bridge.uploadFiles(
                        host = effectiveConfig.host,
                        port = effectiveConfig.port,
                        username = effectiveConfig.username,
                        password = effectiveConfig.password,
                        remoteDir = effectiveConfig.remoteDir,
                        filePairs = uploadPairs,
                        approvedFingerprints = effectiveConfig.approvedFingerprints,
                        verifyHostKey = verifyCb,
                        onFileUploaded = { index, total ->
                            val progressVal = 0.5f + (0.5f * index / total.coerceAtLeast(1))
                            val msg = uploadingProgressTemplate
                                .replace("-111111", index.toString())
                                .replace("-222222", total.toString())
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
            }

            onProgress("Upload Complete!", 1.0f)
            Result.success(Unit)
        } catch (c: CancellationException) {
            throw c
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

            val downloadItems = mutableListOf<IosDownloadItem>()

            // 1. JSON files
            remoteFiles.filter { it.isRegularFile && it.name.endsWith(".json", ignoreCase = true) }.forEach { rf ->
                if (selectedFiles == null || selectedFiles.contains(rf.name)) {
                    downloadItems.add(
                        IosDownloadItem(
                            remotePath = sftpRemotePath(config.remoteDir, rf.name),
                            localPath = localDataPath.div(rf.name).toString(),
                            mtimeSec = rf.mtimeSec
                        )
                    )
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
                    downloadItems.add(
                        IosDownloadItem(
                            remotePath = sftpRemotePath(config.remoteDir, fileName),
                            localPath = localFilePath.toString(),
                            mtimeSec = remoteImg.mtimeSec
                        )
                    )
                }
            }

            val (downloadingMsg, downloadingProgressTemplate) = withContext(Dispatchers.Main) {
                getString(Res.string.sftp_status_downloading_files) to
                    getString(Res.string.sftp_status_downloading_files_progress, -111111, -222222)
            }
            onProgress(downloadingMsg, 0.3f)
            if (downloadItems.isNotEmpty()) {
                val downloadConfig = config.copy(
                    approvedFingerprints = (config.approvedFingerprints + readApprovedFingerprints(repository)).distinct()
                )
                withHostKeyRetry(downloadConfig, onHostKeyUnverified) { effectiveConfig, verifyCb ->
                    val deferred = CompletableDeferred<Result<Unit>>()
                    bridge.downloadFiles(
                        host = effectiveConfig.host,
                        port = effectiveConfig.port,
                        username = effectiveConfig.username,
                        password = effectiveConfig.password,
                        items = downloadItems,
                        approvedFingerprints = effectiveConfig.approvedFingerprints,
                        verifyHostKey = verifyCb,
                        onFileDownloaded = { index, total ->
                            val progressVal = 0.3f + (0.5f * index / total.coerceAtLeast(1))
                            val msg = downloadingProgressTemplate
                                .replace("-111111", index.toString())
                                .replace("-222222", total.toString())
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

                // Evict Coil memory and disk caches so updated photos display immediately (BUG-019).
                runCatching {
                    val loader = SingletonImageLoader.get(PlatformContext.INSTANCE)
                    loader.memoryCache?.clear()
                    loader.diskCache?.clear()
                }
            }

            onProgress("Importing downloaded data to database...", 0.85f)
            fun readLocalJson(fileName: String): String? {
                val file = localDataPath.div(fileName)
                return if (FileSystem.SYSTEM.exists(file)) {
                    FileSystem.SYSTEM.read(file) { readUtf8() }
                } else null
            }

            // Serialize against BackupRestoreService / DatabaseResetService and batch into a single SQLite transaction (BUG-019).
            CollectionWriteLock.mutex.withLock {
                db.transaction {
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
                }
            }

            onProgress("Download Complete!", 1.0f)
            Result.success(Unit)
        } catch (c: CancellationException) {
            throw c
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
Uses **Citadel 0.12.1** + **NIOSSH** (Citadel's fork, `Wellz26/swift-nio-ssh` 0.3.x) + **CryptoKit** to implement `IosSftpBridge`. API names below were checked against the Citadel 0.12.1 sources (`SSHClient.connect(host:port:authenticationMethod:hostKeyValidator:reconnect:algorithms:)`, `SSHHostKeyValidator.custom(_:)`, `withSFTP`, `listDirectory(atPath:)`, `getAttributes(at:)`, `createDirectory(atPath:)`, `withFile(filePath:flags:)`, `SFTPFile.write(_:at:)`, `SFTPFile.readAll()`, `setAttributes(at:to:)`) and `NIOSSHPublicKey.write(to:)` (public in the fork). If you pin another version, check them again.
- Host key fingerprint calculation: writes the server's `NIOSSHPublicKey` wire bytes with `hostKey.write(to:)`, hashes them with `Insecure.MD5` (CryptoKit), and formats lowercase hex pairs joined by `:` — the `sshj` format (BUG-011). Then calls `verifyHostKey(host, port, fingerprint, HostKeyDecisionBox { accepted in ... })` from a custom `NIOSSHClientServerAuthenticationDelegate` (BUG-016).
- Algorithms: passes `algorithms: .all` to `SSHClient.connect(...)` so servers using RSA host keys or older DH group key exchange work out of the box (BUG-019).
- Blank `remoteDir`: `listRemoteFiles` normalizes an empty/whitespace `remoteDir` to `"."` before calling `sftp.listDirectory(atPath:)` (BUG-019).
- Recursive remote directory creation (`mkdirs`): splits `remoteDir` by `/` and creates any missing path segments before uploading.
- File upload writes each file in 32 KB chunks with `file.write(chunk, at: offset)` (the file is read with `FileHandle`, not loaded into memory), then sets the remote modification time to the local one via non-fatal `try? await sftp.setAttributes(...)` so `SSH_FXP_SETSTAT`-restricted servers never fail the transfer (BUG-010 & BUG-031). File download uses `readAll()` (photos are small; acceptable), writes the file atomically, then sets the local modification time from `item.mtimeSec` (`try? FileManager.default.setAttributes(...)`) with zero extra `STAT` round-trips (BUG-031).
- Swift language mode: the project uses `SWIFT_VERSION: "5.0"` (Section 6.9.1). In Swift 6 mode, `Task.detached` and Citadel's `@Sendable` `withSFTP` closure would reject the captured Kotlin objects and closures with strict concurrency errors.

#### 6.7.3 `InfoScreen.kt` Platform Filter on iOS
In `InfoScreen.kt` (`filterPlatformContent`, about line 394):
```kotlin
internal fun filterPlatformContent(
    content: String,
    isDesktop: Boolean = isDesktopPlatform(),
    isWeb: Boolean = isWebPlatform()
): String {
    val isAndroid = !isDesktop && !isWeb
```
Because `isDesktop = false` and `isWeb = false` on iOS, `isAndroid` (representing mobile targets: Android & iOS) evaluates to `true`, which automatically includes the `<!-- !web -->`, `<!-- !desktop -->`, and `<!-- android -->` sections in `en_server_sync.md` (showing **Web Page Creation**, **Web Server URL**, **SFTP Information & Credentials (Username & Password)**, **Cloud Synchronization Actions**, and the **SFTP Server Setup Guide** button!). Zero changes to `ServerSyncSettingsTab.kt` or `InfoScreen.kt` are needed!

#### 6.7.4 `../composeApp/src/iosMain/kotlin/com/gepetto/toydb/ui/PlatformScrollbar.ios.kt`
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

### 6.8 Step 7: iOS Entry Point (`../composeApp/src/iosMain/kotlin/Main.kt`)

**File location (fixed)**: `../composeApp/src/iosMain/kotlin/Main.kt` with `package com.gepetto.toydb` — the same layout as FunHouse (`FunHouse/composeApp/src/iosMain/kotlin/Main.kt`). Kotlin/Native names the Objective-C class after the file (`MainKt`), not the package, so Swift calls `MainKt.MainViewController()`. Do not create a second `Main.kt` in another iOS folder.

Creates `MainViewController(): UIViewController`, mirroring `AppMainActivity.kt` and `desktopMain/kotlin/Main.kt`:
0. **One-time setup guard (FunHouse BUG-009)**: SwiftUI can call `makeUIViewController` more than once. Steps 1–10 below are in `initializeApp()`, which runs only when `cachedDatabase` is null (the first call); later calls only return a new `ComposeUIViewController` that uses the same database. Without the guard, `GcLog.plant` adds a second log tree (every log line twice).
1. Plants `GcLog.DebugTree()`.
2. Initializes `SettingsStorage.initContext(null)`.
3. Initializes Coil 3 `SingletonImageLoader.setSafe { ImageLoader.Builder(PlatformContext.INSTANCE).build() }`.
4. Resolves the iOS app sandbox **`Library/Application Support`** directory (owner decision OD-2) via `NSFileManager.defaultManager.URLsForDirectory(NSApplicationSupportDirectory, NSUserDomainMask)` and creates it (iOS does not create it by default). Creates `data/` inside it and sets `NSURLIsExcludedFromBackupKey = true` on the `data` folder on **every** launch (`NSURL.fileURLWithPath(dataPath).setResourceValue(true, forKey = NSURLIsExcludedFromBackupKey, error = null)`). `toydb.db` stays in iCloud backup.
5. Sets `GcAppInfo`:
   - `GcAppInfo.appPackageFolder = "$basePath/"`
   - `GcAppInfo.versionName = CommonConfig.versionName`
   - `GcAppInfo.versionCode = CommonConfig.iosVersionCode`
   - `GcAppInfo.releaseVersion = true`
6. Unpacks `files/default_toydb.db` to `$basePath/toydb.db` if missing or `< 50,000` bytes (`isInitialInstall`).
7. Opens `createDatabase(null, dbPath)` (`IosToyDatabase`, which calls `checkUpgrade(this)`).
8. If `isInitialInstall`, runs `DELETE FROM toys` and `DELETE FROM app_settings WHERE key LIKE 'html_sync_imported_%'` (so startup HTTP sync will populate the latest catalog from `base_url`, while keeping the 198 pre-populated makers and default categories).
9. Sets `repository.setDataPathSetting(dataPath)` on **every** launch (the iOS sandbox container UUID can change after an app update — **CRITICAL iOS SANDBOX GOTCHA, BUG-003**, see warning below), and sets `ImageResolverConfig.imagesPath`.
10. Applies saved language via `LocaleHelper.setAppLocale(repository.getLanguageSetting())`.
11. Returns `ComposeUIViewController { ToyDbNavigation(db = database, sftpService = sftpService) }`.

> [!WARNING]
> **CRITICAL iOS Sandbox Container UUID Gotcha (BUG-003)**:
> On iOS (both Simulator and physical iPhone), the absolute path to an app's `Library/Application Support` directory is:
> `/var/mobile/Containers/Data/Application/<APP-CONTAINER-UUID>/Library/Application Support`
> **Every time iOS updates or reinstalls an app (including every Xcode rebuild!), `<APP-CONTAINER-UUID>` changes to a brand new UUID!**
> In `ToyCollection`, `app_settings` stores `data_path` (and `images_path`, `import_export_path`) as an absolute path in SQLite (`toydb.db`).
> If `Main.kt` only did `if (repository.getDataPathSetting().isNullOrEmpty()) repository.setDataPathSetting(dataDir)`, then on the **second build/update**, `toydb.db` would still hold the **old container UUID's path**, which no longer exists (`Permission denied` / `Directory does not exist`), breaking image loading, image picking, and backup/restore!
> **Solution**: On iOS (just like Android's `filesDir/data`), the data directory is always `$basePath/data` (`<Application Support>/data`). In `Main.kt` on iOS, **always** set `repository.setDataPathSetting(dataDir)` and `ImageResolverConfig.imagesPath = dataDir` on every launch!

```kotlin
@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
package com.gepetto.toydb

import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController
import club.gepetto.GcLog
import club.gepetto.utils.GcAppInfo
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.addLastModifiedToFileCacheKey
import com.gepetto.toydb.database.ToyRepository
import com.gepetto.toydb.database.createDatabase
import com.gepetto.toydb.platform.LocaleHelper
import com.gepetto.toydb.platform.SettingsStorage
import com.gepetto.toydb.service.IosSftpService
import com.gepetto.toydb.ui.ToyDbNavigation
import com.gepetto.toydb.utils.ImageResolverConfig
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path.Companion.toPath
import platform.Foundation.*
import platform.UIKit.UIViewController
import toydb.composeapp.generated.resources.Res

private var cachedDatabase: com.gepetto.toydb.database.ToyDatabase? = null

// Called from Swift as MainKt.MainViewController() (iosApp/iosApp/iOSApp.swift).
fun MainViewController(): UIViewController {
    // SwiftUI can create the controller more than once: run the setup only once (FunHouse BUG-009).
    val database = cachedDatabase ?: initializeApp().also { cachedDatabase = it }
    return ComposeUIViewController {
        val sftpService = remember { IosSftpService() }
        ToyDbNavigation(
            db = database,
            sftpService = sftpService
        )
    }
}

private fun initializeApp(): com.gepetto.toydb.database.ToyDatabase {
    GcLog.plant(GcLog.DebugTree())
    SettingsStorage.initContext(null)

    SingletonImageLoader.setSafe {
        ImageLoader.Builder(PlatformContext.INSTANCE)
            .addLastModifiedToFileCacheKey(true)
            .build()
    }

    // Owner decision OD-2: Library/Application Support, with data/ (photos, ~1.5 GB, re-downloadable)
    // excluded from iCloud backup per Apple's iOS Data Storage Guidelines. toydb.db stays in the backup.
    val fileManager = NSFileManager.defaultManager
    val supportUrl = fileManager.URLsForDirectory(NSApplicationSupportDirectory, NSUserDomainMask).first() as NSURL
    val basePath = supportUrl.path ?: ""
    val dbPath = "$basePath/toydb.db"
    val dataPath = "$basePath/data"

    // Application Support is not created by iOS: create it (and data/) first.
    fileManager.createDirectoryAtPath(dataPath, withIntermediateDirectories = true, attributes = null, error = null)
    // Set on every launch: the flag is lost if the folder is deleted and created again.
    NSURL.fileURLWithPath(dataPath, isDirectory = true)
        .setResourceValue(true, forKey = NSURLIsExcludedFromBackupKey, error = null)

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

    val database = createDatabase(null, dbPath)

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

    // Always bind data_path to the current sandbox Application Support/data folder (BUG-003: container UUID changes across updates)
    repository.setDataPathSetting(dataPath)
    ImageResolverConfig.imagesPath = dataPath

    return database
}
```

---

### 6.9 Step 8: `iosApp` Xcode Project Wrapper (XcodeGen + Citadel SFTP Package)

Create the `../iosApp` directory at `~/valdetaro/ToyCollection/iosApp/` (and the physical-device helper script `~/valdetaro/ToyCollection/run-on-device.sh`, Section 6.9.8) with the exact structure proven in FunHouse, plus the Swift `Citadel` SFTP bridge (`IosSftpBridgeImpl.swift`):

```
ToyCollection/
├── run-on-device.sh                   (chmod +x — builds, installs & launches on attached iPhone; Section 6.9.8)
└── iosApp/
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
Declares the `Citadel` Swift Package (`https://github.com/orlandos-nl/Citadel.git`) for native SSH/SFTP support and links it to the `iosApp` target. Differences from FunHouse's `project.yml`, and why:
- `deploymentTarget iOS: "17.0"` — Citadel 0.12.1 requires iOS 17 (Section 4.1).
- `exactVersion: 0.12.1` — the generated `iosApp.xcodeproj` (which holds `Package.resolved`) is not committed, so `from:` would pick a different Citadel version on each clean build. Change the version only on purpose, then re-check the API names in Section 6.7.2.
- `SWIFT_VERSION: "5.0"` — avoids Swift 6 strict-concurrency errors in `IosSftpBridgeImpl.swift` (Section 6.7.2).
- `NSAppTransportSecurity` — sets `NSAllowsArbitraryLoads: true` (owner decision OD-3 = `(C)`, Section 4.2 item 6 & Section 4.3). Do **not** add `NSAllowsLocalNetworking` alongside `NSAllowsArbitraryLoads: true` or iOS will ignore `NSAllowsArbitraryLoads`.
- `OTHER_LDFLAGS` has only `-framework composeApp` (as in FunHouse). The dynamic `composeApp` framework already links `libsqlite3` and `libz`.
- **Native-architecture `JAVA_HOME` in `preBuildScripts` (CRITICAL — BUG-017, BUG-025 & BUG-029)**: On Apple Silicon Macs with an Intel (`x86_64`) JDK 21 installed in `/Library/Java/JavaVirtualMachines` (such as Rosetta `zulu-21.jdk`), bare `/usr/libexec/java_home -v 21` returns the `x86_64` JDK, which crashes Kotlin/Native `cinterop` (`:composeApp:cinteropSqlite3IosSimulatorArm64`) with `UnsatisfiedLinkError: libkotlinxcinteropjvmcallbacks.dylib ... (have 'arm64', need 'x86_64')`. The `pick_jdk21` helper below scans `~/.gradle/jdks` and `/Library/Java/JavaVirtualMachines` via `find ... -maxdepth 5` (avoiding unmatched shell globs in `zsh` or `/bin/sh` and preferring JetBrains Runtime 21 first so it matches `gradle-daemon-jvm.properties` `toolchainVendor=JETBRAINS` — `BUG-029`), then `/usr/libexec/java_home -a "$HOST_ARCH" -v 21`, verifying both `uname -m` (`arm64`) and `'version "21\.'` (`BUG-025`). If none is found, it uses Android Studio's JBR (the same JDK as the terminal, Section 2.3) when its architecture matches, and prints a warning in the Xcode build log. If no JDK with the right architecture exists, the script stops with an error message instead of starting Gradle with a JDK that crashes `cinterop`.
```yaml
# XcodeGen spec for the Toy Collection iOS app. Generate the project with `xcodegen` in this folder.
# The generated iosApp.xcodeproj is not committed. See .agents/IOS_PORT_PLAN.md section 6.9.
name: iosApp
options:
  bundleIdPrefix: com.gepetto
  developmentLanguage: en
  deploymentTarget:
    iOS: "17.0"                        # Citadel 0.12.1 requires iOS 17
packages:
  Citadel:
    url: https://github.com/orlandos-nl/Citadel.git
    exactVersion: 0.12.1               # pinned: Package.resolved is not committed
settings:
  base:
    MARKETING_VERSION: "3.0.41"        # = versionName in gradle/libs.versions.toml (update on every version bump)
    CURRENT_PROJECT_VERSION: "2417"    # = CommonConfig.iosVersionCode (versionCode * 10 + 7) (update on every version bump)
    CODE_SIGN_STYLE: Automatic
    SWIFT_VERSION: "5.0"               # Swift 6 strict concurrency rejects Kotlin closures in Task.detached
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
        CFBundleDisplayName: Toy Collection   # owner decision OD-1 (Section 4.3)
        CFBundleShortVersionString: $(MARKETING_VERSION)
        CFBundleVersion: $(CURRENT_PROJECT_VERSION)
        ITSAppUsesNonExemptEncryption: false
        # Required by Compose Multiplatform: ComposeUIViewController checks this key at launch
        # and stops the app if it is missing. It also enables 120 Hz on ProMotion screens.
        CADisableMinimumFrameDurationOnPhone: true
        UILaunchScreen: {}
        NSPhotoLibraryUsageDescription: Toy Collection uses the photo that you select to show it with a toy or a manufacturer in your catalog.
        NSLocalNetworkUsageDescription: Toy Collection uses the local network to synchronize your catalog with your SFTP server or web server.
        # Owner decision OD-3 = (C): allow http:// Web Server URLs everywhere (both LAN and internet servers).
        # CRITICAL: Do NOT add NSAllowsLocalNetworking here — on iOS 10+, its presence causes iOS to ignore NSAllowsArbitraryLoads!
        NSAppTransportSecurity:
          NSAllowsArbitraryLoads: true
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
        OTHER_LDFLAGS: ["-framework", "composeApp"]
        ENABLE_USER_SCRIPT_SANDBOXING: NO
    preBuildScripts:
      - name: Compile Kotlin Framework
        basedOnDependencyAnalysis: false
        script: |
          # Xcode does not read the shell profile: select a native-architecture (arm64 on Apple Silicon)
          # JDK 21 explicitly so Kotlin/Native cinterop never hits an x86_64/arm64 JNI mismatch (BUG-017).
          HOST_ARCH="$(uname -m)"
          pick_jdk21() {
            local candidate list old_ifs
            list="$(find "$HOME/.gradle/jdks" /Library/Java/JavaVirtualMachines -maxdepth 5 -type d -name Home 2>/dev/null || true)"
            old_ifs="$IFS"
            IFS="$(printf '\n\b')"
            for pattern in "*jetbrains*21*" "*jbr*21*" "*21*"; do
              for candidate in $list; do
                case "$candidate" in
                  $pattern)
                    if [ -x "$candidate/bin/java" ] && file "$candidate/bin/java" | grep -q "$HOST_ARCH" && "$candidate/bin/java" -version 2>&1 | grep -q 'version "21\.'; then
                      IFS="$old_ifs"; echo "$candidate"; return 0
                    fi
                    ;;
                esac
              done
            done
            IFS="$old_ifs"
            candidate="$(/usr/libexec/java_home -a "$HOST_ARCH" -v 21 2>/dev/null || true)"
            if [ -n "$candidate" ] && [ -x "$candidate/bin/java" ] && file "$candidate/bin/java" | grep -q "$HOST_ARCH" && "$candidate/bin/java" -version 2>&1 | grep -q 'version "21\.'; then
              echo "$candidate"; return 0
            fi
            # Same JDK as the terminal on the owner's Mac (JBR 25, Section 2.3). Warn, because it is not JDK 21.
            candidate="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
            if [ -x "$candidate/bin/java" ] && file "$candidate/bin/java" | grep -q "$HOST_ARCH"; then
              echo "warning: no $HOST_ARCH JDK 21 found; using Android Studio JBR: $("$candidate/bin/java" -version 2>&1 | head -1)" >&2
              echo "$candidate"; return 0
            fi
            return 1
          }
          if ! JAVA_HOME="$(pick_jdk21)"; then
            echo "error: no $HOST_ARCH JDK found. Install an arm64 JDK 21 (see .agents/IOS_PORT_PLAN.md section 2.3)." >&2
            exit 1
          fi
          export JAVA_HOME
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

/// Bridges Kotlin's `IosHostKeyDecision` interface (`decide(accepted: Bool) -> Void`) back to Swift
/// without triggering Kotlin/Native's nested-closure `KotlinUnit` return-type mismatch (BUG-016).
private final class HostKeyDecisionBox: NSObject, IosHostKeyDecision {
    private let onDecide: (Bool) -> Void

    init(onDecide: @escaping (Bool) -> Void) {
        self.onDecide = onDecide
    }

    func decide(accepted: Bool) {
        onDecide(accepted)
    }
}

/// Custom host-key validator that computes the server public key's fingerprint
/// and delegates trust verification to Kotlin (`onHostKeyUnverified` dialog).
private final class ToyDbHostKeyValidator: NIOSSHClientServerAuthenticationDelegate {
    private let hostname: String
    private let port: Int32
    private let approvedFingerprints: Set<String>
    private let verifyHostKey: (String, KotlinInt, String, any IosHostKeyDecision) -> Void

    init(
        hostname: String,
        port: Int32,
        approvedFingerprints: [String],
        verifyHostKey: @escaping (String, KotlinInt, String, any IosHostKeyDecision) -> Void
    ) {
        self.hostname = hostname
        self.port = port
        self.approvedFingerprints = Set(approvedFingerprints)
        self.verifyHostKey = verifyHostKey
    }

    /// Same format as sshj SecurityUtils.getFingerprint (Android/Desktop): MD5 of the key blob,
    /// lowercase hex pairs joined by ":" (BUG-011).
    private static func computeFingerprint(hostKey: NIOSSHPublicKey) -> String {
        var buffer = ByteBufferAllocator().buffer(capacity: 256)
        _ = hostKey.write(to: &buffer)
        let digest = Insecure.MD5.hash(data: Data(buffer.readableBytesView))
        return digest.map { String(format: "%02x", $0) }.joined(separator: ":")
    }

    func validateHostKey(hostKey: NIOSSHPublicKey, validationCompletePromise: EventLoopPromise<Void>) {
        let fingerprint = Self.computeFingerprint(hostKey: hostKey)
        if approvedFingerprints.contains(fingerprint) {
            validationCompletePromise.succeed(())
            return
        }
        DispatchQueue.global(qos: .userInitiated).async { [hostname, port, verifyHostKey] in
            let decisionBox = HostKeyDecisionBox { accepted in
                if accepted {
                    validationCompletePromise.succeed(())
                } else {
                    validationCompletePromise.fail(NSError(
                        domain: "ToyDbSftp",
                        code: -1001,
                        userInfo: [NSLocalizedDescriptionKey: "Host key verification rejected for \(hostname)"]
                    ))
                }
            }
            verifyHostKey(hostname, KotlinInt(int: port), fingerprint, decisionBox)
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
        verifyHostKey: @escaping (String, KotlinInt, String, any IosHostKeyDecision) -> Void,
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
            reconnect: .never,
            algorithms: .all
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
        verifyHostKey: @escaping (String, KotlinInt, String, any IosHostKeyDecision) -> Void,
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
        verifyHostKey: @escaping (String, KotlinInt, String, any IosHostKeyDecision) -> Void,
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
                    let trimmedDir = remoteDir.trimmingCharacters(in: .whitespacesAndNewlines)
                    let targetDir = trimmedDir.isEmpty ? "." : trimmedDir
                    do {
                        let messages = try await sftp.listDirectory(atPath: targetDir)
                        var out: [IosRemoteFileInfo] = []
                        for msg in messages {
                            for comp in msg.components {
                                let name = comp.filename
                                if name == "." || name == ".." { continue }
                                let size = Int64(comp.attributes.size ?? 0)
                                let mtime = Int64(comp.attributes.accessModificationTime?.modificationTime.timeIntervalSince1970 ?? 0)
                                let perms = comp.attributes.permissions ?? 0
                                // S_IFMT = 0xF000, S_IFREG = 0x8000 (match sshj isRegularFile; exclude directories, symlinks, FIFOs).
                                let modeType = perms & 0xF000
                                let isReg = modeType != 0 ? (modeType == 0x8000) : comp.longname.hasPrefix("-")
                                out.append(IosRemoteFileInfo(
                                    name: name,
                                    isRegularFile: isReg,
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
        verifyHostKey: @escaping (String, KotlinInt, String, any IosHostKeyDecision) -> Void,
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
                        let localURL = URL(fileURLWithPath: localPath)
                        let handle = try FileHandle(forReadingFrom: localURL)
                        defer { try? handle.close() }
                        try await sftp.withFile(
                            filePath: remotePath,
                            flags: [.write, .create, .truncate]
                        ) { file in
                            var offset: UInt64 = 0
                            while let chunk = try handle.read(upToCount: 32 * 1024), !chunk.isEmpty {
                                var buf = ByteBufferAllocator().buffer(capacity: chunk.count)
                                buf.writeBytes(chunk)
                                try await file.write(buf, at: offset)
                                offset += UInt64(chunk.count)
                            }
                        }
                        // Keep the local modification time on the server, like sshj put() (BUG-010).
                        // Use non-fatal try? so SSH_FXP_SETSTAT-restricted servers do not fail batch uploads (BUG-031).
                        if let values = try? localURL.resourceValues(forKeys: [.contentModificationDateKey]),
                           let mtime = values.contentModificationDate {
                            try? await sftp.setAttributes(
                                at: remotePath,
                                to: SFTPFileAttributes(
                                    accessModificationTime: .init(accessTime: mtime, modificationTime: mtime)
                                )
                            )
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
        items: [IosDownloadItem],
        approvedFingerprints: [String],
        verifyHostKey: @escaping (String, KotlinInt, String, any IosHostKeyDecision) -> Void,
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
                    let total = Int32(items.count)
                    for (idx, item) in items.enumerated() {
                        let remotePath = item.remotePath
                        let localPath = item.localPath
                        let buffer = try await sftp.withFile(
                            filePath: remotePath,
                            flags: [.read]
                        ) { file in
                            try await file.readAll()
                        }
                        let data = Data(buffer.readableBytesView)
                        try data.write(to: URL(fileURLWithPath: localPath), options: .atomic)
                        // Set local modification time directly from item.mtimeSec (already listed via listRemoteFiles)
                        // without ~1,500 redundant sftp.getAttributes(at:) round-trips (BUG-010 & BUG-031).
                        if item.mtimeSec > 0 {
                            let mtime = Date(timeIntervalSince1970: TimeInterval(item.mtimeSec))
                            try? FileManager.default.setAttributes(
                                [.modificationDate: mtime],
                                ofItemAtPath: localPath
                            )
                        }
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
Generate `../iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/AppIcon-1024.png` from `composeApp/src/commonMain/composeResources/drawable/icon.png` (1024x1024, **has an alpha channel** — checked with `sips`).
- iOS needs a **square, fully opaque** 1024x1024 PNG with **no alpha channel**. App Store Connect rejects an icon with alpha.
- **Do not round the corners.** The "icon must have rounded corners" rule in `~/valdetaro/.agents/AGENTS.md` (Rules 12 and 13) is for the Windows and macOS installers. iOS applies its own corner mask; a pre-rounded icon shows dark or white corners.
- Flatten any transparent pixels onto an opaque `#FFFFFF` RGB canvas **losslessly** with Python Pillow (`PIL`, installed in `python3` on this Mac — avoid a lossy `sips -s format jpeg` round-trip), then verify `hasAlpha: no` with `sips`:
  ```bash
  python3 -c '
  from PIL import Image
  src = Image.open("composeApp/src/commonMain/composeResources/drawable/icon.png").convert("RGBA")
  bg = Image.new("RGBA", src.size, (255, 255, 255, 255))
  out = Image.alpha_composite(bg, src).convert("RGB")
  out.save("iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/AppIcon-1024.png", format="PNG")
  '
  sips -g pixelWidth -g pixelHeight -g hasAlpha iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/AppIcon-1024.png
  ```
- `AppIcon.appiconset/Contents.json`: one universal 1024x1024 entry (`"idiom": "universal", "platform": "ios", "size": "1024x1024"`), the same as FunHouse.

#### 6.9.7 Localized `InfoPlist.strings` (6 languages)
`iosApp/iosApp/<lang>.lproj/InfoPlist.strings` translates the permission texts that iOS shows. Same format as `FunHouse/iosApp/iosApp/<lang>.lproj/InfoPlist.strings`. If the owner changes the display name (OD-1), replace "Toy Collection" in all files and add a `"CFBundleDisplayName"` line.

`en.lproj/InfoPlist.strings`:
```
/* Shown by iOS the first time the user adds a photo from the photo library. */
"NSPhotoLibraryUsageDescription" = "Toy Collection uses the photo that you select to show it with a toy or a manufacturer in your catalog.";
/* Shown by iOS the first time the app connects to a server on the local network. */
"NSLocalNetworkUsageDescription" = "Toy Collection uses the local network to synchronize your catalog with your SFTP server or web server.";
```
`de.lproj/InfoPlist.strings`:
```
"NSPhotoLibraryUsageDescription" = "Toy Collection verwendet das ausgewählte Foto, um es bei einem Spielzeug oder einem Hersteller in Ihrem Katalog anzuzeigen.";
"NSLocalNetworkUsageDescription" = "Toy Collection verwendet das lokale Netzwerk, um Ihren Katalog mit Ihrem SFTP-Server oder Webserver zu synchronisieren.";
```
`es.lproj/InfoPlist.strings`:
```
"NSPhotoLibraryUsageDescription" = "Toy Collection usa la foto que usted selecciona para mostrarla con un juguete o un fabricante de su catálogo.";
"NSLocalNetworkUsageDescription" = "Toy Collection usa la red local para sincronizar su catálogo con su servidor SFTP o servidor web.";
```
`fr.lproj/InfoPlist.strings`:
```
"NSPhotoLibraryUsageDescription" = "Toy Collection utilise la photo que vous sélectionnez pour l'afficher avec un jouet ou un fabricant de votre catalogue.";
"NSLocalNetworkUsageDescription" = "Toy Collection utilise le réseau local pour synchroniser votre catalogue avec votre serveur SFTP ou votre serveur web.";
```
`it.lproj/InfoPlist.strings`:
```
"NSPhotoLibraryUsageDescription" = "Toy Collection usa la foto che selezioni per mostrarla con un giocattolo o un produttore del tuo catalogo.";
"NSLocalNetworkUsageDescription" = "Toy Collection usa la rete locale per sincronizzare il tuo catalogo con il tuo server SFTP o server web.";
```
`pt.lproj/InfoPlist.strings`:
```
"NSPhotoLibraryUsageDescription" = "Toy Collection usa a foto que você seleciona para mostrá-la com um brinquedo ou um fabricante do seu catálogo.";
"NSLocalNetworkUsageDescription" = "Toy Collection usa a rede local para sincronizar o seu catálogo com o seu servidor SFTP ou servidor web.";
```
Keep the English values in `project.yml` (`info.properties`) the same as `en.lproj/InfoPlist.strings`.

#### 6.9.8 `ToyCollection/run-on-device.sh` (`chmod +x`)
Modeled directly on `FunHouse/run-on-device.sh` (commit `330d402`). Auto-detects the first connected physical iPhone's UDID via `xcrun devicectl list devices` (passing `-destination "id=$DEVICE"` so Xcode never collides with duplicate device names), regenerates `iosApp.xcodeproj` via `xcodegen` if `project.yml` changed, prints live timestamped Gradle + Xcode progress while warning about the **10–20 minute** silent Kotlin/Native cache build on first link, reads `TOYDB_BUNDLE_ID` from `Configuration/Local.xcconfig` then `Configuration/Base.xcconfig`, and installs + launches the app on the iPhone:

```bash
#!/usr/bin/env bash
# Builds Toy Collection (Debug), installs it on an attached iPhone and launches it.
# Usage: ./run-on-device.sh [device-udid]
# Without a UDID it uses the first connected physical device.
set -euo pipefail

cd "$(dirname "$0")/iosApp"

read_bundle_id() {
  local f val
  for f in Configuration/Local.xcconfig Configuration/Base.xcconfig; do
    if [[ -f "$f" ]]; then
      val=$(awk -F '=' '/^[[:space:]]*TOYDB_BUNDLE_ID[[:space:]]*=/ {
        sub(/[[:space:]]*\/\/.*$/, "", $2)
        gsub(/^[[:space:]]+|[[:space:]]+$/, "", $2)
        print $2
      }' "$f" | tail -n 1)
      if [[ -n "$val" ]]; then
        echo "$val"
        return 0
      fi
    fi
  done
  echo "com.gepetto.slotcarscollection"
}

BUNDLE_ID="$(read_bundle_id)"
APP="build/dd/Build/Products/Debug-iphoneos/iosApp.app"

DEVICE="${1:-}"
if [[ -z "$DEVICE" ]]; then
  DEVICE=$(xcrun devicectl list devices 2>/dev/null \
    | awk '/connected/ && /physical/ { for (i = 1; i <= NF; i++) if ($i == "(UDID)") { print $(i-1); exit } }')
fi
if [[ -z "$DEVICE" ]]; then
  echo "No connected iPhone found. Plug it in, unlock it, or pass its UDID." >&2
  exit 1
fi
echo "Device: $DEVICE (bundle: $BUNDLE_ID)"

# project.yml changed since the Xcode project was generated: generate it again.
if [[ ! -d iosApp.xcodeproj || project.yml -nt iosApp.xcodeproj/project.pbxproj ]]; then
  echo "Generating the Xcode project (xcodegen)..."
  xcodegen --quiet
fi

mkdir -p build
LOG="build/device-build.log"
echo "Building (full log: $PWD/$LOG)."
echo "The first build for a device, or after a dependency upgrade, builds the Kotlin library caches:"
echo "the :composeApp link step can then take 10-20 minutes without printing anything."
START=$SECONDS

progress() {
  local line t step last=""
  while IFS= read -r line; do
    t=$(printf '[%2d:%02d]' $(( (SECONDS - START) / 60 )) $(( (SECONDS - START) % 60 )))
    case "$line" in
      "> Task "*UP-TO-DATE*|"> Task "*NO-SOURCE*|"> Task "*SKIPPED*|"> Task "*FROM-CACHE*) ;;
      "> Task "*) echo "$t  Kotlin ${line#> Task }" ;;
      SwiftCompile\ *|Ld\ *|CodeSign\ *|ProcessInfoPlistFile\ *|CopySwiftLibs\ *|PhaseScriptExecution\ *|CompileAssetCatalog\ *)
        line=${line%% (in target*}
        step="${line%% *} $(basename "${line##* }")"
        [[ "$step" != "$last" ]] && echo "$t  Xcode  $step"
        last=$step ;;
      *error:*|"** BUILD"*) echo "$t  $line" ;;
    esac
  done
}

if ! xcodebuild -project iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -destination "id=$DEVICE" -derivedDataPath build/dd \
  -allowProvisioningUpdates -allowProvisioningDeviceRegistration build 2>&1 \
  | tee "$LOG" | progress; then
  echo "Build failed after $(( (SECONDS - START) / 60 )) min. Full log: $PWD/$LOG" >&2
  exit 1
fi
echo "Build succeeded in $(( (SECONDS - START) / 60 )) min $(( (SECONDS - START) % 60 )) s."

echo "Installing..."
xcrun devicectl device install app --device "$DEVICE" "$APP"

echo "Launching..."
xcrun devicectl device process launch --device "$DEVICE" "$BUNDLE_ID"
```

---

### 6.10 Step 9: iOS Unit Tests (`../composeApp/src/iosTest`)
`iosSimulatorArm64Test` runs `commonTest` plus `iosTest` in the simulator. The two parts with the most new native code (SQLite cinterop and the ZIP writer/reader) must have tests before Phase 3. Follow the workspace test rules: `kotlin.test`, PascalCase classes, `test`-prefixed method names, `try`/`finally` cleanup, fixture files only in a `testfiles/` folder.

1. **`IosToyDatabaseTest`** (`iosTest/kotlin/com/gepetto/toydb/database/`):
   - Create a database in `NSTemporaryDirectory()`; check that `checkUpgrade` sets `PRAGMA user_version` to `DATABASE_VERSION`.
   - Insert and query `null`, `Int`, `Long`, `Double`, `Boolean` and `String` (including non-ASCII text such as `"Märklin – 1:87"`); check `getString`, `getInt`, `getDouble`, and case-insensitive column names (`SELECT COUNT(*)`, `SELECT MAX(ref_num)`).
   - `transaction { }` commits on success and rolls back when the block throws, **and nested `db.transaction { db.transaction { ... } }` commits on inner success and rolls back the inner `SAVEPOINT` when the inner block throws without aborting the outer transaction (`BUG-032`)**.
   - Concurrent access: run 4 coroutines on `Dispatchers.Default` that each write and read 100 rows; no exception, and the final row count is correct.
   - Delete the database files in `finally`.
2. **`BackupArchiveIosTest`** (`iosTest/kotlin/com/gepetto/toydb/platform/`):
   - Round trip: `write` 3 text entries and 3 photo files (one empty, one 200 KB of random bytes) to a temporary `.zip`; `readTextEntries` returns the same texts; `extractPhotos` writes identical bytes and sets the given modification times.
   - **JVM compatibility**: proves that iOS can restore Android/Desktop backups (data descriptors, DEFLATE). Create a small archive once with the **Desktop** `BackupArchive.write` (2 text entries, 2 tiny photos, under 10 KB). The simulator test cannot read files from the project folder, so store the archive as a Base64 string constant in `../composeApp/src/iosTest/kotlin/com/gepetto/toydb/platform/testfiles/JvmBackupFixture.kt` (a `testfiles` folder, Rule 15), with a comment that says how it was made. The test decodes it (`kotlin.io.encoding.Base64`), writes it to `NSTemporaryDirectory()`, and checks the texts and photo bytes.
   - Rejects names that fail `isValidPhotoName` (`images/../evil.jpg`).
3. **Existing `commonTest` classes**: confirm that `HtmlSyncServiceHashTest`, `LanguageModelTest`, `JsonDateParserTest`, and `SftpRemotePathTest` (moved from `desktopTest` in Step 1.9) pass in `iosSimulatorArm64Test` (FunHouse BUG-030). If one cannot run on iOS, ask the owner before changing it (Rule 0).
4. **Manual check for the desktop side**: open an iOS-made backup on Desktop (Restore Collection) in Phase 4 to prove the other direction.

---

## 7. Phase-by-Phase Execution Plan for Agents

Execute these phases in strict sequential order. Tick each checkbox (`- [x]`) as soon as it is implemented and verified.

### Phase 0: Shared Libraries (`GepettoLabs`) Verification [COMPLETED]
- [x] 0.1: Verify that `ToyCollection/gradle/libs.versions.toml` pins `circum = 2.1.2`, `gclog = 0.1.2`, `gepetto-utils = 2.1.4`, `gcadslib = 0.4.5` (and `uiToolingPreview = 1.13.1`, `uiToolingVersion = 1.13.1`), which all have `iosArm64` and `iosSimulatorArm64` artifacts on Maven Central and resolve the `Gepetto Utils` space-in-`unique_name` `IrLinkageError` (`BUG-028`, Verified 2026-12-03).
- [x] 0.2: Verify that `ToyCollection/composeApp/build.gradle.kts` declares all four libraries in `commonMain.dependencies`, avoiding transitive resolution failure on `circum 2.1.1` / `gclog 0.1.1` (Verified 2026-12-03 against `gepetto-utils 2.1.4` and `gcadslib 0.4.5` `.module` metadata).
- [ ] 0.3 (Optional, shared with FunHouse Step 0.7): When `GepettoLabs` libraries are next republished (`gepetto-utils 2.1.5+`, `gcadslib 0.4.6+`), also copy the Skia `textAsBitmap` implementation into `gepetto-utils/src/iosMain/kotlin/club/gepetto/composeutils/Actuals.ios.kt`, and add `.systemBarsPadding().displayCutoutPadding()` to `GcFullImageCarousel` (`GcImage.kt:288`; `GcFullImagePopup`, `GcImage.kt:261`, shows this carousel, so Step 4.3 tests the fix through the popup) so the top-right `✕` close button clears the iOS status bar / Dynamic Island.

### Phase 1: Gradle Configuration, SQLite C-Interop & Core Platform Actuals
- [x] 1.0: Add `id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"` to `ToyCollection/settings.gradle.kts` and regenerate `ToyCollection/gradle/gradle-daemon-jvm.properties` with `./gradlew updateDaemonJvm --jvm-version=21 --jvm-vendor=jetbrains` (result: `toolchainVendor=JETBRAINS`, `toolchainVersion=21`) so Gradle never falls back to an `x86_64` Rosetta JDK 21 on Apple Silicon (Section 6.2.0, `BUG-029`).
- [x] 1.1: Add `ktor-client-darwin` to `ToyCollection/gradle/libs.versions.toml` and keep the committed versions (`gepettoUtilsVersion = "2.1.4"`, `gepettoAdsLib = "0.4.5"`, `uiToolingPreview = "1.13.1"`, `uiToolingVersion = "1.13.1"`) (Section 6.2.1; `ktor-client-darwin` is already transitive through `gepetto-utils`, declared only for version alignment).
- [x] 1.2: Create `ToyCollection/composeApp/src/nativeInterop/cinterop/sqlite3.def` (Section 6.3.1).
- [x] 1.3: Update `ToyCollection/composeApp/build.gradle.kts` using the **single** iOS block in Section 6.2.2:
  - Add `iosVersionCode` to `generateCommonConfig`.
  - Add `iosArm64()` and `iosSimulatorArm64()` with the `sqlite3` cinterop, `baseName = "composeApp"` and `isStatic = false`.
  - Add the `ktor-client-darwin` dependency with the `iosMain` accessor (not `getByName`, BUG-033) (no `by creating`, no `dependsOn`).
  - Gate: `./gradlew :composeApp:compileKotlinDesktop :composeApp:compileDebugKotlinAndroid :composeApp:compileKotlinWasmJs` still passes.
  - Gate (iOS dependencies and SQLite bindings): `./gradlew :composeApp:cinteropSqlite3IosSimulatorArm64` passes. A failure here is a JDK architecture problem (BUG-017, Section 2.3) or an iOS dependency resolution problem (FunHouse BUG-020); fix it before Step 1.3a.
- [x] 1.3a: **Placeholder iOS actuals (Rev 5)** — create every iOS file named in Phase 1 and Phase 2 with the smallest `actual` that compiles, so the iOS compile is a gate from now on. Each placeholder throws `NotImplementedError("iOS: Step x.y")` (`TODO(...)`) or returns a neutral value (`false`, `null`, `{}`, no-op Composable). The 23 existing `expect` declarations (24 after Step 1.8 adds `renderTextBitmap`), by file:
  - `database/IosDatabase.ios.kt`: `createDatabase`.
  - `platform/PlatformHostHelper.ios.kt`, `SettingsStorage.ios.kt`, `LocaleHelper.ios.kt` (3 `expect object`s); `StoragePermission.ios.kt`: `rememberStoragePermissionRequest`.
  - `platform/BackupArchive.ios.kt`, `BackupFileHelper.ios.kt` (2 `expect object`s).
  - `utils/PlatformSupport.ios.kt`: `systemFileSystem`, `userHomeDirectory`, `isWebPlatform`, `getDefaultBaseUrl`, `createToyHttpClient`.
  - `utils/ImageResolver.ios.kt`: `resolveImageUri`, `resolveBitmapUri`, `selectDirectoryDialog`, `selectFileDialog`, `isDesktopPlatform`, `rememberImagePicker`, `formatTimestamp`.
  - `utils/KeepScreenOn.ios.kt`: `KeepScreenOn`.
  - `service/ImportExportServiceIos.kt`: `getCurrentDateString`.
  - `ui/PlatformScrollbar.ios.kt`: `PlatformScrollbar`, `PlatformGridScrollbar`.
  - Gate: `./gradlew :composeApp:compileKotlinIosSimulatorArm64` passes. **From here on, every step in Phases 1 and 2 ends with this gate** (replace the placeholder, compile iOS, then go on). Search for leftover placeholders before Step 2.6: `grep -rn 'iOS: Step' composeApp/src/iosMain` must find nothing.
- [x] 1.4: Implement `IosDatabase.ios.kt` (`IosToyDatabase` and `IosSqlCursor`, including `import cnames.structs.sqlite3` and `import cnames.structs.sqlite3_stmt` — BUG-015, plus `transactionDepth` `SAVEPOINT` support for nested `transaction { }` calls under `NSRecursiveLock` — `BUG-032`) in `../composeApp/src/iosMain/kotlin/com/gepetto/toydb/database` (Section 6.3.2).
- [x] 1.5: Implement `PlatformHostHelper.ios.kt`, `SettingsStorage.ios.kt`, `LocaleHelper.ios.kt` (device language from `NSGlobalDomain`, BUG-008), and `StoragePermission.ios.kt` in `../composeApp/src/iosMain/kotlin/com/gepetto/toydb/platform` (Section 6.4).
- [x] 1.6: Update `ToyCollectionAnalytics.kt` so `"iOS"` resolves to `"toy_collection_mobile_new_installation"` and `"toy_collection_mobile_home_impression"`, and add `"iOS"` assertions to the existing `../composeApp/src/desktopTest/kotlin/com/gepetto/toydb/analytics/ToyCollectionAnalyticsTest.kt` (do not create a new test file; Section 6.4.1). Gate: `./gradlew :composeApp:desktopTest`.
- [x] 1.7: Implement `PlatformSupport.ios.kt`, `ImageResolver.ios.kt` (same file lookup as Android, no folder listing — BUG-022; `rememberUpdatedState(onImagePicked)`; photo picker checks `public.png`, `public.jpeg` for HEIC, `com.compuserve.gif`, and `UIImageJPEGRepresentation` fallback, writing to `NSTemporaryDirectory()` — BUG-009 & BUG-018), and `KeepScreenOn.ios.kt` in `../composeApp/src/iosMain/kotlin/com/gepetto/toydb/utils` (Section 6.5).
- [x] 1.8: Add `renderTextBitmap` to `PlatformSupport.kt` with defaults **`textSize = 120f`, `textColor = 0xFF000000`** (same as `textAsBitmap`), delegating to `textAsBitmap` on Android/Desktop/Web and using Skia `Canvas`/`Font` on iOS so reference number badges render on iOS — BUG-001, Section 6.5.1 & 6.5.2. Use it in `ExplorerScreen.kt` and `MakerDirectoryScreen.kt`, and confirm visually on Desktop that badge size did not change.
- [x] 1.9: Move `isValidPhotoName` from `BackupArchive.android.kt` and `BackupArchive.desktop.kt` to `commonMain/.../platform/BackupArchive.kt`, and move `SftpRemotePathTest.kt` from `desktopTest` to `commonTest` (Section 6.6.0). Gate: `./gradlew :composeApp:desktopTest`.
- [x] 1.10: Fix untyped `%1` placeholder in `<string name="danger_zone_failed">` -> `%1$s` across all 6 `composeResources/values*/strings.xml` files (`values`, `values-de`, `values-es`, `values-fr`, `values-it`, `values-pt`, line 364 — workspace Rule 6, BUG-027).

### Phase 2: Streaming ZIP Backup/Restore, Full SFTP Service & iOS Entry Point
- [x] 2.1: Implement `BackupArchive.ios.kt` using the complete reference implementation in Section 6.6.1 (DEFLATE + flag `0x0808` + 16-byte data descriptors with Local File Header `versionNeededToExtract = 20` — `BUG-030`, Central Directory / EOCD ZIP64 with `versionNeededToExtract = 45` and conditional `0x0001` extra fields when needed, reader taking sizes from the Central Directory and bounding `readCompressedChunk` to `entry.compressedSize`, `FileSystem.SYSTEM.createDirectories(targetDir)` in `extractPhotos`, non-`suspend` `dispatch_async(dispatch_get_main_queue())` `idleTimerDisabled`, explicit `kotlinx.cinterop` imports avoiding `ByteVar` ambiguity, 0-byte `addressOf(0)` guard, 64-bit `uLong` `crc32`, little-endian Okio methods, `NSCalendar` MS-DOS timestamps — BUG-020 & BUG-030) in `../composeApp/src/iosMain/kotlin/com/gepetto/toydb/platform`.
- [x] 2.2: Implement `BackupFileHelper.ios.kt` (native `UIDocumentPickerViewController` export and open flows, parent directory creation for `NSTemporaryDirectory()/backup` and `NSCachesDirectory`, `UIAdaptivePresentationControllerDelegateProtocol` iPad sheet swipe-dismissal handling — BUG-026, UIKit calls on `Dispatchers.Main`, `idleTimerDisabled = true` while streaming large archives, move — not copy — the opened file, KDoc note about the `write`-before-destination difference) in `../composeApp/src/iosMain/kotlin/com/gepetto/toydb/platform` (Section 6.6.2).
- [x] 2.3: Implement `ImportExportServiceIos.kt` (`getCurrentDateString()`) and `IosSftpService.kt` (`isSupported = true`, `IosHostKeyDecision` + `IosDownloadItem` + `IosSftpBridge` — BUG-016 & BUG-031, `registerIosSftpBridge`, shared `sftpRemotePath`/`sftpRemoteListDir` from `SftpService.kt`, `readApprovedFingerprints(repository)`, `withHostKeyRetry` joining `promptJob` for >10s host-key prompts & calling `promptJob?.cancel()` on `CancellationException` — BUG-024 & BUG-031, main-thread `getString` template resolution without `runBlocking` — BUG-019 & BUG-024, transactional DB import under `CollectionWriteLock` + Coil cache eviction, and batch transfer with `idleTimerDisabled`) in `../composeApp/src/iosMain/kotlin/com/gepetto/toydb/service` (Section 6.7.1 & 6.7.2).
- [x] 2.4: Implement `PlatformScrollbar.ios.kt` in `../composeApp/src/iosMain/kotlin/com/gepetto/toydb/ui` (Section 6.7.4).
- [x] 2.5: Implement `../composeApp/src/iosMain/kotlin/Main.kt` (`package com.gepetto.toydb`, `MainViewController()`) with the one-time setup guard (FunHouse BUG-009), `.addLastModifiedToFileCacheKey(true)` on `ImageLoader.Builder`, `default_toydb.db` unpack, `GcAppInfo` setup, and sandbox `dataPath` re-binding on every launch (BUG-003, Section 6.8).
- [x] 2.6: Write the iOS unit tests in Section 6.10 (`IosToyDatabaseTest`, `BackupArchiveIosTest` including the JVM-written fixture), then run the iOS compilation & unit tests gate:
  ```bash
  cd ~/valdetaro/ToyCollection
  ./gradlew :composeApp:compileKotlinIosSimulatorArm64 :composeApp:compileKotlinIosArm64 :composeApp:iosSimulatorArm64Test
  ```
  All `commonTest` and `iosTest` tests must pass (Section 6.10 item 3 if an existing `commonTest` class cannot run on iOS).
- [x] 2.7: Run cross-platform regression gate (Rule 9):
  ```bash
  cd ~/valdetaro/ToyCollection
  ./gradlew :composeApp:compileKotlinDesktop :composeApp:compileDebugKotlinAndroid :composeApp:compileKotlinWasmJs :composeApp:desktopTest
  ```

### Phase 3: `iosApp` Xcode Wrapper, Citadel SFTP Swift Bridge & Framework Linking
- [x] 3.0: Owner decisions recorded in Section 4.3 (2026-11-30): OD-1 = `Toy Collection`; OD-2 = (B) `Library/Application Support/`, `data/` excluded from iCloud backup (Section 6.8); OD-3 = (C) allow `http://` everywhere via `NSAllowsArbitraryLoads: true` (without `NSAllowsLocalNetworking`, Section 6.9.1).
- [x] 3.1: Create `ToyCollection/iosApp/project.yml` (iOS 17.0, Citadel `exactVersion: 0.12.1`, `SWIFT_VERSION: "5.0"`, `NSAllowsArbitraryLoads: true` without `NSAllowsLocalNetworking` — BUG-023, `find`-based JetBrains-preferred native-architecture + `'version "21\.'` `pick_jdk21` in `preBuildScripts` — BUG-017, BUG-025 & BUG-029), `Configuration/Base.xcconfig`, `iosApp/iOSApp.swift`, `iosApp/IosSftpBridgeImpl.swift` (Citadel SSH/SFTP bridge with `HostKeyDecisionBox` — BUG-016, `algorithms: .all`, blank `remoteDir` normalization, `S_IFMT == 0x8000` regular-file check — BUG-019, MD5 fingerprints — BUG-011, and non-fatal `try?` modification-time preservation + `IosDownloadItem` `mtimeSec` without extra `STAT` round-trips — BUG-010 & BUG-031), `iosApp/PrivacyInfo.xcprivacy`, localized `iosApp/<lang>.lproj/InfoPlist.strings` (Section 6.9.7), `Assets.xcassets/AppIcon.appiconset/` (`Contents.json` + lossless Pillow `AppIcon-1024.png`: square, opaque, no alpha, **not** pre-rounded — Section 6.9.6), and `ToyCollection/run-on-device.sh` (`chmod +x`, Section 6.9.8) (Section 6.9).
- [x] 3.2: Add `../iosApp/iosApp.xcodeproj`, `xcuserdata/`, and `iosApp/Configuration/Local.xcconfig` to `ToyCollection/.gitignore` (Rule 10). `iosApp/build/` (the `xcodebuild -derivedDataPath build` output, including Swift package checkouts) is already covered by the existing `build/` and `**/build/` lines; check with `git status` after the first build.
- [x] 3.3: Link standalone simulator and device frameworks (note: the first link for each iOS target or after a dependency upgrade builds Kotlin/Native library caches silently for **10–20 minutes** — let it finish; `BUG-028` check: add `freeCompilerArgs += "-Xpartial-linkage-loglevel=ERROR"` inside `iosTarget.binaries.framework { ... }` (Section 6.2.2) before you run the command below. Pass: both links succeed. Fail: a link stops with a partial-linkage error; this means a library klib does not match (for example an old `gepetto-utils`); fix the dependency, do not remove the flag. If both links pass, keep the flag permanently. Remove it only if it fails on a third-party library that you cannot fix; log that in Section 9):
  ```bash
  cd ~/valdetaro/ToyCollection
  ./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64 :composeApp:linkDebugFrameworkIosArm64
  ```
- [x] 3.4: Run `xcodegen` in `ToyCollection/iosApp` and build the simulator `.app` bundle via `xcodebuild` (resolving the `Citadel` Swift package and compiling `IosSftpBridgeImpl.swift`):
  ```bash
  cd ~/valdetaro/ToyCollection/iosApp
  xcodegen
  xcodebuild -project iosApp.xcodeproj -scheme iosApp \
             -destination 'platform=iOS Simulator,name=iPhone 17' \
             -configuration Debug -derivedDataPath build build
  ```

### Phase 4: Simulator & iPhone 16 Verification
- [x] 4.1: Boot the iPhone 17 simulator, install `iosApp.app`, and launch `com.gepetto.slotcarscollection`.
- [x] 4.2: Verify initial database setup and startup HTTP web sync:
  - Confirm `toydb.db` and `data/` exist in `Library/Application Support/` inside the simulator app container (`ls "$(xcrun simctl get_app_container booted com.gepetto.slotcarscollection data)/Library/Application Support"`), and that `data/` is excluded from backup (`xattr -l` on the folder shows `com.apple.metadata:com_apple_backup_excludeItem`).
  - Confirm startup HTTP sync downloads `category_settings.json`, `carmaker.json`, and the category toy lists from `https://gepetto.club/database/` and populates the Dashboard. The toy count, total spent, estimated value, and category cards must be the same as on Desktop with the same Web Server URL (the numbers change when the server data changes, so do not compare with fixed numbers).
- [ ] 4.3: Verify Navigation & Screens:
  - Home screen banner links (**Your Collection**, **Dashboard**, **Info**).
  - Dashboard -> Category Explorer (Slot Cars, Model Trains, Static Models, Model Kits, Others): verify search bar, maker filter chips, scale filter chips, reference number placeholder badges (`renderTextBitmap`), and lazy on-demand HTTP photo downloads (`SyncImage`).
  - Toy Detail screen: verify primary photo, specifications, secondary photos gallery, full-screen image carousel popup (`GcFullImagePopup`, which shows `GcFullImageCarousel` — the Step 0.3 fix location; verify the top-right `✕` close button is reliably tappable in both portrait and landscape despite the iPhone 16/17 status bar band), Edit Toy bottom sheet, and Add Toy screen.
  - Makers Directory & Maker Detail screen: verify 198 manufacturers, maker logo/factory photo hydration, associated toys grid, Edit Maker (including cascading maker rename), and Add Maker.
- [ ] 4.4: Verify Settings Tabs (including Full SFTP Server Sync):
  - **General**: Light / Dark / System theme toggle; live Language selector across all 6 languages (`en`, `pt`, `fr`, `es`, `it`, `de`); Collection Title editing. Verify Data Directory picker is hidden on iOS.
  - **System language after restart (BUG-008)**: with the simulator in English, select German in the app, stop and relaunch the app, select the System language entry: the UI and Info screens must be in English.
  - **Backup & Restore**: Test **Back Up Collection** (exports `.zip` via iOS Files picker), **Restore Collection** (imports `.zip` via iOS Files picker), and **Reset Database** (`DangerZoneCard`). Also restore on iOS a backup made on **Desktop**, and restore on Desktop a backup made on iOS (photos and modification times must match).
  - **Photo picker (BUG-009 & BUG-018)**: add both a HEIC photo (simulator: drag a `.heic` file into Photos; device: any camera photo — saved file must be `.jpg` JPEG) and a PNG image (such as a screenshot or manufacturer logo — saved file must preserve `.png` format) to a toy/maker and confirm both render in the app.
  - **Server Sync**:
    - Test **Save & Check Web Updates** and **Create Pages** (`.html` export).
    - Test **SFTP Server Sync**: enter SFTP host, port, username, password, and remote folder (test both a custom subfolder and a blank `remoteDir` — BUG-019); tap **Test SFTP Connection** and verify the interactive host-key fingerprint approval dialog (`ToyDbHostKeyValidator` -> `onHostKeyUnverified`, including waiting >10s before tapping Accept to confirm `withHostKeyRetry` succeeds — BUG-019). The fingerprint must be the same MD5 colon-hex value that Desktop shows for the same server (BUG-011). Test **Upload to Cloud** and **Download from Cloud** differential plan calculation and file transfers.
    - **Timestamp round trip (BUG-010)**: after a full upload, open the download plan: it must list only the JSON files (no "Newer Timestamp" or "Size Changed" for photos). After a full download, the upload plan must list only the JSON files.
  - **Categories**: Test adding, editing, and deleting a custom category.
- [ ] 4.5: Verify Info Screen Tabs:
  - Check all 8 tabs (`About`, `Your Collection`, `General`, `Backup & Restore`, `Server Sync`, `Categories`, `Privacy Policy`, `Terms of Use`) across languages, including the **SFTP Server Setup Guide** button on the `Server Sync` tab, and confirm no raw HTML comment tags (`<!--`) or broken markdown symbols appear.
- [ ] 4.6: Verify Dark Mode (`Cmd + Shift + A`), Landscape orientation (`Cmd + Left/Right Arrow` — switches bottom bar to side navigation rail), safe-area insets (Dynamic Island & home indicator), software keyboard (`imePadding`), and iPad simulator layout.
- [x] 4.6a: **Help text for iOS (Rev 5 & Rev 6)**. `InfoScreen.filterPlatformContent` treats iOS like Android (`<!-- android -->` sections show on iOS), so change the text, not the filter. In all 6 languages (`en`, `de`, `es`, `fr`, `it`, `pt`), ASD-STE100, no LaTeX (workspace Rules 6 and 16):
  - `<lang>_your_collection.md`, "Step 2": the bullet "**Android**: The application manages data storage automatically..." becomes "**Android and iOS**: ...".
  - `<lang>_sftp_setup.md`: clarify `* **Password** (or SSH Key on Desktop): ...` since SSH key authentication is Desktop-only (`SftpSetupScreen.kt` does not apply `filterPlatformContent`). (Note: per owner decision OD-3 = `(C)`, `<lang>_server_sync.md` needs no `https://`-only restriction note because `NSAllowsArbitraryLoads: true` permits `http://` Web Server URLs on iOS too.)
  - Confirm in the Info screen and SFTP Setup screen on iOS and Desktop that the new text shows and no `<!--` tag shows.
- [x] 4.7: Update `ToyCollection/.docs/HOW_IT_WORKS.md`, `ToyCollection/README.md`, `ToyCollection/.agents/TODO.txt`, and `~/valdetaro/.agents/AGENTS.md` to document the iOS target and build commands.
- [x] 4.8: Physical **iPhone 16** verification (with code owner):
  - Copy `~/valdetaro/FunHouse/iosApp/Configuration/Local.xcconfig` (it holds only `DEVELOPMENT_TEAM`) to `ToyCollection/iosApp/Configuration/Local.xcconfig` (Section 3.2 item 1).
  - Prepare the iPhone (Developer Mode, trust, `xcrun devicectl list devices`), then run `./run-on-device.sh` from `~/valdetaro/ToyCollection/` (Section 3.2 & Section 6.9.8 — auto-detects the UDID via `-destination "id=<UDID>"`, builds with `-allowProvisioningUpdates -allowProvisioningDeviceRegistration`, logs progress during the 10–20 min first-time Kotlin/Native cache build, installs, and launches).
  - Verify startup sync, photo hydration, photo picker (`PHPickerViewController`), backup/restore document picker, SFTP connection test & sync, dark/light mode, portrait/landscape, and persistence across app restarts.

### Phase 5: Analytics (`gcadslib` iOS Analytics Bridge — Shared with FunHouse Phase 5A)
- [ ] 5.1: **Note on `gcadslib 0.4.5` vs Analytics**: `IosAdsBridge` in `gcadslib 0.4.5` (FunHouse Phase 5B) is **AdMob-only** (interstitial, rewarded, banner), while `AnalyticsTracker` in `ads-lib/src/iosMain/kotlin/club/gepetto/ads/Actuals.ios.kt` is still a no-op. Because Toy Collection has **zero ads**, do **not** add `Google-Mobile-Ads-SDK`, `UserMessagingPlatform`, `NSUserTrackingUsageDescription`, or `SKAdNetworkItems` to `ToyCollection/iosApp`. Once FunHouse Phase 5A adds an iOS Firebase Analytics bridge to `GepettoLabs/ads-lib` (`gcadslib 0.4.6+`), wire `FirebaseAnalytics` (`GoogleService-Info.plist`) in `ToyCollection/iosApp` via a thin registration helper in `../composeApp/src/iosMain/kotlin` (following `FunHouse/composeApp/src/iosMain/kotlin/IosAdsSetup.kt` — **never** use `export(libs.gepetto.adslib)` in `build.gradle.kts`, which fails framework linking with `Undefined symbols` on `Context`-taking functions).

### Phase 6: App Store Connect & Distribution
- [ ] 6.1: Register App ID `com.gepetto.slotcarscollection` in the Apple Developer Portal / App Store Connect.
- [ ] 6.2: Capture simulator screenshots (`Cmd + S`) on 6.9" iPhone (iPhone 17 Pro Max) and 13" iPad Pro.
- [ ] 6.3: Update `composeResources/files/<lang>_privacypolicy.md` and `<lang>_terms.md` in all 6 languages so they cover the App Store and iOS, not only Google Play and Android (Section 4.2 item 7; ASD-STE100; no LaTeX). Ask the owner to update the published Privacy Policy page too.
- [ ] 6.4: Complete App Store Connect metadata, Age Rating (4+), Privacy Nutrition Labels ("Data Not Collected" while `gcadslib` analytics are empty on iOS, FunHouse BUG-022), App Review ATS note for `NSAllowsArbitraryLoads: true` (Section 4.2 item 6), and Privacy Policy URL.
- [ ] 6.5: Before each upload, confirm `MARKETING_VERSION` / `CURRENT_PROJECT_VERSION` in `../iosApp/project.yml` match `libs.versions.toml` (Section 4.1). Create the Release Archive in Xcode and upload to TestFlight.

---

## 8. Living Document Changelog

| Date | Author / Agent | Summary of Changes |
|---|---|---|
| 2026-11-30 | Planning Agent | **Rev 1**: Created comprehensive living plan `ToyCollection/.agents/IOS_PORT_PLAN.md` based on a full codebase audit of `ToyCollection` (v3.0.41 / code 241) and lessons learned from `FunHouse/.artifacts/IOS_PORT_PLAN.md` (Revs 1–13). Designed native iOS SQLite cinterop driver (`IosToyDatabase`), streaming zlib ZIP `BackupArchive.ios.kt`, `UIDocumentPickerViewController` `BackupFileHelper.ios.kt`, `PHPickerViewController` `rememberImagePicker`, Skia `renderTextBitmap` fix (BUG-001), iOS sandbox container UUID re-binding (BUG-003), and XcodeGen `iosApp` project specification. |
| 2026-11-30 | Planning Agent | **Rev 2**: Per owner requirement for **full SFTP support on iOS**, replaced the SFTP stub/UI gating with a complete native iOS SFTP implementation: `IosSftpService` (`isSupported = true`) in Kotlin paired with `IosSftpBridgeImpl.swift` using the pure-Swift **Citadel** (`SwiftNIO` SSH + SFTP + Apple `CryptoKit`) package via Swift Package Manager in `../iosApp/project.yml`. Supports password authentication, interactive host-key SHA-256 fingerprint verification dialog (`ToyDbHostKeyValidator`), recursive remote directory creation, differential upload/download plan calculation (`calculateUploadPlan` / `calculateDownloadPlan`), and batch upload/download with progress callbacks and `idleTimerDisabled`. |
| 2026-11-30 | Review Agent | **Rev 3**: Reviewed the plan against the current code (no code commits after Rev 2; versions and library pins unchanged and correct), the working FunHouse iOS port, the GepettoLabs sources, and the Citadel 0.12.1 sources. Changes: (1) one consolidated Gradle iOS block; `iosMain` from the default hierarchy (`getByName`, not `by creating`); `ktor-client-darwin` marked as already transitive. (2) `renderTextBitmap` default `textSize` 64f -> 120f (library default). (3) `LocaleHelper` reads the device language from `NSGlobalDomain` (BUG-008). (4) Photo picker requests `public.jpeg` and writes to the temp folder (BUG-009). (5) ZIP design fixed (DEFLATE, flag `0x0808`, data descriptors, ZIP64 when needed); `isValidPhotoName` moved to `commonMain`. (6) `BackupFileHelper`: main-thread UIKit, move instead of copy, documented contract difference. (7) SFTP: modification times kept on upload/download (BUG-010); MD5 colon-hex fingerprints like `sshj` (BUG-011); chunked upload. (8) Citadel pinned `exactVersion: 0.12.1`, deployment target iOS 17.0 (BUG-012), `SWIFT_VERSION 5.0`, `NSAllowsLocalNetworking`, `OTHER_LDFLAGS` as in FunHouse. (9) `Main.kt` path fixed to `iosMain/kotlin/Main.kt` and one-time setup guard. (10) New Section 6.10 iOS unit tests. (11) App icon, `InfoPlist.strings` texts, privacy policy update, version sync, owner decisions OD-1/OD-2 (Section 4.3). Correction to the review: `NIOSSHPublicKey.write(to:)` is public in Citadel's NIOSSH fork, so the Rev 2 fingerprint code compiled; only its format was changed. |
| 2026-11-30 | Review Agent | **Rev 3.1**: Recorded owner decisions. OD-1: iOS display name `Toy Collection`. OD-2: data in `Library/Application Support/` (not `Documents/`), with `data/` (photos and `.html` pages) excluded from iCloud backup by `NSURLIsExcludedFromBackupKey` on every launch; `toydb.db` stays in iCloud backup. Updated Sections 4, 5.2, 6.5.1 (`userHomeDirectory` = `NSHomeDirectory()`), 6.8, Step 4.2 and BUG-003. |
| 2026-11-30 | Review Agent | **Rev 4**: Compiler- and source-verified all Kotlin/Native 2.4.21 `cinterop`, ObjC/Swift export, and Citadel `0.12.1` snippets against the live codebase and local macOS `arm64` toolchain (`cinterop`, `kotlinc-native`, `xcrun swiftc -typecheck`). Fixes: (1) Added required `import cnames.structs.sqlite3` and `import cnames.structs.sqlite3_stmt` in `IosDatabase.ios.kt` (BUG-015). (2) Replaced nested `(Boolean) -> Unit` callback in `IosSftpBridge` (which exports `KotlinUnit` instead of `Void` in ObjC/Swift) with `interface IosHostKeyDecision` + Swift `HostKeyDecisionBox` and non-blocking coroutine launch (BUG-016). (3) Replaced `export JAVA_HOME="$(/usr/libexec/java_home -v 21)"` in `project.yml` `preBuildScripts` with native-architecture `pick_jdk21` so `x86_64` Rosetta JDK 21 cannot crash `cinterop` JNI on Apple Silicon (BUG-017), and aligned `project.yml` permission strings with `en.lproj/InfoPlist.strings`. (4) Expanded `ImageResolver.ios.kt` photo picker to support `public.png`, `public.jpeg` (HEIC conversion), `com.compuserve.gif`, and `UIImage.imageWithData` + `UIImageJPEGRepresentation` fallback (BUG-018). (5) Hardened Citadel `0.12.1` SFTP for `algorithms: .all`, blank `remoteDir` (`"."` / bare filename instead of `"/"`), `withHostKeyRetry` auto-retry on Citadel's 10-second handshake timeout when prompting for a new host key, and `CollectionWriteLock` + `db.transaction` + Coil cache eviction in `downloadData` (BUG-019). (6) Specified verified `platform.zlib` C-interop rules (`addressOf(0)` empty-array guard, 64-bit `uLong` `crc32`, little-endian Okio methods, `NSCalendar` MS-DOS timestamps) in Section 6.6.1 and `idleTimerDisabled` + UIKit z-order notes in Section 6.6.2 (BUG-020). (7) Replaced lossy JPEG app-icon flattening in Section 6.9.6 with lossless Python Pillow (`PIL.Image.alpha_composite`). |
| 2026-11-30 | Review Agent | **Rev 5**: Reviewed against the current code (no code commits since Rev 1; working tree clean; versions, pins, paths, line numbers and all 23 `expect` declarations match) and the Citadel 0.12.1 source (latest tag, `.iOS(.v17)`, `connect(...algorithms:)`, `SSHAlgorithms.all`, `loginTimeout: .seconds(10)` in `ClientSession.swift:172`, `SFTPClient` method names). Changes: (1) `ImageResolver.ios.kt` uses the Android lookup with no folder listing (BUG-022). (2) New Step 1.3a: placeholder iOS actuals so `compileKotlinIosSimulatorArm64` is a gate from Phase 1; `cinteropSqlite3IosSimulatorArm64` gate in Step 1.3. (3) New owner decision OD-3 (public `http://` Web Server URLs; `base_url` is restored from backups) and Step 3.0a (BUG-023). (4) New Step 4.6a: iOS help text in `<lang>_your_collection.md` and `<lang>_server_sync.md`. (5) New Section 2.3 (JDKs on the owner's Mac); `pick_jdk21` falls back to Android Studio's JBR with a warning, else stops with an error; removed the unverified "JDK 25 fails" claim (BUG-017). (6) Section 3.2 / Step 4.8: iPhone 16 preparation (Developer Mode, trust, `xcrun devicectl list devices`) and `Local.xcconfig` copied from FunHouse. (7) New Section 5.3: intentional iOS differences from Android. (8) `IosSqlCursor.getString` returns `"5.0"` like Android/Desktop. (9) Step 4.2 compares Dashboard numbers with Desktop instead of fixed counts. (10) Clear analytics wording in 6.4.1. Android/Desktop blank SFTP Remote Folder bug recorded as BUG-021 (fixed outside this plan). |
| 2026-11-30 | Review Agent | **Rev 6**: Post-commit `385276d` & deep compiler/runtime audit against `ToyCollection`, `FunHouse` (`99949da`), `GepettoLabs`, and Kotlin/Native 2.4.21 + Xcode 27.2 toolchains. Changes: (1) Recorded owner decision **OD-3 = (C)**: allow `http://` everywhere via `NSAllowsArbitraryLoads: true` in `../iosApp/project.yml` **without** `NSAllowsLocalNetworking` (which causes iOS 10+ to silently ignore `NSAllowsArbitraryLoads`, BUG-023). (2) Synced with commit `385276d`: replaced duplicate `remotePathFor` in `IosSftpService.kt` with shared `sftpRemotePath`/`sftpRemoteListDir`, updated BUG-021 & Section 5.3, and scheduled moving `SftpRemotePathTest.kt` to `commonTest` (Step 1.9). (3) Fixed compile error `repository.getSftpConfig()` -> `readApprovedFingerprints(repository)` (`getSftpApprovedFingerprintsSetting()`), fixed `withHostKeyRetry` >10s host-key timeout race by retaining and joining `promptJob` on `Dispatchers.Main` & rethrowing `CancellationException`, and resolved `getString(...)` templates on `Dispatchers.Main` instead of calling `runBlocking` per file on Swift's cooperative pool (BUG-024). (4) Fixed `pick_jdk21` in `project.yml` (`java_home -a arm64 -v 21` returned JDK 25 `zulu-25.jdk` on this Mac without `'version "21\.'`, BUG-025) and documented `gradle-daemon-jvm.properties` (`toolchainVersion=21`) in Section 2.3. (5) Added complete verified code blocks for `renderTextBitmap` (`PlatformSupport.ios.kt`), `inflateStreamRaw` + conditional ZIP64 `0x0001` ordering (`BackupArchive.ios.kt`), and `BackupFileHelper.ios.kt` (creating `tmp/backup` & `NSCachesDirectory` parent dirs and handling iPadOS sheet swipe dismissal via `UIAdaptivePresentationControllerDelegateProtocol`, BUG-026). (6) Added `-allowProvisioningDeviceRegistration` to iPhone 16 `xcodebuild` command (from FunHouse `99949da`), fixed SFTP `S_IFMT == 0x8000` regular-file bitmask & JSON `isRegularFile` filter, added `rememberUpdatedState` in `rememberImagePicker`, added `.addLastModifiedToFileCacheKey(true)` in `Main.kt`, added `GcFullImagePopup` `✕` safe-area check (Step 4.3 / Step 0.3), updated Step 4.6a (`<lang>_sftp_setup.md`), corrected counts (`toys` 38 columns, 23 existing `expect`s), and added Step 1.10 fixing `danger_zone_failed` `%1` -> `%1$s` across all 6 `strings.xml` files (BUG-027). |
| 2026-12-03 | Review Agent | **Rev 7**: Post-FunHouse-completion (`0f5eb57`..`a15f15f`) & `GepettoLabs` (`37ddcfcf6a`) audit + unstaged `libs.versions.toml` alignment + compiler verification (`kotlinc-native 2.4.21`, `swiftc -typecheck`). Changes: (1) Updated pins to match unstaged `ToyCollection/gradle/libs.versions.toml` (`gepetto-utils = 2.1.4`, `gcadslib = 0.4.5`, `uiToolingPreview`/`uiToolingVersion = 1.13.1`, Gradle `9.9.3`) and documented **mandatory** `gepetto-utils 2.1.4` + `gcadslib 0.4.5` upgrade fixing the `Gepetto Utils` space-in-`unique_name` `IrLinkageError` crash on iOS (`BUG-028`), plus `-Xpartial-linkage-loglevel=ERROR` verification in Step 3.3. (2) Added Step 1.0 / Section 6.2.0 adding `foojay-resolver-convention` to `../settings.gradle.kts` and `toolchainVendor=JETBRAINS` to `gradle/gradle-daemon-jvm.properties` (preventing Gradle from picking `x86_64` Rosetta `zulu-21.jdk` on Apple Silicon), fixed `-maxdepth 3` -> `-maxdepth 6` in Section 2.2, and updated `pick_jdk21` in `project.yml` to use `find` and prefer JetBrains Runtime 21 (`BUG-029`). (3) Clarified Phase 5 / Section 6.1: `IosAdsBridge` in `gcadslib 0.4.5` is AdMob-only while Toy Collection has **no ads** (`AnalyticsTracker` is still a no-op on iOS), and documented never exporting `libs.gepetto.adslib` in the Xcode framework. (4) Added Section 6.9.8 `ToyCollection/run-on-device.sh` (from `FunHouse/run-on-device.sh`), UDID `-destination "id=<UDID>"` targeting, and the 10–20 minute silent first-link Kotlin/Native cache warning. (5) Added complete, compiler-verified `BackupArchive.ios.kt` in Section 6.6.1 fixing Local File Header `versionNeededToExtract = 20` (preserving 16-byte Data Descriptors per APPNOTE 4.3.9.2), bounded `readCompressedChunk`, `createDirectories(targetDir)`, explicit `kotlinx.cinterop` imports avoiding `ByteVar` ambiguity, and non-`suspend` `idleTimerDisabled` (`BUG-030`). (6) Hardened `IosSftpBridgeImpl.swift` & `IosSftpService.kt` with non-fatal `try?` on `setAttributes`, `IosDownloadItem(..., mtimeSec)` eliminating ~1,500 redundant `STAT` calls during download, and `promptJob?.cancel()` on `CancellationException` (`BUG-031`). (7) Added `SAVEPOINT` nested-transaction support (`transactionDepth`) to `IosToyDatabase` in Section 6.3.2 and `IosToyDatabaseTest` in Section 6.10 (`BUG-032`). |
| 2026-12-03 | Review Agent | **Rev 8**: Reviewed against the current code (`a07e30b`), FunHouse (`a15f15f`), `GepettoLabs` (`37ddcfcf6a`) and the installed Xcode 27.2 / iOS 26.5 simulators. Versions, the 23 `expect` declarations, cited line numbers and the `sftpRemotePath` helpers all match. Changes: (1) The `gepetto-utils 2.1.4` / `gcadslib 0.4.5` / `uiTooling 1.13.1` bumps are committed (`a07e30b`), not unstaged; wording fixed in the header, Sections 1 and 6.1, Step 6.2.1 and Step 1.1. (2) Section 6.2.0 and Step 1.0 now use only `./gradlew updateDaemonJvm --jvm-version=21 --jvm-vendor=jetbrains`, with the expected result and a gate (the old Step 1.0 asked for download URLs that the FunHouse file does not have). (3) Step 3.3 and Section 6.2.2: removed the invalid `-Pkotlin.native.linkArgs`; added clear pass/fail and keep/remove rules for `-Xpartial-linkage-loglevel=ERROR`. (4) Section 0 Rule 6 now names the two code samples that Rev 7 checked with a compiler. (5) Table of contents link for 6.2 fixed. (6) Step 0.3 and Step 4.3 explain `GcFullImageCarousel` vs `GcFullImagePopup`. (7) Step 1.6 gives the path of the existing `ToyCollectionAnalyticsTest.kt` (`desktopTest`) and a gate. (8) `BUG-028` source is `GepettoLabs` `37ddcfcf6a` (FunHouse's plan has no entry for it). |
| 2026-12-03 | Execution Agent | **Phases 1–3 executed, Phase 4 started**: All Phase 1 and 2 files from Section 6 created; `iosMain` accessor fix (BUG-033). Gates: Desktop, Android, Web compile and `desktopTest` pass; `compileKotlinIosArm64`/`IosSimulatorArm64` pass; `iosSimulatorArm64Test` 22 tests pass (`IosToyDatabaseTest`, `BackupArchiveIosTest` with a JVM-written fixture, and the 4 `commonTest` classes). `-Xpartial-linkage-loglevel=ERROR` kept on the framework; both frameworks link (BUG-034). `../iosApp` created with `xcodegen`; `xcodebuild` simulator build succeeds; app launches on the iPhone 17 Pro simulator (Step 4.1). Help text for iOS (Step 4.6a) done. Step 4.2 checked (1,670 toys and 201 makers synced; `data/` has the backup-exclude flag). Step 4.7 docs updated. Step 4.8 iPhone 16 test done by the code owner. Open: Steps 4.3–4.6 manual simulator checks, Phases 5–6. Seen on first launch: the welcome text shows `Gepetto\'s` with a backslash (not yet checked on other platforms). Nothing committed. |

---

## 9. Bug, Blocker & Issue Tracker

| ID | Module / Component | Description | Status | Workaround / Resolution |
|---|---|---|---|---|
| BUG-001 | `gepetto-utils` / `ExplorerScreen` & `MakerDirectoryScreen` | `club.gepetto.composeutils.textAsBitmap` on iOS (`Actuals.ios.kt:48`, still unchanged in `gepetto-utils 2.1.4`) is a 1x1 blank `ImageBitmap(1, 1)` stub. Toy cards without a photo and maker cards without a logo would show blank squares instead of the reference number or maker name. | Documented & Solved in Plan (Step 1.8) | Implement `renderTextBitmap` in `PlatformSupport.ios.kt` using `org.jetbrains.skia.Bitmap` / `Canvas` / `Font` (the exact Skia code from `TextAsBitmap.desktop.kt`), and use it in `ExplorerScreen.kt` and `MakerDirectoryScreen.kt`. |
| BUG-002 | `IosSftpService` / `sshj` on iOS | `com.hierynomus:sshj` (used by Desktop and Android for SFTP) is a JVM-only library (`java.net.Socket`, `java.security.*`) and cannot compile for Kotlin/Native iOS. | Documented & Solved in Plan (Rev 2, Step 2.3 & 3.1) | Implement `IosSftpService` (`isSupported = true`) in Kotlin with `IosSftpBridge`, backed in Swift (`IosSftpBridgeImpl.swift`) by the pure-Swift **Citadel** (`SwiftNIO` SSH/SFTP + `CryptoKit`) package via Swift Package Manager in `../iosApp/project.yml`. |
| BUG-003 | `Main.kt` (iOS Sandbox) | On iOS, the app sandbox container UUID (`/var/mobile/Containers/Data/Application/<UUID>/Library/Application Support`) changes on every Xcode rebuild or app update. Storing `data_path` once in SQLite `app_settings` only when empty causes stale paths on subsequent launches. | Documented & Solved in Plan (Step 2.5) | Always update `repository.setDataPathSetting(dataPath)` and `ImageResolverConfig.imagesPath = dataPath` to the current `$basePath/data` directory on every iOS startup in `MainViewController()`. |
| BUG-004 | Preemptive from FunHouse (BUG-011) | Compose Multiplatform 1.12.2 and Lifecycle 2.11.x do not publish `iosX64` artifacts. | Preempted in Plan (Step 1.3) | Declare only `iosArm64()` and `iosSimulatorArm64()`. |
| BUG-005 | Preemptive from FunHouse (BUG-026) | Compose Multiplatform aborts on iOS launch if `CADisableMinimumFrameDurationOnPhone` is missing from `Info.plist`. | Preempted in Plan (Step 3.1) | Include `CADisableMinimumFrameDurationOnPhone: true` in `../iosApp/project.yml`. |
| BUG-006 | Preemptive from FunHouse (BUG-032 & BUG-033) | In Kotlin 2.4.21, `embedAndSignAppleFrameworkForXcode` embeds `<project name>.framework` into `Frameworks/`. Setting `isStatic = true` breaks simulator installation (`Failed to iterate on macho slices`), and setting `baseName = "ComposeApp"` breaks `dyld` on case-sensitive iOS filesystems. | Preempted in Plan (Step 1.3 & 3.1) | Use `baseName = "composeApp"` and `isStatic = false`, and `import composeApp` in Swift. |
| BUG-007 | `ToyCollectionAnalytics.kt` | `getFirstInstallEventLiteral("iOS")` and `getMainLoadEventLiteral("iOS")` had no `"iOS"` branch; `getMainLoadEventLiteral` fell back to `"toy_collection_desktop_home_impression_MAC"`. | Documented & Solved in Plan (Step 1.6) | Add `"iOS"` branch mapping to `"toy_collection_mobile_new_installation"` and `"toy_collection_mobile_home_impression"`. |
| BUG-008 | `LocaleHelper.ios.kt` | `setAppLocale` saves `AppleLanguages` in the app's `NSUserDefaults`, which persists. On the next launch `NSLocale.preferredLanguages.first()` returns the last in-app language, so `getSystemLanguageCode()` (System language entry, Info and SFTP help screens) shows the wrong language. | Documented & Solved in Plan (Rev 3, Step 1.5) | Read the device language from `persistentDomainForName(NSGlobalDomain)["AppleLanguages"]`; fall back to `preferredLanguages`. Test in Step 4.4. |
| BUG-009 | `ImageResolver.ios.kt` photo picker | iPhone camera photos are HEIC. Loading `"public.image"` saves HEIC bytes with a `.jpg` name; Coil/Skia, Android, Desktop and the generated website cannot reliably show them. | Documented & Solved in Plan (Rev 3, Step 1.7) | Request `"public.jpeg"` so iOS converts the photo; write to `NSTemporaryDirectory()/picker/`. |
| BUG-010 | `IosSftpBridgeImpl.swift` | `sshj` `put`/`get` keep file modification times (`preserveAttributes = true`); Rev 2 Citadel code did not. Upload/download plans compare times, so every file would show as changed after each sync. | Documented & Solved in Plan (Rev 3, Step 3.1) | After upload, `sftp.setAttributes(at:to:)` with the local time; after download, set the local `modificationDate` to the remote time. Test in Step 4.4. |
| BUG-011 | `IosSftpBridgeImpl.swift` | Rev 2 used OpenSSH `SHA256:<base64>` fingerprints; `sshj` (Android/Desktop) uses MD5 colon-hex. The same server would show different fingerprints on different platforms. | Documented & Solved in Plan (Rev 3) | `Insecure.MD5` of the key blob, lowercase hex pairs joined by `:`. |
| BUG-012 | `../iosApp/project.yml` | Citadel 0.12.1 (latest, checked 2026-11-30) declares `.iOS(.v17)`; Rev 2 used deployment target iOS 16.0 and `from: 0.7.0`, so package resolution would fail or pick a different version on each clean build. | Documented & Solved in Plan (Rev 3, Step 3.1) | Deployment target `17.0`; `exactVersion: 0.12.1`. |
| BUG-013 | `../composeApp/build.gradle.kts` | Rev 2 had two different iOS target blocks (6.2.2 and 6.3.1) and `val iosMain by creating { dependsOn(commonMain) }`, which fails because the Kotlin 2.4 default hierarchy already creates `iosMain`. | Documented & Solved in Plan (Rev 3, Step 1.3) | One block in Section 6.2.2; `sourceSets.getByName("iosMain")`. |
| BUG-014 | `PlatformSupport.kt` (`renderTextBitmap`) | Rev 2 default `textSize = 64f`; the library `textAsBitmap` default is `120F` and the call sites pass no size, so badges would shrink on Android, Desktop and Web. | Documented & Solved in Plan (Rev 3, Step 1.8) | Default `120f`. |
| BUG-015 | `IosDatabase.ios.kt` (`sqlite3` cinterop) | `cinterop` on `sqlite3.def` places opaque C forward-declared structs `sqlite3` and `sqlite3_stmt` in `cnames.structs.*`, not `com.gepetto.toydb.sqlite3.*`. Without importing `cnames.structs.*`, `IosDatabase.ios.kt` fails to compile (`unresolved reference 'sqlite3'`). | Verified & Solved in Plan (Rev 4, Step 1.4) | Add `import cnames.structs.sqlite3` and `import cnames.structs.sqlite3_stmt` in `IosDatabase.ios.kt` (Section 6.3.2). |
| BUG-016 | `IosSftpService.kt` / `IosSftpBridgeImpl.swift` | In Kotlin/Native 2.4.21 ObjC export, a nested function parameter `decisionCallback: (Boolean) -> Unit` inside `verifyHostKey` exports with return type `ComposeAppKotlinUnit *` instead of `Void`, causing Swift's `@escaping (KotlinBoolean) -> Void` to fail `IosSftpBridge` protocol conformance (`swiftc` error). | Verified & Solved in Plan (Rev 4, Step 2.3 & 3.1) | Define `interface IosHostKeyDecision { fun decide(accepted: Boolean) }`, launch a non-blocking coroutine in Kotlin, and pass a Swift `HostKeyDecisionBox` (`NSObject, IosHostKeyDecision`) (Sections 6.7.2 & 6.9.4). |
| BUG-017 | `../iosApp/project.yml` (`preBuildScripts`) | On Apple Silicon Macs with an `x86_64` JDK 21 installed in `/Library/Java/JavaVirtualMachines`, bare `/usr/libexec/java_home -v 21` selects `x86_64`, crashing Kotlin/Native `cinterop` with `UnsatisfiedLinkError: libkotlinxcinteropjvmcallbacks.dylib ... (have 'arm64', need 'x86_64')`. | Verified & Solved in Plan (Rev 4, Step 3.1; Rev 5 fallback) | Use the `pick_jdk21` shell helper in `project.yml` `preBuildScripts` to match both `uname -m` (`arm64`) and JDK 21 across `java_home -a`, `~/.gradle/jdks/`, and `/Library/Java/JavaVirtualMachines/`; then Android Studio's JBR with a warning; else stop with an error (Sections 2.1, 2.3 & 6.9.1). Rev 4 also said JDK 25 fails ("major version 69"); this was not verified and the owner builds with JBR 25 every day, so Rev 5 removed it. |
| BUG-018 | `ImageResolver.ios.kt` photo picker | PNG screenshots and GIF/PNG manufacturer logos do not conform to `public.jpeg` on `NSItemProvider`, so requesting only `public.jpeg` fails silently (`onResult(null)`). | Verified & Solved in Plan (Rev 4, Step 1.7) | Check `public.png`, then `public.jpeg` (converts HEIC), then `com.compuserve.gif`, with a `public.image` -> `UIImage.imageWithData` -> `UIImageJPEGRepresentation(it, 0.92)` fallback (Section 6.5.3). |
| BUG-019 | `IosSftpService.kt` & `IosSftpBridgeImpl.swift` | (1) Default Citadel algorithms omit RSA / older DH groups used by many NAS/home SFTP servers; (2) blank `remoteDir` produced `"/$fileName"` (filesystem root `/`) and `listDirectory(atPath: "")`; (3) Citadel 0.12.1 hardcodes a 10s SSH handshake `loginTimeout` (`ClientSession.swift:170`), timing out if the user takes >10s on the host-key dialog; (4) `downloadData` ran ~1,567 row imports outside `CollectionWriteLock` / `db.transaction` and left stale images in Coil cache. | Verified & Solved in Plan (Rev 4, Step 2.3 & 3.1) | Pass `algorithms: .all`; normalize blank `remoteDir` to `"."` / bare `fileName`; add `withHostKeyRetry` + refreshed `approvedFingerprints`; wrap SFTP JSON imports in `CollectionWriteLock.mutex.withLock { db.transaction { ... } }` and clear Coil's memory/disk caches (Sections 6.7.2 & 6.9.4). |
| BUG-020 | `BackupArchive.ios.kt` & `BackupFileHelper.ios.kt` | On Kotlin/Native 64-bit iOS, `ByteArray(0).usePinned { it.addressOf(0) }` throws `ArrayIndexOutOfBoundsException`, `platform.zlib.crc32` takes `uLong` (`ULong`) and `CPointer<UByteVar>`, Okio `writeShort`/`writeInt` are big-endian (ZIP requires `*Le`), and large backup streaming can trigger iOS screen sleep. | Verified & Solved in Plan (Rev 4 & Rev 6, Step 2.1 & 2.2) | Guard empty inputs before `addressOf(0)`, pass `pinned.addressOf(offset).reinterpret<UByteVar>()` to `crc32`, use Okio `*Le` methods and `NSCalendar` MS-DOS date/time helpers, parse conditional ZIP64 `0x0001` fields in APPNOTE order, and set `idleTimerDisabled = true` during backup write (Sections 6.6.1 & 6.6.2). |
| BUG-021 | `AndroidSftpService.kt` & `DesktopSftpService.kt` (not iOS) | With a blank SFTP Remote Folder, remote paths were built as `"" + "/" + fileName` = `"/fileName"` (the server's root folder, not the SFTP home folder), and `sftp.ls("")` was used. | Fixed in commit `385276d` (2026-11-30) | Shared helpers `sftpRemotePath` / `sftpRemoteListDir` in `commonMain/.../service/SftpService.kt` + `SftpRemotePathTest.kt`; `IosSftpService` also uses them directly (Rev 6). |
| BUG-022 | `ImageResolver.ios.kt` (plan Rev 4) | `resolveImageUri` / `resolveBitmapUri` listed the whole `data/` folder on every missed lookup (case-insensitive fallback). With thousands of photos and on-demand downloads, each grid card would read the folder. | Documented & Solved in Plan (Rev 5, Step 1.7) | Same lookup as `ImageResolver.android.kt`: exact name, then `prefix + refNum + ext` for each extension. No listing. |
| BUG-023 | `../iosApp/project.yml` (App Transport Security) | `base_url` is a portable setting, so custom or restored `http://` Web Server URLs (such as `http://valdetaro.com/database/`) fail on iOS unless ATS allows them; furthermore, on iOS 10+, keeping `NSAllowsLocalNetworking` alongside `NSAllowsArbitraryLoads: true` causes iOS to silently ignore `NSAllowsArbitraryLoads` (`NSURLErrorDomain -1022`). | Decided & Solved in Plan (Rev 6, OD-3 = C, Step 3.1) | Set **only** `NSAllowsArbitraryLoads: true` under `NSAppTransportSecurity` in `../iosApp/project.yml` (omit `NSAllowsLocalNetworking`); provide brief ATS justification in App Store Connect (Step 6.4). |
| BUG-024 | `IosSftpService.kt` (plan Rev 4–5) | (1) Called non-existent `repository.getSftpConfig()`; (2) `withHostKeyRetry` launched `onHostKeyUnverified` without joining its `Job`, so Citadel's 10s handshake timeout aborted immediately while the host-key dialog was still open; (3) `catch (e: Exception)` swallowed `CancellationException`; (4) `onFileUploaded`/`onFileDownloaded` called `runBlocking { getString(...) }` ~1,500 times on Swift's cooperative pool (risking starvation and calling main-thread `UIScreen.mainScreen` off the main thread). | Verified & Solved in Plan (Rev 6, Step 2.3) | Read `repository.getSftpApprovedFingerprintsSetting()`, retain and `join()` `promptJob` on `Dispatchers.Main` before checking `newlyApproved`, rethrow `CancellationException`, and pre-resolve `getString` templates on `Dispatchers.Main` (Section 6.7.2). |
| BUG-025 | `../iosApp/project.yml` (`pick_jdk21`, plan Rev 4–5) | On macOS, `/usr/libexec/java_home -a arm64 -v 21` matches **21+** and returned `zulu-25.jdk` (JDK 25) on this Mac because the first check omitted `grep -q 'version "21\.'`. | Verified & Solved in Plan (Rev 6, Step 3.1) | Require `&& "$candidate/bin/java" -version 2>&1 | grep -q 'version "21\.'` on the `java_home` candidate in `pick_jdk21` (Section 6.9.1). |
| BUG-026 | `BackupFileHelper.ios.kt` (plan Rev 4–5) | Okio's POSIX `FileSystem.SYSTEM.sink(tempPath)` fails with `ENOENT` unless `NSTemporaryDirectory()/backup` is created first; `NSCachesDirectory` may not exist in a fresh container; and iPadOS form-sheet swipe-down dismissal invokes `presentationControllerDidDismiss` rather than `documentPickerWasCancelled`. | Verified & Solved in Plan (Rev 6, Step 2.2) | Create parent directories first and implement both `UIDocumentPickerDelegateProtocol` and `UIAdaptivePresentationControllerDelegateProtocol` in `BackupFileHelper.ios.kt` (Section 6.6.2). |
| BUG-027 | `composeResources/values*/strings.xml` | `<string name="danger_zone_failed">` in all 6 languages (`values`, `values-de`, `values-es`, `values-fr`, `values-it`, `values-pt`, line 364) uses untyped `%1` instead of `%1$s` (violates workspace Rule 6; leaves raw `%1` in UI on reset error). | Documented & Solved in Plan (Rev 6, Step 1.10) | Replace `%1` with `%1$s` across all 6 `strings.xml` files in Step 1.10. |
| BUG-028 | `gepetto-utils 2.1.3` / `gcadslib 0.4.2` (FunHouse commit `d73cf25`, GepettoLabs `37ddcfcf6a`) | `gepetto-utils 2.1.3` had `rootProject.name = "Gepetto Utils"` (with a space), producing `unique_name=Gepetto Utils\:gepetto-utils` in its klib manifest. Kotlin/Native splits `depends=` in Maven Central klib manifests on spaces, failing to link `gepetto-utils` into dependent klibs and crashing at runtime on iPhone with `kotlin.native.internal.IrLinkageError`. | Fixed Upstream & Pinned in Plan (Rev 7, Step 0.1 & 1.1) | Pin `gepetto-utils = 2.1.4` (`unique_name=GepettoUtils\:gepetto-utils`) and `gcadslib = 0.4.5` in `libs.versions.toml` (keep all 4 `club.gepetto` artifacts declared in `commonMain.dependencies` because `.module` files still reference `circum 2.1.1` / `gclog 0.1.1`), and verify framework link once with `-Xpartial-linkage-loglevel=ERROR` (Step 3.3). |
| BUG-029 | `../gradle/gradle-daemon-jvm.properties`, `settings.gradle.kts` & `project.yml` (`pick_jdk21`) | Without `toolchainVendor=JETBRAINS` in `gradle-daemon-jvm.properties` (and `foojay-resolver-convention` in `../settings.gradle.kts`), Gradle's daemon JVM resolver on Apple Silicon can ignore `JAVA_HOME` and select `/Library/Java/JavaVirtualMachines/zulu-21.jdk` (`x86_64` Rosetta), slowing builds and risking `cinterop` JNI architecture crashes; also `find ~/.gradle/jdks -maxdepth 3` missed macOS JDK paths at depth 6, and shell globs in `pick_jdk21` can fail on unmatched patterns in `zsh`. | Verified & Solved in Plan (Rev 7, Step 1.0 & 3.1) | Add `foojay-resolver-convention` to `../settings.gradle.kts`, set `toolchainVendor=JETBRAINS` + platform URLs in `gradle/gradle-daemon-jvm.properties` (Section 6.2.0), use `-maxdepth 6` in Section 2.2, and use `find ... -maxdepth 5` preferring `*jetbrains*21*` in `project.yml` `pick_jdk21` (Section 6.9.1). |
| BUG-030 | `BackupArchive.ios.kt` (Section 6.6.1) | (1) Setting `versionNeededToExtract = 45` (or a local `0x0001` extra field) in Local File Headers causes readers (`java.util.zip`, Finder, 7-Zip) to expect 24-byte Data Descriptors instead of 16-byte Data Descriptors (PKWARE APPNOTE 4.3.9.2); (2) `readCompressedChunk` must be bounded to `entry.compressedSize`; (3) `extractPhotos` must call `FileSystem.SYSTEM.createDirectories(targetDir)` before `sink()`; (4) wildcard `import kotlinx.cinterop.*` + `import platform.zlib.*` makes `ByteVar` ambiguous; (5) `extractPhotos` is non-`suspend`, so `idleTimerDisabled` must use `dispatch_async(dispatch_get_main_queue())`. | Verified & Solved in Plan (Rev 7, Step 2.1) | Keep Local File Header `versionNeededToExtract = 20` (use `45` + `0x0001` only in Central Directory / ZIP64 EOCD), bound `readCompressedChunk` to `entry.compressedSize`, create `targetDir` upfront, use explicit `kotlinx.cinterop` imports, and provide the complete compiler-verified `BackupArchive.ios.kt` in Section 6.6.1. |
| BUG-031 | `IosSftpBridgeImpl.swift` & `IosSftpService.kt` | (1) `try await sftp.setAttributes` / `try FileManager.default.setAttributes` aborts a 1,500-file SFTP upload/download if the server restricts `SSH_FXP_SETSTAT`; (2) calling `sftp.getAttributes(at:)` per downloaded file adds ~1,500 redundant network round-trips when `listRemoteFiles` already fetched `mtimeSec`; (3) `withHostKeyRetry` left `promptJob` running if cancelled via `CancellationException`. | Verified & Solved in Plan (Rev 7, Step 2.3 & 3.1) | Use non-fatal `try?` when setting attributes, pass `IosDownloadItem(remotePath, localPath, mtimeSec)` into `downloadFiles` to set local `modificationDate` without `STAT` calls, and call `promptJob?.cancel()` on `CancellationException` (Sections 6.7.2 & 6.9.4). |
| BUG-032 | `IosDatabase.ios.kt` (`IosToyDatabase.transaction`) | Because `IosToyDatabase.lock` is `NSRecursiveLock`, a nested `db.transaction { ... }` call on the same thread re-enters `lock` and executes `BEGIN TRANSACTION` inside an already-active SQLite transaction (`cannot start a transaction within a transaction`). | Verified & Solved in Plan (Rev 7, Step 1.4 & 2.6) | Track `private var transactionDepth = 0` inside `withLock` and use `SAVEPOINT sp_<depth>` / `RELEASE SAVEPOINT` / `ROLLBACK TO SAVEPOINT` when `depth > 0` (Section 6.3.2); test nested commit & rollback in `IosToyDatabaseTest` (Section 6.10). |
| BUG-033 | `../composeApp/build.gradle.kts` | `sourceSets.getByName("iosMain")` (Rev 3–8 Step 1.3) fails at configuration: `KotlinSourceSet with name 'iosMain' not found`. The default hierarchy template creates `iosMain` lazily. | Fixed (Step 1.3, 2026-12-03) | Use the `iosMain.dependencies { }` accessor, as `FunHouse/feature/funhouse-engine-kotlin/build.gradle.kts` does. |
| BUG-034 | Gradle / Xcode | `linkDebugFrameworkIosArm64` with `-Xpartial-linkage-loglevel=ERROR` failed once with only `e: There are linkage errors reported by the partial linkage engine` and many `warning: could not open ~/.konan/.../klib/cache/...a` lines. It ran at the same time as an `xcodebuild` whose pre-build script ran `embedAndSignAppleFrameworkForXcode`; both used the shared Kotlin/Native cache. | Resolved (2026-12-03) | A fresh link (`--rerun`) passes with `ERROR`, and so does `WARNING` with no linkage warnings. Do not run Gradle iOS links and `xcodebuild` in parallel. The flag stays on. |
| BUG-035 | `IosSftpBridgeImpl.swift` `downloadFiles` | On the Simulator, SFTP download stopped on `car1433T0.jpg` with "...a file with the same name already exists" / "couldn't be saved" / "couldn't be moved". The server has `car1433t0.jpg` and `car1433T0.jpg`; the Simulator's Mac disk is case-insensitive, so both are one local file. `Data.write(.atomic)`, `replaceItemAt` and delete-then-`moveItem` all failed (the delete leaves a gap in which `SyncImage` can download the photo again). | Fixed (2026-12-03), owner retest pending | `writeReplacing`: write to a unique `.partial` temp file in the same folder, then POSIX `rename(2)`, which replaces the target atomically. The Simulator refuses to create a name that differs only in case from an existing file: `rename(2)`, atomic and plain writes all fail with `EEXIST` / Cocoa 516 (the same `rename` works from a Mac shell). On `EEXIST`, delete the other-case files by their exact names, then `rename` again (up to 5 tries, because `SyncImage` can create the file again); delete the temp file on error. On the Simulator the last of the two downloads wins and the plan keeps listing one; iPhone storage is case-sensitive and keeps both. |
| BUG-036 | `composeResources/values*/strings.xml` (all platforms except Android) | Text showed `Gepetto\'s` with a backslash: Compose resources (Desktop, Web, iOS) keep `\'`; only Android resources remove it. | Fixed (2026-12-03) | Replaced all 181 `\'` with the typographic apostrophe `’`, which Android aapt and Compose both accept without escaping. |
| BUG-037 | `../iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/Contents.json` | The app had no icon on the iPhone 16: the execution agent created `AppIcon-1024.png` but not the icon set's `Contents.json`, so Xcode compiled no `Assets.car` and wrote no `CFBundleIcons`. | Fixed (2026-12-03) | Added the `Contents.json` from FunHouse (one universal 1024x1024 entry, Section 6.9.6). Check after a build: the `.app` contains `Assets.car` and `AppIcon60x60@2x.png`. |

*(Agents executing this plan: Add new entries above whenever a bug, compiler error, or runtime issue is encountered during implementation!)*
