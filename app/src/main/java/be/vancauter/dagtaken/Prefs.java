package be.vancauter.dagtaken;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

/** Instellingen van de app: welke vault-map, welke daily-notes-map, welk datumformaat. */
final class Prefs {
    static final String DEFAULT_FOLDER = "Daily note";
    static final String DEFAULT_FORMAT = "YYYY-MM-DD";
    static final String DEFAULT_MEMOS = "Voice memos.md";

    private final SharedPreferences sp;

    Prefs(Context c) {
        sp = c.getApplicationContext().getSharedPreferences("dagtaken", Context.MODE_PRIVATE);
    }

    Uri treeUri() {
        String s = sp.getString("tree", null);
        return s == null ? null : Uri.parse(s);
    }

    String folder() {
        return sp.getString("folder", DEFAULT_FOLDER);
    }

    String dateFormat() {
        return sp.getString("format", DEFAULT_FORMAT);
    }

    /** Notitie (binnen de vault) waar ingesproken voice memos in terechtkomen. */
    String memos() {
        return sp.getString("memos", DEFAULT_MEMOS);
    }

    String vaultName() {
        return sp.getString("vault", "");
    }

    boolean showDone() {
        return sp.getBoolean("showDone", true);
    }

    static final int THEME_AUTO = 0;
    static final int THEME_LIGHT = 1;
    static final int THEME_DARK = 2;

    int theme() {
        return sp.getInt("theme", THEME_AUTO);
    }

    void saveTheme(int theme) {
        sp.edit().putInt("theme", theme).apply();
    }

    String lastChange() {
        return sp.getString("lastChange", "");
    }

    void saveLastChange(String s) {
        sp.edit().putString("lastChange", s).apply();
    }

    void save(Uri tree, String folder, String format, String vault, String memos, boolean showDone) {
        SharedPreferences.Editor e = sp.edit();
        if (tree != null) e.putString("tree", tree.toString());
        e.putString("folder", folder);
        e.putString("format", format);
        e.putString("vault", vault);
        e.putString("memos", memos.isEmpty() ? DEFAULT_MEMOS : memos);
        e.putBoolean("showDone", showDone);
        e.apply();
    }
}
