package local.kwikpaste.sogou;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Process;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

final class ImageFiles {
    record Picture(Uri uri, String mime) {
        ClipDescription description() {
            return new ClipDescription("快贴图片", new String[]{mime});
        }
        ClipData clip() { return new ClipData(description(), new ClipData.Item(uri)); }
    }

    private final Context context;
    private final File dir;

    ImageFiles(Context context) {
        this.context = context;
        dir = new File(context.getCacheDir(), ImageRules.FOLDER);
    }

    void prune() { ImageRules.prune(dir, System.currentTimeMillis()); }

    private File stage(InputStream stream) throws IOException {
        try (InputStream in = stream) {
            if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("image storage");
            File file = File.createTempFile("copy-", ".part", dir);
            try (FileOutputStream out = new FileOutputStream(file)) {
                ImageRules.copy(in, out);
                return file;
            } catch (IOException | RuntimeException error) {
                file.delete();
                throw error;
            }
        }
    }

    private static BitmapFactory.Options bounds(File file) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), o);
        if (!("image/png".equals(o.outMimeType) || "image/jpeg".equals(o.outMimeType))
                || !ImageRules.validBounds(o.outWidth, o.outHeight)) throw new IOException("unsupported image");
        return o;
    }

    File outbound(Uri uri) throws IOException {
        // Never exercise the host's broad storage permissions for an untrusted clipboard URI.
        if (context.checkUriPermission(uri, Process.myPid(), Process.myUid(),
                Intent.FLAG_GRANT_READ_URI_PERMISSION) != PackageManager.PERMISSION_GRANTED) {
            throw new IOException("no clipboard grant");
        }
        File file = stage(context.getContentResolver().openInputStream(uri));
        try {
            bounds(file);
            return file;
        } catch (IOException | RuntimeException failure) {
            file.delete();
            throw failure;
        }
    }

    Picture incoming(File directory, String source) throws IOException {
        File tmp = stage(new FileInputStream(ImageRules.source(directory, source)));
        File target = null;
        boolean complete = false;
        try {
            BitmapFactory.Options o = bounds(tmp);
            o.inJustDecodeBounds = false;
            o.inSampleSize = 1;
            while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 192) o.inSampleSize *= 2;
            String mime = o.outMimeType;
            Bitmap preview = BitmapFactory.decodeFile(tmp.getPath(), o);
            if (preview == null) throw new IOException("invalid image");
            preview.recycle();
            target = new File(dir, UUID.randomUUID() + ("image/png".equals(mime) ? ".png" : ".jpg"));
            if (!tmp.renameTo(target)) throw new IOException("image cache");
            // Host FileProvider: non-exported, grantUriPermissions=true, cache-path cacheshare.
            Uri uri = new Uri.Builder().scheme("content").authority(context.getPackageName() + ".provider")
                    .appendPath("cacheshare").appendPath(ImageRules.FOLDER).appendPath(target.getName()).build();
            try (InputStream check = context.getContentResolver().openInputStream(uri)) {
                if (check == null || check.read() < 0) throw new IOException("image provider");
            }
            complete = true;
            prune();
            return new Picture(uri, mime);
        } finally {
            tmp.delete();
            if (!complete && target != null) target.delete();
        }
    }
}
