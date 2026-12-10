package app.liftbook.data.markdown

/** One exercise of a program, keyed by resolved exercise id or, for a new exercise, its normalized name. */
data class DiffRow(val key: String, val name: String, val scheme: String, val detail: String = "")

sealed interface ProgramChange {
    val name: String

    data class Added(override val name: String, val scheme: String) : ProgramChange

    data class Removed(override val name: String, val scheme: String) : ProgramChange

    data class Changed(override val name: String, val from: String, val to: String) : ProgramChange

    data object Reordered : ProgramChange {
        override val name = ""
    }
}

/** Prefixes the exercise with its program day, for programs with more than one day. */
fun ProgramChange.inDay(day: String): ProgramChange = when (this) {
    is ProgramChange.Added -> copy(name = "$day · $name")
    is ProgramChange.Removed -> copy(name = "$day · $name")
    is ProgramChange.Changed -> copy(name = "$day · $name")
    ProgramChange.Reordered -> this
}

fun programDiff(current: List<DiffRow>, proposed: List<DiffRow>): List<ProgramChange> {
    val changes = ArrayList<ProgramChange>()
    val currentKeys = current.groupingBy { it.key }.eachCount()
    val proposedKeys = proposed.groupingBy { it.key }.eachCount()
    // Repeated exercises are matched by occurrence, in order.
    val used = HashMap<String, Int>()
    for (row in proposed) {
        val n = used.merge(row.key, 1, Int::plus)!!
        val old = current.filter { it.key == row.key }.getOrNull(n - 1)
        when {
            old == null -> changes += ProgramChange.Added(row.name, row.scheme)
            old.scheme != row.scheme || old.detail != row.detail ->
                changes += ProgramChange.Changed(row.name, old.describe(), row.describe())
        }
    }
    for ((key, count) in currentKeys) {
        val kept = proposedKeys[key] ?: 0
        current.filter { it.key == key }.drop(kept).take(count - kept).forEach {
            changes += ProgramChange.Removed(it.name, it.scheme)
        }
    }
    val oldOrder = current.map { it.key }.filter { it in proposedKeys }.distinct()
    val newOrder = proposed.map { it.key }.filter { it in currentKeys }.distinct()
    if (oldOrder != newOrder) changes += ProgramChange.Reordered
    return changes
}

private fun DiffRow.describe() = if (detail.isEmpty()) scheme else "$scheme, $detail"

/** Case- and punctuation-insensitive key for matching exercise names. */
fun normalizeName(name: String): String = name.lowercase().replace(Regex("[^a-z0-9а-яё]"), "")

/** The closest library name to an unknown [name], if it is close enough to be a likely typo or variant. */
fun suggestName(name: String, library: List<String>): String? {
    val key = normalizeName(name)
    if (key.isEmpty()) return null
    var best: String? = null
    var bestDistance = Int.MAX_VALUE
    for (candidate in library) {
        val other = normalizeName(candidate)
        val d = if (other.contains(key) || key.contains(other)) 1 else levenshtein(key, other)
        if (d < bestDistance) {
            bestDistance = d
            best = candidate
        }
    }
    return best?.takeIf { bestDistance <= maxOf(2, key.length / 4) }
}

private fun levenshtein(a: String, b: String): Int {
    var prev = IntArray(b.length + 1) { it }
    var cur = IntArray(b.length + 1)
    for (i in 1..a.length) {
        cur[0] = i
        for (j in 1..b.length) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
        }
        val t = prev
        prev = cur
        cur = t
    }
    return prev[b.length]
}
