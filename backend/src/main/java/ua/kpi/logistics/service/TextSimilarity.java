package ua.kpi.logistics.service;

public final class TextSimilarity {

    private TextSimilarity() {
    }

    public static String norm(String s) {
        if (s == null) return "";
        return s.toLowerCase().replaceAll("[^\\p{L}\\p{N}]", "");
    }

    // відстань Левенштейна
    public static int levenshtein(String a, String b) {
        int[][] d = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) d[i][0] = i;
        for (int j = 0; j <= b.length(); j++) d[0][j] = j;
        for (int i = 1; i <= a.length(); i++) {
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                d[i][j] = Math.min(Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + cost);
            }
        }
        return d[a.length()][b.length()];
    }

    private static final String[] ENDINGS = {"ами", "ями", "ів", "їв", "ах", "ях", "ою", "ею", "ом", "ем", "ей",
            "а", "и", "і", "у", "ю", "о", "е", "я", "ь"};

   
    public static String stem(String normalized) {
        for (String e : ENDINGS) {
            if (normalized.endsWith(e) && normalized.length() - e.length() >= 3) {
                return normalized.substring(0, normalized.length() - e.length());
            }
        }
        return normalized;
    }

    public static double similarity(String x, String y) {
        String a = norm(x), b = norm(y);
        if (a.isEmpty() || b.isEmpty()) return 0;
        if (a.equals(b)) return 1;
        // одна назва міститься в іншій
        if (Math.min(a.length(), b.length()) >= 4 && (a.contains(b) || b.contains(a))) return 0.85;
        double byChars = 1.0 - (double) levenshtein(a, b) / Math.max(a.length(), b.length());
        String sa = stem(a), sb = stem(b);          // різні відмінки одного слова
        double byStem = 1.0 - (double) levenshtein(sa, sb) / Math.max(sa.length(), sb.length());
        return Math.max(byChars, byStem);
    }

    // найкращий збіг зі списку
    public static int bestMatch(String name, java.util.List<String> names, java.util.List<String> aliases, double threshold) {
        int best = -1;
        double bestScore = 0;
        for (int i = 0; i < names.size(); i++) {
            double score = similarity(name, names.get(i));
            String al = aliases == null ? null : aliases.get(i);
            if (al != null) {
                for (String alias : al.split(",")) score = Math.max(score, similarity(name, alias));
            }
            if (score > bestScore) {
                bestScore = score;
                best = i;
            }
        }
        return bestScore >= threshold ? best : -1;
    }
}
