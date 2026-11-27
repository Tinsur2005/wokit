package cn.tinsur.wokit.service.subscription;

import java.net.URI;

/**
 * 订阅 HTTP 抓取结果。
 */
public record SubscriptionHttpResult(
        int status,
        byte[] body,
        String contentType,
        String etag,
        String lastModified,
        URI uri
) {

    public boolean notModified() {
        return status == 304;
    }

    public boolean success() {
        return status >= 200 && status < 300;
    }
}
