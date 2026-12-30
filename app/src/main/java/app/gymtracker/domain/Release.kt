package app.gymtracker.domain

import kotlinx.serialization.json.*

/** A version published on GitHub, with the file that installs it. */
data class Release(val version: String, val notes: String, val url: String, val bytes: Long)

/** GitHub's answer about the latest release; null when it brings no app file. */
fun readRelease(json: String): Release? {
    val root = Json.parseToJsonElement(json).jsonObject
    val file = root["assets"]?.jsonArray?.map { it.jsonObject }?.firstOrNull { it.text("name").endsWith(".apk") } ?: return null
    return Release(root.text("tag_name").removePrefix("v"), root.text("body").trim(), file.text("browser_download_url"), file["size"]?.jsonPrimitive?.longOrNull ?: 0)
}

private fun JsonObject.text(key: String) = this[key]?.jsonPrimitive?.contentOrNull.orEmpty()

/** Whether 0.10.0 comes after 0.9.1: number by number, whatever follows a dash aside. */
fun isNewer(version: String, installed: String): Boolean {
    fun parts(v: String) = v.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
    val (a, b) = parts(version) to parts(installed)
    for (i in 0 until maxOf(a.size, b.size)) {
        val difference = (a.getOrNull(i) ?: 0) - (b.getOrNull(i) ?: 0)
        if (difference != 0) return difference > 0
    }
    return false
}

/** A version put off until some moment. Only that one waits: a later one is offered at once. */
data class PutOff(val version: String, val until: Long)

fun isPutOff(version: String, putOff: PutOff, now: Long): Boolean = now < putOff.until && !isNewer(version, putOff.version)
