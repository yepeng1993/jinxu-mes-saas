package com.jinxu.mes.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaMode;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.NotifyPublishDTO;
import com.jinxu.mes.service.NotifyService;
import com.jinxu.mes.vo.NotifyMessageVO;
import com.jinxu.mes.vo.NotifyUnreadVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 站内消息通知中心接口。
 *
 * <p>契约与设计文档 6.1 一致；前端请求前缀由 context-path（/api）提供，
 * 全部操作只作用于当前登录用户的收件箱，前端传入的 receiverId 一律忽略。</p>
 */
@Tag(name = "站内消息", description = "站内消息通知中心：投递/查询/已读/公告发布")
@RestController
@RequestMapping("/notify")
@RequiredArgsConstructor
public class NotifyController {

    private final NotifyService notifyService;

    @Operation(summary = "我的消息分页查询")
    @GetMapping("/page")
    public R<PageResult<NotifyMessageVO>> page(@RequestParam(defaultValue = "1") long page,
                                               @RequestParam(defaultValue = "20") long pageSize,
                                               @RequestParam(required = false) String category,
                                               @RequestParam(required = false) String status,
                                               @RequestParam(required = false) String keyword) {
        return R.ok(notifyService.page(page, pageSize, category, status, keyword));
    }

    @Operation(summary = "消息详情")
    @GetMapping("/detail/{id}")
    public R<NotifyMessageVO> detail(@PathVariable Long id) {
        return R.ok(notifyService.detail(id));
    }

    @Operation(summary = "未读数（铃铛角标，只读 Redis）")
    @GetMapping("/unread-count")
    public R<NotifyUnreadVO> unreadCount() {
        return R.ok(notifyService.unreadCount());
    }

    @Operation(summary = "单条置为已读")
    @PostMapping("/{id}/read")
    public R<Void> read(@PathVariable Long id) {
        notifyService.read(id);
        return R.ok();
    }

    @Operation(summary = "全部置为已读（可按分类）")
    @PostMapping("/read-all")
    public R<Integer> readAll(@RequestParam(required = false) String category) {
        return R.ok(notifyService.readAll(category));
    }

    @Operation(summary = "待办去处理（置已读并标记已办）")
    @PostMapping("/{id}/handle")
    public R<Void> handle(@PathVariable Long id) {
        notifyService.handle(id);
        return R.ok();
    }

    @Operation(summary = "发布系统公告（仅管理员；receiverRole 为空=全员）")
    @SaCheckRole(value = {"ADMIN", "BOSS"}, mode = SaMode.OR)
    @PostMapping("/publish")
    public R<Integer> publish(@Valid @RequestBody NotifyPublishDTO dto) {
        return R.ok(notifyService.publish(dto));
    }
}
