package be.vancauter.dagtaken;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

/** Instellingen van de app: welke vault-map, welke daily-notes-map, welk datumformaat. */
final class Prefs {
    static final String DEFAULT_FOLDER = "Daily note";
    static final String DEFAULT_FORMAT = "YYYY-MM-DD";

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

    String vaultName() {
        return sp.getString("vault", "");
    }

    boolean showDone() {
        return sp.getBoolean("showDone", true);
    }

    void save(Uri tree, String folder, String format, String vault, boolean showDone) {
        SharedPreferences.Editor e = sp.edit();
        if (tree != null) e.putString("tree", tree.toString());
        e.putString("folder", folder);
        e.putString("format", format);
        e.putString("vault", vault);
        e.putBoolean("showDone", showDone);
        e.apply();
    }
}
