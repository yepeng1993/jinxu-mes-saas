<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="入库单号">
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
              v-for="s in DOC_STATUS_OPTIONS"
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
        <el-table-column prop="receiptNo" label="入库单号" width="180" />
        <el-table-column prop="supplierName" label="供应商" width="180" show-overflow-tooltip />
        <el-table-column prop="warehouseName" label="入库仓库" width="140" />
        <el-table-column label="入库日期" width="120">
          <template #default="{ row }">{{ row.receiptDate || '-' }}</template>
        </el-table-column>
        <el-table-column label="关联采购单" width="180">
          <template #default="{ row }">{{ row.purchaseOrderNo || '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="docStatusTag(row.status)">
              {{ docStatusText(row.status, DOC_EFFECTIVE_TEXT.PURCHASE_RECEIPT) }}
            </el-tag>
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
      :title="isEdit ? '编辑采购入库' : '新增采购入库'"
      width="920px"
    >
      <el-form ref="formRef" :model="form" label-width="90px" :rules="rules">
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item label="入库单号" prop="receiptNo">
              <el-input v-model="form.receiptNo" placeholder="如 PR-20260101001" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="关联采购单">
              <el-select
                v-model="form.purchaseOrderId"
                filterable
                clearable
                placeholder="可空"
                style="width: 100%"
              >
                <el-option v-for="o in orders" :key="o.id" :label="o.orderNo" :value="o.id" />
              </el-select>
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
        </el-row>
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item label="入库仓库" prop="warehouseId">
              <el-select v-model="form.warehouseId" placeholder="选择仓库" style="width: 100%">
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
            <el-form-item label="入库日期" prop="receiptDate">
              <el-date-picker
                v-model="form.receiptDate"
                type="date"
                value-format="YYYY-MM-DD"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="状态">
              <el-select v-model="form.status" style="width: 100%">
                <el-option
                  v-for="s in DOC_STATUS_OPTIONS"
                  :key="s.value"
                  :label="s.label"
                  :value="s.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注">
          <el-input v-model="form.remark" placeholder="可空" />
        </el-form-item>

      <el-divider content-position="left">入库明细</el-divider>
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
        <el-table-column label="数量" width="140">
          <template #default="{ row }">
            <el-input-number
              v-model="row.quantity"
              :precision="2"
              :min="0"
              :controls="false"
              style="width: 100%"
            />
          </template>
        </el-table-column>
        <el-table-column label="批次号" width="160">
          <template #default="{ row, $index }">
            <el-form-item
              :prop="['items', $index, 'batchNo']"
              :rules="itemRules.batchNo"
              class="cell-form-item"
              label-width="0"
            >
              <el-input v-model="row.batchNo" placeholder="可空" />
            </el-form-item>
          </template>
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
      title="采购入库单详情"
      :biz-type="FLOW_BIZ_TYPE.PURCHASE_RECEIPT"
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
import { purchaseReceiptApi, supplierApi, materialApi, basicApi, purchaseOrderApi } from '@/api'
import DocDetailDrawer from '@/components/DocDetailDrawer.vue'
import {
  DOC_EFFECTIVE_TEXT,
  DOC_STATUS,
  DOC_STATUS_OPTIONS,
  FLOW_BIZ_TYPE,
  docStatusTag,
  docStatusText
} from '@/constants/dict'
import { optionalCode } from '@/utils/validate'

const filter = reactive({ page: 1, pageSize: 20, keyword: '', status: null })
const page = ref(null)
const loading = ref(false)
const suppliers = ref([])
const materials = ref([])
const warehouses = ref([])
const orders = ref([])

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
  { prop: 'quantityTon', label: '吨', width: 90 },
  { prop: 'quantitySheet', label: '张数', width: 90 },
  { prop: 'batchNo', label: '批次号', width: 130 },
  { prop: 'remark', label: '备注', minWidth: 140 }
]

const form = reactive({
  id: null,
  receiptNo: '',
  purchaseOrderId: null,
  supplierId: null,
  receiptDate: dayjs().format('YYYY-MM-DD'),
  warehouseId: null,
  status: DOC_STATUS.EFFECTIVE,
  remark: '',
  items: []
})

const rules = {
  receiptNo: [{ required: true, message: '入库单号必填', trigger: 'blur' }, optionalCode()],
  supplierId: [{ required: true, message: '请选择供应商', trigger: 'change' }],
  warehouseId: [{ required: true, message: '请选择入库仓库', trigger: 'change' }]
}

/** 明细行规则：批次号不得包含空格或中文 */
const itemRules = {
  batchNo: [optionalCode()]
}

function newItem() {
  return { materialId: null, quantity: 1, batchNo: '', remark: '' }
}

function addItem() {
  form.items.push(newItem())
}

async function load() {
  loading.value = true
  try {
    page.value = await purchaseReceiptApi.page(filter)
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
    const d = await purchaseReceiptApi.get(row.id)
    Object.assign(form, {
      id: d.id,
      receiptNo: d.receiptNo,
      purchaseOrderId: d.purchaseOrderId,
      supplierId: d.supplierId,
      receiptDate: d.receiptDate,
      warehouseId: d.warehouseId,
      status: d.status,
      remark: d.remark || '',
      items: (d.items || []).map(it => ({
        materialId: it.materialId,
        quantity: it.quantity != null ? Number(it.quantity) : 0,
        batchNo: it.batchNo || '',
        remark: it.remark || ''
      }))
    })
    isEdit.value = true
  } else {
    Object.assign(form, {
      id: null,
      receiptNo: 'PR-' + dayjs().format('YYYYMMDDHHmmss'),
      purchaseOrderId: null,
      supplierId: null,
      receiptDate: dayjs().format('YYYY-MM-DD'),
      warehouseId: null,
      status: DOC_STATUS.EFFECTIVE,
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
      batchNo: i.batchNo || null,
      remark: i.remark || null
    }))
  if (!items.length) return ElMessage.warning('请至少添加一行明细')
  saving.value = true
  try {
    await purchaseReceiptApi.save({
      id: form.id,
      receiptNo: form.receiptNo,
      purchaseOrderId: form.purchaseOrderId,
      supplierId: form.supplierId,
      receiptDate: form.receiptDate,
      warehouseId: form.warehouseId,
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
  await ElMessageBox.confirm(`确定删除采购入库单「${row.receiptNo}」？`, '提示', {
    type: 'warning'
  })
  await purchaseReceiptApi.delete(row.id)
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
    const d = await purchaseReceiptApi.get(row.id)
    detailFields.value = [
      { label: '入库单号', value: d.receiptNo },
      { label: '采购订单号', value: d.purchaseOrderNo },
      { label: '供应商', value: d.supplierName },
      { label: '仓库', value: d.warehouseName },
      { label: '状态', value: docStatusText(d.status, DOC_EFFECTIVE_TEXT.PURCHASE_RECEIPT) },
      { label: '入库日期', value: d.receiptDate },
      { label: '创建时间', value: d.createdAt },
      { label: '备注', value: d.remark, span: 2 }
    ]
    detailRows.value = (d.items || []).map(it => ({
      materialCode: it.materialCode,
      materialName: it.materialName,
      quantity: it.quantity,
      quantityTon: it.quantityTon,
      quantitySheet: it.quantitySheet,
      batchNo: it.batchNo,
      remark: it.remark
    }))
  } finally {
    detailLoading.value = false
  }
}

async function init() {
  const [ss, ms, ws, os] = await Promise.all([
    supplierApi.options(),
    materialApi.options(),
    basicApi.warehouses(),
    purchaseOrderApi.options()
  ])
  suppliers.value = ss || []
  materials.value = ms || []
  warehouses.value = ws || []
  orders.value = os || []
  load()
}

onMounted(init)
</script>

<style scoped>
/* 表格内表单块：去掉默认下边距，避免明细行被撑高 */
.cell-form-item {
  margin-bottom: 0;
}
</style>
