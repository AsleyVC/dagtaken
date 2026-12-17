package be.vancauter.dagtaken;

import android.content.Context;
import android.content.UriPermission;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;

import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Leest de daily note van vandaag via de Android-mapkiezer (SAF) en vinkt taken af. */
final class NoteRepository {
    private NoteRepository() {}

    /** "- [ ] taak", "* [x] taak", "1. [ ] taak", met inspringing. Groep 1 = inspringing, 2 = status, 3 = tekst. */
    static final Pattern TASK = Pattern.compile("^([ \\t]*)(?:[-*+]|\\d+[.)])[ \\t]+\\[(.)\\](?:[ \\t]+(.*))?$");

    enum Status { NOT_CONFIGURED, NO_ACCESS, NO_NOTE, OK, ERROR }

    static final class Task {
        final int line;
        final int level;
        final char state;
        final String text;

        Task(int line, int level, char state, String text) {
            this.line = line;
            this.level = level;
            this.state = state;
            this.text = text;
        }

        boolean isDone() {
            return state == 'x' || state == 'X';
        }

        boolean isCancelled() {
            return state == '-';
        }
    }

    static final class Snapshot {
        Status status;
        String relPath;
        String error;
        int hash;
        List<Task> tasks = new ArrayList<>();
    }

    // ---------- Pad van de note van vandaag ----------

    static String relPath(Prefs p, LocalDate date) {
        String name = DateTimeFormatter.ofPattern(MomentFormat.toJava(p.dateFormat()), Locale.getDefault()).format(date);
        String folder = trimSlashes(p.folder());
        return folder.isEmpty() ? name + ".md" : folder + "/" + name + ".md";
    }

    private static String trimSlashes(String s) {
        if (s == null) return "";
        s = s.trim();
        while (s.startsWith("/")) s = s.substring(1);
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }

    // ---------- Laden ----------

    static Snapshot load(Context ctx) {
        Snapshot s = new Snapshot();
        Prefs p = new Prefs(ctx);
        Uri tree = p.treeUri();
        if (tree == null) {
            s.status = Status.NOT_CONFIGURED;
            return s;
        }
        if (!hasPermission(ctx, tree)) {
            s.status = Status.NO_ACCESS;
            return s;
        }
        try {
            s.relPath = relPath(p, LocalDate.now());
            Uri doc = resolve(ctx, tree, s.relPath);
            if (doc == null) {
                s.status = Status.NO_NOTE;
                return s;
            }
            String content = read(ctx, doc);
            s.hash = content.hashCode();
            s.tasks = parse(content);
            s.status = Status.OK;
        } catch (FileNotFoundException e) {
            s.status = Status.NO_NOTE;
        } catch (Exception e) {
            s.status = Status.ERROR;
            s.error = e.getClass().getSimpleName() + ": " + e.getMessage();
        }
        return s;
    }

    static List<Task> parse(String content) {
        List<Task> out = new ArrayList<>();
        String[] lines = content.split("\n", -1);
        boolean inFence = false;
        for (int i = 0; i < lines.length; i++) {
            String l = stripCr(lines[i]);
            String t = l.trim();
            if (t.startsWith("```") || t.startsWith("~~~")) {
                inFence = !inFence;
                continue;
            }
            if (inFence) continue;
            Matcher m = TASK.matcher(l);
            if (!m.matches()) continue;
            String indent = m.group(1);
            int width = 0;
            for (int k = 0; k < indent.length(); k++) width += indent.charAt(k) == '\t' ? 4 : 1;
            String text = m.group(3) == null ? "" : m.group(3).trim();
            if (text.isEmpty()) continue; // lege "- [ ]"-regels overslaan
            out.add(new Task(i, (width + 3) / 4, m.group(2).charAt(0), text));
        }
        return out;
    }

    // ---------- Afvinken ----------

    /** Vinkt een taak aan of af. Zoekt de regel opnieuw op als de note intussen veranderd is. */
    static boolean toggle(Context ctx, String relPath, int lineIdx, String expectedText) throws IOException {
        Prefs p = new Prefs(ctx);
        Uri tree = p.treeUri();
        if (tree == null || relPath == null || expectedText == null) return false;
        Uri doc = resolve(ctx, tree, relPath);
        if (doc == null) return false;

        String content = read(ctx, doc);
        String[] lines = content.split("\n", -1);
        int target = -1;
        if (lineIdx >= 0 && lineIdx < lines.length && taskText(lines[lineIdx]) != null
                && taskText(lines[lineIdx]).equals(expectedText)) {
            target = lineIdx;
        } else {
            for (int i = 0; i < lines.length; i++) {
                String tt = taskText(lines[i]);
                if (tt != null && tt.equals(expectedText)) {
                    target = i;
                    break;
                }
            }
        }
        if (target < 0) return false;

        Matcher m = TASK.matcher(stripCr(lines[target]));
        if (!m.matches()) return false;
        int pos = m.start(2);
        char cur = lines[target].charAt(pos);
        char next = (cur == 'x' || cur == 'X') ? ' ' : 'x';
        StringBuilder sb = new StringBuilder(lines[target]);
        sb.setCharAt(pos, next);
        lines[target] = sb.toString();
        write(ctx, doc, String.join("\n", lines));
        return true;
    }

    // ---------- Voice memos (ingesproken notities) ----------

    static final class NotConfiguredException extends Exception {}

    /** Pad van de voice-memos-notitie binnen de vault, altijd eindigend op ".md". */
    static String memosPath(Prefs p) {
        String path = trimSlashes(p.memos());
        if (path.isEmpty()) path = Prefs.DEFAULT_MEMOS;
        return path.toLowerCase(Locale.ROOT).endsWith(".md") ? path : path + ".md";
    }

    /**
     * Zet "- tekst" als nieuw bolletje onderaan de voice-memos-notitie.
     * Bestaat de notitie (of haar map) nog niet, dan wordt ze aangemaakt.
     * @return het pad van de notitie binnen de vault
     */
    static String appendToMemos(Context ctx, String text) throws IOException, NotConfiguredException {
        Prefs p = new Prefs(ctx);
        Uri tree = p.treeUri();
        if (tree == null || !hasPermission(ctx, tree)) throw new NotConfiguredException();

        String clean = text.replaceAll("\\s+", " ").trim();
        if (clean.isEmpty()) return memosPath(p);
        clean = clean.substring(0, 1).toUpperCase(Locale.getDefault()) + clean.substring(1);

        String relPath = memosPath(p);
        Uri doc = resolve(ctx, tree, relPath);
        String content = "";
        if (doc == null) {
            doc = create(ctx, tree, relPath);
        } else {
            content = read(ctx, doc);
        }
        if (!content.isEmpty() && !content.endsWith("\n")) content += "\n";
        write(ctx, doc, content + "- " + clean + "\n");
        return relPath;
    }

    /** Maakt een leeg bestand aan op relPath, met de nodige mappen erbij. */
    private static Uri create(Context ctx, Uri tree, String relPath) throws IOException {
        String[] parts = relPath.split("/");
        String docId = DocumentsContract.getTreeDocumentId(tree);
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            if (part.isEmpty()) continue;
            boolean last = i == parts.length - 1;
            String existing = findChild(ctx, tree, docId, part);
            if (existing != null && !last) {
                docId = existing;
                continue;
            }
            Uri parent = DocumentsContract.buildDocumentUriUsingTree(tree, docId);
            // "application/octet-stream" zodat Android de naam niet aanpast (geen "Voice memos.md.txt").
            String mime = last ? "application/octet-stream" : Document.MIME_TYPE_DIR;
            Uri made = DocumentsContract.createDocument(ctx.getContentResolver(), parent, mime, part);
            if (made == null) throw new IOException("Kon " + part + " niet aanmaken");
            if (last) return made;
            docId = DocumentsContract.getDocumentId(made);
        }
        throw new IOException("Ongeldig pad: " + relPath);
    }

    private static String taskText(String line) {
        Matcher m = TASK.matcher(stripCr(line));
        if (!m.matches()) return null;
        return m.group(3) == null ? "" : m.group(3).trim();
    }

    private static String stripCr(String s) {
        return s.endsWith("\r") ? s.substring(0, s.length() - 1) : s;
    }

    // ---------- Bestandstoegang (Storage Access Framework) ----------

    static boolean hasPermission(Context ctx, Uri tree) {
        for (UriPermission up : ctx.getContentResolver().getPersistedUriPermissions()) {
            if (up.getUri().equals(tree) && up.isReadPermission()) return true;
        }
        return false;
    }

    static String displayName(Context ctx, Uri tree) {
        try {
            Uri doc = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree));
            try (Cursor c = ctx.getContentResolver().query(doc, new String[]{Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
                if (c != null && c.moveToFirst()) return c.getString(0);
            }
        } catch (Exception ignored) {
        }
        return "";
    }

    static Uri resolve(Context ctx, Uri tree, String relPath) {
        String rootId = DocumentsContract.getTreeDocumentId(tree);

        // Snelle weg: bij de gewone telefoonopslag is het document-ID gewoon "primary:pad/naar/bestand".
        String guess = (rootId.endsWith("/") || rootId.endsWith(":")) ? rootId + relPath : rootId + "/" + relPath;
        Uri guessUri = DocumentsContract.buildDocumentUriUsingTree(tree, guess);
        if (exists(ctx, guessUri)) return guessUri;

        // Trage weg: map per map doorlopen.
        String docId = rootId;
        for (String part : relPath.split("/")) {
            if (part.isEmpty()) continue;
            docId = findChild(ctx, tree, docId, part);
            if (docId == null) return null;
        }
        return DocumentsContract.buildDocumentUriUsingTree(tree, docId);
    }

    private static boolean exists(Context ctx, Uri uri) {
        try (Cursor c = ctx.getContentResolver().query(uri, new String[]{Document.COLUMN_DOCUMENT_ID}, null, null, null)) {
            return c != null && c.moveToFirst();
        } catch (Exception e) {
            return false;
        }
    }

    private static String findChild(Context ctx, Uri tree, String parentId, String name) {
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId);
        String caseInsensitive = null;
        try (Cursor c = ctx.getContentResolver().query(children,
                new String[]{Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
            if (c == null) return null;
            while (c.moveToNext()) {
                String n = c.getString(1);
                if (name.equals(n)) return c.getString(0);
                if (caseInsensitive == null && name.equalsIgnoreCase(n)) caseInsensitive = c.getString(0);
            }
        } catch (Exception e) {
            return null;
        }
        return caseInsensitive;
    }

    static String read(Context ctx, Uri doc) throws IOException {
        try (InputStream in = ctx.getContentResolver().openInputStream(doc)) {
            if (in == null) throw new FileNotFoundException(doc.toString());
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static void write(Context ctx, Uri doc, String content) throws IOException {
        // "wt" = schrijven en inkorten, zodat er geen restjes van de oude tekst achterblijven.
        try (OutputStream out = ctx.getContentResolver().openOutputStream(doc, "wt")) {
            if (out == null) throw new IOException("Kan niet schrijven: " + doc);
            out.write(content.getBytes(StandardCharsets.UTF_8));
            out.flush();
        }
    }
}
