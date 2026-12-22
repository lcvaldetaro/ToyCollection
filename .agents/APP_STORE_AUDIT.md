# App Store Readiness Audit: Toy Collection (iPhone and iPad)

| | |
|---|---|
| **Audit date** | 2026-12-22 |
| **Audited code** | commit `bef0200`, version 3.0.45, iOS build 2457 |
| **Bundle ID** | `com.gepetto.slotcarscollection` |
| **Method** | Source review, inspection of the bundled database and compiled iOS libraries, checks of the live server and web pages, comparison with Apple's current published rules |
| **Not done** | The app was **not run** on an iPhone, an iPad or a simulator (see section 6) |

> This repository is **public**. This report contains no personal names, addresses or credentials. Keep it that way when you update it.

## 1. Verdict

**Not ready to submit.** The iOS project itself is in good condition. The problems are mostly in content, privacy, store metadata and first-launch behavior.

There are 7 items to fix before submission (B1 to B6, and B8) and 8 items that are recommended (S1 to S8). B7 is closed by owner decision. Most are small. The ones that need an owner decision first are B1, B4 and B5.

| ID | Problem | Apple rule | Effort |
|---|---|---|---|
| B1 | Encryption is declared as exempt, but the app contains its own SSH cryptography | Export compliance | Decision + paperwork |
| B2 | The TestFlight build has the old privacy policy that names Google Play and Android | 2.3.10, 5.1.1 | Small |
| B3 | The in-app help says "Android" in all 6 languages | 2.3.10 | Small |
| B4 | The privacy policy is incomplete and says that no server exists | 5.1.1(i) | Small |
| B5 | A new install has 0 toys until one HTTP server answers, and failures are silent | 2.1 | Medium |
| B6 | The help does not warn that a server update replaces the local collection | User data loss | Small |
| B7 | **Closed, no change**: the catalog keeps the owner's acquisition details | 5.1.1, privacy law | None |
| B8 | No contact information, and the store text and screenshots are for Google Play | 1.5, 2.3.3, 2.3.10 | Medium |

## 2. Fix before submission

### B1. Export compliance answer does not match the app
- **Evidence**: `iosApp/project.yml` sets `ITSAppUsesNonExemptEncryption: false`. SFTP uses Citadel 0.12.1, which implements SSH and calls BoringSSL directly for AES-128-CTR, RSA and Diffie-Hellman. `IosSftpBridgeImpl.swift` turns all of them on with `algorithms: .all`. This code is not part of iOS.
- **Rule**: Apple's table says that an app with "an industry standard algorithm, not provided within the Apple operating system" must upload a **French encryption declaration** if it is distributed in France. Only encryption that is inside iOS needs no documents.
- **Options (owner decision)**:
  1. Do not offer the app in France for now. Apple's table then asks for no document. This is the fastest option.
  2. File the declaration with the French agency (ANSSI) and upload it in App Store Connect.
  3. Remove SFTP from the first iOS version.
- In all cases, answer the App Store Connect encryption questions for the app as it really is, and set the key to match the result. US (BIS) rules are separate from Apple's; check whether a report is necessary. This audit is not legal advice.
- **Note**: The other apps have the same key. Check each one that includes its own cryptography.

### B2. The TestFlight build cannot be the one you submit
- **Evidence**: Build 245 was committed on 2026-12-12 and was listed as the iOS test version on 2026-12-14. The privacy policy was corrected on 2026-12-15 (`bef0200`). The version number did not change after that. The build on TestFlight therefore should still say "the Google Play Platform" and "our Android applications". (This conclusion comes from commit dates. Confirm it on a device: Info → Privacy.)
- **Fix**: After all the fixes, increase the version in `gradle/libs.versions.toml` **and** `iosApp/project.yml`, then upload a new build.

### B3. "Android" in the in-app help
- **Evidence**: Line 25 of `<lang>_your_collection.md` in all 6 languages: "**Android and iOS**: The application manages data storage automatically". The home screen links directly to this page.
- **Cause to fix also**: `filterPlatformContent()` (`InfoScreen.kt:429`) treats iOS as Android, so every `<!-- android -->` block is shown on iOS. There is no `ios` tag.
- **Fix**: Write "Phone and tablet", or show Step 2 only on desktop. Add an `ios` tag to the filter, and a test that no iOS help text contains "Android" or "Google Play".

### B4. Privacy policy (in the app and on the website)
Apple requires the policy to say what is collected, how, all uses, retention and deletion, and how to request deletion. The current text does not. It also has statements that are not correct for this app:
- It says "we even don't have a Server". The app contacts the developer's server at **every launch** (`ToyDbNavigation.kt:158`).
- It does not mention photos, data stored on the device, iCloud backup, or the optional SFTP server and its password.
- It lists "location Information" and "survey response", which this app does not use.
- It gives no contact address.

**Fix**: Write a short policy for this app in 6 languages. Use the same text in `<lang>_privacypolicy.md` and on the web page, and add a link to the web page in the app.

**App Privacy answers**: "Data Not Collected" is reasonable. The iOS analytics code in `gcadslib` 0.4.5 is empty; the published library was checked, not only the source. One condition: the catalog server must not keep logs with IP addresses longer than necessary to answer the request.

### B5. First launch depends on one server
- **Evidence**: On a new install, the app copies the bundled database and then deletes all toys (`iosMain/kotlin/Main.kt:90`). It then downloads the catalog from `http://valdetaro.com/database/`. If that fails, the error goes only to the log (`ToyDbNavigation.kt:166`). The user sees 0 toys, with no progress indicator and no message.
- **Current state of the server**: HTTP answered correctly during the audit. HTTPS did not answer on `valdetaro.com` or `gepetto.club`. It is one self-hosted server, so a power or network problem during the review gives the reviewer an empty app.
- **Fix**: Include a small sample catalog in the app (for example 15 toys with photos) and do not delete it at first launch. Show progress and a "Could not connect, try again" message. A choice at first launch (**Start my own collection** or **Explore the sample collection**) is an alternative, and also helps with S5.

### B6. The help does not warn that a server update replaces local data
- **Owner decision (2026-12-22)**: The sync behavior is **intended and stays as it is**. A newer catalog on the server means that another device updated it, so the local copy must be refreshed. This includes the manufacturers: the server's list replaces the local list, so that names changed or deleted on one device also change on the others. Do not change `HtmlSyncService`. Fix the documentation.
- **Behavior**: At each launch, `HtmlSyncService.syncIfNewer()` compares the server catalog with the last import. If the server is newer, it replaces all toys, makers and categories (lines 200 to 202). On the web version, this check runs automatically only for the first load.
- **Gap 1**: `<lang>_your_collection.md` explains how to reset the database, but does not say that toys added **without** the reset are deleted at the next server update.
- **Gap 2**: `<lang>_server_sync.md` (line 18) says that the app checks for updates when the user taps **Save & Check Web Updates**. It does not mention the check at each launch, or that the data is replaced.
- **Fix**: Add the two warnings below in all 6 languages (`en`, `de`, `es`, `fr`, `it`, `pt`). Use the button and menu names from each language's `strings.xml`. Keep the `!web` tags, because the texts are not correct for the web version.

**Warning 1**: `<lang>_your_collection.md`, after the introduction (line 4) and before the first `---`:

```markdown
<!-- !web -->
**Important**: Do Step 1 before you add your own toys. While the app is connected to Gepetto's collection, each update from the server replaces the toys, manufacturers, and categories on this device with the server's copy. Anything that you added is deleted.
<!-- /!web -->
```

**Warning 2**: `<lang>_server_sync.md`, after the "Checking Updates" item (line 18):

```markdown
<!-- !web -->
  - **Automatic Updates**: The app also checks this URL each time it starts. If the server has newer data, the app replaces the toys, manufacturers, and categories on this device with the server's copy. Upload your changes before you update the server from another device.
<!-- /!web -->
```

- **Check**: Open Info → Your Collection and Info → Server Sync in each language. Both warnings must show on iOS, Android and desktop, and must not show on the web version.

### B7. Acquisition details in the catalog: closed, no change
- **Owner decision (2026-12-22)**: The catalog is the owner's real, working database, and it stays complete, including who each toy came from and the price paid. **Do not remove, shorten or hide these fields**, and do not split the database into private and public copies.
- **What the audit found**: The "acquired" field often contains the name of a private person. The app shows it on the toy detail screen (`ToyDetailScreen.kt:307-308`), and the data is also on the live server and in this repository.
- **Remaining risk, accepted**: Apple is not likely to reject the app for this. A person who is named can ask for removal.
- No passwords or server settings were found in the bundled database.

### B8. Store page: contact, text and screenshots
- **Contact (Guideline 1.5)**: The app and its Support URL must have an easy way to contact you. No email address or contact form was found in the app, on the landing page, or on the privacy page.
- **Landing page**: It has a "Get on Google Play" button and an "Android Mobile & Tablet" section, and does not mention iPhone or iPad. Its privacy policy link goes to `https://gepetto.club/...`, which did not answer. Make a simple iOS support page for the Support URL.
- **Description**: All 6 `store/<lang>_fulldescription.txt` files ask for feedback "through the Play Store link" and promote the Windows version. Write separate App Store texts. A subtitle (30 characters) and keywords (100 characters) are also necessary.
- **Screenshots**: The files in `store/` are Android screenshots (1080 × 2400, with the Android navigation bar). New ones are necessary for the 6.9" iPhone and the 13" iPad. Do not show seller names or prices paid.

## 3. Recommended

| ID | Problem | Recommendation |
|---|---|---|
| S1 | `NSAllowsArbitraryLoads: true` turns off iOS connection security for all addresses. Apple requires a justification. | Put the default catalog on HTTPS. Keep the exception only for servers that users enter, and use the text in section 5. |
| S2 | The SFTP password is saved as plain text in `toydb.db` (`ToyRepository.kt:606`), and that file is in the iCloud backup. The in-app `.zip` backup correctly excludes it. | Store it in the iOS Keychain (Guideline 1.6). |
| S3 | `PrivacyInfo.xcprivacy` does not declare System Boot Time. The Compose graphics library (Skiko) contains `mach_absolute_time`, and JetBrains warns that Apple can flag it. | Add `NSPrivacyAccessedAPICategorySystemBootTime` with reason `35F9.1`. Look for an "ITMS-91053" email from the build 245 upload. |
| S4 | The icon says "Toy Collection", but the app, terms and help say "Gepetto Toy Database Manager". Guideline 2.3.8 asks for similar names. | Use one name on iOS, or a store name that contains both, for example "Gepetto Toy Collection". |
| S5 | The home screen says that Gepetto made the app for his own toys, and the default content is his collection. A reviewer can see it as a personal app (Guideline 4.2). | Start with the user's collection. Present Gepetto's as the sample. |
| S6 | 161 of the 198 manufacturers have pictures, and the help calls them logos (Guideline 5.2.1). | Make sure you can use them, or do not include them in the iOS sample. Confirm the source of the home screen drawing. |
| S7 | Citadel uses a third-party fork of Apple's SSH library, with a version range, and `Package.resolved` is not committed. Two builds can contain different security code. | Commit `Package.resolved`. Review the fork before each update. |
| S8 | Debug logging is on in release builds (`Main.kt:42`) and writes SFTP host names. | Use it only in debug builds. |

## 4. What is already correct
- **Icon**: 1024 × 1024, no transparency.
- **iPad**: all four orientations, no full-screen restriction.
- **Languages**: 367 strings in each of the 6 languages, none missing. Permission texts are translated and specific.
- **Permissions**: photos use the system picker, so the app reads only the selected photo.
- **No ads, tracking, accounts or purchases** on iOS. The updater is desktop only.
- **iCloud**: downloadable photos are excluded from backup, as Apple requires. Side effect: photos that the user adds are also excluded, so the help must tell users to make a `.zip` backup before they change phones.
- **Versions** match in Gradle and `project.yml`.
- **SDK**: Xcode 26.6 with the iOS 26.5 SDK meets Apple's current minimum (iOS 26 SDK since 2026-04-28).
- **Content**: a word search of the toy data found nothing that prevents a 4+ rating.

## 5. App Store Connect answers

| Form | Suggested answer |
|---|---|
| App Privacy | Data Not Collected (see the condition in B4) |
| Age rating | 4+. Answer the new questionnaire that Apple introduced in 2026. |
| Kids Category | No. Do not use "for kids" in any text. |
| Encryption | See B1 |
| EU trader status (DSA) | Required for the EU. The app names an LLC as copyright owner, so "trader" is probable. Contact details become public. |
| Seller | The developer account should belong to the company that owns the app (Guideline 5.2.1). |

**Review notes, to use after B5 is fixed.** Change them if the design is different:

> Toy Collection is a catalog app for toy and model collectors. No account is necessary. The app opens with a small sample catalog, so every screen can be tested without a server. To add an item: Dashboard → category → +. Photos come from the system photo picker. Settings → Server Sync is optional, for collectors who have their own web or SFTP server. NSAllowsArbitraryLoads is enabled because these personal servers, often on a home network, frequently do not have HTTPS.

**Corrections for `~/valdetaro/.agents/APP_STORE_PUBLISHING_GUIDE.md`** (not changed by this audit):
- "Works 100% standalone immediately on first launch" and "bundled sample catalog" are not true today (B5).
- Export compliance is not finished (B1).
- The privacy policy is not ready (B4), and the ready TestFlight build cannot be submitted (B2).

## 6. Not verified
- **Behavior on a device.** This Mac has an Intel processor. Kotlin 2.5.0 has no Kotlin/Native toolchain for Intel Macs, and the project has only the Apple Silicon simulator target. Build and test on the Apple Silicon Mac. `iosApp/Configuration/Local.xcconfig` (Team ID) must be there.
- **Test on a real iPhone and iPad**: new install in airplane mode, new install with network, add a toy with a photo, backup and restore, rotation and split view on iPad, dark mode, and the local network permission.
- **App Store Connect**: account type, agreements, trader status, TestFlight feedback and Apple emails.
- **Rights** to the photos, logos and manufacturer texts.

## 7. Suggested order
**The detailed plan is [`APP_STORE_PLAN.md`](APP_STORE_PLAN.md). Record progress there, not here.**

- [ ] Owner decisions: France and SFTP (B1), first-launch design (B5)
- [ ] Add the two sync warnings to the help in 6 languages (B6)
- [ ] Sample catalog, progress and error message (B5)
- [ ] Help text and `ios` tag (B3); one app name (S4)
- [ ] Privacy policy, contact address and iOS support page (B4, B8)
- [ ] Keychain, privacy manifest, logging, `Package.resolved` (S2, S3, S7, S8)
- [ ] New version and build (B2), then device tests (section 6)
- [ ] Store text and screenshots in 6 languages (B8), then submit

## 8. Sources
- App Review Guidelines: https://developer.apple.com/app-store/review/guidelines/
- Encryption documents: https://developer.apple.com/help/app-store-connect/reference/app-information/export-compliance-documentation-for-encryption/
- Current requirements: https://developer.apple.com/news/upcoming-requirements/
- SDK privacy requirements: https://developer.apple.com/support/third-party-SDK-requirements/
- NSAllowsArbitraryLoads: https://developer.apple.com/documentation/bundleresources/information-property-list/nsapptransportsecurity/nsallowsarbitraryloads
- Kotlin privacy manifest: https://kotlinlang.org/docs/multiplatform/multiplatform-privacy-manifest.html
- Citadel 0.12.1: https://github.com/orlandos-nl/Citadel/tree/0.12.1

## 9. Change log

| Date | Change |
|---|---|
| 2026-12-22 | First audit. No code was changed. |
| 2026-12-22 | B6: the owner confirmed that the sync behavior is intended. The fix is now two warnings in the help, with the text to use. |
| 2026-12-22 | B7: closed by owner decision. The acquisition details stay in the catalog. |
| 2026-12-22 | B6: the owner confirmed that web sync also replaces the manufacturers. The warning texts are clearer. |
| 2026-12-22 | Added the plan, `APP_STORE_PLAN.md`. It has a simpler fix for B5 (keep the bundled catalog at first launch) and an iOS-only privacy text for B4. |
