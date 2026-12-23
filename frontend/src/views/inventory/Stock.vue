<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="关键字">
          <el-input
            v-model="filter.keyword"
            placeholder="物料编码/名称"
            clearable
            style="width: 200px"
          />
        </el-form-item>
        <el-form-item label="仓库">
          <el-select v-model="filter.warehouseId" placeholder="全部" clearable style="width: 160px">
            <el-option v-for="w in warehouses" :key="w.id" :label="w.warehouseName" :value="w.id" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="load">查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 列表 -->
    <div v-loading="loading" class="page-list">
      <el-alert
        type="success"
        :closable="false"
        show-icon
        title="实时库存（t_stock 汇总）：板材数量以「张」为基本单位，吨/张双向可信，成本为移动加权平均"
        style="margin-bottom: 12px"
      />
      <el-table :data="page?.records" stripe border>
        <el-table-column prop="materialCode" label="物料编码" width="130" />
        <el-table-column prop="materialName" label="物料名称" width="180" show-overflow-tooltip />
        <el-table-column prop="spec" label="规格" show-overflow-tooltip />
        <el-table-column label="仓库" prop="warehouseName" width="130" />
        <el-table-column label="数量" width="130" align="right">
          <template #default="{ row }">
            {{ row.quantity != null ? Number(row.quantity).toFixed(2) : '-' }}
            <span v-if="!row.isPlate" style="color: #999; font-size: 12px">{{ row.unit }}</span>
          </template>
        </el-table-column>
        <el-table-column label="吨" width="120" align="right">
          <template #default="{ row }">
            <span v-if="row.isPlate && row.quantityTon != null">{{
              Number(row.quantityTon).toFixed(3)
            }}</span>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="张" width="120" align="right">
          <template #default="{ row }">
            <span v-if="row.isPlate && row.quantitySheet != null">{{
              Number(row.quantitySheet).toFixed(2)
            }}</span>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="移动平均成本" width="150" align="right">
          <template #default="{ row }">
            <span v-if="row.avgUnitCost != null"
              >{{ Number(row.avgUnitCost).toFixed(4) }}
              <span style="color: #999; font-size: 12px"
                >元/{{ row.isPlate ? '张' : row.unit || '单位' }}</span
              ></span
            >
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="批次号" prop="batchNo" width="120" />
        <el-table-column label="最后更新" width="170">
          <template #default="{ row }">{{ fmtTime(row.lastUpdateAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="goFlow(row)">流水</el-button>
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
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { Search, Refresh } from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import { stockApi, basicApi } from '@/api'
import { useQueryKeyword } from '@/utils/route-query'

const router = useRouter()
const filter = reactive({ page: 1, pageSize: 20, keyword: '', warehouseId: null })
const page = ref(null)
const loading = ref(false)
const warehouses = ref([])

function fmtTime(t) {
  return t ? dayjs(t).format('YYYY-MM-DD HH:mm') : '-'
}

function goFlow(row) {
  router.push({
    path: '/inventory/stock-flow',
    query: { materialId: row.materialId, warehouseId: row.warehouseId }
  })
}

async function load() {
  loading.value = true
  try {
    page.value = await stockApi.page(filter)
  } finally {
    loading.value = false
  }
}

function reset() {
  filter.keyword = ''
  filter.warehouseId = null
  filter.page = 1
  load()
}

async function init() {
  warehouses.value = (await basicApi.warehouses()) || []
  load()
}

// 通知跳转可能带物料条件（如 /inventory/stock?keyword=MT-SCREW-6M），预填筛选框并过滤到该物料
useQueryKeyword(filter, load)

onMounted(init)
</script>
