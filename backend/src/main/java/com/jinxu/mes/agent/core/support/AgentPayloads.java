package com.jinxu.mes.agent.core.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * 能力 payload 构造工具，集中处理 JSON 节点的创建，避免各处散落 ObjectMapper 依赖。
 */
public final class AgentPayloads {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private AgentPayloads() {
    }

    /**
     * 构造空对象节点。
     *
     * @return 对象节点
     */
    public static ObjectNode object() {
        return MAPPER.createObjectNode();
    }

    /**
     * 构造空数组节点。
     *
     * @return 数组节点
     */
    public static ArrayNode array() {
        return MAPPER.createArrayNode();
    }

    /**
     * 读取数组字段，缺失或非数组返回空数组节点。
     *
     * @param node  节点
     * @param field 字段名
     * @return 数组节点
     */
    public static ArrayNode childArray(JsonNode node, String field) {
        if (node == null) {
            return array();
        }
        JsonNode v = node.get(field);
        return (v == null || !v.isArray()) ? array() : (ArrayNode) v;
    }

    /**
     * 构造错误信息 payload。
     *
     * @param message 错误信息
     * @return 错误 payload
     */
    public static ObjectNode error(String message) {
        ObjectNode node = object();
        node.put("error", message);
        return node;
    }

    /**
     * 判断 payload 是否为空（null / null 节点 / 空对象）。
     *
     * @param payload 节点
     * @return {@code true} 为空
     */
    public static boolean isEmpty(JsonNode payload) {
        return payload == null || payload.isNull() || payload.isMissingNode();
    }

    /**
     * 读取数值字段，非数值返回 0。
     *
     * @param node  节点
     * @param field 字段名
     * @return 数值
     */
    public static double num(JsonNode node, String field) {
        if (node == null) {
            return 0;
        }
        JsonNode v = node.get(field);
        if (v == null || !v.isNumber()) {
            return 0;
        }
        return v.asDouble();
    }

    /**
     * 读取整数字段，非数值返回 0。
     *
     * @param node  节点
     * @param field 字段名
     * @return 整数
     */
    public static int intVal(JsonNode node, String field) {
        return (int) num(node, field);
    }

    /**
     * 读取文本字段，缺失返回空串。
     *
     * @param node  节点
     * @param field 字段名
     * @return 文本
     */
    public static String text(JsonNode node, String field) {
        if (node == null) {
            return "";
        }
        JsonNode v = node.get(field);
        return v == null || v.isNull() ? "" : v.asText();
    }

    /**
     * 读取子节点，缺失返回空对象节点。
     *
     * @param node  节点
     * @param field 字段名
     * @return 子节点
     */
    public static ObjectNode child(JsonNode node, String field) {
        if (node == null) {
            return object();
        }
        JsonNode v = node.get(field);
        return (v == null || v.isNull()) ? object() : (ObjectNode) v;
    }
}
