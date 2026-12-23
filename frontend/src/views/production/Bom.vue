<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="关键字">
          <el-input v-model="filter.keyword" placeholder="备注" clearable style="width: 200px" />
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
        <el-table-column label="所属产品" min-width="180">
          <template #default="{ row }">{{ productName(row.productId) }}</template>
        </el-table-column>
        <el-table-column label="物料" min-width="180">
          <template #default="{ row }">{{ materialName(row.materialId) }}</template>
        </el-table-column>
        <el-table-column prop="quantity" label="用量" width="120" />
        <el-table-column prop="scrapRate" label="损耗率" width="120" />
        <el-table-column prop="parentBomId" label="父BOM行ID" width="120" />
        <el-table-column prop="remark" label="备注" show-overflow-tooltip />
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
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

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑BOM' : '新增BOM'" width="560px">
      <el-form ref="formRef" :model="form" label-width="100px" :rules="rules">
        <el-form-item label="所属产品" prop="productId">
          <el-select v-model="form.productId" filterable placeholder="选择产品" style="width: 100%">
            <el-option
              v-for="p in products"
              :key="p.id"
              :label="`${p.productCode} ${p.productName}`"
              :value="p.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="物料" prop="materialId">
          <el-select
            v-model="form.materialId"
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
        </el-form-item>
        <el-form-item label="用量" prop="quantity">
          <el-input-number
            v-model="form.quantity"
            :precision="4"
            :min="0.0001"
            :controls="false"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="损耗率" prop="scrapRate">
          <el-input-number
            v-model="form.scrapRate"
            :precision="4"
            :min="0"
            :controls="false"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="父BOM行ID">
          <el-input-number
            v-model="form.parentBomId"
            :min="1"
            :controls="false"
            style="width: 100%"
            placeholder="可空，支持多级"
          />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" placeholder="可空" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import { bomApi, basicApi, materialApi } from '@/api'
import { optionalRate } from '@/utils/validate'

const filter = reactive({ page: 1, pageSize: 20, keyword: '' })
const page = ref(null)
const loading = ref(false)
const products = ref([])
const materials = ref([])

const dialogVisible = ref(false)
const isEdit = ref(false)
const formRef = ref()
const saving = ref(false)

const form = reactive({
  id: null,
  productId: null,
  materialId: null,
  quantity: null,
  scrapRate: null,
  parentBomId: null,
  remark: ''
})

const rules = {
  productId: [{ required: true, message: '请选择产品', trigger: 'change' }],
  materialId: [{ required: true, message: '请选择物料', trigger: 'change' }],
  quantity: [{ required: true, message: '用量必填', trigger: 'blur' }],
  scrapRate: [optionalRate('损耗率应在 0~1 之间')]
}

function productName(id) {
  return products.value.find(p => p.id === id)?.productName || (id ? `#${id}` : '-')
}
function materialName(id) {
  return materials.value.find(m => m.id === id)?.materialName || (id ? `#${id}` : '-')
}

async function load() {
  loading.value = true
  try {
    page.value = await bomApi.page(filter)
  } finally {
    loading.value = false
  }
}

function reset() {
  filter.keyword = ''
  filter.page = 1
  load()
}

function openForm(row) {
  if (row) {
    Object.assign(form, {
      id: row.id,
      productId: row.productId,
      materialId: row.materialId,
      quantity: row.quantity != null ? Number(row.quantity) : null,
      scrapRate: row.scrapRate != null ? Number(row.scrapRate) : null,
      parentBomId: row.parentBomId,
      remark: row.remark || ''
    })
    isEdit.value = true
  } else {
    Object.assign(form, {
      id: null,
      productId: null,
      materialId: null,
      quantity: null,
      scrapRate: null,
      parentBomId: null,
      remark: ''
    })
    isEdit.value = false
  }
  dialogVisible.value = true
}

async function save() {
  await formRef.value.validate()
  saving.value = true
  try {
    await bomApi.save(form)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function del(row) {
  await ElMessageBox.confirm(
    `确定删除该 BOM 行（物料：${materialName(row.materialId)}）？`,
    '提示',
    {
      type: 'warning'
    }
  )
  await bomApi.delete(row.id)
  ElMessage.success('删除成功')
  load()
}

async function init() {
  loading.value = true
  try {
    const [ps, ms] = await Promise.all([basicApi.products(), materialApi.options()])
    products.value = ps || []
    materials.value = ms || []
  } finally {
    loading.value = false
  }
  load()
}

onMounted(init)
</script>
