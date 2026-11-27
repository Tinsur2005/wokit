package cn.tinsur.wokit.service.subscription;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Component;

import java.net.URI;

/**
 * 订阅 HTML 清洗：统一去掉脚本和事件属性，并把站内相对图片/链接补成绝对地址。
 *
 * @author Tinsur
 */
@Component
public class SubscriptionHtmlSanitizer {

    private final Safelist safelist;

    public SubscriptionHtmlSanitizer() {
        safelist = new Safelist()
                .addTags(
                        "a", "b", "strong", "i", "em", "u", "s", "p", "div", "span", "br",
                        "ul", "ol", "li", "h1", "h2", "h3", "h4", "h5", "h6",
                        "pre", "code", "blockquote", "hr", "del", "ins",
                        "table", "thead", "tbody", "tfoot", "tr", "th", "td", "caption",
                        "img", "figure", "figcaption", "details", "summary", "mark",
                        "input", "section", "article"
                )
                .addAttributes(":all", "class", "id")
                .addAttributes("a", "href", "title")
                .addAttributes("img", "src", "alt", "title", "width", "height")
                .addAttributes("input", "type", "checked", "disabled")
                .addAttributes("pre", "data-lang")
                .addProtocols("a", "href", "http", "https", "mailto")
                .addProtocols("img", "src", "http", "https")
                .addEnforcedAttribute("a", "rel", "noopener noreferrer")
                .addEnforcedAttribute("a", "target", "_blank");
    }

    public String clean(String html, String baseUrl) {
        if (html == null || html.isBlank()) {
            return "";
        }
        Document.OutputSettings outputSettings = new Document.OutputSettings().prettyPrint(false);
        String cleaned = Jsoup.clean(html, baseUrl == null ? "" : baseUrl, safelist, outputSettings);
        Document fragment = Jsoup.parseBodyFragment(cleaned, baseUrl == null ? "" : baseUrl);
        for (Element img : fragment.select("img[src]")) {
            String src = img.attr("src");
            if (src.startsWith("#") || src.startsWith("data:")) {
                img.removeAttr("src");
                continue;
            }
            String absolute = img.absUrl("src");
            if (!absolute.isBlank()) {
                img.attr("src", absolute);
            }
        }
        for (Element a : fragment.select("a[href]")) {
            String href = a.attr("href");
            if (href.startsWith("#")) {
                continue;
            }
            String absolute = a.absUrl("href");
            if (!absolute.isBlank()) {
                a.attr("href", absolute);
            }
        }
        fragment.outputSettings(outputSettings);
        return fragment.body().html();
    }

    public String clean(String html, URI baseUri) {
        return clean(html, baseUri == null ? "" : baseUri.toString());
    }

    public String text(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        return Jsoup.parseBodyFragment(html).text().trim();
    }
}
