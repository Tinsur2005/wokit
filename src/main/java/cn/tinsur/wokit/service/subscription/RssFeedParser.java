package cn.tinsur.wokit.service.subscription;

import cn.tinsur.wokit.exception.ServiceException;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.parser.Parser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 轻量 RSS 2.0 / Atom 1.0 解析器。
 * 不额外引入 Rome，用 Jsoup XML 解析器兼容常见 feed 字段。
 *
 * @author Tinsur
 */
@Component
public class RssFeedParser {

    private static final Pattern XML_ENCODING =
            Pattern.compile("<\\?xml[^>]*encoding=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern CONTENT_TYPE_CHARSET =
            Pattern.compile("charset=([^;\\s]+)", Pattern.CASE_INSENSITIVE);

    @Autowired
    private SubscriptionUrlGuard urlGuard;

    @Autowired
    private SubscriptionHtmlSanitizer sanitizer;

    public RssFeed parse(byte[] body, String contentType, URI sourceUri) {
        String xml = decode(body, contentType);
        if (xml.isBlank()) {
            throw new ServiceException("RSS 内容为空");
        }
        Document document = Jsoup.parse(xml, "", Parser.xmlParser());
        Element rss = document.getElementsByTag("rss").first();
        Element channel = document.getElementsByTag("channel").first();
        Element feed = document.getElementsByTag("feed").first();

        if (rss == null && feed == null && channel == null) {
            throw new ServiceException("该地址不是有效的 RSS/Atom 订阅源");
        }

        if (feed != null && rss == null) {
            return parseAtom(feed, sourceUri);
        }
        return parseRss(channel, document, sourceUri);
    }

    private RssFeed parseRss(Element channel, Document document, URI sourceUri) {
        if (channel == null) {
            throw new ServiceException("RSS 缺少 channel 节点");
        }
        String title = childText(channel, "title");
        String description = childText(channel, "description");
        String siteUrl = absoluteUrl(sourceUri, childText(channel, "link"));
        String iconUrl = absoluteUrl(sourceUri, firstDescendantText(channel, "image", "url"));
        if (iconUrl.isBlank()) {
            iconUrl = absoluteUrl(sourceUri, childText(document, "icon"));
        }

        List<Element> itemElements = channel.getElementsByTag("item");
        if (itemElements.isEmpty()) {
            itemElements = document.getElementsByTag("item");
        }
        List<RssFeedItem> items = new ArrayList<>();
        for (Element item : itemElements) {
            String itemTitle = childText(item, "title");
            String link = absoluteUrl(sourceUri, childText(item, "link"));
            String guid = childText(item, "guid");
            String descriptionHtml = childText(item, "description");
            String contentHtml = firstChildTextByLocalName(item, "encoded");
            if (contentHtml.isBlank()) {
                contentHtml = descriptionHtml;
            }
            String author = firstNonBlank(
                    firstChildTextByLocalName(item, "creator"),
                    childText(item, "author"),
                    childText(item, "dc:creator")
            );
            String category = firstChildText(item, "category");
            String coverUrl = feedCover(item, contentHtml, sourceUri);
            Date publishedAt = parseDate(firstNonBlank(
                    childText(item, "pubDate"),
                    childText(item, "published"),
                    childText(item, "updated"),
                    childText(item, "date")
            ));
            Date updatedAt = parseDate(firstNonBlank(
                    childText(item, "updated"),
                    childText(item, "modified"),
                    childText(item, "pubDate")
            ));
            String key = firstNonBlank(guid, link);
            if (key.isBlank()) {
                key = "rss:" + urlGuard.sha1(itemTitle + "|" + publishedAt + "|" + descriptionHtml);
            }
            items.add(new RssFeedItem(
                    key,
                    cleanTitle(itemTitle),
                    link,
                    descriptionHtml,
                    contentHtml,
                    sanitizer.text(author),
                    coverUrl,
                    sanitizer.text(category),
                    publishedAt,
                    updatedAt
            ));
        }
        return new RssFeed(
                cleanTitle(title),
                sanitizer.text(description),
                siteUrl,
                iconUrl,
                items
        );
    }

    private RssFeed parseAtom(Element feed, URI sourceUri) {
        String title = childText(feed, "title");
        String description = firstNonBlank(childText(feed, "subtitle"), childText(feed, "summary"));
        String siteUrl = atomLink(feed, "alternate");
        String iconUrl = absoluteUrl(sourceUri, firstNonBlank(childText(feed, "icon"), childText(feed, "logo")));

        List<Element> entryElements = feed.getElementsByTag("entry");
        List<RssFeedItem> items = new ArrayList<>();
        for (Element entry : entryElements) {
            String itemTitle = childText(entry, "title");
            String link = atomLink(entry, "alternate");
            String id = childText(entry, "id");
            String summaryHtml = childText(entry, "summary");
            String contentHtml = childText(entry, "content");
            if (contentHtml.isBlank()) {
                contentHtml = summaryHtml;
            }
            Element authorElement = entry.getElementsByTag("author").first();
            String author = authorElement == null ? "" : childText(authorElement, "name");
            String category = "";
            Element categoryElement = entry.getElementsByTag("category").first();
            if (categoryElement != null) {
                category = categoryElement.attr("label");
                if (category.isBlank()) category = categoryElement.attr("term");
            }
            String coverUrl = feedCover(entry, contentHtml, sourceUri);
            Date publishedAt = parseDate(firstNonBlank(
                    childText(entry, "published"),
                    childText(entry, "updated")
            ));
            Date updatedAt = parseDate(childText(entry, "updated"));
            String key = firstNonBlank(id, link);
            if (key.isBlank()) {
                key = "atom:" + urlGuard.sha1(itemTitle + "|" + publishedAt + "|" + summaryHtml);
            }
            items.add(new RssFeedItem(
                    key,
                    cleanTitle(itemTitle),
                    link,
                    summaryHtml,
                    contentHtml,
                    sanitizer.text(author),
                    coverUrl,
                    sanitizer.text(category),
                    publishedAt,
                    updatedAt
            ));
        }
        return new RssFeed(
                cleanTitle(title),
                sanitizer.text(description),
                siteUrl,
                iconUrl,
                items
        );
    }

    private String atomLink(Element parent, String preferredRel) {
        Element preferred = null;
        for (Element link : parent.getElementsByTag("link")) {
            String rel = link.attr("rel");
            String href = link.attr("href");
            if (href.isBlank()) continue;
            if (preferredRel.equalsIgnoreCase(rel) || (rel.isBlank() && preferred == null)) {
                preferred = link;
                if (preferredRel.equalsIgnoreCase(rel)) break;
            }
        }
        if (preferred == null) {
            for (Element link : parent.getElementsByTag("link")) {
                if (!link.attr("href").isBlank()) {
                    preferred = link;
                    break;
                }
            }
        }
        return preferred == null ? "" : preferred.attr("href");
    }

    private String feedCover(Element element, String contentHtml, URI sourceUri) {
        Element enclosure = element.getElementsByTag("enclosure").first();
        if (enclosure != null && !enclosure.attr("url").isBlank()) {
            return absoluteUrl(sourceUri, enclosure.attr("url"));
        }
        for (Element media : element.getAllElements()) {
            if (localName(media.tagName()).equals("content") && !media.attr("url").isBlank()) {
                return absoluteUrl(sourceUri, media.attr("url"));
            }
        }
        Document fragment = Jsoup.parseBodyFragment(contentHtml == null ? "" : contentHtml, sourceUri.toString());
        Element img = fragment.selectFirst("img[src]");
        return img == null ? "" : img.absUrl("src");
    }

    private String absoluteUrl(URI sourceUri, String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        try {
            return sourceUri.resolve(value.trim()).toString();
        } catch (IllegalArgumentException e) {
            return value.trim();
        }
    }

    private String childText(Element parent, String tag) {
        if (parent == null) return "";
        Element element = parent.getElementsByTag(tag).first();
        return element == null ? "" : element.text().trim();
    }

    private String firstChildText(Element parent, String tag) {
        return childText(parent, tag);
    }

    private String firstDescendantText(Element parent, String outerTag, String innerTag) {
        Element outer = parent.getElementsByTag(outerTag).first();
        return outer == null ? "" : childText(outer, innerTag);
    }

    private String firstChildTextByLocalName(Element parent, String name) {
        for (Element element : parent.getAllElements()) {
            if (localName(element.tagName()).equals(name)) {
                String text = element.text().trim();
                if (!text.isEmpty()) return text;
            }
        }
        return "";
    }

    private String localName(String tagName) {
        if (tagName == null) return "";
        String lower = tagName.toLowerCase(Locale.ROOT);
        int colon = lower.indexOf(':');
        return colon >= 0 ? lower.substring(colon + 1) : lower;
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) return value;
        }
        return "";
    }

    private String cleanTitle(String value) {
        if (value == null) return "";
        return value.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
    }

    private Date parseDate(String value) {
        if (value == null || value.isBlank()) return null;
        String trimmed = value.trim();
        try {
            return Date.from(Instant.parse(trimmed));
        } catch (DateTimeParseException ignored) {
        }
        try {
            return Date.from(OffsetDateTime.parse(trimmed).toInstant());
        } catch (DateTimeParseException ignored) {
        }
        try {
            return Date.from(ZonedDateTime.parse(trimmed).toInstant());
        } catch (DateTimeParseException ignored) {
        }
        try {
            return Date.from(LocalDateTime.parse(trimmed).atZone(ZoneId.systemDefault()).toInstant());
        } catch (DateTimeParseException ignored) {
        }
        try {
            return Date.from(LocalDate.parse(trimmed).atStartOfDay(ZoneId.systemDefault()).toInstant());
        } catch (DateTimeParseException ignored) {
        }
        try {
            return Date.from(ZonedDateTime.parse(trimmed, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant());
        } catch (DateTimeParseException ignored) {
        }
        String[] patterns = {
                "EEE, dd MMM yyyy HH:mm:ss Z",
                "EEE, dd MMM yyyy HH:mm:ss z",
                "dd MMM yyyy HH:mm:ss Z",
                "yyyy-MM-dd HH:mm:ss"
        };
        for (String pattern : patterns) {
            try {
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH);
                return Date.from(ZonedDateTime.parse(trimmed, formatter).toInstant());
            } catch (DateTimeParseException ignored) {
            }
        }
        return null;
    }

    private String decode(byte[] body, String contentType) {
        if (body == null || body.length == 0) return "";
        if (body.length >= 3 && body[0] == (byte) 0xEF && body[1] == (byte) 0xBB && body[2] == (byte) 0xBF) {
            return new String(body, 3, body.length - 3, StandardCharsets.UTF_8);
        }
        byte[] prefix = new byte[Math.min(body.length, 200)];
        System.arraycopy(body, 0, prefix, 0, prefix.length);
        String head = new String(prefix, StandardCharsets.UTF_8);
        String charset = null;
        Matcher xmlMatcher = XML_ENCODING.matcher(head);
        if (xmlMatcher.find()) {
            charset = xmlMatcher.group(1);
        }
        if (charset == null && contentType != null) {
            Matcher typeMatcher = CONTENT_TYPE_CHARSET.matcher(contentType);
            if (typeMatcher.find()) {
                charset = typeMatcher.group(1);
            }
        }
        if (charset != null) {
            try {
                return new String(body, Charset.forName(charset.trim()));
            } catch (Exception ignored) {
            }
        }
        return new String(body, StandardCharsets.UTF_8);
    }
}
