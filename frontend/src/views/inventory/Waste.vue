<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="关键字">
          <el-input
            v-model="filter.keyword"
            placeholder="废料单号"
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
      <el-table :data="page?.records" stripe border>
        <el-table-column prop="wasteNo" label="废料单号" width="180" />
        <el-table-column label="关联工单" min-width="150">
          <template #default="{ row }">{{ orderNo(row.orderId) }}</template>
        </el-table-column>
        <el-table-column label="物料" min-width="150">
          <template #default="{ row }">{{ materialName(row.materialId) }}</template>
        </el-table-column>
        <el-table-column prop="reason" label="废料原因" min-width="140" show-overflow-tooltip />
        <el-table-column prop="quantity" label="数量" width="100" />
        <el-table-column prop="weightKg" label="重量(kg)" width="110" />
        <el-table-column prop="remark" label="备注" show-overflow-tooltip />
        <el-table-column label="操作" width="200" fixed="right">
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
      :title="isEdit ? '编辑废料登记' : '新增废料登记'"
      width="560px"
    >
      <el-form ref="formRef" :model="form" label-width="100px" :rules="rules">
        <el-form-item label="废料单号" prop="wasteNo">
          <el-input v-model="form.wasteNo" placeholder="同租户内唯一" />
        </el-form-item>
        <el-form-item label="关联工单">
          <el-select
            v-model="form.orderId"
            filterable
            clearable
            placeholder="可空"
            style="width: 100%"
          >
            <el-option
              v-for="o in orders"
              :key="o.id"
              :label="`${o.orderNo} ${o.productNameSnapshot || ''}`"
              :value="o.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="物料">
          <el-select
            v-model="form.materialId"
            filterable
            clearable
            placeholder="可空"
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
        <el-form-item label="废料原因">
          <el-input v-model="form.reason" placeholder="如 边角料 / 报废" />
        </el-form-item>
        <el-form-item label="数量" prop="quantity">
          <el-input-number
            v-model="form.quantity"
            :precision="4"
            :min="0.0001"
            :controls="false"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="重量(kg)" prop="weightKg">
          <el-input-number
            v-model="form.weightKg"
            :precision="4"
            :min="0"
            :controls="false"
            style="width: 100%"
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

    <DocDetailDrawer
      v-model="detailVisible"
      title="废料详情"
      :biz-type="FLOW_BIZ_TYPE.WASTE"
      :biz-id="detailBizId"
    />
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import { wasteApi, materialApi, productionOrderApi } from '@/api'
import DocDetailDrawer from '@/components/DocDetailDrawer.vue'
import { FLOW_BIZ_TYPE } from '@/constants/dict'
import { optionalNumber } from '@/utils/validate'

const filter = reactive({ page: 1, pageSize: 20, keyword: '' })
const page = ref(null)
const loading = ref(false)
const orders = ref([])
const materials = ref([])

const dialogVisible = ref(false)
const isEdit = ref(false)
const formRef = ref()
const saving = ref(false)
const detailVisible = ref(false)
const detailBizId = ref(null)

const form = reactive({
  id: null,
  wasteNo: '',
  orderId: null,
  materialId: null,
  reason: '',
  quantity: null,
  weightKg: null,
  remark: ''
})

const rules = {
  wasteNo: [{ required: true, message: '废料单号必填', trigger: 'blur' }],
  quantity: [{ required: true, message: '数量必填', trigger: 'blur' }],
  weightKg: [optionalNumber({ min: 0, scale: 4, message: '重量应不小于 0，最多 4 位小数' })]
}

function orderNo(id) {
  return orders.value.find(o => o.id === id)?.orderNo || (id ? `#${id}` : '-')
}
function materialName(id) {
  return materials.value.find(m => m.id === id)?.materialName || (id ? `#${id}` : '-')
}

async function load() {
  loading.value = true
  try {
    page.value = await wasteApi.page(filter)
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
      wasteNo: row.wasteNo,
      orderId: row.orderId,
      materialId: row.materialId,
      reason: row.reason || '',
      quantity: row.quantity != null ? Number(row.quantity) : null,
      weightKg: row.weightKg != null ? Number(row.weightKg) : null,
      remark: row.remark || ''
    })
    isEdit.value = true
  } else {
    Object.assign(form, {
      id: null,
      wasteNo: 'FL' + dayjs().format('YYYYMMDDHHmmss'),
      orderId: null,
      materialId: null,
      reason: '',
      quantity: null,
      weightKg: null,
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
    await wasteApi.save(form)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function del(row) {
  await ElMessageBox.confirm(`确定删除废料单「${row.wasteNo}」？`, '提示', { type: 'warning' })
  await wasteApi.delete(row.id)
  ElMessage.success('删除成功')
  load()
}

/**
 * 打开详情抽屉（无明细，仅展示操作日志）
 * @param {object} row 当前行
 */
function openDetail(row) {
  detailBizId.value = row.id
  detailVisible.value = true
}

async function init() {
  loading.value = true
  try {
    const [os, ms] = await Promise.all([productionOrderApi.options(), materialApi.options()])
    orders.value = os || []
    materials.value = ms || []
  } finally {
    loading.value = false
  }
  load()
}

onMounted(init)
</script>
