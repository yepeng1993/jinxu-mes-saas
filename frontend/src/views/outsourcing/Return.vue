<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="关键字">
          <el-input
            v-model="filter.keyword"
            placeholder="回料单号"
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
          <el-button type="success" :icon="Plus" @click="openForm()">新建回料</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 列表 -->
    <div v-loading="loading" class="page-list">
      <el-table :data="page?.records" stripe border>
        <el-table-column prop="docNo" label="回料单号" width="180" />
        <el-table-column label="关联发料单" width="180" show-overflow-tooltip>
          <template #default="{ row }">{{
            row.issueNo || (row.issueId ? `#${row.issueId}` : '-')
          }}</template>
        </el-table-column>
        <el-table-column label="关联工单" width="160" show-overflow-tooltip>
          <template #default="{ row }">{{
            row.orderNo || (row.orderId ? `#${row.orderId}` : '-')
          }}</template>
        </el-table-column>
        <el-table-column label="供应商" width="150" show-overflow-tooltip>
          <template #default="{ row }">{{
            row.supplierName || (row.supplierId ? `#${row.supplierId}` : '-')
          }}</template>
        </el-table-column>
        <el-table-column label="回料日期" width="130">
          <template #default="{ row }">{{ row.returnDate || '-' }}</template>
        </el-table-column>
        <el-table-column label="总数量" width="100" align="right">
          <template #default="{ row }">{{ row.totalQty ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="损耗" width="100" align="right">
          <template #default="{ row }">{{ row.lossQty ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="docStatusTag(row.status)">
              {{ docStatusText(row.status, DOC_EFFECTIVE_TEXT.OUTSOURCE_RETURN) }}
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

    <!-- 新建回料 -->
    <el-dialog v-model="dialogVisible" title="新建外协回料单" width="880px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item label="关联发料单" prop="issueId" required>
              <el-select
                v-model="form.issueId"
                filterable
                placeholder="选择发料单"
                style="width: 100%"
                @change="onIssueChange"
              >
                <el-option v-for="i in issues" :key="i.id" :label="i.docNo" :value="i.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="关联工单">
              <el-input
                :model-value="selectedIssue?.orderNo || ''"
                readonly
                placeholder="随发料单带出"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="供应商">
              <el-input
                :model-value="selectedIssue?.supplierName || ''"
                readonly
                placeholder="随发料单带出"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item label="回料日期">
              <el-date-picker
                v-model="form.returnDate"
                type="date"
                value-format="YYYY-MM-DD"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="16">
            <el-form-item label="备注">
              <el-input v-model="form.remark" placeholder="可空" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <el-divider content-position="left">回料明细（回料即加回库存，均价不变）</el-divider>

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
        <el-table-column label="回料数量" width="160">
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
        <el-button type="primary" :loading="saving" @click="save">提交回料</el-button>
      </template>
    </el-dialog>

    <!-- 外协回料单详情：明细 + 操作日志 -->
    <DocDetailDrawer
      v-model="detailVisible"
      title="外协回料单详情"
      :fields="detailFields"
      :columns="detailColumns"
      :rows="detailRows"
      :biz-type="FLOW_BIZ_TYPE.OUTSOURCING_RETURN"
      :biz-id="detailBizId"
    />
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import { outsourcingReturnApi, outsourcingIssueApi, materialApi } from '@/api'
import DocDetailDrawer from '@/components/DocDetailDrawer.vue'
import {
  DOC_EFFECTIVE_TEXT,
  DOC_STATUS,
  FLOW_BIZ_TYPE,
  docStatusOptions,
  docStatusTag,
  docStatusText
} from '@/constants/dict'

const statusOptions = docStatusOptions(DOC_EFFECTIVE_TEXT.OUTSOURCE_RETURN)
const filter = reactive({ page: 1, pageSize: 20, keyword: '', status: null })
const page = ref(null)
const loading = ref(false)
const issues = ref([])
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
  issueId: null,
  returnDate: dayjs().format('YYYY-MM-DD'),
  remark: '',
  items: []
})

const rules = {
  issueId: [{ required: true, message: '请选择关联发料单', trigger: 'change' }]
}

const selectedIssue = computed(() => issues.value.find(i => i.id === form.issueId) || null)

function materialName(id) {
  const m = materials.value.find(x => x.id === id)
  return m ? `${m.materialCode} ${m.materialName}` : id ? `#${id}` : '-'
}

async function load() {
  loading.value = true
  try {
    page.value = await outsourcingReturnApi.page(filter)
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
    issueId: null,
    returnDate: dayjs().format('YYYY-MM-DD'),
    remark: '',
    items: [newItem()]
  })
  dialogVisible.value = true
}

function onIssueChange() {
  // orderId / supplierId 随所选发料单带出（只读展示）
}

async function save() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  const issue = selectedIssue.value
  if (!issue) return ElMessage.warning('请选择关联发料单')
  const items = form.items.filter(i => i.materialId && i.quantity > 0)
  if (!items.length) return ElMessage.warning('请至少添加一行有效明细')
  const payload = {
    issueId: form.issueId,
    orderId: issue.orderId,
    supplierId: issue.supplierId,
    returnDate: form.returnDate,
    remark: form.remark || null,
    items: items.map(i => ({ materialId: i.materialId, quantity: i.quantity }))
  }
  saving.value = true
  try {
    await outsourcingReturnApi.create(payload)
    ElMessage.success('回料成功')
    dialogVisible.value = false
    load()
  } catch (e) {
    ElMessage.error(e?.msg || e?.message || '回料失败')
  } finally {
    saving.value = false
  }
}

async function openDetail(row) {
  const d = await outsourcingReturnApi.get(row.id)
  detailBizId.value = row.id
  detailFields.value = [
    { label: '单号', value: d.docNo },
    { label: '关联工单', value: d.orderNo || '-' },
    { label: '损耗', value: d.lossQty ?? '-' }
  ]
  detailColumns.value = [
    { prop: 'materialName', label: '物料', 'min-width': 160 },
    { prop: 'quantity', label: '数量', width: 120 }
  ]
  detailRows.value = (d.items || []).map(it => ({
    materialName: materialName(it.materialId),
    quantity: it.quantity ?? '-'
  }))
  detailVisible.value = true
}

async function cancel(row) {
  await ElMessageBox.confirm(`确定作废回料单「${row.docNo}」？将反向扣减库存`, '提示', {
    type: 'warning'
  })
  await outsourcingReturnApi.cancel(row.id)
  ElMessage.success('已作废')
  load()
}

async function init() {
  const [is, ms] = await Promise.all([
    outsourcingIssueApi.page({ page: 1, pageSize: 200, status: DOC_STATUS.EFFECTIVE }),
    materialApi.options()
  ])
  issues.value = is?.records || []
  materials.value = ms || []
  load()
}

onMounted(init)
</script>
