package com.crtoverlay;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;
import java.io.File;

/** A "Pasta da Sabedoria": uma pasta na raiz da memória interna (/storage/emulated/0) onde ficam os livros. */
final class Wisdom {
    private Wisdom() { }

    static File dir() { return new File(Environment.getExternalStorageDirectory(), "Pasta da Sabedoria"); }

    /** O Android só deixa criar pasta na raiz da memória com a permissão "acesso a todos os arquivos". */
    static boolean allFiles(Context c) {
        if (Build.VERSION.SDK_INT >= 30) return Environment.isExternalStorageManager();
        return c.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    /** Cria a pasta se ainda não existe. Devolve true se criou agora. */
    static boolean ensure(Context c) {
        if (!allFiles(c)) return false;
        File f = dir();
        return !f.exists() && f.mkdirs();
    }

    /** Texto curto com o estado, para a mensagem de erro dizer POR QUE não deu (Android, permissão, pasta). */
    static String diagnose(Context c) {
        File d = dir();
        File probe = new File(d, ".teste");
        boolean write = false;
        try {
            write = d.exists() && (probe.mkdir() || probe.exists());
            if (probe.exists()) //noinspection ResultOfMethodCallIgnored
                probe.delete();
        } catch (RuntimeException ignored) { /* sem acesso */ }
        return "Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ") · permissão de arquivos: " + (allFiles(c) ? "sim" : "não")
                + " · pasta existe: " + (d.exists() ? "sim" : "não") + " · consigo escrever nela: " + (write ? "sim" : "não");
    }

    static void ask(Activity a) {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                a.startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + a.getPackageName())));
            } catch (RuntimeException e) {
                a.startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            }
        } else {
            a.requestPermissions(new String[]{android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 41);
        }
    }
}
