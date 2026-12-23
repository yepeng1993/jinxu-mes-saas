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
              v-for="s in PURCHASE_ORDER_STATUS_OPTIONS"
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
        <el-table-column prop="supplierName" label="供应商" width="180" show-overflow-tooltip />
        <el-table-column label="下单日期" width="120">
          <template #default="{ row }">{{ row.orderDate || '-' }}</template>
        </el-table-column>
        <el-table-column label="预计到货" width="120">
          <template #default="{ row }">{{ row.expectedDate || '-' }}</template>
        </el-table-column>
        <el-table-column label="总金额" width="130" align="right">
          <template #default="{ row }">{{ money(row.totalAmount) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="purchaseOrderStatusTag(row.status)">{{
              purchaseOrderStatusText(row.status)
            }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="260" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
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
      :title="isEdit ? '编辑采购订单' : '新增采购订单'"
      width="920px"
    >
      <el-form ref="formRef" :model="form" label-width="90px" :rules="rules">
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item label="订单编号" prop="orderNo">
              <el-input v-model="form.orderNo" placeholder="如 PO-20260101001" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="供应商" prop="supplierId">
              <el-select
                v-model="form.supplierId"
                filterable
                placeholder="选择供应商"
                style="width: 100%"
              >
                <el-option
                  v-for="s in suppliers"
                  :key="s.id"
                  :label="s.supplierName"
                  :value="s.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="状态">
              <el-select v-model="form.status" style="width: 100%">
                <el-option
                  v-for="s in PURCHASE_ORDER_STATUS_OPTIONS"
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
                @change="revalidateExpectedDate"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="预计到货" prop="expectedDate">
              <el-date-picker
                v-model="form.expectedDate"
                type="date"
                value-format="YYYY-MM-DD"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注">
          <el-input v-model="form.remark" placeholder="可空" />
        </el-form-item>

      <el-divider content-position="left">采购明细</el-divider>
      <el-table :data="form.items" border size="small">
        <el-table-column label="物料" min-width="220">
          <template #default="{ row }">
            <el-select
              v-model="row.materialId"
              filterable
              placeholder="选择物料"
              style="width: 100%"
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
      title="采购订单详情"
      :biz-type="FLOW_BIZ_TYPE.PURCHASE_ORDER"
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
import { purchaseOrderApi, supplierApi, materialApi } from '@/api'
import { useQueryKeyword } from '@/utils/route-query'
import DocDetailDrawer from '@/components/DocDetailDrawer.vue'
import {
  FLOW_BIZ_TYPE,
  PURCHASE_ORDER_STATUS_OPTIONS,
  purchaseOrderStatusTag,
  purchaseOrderStatusText
} from '@/constants/dict'
import { optionalCode, optionalNumber, optionalPositive, dateNotBefore } from '@/utils/validate'

const filter = reactive({ page: 1, pageSize: 20, keyword: '', status: null })
const page = ref(null)
const loading = ref(false)
const suppliers = ref([])
const materials = ref([])

const dialogVisible = ref(false)
const isEdit = ref(false)
const formRef = ref()
const saving = ref(false)

const detailVisible = ref(false)
const detailBizId = ref(null)
const detailLoading = ref(false)
const detailFields = ref([])
const detailRows = ref([])
/** 详情行项目表头（常量） */
const detailColumns = [
  { prop: 'materialCode', label: '物料编码', width: 120 },
  { prop: 'materialName', label: '物料名称', minWidth: 140 },
  { prop: 'quantity', label: '数量', width: 90 },
  { prop: 'unitPrice', label: '单价', width: 90 },
  { prop: 'amount', label: '金额', width: 100 },
  { prop: 'quantityTon', label: '吨', width: 90 },
  { prop: 'quantitySheet', label: '张数', width: 90 },
  { prop: 'remark', label: '备注', minWidth: 140 }
]

const form = reactive({
  id: null,
  orderNo: '',
  supplierId: null,
  orderDate: dayjs().format('YYYY-MM-DD'),
  expectedDate: null,
  status: 1,
  remark: '',
  items: []
})

const rules = {
  orderNo: [{ required: true, message: '订单编号必填', trigger: 'blur' }, optionalCode()],
  supplierId: [{ required: true, message: '请选择供应商', trigger: 'change' }],
  expectedDate: [dateNotBefore(() => form.orderDate, '下单日期')]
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
  return { materialId: null, quantity: 1, unitPrice: 0, remark: '' }
}

function addItem() {
  form.items.push(newItem())
}

/** 下单日期变更后重新校验预计到货日期（跨字段） */
function revalidateExpectedDate() {
  formRef.value?.validateField('expectedDate').catch(() => {})
}

async function load() {
  loading.value = true
  try {
    page.value = await purchaseOrderApi.page(filter)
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
    const d = await purchaseOrderApi.get(row.id)
    Object.assign(form, {
      id: d.id,
      orderNo: d.orderNo,
      supplierId: d.supplierId,
      orderDate: d.orderDate,
      expectedDate: d.expectedDate,
      status: d.status,
      remark: d.remark || '',
      items: (d.items || []).map(it => ({
        materialId: it.materialId,
        quantity: it.quantity != null ? Number(it.quantity) : 0,
        unitPrice: it.unitPrice != null ? Number(it.unitPrice) : 0,
        remark: it.remark || ''
      }))
    })
    isEdit.value = true
  } else {
    Object.assign(form, {
      id: null,
      orderNo: 'PO-' + dayjs().format('YYYYMMDDHHmmss'),
      supplierId: null,
      orderDate: dayjs().format('YYYY-MM-DD'),
      expectedDate: null,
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
      quantity: i.quantity,
      unitPrice: i.unitPrice,
      remark: i.remark || null
    }))
  if (!items.length) return ElMessage.warning('请至少添加一行明细')
  saving.value = true
  try {
    await purchaseOrderApi.save({
      id: form.id,
      orderNo: form.orderNo,
      supplierId: form.supplierId,
      orderDate: form.orderDate,
      expectedDate: form.expectedDate,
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
  await ElMessageBox.confirm(`确定删除采购订单「${row.orderNo}」？`, '提示', { type: 'warning' })
  await purchaseOrderApi.delete(row.id)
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
    const d = await purchaseOrderApi.get(row.id)
    detailFields.value = [
      { label: '订单编号', value: d.orderNo },
      { label: '供应商', value: d.supplierName },
      { label: '状态', value: purchaseOrderStatusText(d.status) },
      { label: '下单日期', value: d.orderDate },
      { label: '预计到货', value: d.expectedDate },
      { label: '订单金额', value: Number(d.totalAmount ?? 0).toFixed(2) },
      { label: '创建时间', value: d.createdAt },
      { label: '备注', value: d.remark, span: 2 }
    ]
    detailRows.value = (d.items || []).map(it => ({
      materialCode: it.materialCode,
      materialName: it.materialName,
      quantity: it.quantity,
      unitPrice: Number(it.unitPrice ?? 0).toFixed(2),
      amount: Number(it.amount ?? 0).toFixed(2),
      quantityTon: it.quantityTon,
      quantitySheet: it.quantitySheet,
      remark: it.remark
    }))
  } finally {
    detailLoading.value = false
  }
}

async function init() {
  const [ss, ms] = await Promise.all([supplierApi.options(), materialApi.options()])
  suppliers.value = ss || []
  materials.value = ms || []
  load()
}

// 通知跳转可能带单据条件（如 /purchase/order?keyword=PO-xxx），预填筛选框并过滤到该单据
useQueryKeyword(filter, load)

onMounted(init)
</script>

<style scoped>
/* 表格内表单块：去掉默认下边距，避免明细行被撑高 */
.cell-form-item {
  margin-bottom: 0;
}
</style>
