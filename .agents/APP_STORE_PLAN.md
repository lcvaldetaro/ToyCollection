# Toy Collection: App Store Release Plan (iPhone and iPad)

**Plan file**: `~/valdetaro/ToyCollection/.agents/APP_STORE_PLAN.md`
**Source**: [`APP_STORE_AUDIT.md`](APP_STORE_AUDIT.md) (items B1-B8 and S1-S8)
**Project**: `~/valdetaro/ToyCollection` (nested repo, module `composeApp`, Xcode wrapper `iosApp/`)
**Status**: IN PROGRESS (started 2026-12-22). Written against commit `bef0200`, version 3.0.45, iOS build 2457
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

### 2.2 Open: ask the owner
Ask only for the decision that blocks the next task. Write the answer and the date in this table.

| ID | Question | Recommended | Blocks | Answer |
|---|---|---|---|---|
| D1 | Sell in France in the first version? | **No, add France later.** Apple's table asks for a French encryption declaration only if the app is sold in France. | T12, T16, T19 | **Yes, sell in France from the start** (2026-12-22). T19 is therefore necessary. |
| D2 | At first launch on iOS, keep the bundled copy of the owner's catalog, and not delete its toys? | **Yes.** It is one deleted line. New users see the full catalog at once, also without a network. | T5 | **Yes** (2026-12-22): the owner said to do what is possible on the Intel Mac, after T5 was listed as "needs your OK". |
| D3 | Name in the App Store (maximum 30 characters)? | **Gepetto Toy Collection** (22). It is similar to the icon name, as Guideline 2.3.8 asks. No code changes. First look at the name that the App Store Connect record already has. | T11, T16 | **Gepetto Toy Collection** (2026-12-22) |
| D4 | Which contact email address can be public? | An address only for app support, not a personal one | T4, T10, T16 | **Answered** (2026-12-22). `luizclaudio@valdetaro.com`, in the app, on the support pages, and in the French declaration (T19). |
| D5 | Does the web server of `valdetaro.com` keep access logs with IP addresses, and for how long? | Do not log `/database/`, or do not keep the IP address. Then "Data Not Collected" is correct. | T4, T16 | **No, the server keeps no IP addresses** (2026-12-22) |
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
| B8 Contact, store text, screenshots | T4, T10, T11, T15 | D3, D4 |
| S1 Plain HTTP | T16 (text for the reviewer) | - |
| S2 SFTP password | T8 | D6 |
| S3 Privacy manifest | T6 | - |
| S4 App name | T11, T16 | D3 |
| S5 Personal framing | T16 (review notes). No code change, because of OD-5. | - |
| S6 Rights to pictures | T17 | D7 |
| S7 Library versions | T9 | - |
| S8 Debug log | T7 | - |

---

## 4. Facts that the tasks use (checked 2026-12-22)
- **Baseline**: `./gradlew :composeApp:desktopTest` passes on the Intel Mac: 70 tests, 0 failed.
- **Help filter**: `filterPlatformContent()` in `ui/InfoScreen.kt:424` has the tags `desktop`, `web` and `android`. The `android` tag means "phone or tablet": it is active on iOS also, and `<lang>_server_sync.md:32-34` depends on that. **Do not change this meaning.**
- **One privacy file for all platforms**: `<lang>_privacypolicy.md` is shown on every platform, but the facts are different. iOS sends no analytics. Android uses Firebase Analytics and desktop uses Google Analytics (`gcadslib`). So the new text is for iOS only (tag `ios`, task T1).
- **First launch**: `iosMain/kotlin/Main.kt:76` copies `default_toydb.db` (1,643 toys, 198 manufacturers, 1,529 toys with a main photo name). Line 90 then deletes the toys.
- **The delete is not necessary**: the bundled file has no `app_settings` table, so there are no `html_sync_imported_*` values. `HtmlSyncService` reads an empty date as "server is newer" (lines 78, 115 and 161) and replaces everything in one transaction. If the server does not answer, nothing is deleted. A temporary test on 2026-12-22 showed that the database upgrade keeps all 1,643 bundled toys and makes no `html_sync_imported_*` value.
- **Photos** are not in the app. They download when they are shown, and are then saved.
- **Web** (corrected 2026-12-23): `https://gepetto.club` is the owner's server and works in Safari on iOS. Use it for every URL that Apple or a user opens (owner decision). `curl` and `openssl` fail by default, because the server offers only RSA key exchange: no forward secrecy and no TLS 1.3.
- **Shared web policy**: `gepetto.club/privacypolicy_<lang>.html` is for all of the owner's apps. Do not change it in this plan.

---

## 5. Tasks: code and text

### T1. Add an `ios` tag to the help filter — Any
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

### T4. Privacy policy and contact for iOS (B4, B8) — Any — needs T1, D4, D5
**Files**: `<lang>_privacypolicy.md` and `<lang>_about.md` in 6 languages.
1. In `<lang>_privacypolicy.md`, keep the title. Put all the current text between `<!-- !ios -->` and `<!-- /!ios -->`, with no other change. Add the new text between `<!-- ios -->` and `<!-- /ios -->`.
2. Replace every `{{...}}`. If T8 is not in this version, use the second sentence about the password.
3. Translate it into the 5 other languages. Ask the owner to read the English text before you translate.
4. In `<lang>_about.md`, add at the end, in an `ios` block: a title "Contact", the D4 address, and a link to the support page (T10).

**English text**:
```markdown
Toy Collection keeps your collection on your device. You do not need an account. The app has no advertisements, no analytics, and no tracking. This policy applies to Toy Collection for iPhone and iPad.

## Data on your device
- The app saves your toys, manufacturers, categories, photos, and settings on your device.
- The app reads only the photos that you select.
- If you use iCloud Backup, Apple saves the app database in your backup. The backup does not include the toy photos.

## When the app connects to a server
- **Sample collection**: When you install the app, it shows Gepetto's collection. Each time the app starts, it connects to `valdetaro.com` to look for a newer version. It also downloads photos from this server when you open them. The app does not send your collection to this server.
- As with any internet connection, this server receives your IP address. {{SERVER_LOG_SENTENCE}}
- This connection stops when you use **Reset Database to Defaults**, or when you enter a different Web Server URL.
- **Your own server (optional)**: If you enter your own web server or SFTP server, the app connects to it and sends your data only to it. {{PASSWORD_SENTENCE}}

## Information that we receive
We receive personal information only if you write to us. We then have your email address and the text of your message. We use them only to answer you, and we delete them when you ask us to.

We do not sell your information, and we do not share it with other companies.

## How to delete your data
- **Reset Database to Defaults** deletes all toys and their photos from the app.
- When you delete the app, your device deletes the data of the app.
- To delete messages that you sent to us, write to the address below.

## Changes and contact
If this policy changes, we publish the new version in the app and on the support page.

Contact: {{CONTACT_EMAIL}}
Support: {{SUPPORT_URL}}

Last change: {{DATE}}
```
- `{{SERVER_LOG_SENTENCE}}`, from D5: "The server does not keep it." or "The server keeps it in a technical log for N days, and then deletes it."
- `{{PASSWORD_SENTENCE}}`: with T8, "The app saves your SFTP password in the iOS Keychain." Without T8, "The app saves your SFTP password in its database on your device."

**Test**: add to `HelpTextPlatformTest`: the iOS policy in each language contains the contact address and `valdetaro.com`. The policy text for Android and desktop is the same as before.

**Done when**: the tests pass, and the owner accepted the English text (write the date in section 8).

### T5. Show the catalog at first launch (B5) — edit: Any, check: M — needs D2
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
**File**: `composeApp/src/iosMain/kotlin/Main.kt:42`
```kotlin
@OptIn(kotlin.experimental.ExperimentalNativeApi::class)
if (Platform.isDebugBinary) GcLog.plant(GcLog.DebugTree())
```
Put the `@OptIn` on the function if the compiler does not accept it on the statement. `Platform` is `kotlin.native.Platform`. `GcLog` writes nothing when no tree is planted.

**Done when**: a Debug build writes `GcLog` lines in the Xcode console, and a Release build does not.

### T8. SFTP password in the Keychain (S2) — M — needs D6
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

7. In the privacy policy, change the sentence about the SFTP password to "The app saves your SFTP password in the iOS Keychain." Change it in `<lang>_privacypolicy.md` (iOS part) **and** in both copies of `toycollectionios_<lang>.html` (T10), in 6 languages.

**Tests**: `BackupRestoreServiceTest` must pass with no change. In `iosTest`, add tests for put, get, replace, remove, and the move from the database. The Keychain can refuse access in a simulator test without an app (`errSecMissingEntitlement`, -34018). If it does, check by hand and write it in section 10.

**Done when**: on a device, a password saved with build 2457 still works after the update, `sftp_password` is not in `toydb.db`, and a new install after deleting the app has no password.

### T9. Fixed library versions (S7) — M
`Package.resolved` is inside the generated Xcode project, which git ignores.
1. Run `cd iosApp && xcodegen`, then `xcodebuild -resolvePackageDependencies -project iosApp.xcodeproj -scheme iosApp`.
2. Copy `iosApp.xcodeproj/project.xcworkspace/xcshareddata/swiftpm/Package.resolved` to `iosApp/Package.resolved`.
3. In `iosApp/project.yml`, under `options`, add a `postGenCommand` that makes the `swiftpm` folder and copies `Package.resolved` into it.
4. Change the comment "Package.resolved is not committed" on the Citadel line.
5. Write the version and revision of `swift-nio-ssh` in section 8, and tell the owner that it is a fork (`Wellz26/swift-nio-ssh`).

**Done when**: after you delete `iosApp.xcodeproj` and run `xcodegen` again, the build uses the same versions, and `git status` shows `iosApp/Package.resolved` as a new file.

---

## 6. Tasks: web, store and release

### T10. Support and privacy page (B4, B8) — Any — needs D3, D4, T4
**Repo**: `~/valdetaro/gepetto.club` (public). Publishing is a push, and only the owner does it.
1. Make `database/toycollectionios_<lang>.html` in 6 languages: a language menu, a **Support** part (what the app does, the D4 address, how to start your own collection) and a **Privacy** part with `id="privacy"` (the same text as T4).
2. Do not name Google Play, Android or Windows. Do not add the `gtag` script of the landing pages: the policy says that there is no tracking.
3. Do not change `privacypolicy_*.html` or the landing pages.
4. **Location** (owner decision, 2026-12-22): the pages belong in `ToyCollection/website/`, with the landing pages. `gepetto.club/database/` has the same 6 files, for GitHub Pages. If you change a page, change both.

URLs, after the owner publishes:
- Support: `https://gepetto.club/database/toycollectionios_<lang>.html`
- Privacy: the same address with `#privacy`

**Done when**: all 6 addresses answer `200`, and the text is the same as in the app.

### T11. App Store texts (B8, S4) — Any — needs D3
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
1. Read the current values, then add 1 to `versionCode` and to the last number of `versionName` in `gradle/libs.versions.toml:6-7` (today 245 and 3.0.45).
2. In `iosApp/project.yml:15-16`, set `MARKETING_VERSION` to the same name and `CURRENT_PROJECT_VERSION` to `versionCode * 10 + 7` (246 gives 2467).
3. **Do not change `website/version.json`.** The desktop updater reads the published copy, so users would see an update that does not exist. It changes only when the owner publishes new desktop installers.
4. Encryption key (B1): delete `ITSAppUsesNonExemptEncryption` from `iosApp/project.yml`. App Store Connect then asks the questions for this build, and the owner answers them in T16. `iosApp/iosApp/Info.plist` is generated: run `xcodegen` (M) so that it changes also.

**Done when**: `VersionDisplayTest` passes, and the version numbers agree in both files.

### T13. Build and test on iOS (B2, B5) — M
1. `uname -m` must print `arm64`. If `xcode-select -p` does not show an Xcode, put `DEVELOPER_DIR=/Applications/<Xcode>.app/Contents/Developer` in front of the commands. Do not change the system setting.
2. Run, one at a time (the first link can take 10 to 20 minutes):
   - `./gradlew :composeApp:compileKotlinIosArm64 --console=plain`
   - `./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64 --console=plain`
   - `./gradlew :composeApp:iosSimulatorArm64Test --console=plain`
   If a task line ends with `SKIPPED`, it did not run.
3. Install on an iPhone with `./run-on-device.sh`, and on an iPad or a 13" iPad simulator.
4. Check, on iPhone **and** iPad:
   - [ ] New install in airplane mode, and new install with a network (T5)
   - [ ] Update from the TestFlight build 2457: the user's own toys and settings stay
   - [ ] Add a toy with a photo from the photo picker
   - [ ] Backup, reset, and restore
   - [ ] Info: all 8 tabs in 6 languages, with no "Android" and no `<!--`
   - [ ] Contact address and support link work
   - [ ] Rotation, iPad split view, dark mode, large text
   - [ ] SFTP test connection, with the local network question
5. Also do the open checks 4.3 to 4.6 in `.artifacts/IOS_PORT_PLAN.md` ("Phase 4").

**Done when**: all points pass on both devices. Write each problem in section 10.

### T14. Upload to TestFlight — Owner, M
In Xcode: scheme `iosApp`, "Any iOS Device", **Product → Archive**, then **Distribute App → App Store Connect**. Install the build from TestFlight, and open Info → Privacy to see the new text. The build can show "Missing Compliance" until the encryption questions are answered (T16) and Apple accepts the French document (T19). Look for emails from Apple (T6). After the upload, the owner updates `.docs/published_versions.md`.

### T15. Screenshots (B8) — M — after T13
- 6.9" iPhone (1320 × 2868) and 13" iPad (2064 × 2752), from the simulator (`Cmd + S`). Save them in `store/ios/`.
- Home, Dashboard, one category, toy detail, manufacturer detail. For the toy detail, choose a toy that came from a shop or an auction website.
- English is the minimum. App Store Connect uses it for languages that have no screenshots.

**Done when**: `sips -g pixelWidth -g pixelHeight store/ios/*.png` shows the correct sizes, and no picture shows an Android bar.

### T16. App Store Connect forms (B1, B8, S1, S5) — Owner
An agent can prepare the texts. The owner enters them, answers the legal questions and accepts the agreements.
1. **Name, subtitle, keywords, description, screenshots**: from T11 and T15.
2. **Support URL and Privacy Policy URL**: from T10.
3. **App Privacy** (changed 2026-12-23, the app now has analytics): declare Product Interaction, Device ID and Coarse Location, for Analytics, not linked to the user, not used for tracking. Do not select Data Not Collected. Check these against Google's current list for Firebase Analytics.
4. **Age rating**: 4+. **Kids Category**: No.
5. **Countries**: all, with France (D1).
6. **Encryption**: answer for the app as it is. It uses standard algorithms (SSH) that are **in addition to** the encryption in iOS. Write Apple's result in section 8. If Apple asks for no document, the key can come back as `false` in a later version, so that Apple does not ask each time. Because the app is sold in France, Apple asks for the French declaration: upload the document from T19. When Apple accepts it, App Store Connect gives a code: put it in `iosApp/project.yml` as `ITSEncryptionExportComplianceCode`, with `ITSAppUsesNonExemptEncryption: true`, for later versions.
7. **EU trader status (DSA)**: required to sell in the EU. The contact details become public.
8. **Review notes**, for D2 = Yes:
   > Toy Collection is a catalog app for toy and model collectors. No account is necessary. The app opens with a complete example: the developer's own collection, which is in the app and is updated from the developer's server. To start your own collection: Settings → Backup & Restore → Reset Database to Defaults. To add an item: Dashboard → category → +. Photos come from the system photo picker. Settings → Server Sync is optional, for collectors who have their own web or SFTP server. NSAllowsArbitraryLoads is enabled because these personal servers, often on a home network, frequently do not have HTTPS.

### T19. French encryption declaration (B1, D1) — Owner — start early, it is the slowest step
Supplying encryption in France requires a declaration to the French agency ANSSI. Apple asks for the result when an app has its own encryption and is sold in France.
1. Fill in the online form: https://demarche.numerique.gouv.fr/commencer/declaration-relative-a-un-moyen-de-cryptologie (in French). ANSSI accepts declarations only there. **Contact email for this declaration**: `luizclaudio@valdetaro.com` (owner decision, 2026-12-22). Use it in the form and in both brochures. It is the same as the contact address of the app (D4).
2. The form asks for a company registration extract that is less than 3 months old (or the equivalent document for a company outside France), a commercial brochure, and a technical brochure. An agent can write drafts of both brochures. The technical facts are: SFTP client only, library Citadel 0.12.1 (SwiftNIO SSH and BoringSSL), standard algorithms, password authentication, no encryption of the owner's own design.
3. In the same declaration, ask for the class "grand public" (mass market). ANSSI says that it must be requested at that moment.
4. Upload the certificate ("attestation de déclaration") in App Store Connect, under the encryption documents.

**Time**: ANSSI gives up to 2 months for the "grand public" decision. Developers on Apple's forum report that Apple's own check of the document can also take some weeks. **If it takes too long**: the owner can release first without France, and add France when the document is accepted. This is not legal advice.

**Done when**: App Store Connect shows the document as accepted. Write the date in section 8.

### T17. Final check and submit — Owner — needs D7 and all tasks above
- [ ] The server at `http://valdetaro.com/database/` answers. Keep it on during the review.
- [ ] All URLs from T10 answer.
- [ ] D7 is answered.
- [ ] The build in App Store Connect is the one tested in T13 and T14.
- [ ] Submit, with **manual release**. Write the date and Apple's answer in section 8. If Apple rejects the app, copy the guideline number and the reason to section 10.

### T18. Finish the documents — Any
- Correct `~/valdetaro/.agents/APP_STORE_PUBLISHING_GUIDE.md`, using the list in section 5 of the audit.
- Update the filter tags in `.docs/HOW_IT_WORKS.md` ("Platform-Specific Documentation Filtering"): add `ios`, and say that `android` is active on phones and tablets of both systems.
- After the release, ask the owner if this plan and the audit can move to `.artifacts/`, as for the other finished plans.

---

## 7. Checklist
`[ ]` not started, `[~]` partly done (see section 8), `[x]` done

**Can start now (no decision necessary)**
- [x] T1: `ios` tag in the help filter
- [x] T2: "Android" removed from the help, and `HelpTextPlatformTest`
- [x] T3: sync warnings and backup reminder
- [~] T6: privacy manifest (edited; look for an Apple email after T14)
- [x] T7: no debug log in the release build (checked on simulators)
- [x] T9: fixed library versions

**After an owner decision**
- [~] T4: privacy policy and contact (written and tested; the owner must read the English text)
- [x] T5: catalog at first launch (all 3 checks passed on simulators)
- [ ] T8: Keychain, not in this version (D6, skipped 2026-12-23)
- [~] T10: support and privacy page (6 pages written; the owner must publish them)
- [x] T11: App Store texts (D3)

**Release**
- [x] T12: new version 3.0.46 (246), iOS build 2467
- [~] T13: build and test on iPhone and iPad (simulators done; see section 8 for what is left)
- [ ] T14: TestFlight upload (owner)
- [x] T15: screenshots (10 files in `store/ios/`; look at them before upload)
- [ ] T16: App Store Connect forms (owner)
- [ ] T19: French encryption declaration (owner; start early)
- [ ] T17: final check and submit (owner, D7)
- [~] T18: documents (guide and filter tags done; move the plans after the release)

**Before each handover**
- [ ] `./gradlew :composeApp:desktopTest`: all pass, 77 tests or more
- [ ] If common code changed: `./gradlew :composeApp:assembleDebug` and `./gradlew :composeApp:compileKotlinWasmJs`
- [ ] Nothing staged or committed

---

## 8. Execution notes and results
Newest first. For each entry: date, agent, task, files, commands and results, next step.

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
| ISS-003 | 2026-12-22 | T4, T10 | The support link did not work: it used the `github.io` address, where the pages are not published. | The plan said that `gepetto.club` did not answer. | **Partly solved** (2026-12-23). The links now use `https://gepetto.club`. The pages on the server still contain the old links: upload the 6 files in `website/` again. |
| ISS-002 | 2026-12-22 | T4 | The current privacy policy is also not correct for Android and desktop: both send Google Analytics events. | One text for all platforms. | **Not in this plan** (section 11, F2). T4 changes only the iOS text. |
| ISS-004 | 2026-12-22 | Layout | Dashboard totals break into two lines on a narrow iPhone (17e). On the iPad in portrait, "Value" breaks in the Slot Cars card; this shows in `store/ios/ipad_2_dashboard.png`. | Fixed text sizes. | **Open** (section 11, F6). |
| ISS-005 | 2026-12-22 | Layout | On the 13" iPad in portrait, the first letters of the Home introduction are cut at the left edge. Not in the screenshots. | Text is wider than the parchment picture. | **Open** (section 11, F6). |
| ISS-006 | 2026-12-22 | Sync | Reported that installs with the old `https://gepetto.club/database/` URL get no updates. | Wrong: the check was too soon after launch. | **Closed, not a problem** (2026-12-23). The old install synced on iOS. Android and desktop were not tested. |

---

## 11. Outside this plan: suggestions for the owner
Do not do these without a request from the owner.

| ID | Suggestion |
|---|---|
| F1 | Android and desktop also delete the bundled toys at first launch (`AppMainActivity.kt:74`, `desktopMain/kotlin/Main.kt:79`). The T5 change also works there. |
| F2 | (The privacy policy part is done, 2026-12-23.) Correct the Google Play text "no analytics tracking" (`store/<lang>_fulldescription.txt`). Android uses Firebase Analytics. |
| F3 | Put the catalog on HTTPS. The `NSAllowsArbitraryLoads` exception is then only for users' own servers. |
| F4 | The landing pages do not mention iPhone or iPad. Add an App Store button after the release. |
| F5 | The other iOS apps have the same encryption key. Check each one that contains its own encryption. |
| F6 | Correct the layout problems ISS-004 and ISS-005. |
