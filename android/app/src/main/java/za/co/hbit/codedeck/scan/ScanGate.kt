package za.co.hbit.codedeck.scan

/**
 * Stops one code from being accepted on every camera frame. A value is accepted again only after
 * it has left the frame, or once [repeatAfterMs] has passed since it was last accepted.
 *
 * "Left the frame" means not seen for [goneAfterMs]: a single missed frame doesn't count.
 */
class ScanGate(private val repeatAfterMs: Long = 1500, private val goneAfterMs: Long = 500) {
    private class Seen(var lastSeen: Long, var accepted: Long, var missed: Boolean = false)

    private val seen = HashMap<String, Seen>()

    /** Takes the codes in one frame and returns those to accept. */
    @Synchronized
    fun frame(keys: List<String>, now: Long): List<String> {
        val present = keys.toSet()
        val entries = seen.iterator()
        while (entries.hasNext()) {
            val (key, entry) = entries.next()
            if (key !in present) entry.missed = true
            // A code that is in every frame has not left, however slowly the frames come.
            if (entry.missed && now - entry.lastSeen > goneAfterMs) entries.remove()
        }
        val accepted = mutableListOf<String>()
        for (key in present) {
            val entry = seen[key]
            if (entry == null) {
                seen[key] = Seen(now, now)
                accepted += key
            } else {
                entry.lastSeen = now
                entry.missed = false
                if (entry.accepted != HELD && now - entry.accepted >= repeatAfterMs) {
                    entry.accepted = now
                    accepted += key
                }
            }
        }
        return accepted
    }

    /**
     * Treats [keys] as just accepted, for when scanning resumes with the same code still in view.
     * With [untilGone] it is not accepted again until it has left the frame.
     */
    @Synchronized
    fun hold(keys: Collection<String>, now: Long, untilGone: Boolean = false) {
        for (key in keys) seen[key] = Seen(now, if (untilGone) HELD else now)
    }

    @Synchronized
    fun clear() = seen.clear()

    private companion object {
        const val HELD = Long.MIN_VALUE
    }
}
