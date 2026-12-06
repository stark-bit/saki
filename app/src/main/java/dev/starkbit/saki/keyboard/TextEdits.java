package dev.starkbit.saki.keyboard;

import android.view.inputmethod.EditorInfo;

public final class TextEdits {
    private TextEdits() {}

    public static int deleteLength(CharSequence before) {
        if (before == null || before.length() == 0) return 0;
        int end = before.length();
        if (!Character.isLetterOrDigit(before.charAt(end - 1))) {
            return Character.charCount(Character.codePointBefore(before, end));
        }
        int i = end;
        while (i > 0 && (Character.isLetterOrDigit(before.charAt(i - 1)) || isApostropheInWord(before, i - 1))) i--;
        return end - i;
    }

    private static boolean isApostropheInWord(CharSequence text, int index) {
        char c = text.charAt(index);
        return (c == '\'' || c == '\u2019') && index > 0 && Character.isLetterOrDigit(text.charAt(index - 1));
    }

    public static String bulletInsert(CharSequence charBefore) {
        boolean atLineStart =
                charBefore == null || charBefore.length() == 0 || charBefore.charAt(charBefore.length() - 1) == '\n';
        return atLineStart ? "- " : "\n- ";
    }

    public static int enterAction(int imeOptions) {
        if ((imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0) return EditorInfo.IME_ACTION_NONE;
        int action = imeOptions & EditorInfo.IME_MASK_ACTION;
        return action == EditorInfo.IME_ACTION_UNSPECIFIED ? EditorInfo.IME_ACTION_NONE : action;
    }
}
