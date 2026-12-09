package app.liftbook.benchmark

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until

const val PACKAGE = "app.liftbook"
private const val TIMEOUT = 5_000L

fun MacrobenchmarkScope.waitForWorkout() {
    device.wait(Until.hasObject(By.res("workout_list").hasDescendant(By.textContains("×"))), TIMEOUT)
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
