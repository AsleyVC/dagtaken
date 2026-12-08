package be.vancauter.dagtaken;

/**
 * Zet een Obsidian/moment.js-datumformaat (bv. "YYYY-MM-DD" of "YYYY/MM/YYYY-MM-DD")
 * om naar een java.time-patroon.
 */
final class MomentFormat {
    private MomentFormat() {}

    static String toJava(String m) {
        if (m == null || m.trim().isEmpty()) m = Prefs.DEFAULT_FORMAT;
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < m.length()) {
            char ch = m.charAt(i);
            if (ch == '[') {
                int end = m.indexOf(']', i);
                if (end < 0) end = m.length();
                String lit = m.substring(i + 1, end);
                if (!lit.isEmpty()) out.append('\'').append(lit.replace("'", "''")).append('\'');
                i = end + 1;
                continue;
            }
            int run = 1;
            while (i + run < m.length() && m.charAt(i + run) == ch) run++;
            String tok = m.substring(i, i + run);
            switch (ch) {
                case 'Y':
                    out.append(run == 2 ? "yy" : "yyyy");
                    break;
                case 'M':
                    out.append(run >= 4 ? "MMMM" : tok);
                    break;
                case 'D':
                    out.append(run >= 2 ? "dd" : "d");
                    break;
                case 'd':
                    out.append(run >= 4 ? "EEEE" : (run >= 2 ? "EEE" : "e"));
                    break;
                case 'w':
                case 'W':
                    out.append(run >= 2 ? "ww" : "w");
                    break;
                case '\'':
                    out.append(tok.replace("'", "''"));
                    break;
                default:
                    if (Character.isLetter(ch) || ch == '#' || ch == '{' || ch == '}' || ch == ']') {
                        out.append('\'').append(tok).append('\'');
                    } else {
                        out.append(tok);
                    }
            }
            i += run;
        }
        return out.toString();
    }
}
