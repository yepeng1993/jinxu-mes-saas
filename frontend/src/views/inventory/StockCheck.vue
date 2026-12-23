<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="关键字">
          <el-input
            v-model="filter.keyword"
            placeholder="盘点单号"
            clearable
            style="width: 200px"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filter.status" placeholder="全部" clearable style="width: 140px">
            <el-option
              v-for="s in CHECK_STATUS_OPTIONS"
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
        <el-table-column prop="checkNo" label="盘点单号" width="180" />
        <el-table-column label="仓库" min-width="160">
          <template #default="{ row }">{{ warehouseName(row.warehouseId) }}</template>
        </el-table-column>
        <el-table-column prop="checkDate" label="盘点日期" width="140" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="checkStatusTag(row.status)">{{ checkStatusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="明细数" width="100">
          <template #default="{ row }">{{ row.items?.length ?? 0 }}</template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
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

    <!-- 主子单弹窗（新增/编辑/明细） -->
    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="820px">
      <el-form ref="formRef" :model="form" label-width="90px" :rules="rules" :disabled="readonly">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="盘点单号" prop="checkNo">
              <el-input v-model="form.checkNo" placeholder="同租户内唯一" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="仓库" prop="warehouseId">
              <el-select
                v-model="form.warehouseId"
                filterable
                placeholder="选择仓库"
                style="width: 100%"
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
          <el-col :span="12">
            <el-form-item label="盘点日期">
              <el-date-picker
                v-model="form.checkDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="选择日期"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-select v-model="form.status" style="width: 100%">
                <el-option
                  v-for="s in CHECK_STATUS_OPTIONS"
                  :key="s.value"
                  :label="s.label"
                  :value="s.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <div style="margin: 8px 0; display: flex; justify-content: space-between">
        <span style="font-weight: 600">盘点明细</span>
        <el-button v-if="!readonly" type="primary" link :icon="Plus" @click="addItem">
          添加明细
        </el-button>
      </div>
      <el-table :data="form.items" border size="small">
        <el-table-column label="物料" min-width="220">
          <template #default="{ row }">
            <el-select
              v-if="!readonly"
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
            <span v-else>{{ materialName(row.materialId) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="系统数量" width="150">
          <template #default="{ row }">
            <el-input-number
              v-if="!readonly"
              v-model="row.systemQty"
              :precision="4"
              :controls="false"
              style="width: 100%"
            />
            <span v-else>{{ row.systemQty ?? '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="实盘数量" width="150">
          <template #default="{ row }">
            <el-input-number
              v-if="!readonly"
              v-model="row.actualQty"
              :precision="4"
              :controls="false"
              style="width: 100%"
            />
            <span v-else>{{ row.actualQty ?? '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="差异" width="120">
          <template #default="{ row }">
            <span :style="{ color: diffOf(row) < 0 ? 'var(--app-red)' : 'var(--app-green)' }">
              {{ row.actualQty == null ? '-' : diffOf(row) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column v-if="!readonly" label="操作" width="80">
          <template #default="{ $index }">
            <el-button link type="danger" @click="form.items.splice($index, 1)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <template #footer>
        <el-button @click="dialogVisible = false">{{ readonly ? '关闭' : '取消' }}</el-button>
        <el-button v-if="!readonly" type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <DocDetailDrawer
      v-model="detailVisible"
      title="盘点单详情"
      :fields="detailFields"
      :columns="detailColumns"
      :rows="detailRows"
      :biz-type="FLOW_BIZ_TYPE.STOCK_CHECK"
      :biz-id="detailBizId"
    />
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import { stockCheckApi, materialApi, basicApi } from '@/api'
import { useQueryKeyword } from '@/utils/route-query'
import DocDetailDrawer from '@/components/DocDetailDrawer.vue'
import { FLOW_BIZ_TYPE } from '@/constants/dict'

/** 盘点状态（表 status：1草稿 2已盘；dict 未提供，组件内定义） */
const CHECK_STATUS = { DRAFT: 1, CHECKED: 2 }
const CHECK_STATUS_TEXT = { [CHECK_STATUS.DRAFT]: '草稿', [CHECK_STATUS.CHECKED]: '已盘' }
const CHECK_STATUS_TAG = { [CHECK_STATUS.DRAFT]: 'info', [CHECK_STATUS.CHECKED]: 'success' }
const CHECK_STATUS_OPTIONS = Object.entries(CHECK_STATUS_TEXT).map(([value, label]) => ({
  value: Number(value),
  label
}))
function checkStatusText(s) {
  return CHECK_STATUS_TEXT[s] ?? '未知'
}
function checkStatusTag(s) {
  return CHECK_STATUS_TAG[s] ?? 'info'
}

const filter = reactive({ page: 1, pageSize: 20, keyword: '', status: null })
const page = ref(null)
const loading = ref(false)
const materials = ref([])
const warehouses = ref([])

const dialogVisible = ref(false)
const readonly = ref(false)
const isEdit = ref(false)
const formRef = ref()
const saving = ref(false)
const detailVisible = ref(false)
const detailBizId = ref(null)
const detailFields = ref([])
const detailColumns = ref([])
const detailRows = ref([])

const form = reactive({
  id: null,
  checkNo: '',
  warehouseId: null,
  checkDate: dayjs().format('YYYY-MM-DD'),
  status: CHECK_STATUS.DRAFT,
  items: []
})

const rules = {
  checkNo: [{ required: true, message: '盘点单号必填', trigger: 'blur' }],
  warehouseId: [{ required: true, message: '请选择仓库', trigger: 'change' }]
}

const dialogTitle = computed(() => {
  if (readonly.value) return '盘点单明细'
  return isEdit.value ? '编辑盘点单' : '新增盘点单'
})

function materialName(id) {
  return materials.value.find(m => m.id === id)?.materialName || (id ? `#${id}` : '-')
}
function warehouseName(id) {
  return warehouses.value.find(w => w.id === id)?.warehouseName || (id ? `#${id}` : '-')
}
function diffOf(row) {
  if (row.actualQty == null) return 0
  return Number(row.actualQty) - (Number(row.systemQty) || 0)
}
function addItem() {
  form.items.push({ materialId: null, systemQty: null, actualQty: null })
}

async function load() {
  loading.value = true
  try {
    page.value = await stockCheckApi.page(filter)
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

function applyDetail(data, canEdit) {
  Object.assign(form, {
    id: data.id,
    checkNo: data.checkNo,
    warehouseId: data.warehouseId,
    checkDate: data.checkDate,
    status: data.status,
    items: (data.items || []).map(it => ({
      materialId: it.materialId,
      systemQty: it.systemQty != null ? Number(it.systemQty) : null,
      actualQty: it.actualQty != null ? Number(it.actualQty) : null
    }))
  })
  readonly.value = !canEdit
  isEdit.value = canEdit
  dialogVisible.value = true
}

async function openForm(row) {
  if (row) {
    const data = await stockCheckApi.get(row.id)
    applyDetail(data, true)
  } else {
    Object.assign(form, {
      id: null,
      checkNo: 'PD' + dayjs().format('YYYYMMDDHHmmss'),
      warehouseId: null,
      checkDate: dayjs().format('YYYY-MM-DD'),
      status: CHECK_STATUS.DRAFT,
      items: []
    })
    readonly.value = false
    isEdit.value = false
    dialogVisible.value = true
  }
}

/**
 * 打开详情抽屉：头字段 + 盘点明细 + 操作日志
 * @param {object} row 当前行
 */
async function openDetail(row) {
  const data = await stockCheckApi.get(row.id)
  detailBizId.value = row.id
  detailFields.value = [
    { label: '盘点单号', value: data.checkNo },
    { label: '仓库', value: warehouseName(data.warehouseId) },
    { label: '盘点日期', value: data.checkDate },
    { label: '状态', value: checkStatusText(data.status) }
  ]
  detailColumns.value = [
    { prop: 'materialName', label: '物料', 'min-width': 220 },
    { prop: 'systemQty', label: '系统数量', width: 120 },
    { prop: 'actualQty', label: '实盘数量', width: 120 },
    { prop: 'diff', label: '差异', width: 120 }
  ]
  detailRows.value = (data.items || []).map(it => ({
    materialName: materialName(it.materialId),
    systemQty: it.systemQty ?? '-',
    actualQty: it.actualQty ?? '-',
    diff: diffOf(it)
  }))
  detailVisible.value = true
}

async function save() {
  await formRef.value.validate()
  const items = form.items
    .filter(it => it.materialId != null)
    .map(it => ({
      materialId: it.materialId,
      systemQty: it.systemQty,
      actualQty: it.actualQty
    }))
  saving.value = true
  try {
    await stockCheckApi.save({
      id: form.id,
      checkNo: form.checkNo,
      warehouseId: form.warehouseId,
      checkDate: form.checkDate,
      status: form.status,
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
  await ElMessageBox.confirm(`确定删除盘点单「${row.checkNo}」及其明细？`, '提示', {
    type: 'warning'
  })
  await stockCheckApi.delete(row.id)
  ElMessage.success('删除成功')
  load()
}

async function init() {
  loading.value = true
  try {
    const [ms, ws] = await Promise.all([materialApi.options(), basicApi.warehouses()])
    materials.value = ms || []
    warehouses.value = ws || []
  } finally {
    loading.value = false
  }
  load()
}

// 通知跳转可能带单据条件（如 /inventory/check?keyword=PD-xxx），预填筛选框并过滤到该单据
useQueryKeyword(filter, load)

onMounted(init)
</script>
