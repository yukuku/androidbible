package yuku.alkitab.base.widget

import androidx.activity.ComponentActivity
import androidx.annotation.MainThread
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.android.material.dialog.MaterialAlertDialogBuilder

internal class ActivityProgressDialog @MainThread constructor(
    private val activity: ComponentActivity,
    message: CharSequence,
) : DefaultLifecycleObserver {
    private var dialog: AlertDialog? = MaterialAlertDialogBuilder(activity)
        .setMessage(message)
        .setCancelable(false)
        .show()

    init {
        activity.lifecycle.addObserver(this)
    }

    @MainThread
    fun setMessage(message: CharSequence) {
        dialog?.setMessage(message)
    }

    fun complete(onResult: Runnable) {
        activity.runOnUiThread {
            if (dialog == null) return@runOnUiThread
            dismiss()
            if (!activity.isFinishing && !activity.isDestroyed) onResult.run()
        }
    }

    override fun onDestroy(owner: LifecycleOwner) = dismiss()

    private fun dismiss() {
        activity.lifecycle.removeObserver(this)
        dialog?.dismiss()
        dialog = null
    }
}
