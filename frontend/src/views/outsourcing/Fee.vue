<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="费用单号">
          <el-input
            v-model="filter.keyword"
            placeholder="费用单号/供应商"
            clearable
            style="width: 200px"
          />
        </el-form-item>
        <el-form-item label="供应商">
          <el-select
            v-model="filter.supplierId"
            placeholder="全部"
            clearable
            filterable
            style="width: 180px"
          >
            <el-option v-for="s in suppliers" :key="s.id" :label="s.supplierName" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="工序">
          <el-select
            v-model="filter.processId"
            placeholder="全部"
            clearable
            filterable
            style="width: 160px"
          >
            <el-option v-for="p in processes" :key="p.id" :label="p.processName" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="费用日期">
          <el-date-picker
            v-model="filter.dateRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            style="width: 260px"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="page = 1">查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
          <el-button type="success" :icon="Plus" @click="openCreate">新建费用单</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 列表 -->
    <div v-loading="loading" class="page-list">
      <el-table :data="pageList" stripe border empty-text="暂无数据">
        <el-table-column prop="feeNo" label="费用单号" width="180" />
        <el-table-column prop="supplierName" label="供应商" min-width="160" show-overflow-tooltip />
        <el-table-column prop="processName" label="工序" width="120" />
        <el-table-column prop="feeDate" label="费用日期" width="120" />
        <el-table-column prop="totalAmount" label="总金额" width="120" />
        <el-table-column label="分摊方式" width="140">
          <template #default="{ row }">{{ settleMethodText(row.settleMethod) }}</template>
        </el-table-column>
        <el-table-column label="已分摊" width="90">
          <template #default="{ row }">
            <el-tag :type="row.isAllocated ? 'success' : 'info'">{{
              row.isAllocated ? '是' : '否'
            }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        style="margin-top: 16px; justify-content: flex-end; display: flex"
        :current-page="page"
        :page-size="pageSize"
        :total="filteredList.length"
        layout="total, prev, pager, next"
        @current-change="p => (page = p)"
      />
    </div>

    <!-- 费用单详情：明细 + 操作日志 -->
    <DocDetailDrawer
      v-model="detailVisible"
      title="费用单详情"
      :fields="detailFields"
      :columns="detailColumns"
      :rows="detailRows"
      :biz-type="FLOW_BIZ_TYPE.OUTSOURCING_FEE"
      :biz-id="detailBizId"
    />

    <!-- 新建费用单 -->
    <el-dialog v-model="createVisible" title="新建外协费用单" width="620px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="供应商" prop="supplierId">
          <el-select
            v-model="form.supplierId"
            placeholder="选择供应商"
            filterable
            style="width: 100%"
          >
            <el-option v-for="s in suppliers" :key="s.id" :label="s.supplierName" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="工序">
          <el-select
            v-model="form.processId"
            placeholder="选择工序"
            clearable
            filterable
            style="width: 100%"
          >
            <el-option v-for="p in processes" :key="p.id" :label="p.processName" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="费用日期">
          <el-date-picker
            v-model="form.feeDate"
            type="date"
            value-format="YYYY-MM-DD"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="总金额" prop="totalAmount">
          <el-input-number v-model="form.totalAmount" :min="0" :precision="2" style="width: 100%" />
        </el-form-item>
        <el-form-item label="分摊方式">
          <el-radio-group v-model="form.settleMethod">
            <el-radio v-for="m in SETTLE_METHOD_OPTIONS" :key="m.value" :label="m.value">{{
              m.label
            }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="分摊工单">
          <el-select
            v-model="form.orderIds"
            multiple
            placeholder="选择工单"
            filterable
            style="width: 100%"
          >
            <el-option v-for="o in orders" :key="o.id" :label="o.orderNo" :value="o.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">提交并分摊</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import { outsourcingFeeApi, basicApi, productionOrderApi } from '@/api'
import { useQueryKeyword } from '@/utils/route-query'
import DocDetailDrawer from '@/components/DocDetailDrawer.vue'
import { optionalNumber } from '@/utils/validate'
import {
  SETTLE_METHOD,
  SETTLE_METHOD_OPTIONS,
  FLOW_BIZ_TYPE,
  settleMethodText
} from '@/constants/dict'

const filter = reactive({ keyword: '', supplierId: null, processId: null, dateRange: [] })
const allList = ref([])
const page = ref(1)
const pageSize = ref(20)
const loading = ref(false)
const saving = ref(false)

const suppliers = ref([])
const processes = ref([])
const orders = ref([])

const createVisible = ref(false)
const formRef = ref()
const form = reactive({
  supplierId: null,
  processId: null,
  feeDate: null,
  totalAmount: null,
  settleMethod: SETTLE_METHOD.BY_ORDER,
  orderIds: [],
  remark: ''
})

const rules = {
  supplierId: [{ required: true, message: '请选择供应商', trigger: 'change' }],
  totalAmount: [
    { required: true, message: '请输入总金额', trigger: 'blur' },
    optionalNumber({ min: 0, scale: 2, message: '总金额应不小于 0，最多 2 位小数' })
  ]
}

const detailVisible = ref(false)
const detailBizId = ref(null)
const detailFields = ref([])
const detailColumns = ref([])
const detailRows = ref([])

/** 已加载数据本地过滤：单号/供应商关键字 + 供应商 + 工序 + 费用日期区间 */
const filteredList = computed(() => {
  const kw = filter.keyword.trim().toLowerCase()
  const [start, end] = filter.dateRange ?? []
  return allList.value.filter(r => {
    if (kw) {
      const no = String(r.feeNo ?? '').toLowerCase()
      const sup = String(r.supplierName ?? '').toLowerCase()
      if (!no.includes(kw) && !sup.includes(kw)) return false
    }
    if (filter.supplierId != null && r.supplierId !== filter.supplierId) return false
    if (filter.processId != null && r.processId !== filter.processId) return false
    if (start && r.feeDate && r.feeDate < start) return false
    if (end && r.feeDate && r.feeDate > end) return false
    return true
  })
})

/** 当前页切片 */
const pageList = computed(() => {
  const s = (page.value - 1) * pageSize.value
  return filteredList.value.slice(s, s + pageSize.value)
})

watch(filter, () => {
  page.value = 1
})

/** 打开费用单详情：头字段 + 分摊明细 + 操作日志 */
async function openDetail(row) {
  detailBizId.value = row.id
  detailFields.value = [
    { label: '费用单号', value: row.feeNo },
    { label: '供应商', value: row.supplierName },
    { label: '工序', value: row.processName },
    { label: '费用日期', value: row.feeDate },
    { label: '总金额', value: row.totalAmount },
    { label: '分摊方式', value: settleMethodText(row.settleMethod) }
  ]
  detailColumns.value = [
    { prop: 'orderNo', label: '工单号', 'min-width': 160 },
    { prop: 'ratio', label: '比例', width: 140 },
    { prop: 'amount', label: '金额', width: 140 }
  ]
  const list = await outsourcingFeeApi.allocations(row.id)
  detailRows.value = (list || []).map(a => ({
    orderNo: a.orderNo || '#' + a.orderId,
    ratio: (Number(a.ratio) * 100).toFixed(2) + '%',
    amount: a.amount
  }))
  detailVisible.value = true
}

/** 后端单页上限 200，按此分片循环拉取全量后再交前端过滤 + 分页 */
const FETCH_SIZE = 200

async function load() {
  loading.value = true
  try {
    const first = await outsourcingFeeApi.page({ page: 1, pageSize: FETCH_SIZE })
    const total = first?.total ?? 0
    let records = first?.records ?? []
    const pages = Math.ceil(total / FETCH_SIZE)
    for (let p = 2; p <= pages; p++) {
      const res = await outsourcingFeeApi.page({ page: p, pageSize: FETCH_SIZE })
      records = records.concat(res?.records ?? [])
    }
    allList.value = records
  } finally {
    loading.value = false
  }
}

function reset() {
  filter.keyword = ''
  filter.supplierId = null
  filter.processId = null
  filter.dateRange = []
  page.value = 1
  load()
}

async function openCreate() {
  Object.assign(form, {
    supplierId: null,
    processId: null,
    feeDate: null,
    totalAmount: null,
    settleMethod: SETTLE_METHOD.BY_ORDER,
    orderIds: [],
    remark: ''
  })
  createVisible.value = true
  if (!suppliers.value.length) suppliers.value = await basicApi.suppliers()
  if (!processes.value.length) processes.value = await basicApi.processes()
  const res = await productionOrderApi.options()
  orders.value = res || []
}

async function submit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  if (!form.orderIds.length) {
    ElMessage.warning('请选择至少一个分摊工单')
    return
  }
  saving.value = true
  try {
    const fee = await outsourcingFeeApi.create({ ...form })
    ElMessage.success('费用单已创建并分摊')
    createVisible.value = false
    load()
    detailBizId.value = fee.id
    detailTab.value = 'detail'
    allocations.value = await outsourcingFeeApi.allocations(fee.id)
    allocVisible.value = true
  } finally {
    saving.value = false
  }
}

// 通知跳转可能带费用单条件（如 /outsourcing/fee?keyword=WF-xxx），预填筛选框并过滤到该单据
useQueryKeyword(filter, load)

onMounted(() => {
  load()
  basicApi.suppliers().then(list => (suppliers.value = list || []))
  basicApi.processes().then(list => (processes.value = list || []))
})
</script>
