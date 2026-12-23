# Toy Collection: App Store Release Plan (iPhone and iPad)

**Plan file**: `~/valdetaro/ToyCollection/.agents/APP_STORE_PLAN.md`
**Source**: [`APP_STORE_AUDIT.md`](APP_STORE_AUDIT.md) (items B1-B8 and S1-S8)
**Project**: `~/valdetaro/ToyCollection` (nested repo, module `composeApp`, Xcode wrapper `iosApp/`)
**Status**: IN PROGRESS (started 2026-12-22). Reviewed 2026-12-23 against commit `815e7b4`, version 3.0.47 (247), iOS build 2477. The code work is done, and build 2477 is in TestFlight. **What is left: section 1.4**
**Document nature**: LIVING DOCUMENT. Every agent that works on this plan must follow section 1.

---

## 1. How to use this document

### 1.1 Start or continue the work
1. Read `~/valdetaro/.agents/AGENTS.md` and `~/valdetaro/ToyCollection/.agents/AGENTS.md`.
2. Read section 2 (decisions), section 7 (checklist), section 8 (execution notes) and section 10 (issue log) of this file.
3. Run `git status --short` and `git log -1 --oneline`. If the code changed after the last entry in section 8, check that the line numbers in the task are still correct before you edit.
4. Start with the first task that is not ticked, that has no open decision, and that your computer can do (section 1.3).

### 1.2 Keep it up to date
- **Checklist (section 7)**: tick a task only when its "Done when" checks passed. Use `[~]` for a task that is partly done, and say in section 8 what is left.
- **Execution notes (section 8)**: after each task, add the date, the files changed, the commands run and their results. If you stop in the middle, write the exact next step.
- **Change log (section 9)**: add a line for every change to this plan.
- **Issue log (section 10)**: add every bug or surprise when you find it, also when you solve it at once. Give it the next `ISS-` number.

### 1.3 Which computer
| Mark | Meaning |
|---|---|
| **Any** | Any Mac or PC that can run `./gradlew :composeApp:desktopTest` |
| **M** | An Apple Silicon Mac with Xcode, `xcodegen` and `iosApp/Configuration/Local.xcconfig`. The owner's Intel Mac **cannot** compile the iOS code: Kotlin 2.5.0 skips every iOS task there and still prints `BUILD SUCCESSFUL`. |
| **Owner** | Only the owner can do it: App Store Connect, legal answers, signing, publishing |

### 1.4 Rules
- **Never commit, push or stage.** The owner examines all changes first. This is true for `ToyCollection`, `gepetto.club` and `~/valdetaro`.
- **These repositories are public.** Do not write personal names, private email addresses, passwords or Team IDs in any file. The contact address is only the one that the owner chooses in D4.
- Stay in scope. If you see something else to fix, add it to section 11 and tell the owner.
- Use `./gradlew`. Do not run `gradlew assemble`, and do not build installers.
- User texts: all 6 languages (`en`, `de`, `es`, `fr`, `it`, `pt`), ASD-STE100 for English, no LaTeX. Translate for meaning, and use the same words as the other help files of that language.
- If a test fails, assume first that your change caused it. Do not change an existing test to make it pass.
- Do not use the owner's real data for tests. Do not upload to the owner's server.

### 1.4 What is left (2026-12-23)
In this order. The tasks have the details.

| # | Work | Who | Task |
|---|---|---|---|
| 1 | In App Store Connect, answer the encryption questions (standard algorithms, not in France), and remove France from the countries | Owner | T16 |
| 2 | Publish 3.0.48 (248) to TestFlight and Google Play, then look for the events in Firebase | Owner | T21, T22 |
| 3 | Finish the checks on a real iPhone and iPad, with the TestFlight build | Owner, agent | T13 |
| 4 | Confirm the English privacy text, and the rights to the pictures (D7) | Owner | T4, T17 |
| 5 | Fill in the App Store Connect forms | Owner | T16 |
| 6 | Final check and submit | Owner | T17 |

---

## 2. Owner decisions

### 2.1 Already decided: do not open again
| ID | Decision |
|---|---|
| OD-1 | The name under the iOS icon is **Toy Collection**. |
| OD-2 | The database is in Application Support. Photos (`data/`) are excluded from iCloud backup. |
| OD-3 | `http://` addresses are permitted (`NSAllowsArbitraryLoads: true`). |
| OD-4 (2026-12-22) | **The sync behavior is intended.** A newer catalog on the server replaces the local toys, manufacturers and categories. Do not change `HtmlSyncService`. Only the help changes (task T3). |
| OD-5 (2026-12-22) | **The catalog stays complete**, with acquisition details and prices. It is the owner's real database, at one URL, and it is also the example for new users. Do not remove, shorten or hide data, and do not make a second database. Audit item B7 is closed. |
| OD-6 (2026-12-23) | **The app has analytics on all platforms, also iOS and Android**, and the support pages and the privacy policy are the same for all platforms. |

### 2.2 Open: ask the owner
Ask only for the decision that blocks the next task. Write the answer and the date in this table.

| ID | Question | Recommended | Blocks | Answer |
|---|---|---|---|---|
| D1 | Sell in France in the first version? | **No, add France later.** Apple's table asks for a French encryption declaration only if the app is sold in France. | T12, T16, T19 | **Changed 2026-12-23: not in France for now.** France can come in a later version, after T19. (First answer, 2026-12-22: yes, from the start.) |
| D2 | At first launch on iOS, keep the bundled copy of the owner's catalog, and not delete its toys? | **Yes.** It is one deleted line. New users see the full catalog at once, also without a network. | T5 | **Yes** (2026-12-22): the owner said to do what is possible on the Intel Mac, after T5 was listed as "needs your OK". |
| D3 | Name in the App Store (maximum 30 characters)? | **Gepetto Toy Collection** (22). It is similar to the icon name, as Guideline 2.3.8 asks. No code changes. First look at the name that the App Store Connect record already has. | T11, T16 | **Gepetto Toy Collection** (2026-12-22) |
| D4 | Which contact email address can be public? | An address only for app support, not a personal one | T4, T10, T16 | **Answered** (2026-12-22). `luizclaudio@valdetaro.com`, on the support pages and in the French declaration (T19). **Changed 2026-12-23**: the app shows no email address, only a link to the support page. |
| D5 | Does the web server of `valdetaro.com` keep access logs with IP addresses, and for how long? | Do not log `/database/`, or do not keep the IP address. Then "Data Not Collected" is correct. | T4, T16 | **No, the server keeps no IP addresses** (2026-12-22). "Data Not Collected" is no longer possible, because the app now has analytics (T16). |
| D6 | Move the SFTP password to the iOS Keychain in this version? | **Yes**, but it is not required. It must not delay the release. | T8 | **No, not in this version** (2026-12-23). The password stays in the app database, as the privacy policy says. |
| D7 | Can you use the manufacturer pictures and the home screen drawing in a public app? | The owner confirms the source of both | T17 | open |

---

## 3. Report items and tasks
| Report item | Task | Needs |
|---|---|---|
| B1 Encryption answer | T12, T16, T19 | D1 |
| B2 New build | T12, T13, T14 | T1 to T9 |
| B3 "Android" in the help | T2 | - |
| B4 Privacy policy | T1, T4, T10 | D4, D5 |
| B5 Empty first launch | T5 | D2 |
| B6 Sync warnings | T3 | - |
| B7 Acquisition details | Closed (OD-5) | - |
| B8 Contact, store text, screenshots | T4, T10, T11, T15, T20 | D3, D4 |
| S1 Plain HTTP | T16 (text for the reviewer) | - |
| S2 SFTP password | T8 | D6 |
| S3 Privacy manifest | T6 | - |
| S4 App name | T11, T16 | D3 |
| S5 Personal framing | T16 (review notes). No code change, because of OD-5. | - |
| S6 Rights to pictures | T17 | D7 |
| S7 Library versions | T9 | - |
| S8 Debug log | T7 | - |

---

## 4. Facts that the tasks use (checked again 2026-12-23)
- **Baseline** (`815e7b4`, Apple Silicon Mac): `desktopTest` 77 tests, `iosSimulatorArm64Test` 25 tests, 0 failed.
- **Help filter**: `filterPlatformContent()` in `ui/InfoScreen.kt` has the tags `desktop`, `web`, `android` and `ios`. The `android` tag means "phone or tablet": it is active on iOS also, and `<lang>_server_sync.md:32-34` depends on that. **Do not change this meaning.**
- **One privacy text for all platforms** (changed 2026-12-23): `<lang>_privacypolicy.md` has no platform tags. It names Google Analytics, `valdetaro.com` and the support page. The support pages have the same text.
- **Analytics on iOS** (new 2026-12-23): `AnalyticsBridge.swift` sends the events to Firebase (`FirebaseAnalyticsCore`, 12.19.3 in `Package.resolved`). A release build sends events only if `GoogleService-Info.plist` is in the app (T21).
- **`gcadslib` 0.4.6** is only in mavenLocal, not on Maven Central. Another computer cannot build this version until the library is there (ISS-009).
- **First launch**: `iosMain/kotlin/Main.kt` copies `default_toydb.db` (1,643 toys, 198 manufacturers, 1,529 toys with a main photo name) and, since T5, keeps the toys.
- **Why the delete was not necessary**: the bundled file has no `app_settings` table, so there are no `html_sync_imported_*` values. `HtmlSyncService` reads an empty date as "server is newer" (lines 78, 115 and 161) and replaces everything in one transaction. If the server does not answer, nothing is deleted. A temporary test on 2026-12-22 showed that the database upgrade keeps all 1,643 bundled toys and makes no `html_sync_imported_*` value.
- **Photos** are not in the app. They download when they are shown, and are then saved.
- **Web** (corrected 2026-12-23): `https://gepetto.club` is the owner's server and works in Safari on iOS. Use it for every URL that Apple or a user opens (owner decision). `curl` and `openssl` fail by default, because the server offers only RSA key exchange: no forward secrecy and no TLS 1.3.
- **Shared web policy**: `gepetto.club/privacypolicy_<lang>.html` is for all of the owner's apps. Do not change it in this plan.

---

## 5. Tasks: code and text

### T1. Add an `ios` tag to the help filter — Any
> **Done.** The steps below are a record of the work. Line numbers are from commit `bef0200`.

**File**: `composeApp/src/commonMain/kotlin/com/gepetto/toydb/ui/InfoScreen.kt:424`
1. Add a parameter after `isWeb`:
   ```kotlin
   isIos: Boolean = PlatformHostHelper.getPlatformName() == "iOS"
   ```
   `PlatformHostHelper` is already used in this file (line 411).
2. Add to `platformMap`: `"ios" to isIos` and `"!ios" to !isIos`. Do not change the other entries.
3. In `InfoPlatformFilterTest.kt`, add `testIosTagFiltering`: a text with an `ios` block and a `!ios` block, checked for iOS, Android, desktop and web. Also check that an `android` block still shows on iOS.

**Done when**: the new test and all old tests pass.

### T2. Remove "Android" from the help (B3) — Any
> **Done.** The steps below are a record of the work. Line numbers are from commit `bef0200`.

**Files**: line 25 of `composeApp/src/commonMain/composeResources/files/<lang>_your_collection.md`. Change only the bold label:

| Language | Old | New |
|---|---|---|
| en | `**Android and iOS**:` | `**Phone and tablet**:` |
| de | `**Android und iOS**:` | `**Smartphone und Tablet**:` |
| es | `**Android e iOS**:` | `**Teléfono y tableta**:` |
| fr | `**Android et iOS** :` | `**Téléphone et tablette** :` |
| it | `**Android e iOS**:` | `**Telefono e tablet**:` |
| pt | `**Android e iOS**:` | `**Celular e tablet**:` |

**Test**: make `composeApp/src/desktopTest/kotlin/com/gepetto/toydb/ui/HelpTextPlatformTest.kt`. Find the `files` folder in the same way as `DefaultBaseUrlTest.kt:96-100` (two possible paths, then `assertNotNull`). For each language and each topic (`about`, `your_collection`, `general`, `backup_restore`, `server_sync`, `categories`, `privacypolicy`, `terms`, `sftp_setup`), filter the text for iOS (`isDesktop = false, isWeb = false, isIos = true`), then check that the result:
- does not contain `Android`, `Google Play` or `Play Store` (ignore upper and lower case). "Google Cloud" in `sftp_setup` is correct;
- does not contain `<!--` or `{{`.

**Done when**: `HelpTextPlatformTest` passes. To prove that the test works, put "Android" back in one file, see the test fail, then undo it.

### T3. Help: sync warnings and backup reminder (B6) — Any
> **Done.** The steps below are a record of the work. Line numbers are from commit `bef0200`.

Use these texts. In all three places, keep an **empty line** between the new text and a `---` line: without it, the Markdown shows the text as a title.

**a) `<lang>_your_collection.md`**: after line 4, before the first `---`, between `<!-- !web -->` and `<!-- /!web -->`:
- **en**: `**Important**: Do Step 1 before you add your own toys. While the app is connected to Gepetto's collection, each update from the server replaces the toys, manufacturers, and categories on this device with the server's copy. Anything that you added is deleted.`
- **de**: `**Wichtig**: Führen Sie Schritt 1 aus, bevor Sie eigene Spielzeuge hinzufügen. Solange die App mit Gepettos Sammlung verbunden ist, ersetzt jede Aktualisierung vom Server die Spielzeuge, Hersteller und Kategorien auf diesem Gerät durch die Kopie des Servers. Alles, was Sie hinzugefügt haben, wird gelöscht.`
- **es**: `**Importante**: Realice el Paso 1 antes de agregar sus propios juguetes. Mientras la aplicación está conectada a la colección de Gepetto, cada actualización del servidor reemplaza los juguetes, los fabricantes y las categorías de este dispositivo por la copia del servidor. Todo lo que haya agregado se elimina.`
- **fr**: `**Important** : Effectuez l'Étape 1 avant d'ajouter vos propres jouets. Tant que l'application est connectée à la collection de Gepetto, chaque mise à jour du serveur remplace les jouets, les fabricants et les catégories de cet appareil par la copie du serveur. Tout ce que vous avez ajouté est supprimé.`
- **it**: `**Importante**: Esegui il Passaggio 1 prima di aggiungere i tuoi giocattoli. Finché l'applicazione è collegata alla collezione di Gepetto, ogni aggiornamento dal server sostituisce i giocattoli, i produttori e le categorie su questo dispositivo con la copia del server. Tutto ciò che hai aggiunto viene eliminato.`
- **pt**: `**Importante**: Faça o Passo 1 antes de adicionar seus próprios brinquedos. Enquanto o aplicativo estiver conectado à coleção do Gepetto, cada atualização do servidor substitui os brinquedos, os fabricantes e as categorias deste dispositivo pela cópia do servidor. Tudo o que você adicionou é excluído.`

**b) `<lang>_server_sync.md`**: a new list item after line 18, with 2 spaces before the `-`, between `<!-- !web -->` and `<!-- /!web -->`:
- **en**: `  - **Automatic Updates**: The app also checks this URL each time it starts. If the server has newer data, the app replaces the toys, manufacturers, and categories on this device with the server's copy. Upload your changes before you update the server from another device.`
- **de**: `  - **Automatische Aktualisierungen**: Die App prüft diese URL auch bei jedem Start. Wenn der Server neuere Daten hat, ersetzt die App die Spielzeuge, Hersteller und Kategorien auf diesem Gerät durch die Kopie des Servers. Laden Sie Ihre Änderungen hoch, bevor Sie den Server von einem anderen Gerät aus aktualisieren.`
- **es**: `  - **Actualizaciones automáticas**: La aplicación también comprueba esta URL cada vez que se inicia. Si el servidor tiene datos más recientes, la aplicación reemplaza los juguetes, los fabricantes y las categorías de este dispositivo por la copia del servidor. Suba sus cambios antes de actualizar el servidor desde otro dispositivo.`
- **fr**: `  - **Mises à jour automatiques** : L'application consulte aussi cette URL à chaque démarrage. Si le serveur a des données plus récentes, l'application remplace les jouets, les fabricants et les catégories de cet appareil par la copie du serveur. Envoyez vos modifications avant de mettre à jour le serveur depuis un autre appareil.`
- **it**: `  - **Aggiornamenti automatici**: L'app controlla questo URL anche a ogni avvio. Se il server ha dati più recenti, l'app sostituisce i giocattoli, i produttori e le categorie su questo dispositivo con la copia del server. Carica le tue modifiche prima di aggiornare il server da un altro dispositivo.`
- **pt**: `  - **Atualizações Automáticas**: O app também consulta essa URL sempre que é iniciado. Se o servidor tiver dados mais recentes, o app substitui os brinquedos, os fabricantes e as categorias deste dispositivo pela cópia do servidor. Envie suas alterações antes de atualizar o servidor a partir de outro dispositivo.`

**c) `<lang>_backup_restore.md`**: a new list item after line 6, between `<!-- ios -->` and `<!-- /ios -->` (needs T1). Reason: photos that the user adds are not in the iCloud backup (OD-2).
- **en**: `- Make a backup before you change to a new iPhone or iPad. The iCloud backup does not include your toy photos.`
- **de, es, fr, it, pt**: translate this sentence.

**Test**: add to `HelpTextPlatformTest`, for each language: text **a** and text **b** are in the filtered text for iOS, Android and desktop, and are not in the text for web. Text **c** is only in the text for iOS.

**Done when**: the tests pass, and the desktop app shows **a** and **b** correctly in Info → Your Collection and Info → Server Sync, in English and one other language.

### T4. Privacy policy and contact (B4, B8) — Any — D4, D5
> **Written, tested and published.** The first version was for iOS only. On 2026-12-23 the owner changed it to one text for all platforms.

**Files**: `<lang>_privacypolicy.md` and `<lang>_about.md` in 6 languages. These files are the correct text: the old draft is removed from this plan.
- The policy names Google Analytics, the server `valdetaro.com`, the SFTP password in the app database, and how to delete the data.
- The app shows no email address. Both files have a link to `https://gepetto.club/database/toycollectionsupport_<lang>.html`.
- `HelpTextPlatformTest.testPrivacyPolicyAndSupportPageOnAllPlatforms` checks this for each language and platform.
- If you change the policy, change the 6 support pages also (T10).

**Left**: the owner confirms that the English text is correct (write the date in section 8). The usage statistics part is correct for iOS only when T21 is done.

### T5. Show the catalog at first launch (B5) — edit: Any, check: M — needs D2
> **Done.** The steps below are a record of the work. Line numbers are from commit `bef0200`.

**File**: `composeApp/src/iosMain/kotlin/Main.kt:88-96`
1. Delete the line `database.execute("DELETE FROM toys")`. Keep the line that deletes `html_sync_imported_%`.
2. Correct the two log messages, and add a comment: the bundled catalog stays, so the app is not empty without a network. The first sync replaces it (section 4).
3. Do not change Android, desktop or web (section 11, F1).
4. In `.docs/HOW_IT_WORKS.md`, section 8 ("SQLite Database File"), say that iOS keeps the bundled toys until the first sync.

**Test**: in `DefaultBaseUrlTest.kt`, add `testBundledCatalogIsReadyForFirstLaunch`. Copy the bundled database, open it, and check that it has more than 1,000 toys and no `html_sync_imported_%` key.

**Done when**: the test passes, and on an iPhone or simulator (T13):
- new install **in airplane mode**: the Dashboard shows the toys;
- new install **with a network**: after some seconds the toy count is the same as in the server catalog;
- after **Reset Database to Defaults** and a restart: 0 toys, and nothing downloads.

### T6. Privacy manifest (S3) — edit: Any, check: M
> **Edited and uploaded.** The file now also declares the analytics data: Product Interaction, Device ID and Coarse Location, not linked, not for tracking. Left: the owner confirms that Apple sent no "ITMS-91053" email for build 2477.

**File**: `iosApp/iosApp/PrivacyInfo.xcprivacy`. Add to `NSPrivacyAccessedAPITypes`:
```xml
<dict>
    <key>NSPrivacyAccessedAPIType</key>
    <string>NSPrivacyAccessedAPICategorySystemBootTime</string>
    <key>NSPrivacyAccessedAPITypeReasons</key>
    <array><string>35F9.1</string></array>
</dict>
```
**Done when**: `plutil -lint iosApp/iosApp/PrivacyInfo.xcprivacy` prints `OK`, and Apple sends no "ITMS-91053" email after the T14 upload.

### T7. No debug log in the release build (S8) — edit: Any, check: M
> **Done.** The steps below are a record of the work. Line numbers are from commit `bef0200`.

**File**: `composeApp/src/iosMain/kotlin/Main.kt:42`
```kotlin
@OptIn(kotlin.experimental.ExperimentalNativeApi::class)
if (Platform.isDebugBinary) GcLog.plant(GcLog.DebugTree())
```
Put the `@OptIn` on the function if the compiler does not accept it on the statement. `Platform` is `kotlin.native.Platform`. `GcLog` writes nothing when no tree is planted.

**Done when**: a Debug build writes `GcLog` lines in the Xcode console, and a Release build does not.

### T8. SFTP password in the Keychain (S2) — M — needs D6
> **Not in this version** (D6). Checked 2026-12-23: the password is still in `app_settings`, as the privacy policy says. If you do this task later, the privacy text is now for all platforms, so the sentence in step 7 must be correct for all of them.

Not required for the release. If it causes problems, stop, write them in section 10, and continue with T9.

1. New `expect object SecretStorage` in `commonMain/.../platform/SecretStorage.kt`:
   ```kotlin
   expect object SecretStorage {
       val isAvailable: Boolean
       fun get(key: String): String?
       fun put(key: String, value: String): Boolean
       fun remove(key: String)
       fun clear()
   }
   ```
2. `actual` files named `SecretStorage.<platform>.kt`, as for `SettingsStorage`. Android, desktop and web: `isAvailable = false`, and the functions do nothing. Those platforms must work exactly as before.
3. iOS `actual`: Keychain items of class `kSecClassGenericPassword`, with service `com.gepetto.slotcarscollection.secrets`, account = key, and `kSecAttrAccessible` = `kSecAttrAccessibleWhenUnlockedThisDeviceOnly` (not copied to other devices). In `put`, delete the old item, then use `SecItemAdd`, and return `true` only for `errSecSuccess`. Never write the value to the log.
4. In `ToyRepository.kt:605-612`, use new private functions for `sftp_password` and `sftp_key_passphrase`:
   - **read**: if `SecretStorage` is not available, use `getAppSetting`. If it is available and the database still has a value, put it in the Keychain, delete it from the database **only if `put` returned `true`**, and return it. In all other cases, return `SecretStorage.get(key)`.
   - **write**: if available, `put` (or `remove` for `null`) and delete the database value. If `put` returns `false`, keep the value in the database, so that the user does not lose it.
5. In `iosMain/kotlin/Main.kt`, in the `isInitialInstall` block, call `SecretStorage.clear()`. iOS keeps Keychain items when the user deletes the app, and the privacy policy says that the data is deleted.
6. Update "Secrets Excluded" in `.docs/HOW_IT_WORKS.md`.

7. In the privacy policy, change the sentence about the SFTP password to "The app saves your SFTP password in the iOS Keychain." Change it in `<lang>_privacypolicy.md` (between `ios` tags, because the text is for all platforms) **and** in `website/toycollectionsupport_<lang>.html` (T10), in 6 languages.

**Tests**: `BackupRestoreServiceTest` must pass with no change. In `iosTest`, add tests for put, get, replace, remove, and the move from the database. The Keychain can refuse access in a simulator test without an app (`errSecMissingEntitlement`, -34018). If it does, check by hand and write it in section 10.

**Done when**: on a device, a password saved with build 2457 still works after the update, `sftp_password` is not in `toydb.db`, and a new install after deleting the app has no password.

### T9. Fixed library versions (S7) — M
> **Done.** The steps below are a record of the work. Line numbers are from commit `bef0200`.

`Package.resolved` is inside the generated Xcode project, which git ignores.
1. Run `cd iosApp && xcodegen`, then `xcodebuild -resolvePackageDependencies -project iosApp.xcodeproj -scheme iosApp`.
2. Copy `iosApp.xcodeproj/project.xcworkspace/xcshareddata/swiftpm/Package.resolved` to `iosApp/Package.resolved`.
3. In `iosApp/project.yml`, under `options`, add a `postGenCommand` that makes the `swiftpm` folder and copies `Package.resolved` into it.
4. Change the comment "Package.resolved is not committed" on the Citadel line.
5. Write the version and revision of `swift-nio-ssh` in section 8, and tell the owner that it is a fork (`Wellz26/swift-nio-ssh`).

**Done when**: after you delete `iosApp.xcodeproj` and run `xcodegen` again, the build uses the same versions, and `git status` shows `iosApp/Package.resolved` as a new file.

---

## 6. Tasks: web, store and release

### T10. Support and privacy page (B4, B8) — D3, D4, T4
> **Done.** Checked 2026-12-23: all 6 addresses answer `200`, and the pages on the server are identical to the files in `website/`.

- **Files**: `ToyCollection/website/toycollectionsupport_<lang>.html`, 6 languages, for all platforms. They have a support part and a privacy part (`id="privacy"`), and no analytics script.
- **Support URL**: `https://gepetto.club/database/toycollectionsupport_<lang>.html`
- **Privacy URL**: the same address with `#privacy`
- The first names, `toycollectionios_<lang>.html`, are not on the server (`404`). Do not use them.
- The local `gepetto.club` repo does not have these pages, and the `github.io` address answers `404`. The owner uploads the files to the server.
- To test with `curl`, use `--tls-max 1.2 --ciphers AES256-SHA:AES128-GCM-SHA256` (section 4, "Web").

### T11. App Store texts (B8, S4) — Any — needs D3
> **Done.** All fields are in their limits, and no file contains a forbidden word. The addresses are correct since T20.

Make `store/ios/<lang>.md` in 6 languages, with these fields. Do not change `store/*.txt`, which are for Google Play.

| Field | Maximum | English text |
|---|---|---|
| Name | 30 | from D3 |
| Subtitle | 30 | `Catalog toys, trains & models` (29) |
| Keywords | 100 | `slot car,scale model,train,model kit,die cast,collector,inventory,collectible,hobby,catalog,diorama` (99) |
| Promotional text | 170 | `Keep your whole toy collection in your pocket: photos, makers, scales, prices, and notes. No account and no ads.` |
| Description | 4000 | `store/<lang>_fulldescription.txt` with the changes below |

Changes to the description, in each language:
1. Replace the app name in line 1 with the D3 name.
2. Delete line 5 (Play Store, macOS and Windows).
3. After line 3, add: "The app opens with Gepetto's own collection as an example. When you are ready, one button clears it so that you can start your own."
4. Line 48: remove the word for "Free" from the heading.
5. Change "manufacturer logos" to "manufacturer pictures".

**Done when**: a script shows that every field is in its limit, in characters and not bytes, and that no file contains "Android", "Google", "Play Store" or "Windows".

### T12. New version (B2) — edit: Any — needs T1 to T7, D1
> **Done, now 3.0.48 (248), iOS build 2487** (2026-12-23). The published version is still 3.0.47. `libs.versions.toml` and `project.yml` agree. The encryption key is not in `project.yml` or `Info.plist`. The desktop installers are published, so `website/version.json` is now 3.0.47 (2474 and 2475), and the published copy is the same. Use the steps below again for the next build.

1. Read the current values, then add 1 to `versionCode` and to the last number of `versionName` in `gradle/libs.versions.toml:6-7` (today 248 and 3.0.48).
2. In `iosApp/project.yml:15-16`, set `MARKETING_VERSION` to the same name and `CURRENT_PROJECT_VERSION` to `versionCode * 10 + 7` (249 gives 2497).
3. **Do not change `website/version.json`.** The desktop updater reads the published copy, so users would see an update that does not exist. It changes only when the owner publishes new desktop installers.
4. Encryption key (B1): delete `ITSAppUsesNonExemptEncryption` from `iosApp/project.yml`. App Store Connect then asks the questions for this build, and the owner answers them in T16. `iosApp/iosApp/Info.plist` is generated: run `xcodegen` (M) so that it changes also.

**Done when**: `VersionDisplayTest` passes, and the version numbers agree in both files.

### T13. Build and test on iOS (B2, B5) — M
> **Partly done.** Build and tests pass (2026-12-23), and the simulator checks were done with 3.0.46. The list in step 4 shows what no agent or owner has recorded. Use the build from T21, not 2477.

1. `uname -m` must print `arm64`. If `xcode-select -p` does not show an Xcode, put `DEVELOPER_DIR=/Applications/<Xcode>.app/Contents/Developer` in front of the commands. Do not change the system setting.
2. Run, one at a time (the first link can take 10 to 20 minutes):
   - `./gradlew :composeApp:compileKotlinIosArm64 --console=plain`
   - `./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64 --console=plain`
   - `./gradlew :composeApp:iosSimulatorArm64Test --console=plain`
   If a task line ends with `SKIPPED`, it did not run.
3. Install on an iPhone with `./run-on-device.sh`, and on an iPad or a 13" iPad simulator.
4. Check, on iPhone **and** iPad:
   - [ ] New install in airplane mode, and new install with a network (T5). *Simulator: passed.*
   - [ ] Update from the TestFlight build 2457: the user's own toys and settings stay. *Simulator: passed from build 2417.*
   - [ ] Add a toy with a photo from the photo picker
   - [ ] Backup, reset, and restore. *Simulator: passed.*
   - [ ] Info: all 8 tabs in 6 languages, with no "Android" and no `<!--`. *The text is checked by `HelpTextPlatformTest`; look at the layout.*
   - [ ] The support link in Info → About and Info → Privacy opens the page
   - [ ] Rotation, iPad split view, dark mode, large text. *iPad simulator: landscape and dark mode passed.*
   - [ ] SFTP test connection, with the local network question
5. Also do the open checks 4.3 to 4.6 in `.artifacts/IOS_PORT_PLAN.md` ("Phase 4").

**Done when**: all points pass on both devices. Write each problem in section 10.

### T14. Upload to TestFlight — Owner, M
> **Uploaded** (owner, 2026-12-23): build 2477. `.docs/published_versions.md` shows iOS testing 247. Left: confirm that there is no Apple email about the privacy manifest (T6), and that Info → Privacy shows the new text.

In Xcode: scheme `iosApp`, "Any iOS Device", **Product → Archive**, then **Distribute App → App Store Connect**. Install the build from TestFlight, and open Info → Privacy to see the new text. The build can show "Missing Compliance" until the encryption questions are answered (T16) and Apple accepts the French document (T19). Look for emails from Apple (T6). After the upload, the owner updates `.docs/published_versions.md`.

### T15. Screenshots (B8) — M — after T13
> **Done.** Checked 2026-12-23: 5 iPhone and 5 iPad pictures, all with the correct size. They are from 3.0.46; the later changes are not visible in them. Before the upload, the owner looks at `ipad_2_dashboard.png` (ISS-004) and at the home pictures (D7).

- 6.9" iPhone (1320 × 2868) and 13" iPad (2064 × 2752), from the simulator (`Cmd + S`). Save them in `store/ios/`.
- Home, Dashboard, one category, toy detail, manufacturer detail. For the toy detail, choose a toy that came from a shop or an auction website.
- English is the minimum. App Store Connect uses it for languages that have no screenshots.

**Done when**: `sips -g pixelWidth -g pixelHeight store/ios/*.png` shows the correct sizes, and no picture shows an Android bar.

### T16. App Store Connect forms (B1, B8, S1, S5) — Owner
An agent can prepare the texts. The owner enters them, answers the legal questions and accepts the agreements.
1. **Name, subtitle, keywords, description, screenshots**: from T11 and T15.
2. **Support URL and Privacy Policy URL**: from T10.
3. **App Privacy** (changed 2026-12-23, the app now has analytics): declare Product Interaction, Device ID and Coarse Location, for Analytics, not linked to the user, not used for tracking. Do not select Data Not Collected. Check these against Google's current list for Firebase Analytics. They are the same as in `PrivacyInfo.xcprivacy`.
4. **Age rating**: 4+. **Kids Category**: No.
5. **Countries**: all, **without France** for now (D1). Remove it under Pricing and Availability. This must agree with the encryption answers.
6. **Encryption**: answer for the app as it is. It uses standard algorithms (SSH) that are **in addition to** the encryption in iOS. Write Apple's result in section 8. If Apple asks for no document, the key can come back as `false` in a later version, so that Apple does not ask each time. For the first version, answer that the app is not available in France (D1). When France is added later, Apple asks for the French declaration: upload the document from T19. When Apple accepts it, App Store Connect gives a code: put it in `iosApp/project.yml` as `ITSEncryptionExportComplianceCode`, with `ITSAppUsesNonExemptEncryption: true`, for later versions.
7. **EU trader status (DSA)**: required to sell in the EU. The contact details become public.
8. **Review notes**, for D2 = Yes:
   > Toy Collection is a catalog app for toy and model collectors. No account is necessary. The app opens with a complete example: the developer's own collection, which is in the app and is updated from the developer's server. To start your own collection: Settings → Backup & Restore → Reset Database to Defaults. To add an item: Dashboard → category → +. Photos come from the system photo picker. Settings → Server Sync is optional, for collectors who have their own web or SFTP server. NSAllowsArbitraryLoads is enabled because these personal servers, often on a home network, frequently do not have HTTPS.

### T19. French encryption declaration (B1, D1) — Owner — start early, it is the slowest step
> **Not necessary for the first version** (D1, 2026-12-23). Do this task before France is added.

Supplying encryption in France requires a declaration to the French agency ANSSI. Apple asks for the result when an app has its own encryption and is sold in France.
1. Fill in the online form: https://demarche.numerique.gouv.fr/commencer/declaration-relative-a-un-moyen-de-cryptologie (in French). ANSSI accepts declarations only there. **Contact email for this declaration**: `luizclaudio@valdetaro.com` (owner decision, 2026-12-22). Use it in the form and in both brochures. It is the same as the contact address of the app (D4).
2. The form asks for a company registration extract that is less than 3 months old (or the equivalent document for a company outside France), a commercial brochure, and a technical brochure. An agent can write drafts of both brochures. The technical facts are: SFTP client only, library Citadel 0.12.1 (SwiftNIO SSH and BoringSSL), standard algorithms, password authentication, no encryption of the owner's own design.
3. In the same declaration, ask for the class "grand public" (mass market). ANSSI says that it must be requested at that moment.
4. Upload the certificate ("attestation de déclaration") in App Store Connect, under the encryption documents.

**Time**: ANSSI gives up to 2 months for the "grand public" decision. Developers on Apple's forum report that Apple's own check of the document can also take some weeks. **If it takes too long**: the owner can release first without France, and add France when the document is accepted. This is not legal advice.

**Done when**: App Store Connect shows the document as accepted. Write the date in section 8.

### T17. Final check and submit — Owner — needs D7 and all tasks above
- [ ] The catalog server `http://valdetaro.com/database/` works: a new install gets the server catalog. The bare folder address answers `404` (2026-12-23), so do not use it as the test. Keep the server on during the review.
- [ ] All URLs from T10 answer.
- [ ] D7 is answered.
- [ ] The build in App Store Connect is the one tested in T13 and T14.
- [ ] Submit, with **manual release**. Write the date and Apple's answer in section 8. If Apple rejects the app, copy the guideline number and the reason to section 10.

### T18. Finish the documents — Any
- [x] Filter tags in `.docs/HOW_IT_WORKS.md`.
- [ ] `~/valdetaro/.agents/APP_STORE_PUBLISHING_GUIDE.md`, Toy Collection part, is old again: line 58 says "Data Not Collected" and an empty `NSPrivacyCollectedDataTypes`, and line 63 says that iOS has its own policy at `toycollectionios_<lang>.html`.
- [ ] `APP_STORE_AUDIT.md`, lines 60 and 132, also say "Data Not Collected". Add a note that this plan replaces it.
- [ ] `.docs/published_versions.md` shows Desktop Mac Intel 244, but the GitHub release has a new Intel installer from 2026-12-23. The owner confirms and corrects it.
- After the release, ask the owner if this plan and the audit can move to `.artifacts/`, as for the other finished plans.

### T20. Correct the addresses in the App Store texts — Any
> **Done** (2026-12-23). All 6 addresses answer `200`, and each page has the `#privacy` part.

In `store/ios/<lang>.md` (6 files, lines 16 and 19), change `toycollectionios_` to `toycollectionsupport_`.

**Done when**: `git grep toycollectionios -- store` finds nothing, and all 6 addresses answer `200`.

### T21. Make the TestFlight build report analytics — M — before T13, T14 and T16
> **Steps 2 to 5 done** (2026-12-23), and a Release build on a simulator sent an event. Left: step 7 (upload 2487 and look in Firebase). Step 6 on a real iPhone is optional.

**Problem** (ISS-007): the code is complete, but the app has no Firebase configuration. `GoogleService-Info.plist` is not in `iosApp/iosApp/`, in git, or in the generated Xcode project. In a release build, `AnalyticsBridge.start()` then stops at `guard configured else { return }`: no bridge is registered, every event is dropped, and nothing shows the error. Events: `toy_collection_mobile_new_installation` (one time) and `toy_collection_mobile_home_impression` (one time for each start).

**Owner decision (2026-12-23)**: the app has analytics (OD-6), so the file is necessary.

**Step 1. Confirm the problem (owner).** Open build 2477 from TestFlight, then look in Firebase → Analytics → Realtime. If the two events come from iOS, write that in section 8, do only step 4, and close this task.

**Step 2. Get the file (owner).** In the Firebase console, use one project for Toy Collection, with Google Analytics on. Do not use the FunHouse or Lap Counter project.
1. Add an iOS app with bundle ID `com.gepetto.slotcarscollection`, if it is not there.
2. Download `GoogleService-Info.plist`. Do not change its name.
3. In Google Cloud, limit its API key to this bundle ID.

**Step 3. Put the file in the app (M).**
1. Copy it to `iosApp/iosApp/GoogleService-Info.plist`. `project.yml` needs no change for this: `sources: [iosApp]` includes the file.
2. The file is in `.gitignore`, because this repository is public. Keep a copy in a safe place: a release build stops without it.

**Step 4. Stop a release build that has no file. Done.** `iosApp/project.yml` has a build step, "Check Firebase file". A Release build fails if the file is missing, or if its `BUNDLE_ID` is not the bundle ID of the app. Debug builds do not need the file.

**Step 5. New build (M).** Do T12 (3.0.48, `versionCode` 248, iOS build 2487). Then run `cd iosApp && xcodegen`: this is necessary, because the old Xcode project does not know the new file. Check that `grep "GoogleService-Info.plist in Resources" iosApp.xcodeproj/project.pbxproj` finds it.

**Step 6. Check before the upload (M).**
1. Run `./run-on-device.sh`. The Xcode console must show `Analytics event: ... (sent to Firebase: yes)`. "no" means that the file is not in the app.
2. In Xcode, add the launch argument `-FIRDebugEnabled` and run again. Firebase → DebugView must show the two events. Remove the argument after the test.

**Step 7. Upload and confirm (owner).** Do T14. Update the app from TestFlight and open it: Firebase → Realtime must show `toy_collection_mobile_home_impression` from iOS after some minutes. The other reports can need a day. The installation event is not lost for testers of 2477: `gcadslib` keeps it until the app has a bridge, so it is sent one time after the update.

**Done when**: Firebase shows an event from the TestFlight build. Use that build for T13, T16 and T17, not 2477.

### T22. Make the Android app report analytics — Any — with T21
> **Code and file done** (2026-12-23), and an emulator sent the events. Left: points 3 and 4 below.

**Problem** (ISS-011): `gcadslib` sends the events, but on a phone each app must have its own Firebase configuration. Toy Collection has none, so Firebase Analytics is off, also in 247. Desktop is different: its Google Analytics ID is in `gcadslib`.

**In the code now**: the Google services plugin (4.6.0) in `libs.versions.toml` and both `build.gradle.kts` files. It starts only if `composeApp/google-services.json` exists. Debug builds and the other platforms build without the file. An Android release build stops with a message. The file is in `.gitignore`. The text in `store/<lang>_fulldescription.txt` now names Google Analytics.

**Left (owner)**:
1. In the Firebase project of T21, add an Android app with package name `com.gepetto.slotcarscollection`. Download `google-services.json` to `composeApp/`. Put the same file on each computer that makes Android releases.
2. Run `adb shell setprop debug.firebase.analytics.app com.gepetto.slotcarscollection`, then open a debug build. Firebase → DebugView must show `toy_collection_mobile_home_impression`. Set the property to `.none.` after the test.
3. In the Play Console, correct the **Data safety** form, and copy the 6 new descriptions.
4. Publish 248.

**Done when**: Firebase shows an event from the Google Play version.

---

## 7. Checklist
`[ ]` not started, `[~]` partly done (see section 8), `[x]` done

**Code and text**
- [x] T1: `ios` tag in the help filter
- [x] T2: "Android" removed from the help, and `HelpTextPlatformTest`
- [x] T3: sync warnings and backup reminder
- [~] T4: privacy policy and contact (published; the owner must confirm the English text)
- [x] T5: catalog at first launch (all 3 checks passed on simulators)
- [~] T6: privacy manifest (uploaded; confirm that there is no Apple email)
- [x] T7: no debug log in the release build (checked on simulators)
- [ ] T8: Keychain, not in this version (D6, skipped 2026-12-23)
- [x] T9: fixed library versions

**Web and store**
- [x] T10: support and privacy page (6 pages online, checked 2026-12-23)
- [x] T11: App Store texts
- [x] T15: screenshots (10 files in `store/ios/`; look at them before upload)
- [x] T20: addresses in `store/ios/` corrected

**Release**
- [x] T12: new version 3.0.48 (248), iOS build 2487
- [~] T13: build and test on iPhone and iPad (simulators done; real devices left)
- [~] T14: TestFlight upload (2477 uploaded; upload 2487, which replaces it)
- [ ] T19: French encryption declaration (owner; later, only before France is added)
- [~] T21: iOS analytics (file added; upload build 2487)
- [~] T22: Android analytics (works on an emulator; needs the Data safety form and a release)
- [ ] T16: App Store Connect forms (owner)
- [ ] T17: final check and submit (owner, D7)
- [~] T18: documents (filter tags done; the guide, audit and version list are old)

**Other platforms** (owner, 2026-12-23)
- [x] Google Play: 247 in production
- [x] Desktop: the 3 installers are published, and the updater file shows 3.0.47

**Before each handover**
- [ ] `./gradlew :composeApp:desktopTest`: all pass, 77 tests or more
- [ ] If common code changed: `./gradlew :composeApp:assembleDebug` and `./gradlew :composeApp:compileKotlinWasmJs`
- [ ] Nothing staged or committed

---

## 8. Execution notes and results
Newest first. For each entry: date, agent, task, files, commands and results, next step.

- **2026-12-23, Claude, Apple Silicon Mac: Firebase files and version 3.0.48 (T12, T21, T22).** Not staged or committed.
  - **Files from the owner**: `google-services.json` and `GoogleService-Info.plist`. Same Firebase project (`toycollection-499e5`), correct package name and bundle ID, ignored by git.
  - **Version**: 3.0.48, `versionCode` 248, iOS build 2487. `website/version.json` is not changed.
  - **Tests**: `desktopTest` 77, `iosSimulatorArm64Test` 25, 0 failed. `assembleDebug`, `compileKotlinWasmJs` and `preReleaseBuild` pass.
  - **Android, on an emulator**: both events were uploaded, and Google answered `204`.
  - **iOS, Release build 2487 on a simulator**: the build has the plist, `toy_collection_mobile_home_impression` was uploaded, and Google answered `204`. Not checked: a real iPhone, and the Firebase console.
  - **Problems during the build**: the Kotlin/Native compiler crashed one time (`SIGSEGV` in LLVM) while an emulator was running and memory was low; the next build alone passed. `xcodebuild` also waits without a message while the Xcode app has an unanswered "changed on disk" question for the project.
  - **Next step (owner)**: archive and upload 2487, publish 248 on Google Play, and look at Firebase → Realtime.

- **2026-12-23, Claude, Apple Silicon Mac: code of T21 and T22.** Not staged or committed.
  - **Files**: `.gitignore`, `gradle/libs.versions.toml`, `build.gradle.kts`, `composeApp/build.gradle.kts`, `iosApp/project.yml`, `store/<lang>_fulldescription.txt` (6).
  - **iOS check** (Release, simulator): no file: the build fails with the message. File for a different bundle ID: fails. File with the correct bundle ID: passes. The test files are deleted.
  - **Android**: with a test `google-services.json`, the debug APK has `google_app_id`. Without the file, `assembleDebug` passes and `preReleaseBuild` stops with the message.
  - **Tests**: `desktopTest` passes, `compileKotlinWasmJs` passes. No event was sent to Firebase: this needs the real files.
  - **Next step (owner)**: get the 2 Firebase files (T21 step 2, T22). Then version 3.0.48.

- **2026-12-23, Claude, Apple Silicon Mac: T20 done, T21 planned.** Files: `store/ios/<lang>.md` (6) and this plan. Not staged or committed. The 6 addresses answer `200`. T21 now has the full fix; no app code or `project.yml` change was made in this step. New: ISS-011 (Android) and F8. **Next step**: T21, steps 1 and 2 (owner).

- **2026-12-23, Claude, Apple Silicon Mac: plan review against `815e7b4`.** Only this file changed.
  - **From the owner**: the latest app is in TestFlight, on Google Play, and in the 3 desktop installers.
  - **Checked**: T1 to T3, T5 to T7, T9 and T12 are in the code. `desktopTest` (77) and `iosSimulatorArm64Test` (25): 0 failed. `plutil -lint`: OK. Screenshot sizes and store text limits are correct. The 6 support pages are online and identical to `website/`. The published `version.json` is 3.0.47. The GitHub release has 3 installers from 2026-12-23.
  - **Found**: ISS-007 to ISS-010, and new tasks T20 and T21.
  - **Not checked**: App Store Connect, the TestFlight build itself, Apple emails, real devices, and the state of T19 and D7.
  - **Next step**: section 1.4.

- **2026-12-23, Claude: iOS analytics and one support page (owner requests).** `gcadslib` 0.4.6 (mavenLocal) sends the Android events on iOS through a Swift bridge; `FirebaseAnalyticsCore` added in `iosApp/project.yml`. Support pages renamed to `website/toycollectionsupport_<lang>.html` and used by every platform, with one privacy text that describes Google Analytics. Where this differs from T4, T10, T11 and D5 above, this entry applies. Not staged or committed. **Next step (owner)**: add `iosApp/iosApp/GoogleService-Info.plist` from the Firebase console, run `xcodegen`, upload the six support pages.

- **2026-12-22, Claude, Apple Silicon Mac (Xcode 27.2): T9, T13 (part), T15, checks of T5 and T7.** Nothing staged or committed.
  - **T9**: new `iosApp/Package.resolved`, `postGenCommand` in `iosApp/project.yml`. After deleting `iosApp.xcodeproj` and running `xcodegen`, the versions are the same. `swift-nio-ssh` is 0.3.7, revision `d88989f3d3bb1dfb2a38ce4af598afbf7fc3095c`, a fork (`Wellz26/swift-nio-ssh`). `xcodegen` also made the same `Info.plist` as the hand edit of T12.
  - **Build and tests**: `compileKotlinIosArm64`, `linkDebugFrameworkIosSimulatorArm64` and `iosSimulatorArm64Test` (25 tests, 0 failed) pass. Debug and Release simulator builds pass. `desktopTest` (77 tests, 0 failed), `assembleDebug` and `compileKotlinWasmJs` pass.
  - **T5** (simulators): new install with a network: 1,671 toys and 200 makers from the server. New install without a server (a temporary build with a dead default URL, then reverted): the 1,643 bundled toys stay. Reset, then restart: 0 toys, empty URL, no download.
  - **T7**: Debug writes `GcLog` lines, Release writes none.
  - **T13 done on simulators**: update over an older install (build 2417, not 2457): toys and settings stay. Backup, reset, restore. iPad landscape and dark mode. Contact text in Info, About.
  - **T13 left**: a real iPhone and iPad; update from TestFlight 2457; add a toy with a photo from the picker; all 8 Info tabs in 6 languages on screen; support link (ISS-003); iPad split view; large text; SFTP test connection with the local network question; checks 4.3 to 4.6 of `.artifacts/IOS_PORT_PLAN.md`.
  - **T15**: 5 iPhone (1320 x 2868) and 5 iPad (2064 x 2752) pictures in `store/ios/`. The home picture shows the drawing of D7; it has the signature "Carlo Chiostri, Firenze".
  - **Next step**: owner: D7, read the English policy, publish the web pages, T14, T19. Then the rest of T13.

- **2026-12-22, Claude, Intel Mac: T4, T10.** By owner decision, the contact address is now `luizclaudio@valdetaro.com` in 24 files: `<lang>_privacypolicy.md`, `<lang>_about.md`, and both copies of `toycollectionios_<lang>.html`. `HelpTextPlatformTest` now looks for the server name with its code marks, because the new address also contains `valdetaro.com`. `desktopTest`: 77 tests, 0 failed. Nothing staged or committed. **Next step**: no change.

- **2026-12-22, Claude, Intel Mac: T10.** By owner decision, the 6 pages are now in `ToyCollection/website/`. They are identical to the files in `gepetto.club/database/`, and their local links work. Nothing staged, committed or published. **Next step**: the owner decides when to publish.

- **2026-12-22, Claude, Intel Mac: T10.** The owner took back the request for a second copy. The folder `LapCounter/LapCounter/website/database/` is deleted. The only copy of the 6 pages is in `gepetto.club/database/`, not committed. **Next step**: the owner decides when to publish.

- **2026-12-22, Claude, Intel Mac: T10.** The owner does not want to publish the pages now. The 6 pages are copied to `~/valdetaro/LapCounter/LapCounter/website/database/` (new folder), and are identical to the files in `gepetto.club/database/`. Nothing staged, committed or published. **Next step**: no change, but the pages must be online before T16.

- **2026-12-22, Claude, Intel Mac: T4, T10, T11, T12, part of T18.** Nothing staged or committed, and nothing published.
  - **T4**: `<lang>_privacypolicy.md` has an iOS text. The text for the other platforms is the same as before (compared with `HEAD`). `<lang>_about.md` has a contact part for iOS. New test: `HelpTextPlatformTest.testIosPrivacyPolicyAndContact`. The policy says that the SFTP password is in the app database, because T8 is not done.
  - **T10**: `gepetto.club/database/toycollectionios_<lang>.html`, 6 new files, with no analytics script. A script showed that each sentence of the app policy is also on the page. The pages also fit a phone screen (375 px).
  - **T11**: `store/ios/<lang>.md`, 6 new files. All fields are in Apple's limits.
  - **T12**: version 3.0.46, `versionCode` 246, iOS build 2467. The encryption key is deleted from `project.yml` and, by hand, from `Info.plist` (`xcodegen` is not on this Mac). `website/version.json` is not changed.
  - **T18**: `~/valdetaro/.agents/APP_STORE_PUBLISHING_GUIDE.md` corrected for Toy Collection.
  - **Checks**: `desktopTest`: 77 tests, 0 failed. `assembleDebug` and `compileKotlinWasmJs` pass. `plutil -lint`: OK for both plist files.
  - **Next step**: the owner reads the English policy, publishes the 6 web pages, and starts T19. On the Apple Silicon Mac: T9, T8 (if D6 is "Yes"), then T13.

- **2026-12-22, Claude, Intel Mac: T1, T2, T3, T5, T6, T7.** Nothing staged or committed.
  - **T1**: `InfoScreen.kt` (`isIos` parameter, `ios` and `!ios` tags) and `InfoPlatformFilterTest.testIosTagFiltering`.
  - **T2, T3**: `<lang>_your_collection.md`, `<lang>_server_sync.md` and `<lang>_backup_restore.md` in 6 languages, and the new `HelpTextPlatformTest` (4 tests). With "Android" put back in one file, the test failed as it should. Pictures of the pages, made without the app and its database, show the texts correctly on light and dark backgrounds.
  - **T5**: `iosMain/kotlin/Main.kt` keeps the bundled toys. `DefaultBaseUrlTest.testBundledCatalogIsReadyForFirstLaunch` passes. `.docs/HOW_IT_WORKS.md` is updated, also for the filter tags (part of T18).
  - **T6**: `PrivacyInfo.xcprivacy` has `35F9.1`. `plutil -lint`: OK.
  - **T7**: `DebugTree` only when `kotlin.native.Platform.isDebugBinary`. The file-level `@OptIn` has `ExperimentalNativeApi`.
  - **Checks**: `desktopTest`: 76 tests, 0 failed (70 before). `assembleDebug` (Android) and `compileKotlinWasmJs` pass. The new line for T7 compiles for `ios_arm64` in a small separate file with the Kotlin/Native 2.4.21 compiler in `~/.konan`. **`iosMain` itself was not compiled** (ISS-001).
- **2026-12-22, Claude (planning)**: No task started. Baseline on the Intel Mac: `./gradlew :composeApp:desktopTest`, 70 tests, 0 failed. **Next step**: T1.

---

## 9. Change log
| Date | Author | Change |
|---|---|---|
| 2026-12-23 | Claude | D1 changed by the owner: the first version is not sold in France. T16, T19 and section 1.4 updated. |
| 2026-12-23 | Claude | Owner: "I want the analytics". Code of T21 done, new task T22 (Android), F2 and F8 moved to T22, F9 added. |
| 2026-12-23 | Claude | By owner request: T20 done, and T21 rewritten as the fix for analytics in TestFlight. ISS-008 closed, ISS-011 and F8 added, ISS-010 and F2 corrected. |
| 2026-12-23 | Claude | Review against the code (`815e7b4`), by owner request. New section 1.4, OD-6, T20, T21, ISS-007 to ISS-010 and F7. T4 and T10 rewritten for the one policy and support page. T14 uploaded. Status notes on the finished tasks. ISS-002 and ISS-003 closed. |
| 2026-12-23 | Claude | By owner request, the Android app manifest removes the `AD_ID` permissions; the advertising identifier sentence is out of the privacy texts. Checked in the debug APK. |
| 2026-12-23 | Claude | By owner request: analytics on iOS; one support page and privacy text for all platforms; files renamed to `toycollectionsupport_<lang>.html`. App Privacy is no longer Data Not Collected. |
| 2026-12-23 | Claude | By owner request, the app shows no email address (About and Privacy). This replaces the D4 and T4 text "address in the app". The support pages keep the address. Version 3.0.47 (247), iOS build 2477. Test `testContactOnOtherPlatforms` is now `testWebsiteOnOtherPlatforms`. |
| 2026-12-23 | Claude | By owner request, Info, About has a Contact section for Android, desktop and web also (contact address and landing page, not the iOS support page). New test `testContactOnOtherPlatforms`. |
| 2026-12-23 | Claude | Support links use `https://gepetto.club` (owner decision), in the app, the store texts, the web pages and `HelpTextPlatformTest`. ISS-006 closed and F7 removed. |
| 2026-12-23 | Claude | D6 answered: T8 is not in this version, by owner decision. |
| 2026-12-22 | Claude | D4: the contact address is changed in the app and on the support pages, by owner decision. |
| 2026-12-22 | Claude | T19: contact email for the French declaration added, by owner decision. |
| 2026-12-22 | Claude | T10: the support pages are in `ToyCollection/website/`, by owner decision. |
| 2026-12-22 | Claude | T10: the copy of the support pages in LapCounter is removed, by owner decision. |
| 2026-12-22 | Claude | T10: second copy of the support pages in the LapCounter `website/database/` folder. Not published, by owner decision. |
| 2026-12-22 | Claude | D1, D3, D4 and D5 answered. New task T19 (French declaration), because the app will be sold in France. T4, T10, T11 and T12 done or waiting for the owner. |
| 2026-12-22 | Claude | Execution started: T1, T2, T3, T5, T6 and T7. D2 answered. |
| 2026-12-22 | Claude | Apple Silicon work: T9 and T15 done, T5 and T7 checked, T13 partly done. ISS-004 to ISS-006, F6 and F7 added. |
| 2026-12-22 | Claude | Plan created from the audit and the owner decisions OD-4 and OD-5. Two changes from the audit: B5 needs no sample catalog or message, because the bundled catalog can stay (T5); the new privacy text is for iOS only, because Android and desktop send analytics (T4). |

---

## 10. Issue and bug log
| ID | Date | Area | Description | Cause | Resolution / Status |
|---|---|---|---|---|---|
| ISS-001 | 2026-12-22 | iOS build | The iOS code cannot be compiled on the owner's Intel Mac. | Kotlin 2.5.0 has no Kotlin/Native compiler for Intel Macs. | **Open, by design.** Tasks marked **M** need an Apple Silicon Mac. The iOS code compiled and passed on an Apple Silicon Mac (2026-12-22). |
| ISS-003 | 2026-12-22 | T4, T10 | The support link did not work: it used the `github.io` address, where the pages are not published. | The plan said that `gepetto.club` did not answer. | **Closed** (2026-12-23). The links use `https://gepetto.club`, and the 6 new pages are online. |
| ISS-002 | 2026-12-22 | T4 | The current privacy policy is also not correct for Android and desktop: both send Google Analytics events. | One text for all platforms. | **Closed** (2026-12-23). One text for all platforms now names Google Analytics. The Google Play text is still wrong (ISS-010). |
| ISS-004 | 2026-12-22 | Layout | Dashboard totals break into two lines on a narrow iPhone (17e). On the iPad in portrait, "Value" breaks in the Slot Cars card; this shows in `store/ios/ipad_2_dashboard.png`. | Fixed text sizes. | **Open** (section 11, F6). |
| ISS-005 | 2026-12-22 | Layout | On the 13" iPad in portrait, the first letters of the Home introduction are cut at the left edge. Not in the screenshots. | Text is wider than the parchment picture. | **Open** (section 11, F6). |
| ISS-006 | 2026-12-22 | Sync | Reported that installs with the old `https://gepetto.club/database/` URL get no updates. | Wrong: the check was too soon after launch. | **Closed, not a problem** (2026-12-23). The old install synced on iOS. Android and desktop were not tested. |
| ISS-007 | 2026-12-23 | Analytics | iOS build 2477 probably sends no analytics. | `GoogleService-Info.plist` is not in the project on the Apple Silicon Mac. The TestFlight build itself was not examined. | **Solved in build 2487** (2026-12-23, T21). The upload to TestFlight is left. |
| ISS-008 | 2026-12-23 | T11 | The Support URL and Privacy Policy URL in `store/ios/<lang>.md` answer `404`. | The pages were renamed to `toycollectionsupport_<lang>.html`, but these 6 files were not changed. | **Closed** (2026-12-23, T20). |
| ISS-009 | 2026-12-23 | Build | Another computer cannot build the current version. | `gcadslib` 0.4.6 is not on Maven Central (`404`). | **Open**. The owner publishes the library. It does not block the App Store release. |
| ISS-010 | 2026-12-23 | Google Play | The text in `store/<lang>_fulldescription.txt` says that there is no analytics or data tracking, in 6 languages, but the privacy policy says that the app uses Google Analytics. 247 is in production. Today the Android app sends nothing (ISS-011), but the two texts do not agree. | The text was not changed with the privacy policy. | **Solved in the files** (2026-12-23). The owner copies the 6 texts to the Play Console (T22). |
| ISS-011 | 2026-12-23 | Android | The Android app sends no analytics, also in 247 on Google Play. | No `google-services.json`, and no Google services plugin in `composeApp/build.gradle.kts`. The 247 APK and AAB have no `google_app_id` (the FunHouse and Lap Counter APKs have it). Without it, Firebase Analytics is off. | **Solved in the code** (T22). 248 is not published yet. |

---

## 11. Outside this plan: suggestions for the owner
Do not do these without a request from the owner.

| ID | Suggestion |
|---|---|
| F1 | Android and desktop also delete the bundled toys at first launch (`AppMainActivity.kt:74`, `desktopMain/kotlin/Main.kt:79`). The T5 change also works there. |
| F2 | Moved to T22 (2026-12-23). The landing pages (`website/toycollectionlanding_<lang>.html`, line 908) still say "no tracking": the owner decides if this text stays. |
| F3 | Put the catalog on HTTPS. The `NSAllowsArbitraryLoads` exception is then only for users' own servers. |
| F4 | The landing pages do not mention iPhone or iPad. Add an App Store button after the release. |
| F5 | The other iOS apps have the same encryption key. Check each one that contains its own encryption. |
| F6 | Correct the layout problems ISS-004 and ISS-005. |
| F7 | Copy the published `version.json` and the 6 support pages to the `gepetto.club` repo. Its `database/version.json` is still 3.0.42. An upload from that repo would replace the correct file on the server. |
| F8 | Moved to T22 (2026-12-23). |
| F9 | Lap Counter, Race Director and FunHouse use the same iOS code, and have no `GoogleService-Info.plist` on this Mac. Their iOS release builds from this Mac send no analytics. |
