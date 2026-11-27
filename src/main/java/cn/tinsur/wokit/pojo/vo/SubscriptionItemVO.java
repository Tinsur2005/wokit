package cn.tinsur.wokit.pojo.vo;

import lombok.Data;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 订阅条目出参。列表不返回正文，详情才返回。
 *
 * @author Tinsur
 */
@Data
public class SubscriptionItemVO {

    private Long id;

    private Long sourceId;

    private String itemType;

    private String title;

    private String link;

    private String summary;

    private String author;

    private String coverUrl;

    private String category;

    private Date publishedAt;

    private Date sourceUpdatedAt;

    private Date readAt;

    private Boolean read;

    private Boolean hasUpdate;

    private String contentHtml;

    private Boolean locked;

    private Boolean protectedDoc;

    private String kind;

    private String docPath;

    private String externalUrl;

    private List<Map<String, Object>> toc;

    private Map<String, Object> prev;

    private Map<String, Object> next;
}
