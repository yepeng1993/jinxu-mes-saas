package com.jinxu.mes;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 核心链路集成测试（真实 Spring 容器 + PostgreSQL + Redis）
 * 验证：前端请求 → Controller → Service → 数据库 → 响应 全链路连通
 * 说明：MockMvc 路径不含 context-path(/api)；@Transactional 保证用例结束后回滚。
 *      激活 test 环境（application-test.yml）关闭限流/反爬，避免未携带 X-Client 头被 403 拦截。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
class CoreChainIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String token;
    private Long tenantId;

    private static final String AUTH = "Authorization";

    @BeforeEach
    void login() throws Exception {
        String resp = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tenantCode\":\"metal_demo\",\"username\":\"admin\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn().getResponse().getContentAsString();
        JsonNode data = objectMapper.readTree(resp).get("data");
        assertNotNull(data, "登录返回 data 不应为空");
        token = data.get("token").asText();
        tenantId = data.get("tenantId").asLong();
        assertNotNull(token);
    }

    @Test
    @DisplayName("登录 → profile → menus 全链路")
    void login_profile_menus() throws Exception {
        mockMvc.perform(get("/auth/profile").header(AUTH, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.user.username").value("admin"))
                .andExpect(jsonPath("$.data.tenant.code").value("metal_demo"));

        mockMvc.perform(get("/auth/menus").header(AUTH, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @DisplayName("基础资料 + 物料分页链路")
    void basic_and_material() throws Exception {
        for (String path : new String[]{"/basic/warehouse/list", "/basic/product/list",
                "/basic/process/list", "/basic/supplier/list", "/basic/customer/list"}) {
            mockMvc.perform(get(path).header(AUTH, token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200));
        }
        mockMvc.perform(get("/material/page").param("page", "1").param("pageSize", "10").header(AUTH, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.records").isArray());
    }

    @Test
    @DisplayName("库存/流水/外协/成本 只读接口链路")
    void read_endpoints() throws Exception {
        for (String path : new String[]{"/stock/page", "/stock-in/page", "/stock-out/page",
                "/stock-flow/page", "/remnant/page", "/production-order/page",
                "/outsourcing-issue/page", "/outsourcing-return/page", "/outsourcing-fee/page",
                "/order-cost/gross-profit"}) {
            mockMvc.perform(get(path).header(AUTH, token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200));
        }
    }

    @Test
    @DisplayName("全链路：入库 → 库存增加 → 流水对平（请求→处理→落库）")
    void stockIn_chain_reconcileBalanced() throws Exception {
        Long warehouseId = jdbcTemplate.queryForObject(
                "SELECT id FROM t_warehouse WHERE tenant_id = ? AND is_deleted = FALSE ORDER BY id LIMIT 1",
                Long.class, tenantId);
        Long materialId = jdbcTemplate.queryForObject(
                "SELECT id FROM t_material WHERE tenant_id = ? AND is_deleted = FALSE ORDER BY id LIMIT 1",
                Long.class, tenantId);
        assertNotNull(warehouseId, "缺少仓库种子数据");
        assertNotNull(materialId, "缺少物料种子数据");

        String body = "{"
                + "\"docType\":\"PURCHASE\","
                + "\"warehouseId\":" + warehouseId + ","
                + "\"items\":[{\"materialId\":" + materialId
                + ",\"quantity\":10,\"unitCost\":5,\"batchNo\":\"IT-BATCH-1\"}]}";

        mockMvc.perform(post("/stock-in").header(AUTH, token)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 落库校验：t_stock 与 t_stock_flow 均应有该物料的记录
        Integer stockRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM t_stock WHERE tenant_id = ? AND material_id = ?",
                Integer.class, tenantId, materialId);
        assertTrue(stockRows != null && stockRows > 0, "入库后应有库存记录");

        Integer flowRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM t_stock_flow WHERE tenant_id = ? AND material_id = ? AND biz_type = 'STOCK_IN'",
                Integer.class, tenantId, materialId);
        assertTrue(flowRows != null && flowRows > 0, "入库后应有入库流水");

        // 对平：库存合计 = 流水合计
        mockMvc.perform(get("/stock-flow/reconcile").header(AUTH, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.balanced").value(true));

        // 库存分页接口能查到
        mockMvc.perform(get("/stock/page").param("page", "1").param("pageSize", "20").header(AUTH, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    @DisplayName("未携带 token 访问业务接口返回 401")
    void unauthorized() throws Exception {
        mockMvc.perform(get("/material/page"))
                .andExpect(status().isUnauthorized());
    }
}
