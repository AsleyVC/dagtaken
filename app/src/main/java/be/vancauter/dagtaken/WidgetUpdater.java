package be.vancauter.dagtaken;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.StrikethroughSpan;
import android.util.Log;
import android.widget.RemoteViews;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Bouwt de widget opnieuw op uit de daily note van vandaag. */
final class WidgetUpdater {
    private static final String TAG = "Dagtaken";
    private static final Locale NL = Locale.forLanguageTag("nl-BE");

    private WidgetUpdater() {}

    private static volatile String lastSignature = null;

    /** Altijd opnieuw tekenen (vernieuwknop, afvinken, instellingen gewijzigd). */
    static void updateAll(Context ctx) {
        updateAll(ctx, null);
    }

    /**
     * @param source null = altijd opnieuw tekenen; anders alleen als de note veranderd is,
     *               en dan wordt bewaard hoe de wijziging binnenkwam.
     */
    static void updateAll(Context ctx, String source) {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, TaskWidgetProvider.class));
            Scheduler.ensure(ctx);
            if (ids == null || ids.length == 0) return;
            NoteRepository.Snapshot snap = NoteRepository.load(ctx);
            String sig = snap.status + "|" + snap.relPath + "|" + snap.hash;
            if (source != null) {
                if (sig.equals(lastSignature)) return; // niets veranderd
                if (lastSignature != null) {
                    String time = java.time.LocalTime.now().withNano(0).toString();
                    new Prefs(ctx).saveLastChange(time + " - " + source);
                }
            }
            lastSignature = sig;
            for (int id : ids) {
                mgr.updateAppWidget(id, build(ctx, snap));
            }
        } catch (Exception e) {
            Log.w(TAG, "Widget bijwerken mislukt", e);
        }
    }

    private static RemoteViews build(Context ctx, NoteRepository.Snapshot snap) {
        Prefs prefs = new Prefs(ctx);
        String pkg = ctx.getPackageName();
        RemoteViews rv = new RemoteViews(pkg, R.layout.widget);

        // Kleuren: automatisch volgen de layouts zelf de telefoon; anders vaste licht/donker-kleuren.
        int theme = prefs.theme();
        boolean forced = theme != Prefs.THEME_AUTO;
        boolean dark = theme == Prefs.THEME_DARK;
        int cText = ctx.getColor(dark ? R.color.dark_text : R.color.light_text);
        int cSecondary = ctx.getColor(dark ? R.color.dark_text_secondary : R.color.light_text_secondary);
        int cAccent = ctx.getColor(dark ? R.color.dark_accent : R.color.light_accent);
        if (forced) {
            rv.setInt(android.R.id.background, "setBackgroundResource",
                    dark ? R.drawable.widget_bg_dark : R.drawable.widget_bg_light);
            rv.setTextColor(R.id.title, cText);
            rv.setTextColor(R.id.count, cSecondary);
            rv.setTextColor(R.id.empty, cSecondary);
            rv.setInt(R.id.refresh, "setColorFilter", cSecondary);
            rv.setInt(R.id.mic, "setColorFilter", cSecondary);
        }

        // Kop: datum + teller
        String date = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM", NL));
        rv.setTextViewText(R.id.title, date.substring(0, 1).toUpperCase(NL) + date.substring(1));

        int total = 0, done = 0;
        for (NoteRepository.Task t : snap.tasks) {
            if (t.isCancelled()) continue;
            total++;
            if (t.isDone()) done++;
        }
        rv.setTextViewText(R.id.count, total > 0 ? done + "/" + total : "");

        // Vernieuwknop
        Intent refresh = new Intent(ctx, TaskWidgetProvider.class).setAction(TaskWidgetProvider.ACTION_REFRESH);
        rv.setOnClickPendingIntent(R.id.refresh, PendingIntent.getBroadcast(ctx, 10, refresh,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        // Microfoon (alleen in Dagtaken Memo): voice memo inspreken naar een aparte notitie
        // (VoiceCaptureActivity bestaat alleen in de Memo-app, daarom bij naam.)
        rv.setViewVisibility(R.id.mic, BuildConfig.MEMO ? android.view.View.VISIBLE : android.view.View.GONE);
        if (BuildConfig.MEMO) {
            Intent voice = new Intent().setClassName(ctx, "be.vancauter.dagtaken.VoiceCaptureActivity")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            rv.setOnClickPendingIntent(R.id.mic, PendingIntent.getActivity(ctx, 13, voice,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        }

        // Tik op de kop: note openen in Obsidian (of instellingen als nog niets ingesteld is)
        PendingIntent openNote = openIntent(ctx, prefs, snap);
        rv.setOnClickPendingIntent(R.id.header_text, openNote);
        rv.setOnClickPendingIntent(R.id.empty, openNote);

        // Lege toestand
        String emptyText;
        switch (snap.status) {
            case NOT_CONFIGURED:
                emptyText = "Tik hier om je Obsidian-vault te kiezen";
                break;
            case NO_ACCESS:
                emptyText = "Geen toegang meer tot je vault - tik om de map opnieuw te kiezen";
                break;
            case NO_NOTE:
                emptyText = "Nog geen daily note voor vandaag - tik om Obsidian te openen";
                break;
            case ERROR:
                emptyText = "Kon de note niet lezen - tik op ↻ om opnieuw te proberen";
                break;
            default:
                emptyText = snap.tasks.isEmpty() ? "Geen taken in de note van vandaag"
                        : "Alles afgevinkt ✓";
        }
        rv.setTextViewText(R.id.empty, emptyText);
        rv.setEmptyView(R.id.list, R.id.empty);

        // Takenlijst
        float density = ctx.getResources().getDisplayMetrics().density;
        int padV = Math.round(6 * density);
        RemoteViews.RemoteCollectionItems.Builder items = new RemoteViews.RemoteCollectionItems.Builder()
                .setHasStableIds(true)
                .setViewTypeCount(1);
        boolean showDone = prefs.showDone();
        for (NoteRepository.Task t : snap.tasks) {
            boolean struck = t.isDone() || t.isCancelled();
            if (!showDone && struck) continue;

            RemoteViews item = new RemoteViews(pkg, R.layout.widget_item);
            item.setImageViewResource(R.id.box, t.isDone() ? R.drawable.ic_box_checked : R.drawable.ic_box_unchecked);

            CharSequence label = Markdown.toPlain(t.text);
            if (struck) {
                SpannableString ss = new SpannableString(label);
                ss.setSpan(new StrikethroughSpan(), 0, ss.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                label = ss;
            }
            item.setTextViewText(R.id.text, label);
            if (forced) {
                item.setTextColor(R.id.text, cText);
                item.setInt(R.id.box, "setColorFilter", cAccent);
            }
            item.setFloat(R.id.text, "setAlpha", struck ? 0.5f : 1f);
            item.setFloat(R.id.box, "setAlpha", struck ? 0.6f : 1f);
            item.setViewPadding(R.id.row, Math.round(t.level * 18 * density), padV, 0, padV);

            Intent fill = new Intent();
            fill.putExtra(TaskWidgetProvider.EXTRA_PATH, snap.relPath);
            fill.putExtra(TaskWidgetProvider.EXTRA_LINE, t.line);
            fill.putExtra(TaskWidgetProvider.EXTRA_TEXT, t.text);
            item.setOnClickFillInIntent(R.id.row, fill);

            items.addItem(t.line, item);
        }
        rv.setRemoteAdapter(R.id.list, items.build());

        Intent toggle = new Intent(ctx, TaskWidgetProvider.class).setAction(TaskWidgetProvider.ACTION_TOGGLE);
        rv.setPendingIntentTemplate(R.id.list, PendingIntent.getBroadcast(ctx, 11, toggle,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE));
        return rv;
    }

    private static PendingIntent openIntent(Context ctx, Prefs prefs, NoteRepository.Snapshot snap) {
        Intent intent;
        if (snap.status == NoteRepository.Status.NOT_CONFIGURED || snap.status == NoteRepository.Status.NO_ACCESS) {
            intent = new Intent(ctx, MainActivity.class);
        } else if (snap.status == NoteRepository.Status.OK && snap.relPath != null) {
            String file = snap.relPath.endsWith(".md") ? snap.relPath.substring(0, snap.relPath.length() - 3) : snap.relPath;
            String uri = "obsidian://open?vault=" + Uri.encode(prefs.vaultName()) + "&file=" + Uri.encode(file);
            intent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
        } else {
            intent = ctx.getPackageManager().getLaunchIntentForPackage("md.obsidian");
            if (intent == null) intent = new Intent(ctx, MainActivity.class);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(ctx, 12, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
