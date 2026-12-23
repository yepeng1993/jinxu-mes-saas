<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="关键字">
          <el-input
            v-model="filter.keyword"
            placeholder="单号/关联工单号"
            clearable
            style="width: 200px"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filter.status" placeholder="全部" clearable style="width: 140px">
            <el-option
              v-for="s in statusOptions"
              :key="s.value"
              :label="s.label"
              :value="s.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="load">查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
          <el-button type="success" :icon="Plus" @click="openForm()">新建领料</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 列表 -->
    <div v-loading="loading" class="page-list">
      <el-table :data="page?.records" stripe border>
        <el-table-column prop="docNo" label="领料单号" width="180" />
        <el-table-column prop="refOrderNo" label="关联工单" width="180" show-overflow-tooltip />
        <el-table-column label="领料仓库" width="140">
          <template #default="{ row }">{{ warehouseName(row.warehouseId) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="docStatusTag(row.status)">
              {{ docStatusText(row.status, DOC_EFFECTIVE_TEXT.STOCK_OUT) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="180">
          <template #default="{ row }">{{ fmtTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button
              v-if="row.status === DOC_STATUS.EFFECTIVE"
              link
              type="danger"
              @click="cancel(row)"
              >作废</el-button
            >
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        style="margin-top: 16px; justify-content: flex-end; display: flex"
        :current-page="filter.page"
        :page-size="filter.pageSize"
        :total="page?.total ?? 0"
        layout="total, prev, pager, next"
        @current-change="
          p => {
            filter.page = p
            load()
          }
        "
      />
    </div>

    <!-- 新建领料 -->
    <el-dialog v-model="dialogVisible" title="新建领料出库" width="880px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item label="领料仓库" prop="warehouseId" required>
              <el-select
                v-model="form.warehouseId"
                placeholder="选择仓库"
                style="width: 100%"
                @change="onWarehouseChange"
              >
                <el-option
                  v-for="w in warehouses"
                  :key="w.id"
                  :label="w.warehouseName"
                  :value="w.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="领料日期">
              <el-date-picker
                v-model="form.outDate"
                type="date"
                value-format="YYYY-MM-DD"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="关联工单">
              <el-select
                v-model="form.orderId"
                filterable
                clearable
                placeholder="选择工单可按 BOM 带料"
                style="width: 100%"
                @change="onOrderChange"
              >
                <el-option
                  v-for="o in orders"
                  :key="o.id"
                  :label="`${o.orderNo} ${o.productNameSnapshot || ''}`"
                  :value="o.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="24">
            <el-form-item label="备注">
              <el-input v-model="form.remark" placeholder="可空" />
            </el-form-item>
          </el-col>
        </el-row>

      <el-divider content-position="left"
        >领料明细（选择工单后按 BOM 自动带出用量，单价自动取移动加权均价）</el-divider
      >

      <el-table :data="form.items" border size="small">
        <el-table-column label="领料物料" min-width="220">
          <template #default="{ row }">
            <el-select
              v-model="row.materialId"
              filterable
              placeholder="选择物料"
              style="width: 100%"
              @change="onMaterialChange(row)"
            >
              <el-option
                v-for="m in materialOptions"
                :key="m.id"
                :label="`${m.materialCode} ${m.materialName}`"
                :value="m.id"
              />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="领料数量" width="150">
          <template #default="{ row, $index }">
            <el-form-item
              :prop="`items.${$index}.quantity`"
              :rules="qtyRules(row)"
              style="margin-bottom: 0"
            >
              <el-input-number
                v-model="row.quantity"
                :precision="3"
                :min="0"
                :controls="false"
                style="width: 100%"
              />
            </el-form-item>
          </template>
        </el-table-column>
        <el-table-column label="批次号" width="150">
          <template #default="{ row, $index }">
            <el-form-item
              :prop="`items.${$index}.batchNo`"
              :rules="batchNoRule"
              style="margin-bottom: 0"
            >
              <el-input v-model="row.batchNo" placeholder="可空" />
            </el-form-item>
          </template>
        </el-table-column>
        <el-table-column label="单价(元)" width="130">
          <template #default="{ row }">
            <el-input :model-value="row.unitCost != null ? row.unitCost : '自动'" readonly />
          </template>
        </el-table-column>
        <el-table-column label="可用量" width="110" align="right">
          <template #default="{ row }">{{ row.available ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="70" align="center">
          <template #default="{ $index }">
            <el-button link type="danger" @click="form.items.splice($index, 1)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-button type="primary" plain :icon="Plus" style="margin-top: 10px" @click="addItem"
        >添加明细行</el-button
      >
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">提交领料</el-button>
      </template>
    </el-dialog>

    <!-- 领料单详情：明细 + 操作日志 -->
    <DocDetailDrawer
      v-model="detailVisible"
      title="领料单详情"
      :fields="detailFields"
      :columns="detailColumns"
      :rows="detailRows"
      :biz-type="FLOW_BIZ_TYPE.STOCK_OUT"
      :biz-id="detailBizId"
    />
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import { stockOutApi, stockApi, materialApi, basicApi, productionOrderApi, bomApi } from '@/api'
import DocDetailDrawer from '@/components/DocDetailDrawer.vue'
import { optionalCode, optionalPositive, optionalCrossField } from '@/utils/validate'
import {
  DOC_EFFECTIVE_TEXT,
  DOC_STATUS,
  FLOW_BIZ_TYPE,
  docStatusOptions,
  docStatusTag,
  docStatusText
} from '@/constants/dict'

const statusOptions = docStatusOptions(DOC_EFFECTIVE_TEXT.STOCK_OUT)
const filter = reactive({ page: 1, pageSize: 20, keyword: '', status: null })
const page = ref(null)
const loading = ref(false)
const warehouses = ref([])
/** 可选板材（默认领料物料） */
const plateMaterials = ref([])
/** 由工单 BOM 带出的物料（可能含非板材），并入下拉选项 */
const bomMaterials = ref([])
/** 工单下拉选项（用于按 BOM 带料） */
const orders = ref([])

/** 领料物料下拉选项 = 板材 ∪ 工单 BOM 带出物料（按 id 去重） */
const materialOptions = computed(() => {
  const map = new Map()
  ;[...plateMaterials.value, ...bomMaterials.value].forEach(m => {
    if (m && m.id != null) map.set(m.id, m)
  })
  return [...map.values()]
})

const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref()
const detailVisible = ref(false)
const detailBizId = ref(null)
const detailFields = ref([])
const detailColumns = ref([])
const detailRows = ref([])

const form = reactive({
  warehouseId: null,
  outDate: dayjs().format('YYYY-MM-DD'),
  orderId: null,
  refOrderNo: '',
  remark: '',
  items: []
})

// 主表必填校验
const rules = {
  warehouseId: [{ required: true, message: '请选择领料仓库', trigger: 'change' }]
}
// 批次号（可选）：不含空格与中文
const batchNoRule = [optionalCode('批次号不能包含空格或中文')]

/** 明细行数量（可选）：大于 0 且不超过所选物料的可用量 */
function qtyRules(row) {
  return [
    optionalPositive('领料数量必须大于 0'),
    optionalCrossField(
      value =>
        row.available != null && Number(value) > Number(row.available)
          ? `领料数量不能大于可用量 ${row.available}`
          : null,
      '领料数量不能大于可用量'
    )
  ]
}

function warehouseName(id) {
  return warehouses.value.find(w => w.id === id)?.warehouseName || (id ? `#${id}` : '-')
}
function fmtTime(t) {
  return t ? dayjs(t).format('YYYY-MM-DD HH:mm') : '-'
}

async function load() {
  loading.value = true
  try {
    page.value = await stockOutApi.page(filter)
  } finally {
    loading.value = false
  }
}

function reset() {
  filter.keyword = ''
  filter.status = null
  filter.page = 1
  load()
}

function newItem() {
  return { materialId: null, quantity: null, batchNo: '', unitCost: null, available: null }
}

function addItem() {
  form.items.push(newItem())
}

function openForm() {
  Object.assign(form, {
    warehouseId: null,
    outDate: dayjs().format('YYYY-MM-DD'),
    orderId: null,
    refOrderNo: '',
    remark: '',
    items: [newItem()]
  })
  bomMaterials.value = []
  dialogVisible.value = true
}

/**
 * 选择关联工单后，按工单产品的 BOM 自动带出领料明细
 * 数量 = 工单计划数量 × BOM 单位用量 × (1 + 损耗率)
 * @param orderId 工单ID（清空时为 null）
 */
async function onOrderChange(orderId) {
  bomMaterials.value = []
  if (!orderId) {
    form.refOrderNo = ''
    form.items = [newItem()]
    return
  }
  const order = await productionOrderApi.get(orderId)
  form.refOrderNo = order?.orderNo || ''
  const planQty = Number(order?.planQuantity || 0)
  const bom = await bomApi.byProduct(order?.productId)
  if (!bom?.length) {
    ElMessage.info('该工单产品未维护 BOM，请手动添加领料明细')
    form.items = [newItem()]
    return
  }
  // 已手工录入明细时先确认，避免静默覆盖用户已填内容
  if (form.items.some(i => i.materialId)) {
    try {
      await ElMessageBox.confirm('已录入的领料明细将被该工单的 BOM 用料覆盖，是否继续？', '覆盖确认', {
        type: 'warning',
        confirmButtonText: '覆盖'
      })
    } catch {
      return
    }
  }
  form.items = bom.map(b => ({
    materialId: b.materialId,
    quantity: Number(
      (Number(b.quantity || 0) * planQty * (1 + Number(b.scrapRate || 0))).toFixed(3)
    ),
    batchNo: '',
    unitCost: null,
    available: null
  }))
  bomMaterials.value = bom.map(b => ({
    id: b.materialId,
    materialCode: b.materialCode,
    materialName: b.materialName
  }))
  form.items.forEach(fillAvailable)
}

async function fillAvailable(row) {
  if (!form.warehouseId || !row.materialId) return
  const av = await stockApi.available(row.materialId, form.warehouseId)
  row.available = av?.quantity != null ? Number(av.quantity) : 0
  row.unitCost =
    av?.avgUnitCost != null
      ? av.avgUnitCost
      : av?.amount && av?.quantity
        ? Number(av.amount) / Number(av.quantity)
        : null
}

function onMaterialChange(row) {
  row.unitCost = null
  fillAvailable(row)
}

function onWarehouseChange() {
  form.items.forEach(fillAvailable)
}

async function save() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  const items = form.items.filter(i => i.materialId && i.quantity > 0)
  if (!items.length) return ElMessage.warning('请至少添加一行有效明细')
  // 前端提示（后端仍兜底拒绝负库存）
  for (const i of form.items) {
    if (!i.materialId || !(i.quantity > 0)) continue
    const av = await stockApi.available(i.materialId, form.warehouseId)
    const avail = Number(av?.quantity || 0)
    if (avail <= 0 || avail < i.quantity) {
      ElMessage.warning(`物料 #${i.materialId} 可用量 ${avail} 张，不足以领用 ${i.quantity} 张`)
      return
    }
  }
  const payload = {
    warehouseId: form.warehouseId,
    docType: 'ISSUE',
    outDate: form.outDate,
    refOrderNo: form.refOrderNo || null,
    remark: form.remark || null,
    items: items.map(i => ({
      materialId: i.materialId,
      quantity: i.quantity,
      batchNo: i.batchNo || null,
      unitCost: i.unitCost
    }))
  }
  saving.value = true
  try {
    await stockOutApi.create(payload)
    ElMessage.success('领料成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function openDetail(row) {
  const d = await stockOutApi.get(row.id)
  detailBizId.value = row.id
  detailFields.value = [
    { label: '单号', value: d.docNo },
    { label: '关联工单', value: d.refOrderNo || '-' },
    { label: '仓库', value: warehouseName(d.warehouseId) }
  ]
  detailColumns.value = [
    { prop: 'materialId', label: '物料ID', width: 90 },
    { prop: 'quantity', label: '数量(张)', width: 120 },
    { prop: 'unitCost', label: '单价(元/张)', width: 130 },
    { prop: 'batchNo', label: '批次号' }
  ]
  detailRows.value = (d.items || []).map(it => ({
    materialId: it.materialId,
    quantity: it.quantity ?? '-',
    unitCost: it.unitCost ?? '-',
    batchNo: it.batchNo ?? '-'
  }))
  detailVisible.value = true
}

async function cancel(row) {
  await ElMessageBox.confirm(`确定作废领料单「${row.docNo}」？将反向加回库存`, '提示', {
    type: 'warning'
  })
  await stockOutApi.cancel(row.id)
  ElMessage.success('已作废')
  load()
}

async function init() {
  loading.value = true
  try {
    const [ws, ms, os] = await Promise.all([
      basicApi.warehouses(),
      materialApi.options({ isPlate: true }),
      productionOrderApi.options()
    ])
    warehouses.value = ws || []
    plateMaterials.value = ms || []
    orders.value = os || []
  } finally {
    loading.value = false
  }
  load()
}

onMounted(init)
</script>
