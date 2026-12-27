package com.toober77.fishtts;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.util.Log;

import java.io.File;

/**
 * 播放管理：prepareAsync、音訊焦點、播放／暫停／繼續／停止，並在完成、錯誤、停止時釋放 MediaPlayer。
 * 所有方法都在主執行緒呼叫。
 */
public class AudioPlayerManager {
    private static final String TAG = "AudioPlayer";

    public enum State { IDLE, PREPARING, PLAYING, PAUSED }

    public interface Listener {
        /** 播放狀態改變（含開始、暫停、完成、停止）。 */
        void onPlaybackStateChanged();
        /** 播放失敗。 */
        void onPlaybackError(String message);
    }

    private final AudioManager audioManager;
    private final AudioAttributes attributes = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build();
    private final AudioFocusRequest focusRequest;
    private MediaPlayer player;
    private String currentPath;
    private State state = State.IDLE;
    private boolean pausedByFocusLoss;
    private Listener listener;

    private final AudioManager.OnAudioFocusChangeListener focusListener = change -> {
        switch (change) {
            case AudioManager.AUDIOFOCUS_LOSS:
                stop();
                break;
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT:
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK:
                if (state == State.PLAYING) {
                    pauseInternal();
                    pausedByFocusLoss = true;
                }
                break;
            case AudioManager.AUDIOFOCUS_GAIN:
                if (pausedByFocusLoss && state == State.PAUSED) {
                    pausedByFocusLoss = false;
                    resume();
                }
                break;
            default:
        }
    };

    public AudioPlayerManager(Context context) {
        audioManager = context.getApplicationContext().getSystemService(AudioManager.class);
        focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attributes)
                .setOnAudioFocusChangeListener(focusListener)
                .build();
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public State state() {
        return state;
    }

    public String currentPath() {
        return currentPath;
    }

    public boolean isPlaying(File f) {
        return state == State.PLAYING && f.getAbsolutePath().equals(currentPath);
    }

    public boolean isActive(File f) {
        return state != State.IDLE && f.getAbsolutePath().equals(currentPath);
    }

    /** 播放檔案；若是同一個檔案且暫停中則繼續播放，播放中則暫停。 */
    public void toggle(File f) {
        if (isActive(f)) {
            if (state == State.PLAYING) pause();
            else if (state == State.PAUSED) resume();
            return;
        }
        play(f);
    }

    public void play(File f) {
        stop();
        if (!f.exists()) {
            notifyError("找不到音檔");
            return;
        }
        if (!requestFocus()) {
            notifyError("無法取得音訊播放權");
            return;
        }
        MediaPlayer mp = new MediaPlayer();
        player = mp;
        currentPath = f.getAbsolutePath();
        state = State.PREPARING;
        try {
            mp.setAudioAttributes(attributes);
            mp.setDataSource(f.getAbsolutePath());
            mp.setOnPreparedListener(p -> {
                if (p != player) return;
                p.start();
                state = State.PLAYING;
                notifyChanged();
            });
            mp.setOnCompletionListener(p -> {
                if (p != player) return;
                stop();
            });
            mp.setOnErrorListener((p, what, extra) -> {
                if (p == player) {
                    stop();
                    notifyError("播放失敗（" + what + "/" + extra + "）");
                }
                return true;
            });
            mp.prepareAsync();
        } catch (Exception e) {
            Log.w(TAG, "播放失敗", e);
            stop();
            notifyError("播放失敗：" + e.getMessage());
            return;
        }
        notifyChanged();
    }

    public void pause() {
        pausedByFocusLoss = false;
        pauseInternal();
    }

    private void pauseInternal() {
        if (player != null && state == State.PLAYING) {
            try {
                player.pause();
                state = State.PAUSED;
                notifyChanged();
            } catch (IllegalStateException e) {
                Log.w(TAG, "暫停失敗", e);
            }
        }
    }

    public void resume() {
        if (player != null && state == State.PAUSED) {
            if (!requestFocus()) {
                notifyError("無法取得音訊播放權");
                return;
            }
            try {
                player.start();
                state = State.PLAYING;
                notifyChanged();
            } catch (IllegalStateException e) {
                Log.w(TAG, "繼續播放失敗", e);
            }
        }
    }

    /** 停止並釋放播放器。 */
    public void stop() {
        MediaPlayer mp = player;
        player = null;
        boolean wasActive = state != State.IDLE;
        state = State.IDLE;
        currentPath = null;
        pausedByFocusLoss = false;
        if (mp != null) {
            try {
                mp.reset();
            } catch (Exception e) {
                Log.w(TAG, "reset 失敗", e);
            }
            mp.release();
        }
        abandonFocus();
        if (wasActive) notifyChanged();
    }

    public void release() {
        listener = null;
        stop();
    }

    private boolean requestFocus() {
        if (audioManager == null) return true;
        return audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    private void abandonFocus() {
        if (audioManager != null) audioManager.abandonAudioFocusRequest(focusRequest);
    }

    private void notifyChanged() {
        if (listener != null) listener.onPlaybackStateChanged();
    }

    private void notifyError(String msg) {
        if (listener != null) listener.onPlaybackError(msg);
    }
}
