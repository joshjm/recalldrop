package io.github.joshjm.recalldrop;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.safety.Cleaner;
import org.jsoup.safety.Safelist;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

record CardHtml(String html, List<String> sounds, Map<String, String> images) {
    private static final Cleaner CLEANER = new Cleaner(new Safelist()
            .addTags("div", "span", "center", "p", "br", "hr", "b", "i", "u", "s", "strong", "em",
                    "font", "small", "big", "del", "ins", "sub", "sup", "mark", "ruby", "rt", "rp", "rb",
                    "h1", "h2", "h3", "h4", "h5", "h6", "main", "section", "article", "header", "footer",
                    "ul", "ol", "li", "dl", "dt", "dd", "pre", "code", "blockquote", "wbr", "bdi", "bdo",
                    "table", "caption", "thead", "tbody", "tfoot", "tr", "th", "td", "img", "figure", "figcaption",
                    "details", "summary")
            .addAttributes("details", "open")
            .addAttributes(":all", "class", "id", "style", "lang", "dir", "align", "title")
            .addAttributes("font", "face", "size", "color")
            .addAttributes("td", "rowspan", "colspan").addAttributes("th", "rowspan", "colspan")
            .addAttributes("img", "src", "width", "height", "alt"));

    static CardHtml prepare(String raw, String css, int ordinal, boolean night) {
        return prepare(raw, css, ordinal, night, null);
    }

    static CardHtml prepare(String raw, String css, int ordinal, boolean night, String question) {
        Document source = Jsoup.parse(raw);
        StringBuilder styles = new StringBuilder(css);
        for (Element style : source.select("style")) styles.append('\n').append(style.data());
        Document clean = clean(source);
        if (question != null && !removeQuestion(clean.body()) && repeatsFront(raw, question)) {
            clean = clean(Jsoup.parse(raw.substring(question.length())));
        }
        clean.outputSettings().prettyPrint(false);
        List<String> sounds = new ArrayList<>();
        clean.body().forEachNode(node -> {
            if (node instanceof TextNode text) text.text(Card.stripSounds(text.getWholeText(), sounds));
        });

        // Only generated image handles reach WebView. Never interpret a card URL as a document URI.
        Map<String, String> images = new HashMap<>();
        for (Element image : clean.select("img")) {
            String name = filename(image.attr("src"));
            if (name == null) {
                image.remove();
                continue;
            }
            String handle = "rd-image://card/" + images.size();
            images.put(handle, name);
            image.attr("src", handle);
        }
        String theme = night ? " nightMode night_mode" : "";
        String colors = night ? "color:#fff;background:#000" : "color:#000;background:#fff";
        String body = clean.body().html();
        if (clean.body().text().isEmpty() && images.isEmpty()) {
            body = sounds.isEmpty() ? "No displayable content. Open this card in AnkiDroid." : "Listen to the audio";
        }
        String html = "<!doctype html><html class=\"android mobile" + theme + "\"><head>"
                + "<meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
                + "<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; style-src 'unsafe-inline'; "
                + "img-src rd-image:; base-uri 'none'; form-action 'none'\">"
                + "<style>body{margin:0;padding:12px 8px;font:20px sans-serif;text-align:center;" + colors + "}"
                + "#qa{overflow-wrap:anywhere}img{height:auto}rt{font-size:50%}"
                + ":where(.cloze){color:" + (night ? "#5586cd" : "#175ca9") + ";font-weight:bold}\n"
                + styles.toString().replace("<", "\\3c ") + "\n</style>"
                + "<style>img,table{max-width:100%!important}pre{white-space:pre-wrap}</style></head>"
                + "<body class=\"card card" + (ordinal + 1) + theme + "\"><div id=\"qa\">" + body
                + "</div></body></html>";
        return new CardHtml(html, sounds, images);
    }

    private static Document clean(Document source) {
        source.select("script,style,iframe,object,embed,template,svg,math,noscript").remove();
        return CLEANER.clean(source);
    }

    private static boolean repeatsFront(String raw, String question) {
        return !question.isEmpty() && raw.startsWith(question) && raw.length() > question.length()
                && (raw.charAt(question.length()) == '<' || Character.isWhitespace(raw.charAt(question.length())));
    }

    private static boolean removeQuestion(Element body) {
        for (Element separator : body.getElementsByTag("hr")) {
            if (!separator.id().equalsIgnoreCase("answer")) continue;
            // Remove preceding siblings at each level, not the wrappers styling the answer.
            for (Node node = separator; node != body; node = node.parent()) {
                while (node.previousSibling() != null) node.previousSibling().remove();
            }
            separator.remove();
            return true;
        }
        return false;
    }

    private static String filename(String src) {
        try {
            String name = URLDecoder.decode(src.replace("+", "%2B"), "UTF-8");
            return MediaFolder.isFilename(name) ? name : null;
        } catch (IllegalArgumentException malformedEncoding) {
            return null;
        } catch (UnsupportedEncodingException impossible) {
            throw new AssertionError(impossible);
        }
    }
}
