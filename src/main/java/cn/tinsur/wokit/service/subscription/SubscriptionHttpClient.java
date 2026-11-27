package cn.tinsur.wokit.service.subscription;

import cn.tinsur.wokit.exception.ServiceException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * 订阅抓取 HTTP 客户端：手动跟随重定向，每一步都重新做地址校验。
 *
 * @author Tinsur
 */
@Component
public class SubscriptionHttpClient {

    @Value("${wokit.subscription.max-response-bytes:5242880}")
    private int maxResponseBytes;

    @Value("${wokit.subscription.max-redirects:4}")
    private int maxRedirects;

    private final SubscriptionUrlGuard urlGuard;

    private final HttpClient client;

    private final long readTimeoutMs;

    public SubscriptionHttpClient(
            SubscriptionUrlGuard urlGuard,
            @Value("${wokit.subscription.connect-timeout-ms:5000}") long connectTimeoutMs,
            @Value("${wokit.subscription.read-timeout-ms:10000}") long readTimeoutMs) {
        this.urlGuard = urlGuard;
        this.readTimeoutMs = readTimeoutMs;
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    public SubscriptionHttpResult get(URI start, String etag, String lastModified) {
        URI current = start;
        for (int redirect = 0; redirect <= maxRedirects; redirect++) {
            urlGuard.validate(current);
            HttpRequest.Builder builder = HttpRequest.newBuilder(current)
                    .timeout(Duration.ofMillis(readTimeoutMs))
                    .GET()
                    .header("User-Agent", "Wokit/1.0 (subscription)")
                    .header("Accept", "application/json, application/xml, text/xml, application/rss+xml, application/atom+xml, text/html;q=0.9, */*;q=0.8");
            if (etag != null && !etag.isBlank()) {
                builder.header("If-None-Match", etag);
            }
            if (lastModified != null && !lastModified.isBlank()) {
                builder.header("If-Modified-Since", lastModified);
            }
            try {
                HttpResponse<byte[]> response = client.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());
                int status = response.statusCode();
                if (status >= 300 && status < 400) {
                    String location = response.headers().firstValue("Location").orElse(null);
                    if (location == null || location.isBlank()) {
                        throw new ServiceException("订阅地址重定向缺少目标地址");
                    }
                    current = current.resolve(location.trim());
                    continue;
                }
                byte[] body = response.body() == null ? new byte[0] : response.body();
                if (body.length > maxResponseBytes) {
                    throw new ServiceException("订阅内容超过大小限制");
                }
                return new SubscriptionHttpResult(
                        status,
                        body,
                        response.headers().firstValue("Content-Type").orElse(""),
                        response.headers().firstValue("ETag").orElse(null),
                        response.headers().firstValue("Last-Modified").orElse(null),
                        current
                );
            } catch (IOException e) {
                throw new ServiceException("订阅源连接失败，请检查地址或稍后重试");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ServiceException("订阅抓取被中断");
            }
        }
        throw new ServiceException("订阅地址重定向次数过多");
    }

    public SubscriptionHttpResult getJson(URI uri, String etag, String lastModified) {
        SubscriptionHttpResult result = get(uri, etag, lastModified);
        if (result.notModified() || result.success()) {
            return result;
        }
        throw new ServiceException("数据源返回异常状态：" + result.status());
    }
}
