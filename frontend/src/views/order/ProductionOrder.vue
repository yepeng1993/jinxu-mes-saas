<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="关键字">
          <el-input
            v-model="filter.keyword"
            placeholder="工单号/产品名"
            clearable
            style="width: 200px"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filter.status" placeholder="全部" clearable style="width: 150px">
            <el-option
              v-for="s in statusOptions"
              :key="s.value"
              :label="s.label"
              :value="s.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="load">查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
          <el-button type="success" :icon="Plus" @click="openCreate()">新建工单</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 列表 -->
    <div v-loading="loading" class="page-list">
      <el-table :data="page?.records" stripe border>
        <el-table-column prop="orderNo" label="工单号" width="160" />
        <el-table-column
          prop="productNameSnapshot"
          label="产品"
          min-width="160"
          show-overflow-tooltip
        />
        <el-table-column label="计划数" width="90">
          <template #default="{ row }">{{ formatQty(row.planQuantity) }}</template>
        </el-table-column>
        <el-table-column label="已完工" width="90">
          <template #default="{ row }">{{ formatQty(row.finishedQty) }}</template>
        </el-table-column>
        <el-table-column label="不良" width="80">
          <template #default="{ row }">{{ formatQty(row.defectQty) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="productionStatusTag(row.status)">{{
              productionStatusText(row.status)
            }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="planStartDate" label="计划开始" width="120" />
        <el-table-column prop="planEndDate" label="计划结束" width="120" />
        <el-table-column label="操作" width="380" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button
              link
              type="primary"
              :disabled="row.status !== PRODUCTION_STATUS.PENDING"
              @click="start(row)"
              >开工</el-button
            >
            <el-button link type="warning" @click="openReport(row)">报工</el-button>
            <el-button
              link
              type="success"
              :disabled="
                row.status === PRODUCTION_STATUS.DONE || row.status === PRODUCTION_STATUS.VOIDED
              "
              @click="openComplete(row)"
              >完工</el-button
            >
            <el-button
              v-if="row.status === PRODUCTION_STATUS.DONE"
              link
              type="info"
              @click="goGrossProfit"
              >查看毛利</el-button
            >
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

    <!-- 新建工单 -->
    <el-dialog v-model="createVisible" title="新建工单" width="680px">
      <el-form ref="createFormRef" :model="createForm" :rules="createRules" label-width="100px">
        <el-form-item label="产品" prop="productId">
          <el-select
            v-model="createForm.productId"
            filterable
            placeholder="请选择产品"
            style="width: 100%"
            @change="onProductChange"
          >
            <el-option v-for="p in products" :key="p.id" :label="p.productName" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="计划数量" prop="planQuantity">
          <el-input-number v-model="createForm.planQuantity" :min="0" :precision="2" />
        </el-form-item>
        <el-form-item label="计划开始" prop="planStartDate">
          <el-date-picker
            v-model="createForm.planStartDate"
            type="date"
            value-format="YYYY-MM-DD"
          />
        </el-form-item>
        <el-form-item label="计划结束" prop="planEndDate">
          <el-date-picker v-model="createForm.planEndDate" type="date" value-format="YYYY-MM-DD" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="createForm.remark" />
        </el-form-item>
      </el-form>

      <template v-if="createForm.productId">
        <el-divider content-position="left">按 BOM 用料（领料参考）</el-divider>
        <el-table
          v-loading="previewLoading"
          :data="bomPreview"
          size="small"
          border
          empty-text="该产品未维护 BOM"
        >
          <el-table-column prop="materialCode" label="物料编码" width="150" />
          <el-table-column
            prop="materialName"
            label="物料名称"
            min-width="140"
            show-overflow-tooltip
          />
          <el-table-column prop="spec" label="规格" min-width="140" show-overflow-tooltip />
          <el-table-column label="单位用量" width="100" align="right">
            <template #default="{ row }">{{ row.quantity ?? '-' }}</template>
          </el-table-column>
          <el-table-column label="损耗率" width="90" align="right">
            <template #default="{ row }">{{ rateText(row.scrapRate) }}</template>
          </el-table-column>
        </el-table>

        <el-divider content-position="left">工艺路线（保存后自动展开派工任务）</el-divider>
        <el-table
          v-loading="previewLoading"
          :data="routePreview"
          size="small"
          border
          empty-text="该产品未维护工艺路线，保存后不生成派工任务"
        >
          <el-table-column prop="seqNo" label="序" width="56" align="center" />
          <el-table-column prop="processNameSnapshot" label="工序" min-width="140" />
          <el-table-column label="工价" width="100" align="right">
            <template #default="{ row }">{{ row.unitPrice ?? '-' }}</template>
          </el-table-column>
          <el-table-column label="标准工时(分/件)" width="140" align="right">
            <template #default="{ row }">{{ row.standardTime ?? '-' }}</template>
          </el-table-column>
          <el-table-column label="外协" width="76" align="center">
            <template #default="{ row }">
              <el-tag v-if="row.isOutsource" type="warning" size="small">外协</el-tag>
              <span v-else>-</span>
            </template>
          </el-table-column>
        </el-table>
      </template>

      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <!-- 报工 -->
    <el-dialog v-model="reportVisible" title="报工" width="460px">
      <el-form ref="reportFormRef" :model="reportForm" :rules="reportRules" label-width="90px">
        <el-form-item label="工单">
          <span>{{ reportForm.orderNo }}</span>
        </el-form-item>
        <el-form-item label="合格数" prop="finishQty">
          <el-input-number v-model="reportForm.finishQty" :min="0" :precision="2" />
        </el-form-item>
        <el-form-item label="不良数" prop="defectQty">
          <el-input-number v-model="reportForm.defectQty" :min="0" :precision="2" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="reportForm.remark" type="textarea" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="reportVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitReport">提交</el-button>
      </template>
    </el-dialog>

    <!-- 完工 -->
    <el-dialog v-model="completeVisible" title="完工" width="460px">
      <el-form
        ref="completeFormRef"
        :model="completeForm"
        :rules="completeRules"
        label-width="90px"
      >
        <el-form-item label="工单">
          <span>{{ completeForm.orderNo }}</span>
        </el-form-item>
        <el-form-item label="完工数" prop="finishedQty">
          <el-input-number v-model="completeForm.finishedQty" :min="0" :precision="2" />
        </el-form-item>
        <el-form-item label="不良数" prop="defectQty">
          <el-input-number v-model="completeForm.defectQty" :min="0" :precision="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="completeVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitComplete">确认完工</el-button>
      </template>
    </el-dialog>

    <DocDetailDrawer
      v-model="detailVisible"
      title="工单详情"
      :biz-type="FLOW_BIZ_TYPE.PRODUCTION_ORDER"
      :biz-id="detailBizId"
      :loading="detailLoading"
      :fields="detailFields"
      :columns="[]"
      :rows="detailRows"
    />
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import { productionOrderApi, orderReportApi, basicApi, bomApi, processRouteApi } from '@/api'
import { useQueryKeyword } from '@/utils/route-query'
import DocDetailDrawer from '@/components/DocDetailDrawer.vue'
import { dateNotBefore, optionalNonNegative } from '@/utils/validate'
import { formatQty } from '@/utils/format'
import {
  FLOW_BIZ_TYPE,
  PRODUCTION_STATUS,
  PRODUCTION_STATUS_OPTIONS,
  productionStatusTag,
  productionStatusText
} from '@/constants/dict'

const router = useRouter()
const filter = reactive({ page: 1, pageSize: 20, status: null, keyword: '' })
const page = ref(null)
const loading = ref(false)
const saving = ref(false)
const products = ref([])
/** 新建工单时按产品带出的 BOM 用料预览 */
const bomPreview = ref([])
/** 新建工单时按产品带出的工艺路线预览（保存后据此展开派工任务） */
const routePreview = ref([])
/** BOM / 工艺路线预览加载中 */
const previewLoading = ref(false)

const statusOptions = PRODUCTION_STATUS_OPTIONS

const createVisible = ref(false)
const createFormRef = ref(null)
const createForm = reactive({
  productId: null,
  planQuantity: null,
  planStartDate: null,
  planEndDate: null,
  remark: ''
})
const createRules = {
  productId: [{ required: true, message: '请选择产品', trigger: 'change' }],
  planQuantity: [{ required: true, message: '请填写计划数量', trigger: 'blur' }],
  planEndDate: [dateNotBefore(() => createForm.planStartDate, '计划开始日期')]
}

const reportVisible = ref(false)
const reportFormRef = ref(null)
const reportForm = reactive({
  orderId: null,
  orderNo: '',
  finishQty: null,
  defectQty: 0,
  remark: ''
})
const reportRules = {
  finishQty: [{ required: true, message: '请填写合格数', trigger: 'blur' }],
  defectQty: [optionalNonNegative('不良数不能小于 0')]
}

const completeVisible = ref(false)
const completeFormRef = ref(null)
const completeForm = reactive({ orderId: null, orderNo: '', finishedQty: null, defectQty: 0 })
const completeRules = {
  finishedQty: [{ required: true, message: '请填写完工数', trigger: 'blur' }],
  defectQty: [optionalNonNegative('不良数不能小于 0')]
}

const detailVisible = ref(false)
const detailBizId = ref(null)
const detailLoading = ref(false)
const detailFields = ref([])
const detailRows = ref([])

/**
 * 打开只读详情
 * @param {object} row 当前行
 */
async function openDetail(row) {
  detailVisible.value = true
  detailBizId.value = row.id
  detailLoading.value = true
  try {
    const d = await productionOrderApi.get(row.id)
    detailFields.value = [
      { label: '工单号', value: d.orderNo },
      { label: '产品名称', value: d.productNameSnapshot },
      { label: '状态', value: productionStatusText(d.status) },
      { label: '计划数量', value: formatQty(d.planQuantity, '-') },
      { label: '已完工', value: formatQty(d.finishedQty, '-') },
      { label: '不良数量', value: formatQty(d.defectQty, '-') },
      { label: '返工数量', value: formatQty(d.reworkQty, '-') },
      { label: '优先级', value: d.priority },
      { label: '计划开始', value: d.planStartDate },
      { label: '计划结束', value: d.planEndDate },
      { label: '实际开始', value: d.actualStartAt },
      { label: '实际结束', value: d.actualEndAt },
      { label: '创建时间', value: d.createdAt },
      { label: '备注', value: d.remark, span: 2 }
    ]
    detailRows.value = []
  } finally {
    detailLoading.value = false
  }
}

async function load() {
  loading.value = true
  try {
    page.value = await productionOrderApi.page(filter)
  } finally {
    loading.value = false
  }
}

function reset() {
  filter.keyword = ''
  filter.status = null
  filter.page = 1
  load()
}

function openCreate() {
  Object.assign(createForm, {
    productId: null,
    planQuantity: null,
    planStartDate: null,
    planEndDate: null,
    remark: ''
  })
  bomPreview.value = []
  routePreview.value = []
  createVisible.value = true
}

/**
 * 选择产品后，按产品带出 BOM 用料与默认工艺路线预览
 */
async function onProductChange(productId) {
  bomPreview.value = []
  routePreview.value = []
  if (!productId) return
  previewLoading.value = true
  try {
    const [bom, route] = await Promise.all([
      bomApi.byProduct(productId),
      processRouteApi.byProduct(productId)
    ])
    bomPreview.value = bom || []
    routePreview.value = route || []
  } finally {
    previewLoading.value = false
  }
}

/**
 * 损耗率 → 百分比文案
 * @param v 损耗率（小数）
 * @returns 百分比文案
 */
function rateText(v) {
  return v == null ? '-' : `${(Number(v) * 100).toFixed(0)}%`
}

async function save() {
  const valid = await createFormRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    await productionOrderApi.save({ ...createForm })
    ElMessage.success('保存成功')
    createVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function start(row) {
  await productionOrderApi.start(row.id)
  ElMessage.success('已开工')
  load()
}

function openReport(row) {
  Object.assign(reportForm, {
    orderId: row.id,
    orderNo: row.orderNo,
    finishQty: null,
    defectQty: 0,
    remark: ''
  })
  reportVisible.value = true
}

async function submitReport() {
  const valid = await reportFormRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    await orderReportApi.create({
      orderId: reportForm.orderId,
      taskId: null,
      finishQty: reportForm.finishQty,
      defectQty: reportForm.defectQty || 0,
      remark: reportForm.remark
    })
    ElMessage.success('报工成功')
    reportVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

function openComplete(row) {
  Object.assign(completeForm, {
    orderId: row.id,
    orderNo: row.orderNo,
    finishedQty: row.planQuantity != null ? Number(row.planQuantity) : null,
    defectQty: 0
  })
  completeVisible.value = true
}

async function submitComplete() {
  const valid = await completeFormRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    await productionOrderApi.complete(completeForm.orderId, {
      finishedQty: completeForm.finishedQty || 0,
      defectQty: completeForm.defectQty || 0
    })
    ElMessage.success('已完工并重算毛利')
    completeVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

function goGrossProfit() {
  router.push('/cost/gross-profit')
}

async function init() {
  products.value = (await basicApi.products()) || []
  load()
}

// 通知跳转可能带单据条件（如 /production/order?keyword=MO-xxx），预填筛选框并过滤到该单据
useQueryKeyword(filter, load)

onMounted(init)
</script>
