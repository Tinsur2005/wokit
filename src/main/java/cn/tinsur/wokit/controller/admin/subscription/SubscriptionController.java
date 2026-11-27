package cn.tinsur.wokit.controller.admin.subscription;

import cn.tinsur.wokit.pojo.dto.SubscriptionCreateDTO;
import cn.tinsur.wokit.pojo.dto.SubscriptionDetectDTO;
import cn.tinsur.wokit.security.PermissionGuard;
import cn.tinsur.wokit.service.ISubscriptionService;
import cn.tinsur.wokit.util.AuthUtil;
import cn.tinsur.wokit.util.Result;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 订阅源、条目与原生阅读接口。
 *
 * @author Tinsur
 */
@RestController
@RequestMapping("/admin/subscriptions")
public class SubscriptionController {

    @Autowired
    private ISubscriptionService subscriptionService;

    @Autowired
    private PermissionGuard permissionGuard;

    @GetMapping
    public Result list(HttpServletRequest request) {
        Long userId = AuthUtil.getUserId(request);
        permissionGuard.requireMenu(userId, PermissionGuard.SUBSCRIPTION_MENU);
        return Result.ok(subscriptionService.list(userId));
    }

    @PostMapping("/detect")
    public Result detect(@RequestBody SubscriptionDetectDTO dto, HttpServletRequest request) {
        Long userId = AuthUtil.getUserId(request);
        permissionGuard.requireMenu(userId, PermissionGuard.SUBSCRIPTION_MENU);
        permissionGuard.requireValue(userId, "subscription:add");
        return Result.ok(subscriptionService.detect(dto, userId));
    }

    @PostMapping
    public Result create(@RequestBody SubscriptionCreateDTO dto, HttpServletRequest request) {
        Long userId = AuthUtil.getUserId(request);
        permissionGuard.requireMenu(userId, PermissionGuard.SUBSCRIPTION_MENU);
        permissionGuard.requireValue(userId, "subscription:add");
        return subscriptionService.create(dto, userId);
    }

    @GetMapping("/{id}")
    public Result get(@PathVariable Long id, HttpServletRequest request) {
        Long userId = AuthUtil.getUserId(request);
        permissionGuard.requireMenu(userId, PermissionGuard.SUBSCRIPTION_MENU);
        return Result.ok(subscriptionService.get(id, userId));
    }

    @PostMapping("/{id}/refresh")
    public Result refresh(@PathVariable Long id, HttpServletRequest request) {
        Long userId = AuthUtil.getUserId(request);
        permissionGuard.requireMenu(userId, PermissionGuard.SUBSCRIPTION_MENU);
        permissionGuard.requireValue(userId, "subscription:refresh");
        return subscriptionService.refresh(id, userId);
    }

    @DeleteMapping("/{id}")
    public Result remove(@PathVariable Long id, HttpServletRequest request) {
        Long userId = AuthUtil.getUserId(request);
        permissionGuard.requireMenu(userId, PermissionGuard.SUBSCRIPTION_MENU);
        permissionGuard.requireValue(userId, "subscription:delete");
        return subscriptionService.remove(id, userId);
    }

    @GetMapping("/{id}/items")
    public Result items(@PathVariable Long id,
                        @RequestParam(required = false) Integer page,
                        @RequestParam(required = false) Integer limit,
                        @RequestParam(required = false) String filter,
                        @RequestParam(required = false) String keyword,
                        HttpServletRequest request) {
        Long userId = AuthUtil.getUserId(request);
        permissionGuard.requireMenu(userId, PermissionGuard.SUBSCRIPTION_MENU);
        return Result.ok(subscriptionService.items(id, userId, page, limit, filter, keyword));
    }

    @GetMapping("/{id}/items/{itemId}")
    public Result item(@PathVariable Long id, @PathVariable Long itemId, HttpServletRequest request) {
        Long userId = AuthUtil.getUserId(request);
        permissionGuard.requireMenu(userId, PermissionGuard.SUBSCRIPTION_MENU);
        return Result.ok(subscriptionService.itemDetail(id, itemId, userId));
    }

    @GetMapping("/{id}/items/by-path")
    public Result itemByPath(@PathVariable Long id,
                             @RequestParam String path,
                             HttpServletRequest request) {
        Long userId = AuthUtil.getUserId(request);
        permissionGuard.requireMenu(userId, PermissionGuard.SUBSCRIPTION_MENU);
        return Result.ok(subscriptionService.itemByPath(id, path, userId));
    }

    @PutMapping("/{id}/items/{itemId}/read")
    public Result read(@PathVariable Long id, @PathVariable Long itemId, HttpServletRequest request) {
        Long userId = AuthUtil.getUserId(request);
        permissionGuard.requireMenu(userId, PermissionGuard.SUBSCRIPTION_MENU);
        return subscriptionService.markRead(id, itemId, userId);
    }

    @PutMapping("/{id}/read-all")
    public Result readAll(@PathVariable Long id, HttpServletRequest request) {
        Long userId = AuthUtil.getUserId(request);
        permissionGuard.requireMenu(userId, PermissionGuard.SUBSCRIPTION_MENU);
        return subscriptionService.markAllRead(id, userId);
    }

    @GetMapping("/{id}/tree")
    public Result tree(@PathVariable Long id, HttpServletRequest request) {
        Long userId = AuthUtil.getUserId(request);
        permissionGuard.requireMenu(userId, PermissionGuard.SUBSCRIPTION_MENU);
        return Result.ok(subscriptionService.tree(id, userId));
    }

    @GetMapping("/{id}/search")
    public Result search(@PathVariable Long id,
                         @RequestParam String q,
                         HttpServletRequest request) {
        Long userId = AuthUtil.getUserId(request);
        permissionGuard.requireMenu(userId, PermissionGuard.SUBSCRIPTION_MENU);
        return Result.ok(subscriptionService.search(id, userId, q));
    }
}
