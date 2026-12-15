package com.arshadshah.nimaz.domain.reading

/**
 * One verse on screen, with what the detector needs to know about it.
 *
 * [letters] is the verse's Arabic letter count ([arabicLetterCount]), which sets how long it must
 * be on screen before it counts as read.
 */
data class VisibleAyah(
    val id: Int,
    val surah: Int,
    val page: Int,
    val letters: Int,
)

/** What one detector step produced: verses newly read, and foreground time it counted. */
data class ReadingCredit(
    val ayahs: List<VisibleAyah> = emptyList(),
    val activeMillis: Long = 0,
) {
    val isEmpty: Boolean get() = ayahs.isEmpty() && activeMillis == 0L
}

/**
 * Decides which verses were **read**, as opposed to scrolled past, from what the reader had on
 * screen and for how long.
 *
 * The rule, which is the whole of the honesty of the Qur'an reading log:
 *
 * - **Time is only counted in the foreground, with verses on screen.** [onPause] stops the clock;
 *   [onVisible] or [onResume] restarts it.
 * - **Time is spent on the visible verses in reading order.** The first verse on screen that is not
 *   yet read takes the time until it is satisfied, then the next. A page of fifteen verses left open
 *   for ten seconds is not fifteen verses read — it is the first one or two.
 * - **A verse is satisfied by [MILLIS_PER_LETTER] per Arabic letter**, and never less than
 *   [MIN_DWELL_MILLIS]. That is a brisk silent read — about three times fast recitation — so a
 *   reader who is reading is credited, and a fling (well under a second a verse) never is.
 * - **One unchanged screen counts for at most [IDLE_CAP_MILLIS].** A phone left open on a page with
 *   the screen kept on is five minutes of reading, not an evening.
 *
 * Pure and clock-free — the caller passes the time — so every rule above is a plain unit test.
 * Not thread-safe: one instance belongs to one reader screen's ViewModel.
 */
class QuranReadingDetector(
    private val millisPerLetter: Long = MILLIS_PER_LETTER,
    private val minDwellMillis: Long = MIN_DWELL_MILLIS,
    private val idleCapMillis: Long = IDLE_CAP_MILLIS,
) {
    private var visible: List<VisibleAyah> = emptyList()
    private var since: Long? = null
    private var paused = false
    private val accrued = HashMap<Int, Long>()
    private val credited = HashSet<Int>()

    /** The reader now shows [ayahs], top to bottom (right to left for a mushaf spread). */
    fun onVisible(ayahs: List<VisibleAyah>, now: Long): ReadingCredit {
        val credit = advance(now)
        visible = ayahs
        since = if (paused || ayahs.isEmpty()) null else now
        return credit
    }

    /** The reader left the foreground — another app, the screen off, or the reader closed. */
    fun onPause(now: Long): ReadingCredit {
        val credit = advance(now)
        paused = true
        since = null
        return credit
    }

    /** The reader is back in the foreground, showing what it showed before. */
    fun onResume(now: Long) {
        paused = false
        since = if (visible.isEmpty()) null else now
    }

    /**
     * Forgets which verses were already credited, so they can be credited again — called when the
     * local day changes, because the log is one row per verse **per day**.
     */
    fun startNewDay() {
        accrued.clear()
        credited.clear()
    }

    /** How long [ayah] must be on screen to count as read. */
    fun requiredMillis(ayah: VisibleAyah): Long =
        maxOf(minDwellMillis, ayah.letters.toLong() * millisPerLetter)

    private fun advance(now: Long): ReadingCredit {
        val start = since ?: return ReadingCredit()
        val elapsed = (now - start).coerceIn(0, idleCapMillis)
        since = now
        if (elapsed == 0L) return ReadingCredit()

        var budget = elapsed
        val newlyRead = mutableListOf<VisibleAyah>()
        for (ayah in visible) {
            if (budget <= 0) break
            if (ayah.id in credited) continue
            val have = accrued[ayah.id] ?: 0L
            val need = requiredMillis(ayah) - have
            if (budget >= need) {
                budget -= need
                accrued.remove(ayah.id)
                credited += ayah.id
                newlyRead += ayah
            } else {
                accrued[ayah.id] = have + budget
                budget = 0
            }
        }
        return ReadingCredit(ayahs = newlyRead, activeMillis = elapsed)
    }

    companion object {
        const val MILLIS_PER_LETTER = 60L
        const val MIN_DWELL_MILLIS = 1_500L
        const val IDLE_CAP_MILLIS = 5 * 60_000L

        /**
         * Arabic letters in [text], ignoring harakat, Qur'anic annotation marks, tatweel, digits
         * and spaces — the letters a reader actually reads.
         */
        fun arabicLetterCount(text: String): Int = text.count { c ->
            c in 'ء'..'غ' || c in 'ف'..'ي' ||
                c in 'ٱ'..'ۓ' || c == 'ە'
        }
    }
}
