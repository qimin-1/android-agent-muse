package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Behavior tests for the call-mode system prompt extracted from MainActivity. */
public class CallModePromptTest {

    @Test
    public void outsideACallTheHintIsEmpty() {
        assertEquals("", CallModePrompt.hint(false));
    }

    @Test
    public void activeCallKeepsTheSpokenStyleRules() {
        String text = CallModePrompt.hint(true);
        assertTrue(text.startsWith("【Voice call in progress: the user is **listening**, not reading"));
        assertTrue(text.contains("Answer in plain, colloquial language: short and direct"));
        assertTrue(text.contains("Don't read out item by item whatever is already visible on screen"));
        assertTrue(text.contains("leave all of that to the system"));
        assertTrue(text.contains("For now just answer clearly, and answer fast."));
    }

    @Test
    public void activeCallAppendsTheShoppingMethodAfterTheHint() {
        String text = CallModePrompt.hint(true);
        int hintAt = text.indexOf("【Voice call in progress");
        int shopAt = text.indexOf("【Follow this method whenever you help the user pick something to buy");
        assertTrue("shopping method must follow the call hint", shopAt > hintAt);
        assertTrue(text.contains("Every item is mandatory"));
    }

    @Test
    public void shoppingMethodKeepsAllNineMandatorySteps() {
        String text = CallModePrompt.hint(true);
        for (String step : new String[]{"①", "②", "③", "④", "⑤", "⑥", "⑦", "⑧", "⑨"}) {
            assertTrue("missing step " + step, text.contains(step));
        }
        assertTrue(text.contains("Search at least 3 different keywords"));
        assertTrue(text.contains("open the detail page of at least 5 of them"));
        assertTrue(text.contains("never fill gaps by guessing or fabricating"));
        assertTrue(text.contains("wait for the user's confirmation"));
    }

    @Test
    public void shoppingMethodEndsAtTheFavoritesStep() {
        String text = CallModePrompt.hint(true);
        assertTrue(text.endsWith("keep the final candidates, and show them to the user "
                + "(you can also let the user open the favorites/cart page and pick themselves).\n"));
        assertFalse(text.contains("shopMethodBlock"));
    }
}