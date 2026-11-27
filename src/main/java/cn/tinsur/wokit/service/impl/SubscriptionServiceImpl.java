package cn.tinsur.wokit.service.impl;

import cn.tinsur.wokit.exception.ServiceException;
import cn.tinsur.wokit.mapper.SubscriptionItemMapper;
import cn.tinsur.wokit.mapper.SubscriptionSourceMapper;
import cn.tinsur.wokit.pojo.dto.SubscriptionCreateDTO;
import cn.tinsur.wokit.pojo.dto.SubscriptionDetectDTO;
import cn.tinsur.wokit.pojo.entity.SubscriptionItem;
import cn.tinsur.wokit.pojo.entity.SubscriptionSource;
import cn.tinsur.wokit.pojo.vo.SubscriptionItemVO;
import cn.tinsur.wokit.pojo.vo.SubscriptionPreviewVO;
import cn.tinsur.wokit.pojo.vo.SubscriptionSourceVO;
import cn.tinsur.wokit.service.ISubscriptionService;
import cn.tinsur.wokit.service.subscription.MerinDocsGateway;
import cn.tinsur.wokit.service.subscription.SubscriptionDetector;
import cn.tinsur.wokit.service.subscription.SubscriptionHtmlSanitizer;
import cn.tinsur.wokit.service.subscription.SubscriptionSyncService;
import cn.tinsur.wokit.service.subscription.SubscriptionUrlGuard;
import cn.tinsur.wokit.util.Result;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.ObjectUtils;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 订阅服务实现。
 *
 * @author Tinsur
 */
@Service
public class SubscriptionServiceImpl implements ISubscriptionService {

    @Autowired
    private SubscriptionSourceMapper sourceMapper;

    @Autowired
    private SubscriptionItemMapper itemMapper;

    @Autowired
    private SubscriptionDetector detector;

    @Autowired
    private SubscriptionSyncService syncService;

    @Autowired
    private SubscriptionUrlGuard urlGuard;

    @Autowired
    private SubscriptionHtmlSanitizer sanitizer;

    @Autowired
    private MerinDocsGateway merinDocsGateway;

    @Autowired
    private ObjectMapper objectMapper;

    @Override
    public List<SubscriptionSourceVO> list(Long userId) {
        List<SubscriptionSource> sources = sourceMapper.selectList(
                new LambdaQueryWrapper<SubscriptionSource>()
                        .eq(SubscriptionSource::getUserId, userId)
                        .orderByAsc(SubscriptionSource::getSortOrder)
                        .orderByAsc(SubscriptionSource::getId));
        List<SubscriptionSourceVO> list = new ArrayList<>();
        for (SubscriptionSource source : sources) {
            list.add(toSourceVO(source));
        }
        return list;
    }

    @Override
    public SubscriptionPreviewVO detect(SubscriptionDetectDTO dto, Long userId) {
        if (dto == null) {
            throw new ServiceException("请填写订阅地址");
        }
        SubscriptionPreviewVO preview = detector.detect(dto.getUrl(), dto.getType());
        String normalized = urlGuard.normalizeString(preview.getUrl());
        String hash = urlGuard.sha1(normalized);
        long duplicate = sourceMapper.selectCount(new LambdaQueryWrapper<SubscriptionSource>()
                .eq(SubscriptionSource::getUserId, userId)
                .eq(SubscriptionSource::getUrlHash, hash));
        preview.setDuplicate(duplicate > 0);
        return preview;
    }

    @Override
    public Result create(SubscriptionCreateDTO dto, Long userId) {
        if (dto == null || ObjectUtils.isEmpty(dto.getUrl())) {
            throw new ServiceException("请填写订阅地址");
        }
        SubscriptionPreviewVO preview = detector.detect(dto.getUrl(), dto.getType());

        String normalized = urlGuard.normalizeString(preview.getUrl());
        String urlHash = urlGuard.sha1(normalized);
        long duplicate = sourceMapper.selectCount(new LambdaQueryWrapper<SubscriptionSource>()
                .eq(SubscriptionSource::getUserId, userId)
                .eq(SubscriptionSource::getUrlHash, urlHash));
        if (duplicate > 0) {
            throw new ServiceException("该数据源已经订阅过了");
        }

        SubscriptionSource source = new SubscriptionSource();
        source.setUserId(userId);
        source.setSourceType(preview.getType());
        source.setName(trim(firstNonBlank(dto.getName(), preview.getName(), "未命名订阅"), 100));
        source.setUrl(normalized);
        source.setNormalizedUrl(normalized);
        source.setUrlHash(urlHash);
        source.setIconUrl(preview.getIconUrl());
        source.setSyncStatus(0);
        source.setEnabled(1);
        source.setSortOrder(nextSort(userId));
        sourceMapper.insert(source);

        try {
            syncService.sync(source);
        } catch (Exception e) {
            itemMapper.delete(new LambdaQueryWrapper<SubscriptionItem>()
                    .eq(SubscriptionItem::getSourceId, source.getId()));
            sourceMapper.deleteById(source.getId());
            String message = e.getMessage() == null ? "订阅源添加失败" : e.getMessage();
            throw new ServiceException("订阅源添加失败：" + message);
        }
        return Result.ok("订阅源已添加", get(source.getId(), userId));
    }

    @Override
    public Result refresh(Long id, Long userId) {
        SubscriptionSource source = requireSource(id, userId);
        syncService.sync(source);
        return Result.ok("订阅源已刷新", toSourceVO(source));
    }

    @Override
    public Result remove(Long id, Long userId) {
        SubscriptionSource source = requireSource(id, userId);
        itemMapper.delete(new LambdaQueryWrapper<SubscriptionItem>()
                .eq(SubscriptionItem::getSourceId, source.getId()));
        sourceMapper.deleteById(source.getId());
        return Result.ok("订阅源已删除");
    }

    @Override
    public SubscriptionSourceVO get(Long id, Long userId) {
        return toSourceVO(requireSource(id, userId));
    }

    @Override
    public IPage<SubscriptionItemVO> items(Long sourceId, Long userId, Integer page, Integer limit,
                                           String filter, String keyword) {
        SubscriptionSource source = requireSource(sourceId, userId);
        int pageNum = page == null || page < 1 ? 1 : page;
        int pageSize = limit == null || limit < 1 ? 20 : Math.min(limit, 100);
        LambdaQueryWrapper<SubscriptionItem> wrapper = new LambdaQueryWrapper<SubscriptionItem>()
                .eq(SubscriptionItem::getSourceId, source.getId())
                .eq(SubscriptionItem::getUserId, userId);
        if ("unread".equalsIgnoreCase(filter)) {
            wrapper.isNull(SubscriptionItem::getReadAt);
        } else if ("update".equalsIgnoreCase(filter)) {
            wrapper.eq(SubscriptionItem::getHasUpdate, 1);
        }
        if (keyword != null && !keyword.isBlank()) {
            String search = keyword.trim();
            wrapper.and(w -> w.like(SubscriptionItem::getTitle, search)
                    .or().like(SubscriptionItem::getSummary, search)
                    .or().like(SubscriptionItem::getCategory, search));
        }
        wrapper.orderByDesc(SubscriptionItem::getSourceUpdatedAt)
                .orderByDesc(SubscriptionItem::getPublishedAt)
                .orderByDesc(SubscriptionItem::getId);
        IPage<SubscriptionItem> result = itemMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return result.convert(this::toItemVO);
    }

    @Override
    public SubscriptionItemVO itemDetail(Long sourceId, Long itemId, Long userId) {
        SubscriptionSource source = requireSource(sourceId, userId);
        SubscriptionItem item = itemMapper.selectOne(new LambdaQueryWrapper<SubscriptionItem>()
                .eq(SubscriptionItem::getId, itemId)
                .eq(SubscriptionItem::getSourceId, source.getId())
                .eq(SubscriptionItem::getUserId, userId));
        if (item == null) {
            throw new ServiceException("订阅条目不存在或已被删除");
        }
        SubscriptionItemVO vo = toItemVO(item);
        vo.setContentHtml(item.getContentHtml());

        if (source.getSourceType() == null || source.getSourceType() != SubscriptionDetector.TYPE_MERINDOCS) {
            return vo;
        }

        JsonNode extra = readJson(item.getExtraJson());
        if (extra == null) {
            extra = objectMapper.createObjectNode();
        }
        String path = extra.path("path").asText("");
        String redirect = extra.path("redirect").asText("");
        String kind = extra.path("kind").asText(item.getItemType());
        boolean locked = extra.path("locked").asBoolean(false);
        boolean protectedDoc = extra.path("protected").asBoolean(false);
        vo.setDocPath(path);
        vo.setKind(kind);
        vo.setLocked(locked);
        vo.setProtectedDoc(protectedDoc);
        vo.setExternalUrl(merinDocsGateway.cleanExternalLink(item.getLink()));
        if (!redirect.isBlank()) {
            vo.setExternalUrl(merinDocsGateway.cleanExternalLink(redirect));
            return vo;
        }
        if ("pdf".equalsIgnoreCase(kind)) {
            vo.setExternalUrl(merinDocsGateway.pdfLink(source.getUrl(), path));
            return vo;
        }
        if (locked) {
            return vo;
        }
        if (!ObjectUtils.isEmpty(item.getContentHtml())) {
            fillDocStructure(vo, extra, item, source);
            return vo;
        }

        try {
            JsonNode doc = merinDocsGateway.fetchDoc(source.getUrl(), path);
            boolean docLocked = doc.path("locked").asBoolean(false);
            if (docLocked) {
                vo.setLocked(true);
                return vo;
            }
            String html = sanitizer.clean(doc.path("html").asText(""), source.getUrl());
            ObjectNode newExtra = objectMapper.createObjectNode();
            newExtra.put("path", path);
            newExtra.put("kind", doc.path("kind").asText(kind));
            newExtra.put("protected", doc.path("protected").asBoolean(protectedDoc));
            newExtra.put("locked", false);
            newExtra.put("redirect", redirect);
            newExtra.set("toc", doc.path("toc"));
            newExtra.set("prev", doc.path("prev"));
            newExtra.set("next", doc.path("next"));
            enrichDocLink(source, newExtra, "prev");
            enrichDocLink(source, newExtra, "next");
            item.setContentHtml(html);
            item.setExtraJson(objectMapper.writeValueAsString(newExtra));
            itemMapper.updateById(item);
            vo.setContentHtml(html);
            vo.setKind(doc.path("kind").asText(kind));
            fillDocStructure(vo, newExtra, item, source);
            return vo;
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException("MerinDocs 文档加载失败");
        }
    }

    @Override
    public SubscriptionItemVO itemByPath(Long sourceId, String path, Long userId) {
        if (path == null || path.isBlank()) {
            throw new ServiceException("文档路径不能为空");
        }
        SubscriptionSource source = requireSource(sourceId, userId);
        SubscriptionItem item = itemMapper.selectOne(new LambdaQueryWrapper<SubscriptionItem>()
                .eq(SubscriptionItem::getSourceId, source.getId())
                .eq(SubscriptionItem::getItemHash, urlGuard.sha1(path))
                .eq(SubscriptionItem::getUserId, userId)
                .last("LIMIT 1"));
        if (item == null) {
            throw new ServiceException("文档不在当前订阅目录中，请先刷新订阅");
        }
        return itemDetail(sourceId, item.getId(), userId);
    }

    @Override
    public Result markRead(Long sourceId, Long itemId, Long userId) {
        requireSource(sourceId, userId);
        SubscriptionItem item = itemMapper.selectOne(new LambdaQueryWrapper<SubscriptionItem>()
                .eq(SubscriptionItem::getId, itemId)
                .eq(SubscriptionItem::getSourceId, sourceId)
                .eq(SubscriptionItem::getUserId, userId));
        if (item == null) {
            throw new ServiceException("订阅条目不存在或已被删除");
        }
        itemMapper.update(null, new LambdaUpdateWrapper<SubscriptionItem>()
                .eq(SubscriptionItem::getId, item.getId())
                .set(SubscriptionItem::getReadAt, new Date())
                .set(SubscriptionItem::getHasUpdate, 0));
        return Result.ok("已标记为已读");
    }

    @Override
    @Transactional
    public Result markAllRead(Long sourceId, Long userId) {
        requireSource(sourceId, userId);
        Date now = new Date();
        int unread = itemMapper.update(null, new LambdaUpdateWrapper<SubscriptionItem>()
                .eq(SubscriptionItem::getSourceId, sourceId)
                .eq(SubscriptionItem::getUserId, userId)
                .isNull(SubscriptionItem::getReadAt)
                .set(SubscriptionItem::getReadAt, now)
                .set(SubscriptionItem::getHasUpdate, 0));
        itemMapper.update(null, new LambdaUpdateWrapper<SubscriptionItem>()
                .eq(SubscriptionItem::getSourceId, sourceId)
                .eq(SubscriptionItem::getUserId, userId)
                .eq(SubscriptionItem::getHasUpdate, 1)
                .set(SubscriptionItem::getHasUpdate, 0));
        return Result.ok(unread > 0 ? "已标记 " + unread + " 条内容为已读" : "当前没有未读内容");
    }

    @Override
    public Object tree(Long id, Long userId) {
        SubscriptionSource source = requireSource(id, userId);
        JsonNode catalog = readJson(source.getCatalogJson());
        if (catalog == null || catalog.isNull()) {
            return new ArrayList<>();
        }
        JsonNode categories = catalog.get("categories");
        return categories == null ? new ArrayList<>() : categories;
    }

    @Override
    public Object search(Long id, Long userId, String keyword) {
        SubscriptionSource source = requireSource(id, userId);
        if (source.getSourceType() == null || source.getSourceType() != SubscriptionDetector.TYPE_MERINDOCS) {
            throw new ServiceException("RSS / WordPress / Halo 订阅请直接筛选条目列表");
        }
        if (keyword == null || keyword.trim().isBlank()) {
            return new ArrayList<>();
        }
        JsonNode result = merinDocsGateway.search(source.getUrl(), keyword.trim());
        JsonNode results = result.get("results");
        return results == null ? new ArrayList<>() : results;
    }

    private SubscriptionSource requireSource(Long id, Long userId) {
        SubscriptionSource source = sourceMapper.selectById(id);
        if (source == null || !source.getUserId().equals(userId)) {
            throw new ServiceException("订阅源不存在或已被删除");
        }
        return source;
    }

    private SubscriptionSourceVO toSourceVO(SubscriptionSource source) {
        SubscriptionSourceVO vo = new SubscriptionSourceVO();
        vo.setId(source.getId());
        vo.setType(source.getSourceType());
        vo.setTypeName(sourceTypeName(source.getSourceType()));
        vo.setName(source.getName());
        vo.setUrl(source.getUrl());
        vo.setIconUrl(source.getIconUrl());
        vo.setSyncStatus(source.getSyncStatus());
        vo.setSyncStatusName(syncStatusName(source.getSyncStatus()));
        vo.setLastError(source.getLastError());
        vo.setLastSyncAt(source.getLastSyncAt());
        vo.setLastSuccessAt(source.getLastSuccessAt());
        vo.setSortOrder(source.getSortOrder());
        vo.setCreateTime(source.getCreateTime());

        JsonNode meta = readJson(source.getMetaJson());
        if (meta != null) {
            JsonNode site = meta.get("site");
            vo.setSiteUrl(firstNonBlank(
                    meta.path("siteUrl").asText(""),
                    site == null ? "" : site.path("url").asText("")
            ));
            vo.setDescription(firstNonBlank(
                    meta.path("description").asText(""),
                    site == null ? "" : site.path("description").asText("")
            ));
            vo.setDocCount(site == null ? 0L : site.path("docCount").asLong(0));
            vo.setCategoryCount(site == null ? 0L : site.path("categoryCount").asLong(0));
            if (vo.getIconUrl() == null || vo.getIconUrl().isBlank()) {
                vo.setIconUrl(firstNonBlank(meta.path("iconUrl").asText(""), ""));
            }
        }
        if (source.getSourceType() != null && source.getSourceType() == SubscriptionDetector.TYPE_MERINDOCS
                && !ObjectUtils.isEmpty(source.getUrl())) {
            // MerinDocs 的订阅地址就是站点入口，避免反向代理误报 127.0.0.1。
            vo.setSiteUrl(source.getUrl().replaceAll("/+$", ""));
        }
        if (vo.getDocCount() == null) vo.setDocCount(0L);
        if (vo.getCategoryCount() == null) vo.setCategoryCount(0L);

        vo.setItemCount(itemMapper.selectCount(new LambdaQueryWrapper<SubscriptionItem>()
                .eq(SubscriptionItem::getSourceId, source.getId())));
        vo.setUnreadCount(itemMapper.selectCount(new LambdaQueryWrapper<SubscriptionItem>()
                .eq(SubscriptionItem::getSourceId, source.getId())
                .isNull(SubscriptionItem::getReadAt)));
        vo.setUpdateCount(itemMapper.selectCount(new LambdaQueryWrapper<SubscriptionItem>()
                .eq(SubscriptionItem::getSourceId, source.getId())
                .eq(SubscriptionItem::getHasUpdate, 1)));
        List<SubscriptionItem> latest = itemMapper.selectList(new LambdaQueryWrapper<SubscriptionItem>()
                .eq(SubscriptionItem::getSourceId, source.getId())
                .orderByDesc(SubscriptionItem::getSourceUpdatedAt)
                .orderByDesc(SubscriptionItem::getPublishedAt)
                .last("LIMIT 1"));
        if (!latest.isEmpty()) {
            SubscriptionItem latestItem = latest.get(0);
            vo.setLatestAt(latestItem.getSourceUpdatedAt() != null
                    ? latestItem.getSourceUpdatedAt() : latestItem.getPublishedAt());
        }
        return vo;
    }

    private SubscriptionItemVO toItemVO(SubscriptionItem item) {
        SubscriptionItemVO vo = new SubscriptionItemVO();
        vo.setId(item.getId());
        vo.setSourceId(item.getSourceId());
        vo.setItemType(item.getItemType());
        vo.setTitle(item.getTitle());
        vo.setLink(item.getLink());
        vo.setSummary(item.getSummary());
        vo.setAuthor(item.getAuthor());
        vo.setCoverUrl(item.getCoverUrl());
        vo.setCategory(item.getCategory());
        vo.setPublishedAt(item.getPublishedAt());
        vo.setSourceUpdatedAt(item.getSourceUpdatedAt());
        vo.setReadAt(item.getReadAt());
        vo.setRead(item.getReadAt() != null);
        vo.setHasUpdate(item.getHasUpdate() != null && item.getHasUpdate() == 1);
        vo.setExternalUrl(merinDocsGateway.cleanExternalLink(item.getLink()));
        return vo;
    }

    private void fillDocStructure(SubscriptionItemVO vo, JsonNode extra, SubscriptionItem item,
                                  SubscriptionSource source) {
        JsonNode toc = extra.path("toc");
        if (toc.isArray()) {
            vo.setToc(objectMapper.convertValue(toc, new TypeReference<List<Map<String, Object>>>() {
            }));
        }
        vo.setPrev(docLinkMap(extra.path("prev"), source));
        vo.setNext(docLinkMap(extra.path("next"), source));
        if (vo.getExternalUrl() == null || vo.getExternalUrl().isBlank()) {
            vo.setExternalUrl(merinDocsGateway.cleanExternalLink(item.getLink()));
        }
    }

    private Map<String, Object> docLinkMap(JsonNode node, SubscriptionSource source) {
        if (node == null || !node.isObject() || node.isNull()) {
            return null;
        }
        Map<String, Object> map = objectMapper.convertValue(node, new TypeReference<Map<String, Object>>() {
        });
        if (map.get("itemId") == null) {
            String path = node.path("path").asText("");
            if (!path.isBlank()) {
                SubscriptionItem linkItem = itemMapper.selectOne(new LambdaQueryWrapper<SubscriptionItem>()
                        .eq(SubscriptionItem::getSourceId, source.getId())
                        .eq(SubscriptionItem::getItemHash, urlGuard.sha1(path))
                        .last("LIMIT 1"));
                if (linkItem != null) {
                    map.put("itemId", linkItem.getId());
                }
            }
        }
        return map;
    }

    private void enrichDocLink(SubscriptionSource source, ObjectNode extra, String field) {
        JsonNode node = extra.get(field);
        if (node == null || !node.isObject()) {
            return;
        }
        String path = node.path("path").asText("");
        if (path.isBlank()) {
            return;
        }
        SubscriptionItem linkItem = itemMapper.selectOne(new LambdaQueryWrapper<SubscriptionItem>()
                .eq(SubscriptionItem::getSourceId, source.getId())
                .eq(SubscriptionItem::getItemHash, urlGuard.sha1(path))
                .last("LIMIT 1"));
        if (linkItem != null) {
            ((ObjectNode) node).put("itemId", linkItem.getId());
        }
    }

    private String syncStatusName(Integer status) {
        if (status == null || status == 0) return "未同步";
        if (status == 1) return "同步成功";
        return "同步失败";
    }

    private String sourceTypeName(Integer type) {
        if (type != null && type == SubscriptionDetector.TYPE_MERINDOCS) return "MerinDocs";
        if (type != null && type == SubscriptionDetector.TYPE_WORDPRESS) return "WordPress";
        if (type != null && type == SubscriptionDetector.TYPE_HALO) return "Halo";
        return "RSS";
    }

    private JsonNode readJson(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return objectMapper.readTree(json);
        } catch (Exception e) {
            return null;
        }
    }

    private int nextSort(Long userId) {
        List<SubscriptionSource> sources = sourceMapper.selectList(new LambdaQueryWrapper<SubscriptionSource>()
                .eq(SubscriptionSource::getUserId, userId)
                .orderByDesc(SubscriptionSource::getSortOrder)
                .last("LIMIT 1"));
        return sources.isEmpty() ? 0 : (sources.get(0).getSortOrder() == null ? 0 : sources.get(0).getSortOrder()) + 1;
    }

    private String trim(String value, int max) {
        if (value == null) return null;
        String text = value.trim();
        return text.length() <= max ? text : text.substring(0, max);
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) return value;
        }
        return "";
    }
}
