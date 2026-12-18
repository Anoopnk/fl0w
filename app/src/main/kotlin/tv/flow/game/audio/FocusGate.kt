package tv.flow.game.audio

/** A message from the system about another app taking the audio output. */
internal enum class FocusChange { GAIN, LOSS, LOSS_TRANSIENT, LOSS_TRANSIENT_CAN_DUCK, UNKNOWN }

/** The answer to a request for audio focus. */
internal enum class FocusAnswer { GRANTED, FAILED, DELAYED }

/** What the engine does with its stream after deciding a focus message. */
internal enum class FocusAction { PLAY, STOP, RESUME, NONE }

/**
 * Decides from audio-focus messages whether the stream may sound. The platform layer feeds it
 * the constants of `AudioManager`; nothing here needs Android.
 */
internal class FocusGate {
    /** True while the system lets us play. */
    var allowed: Boolean = false
        private set

    /** The game asked for sound with `started` and has not stopped since. */
    var wanted: Boolean = false
        private set

    /** A focus request of ours is outstanding, so messages from the system concern us. */
    private var asked: Boolean = false

    /** Focus was lost for a moment and has to come back; then sound resumes by itself. */
    private var resumeOnGain: Boolean = false

    /** `start` or `resume`: the game wants sound; a focus request follows. */
    fun started() {
        wanted = true
    }

    /** The answer to the focus request that followed [started]. */
    fun requested(answer: FocusAnswer): FocusAction {
        asked = true
        when (answer) {
            FocusAnswer.GRANTED -> {
                allowed = true
                resumeOnGain = false
                return if (wanted) FocusAction.PLAY else FocusAction.NONE
            }
            FocusAnswer.FAILED -> allowed = false
            FocusAnswer.DELAYED -> {
                // The system grants it later and sends GAIN.
                allowed = false
                resumeOnGain = true
            }
        }
        return FocusAction.NONE
    }

    /** `pause` or `release`: the game no longer wants sound and gives up its request. */
    fun stopped() {
        wanted = false
        asked = false
        allowed = false
        resumeOnGain = false
    }

    /** Applies a message from the system. */
    fun onChange(change: FocusChange): FocusAction {
        // Without a request of ours nothing the system says applies.
        if (!asked) return FocusAction.NONE
        var action = FocusAction.NONE
        when (change) {
            FocusChange.GAIN -> {
                allowed = true
                if (resumeOnGain && wanted) action = FocusAction.RESUME
                resumeOnGain = false
            }
            FocusChange.LOSS -> {
                // For good: stop and wait until the game asks again.
                resumeOnGain = false
                if (allowed) action = FocusAction.STOP
                allowed = false
            }
            FocusChange.LOSS_TRANSIENT -> if (allowed) {
                resumeOnGain = wanted
                allowed = false
                action = FocusAction.STOP
            }
            FocusChange.LOSS_TRANSIENT_CAN_DUCK, FocusChange.UNKNOWN -> {
                // The system lowers our volume itself; nothing to do.
            }
        }
        return action
    }
}
