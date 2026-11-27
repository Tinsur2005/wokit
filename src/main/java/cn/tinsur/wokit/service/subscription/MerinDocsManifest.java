package cn.tinsur.wokit.service.subscription;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * MerinDocs 探测结果。
 */
public record MerinDocsManifest(String baseUrl, JsonNode data) {
}
