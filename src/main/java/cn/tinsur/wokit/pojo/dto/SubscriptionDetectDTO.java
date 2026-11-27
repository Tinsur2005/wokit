package cn.tinsur.wokit.pojo.dto;

import lombok.Data;

/**
 * 数据源检测入参。
 *
 * @author Tinsur
 */
@Data
public class SubscriptionDetectDTO {

    private String url;

    /**
     * 可选的预期类型：1 RSS，2 MerinDocs；为空时自动探测
     */
    private Integer type;
}
