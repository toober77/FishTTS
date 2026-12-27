package com.toober77.fishtts;

/** 語音合成用戶端介面，之後要換模型或其他供應商時只要換實作。 */
public interface TtsClient {
    /** 同步合成，回傳音訊位元組；失敗時丟出帶有可讀訊息的 {@link TtsException}。 */
    byte[] synthesize(String apiKey, String text, String voiceId) throws TtsException;

    class TtsException extends Exception {
        public TtsException(String message) {
            super(message);
        }

        public TtsException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
