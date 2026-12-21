package com.example.data.model

data class SpritzConfig(
    var wpm: Int = 400,
    var slowStartCount: Int = 5,
    var sentenceDelay: Float = 2.5f,
    var otherPuncDelay: Float = 1.5f,
    var shortWordDelay: Float = 1.3f,
    var longWordDelay: Float = 1.4f,
    var numericDelay: Float = 1.8f,
    var skipCount: Int = 10,
    var maxWordLength: Int = 13,
    var baseTextSize: Int = 36,
    var centerScale: Float = 1.0f,
    var letterSpacing: Float = 0.0f,
    var centerBold: Boolean = true,
    var showGuides: Boolean = true,
    var focusTextSize: Int = 24,
    var focusChunkSize: Int = 3
)

data class SpritzToken(
    val word: String,
    val pivot: Int,
    val delayMultiplier: Float
) {
    companion object {
        fun fromWord(word: String, config: SpritzConfig): SpritzToken {
            val len = word.length
            val pivot = when {
                len <= 1 -> 0
                len in 2..5 -> 1
                len in 6..9 -> 2
                len in 10..13 -> 3
                else -> 4
            }

            var mult = 1.0f
            if (word.endsWith('.') || word.endsWith('!') || word.endsWith('?')) {
                mult = config.sentenceDelay
            } else if (word.contains(',') || word.contains(':') || word.contains(';')) {
                mult = config.otherPuncDelay
            }

            if (len < 4) mult *= config.shortWordDelay
            else if (len > 8) mult *= config.longWordDelay

            if (word.any { it.isDigit() }) mult *= config.numericDelay

            return SpritzToken(word, pivot, mult)
        }
    }
}
