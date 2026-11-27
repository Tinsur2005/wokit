package cn.tinsur.wokit.pojo.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;

/**
 * 新增订阅入参。type 为空时由后端自动识别。
 *
 * @author Tinsur
 */
@Data
public class SubscriptionCreateDTO {

    /**
     * 1 RSS，2 MerinDocs，3 WordPress，4 Halo
     */
    @JsonAlias("sourceType")
    private Integer type;

    private String url;

    private String name;
}
