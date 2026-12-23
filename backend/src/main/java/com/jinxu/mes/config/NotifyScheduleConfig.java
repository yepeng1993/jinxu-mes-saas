package com.jinxu.mes.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * 通知中心定时任务调度器配置。
 *
 * <p>按阿里规约手动创建线程池（禁止使用 {@link java.util.concurrent.Executors}）；
 * 统一使用 notify-scan- 线程名前缀，配置优雅停机与 CallerRunsPolicy，
 * 避免任务堆积时被静默丢弃。</p>
 */
@Configuration
public class NotifyScheduleConfig {

    /** 调度线程数：通知扫描与归档任务量小，固定 2 个即可，避免多任务争抢 */
    private static final int POOL_SIZE = 2;

    /** 优雅停机最长等待秒数 */
    private static final int AWAIT_SECONDS = 30;

    /**
     * 通知中心专用调度器。
     *
     * @return 手动装配的 {@link ThreadPoolTaskScheduler}
     */
    @Bean("notifyTaskScheduler")
    public ThreadPoolTaskScheduler notifyTaskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(POOL_SIZE);
        scheduler.setThreadNamePrefix("notify-scan-");
        // 停机时等待正在执行的任务结束，避免归档/扫描半途中断
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        scheduler.setAwaitTerminationSeconds(AWAIT_SECONDS);
        // 线程池饱和时由调用线程执行，宁可阻塞也不要丢弃扫描任务
        scheduler.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        return scheduler;
    }
}
