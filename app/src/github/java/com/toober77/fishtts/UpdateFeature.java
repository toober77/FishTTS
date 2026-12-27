package com.toober77.fishtts;

import android.app.Activity;
import android.content.Context;
import android.view.View;

/** github 版：GitHub Releases 更新功能。 */
public final class UpdateFeature {
    private static GithubUpdateController instance;

    private UpdateFeature() {}

    public static synchronized UpdateController create(Context context) {
        if (instance == null) instance = new GithubUpdateController(context);
        return instance;
    }

    /** 重新整理設定頁的更新區塊。 */
    public static void refreshSection(View section) {
        GithubUpdateController.refreshSection(section);
    }

    /** Activity 進入背景時呼叫，避免下載完成後在背景自動開啟安裝畫面。 */
    public static void onActivityPaused(Activity activity) {
        if (instance != null) instance.onActivityPaused(activity);
    }
}
