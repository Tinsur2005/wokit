package cn.tinsur.wokit.service.subscription;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 订阅定时同步。默认每 30 分钟检查一次启用中的订阅源。
 *
 * @author Tinsur
 */
@Component
public class SubscriptionSyncScheduler {

    @Autowired
    private SubscriptionSyncService syncService;

    @Scheduled(
            initialDelayString = "60000",
            fixedDelayString = "${wokit.subscription.sync-interval-ms:1800000}"
    )
    public void refreshAll() {
        syncService.syncAllEnabled();
    }
}
