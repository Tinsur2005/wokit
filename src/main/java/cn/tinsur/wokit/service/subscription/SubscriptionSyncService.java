package cn.tinsur.wokit.service.subscription;

import cn.tinsur.wokit.exception.ServiceException;
import cn.tinsur.wokit.mapper.SubscriptionItemMapper;
import cn.tinsur.wokit.mapper.SubscriptionSourceMapper;
import cn.tinsur.wokit.pojo.entity.SubscriptionItem;
import cn.tinsur.wokit.pojo.entity.SubscriptionSource;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 订阅同步：RSS 条件抓取 + MerinDocs 原生目录同步。
 *
 * @author Tinsur
 */
@Service
public class SubscriptionSyncService {

    @Autowired
    private SubscriptionSourceMapper sourceMapper;

    @Autowired
    private SubscriptionItemMapper itemMapper;

    @Autowired
    private SubscriptionRssGateway rssGateway;

    @Autowired
    private MerinDocsGateway merinDocsGateway;

    @Autowired
    private SubscriptionUrlGuard urlGuard;

    @Autowired
    private SubscriptionHtmlSanitizer sanitizer;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${wokit.subscription.max-items:200}")
    private int maxItems;

    private final Map<Long, ReentrantLock> locks = new ConcurrentHashMap<>();

    public void sync(Long sourceId, Long userId) {
        SubscriptionSource source = sourceMapper.selectById(sourceId);
        if (source == null || !source.getUserId().equals(userId)) {
            throw new ServiceException("订阅源不存在或已被删除");
        }
        sync(source);
    }

    public void sync(SubscriptionSource source) {
        ReentrantLock lock = locks.computeIfAbsent(source.getId(), id -> new ReentrantLock());
        if (!lock.tryLock()) {
            throw new ServiceException("该订阅源正在同步，请稍后再试");
        }
        try {
            if (source.getSourceType() != null && source.getSourceType() == SubscriptionDetector.TYPE_MERINDOCS) {
                syncMerinDocs(source);
            } else {
                syncRss(source);
            }
        } finally {
            lock.unlock();
        }
    }

    public void syncAllEnabled() {
        List<SubscriptionSource> sources = sourceMapper.selectList(
                new LambdaQueryWrapper<SubscriptionSource>()
                        .eq(SubscriptionSource::getEnabled, 1)
                        .orderByAsc(SubscriptionSource::getSortOrder)
                        .orderByAsc(SubscriptionSource::getId));
        for (SubscriptionSource source : sources) {
            try {
                sync(source);
            } catch (Exception ignored) {
                // 单个订阅源失败不影响其他订阅源
            }
        }
    }

    private void syncRss(SubscriptionSource source) {
        Date startedAt = new Date();
        try {
            RssFetchResult result = rssGateway.fetch(source.getUrl(), source.getEtag(), source.getLastModified());
            if (result.notModified()) {
                markSuccess(source, startedAt, source.getEtag(), source.getLastModified());
                return;
            }
            RssFeed feed = result.feed();
            if (feed == null) {
                throw new ServiceException("RSS 内容为空");
            }

            ObjectNode meta = objectMapper.createObjectNode();
            meta.put("title", feed.title());
            meta.put("description", feed.description());
            meta.put("siteUrl", feed.siteUrl());
            meta.put("iconUrl", feed.iconUrl());
            source.setMetaJson(objectMapper.writeValueAsString(meta));
            if (source.getIconUrl() == null || source.getIconUrl().isBlank()) {
                source.setIconUrl(feed.iconUrl());
            }
            if (source.getName() == null || source.getName().isBlank()) {
                source.setName(feed.title());
            }

            boolean firstSync = source.getLastSuccessAt() == null;
            List<SubscriptionItem> existing = itemMapper.selectList(
                    new LambdaQueryWrapper<SubscriptionItem>()
                            .eq(SubscriptionItem::getSourceId, source.getId()));
            Map<String, SubscriptionItem> existingMap = new HashMap<>();
            for (SubscriptionItem item : existing) {
                existingMap.put(item.getItemHash(), item);
            }

            int index = 0;
            for (RssFeedItem feedItem : feed.items()) {
                if (index >= maxItems) break;
                String itemKey = feedItem.itemKey() == null ? "" : feedItem.itemKey();
                String itemHash = urlGuard.sha1(itemKey);
                String baseUrl = source.getUrl();
                String contentHtml = sanitizer.clean(feedItem.contentHtml(), baseUrl);
                String summary = sanitizer.text(feedItem.summaryHtml());
                if (summary.isBlank()) {
                    summary = sanitizer.text(contentHtml);
                }
                if (summary.length() > 1200) {
                    summary = summary.substring(0, 1200);
                }
                String contentHash = urlGuard.sha1(
                        nvl(feedItem.title()) + "|" + nvl(feedItem.link()) + "|" + nvl(contentHtml)
                                + "|" + nvl(feedItem.publishedAt()) + "|" + nvl(feedItem.updatedAt()));
                Date publishedAt = feedItem.publishedAt() != null ? feedItem.publishedAt() : feedItem.updatedAt();
                Date sourceUpdatedAt = feedItem.updatedAt() != null ? feedItem.updatedAt() : publishedAt;

                SubscriptionItem item = existingMap.get(itemHash);
                if (item == null) {
                    item = new SubscriptionItem();
                    item.setSourceId(source.getId());
                    item.setUserId(source.getUserId());
                    item.setItemKey(trim(itemKey, 512));
                    item.setItemHash(itemHash);
                    item.setItemType("article");
                    item.setFirstSeenAt(new Date());
                    item.setHasUpdate(firstSync && index >= 20 ? 0 : firstSync ? 0 : 1);
                    item.setReadAt(firstSync && index >= 20 ? new Date() : null);
                    itemMapper.insert(item);
                } else {
                    if (!nvl(contentHash).equals(nvl(item.getContentHash())) && item.getReadAt() != null) {
                        item.setReadAt(null);
                        item.setHasUpdate(1);
                    }
                }
                item.setTitle(trim(feedItem.title(), 500));
                item.setLink(trim(feedItem.link(), 1000));
                item.setSummary(summary);
                item.setContentHtml(trim(contentHtml, 500_000));
                item.setAuthor(trim(feedItem.author(), 200));
                item.setCoverUrl(trim(feedItem.coverUrl(), 1000));
                item.setCategory(trim(feedItem.category(), 200));
                item.setPublishedAt(publishedAt);
                item.setSourceUpdatedAt(sourceUpdatedAt);
                item.setContentHash(contentHash);
                itemMapper.updateById(item);
                index++;
            }

            pruneRssItems(source.getId());
            markSuccess(source, startedAt, result.etag(), result.lastModified());
        } catch (Exception e) {
            markFailure(source, startedAt, e);
            throw e instanceof ServiceException ? (ServiceException) e : new ServiceException("RSS 同步失败");
        }
    }

    private void syncMerinDocs(SubscriptionSource source) {
        Date startedAt = new Date();
        try {
            SubscriptionHttpResult result = merinDocsGateway.fetchCatalog(
                    source.getUrl(), source.getEtag(), source.getLastModified());
            if (result.notModified()) {
                markSuccess(source, startedAt, source.getEtag(), source.getLastModified());
                return;
            }
            JsonNode catalog = objectMapper.readTree(result.body());
            if (catalog == null || !catalog.has("docs")) {
                throw new ServiceException("MerinDocs 目录格式不正确");
            }
            source.setCatalogJson(objectMapper.writeValueAsString(catalog));
            JsonNode site = catalog.path("site");
            ObjectNode meta = objectMapper.createObjectNode();
            meta.set("site", site);
            meta.set("capabilities", catalog.path("capabilities"));
            meta.put("generatedAt", catalog.path("generatedAt").asText(""));
            source.setMetaJson(objectMapper.writeValueAsString(meta));
            if (source.getName() == null || source.getName().isBlank()) {
                source.setName(site.path("title").asText("MerinDocs"));
            }
            source.setIconUrl(source.getUrl() + "/favicon.ico");

            boolean firstSync = source.getLastSuccessAt() == null;
            List<SubscriptionItem> existing = itemMapper.selectList(
                    new LambdaQueryWrapper<SubscriptionItem>()
                            .eq(SubscriptionItem::getSourceId, source.getId()));
            Map<String, SubscriptionItem> existingMap = new HashMap<>();
            for (SubscriptionItem item : existing) {
                existingMap.put(item.getItemHash(), item);
            }

            Set<String> seen = new HashSet<>();
            List<JsonNode> docs = new ArrayList<>();
            catalog.path("docs").forEach(docs::add);
            for (JsonNode doc : docs) {
                String path = doc.path("path").asText("");
                if (path.isBlank()) continue;
                String itemHash = urlGuard.sha1(path);
                seen.add(itemHash);
                String contentHash = doc.path("contentHash").asText("");
                SubscriptionItem item = existingMap.get(itemHash);
                boolean changed = item != null && !nvl(contentHash).equals(nvl(item.getContentHash()));
                if (item == null) {
                    item = new SubscriptionItem();
                    item.setSourceId(source.getId());
                    item.setUserId(source.getUserId());
                    item.setItemKey(trim(path, 512));
                    item.setItemHash(itemHash);
                    item.setFirstSeenAt(new Date());
                    item.setReadAt(firstSync ? new Date() : null);
                    item.setHasUpdate(firstSync ? 0 : 1);
                    itemMapper.insert(item);
                } else if (changed) {
                    item.setContentHtml(null);
                    if (item.getReadAt() != null) {
                        item.setReadAt(null);
                        item.setHasUpdate(1);
                    }
                }

                item.setItemType(trim(doc.path("kind").asText("md"), 20));
                item.setTitle(trim(doc.path("title").asText(path), 500));
                String kind = doc.path("kind").asText("md");
                item.setLink(richLink(source.getUrl(), path, doc.path("redirect").asText(""), kind));
                item.setSummary(trim(doc.path("summary").asText(""), 1200));
                item.setCategory(trim(doc.path("category").asText(""), 200));
                item.setPublishedAt(parseIso(doc.path("publishedAt").asText("")));
                item.setSourceUpdatedAt(parseIso(doc.path("updatedAt").asText("")));
                item.setContentHash(contentHash);

                ObjectNode extra = objectMapper.createObjectNode();
                extra.put("path", path);
                extra.put("kind", doc.path("kind").asText("md"));
                extra.put("protected", doc.path("protected").asBoolean(false));
                extra.put("locked", doc.path("locked").asBoolean(false));
                extra.put("redirect", doc.path("redirect").asText(""));
                extra.set("categoryPath", doc.path("categoryPath"));
                item.setExtraJson(objectMapper.writeValueAsString(extra));
                itemMapper.updateById(item);
            }

            for (SubscriptionItem item : existing) {
                if (!seen.contains(item.getItemHash())) {
                    itemMapper.deleteById(item.getId());
                }
            }
            markSuccess(source, startedAt, result.etag(), result.lastModified());
        } catch (Exception e) {
            markFailure(source, startedAt, e);
            throw e instanceof ServiceException ? (ServiceException) e : new ServiceException("MerinDocs 同步失败");
        }
    }

    private void markSuccess(SubscriptionSource source, Date startedAt, String etag, String lastModified) {
        source.setSyncStatus(1);
        source.setLastSyncAt(startedAt);
        source.setLastSuccessAt(new Date());
        source.setLastError(null);
        if (etag != null && !etag.isBlank()) source.setEtag(etag);
        if (lastModified != null && !lastModified.isBlank()) source.setLastModified(lastModified);
        sourceMapper.updateById(source);
    }

    private void markFailure(SubscriptionSource source, Date startedAt, Exception e) {
        source.setSyncStatus(2);
        source.setLastSyncAt(startedAt);
        source.setLastError(trim(e.getMessage() == null ? "同步失败" : e.getMessage(), 500));
        sourceMapper.updateById(source);
    }

    private void pruneRssItems(Long sourceId) {
        List<SubscriptionItem> items = itemMapper.selectList(
                new LambdaQueryWrapper<SubscriptionItem>()
                        .eq(SubscriptionItem::getSourceId, sourceId)
                        .orderByDesc(SubscriptionItem::getSourceUpdatedAt)
                        .orderByDesc(SubscriptionItem::getId));
        for (int i = maxItems; i < items.size(); i++) {
            SubscriptionItem item = items.get(i);
            if (item.getReadAt() != null) {
                itemMapper.deleteById(item.getId());
            }
        }
    }

    private String richLink(String baseUrl, String path, String redirect, String kind) {
        if (redirect != null && !redirect.isBlank()) return trim(redirect, 1000);
        if ("pdf".equalsIgnoreCase(kind)) {
            return trim(merinDocsGateway.pdfLink(baseUrl, path), 1000);
        }
        return trim(merinDocsGateway.docLink(baseUrl, path), 1000);
    }

    private Date parseIso(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Date.from(Instant.parse(value));
        } catch (Exception ignored) {
        }
        try {
            return Date.from(OffsetDateTime.parse(value).toInstant());
        } catch (Exception ignored) {
        }
        try {
            return Date.from(LocalDateTime.parse(value).atZone(ZoneId.systemDefault()).toInstant());
        } catch (Exception ignored) {
        }
        return null;
    }

    private String trim(String value, int max) {
        if (value == null) return null;
        String text = value.trim();
        return text.length() <= max ? text : text.substring(0, max);
    }

    private String nvl(Object value) {
        return value == null ? "" : String.valueOf(value);
    }
}
