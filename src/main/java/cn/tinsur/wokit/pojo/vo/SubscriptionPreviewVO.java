package cn.tinsur.wokit.pojo.vo;

import lombok.Data;

import java.util.Date;

/**
 * 数据源检测结果。
 *
 * @author Tinsur
 */
@Data
public class SubscriptionPreviewVO {

    private Integer type;

    private String typeName;

    private String name;

    private String url;

    private String siteUrl;

    private String description;

    private String iconUrl;

    private Long itemCount;

    private Long docCount;

    private Long categoryCount;

    private Date latestAt;

    private Boolean duplicate;
}
