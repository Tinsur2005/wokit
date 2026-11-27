package cn.tinsur.wokit.service.subscription;

import cn.tinsur.wokit.exception.ServiceException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

/**
 * 订阅地址规范化与基础 SSRF 防护。
 *
 * @author Tinsur
 */
@Component
public class SubscriptionUrlGuard {

    @Value("${wokit.subscription.allow-private-network:false}")
    private boolean allowPrivateNetwork;

    public URI normalize(String raw) {
        String value = raw == null ? "" : raw.trim();
        if (value.isEmpty()) {
            throw new ServiceException("请填写订阅地址");
        }
        if (value.length() > 1000) {
            throw new ServiceException("订阅地址过长");
        }
        if (!value.matches("^[a-zA-Z][a-zA-Z0-9+.-]*://.*$")) {
            value = "https://" + value;
        }
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if (!"http".equals(scheme) && !"https".equals(scheme)) {
                throw new ServiceException("订阅地址只支持 http 或 https");
            }
            if (uri.getHost() == null || uri.getHost().isBlank()) {
                throw new ServiceException("订阅地址格式不正确");
            }
            if (uri.getUserInfo() != null) {
                throw new ServiceException("订阅地址不支持携带账号密码");
            }
            String host = uri.getHost().toLowerCase(Locale.ROOT);
            int port = uri.getPort();
            if (("http".equals(scheme) && port == 80) || ("https".equals(scheme) && port == 443)) {
                port = -1;
            }
            String path = uri.getPath();
            if (path == null || path.isEmpty()) {
                path = "/";
            }
            URI normalized = new URI(scheme, null, host, port, path, uri.getQuery(), null);
            validateAddress(normalized);
            return normalized;
        } catch (URISyntaxException e) {
            throw new ServiceException("订阅地址格式不正确");
        }
    }

    public void validate(URI uri) {
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!"http".equals(scheme) && !"https".equals(scheme)) {
            throw new ServiceException("只允许抓取 http/https 地址");
        }
        if (uri.getHost() == null || uri.getHost().isBlank()) {
            throw new ServiceException("订阅地址格式不正确");
        }
        validateAddress(uri);
    }

    private void validateAddress(URI uri) {
        if (allowPrivateNetwork) {
            return;
        }
        String host = uri.getHost();
        if (host == null) {
            throw new ServiceException("订阅地址格式不正确");
        }
        String lower = host.toLowerCase(Locale.ROOT);
        if ("localhost".equals(lower) || lower.endsWith(".localhost")) {
            throw new ServiceException("默认不允许访问本机地址，可在配置中开启内网订阅");
        }
        try {
            InetAddress[] addresses = InetAddress.getAllByName(host);
            for (InetAddress address : addresses) {
                if (isPrivate(address)) {
                    throw new ServiceException("默认不允许访问内网地址，可在配置中开启内网订阅");
                }
            }
        } catch (UnknownHostException e) {
            throw new ServiceException("无法解析订阅地址的域名");
        }
    }

    private boolean isPrivate(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress()
                || address.isLinkLocalAddress() || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return true;
        }
        String hostAddress = address.getHostAddress();
        if (hostAddress == null) {
            return false;
        }
        String lower = hostAddress.toLowerCase(Locale.ROOT);
        return lower.startsWith("fc") || lower.startsWith("fd") || lower.startsWith("fe80")
                || "0.0.0.0".equals(lower) || "::1".equals(lower);
    }

    public String normalizeString(String raw) {
        return normalize(raw).toString();
    }

    public String baseUrl(URI uri) {
        StringBuilder builder = new StringBuilder();
        builder.append(uri.getScheme()).append("://").append(uri.getHost());
        if (uri.getPort() > 0) {
            builder.append(':').append(uri.getPort());
        }
        String path = uri.getPath() == null ? "" : uri.getPath();
        if (!path.isEmpty() && !"/".equals(path)) {
            builder.append(path.endsWith("/") ? path.substring(0, path.length() - 1) : path);
        }
        return builder.toString();
    }

    public String sha1(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            byte[] bytes = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder builder = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                builder.append(String.format("%02x", b));
            }
            return builder.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
