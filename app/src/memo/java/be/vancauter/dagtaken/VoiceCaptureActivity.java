package be.vancauter.dagtaken;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.text.InputType;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.Toast;

import java.util.ArrayList;

/**
 * Onzichtbaar scherm achter de microfoonknop: start de spraakherkenning van Google,
 * zet het resultaat als "- ..." onderaan de voice-memos-notitie en sluit meteen weer.
 * Lukt spreken niet, dan verschijnt een klein tekstvak om het in te typen.
 */
public class VoiceCaptureActivity extends Activity {
    private static final int REQ_SPEECH = 1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) return; // na draaien van het scherm loopt de herkenning al

        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "nl-BE");
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, "Wat moet je onthouden?");
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        try {
            startActivityForResult(i, REQ_SPEECH);
        } catch (ActivityNotFoundException e) {
            askToType();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_SPEECH) return;
        if (resultCode == RESULT_OK && data != null) {
            ArrayList<String> results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (results != null && !results.isEmpty()) {
                save(results.get(0));
                return;
            }
        }
        if (resultCode == RESULT_CANCELED) {
            finish(); // zelf geannuleerd: gewoon stoppen
        } else {
            askToType(); // herkenning mislukt: intypen kan nog
        }
    }

    private void askToType() {
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setHint("Memo");
        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Toevoegen aan voice memos")
                .setView(input)
                .setPositiveButton("Toevoegen", (d, w) -> save(input.getText().toString()))
                .setNegativeButton("Annuleren", (d, w) -> finish())
                .setOnCancelListener(d -> finish())
                .create();
        dlg.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        dlg.show();
    }

    private void save(String raw) {
        final String text = raw == null ? "" : raw.trim();
        if (text.isEmpty()) {
            finish();
            return;
        }
        final Context app = getApplicationContext();
        Background.run(() -> {
            String msg;
            try {
                String path = NoteRepository.appendToMemos(app, text);
                msg = "✓ In " + path + ": " + text;
            } catch (NoteRepository.NotConfiguredException e) {
                msg = "Kies eerst je vault in de app Dagtaken";
            } catch (Exception e) {
                msg = "Kon niet opslaan: " + e.getMessage();
            }
            final String m = msg;
            runOnUiThread(() -> {
                Toast.makeText(app, m, Toast.LENGTH_LONG).show();
                finish();
            });
        });
    }
}
