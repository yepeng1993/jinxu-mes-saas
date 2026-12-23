package com.jinxu.mes.common.exception;

/**
 * 统一错误提示文案
 * <p>所有面向用户的错误 / 提示文案集中在此维护，禁止在各业务类里硬编码字符串。
 * 无参文案用常量；带变量文案用静态方法（重载区分）。</p>
 */
public final class ErrorMsg {

    private ErrorMsg() {
    }

    /* ==================== 通用 ==================== */
    public static final String UNAUTHORIZED = "未登录或登录已过期";
    public static final String FORBIDDEN = "无权限访问";
    public static final String SYSTEM_BUSY = "系统繁忙，请稍后重试";
    /** 数据完整性约束冲突（重复键、外键缺失等）→ 400 */
    public static final String DATA_CONSTRAINT_FAILED = "数据不满足约束，请检查后重试";
    public static final String TENANT_CONTEXT_MISSING = "未设置租户上下文 tenantId";
    /** 请求的资源不存在（404，亦用于隐藏跨租户资源的真实存在性） */
    public static final String RESOURCE_NOT_FOUND = "请求的资源不存在";
    /** 请求方法不支持（405） */
    public static final String METHOD_NOT_ALLOWED = "请求方法不支持";
    /** 数量必须为正数（入库/出库等通用） */
    public static final String QTY_MUST_POSITIVE = "数量必须大于 0";
    /** 余料已被领用 */
    public static final String REMNANT_ALREADY_USED = "该余料已被领用，不可重复领用";

    public static String paramInvalid(String detail) {
        return "参数校验失败: " + detail;
    }

    public static String paramBindFailed(String detail) {
        return "参数绑定失败: " + detail;
    }

    public static String paramConstraintFailed(String detail) {
        return "参数约束失败: " + detail;
    }

    public static String paramError(String detail) {
        return "请求参数错误: " + detail;
    }

    /* ==================== 限流 / 反爬 ==================== */
    /** 请求过于频繁（429） */
    public static final String TOO_MANY_REQUESTS = "请求过于频繁，请稍后再试";
    /** 登录尝试过于频繁（429） */
    public static final String LOGIN_TOO_FREQUENT = "登录尝试过于频繁，请稍后再试";
    /** 非法请求来源（缺少客户端标识头） */
    public static final String ILLEGAL_CLIENT = "非法请求来源";
    /** 登录失败次数过多被锁定的提示 */
    public static String loginLocked(int minutes) {
        return "登录失败次数过多，请 " + minutes + " 分钟后再试";
    }

    /* ==================== 参数校验（DTO 校验注解） ==================== */
    public static final String TENANT_CODE_REQUIRED = "租户编码必填";
    public static final String USERNAME_REQUIRED = "用户名必填";
    public static final String PASSWORD_REQUIRED = "密码必填";
    public static final String SUPPLIER_AND_AMOUNT_REQUIRED = "供应商和总金额必填";

    /* ==================== 采购 / 销售单据（明细行校验） ==================== */
    /** 单价必须大于 0 */
    public static final String UNIT_PRICE_POSITIVE = "单价必须大于 0";
    /** 批次号不能包含空格或中文 */
    public static final String BATCH_NO_INVALID = "批次号不能包含空格或中文";
    /** 定金不能小于 0 */
    public static final String DEPOSIT_AMOUNT_NON_NEGATIVE = "定金不能小于 0";

    /* ==================== 参数校验（物料/模具/质量/成本/工资） ==================== */
    /** 冲次不能小于 0（模具冲次、领用冲次增量） */
    public static final String BASIC_STROKE_INVALID = "冲次不能小于 0";
    /** 维修费用不能小于 0 */
    public static final String BASIC_REPAIR_COST_INVALID = "维修费用不能小于 0";
    /** 数量不能小于 0（合格数 / 不良数） */
    public static final String BASIC_QC_QTY_INVALID = "数量不能小于 0";
    /** 完成数量不能小于 0 */
    public static final String BASIC_WAGE_QTY_INVALID = "完成数量不能小于 0";
    /** 计件单价不能小于 0 */
    public static final String BASIC_WAGE_PRICE_INVALID = "计件单价不能小于 0";

    /* ==================== 鉴权 / 租户 ==================== */
    public static final String TENANT_NOT_FOUND = "租户不存在";
    public static final String TENANT_FROZEN = "租户已被冻结，请联系管理员";
    public static final String LOGIN_FAILED = "用户名或密码错误";
    public static final String USER_DISABLED = "用户已禁用";

    public static String moduleNotOpened(String moduleName) {
        return "当前行业包未开通【" + moduleName + "】模块，请联系管理员配置";
    }

    /* ==================== 能力插件（Agent） ==================== */
    /** 能力不存在（404） */
    public static String agentNotFound(String capability) {
        return "能力不存在: " + capability;
    }
    /** 能力调用失败 */
    public static String agentInvokeFailed(String capability) {
        return "能力调用失败: " + capability;
    }
    /** 能力产物不存在 */
    public static String agentArtifactNotFound(String artifactId) {
        return "能力产物不存在: " + artifactId;
    }

    /* ==================== 物料 ==================== */
    public static final String MATERIAL_NOT_PLATE = "该物料不是板材";

    public static String materialNotFound() {
        return "物料不存在";
    }

    public static String materialNotFound(Object materialId) {
        return "物料不存在: " + materialId;
    }

    public static String materialCodeExists(Object materialCode) {
        return "物料编码已存在: " + materialCode;
    }

    public static String missingTonSheetFactor(Object materialCode) {
        return "板材物料缺少吨/张换算系数: " + materialCode;
    }

    public static String stockInsufficient(Object materialId) {
        return "库存不足：物料ID " + materialId + " 无可用库存";
    }

    /** 库存不足：可用 available，需 action（领用/发料）quantity */
    public static String stockInsufficient(Object materialId, Object available, String action, Object quantity) {
        return "库存不足：物料ID " + materialId + "，可用 " + available + "，需" + action + " " + quantity;
    }

    /** 作废入库单时库存不足：现有 available，需扣减 quantity */
    public static String stockInCancelInsufficient(Object materialId, Object available, Object quantity) {
        return "库存不足，无法作废入库单（物料ID " + materialId + "，现有 " + available + "，需扣减 " + quantity + "）";
    }

    /* ==================== 销售订单 → 生产工单 ==================== */
    /** 销售订单当前状态不允许生成工单（仅「已确认 / 生产中」可生成） */
    public static final String SALES_ORDER_STATUS_NOT_ALLOWED = "当前单据状态不允许生成工单";

    /* ==================== 生产工单 ==================== */
    public static final String ORDER_NOT_FOUND = "工单不存在";
    public static final String PLAN_QTY_REQUIRED = "计划数量必填";

    public static String orderNotStartable(Object status) {
        return "仅待开工工单可开工，当前状态：" + status;
    }

    /* ==================== 报工 ==================== */
    public static final String ORDER_ID_REQUIRED = "工单ID必填";
    public static final String QUALIFIED_QTY_INVALID = "合格数量不能为空且不小于 0";
    /** 不良数量不能小于 0（报工口径） */
    public static final String REPORT_DEFECT_QTY_INVALID = "不良数量不能小于 0";
    /** 工单当前状态不允许报工（仅「生产中」可报工） */
    public static final String REPORT_ORDER_STATUS_NOT_ALLOWED = "当前工单状态不允许报工";
    /** 报工数量超过计划数量（工单级 / 任务级超报拦截） */
    public static final String REPORT_QTY_EXCEED_PLAN = "报工数量超过工单计划数量";
    /** 报工指定的派工任务不存在 */
    public static final String REPORT_TASK_NOT_FOUND = "报工任务不存在";
    /** 报工指定的派工任务与工单不匹配 */
    public static final String REPORT_TASK_ORDER_MISMATCH = "报工任务与工单不匹配";
    /** 派工任务当前状态不允许报工（仅「进行中」可报工） */
    public static final String REPORT_TASK_STATUS_NOT_ALLOWED = "当前派工任务状态不允许报工";

    /* ==================== 入库单 ==================== */
    public static final String STOCK_IN_NOT_FOUND = "入库单不存在";
    public static final String STOCK_IN_WAREHOUSE_REQUIRED = "请选择入库仓库";
    public static final String STOCK_IN_ITEM_EMPTY = "入库明细不能为空";
    public static final String STOCK_IN_ITEM_MATERIAL_MISSING = "入库明细存在未选择的物料";
    public static final String STOCK_IN_NOT_CANCELABLE = "该入库单已作废或不可作废";

    public static String stockInCancelNoStock(Object materialId) {
        return "库存不存在，无法作废入库单（物料ID " + materialId + "）";
    }

    /* ==================== 领料 / 出库单 ==================== */
    public static final String STOCK_OUT_NOT_FOUND = "领料单不存在";
    public static final String STOCK_OUT_WAREHOUSE_REQUIRED = "请选择领料仓库";
    public static final String STOCK_OUT_ITEM_EMPTY = "领料明细不能为空";
    public static final String STOCK_OUT_ITEM_MATERIAL_MISSING = "领料明细存在未选择的物料";
    public static final String STOCK_OUT_NOT_CANCELABLE = "该领料单已作废或不可作废";

    public static String issueQtyMustPositive(Object materialId) {
        return "领料数量必须大于 0（物料ID " + materialId + "）";
    }

    /* ==================== 外协发料 ==================== */
    public static final String OUTSOURCING_ORDER_REQUIRED = "请选择关联工单";
    public static final String OUTSOURCING_SUPPLIER_REQUIRED = "请选择供应商";
    public static final String OUTSOURCING_ISSUE_NOT_FOUND = "发料单不存在";
    public static final String OUTSOURCING_ISSUE_NOT_CANCELABLE = "该发料单已作废或不可作废";
    public static final String OUTSOURCING_ISSUE_ITEM_EMPTY = "发料明细不能为空";
    public static final String OUTSOURCING_ISSUE_ITEM_MATERIAL_MISSING = "发料明细存在未选择的物料";
    public static final String OUTSOURCING_ISSUE_QTY_POSITIVE = "发料数量必须大于 0";

    public static String outsourcingIssueQtyPositive(Object materialId) {
        return "发料数量必须大于 0（物料ID " + materialId + "）";
    }

    public static String outsourcingIssueCancelNoStock(Object materialId) {
        return "库存记录不存在，无法作废发料单（物料ID " + materialId + "）";
    }

    /* ==================== 外协回料 ==================== */
    public static final String OUTSOURCING_RETURN_NOT_FOUND = "回料单不存在";
    public static final String OUTSOURCING_RETURN_NOT_CANCELABLE = "该回料单已作废或不可作废";
    public static final String OUTSOURCING_RETURN_ITEM_EMPTY = "回料明细不能为空";
    public static final String OUTSOURCING_RETURN_ITEM_MATERIAL_MISSING = "回料明细存在未选择的物料";
    public static final String OUTSOURCING_RETURN_QTY_POSITIVE = "回料数量必须大于 0";
    public static final String OUTSOURCING_RETURN_EXCEED = "回料数量超过发料数量";

    public static String outsourcingReturnNoStock(Object materialId) {
        return "库存记录不存在，无法回料（物料ID " + materialId + "）";
    }

    public static String outsourcingReturnCancelNoStock(Object materialId) {
        return "库存记录不存在，无法作废回料单（物料ID " + materialId + "）";
    }

    public static String outsourcingReturnCancelInsufficient(Object materialId) {
        return "库存不足，无法作废回料单（物料ID " + materialId + "）";
    }

    /* ==================== 外协费用 ==================== */
    public static final String OUTSOURCING_FEE_NOT_FOUND = "费用单不存在";
    public static final String OUTSOURCING_FEE_NOT_FOUND_FULL = "外协费用单不存在";
    public static final String OUTSOURCING_FEE_ORDER_REQUIRED = "请至少选择一个工单";
    public static final String OUTSOURCING_FEE_NO_VALID_ORDER = "没有有效的工单可分摊";

    /* ==================== 余料 ==================== */
    public static final String REMNANT_NOT_FOUND = "余料不存在";
    public static final String REMNANT_UNAVAILABLE = "余料不存在或已不可用";
    public static final String REMNANT_ONLY_PLATE = "仅板材物料可生成余料";

    /* ==================== 基础资料（仓库/供应商/工序/产品/客户） ==================== */
    public static final String BASIC_CODE_REQUIRED = "编码必填";
    public static final String BASIC_NAME_REQUIRED = "名称必填";
    /** 联系电话格式错误（须为手机号或带区号座机） */
    public static final String BASIC_PHONE_INVALID = "联系电话格式不正确，请输入手机号或带区号座机";
    /** 联系邮箱格式错误 */
    public static final String BASIC_EMAIL_INVALID = "联系邮箱格式不正确";
    /** 税号格式错误 */
    public static final String BASIC_TAX_NO_INVALID = "税号格式不正确（15~20 位数字或字母）";

    public static String basicNotFound(String resourceName) {
        return resourceName + "不存在";
    }

    public static String basicCodeExists(String resourceName, Object code) {
        return resourceName + "编码已存在: " + code;
    }

    public static String basicInUse(String resourceName) {
        return "该" + resourceName + "已被业务单据引用，无法删除";
    }

    /* ==================== PDA 扫码 ==================== */
    public static final String PDA_CODE_REQUIRED = "扫码内容不能为空";
    public static final String PDA_QTY_POSITIVE = "数量必须大于 0";
    public static final String PDA_TASK_NOT_FOUND = "派工任务不存在";
    public static final String PDA_TASK_NOT_MINE = "该任务不属于当前用户";
    public static final String PDA_TASK_NOT_STARTABLE = "该任务当前状态不可开工";
    public static final String PDA_TASK_NOT_FINISHABLE = "该任务当前状态不可完工";
    /** 并发完工时任务状态已被其它请求变更 */
    public static final String PDA_TASK_STATUS_CHANGED = "任务状态已变更，请刷新后重试";
    /** 任务已被他人领取（并发领取失败） */
    public static final String PDA_TASK_CLAIM_CONFLICT = "任务已被他人领取，请刷新后重试";
    /** 任务当前状态不可领取 */
    public static final String PDA_TASK_NOT_CLAIMABLE = "该任务当前不可领取";
    /** 扫码报工未绑定任务：责任需落到具体任务 */
    public static final String PDA_TASK_REQUIRED = "请先领取任务后再报工";

    /** 无法识别的条码 */
    public static String pdaCodeUnrecognized(Object code) {
        return "无法识别的条码: " + code;
    }

    public static String pdaMaterialNotFound(Object code) {
        return "物料不存在: " + code;
    }

    public static String pdaWarehouseNotFound(Object code) {
        return "仓库不存在: " + code;
    }

    public static String pdaOrderNotFound(Object code) {
        return "工单不存在: " + code;
    }

    /* ==================== 库存 / 生产 / 委外 / 余料 表单校验 ==================== */
    /** 数量不能小于 0 */
    public static final String QTY_NON_NEGATIVE = "数量不能小于 0";
    /** 单位成本不能小于 0 */
    public static final String UNIT_COST_NON_NEGATIVE = "单位成本不能小于 0";
    /** 计划数量必须大于 0 */
    public static final String PLAN_QTY_POSITIVE = "计划数量必须大于 0";
    /** 完工数量不能小于 0 */
    public static final String FINISHED_QTY_NON_NEGATIVE = "完工数量不能小于 0";
    /** 不良数量不能小于 0 */
    public static final String DEFECT_QTY_NON_NEGATIVE = "不良数量不能小于 0";
    /** 存在不良数量时必须选择不良原因 */
    public static final String DEFECT_REASON_REQUIRED = "存在不良数量时必须选择不良原因";
    /** 不良原因不存在 */
    public static final String DEFECT_REASON_NOT_FOUND = "不良原因不存在";
    /** 剩余幅宽不能小于 0 */
    public static final String REMNANT_WIDTH_NON_NEGATIVE = "剩余幅宽不能小于 0";
    /** 剩余长度不能小于 0 */
    public static final String REMNANT_LENGTH_NON_NEGATIVE = "剩余长度不能小于 0";
    /** 损耗率应在 0~1 之间 */
    public static final String SCRAP_RATE_RANGE = "损耗率应在 0~1 之间";
    /** 废料重量不能小于 0 */
    public static final String WASTE_WEIGHT_NON_NEGATIVE = "废料重量不能小于 0";
    /** 总金额不能小于 0 */
    public static final String FEE_AMOUNT_NON_NEGATIVE = "总金额不能小于 0";

    /* ==================== 生产工单状态展示文案 ==================== */
    public static final String ORDER_STATUS_PENDING = "待开工";
    public static final String ORDER_STATUS_PROCESSING = "生产中";
    public static final String ORDER_STATUS_PAUSED = "暂停";
    public static final String ORDER_STATUS_INSPECTING = "待质检";
    public static final String ORDER_STATUS_DONE = "完工";
    public static final String ORDER_STATUS_STOCKED = "已入库";
    public static final String ORDER_STATUS_VOIDED = "作废";

    /** 生产工单状态码 → 展示名称（1=待开工 2=生产中 3=暂停 4=待质检 5=完工 6=已入库 7=作废） */
    public static String orderStatusName(Integer status) {
        if (status == null) {
            return null;
        }
        return switch (status) {
            case 1 -> ORDER_STATUS_PENDING;
            case 2 -> ORDER_STATUS_PROCESSING;
            case 3 -> ORDER_STATUS_PAUSED;
            case 4 -> ORDER_STATUS_INSPECTING;
            case 5 -> ORDER_STATUS_DONE;
            case 6 -> ORDER_STATUS_STOCKED;
            case 7 -> ORDER_STATUS_VOIDED;
            default -> null;
        };
    }

    /* ==================== 状态展示文案 ==================== */
    public static final String TASK_STATUS_RECEIVED = "待接收";
    public static final String TASK_STATUS_PROCESSING = "进行中";
    public static final String TASK_STATUS_PAUSED = "暂停";
    public static final String TASK_STATUS_DONE = "完成";

    /** 派工任务状态码 → 展示名称（1=待接收 2=进行中 3=暂停 4=完成） */
    public static String taskStatusName(Integer status) {
        if (status == null) {
            return null;
        }
        return switch (status) {
            case 1 -> TASK_STATUS_RECEIVED;
            case 2 -> TASK_STATUS_PROCESSING;
            case 3 -> TASK_STATUS_PAUSED;
            case 4 -> TASK_STATUS_DONE;
            default -> null;
        };
    }

    /* ==================== 工序防错联锁 ==================== */

    /** 强制开工未填写原因 */
    public static final String INTERLOCK_FORCE_REASON_REQUIRED = "强制开工必须填写原因";

    /** 当前用户无权强制开工 */
    public static final String INTERLOCK_FORCE_NOT_PERMITTED = "仅管理员或负责人可强制开工";

    /**
     * 前道工序未完工联锁提示。
     *
     * @param prevProcessName 前道工序名称
     * @param prevSeqNo       前道工序序号
     * @return 面向用户的提示文案
     */
    public static String interlockPrevProcessUndone(String prevProcessName, Integer prevSeqNo) {
        return String.format("前道工序「%s」（第%d道）尚未完工，请先完成后再开工",
                prevProcessName == null ? "-" : prevProcessName,
                prevSeqNo == null ? 0 : prevSeqNo);
    }

    /* ==================== 余料优先选料 ==================== */
    public static final String REMNANT_MATCH_PART_SIZE_REQUIRED = "请填写零件的幅宽和长度";
    public static final String REMNANT_MATCH_PART_SIZE_INVALID = "零件幅宽和长度必须大于 0";

    /* ==================== 计件工资 ==================== */
    public static final String WAGE_PERIOD_FORMAT_INVALID = "工资期间格式不正确，应为 yyyy-MM";

    /* ==================== 站内消息通知中心 ==================== */
    /** 公告标题必填 */
    public static final String NOTIFY_TITLE_REQUIRED = "公告标题不能为空";
    /** 公告标题超长 */
    public static final String NOTIFY_TITLE_TOO_LONG = "公告标题不能超过 128 个字符";
    /** 公告正文必填 */
    public static final String NOTIFY_CONTENT_REQUIRED = "公告内容不能为空";
    /** 公告正文超长 */
    public static final String NOTIFY_CONTENT_TOO_LONG = "公告内容不能超过 512 个字符";
    /** 公告级别取值非法 */
    public static final String NOTIFY_LEVEL_INVALID = "公告级别只能是 P0 / P1 / P2";
    /** 消息不存在 */
    public static final String NOTIFY_MESSAGE_NOT_FOUND = "消息不存在或已失效";
}
