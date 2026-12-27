package yuku.alkitab.base.config;

import android.net.Uri;
import android.widget.Toast;
import androidx.annotation.Keep;
import com.google.gson.JsonSyntaxException;
import java.io.IOException;
import java.util.Date;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import yuku.afw.storage.Preferences;
import yuku.alkitab.base.App;
import yuku.alkitab.base.connection.Connections;
import yuku.alkitab.base.events.AppEvents;
import yuku.alkitab.base.storage.Prefkey;
import yuku.alkitab.base.util.AppLog;
import yuku.alkitab.base.util.Foreground;
import yuku.alkitab.base.widget.Localized;
import yuku.alkitab.debug.BuildConfig;
import yuku.alkitab.debug.R;

public final class VersionConfigUpdater {
	private static final String TAG = VersionConfigUpdater.class.getSimpleName();
	private static final Executor updates = Executors.newSingleThreadExecutor();

	private VersionConfigUpdater() {
	}

	public static void checkUpdate(final boolean isAuto) {
		updates.execute(() -> {
			AppEvents.emitVersionListRefreshingStatus(true);
			try {
				handleCheckUpdate(isAuto);
			} finally {
				AppEvents.emitVersionListRefreshingStatus(false);
			}
		});
	}

	private static void toast(final CharSequence message) {
		Foreground.run(() -> Toast.makeText(App.context, message, Toast.LENGTH_SHORT).show());
	}

	@Keep
	static class ModifyTimeJson {
		public boolean success;
		public String message;
		public int modifyTime;
		public String downloadUrl;
	}

	private static void handleCheckUpdate(final boolean isAuto) {
		final int lastUpdateCheck = Preferences.getInt(Prefkey.version_config_last_update_check, 0);
		final int now = (int) (System.currentTimeMillis() / 1000L);

		if (isAuto && lastUpdateCheck != 0 && now > lastUpdateCheck && now - lastUpdateCheck < 7 * 86400) {
			AppLog.d(TAG, "Auto update: no need to check for updates. Last update check: " + new Date(lastUpdateCheck * 1000L) + " now: " + new Date(now * 1000L));
			return;
		}

		final String modifyTimeBody;

		try {
			AppLog.d(TAG, "Downloading list modify time");
			modifyTimeBody = Connections.downloadString(BuildConfig.SERVER_HOST + "/versions/list_modify_time?packageName=" + Uri.encode(App.context.getPackageName()) + "&versionCode=" + Uri.encode(String.valueOf(App.getVersionCode())));
		} catch (IOException e) {
			AppLog.e(TAG, "failed to download modify time", e);

			if (!isAuto) {
				toast(Localized.string(R.string.version_config_updater_error_download_modify_time));
			}

			return;
		}

		final ModifyTimeJson modifyTimeObj;
		try {
			modifyTimeObj = App.getDefaultGson().fromJson(modifyTimeBody, ModifyTimeJson.class);
		} catch (JsonSyntaxException e) {
			AppLog.e(TAG, "failed to parse modify time file", e);

			if (!isAuto) {
				toast(Localized.string(R.string.version_config_updater_error_modify_time_cannot_parse));
			}
			return;
		}

		if (!modifyTimeObj.success) {
			if (!isAuto) {
				toast(Localized.string(R.string.version_config_updater_error_modify_time_failed, modifyTimeObj.message));
			}
			return;
		}

		final int localModifyTime = Preferences.getInt(Prefkey.version_config_current_modify_time, 0);
		if (localModifyTime != 0 && localModifyTime >= modifyTimeObj.modifyTime) {
			AppLog.d(TAG, "Update: no newer version available. Server modify time: " + new Date(modifyTimeObj.modifyTime * 1000L) + " Local modify time: " + new Date(localModifyTime * 1000L));
			if (!isAuto) {
				toast(Localized.string(R.string.version_config_updater_no_newer_available));
			}
			return;
		}

		final String versionConfigBody;
		try {
			AppLog.d(TAG, "Downloading version list");
			versionConfigBody = Connections.downloadString(modifyTimeObj.downloadUrl);
		} catch (IOException e) {
			AppLog.e(TAG, "failed to download version list", e);

			if (!isAuto) {
				toast(Localized.string(R.string.version_config_updater_error_download_list));
			}

			return;
		}

		if (!VersionConfig.isValid(versionConfigBody)) {
			if (!isAuto) {
				toast(Localized.string(R.string.version_config_updater_error_parsing_list));
			}

			return;
		}

		final boolean updateSuccess = VersionConfig.useLatest(versionConfigBody, modifyTimeObj.modifyTime);
		if (!updateSuccess) {
			if (!isAuto) {
				toast(Localized.string(R.string.version_config_cannot_write_updated_list));
			}
			return;
		}

		if (!isAuto) {
			toast(Localized.string(R.string.version_config_updater_updated));
		}

		Preferences.setInt(Prefkey.version_config_last_update_check, now);
		AppEvents.emitVersionListReload();
	}
}
