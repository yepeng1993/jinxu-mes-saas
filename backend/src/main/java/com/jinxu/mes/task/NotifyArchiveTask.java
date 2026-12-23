package com.jinxu.mes.task;

import com.jinxu.mes.config.NotifyProperties;
import com.jinxu.mes.mapper.NotifyInboxMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 站内消息归档任务。
 *
 * <p>每日 03:00 将「已读且创建时间早于 keep-read-days」的收件箱行按逻辑删除。</p>
 *
 * <p><b>幂等说明</b>：项目的 is_deleted=TRUE 更新天然幂等——已归档的行 read_flag 仍为 TRUE
 * 但 is_deleted 已为 TRUE，会被 SQL 的 {@code is_deleted = FALSE} 条件排除，重复执行不会产生副作用。
 * 本项目为<b>单实例部署</b>，不存在多实例并发重复执行问题；若后续改为多实例，需引入分布式锁
 * 或调度中心（如 xxl-job）保证同一时刻只有一个实例执行。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotifyArchiveTask {

    private final NotifyInboxMapper notifyInboxMapper;

    private final NotifyProperties notifyProperties;

    /**
     * 归档已读过期消息（每日 03:00，使用通知中心专用调度器）。
     */
    @Scheduled(cron = "0 0 3 * * ?", scheduler = "notifyTaskScheduler")
    public void archive() {
        int keepReadDays = notifyProperties.getKeepReadDays();
        LocalDateTime cutoff = LocalDateTime.now().minusDays(keepReadDays);
        int archived = notifyInboxMapper.archiveReadBefore(cutoff);
        if (archived > 0) {
            log.info("[Notify] 归档已读消息 {} 条（keep-read-days={}, cutoff={}）", archived, keepReadDays, cutoff);
        } else {
            log.debug("[Notify] 无需要归档的已读消息（cutoff={}）", cutoff);
        }
    }
}
