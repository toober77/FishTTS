package com.toober77.fishtts;

import android.app.Activity;
import android.content.Context;
import android.view.View;

/** play 版：不含任何更新功能。 */
public final class UpdateFeature {
    private UpdateFeature() {}

    public static UpdateController create(Context context) {
        return new NoOp();
    }

    public static void refreshSection(android.view.View section) {}

    public static void onActivityPaused(Activity activity) {}

    private static final class NoOp implements UpdateController {
        @Override public boolean isEnabled() { return false; }
        @Override public void setListener(Listener listener) {}
        @Override public void clearListener(Listener listener) {}
        @Override public void checkSilently() {}
        @Override public void checkManually() {}
        @Override public boolean hasUpdate() { return false; }
        @Override public void downloadOrInstall(Activity activity) {}
        @Override public void onResume(Activity activity) {}
        @Override public View createSettingsSection(Activity activity) { return null; }
    }
}
