<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="关键字">
          <el-input
            v-model="filter.keyword"
            placeholder="不良描述/批次号"
            clearable
            style="width: 220px"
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
        <el-table-column label="工单" width="160">
          <template #default="{ row }">{{
            row.orderNo || (row.orderId ? '#' + row.orderId : '-')
          }}</template>
        </el-table-column>
        <el-table-column label="质检单号" width="170">
          <template #default="{ row }">{{ row.qcNo || '-' }}</template>
        </el-table-column>
        <el-table-column label="不良数量" width="100">
          <template #default="{ row }">{{ formatQty(row.defectQty) }}</template>
        </el-table-column>
        <el-table-column prop="defectDesc" label="不良描述" show-overflow-tooltip />
        <el-table-column prop="batchNo" label="批次号" width="140" />
        <el-table-column prop="snCode" label="序列号" width="140" show-overflow-tooltip />
        <el-table-column label="上报人" width="110">
          <template #default="{ row }">{{ row.reporterName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="reportTime" label="上报时间" width="180" />
        <el-table-column label="操作" width="210" fixed="right">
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
      :title="isEdit ? '编辑不良记录' : '新增不良记录'"
      width="660px"
    >
      <el-form ref="formRef" :model="form" label-width="110px" :rules="rules">
        <el-form-item label="关联工单" prop="orderId">
          <el-select
            v-model="form.orderId"
            placeholder="选择工单"
            clearable
            filterable
            style="width: 100%"
          >
            <el-option v-for="o in orderOptions" :key="o.id" :label="o.orderNo" :value="o.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="关联质检单">
          <el-select
            v-model="form.qcOrderId"
            placeholder="选择质检单"
            clearable
            filterable
            style="width: 100%"
          >
            <el-option v-for="q in qcOptions" :key="q.id" :label="q.qcNo" :value="q.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="不良数量" prop="defectQty">
          <el-input-number v-model="form.defectQty" :min="0" :precision="0" />
        </el-form-item>
        <el-form-item label="不良描述">
          <el-input v-model="form.defectDesc" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item label="不良原因ID">
          <el-input-number
            v-model="form.defectReasonId"
            :min="1"
            :controls="false"
            placeholder="选填"
          />
        </el-form-item>
        <el-form-item label="图片地址">
          <el-input v-model="form.imageUrls" placeholder="多个地址可用逗号分隔" />
        </el-form-item>
        <el-form-item label="上报人">
          <el-select
            v-model="form.reporterId"
            placeholder="选择上报人"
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
        <el-form-item label="上报时间" prop="reportTime">
          <el-date-picker
            v-model="form.reportTime"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="批次号" prop="batchNo">
          <el-input v-model="form.batchNo" />
        </el-form-item>
        <el-form-item label="序列号" prop="snCode">
          <el-input v-model="form.snCode" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <DocDetailDrawer
      v-model="detailVisible"
      title="缺陷记录详情"
      :biz-type="FLOW_BIZ_TYPE.DEFECT_RECORD"
      :biz-id="detailBizId"
    />
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import { defectRecordApi, productionOrderApi, qcOrderApi, userApi } from '@/api'
import { useQueryKeyword } from '@/utils/route-query'
import DocDetailDrawer from '@/components/DocDetailDrawer.vue'
import { optionalCode, optionalCustom } from '@/utils/validate'
import { FLOW_BIZ_TYPE } from '@/constants/dict'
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
const qcOptions = ref([])
const userOptions = ref([])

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
  qcOrderId: null,
  orderId: null,
  defectReasonId: null,
  defectDesc: '',
  defectQty: 1,
  imageUrls: '',
  reporterId: null,
  reportTime: null,
  batchNo: '',
  snCode: ''
})

// 上报时间：无起止日参照，仅校验日期格式（留空放行）
const reportTimeValid = optionalCustom(
  value => (dayjs(value).isValid() ? null : '上报时间格式不正确'),
  '上报时间格式不正确'
)

const rules = {
  defectQty: [{ required: true, message: '不良数量必填' }],
  reportTime: [reportTimeValid],
  batchNo: [optionalCode()],
  snCode: [optionalCode()]
}

async function load() {
  loading.value = true
  try {
    page.value = await defectRecordApi.page(filter)
  } finally {
    loading.value = false
  }
}

async function loadOptions() {
  orderOptions.value = (await productionOrderApi.options()) || []
  const qcRes = await qcOrderApi.page({ page: 1, pageSize: 200 })
  qcOptions.value = qcRes?.records || []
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
      qcOrderId: row.qcOrderId,
      orderId: row.orderId,
      defectReasonId: row.defectReasonId,
      defectDesc: row.defectDesc,
      defectQty: row.defectQty != null ? Number(row.defectQty) : 1,
      imageUrls: row.imageUrls,
      reporterId: row.reporterId,
      reportTime: row.reportTime,
      batchNo: row.batchNo,
      snCode: row.snCode
    })
    isEdit.value = true
  } else {
    Object.assign(form, {
      id: null,
      qcOrderId: null,
      orderId: null,
      defectReasonId: null,
      defectDesc: '',
      defectQty: 1,
      imageUrls: '',
      reporterId: null,
      reportTime: dayjs().format('YYYY-MM-DD HH:mm:ss'),
      batchNo: '',
      snCode: ''
    })
    isEdit.value = false
  }
  dialogVisible.value = true
}

async function save() {
  await formRef.value.validate()
  saving.value = true
  try {
    await defectRecordApi.save(form)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function del(row) {
  await ElMessageBox.confirm('确定删除该不良记录？', '提示', { type: 'warning' })
  await defectRecordApi.delete(row.id)
  ElMessage.success('删除成功')
  load()
}

// 通知跳转可能带单据条件（如 /quality/defect?keyword=MO-xxx，按工单号过滤不良记录）
useQueryKeyword(filter, load)

onMounted(() => {
  loadOptions()
  load()
})
</script>
