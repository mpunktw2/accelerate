package at.wima.accelerate

/** Kind of a message in the header line (Story 58, addendum 3): decides the text colour. [key] for the log. */
enum class MessageKind(val key: String) {
    /** Result as expected, e.g. measurement result, calibrated, calibration cancelled: grey. */
    INFO("info"),

    /** Error or hint, e.g. not accepted, not started, saving failed: dark (anthracite). */
    ERROR("error"),
}

/** One message in the header line; the newest replaces older ones. */
data class UiMessage(val kind: MessageKind, val text: String) {

    /** Text of the "message:" log line, e.g. "[info] 51 Werte · 5,0 s · 9,9 Hz". */
    val logText: String get() = "[${kind.key}] $text"

    companion object {
        fun info(text: String) = UiMessage(MessageKind.INFO, text)
        fun error(text: String) = UiMessage(MessageKind.ERROR, text)
    }
}
