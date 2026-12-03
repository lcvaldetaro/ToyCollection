# Gepetto's Toy Collection Workspace

This workspace houses a Kotlin Multiplatform (KMP) application developed to manage and view Gepetto's extensive toy collections (comprising Slot Cars, Model Trains, Static Models, Model Kits, and Miscellaneous items).

---

## 📂 Project Index

### 1. 🗄 ToyDb (Database Manager / CRUD Editor)
A database coordinator designed to execute CRUD operations, imports, exports, and integrity validations.
* **Targets**: Desktop (macOS, Windows), Android, Web, iOS.
* **Key Features**:
  * Interfaces directly with a local SQLite database (`toydb.db`) using JDBC (Desktop), Android SQLite (Android), the system SQLite library through Kotlin/Native cinterop (iOS), and sql.js WebAssembly with IndexedDB snapshot persistence (Web).
  * Full collection Backup & Restore: export and restore a complete collection archive (`.zip`) with database records and photos across devices.
  * Creates website pages and exports collection data to standard JSON files.
  * Auto-updates and manages image files using Okio and Coil.
  * Remote HTTP synchronization for automatic updates from server backups.
  * Includes integrity validation scripts (`verify_db.py`, `verify_export.py`) to prevent data degradation.

---

## 📱 iOS Version

### Build and Run on the iOS Simulator
```bash
./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64
cd iosApp && xcodegen
xcodebuild -project iosApp.xcodeproj -scheme iosApp -destination 'platform=iOS Simulator,name=iPhone 17 Pro' -configuration Debug -derivedDataPath build build
```

### Build and Run on an iPhone
Put your Apple Team ID in `iosApp/Configuration/Local.xcconfig` (`DEVELOPMENT_TEAM = <Team ID>`; not committed), connect the iPhone, then run:
```bash
./run-on-device.sh
```
The first iOS build compiles the Kotlin/Native caches and can take 10–20 minutes without output. Do not run Gradle iOS links and `xcodebuild` at the same time.

## 🌐 Web Version Deployment & Hosting

### Building the Web Distribution
To build the optimized production WebAssembly application:
```bash
./gradlew :composeApp:wasmJsBrowserDistribution
```
The output files will be in `composeApp/build/dist/wasmJs/productionExecutable/`.

### Hosting Requirements
Host the distribution files under `https://gepetto.club/database/web/`:
* **MIME Types**: The web server MUST serve `.wasm` files with `Content-Type: application/wasm`.
* **Compression**: Enable gzip or brotli compression on the web server.
* **Trailing Slash Redirect**: All asset paths in the web distribution are relative. The web server MUST redirect `https://gepetto.club/database/web` to `https://gepetto.club/database/web/`.
* **Caching**: Serve `index.html` and `composeApp.js` with `Cache-Control: no-cache` so users receive immediate updates upon new releases.
* **Host Name**: Use `https://gepetto.club` (canonical domain without `www`).

---

## 🎨 Design Guidelines & Naming Conventions

* **Primary Naming Conventions**:
  * Toys are matched with their main images dynamically using `category_settings` lookup.
  * Naming rule: `{image_prefix}{refNum}.*` (e.g., Slot Car `1234` is named `car1234.jpg`, Train `56` is named `tra56.png`).
* **Theme Styling**:
  * Both applications share the `GcTheme` wrapper from the `gepetto-utils` library for seamless system-wide light/dark mode adaptation.
