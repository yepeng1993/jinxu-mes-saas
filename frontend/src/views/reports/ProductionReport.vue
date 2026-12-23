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
            placeholder="全部（按工单创建时间）"
            clearable
            style="width: 220px"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="load">查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 列表 -->
    <div v-loading="loading" class="page-list">
      <el-table :data="pageList" stripe border empty-text="暂无数据">
        <el-table-column prop="orderNo" label="工单号" width="160" />
        <el-table-column prop="productName" label="产品" min-width="180" show-overflow-tooltip />
        <el-table-column label="计划数量" width="120" align="right">
          <template #default="{ row }">{{ formatQty(row.planQuantity, '-') }}</template>
        </el-table-column>
        <el-table-column label="完工数量" width="120" align="right">
          <template #default="{ row }">{{ formatQty(row.finishedQty, '-') }}</template>
        </el-table-column>
        <el-table-column label="不良数量" width="120" align="right">
          <template #default="{ row }">{{ formatQty(row.defectQty, '-') }}</template>
        </el-table-column>
        <el-table-column label="完工率" min-width="220">
          <template #default="{ row }">
            <el-progress
              :percentage="ratePercent(row.finishRate)"
              :stroke-width="14"
              :text-inside="true"
              :format="() => rateText(row.finishRate)"
            />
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
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { Search, Refresh } from '@element-plus/icons-vue'
import { reportApi } from '@/api'
import { formatQty } from '@/utils/format'

const filter = reactive({ period: '' })
const list = ref([])
const loading = ref(false)
const page = ref(1)
const pageSize = ref(20)

/** 当前页切片（后端已按期间过滤，这里只做本地分页） */
const pageList = computed(() => {
  const start = (page.value - 1) * pageSize.value
  return list.value.slice(start, start + pageSize.value)
})

/** 完工率（比例）→ 进度条百分比（0~100，封顶 100） */
function ratePercent(rate) {
  const p = Number(rate || 0) * 100
  return Math.min(Math.max(p, 0), 100)
}

/** 完工率（比例）→ 展示文案 */
function rateText(rate) {
  return (Number(rate || 0) * 100).toFixed(2) + '%'
}

async function load() {
  const params = {}
  if (filter.period) params.period = filter.period
  loading.value = true
  try {
    list.value = await reportApi.production(params)
    page.value = 1
  } finally {
    loading.value = false
  }
}

function reset() {
  filter.period = ''
  page.value = 1
  load()
}

onMounted(load)
</script>
