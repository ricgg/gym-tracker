package app.gymtracker.domain

import java.util.Locale

/** The language on screen, Spanish or English. The interface is rebuilt when it changes. */
object Lang {
    @Volatile var english = false
    private val spanish = Locale.forLanguageTag("es-ES")
    val locale: Locale get() = if (english) Locale.UK else spanish

    /** `choice` is "es", "en" or null for the phone's: Spanish when it is in Spanish, English otherwise. */
    fun use(choice: String?) {
        english = (choice ?: Locale.getDefault().language) != "es"
    }
}

/** Both languages sit side by side where a text is used, so neither can be forgotten. */
fun t(es: String, en: String): String = if (Lang.english) en else es
