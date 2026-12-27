package com.toober77.fishtts;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 程序層級的合成控制器。合成在單一背景執行緒執行，不持有 Activity；
 * Activity 只註冊 listener，旋轉重建後重新註冊即可收到進行中工作的結果。
 * 若完成時沒有 Activity 在前景，結果會保留到下一次註冊時送出。
 */
public final class SynthesisManager {
    private static final String TAG = "SynthesisManager";

    public interface Listener {
        void onSynthesisStarted();
        void onSynthesisSuccess(Result result);
        void onSynthesisError(Result result);
    }

    /** 一次合成的結果。 */
    public static final class Result {
        public final String text;
        public final String voiceId;
        public final String voiceName;
        public final HistoryItem item;   // 成功時才有
        public final String error;       // 失敗時才有

        Result(String text, String voiceId, String voiceName, HistoryItem item, String error) {
            this.text = text;
            this.voiceId = voiceId;
            this.voiceName = voiceName;
            this.item = item;
            this.error = error;
        }

        public boolean success() {
            return item != null;
        }
    }

    private static SynthesisManager instance;

    public static synchronized SynthesisManager get(Context context) {
        if (instance == null) instance = new SynthesisManager(context.getApplicationContext());
        return instance;
    }

    private final Context app;
    private final SharedPreferences prefs;
    private final HistoryRepository history;
    private final TtsClient client = new FishAudioClient();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private Listener listener;
    private boolean running;
    private Result pendingResult;
    private Result lastResult;

    private SynthesisManager(Context app) {
        this.app = app;
        prefs = app.getSharedPreferences("fish_tts", Context.MODE_PRIVATE);
        history = new HistoryRepository(KeyValueStore.of(prefs), app.getFilesDir());
    }

    public HistoryRepository history() {
        return history;
    }

    public boolean isRunning() {
        return running;
    }

    /** 最近一次完成的結果（成功或失敗），供 Activity 重建後還原重播狀態。 */
    public Result lastResult() {
        return lastResult;
    }

    public void setListener(Listener l) {
        listener = l;
        if (pendingResult != null) {
            Result r = pendingResult;
            pendingResult = null;
            deliver(r);
        }
    }

    public void clearListener(Listener l) {
        if (listener == l) listener = null;
    }

    /** 開始合成。已有合成進行中時回傳 false。 */
    public boolean synthesize(String apiKey, String text, String voiceId, String voiceName) {
        if (running) return false;
        running = true;
        pendingResult = null;
        startService();
        if (listener != null) listener.onSynthesisStarted();
        executor.execute(() -> {
            Result result;
            try {
                byte[] audio = client.synthesize(apiKey, text, voiceId);
                HistoryItem item = history.save(audio, text, voiceName);
                result = new Result(text, voiceId, voiceName, item, null);
            } catch (Exception e) {
                Log.w(TAG, "合成失敗", e);
                String msg = e.getMessage();
                result = new Result(text, voiceId, voiceName, null,
                        msg == null || msg.isEmpty() ? e.getClass().getSimpleName() : msg);
            }
            final Result r = result;
            main.post(() -> finish(r));
        });
        return true;
    }

    private void finish(Result r) {
        running = false;
        lastResult = r;
        stopService();
        if (listener != null) deliver(r);
        else pendingResult = r;
    }

    private void deliver(Result r) {
        if (listener == null) {
            pendingResult = r;
            return;
        }
        if (r.success()) listener.onSynthesisSuccess(r);
        else listener.onSynthesisError(r);
    }

    private void startService() {
        try {
            app.startForegroundService(new Intent(app, SynthService.class));
        } catch (Exception e) {
            // 例如背景啟動限制；合成仍會繼續
            Log.w(TAG, "無法啟動前景服務", e);
        }
    }

    private void stopService() {
        try {
            app.stopService(new Intent(app, SynthService.class));
        } catch (Exception e) {
            Log.w(TAG, "無法停止前景服務", e);
        }
    }
}
