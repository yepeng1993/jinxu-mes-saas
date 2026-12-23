<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="物料">
          <el-select
            v-model="filter.materialId"
            placeholder="全部"
            clearable
            filterable
            style="width: 220px"
          >
            <el-option
              v-for="m in materials"
              :key="m.id"
              :label="`${m.materialCode} ${m.materialName}`"
              :value="m.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="仓库">
          <el-select v-model="filter.warehouseId" placeholder="全部" clearable style="width: 160px">
            <el-option v-for="w in warehouses" :key="w.id" :label="w.warehouseName" :value="w.id" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="load">查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
          <el-button type="warning" :icon="CircleCheck" @click="reconcile">对平校验</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 列表 -->
    <div v-loading="loading" class="page-list">
      <el-alert
        v-if="checkResult"
        :type="checkResult.balanced ? 'success' : 'error'"
        :closable="true"
        show-icon
        style="margin-bottom: 12px"
        :title="`对平结果：库存合计 stockQty=${checkResult.stockQty}，流水合计 flowSum=${checkResult.flowSum}，差异 diff=${checkResult.diff} → ${checkResult.balanced ? '已对平 ✓' : '未对平 ✗'}`"
        @close="checkResult = null"
      />
      <el-table :data="page?.records" stripe border>
        <el-table-column label="时间" width="170">
          <template #default="{ row }">{{ fmtTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column prop="materialId" label="物料ID" width="90" />
        <el-table-column label="仓库" width="120">
          <template #default="{ row }">{{ warehouseName(row.warehouseId) }}</template>
        </el-table-column>
        <el-table-column prop="bizType" label="业务类型" width="120" />
        <el-table-column prop="bizNo" label="单据号" width="180" />
        <el-table-column label="数量" width="120" align="right">
          <template #default="{ row }">
            <span :style="{ color: Number(row.quantity) >= 0 ? 'var(--app-green)' : 'var(--app-red)' }">
              {{ Number(row.quantity) >= 0 ? '+' : '' }}{{ Number(row.quantity).toFixed(2) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="吨" width="110" align="right">
          <template #default="{ row }">{{
            row.quantityTon != null ? Number(row.quantityTon).toFixed(4) : '-'
          }}</template>
        </el-table-column>
        <el-table-column label="张" width="110" align="right">
          <template #default="{ row }">{{
            row.quantitySheet != null ? Number(row.quantitySheet).toFixed(2) : '-'
          }}</template>
        </el-table-column>
        <el-table-column label="结存" width="110" align="right">
          <template #default="{ row }">{{
            row.afterQty != null ? Number(row.afterQty).toFixed(2) : '-'
          }}</template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" show-overflow-tooltip />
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
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Search, Refresh, CircleCheck } from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import { stockFlowApi, materialApi, basicApi } from '@/api'

const route = useRoute()
const filter = reactive({ page: 1, pageSize: 20, materialId: null, warehouseId: null })
const page = ref(null)
const loading = ref(false)
const materials = ref([])
const warehouses = ref([])
const checkResult = ref(null)

function warehouseName(id) {
  return warehouses.value.find(w => w.id === id)?.warehouseName || (id ? `#${id}` : '-')
}
function fmtTime(t) {
  return t ? dayjs(t).format('YYYY-MM-DD HH:mm') : '-'
}

async function load() {
  loading.value = true
  try {
    page.value = await stockFlowApi.page(filter)
  } finally {
    loading.value = false
  }
}

function reset() {
  filter.materialId = null
  filter.warehouseId = null
  filter.page = 1
  load()
}

async function reconcile() {
  const r = await stockFlowApi.reconcile({
    materialId: filter.materialId,
    warehouseId: filter.warehouseId
  })
  checkResult.value = r
  ElMessage[r.balanced ? 'success' : 'error'](
    `stockQty=${r.stockQty}，flowSum=${r.flowSum}，diff=${r.diff} → ${r.balanced ? '已对平' : '未对平'}`
  )
}

async function init() {
  if (route.query.materialId) filter.materialId = Number(route.query.materialId)
  if (route.query.warehouseId) filter.warehouseId = Number(route.query.warehouseId)
  loading.value = true
  try {
    const [ws, ms] = await Promise.all([basicApi.warehouses(), materialApi.options()])
    warehouses.value = ws || []
    materials.value = ms || []
  } finally {
    loading.value = false
  }
  load()
}

onMounted(init)
</script>
