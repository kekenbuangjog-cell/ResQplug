package com.example.resqplug.model.data

/**
 * How a person's ID is shown on screen, so the citizen and the responder can tell exactly who
 * they are talking to (names can repeat, IDs do not).
 *
 *   "RQP-NODE-8E549C"      -> "8E549C"
 *   "sos_RQP-NODE-8E549C"  -> "8E549C"   (an SOS incident id is "sos_" + the citizen's id)
 *   anything else          -> its last 6 characters, upper-case
 */
object IdFormat {

    private val NODE = Regex("^(?:sos_)?RQP-NODE-(.+)$", RegexOption.IGNORE_CASE)

    /** The short form, or "" when there is no id. */
    fun short(id: String?): String {
        val raw = id?.trim().orEmpty()
        if (raw.isEmpty()) return ""
        NODE.find(raw)?.let { return it.groupValues[1].uppercase() }
        return raw.removePrefix("sos_").takeLast(6).uppercase()
    }

    /** "ID 8E549C", or "" when there is no id. */
    fun tag(id: String?): String {
        val s = short(id)
        return if (s.isEmpty()) "" else "ID $s"
    }

    /** "Maria · ID 8E549C" (just the name when there is no id). */
    fun withTag(name: String, id: String?): String {
        val t = tag(id)
        return if (t.isEmpty()) name else "$name · $t"
    }
}
