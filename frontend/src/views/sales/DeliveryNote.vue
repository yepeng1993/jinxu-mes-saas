<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="送货单号">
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
              v-for="s in DELIVERY_STATUS_OPTIONS"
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
        <el-table-column prop="noteNo" label="送货单号" width="180" />
        <el-table-column prop="customerName" label="客户" width="180" show-overflow-tooltip />
        <el-table-column label="关联销售单" width="180">
          <template #default="{ row }">{{ row.salesOrderNo || '-' }}</template>
        </el-table-column>
        <el-table-column label="送货日期" width="120">
          <template #default="{ row }">{{ row.deliveryDate || '-' }}</template>
        </el-table-column>
        <el-table-column label="签收人" width="110">
          <template #default="{ row }">{{ row.signedBy || '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="deliveryStatusTag(row.status)">{{
              deliveryStatusText(row.status)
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
    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑送货单' : '新增送货单'" width="900px">
      <el-form ref="formRef" :model="form" label-width="90px" :rules="rules">
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item label="送货单号" prop="noteNo">
              <el-input v-model="form.noteNo" placeholder="如 DN-20260101001" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="关联销售单">
              <el-select
                v-model="form.salesOrderId"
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
        </el-row>
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item label="送货日期" prop="deliveryDate">
              <el-date-picker
                v-model="form.deliveryDate"
                type="date"
                value-format="YYYY-MM-DD"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="签收人">
              <el-input v-model="form.signedBy" placeholder="可空" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="状态">
              <el-select v-model="form.status" style="width: 100%">
                <el-option
                  v-for="s in DELIVERY_STATUS_OPTIONS"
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

      <el-divider content-position="left">送货明细</el-divider>
      <el-table :data="form.items" border size="small">
        <el-table-column label="物料" min-width="240">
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
        <el-table-column label="备注" min-width="160">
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
      title="送货单详情"
      :biz-type="FLOW_BIZ_TYPE.DELIVERY_NOTE"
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
import { deliveryNoteApi, customerApi, materialApi, salesOrderApi } from '@/api'
import DocDetailDrawer from '@/components/DocDetailDrawer.vue'
import {
  DELIVERY_STATUS_OPTIONS,
  FLOW_BIZ_TYPE,
  deliveryStatusTag,
  deliveryStatusText
} from '@/constants/dict'
import { optionalCode, optionalNumber, optionalPositive } from '@/utils/validate'

const filter = reactive({ page: 1, pageSize: 20, keyword: '', status: null })
const page = ref(null)
const loading = ref(false)
const customers = ref([])
const materials = ref([])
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
  { prop: 'remark', label: '备注', minWidth: 140 }
]

const form = reactive({
  id: null,
  noteNo: '',
  salesOrderId: null,
  customerId: null,
  deliveryDate: dayjs().format('YYYY-MM-DD'),
  signedBy: '',
  status: 1,
  remark: '',
  items: []
})

const rules = {
  noteNo: [{ required: true, message: '送货单号必填', trigger: 'blur' }, optionalCode()],
  customerId: [{ required: true, message: '请选择客户', trigger: 'change' }]
}

/** 明细行规则：数量须为正数且最多 4 位小数 */
const itemRules = {
  quantity: [optionalPositive('数量应大于 0'), optionalNumber({ min: 0, scale: 4 })]
}

function newItem() {
  return { materialId: null, quantity: 1, remark: '' }
}

function addItem() {
  form.items.push(newItem())
}

async function load() {
  loading.value = true
  try {
    page.value = await deliveryNoteApi.page(filter)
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
    const d = await deliveryNoteApi.get(row.id)
    Object.assign(form, {
      id: d.id,
      noteNo: d.noteNo,
      salesOrderId: d.salesOrderId,
      customerId: d.customerId,
      deliveryDate: d.deliveryDate,
      signedBy: d.signedBy || '',
      status: d.status,
      remark: d.remark || '',
      items: (d.items || []).map(it => ({
        materialId: it.materialId,
        quantity: it.quantity != null ? Number(it.quantity) : 0,
        remark: it.remark || ''
      }))
    })
    isEdit.value = true
  } else {
    Object.assign(form, {
      id: null,
      noteNo: 'DN-' + dayjs().format('YYYYMMDDHHmmss'),
      salesOrderId: null,
      customerId: null,
      deliveryDate: dayjs().format('YYYY-MM-DD'),
      signedBy: '',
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
    .map(i => ({ materialId: i.materialId, quantity: i.quantity, remark: i.remark || null }))
  if (!items.length) return ElMessage.warning('请至少添加一行明细')
  saving.value = true
  try {
    await deliveryNoteApi.save({
      id: form.id,
      noteNo: form.noteNo,
      salesOrderId: form.salesOrderId,
      customerId: form.customerId,
      deliveryDate: form.deliveryDate,
      signedBy: form.signedBy || null,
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
  await ElMessageBox.confirm(`确定删除送货单「${row.noteNo}」？`, '提示', { type: 'warning' })
  await deliveryNoteApi.delete(row.id)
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
    const d = await deliveryNoteApi.get(row.id)
    detailFields.value = [
      { label: '送货单号', value: d.noteNo },
      { label: '销售订单号', value: d.salesOrderNo },
      { label: '客户', value: d.customerName },
      { label: '状态', value: deliveryStatusText(d.status) },
      { label: '送货日期', value: d.deliveryDate },
      { label: '签收人', value: d.signedBy },
      { label: '签收时间', value: d.signedAt },
      { label: '创建时间', value: d.createdAt },
      { label: '备注', value: d.remark, span: 2 }
    ]
    detailRows.value = (d.items || []).map(it => ({
      materialCode: it.materialCode,
      materialName: it.materialName,
      quantity: it.quantity,
      remark: it.remark
    }))
  } finally {
    detailLoading.value = false
  }
}

async function init() {
  const [cs, ms, os] = await Promise.all([
    customerApi.options(),
    materialApi.options(),
    salesOrderApi.options()
  ])
  customers.value = cs || []
  materials.value = ms || []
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
