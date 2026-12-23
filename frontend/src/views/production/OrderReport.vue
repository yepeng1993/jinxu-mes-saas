<template>
  <div>
    <!-- 筛选栏（只读列表：仅支持按工单筛选） -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="工单">
          <el-select
            v-model="filter.orderId"
            filterable
            clearable
            placeholder="全部工单"
            style="width: 260px"
          >
            <el-option
              v-for="o in orders"
              :key="o.id"
              :label="`${o.orderNo} ${o.productNameSnapshot || ''}`"
              :value="o.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="load">查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 列表（只读） -->
    <div v-loading="loading" class="page-list">
      <el-table :data="page?.records" stripe border>
        <el-table-column label="工单号" min-width="160">
          <template #default="{ row }">{{ orderNo(row.orderId) }}</template>
        </el-table-column>
        <el-table-column label="报工人ID" width="110">
          <template #default="{ row }">{{ row.reporterId ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="合格数" width="100">
          <template #default="{ row }">{{ formatQty(row.finishQty) }}</template>
        </el-table-column>
        <el-table-column label="不良数" width="100">
          <template #default="{ row }">{{ formatQty(row.defectQty) }}</template>
        </el-table-column>
        <el-table-column label="返工数" width="100">
          <template #default="{ row }">{{ formatQty(row.reworkQty) }}</template>
        </el-table-column>
        <el-table-column label="报工时间" width="180">
          <template #default="{ row }">{{ fmtTime(row.reportTime) }}</template>
        </el-table-column>
        <el-table-column label="耗时(分)" width="100">
          <template #default="{ row }">{{ row.durationMin ?? '-' }}</template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" show-overflow-tooltip />
        <el-table-column label="操作" width="80" fixed="right">
          <template #default="{ row }">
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

    <DocDetailDrawer
      v-model="detailVisible"
      title="报工详情"
      :biz-type="FLOW_BIZ_TYPE.ORDER_REPORT"
      :biz-id="detailBizId"
    />
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { Search, Refresh } from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import { orderReportApi, productionOrderApi } from '@/api'
import DocDetailDrawer from '@/components/DocDetailDrawer.vue'
import { FLOW_BIZ_TYPE } from '@/constants/dict'
import { formatQty } from '@/utils/format'

const filter = reactive({ page: 1, pageSize: 20, orderId: null })
const page = ref(null)
const loading = ref(false)
const orders = ref([])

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

const orderMap = computed(() => new Map(orders.value.map(o => [o.id, o.orderNo])))

function orderNo(id) {
  return orderMap.value.get(id) || (id ? `#${id}` : '-')
}
function fmtTime(t) {
  return t ? dayjs(t).format('YYYY-MM-DD HH:mm') : '-'
}

async function load() {
  loading.value = true
  try {
    page.value = await orderReportApi.page(filter)
  } finally {
    loading.value = false
  }
}

function reset() {
  filter.orderId = null
  filter.page = 1
  load()
}

onMounted(async () => {
  orders.value = (await productionOrderApi.options()) || []
  load()
})
</script>
