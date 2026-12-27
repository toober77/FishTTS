package com.toober77.fishtts;

import android.app.Activity;
import android.view.View;

/**
 * App 內更新功能的共同介面。
 * github 版（src/github）提供 GitHub Releases 檢查／下載／安裝；
 * play 版（src/play）是不做任何事的空實作，不含更新程式、UI 與權限。
 */
public interface UpdateController {
    interface Listener {
        /** 更新狀態改變（檢查完成、下載進度、下載完成等），在主執行緒呼叫。 */
        void onUpdateStateChanged();
    }

    /** 這個版本是否包含更新功能。play 版回傳 false。 */
    boolean isEnabled();

    void setListener(Listener listener);

    void clearListener(Listener listener);

    /** 背景靜默檢查（每天最多一次），失敗不提示。 */
    void checkSilently();

    /** 使用者主動按「檢查更新」，不受每日限制，結果會顯示在設定頁。 */
    void checkManually();

    /** 是否有比目前版本新的版本。 */
    boolean hasUpdate();

    /** 下載新版 APK；已下載完成時直接進入安裝流程。 */
    void downloadOrInstall(Activity activity);

    /** 從「允許安裝未知應用程式」設定頁回來後，若已允許且 APK 已下載，繼續安裝。 */
    void onResume(Activity activity);

    /** 建立設定頁的「應用程式更新」區塊；play 版回傳 null。 */
    View createSettingsSection(Activity activity);
}
