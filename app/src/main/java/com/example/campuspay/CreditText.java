package com.example.campuspay;

import java.text.NumberFormat;
import java.util.Locale;

/**
 * Formats whole Campus Credits with correct singular and plural wording.
 * Kept in one place so "1 credit" never turns into "1 credits".
 */
public final class CreditText {

    private CreditText() {
        // no instances
    }

    /** Sentence style: "1 credit", "530 credits". */
    public static String amount(long credits) {
        return number(credits) + " " + unit(credits);
    }

    /** Standalone balance style: "1 Credit", "530 Credits". */
    public static String amountCapitalized(long credits) {
        return number(credits) + " " + unitCapitalized(credits);
    }

    /** Sentence style unit for layouts with a separate label. */
    public static String unit(long credits) {
        return credits == 1 ? "credit" : "credits";
    }

    /** Standalone unit label: "Credit" or "Credits". */
    public static String unitCapitalized(long credits) {
        return credits == 1 ? "Credit" : "Credits";
    }

    /** Digits only, grouped for readability: "1,000". */
    public static String number(long credits) {
        return NumberFormat.getIntegerInstance(Locale.US).format(credits);
    }
}
