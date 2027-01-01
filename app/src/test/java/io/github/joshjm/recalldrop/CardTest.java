package io.github.joshjm.recalldrop;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class CardTest {
    @Test public void resolvesOnlySingleFilenamesRelativeToTheChosenTree() {
        String folder = "primary:AnkiDroid/collection.media";
        assertEquals(folder + "/朝顔 + 1.png", MediaFolder.childId(folder, "朝顔 + 1.png"));
        assertEquals("ABCD-1234:clip.mp3", MediaFolder.childId("ABCD-1234:", "clip.mp3"));
        for (String bad : List.of("", ".", "..", "../sound.mp3", "dir/name.png",
                "dir\\name.png", "content:clip", "file\0.png")) {
            assertThrows(IllegalArgumentException.class, () -> MediaFolder.childId(folder, bad));
        }
    }

    @Test public void preservesDeckLayoutAndRubyWithoutRepeatingQuestionAudio() {
        String question = "<b>Front</b>[sound:front.mp3]";
        String answer = question + "<hr id=answer><style>.word {color:blue}</style>"
                + "<div class=word><ruby>花<rt>はな</rt></ruby></div>"
                + "<img src='flower%20A+B.png'>[sound:a&amp;b.mp3]";
        CardHtml page = CardHtml.prepare(Card.answerOnly(question, answer), ".card2 {text-align:center}", 1, true);
        Document doc = Jsoup.parse(page.html());
        assertEquals("はな", doc.select("body.card.card2.nightMode #qa .word ruby rt").text());
        assertTrue(doc.select("style").first().data().contains(".card2 {text-align:center}"));
        assertTrue(doc.select("style").first().data().contains(".word {color:blue}"));
        assertEquals("flower A+B.png", page.images().get(doc.select("img").attr("src")));
        assertEquals(List.of("a&b.mp3"), page.sounds());
        assertFalse(doc.body().text().contains("Front"));
        assertFalse(doc.body().text().contains("[sound:"));
    }

    @Test public void keepsOnlyLocalImageFilenamesAndNonInteractiveMarkup() {
        String raw = "<meta http-equiv=refresh content='1'><script>[sound:hidden.mp3]</script>"
                + "<a href='https://example.org'>Text</a><iframe src='https://example.org'></iframe>"
                + "<img src='file:///tmp/x'><img src='content://example/a'><img src='%2e%2e%2Fother.png'>"
                + "<img src='https://example.org/test.png'><img src='local.png' onload='run()' srcset='remote.png'>";
        CardHtml page = CardHtml.prepare(raw, "</style><script>ignored()</script>", 0, false);
        Document doc = Jsoup.parse(page.html());
        assertTrue(doc.select("script,iframe,[href],[onload],[srcset],meta[http-equiv=refresh]").isEmpty());
        assertEquals("Text", doc.body().text());
        assertTrue(page.sounds().isEmpty());
        assertEquals(1, page.images().size());
        assertEquals("local.png", page.images().get(doc.select("img").attr("src")));
    }

    @Test public void preservesDisclosureStateAndStyledRunsWithoutScripts() {
        CardHtml page = CardHtml.prepare("<details><summary>Notes</summary>"
                + "<span style='text-decoration:overline'>High</span></details>"
                + "<details open ontoggle='run()'><summary>Hint</summary>Read on</details>", "", 0, false);
        Document doc = Jsoup.parse(page.html());
        assertEquals("Notes", doc.select("details:not([open]) > summary").text());
        assertEquals("Hint", doc.select("details[open] > summary").text());
        assertEquals("text-decoration:overline", doc.select("details span").attr("style"));
        assertTrue(doc.select("[ontoggle]").isEmpty());
    }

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

    @Test public void localReviewTimesKeepPartialHoursAndUseTheSchedulerCap() {
        Card learning = new Card(1, -1, "q", "a", 1440);
        assertEquals("28h 48m", learning.nextReview(2));
        assertEquals("2d", learning.nextReview(3));
        Card mature = new Card(1, -1, "q", "a", 180 * 1440);
        assertEquals("365d", mature.nextReview(4));
    }

    @Test public void ankiIntervalsStayInProviderOrderInsteadOfUsingLocalEstimates() {
        List<String> times = List.of("<1m", "6m", "10m", "3.5mo");
        Card anki = new Card(2, 0, "q", "a", 0, "", times);
        for (int ease = 1; ease <= 4; ease++) assertEquals(times.get(ease - 1), anki.nextReview(ease));
    }
}
