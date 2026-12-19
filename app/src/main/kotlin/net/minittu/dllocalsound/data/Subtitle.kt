package net.minittu.dllocalsound.data

class Cue(val startMs: Long, val text: String)

private val lrcLine = Regex("""^((?:\[\d+:\d+(?:[.:]\d+)?])+)(.*)$""")
private val lrcTag = Regex("""\[(\d+):(\d+(?:[.:]\d+)?)]""")
private val htmlTag = Regex("<[^>]+>")

private fun timestamp(s: String): Long =
    (s.trim().replace(',', '.').split(':').fold(0.0) { a, v -> a * 60 + v.toDouble() } * 1000).toLong()

fun parseSubtitle(text: String, path: String): List<Cue> {
    val cues = mutableListOf<Cue>()
    when (path.substringAfterLast('.').lowercase()) {
        "lrc" -> for (line in text.lines()) {
            val m = lrcLine.matchEntire(line.trimEnd()) ?: continue
            for (t in lrcTag.findAll(m.groupValues[1])) {
                val sec = t.groupValues[1].toInt() * 60 + t.groupValues[2].replace(':', '.').toDouble()
                cues += Cue((sec * 1000).toLong(), m.groupValues[2].trim())
            }
        }
        "vtt", "srt" -> for (block in text.replace("\r", "").split(Regex("\n\n+"))) {
            val lines = block.split('\n')
            val i = lines.indexOfFirst { "-->" in it }
            if (i < 0) continue
            runCatching {
                cues += Cue(
                    timestamp(lines[i].substringBefore("-->")),
                    lines.drop(i + 1).joinToString(" ").replace(htmlTag, "").trim(),
                )
            }
        }
    }
    return cues.sortedBy { it.startMs }
}
