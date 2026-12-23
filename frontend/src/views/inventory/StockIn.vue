<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="关键字">
          <el-input
            v-model="filter.keyword"
            placeholder="单号/关联单号"
            clearable
            style="width: 200px"
          />
        </el-form-item>
        <el-form-item label="入库类型">
          <el-select v-model="filter.docType" placeholder="全部" clearable style="width: 150px">
            <el-option
              v-for="t in STOCK_IN_DOC_TYPE_OPTIONS"
              :key="t.value"
              :label="t.label"
              :value="t.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="load">查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
          <el-button type="success" :icon="Plus" @click="openForm()">新建入库</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 列表 -->
    <div v-loading="loading" class="page-list">
      <el-table :data="page?.records" stripe border>
        <el-table-column prop="docNo" label="入库单号" width="180" />
        <el-table-column label="类型" width="120">
          <template #default="{ row }">
            <el-tag>{{ stockInDocTypeText(row.docType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="入库仓库" width="140">
          <template #default="{ row }">{{ warehouseName(row.warehouseId) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="docStatusTag(row.status)">
              {{ docStatusText(row.status, DOC_EFFECTIVE_TEXT.STOCK_IN) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="180">
          <template #default="{ row }">{{ fmtTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column prop="refOrderNo" label="关联单号" show-overflow-tooltip />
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

    <!-- 新建入库 -->
    <el-dialog v-model="dialogVisible" title="新建入库单" width="880px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item label="单据类型" prop="docType" required>
              <el-select v-model="form.docType" style="width: 100%">
                <el-option
                  v-for="t in STOCK_IN_CREATE_DOC_TYPE_OPTIONS"
                  :key="t.value"
                  :label="t.label"
                  :value="t.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col v-if="form.docType === STOCK_IN_DOC_TYPE.RETURN" :span="8">
            <el-form-item label="原领料单号">
              <el-input v-model="form.refOrderNo" placeholder="如 CK202611100001" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item label="入库仓库" prop="warehouseId" required>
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
            <el-form-item label="入库日期">
              <el-date-picker
                v-model="form.inDate"
                type="date"
                value-format="YYYY-MM-DD"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="备注">
              <el-input v-model="form.remark" placeholder="可空" />
            </el-form-item>
          </el-col>
        </el-row>

      <el-divider content-position="left"
        >板材明细（录「吨」自动带出「张」，可反向联动）</el-divider
      >

      <el-table :data="form.items" border size="small">
        <el-table-column label="板材物料" min-width="220">
          <template #default="{ row }">
            <el-select
              v-model="row.materialId"
              filterable
              placeholder="选择板材"
              style="width: 100%"
              @change="onMaterialChange(row)"
            >
              <el-option
                v-for="m in plateMaterials"
                :key="m.id"
                :label="`${m.materialCode} ${m.materialName}`"
                :value="m.id"
              />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="吨" width="140">
          <template #default="{ row }">
            <el-input-number
              v-model="row.tons"
              :precision="4"
              :min="0"
              :controls="false"
              style="width: 100%"
              @change="onTonsChange(row)"
            />
          </template>
        </el-table-column>
        <el-table-column label="张" width="130">
          <template #default="{ row }">
            <el-input-number
              v-model="row.sheets"
              :precision="2"
              :min="0"
              :controls="false"
              style="width: 100%"
              @change="onSheetsChange(row)"
            />
          </template>
        </el-table-column>
        <el-table-column label="单价(元/张)" width="130">
          <template #default="{ row, $index }">
            <el-form-item
              :prop="`items.${$index}.unitCost`"
              :rules="unitCostRule"
              style="margin-bottom: 0"
            >
              <el-input-number
                v-model="row.unitCost"
                :precision="4"
                :min="0"
                :controls="false"
                style="width: 100%"
              />
            </el-form-item>
          </template>
        </el-table-column>
        <el-table-column label="批次号" width="130">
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
        <el-button type="primary" :loading="saving" @click="save">提交入库</el-button>
      </template>
    </el-dialog>

    <!-- 入库单详情：明细 + 操作日志 -->
    <DocDetailDrawer
      v-model="detailVisible"
      title="入库单详情"
      :fields="detailFields"
      :columns="detailColumns"
      :rows="detailRows"
      :biz-type="FLOW_BIZ_TYPE.STOCK_IN"
      :biz-id="detailBizId"
    />
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import { stockInApi, materialApi, basicApi } from '@/api'
import DocDetailDrawer from '@/components/DocDetailDrawer.vue'
import { optionalCode, optionalNonNegative } from '@/utils/validate'
import {
  DOC_EFFECTIVE_TEXT,
  DOC_STATUS,
  FLOW_BIZ_TYPE,
  STOCK_IN_CREATE_DOC_TYPE_OPTIONS,
  STOCK_IN_DOC_TYPE,
  STOCK_IN_DOC_TYPE_OPTIONS,
  docStatusTag,
  docStatusText,
  stockInDocTypeText
} from '@/constants/dict'

const filter = reactive({ page: 1, pageSize: 20, docType: '', keyword: '' })
const page = ref(null)
const loading = ref(false)
const warehouses = ref([])
const plateMaterials = ref([])

const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref()
const detailVisible = ref(false)
const detailBizId = ref(null)
const detailFields = ref([])
const detailColumns = ref([])
const detailRows = ref([])

const form = reactive({
  docType: 'PURCHASE',
  refOrderNo: '',
  warehouseId: null,
  inDate: dayjs().format('YYYY-MM-DD'),
  remark: '',
  items: []
})

// 主表必填校验（明细行单号/单价见 batchNoRule、unitCostRule）
const rules = {
  docType: [{ required: true, message: '请选择单据类型', trigger: 'change' }],
  warehouseId: [{ required: true, message: '请选择入库仓库', trigger: 'change' }]
}
// 批次号（可选）：不含空格与中文
const batchNoRule = [optionalCode('批次号不能包含空格或中文')]
// 单价（可选）：不能小于 0
const unitCostRule = [optionalNonNegative('单价不能小于 0')]

function warehouseName(id) {
  return warehouses.value.find(w => w.id === id)?.warehouseName || (id ? `#${id}` : '-')
}
function fmtTime(t) {
  return t ? dayjs(t).format('YYYY-MM-DD HH:mm') : '-'
}

async function load() {
  loading.value = true
  try {
    page.value = await stockInApi.page(filter)
  } finally {
    loading.value = false
  }
}

function reset() {
  filter.keyword = ''
  filter.docType = ''
  filter.page = 1
  load()
}

function newItem() {
  return {
    materialId: null,
    tons: null,
    sheets: null,
    unitCost: null,
    batchNo: '',
    tonToSheet: null
  }
}

function addItem() {
  form.items.push(newItem())
}

function openForm() {
  Object.assign(form, {
    docType: STOCK_IN_DOC_TYPE.PURCHASE,
    refOrderNo: '',
    warehouseId: null,
    inDate: dayjs().format('YYYY-MM-DD'),
    remark: '',
    items: [newItem()]
  })
  dialogVisible.value = true
}

function onMaterialChange(row) {
  const m = plateMaterials.value.find(x => x.id === row.materialId)
  row.tonToSheet = m?.tonToSheet != null ? Number(m.tonToSheet) : null
  if (!row.tonToSheet) return
  if (row.tons != null) onTonsChange(row)
  else if (row.sheets != null) onSheetsChange(row)
}

function onTonsChange(row) {
  if (!row.tonToSheet || row.tons == null) return
  row.sheets = Number((Number(row.tons) * row.tonToSheet).toFixed(2))
}

function onSheetsChange(row) {
  if (!row.tonToSheet || row.sheets == null) return
  row.tons = Number((Number(row.sheets) / row.tonToSheet).toFixed(4))
}

async function save() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  const items = form.items
    .filter(i => i.materialId)
    .map(i => ({
      materialId: i.materialId,
      quantitySheet: i.sheets,
      quantityTon: i.tons,
      quantity: i.sheets,
      unitCost: i.unitCost,
      batchNo: i.batchNo || null
    }))
  if (!items.length) return ElMessage.warning('请至少添加一行明细')
  saving.value = true
  try {
    await stockInApi.create({
      warehouseId: form.warehouseId,
      docType: form.docType,
      refOrderNo: form.docType === STOCK_IN_DOC_TYPE.RETURN ? form.refOrderNo || null : null,
      inDate: form.inDate,
      remark: form.remark || null,
      items
    })
    ElMessage.success('入库成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function openDetail(row) {
  const d = await stockInApi.get(row.id)
  detailBizId.value = row.id
  detailFields.value = [
    { label: '单号', value: d.docNo },
    { label: '类型', value: stockInDocTypeText(d.docType) },
    { label: '仓库', value: warehouseName(d.warehouseId) }
  ]
  detailColumns.value = [
    { prop: 'materialId', label: '物料ID', width: 90 },
    { prop: 'quantityTon', label: '吨', width: 120 },
    { prop: 'quantitySheet', label: '张', width: 120 },
    { prop: 'unitCost', label: '单价(元/张)', width: 130 },
    { prop: 'batchNo', label: '批次号' }
  ]
  detailRows.value = (d.items || []).map(it => ({
    materialId: it.materialId,
    quantityTon: it.quantityTon ?? '-',
    quantitySheet: it.quantitySheet ?? '-',
    unitCost: it.unitCost ?? '-',
    batchNo: it.batchNo ?? '-'
  }))
  detailVisible.value = true
}

async function cancel(row) {
  await ElMessageBox.confirm(`确定作废入库单「${row.docNo}」？将反向扣减库存`, '提示', {
    type: 'warning'
  })
  await stockInApi.cancel(row.id)
  ElMessage.success('已作废')
  load()
}

async function init() {
  loading.value = true
  try {
    const [ws, ms] = await Promise.all([
      basicApi.warehouses(),
      materialApi.options({ isPlate: true })
    ])
    warehouses.value = ws || []
    plateMaterials.value = ms || []
  } finally {
    loading.value = false
  }
  load()
}

onMounted(init)
</script>
