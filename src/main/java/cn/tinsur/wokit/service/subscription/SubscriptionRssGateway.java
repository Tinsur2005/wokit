package cn.tinsur.wokit.service.subscription;

import cn.tinsur.wokit.exception.ServiceException;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/**
 * RSS 抓取与站点自动发现。
 *
 * @author Tinsur
 */
@Component
public class SubscriptionRssGateway {

    @Autowired
    private SubscriptionUrlGuard urlGuard;

    @Autowired
    private SubscriptionHttpClient httpClient;

    @Autowired
    private RssFeedParser feedParser;

    public RssFetchResult fetch(String rawUrl, String etag, String lastModified) {
        URI uri = urlGuard.normalize(rawUrl);
        SubscriptionHttpResult result = httpClient.get(uri, etag, lastModified);
        if (result.notModified()) {
            return new RssFetchResult(null, etag, lastModified, true);
        }
        if (!result.success()) {
            throw new ServiceException("RSS 源返回异常状态：" + result.status());
        }
        RssFeed feed = feedParser.parse(result.body(), result.contentType(), result.uri());
        return new RssFetchResult(feed, result.etag(), result.lastModified(), false);
    }

    /**
     * 用户输入普通网页地址时，从 HTML 的 alternate link 或常见 feed 路径发现 RSS。
     */
    public String discover(String rawUrl) {
        URI input = urlGuard.normalize(rawUrl);
        SubscriptionHttpResult result = httpClient.get(input, null, null);
        if (!result.success()) {
            throw new ServiceException("RSS 地址无法访问：" + result.status());
        }
        String contentType = result.contentType() == null ? "" : result.contentType().toLowerCase();
        if (contentType.contains("xml") || contentType.contains("rss") || contentType.contains("atom")) {
            return input.toString();
        }

        String html = new String(result.body(), java.nio.charset.StandardCharsets.UTF_8);
        Document document = Jsoup.parse(html, input.toString());
        for (Element link : document.select("link")) {
            String rel = link.attr("rel").toLowerCase();
            String type = link.attr("type").toLowerCase();
            String href = link.attr("href");
            if (href.isBlank() || !rel.contains("alternate")) continue;
            if (type.contains("rss") || type.contains("atom") || type.contains("xml")) {
                return input.resolve(href).toString();
            }
        }

        List<URI> candidates = new ArrayList<>();
        candidates.add(input.resolve("/feed"));
        candidates.add(input.resolve("/rss.xml"));
        candidates.add(input.resolve("/atom.xml"));
        candidates.add(input.resolve("/index.xml"));
        for (URI candidate : candidates) {
            try {
                SubscriptionHttpResult candidateResult = httpClient.get(candidate, null, null);
                if (!candidateResult.success()) continue;
                feedParser.parse(candidateResult.body(), candidateResult.contentType(), candidateResult.uri());
                return candidate.toString();
            } catch (Exception ignored) {
                // 继续尝试下一个常见地址
            }
        }
        throw new ServiceException("没有在该网页中发现 RSS/Atom 订阅地址");
    }
}
