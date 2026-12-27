package yuku.alkitab.base

import android.app.NotificationManager
import android.content.Intent
import android.os.Looper
import android.os.UserManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = yuku.afw.App::class, sdk = [34])
class AppUnlockTest {
    private val app = RuntimeEnvironment.getApplication()
    private val users = shadowOf(requireNotNull(app.getSystemService(UserManager::class.java)))

    @Test
    fun `startup runs immediately for an unlocked user`() {
        users.setUserUnlocked(true)
        var calls = 0
        App.runWhenUnlocked(app) { calls++ }
        assertEquals(1, calls)
    }

    @Test
    fun `an early provider call leaves initialization available after unlock`() {
        users.setUserUnlocked(false)
        val notifications = requireNotNull(app.getSystemService(NotificationManager::class.java))
        App.staticInit()
        assertNull(notifications.getNotificationChannel("audio_bible"))

        var calls = 0
        App.runWhenUnlocked(app) {
            calls++
            App.staticInit()
        }
        assertEquals(0, calls)
        users.setUserUnlocked(true)
        repeat(2) {
            app.sendBroadcast(Intent(Intent.ACTION_USER_UNLOCKED))
            shadowOf(Looper.getMainLooper()).idle()
        }
        assertEquals(1, calls)
        assertNotNull(notifications.getNotificationChannel("audio_bible"))
    }
}
