package com.jinxu.mes.config;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateDeserializer;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateSerializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalTimeSerializer;
import com.jinxu.mes.common.util.DateUtils;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.TimeZone;

/**
 * Jackson 全局序列化配置。
 * <p>
 * 统一约定前后端 JSON 契约：
 * <ul>
 *     <li>金额等 {@link BigDecimal} 统一序列化为字符串，避免前端 JavaScript 浮点精度丢失；</li>
 *     <li>日期时间统一格式：{@link LocalDateTime} 为 {@code yyyy-MM-dd HH:mm:ss}，
 *     {@link LocalDate} 为 {@code yyyy-MM-dd}，{@link LocalTime} 为 {@code HH:mm:ss}；</li>
 *     <li>静态时区固定为 {@code GMT+8}。</li>
 * </ul>
 * 仅调整序列化，{@link BigDecimal} 的 JSON number 入参仍可正常反序列化。
 * </p>
 */
@Configuration
public class JacksonConfig {

    /** 时区：东八区 */
    private static final String TIME_ZONE = "GMT+8";

    /**
     * 注册全局 Jackson 序列化/反序列化定制
     *
     * @return Jackson 构建器定制器
     */
    @Bean
    public Jackson2ObjectMapperBuilderCustomizer jacksonCustomizer() {
        // 日期格式统一由 DateUtils 提供，避免序列化契约与业务格式化各维护一份导致漂移
        DateTimeFormatter dateTimeFormatter = DateUtils.dateTimeFormatter();
        DateTimeFormatter dateFormatter = DateUtils.dateFormatter();
        DateTimeFormatter timeFormatter = DateUtils.timeFormatter();
        return builder -> {
            // 金额（BigDecimal）序列化为字符串，防止精度丢失；反序列化保持默认，数字/字符串入参均可用
            builder.serializerByType(BigDecimal.class, ToStringSerializer.instance);
            // 日期时间：序列化与反序列化成对配置，保证前后端格式一致
            builder.serializerByType(LocalDateTime.class, new LocalDateTimeSerializer(dateTimeFormatter));
            builder.deserializerByType(LocalDateTime.class, new LocalDateTimeDeserializer(dateTimeFormatter));
            builder.serializerByType(LocalDate.class, new LocalDateSerializer(dateFormatter));
            builder.deserializerByType(LocalDate.class, new LocalDateDeserializer(dateFormatter));
            builder.serializerByType(LocalTime.class, new LocalTimeSerializer(timeFormatter));
            builder.deserializerByType(LocalTime.class, new LocalTimeDeserializer(timeFormatter));
            // 严格反序列化：拒绝请求体中未定义的字段，避免字段名拼写错误被静默忽略后落库脏数据
            builder.featuresToEnable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
            // 静态时区
            builder.timeZone(TimeZone.getTimeZone(TIME_ZONE));
        };
    }
}
