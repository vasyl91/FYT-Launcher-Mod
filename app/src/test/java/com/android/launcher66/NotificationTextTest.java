package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

class NotificationTextTest {

    @Test
    void missingFieldsGiveEmptyTextsNeverNull() {
        NotificationText t = NotificationText.of(null, null, null, null, null, null, null);
        assertEquals("", t.title);
        assertEquals("", t.text);
        assertEquals("", t.fullText);
        assertFalse(t.title.contains("null"));
    }

    @Test
    void theTitleIsTheConversationsElseTheTitle() {
        assertEquals("Family", NotificationText.of("Family", "Anna", "Hi", null, null, null, null).title);
        assertEquals("Anna", NotificationText.of("  ", "Anna", "Hi", null, null, null, null).title);
    }

    @Test
    void theTextIsOnOneLineAndTheFullTextIsTheBigText() {
        NotificationText t = NotificationText.of(null, "Mail", "Short\nline", "The whole\nlong text", null, null, null);
        assertEquals("Short line", t.text);
        assertEquals("The whole\nlong text", t.fullText);
    }

    @Test
    void anInboxGivesItsFirstLineAndAllItsLines() {
        List<String> lines = Arrays.asList("one", " ", "two");
        NotificationText t = NotificationText.of(null, "3 new", null, null, null, lines, null);
        assertEquals("one", t.text);
        assertEquals("one\ntwo", t.fullText);
    }

    @Test
    void aConversationGivesItsLastMessageAndItsLastFive() {
        List<NotificationText.Message> messages = Arrays.asList(
                new NotificationText.Message("A", "1"), new NotificationText.Message("B", "2"),
                new NotificationText.Message(null, "3"), new NotificationText.Message("A", "4"),
                new NotificationText.Message("B", "5"), new NotificationText.Message("A", null),
                new NotificationText.Message("C", "6"));
        NotificationText t = NotificationText.of(null, "Group", "6 messages", null, null, null, messages);
        assertEquals("C: 6", t.text);
        assertEquals("B: 2\n3\nA: 4\nB: 5\nC: 6", t.fullText);
    }

    @Test
    void theSubTextIsTheLastChoiceAndATextThatRepeatsTheTitleIsLeftOut() {
        assertEquals("sub", NotificationText.of(null, "T", null, null, "sub", null, null).text);
        NotificationText same = NotificationText.of(null, "Same", "Same", null, null, null, null);
        assertEquals("", same.text);
        assertEquals("", same.fullText);
    }
}
