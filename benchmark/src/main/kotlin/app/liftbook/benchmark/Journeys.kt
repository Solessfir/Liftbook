package app.liftbook.benchmark

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until

/** The benchmark build of the app installs under its own id, separate from the real app's data. */
const val PACKAGE = "app.liftbook.bench"
private const val TIMEOUT = 5_000L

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

/** Expands and collapses the first rows of today's workout. */
fun MacrobenchmarkScope.expandRows() {
    repeat(2) {
        for (name in listOf("Barbell Squat", "Bench Press", "Chest-Supported Row")) {
            device.findObject(By.text(name)).click()
            device.waitForIdle()
        }
    }
}

/** Opens the first exercise and swipes its first weight chip up and back down by the same amount. */
fun MacrobenchmarkScope.swipeValues() {
    // The row may be expanded or collapsed from an earlier iteration; a tap toggles it.
    repeat(2) {
        if (!device.hasObject(By.res("weight_chip"))) {
            device.wait(Until.hasObject(By.text("Barbell Squat")), TIMEOUT)
            device.findObject(By.text("Barbell Squat")).click()
            device.wait(Until.hasObject(By.res("weight_chip")), TIMEOUT)
        }
    }
    val chip = device.findObject(By.res("weight_chip")).visibleCenter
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
    val y = device.findObject(By.res("workout_header")).visibleCenter.y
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
    // A page fills in once the pager is at rest.
    device.wait(Until.hasObject(By.res("exercise_row")), TIMEOUT)
}
