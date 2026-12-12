# Toy Collection: Change the Default Base URL to `http://valdetaro.com/database/`

**Plan file**: `~/valdetaro/ToyCollection/.agents/BASE_URL_CHANGE_PLAN.md`
**Project**: `~/valdetaro/ToyCollection` (nested repo, module `composeApp`)
**Targets affected**: Desktop (macOS, Windows), Android, iOS. Web is out of scope (section 1.3).
**Status**: NOT STARTED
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
- `composeApp/src/wasmJsMain/kotlin/com/gepetto/toydb/utils/PlatformSupport.wasmJs.kt` (web default is `<page origin>/database/`; its gepetto.club fallback stays).
- `README.md` web hosting section (lines 48-51).
- `DesktopUpdater.kt` and `DesktopUpdaterTest.kt`.
- Historical plans in `.artifacts/` (they record history; do not edit).
- `/ToyCollectionLegacy` (a different app).
- `.agents/TODO.txt` item about web sync (web, later).

---

## 2. How the default URL works today (read this first)

### 2.1 Where the value comes from
`ToyRepository.getBaseUrlSetting()` (`composeApp/src/commonMain/kotlin/com/gepetto/toydb/database/ToyRepository.kt:626`):
1. If `app_settings` has no `base_url` key → returns `getDefaultBaseUrl()` (platform `expect/actual`).
2. On Web (`isWebPlatform()`), if the stored value equals the uncustomized DB seed (`DEFAULT_REMOTE_BASE_URL` or legacy `"https://gepetto.club/database/"`) → returns `getDefaultBaseUrl()` (`<page origin>/database/`). This guard is required because `WasmToyDatabase.open()` (`WasmDatabase.wasmJs.kt:177-181`) also unpacks `default_toydb.db` and runs `Database.kt` migration 9 (`commonMain`).
3. If the key holds `""` → returns `""` (sync disabled by "Reset database"; see `.artifacts/RESET_DB_PLAN.md`, BUG-001).
4. Otherwise → returns the stored value.

### 2.2 How a new install gets its `base_url` (CRITICAL)
- All platforms copy the bundled database `composeApp/src/commonMain/composeResources/files/default_toydb.db` on first install (Desktop `Main.kt:66`, Android `AppMainActivity.kt:61`, iOS `Main.kt:76`, Web `WasmDatabase.wasmJs.kt:177`).
- That bundled file has `PRAGMA user_version = 1` and **no `app_settings` table** (checked with `sqlite3` on 2026-12-12).
- So `checkUpgrade()` (`Database.kt:212`) runs migrations 2 → 9. **Migration 9 (`Database.kt:300`) inserts `base_url = 'https://gepetto.club/database/'`.**
- The schema list seed (`Database.kt:208`) runs only when there is no table at all (`!tableExists || oldVersion == 0`), for example when the bundled copy fails.
- **Conclusion: changing only `getDefaultBaseUrl()` and the seed at line 208 does NOT change new installs. Migration 9's value must change too.**

### 2.3 Why changing migration 9 does not break D2
- Migration 9 runs only for a database whose `user_version` is below 9. Every database that has already reached version 9 never runs it again, so its stored `base_url` stays the same.
- A database below version 9 has no `base_url` key (migrations 2-8 do not insert one; verified with `grep base_url Database.kt`). Such a user already gets the **code default** from `getDefaultBaseUrl()`, which changes in this plan anyway. The statement is `INSERT OR IGNORE`, so it never overwrites a value.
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

### 2.6 All current copies of `https://gepetto.club/database/` in production code
| File | Line | What | Action |
|---|---|---|---|
| `commonMain/.../database/Database.kt` | 208 | schema seed | Task 2 |
| `commonMain/.../database/Database.kt` | 300 | migration 9 seed | Task 2 |
| `commonMain/.../database/ToyRepository.kt` | 628 | web DB-seed guard (check new constant + keep old URL) | Task 2 |
| `androidMain/.../utils/PlatformSupport.kt` | 11 | `getDefaultBaseUrl()` | Task 1 |
| `desktopMain/.../utils/PlatformSupport.kt` | 14 | `getDefaultBaseUrl()` | Task 1 |
| `iosMain/.../utils/PlatformSupport.ios.kt` | 15 | `getDefaultBaseUrl()` | Task 1 |
| `wasmJsMain/.../utils/PlatformSupport.wasmJs.kt` | 41, 44 | web fallback | **No change** (1.3) |
| `desktopMain/.../updater/DesktopUpdater.kt` | 29 | updater URL | **No change** (D3) |
| `commonMain/composeResources/values*/strings.xml` (6 files) | 281 | `base_url_placeholder` | Task 4 |

(All paths are under `composeApp/src/`. Line numbers are from 2026-12-12; search the text if they moved.)

---

## 3. Design

- **One constant** in common code: `DEFAULT_REMOTE_BASE_URL = "http://valdetaro.com/database/"` in `commonMain/kotlin/com/gepetto/toydb/utils/PlatformSupport.kt`.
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

### Task 1: Add the constant and use it in the platform defaults
1. In `composeApp/src/commonMain/kotlin/com/gepetto/toydb/utils/PlatformSupport.kt`, above `expect fun getDefaultBaseUrl()`, add:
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
5. Do not touch the wasmJs file.

### Task 2: Use the constant in the database seeds and Web seed guard
1. File: `composeApp/src/commonMain/kotlin/com/gepetto/toydb/database/Database.kt`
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
2. File: `composeApp/src/commonMain/kotlin/com/gepetto/toydb/database/ToyRepository.kt`, line 628 (`getBaseUrlSetting()`):
   - Change the `isWebPlatform()` condition so both newly seeded Web DBs and existing browser `IndexedDB` snapshots with the old seed resolve to `getDefaultBaseUrlSetting()`:
     ```kotlin
     if (com.gepetto.toydb.utils.isWebPlatform() &&
         (setting == com.gepetto.toydb.utils.DEFAULT_REMOTE_BASE_URL || setting == "https://gepetto.club/database/")
     ) {
         return getDefaultBaseUrlSetting()
     }
     ```

### Task 3: Pin the desktop updater URL and fix sync/updater URL logging
1. File: `composeApp/src/desktopMain/kotlin/Main.kt`, around line 138. Replace:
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
3. File: `composeApp/src/commonMain/kotlin/com/gepetto/toydb/service/HtmlSyncService.kt`, line 52. Replace:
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
   Add `import com.gepetto.toydb.utils.DEFAULT_REMOTE_BASE_URL`.
2. Delete line `<string name="base_url_placeholder">https://gepetto.club/database/</string>` from all 6 files:
   - `composeApp/src/commonMain/composeResources/values/strings.xml`
   - `.../values-de/strings.xml`
   - `.../values-es/strings.xml`
   - `.../values-fr/strings.xml`
   - `.../values-it/strings.xml`
   - `.../values-pt/strings.xml`
3. Confirm there is no other use: `grep -rn base_url_placeholder composeApp/src iosApp` must return nothing.

### Task 5: Tests (`composeApp/src/desktopTest`)
Use `kotlin.test`; test methods start with `test`; restore state in `try/finally` (AGENTS.md rule 5).
1. `service/DatabaseResetServiceTest.kt:180`: replace the literal `"https://gepetto.club/database/"` with `DEFAULT_REMOTE_BASE_URL` (import `com.gepetto.toydb.utils.DEFAULT_REMOTE_BASE_URL`). Leave line 104 as it is: it stores a value on purpose as test data.
2. New file `composeApp/src/desktopTest/kotlin/com/gepetto/toydb/database/DefaultBaseUrlTest.kt`, class `DefaultBaseUrlTest`. Use a temporary directory and `DesktopToyDatabase(path)` like `DatabaseResetServiceTest.withTestEnvironment`, and delete the directory in `finally`. Tests:
   - `testDefaultRemoteBaseUrlValue`: `assertEquals("http://valdetaro.com/database/", DEFAULT_REMOTE_BASE_URL)` and `assertEquals(DEFAULT_REMOTE_BASE_URL, getDefaultBaseUrl())`.
   - `testDesktopUpdaterDefaultUrlUnchanged` (covers D3): `assertEquals("https://gepetto.club/database/version.json", DesktopUpdater.DEFAULT_UPDATE_JSON_URL)`.
   - `testFreshDatabaseSeedsNewUrl`: new empty database file → `ToyRepository(db).getBaseUrlSetting()` equals the new URL, and the raw row `SELECT value FROM app_settings WHERE key='base_url'` equals the new URL.
   - `testBundledDatabaseUpgradeSeedsNewUrl` (covers section 2.2): `:composeApp:desktopTest` runs with `composeApp/` as `user.dir` (while IDE runs may use `ToyCollection/`), so resolve `default_toydb.db` via:
     ```kotlin
     val bundledDb = listOf(
         File("src/commonMain/composeResources/files/default_toydb.db"),
         File("composeApp/src/commonMain/composeResources/files/default_toydb.db")
     ).firstOrNull { it.exists() }
     assertNotNull(bundledDb, "default_toydb.db not found from user.dir=${System.getProperty("user.dir")}")
     ```
     Copy `bundledDb` to the temp dir, open it with `DesktopToyDatabase(path)` (runs migrations 2 → 9), assert `PRAGMA user_version` equals `DATABASE_VERSION` (`9`), and assert both `ToyRepository(db).getBaseUrlSetting()` and the raw `app_settings` row equal `DEFAULT_REMOTE_BASE_URL`.
   - `testExistingOldUrlIsNotMigrated` (covers D2): create a database, set `base_url` to `https://gepetto.club/database/`, close it, open it again (runs `checkUpgrade`), and assert the value is still `https://gepetto.club/database/`.
   - `testCustomUrlIsNotChanged`: same as above with `https://example.com/toys/`.
   - `testEmptyBaseUrlIsNotChangedOnReopen`: create a database, set `base_url` to `""` (the post-"Reset Database to Defaults" state), close it, open it again, and assert `ToyRepository(db).getBaseUrlSetting()` is still `""`.
   `DesktopToyDatabase` calls `checkUpgrade(this)` in its constructor (`composeApp/src/desktopMain/kotlin/com/gepetto/toydb/database/DesktopDatabase.kt:34`, verified 2026-12-12). So opening the file runs the migrations; do not call `checkUpgrade` a second time.
3. Do not change `DesktopUpdaterTest.kt` or `BackupRestoreServiceTest.kt`. They must still pass.

### Task 6: Documentation (`.docs/HOW_IT_WORKS.md`)
Use plain text or Unicode arrows only. No LaTeX (AGENTS.md rule 16).
1. Line 127 (migration list): change to
   `- **Version 9**: Seeded default `base_url` into `app_settings` (`INSERT OR IGNORE`). The value is `DEFAULT_REMOTE_BASE_URL`, now `http://valdetaro.com/database/` (was `https://gepetto.club/database/` before 2026-12). Existing values are never changed.`
2. Line 341: replace `**Settings** $\rightarrow$ **Remote Web Synchronization**` with the verified UI path **`Settings -> Server Sync -> Web Synchronization`** (field **Base URL**; verified against `SettingsScreen.kt:32`, `ServerSyncSettingsTab.kt:842,852`, and `values/strings.xml:85,279,280,290`). Change the default to `http://valdetaro.com/database/` (constant `DEFAULT_REMOTE_BASE_URL` in `utils/PlatformSupport.kt`). Remove "identical to the Toy Collection companion app". Add: "On Web, the default is the page origin followed by `/database/`. A value already stored by an older version is kept."
3. In the same section, add a short paragraph: "The desktop update check does not use the Base URL. It always reads `https://gepetto.club/database/version.json` (`DesktopUpdater.DEFAULT_UPDATE_JSON_URL`)."
4. Search the rest of `.docs/` for `gepetto.club/database` and confirm no other lines describe the current default base URL: `grep -rn "gepetto.club/database" .docs`.

### Task 7: Build and verify
Run each command from `~/valdetaro/ToyCollection`. Use `./gradlew`. Do not run `assemble` and do not build installers.
1. `./gradlew :composeApp:desktopTest` → all tests pass (compare with the Task 0 baseline).
2. `./gradlew :composeApp:compileKotlinDesktop`
3. `./gradlew :composeApp:assembleDebug` (Android debug only)
4. `./gradlew :composeApp:compileKotlinWasmJs` (web must still compile, even though it is out of scope)
5. iOS compile, link, and unit tests (first framework link can take 10-20 min; set generous timeouts and do not run `xcodebuild` at the same time):
   - `./gradlew :composeApp:compileKotlinIosArm64`
   - `./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64`
   - `./gradlew :composeApp:iosSimulatorArm64Test`
6. Grep checks:
   - `grep -rn "gepetto.club/database" composeApp/src --include='*.kt' --include='*.xml'` → only `ToyRepository.kt:628` (legacy Web seed guard), `PlatformSupport.wasmJs.kt`, `DesktopUpdater.kt`, and test files (`DesktopUpdaterTest.kt`, `DatabaseResetServiceTest.kt:104`, `DefaultBaseUrlTest.kt`).
   - `grep -rn "valdetaro.com/database" composeApp/src` → only `PlatformSupport.kt` (`DEFAULT_REMOTE_BASE_URL`) and `DefaultBaseUrlTest.kt`.
7. Manual desktop check (fresh install):
   - Confirm no `Gepetto Toy Database Manager` / `MainKt` process is currently running.
   - Rename the existing desktop database first so the owner's data is safe. Find it in `club.gepetto.utils.getAppDataDir("ToyDatabaseManager")` (on macOS: `~/Library/Application Support/ToyDatabaseManager/toydb.db`). Rename `toydb.db` to `toydb.db.bak-baseurl` (and if `toydb.db-wal` or `toydb.db-shm` exist, rename them alongside `toydb.db`). **Put them back after the test**, and write in section 6 that you did.
   - `./gradlew :composeApp:run`.
   - On first launch with a fresh DB, a non-dismissible **Data Folder** setup dialog appears (`ToyDbNavigation.kt:143-188`). Select a **temporary directory** (for example `/tmp/toydb-baseurl-test-data`) — **never** the owner's live data folder.
   - Confirm stdout/logs show `HtmlSyncService: Starting HTML Sync check. Base URL: http://valdetaro.com/database/` and `ToyDbMain: Checking for desktop updates at https://gepetto.club/database/version.json`, and that startup sync populates the collection on Dashboard.
   - In `Settings -> Server Sync -> Web Synchronization`, confirm the Base URL field shows `http://valdetaro.com/database/` (and if cleared temporarily without saving, the placeholder shows `http://valdetaro.com/database/`).
   - Close the app, delete the test `toydb.db` (and any `-wal`/`-shm` files) plus `/tmp/toydb-baseurl-test-data`, restore `toydb.db.bak-baseurl` (and any backed-up `-wal`/`-shm`) to `toydb.db`, start the app again, and confirm the owner's base URL and data folder are unchanged (D2).
8. Do not stage or commit. Report the list of changed files (`git status --short`) to the owner.

---

## 5. Checklist
- [ ] Task 0: baseline recorded
- [ ] Task 1: constant added; Android, Desktop, iOS defaults use it
- [ ] Task 2: `Database.kt` seed (line 208) and migration 9 (line 300) use the constant; `ToyRepository.kt:628` Web guard checks both new constant and old seed; no new migration
- [ ] Task 3: desktop updater pinned to `DEFAULT_UPDATE_JSON_URL` with URL log in `Main.kt`; `HtmlSyncService.kt:52` `GcLog.d` fixed to log Base URL
- [ ] Task 4: placeholder uses the constant; `base_url_placeholder` removed from 6 files
- [ ] Task 5: tests updated and added (including bundled DB upgrade, empty `""` reset preservation, and updater default URL)
- [ ] Task 6: `HOW_IT_WORKS.md` updated with `Settings -> Server Sync -> Web Synchronization`, no LaTeX left in the edited lines
- [ ] Task 7.1: desktopTest passes
- [ ] Task 7.2-7.5: all targets compile/link and `iosSimulatorArm64Test` passes
- [ ] Task 7.6: grep checks pass
- [ ] Task 7.7: manual desktop check done with temp data folder, owner database restored
- [ ] Task 7.8: changed files reported; nothing staged or committed

---

## 6. Execution notes and results
(Executing agents: write dates, commands, results and test counts here.)

---

## 7. Change log
| Date | Author | Change |
|---|---|---|
| 2026-12-12 | Claude | Plan created from owner decisions D1-D5. Includes findings: new installs get `base_url` from migration 9 (section 2.2); the desktop updater URL depends on `base_url` (section 2.4). |
| 2026-12-12 | Antigravity | Plan reviewed and updated with owner approval: (1) update `ToyRepository.kt:628` Web DB-seed guard so Task 2 does not break Web `<page origin>/database/` resolution; (2) fix `default_toydb.db` relative path lookup in `DefaultBaseUrlTest` and add empty-`base_url` reopen + `DesktopUpdater.DEFAULT_UPDATE_JSON_URL` assertions; (3) fix `HtmlSyncService.kt:52` single-string `GcLog.d` call and add update-URL log in `desktopMain/kotlin/Main.kt` so Task 7.7 log checks work; (4) harden Task 7.7 with temp Data Folder prompt handling and `-wal`/`-shm` backup safety; (5) add `compileKotlinIosArm64` and `iosSimulatorArm64Test` to Task 7.5; (6) pre-fill verified `Settings -> Server Sync -> Web Synchronization` UI path in Task 6.2 and remove Task 4.4 fallback conditional. |

---

## 8. Issue and bug log
| ID | Date | Area | Description | Cause | Resolution / Status |
|---|---|---|---|---|---|
| ISS-001 | 2026-12-12 | `ToyRepository.kt:628` (Web) | Changing `Database.kt` migration 9 to seed `DEFAULT_REMOTE_BASE_URL` while leaving `ToyRepository.kt:628` checking only `"https://gepetto.club/database/"` would make fresh Web sessions return `"http://valdetaro.com/database/"` instead of `<page origin>/database/`. | `WasmToyDatabase.open()` unpacks `default_toydb.db` (`user_version = 1`) and runs `Database.kt` migrations 2→9 on Web too. | **Resolved in plan** (Task 2.2 checks both `DEFAULT_REMOTE_BASE_URL` and `"https://gepetto.club/database/"`). |
| ISS-002 | 2026-12-12 | `DefaultBaseUrlTest` (Task 5.2) | Relative path `composeApp/src/commonMain/composeResources/files/default_toydb.db` fails under `./gradlew :composeApp:desktopTest`. | Gradle runs `:composeApp:desktopTest` with module directory `composeApp/` as `user.dir`. | **Resolved in plan** (Task 5.2 checks both `src/commonMain/...` and `composeApp/src/commonMain/...` with `assertNotNull`). |
| ISS-003 | 2026-12-12 | `HtmlSyncService.kt:52` & `DesktopUpdater.kt:89` (Task 7.7) | Task 7.7 log checks could not see either URL: `HtmlSyncService` printed only `[D/HtmlSyncService] HtmlSyncService`, and `DesktopUpdater.checkForUpdates` logged nothing on HTTP 200. | `GcLog.d(message, vararg args)` has no `tag` parameter (`String.format(TAG, msg)` drops `msg` when `TAG` has no `%s`), and `DesktopUpdater` has no success log. | **Resolved in plan** (Task 3 fixes `HtmlSyncService.kt:52` to single-string `GcLog.d("$TAG: ...")` and adds a `GcLog.d` line in `desktopMain/kotlin/Main.kt`). |
