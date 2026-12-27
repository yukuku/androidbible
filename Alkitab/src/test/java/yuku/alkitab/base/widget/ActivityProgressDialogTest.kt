package yuku.alkitab.base.widget

import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import kotlin.concurrent.thread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import yuku.alkitab.debug.R

@RunWith(RobolectricTestRunner::class)
@Config(application = yuku.afw.App::class, sdk = [34])
class ActivityProgressDialogTest {
    private val controller = Robolectric.buildActivity(AppCompatActivity::class.java).apply {
        get().setTheme(R.style.Theme_Alkitab)
        setup()
    }
    private val activity = controller.get()

    @Test
    fun `background completion dismisses before delivering a single result on main`() {
        val progress = ActivityProgressDialog(activity, "Loading")
        val dialog = ShadowDialog.getLatestDialog()
        assertTrue(dialog.isShowing)
        var calls = 0
        thread {
            repeat(2) {
                progress.complete {
                    assertSame(Looper.getMainLooper(), Looper.myLooper())
                    assertFalse(dialog.isShowing)
                    calls++
                }
            }
        }.join()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, calls)
    }

    @Test
    fun `destroying the owner dismisses immediately and drops a late result`() {
        val progress = ActivityProgressDialog(activity, "Loading")
        val dialog = ShadowDialog.getLatestDialog()
        controller.pause().stop().destroy()
        assertFalse(dialog.isShowing)
        progress.setMessage("Finished")
        thread { progress.complete { error("Result reached a destroyed activity") } }.join()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun `finishing the owner before completion suppresses result UI`() {
        val progress = ActivityProgressDialog(activity, "Loading")
        val dialog = ShadowDialog.getLatestDialog()
        activity.finish()
        progress.complete { error("Result reached a finishing activity") }
        assertFalse(dialog.isShowing)
    }
}
