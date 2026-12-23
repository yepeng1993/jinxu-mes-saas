package com.jinxu.mes.service;

import com.jinxu.mes.config.RateLimitProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * 登录失败计数与锁定（防暴力破解）
 * <p>键 {@code login_fail:{tenantCode}:{username}} 记录连续失败次数，TTL = 锁定时长；
 * 登录成功后清零。Redis 异常时一律放行（fail-open），避免误锁正常用户。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LoginAttemptService {

    private static final String KEY_PREFIX = "login_fail:";

    private final StringRedisTemplate redis;
    private final RateLimitProperties props;

    /** 锁定时长（分钟），供提示文案使用 */
    public int lockMinutes() {
        return props.getLoginLockMinutes();
    }

    /** 当前账号是否已被锁定 */
    public boolean isLocked(String tenantCode, String username) {
        if (!props.isEnabled() || isBlank(tenantCode) || isBlank(username)) {
            return false;
        }
        try {
            String v = redis.opsForValue().get(key(tenantCode, username));
            return v != null && Integer.parseInt(v) >= props.getLoginFailThreshold();
        } catch (Exception e) {
            log.error("[Login] 读取失败计数异常，放行: {}", e.getMessage());
            return false;
        }
    }

    /** 记录一次登录失败 */
    public void recordFailure(String tenantCode, String username) {
        if (!props.isEnabled() || isBlank(tenantCode) || isBlank(username)) {
            return;
        }
        try {
            String key = key(tenantCode, username);
            Long n = redis.opsForValue().increment(key);
            if (n != null && n == 1L) {
                redis.expire(key, props.getLoginLockMinutes(), TimeUnit.MINUTES);
            }
        } catch (Exception e) {
            log.error("[Login] 记录失败计数异常: {}", e.getMessage());
        }
    }

    /** 登录成功，清零失败计数 */
    public void reset(String tenantCode, String username) {
        if (isBlank(tenantCode) || isBlank(username)) {
            return;
        }
        try {
            redis.delete(key(tenantCode, username));
        } catch (Exception e) {
            log.error("[Login] 清零失败计数异常: {}", e.getMessage());
        }
    }

    private String key(String tenantCode, String username) {
        return KEY_PREFIX + tenantCode + ":" + username;
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
