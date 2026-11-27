package cn.tinsur.wokit.pojo.dto;

import lombok.Data;

/**
 * 新增订阅入参。type 为空时由后端自动识别。
 *
 * @author Tinsur
 */
@Data
public class SubscriptionCreateDTO {

    /**
     * 1 RSS，2 MerinDocs
     */
    private Integer type;

    private String url;

    private String name;
}
