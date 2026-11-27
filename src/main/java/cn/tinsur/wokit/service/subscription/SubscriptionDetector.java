package cn.tinsur.wokit.service.subscription;

import cn.tinsur.wokit.exception.ServiceException;
import cn.tinsur.wokit.pojo.vo.SubscriptionPreviewVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Date;

/**
 * 数据源识别：优先识别 MerinDocs 原生协议，否则按 RSS/Atom 处理。
 *
 * @author Tinsur
 */
@Component
public class SubscriptionDetector {

    public static final int TYPE_RSS = 1;
    public static final int TYPE_MERINDOCS = 2;

    @Autowired
    private MerinDocsGateway merinDocsGateway;

    @Autowired
    private SubscriptionRssGateway rssGateway;

    @Autowired
    private SubscriptionUrlGuard urlGuard;

    public SubscriptionPreviewVO detect(String rawUrl, Integer expectedType) {
        String url = rawUrl == null ? "" : rawUrl.trim();
        if (url.isBlank()) {
            throw new ServiceException("请填写订阅地址");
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
                return toPreview(result.fetchResult().feed(), result.url());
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

    private SubscriptionPreviewVO toPreview(RssFeed feed, String feedUrl) {
        SubscriptionPreviewVO preview = new SubscriptionPreviewVO();
        preview.setType(TYPE_RSS);
        preview.setTypeName("RSS");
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
