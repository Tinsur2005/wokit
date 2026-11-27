package cn.tinsur.wokit.pojo.vo;

import lombok.Data;

import java.util.Date;

/**
 * 订阅源出参。
 *
 * @author Tinsur
 */
@Data
public class SubscriptionSourceVO {

    private Long id;

    private Integer type;

    private String typeName;

    private String name;

    private String url;

    private String siteUrl;

    private String description;

    private String iconUrl;

    private Integer syncStatus;

    private String syncStatusName;

    private String lastError;

    private Date lastSyncAt;

    private Date lastSuccessAt;

    private Long itemCount;

    private Long unreadCount;

    private Long updateCount;

    private Long docCount;

    private Long categoryCount;

    private Date latestAt;

    private Integer sortOrder;

    private Date createTime;
}
