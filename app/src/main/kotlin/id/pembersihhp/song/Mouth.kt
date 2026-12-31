package id.pembersihhp.song

/** [open] dan [width] bernilai 0 sampai 1. */
data class MouthShape(val open: Float, val width: Float) {
    companion object {
        val Rest = MouthShape(0.04f, 0.6f)
    }
}

/** Kata yang sedang diucapkan dan waktu mulainya. */
data class MouthCue(val text: String, val startMs: Long)

object Mouth {
    const val LETTER_MS = 70L

    fun shapeOf(letter: Char): MouthShape = when (letter.lowercaseChar()) {
        'a' -> MouthShape(1f, 0.65f)
        'e' -> MouthShape(0.5f, 0.9f)
        'i', 'y' -> MouthShape(0.28f, 1f)
        'o' -> MouthShape(0.75f, 0.35f)
        'u', 'w' -> MouthShape(0.38f, 0.18f)
        'm', 'b', 'p' -> MouthShape(0f, 0.6f)
        'f', 'v' -> MouthShape(0.12f, 0.7f)
        in 'a'..'z' -> MouthShape(0.25f, 0.65f)
        else -> MouthShape.Rest
    }

    /** Bentuk mulut pada [nowMs], berpindah halus dari huruf ke huruf. */
    fun at(cue: MouthCue?, nowMs: Long): MouthShape {
        if (cue == null) return MouthShape.Rest
        val elapsed = (nowMs - cue.startMs).coerceAtLeast(0L)
        val index = (elapsed / LETTER_MS).toInt()
        val from = cue.text.getOrNull(index)?.let(::shapeOf) ?: return MouthShape.Rest
        val to = cue.text.getOrNull(index + 1)?.let(::shapeOf) ?: MouthShape.Rest
        val t = (elapsed % LETTER_MS) / LETTER_MS.toFloat()
        return MouthShape(
            from.open + (to.open - from.open) * t,
            from.width + (to.width - from.width) * t,
        )
    }
}