<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="订单编号">
          <el-input
            v-model="filter.keyword"
            placeholder="编号模糊查询"
            clearable
            style="width: 200px"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filter.status" placeholder="全部" clearable style="width: 150px">
            <el-option
              v-for="s in SALES_ORDER_STATUS_OPTIONS"
              :key="s.value"
              :label="s.label"
              :value="s.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="load">查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
          <el-button type="success" :icon="Plus" @click="openForm()">新增</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 列表 -->
    <div v-loading="loading" class="page-list">
      <el-table :data="page?.records" stripe border>
        <el-table-column prop="orderNo" label="订单编号" width="180" />
        <el-table-column prop="customerName" label="客户" width="180" show-overflow-tooltip />
        <el-table-column label="下单日期" width="120">
          <template #default="{ row }">{{ row.orderDate || '-' }}</template>
        </el-table-column>
        <el-table-column label="交货日期" width="120">
          <template #default="{ row }">{{ row.deliveryDate || '-' }}</template>
        </el-table-column>
        <el-table-column label="总金额" width="130" align="right">
          <template #default="{ row }">{{ money(row.totalAmount) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="salesOrderStatusTag(row.status)">{{
              salesOrderStatusText(row.status)
            }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="360" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button
              link
              type="success"
              :loading="generatingId === row.id"
              :disabled="
                row.status !== SALES_ORDER_STATUS.CONFIRMED &&
                row.status !== SALES_ORDER_STATUS.PRODUCING
              "
              @click="generateOrder(row)"
              >生成工单</el-button
            >
            <el-button link type="primary" @click="openForm(row)">编辑</el-button>
            <el-button link type="danger" @click="del(row)">删除</el-button>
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

    <!-- 新增/编辑弹窗 -->
    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑销售订单' : '新增销售订单'"
      width="920px"
    >
      <el-form ref="formRef" :model="form" label-width="90px" :rules="rules">
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item label="订单编号" prop="orderNo">
              <el-input v-model="form.orderNo" placeholder="如 SO-20260101001" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="客户" prop="customerId">
              <el-select
                v-model="form.customerId"
                filterable
                placeholder="选择客户"
                style="width: 100%"
              >
                <el-option
                  v-for="c in customers"
                  :key="c.id"
                  :label="c.customerName"
                  :value="c.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="状态">
              <el-select v-model="form.status" style="width: 100%">
                <el-option
                  v-for="s in SALES_ORDER_STATUS_OPTIONS"
                  :key="s.value"
                  :label="s.label"
                  :value="s.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item label="下单日期" prop="orderDate">
              <el-date-picker
                v-model="form.orderDate"
                type="date"
                value-format="YYYY-MM-DD"
                style="width: 100%"
                @change="revalidateDeliveryDate"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="交货日期" prop="deliveryDate">
              <el-date-picker
                v-model="form.deliveryDate"
                type="date"
                value-format="YYYY-MM-DD"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="定金" prop="depositAmount">
              <el-input-number
                v-model="form.depositAmount"
                :precision="2"
                :min="0"
                :controls="false"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注">
          <el-input v-model="form.remark" placeholder="可空" />
        </el-form-item>

      <el-divider content-position="left">订单明细</el-divider>
      <el-table :data="form.items" border size="small">
        <el-table-column label="物料" min-width="220">
          <template #default="{ row }">
            <el-select
              v-model="row.materialId"
              filterable
              placeholder="选择物料"
              style="width: 100%"
              @change="onMaterialChange(row)"
            >
              <el-option
                v-for="m in materials"
                :key="m.id"
                :label="`${m.materialCode} ${m.materialName}`"
                :value="m.id"
              />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="规格" width="150">
          <template #default="{ row }">
            <el-input v-model="row.materialSpec" placeholder="规格" />
          </template>
        </el-table-column>
        <el-table-column label="数量" width="130">
          <template #default="{ row, $index }">
            <el-form-item
              :prop="['items', $index, 'quantity']"
              :rules="itemRules.quantity"
              class="cell-form-item"
              label-width="0"
            >
              <el-input-number
                v-model="row.quantity"
                :precision="2"
                :min="0"
                :controls="false"
                style="width: 100%"
              />
            </el-form-item>
          </template>
        </el-table-column>
        <el-table-column label="单价" width="130">
          <template #default="{ row, $index }">
            <el-form-item
              :prop="['items', $index, 'unitPrice']"
              :rules="itemRules.unitPrice"
              class="cell-form-item"
              label-width="0"
            >
              <el-input-number
                v-model="row.unitPrice"
                :precision="2"
                :min="0"
                :controls="false"
                style="width: 100%"
              />
            </el-form-item>
          </template>
        </el-table-column>
        <el-table-column label="金额" width="120" align="right">
          <template #default="{ row }">{{ money(calcAmount(row)) }}</template>
        </el-table-column>
        <el-table-column label="备注" min-width="140">
          <template #default="{ row }">
            <el-input v-model="row.remark" placeholder="可空" />
          </template>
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
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <DocDetailDrawer
      v-model="detailVisible"
      title="销售订单详情"
      :biz-type="FLOW_BIZ_TYPE.SALES_ORDER"
      :biz-id="detailBizId"
      :loading="detailLoading"
      :fields="detailFields"
      :columns="detailColumns"
      :rows="detailRows"
    />
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import { salesOrderApi, customerApi, materialApi } from '@/api'
import { useQueryKeyword } from '@/utils/route-query'
import DocDetailDrawer from '@/components/DocDetailDrawer.vue'
import {
  FLOW_BIZ_TYPE,
  SALES_ORDER_STATUS,
  SALES_ORDER_STATUS_OPTIONS,
  salesOrderStatusTag,
  salesOrderStatusText
} from '@/constants/dict'
import {
  optionalCode,
  optionalNumber,
  optionalPositive,
  optionalNonNegative,
  dateNotBefore
} from '@/utils/validate'
import { formatQty } from '@/utils/format'

const filter = reactive({ page: 1, pageSize: 20, keyword: '', status: null })
const page = ref(null)
const loading = ref(false)
const customers = ref([])
const materials = ref([])

const dialogVisible = ref(false)
const isEdit = ref(false)
const formRef = ref()
const saving = ref(false)
/** 正在生成工单的销售订单ID（按钮防重复提交） */
const generatingId = ref(null)

const detailVisible = ref(false)
const detailBizId = ref(null)
const detailLoading = ref(false)
const detailFields = ref([])
const detailRows = ref([])
/** 详情行项目表头（常量） */
const detailColumns = [
  { prop: 'materialCode', label: '物料编码', width: 120 },
  { prop: 'materialName', label: '物料名称', minWidth: 140 },
  { prop: 'materialSpec', label: '规格', width: 120 },
  { prop: 'quantity', label: '数量', width: 90 },
  { prop: 'unitPrice', label: '单价', width: 90 },
  { prop: 'amount', label: '金额', width: 100 },
  { prop: 'remark', label: '备注', minWidth: 140 }
]

const form = reactive({
  id: null,
  orderNo: '',
  customerId: null,
  orderDate: dayjs().format('YYYY-MM-DD'),
  deliveryDate: null,
  depositAmount: 0,
  status: 1,
  remark: '',
  items: []
})

const rules = {
  orderNo: [{ required: true, message: '订单编号必填', trigger: 'blur' }, optionalCode()],
  customerId: [{ required: true, message: '请选择客户', trigger: 'change' }],
  deliveryDate: [dateNotBefore(() => form.orderDate, '下单日期')],
  depositAmount: [optionalNonNegative('定金不能小于 0')]
}

/** 明细行规则：数量/单价须为正数且最多 4 位小数 */
const itemRules = {
  quantity: [optionalPositive('数量应大于 0'), optionalNumber({ min: 0, scale: 4 })],
  unitPrice: [optionalPositive('单价应大于 0'), optionalNumber({ min: 0, scale: 4 })]
}

function money(v) {
  return v == null || v === '' ? '-' : Number(v).toFixed(2)
}

function calcAmount(row) {
  return (Number(row.quantity) || 0) * (Number(row.unitPrice) || 0)
}

function newItem() {
  return { materialId: null, materialSpec: '', quantity: 1, unitPrice: 0, remark: '' }
}

function addItem() {
  form.items.push(newItem())
}

/** 下单日期变更后重新校验交货日期（跨字段） */
function revalidateDeliveryDate() {
  formRef.value?.validateField('deliveryDate').catch(() => {})
}

function onMaterialChange(row) {
  const m = materials.value.find(x => x.id === row.materialId)
  if (m?.spec) {
    row.materialSpec = m.spec
  }
}

async function load() {
  loading.value = true
  try {
    page.value = await salesOrderApi.page(filter)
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

async function openForm(row) {
  if (row) {
    const d = await salesOrderApi.get(row.id)
    Object.assign(form, {
      id: d.id,
      orderNo: d.orderNo,
      customerId: d.customerId,
      orderDate: d.orderDate,
      deliveryDate: d.deliveryDate,
      depositAmount: d.depositAmount != null ? Number(d.depositAmount) : 0,
      status: d.status,
      remark: d.remark || '',
      items: (d.items || []).map(it => ({
        materialId: it.materialId,
        materialSpec: it.materialSpec || '',
        quantity: it.quantity != null ? Number(it.quantity) : 0,
        unitPrice: it.unitPrice != null ? Number(it.unitPrice) : 0,
        remark: it.remark || ''
      }))
    })
    isEdit.value = true
  } else {
    Object.assign(form, {
      id: null,
      orderNo: 'SO-' + dayjs().format('YYYYMMDDHHmmss'),
      customerId: null,
      orderDate: dayjs().format('YYYY-MM-DD'),
      deliveryDate: null,
      depositAmount: 0,
      status: 1,
      remark: '',
      items: [newItem()]
    })
    isEdit.value = false
  }
  dialogVisible.value = true
}

async function save() {
  await formRef.value.validate()
  const items = form.items
    .filter(i => i.materialId)
    .map(i => ({
      materialId: i.materialId,
      materialSpec: i.materialSpec || null,
      quantity: i.quantity,
      unitPrice: i.unitPrice,
      remark: i.remark || null
    }))
  if (!items.length) return ElMessage.warning('请至少添加一行明细')
  saving.value = true
  try {
    await salesOrderApi.save({
      id: form.id,
      orderNo: form.orderNo,
      customerId: form.customerId,
      orderDate: form.orderDate,
      deliveryDate: form.deliveryDate,
      depositAmount: form.depositAmount,
      status: form.status,
      remark: form.remark || null,
      items
    })
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function del(row) {
  await ElMessageBox.confirm(`确定删除销售订单「${row.orderNo}」？`, '提示', { type: 'warning' })
  await salesOrderApi.delete(row.id)
  ElMessage.success('删除成功')
  load()
}

/**
 * 打开只读详情
 * @param {object} row 当前行
 */
async function openDetail(row) {
  detailVisible.value = true
  detailBizId.value = row.id
  detailLoading.value = true
  try {
    const d = await salesOrderApi.get(row.id)
    detailFields.value = [
      { label: '订单编号', value: d.orderNo },
      { label: '客户', value: d.customerName },
      { label: '状态', value: salesOrderStatusText(d.status) },
      { label: '下单日期', value: d.orderDate },
      { label: '交货日期', value: d.deliveryDate },
      { label: '订单金额', value: Number(d.totalAmount ?? 0).toFixed(2) },
      { label: '定金', value: Number(d.depositAmount ?? 0).toFixed(2) },
      { label: '创建时间', value: d.createdAt },
      { label: '备注', value: d.remark, span: 2 }
    ]
    detailRows.value = (d.items || []).map(it => ({
      materialCode: it.materialCode,
      materialName: it.materialName,
      materialSpec: it.materialSpec,
      quantity: it.quantity,
      unitPrice: Number(it.unitPrice ?? 0).toFixed(2),
      amount: Number(it.amount ?? 0).toFixed(2),
      remark: it.remark
    }))
  } finally {
    detailLoading.value = false
  }
}

/**
 * 一键生成生产工单：按订单明细逐行生成工单，并按产品工艺路线自动展开派工任务
 * @param row 销售订单行
 */
async function generateOrder(row) {
  try {
    await ElMessageBox.confirm(
      `将按订单「${row.orderNo}」的明细逐行生成生产工单，并按产品工艺路线自动展开派工任务，是否继续？`,
      '生成生产工单',
      { type: 'warning', confirmButtonText: '生成' }
    )
  } catch {
    return
  }
  generatingId.value = row.id
  try {
    const list = (await salesOrderApi.generateProductionOrder(row.id)) || []
    if (!list.length) {
      ElMessage.warning('该订单没有明细，未生成工单')
      return
    }
    const totalTasks = list.reduce((sum, x) => sum + (x.taskCount || 0), 0)
    const detail = list
      .map(
        x =>
          `工单 <b>${x.orderNo}</b>（${x.productName} × ${formatQty(x.planQuantity)}）：派工任务 ${x.taskCount} 条`
      )
      .join('<br/>')
    await ElMessageBox.alert(
      `<div style="line-height:1.9">${detail}<br/><br/>合计 ${list.length} 张工单 / ${totalTasks} 条派工任务</div>`,
      '生成成功',
      { dangerouslyUseHTMLString: true, confirmButtonText: '知道了' }
    )
    load()
  } finally {
    generatingId.value = null
  }
}

async function init() {
  const [cs, ms] = await Promise.all([customerApi.options(), materialApi.options()])
  customers.value = cs || []
  materials.value = ms || []
  load()
}

// 通知跳转可能带单据条件（如 /sales/order?keyword=SO-xxx），预填筛选框并过滤到该单据
useQueryKeyword(filter, load)

onMounted(init)
</script>

<style scoped>
/* 表格内表单块：去掉默认下边距，避免明细行被撑高 */
.cell-form-item {
  margin-bottom: 0;
}
</style>
