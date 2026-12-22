package com.gepetto.toydb.ui

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Checks the localized help files as each platform shows them (see .agents/APP_STORE_PLAN.md, T2 and T3).
 * App Store Guideline 2.3.10: the iOS app must not name other mobile platforms.
 */
class HelpTextPlatformTest {

    private val languages = listOf("en", "de", "es", "fr", "it", "pt")

    private val topics = listOf(
        "about", "your_collection", "general", "backup_restore", "server_sync",
        "categories", "privacypolicy", "terms", "sftp_setup"
    )

    private enum class Target(val isDesktop: Boolean, val isWeb: Boolean, val isIos: Boolean) {
        IOS(false, false, true),
        ANDROID(false, false, false),
        DESKTOP(true, false, false),
        WEB(false, true, false)
    }

    /** First sentence of the "do Step 1 first" warning in your_collection.md. */
    private val resetFirstWarning = mapOf(
        "en" to "**Important**: Do Step 1 before you add your own toys.",
        "de" to "**Wichtig**: Führen Sie Schritt 1 aus, bevor Sie eigene Spielzeuge hinzufügen.",
        "es" to "**Importante**: Realice el Paso 1 antes de agregar sus propios juguetes.",
        "fr" to "**Important** : Effectuez l'Étape 1 avant d'ajouter vos propres jouets.",
        "it" to "**Importante**: Esegui il Passaggio 1 prima di aggiungere i tuoi giocattoli.",
        "pt" to "**Importante**: Faça o Passo 1 antes de adicionar seus próprios brinquedos."
    )

    /** First sentence of the "automatic updates" item in server_sync.md. */
    private val automaticUpdates = mapOf(
        "en" to "**Automatic Updates**: The app also checks this URL each time it starts.",
        "de" to "**Automatische Aktualisierungen**: Die App prüft diese URL auch bei jedem Start.",
        "es" to "**Actualizaciones automáticas**: La aplicación también comprueba esta URL cada vez que se inicia.",
        "fr" to "**Mises à jour automatiques** : L'application consulte aussi cette URL à chaque démarrage.",
        "it" to "**Aggiornamenti automatici**: L'app controlla questo URL anche a ogni avvio.",
        "pt" to "**Atualizações Automáticas**: O app também consulta essa URL sempre que é iniciado."
    )

    /** iCloud sentence of the backup reminder in backup_restore.md (iOS only). */
    private val iCloudReminder = mapOf(
        "en" to "The iCloud backup does not include your toy photos.",
        "de" to "Das iCloud-Backup enthält Ihre Spielzeugfotos nicht.",
        "es" to "La copia de seguridad de iCloud no incluye las fotos de sus juguetes.",
        "fr" to "La sauvegarde iCloud n'inclut pas les photos de vos jouets.",
        "it" to "Il backup di iCloud non include le foto dei tuoi giocattoli.",
        "pt" to "O backup do iCloud não inclui as fotos dos seus brinquedos."
    )

    private val filesDir: File by lazy {
        val dir = listOf(
            File("src/commonMain/composeResources/files"),
            File("composeApp/src/commonMain/composeResources/files")
        ).firstOrNull { it.isDirectory }
        assertNotNull(dir, "Help files not found from user.dir=${System.getProperty("user.dir")}")
    }

    private fun shownText(language: String, topic: String, target: Target): String = filterPlatformContent(
        File(filesDir, "${language}_$topic.md").readText(),
        isDesktop = target.isDesktop,
        isWeb = target.isWeb,
        isIos = target.isIos
    )

    @Test
    fun testIosHelpDoesNotNameOtherMobilePlatforms() {
        for (language in languages) for (topic in topics) {
            val text = shownText(language, topic, Target.IOS)
            for (word in listOf("Android", "Google Play", "Play Store")) {
                assertFalse(text.contains(word, ignoreCase = true), "${language}_$topic.md shows \"$word\" on iOS")
            }
        }
    }

    @Test
    fun testNoTagsOrPlaceholdersAreShown() {
        for (language in languages) for (topic in topics) for (target in Target.entries) {
            val text = shownText(language, topic, target)
            assertTrue(text.isNotBlank(), "${language}_$topic.md is empty on $target")
            assertFalse(text.contains("<!--"), "${language}_$topic.md shows a tag on $target")
            assertFalse(text.contains("{{"), "${language}_$topic.md shows a placeholder on $target")
        }
    }

    @Test
    fun testSyncWarningsAreShownExceptOnWeb() {
        for (language in languages) for (target in Target.entries) {
            val expected = target != Target.WEB
            val collection = shownText(language, "your_collection", target)
            val serverSync = shownText(language, "server_sync", target)
            assertEquals(expected, collection.contains(resetFirstWarning.getValue(language)), "$language reset warning on $target")
            assertEquals(expected, serverSync.contains(automaticUpdates.getValue(language)), "$language automatic updates on $target")
            // Without an empty line before "---", Markdown shows the paragraph as a title.
            assertFalse(Regex("[^\\n]\\n---").containsMatchIn(collection), "$language: empty line missing before --- on $target")
        }
    }

    /** Guidelines 1.5 and 5.1.1: the iOS app has its own privacy policy and an easy way to contact the developer. */
    @Test
    fun testIosPrivacyPolicyAndContact() {
        for (language in languages) {
            val supportPage = "https://lcvaldetaro.github.io/gepetto.club/database/toycollectionios_$language.html"
            for (topic in listOf("privacypolicy", "about")) {
                val text = shownText(language, topic, Target.IOS)
                assertTrue(text.contains(Regex("[\\w.]+@[\\w.]+\\.com")), "${language}_$topic.md has no contact address on iOS")
                assertTrue(text.contains(supportPage), "${language}_$topic.md has no support page on iOS")
            }
            assertTrue(shownText(language, "privacypolicy", Target.IOS).contains("`valdetaro.com`"), "$language: server not named")
            // The iOS text says "no analytics", which is not correct for the other platforms.
            for (target in Target.entries.filter { it != Target.IOS }) {
                assertFalse(shownText(language, "privacypolicy", target).contains("iPhone"), "$language: iOS policy shown on $target")
            }
        }
    }

    @Test
    fun testICloudReminderIsShownOnlyOnIos() {
        for (language in languages) for (target in Target.entries) {
            val text = shownText(language, "backup_restore", target)
            assertEquals(target == Target.IOS, text.contains(iCloudReminder.getValue(language)), "$language iCloud reminder on $target")
        }
    }
}
