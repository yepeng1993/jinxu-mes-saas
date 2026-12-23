<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="关键字">
          <el-input
            v-model="filter.keyword"
            placeholder="质检单号"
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
        <el-table-column prop="qcNo" label="质检单号" width="170" />
        <el-table-column label="工单" width="160">
          <template #default="{ row }">{{ row.orderNo || '-' }}</template>
        </el-table-column>
        <el-table-column label="类型" width="100">
          <template #default="{ row }">{{ qcTypeText(row.qcType) }}</template>
        </el-table-column>
        <el-table-column label="抽检" width="90">
          <template #default="{ row }">{{ formatQty(row.sampleQty) }}</template>
        </el-table-column>
        <el-table-column label="合格" width="90">
          <template #default="{ row }">{{ formatQty(row.passQty) }}</template>
        </el-table-column>
        <el-table-column label="不良" width="90">
          <template #default="{ row }">{{ formatQty(row.defectQty) }}</template>
        </el-table-column>
        <el-table-column label="检验员" width="120">
          <template #default="{ row }">{{ row.inspectorName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="qcTime" label="质检时间" width="180" />
        <el-table-column label="结果" width="110">
          <template #default="{ row }">
            <el-tag :type="qcResultTag(row.result)">{{ qcResultText(row.result) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" show-overflow-tooltip />
        <el-table-column label="操作" width="270" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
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
    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑质检单' : '新增质检单'" width="660px">
      <el-form ref="formRef" :model="form" label-width="110px" :rules="rules">
        <el-form-item label="质检单号" prop="qcNo">
          <el-input v-model="form.qcNo" :disabled="isEdit" placeholder="如 QC-1730000000" />
        </el-form-item>
        <el-form-item label="工单" prop="orderId">
          <el-select v-model="form.orderId" placeholder="选择工单" filterable style="width: 100%">
            <el-option v-for="o in orderOptions" :key="o.id" :label="o.orderNo" :value="o.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="质检类型" prop="qcType">
          <el-select v-model="form.qcType" placeholder="选择类型" style="width: 100%">
            <el-option
              v-for="opt in QC_TYPE_OPTIONS"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="抽检数量" prop="sampleQty">
          <el-input-number v-model="form.sampleQty" :min="1" :precision="0" />
        </el-form-item>
        <el-form-item label="合格数量" prop="passQty">
          <el-input-number v-model="form.passQty" :min="0" :precision="0" />
        </el-form-item>
        <el-form-item label="不良数量" prop="defectQty">
          <el-input-number v-model="form.defectQty" :min="0" :precision="0" />
        </el-form-item>
        <el-form-item label="检验员">
          <el-select
            v-model="form.inspectorId"
            placeholder="选择检验员"
            clearable
            filterable
            style="width: 100%"
          >
            <el-option
              v-for="u in userOptions"
              :key="u.id"
              :label="u.realName || u.username"
              :value="u.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="质检时间" prop="qcTime">
          <el-date-picker
            v-model="form.qcTime"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="结果">
          <el-select v-model="form.result" placeholder="选择结果" clearable style="width: 100%">
            <el-option
              v-for="opt in QC_RESULT_OPTIONS"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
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
      title="质检单详情"
      :biz-type="FLOW_BIZ_TYPE.QC_ORDER"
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
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import { qcOrderApi, productionOrderApi, userApi } from '@/api'
import { useQueryKeyword } from '@/utils/route-query'
import DocDetailDrawer from '@/components/DocDetailDrawer.vue'
import {
  FLOW_BIZ_TYPE,
  qcTypeText,
  QC_TYPE_OPTIONS,
  qcResultText,
  qcResultTag,
  QC_RESULT_OPTIONS
} from '@/constants/dict'
import { optionalNumber, optionalCrossField } from '@/utils/validate'
import { formatQty } from '@/utils/format'
import dayjs from 'dayjs'

const filter = reactive({ page: 1, pageSize: 20, keyword: '' })
const page = ref(null)
const loading = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const formRef = ref()
const saving = ref(false)
const orderOptions = ref([])
const userOptions = ref([])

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
    const d = await qcOrderApi.get(row.id)
    detailFields.value = [
      { label: '质检单号', value: d.qcNo },
      { label: '工单号', value: d.orderNo },
      { label: '质检类型', value: qcTypeText(d.qcType) },
      { label: '结果', value: qcResultText(d.result) },
      { label: '抽检数量', value: formatQty(d.sampleQty, '-') },
      { label: '合格数量', value: formatQty(d.passQty, '-') },
      { label: '不良数量', value: formatQty(d.defectQty, '-') },
      { label: '检验员', value: d.inspectorName },
      { label: '质检时间', value: d.qcTime },
      { label: '创建时间', value: d.createdAt },
      { label: '备注', value: d.remark, span: 2 }
    ]
    detailRows.value = []
  } finally {
    detailLoading.value = false
  }
}

const form = reactive({
  id: null,
  qcNo: '',
  orderId: null,
  qcType: 'FINAL',
  sampleQty: 1,
  passQty: 0,
  defectQty: 0,
  inspectorId: null,
  qcTime: null,
  result: 1,
  remark: ''
})

// 合格数 + 不良数不得超过抽检数量（留空放行）
const qtySumNotExceedSample = optionalCrossField(
  () => {
    const sum = Number(form.passQty ?? 0) + Number(form.defectQty ?? 0)
    return form.sampleQty != null && sum > Number(form.sampleQty)
      ? '合格数 + 不良数不能大于抽检数量'
      : null
  },
  '合格数 + 不良数不能大于抽检数量'
)

const rules = {
  qcNo: [{ required: true, message: '编码必填' }],
  orderId: [{ required: true, message: '请选择工单' }],
  qcType: [{ required: true, message: '请选择质检类型' }],
  sampleQty: [{ required: true, message: '抽检数量必填' }],
  // 合格/不良数量：非负整数（留空放行）
  passQty: [optionalNumber({ min: 0, scale: 0 }), qtySumNotExceedSample],
  defectQty: [optionalNumber({ min: 0, scale: 0 }), qtySumNotExceedSample]
}

async function load() {
  loading.value = true
  try {
    page.value = await qcOrderApi.page(filter)
  } finally {
    loading.value = false
  }
}

async function loadOptions() {
  orderOptions.value = (await productionOrderApi.options()) || []
  try {
    const res = await userApi.page({ page: 1, pageSize: 200 })
    userOptions.value = res?.records || []
  } catch {
    userOptions.value = []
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
      qcNo: row.qcNo,
      orderId: row.orderId,
      qcType: row.qcType,
      sampleQty: row.sampleQty != null ? Number(row.sampleQty) : 1,
      passQty: row.passQty != null ? Number(row.passQty) : 0,
      defectQty: row.defectQty != null ? Number(row.defectQty) : 0,
      inspectorId: row.inspectorId,
      qcTime: row.qcTime,
      result: row.result,
      remark: row.remark
    })
    isEdit.value = true
  } else {
    Object.assign(form, {
      id: null,
      qcNo: 'QC-' + Date.now(),
      orderId: null,
      qcType: 'FINAL',
      sampleQty: 1,
      passQty: 0,
      defectQty: 0,
      inspectorId: null,
      qcTime: dayjs().format('YYYY-MM-DD HH:mm:ss'),
      result: 1,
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
    await qcOrderApi.save(form)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function del(row) {
  await ElMessageBox.confirm(`确定删除质检单「${row.qcNo}」？`, '提示', { type: 'warning' })
  await qcOrderApi.delete(row.id)
  ElMessage.success('删除成功')
  load()
}

// 通知跳转可能带单据条件（如 /quality/qc?keyword=QC-xxx），预填筛选框并过滤到该单据
useQueryKeyword(filter, load)

onMounted(() => {
  loadOptions()
  load()
})
</script>
