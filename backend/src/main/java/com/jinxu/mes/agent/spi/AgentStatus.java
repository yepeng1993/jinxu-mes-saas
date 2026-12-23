package com.jinxu.mes.agent.spi;

/**
 * 能力调用状态。
 *
 * <ul>
 *   <li>{@link #SUCCESS} —— 正常完成，payload 可用</li>
 *   <li>{@link #NEED_CONFIRM} —— 结果需人工确认（如套料方案存在取舍，需用户拍板）</li>
 *   <li>{@link #FAIL} —— 失败，payload 携带错误信息，或由抛出业务异常表达</li>
 * </ul>
 */
public enum AgentStatus {

    SUCCESS,

    NEED_CONFIRM,

    FAIL
}
