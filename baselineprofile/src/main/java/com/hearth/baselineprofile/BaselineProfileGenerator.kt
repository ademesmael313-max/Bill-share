package com.hearth.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.benchmark.macro.junit4.ExperimentalBaselineProfilesApi
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Collects a startup profile for the app's critical launch journey. */
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalBaselineProfilesApi::class)
class BaselineProfileGenerator {
    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    @Test
    fun startup() = baselineProfileRule.collect(
        packageName = "com.hearth.app",
        includeInStartupProfile = true,
    ) {
        pressHome()
        startActivityAndWait("com.hearth.app/com.hearth.MainActivity")
    }
}
