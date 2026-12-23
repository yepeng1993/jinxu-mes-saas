<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="期间">
          <el-date-picker
            v-model="filter.period"
            type="month"
            value-format="YYYY-MM"
            placeholder="选择月份"
            clearable
            style="width: 160px"
          />
        </el-form-item>
        <el-form-item label="关键字">
          <el-input
            v-model="filter.keyword"
            placeholder="期间 / 员工姓名"
            clearable
            style="width: 200px"
          />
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
      <el-table :data="page?.records" stripe border empty-text="暂无数据">
        <el-table-column prop="period" label="期间" width="100" />
        <el-table-column label="员工" min-width="120">
          <template #default="{ row }">{{ row.userName || row.userId }}</template>
        </el-table-column>
        <el-table-column label="工单" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ row.orderNo || '-' }}</template>
        </el-table-column>
        <el-table-column label="工序" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ row.processName || '-' }}</template>
        </el-table-column>
        <el-table-column label="完成数" width="110" align="right">
          <template #default="{ row }">{{ formatQty(row.finishQty, '-') }}</template>
        </el-table-column>
        <el-table-column label="单价" width="110" align="right">
          <template #default="{ row }">{{ fmt(row.unitPrice) }}</template>
        </el-table-column>
        <el-table-column label="金额" width="120" align="right">
          <template #default="{ row }"
            ><b>{{ fmt(row.amount) }}</b></template
          >
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
        <el-table-column label="操作" width="210" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openForm(row)">编辑</el-button>
            <el-button link type="danger" @click="del(row)">删除</el-button>
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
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
      :title="isEdit ? '编辑计件工资' : '新增计件工资'"
      width="560px"
    >
      <el-form ref="formRef" :model="form" label-width="100px" :rules="rules">
        <el-form-item label="期间" prop="period">
          <el-date-picker
            v-model="form.period"
            type="month"
            value-format="YYYY-MM"
            placeholder="选择月份"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="员工ID" prop="userId">
          <el-input v-model="form.userId" placeholder="请输入员工用户ID" />
        </el-form-item>
        <el-form-item label="工单">
          <el-select
            v-model="form.orderId"
            placeholder="可选"
            clearable
            filterable
            style="width: 100%"
          >
            <el-option v-for="o in orderOptions" :key="o.id" :label="o.orderNo" :value="o.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="工序">
          <el-select
            v-model="form.processId"
            placeholder="可选"
            clearable
            filterable
            style="width: 100%"
          >
            <el-option
              v-for="p in processOptions"
              :key="p.id"
              :label="p.processName"
              :value="p.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="完成数量" prop="finishQty">
          <el-input-number v-model="form.finishQty" :precision="2" :min="0" style="width: 100%" />
        </el-form-item>
        <el-form-item label="单价" prop="unitPrice">
          <el-input-number v-model="form.unitPrice" :precision="4" :min="0" style="width: 100%" />
        </el-form-item>
        <el-form-item label="金额">
          <el-tag type="success">{{ previewAmount }}</el-tag>
          <span style="margin-left: 8px; color: #888; font-size: 12px"
            >由后端按数量 × 单价计算</span
          >
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <DocDetailDrawer
      v-model="detailVisible"
      title="计件工资详情"
      :biz-type="FLOW_BIZ_TYPE.WAGE_RECORD"
      :biz-id="detailBizId"
    />
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import { wageRecordApi, productionOrderApi, basicApi } from '@/api'
import DocDetailDrawer from '@/components/DocDetailDrawer.vue'
import { optionalPositive, optionalNumber } from '@/utils/validate'
import { FLOW_BIZ_TYPE } from '@/constants/dict'
import { formatQty } from '@/utils/format'

const filter = reactive({ page: 1, pageSize: 20, period: '', keyword: '' })
const page = ref(null)
const loading = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const formRef = ref()
const saving = ref(false)
const orderOptions = ref([])
const processOptions = ref([])

const detailVisible = ref(false)
const detailBizId = ref(null)

/**
 * 打开详情抽屉（无明细，仅展示操作日志）
 * @param {object} row 当前行
 */
function openDetail(row) {
  detailBizId.value = row.id
  detailVisible.value = true
}

const form = reactive({
  id: null,
  period: '',
  userId: '',
  orderId: null,
  processId: null,
  finishQty: null,
  unitPrice: null,
  remark: ''
})

// 金额预览（仅前端展示，实际金额由后端计算回填）
const previewAmount = computed(() => {
  const qty = Number(form.finishQty)
  const price = Number(form.unitPrice)
  if (!qty || !price) return '0.00'
  return (qty * price).toFixed(2)
})

const rules = {
  period: [{ required: true, message: '请选择期间', trigger: 'change' }],
  userId: [{ required: true, message: '请输入员工ID', trigger: 'blur' }],
  // 完成数量须为正数；单价非负、最多 2 位小数（留空放行）
  finishQty: [{ required: true, message: '请输入完成数量', trigger: 'blur' }, optionalPositive()],
  unitPrice: [
    { required: true, message: '请输入单价', trigger: 'blur' },
    optionalNumber({ min: 0, scale: 2 })
  ]
}

/** 数值格式化：保留两位小数，空值显示 - */
function fmt(v) {
  return v === null || v === undefined || v === '' ? '-' : Number(v).toFixed(2)
}

async function load() {
  const params = { page: filter.page, pageSize: filter.pageSize }
  if (filter.period) params.period = filter.period
  if (filter.keyword) params.keyword = filter.keyword
  loading.value = true
  try {
    page.value = await wageRecordApi.page(params)
  } finally {
    loading.value = false
  }
}

function reset() {
  filter.period = ''
  filter.keyword = ''
  filter.page = 1
  load()
}

async function loadOptions() {
  try {
    orderOptions.value = await productionOrderApi.options()
  } catch {
    orderOptions.value = []
  }
  try {
    processOptions.value = await basicApi.processes()
  } catch {
    processOptions.value = []
  }
}

function openForm(row) {
  if (row) {
    Object.assign(form, {
      id: row.id,
      period: row.period,
      userId: row.userId != null ? String(row.userId) : '',
      orderId: row.orderId,
      processId: row.processId,
      finishQty: row.finishQty != null ? Number(row.finishQty) : null,
      unitPrice: row.unitPrice != null ? Number(row.unitPrice) : null,
      remark: row.remark
    })
    isEdit.value = true
  } else {
    Object.assign(form, {
      id: null,
      period: filter.period || '',
      userId: '',
      orderId: null,
      processId: null,
      finishQty: null,
      unitPrice: null,
      remark: ''
    })
    isEdit.value = false
  }
  dialogVisible.value = true
}

async function save() {
  await formRef.value.validate()
  const payload = {
    id: form.id,
    period: form.period,
    userId: form.userId === '' || form.userId == null ? null : Number(form.userId),
    orderId: form.orderId,
    processId: form.processId,
    finishQty: form.finishQty,
    unitPrice: form.unitPrice,
    remark: form.remark
  }
  saving.value = true
  try {
    await wageRecordApi.save(payload)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function del(row) {
  await ElMessageBox.confirm(
    `确定删除「${row.period} ${row.userName || row.userId}」的计件工资？`,
    '提示',
    {
      type: 'warning'
    }
  )
  await wageRecordApi.delete(row.id)
  ElMessage.success('删除成功')
  load()
}

onMounted(() => {
  loadOptions()
  load()
})
</script>
