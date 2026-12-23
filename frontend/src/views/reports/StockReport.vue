<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="物料">
          <el-input
            v-model="filter.keyword"
            placeholder="物料编码/名称"
            clearable
            style="width: 200px"
          />
        </el-form-item>
        <el-form-item label="仓库">
          <el-select v-model="filter.warehouse" placeholder="全部" clearable style="width: 180px">
            <el-option v-for="w in warehouses" :key="w" :label="w" :value="w" />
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
      <el-table :data="pageList" stripe border empty-text="暂无数据">
        <el-table-column prop="materialCode" label="物料编码" width="160" />
        <el-table-column
          prop="materialName"
          label="物料名称"
          min-width="180"
          show-overflow-tooltip
        />
        <el-table-column prop="warehouseName" label="仓库" min-width="140" show-overflow-tooltip />
        <el-table-column label="结存数量" width="140" align="right">
          <template #default="{ row }">{{ row.quantity ?? '-' }}</template>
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
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted } from 'vue'
import { Search, Refresh } from '@element-plus/icons-vue'
import { reportApi } from '@/api'

const filter = reactive({ keyword: '', warehouse: '' })
const rawList = ref([])
const loading = ref(false)
const page = ref(1)
const pageSize = ref(20)

/** 已加载数据中的仓库去重选项 */
const warehouses = computed(() => [
  ...new Set(rawList.value.map(r => r.warehouseName).filter(Boolean))
])

/** 前端本地过滤：物料关键字（编码或名称模糊）+ 仓库精确 */
const filteredList = computed(() => {
  const kw = filter.keyword.trim().toLowerCase()
  return rawList.value.filter(r => {
    if (kw) {
      const code = String(r.materialCode ?? '').toLowerCase()
      const name = String(r.materialName ?? '').toLowerCase()
      if (!code.includes(kw) && !name.includes(kw)) return false
    }
    if (filter.warehouse && r.warehouseName !== filter.warehouse) return false
    return true
  })
})

/** 当前页切片 */
const pageList = computed(() => {
  const start = (page.value - 1) * pageSize.value
  return filteredList.value.slice(start, start + pageSize.value)
})

async function load() {
  loading.value = true
  try {
    rawList.value = await reportApi.stock()
    page.value = 1
  } finally {
    loading.value = false
  }
}

function reset() {
  filter.keyword = ''
  filter.warehouse = ''
  page.value = 1
  load()
}

watch(filter, () => {
  page.value = 1
})

onMounted(load)
</script>
