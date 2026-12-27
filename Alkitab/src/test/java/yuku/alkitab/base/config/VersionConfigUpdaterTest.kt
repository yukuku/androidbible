package yuku.alkitab.base.config

import android.os.Looper
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import java.io.IOException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast
import yuku.afw.storage.Preferences
import yuku.alkitab.base.connection.Connections
import yuku.alkitab.base.events.AppEvents
import yuku.alkitab.base.storage.Prefkey
import yuku.alkitab.base.widget.Localized
import yuku.alkitab.debug.R

@RunWith(RobolectricTestRunner::class)
@Config(application = yuku.afw.App::class, sdk = [34])
class VersionConfigUpdaterTest {
    @Before
    fun setUp() {
        Preferences.remove(Prefkey.version_config_last_update_check)
        Preferences.remove(Prefkey.version_config_current_modify_time)
        mockkStatic(Connections::class)
        every { Connections.downloadString(any()) } throws IOException("offline")
    }

    @After
    fun tearDown() {
        unmockkStatic(Connections::class)
        Preferences.remove(Prefkey.version_config_last_update_check)
        Preferences.remove(Prefkey.version_config_current_modify_time)
    }

    @Test
    fun `a recent automatic check skips network and manual refresh still reports failure`() {
        Preferences.setInt(Prefkey.version_config_last_update_check, (System.currentTimeMillis() / 1000 - 60).toInt())
        checkUpdates(true, false)
        verify(exactly = 1) { Connections.downloadString(match { "/versions/list_modify_time?" in it }) }
        assertEquals(Localized.string(R.string.version_config_updater_error_download_modify_time), ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun `automatic refresh finishes silently offline without starting an Android service`() {
        checkUpdates(true)
        verify(exactly = 1) { Connections.downloadString(any()) }
        assertNull(ShadowToast.getLatestToast())
        assertNull(shadowOf(RuntimeEnvironment.getApplication()).nextStartedService)
    }

    @Test
    fun `manual refresh reports an up to date catalog without downloading it again`() {
        Preferences.setInt(Prefkey.version_config_current_modify_time, 42)
        every { Connections.downloadString(any()) } returns """{"success":true,"modifyTime":42}"""
        checkUpdates(false)
        verify(exactly = 1) { Connections.downloadString(any()) }
        assertEquals(Localized.string(R.string.version_config_updater_no_newer_available), ShadowToast.getTextOfLatestToast())
    }

    private fun checkUpdates(vararg requests: Boolean) = runBlocking {
        val statuses = async(start = CoroutineStart.UNDISPATCHED) {
            AppEvents.versionListRefreshingStatus.take(requests.size * 2).toList()
        }
        requests.forEach { VersionConfigUpdater.checkUpdate(it) }
        assertEquals(requests.flatMap { listOf(true, false) }, withTimeout(10_000) { statuses.await() })
        shadowOf(Looper.getMainLooper()).idle()
    }
}
