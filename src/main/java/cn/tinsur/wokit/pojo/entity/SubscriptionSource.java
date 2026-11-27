package cn.tinsur.wokit.pojo.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.util.Date;

/**
 * 订阅源：RSS 或 MerinDocs。
 *
 * @author Tinsur
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("work_sub_source")
public class SubscriptionSource implements Serializable {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("user_id")
    private Long userId;

    /**
     * 1 RSS，2 MerinDocs
     */
    @TableField("source_type")
    private Integer sourceType;

    private String name;

    private String url;

    @TableField("normalized_url")
    private String normalizedUrl;

    @TableField("url_hash")
    private String urlHash;

    @TableField("icon_url")
    private String iconUrl;

    @TableField("meta_json")
    private String metaJson;

    @TableField("catalog_json")
    private String catalogJson;

    private String etag;

    @TableField("last_modified")
    private String lastModified;

    @TableField("sync_status")
    private Integer syncStatus;

    @TableField("last_sync_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date lastSyncAt;

    @TableField("last_success_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date lastSuccessAt;

    @TableField("last_error")
    private String lastError;

    @TableField("sort_order")
    private Integer sortOrder;

    private Integer enabled;

    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private Date createTime;

    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private Date updateTime;
}
