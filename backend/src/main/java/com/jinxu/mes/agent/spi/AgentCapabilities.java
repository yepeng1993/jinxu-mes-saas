package com.jinxu.mes.agent.spi;

/**
 * 能力码（Capability Code，长期稳定契约）。
 *
 * <p>能力码是 Agent 与业务之间的稳定契约，谨慎命名、一经确定不轻易变更。
 * 各能力对应产物见《金序MES-图纸上传产物规格说明书》A~E：</p>
 *
 * <ul>
 *   <li>{@link #DRAWING_PARSE} —— A 图纸解析</li>
 *   <li>{@link #MATERIAL_BUDGET} —— B 用料预算</li>
 *   <li>{@link #COST_ESTIMATE} —— C 成本测算</li>
 *   <li>{@link #QUOTATION_GENERATE} —— C 报价单</li>
 *   <li>{@link #PRODUCTION_TASK} —— D 工单/领料</li>
 * </ul>
 *
 * @see com.jinxu.mes.agent.spi.MesAgent
 */
public final class AgentCapabilities {

    private AgentCapabilities() {
    }

    /** A 图纸解析：解析上传的图纸，产出零件/尺寸/工艺等结构化信息 */
    public static final String DRAWING_PARSE = "drawing.parse";

    /** B 用料预算：套料排版、材料用量与利用率、余料估算 */
    public static final String MATERIAL_BUDGET = "material.budget";

    /** B1 几何套料排版：零件轮廓 → 真实排版坐标/利用率/余料（优先云函数，本地矩形兜底） */
    public static final String NESTING_LAYOUT = "nesting.layout";

    /** C 成本测算：基于用料 + 工时 + 表面处理 + 模具费 测算全链路成本 */
    public static final String COST_ESTIMATE = "cost.estimate";

    /** C 报价单：基于成本测算生成对外报价单 */
    public static final String QUOTATION_GENERATE = "quotation.generate";

    /** D 工单生成：基于用料/成本 + 工艺模板生成工单/领料信息 */
    public static final String PRODUCTION_TASK = "production.task.generate";
}
