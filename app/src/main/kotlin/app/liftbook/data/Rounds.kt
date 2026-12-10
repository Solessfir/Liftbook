package app.liftbook.data

/**
 * A round is one workout of each program day, in any order. Workouts with no day (imported) or a
 * deleted day don't count; a day done twice in a round counts once.
 */
internal fun openRound(days: List<Long>, doneDays: List<Long?>): Set<Long> {
    val round = HashSet<Long>()
    for (day in doneDays) {
        if (day == null || day !in days) continue
        if (round.containsAll(days)) round.clear()
        round += day
    }
    return if (round.containsAll(days)) emptySet() else round
}

/** The first day, in program order, not done yet this round. */
internal fun nextDay(days: List<Long>, doneDays: List<Long?>): Long? {
    val round = openRound(days, doneDays)
    return days.firstOrNull { it !in round }
}

/** Header dots for one page: which days are done this round, and which day the page is. */
data class RoundDotsUi(val done: List<Boolean>, val current: Int)

/**
 * Dots for each page, in page order. A done page counts itself, so the workout that finishes a
 * round shows every dot full; the page after it starts empty.
 */
internal fun roundDots(days: List<Long>, pages: List<Pair<Long?, Boolean>>): List<RoundDotsUi> {
    val round = HashSet<Long>()
    return pages.map { (day, done) ->
        val counts = day != null && day in days
        if (done && counts) {
            if (round.containsAll(days)) round.clear()
            round += day
        }
        val shown = if (!done && round.containsAll(days)) emptySet() else round
        RoundDotsUi(days.map { it in shown }, days.indexOf(day))
    }
}
