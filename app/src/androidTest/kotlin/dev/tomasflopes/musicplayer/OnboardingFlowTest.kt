package dev.tomasflopes.musicplayer

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnboardingFlowTest {
    private val rig = FlowRig()

    @Before
    fun setUp() {
        rig.prepare()
    }

    @After
    fun tearDown() {
        rig.restore()
    }

    @Test
    fun aScannedSampleFolderShowsShuffleAllAndRecentlyAddedOnHome() {
        ActivityScenario.launch(MainActivity::class.java).use {
            rig.screen.waitFor("Shuffle all")
            rig.screen.waitFor("Recently added")
        }
    }
}
