<template>
  <div>
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="工单号/产品">
          <el-input
            v-model="filter.keyword"
            placeholder="MO- / 产品名称"
            clearable
            style="width: 200px"
          />
        </el-form-item>
        <el-form-item label="产品">
          <el-select
            v-model="filter.productId"
            placeholder="全部"
            clearable
            filterable
            style="width: 180px"
          >
            <el-option v-for="p in products" :key="p.id" :label="p.productName" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filter.status" placeholder="全部" clearable style="width: 130px">
            <el-option
              v-for="s in PRODUCTION_STATUS_OPTIONS"
              :key="s.value"
              :label="s.label"
              :value="s.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="load">查询</el-button>
          <el-button :loading="exportLoading" @click="exportExcel">导出 Excel</el-button>
          <el-button type="warning" :loading="recalcLoading" @click="recalcAll"
            >全量重算成本</el-button
          >
        </el-form-item>
      </el-form>
    </div>

    <!-- 毛利汇总卡片 -->
    <el-row :gutter="16" class="stat-row">
      <el-col :span="6">
        <div class="stat-card">
          <div class="stat-label">总收入 (元)</div>
          <div class="stat-value">{{ summary.totalRevenue.toFixed(2) }}</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card">
          <div class="stat-label">总成本 (元)</div>
          <div class="stat-value">{{ summary.totalCost.toFixed(2) }}</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card">
          <div class="stat-label">总毛利 (元)</div>
          <div class="stat-value" :class="summary.totalProfit >= 0 ? 'is-gain' : 'is-loss'">
            {{ summary.totalProfit.toFixed(2) }}
          </div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card">
          <div class="stat-label">平均毛利率</div>
          <div class="stat-value">{{ (summary.avgRate * 100).toFixed(1) }}%</div>
        </div>
      </el-col>
    </el-row>

    <div v-loading="loading" class="page-list">
      <el-table :data="pageList" stripe border empty-text="暂无数据">
        <el-table-column label="工单号" width="160">
          <template #default="{ row }">
            <el-link type="primary">{{ row.orderNo }}</el-link>
          </template>
        </el-table-column>
        <el-table-column label="产品" prop="productName" width="160" show-overflow-tooltip />
        <el-table-column label="收入" width="120" align="right">
          <template #default="{ row }">{{ fmt(row.revenue) }}</template>
        </el-table-column>
        <el-table-column label="材料成本" width="110" align="right">
          <template #default="{ row }">{{ fmt(row.materialCost) }}</template>
        </el-table-column>
        <el-table-column label="外协加工费" width="120" align="right">
          <template #default="{ row }">{{ fmt(row.outsourceCost) }}</template>
        </el-table-column>
        <el-table-column label="直接人工" width="110" align="right">
          <template #default="{ row }">{{ fmt(row.laborCost) }}</template>
        </el-table-column>
        <el-table-column label="制造费用" width="110" align="right">
          <template #default="{ row }">{{ fmt(row.mfgOverhead) }}</template>
        </el-table-column>
        <el-table-column label="总成本" width="120" align="right">
          <template #default="{ row }"
            ><b>{{ fmt(row.totalCost) }}</b></template
          >
        </el-table-column>
        <el-table-column label="毛利" width="120" align="right">
          <template #default="{ row }">
            <b :style="{ color: (row.grossProfit || 0) >= 0 ? 'var(--app-green)' : 'var(--app-red)' }">
              {{ fmt(row.grossProfit) }}
            </b>
          </template>
        </el-table-column>
        <el-table-column label="毛利率" width="110" align="right">
          <template #default="{ row }">
            <span :style="{ color: (row.grossProfitRate || 0) >= 0.2 ? 'var(--app-green)' : 'var(--app-red)' }">
              {{ ((row.grossProfitRate || 0) * 100).toFixed(1) }}%
            </span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDrill(row)">下钻</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        style="margin-top: 16px; justify-content: flex-end; display: flex"
        :current-page="page"
        :page-size="pageSize"
        :total="list.length"
        layout="total, prev, pager, next"
        @current-change="p => (page = p)"
      />
    </div>

    <!-- 毛利下钻抽屉 -->
    <el-drawer v-model="drawerVisible" :title="drawerTitle" size="72%">
      <div v-if="detail">
        <el-descriptions :column="4" border size="small" style="margin-bottom: 16px">
          <el-descriptions-item label="收入">
            <b>{{ fmt(detail.revenue) }}</b>
          </el-descriptions-item>
          <el-descriptions-item label="总成本">
            <b>{{ fmt(detail.totalCost) }}</b>
          </el-descriptions-item>
          <el-descriptions-item label="毛利">
            <b :style="{ color: (detail.grossProfit || 0) >= 0 ? 'var(--app-green)' : 'var(--app-red)' }">{{
              fmt(detail.grossProfit)
            }}</b>
          </el-descriptions-item>
          <el-descriptions-item label="毛利率"
            >{{ ((detail.grossProfitRate || 0) * 100).toFixed(1) }}%</el-descriptions-item
          >
        </el-descriptions>

        <div class="drill-section">
          <div class="drill-title">① 直接材料明细（{{ detail.materialList?.length || 0 }} 条）</div>
          <el-table
            :data="detail.materialList || []"
            stripe
            border
            size="small"
            empty-text="暂无数据"
          >
            <el-table-column prop="source" label="来源单据" width="160" />
            <el-table-column prop="name" label="材料" show-overflow-tooltip />
            <el-table-column prop="spec" label="规格" show-overflow-tooltip />
            <el-table-column prop="quantity" label="数量" width="110" align="right">
              <template #default="{ row }">{{ row.quantity ?? '-' }}</template>
            </el-table-column>
            <el-table-column prop="unit" label="单位" width="80" />
            <el-table-column label="金额" width="120" align="right">
              <template #default="{ row }">{{ fmt(row.amount) }}</template>
            </el-table-column>
          </el-table>
        </div>

        <div class="drill-section">
          <div class="drill-title">
            ② 外协加工费分摊明细（{{ detail.outsourceList?.length || 0 }} 条）
          </div>
          <el-table
            :data="detail.outsourceList || []"
            stripe
            border
            size="small"
            empty-text="暂无数据"
          >
            <el-table-column prop="feeNo" label="费用单号" width="180" />
            <el-table-column prop="supplierName" label="供应商" show-overflow-tooltip />
            <el-table-column label="分摊比例" width="130" align="right">
              <template #default="{ row }">{{ ((row.ratio || 0) * 100).toFixed(2) }}%</template>
            </el-table-column>
            <el-table-column label="分摊金额" width="130" align="right">
              <template #default="{ row }">{{ fmt(row.amount) }}</template>
            </el-table-column>
          </el-table>
        </div>

        <div class="drill-section">
          <div class="drill-title">
            ③ 直接人工（报工）明细（{{ detail.laborList?.length || 0 }} 条）
          </div>
          <el-table :data="detail.laborList || []" stripe border size="small" empty-text="暂无数据">
            <el-table-column prop="reportTime" label="报工时间" width="180" />
            <el-table-column prop="processName" label="工序" show-overflow-tooltip />
            <el-table-column label="完工数量" width="110" align="right">
              <template #default="{ row }">{{ formatQty(row.finishQty) }}</template>
            </el-table-column>
            <el-table-column label="工序单价" width="110" align="right">
              <template #default="{ row }">{{ fmt(row.unitPrice) }}</template>
            </el-table-column>
            <el-table-column label="金额" width="120" align="right">
              <template #default="{ row }">{{ fmt(row.amount) }}</template>
            </el-table-column>
          </el-table>
        </div>

        <div class="drill-section">
          <div class="drill-title">
            ④ 制造费用分摊明细（{{ detail.overheadList?.length || 0 }} 条）
          </div>
          <el-table
            :data="detail.overheadList || []"
            stripe
            border
            size="small"
            empty-text="暂无数据"
          >
            <el-table-column prop="period" label="期间" width="120" />
            <el-table-column prop="category" label="费用类别" width="150" />
            <el-table-column prop="basisValue" label="分摊基准值" width="140" align="right" />
            <el-table-column label="分摊比例" width="120" align="right">
              <template #default="{ row }">{{ ((row.ratio || 0) * 100).toFixed(2) }}%</template>
            </el-table-column>
            <el-table-column label="分摊金额" width="130" align="right">
              <template #default="{ row }">{{ fmt(row.amount) }}</template>
            </el-table-column>
          </el-table>
        </div>
      </div>
      <el-empty v-else description="暂无数据" />
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import dayjs from 'dayjs'
import { orderCostApi, basicApi } from '@/api'
import { PRODUCTION_STATUS_OPTIONS } from '@/constants/dict'
import { formatQty } from '@/utils/format'

const filter = reactive({ keyword: '', productId: null, status: null })
const list = ref([])
const products = ref([])
const loading = ref(false)
const recalcLoading = ref(false)
const exportLoading = ref(false)
const page = ref(1)
const pageSize = ref(20)

/** 当前页切片（汇总仍基于过滤后的完整 list，不受分页影响） */
const pageList = computed(() => {
  const start = (page.value - 1) * pageSize.value
  return list.value.slice(start, start + pageSize.value)
})

const drawerVisible = ref(false)
const detail = ref(null)
const drawerTitle = computed(() =>
  detail.value?.orderNo ? `工单 ${detail.value.orderNo} 毛利下钻` : '毛利下钻'
)

const summary = computed(() => {
  const s = { totalRevenue: 0, totalCost: 0, totalProfit: 0, avgRate: 0 }
  let count = 0
  for (const r of list.value) {
    s.totalRevenue += Number(r.revenue) || 0
    s.totalCost += Number(r.totalCost) || 0
    s.totalProfit += Number(r.grossProfit) || 0
    if ((Number(r.revenue) || 0) > 0) {
      s.avgRate += Number(r.grossProfitRate) || 0
      count++
    }
  }
  s.avgRate = count > 0 ? s.avgRate / count : 0
  return s
})

function fmt(v) {
  return v === null || v === undefined || v === '' ? '-' : Number(v).toFixed(2)
}

/** 当前筛选条件 → 查询参数（报表查询与导出共用，保证两边口径一致） */
function buildParams() {
  const params = {}
  if (filter.keyword) params.keyword = filter.keyword
  if (filter.productId !== null && filter.productId !== '') params.productId = filter.productId
  if (filter.status !== null && filter.status !== '') params.status = filter.status
  return params
}

async function load() {
  loading.value = true
  try {
    list.value = await orderCostApi.grossProfit(buildParams())
    page.value = 1
  } finally {
    loading.value = false
  }
}

/** 导出当前筛选条件下的毛利报表（二进制流，前端生成带日期的文件名） */
async function exportExcel() {
  exportLoading.value = true
  try {
    const blob = await orderCostApi.exportGrossProfit(buildParams())
    // 后端业务异常统一包成 HTTP 200 + JSON，此时拿到的是 JSON 类型的 blob，需解析后提示
    if (blob.type && blob.type.includes('application/json')) {
      const body = JSON.parse(await blob.text())
      ElMessage.error(body.msg || '导出失败')
      return
    }
    const url = window.URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `工单毛利报表_${dayjs().format('YYYYMMDD_HHmmss')}.xlsx`
    document.body.appendChild(a)
    a.click()
    document.body.removeChild(a)
    window.URL.revokeObjectURL(url)
    ElMessage.success('导出成功')
  } catch {
    ElMessage.error('导出失败')
  } finally {
    exportLoading.value = false
  }
}

async function loadProducts() {
  try {
    products.value = await basicApi.products()
  } catch {
    products.value = []
  }
}

async function openDrill(row) {
  detail.value = null
  drawerVisible.value = true
  try {
    detail.value = await orderCostApi.breakdown(row.orderId)
  } catch {
    // request 拦截器已统一提示
  }
}

async function recalcAll() {
  recalcLoading.value = true
  try {
    const res = await orderCostApi.recalcAll()
    ElMessage.success(`已重算 ${res.recalced} 张工单成本`)
    await load()
  } finally {
    recalcLoading.value = false
  }
}

onMounted(() => {
  loadProducts()
  load()
})
</script>

<style scoped>
.stat-row {
  margin-bottom: 16px;
}
.stat-value.is-gain {
  color: var(--app-green);
}
.stat-value.is-loss {
  color: var(--app-red);
}
.drill-section {
  margin-bottom: 20px;
}
.drill-title {
  font-weight: 600;
  margin-bottom: 8px;
  color: var(--app-text);
}
</style>
