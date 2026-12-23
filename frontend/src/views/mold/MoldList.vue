<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="关键字">
          <el-input
            v-model="filter.keyword"
            placeholder="模具编号/名称"
            clearable
            style="width: 200px"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filter.status" placeholder="全部" clearable style="width: 140px">
            <el-option
              v-for="opt in MOLD_STATUS_OPTIONS"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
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
        <el-table-column prop="moldCode" label="模具编号" width="140" />
        <el-table-column prop="moldName" label="模具名称" width="180" />
        <el-table-column label="类型" width="100">
          <template #default="{ row }">{{ moldTypeText(row.type) }}</template>
        </el-table-column>
        <el-table-column prop="productName" label="适用产品" width="160" show-overflow-tooltip />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="moldStatusTag(row.status)">{{ moldStatusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="累计/最大冲次" width="140">
          <template #default="{ row }"
            >{{ row.currentStroke ?? 0 }} / {{ row.maxStroke ?? '-' }}</template
          >
        </el-table-column>
        <el-table-column label="使用率" width="100">
          <template #default="{ row }">
            {{ row.strokeUsagePct != null ? row.strokeUsagePct + '%' : '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="location" label="存放位置" width="120" show-overflow-tooltip />
        <el-table-column prop="purchaseDate" label="采购日期" width="120" />
        <el-table-column prop="remark" label="备注" show-overflow-tooltip />
        <el-table-column label="操作" width="220" fixed="right">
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
    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑模具' : '新增模具'" width="620px">
      <el-form ref="formRef" :model="form" label-width="110px" :rules="rules">
        <el-form-item label="模具编号" prop="moldCode">
          <el-input v-model="form.moldCode" :disabled="isEdit" placeholder="如 MD-1730000000" />
        </el-form-item>
        <el-form-item label="模具名称" prop="moldName">
          <el-input v-model="form.moldName" />
        </el-form-item>
        <el-form-item label="适用产品">
          <el-select
            v-model="form.productId"
            placeholder="选择产品"
            clearable
            filterable
            style="width: 100%"
          >
            <el-option
              v-for="p in productOptions"
              :key="p.id"
              :label="p.productName"
              :value="p.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="模具类型">
          <el-select v-model="form.type" placeholder="选择类型" clearable style="width: 100%">
            <el-option
              v-for="opt in MOLD_TYPE_OPTIONS"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status" style="width: 100%">
            <el-option
              v-for="opt in MOLD_STATUS_OPTIONS"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="预警冲次" prop="warningStroke">
          <el-input-number v-model="form.warningStroke" :min="0" :step="1000" />
        </el-form-item>
        <el-form-item label="最大冲次" prop="maxStroke">
          <el-input-number v-model="form.maxStroke" :min="0" :step="10000" />
        </el-form-item>
        <el-form-item label="累计冲次" prop="currentStroke">
          <el-input-number v-model="form.currentStroke" :min="0" :step="1000" />
        </el-form-item>
        <el-form-item label="存放位置">
          <el-input v-model="form.location" placeholder="如 A区-03货架" />
        </el-form-item>
        <el-form-item label="采购日期" prop="purchaseDate">
          <el-date-picker
            v-model="form.purchaseDate"
            type="date"
            value-format="YYYY-MM-DD"
            style="width: 100%"
          />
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
      title="模具详情"
      :biz-type="FLOW_BIZ_TYPE.MOLD"
      :biz-id="detailBizId"
    />
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import { moldApi, basicApi } from '@/api'
import { useQueryKeyword } from '@/utils/route-query'
import DocDetailDrawer from '@/components/DocDetailDrawer.vue'
import {
  FLOW_BIZ_TYPE,
  moldStatusText,
  moldStatusTag,
  MOLD_STATUS_OPTIONS,
  moldTypeText,
  MOLD_TYPE_OPTIONS
} from '@/constants/dict'
import { optionalNumber, optionalCrossField } from '@/utils/validate'
import dayjs from 'dayjs'

const filter = reactive({ page: 1, pageSize: 20, keyword: '', status: null })
const page = ref(null)
const loading = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const formRef = ref()
const saving = ref(false)
const productOptions = ref([])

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
  moldCode: '',
  moldName: '',
  productId: null,
  type: '',
  warningStroke: null,
  maxStroke: null,
  currentStroke: null,
  status: 1,
  location: '',
  purchaseDate: null,
  remark: ''
})

// 冲次不得大于最大冲次（留空放行）
const strokeNotExceedMax = optionalCrossField(
  value =>
    form.maxStroke != null && value != null && Number(value) > Number(form.maxStroke)
      ? '不能大于最大冲次'
      : null,
  '不能大于最大冲次'
)

const rules = {
  moldCode: [{ required: true, message: '编码必填' }],
  moldName: [{ required: true, message: '名称必填' }],
  // 冲次字段：非负整数（留空放行）
  warningStroke: [optionalNumber({ min: 0, scale: 0 }), strokeNotExceedMax],
  maxStroke: [optionalNumber({ min: 0, scale: 0 })],
  currentStroke: [optionalNumber({ min: 0, scale: 0 }), strokeNotExceedMax]
}

async function load() {
  loading.value = true
  try {
    page.value = await moldApi.page(filter)
  } finally {
    loading.value = false
  }
}

async function loadProducts() {
  productOptions.value = await basicApi.products()
}

function reset() {
  filter.keyword = ''
  filter.status = null
  filter.page = 1
  load()
}

function openForm(row) {
  if (row) {
    Object.assign(form, {
      id: row.id,
      moldCode: row.moldCode,
      moldName: row.moldName,
      productId: row.productId,
      type: row.type,
      warningStroke: row.warningStroke,
      maxStroke: row.maxStroke,
      currentStroke: row.currentStroke,
      status: row.status,
      location: row.location,
      purchaseDate: row.purchaseDate,
      remark: row.remark
    })
    isEdit.value = true
  } else {
    Object.assign(form, {
      id: null,
      moldCode: 'MD-' + Date.now(),
      moldName: '',
      productId: null,
      type: '',
      warningStroke: null,
      maxStroke: null,
      currentStroke: 0,
      status: 1,
      location: '',
      purchaseDate: dayjs().format('YYYY-MM-DD'),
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
    await moldApi.save(form)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function del(row) {
  await ElMessageBox.confirm(`确定删除「${row.moldName}」？`, '提示', { type: 'warning' })
  await moldApi.delete(row.id)
  ElMessage.success('删除成功')
  load()
}

// 通知跳转可能带模具条件（如 /mold/list?keyword=MD-xxx），预填筛选框并过滤到该模具
useQueryKeyword(filter, load)

onMounted(() => {
  loadProducts()
  load()
})
</script>
