package com.bramsgboard.mod;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Red "misspelled" squiggles in other apps come from this APK's system spell checker service
 * (AndroidSpellCheckerService), which flags most Vietnamese words. When the switch is off
 * (default), createSession() hands out Gboard's stub session that reports every word as known.
 * Kept separate from GBramsSmartEngine so the spell checker process never loads the typing engine.
 */
public final class GBramsSpellUnderline {
    public static final String PREF_SPELL_UNDERLINE = "brams_spell_underline";

    private GBramsSpellUnderline() {}

    public static boolean isEnabled(Context ctx) {
        if (ctx == null) return false;
        try {
            SharedPreferences sp = BramsPrefs.get(ctx);
            return sp != null && sp.getBoolean(PREF_SPELL_UNDERLINE, false);
        } catch (Throwable ignore) {
            return false;
        }
    }

    public static void setEnabled(Context ctx, boolean enabled) {
        if (ctx == null) return;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) {
            sp.edit().putBoolean(PREF_SPELL_UNDERLINE, enabled).apply();
        }
    }

    /** Smali hook in AndroidSpellCheckerService.createSession: true → stub session, no underline. */
    public static boolean shouldBlock(Context ctx) {
        return !isEnabled(ctx);
    }
}
