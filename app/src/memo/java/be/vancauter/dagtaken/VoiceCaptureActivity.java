package be.vancauter.dagtaken;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.text.InputType;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;

/**
 * Klein spraakvenster achter de microfoonknop. Luistert zelf (spraakherkenning van Android),
 * mag ook over het vergrendelscherm verschijnen, en zet het resultaat als "- ..." onderaan
 * de voice-memos-notitie. Lukt dat niet, dan valt het terug op het Google-spraakvenster of op typen.
 */
public class VoiceCaptureActivity extends Activity implements RecognitionListener {
    private static final int REQ_GOOGLE = 1;
    private static final int REQ_MIC = 2;

    private SpeechRecognizer recognizer;
    private ImageView mic;
    private TextView status;
    private TextView heard;

    private boolean listening;
    private boolean done;
    private boolean waitingForOther; // toestemmingsvraag of Google-venster staat open

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.voice_capture);
        mic = findViewById(R.id.vc_mic);
        status = findViewById(R.id.vc_status);
        heard = findViewById(R.id.vc_heard);

        findViewById(R.id.vc_root).setOnClickListener(v -> cancel());
        findViewById(R.id.vc_card).setOnClickListener(v -> { /* tik op de kaart sluit niet */ });
        findViewById(R.id.vc_cancel).setOnClickListener(v -> cancel());
        findViewById(R.id.vc_type).setOnClickListener(v -> askToType());
        mic.setOnClickListener(v -> {
            if (!listening && !done) startListening();
        });

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            useGoogleDialog();
        } else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            waitingForOther = true;
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
        } else {
            startListening();
        }
    }

    // ---------- Zelf luisteren ----------

    private void startListening() {
        if (recognizer == null) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(this);
        }
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "nl-BE");
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName());
        heard.setText("");
        status.setText("Even geduld...");
        listening = true;
        recognizer.startListening(i);
    }

    @Override
    public void onReadyForSpeech(Bundle params) {
        status.setText("Spreek maar...");
    }

    @Override
    public void onBeginningOfSpeech() {}

    @Override
    public void onRmsChanged(float rmsdB) {
        // Knop "ademt" mee met je stem, zodat je ziet dat er geluisterd wordt.
        float s = 1f + Math.max(0f, Math.min(rmsdB, 10f)) / 25f;
        mic.setScaleX(s);
        mic.setScaleY(s);
    }

    @Override
    public void onBufferReceived(byte[] buffer) {}

    @Override
    public void onEndOfSpeech() {
        status.setText("Even verwerken...");
        resetMic();
    }

    @Override
    public void onPartialResults(Bundle partial) {
        String t = first(partial);
        if (t != null && !t.isEmpty()) heard.setText(t);
    }

    @Override
    public void onResults(Bundle results) {
        listening = false;
        resetMic();
        String t = first(results);
        if (t == null || t.trim().isEmpty()) {
            onError(SpeechRecognizer.ERROR_NO_MATCH);
            return;
        }
        save(t);
    }

    @Override
    public void onError(int error) {
        listening = false;
        resetMic();
        if (done) return;
        switch (error) {
            case SpeechRecognizer.ERROR_NO_MATCH:
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                status.setText("Niets verstaan. Tik op de microfoon om opnieuw te proberen.");
                break;
            case SpeechRecognizer.ERROR_NETWORK:
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
            case SpeechRecognizer.ERROR_SERVER:
                status.setText("Geen verbinding. Tik op de microfoon om opnieuw te proberen, of typ het.");
                break;
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                useGoogleDialog();
                break;
            default:
                status.setText("Er ging iets mis (" + error + "). Tik op de microfoon om opnieuw te proberen.");
        }
    }

    @Override
    public void onEvent(int eventType, Bundle params) {}

    private static String first(Bundle b) {
        if (b == null) return null;
        ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        return (r == null || r.isEmpty()) ? null : r.get(0);
    }

    private void resetMic() {
        mic.setScaleX(1f);
        mic.setScaleY(1f);
    }

    // ---------- Toestemming en terugvalopties ----------

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode != REQ_MIC) return;
        waitingForOther = false;
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startListening();
        } else {
            useGoogleDialog();
        }
    }

    /** Terugval: het Google-spraakvenster (werkt niet op het vergrendelscherm). */
    private void useGoogleDialog() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "nl-BE");
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, "Wat moet je onthouden?");
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        try {
            waitingForOther = true;
            startActivityForResult(i, REQ_GOOGLE);
        } catch (ActivityNotFoundException e) {
            waitingForOther = false;
            askToType();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_GOOGLE) return;
        waitingForOther = false;
        if (resultCode == RESULT_OK && data != null) {
            ArrayList<String> results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (results != null && !results.isEmpty()) {
                save(results.get(0));
                return;
            }
        }
        if (resultCode == RESULT_CANCELED) {
            finish();
        } else {
            status.setText("Niets verstaan. Typ het of probeer opnieuw.");
        }
    }

    private void askToType() {
        if (recognizer != null && listening) recognizer.cancel();
        listening = false;
        resetMic();
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setHint("Memo");
        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Toevoegen aan voice memos")
                .setView(input)
                .setPositiveButton("Toevoegen", (d, w) -> save(input.getText().toString()))
                .setNegativeButton("Annuleren", (d, w) -> { })
                .create();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
        dlg.show();
    }

    // ---------- Opslaan en afsluiten ----------

    private void save(String raw) {
        final String text = raw == null ? "" : raw.trim();
        if (text.isEmpty()) return;
        done = true;
        if (recognizer != null) recognizer.cancel();
        heard.setText(text);
        status.setText("Opslaan...");
        final Context app = getApplicationContext();
        Background.run(() -> {
            String msg;
            boolean ok = false;
            try {
                String path = NoteRepository.appendToMemos(app, text);
                msg = "✓ Opgeslagen in " + path;
                ok = true;
            } catch (NoteRepository.NotConfiguredException e) {
                msg = "Open eerst Dagtaken Memo en kies je vault.";
            } catch (Exception e) {
                msg = "Kon niet opslaan: " + e.getMessage();
            }
            final String m = msg;
            final boolean success = ok;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                status.setText(m);
                mic.postDelayed(() -> finish(), success ? 1200 : 4000);
            });
        });
    }

    private void cancel() {
        if (recognizer != null) recognizer.cancel();
        finish();
    }

    @Override
    protected void onStop() {
        super.onStop();
        // Weggeklikt of scherm uit: stoppen met luisteren en sluiten.
        if (!waitingForOther && !isChangingConfigurations() && !done) cancel();
    }

    @Override
    protected void onDestroy() {
        if (recognizer != null) {
            recognizer.destroy();
            recognizer = null;
        }
        super.onDestroy();
    }
}
