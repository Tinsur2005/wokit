package cn.tinsur.wokit.service.subscription;

import cn.tinsur.wokit.exception.ServiceException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * MerinDocs 订阅协议客户端。
 *
 * @author Tinsur
 */
@Component
public class MerinDocsGateway {

    private static final String PROTOCOL = "merindocs-subscribe";

    @Autowired
    private SubscriptionUrlGuard urlGuard;

    @Autowired
    private SubscriptionHttpClient httpClient;

    @Autowired
    private ObjectMapper objectMapper;

    public MerinDocsManifest probe(String rawUrl) {
        List<URI> candidates = baseCandidates(rawUrl);
        ServiceException lastError = null;
        for (URI candidate : candidates) {
            try {
                URI manifestUri = endpoint(candidate, "/api/subscribe/manifest");
                SubscriptionHttpResult result = httpClient.getJson(manifestUri, null, null);
                if (!result.success()) {
                    lastError = new ServiceException("MerinDocs 返回异常状态：" + result.status());
                    continue;
                }
                JsonNode data = objectMapper.readTree(result.body());
                if (data == null || !PROTOCOL.equals(data.path("protocol").asText())) {
                    lastError = new ServiceException("该地址不是兼容的 MerinDocs 站点");
                    continue;
                }
                String base = normalizeBase(candidate, data);
                return new MerinDocsManifest(base, data);
            } catch (ServiceException e) {
                lastError = e;
            } catch (Exception e) {
                lastError = new ServiceException("MerinDocs 检测失败：" + e.getMessage());
            }
        }
        if (lastError != null) {
            throw lastError;
        }
        throw new ServiceException("该地址不是兼容的 MerinDocs 站点");
    }

    public SubscriptionHttpResult fetchCatalog(String baseUrl, String etag, String lastModified) {
        URI base = buildBase(baseUrl);
        return httpClient.getJson(endpoint(base, "/api/subscribe/catalog"), etag, lastModified);
    }

    public JsonNode fetchDoc(String baseUrl, String path) {
        URI base = buildBase(baseUrl);
        URI uri = endpoint(base, "/api/doc?path=" + encodeQuery(path));
        SubscriptionHttpResult result = httpClient.getJson(uri, null, null);
        try {
            return objectMapper.readTree(result.body());
        } catch (Exception e) {
            throw new ServiceException("MerinDocs 文档内容解析失败");
        }
    }

    public JsonNode search(String baseUrl, String keyword) {
        URI base = buildBase(baseUrl);
        URI uri = endpoint(base, "/api/search?q=" + encodeQuery(keyword));
        SubscriptionHttpResult result = httpClient.getJson(uri, null, null);
        try {
            return objectMapper.readTree(result.body());
        } catch (Exception e) {
            return objectMapper.createObjectNode().set("results", objectMapper.createArrayNode());
        }
    }

    public String docLink(String baseUrl, String path) {
        return trimTrailingSlash(baseUrl) + "/doc/" + encodePath(path);
    }

    public String pdfLink(String baseUrl, String path) {
        return trimTrailingSlash(baseUrl) + "/api/pdf?path=" + encodeQuery(path);
    }

    /**
     * 兼容历史数据中站点根地址带结尾斜杠产生的双斜杠链接。
     */
    public String cleanExternalLink(String link) {
        if (link == null || link.isBlank()) return link;
        int schemeIndex = link.indexOf("://");
        if (schemeIndex < 0) return link;
        int pathIndex = link.indexOf('/', schemeIndex + 3);
        if (pathIndex < 0) return link;
        String prefix = link.substring(0, pathIndex);
        String pathAndQuery = link.substring(pathIndex);
        while (pathAndQuery.startsWith("//")) {
            pathAndQuery = pathAndQuery.substring(1);
        }
        return prefix + pathAndQuery;
    }

    private String trimTrailingSlash(String value) {
        if (value == null) return "";
        return value.replaceAll("/+$", "");
    }

    public String encodePath(String path) {
        if (path == null) return "";
        String[] parts = path.split("/", -1);
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) builder.append('/');
            builder.append(URLEncoder.encode(parts[i], StandardCharsets.UTF_8).replace("+", "%20"));
        }
        return builder.toString();
    }

    private String encodeQuery(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private URI endpoint(URI base, String suffix) {
        String value = base.toString();
        if (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        return urlGuard.normalize(value + suffix);
    }

    private URI buildBase(String baseUrl) {
        return urlGuard.normalize(baseUrl);
    }

    private String normalizeBase(URI candidate, JsonNode manifest) {
        String declared = manifest.path("site").path("url").asText("");
        if (!declared.isBlank()) {
            try {
                URI declaredUri = urlGuard.normalize(declared);
                // 反向代理下站点可能误报 127.0.0.1；公网订阅地址优先。
                if (isLoopback(declaredUri.getHost()) && !isLoopback(candidate.getHost())) {
                    return trimTrailingSlash(candidate.toString());
                }
                String path = declaredUri.getPath();
                if (path == null || path.isBlank() || "/".equals(path)) {
                    return urlGuard.baseUrl(declaredUri);
                }
                return declaredUri.toString().replaceAll("/$", "");
            } catch (Exception ignored) {
                // 声明地址不可用时退回检测地址
            }
        }
        return trimTrailingSlash(candidate.toString());
    }

    private boolean isLoopback(String host) {
        return "localhost".equalsIgnoreCase(host)
                || "127.0.0.1".equals(host)
                || "::1".equals(host)
                || "0:0:0:0:0:0:0:1".equals(host);
    }

    private List<URI> baseCandidates(String rawUrl) {
        URI input = urlGuard.normalize(rawUrl);
        List<URI> list = new ArrayList<>();
        String path = input.getPath() == null ? "" : input.getPath();
        if (path.endsWith("/api/subscribe/manifest") || path.endsWith("/api/subscribe/catalog")) {
            String trimmed = path.substring(0, path.lastIndexOf('/'));
            trimmed = trimmed.substring(0, trimmed.lastIndexOf('/'));
            addCandidate(list, input, trimmed);
        } else if (path.contains("/doc/")) {
            addCandidate(list, input, "");
        } else {
            addCandidate(list, input, path);
        }
        URI origin = URI.create(input.getScheme() + "://" + input.getHost()
                + (input.getPort() > 0 ? ":" + input.getPort() : ""));
        if (list.stream().noneMatch(uri -> uri.toString().equals(origin.toString()))) {
            list.add(origin);
        }
        return list;
    }

    private void addCandidate(List<URI> list, URI input, String path) {
        try {
            String normalizedPath = path;
            if (normalizedPath == null || normalizedPath.isBlank() || "/".equals(normalizedPath)) {
                normalizedPath = "";
            } else if (!normalizedPath.startsWith("/")) {
                normalizedPath = "/" + normalizedPath;
            }
            while (normalizedPath.endsWith("/")) {
                normalizedPath = normalizedPath.substring(0, normalizedPath.length() - 1);
            }
            URI uri = new URI(input.getScheme(), null, input.getHost(), input.getPort(), normalizedPath, null, null);
            if (list.stream().noneMatch(item -> item.toString().equals(uri.toString()))) {
                list.add(uri);
            }
        } catch (Exception ignored) {
        }
    }
}
