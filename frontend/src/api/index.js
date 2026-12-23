/**
 * 差异化核心模块的 API
 * ★ 所有后端接口统一走 request（自动解包 R<T>），返回 data 本身
 */
import request from '@/utils/request'
import { useOfflineStore } from '@/store/offline'

/**
 * H5 写操作统一入口：在线直发，离线或网络失败入队补传。
 * <p>离线/网络失败时返回 { queued: true, queueId }，调用方据此提示「已暂存，待上传」；
 * 在线成功时返回后端业务数据。仅接管写操作，读操作仍走 request 直发。</p>
 * @param {Object} config 请求配置
 * @param {string} config.url 请求路径
 * @param {string} [config.method='POST'] 请求方法
 * @param {Object} [config.data] 请求体
 * @param {Object} [config.params] 查询参数
 * @param {string} config.__bizType 业务类型（队列分类：REPORT/START_TASK/...）
 * @param {string|number} config.__bizId 业务键（幂等去重）
 * @returns {Promise<{queued?:boolean,queueId?:string}|any>}
 */
/** 生成幂等请求号：同一逻辑操作（含离线补传重试）沿用同一个号 */
function newRequestId() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID()
  }
  return `${Date.now()}-${Math.random().toString(16).slice(2)}`
}

async function offlineWrite(config) {
  const offline = useOfflineStore()
  // 注入幂等号：服务端按 (tenant_id, request_id) 唯一约束保证只入账一次
  const cfg =
    config.data && typeof config.data === 'object' && !Array.isArray(config.data) && !config.data.requestId
      ? { ...config, data: { ...config.data, requestId: newRequestId() } }
      : config
  // 离线或手动切离线 → 直接入队
  if (!navigator.onLine || offline.forceOffline) {
    const queueId = await offline.enqueue(cfg)
    return { queued: true, queueId }
  }
  try {
    return await request({ ...cfg, __offlineWrite: true })
  } catch (err) {
    // 网络层失败（请求已发出但无响应）→ 兜底入队，避免工人填报数据丢失
    if (err?.request && !err?.response) {
      const queueId = await offline.enqueue(cfg)
      return { queued: true, queueId }
    }
    throw err // 业务错误（4xx/5xx）不入队，交由原错误提示
  }
}

// ============ 物料（含板材）============
export const materialApi = {
  page: params => request.get('/material/page', { params }),
  options: params => request.get('/material/options', { params }),
  get: id => request.get(`/material/${id}`),
  save: data => request.post('/material', data),
  delete: id => request.delete(`/material/${id}`),
  tonToSheet: (materialId, tons) =>
    request.get('/material/convert/ton-to-sheet', { params: { materialId, tons } }),
  sheetToTon: (materialId, sheets) =>
    request.get('/material/convert/sheet-to-ton', { params: { materialId, sheets } })
}

// ============ 入库单（板材按吨/按张入库，自动换算）============
export const stockInApi = {
  page: params => request.get('/stock-in/page', { params }),
  get: id => request.get(`/stock-in/${id}`),
  create: data => request.post('/stock-in', data),
  cancel: id => request.post(`/stock-in/${id}/cancel`)
}

// ============ 实时库存（可用量可信）============
export const stockApi = {
  page: params => request.get('/stock/page', { params }),
  available: (materialId, warehouseId) =>
    request.get('/stock/available', { params: { materialId, warehouseId } })
}

// ============ 领料出库（单价取移动加权均价）============
export const stockOutApi = {
  page: params => request.get('/stock-out/page', { params }),
  get: id => request.get(`/stock-out/${id}`),
  create: data => request.post('/stock-out', data),
  cancel: id => request.post(`/stock-out/${id}/cancel`)
}

// ============ 库存流水（R4 对平）============
export const stockFlowApi = {
  page: params => request.get('/stock-flow/page', { params }),
  reconcile: params => request.get('/stock-flow/reconcile', { params })
}

// ============ 余料台账 ============
export const remnantApi = {
  page: params => request.get('/remnant/page', { params }),
  get: id => request.get(`/remnant/${id}`),
  create: data => request.post('/remnant', data),
  availableByOrder: orderId => request.get(`/remnant/available/${orderId}`),
  // 余料优先选料（按零件尺寸匹配可用余料，返回已按「够用且最小」排序）
  match: payload => request.post('/remnant/match', payload),
  transfer: (id, warehouseId, locationId) =>
    request.post(`/remnant/${id}/transfer`, null, { params: { warehouseId, locationId } }),
  scrap: id => request.post(`/remnant/${id}/scrap`)
}

// ============ 工单 ============
export const productionOrderApi = {
  page: params => request.get('/production-order/page', { params }),
  options: params => request.get('/production-order/options', { params }),
  get: id => request.get(`/production-order/${id}`),
  save: data => request.post('/production-order', data),
  start: id => request.post(`/production-order/${id}/start`),
  complete: (id, data) => request.post(`/production-order/${id}/complete`, data),
  tasks: id => request.get(`/production-order/${id}/tasks`)
}

// ============ 报工 ============
export const orderReportApi = {
  page: params => request.get('/order-report/page', { params }),
  byOrder: orderId => request.get(`/order-report/by-order/${orderId}`),
  create: data => request.post('/order-report', data)
}

// ============ 外协发料 / 回料 ============
export const outsourcingIssueApi = {
  page: params => request.get('/outsourcing-issue/page', { params }),
  get: id => request.get(`/outsourcing-issue/${id}`),
  create: data => request.post('/outsourcing-issue', data),
  cancel: id => request.post(`/outsourcing-issue/${id}/cancel`)
}

export const outsourcingReturnApi = {
  page: params => request.get('/outsourcing-return/page', { params }),
  get: id => request.get(`/outsourcing-return/${id}`),
  create: data => request.post('/outsourcing-return', data),
  cancel: id => request.post(`/outsourcing-return/${id}/cancel`),
  loss: orderId => request.get('/outsourcing-return/loss', { params: { orderId } })
}

// ============ 外协费用（自动分摊）============
export const outsourcingFeeApi = {
  page: params => request.get('/outsourcing-fee/page', { params }),
  create: data => request.post('/outsourcing-fee', data),
  allocate: (feeId, orderIds) => request.post(`/outsourcing-fee/${feeId}/allocate`, { orderIds }),
  allocations: feeId => request.get(`/outsourcing-fee/${feeId}/allocations`),
  byOrder: orderId => request.get(`/outsourcing-fee/by-order/${orderId}`)
}

// ============ 工单毛利（可下钻）============
export const orderCostApi = {
  calc: orderId => request.post(`/order-cost/calc/${orderId}`),
  recalcAll: () => request.post('/order-cost/recalc-all'),
  grossProfit: params => request.get('/order-cost/gross-profit', { params }),
  // 导出 Excel（返回二进制流，request 拦截器对 blob 不解包）
  exportGrossProfit: params =>
    request.get('/order-cost/gross-profit/export', { params, responseType: 'blob' }),
  detail: orderId => request.get(`/order-cost/${orderId}`),
  breakdown: orderId => request.get(`/order-cost/${orderId}/breakdown`)
}

// ============ 基础资料（下拉用）============
export const basicApi = {
  warehouses: () => request.get('/basic/warehouse/list'),
  suppliers: () => request.get('/basic/supplier/list'),
  processes: () => request.get('/basic/process/list'),
  products: () => request.get('/basic/product/list'),
  customers: () => request.get('/basic/customer/list')
}

// ============ PDA 扫码（手持终端 / H5）============
// 写操作（开工/完工/报工/出入库）统一走离线队列，读操作走 request 直发
export const pdaApi = {
  resolve: code => request.get('/pda/resolve', { params: { code } }),
  myTasks: () => request.get('/pda/my-tasks'),
  // 领取无主任务：需在线原子分配，不能走离线队列
  claimTask: taskId => request.post(`/pda/task/${taskId}/claim`),
  startTask: (taskId, { force = false, forceReason = '' } = {}) =>
    offlineWrite({
      url: `/pda/task/${taskId}/start`,
      method: 'POST',
      params: { force, forceReason },
      __bizType: 'START_TASK',
      __bizId: taskId
    }),
  finishTask: (taskId, data) =>
    offlineWrite({
      url: `/pda/task/${taskId}/finish`,
      method: 'POST',
      data,
      __bizType: 'FINISH_TASK',
      __bizId: taskId
    }),
  report: data =>
    offlineWrite({ url: '/pda/report', method: 'POST', data, __bizType: 'REPORT', __bizId: data.code }),
  stockIn: data =>
    offlineWrite({ url: '/pda/stock-in', method: 'POST', data, __bizType: 'STOCK_IN', __bizId: data.code }),
  stockOut: data =>
    offlineWrite({ url: '/pda/stock-out', method: 'POST', data, __bizType: 'STOCK_OUT', __bizId: data.code }),
  orderQrCode: orderId => request.get(`/pda/qrcode/order/${orderId}`),
  // 我的计件工资（按月汇总 + 明细）
  myWage: period => request.get('/pda/my-wage', { params: { period } })
}

// ============ 鉴权 ============
export const authApi = {
  login: data => request.post('/auth/login', data),
  logout: () => request.post('/auth/logout'),
  profile: () => request.get('/auth/profile'),
  menus: () => request.get('/auth/menus')
}

// ============ 首页概览 / 大屏 ============
export const dashboardApi = {
  summary: () => request.get('/dashboard/summary'),
  board: () => request.get('/dashboard/board')
}

// ============ 客户档案 ============
export const customerApi = {
  page: params => request.get('/basic/customer/page', { params }),
  get: id => request.get(`/basic/customer/${id}`),
  save: data => request.post('/basic/customer', data),
  delete: id => request.delete(`/basic/customer/${id}`),
  options: () => request.get('/basic/customer/list')
}

// ============ 供应商档案 ============
export const supplierApi = {
  page: params => request.get('/basic/supplier/page', { params }),
  get: id => request.get(`/basic/supplier/${id}`),
  save: data => request.post('/basic/supplier', data),
  delete: id => request.delete(`/basic/supplier/${id}`),
  options: () => request.get('/basic/supplier/list')
}

// ============ 系统-用户管理 ============
export const userApi = {
  page: params => request.get('/system/user/page', { params }),
  get: id => request.get(`/system/user/${id}`),
  save: data => request.post('/system/user', data),
  delete: id => request.delete(`/system/user/${id}`),
  resetPassword: (id, password) => request.post(`/system/user/${id}/reset-password`, { password })
}

// ============ 系统-角色权限 ============
export const roleApi = {
  page: params => request.get('/system/role/page', { params }),
  get: id => request.get(`/system/role/${id}`),
  save: data => request.post('/system/role', data),
  delete: id => request.delete(`/system/role/${id}`),
  menuTree: () => request.get('/system/role/menu-tree')
}

// ============ 系统-行业包配置 ============
export const packageApi = {
  packages: () => request.get('/system/package/list'),
  features: () => request.get('/system/package/features'),
  toggle: data => request.post('/system/package/toggle', data)
}

// ============ 销售订单 ============
export const salesOrderApi = {
  page: params => request.get('/sales-order/page', { params }),
  get: id => request.get(`/sales-order/${id}`),
  save: data => request.post('/sales-order', data),
  delete: id => request.delete(`/sales-order/${id}`),
  options: () => request.get('/sales-order/options'),
  // 一键生成生产工单（按明细逐行生成工单并按工艺路线展开派工任务）
  generateProductionOrder: id => request.post(`/sales-order/${id}/generate-production-order`)
}

// ============ 送货单 ============
export const deliveryNoteApi = {
  page: params => request.get('/delivery-note/page', { params }),
  get: id => request.get(`/delivery-note/${id}`),
  save: data => request.post('/delivery-note', data),
  delete: id => request.delete(`/delivery-note/${id}`)
}

// ============ 采购订单 ============
export const purchaseOrderApi = {
  page: params => request.get('/purchase-order/page', { params }),
  get: id => request.get(`/purchase-order/${id}`),
  save: data => request.post('/purchase-order', data),
  delete: id => request.delete(`/purchase-order/${id}`),
  options: () => request.get('/purchase-order/options')
}

// ============ 采购入库 ============
export const purchaseReceiptApi = {
  page: params => request.get('/purchase-receipt/page', { params }),
  get: id => request.get(`/purchase-receipt/${id}`),
  save: data => request.post('/purchase-receipt', data),
  delete: id => request.delete(`/purchase-receipt/${id}`)
}

// ============ BOM 档案 ============
export const bomApi = {
  page: params => request.get('/bom/page', { params }),
  get: id => request.get(`/bom/${id}`),
  save: data => request.post('/bom', data),
  delete: id => request.delete(`/bom/${id}`),
  // 按产品查询 BOM 用料（含物料名称/规格/单位）
  byProduct: productId => request.get(`/bom/by-product/${productId}`)
}

// ============ 工艺路线 ============
export const processRouteApi = {
  // 按产品查询默认工艺路线的工序明细
  byProduct: productId => request.get(`/process-route/by-product/${productId}`)
}

// ============ 派工任务 ============
export const orderTaskApi = {
  page: params => request.get('/order-task/page', { params }),
  get: id => request.get(`/order-task/${id}`),
  save: data => request.post('/order-task', data),
  delete: id => request.delete(`/order-task/${id}`)
}

// ============ 废料登记 ============
export const wasteApi = {
  page: params => request.get('/waste/page', { params }),
  get: id => request.get(`/waste/${id}`),
  save: data => request.post('/waste', data),
  delete: id => request.delete(`/waste/${id}`)
}

// ============ 库存盘点 ============
export const stockCheckApi = {
  page: params => request.get('/stock-check/page', { params }),
  get: id => request.get(`/stock-check/${id}`),
  save: data => request.post('/stock-check', data),
  delete: id => request.delete(`/stock-check/${id}`)
}

// ============ 模具档案 ============
export const moldApi = {
  page: params => request.get('/mold/page', { params }),
  get: id => request.get(`/mold/${id}`),
  save: data => request.post('/mold', data),
  delete: id => request.delete(`/mold/${id}`),
  options: () => request.get('/mold/options')
}

// ============ 模具领用归还 ============
export const moldUsageApi = {
  page: params => request.get('/mold-usage/page', { params }),
  get: id => request.get(`/mold-usage/${id}`),
  save: data => request.post('/mold-usage', data),
  delete: id => request.delete(`/mold-usage/${id}`)
}

// ============ 修模记录 ============
export const moldRepairApi = {
  page: params => request.get('/mold-repair/page', { params }),
  get: id => request.get(`/mold-repair/${id}`),
  save: data => request.post('/mold-repair', data),
  delete: id => request.delete(`/mold-repair/${id}`)
}

// ============ 质检单 ============
export const qcOrderApi = {
  page: params => request.get('/qc-order/page', { params }),
  get: id => request.get(`/qc-order/${id}`),
  save: data => request.post('/qc-order', data),
  delete: id => request.delete(`/qc-order/${id}`)
}

// ============ 不良记录 ============
export const defectRecordApi = {
  page: params => request.get('/defect-record/page', { params }),
  get: id => request.get(`/defect-record/${id}`),
  save: data => request.post('/defect-record', data),
  delete: id => request.delete(`/defect-record/${id}`)
}

// ============ 不良原因字典（报工不良原因选择）============
export const defectReasonApi = {
  page: params => request.get('/defect-reason/page', { params }),
  save: data => request.post('/defect-reason', data),
  delete: id => request.delete(`/defect-reason/${id}`),
  options: () => request.get('/defect-reason/options')
}

// ============ 制造费用 ============
export const mfgOverheadApi = {
  page: params => request.get('/mfg-overhead/page', { params }),
  get: id => request.get(`/mfg-overhead/${id}`),
  save: data => request.post('/mfg-overhead', data),
  delete: id => request.delete(`/mfg-overhead/${id}`)
}

// ============ 绩效工资 ============
export const wageRecordApi = {
  page: params => request.get('/wage-record/page', { params }),
  get: id => request.get(`/wage-record/${id}`),
  save: data => request.post('/wage-record', data),
  delete: id => request.delete(`/wage-record/${id}`)
}

// ============ 报表中心 ============
export const reportApi = {
  production: params => request.get('/report/production', { params }),
  stock: params => request.get('/report/stock', { params })
}

// ============ 单据操作日志（只读）============
export const flowLogApi = {
  // 按单据类型 + 单据ID 查询操作时间线（bizType 取值见 constants/dict.js FLOW_BIZ_TYPE）
  listByBiz: (bizType, bizId) => request.get(`/flow-log/${bizType}/${bizId}`)
}

// ============ 能力插件（Agent）============
export const agentApi = {
  // 当前租户可用能力清单
  capabilities: () => request.get('/agent/capabilities'),
  // 调用单个能力（data: { capability, version?, payload, idempotencyKey? }）
  invoke: data => request.post('/agent/invoke', data),
  // 执行命名流水线（data: { pipelineName, payload }）
  pipeline: data => request.post('/agent/pipeline', data),
  // 调用日志分页（params: page/pageSize/capability/status）
  logs: params => request.get('/agent/logs/page', { params })
}

// ============ 站内消息通知中心 ============
export const notificationApi = {
  // 我的消息分页（params: page/pageSize/category/status/keyword）
  page: params => request.get('/notify/page', { params }),
  detail: id => request.get(`/notify/detail/${id}`),
  // 未读数（铃铛角标，只读 Redis）
  unreadCount: () => request.get('/notify/unread-count'),
  read: id => request.post(`/notify/${id}/read`),
  // 全部标为已读（category 为空=全部分类）
  readAll: category =>
    request.post('/notify/read-all', null, { params: category ? { category } : {} }),
  // 待办去处理（置已读并标记已办）
  handle: id => request.post(`/notify/${id}/handle`),
  // 发布系统公告（仅管理员；receiverRole 为空=全员）
  publish: data => request.post('/notify/publish', data)
}
