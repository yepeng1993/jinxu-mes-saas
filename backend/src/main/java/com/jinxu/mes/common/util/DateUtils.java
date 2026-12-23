package com.jinxu.mes.common.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * 时间格式化统一工具。
 * <p>
 * 全系统日期/时间格式的唯一来源：既供 Jackson 序列化配置复用，也供单号生成、
 * 报表文件名、图表标签等场景使用，避免各处 {@code DateTimeFormatter.ofPattern("yyyyMMdd")}
 * 重复书写导致格式漂移。
 * </p>
 */
public final class DateUtils {

    /** 日期时间格式：yyyy-MM-dd HH:mm:ss（前后端 JSON 契约） */
    public static final String PATTERN_DATE_TIME = "yyyy-MM-dd HH:mm:ss";
    /** 日期格式：yyyy-MM-dd（前后端 JSON 契约） */
    public static final String PATTERN_DATE = "yyyy-MM-dd";
    /** 时间格式：HH:mm:ss（前后端 JSON 契约） */
    public static final String PATTERN_TIME = "HH:mm:ss";
    /** 紧凑日期：yyyyMMdd（单号前缀等） */
    public static final String PATTERN_COMPACT_DATE = "yyyyMMdd";
    /** 文件名时间戳：yyyyMMdd_HHmmss（导出文件名等） */
    public static final String PATTERN_FILE_TIMESTAMP = "yyyyMMdd_HHmmss";

    /** 复用预构建的格式化器，避免高频调用时重复创建 */
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern(PATTERN_DATE_TIME);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern(PATTERN_DATE);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern(PATTERN_TIME);
    private static final DateTimeFormatter COMPACT_DATE = DateTimeFormatter.ofPattern(PATTERN_COMPACT_DATE);
    private static final DateTimeFormatter FILE_TIMESTAMP = DateTimeFormatter.ofPattern(PATTERN_FILE_TIMESTAMP);

    private DateUtils() {
    }

    /** 按指定 pattern 格式化日期时间（pattern 动态的场景，如单号规则中的日期格式） */
    public static String format(LocalDateTime dateTime, String pattern) {
        return dateTime.format(DateTimeFormatter.ofPattern(pattern));
    }

    /** 按指定 pattern 格式化日期（pattern 动态的场景，如单号规则中的日期格式） */
    public static String format(LocalDate date, String pattern) {
        return date.format(DateTimeFormatter.ofPattern(pattern));
    }

    /** 今天，格式 yyyyMMdd（单号日期段） */
    public static String todayCompact() {
        return LocalDate.now().format(COMPACT_DATE);
    }

    /** 当前时间戳，格式 yyyyMMdd_HHmmss（导出文件名） */
    public static String timestampForFile() {
        return LocalDateTime.now().format(FILE_TIMESTAMP);
    }

    /** 标准日期时间格式字符串：yyyy-MM-dd HH:mm:ss */
    public static String formatDateTime(LocalDateTime dateTime) {
        return dateTime == null ? null : dateTime.format(DATE_TIME);
    }

    /** 标准日期格式字符串：yyyy-MM-dd */
    public static String formatDate(LocalDate date) {
        return date == null ? null : date.format(DATE);
    }

    /** 标准时间格式字符串：HH:mm:ss */
    public static String formatTime(LocalTime time) {
        return time == null ? null : time.format(TIME);
    }

    /** 标准日期时间格式化器（供 Jackson 等复用同一规则） */
    public static DateTimeFormatter dateTimeFormatter() {
        return DATE_TIME;
    }

    /** 标准日期格式化器 */
    public static DateTimeFormatter dateFormatter() {
        return DATE;
    }

    /** 标准时间格式化器 */
    public static DateTimeFormatter timeFormatter() {
        return TIME;
    }
}
