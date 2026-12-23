<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="关键字">
          <el-input
            v-model="filter.keyword"
            placeholder="发料单号"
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
          <el-button type="success" :icon="Plus" @click="openForm()">新建发料</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 列表 -->
    <div v-loading="loading" class="page-list">
      <el-table :data="page?.records" stripe border>
        <el-table-column prop="docNo" label="发料单号" width="180" />
        <el-table-column label="关联工单" width="170" show-overflow-tooltip>
          <template #default="{ row }">{{
            row.orderNo || (row.orderId ? `#${row.orderId}` : '-')
          }}</template>
        </el-table-column>
        <el-table-column label="供应商" width="160" show-overflow-tooltip>
          <template #default="{ row }">{{
            row.supplierName || (row.supplierId ? `#${row.supplierId}` : '-')
          }}</template>
        </el-table-column>
        <el-table-column label="发料日期" width="140">
          <template #default="{ row }">{{ row.issueDate || '-' }}</template>
        </el-table-column>
        <el-table-column label="总数量" width="110" align="right">
          <template #default="{ row }">{{ row.totalQty ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="docStatusTag(row.status)">
              {{ docStatusText(row.status, DOC_EFFECTIVE_TEXT.OUTSOURCE_ISSUE) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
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

    <!-- 新建发料 -->
    <el-dialog v-model="dialogVisible" title="新建外协发料单" width="880px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item label="关联工单" prop="orderId" required>
              <el-select
                v-model="form.orderId"
                filterable
                placeholder="选择工单"
                style="width: 100%"
              >
                <el-option v-for="o in orders" :key="o.id" :label="o.orderNo" :value="o.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="供应商" prop="supplierId" required>
              <el-select
                v-model="form.supplierId"
                filterable
                placeholder="选择外协厂"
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
            <el-form-item label="发料日期">
              <el-date-picker
                v-model="form.issueDate"
                type="date"
                value-format="YYYY-MM-DD"
                style="width: 100%"
              />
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
      </el-form>

      <el-divider content-position="left"
        >发料明细（发出即扣减库存，单价自动取移动加权均价）</el-divider
      >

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
        <el-table-column label="发料数量" width="160">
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
        <el-table-column label="操作" width="80" align="center">
          <template #default="{ $index }">
            <el-button link type="danger" @click="form.items.splice($index, 1)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-button type="primary" plain :icon="Plus" style="margin-top: 10px" @click="addItem"
        >添加明细行</el-button
      >

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">提交发料</el-button>
      </template>
    </el-dialog>

    <!-- 外协发料单详情：明细 + 操作日志 -->
    <DocDetailDrawer
      v-model="detailVisible"
      title="外协发料单详情"
      :fields="detailFields"
      :columns="detailColumns"
      :rows="detailRows"
      :biz-type="FLOW_BIZ_TYPE.OUTSOURCING_ISSUE"
      :biz-id="detailBizId"
    />
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import { outsourcingIssueApi, productionOrderApi, basicApi, materialApi } from '@/api'
import { useQueryKeyword } from '@/utils/route-query'
import DocDetailDrawer from '@/components/DocDetailDrawer.vue'
import {
  DOC_EFFECTIVE_TEXT,
  DOC_STATUS,
  FLOW_BIZ_TYPE,
  docStatusOptions,
  docStatusTag,
  docStatusText
} from '@/constants/dict'

const statusOptions = docStatusOptions(DOC_EFFECTIVE_TEXT.OUTSOURCE_ISSUE)
const filter = reactive({ page: 1, pageSize: 20, keyword: '', status: null })
const page = ref(null)
const loading = ref(false)
const orders = ref([])
const suppliers = ref([])
const materials = ref([])

const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref()
const detailVisible = ref(false)
const detailBizId = ref(null)
const detailFields = ref([])
const detailColumns = ref([])
const detailRows = ref([])

const form = reactive({
  orderId: null,
  supplierId: null,
  issueDate: dayjs().format('YYYY-MM-DD'),
  remark: '',
  items: []
})

const rules = {
  orderId: [{ required: true, message: '请选择关联工单', trigger: 'change' }],
  supplierId: [{ required: true, message: '请选择供应商', trigger: 'change' }]
}

function materialName(id) {
  const m = materials.value.find(x => x.id === id)
  return m ? `${m.materialCode} ${m.materialName}` : id ? `#${id}` : '-'
}

async function load() {
  loading.value = true
  try {
    page.value = await outsourcingIssueApi.page(filter)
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
  return { materialId: null, quantity: null }
}

function addItem() {
  form.items.push(newItem())
}

function openForm() {
  Object.assign(form, {
    orderId: null,
    supplierId: null,
    issueDate: dayjs().format('YYYY-MM-DD'),
    remark: '',
    items: [newItem()]
  })
  dialogVisible.value = true
}

async function save() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  const items = form.items.filter(i => i.materialId && i.quantity > 0)
  if (!items.length) return ElMessage.warning('请至少添加一行有效明细')
  const payload = {
    orderId: form.orderId,
    supplierId: form.supplierId,
    issueDate: form.issueDate,
    remark: form.remark || null,
    items: items.map(i => ({ materialId: i.materialId, quantity: i.quantity }))
  }
  saving.value = true
  try {
    await outsourcingIssueApi.create(payload)
    ElMessage.success('发料成功')
    dialogVisible.value = false
    load()
  } catch (e) {
    ElMessage.error(e?.msg || e?.message || '发料失败')
  } finally {
    saving.value = false
  }
}

async function openDetail(row) {
  const d = await outsourcingIssueApi.get(row.id)
  detailBizId.value = row.id
  detailFields.value = [
    { label: '单号', value: d.docNo },
    { label: '关联工单', value: d.orderNo || '-' },
    { label: '供应商', value: d.supplierName || '-' }
  ]
  detailColumns.value = [
    { prop: 'materialName', label: '物料', 'min-width': 160 },
    { prop: 'quantity', label: '数量', width: 120 },
    { prop: 'unitCost', label: '单价', width: 120 },
    { prop: 'amount', label: '金额', width: 120 }
  ]
  detailRows.value = (d.items || []).map(it => ({
    materialName: materialName(it.materialId),
    quantity: it.quantity ?? '-',
    unitCost: it.unitCost ?? '-',
    amount: it.amount ?? '-'
  }))
  detailVisible.value = true
}

async function cancel(row) {
  await ElMessageBox.confirm(`确定作废发料单「${row.docNo}」？将反向加回库存`, '提示', {
    type: 'warning'
  })
  await outsourcingIssueApi.cancel(row.id)
  ElMessage.success('已作废')
  load()
}

async function init() {
  const [os, ss, ms] = await Promise.all([
    productionOrderApi.options(),
    basicApi.suppliers(),
    materialApi.options()
  ])
  orders.value = os || []
  suppliers.value = ss || []
  materials.value = ms || []
  load()
}

// 通知跳转可能带发料单条件（如 /outsourcing/issue?keyword=WI-xxx），预填筛选框并过滤到该单据
useQueryKeyword(filter, load)

onMounted(init)
</script>
