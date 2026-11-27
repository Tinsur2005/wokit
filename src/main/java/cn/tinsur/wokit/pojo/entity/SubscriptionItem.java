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
 * 订阅条目：RSS 文章或 MerinDocs 文档。
 *
 * @author Tinsur
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("work_sub_item")
public class SubscriptionItem implements Serializable {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("source_id")
    private Long sourceId;

    @TableField("user_id")
    private Long userId;

    @TableField("item_key")
    private String itemKey;

    @TableField("item_hash")
    private String itemHash;

    @TableField("item_type")
    private String itemType;

    private String title;

    private String link;

    private String summary;

    @TableField("content_html")
    private String contentHtml;

    private String author;

    @TableField("cover_url")
    private String coverUrl;

    private String category;

    @TableField("published_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date publishedAt;

    @TableField("source_updated_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date sourceUpdatedAt;

    @TableField("content_hash")
    private String contentHash;

    @TableField("extra_json")
    private String extraJson;

    @TableField("read_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date readAt;

    @TableField("has_update")
    private Integer hasUpdate;

    @TableField("first_seen_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date firstSeenAt;

    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private Date createTime;

    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private Date updateTime;
}
