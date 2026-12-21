package com.example.campuspay;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class CreditTextTest {

    @Test
    public void singularUsesCredit() {
        assertEquals("1 credit", CreditText.amount(1));
        assertEquals("credit", CreditText.unit(1));
    }

    @Test
    public void pluralAndZeroUseCredits() {
        assertEquals("0 credits", CreditText.amount(0));
        assertEquals("2 credits", CreditText.amount(2));
        assertEquals("1,000 credits", CreditText.amount(1000));
        assertEquals("credits", CreditText.unit(0));
    }

    @Test
    public void standaloneLabelsKeepCapitalizedUnit() {
        assertEquals("1 Credit", CreditText.amountCapitalized(1));
        assertEquals("2 Credits", CreditText.amountCapitalized(2));
        assertEquals("Credit", CreditText.unitCapitalized(1));
        assertEquals("Credits", CreditText.unitCapitalized(2));
    }
}
