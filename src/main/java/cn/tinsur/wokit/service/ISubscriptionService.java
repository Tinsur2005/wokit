package cn.tinsur.wokit.service;

import cn.tinsur.wokit.pojo.dto.SubscriptionCreateDTO;
import cn.tinsur.wokit.pojo.dto.SubscriptionDetectDTO;
import cn.tinsur.wokit.pojo.vo.SubscriptionItemVO;
import cn.tinsur.wokit.pojo.vo.SubscriptionPreviewVO;
import cn.tinsur.wokit.pojo.vo.SubscriptionSourceVO;
import cn.tinsur.wokit.util.Result;
import com.baomidou.mybatisplus.core.metadata.IPage;

/**
 * 订阅服务。
 *
 * @author Tinsur
 */
public interface ISubscriptionService {

    java.util.List<SubscriptionSourceVO> list(Long userId);

    SubscriptionPreviewVO detect(SubscriptionDetectDTO dto, Long userId);

    Result create(SubscriptionCreateDTO dto, Long userId);

    Result refresh(Long id, Long userId);

    Result remove(Long id, Long userId);

    SubscriptionSourceVO get(Long id, Long userId);

    IPage<SubscriptionItemVO> items(Long sourceId, Long userId, Integer page, Integer limit,
                                   String filter, String keyword);

    SubscriptionItemVO itemDetail(Long sourceId, Long itemId, Long userId);

    SubscriptionItemVO itemByPath(Long sourceId, String path, Long userId);

    Result markRead(Long sourceId, Long itemId, Long userId);

    Result markAllRead(Long sourceId, Long userId);

    Object tree(Long id, Long userId);

    Object search(Long id, Long userId, String keyword);
}
