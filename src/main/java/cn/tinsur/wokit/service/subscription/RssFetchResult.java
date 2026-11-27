package cn.tinsur.wokit.service.subscription;

/**
 * RSS 抓取结果。
 */
public record RssFetchResult(
        RssFeed feed,
        String etag,
        String lastModified,
        boolean notModified
) {
}
