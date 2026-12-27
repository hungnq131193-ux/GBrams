package com.bramsgboard.mod;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Decides what an unknown typed word becomes. The native engine is good at one slipped key, but it reads a doubled key
 * ("trpong"), a swapped or missing last consonant ("trogn", "nhưg") or a missing hat ("tièn") as some other word.
 * Those are worked out here from the spelling, and a native answer only counts when it is one slip away from the keys
 * that were pressed. Pure code: the dictionary comes in as {@link Words}.
 */
final class GBramsTypoRepair {
    private GBramsTypoRepair() {}

    /** How common a lower-case word is in the main dictionary: 0 or less when it is not there. */
    interface Words {
        int commonness(String word);
    }

    static final int COMMON_FLEXIBLE = 130;
    private static final int COMMON_CAREFUL = 150;
    /** The English dictionary rates its words lower: "hello" and "tomorrow" are 120. */
    private static final int ENGLISH_FLEXIBLE = 90;
    private static final int ENGLISH_CAREFUL = 110;
    /** The careful mode leaves a word alone when two repairs are about as likely. */
    private static final int CLEAR_LEAD = 4;
    private static final int ENGLISH_CLEAR_LEAD = 14;
    private static final int NATIVE_BONUS = 3;
    /** Two keys in the wrong order, and a letter doubled or typed once too few, are the likeliest English slips. */
    private static final int SWAP_BONUS = 12;
    private static final int DOUBLE_BONUS = 10;

    private static final char GRAVE = '\u0300', ACUTE = '\u0301', HOOK = '\u0309', TILDE = '\u0303', DOT = '\u0323';
    private static final char HAT = '\u0302', HORN = '\u031b', BREVE = '\u0306';

    /** Everyday shorthand that looks like a slip of another word. */
    private static final Set<String> CASUAL = new HashSet<String>(Arrays.asList(
            "hok", "hong", "hem", "oke", "oki", "okie", "nma", "nhma", "momo", "ngta", "hnay", "hqua", "đc", "dc", "ntn",
            "tks", "thks", "bth", "mng", "vcl", "đcm", "dkm", "vlon", "chx", "pls", "plz", "lol", "omg", "wtf", "btw", "idk", "tbh",
            "ok", "i'm", "shopee", "tiktok", "gboard", "brams", "gbrams"));

    private static final String[] ROWS = {"qwertyuiop", "asdfghjkl", "zxcvbnm"};
    private static final float[] ROW_SHIFT = {0f, 0.5f, 1.5f};

    static boolean isCasual(String word) {
        return CASUAL.contains(word);
    }

    /** The word to write instead of {@code comp}, or null to keep it. {@code natives} are the engine's own answers, best one last. All lower case. */
    static String pick(String comp, String raw, List<String> natives, boolean vietnamese, boolean telex, boolean careful, Words words) {
        int n = comp.length();
        if (n < 2 || isCasual(comp)) return null;
        int common = careful ? COMMON_CAREFUL : COMMON_FLEXIBLE;
        if (vietnamese) {
            Set<String> spelling = new LinkedHashSet<String>();
            String coda = fixCoda(comp);
            if (coda != null) spelling.add(coda);
            addHats(comp, spelling);
            if (coda != null) addHats(coda, spelling);
            addStopTones(comp, spelling);
            String best = null;
            int bestScore = common - 1;
            int second = 0;
            for (String s : spelling) {
                int c = words.commonness(s);
                if (c > bestScore) {
                    second = best != null ? bestScore : second;
                    bestScore = c;
                    best = s;
                } else if (c > second) {
                    second = c;
                }
            }
            if (best != null && careful && bestScore - second < CLEAR_LEAD) return null;
            if (best != null) return best;
        }

        if (!vietnamese) return pickEnglish(comp, natives, careful, words);

        String best = null;
        int bestScore = 0;
        int second = 0;
        for (String s : natives) {
            if (s.isEmpty() || s.equals(comp) || s.equals(best)) continue;
            boolean accentsLeftOut = !careful && toneOf(comp) == 0 && plain(s).equals(plain(comp));
            // Three letters say too little to be sure, unless the last one just missed a tone key: "gid" is "gì".
            if (careful && n < 4 && !plain(s).equals(comp.substring(0, n - 1))) continue;
            if (!accentsLeftOut && !isOneSlip(comp, raw, s, telex)) continue;
            int c = words.commonness(s) + NATIVE_BONUS;
            if (c < common + NATIVE_BONUS) continue;
            if (c >= bestScore) {
                second = bestScore;
                bestScore = c;
                best = s;
            } else if (c > second) {
                second = c;
            }
        }
        if (n >= 4) {
            for (int i = 0; i < n; i++) {
                char ch = comp.charAt(i);
                // Dropping an accented letter would throw away what was typed on purpose.
                if (ch < 'a' || ch > 'z' || (i > 0 && comp.charAt(i - 1) == ch)) continue;
                if (!isStrayKey(comp, i)) continue;
                String shorter = comp.substring(0, i) + comp.substring(i + 1);
                int c = words.commonness(shorter);
                if (c < common || shorter.equals(best)) continue;
                if (c > bestScore) {
                    second = bestScore;
                    bestScore = c;
                    best = shorter;
                } else if (c > second) {
                    second = c;
                }
            }
        }
        return careful && bestScore - second < CLEAR_LEAD ? null : best;
    }

    /**
     * The native engine has no answer for most English slips ("wtih", "becase"), so every word one slip away is looked
     * up here: about 200 dictionary reads, once, for a word that is in no dictionary.
     */
    private static String pickEnglish(String w, List<String> natives, boolean careful, Words words) {
        int n = w.length();
        Best b = new Best(careful ? ENGLISH_CAREFUL : ENGLISH_FLEXIBLE, words);
        for (int i = 0; i + 1 < n; i++) {
            if (w.charAt(i) != w.charAt(i + 1)) {
                b.offer(w.substring(0, i) + w.charAt(i + 1) + w.charAt(i) + w.substring(i + 2), SWAP_BONUS);
            }
        }
        if (n >= 4) {
            for (int i = 0; i < n; i++) {
                String head = w.substring(0, i);
                String tail = w.substring(i + 1);
                if (i > 0 && w.charAt(i - 1) == w.charAt(i)) b.offer(head + tail, DOUBLE_BONUS);
                else if (isStrayKey(w, i)) b.offer(head + tail, 0);
                for (char c = 'a'; c <= 'z'; c++) {
                    if (areNeighbours(w.charAt(i), c)) b.offer(head + c + tail, 0);
                    // The first letter is hardly ever the one left out.
                    b.offer(head + w.charAt(i) + c + tail, c == w.charAt(i) ? DOUBLE_BONUS : 0);
                }
            }
        }
        // Three letters are one key away from too many words: the careful mode only swaps them back.
        if (n >= 4 || !careful) for (String s : natives) {
            if (isOneKeyOff(w, s)) b.offer(s, NATIVE_BONUS);
        }
        return careful && b.score - b.second < ENGLISH_CLEAR_LEAD ? null : b.word;
    }

    private static final class Best {
        private final int common;
        private final Words words;
        String word;
        int score;
        int second;

        Best(int common, Words words) {
            this.common = common;
            this.words = words;
        }

        void offer(String s, int bonus) {
            int c = s.isEmpty() ? 0 : words.commonness(s);
            if (c < common) return;
            c += bonus;
            if (s.equals(word)) {
                score = Math.max(score, c);
            } else if (c > score) {
                second = score;
                score = c;
                word = s;
            } else if (c > second) {
                second = c;
            }
        }
    }

    /** "gn" is "ng" with the keys swapped, and no Vietnamese syllable ends in a lone g or h. */
    private static String fixCoda(String w) {
        int n = w.length();
        if (n < 3) return null;
        char last = w.charAt(n - 1);
        char prev = w.charAt(n - 2);
        if (n >= 4 && isVowel(w.charAt(n - 3)) && ((last == 'n' && (prev == 'g' || prev == 'h')) || (last == 'c' && prev == 'h'))) {
            return w.substring(0, n - 2) + last + prev;
        }
        return (last == 'g' || last == 'h') && isVowel(prev) ? w.substring(0, n - 1) + "n" + last : null;
    }

    /** ie, ye, ua, uo before a consonant always carry a hat or a horn: tièn, thuóc, nguòi. */
    private static void addHats(String w, Set<String> out) {
        for (int i = 1; i < w.length() - 1; i++) {
            String b = Normalizer.normalize(w.substring(i, i + 1), Normalizer.Form.NFD);
            char base = b.charAt(0);
            char before = w.charAt(i - 1);
            if (isVowel(w.charAt(i + 1)) || b.indexOf(HAT) >= 0 || b.indexOf(HORN) >= 0 || b.indexOf(BREVE) >= 0) continue;
            String tail = w.substring(i + 1);
            if ((base == 'e' && (before == 'i' || before == 'y')) || (before == 'u' && (base == 'a' || base == 'o'))) {
                out.add(w.substring(0, i) + compose(base, HAT, b) + tail);
            }
            if (before == 'u' && base == 'o') out.add(w.substring(0, i - 1) + "ư" + compose(base, HORN, b) + tail);
        }
    }

    /** A syllable closed by c, ch, p or t always carries a sharp or a heavy tone: đươc, biêt, nươc. */
    private static void addStopTones(String w, Set<String> out) {
        int end = w.endsWith("ch") ? w.length() - 2 : w.length() - 1;
        if (end < 1 || "cpt".indexOf(w.charAt(end)) < 0 || !isVowel(w.charAt(end - 1)) || toneOf(w) != 0) return;
        String b = Normalizer.normalize(w.substring(end - 1, end), Normalizer.Form.NFD);
        // Without a hat, a horn or a đ it may well be another language.
        if (b.length() < 2 && w.charAt(0) != 'đ') return;
        out.add(w.substring(0, end - 1) + Normalizer.normalize(b + ACUTE, Normalizer.Form.NFC) + w.substring(end));
        out.add(w.substring(0, end - 1) + Normalizer.normalize(b + DOT, Normalizer.Form.NFC) + w.substring(end));
    }

    private static String compose(char base, char mark, String decomposed) {
        return Normalizer.normalize("" + base + mark + decomposed.substring(1), Normalizer.Form.NFC);
    }

    /** One neighbouring key hit instead, or two keys swapped, and a tone that was typed stays. */
    static boolean isOneSlip(String comp, String raw, String candidate, boolean telex) {
        char tone = toneOf(candidate);
        char typedTone = toneOf(comp);
        if (typedTone != 0 && typedTone != tone) return false;
        if (!telex || raw == null || raw.isEmpty()) {
            return isOneKeyOff(plain(comp), plain(candidate));
        }
        String body = telexKeys(candidate);
        String keys = raw.replace("uwow", "uow");
        // A lone w may be ư, or a w that landed in the wrong place.
        return isOneSlipOfKeys(keys, body, tone) || isOneSlipOfKeys(spellOutW(raw), body, tone);
    }

    private static boolean isOneSlipOfKeys(String keys, String body, char tone) {
        if (tone == 0) return isOneKeyOff(keys, body);
        char toneKey = tone == GRAVE ? 'f' : tone == ACUTE ? 's' : tone == HOOK ? 'r' : tone == TILDE ? 'x' : 'j';
        int v = body.length();
        while (v > 0 && "aeiouyw".indexOf(body.charAt(v - 1)) < 0) v--;
        return isOneKeyOff(keys, body + toneKey) || isOneKeyOff(keys, body.substring(0, v) + toneKey + body.substring(v));
    }

    /** "becase": b is a with one more letter, after the first. */
    private static boolean isLetterLeftOut(String a, String b) {
        if (b.length() != a.length() + 1) return false;
        int i = 0;
        while (i < a.length() && a.charAt(i) == b.charAt(i)) i++;
        return i > 0 && a.substring(i).equals(b.substring(i + 1));
    }

    private static boolean isOneKeyOff(String a, String b) {
        int n = a.length();
        if (n != b.length()) return n >= 4 && isLetterLeftOut(a, b);
        int first = -1;
        int count = 0;
        for (int i = 0; i < n; i++) {
            if (a.charAt(i) == b.charAt(i)) continue;
            if (count++ == 0) first = i;
            else if (count > 2 || i != first + 1) return false;
        }
        if (count == 0) return true;
        if (count == 1) return areNeighbours(a.charAt(first), b.charAt(first));
        return a.charAt(first) == b.charAt(first + 1) && a.charAt(first + 1) == b.charAt(first);
    }

    /** A finger that hit two keys leaves the extra letter beside its neighbour on the keyboard. */
    private static boolean isStrayKey(String w, int i) {
        char ch = w.charAt(i);
        return (i > 0 && isSameOrNeighbour(ch, w.charAt(i - 1)))
                || (i + 1 < w.length() && isSameOrNeighbour(ch, w.charAt(i + 1)));
    }

    private static boolean isSameOrNeighbour(char a, char b) {
        String p = plain(String.valueOf(b));
        return !p.isEmpty() && (a == p.charAt(0) || areNeighbours(a, p.charAt(0)));
    }

    private static boolean areNeighbours(char a, char b) {
        for (int r = 0; r < 3; r++) {
            int i = ROWS[r].indexOf(a);
            if (i < 0) continue;
            for (int q = Math.max(0, r - 1); q <= Math.min(2, r + 1); q++) {
                int j = ROWS[q].indexOf(b);
                if (j >= 0) return Math.abs(i + ROW_SHIFT[r] - j - ROW_SHIFT[q]) <= 1.05f;
            }
        }
        return false;
    }

    /** A lone w is ư; uwow and uow are the same ươ. */
    private static String spellOutW(String raw) {
        StringBuilder sb = new StringBuilder(raw.length() + 1);
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == 'w' && (i == 0 || "aou".indexOf(raw.charAt(i - 1)) < 0)) sb.append('u');
            sb.append(c);
        }
        return sb.toString().replace("uwow", "uow");
    }

    private static String telexKeys(String word) {
        StringBuilder sb = new StringBuilder(word.length() + 4);
        String d = Normalizer.normalize(word, Normalizer.Form.NFD);
        for (int i = 0; i < d.length(); i++) {
            char c = d.charAt(i);
            if (c == 'đ') {
                sb.append("dd");
            } else if (c == HORN || c == BREVE) {
                sb.append('w');
            } else if (c == HAT) {
                // A dot below is stored before the hat, so look back for the letter itself.
                int k = i - 1;
                while (k > 0 && Character.getType(d.charAt(k)) == Character.NON_SPACING_MARK) k--;
                sb.append(d.charAt(k));
            } else if (Character.getType(c) != Character.NON_SPACING_MARK) {
                sb.append(c);
            }
        }
        return sb.toString().replace("uwow", "uow");
    }

    private static char toneOf(String word) {
        String d = Normalizer.normalize(word, Normalizer.Form.NFD);
        for (int i = 0; i < d.length(); i++) {
            char c = d.charAt(i);
            if (c == GRAVE || c == ACUTE || c == HOOK || c == TILDE || c == DOT) return c;
        }
        return 0;
    }

    private static String plain(String word) {
        return GBramsSmartEngine.stripVietnameseAccents(word);
    }

    private static boolean isVowel(char c) {
        char b = Normalizer.normalize(String.valueOf(c), Normalizer.Form.NFD).charAt(0);
        return "aeiouy".indexOf(b) >= 0;
    }
}
