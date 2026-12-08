package be.vancauter.dagtaken;

/** Maakt een taakregel leesbaar: links, opmaak en datums van de Tasks-plugin worden vereenvoudigd. */
final class Markdown {
    private Markdown() {}

    static String toPlain(String s) {
        if (s == null) return "";
        String r = s;
        r = r.replaceAll("!?\\[\\[([^\\]|]+)\\|([^\\]]+)\\]\\]", "$2");   // [[note|alias]] -> alias
        r = r.replaceAll("!?\\[\\[([^\\]]+)\\]\\]", "$1");                // [[note]] -> note
        r = r.replaceAll("\\[([^\\]]+)\\]\\([^)]*\\)", "$1");            // [tekst](url) -> tekst
        r = r.replaceAll("(\\*\\*|__)(.+?)\\1", "$2");                    // **vet**
        r = r.replaceAll("(?<![\\w*])[*_](?!\\s)(.+?)(?<!\\s)[*_](?![\\w*])", "$1"); // *cursief*
        r = r.replaceAll("~~(.+?)~~", "$1");
        r = r.replaceAll("==(.+?)==", "$1");
        r = r.replaceAll("`([^`]*)`", "$1");
        r = r.replaceAll("\\s*\\^[A-Za-z0-9-]+$", "");                   // blok-ID's
        r = r.replaceAll("\\s*\u2705\\s*\\d{4}-\\d{2}-\\d{2}", "");      // ✅ afgewerkt-datum (Tasks-plugin)
        return r.trim().isEmpty() ? s : r.trim();
    }
}
