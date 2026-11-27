package cn.tinsur.wokit.service.subscription;

import java.util.ArrayList;
import java.util.List;

/**
 * RSS/Atom 频道。
 */
public record RssFeed(
        String title,
        String description,
        String siteUrl,
        String iconUrl,
        List<RssFeedItem> items
) {

    public RssFeed {
        if (items == null) {
            items = new ArrayList<>();
        }
    }
}
