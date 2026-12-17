package be.vancauter.dagtaken;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.content.UriPermission;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.TextView;

/** Instellingenscherm: vault-map kiezen, map en datumformaat van de daily notes, testen. */
public class MainActivity extends Activity {
    private static final int REQ_TREE = 1;

    private int widgetId = AppWidgetManager.INVALID_APPWIDGET_ID;
    private Uri tree;
    private String autoVaultName = "";

    private TextView vaultLabel;
    private TextView status;
    private EditText folder;
    private EditText format;
    private EditText vault;
    private EditText memos;
    private CheckBox showDone;
    private RadioGroup theme;
    private TextView lastChange;
    private TextView batteryStatus;
    private Button battery;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        Bundle extras = getIntent().getExtras();
        if (extras != null) {
            widgetId = extras.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        }

        vaultLabel = findViewById(R.id.vault_label);
        status = findViewById(R.id.status);
        folder = findViewById(R.id.folder);
        format = findViewById(R.id.format);
        vault = findViewById(R.id.vault);
        memos = findViewById(R.id.memos);
        showDone = findViewById(R.id.show_done);
        Button pick = findViewById(R.id.pick);
        Button save = findViewById(R.id.save);

        Prefs p = new Prefs(this);
        tree = p.treeUri();
        folder.setText(p.folder());
        format.setText(p.dateFormat());
        vault.setText(p.vaultName());
        memos.setText(p.memos());
        if (!BuildConfig.MEMO) {
            memos.setVisibility(View.GONE);
            findViewById(R.id.memos_label).setVisibility(View.GONE);
        } else if (checkSelfPermission("android.permission.RECORD_AUDIO") != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            // Meteen vragen, zodat het later ook op het vergrendelscherm meteen werkt.
            requestPermissions(new String[]{"android.permission.RECORD_AUDIO"}, 7);
        }
        showDone.setChecked(p.showDone());
        theme = findViewById(R.id.theme);
        int t = p.theme();
        theme.check(t == Prefs.THEME_DARK ? R.id.theme_dark : t == Prefs.THEME_LIGHT ? R.id.theme_light : R.id.theme_auto);
        lastChange = findViewById(R.id.last_change);
        batteryStatus = findViewById(R.id.battery_status);
        battery = findViewById(R.id.battery);
        battery.setOnClickListener(v -> {
            try {
                Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Exception e) {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
            }
        });
        showVaultLabel();

        pick.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(i, REQ_TREE);
        });

        save.setOnClickListener(v -> saveAndTest());
    }

    @Override
    protected void onResume() {
        super.onResume();
        String lc = new Prefs(this).lastChange();
        lastChange.setText(lc.isEmpty() ? "Laatste wijziging opgepikt: nog geen"
                : "Laatste wijziging opgepikt: " + lc);

        PowerManager pm = getSystemService(PowerManager.class);
        boolean free = pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        batteryStatus.setText(free
                ? "\u2713 De widget mag op de achtergrond bijwerken."
                : "De widget mag nu niet vaak genoeg bijwerken op de achtergrond. Tik hieronder en kies Toestaan.");
        battery.setVisibility(free ? View.GONE : View.VISIBLE);
        if (free) Scheduler.ensure(this);
    }

    private void showVaultLabel() {
        if (tree == null) {
            vaultLabel.setText("Nog geen map gekozen");
            return;
        }
        final Uri t = tree;
        Background.run(() -> {
            String name = NoteRepository.displayName(getApplicationContext(), t);
            runOnUiThread(() -> vaultLabel.setText(name.isEmpty() ? t.getLastPathSegment() : "Gekozen map: " + name));
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_TREE || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri u = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(u,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        } catch (SecurityException e) {
            status.setText("Kon geen blijvende toegang krijgen tot die map. Probeer een andere map.");
            return;
        }
        tree = u;
        final Uri t = u;
        Background.run(() -> {
            String name = NoteRepository.displayName(getApplicationContext(), t);
            runOnUiThread(() -> {
                vaultLabel.setText("Gekozen map: " + name);
                String cur = vault.getText().toString().trim();
                if (cur.isEmpty() || cur.equals(autoVaultName)) {
                    vault.setText(name);
                    autoVaultName = name;
                }
            });
        });
    }

    private void saveAndTest() {
        new Prefs(this).save(tree,
                folder.getText().toString().trim(),
                format.getText().toString().trim(),
                vault.getText().toString().trim(),
                memos.getText().toString().trim(),
                showDone.isChecked());
        int checked = theme.getCheckedRadioButtonId();
        new Prefs(this).saveTheme(checked == R.id.theme_dark ? Prefs.THEME_DARK
                : checked == R.id.theme_light ? Prefs.THEME_LIGHT : Prefs.THEME_AUTO);

        // Oude, niet meer gebruikte maptoegang vrijgeven
        for (UriPermission up : getContentResolver().getPersistedUriPermissions()) {
            if (tree != null && !up.getUri().equals(tree)) {
                try {
                    getContentResolver().releasePersistableUriPermission(up.getUri(),
                            Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                } catch (SecurityException ignored) {
                }
            }
        }

        status.setText("Bezig met testen...");
        Background.run(() -> {
            NoteRepository.Snapshot s = NoteRepository.load(getApplicationContext());
            WidgetUpdater.updateAll(getApplicationContext());
            String msg;
            switch (s.status) {
                case NOT_CONFIGURED:
                    msg = "Kies eerst de map van je vault.";
                    break;
                case NO_ACCESS:
                    msg = "Geen toegang meer tot de map. Kies ze opnieuw.";
                    break;
                case NO_NOTE:
                    msg = "Opgeslagen. De vault is gevonden, maar er is nog geen note \"" + s.relPath
                            + "\". Maak de daily note van vandaag aan in Obsidian, of controleer de map en het datumformaat.";
                    break;
                case ERROR:
                    msg = "Fout bij het lezen: " + s.error;
                    break;
                default:
                    msg = "✓ Gevonden: " + s.relPath + " - " + s.tasks.size()
                            + (s.tasks.size() == 1 ? " taak." : " taken.")
                            + "\nDe widget is bijgewerkt.";
            }
            final String m = msg;
            final boolean ok = s.status == NoteRepository.Status.OK || s.status == NoteRepository.Status.NO_NOTE;
            runOnUiThread(() -> {
                status.setText(m);
                if (ok && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    Intent result = new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
                    setResult(RESULT_OK, result);
                    finish();
                }
            });
        });
    }
}
