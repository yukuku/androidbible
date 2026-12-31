package yuku.alkitab.songs

import android.app.Application
import android.os.Looper
import android.view.View
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import yuku.afw.storage.Preferences
import yuku.alkitab.base.App
import yuku.alkitab.base.services.AppServices
import yuku.alkitab.base.services.StorageProvider
import yuku.alkitab.base.storage.Prefkey
import yuku.alkitab.base.storage.SongDb
import yuku.alkitab.base.storage.SongDbHelper
import yuku.alkitab.debug.R

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class SongViewActivityTest {
    @Test
    fun `opening songs migrates a legacy book off the main thread`() {
        yuku.afw.App.context = RuntimeEnvironment.getApplication()
        Preferences.invalidate()
        Preferences.setBoolean(Prefkey.song_db_data_migration_v1_done, false)
        Preferences.setString(Prefkey.song_last_bookName, "QA")
        Preferences.setString(Prefkey.song_last_code, "1")
        SongDbHelper().use { helper ->
            helper.writableDatabase.execSQL("INSERT INTO SongBookInfo(name) VALUES ('QA')")
            helper.writableDatabase.execSQL("INSERT INTO SongInfo(bookName, code) VALUES ('QA', '1')")
        }

        val original = App.services
        val migrated = CompletableFuture<SongDb>()
        val storage = object : StorageProvider by original.storage {
            override val songDb: SongDb
                get() {
                    assertNotSame(Looper.getMainLooper().thread, Thread.currentThread())
                    return original.storage.songDb.also { migrated.complete(it) }
                }
        }
        App.services = AppServices(storage, original.versions, original.uiDimensions)

        try {
            Robolectric.buildActivity(SongViewActivity::class.java).use { controller ->
                val activity = controller.get()
                activity.setTheme(R.style.Theme_Alkitab)
                controller.create().start()

                assertFalse(activity.findViewById<View>(R.id.bChangeBook).isEnabled)
                val db = migrated.get(10, TimeUnit.SECONDS)
                assertTrue(Preferences.getBoolean(Prefkey.song_db_data_migration_v1_done, false))
                assertTrue(db.songExists("QA", "1"))
            }
        } finally {
            App.services = original
        }
    }
}
