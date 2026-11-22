package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Behavior tests for persona-distillation dialogue sample rules. */
public class PersonaDialogueTextTest {

    private static String repeat(char ch, int count) {
        StringBuilder sb = new StringBuilder(count);
        for (int i = 0; i < count; i++) sb.append(ch);
        return sb.toString();
    }

    @Test
    public void nullAndBlankMessagesBecomeEmpty() {
        assertEquals("", PersonaDialogueText.stripInternalMarkers(null));
        assertEquals("", PersonaDialogueText.stripInternalMarkers("   "));
    }

    @Test
    public void markersCutAtTheFirstDoubleAt() {
        assertEquals("hi", PersonaDialogueText.stripInternalMarkers("hi @@THINKING x"));
        assertEquals("a", PersonaDialogueText.stripInternalMarkers("a@@b@@c"));
        assertEquals("", PersonaDialogueText.stripInternalMarkers("@@start"));
    }

    @Test
    public void singleAtAndOuterSpacesAreHandled() {
        assertEquals("a @ b", PersonaDialogueText.stripInternalMarkers("a @ b"));
        assertEquals("hello", PersonaDialogueText.stripInternalMarkers("  hello  "));
        assertEquals("text", PersonaDialogueText.stripInternalMarkers(" text @@ more"));
    }

    @Test
    public void fiveMessagesAreEnough() {
        assertFalse(PersonaDialogueText.hasEnough(4, 0));
        assertFalse(PersonaDialogueText.hasEnough(3, 1));
        assertTrue(PersonaDialogueText.hasEnough(5, 0));
        assertTrue(PersonaDialogueText.hasEnough(3, 2));
        assertTrue(PersonaDialogueText.hasEnough(0, 5));
    }

    @Test
    public void shortDialogueIsKeptVerbatim() {
        String shortText = "我: hi\nAI: hello\n";
        assertEquals(shortText, PersonaDialogueText.cap(shortText));
        assertTrue(PersonaDialogueText.cap("").isEmpty());
        assertTrue(PersonaDialogueText.cap(null).isEmpty());
    }

    @Test
    public void exactLimitIsKept() {
        String atLimit = repeat('x', 120000);
        assertEquals(atLimit, PersonaDialogueText.cap(atLimit));
    }

    @Test
    public void oversizedDialogueKeepsTheTailWithPrefix() {
        String oversized = "A" + repeat('B', 120000);
        String capped = PersonaDialogueText.cap(oversized);
        assertTrue(capped.startsWith("（较早的对话已省略）\n"));
        assertEquals("（较早的对话已省略）\n".length() + 120000, capped.length());
        assertEquals(repeat('B', 120000), capped.substring("（较早的对话已省略）\n".length()));
        assertFalse(capped.startsWith("A"));
    }
}