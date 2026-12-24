package com.bramsgboard.mod;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import android.widget.Toast;

/**
 * "Use this text" in Writing tools (and its undo). Gboard's own edit path is not used at all: the text is written
 * here as plain text at the tap, compared with the field shortly after, and written once more if the app dropped it.
 * When that is impossible the text is copied and the user is told.
 */
public final class GBramsWritingTools {
    static final int DONE = 0;
    static final int WRITE = 1;
    static final int COPY = 2;
    private static final long FIRST_CHECK_MS = 400L;
    private static final long SECOND_CHECK_MS = 1000L;
    private static final int READ_CHARS = 10000;

    private GBramsWritingTools() {}

    /** The app's field as far as it lets us see it. */
    static final class Field {
        final String text;
        final int selStart;
        final int selEnd;
        /** Position of {@code text} in the whole field, or -1 when the app only answers relative to the cursor. */
        final int offset;

        Field(String text, int selStart, int selEnd, int offset) {
            this.text = text;
            this.selStart = Math.max(0, Math.min(text.length(), Math.min(selStart, selEnd)));
            this.selEnd = Math.max(0, Math.min(text.length(), Math.max(selStart, selEnd)));
            this.offset = offset;
        }
    }

    /**
     * Result cards draw their selection on their own background; without it Gboard crashes at the tap. The keyboard
     * themes clear container backgrounds, so they ask here first. The fill becomes neutral to suit any theme.
     */
    static boolean isCard(Drawable bg) {
        if (!(bg instanceof RippleDrawable)) return false;
        Drawable body = ((RippleDrawable) bg).findDrawableByLayerId(android.R.id.background);
        if (!(body instanceof GradientDrawable)) return false;
        ((GradientDrawable) body).setColor(0x29808890);
        return true;
    }

    /** What Gboard draws the selection on: the card, or a throwaway when some theme replaced it after all. */
    public static GradientDrawable cardBody(View card) {
        Drawable bg = card != null ? card.getBackground() : null;
        Drawable body = bg instanceof RippleDrawable
                ? ((RippleDrawable) bg).findDrawableByLayerId(android.R.id.background) : null;
        return body instanceof GradientDrawable ? (GradientDrawable) body : new GradientDrawable();
    }

    private static final class Job {
        String from;
        String to;
        Field before;
        boolean wrote;
    }

    private static Job sJob;

    /** A result was tapped, or Gboard is about to send it; both can happen for one tap. Main thread, before the edit. */
    public static void onUse(CharSequence original, CharSequence revised) {
        if (revised == null || revised.length() == 0) return;
        String from = original != null ? original.toString() : "";
        Job j = sJob;
        if (j != null && j.to.equals(revised.toString())) {
            if (!from.isEmpty()) j.from = from;
            return;
        }
        final Job job = new Job();
        job.from = from;
        job.to = revised.toString();
        job.before = read(connection());
        sJob = job;
        check(job, FIRST_CHECK_MS);
    }

    /**
     * Replaces Gboard's edit: {@code before}/{@code after} are the lengths around the cursor it wanted to replace.
     * False when nothing could be written; the pending check then copies the text and says so.
     */
    public static boolean replace(CharSequence original, CharSequence revised, int before, int after) {
        if (revised == null) return false;
        onUse(original, revised);
        InputConnection ic = connection();
        if (ic == null) return false;
        String to = revised.toString();
        Field now = read(ic);
        boolean ok;
        if (now == null) {
            // The app does not let us read its field; edit around the cursor blindly, as Gboard would.
            ic.beginBatchEdit();
            try {
                ic.finishComposingText();
                if (before > 0 || after > 0) ic.deleteSurroundingText(Math.max(0, before), Math.max(0, after));
                ok = ic.commitText(to, 1);
            } finally {
                ic.endBatchEdit();
            }
        } else {
            int[] range = rangeOf(now, original != null ? original.toString() : "");
            ok = range != null && write(ic, now, range, to);
        }
        if (ok && sJob != null) sJob.wrote = true;
        return ok;
    }

    private static void check(final Job job, long delay) {
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                if (sJob != job) return;
                boolean again = false;
                try {
                    again = step(job);
                } catch (Throwable t) {
                    copyForPaste(job.to);
                }
                if (!again) sJob = null;
            }
        }, delay);
    }

    /** Returns true when another check was scheduled. */
    private static boolean step(Job job) {
        InputConnection ic = connection();
        Field now = read(ic);
        int verdict = judge(job.before, now, job.to);
        if (verdict == DONE) {
            if (job.wrote) return false;
            // Some apps put their own text back a moment later; look once more, then leave the field alone.
            job.wrote = true;
            check(job, SECOND_CHECK_MS);
            return true;
        }
        int[] range = verdict == WRITE ? rangeOf(now, job.from) : null;
        if (range == null || !write(ic, now, range, job.to)) {
            copyForPaste(job.to);
            return false;
        }
        if (job.wrote) return false;
        job.wrote = true;
        check(job, FIRST_CHECK_MS);
        return true;
    }

    /** Has the edit landed? Only the field itself is evidence. */
    static int judge(Field before, Field now, String to) {
        if (now == null) return COPY;
        if (before != null && !before.text.equals(now.text)) return DONE;
        if (now.text.trim().equals(to.trim())) return DONE;
        return before == null && now.text.contains(to) ? DONE : WRITE;
    }

    /** What to replace: the text the tool was given, else the selection, else nothing. */
    static int[] rangeOf(Field f, String from) {
        String want = from.trim();
        if (!want.isEmpty()) {
            int best = -1;
            int bestGap = Integer.MAX_VALUE;
            for (int i = f.text.indexOf(want); i >= 0; i = f.text.indexOf(want, i + 1)) {
                int gap = f.selStart < i ? i - f.selStart : Math.max(0, f.selStart - i - want.length());
                if (gap < bestGap) {
                    bestGap = gap;
                    best = i;
                }
            }
            if (best >= 0) return new int[]{best, best + want.length()};
        }
        if (f.selEnd > f.selStart) return new int[]{f.selStart, f.selEnd};
        // Same words, different spaces or line breaks: the tool was given the whole field.
        if (!want.isEmpty() && squeeze(want).equals(squeeze(f.text))) return new int[]{0, f.text.length()};
        return null;
    }

    private static String squeeze(String s) {
        return s.replaceAll("[\\s\\u00A0\\u200B]+", " ").trim();
    }

    private static boolean write(InputConnection ic, Field f, int[] range, String to) {
        boolean ownSelection = range[0] == f.selStart && range[1] == f.selEnd;
        if (f.offset < 0 && !ownSelection && (range[0] > f.selStart || range[1] < f.selEnd)) return false;
        ic.beginBatchEdit();
        try {
            ic.finishComposingText();
            if (f.offset >= 0) {
                ic.setSelection(f.offset + range[0], f.offset + range[1]);
            } else if (!ownSelection) {
                ic.deleteSurroundingText(f.selStart - range[0], range[1] - f.selEnd);
            }
            return ic.commitText(to, 1);
        } finally {
            ic.endBatchEdit();
        }
    }

    /** Always the app's own field: Gboard may still point at the text box inside its panel. */
    private static InputConnection connection() {
        InputMethodService ims = BramsHook.resolveIms(null);
        return ims != null ? ims.getCurrentInputConnection() : null;
    }

    private static Field read(InputConnection ic) {
        if (ic == null) return null;
        try {
            ExtractedText et = ic.getExtractedText(new ExtractedTextRequest(), 0);
            if (et != null && et.text != null) {
                return new Field(et.text.toString(), et.selectionStart, et.selectionEnd, Math.max(0, et.startOffset));
            }
            CharSequence left = ic.getTextBeforeCursor(READ_CHARS, 0);
            CharSequence right = ic.getTextAfterCursor(READ_CHARS, 0);
            if (left == null && right == null) return null;
            CharSequence sel = ic.getSelectedText(0);
            String l = left != null ? left.toString() : "";
            String s = sel != null ? sel.toString() : "";
            return new Field(l + s + (right != null ? right : ""), l.length(), l.length() + s.length(), -1);
        } catch (Throwable t) {
            return null;
        }
    }

    private static void copyForPaste(String text) {
        Context ctx = BramsHook.resolveIms(null);
        if (ctx == null) return;
        try {
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("GBrams", text));
            Toast.makeText(ctx, "Nếu chữ chưa đổi, hãy dán vào ô nhập: kết quả đã được chép sẵn.", Toast.LENGTH_LONG).show();
        } catch (Throwable ignore) {}
    }
}
