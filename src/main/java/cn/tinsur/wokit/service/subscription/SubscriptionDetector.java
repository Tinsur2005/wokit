package cn.tinsur.wokit.service.subscription;

import cn.tinsur.wokit.exception.ServiceException;
import cn.tinsur.wokit.pojo.vo.SubscriptionPreviewVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 数据源识别：优先识别 MerinDocs 原生协议，否则按 RSS/Atom 处理。
 *
 * @author Tinsur
 */
@Slf4j
@Component
public class SubscriptionDetector {

    public static final int TYPE_RSS = 1;
    public static final int TYPE_MERINDOCS = 2;
    public static final int TYPE_WORDPRESS = 3;
    public static final int TYPE_HALO = 4;

    @Autowired
    private MerinDocsGateway merinDocsGateway;

    @Autowired
    private SubscriptionRssGateway rssGateway;

    @Autowired
    private SubscriptionUrlGuard urlGuard;

    public SubscriptionPreviewVO detect(String rawUrl, Integer expectedType) {
        try {
            return doDetect(rawUrl, expectedType);
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            log.error("订阅检测异常", e);
            throw new ServiceException("订阅检测失败，请检查订阅地址或站点是否可以访问");
        }
    }

    private SubscriptionPreviewVO doDetect(String rawUrl, Integer expectedType) {
        String url = rawUrl == null ? "" : rawUrl.trim();
        if (url.isBlank()) {
            throw new ServiceException("请填写订阅地址");
        }
        if (expectedType != null
                && expectedType != TYPE_RSS
                && expectedType != TYPE_MERINDOCS
                && expectedType != TYPE_WORDPRESS
                && expectedType != TYPE_HALO) {
            throw new ServiceException("不支持的订阅类型");
        }

        if (expectedType == TYPE_HALO) {
            return detectHalo(url);
        }

        if (expectedType == TYPE_WORDPRESS) {
            String feedUrl = wordpressFeedUrl(url);
            try {
                RssFetchResult result = rssGateway.fetch(feedUrl, null, null);
                if (result.feed() == null) {
                    throw new ServiceException("RSS 内容为空");
                }
                return toPreview(result.feed(), feedUrl, TYPE_WORDPRESS, "WordPress");
            } catch (ServiceException e) {
                throw new ServiceException("WordPress 订阅不可用，请先到 WordPress 后台开启 RSS 订阅开关，"
                        + "或检查站点是否可以正常访问");
            }
        }

        ServiceException merinError = null;
        if (expectedType == null || expectedType == TYPE_MERINDOCS) {
            try {
                MerinDocsManifest manifest = merinDocsGateway.probe(url);
                return toPreview(manifest);
            } catch (ServiceException e) {
                merinError = e;
                if (expectedType != null && expectedType == TYPE_MERINDOCS) {
                    throw e;
                }
            }
        }

        if (expectedType == null || expectedType == TYPE_RSS) {
            try {
                RssPreview result = fetchRssPreview(url);
                if (result.fetchResult().feed() == null) {
                    throw new ServiceException("RSS 内容为空");
                }
                return toPreview(result.fetchResult().feed(), result.url(), TYPE_RSS, "RSS");
            } catch (ServiceException e) {
                if (expectedType != null && expectedType == TYPE_RSS) {
                    throw e;
                }
                String detail = merinError == null ? e.getMessage() : merinError.getMessage() + "；" + e.getMessage();
                throw new ServiceException("无法识别该订阅地址：" + detail);
            }
        }

        throw new ServiceException("不支持的订阅类型");
    }

    private RssPreview fetchRssPreview(String url) {
        try {
            return new RssPreview(rssGateway.fetch(url, null, null), urlGuard.normalize(url).toString());
        } catch (ServiceException first) {
            String discovered = rssGateway.discover(url);
            return new RssPreview(rssGateway.fetch(discovered, null, null), discovered);
        }
    }

    private record RssPreview(RssFetchResult fetchResult, String url) {
    }

    /**
     * Halo 默认订阅地址：/feed.xml、/rss.xml；也允许直接填写分类、标签或作者的完整订阅地址。
     */
    private SubscriptionPreviewVO detectHalo(String rawUrl) {
        List<String> candidates = haloFeedCandidates(rawUrl);
        for (String candidate : candidates) {
            try {
                RssFetchResult result = rssGateway.fetch(candidate, null, null);
                if (result.feed() != null) {
                    return toPreview(result.feed(), candidate, TYPE_HALO, "Halo");
                }
            } catch (Exception ignored) {
                // 依次尝试下一个 Halo 订阅地址
            }
        }
        throw new ServiceException("Halo 订阅不可用，请先安装并启用 Halo 的 RSS 订阅插件；"
                + "如果自行修改过订阅源地址，请填写完整正确的订阅地址");
    }

    private List<String> haloFeedCandidates(String rawUrl) {
        URI normalized = urlGuard.normalize(rawUrl);
        String path = normalized.getPath() == null ? "" : normalized.getPath();
        path = path.replaceAll("/+$", "");
        String lower = path.toLowerCase(Locale.ROOT);
        List<String> candidates = new ArrayList<>();
        if (lower.endsWith(".xml") || lower.contains("/feed/")) {
            candidates.add(normalized.toString());
            return candidates;
        }
        if (!path.isBlank()) {
            candidates.add(normalized.toString());
        }
        addHaloFeed(candidates, normalized, path, "/feed.xml");
        addHaloFeed(candidates, normalized, path, "/rss.xml");
        return candidates;
    }

    private void addHaloFeed(List<String> candidates, URI base, String basePath, String suffix) {
        try {
            String targetPath = (basePath == null ? "" : basePath) + suffix;
            String url = new URI(base.getScheme(), null, base.getHost(), base.getPort(),
                    targetPath, null, null).toString();
            if (!candidates.contains(url)) {
                candidates.add(url);
            }
        } catch (URISyntaxException ignored) {
            // 忽略无法拼接的候选地址
        }
    }

    /**
     * WordPress 默认订阅地址为站点根地址 + /feed；用户直接填写 Feed 地址时保持原路径。
     */
    private String wordpressFeedUrl(String rawUrl) {
        URI normalized = urlGuard.normalize(rawUrl);
        String query = normalized.getQuery();
        if (query != null && query.toLowerCase().contains("feed=")) {
            return normalized.toString();
        }
        String path = normalized.getPath() == null ? "" : normalized.getPath();
        path = path.replaceAll("/+$", "");
        if (path.isBlank()) {
            path = "/feed";
        } else if (!path.toLowerCase().matches(".*/feed(?:/.*)?")) {
            path = path + "/feed";
        }
        try {
            return new URI(normalized.getScheme(), null, normalized.getHost(), normalized.getPort(),
                    path, null, null).toString();
        } catch (URISyntaxException e) {
            throw new ServiceException("WordPress 订阅地址格式不正确");
        }
    }

    private SubscriptionPreviewVO toPreview(MerinDocsManifest manifest) {
        SubscriptionPreviewVO preview = new SubscriptionPreviewVO();
        preview.setType(TYPE_MERINDOCS);
        preview.setTypeName("MerinDocs");
        preview.setUrl(manifest.baseUrl());
        preview.setSiteUrl(manifest.baseUrl());

        var site = manifest.data().path("site");
        String title = site.path("title").asText("MerinDocs");
        preview.setName(title);
        preview.setDescription(site.path("description").asText(""));
        preview.setDocCount(site.path("docCount").asLong(0));
        preview.setCategoryCount(site.path("categoryCount").asLong(0));
        preview.setItemCount(site.path("docCount").asLong(0));
        preview.setIconUrl(manifest.baseUrl() + "/favicon.ico");
        return preview;
    }

    private SubscriptionPreviewVO toPreview(RssFeed feed, String feedUrl, int type, String typeName) {
        SubscriptionPreviewVO preview = new SubscriptionPreviewVO();
        preview.setType(type);
        preview.setTypeName(typeName);
        preview.setUrl(feedUrl);
        preview.setSiteUrl(feed.siteUrl());
        preview.setDescription(feed.description());
        preview.setIconUrl(feed.iconUrl());
        preview.setItemCount((long) feed.items().size());

        String name = feed.title();
        if (name == null || name.isBlank()) {
            try {
                URI uri = URI.create(feedUrl);
                name = uri.getHost();
            } catch (Exception ignored) {
                name = "RSS 订阅";
            }
        }
        preview.setName(name);

        Date latest = null;
        for (RssFeedItem item : feed.items()) {
            Date date = item.updatedAt() != null ? item.updatedAt() : item.publishedAt();
            if (date != null && (latest == null || date.after(latest))) {
                latest = date;
            }
        }
        preview.setLatestAt(latest);
        return preview;
    }
}
