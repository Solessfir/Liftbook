package app.liftbook.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@LargeTest
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = PACKAGE, includeInStartupProfile = true) {
        pressHome()
        startActivityAndWait()
        waitForWorkout()
        swipePages()
        swipeValues()
        expandRows()
        openExercises()
        flingExercises()
        device.findObject(androidx.test.uiautomator.By.res("nav_stats")).click()
        device.waitForIdle()
        device.findObject(androidx.test.uiautomator.By.res("nav_workout")).click()
        waitForWorkout()
    }
}
