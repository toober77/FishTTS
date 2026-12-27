package com.toober77.fishtts;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.core.content.FileProvider;

import java.io.File;

/** 用 FileProvider 分享內部音檔，不會另外複製到「下載」資料夾。 */
public final class AudioSharer {
    private AudioSharer() {}

    public static void share(Context context, File file) {
        if (!file.exists()) {
            throw new IllegalArgumentException("找不到音檔");
        }
        Uri uri = FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", file);
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("audio/mpeg");
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        context.startActivity(Intent.createChooser(intent, "分享音檔"));
    }
}
