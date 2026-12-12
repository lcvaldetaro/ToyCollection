# Toy Collection: Change the Default Base URL to `http://valdetaro.com/database/`

**Plan file**: `~/valdetaro/ToyCollection/.agents/BASE_URL_CHANGE_PLAN.md`
**Project**: `~/valdetaro/ToyCollection` (nested repo, module `composeApp`)
**Targets affected**: Desktop (macOS, Windows), Android, iOS. Web is out of scope (section 1.3).
**Status**: IN PROGRESS (code done 2026-12-12; open: Task 7.5 on Apple Silicon, Task 7.7 UI checks)
**Document nature**: LIVING DOCUMENT. Every agent that works on this plan must:
- tick the checklist in section 5 as tasks finish,
- add a line to the change log (section 7) for every change to this plan,
- add every bug or surprise to the issue log (section 8), with its resolution.

Read `~/valdetaro/.agents/AGENTS.md` and `~/valdetaro/ToyCollection/.agents/AGENTS.md` before you start. Their rules apply (no commits, no staging, `./gradlew` only, no `assemble`, no LaTeX in docs, ASD-STE100 for user docs). Note: Owner decision D5 intentionally supersedes the generic string-resource rule in `ToyCollection/.agents/AGENTS.md` for the non-translatable `DEFAULT_REMOTE_BASE_URL` placeholder.

---

## 1. Objective

### 1.1 Request
The default base URL that the app uses to download the toy collection (JSON files and photos) is `https://gepetto.club/database/`. Change it to `http://valdetaro.com/database/`.

### 1.2 Owner decisions (2026-12-12)
| ID | Decision |
|---|---|
| D1 | The new URL is `http://valdetaro.com/database/` (plain `http`, with trailing slash). `https` is not available for now. |
| D2 | **Do not migrate users.** A `base_url` value that is already stored in a user's database must not change. Do not add a database migration. `DATABASE_VERSION` stays `9`. |
| D3 | **The desktop updater URL does not change.** It stays `https://gepetto.club/database/version.json` (`DesktopUpdater.DEFAULT_UPDATE_JSON_URL`). |
| D4 | **Web is not in production.** Do not change web-only code now (section 1.3). |
| D5 | The URL is currently copied in many places, including 6 string resources. After this change there must be one source of truth for the default URL in Kotlin code. |

### 1.3 Out of scope
- `../composeApp/src/wasmJsMain/kotlin/com/gepetto/toydb/utils/PlatformSupport.wasmJs.kt` (web default is `<page origin>/database/`; its gepetto.club fallback stays).
- `../README.md` web hosting section (lines 48-51).
- `DesktopUpdater.kt` and `DesktopUpdaterTest.kt`.
- Historical plans in `` (they record history; do not edit).
- `/ToyCollectionLegacy` (a different app).
- `../.agents/TODO.txt` item about web sync (web, later).
- `../.agents/TODO.txt` line 14 ("change hte default URL to http://valdetaro.com/database"). It is already marked `[x]`, but on 2026-12-12 the code still had the old URL. Do not edit `TODO.txt`; the owner keeps it.
- The other two-argument `GcLog` calls such as `GcLog.d(TAG, "...")` (about 132 calls in 21 files on 2026-12-12). They have the same bug as ISS-003, but this plan fixes only `HtmlSyncService.kt:52`, which Task 7.7 needs. The owner can schedule a separate task for the others.

---

## 2. How the default URL works today (read this first)

### 2.1 Where the value comes from
`ToyRepository.getBaseUrlSetting()` (`composeApp/src/commonMain/kotlin/com/gepetto/toydb/database/ToyRepository.kt:626`):
1. If `app_settings` has no `base_url` key → returns `getDefaultBaseUrl()` (platform `expect/actual`).
2. On Web (`isWebPlatform()`), if the stored value equals the uncustomized DB seed (`DEFAULT_REMOTE_BASE_URL` or legacy `"https://gepetto.club/database/"`) → returns `getDefaultBaseUrl()` (`<page origin>/database/`). This guard is required because `WasmToyDatabase.open()` (`WasmDatabase.wasmJs.kt:177-181`) also unpacks `default_toydb.db` and runs `Database.kt` migration 9 (`commonMain`).
3. If the key holds `""` → returns `""` (sync disabled by "Reset database"; see `RESET_DB_PLAN.md`, BUG-001).
4. Otherwise → returns the stored value.

### 2.2 How a new install gets its `base_url` (CRITICAL)
- All platforms copy the bundled database `../composeApp/src/commonMain/composeResources/files/default_toydb.db` on first install (Desktop `Main.kt:66`, Android `AppMainActivity.kt:61`, iOS `Main.kt:76`, Web `WasmDatabase.wasmJs.kt:177`).
- That bundled file has `PRAGMA user_version = 1` and **no `app_settings` table** (checked with `sqlite3` on 2026-12-12).
- So `checkUpgrade()` (`Database.kt:212`) runs migrations 2 → 9. **Migration 9 (`Database.kt:300`) inserts `base_url = 'https://gepetto.club/database/'`.**
- The schema list seed (`Database.kt:208`) runs only when there is no table at all (`!tableExists || oldVersion == 0`), for example when the bundled copy fails.
- **Conclusion: changing only `getDefaultBaseUrl()` and the seed at line 208 does NOT change new installs. Migration 9's value must change too.**
- Desktop details (`desktopMain/kotlin/Main.kt:57-84`, verified 2026-12-12):
  - `isInitialInstall` is true when `toydb.db` does not exist **or is smaller than 50,000 bytes**. Then the bundled file overwrites it.
  - `Main.kt:74` calls `checkUpgrade(database)` a second time (`DesktopToyDatabase` already calls it in its constructor). The second call does nothing, because the version is already 9. Do not change it.
  - On an initial install, `Main.kt:78-79` deletes all `toys` rows and the `html_sync_imported_%` keys. It does **not** delete `base_url`, so the value from migration 9 stays.

### 2.3 Why changing migration 9 does not break D2
- Migration 9 runs only for a database whose `user_version` is below 9. Every database that has already reached version 9 never runs it again, so its stored `base_url` stays the same.
- A database below version 9 normally has no `base_url` key (migrations 2-8 do not insert one; verified with `grep base_url Database.kt`). Such a user already gets the **code default** from `getDefaultBaseUrl()`, which changes in this plan anyway.
- A database below version 9 **can** have a `base_url` key: `setBaseUrlSetting()` writes the key directly, so a user who saved a Base URL in Settings before migration 9 existed has one. The migration 9 statement is `INSERT OR IGNORE`, so it does not overwrite that value. Task 5.2 tests this case (`testExistingOldUrlIsNotMigrated`, `testCustomUrlIsNotChanged`).
- Result: no stored value changes for any user. Only new installs and databases without the key get the new default.

### 2.4 The updater depends on the base URL (CRITICAL for D3)
`composeApp/src/desktopMain/kotlin/Main.kt:138`:
```kotlin
val updateUrl = repository.getBaseUrlSetting().trimEnd('/') + "/version.json"
```
If the default base URL changes, a new desktop install would check `http://valdetaro.com/database/version.json` for updates. D3 forbids this. Task 3 fixes it.

### 2.5 Network permissions for plain `http` (no change needed)
- Android: `composeApp/src/androidMain/AndroidManifest.xml:15` has `android:usesCleartextTraffic="true"`.
- iOS: `iosApp/project.yml:45-46` and `iosApp/iosApp/Info.plist:36-38` set `NSAllowsArbitraryLoads = true`.
- Desktop: no restriction.
Do not change these files. If a platform blocks `http` during testing, log it in section 8.

### 2.6 All current copies of `https://gepetto.club/database/` and related symbols
Production code (paths under `../composeApp/src`):

| File | Line | What | Action |
|---|---|---|---|
| `commonMain/.../database/Database.kt` | 208 | schema seed | Task 2 |
| `commonMain/.../database/Database.kt` | 300 | migration 9 seed | Task 2 |
| `commonMain/.../database/ToyRepository.kt` | 628 | web DB-seed guard (check new constant + keep old URL) | Task 2 |
| `commonMain/.../database/ToyRepository.kt` | 621 | companion `val DEFAULT_BASE_URL` (no URL text; it calls `getDefaultBaseUrl()`; no callers on 2026-12-12). Do not confuse it with the new `DEFAULT_REMOTE_BASE_URL`. | **No change** |
| `androidMain/.../utils/PlatformSupport.kt` | 11 | `getDefaultBaseUrl()` | Task 1 |
| `desktopMain/.../utils/PlatformSupport.kt` | 14 | `getDefaultBaseUrl()` | Task 1 |
| `iosMain/.../utils/PlatformSupport.ios.kt` | 15 | `getDefaultBaseUrl()` | Task 1 |
| `wasmJsMain/.../utils/PlatformSupport.wasmJs.kt` | 41, 44 | web fallback | **No change** (1.3) |
| `desktopMain/.../updater/DesktopUpdater.kt` | 29 | updater URL | **No change** (D3) |
| `commonMain/composeResources/values*/strings.xml` (6 files) | 281 | `base_url_placeholder` | Task 4 |

Tests and documentation:

| File | Line | What | Action |
|---|---|---|---|
| `composeApp/src/desktopTest/.../service/DatabaseResetServiceTest.kt` | 180 | expected default URL when the key is missing | Task 5.1 |
| `composeApp/src/desktopTest/.../service/DatabaseResetServiceTest.kt` | 104 | stored test data | **No change** (Task 5.1) |
| `composeApp/src/desktopTest/.../updater/DesktopUpdaterTest.kt` | several | updater test data | **No change** (D3) |
| `../.docs/HOW_IT_WORKS.md` | 127, 341 | migration 9 description; Base URL section | Task 6 |

(Line numbers are from 2026-12-12; search the text if they moved.)

---

## 3. Design

- **One constant** in common code: `DEFAULT_REMOTE_BASE_URL = "http://valdetaro.com/database/"` in its own file `commonMain/kotlin/com/gepetto/toydb/utils/DefaultBaseUrl.kt` (not `PlatformSupport.kt`; see ISS-010).
- Android, Desktop and iOS `getDefaultBaseUrl()` return this constant.
- `Database.kt` seed and migration 9 use the constant through string interpolation.
- `ToyRepository.getBaseUrlSetting()` checks both `DEFAULT_REMOTE_BASE_URL` and legacy `"https://gepetto.club/database/"` in its `isWebPlatform()` branch so Web continues resolving uncustomized DB seeds to `<page origin>/database/` without touching `wasmJsMain`.
- The settings field placeholder shows the constant. The `base_url_placeholder` string resource is deleted from all 6 `strings.xml` files.
  - Reason: a URL is not text to translate, and 6 identical copies break D5.
  - The string resource cannot be the single source: `getString()` is a `suspend` function, but `getBaseUrlSetting()` and the database seed are normal functions (`getBaseUrlSetting()` is called inside `remember {}`).
- The desktop updater always uses `DesktopUpdater.DEFAULT_UPDATE_JSON_URL`.

---

## 4. Tasks

### Task 0: Baseline
1. `cd ~/valdetaro/ToyCollection && git status --short`. Write the result in section 8 if it is not clean (do not change other people's work).
2. Run `./gradlew :composeApp:desktopTest`. Write the result (pass/fail count) in section 6. If tests already fail, write which ones, so you do not blame this change for them.
3. Check that the new server answers:
   ```bash
   curl -sS -o /dev/null -w "%{http_code}\n" --max-time 15 http://valdetaro.com/database/category_settings.json
   ```
   The result must be `200` (it was `200` on 2026-12-12). Write the result in section 6. If it is not `200`, stop and tell the owner: the code change can still be made, but the manual check in Task 7.7 cannot pass. (The folder URL `http://valdetaro.com/database/` itself returns `404`; that is normal.)
4. Check that photos download from the new server:
   ```bash
   curl -sS -o /dev/null -w "%{http_code} %{content_type}\n" --max-time 15 http://valdetaro.com/database/car885.jpg
   ```
   The result must be `200 image/jpeg` (it was on 2026-12-12). Write the result in section 6.
5. Check that the desktop updater URL (D3) answers. **Use these exact `curl` options:**
   ```bash
   curl -sS -o /dev/null -w "%{http_code}\n" --max-time 15 --tlsv1.2 --tls-max 1.2 --ciphers AES256-GCM-SHA384 https://gepetto.club/database/version.json
   ```
   The result must be `200` (it was on 2026-12-12). Write the result in section 6.
   **Important (ISS-009):** without the `--ciphers` option, `curl` and plain Java fail with a TLS `handshake failure`, because the server accepts only RSA key exchange. This is **not** a broken URL. The app connects because `DesktopUpdater.checkForUpdates` uses `EnabledCiphersSSLSocketFactory` (`DesktopUpdater.kt:289-340`), which enables these cipher suites. Do **not** change the updater URL, `DesktopUpdater.kt`, or the cipher code (D3). If the command above does not return `200`, write it in section 8 and tell the owner, but continue with the plan.

### Task 1: Add the constant and use it in the platform defaults
1. Create `../composeApp/src/commonMain/kotlin/com/gepetto/toydb/utils/DefaultBaseUrl.kt` (package `com.gepetto.toydb.utils`) with the constant below. **Do not put it in common `PlatformSupport.kt`** (ISS-010: duplicate JVM class `PlatformSupportKt`). In common `PlatformSupport.kt`, only update the KDoc:
   ```kotlin
   /** Default remote base URL for downloading the toy collection (JSON files and photos). Single source of truth. */
   const val DEFAULT_REMOTE_BASE_URL = "http://valdetaro.com/database/"
   ```
   Update the KDoc of `getDefaultBaseUrl()` to: `Default base URL for database synchronization. Returns DEFAULT_REMOTE_BASE_URL, except on Web, where it resolves to origin + /database/.`
2. `composeApp/src/androidMain/kotlin/com/gepetto/toydb/utils/PlatformSupport.kt:11` →
   `actual fun getDefaultBaseUrl(): String = DEFAULT_REMOTE_BASE_URL`
3. `composeApp/src/desktopMain/kotlin/com/gepetto/toydb/utils/PlatformSupport.kt:14` → same.
4. `composeApp/src/iosMain/kotlin/com/gepetto/toydb/utils/PlatformSupport.ios.kt:15` → same.
   (All files are in package `com.gepetto.toydb.utils`, so no import is needed.)
   Keep it a `const val`. Do **not** change it to a plain `val`. The compiler inlines a `const val`, so `CREATE_SCHEMA_SQL_LIST` (a top-level `val` in `Database.kt`, another file) always gets the value. With a plain `val`, the value depends on the order in which top-level properties of different files are initialized.
5. Do not touch the wasmJs file.

### Task 2: Use the constant in the database seeds and Web seed guard
1. File: `../composeApp/src/commonMain/kotlin/com/gepetto/toydb/database/Database.kt`
   - Add `import com.gepetto.toydb.utils.DEFAULT_REMOTE_BASE_URL`.
   - Line 208 (inside `CREATE_SCHEMA_SQL_LIST`), change the raw string to:
     ```kotlin
     """
     INSERT OR IGNORE INTO app_settings (key, value) VALUES ('base_url', '$DEFAULT_REMOTE_BASE_URL');
     """.trimIndent()
     ```
   - Line 300 (migration `9 ->`), change to:
     ```kotlin
     db.execute("INSERT OR IGNORE INTO app_settings (key, value) VALUES ('base_url', '$DEFAULT_REMOTE_BASE_URL')")
     ```
     Keep `INSERT OR IGNORE`. Section 2.3 explains why this is not a user migration.
   - Do **not** change `DATABASE_VERSION` and do **not** add migration 10 (D2).
2. File: `../composeApp/src/commonMain/kotlin/com/gepetto/toydb/database/ToyRepository.kt`, line 628 (`getBaseUrlSetting()`):
   - Change the `isWebPlatform()` condition so both newly seeded Web DBs and existing browser `IndexedDB` snapshots with the old seed resolve to `getDefaultBaseUrlSetting()`:
     ```kotlin
     if (com.gepetto.toydb.utils.isWebPlatform() &&
         (setting == com.gepetto.toydb.utils.DEFAULT_REMOTE_BASE_URL || setting == "https://gepetto.club/database/")
     ) {
         return getDefaultBaseUrlSetting()
     }
     ```

### Task 3: Pin the desktop updater URL and fix sync/updater URL logging
1. File: `../composeApp/src/desktopMain/kotlin/Main.kt`, around line 138. Replace:
   ```kotlin
   val updateUrl = repository.getBaseUrlSetting().trimEnd('/') + "/version.json"
   val info = withContext(Dispatchers.IO) {
       DesktopUpdater.checkForUpdates(updateUrl)
   }
   ```
   with:
   ```kotlin
   GcLog.d("ToyDbMain: Checking for desktop updates at ${DesktopUpdater.DEFAULT_UPDATE_JSON_URL}")
   val info = withContext(Dispatchers.IO) {
       DesktopUpdater.checkForUpdates(DesktopUpdater.DEFAULT_UPDATE_JSON_URL)
   }
   ```
   (Important: `GcLog.d(message, vararg args)` has no `tag` parameter — always pass a single string, never `GcLog.d(tag, msg)`. `DesktopUpdater.checkForUpdates` logs nothing on HTTP 200, so this log line makes Task 7.7 verifiable.)
2. Keep `val repository = remember { ToyRepository(database) }` at `Main.kt:119`: it is still used at `Main.kt:120` (`repository.getAppTitleSetting()`).
3. File: `../composeApp/src/commonMain/kotlin/com/gepetto/toydb/service/HtmlSyncService.kt`, line 52. Replace:
   ```kotlin
   GcLog.d(TAG, "Starting HTML Sync check. Base URL: $baseUrl")
   ```
   with:
   ```kotlin
   GcLog.d("$TAG: Starting HTML Sync check. Base URL: $baseUrl")
   ```
   (Previously `TAG` was treated as a `String.format` pattern with no `%s`, silently dropping the message and URL; see `ISS-003` in section 8.)
4. Note for the owner (put it in the final report): before this change, a user with a custom base URL got updates from `<custom URL>/version.json`. After this change all desktop users check gepetto.club. This matches D3.

### Task 4: Placeholder from the constant; delete the string resource
1. `composeApp/src/commonMain/kotlin/com/gepetto/toydb/ui/ServerSyncSettingsTab.kt:853`:
   `placeholder = { Text(stringResource(Res.string.base_url_placeholder)) },` →
   `placeholder = { Text(DEFAULT_REMOTE_BASE_URL) },`
   No import is needed: `ServerSyncSettingsTab.kt:32` already has `import com.gepetto.toydb.utils.*` (verified 2026-12-12). Do not add a second import.
2. Delete line `<string name="base_url_placeholder">https://gepetto.club/database/</string>` from all 6 files:
   - `../composeApp/src/commonMain/composeResources/values/strings.xml`
   - `.../values-de/strings.xml`
   - `.../values-es/strings.xml`
   - `.../values-fr/strings.xml`
   - `.../values-it/strings.xml`
   - `.../values-pt/strings.xml`
3. Confirm there is no other use: `grep -rn base_url_placeholder composeApp/src iosApp` must return nothing.

### Task 5: Tests (`../composeApp/src/desktopTest`)
Use `kotlin.test`; test methods start with `test`; restore state in `try/finally` (AGENTS.md rule 5).
1. `service/DatabaseResetServiceTest.kt:180`: replace the literal `"https://gepetto.club/database/"` with `DEFAULT_REMOTE_BASE_URL` (import `com.gepetto.toydb.utils.DEFAULT_REMOTE_BASE_URL`). Leave line 104 as it is: it stores a value on purpose as test data.
2. New file `../composeApp/src/desktopTest/kotlin/com/gepetto/toydb/database/DefaultBaseUrlTest.kt`, class `DefaultBaseUrlTest`. Use a temporary directory and `DesktopToyDatabase(path)` like `DatabaseResetServiceTest.withTestEnvironment`, and delete the directory in `finally`.
   API notes:
   - Package `com.gepetto.toydb.database`, so `DATABASE_VERSION`, `DesktopToyDatabase` and `ToyRepository` need no import. Import `com.gepetto.toydb.utils.DEFAULT_REMOTE_BASE_URL`, `com.gepetto.toydb.utils.getDefaultBaseUrl` and `com.gepetto.toydb.updater.DesktopUpdater`.
   - Read the raw row: `db.query("SELECT value FROM app_settings WHERE key = 'base_url'")` returns a `SqlCursor`. Call `next()`, then `getString("value")`, then `close()`.
   - Read the version: `db.query("PRAGMA user_version")`, then `next()`, `getInt("user_version")`, `close()` (the same calls as `checkUpgrade()`).
   - Close each database with `db.close()` before you open the same file again.
   Tests:
   - `testDefaultRemoteBaseUrlValue`: `assertEquals("http://valdetaro.com/database/", DEFAULT_REMOTE_BASE_URL)` and `assertEquals(DEFAULT_REMOTE_BASE_URL, getDefaultBaseUrl())`.
   - `testDesktopUpdaterDefaultUrlUnchanged` (covers D3): `assertEquals("https://gepetto.club/database/version.json", DesktopUpdater.DEFAULT_UPDATE_JSON_URL)`.
   - `testFreshDatabaseSeedsNewUrl`: new empty database file → `ToyRepository(db).getBaseUrlSetting()` equals the new URL, and the raw row `SELECT value FROM app_settings WHERE key='base_url'` equals the new URL.
   - `testBundledDatabaseUpgradeSeedsNewUrl` (covers section 2.2): `:composeApp:desktopTest` runs with `../composeApp` as `user.dir` (while IDE runs may use `ToyCollection/`), so resolve `default_toydb.db` via:
     ```kotlin
     val bundledDb = listOf(
         File("src/commonMain/composeResources/files/default_toydb.db"),
         File("composeApp/src/commonMain/composeResources/files/default_toydb.db")
     ).firstOrNull { it.exists() }
     assertNotNull(bundledDb, "default_toydb.db not found from user.dir=${System.getProperty("user.dir")}")
     ```
     Copy `bundledDb` to the temp dir, open it with `DesktopToyDatabase(path)` (runs migrations 2 → 9), assert `PRAGMA user_version` equals `DATABASE_VERSION` (`9`), and assert both `ToyRepository(db).getBaseUrlSetting()` and the raw `app_settings` row equal `DEFAULT_REMOTE_BASE_URL`.
   - `testExistingOldUrlIsNotMigrated` (covers D2 and section 2.3): create a database, set `base_url` to `https://gepetto.club/database/`, then run `db.execute("PRAGMA user_version = 8")`, close it, and open it again. Because the version is 8, opening runs migration 9 against the stored value. Assert that the value is still `https://gepetto.club/database/` (raw row and `getBaseUrlSetting()`), and that `PRAGMA user_version` is `DATABASE_VERSION` again (this proves that migration 9 ran).
     Important: do **not** skip the `PRAGMA user_version = 8` step. A new database is already at version 9, so without it no migration runs and the test passes even if migration 9 overwrites values.
   - `testCustomUrlIsNotChanged`: same as above (including `PRAGMA user_version = 8`) with `https://example.com/toys/`.
   - `testEmptyBaseUrlIsNotChangedOnReopen`: create a database, set `base_url` to `""` (the post-"Reset Database to Defaults" state), then run `db.execute("PRAGMA user_version = 8")`, close it, and open it again. Assert that `ToyRepository(db).getBaseUrlSetting()` and the raw row are still `""`, and that `PRAGMA user_version` is `DATABASE_VERSION` again. Do **not** skip the `PRAGMA user_version = 8` step, for the same reason as above (ISS-008).
   `DesktopToyDatabase` calls `checkUpgrade(this)` in its constructor (`composeApp/src/desktopMain/kotlin/com/gepetto/toydb/database/DesktopDatabase.kt:34`, verified 2026-12-12). So opening the file runs the migrations; do not call `checkUpgrade` a second time.
3. Do not change `DesktopUpdaterTest.kt` or `BackupRestoreServiceTest.kt`. They must still pass.

### Task 6: Documentation (`../.docs/HOW_IT_WORKS.md`)
Use plain text or Unicode arrows only. No LaTeX (AGENTS.md rule 16).
1. Line 127 (migration list): replace the whole line with this text:
   ```markdown
   - **Version 9**: Seeded default `base_url` into `app_settings` (`INSERT OR IGNORE`). The value is `DEFAULT_REMOTE_BASE_URL`, now `http://valdetaro.com/database/` (was `https://gepetto.club/database/` before 2026-12). Existing values are never changed.
   ```
2. Line 341: replace `**Settings** $\rightarrow$ **Remote Web Synchronization**` with the verified UI path **`Settings -> Server Sync -> Web Synchronization`** (field **Base URL**; verified against `SettingsScreen.kt:32`, `ServerSyncSettingsTab.kt:842,852`, and `values/strings.xml:85,279,280,290`). Change the default to `http://valdetaro.com/database/` (constant `DEFAULT_REMOTE_BASE_URL` in `utils/DefaultBaseUrl.kt`). Remove "identical to the Toy Collection companion app". Add: "On Web, the default is the page origin followed by `/database/`. A value already stored by an older version is kept."
3. In the same section, add a short paragraph: "The desktop update check does not use the Base URL. It always reads `https://gepetto.club/database/version.json` (`DesktopUpdater.DEFAULT_UPDATE_JSON_URL`)."
4. Search the rest of `../.docs` for `gepetto.club/database` and confirm no other lines describe the current default base URL: `grep -rn "gepetto.club/database" .docs`.

### Task 7: Build and verify
Run each command from `~/valdetaro/ToyCollection`. Use `./gradlew`. Do not run `assemble` and do not build installers.
1. `./gradlew :composeApp:desktopTest` → all tests pass (compare with the Task 0 baseline).
2. `./gradlew :composeApp:compileKotlinDesktop`
3. `./gradlew :composeApp:assembleDebug` (Android debug only)
4. `./gradlew :composeApp:compileKotlinWasmJs` (web must still compile, even though it is out of scope)
5. iOS compile, link, and unit tests (first framework link can take 10-20 min; set generous timeouts and do not run `xcodebuild` at the same time).
   1. **Check the CPU first:** run `uname -m`.
      - `x86_64` (Intel Mac, such as the owner's machine on 2026-12-12): **skip all of Task 7.5.** Kotlin 2.5.0 (`../gradle/libs.versions.toml`) does not support `macos-x86_64` as a Kotlin/Native host. Gradle marks every iOS task `SKIPPED` and the build still ends with `BUILD SUCCESSFUL`, so a run on Intel proves nothing (ISS-007). In section 6, write "Task 7.5 not run: Intel host, Kotlin/Native does not support macos-x86_64". Leave the Task 7.5 checklist item open with that note, so the owner can run Task 7.5 on an Apple Silicon Mac. Go on to Task 7.6.
      - `arm64` (Apple Silicon): continue with step 2.
   2. **Find Xcode.** Kotlin/Native needs a full Xcode, not the Command Line Tools. Run `xcode-select -p`.
      - If it prints a path inside an `Xcode*.app`, use the commands in step 3 without the `DEVELOPER_DIR=...` prefix.
      - If it prints `/Library/Developer/CommandLineTools`, find an Xcode with `ls -d /Applications/Xcode*.app/Contents/Developer`. (Do not use `ls -d /Applications/Xcode*.app`: it also lists `Xcodes.app`, which is a version manager, not Xcode.) Put `DEVELOPER_DIR=<that app>/Contents/Developer` in front of each command in step 3 (for example `DEVELOPER_DIR=/Applications/Xcode-26.6.0.app/Contents/Developer`).
      - **Do not** run `sudo xcode-select -s ...` or change any system setting. If no Xcode is installed, stop and tell the owner.
      - Check: `DEVELOPER_DIR=<...> xcrun --sdk iphonesimulator --show-sdk-path` must print an SDK path. If it prints a message about the Xcode license, stop: the owner must run `sudo DEVELOPER_DIR=<...> xcodebuild -license accept` (it needs the owner's password). Write the stop in section 8.
   3. Commands (shown with the prefix; remove it if step 2 says so):
      - `DEVELOPER_DIR=/Applications/Xcode-26.6.0.app/Contents/Developer ./gradlew :composeApp:compileKotlinIosArm64 --console=plain`
      - `DEVELOPER_DIR=/Applications/Xcode-26.6.0.app/Contents/Developer ./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64 --console=plain`
      - `DEVELOPER_DIR=/Applications/Xcode-26.6.0.app/Contents/Developer ./gradlew :composeApp:iosSimulatorArm64Test --console=plain`
   4. **`BUILD SUCCESSFUL` is not enough.** In each output, the named task line (for example `> Task :composeApp:compileKotlinIosArm64`) must not end with `SKIPPED`, and the output must not contain `Disabled Kotlin/Native Targets` or `is disabled`. If it does, the step did not run: write that in section 8 and leave the checklist item open.
6. Grep checks:
   - `grep -rn "gepetto.club/database" composeApp/src --include='*.kt' --include='*.xml'` → only `ToyRepository.kt:628` (legacy Web seed guard), `PlatformSupport.wasmJs.kt`, `DesktopUpdater.kt`, and test files (`DesktopUpdaterTest.kt`, `DatabaseResetServiceTest.kt:104`, `DefaultBaseUrlTest.kt`).
   - `grep -rn "valdetaro.com/database" composeApp/src` → only `DefaultBaseUrl.kt` (`DEFAULT_REMOTE_BASE_URL`) and `DefaultBaseUrlTest.kt`.
7. Manual desktop check (fresh install):
   - Confirm no `Gepetto Toy Database Manager` / `MainKt` process is currently running.
   - Rename the existing desktop database first so the owner's data is safe. Find it in `club.gepetto.utils.getAppDataDir("ToyDatabaseManager")` (on macOS: `~/Library/Application Support/ToyDatabaseManager/toydb.db`). Rename `toydb.db` to `toydb.db.bak-baseurl` (and if `toydb.db-wal` or `toydb.db-shm` exist, rename them alongside `toydb.db`). **Put them back after the test**, and write in section 6 that you did.
   - Before you launch, record which photo fallback folders exist (ISS-005). While no Data Folder is set, `SyncImage.resolveImagesDir()` (`SyncImage.kt:42-57`) uses the first folder that exists from this list, and else `images`:
     1. `~/valdetaro/ToyCollection/ToyDb/images` (absolute path in the owner's home)
     2. `images`, `../images`, `ToyDb/images`, `../ToyDb/images` (relative to the working directory of `./gradlew :composeApp:run`, which is `../composeApp`)
     Run:
     ```bash
     cd ~/valdetaro/ToyCollection
     for d in ~/valdetaro/ToyCollection/ToyDb/images composeApp/images images composeApp/ToyDb/images ToyDb/images; do [ -e "$d" ] && echo "EXISTS $d" || echo "no $d"; done
     ```
     Write the result in section 6. On 2026-12-12 none of these folders existed. If `~/valdetaro/ToyCollection/ToyDb/images` exists, **stop and ask the owner**: photos from the test could mix with real photos in it. If one of the other folders exists, write it down. Do not delete it after the test, because the test did not create it.
   - `./gradlew :composeApp:run`.
   - On first launch with a fresh DB, a non-dismissible **Data Folder** setup dialog appears (`ToyDbNavigation.kt:143-188`). Select a **temporary directory** (for example `/tmp/toydb-baseurl-test-data`) — **never** the owner's live data folder. **Answer this dialog immediately.** Startup sync starts at the same time as the dialog (`ToyDbNavigation.kt:155-158`). Photos downloaded before you answer can go to the fallback folder from the step above, usually `composeApp/images/` inside the repo.
   - Confirm stdout shows these two lines. The desktop log format is `[D/<class>] <message>`, so match the message part:
     - `[D/HtmlSyncService] HtmlSyncService: Starting HTML Sync check. Base URL: http://valdetaro.com/database/`
     - `[D/MainKt] ToyDbMain: Checking for desktop updates at https://gepetto.club/database/version.json`
     Also confirm that stdout does **not** contain `DesktopUpdater: Error checking for updates` (an error there means the update check failed; see Task 0.5 and ISS-009), and that startup sync fills the collection on the Dashboard.
   - In `Settings -> Server Sync -> Web Synchronization`, confirm the Base URL field shows `http://valdetaro.com/database/` (and if cleared temporarily without saving, the placeholder shows `http://valdetaro.com/database/`).
   - Close the app, delete the test `toydb.db` (and any `-wal`/`-shm` files) plus `/tmp/toydb-baseurl-test-data`, restore `toydb.db.bak-baseurl` (and any backed-up `-wal`/`-shm`) to `toydb.db`, start the app again, and confirm the owner's base URL and data folder are unchanged (D2).
   - Run the same folder check again and `git status --short` in `~/valdetaro/ToyCollection`. If the test created a fallback folder that did not exist before launch (usually an untracked `composeApp/images/`), delete only that folder, and write in section 6 that you did. Do not delete or change any other file or folder.
8. Do not stage or commit. Report the list of changed files (`git status --short`) to the owner.

---

## 5. Checklist
- [x] Task 0: baseline recorded, including the `curl` checks of `http://valdetaro.com/database/category_settings.json` (`200`), the photo `car885.jpg` (`200 image/jpeg`) and the updater URL with `--ciphers AES256-GCM-SHA384` (`200`)
- [x] Task 1: constant added; Android, Desktop, iOS defaults use it
- [x] Task 2: `Database.kt` seed (line 208) and migration 9 (line 300) use the constant; `ToyRepository.kt:628` Web guard checks both new constant and old seed; no new migration
- [x] Task 3: desktop updater pinned to `DEFAULT_UPDATE_JSON_URL` with URL log in `Main.kt`; `HtmlSyncService.kt:52` `GcLog.d` fixed to log Base URL
- [x] Task 4: placeholder uses the constant; `base_url_placeholder` removed from 6 files
- [x] Task 5: tests updated and added (including bundled DB upgrade, D2 tests and the empty `""` reset test, all three setting `user_version = 8` so migration 9 really runs, and updater default URL)
- [x] Task 6: `HOW_IT_WORKS.md` updated with `Settings -> Server Sync -> Web Synchronization`, no LaTeX left in the edited lines
- [x] Task 7.1: desktopTest passes
- [x] Task 7.2-7.4: desktop, Android debug and Web compile
- [ ] Task 7.5 (not run 2026-12-12: Intel host, Kotlin/Native does not support macos-x86_64): iOS compile, link and `iosSimulatorArm64Test` run (not `SKIPPED`) and pass. Apple Silicon Mac only; on an Intel Mac leave open with the note "Task 7.5 not run: Intel host, Kotlin/Native does not support macos-x86_64".
- [x] Task 7.6: grep checks pass
- [ ] Task 7.7 (partly done 2026-12-12, see section 6 and ISS-011; open: Data Folder dialog and Base URL field/placeholder in Settings): manual desktop check done with temp data folder, no `DesktopUpdater: Error checking for updates` line, owner database restored, photo fallback folders checked before and after, no test `images/` folder left in the repo
- [x] Task 7.8: changed files reported; nothing staged or committed

---

## 6. Execution notes and results
(Executing agents: write dates, commands, results and test counts here.)

**2026-12-12, Claude (Opus 5.5), owner's Intel Mac (`x86_64`):**
- Task 0.1: `git status --short` showed only ` M .agents/BASE_URL_CHANGE_PLAN.md` (this plan's review edits).
- Task 0.2: `./gradlew :composeApp:desktopTest` → 63 tests, 0 failures, 0 errors.
- Task 0.3: `category_settings.json` → `200`. Task 0.4: `car885.jpg` → `200 image/jpeg`. Task 0.5: updater URL with `--ciphers AES256-GCM-SHA384` → `200`.
- Tasks 1-4: done as written, except the constant is in `utils/DefaultBaseUrl.kt` (ISS-010). `grep -rn base_url_placeholder composeApp/src iosApp` → nothing.
- Task 5: `DefaultBaseUrlTest` added (7 tests). `./gradlew :composeApp:desktopTest` → 70 tests, 0 failures. Mutation check: with migration 9 temporarily changed to `INSERT OR REPLACE`, `testExistingOldUrlIsNotMigrated`, `testCustomUrlIsNotChanged` and `testEmptyBaseUrlIsNotChangedOnReopen` failed (3 of 7), as expected; `Database.kt` was restored right after.
- Task 6: `HOW_IT_WORKS.md` lines 127 and 341 updated; updater paragraph added. `grep -rn "gepetto.club/database" .docs` → only line 127 (history) and the updater paragraph. No LaTeX left (`rightarrow` not found).
- Task 7.1: 70 tests, 0 failures. Task 7.2 `compileKotlinDesktop`, 7.3 `assembleDebug`, 7.4 `compileKotlinWasmJs` → `BUILD SUCCESSFUL`.
- Task 7.5: not run: Intel host, Kotlin/Native does not support macos-x86_64.
- Task 7.6: `gepetto.club/database` only in `ToyRepository.kt:629` (legacy Web guard), `PlatformSupport.wasmJs.kt`, `DesktopUpdater.kt`, `DesktopUpdaterTest.kt`, `DatabaseResetServiceTest.kt:105`, `DefaultBaseUrlTest.kt`. `valdetaro.com/database` only in `DefaultBaseUrl.kt` and `DefaultBaseUrlTest.kt`.
- Task 7.7:
  - No `MainKt` process before start. Photo fallback folders before launch: none existed.
  - Renamed `~/Library/Application Support/ToyDatabaseManager/toydb.db` to `toydb.db.bak-baseurl` (no `-wal`/`-shm` files). Owner values before: `base_url = http://valdetaro.com/database` (no trailing slash), `data_path` set.
  - `./gradlew :composeApp:run` (fresh install): stdout had `[D/HtmlSyncService] HtmlSyncService: Starting HTML Sync check. Base URL: http://valdetaro.com/database/` and `[D/MainKt] ToyDbMain: Checking for desktop updates at https://gepetto.club/database/version.json`. No `DesktopUpdater: Error checking for updates`. The new `toydb.db` had `base_url = http://valdetaro.com/database/` and 1671 toys after startup sync.
  - The app window closed by itself twice, about 15-30 s after start, before the Data Folder dialog was answered (ISS-011). So the Data Folder dialog and the Settings Base URL field/placeholder were **not** checked.
  - Cleanup: deleted the test `toydb.db` and `/tmp/toydb-baseurl-test-data`; restored `toydb.db.bak-baseurl` to `toydb.db`. Owner values after: unchanged (`base_url = http://valdetaro.com/database`, same `data_path`). Photo fallback folders after: none exist, so nothing was deleted.
- Task 7.8: nothing staged or committed.

---

## 7. Change log
| Date | Author | Change |
|---|---|---|
| 2026-12-12 | Claude | Plan created from owner decisions D1-D5. Includes findings: new installs get `base_url` from migration 9 (section 2.2); the desktop updater URL depends on `base_url` (section 2.4). |
| 2026-12-12 | Antigravity | Plan reviewed and updated with owner approval: (1) update `ToyRepository.kt:628` Web DB-seed guard so Task 2 does not break Web `<page origin>/database/` resolution; (2) fix `default_toydb.db` relative path lookup in `DefaultBaseUrlTest` and add empty-`base_url` reopen + `DesktopUpdater.DEFAULT_UPDATE_JSON_URL` assertions; (3) fix `HtmlSyncService.kt:52` single-string `GcLog.d` call and add update-URL log in `desktopMain/kotlin/Main.kt` so Task 7.7 log checks work; (4) harden Task 7.7 with temp Data Folder prompt handling and `-wal`/`-shm` backup safety; (5) add `compileKotlinIosArm64` and `iosSimulatorArm64Test` to Task 7.5; (6) pre-fill verified `Settings -> Server Sync -> Web Synchronization` UI path in Task 6.2 and remove Task 4.4 fallback conditional. |
| 2026-12-12 | Claude (review) | Reviewed against `HEAD f336a8c`: all file paths and line numbers still match (no code commits since the plan was created). Owner approved all changes: (1) Task 5.2 D2 tests set `PRAGMA user_version = 8` before reopening, so migration 9 really runs (ISS-004); section 2.3 notes that a version-8 database can already have a `base_url`; (2) Task 7.7 answers the Data Folder dialog first and removes a test `images/` folder from the repo (ISS-005); (3) Task 0.3 `curl` check of the new server; (4) section 2.6 lists `ToyRepository.DEFAULT_BASE_URL` (no change), tests and docs; (5) exact `[D/<class>] <message>` log lines in Task 7.7; (6) Task 6.1 text in a fenced block; (7) `SqlCursor` API notes in Task 5.2; (8) known Web limitation logged (ISS-006); (9) section 1.3 notes `../.agents/TODO.txt` line 14 and the other two-argument `GcLog` calls as out of scope. |
| 2026-12-12 | Claude (review) | Task 7.5 rewritten after checks on the owner's machine (Intel `x86_64`, macOS 15.7.7, Xcode 26.6 installed but not selected; the owner accepted the Xcode license). Task 7.5 now checks the CPU first and is skipped on Intel (ISS-007), uses `DEVELOPER_DIR` instead of changing `xcode-select`, and treats a `SKIPPED` task as not run. Checklist item 7.2-7.5 split into 7.2-7.4 and 7.5. On the same machine, `./gradlew :composeApp:desktopTest` passed before any change (63 tests, 0 failures). |
| 2026-12-12 | Claude (review) | Reviewed again against `HEAD f336a8c`: no code changed since the plan was created (no commits, no source file newer than the plan); all paths, line numbers and APIs still match. `http://valdetaro.com/database/` serves the JSON files and photos. Owner approved all changes: (1) `testEmptyBaseUrlIsNotChangedOnReopen` sets `PRAGMA user_version = 8` (ISS-008); (2) Task 0.4 photo check and Task 0.5 updater URL check with `--ciphers AES256-GCM-SHA384`, plus a Task 7.7 check for `DesktopUpdater: Error checking for updates` (ISS-009); (3) Task 7.7 checks all `resolveImagesDir()` fallback folders before and after the test, including the absolute `~/valdetaro/ToyCollection/ToyDb/images` (ISS-005 updated); (4) Task 7.5.2 Xcode search no longer matches `Xcodes.app`; (5) Task 4.1 needs no import (`import com.gepetto.toydb.utils.*` exists); (6) Task 1 explains why the constant must stay `const val`; (7) section 2.2 describes desktop first-install handling in `Main.kt:57-84`. |
| 2026-12-12 | Claude (execution) | Plan executed (see section 6). Task 1 changed: the constant is in new file `utils/DefaultBaseUrl.kt`, because common `PlatformSupport.kt` caused a duplicate JVM class (ISS-010). Task 7.7 partly done (ISS-011). Status set to IN PROGRESS. |

---

## 8. Issue and bug log
| ID | Date | Area | Description | Cause | Resolution / Status |
|---|---|---|---|---|---|
| ISS-001 | 2026-12-12 | `ToyRepository.kt:628` (Web) | Changing `Database.kt` migration 9 to seed `DEFAULT_REMOTE_BASE_URL` while leaving `ToyRepository.kt:628` checking only `"https://gepetto.club/database/"` would make fresh Web sessions return `"http://valdetaro.com/database/"` instead of `<page origin>/database/`. | `WasmToyDatabase.open()` unpacks `default_toydb.db` (`user_version = 1`) and runs `Database.kt` migrations 2→9 on Web too. | **Resolved in plan** (Task 2.2 checks both `DEFAULT_REMOTE_BASE_URL` and `"https://gepetto.club/database/"`). |
| ISS-002 | 2026-12-12 | `DefaultBaseUrlTest` (Task 5.2) | Relative path `../composeApp/src/commonMain/composeResources/files/default_toydb.db` fails under `./gradlew :composeApp:desktopTest`. | Gradle runs `:composeApp:desktopTest` with module directory `../composeApp` as `user.dir`. | **Resolved in plan** (Task 5.2 checks both `src/commonMain/...` and `composeApp/src/commonMain/...` with `assertNotNull`). |
| ISS-003 | 2026-12-12 | `HtmlSyncService.kt:52` & `DesktopUpdater.kt:89` (Task 7.7) | Task 7.7 log checks could not see either URL: `HtmlSyncService` printed only `[D/HtmlSyncService] HtmlSyncService`, and `DesktopUpdater.checkForUpdates` logged nothing on HTTP 200. | `GcLog.d(message, vararg args)` has no `tag` parameter (`String.format(TAG, msg)` drops `msg` when `TAG` has no `%s`), and `DesktopUpdater` has no success log. | **Resolved in plan** (Task 3 fixes `HtmlSyncService.kt:52` to single-string `GcLog.d("$TAG: ...")` and adds a `GcLog.d` line in `desktopMain/kotlin/Main.kt`). |
| ISS-004 | 2026-12-12 | `DefaultBaseUrlTest` (Task 5.2) | As first written, `testExistingOldUrlIsNotMigrated` and `testCustomUrlIsNotChanged` could not fail: they create a new database (already at version 9), so reopening ran no migration. | `checkUpgrade()` runs migrations only when `user_version` is below `DATABASE_VERSION`. | **Resolved in plan** (Task 5.2 sets `PRAGMA user_version = 8` before reopening and asserts the version is 9 afterwards). |
| ISS-005 | 2026-12-12 | Manual check (Task 7.7) | Photos can be written to `composeApp/images/` inside the repo during the fresh-install check. | Startup sync runs while the Data Folder dialog is open; with no Data Folder set, `SyncImage.resolveImagesDir()` first uses `~/valdetaro/ToyCollection/ToyDb/images` if it exists, then the relative folders `images`, `../images`, `ToyDb/images`, `../ToyDb/images`, and else `images` (the working directory of `./gradlew :composeApp:run` is `../composeApp`). Not seen happen yet; found by reading the code. | **Mitigated in plan** (check the fallback folders before launch and stop if the absolute one exists; answer the dialog first; after the test, delete only a folder that the test created). |
| ISS-006 | 2026-12-12 | `ToyRepository.kt:628` (Web) | After Task 2.2, a Web user who types exactly `http://valdetaro.com/database/` as Base URL gets `<page origin>/database/` instead. The same was already true for `https://gepetto.club/database/`. | The Web guard cannot tell a typed value from the database seed. | **Accepted** (D4: Web is not in production). Revisit with the Web sync item in `../.agents/TODO.txt`. |
| ISS-007 | 2026-12-12 | iOS build (Task 7.5) | On the owner's Intel Mac, `DEVELOPER_DIR=/Applications/Xcode-26.6.0.app/Contents/Developer ./gradlew :composeApp:compileKotlinIosArm64` printed `compileKotlinIosArm64 SKIPPED` and `BUILD SUCCESSFUL`. Nothing was compiled. | Kotlin 2.5.0 Kotlin/Native supports only Linux x86_64, Windows x86_64 and macOS arm64 hosts ("The Kotlin/Native compiler does not support your current host platform: macos-x86_64"). It disables `iosArm64` and `iosSimulatorArm64` on this host. | **Open (host limit).** Task 7.5 is skipped on Intel and must run on an Apple Silicon Mac. Task 7.5.4 tells agents to treat `SKIPPED` as not run. |
| ISS-008 | 2026-12-12 | `DefaultBaseUrlTest` (Task 5.2) | As written, `testEmptyBaseUrlIsNotChangedOnReopen` could not fail: a new database is already at version 9, so reopening ran no migration. | Same cause as ISS-004. | **Resolved in plan** (the test sets `PRAGMA user_version = 8` before reopening and asserts the version is 9 afterwards). |
| ISS-009 | 2026-12-12 | Updater URL (D3, Tasks 0.5 and 7.7) | `curl` and plain Java fail on `https://gepetto.club/database/version.json` with a TLS `handshake failure`. An agent could think the D3 URL is broken. | The server accepts only RSA key exchange cipher suites. `DesktopUpdater` uses `EnabledCiphersSSLSocketFactory`, which enables them, so the app connects (checked with Java and with `curl --tlsv1.2 --tls-max 1.2 --ciphers AES256-GCM-SHA384`: `200`). | **Info, no code change.** Task 0.5 uses the correct `curl` options. Do not change the updater URL or cipher code. |
| ISS-010 | 2026-12-12 | Task 1 | `compileKotlinDesktop` failed: `Duplicate JVM class name 'com/gepetto/toydb/utils/PlatformSupportKt'` from common and desktop `PlatformSupport.kt`. | Common `PlatformSupport.kt` had only `expect` declarations, which make no JVM class. A top-level `const val` there makes a facade class `PlatformSupportKt` that clashes with the platform files of the same name and package. | **Resolved**: constant moved to new file `commonMain/.../utils/DefaultBaseUrl.kt`. Task 1, section 3 and Task 7.6 updated. |
| ISS-011 | 2026-12-12 | Manual check (Task 7.7) | During `./gradlew :composeApp:run`, the app window closed twice about 15-30 s after start (Gradle exit 0, no exception in stdout), before the Data Folder dialog was answered. | Unknown. The only exit path is the window close request (`Main.kt:122-126`); no agent action reached the window. Possibly closed by hand while the agent worked. | **Open.** Data Folder dialog and Settings Base URL field/placeholder still need a manual check. |
