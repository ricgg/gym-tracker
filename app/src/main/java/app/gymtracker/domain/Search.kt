package app.gymtracker.domain

import java.text.Normalizer
import java.util.Locale

/** What a search looks at: the name on screen first, then its other names and what describes it. */
class Searchable(name: String, others: List<String>) {
    private val name = Text(name)
    private val others = Text(others.joinToString(" "))

    /** How far the words are from this, 0 being all in the name as typed; null when some word is not there. */
    fun distance(words: List<String>, typos: Boolean): Int? {
        if (words.joinToString("").let { it.length > 3 && it in name.joined }) return 0
        return words.sumOf { word -> (name.distance(word, typos) ?: others.distance(word, typos)?.plus(1)) ?: return null }
    }

    private class Text(text: String) {
        val tokens = tokens(text)
        val joined = tokens.joinToString("")
        val sounds = tokens.map(::sound)

        fun distance(word: String, typos: Boolean): Int? {
            if (tokens.any { word in it }) return 0
            val heard = sound(word)
            if (heard.length > 2 && sounds.any { heard in it }) return 0
            if (!typos) return null
            return listOfNotNull(nearest(word, tokens), nearest(heard, sounds)).minOrNull()?.times(2)
        }
    }
}

/** The items a search finds, closest first. Misspelt words count only when nothing matches as typed. */
fun <T> search(query: String, items: List<T>, text: (T) -> Searchable): List<T> {
    val all = tokens(query)
    val words = all.filter { it !in FILLERS }.ifEmpty { all }
    if (words.isEmpty()) return items
    val texts = items.map { it to text(it) }
    fun found(typos: Boolean) = texts.mapNotNull { (item, t) -> t.distance(words, typos)?.let { item to it } }.sortedBy { it.second }
    return found(false).ifEmpty { found(true).let { near -> near.filter { it.second <= near.first().second + 2 } } }.map { it.first }
}

private val FILLERS = setOf("de", "del", "con", "en", "la", "el", "los", "las", "al", "the", "with", "of", "on")

/** Without capitals or accents. */
fun plainText(text: String): String = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")

private fun tokens(text: String): List<String> =
    plainText(text).split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }

/** A word as it sounds in Spanish, so b and v, or s, c and z, or a missing h, are the same. */
private fun sound(word: String): String = word
    .replace("ch", "#").replace("ph", "f").replace("ll", "y").replace(Regex("qu(?=[ei])"), "k").replace(Regex("c(?=[eiy])"), "s").replace(Regex("g(?=[ei])"), "j")
    .replace('c', 'k').replace('q', 'k').replace('z', 's').replace('x', 's').replace('v', 'b').replace("h", "").replace(Regex("(.)\\1+"), "$1")

/** The fewest edits to one of the words, if they are few for its length. */
private fun nearest(typed: String, words: List<String>): Int? {
    val allowed = when { typed.length < 4 -> return null; typed.length < 6 -> 1; else -> 2 }
    return words.minOfOrNull { edits(typed, it) }?.takeIf { it <= allowed }
}

/** Letters to change, add, drop or swap to turn what was typed into the word, or into its beginning. */
private fun edits(typed: String, word: String): Int {
    var before = IntArray(0)
    var last = IntArray(word.length + 1) { it }
    for (i in 1..typed.length) {
        val row = IntArray(word.length + 1)
        row[0] = i
        for (j in 1..word.length) {
            row[j] = minOf(last[j] + 1, row[j - 1] + 1, last[j - 1] + if (typed[i - 1] == word[j - 1]) 0 else 1)
            if (i > 1 && j > 1 && typed[i - 1] == word[j - 2] && typed[i - 2] == word[j - 1]) row[j] = minOf(row[j], before[j - 2] + 1)
        }
        before = last
        last = row
    }
    return last.min()
}
