package io.github.joshjm.recalldrop;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class CardTest {
    @Test public void playsOnlyTheVisibleSideInOrder() {
        String front = "Listen [sound:one.mp3]";
        String back = front + "<hr id=\"answer\">Hola [sound:two words.mp3][sound:three.ogg]";
        Card.Face result = Card.face(Card.answerOnly(front, back));
        assertEquals("Hola", result.text());
        assertEquals(Arrays.asList("two words.mp3", "three.ogg"), result.sounds());
        assertEquals("<br>Again", Card.answerOnly(front, front + "<br>Again"));
        assertEquals("apple", Card.answerOnly("a", "apple"));
        assertEquals("Hello", Card.answerOnly("Hi", "Hello"));
    }

    @Test public void acceptsMixedTextAndRejectsEntireMalformedImport() {
        List<String[]> cards = Card.parse("\uFEFF hola | hello \r\n\nsí\tyes | yeah");
        assertArrayEquals(new String[]{"hola", "hello"}, cards.get(0));
        assertArrayEquals(new String[]{"sí", "yes | yeah"}, cards.get(1));
        assertThrows(IllegalArgumentException.class, () -> Card.parse("ok | fine\nbroken\t"));
        assertThrows(IllegalArgumentException.class, () -> Card.parse("   "));
    }

    @Test public void successfulReviewsSpaceOutAndAgainRestartsLearning() {
        Card first = new Card(1, -1, "q", "a", 0);
        Card next = new Card(1, -1, "q", "a", first.nextMinutes(3));
        assertTrue(next.nextMinutes(3) > first.nextMinutes(3));
        assertTrue(next.nextMinutes(2) < next.nextMinutes(3));
        assertTrue(next.nextMinutes(4) > next.nextMinutes(3));
        assertEquals(1, next.nextMinutes(1));
    }
}
