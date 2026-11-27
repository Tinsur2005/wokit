package cn.tinsur.wokit.pojo.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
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
     * 可选的预期类型：1 RSS，2 MerinDocs，3 WordPress，4 Halo；为空时自动探测
     */
    @JsonAlias("sourceType")
    private Integer type;
}
