package cn.tinsur.wokit.service.subscription;

import java.util.Date;

/**
 * RSS/Atom 条目。
 */
public record RssFeedItem(
        String itemKey,
        String title,
        String link,
        String summaryHtml,
        String contentHtml,
        String author,
        String coverUrl,
        String category,
        Date publishedAt,
        Date updatedAt
) {
}
