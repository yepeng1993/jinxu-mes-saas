/**
 * 业务字典常量
 * <p>状态码 → 展示文案 / 标签类型的唯一映射点，禁止在组件模板里内联映射。</p>
 */

/** 派工任务状态（对齐后端 t_order_task.status） */
export const TASK_STATUS = {
  /** 待接收 */
  RECEIVED: 1,
  /** 进行中 */
  PROCESSING: 2,
  /** 暂停 */
  PAUSED: 3,
  /** 完成 */
  DONE: 4
}

const TASK_STATUS_TEXT = {
  [TASK_STATUS.RECEIVED]: '待接收',
  [TASK_STATUS.PROCESSING]: '进行中',
  [TASK_STATUS.PAUSED]: '暂停',
  [TASK_STATUS.DONE]: '完成'
}

const TASK_STATUS_TAG = {
  [TASK_STATUS.RECEIVED]: 'info',
  [TASK_STATUS.PROCESSING]: 'primary',
  [TASK_STATUS.PAUSED]: 'warning',
  [TASK_STATUS.DONE]: 'success'
}

/**
 * 派工任务状态 → 展示文案
 * @param {number} status 状态码
 * @returns {string} 展示文案
 */
export function taskStatusText(status) {
  return TASK_STATUS_TEXT[status] ?? '未知'
}

/**
 * 派工任务状态 → el-tag 类型
 * @param {number} status 状态码
 * @returns {string} el-tag type
 */
export function taskStatusTag(status) {
  return TASK_STATUS_TAG[status] ?? 'info'
}

/** 扫码条码类型（对齐后端 PdaResolveVO.codeType） */
export const CODE_TYPE = {
  /** 工单 */
  ORDER: 'ORDER',
  /** 物料 */
  MATERIAL: 'MATERIAL',
  /** 库位 */
  LOCATION: 'LOCATION',
  /** 仓库 */
  WAREHOUSE: 'WAREHOUSE'
}

const CODE_TYPE_TEXT = {
  [CODE_TYPE.ORDER]: '工单',
  [CODE_TYPE.MATERIAL]: '物料',
  [CODE_TYPE.LOCATION]: '库位',
  [CODE_TYPE.WAREHOUSE]: '仓库'
}

/**
 * 条码类型 → 展示文案
 * @param {string} type 条码类型
 * @returns {string} 展示文案
 */
export function codeTypeText(type) {
  return CODE_TYPE_TEXT[type] ?? '未知'
}

/** 生产工单状态（对齐后端 t_production_order.status） */
export const PRODUCTION_STATUS = {
  /** 待开工 */
  PENDING: 1,
  /** 生产中 */
  PROCESSING: 2,
  /** 暂停 */
  PAUSED: 3,
  /** 待质检 */
  INSPECTING: 4,
  /** 完工 */
  DONE: 5,
  /** 已入库 */
  STOCKED: 6,
  /** 作废 */
  VOIDED: 7
}

const PRODUCTION_STATUS_TEXT = {
  [PRODUCTION_STATUS.PENDING]: '待开工',
  [PRODUCTION_STATUS.PROCESSING]: '生产中',
  [PRODUCTION_STATUS.PAUSED]: '暂停',
  [PRODUCTION_STATUS.INSPECTING]: '待质检',
  [PRODUCTION_STATUS.DONE]: '完工',
  [PRODUCTION_STATUS.STOCKED]: '已入库',
  [PRODUCTION_STATUS.VOIDED]: '作废'
}

const PRODUCTION_STATUS_TAG = {
  [PRODUCTION_STATUS.PENDING]: 'info',
  [PRODUCTION_STATUS.PROCESSING]: 'primary',
  [PRODUCTION_STATUS.PAUSED]: 'warning',
  [PRODUCTION_STATUS.INSPECTING]: 'warning',
  [PRODUCTION_STATUS.DONE]: 'success',
  [PRODUCTION_STATUS.STOCKED]: 'success',
  [PRODUCTION_STATUS.VOIDED]: 'danger'
}

/**
 * 生产工单状态 → 展示文案
 * @param {number} status 状态码
 * @returns {string} 展示文案
 */
export function productionStatusText(status) {
  return PRODUCTION_STATUS_TEXT[status] ?? '未知'
}

/**
 * 生产工单状态 → el-tag 类型
 * @param {number} status 状态码
 * @returns {string} el-tag type
 */
export function productionStatusTag(status) {
  return PRODUCTION_STATUS_TAG[status] ?? 'info'
}

/** 生产工单状态下拉选项（筛选/表单用） */
export const PRODUCTION_STATUS_OPTIONS = Object.entries(PRODUCTION_STATUS_TEXT).map(
  ([value, label]) => ({ value: Number(value), label })
)

/** 余料台账状态（对齐后端 t_remnant.status） */
export const REMNANT_STATUS = {
  /** 可用 */
  AVAILABLE: 1,
  /** 已领用 */
  USED: 2,
  /** 已报废 */
  SCRAPPED: 3
}

const REMNANT_STATUS_TEXT = {
  [REMNANT_STATUS.AVAILABLE]: '可用',
  [REMNANT_STATUS.USED]: '已领用',
  [REMNANT_STATUS.SCRAPPED]: '已报废'
}

const REMNANT_STATUS_TAG = {
  [REMNANT_STATUS.AVAILABLE]: 'success',
  [REMNANT_STATUS.USED]: 'info',
  [REMNANT_STATUS.SCRAPPED]: 'danger'
}

/**
 * 余料状态 → 展示文案
 * @param {number} status 状态码
 * @returns {string} 展示文案
 */
export function remnantStatusText(status) {
  return REMNANT_STATUS_TEXT[status] ?? '未知'
}

/**
 * 余料状态 → el-tag 类型
 * @param {number} status 状态码
 * @returns {string} el-tag type
 */
export function remnantStatusTag(status) {
  return REMNANT_STATUS_TAG[status] ?? 'info'
}

/** 余料状态下拉选项 */
export const REMNANT_STATUS_OPTIONS = Object.entries(REMNANT_STATUS_TEXT).map(([value, label]) => ({
  value: Number(value),
  label
}))

/** 出入库 / 外协单据状态（1 已作废 / 2 有效） */
export const DOC_STATUS = {
  /** 已作废 */
  VOIDED: 1,
  /** 有效（已入库 / 已领料 / 已发料 / 已回料） */
  EFFECTIVE: 2
}

/** 各单据「有效」态的业务文案 */
export const DOC_EFFECTIVE_TEXT = {
  STOCK_IN: '已入库',
  STOCK_OUT: '已领料',
  OUTSOURCE_ISSUE: '已发料',
  OUTSOURCE_RETURN: '已回料',
  PURCHASE_RECEIPT: '已入库'
}

/**
 * 单据状态 → 展示文案
 * @param {number} status 状态码
 * @param {string} effectiveText 「有效」态的业务文案
 * @returns {string} 展示文案
 */
export function docStatusText(status, effectiveText) {
  if (status === DOC_STATUS.EFFECTIVE) return effectiveText ?? '有效'
  if (status === DOC_STATUS.VOIDED) return '已作废'
  return '未知'
}

/**
 * 单据状态 → el-tag 类型
 * @param {number} status 状态码
 * @returns {string} el-tag type
 */
export function docStatusTag(status) {
  if (status === DOC_STATUS.EFFECTIVE) return 'success'
  return 'info'
}

/** 单据状态下拉选项 */
export const DOC_STATUS_OPTIONS = [
  { value: DOC_STATUS.EFFECTIVE, label: '有效' },
  { value: DOC_STATUS.VOIDED, label: '已作废' }
]

/**
 * 单据状态筛选选项（按业务文案生成，「有效」态显示业务名）
 * @param {string} effectiveText 「有效」态的业务文案
 * @returns {Array<{value:number,label:string}>} 选项
 */
export function docStatusOptions(effectiveText) {
  return [
    { value: DOC_STATUS.EFFECTIVE, label: effectiveText ?? '有效' },
    { value: DOC_STATUS.VOIDED, label: '已作废' }
  ]
}

/** 入库单据类型（对齐后端 t_stock_in.doc_type） */
export const STOCK_IN_DOC_TYPE = {
  /** 采购入库 */
  PURCHASE: 'PURCHASE',
  /** 成品入库 */
  FINISHED: 'FINISHED',
  /** 退料入库 */
  RETURN: 'RETURN',
  /** 外协入库 */
  OUTSOURCE: 'OUTSOURCE',
  /** 余料入库 */
  REMNANT: 'REMNANT'
}

const STOCK_IN_DOC_TYPE_TEXT = {
  [STOCK_IN_DOC_TYPE.PURCHASE]: '采购入库',
  [STOCK_IN_DOC_TYPE.FINISHED]: '成品入库',
  [STOCK_IN_DOC_TYPE.RETURN]: '退料入库',
  [STOCK_IN_DOC_TYPE.OUTSOURCE]: '外协入库',
  [STOCK_IN_DOC_TYPE.REMNANT]: '余料入库'
}

/**
 * 入库类型 → 展示文案
 * @param {string} type 单据类型
 * @returns {string} 展示文案
 */
export function stockInDocTypeText(type) {
  return STOCK_IN_DOC_TYPE_TEXT[type] ?? type ?? '-'
}

/** 入库类型下拉选项（筛选用，含全部类型） */
export const STOCK_IN_DOC_TYPE_OPTIONS = Object.entries(STOCK_IN_DOC_TYPE_TEXT).map(
  ([value, label]) => ({ value, label })
)

/** 新建时可选的入库类型（退料入库走同一套机制，ref_order_no 存原领料单号） */
export const STOCK_IN_CREATE_DOC_TYPE_OPTIONS = [
  { value: STOCK_IN_DOC_TYPE.PURCHASE, label: STOCK_IN_DOC_TYPE_TEXT[STOCK_IN_DOC_TYPE.PURCHASE] },
  { value: STOCK_IN_DOC_TYPE.RETURN, label: STOCK_IN_DOC_TYPE_TEXT[STOCK_IN_DOC_TYPE.RETURN] }
]

/** 外协费用分摊方式（对齐后端 settle_method） */
export const SETTLE_METHOD = {
  /** 按工单平均 */
  BY_ORDER: 'BY_ORDER',
  /** 按数量 */
  BY_QTY: 'BY_QTY',
  /** 按重量（板材） */
  BY_WEIGHT: 'BY_WEIGHT',
  /** 按回料数量占比 */
  BY_RETURN_QTY: 'BY_RETURN_QTY'
}

const SETTLE_METHOD_TEXT = {
  [SETTLE_METHOD.BY_ORDER]: '按工单平均',
  [SETTLE_METHOD.BY_QTY]: '按数量',
  [SETTLE_METHOD.BY_WEIGHT]: '按重量',
  [SETTLE_METHOD.BY_RETURN_QTY]: '按回料数量占比'
}

/**
 * 分摊方式 → 展示文案
 * @param {string} method 分摊方式
 * @returns {string} 展示文案
 */
export function settleMethodText(method) {
  return SETTLE_METHOD_TEXT[method] ?? method ?? '-'
}

/** 分摊方式选项 */
export const SETTLE_METHOD_OPTIONS = [
  { value: SETTLE_METHOD.BY_ORDER, label: '按工单平均' },
  { value: SETTLE_METHOD.BY_QTY, label: '按数量' },
  { value: SETTLE_METHOD.BY_WEIGHT, label: '按重量（板材）' },
  { value: SETTLE_METHOD.BY_RETURN_QTY, label: '按回料数量占比' }
]

/** 用户状态（对齐后端 t_user.status） */
export const USER_STATUS = {
  /** 禁用 */
  DISABLED: 0,
  /** 正常 */
  ENABLED: 1
}

const USER_STATUS_TEXT = {
  [USER_STATUS.DISABLED]: '禁用',
  [USER_STATUS.ENABLED]: '正常'
}

const USER_STATUS_TAG = {
  [USER_STATUS.DISABLED]: 'info',
  [USER_STATUS.ENABLED]: 'success'
}

/**
 * 用户状态 → 展示文案
 * @param {number} status 状态码
 * @returns {string} 展示文案
 */
export function userStatusText(status) {
  return USER_STATUS_TEXT[status] ?? '未知'
}

/**
 * 用户状态 → el-tag 类型
 * @param {number} status 状态码
 * @returns {string} el-tag type
 */
export function userStatusTag(status) {
  return USER_STATUS_TAG[status] ?? 'info'
}

/** 用户状态选项 */
export const USER_STATUS_OPTIONS = [
  { value: USER_STATUS.ENABLED, label: USER_STATUS_TEXT[USER_STATUS.ENABLED] },
  { value: USER_STATUS.DISABLED, label: USER_STATUS_TEXT[USER_STATUS.DISABLED] }
]

/** 用户角色类型（对齐后端 t_user.role_type） */
export const ROLE_TYPE = {
  ADMIN: 'ADMIN',
  INTERNAL: 'INTERNAL',
  WAREHOUSE: 'WAREHOUSE',
  ENGINEER: 'ENGINEER',
  WORKER: 'WORKER',
  BOSS: 'BOSS'
}

const ROLE_TYPE_TEXT = {
  [ROLE_TYPE.ADMIN]: '管理员',
  [ROLE_TYPE.INTERNAL]: '内部员工',
  [ROLE_TYPE.WAREHOUSE]: '仓库',
  [ROLE_TYPE.ENGINEER]: '工程师',
  [ROLE_TYPE.WORKER]: '工人',
  [ROLE_TYPE.BOSS]: '老板'
}

/**
 * 角色类型 → 展示文案
 * @param {string} roleType 角色类型
 * @returns {string} 展示文案
 */
export function roleTypeText(roleType) {
  return ROLE_TYPE_TEXT[roleType] ?? roleType ?? '-'
}

/** 角色类型下拉选项 */
export const ROLE_TYPE_OPTIONS = Object.entries(ROLE_TYPE_TEXT).map(([value, label]) => ({
  value,
  label
}))

/** 销售订单状态（对齐后端 t_sales_order.status） */
export const SALES_ORDER_STATUS = {
  DRAFT: 1,
  CONFIRMED: 2,
  PRODUCING: 3,
  DELIVERING: 4,
  DONE: 5,
  VOIDED: 6
}

const SALES_ORDER_STATUS_TEXT = {
  [SALES_ORDER_STATUS.DRAFT]: '草稿',
  [SALES_ORDER_STATUS.CONFIRMED]: '已确认',
  [SALES_ORDER_STATUS.PRODUCING]: '生产中',
  [SALES_ORDER_STATUS.DELIVERING]: '交付中',
  [SALES_ORDER_STATUS.DONE]: '已完成',
  [SALES_ORDER_STATUS.VOIDED]: '已作废'
}

const SALES_ORDER_STATUS_TAG = {
  [SALES_ORDER_STATUS.DRAFT]: 'info',
  [SALES_ORDER_STATUS.CONFIRMED]: 'primary',
  [SALES_ORDER_STATUS.PRODUCING]: 'warning',
  [SALES_ORDER_STATUS.DELIVERING]: 'warning',
  [SALES_ORDER_STATUS.DONE]: 'success',
  [SALES_ORDER_STATUS.VOIDED]: 'danger'
}

/**
 * 销售订单状态 → 展示文案
 * @param {number} status 状态码
 * @returns {string} 展示文案
 */
export function salesOrderStatusText(status) {
  return SALES_ORDER_STATUS_TEXT[status] ?? '未知'
}

/**
 * 销售订单状态 → el-tag 类型
 * @param {number} status 状态码
 * @returns {string} el-tag type
 */
export function salesOrderStatusTag(status) {
  return SALES_ORDER_STATUS_TAG[status] ?? 'info'
}

/** 销售订单状态下拉选项 */
export const SALES_ORDER_STATUS_OPTIONS = Object.entries(SALES_ORDER_STATUS_TEXT).map(
  ([value, label]) => ({ value: Number(value), label })
)

/** 送货单状态（对齐后端 t_delivery_note.status） */
export const DELIVERY_STATUS = {
  DRAFT: 1,
  DELIVERED: 2,
  SIGNED: 3
}

const DELIVERY_STATUS_TEXT = {
  [DELIVERY_STATUS.DRAFT]: '草稿',
  [DELIVERY_STATUS.DELIVERED]: '已发货',
  [DELIVERY_STATUS.SIGNED]: '已签收'
}

const DELIVERY_STATUS_TAG = {
  [DELIVERY_STATUS.DRAFT]: 'info',
  [DELIVERY_STATUS.DELIVERED]: 'warning',
  [DELIVERY_STATUS.SIGNED]: 'success'
}

/**
 * 送货单状态 → 展示文案
 * @param {number} status 状态码
 * @returns {string} 展示文案
 */
export function deliveryStatusText(status) {
  return DELIVERY_STATUS_TEXT[status] ?? '未知'
}

/**
 * 送货单状态 → el-tag 类型
 * @param {number} status 状态码
 * @returns {string} el-tag type
 */
export function deliveryStatusTag(status) {
  return DELIVERY_STATUS_TAG[status] ?? 'info'
}

/** 送货单状态下拉选项 */
export const DELIVERY_STATUS_OPTIONS = Object.entries(DELIVERY_STATUS_TEXT).map(([value, label]) => ({
  value: Number(value),
  label
}))

/** 采购订单状态（对齐后端 t_purchase_order.status） */
export const PURCHASE_ORDER_STATUS = {
  DRAFT: 1,
  CONFIRMED: 2,
  PARTIAL: 3,
  DONE: 4,
  VOIDED: 5
}

const PURCHASE_ORDER_STATUS_TEXT = {
  [PURCHASE_ORDER_STATUS.DRAFT]: '草稿',
  [PURCHASE_ORDER_STATUS.CONFIRMED]: '已确认',
  [PURCHASE_ORDER_STATUS.PARTIAL]: '部分到货',
  [PURCHASE_ORDER_STATUS.DONE]: '已完成',
  [PURCHASE_ORDER_STATUS.VOIDED]: '已作废'
}

const PURCHASE_ORDER_STATUS_TAG = {
  [PURCHASE_ORDER_STATUS.DRAFT]: 'info',
  [PURCHASE_ORDER_STATUS.CONFIRMED]: 'primary',
  [PURCHASE_ORDER_STATUS.PARTIAL]: 'warning',
  [PURCHASE_ORDER_STATUS.DONE]: 'success',
  [PURCHASE_ORDER_STATUS.VOIDED]: 'danger'
}

/**
 * 采购订单状态 → 展示文案
 * @param {number} status 状态码
 * @returns {string} 展示文案
 */
export function purchaseOrderStatusText(status) {
  return PURCHASE_ORDER_STATUS_TEXT[status] ?? '未知'
}

/**
 * 采购订单状态 → el-tag 类型
 * @param {number} status 状态码
 * @returns {string} el-tag type
 */
export function purchaseOrderStatusTag(status) {
  return PURCHASE_ORDER_STATUS_TAG[status] ?? 'info'
}

/** 采购订单状态下拉选项 */
export const PURCHASE_ORDER_STATUS_OPTIONS = Object.entries(PURCHASE_ORDER_STATUS_TEXT).map(
  ([value, label]) => ({ value: Number(value), label })
)

/** 模具状态（对齐后端 t_mold.status） */
export const MOLD_STATUS = {
  NORMAL: 1,
  REPAIRING: 2,
  DISABLED: 3,
  SCRAPPED: 4
}

const MOLD_STATUS_TEXT = {
  [MOLD_STATUS.NORMAL]: '正常',
  [MOLD_STATUS.REPAIRING]: '维修中',
  [MOLD_STATUS.DISABLED]: '停用',
  [MOLD_STATUS.SCRAPPED]: '报废'
}

const MOLD_STATUS_TAG = {
  [MOLD_STATUS.NORMAL]: 'success',
  [MOLD_STATUS.REPAIRING]: 'warning',
  [MOLD_STATUS.DISABLED]: 'info',
  [MOLD_STATUS.SCRAPPED]: 'danger'
}

/**
 * 模具状态 → 展示文案
 * @param {number} status 状态码
 * @returns {string} 展示文案
 */
export function moldStatusText(status) {
  return MOLD_STATUS_TEXT[status] ?? '未知'
}

/**
 * 模具状态 → el-tag 类型
 * @param {number} status 状态码
 * @returns {string} el-tag type
 */
export function moldStatusTag(status) {
  return MOLD_STATUS_TAG[status] ?? 'info'
}

/** 模具状态下拉选项 */
export const MOLD_STATUS_OPTIONS = Object.entries(MOLD_STATUS_TEXT).map(([value, label]) => ({
  value: Number(value),
  label
}))

/** 模具类型（对齐后端 t_mold.type） */
export const MOLD_TYPE = {
  DIE: 'DIE',
  PUNCH: 'PUNCH',
  FIXTURE: 'FIXTURE'
}

const MOLD_TYPE_TEXT = {
  [MOLD_TYPE.DIE]: '冲压模',
  [MOLD_TYPE.PUNCH]: '冲头',
  [MOLD_TYPE.FIXTURE]: '夹具'
}

/**
 * 模具类型 → 展示文案
 * @param {string} type 类型
 * @returns {string} 展示文案
 */
export function moldTypeText(type) {
  return MOLD_TYPE_TEXT[type] ?? type ?? '-'
}

/** 模具类型下拉选项 */
export const MOLD_TYPE_OPTIONS = Object.entries(MOLD_TYPE_TEXT).map(([value, label]) => ({
  value,
  label
}))

/** 质检类型（对齐后端 t_qc_order.qc_type） */
export const QC_TYPE = {
  FIRST: 'FIRST',
  PATROL: 'PATROL',
  FINAL: 'FINAL'
}

const QC_TYPE_TEXT = {
  [QC_TYPE.FIRST]: '首检',
  [QC_TYPE.PATROL]: '巡检',
  [QC_TYPE.FINAL]: '终检'
}

/**
 * 质检类型 → 展示文案
 * @param {string} type 类型
 * @returns {string} 展示文案
 */
export function qcTypeText(type) {
  return QC_TYPE_TEXT[type] ?? type ?? '-'
}

/** 质检类型下拉选项 */
export const QC_TYPE_OPTIONS = Object.entries(QC_TYPE_TEXT).map(([value, label]) => ({
  value,
  label
}))

/** 质检结果（对齐后端 t_qc_order.result） */
export const QC_RESULT = {
  PASS: 1,
  FAIL: 2,
  CONCESSION: 3
}

const QC_RESULT_TEXT = {
  [QC_RESULT.PASS]: '合格',
  [QC_RESULT.FAIL]: '不合格',
  [QC_RESULT.CONCESSION]: '让步接收'
}

const QC_RESULT_TAG = {
  [QC_RESULT.PASS]: 'success',
  [QC_RESULT.FAIL]: 'danger',
  [QC_RESULT.CONCESSION]: 'warning'
}

/**
 * 质检结果 → 展示文案
 * @param {number} result 结果码
 * @returns {string} 展示文案
 */
export function qcResultText(result) {
  return QC_RESULT_TEXT[result] ?? '未知'
}

/**
 * 质检结果 → el-tag 类型
 * @param {number} result 结果码
 * @returns {string} el-tag type
 */
export function qcResultTag(result) {
  return QC_RESULT_TAG[result] ?? 'info'
}

/** 质检结果下拉选项 */
export const QC_RESULT_OPTIONS = Object.entries(QC_RESULT_TEXT).map(([value, label]) => ({
  value: Number(value),
  label
}))

/** 制造费用类别（对齐后端 t_mfg_overhead.category） */
export const OVERHEAD_CATEGORY = {
  ELECTRICITY: 'ELECTRICITY',
  WATER: 'WATER',
  RENT: 'RENT',
  OTHER: 'OTHER'
}

const OVERHEAD_CATEGORY_TEXT = {
  [OVERHEAD_CATEGORY.ELECTRICITY]: '电费',
  [OVERHEAD_CATEGORY.WATER]: '水费',
  [OVERHEAD_CATEGORY.RENT]: '房租',
  [OVERHEAD_CATEGORY.OTHER]: '其他'
}

/**
 * 制造费用类别 → 展示文案
 * @param {string} category 类别
 * @returns {string} 展示文案
 */
export function overheadCategoryText(category) {
  return OVERHEAD_CATEGORY_TEXT[category] ?? category ?? '-'
}

/** 制造费用类别下拉选项 */
export const OVERHEAD_CATEGORY_OPTIONS = Object.entries(OVERHEAD_CATEGORY_TEXT).map(
  ([value, label]) => ({ value, label })
)

/** 制造费用分摊规则（对齐后端 t_mfg_overhead.allocate_rule） */
export const ALLOCATE_RULE = {
  HOUR: 'HOUR',
  QTY: 'QTY',
  COST: 'COST',
  EQUAL: 'EQUAL'
}

const ALLOCATE_RULE_TEXT = {
  [ALLOCATE_RULE.HOUR]: '按工时',
  [ALLOCATE_RULE.QTY]: '按数量',
  [ALLOCATE_RULE.COST]: '按成本',
  [ALLOCATE_RULE.EQUAL]: '平均分摊'
}

/**
 * 分摊规则 → 展示文案
 * @param {string} rule 规则
 * @returns {string} 展示文案
 */
export function allocateRuleText(rule) {
  return ALLOCATE_RULE_TEXT[rule] ?? rule ?? '-'
}

/** 分摊规则下拉选项 */
export const ALLOCATE_RULE_OPTIONS = Object.entries(ALLOCATE_RULE_TEXT).map(([value, label]) => ({
  value,
  label
}))

/** 单据类型（对齐后端 FlowBizTypeEnum，用于操作日志） */
export const FLOW_BIZ_TYPE = {
  /** 生产工单 */
  PRODUCTION_ORDER: 'PRODUCTION_ORDER',
  /** 派工任务 */
  ORDER_TASK: 'ORDER_TASK',
  /** 报工记录 */
  ORDER_REPORT: 'ORDER_REPORT',
  /** 质检单 */
  QC_ORDER: 'QC_ORDER',
  /** 不良记录 */
  DEFECT_RECORD: 'DEFECT_RECORD',
  /** 销售订单 */
  SALES_ORDER: 'SALES_ORDER',
  /** 送货单 */
  DELIVERY_NOTE: 'DELIVERY_NOTE',
  /** 采购订单 */
  PURCHASE_ORDER: 'PURCHASE_ORDER',
  /** 采购收货单 */
  PURCHASE_RECEIPT: 'PURCHASE_RECEIPT',
  /** 入库单 */
  STOCK_IN: 'STOCK_IN',
  /** 领料出库单 */
  STOCK_OUT: 'STOCK_OUT',
  /** 盘点单 */
  STOCK_CHECK: 'STOCK_CHECK',
  /** 废料单 */
  WASTE: 'WASTE',
  /** 余料台账 */
  REMNANT: 'REMNANT',
  /** 外协发料单 */
  OUTSOURCING_ISSUE: 'OUTSOURCING_ISSUE',
  /** 外协回料单 */
  OUTSOURCING_RETURN: 'OUTSOURCING_RETURN',
  /** 外协费用单 */
  OUTSOURCING_FEE: 'OUTSOURCING_FEE',
  /** 模具 */
  MOLD: 'MOLD',
  /** 模具领用 */
  MOLD_USAGE: 'MOLD_USAGE',
  /** 模具维修 */
  MOLD_REPAIR: 'MOLD_REPAIR',
  /** 工资记录 */
  WAGE_RECORD: 'WAGE_RECORD',
  /** 系统用户 */
  SYS_USER: 'SYS_USER'
}

/** 操作来源（对齐后端 FlowOperatorTypeEnum） */
export const FLOW_OPERATOR_TYPE = {
  /** 人工 */
  USER: 1,
  /** 系统自动触发 */
  SYSTEM: 2,
  /** 定时任务 */
  SCHEDULED: 3
}

/** 出入库 / 外协类单据状态码 → 文案（「有效」态显示业务名，如「已入库」） */
function flowDocStatusText(effectiveText) {
  return {
    [DOC_STATUS.VOIDED]: '已作废',
    [DOC_STATUS.EFFECTIVE]: effectiveText
  }
}

/** 各单据类型的状态码 → 文案（复用本文件已有的状态字典，禁止重复维护） */
const FLOW_BIZ_STATUS_TEXT = {
  [FLOW_BIZ_TYPE.PRODUCTION_ORDER]: PRODUCTION_STATUS_TEXT,
  [FLOW_BIZ_TYPE.ORDER_TASK]: TASK_STATUS_TEXT,
  [FLOW_BIZ_TYPE.SALES_ORDER]: SALES_ORDER_STATUS_TEXT,
  [FLOW_BIZ_TYPE.DELIVERY_NOTE]: DELIVERY_STATUS_TEXT,
  [FLOW_BIZ_TYPE.PURCHASE_ORDER]: PURCHASE_ORDER_STATUS_TEXT,
  [FLOW_BIZ_TYPE.PURCHASE_RECEIPT]: flowDocStatusText(DOC_EFFECTIVE_TEXT.PURCHASE_RECEIPT),
  [FLOW_BIZ_TYPE.STOCK_IN]: flowDocStatusText(DOC_EFFECTIVE_TEXT.STOCK_IN),
  [FLOW_BIZ_TYPE.STOCK_OUT]: flowDocStatusText(DOC_EFFECTIVE_TEXT.STOCK_OUT),
  [FLOW_BIZ_TYPE.OUTSOURCING_ISSUE]: flowDocStatusText(DOC_EFFECTIVE_TEXT.OUTSOURCE_ISSUE),
  [FLOW_BIZ_TYPE.OUTSOURCING_RETURN]: flowDocStatusText(DOC_EFFECTIVE_TEXT.OUTSOURCE_RETURN),
  [FLOW_BIZ_TYPE.REMNANT]: REMNANT_STATUS_TEXT,
  [FLOW_BIZ_TYPE.MOLD]: MOLD_STATUS_TEXT,
  [FLOW_BIZ_TYPE.QC_ORDER]: QC_RESULT_TEXT,
  [FLOW_BIZ_TYPE.SYS_USER]: USER_STATUS_TEXT
}

/**
 * 操作日志状态码 → 展示文案
 * <p>无对应字典时降级为「状态码 X」，保证日志原文可追溯、不丢信息。</p>
 * @param {string} bizType 单据类型编码
 * @param {number|string} status 状态码
 * @returns {string} 展示文案
 */
export function flowStatusText(bizType, status) {
  if (status === null || status === undefined || status === '') return ''
  const textMap = FLOW_BIZ_STATUS_TEXT[bizType]
  if (textMap && textMap[status] !== undefined) return textMap[status]
  return `状态码 ${status}`
}

/**
 * 消息通知分类（对齐后端 NotifyCategoryEnum）
 * <p>归纳原则：按「要不要我动手」切分，而不是按业务模块切分。
 * 业务模块（销售/采购/生产）切分会让同一件事散落在多个入口，
 * 而「待办 / 预警 / 动态 / 公告」能直接回答用户「我现在要不要管」。</p>
 * <p>结构为「编码 → 展示信息」，供通知中心筛选下拉与标签直接遍历使用。</p>
 */
export const NOTIFY_CATEGORY = {
  /** 待办：需要我动手处理，未处理会一直挂在铃铛上 */
  TODO: { label: '待办', tag: 'danger', desc: '需要我发起或审批的事' },
  /** 预警：系统自动识别出的风险，不需要审批但需要关注 */
  ALERT: { label: '预警', tag: 'warning', desc: '超期 / 超限 / 低于安全库存等风险' },
  /** 业务动态：与我相关的单据流转结果，知会性质 */
  BUSINESS: { label: '业务动态', tag: 'primary', desc: '我经手的单据产生的流转结果' },
  /** 系统公告：与具体业务无关的平台级消息 */
  SYSTEM: { label: '系统公告', tag: 'info', desc: '版本、维护、账号安全、租户到期' }
}

/** 消息通知优先级（对齐后端 NotifyLevelEnum）；P0 用于「已超期 / 已超限」这类必须马上看的消息 */
export const NOTIFY_LEVEL = {
  P0: { label: '紧急', tag: 'danger' },
  P1: { label: '重要', tag: 'warning' },
  P2: { label: '普通', tag: 'info' }
}
