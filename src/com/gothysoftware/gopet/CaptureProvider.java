package com.gothysoftware.gopet;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/** Le presta a la app de cámara un archivo propio donde guardar la foto o el video. */
public final class CaptureProvider extends ContentProvider {
    static File dir(Context c) {
        File d = new File(c.getCacheDir(), "capture");
        d.mkdirs();
        return d;
    }

    static Uri uri(File f) { return Uri.parse("content://com.gothysoftware.gopet.capture/" + f.getName()); }

    private File file(Uri uri) throws FileNotFoundException {
        String name = uri.getLastPathSegment();
        if (name == null || !name.matches("[A-Za-z0-9_-]+\\.(jpg|mp4)")) throw new FileNotFoundException();
        return new File(dir(getContext()), name);
    }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        return ParcelFileDescriptor.open(file(uri), ParcelFileDescriptor.parseMode(mode));
    }

    @Override public String getType(Uri uri) { return String.valueOf(uri).endsWith(".mp4") ? "video/mp4" : "image/jpeg"; }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String sort) {
        MatrixCursor c = new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
        try {
            c.addRow(new Object[]{file(uri).getName(), file(uri).length()});
        } catch (FileNotFoundException e) {
            // Nombre inválido: sin filas.
        }
        return c;
    }

    @Override public boolean onCreate() { return true; }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String selection, String[] args) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) { return 0; }
}
