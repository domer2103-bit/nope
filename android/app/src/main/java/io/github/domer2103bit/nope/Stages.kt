package io.github.domer2103bit.nope

data class StageText(val kicker: String, val head: String, val msg: String, val stay: String?, val go: String)

/** The five escalating NOPE interruptions, in three voices (from the prototype). */
object Stages {
    fun accent(stage: Int): Int = when (stage) {
        1, 2 -> Col.LIME
        3 -> Col.AMBER
        else -> Col.RED
    }

    fun text(stage: Int, voice: String, minutes: Int, weekly: String): StageText {
        fun pick(funny: String, tough: String, emotional: String) = when (voice) {
            "tough" -> tough
            "emotional" -> emotional
            else -> funny
        }
        return when (stage) {
            1 -> StageText(
                "Check-in 1", "Just checking…",
                pick(
                    "$minutes minutes in. Your thumb is warming up nicely.",
                    "$minutes minutes. Did you open this on purpose?",
                    "Hey. Just making sure you’re okay in there.",
                ),
                "Keep scrolling", "I’m good, I’m out",
            )
            2 -> StageText(
                "Check-in 2", "Are we still scrolling?",
                pick(
                    "The algorithm says thanks. It’s having a lovely time.",
                    "$minutes minutes. What were you actually looking for?",
                    "Is this making you feel better, or just busy?",
                ),
                "A few more minutes", "Okay, I’m done",
            )
            3 -> StageText(
                "Reality check", "That’s $weekly a week.",
                pick(
                    "At this rate, that’s a whole season of a show you’d actually enjoy.",
                    "Every week. Gone. Into the feed.",
                    "That’s time you’ll never get back. You deserve better than this.",
                ),
                "Keep going anyway", "Take my time back",
            )
            4 -> StageText(
                "Forced break", "NOPE. Enough.",
                pick(
                    "Phone down. Two minutes. Stare at a wall. Walls are underrated.",
                    "Two-minute break. Not optional. Breathe.",
                    "Let’s pause together. Two minutes, just for you.",
                ),
                null, "End my session",
            )
            else -> StageText(
                "Session over", "We’re done here.",
                pick(
                    "That’s the max. The feed will survive without you. Probably.",
                    "$minutes minutes. That’s your limit. Locked.",
                    "You did enough scrolling for now. Go do something that fills you up.",
                ),
                null, "Fine. You win.",
            )
        }
    }
}
