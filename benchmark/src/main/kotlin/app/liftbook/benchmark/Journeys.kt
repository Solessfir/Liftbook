package app.liftbook.benchmark

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.Until

/** The benchmark build of the app installs under its own id, separate from the real app's data. */
const val PACKAGE = "app.liftbook.bench"
private const val TIMEOUT = 5_000L
private const val SETTLE_MS = 600L

fun MacrobenchmarkScope.waitForWorkout() {
    device.wait(Until.hasObject(By.res("workout_list").hasDescendant(By.res("exercise_row"))), TIMEOUT)
}

fun MacrobenchmarkScope.openExercises() {
    device.findObject(By.res("nav_exercises")).click()
    device.wait(Until.hasObject(By.res("exercise_list")), TIMEOUT)
}

fun MacrobenchmarkScope.flingExercises() {
    val list = device.findObject(By.res("exercise_list"))
    // Keep clear of the system gesture area at the edges.
    list.setGestureMargin(device.displayWidth / 5)
    repeat(2) {
        list.fling(Direction.DOWN)
        device.waitForIdle()
    }
    list.fling(Direction.UP)
    device.waitForIdle()
}

/**
 * Taps the [index]th row header. Rows shift while others expand or the list settles, so a node
 * read a moment earlier can go stale; look it up again and retry.
 */
private fun MacrobenchmarkScope.clickHeader(index: Int): Boolean {
    device.wait(Until.hasObject(By.res("exercise_header")), TIMEOUT)
    repeat(5) {
        try {
            val header = device.findObjects(By.res("exercise_header")).getOrNull(index) ?: return false
            header.click()
            return true
        } catch (_: StaleObjectException) {
            device.waitForIdle()
        }
    }
    return false
}

/** Runs [block] again when the node it read was replaced by a recomposition in the meantime. */
private fun <T> MacrobenchmarkScope.fresh(block: () -> T): T {
    repeat(5) {
        try {
            return block()
        } catch (_: StaleObjectException) {
            device.waitForIdle()
        }
    }
    return block()
}

/** Expands and collapses the first rows of today's workout, whichever day of the program it is. */
fun MacrobenchmarkScope.expandRows() {
    repeat(2) {
        for (i in 0 until 3) {
            if (!clickHeader(i)) break
            device.waitForIdle()
        }
    }
}

/** Opens the first exercise and swipes its first weight chip up and back down by the same amount. */
fun MacrobenchmarkScope.swipeValues() {
    // The page may still be settling from a swipe, and the row may be open or closed from an earlier
    // iteration: a tap toggles it, so keep tapping until a chip shows.
    device.waitForIdle()
    repeat(3) {
        if (!device.hasObject(By.res("weight_chip"))) {
            clickHeader(0)
            device.wait(Until.hasObject(By.res("weight_chip")), TIMEOUT)
        }
    }
    device.waitForIdle()
    val chip = fresh { device.findObject(By.res("weight_chip")).visibleCenter }
    val distance = device.displayWidth / 3
    repeat(2) {
        device.swipe(chip.x, chip.y, chip.x + distance, chip.y, 60)
        device.waitForIdle()
        device.swipe(chip.x + distance, chip.y, chip.x, chip.y, 60)
        device.waitForIdle()
    }
}

/** Swipes back through earlier workouts and forward to today, across the middle of the list. */
fun MacrobenchmarkScope.swipePages() {
    // Workouts page only from the header bar.
    val y = fresh { device.findObject(By.res("workout_header")).visibleCenter.y }
    val left = device.displayWidth / 6
    val right = device.displayWidth * 5 / 6
    repeat(3) {
        device.swipe(left, y, right, y, 20)
        device.waitForIdle()
    }
    repeat(3) {
        device.swipe(right, y, left, y, 20)
        device.waitForIdle()
    }
    // Back swipes stop at the oldest workout, so the forward ones can overshoot today; holding the
    // header jumps back to it.
    // A press while the pager still settles is taken by the scroll, so retry until today's rows show.
    repeat(3) {
        Thread.sleep(SETTLE_MS)
        fresh { device.findObject(By.res("workout_header")).longClick() }
        if (device.wait(Until.hasObject(By.res("exercise_header")), TIMEOUT)) return
    }
}
