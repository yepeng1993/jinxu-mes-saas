<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="工序">
          <el-input
            v-model="filter.keyword"
            placeholder="工序名称"
            clearable
            style="width: 200px"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filter.status" placeholder="全部" clearable style="width: 140px">
            <el-option
              v-for="s in TASK_STATUS_OPTIONS"
              :key="s.value"
              :label="s.label"
              :value="s.value"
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
        <el-table-column label="工单号" min-width="160">
          <template #default="{ row }">{{ orderNo(row.orderId) }}</template>
        </el-table-column>
        <el-table-column prop="processNameSnapshot" label="工序" min-width="140" />
        <el-table-column prop="routeSeqNo" label="序号" width="80" />
        <el-table-column label="计划数" width="100">
          <template #default="{ row }">{{ formatQty(row.planQuantity) }}</template>
        </el-table-column>
        <el-table-column label="已完成" width="100">
          <template #default="{ row }">{{ formatQty(row.finishedQty) }}</template>
        </el-table-column>
        <el-table-column label="不良数" width="100">
          <template #default="{ row }">{{ formatQty(row.defectQty) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="taskStatusTag(row.status)">{{ taskStatusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="开始时间" width="180">
          <template #default="{ row }">{{ fmtTime(row.startAt) }}</template>
        </el-table-column>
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
    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑派工任务' : '新增派工任务'"
      width="560px"
    >
      <el-form ref="formRef" :model="form" label-width="110px" :rules="rules">
        <el-form-item label="工单" prop="orderId">
          <el-select v-model="form.orderId" filterable placeholder="选择工单" style="width: 100%">
            <el-option
              v-for="o in orders"
              :key="o.id"
              :label="`${o.orderNo} ${o.productNameSnapshot || ''}`"
              :value="o.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="工序" prop="processId">
          <el-select
            v-model="form.processId"
            filterable
            placeholder="选择工序"
            style="width: 100%"
            @change="onProcessChange"
          >
            <el-option v-for="p in processes" :key="p.id" :label="p.processName" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="工序名称快照">
          <el-input v-model="form.processNameSnapshot" placeholder="选择工序自动带出，可改" />
        </el-form-item>
        <el-form-item label="序号">
          <el-input-number
            v-model="form.routeSeqNo"
            :min="1"
            :controls="false"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="计划数量" prop="planQuantity">
          <el-input-number
            v-model="form.planQuantity"
            :precision="2"
            :min="0.0001"
            :controls="false"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="负责人ID">
          <el-input-number
            v-model="form.assigneeId"
            :min="1"
            :controls="false"
            style="width: 100%"
            placeholder="可空"
          />
        </el-form-item>
        <el-form-item label="班组ID">
          <el-input-number
            v-model="form.teamId"
            :min="1"
            :controls="false"
            style="width: 100%"
            placeholder="可空"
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
      title="工序任务详情"
      :biz-type="FLOW_BIZ_TYPE.ORDER_TASK"
      :biz-id="detailBizId"
    />
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import { orderTaskApi, productionOrderApi, basicApi } from '@/api'
import DocDetailDrawer from '@/components/DocDetailDrawer.vue'
import { optionalPositive } from '@/utils/validate'
import { FLOW_BIZ_TYPE, TASK_STATUS, taskStatusText, taskStatusTag } from '@/constants/dict'
import { formatQty } from '@/utils/format'

const TASK_STATUS_OPTIONS = Object.values(TASK_STATUS).map(value => ({
  value,
  label: taskStatusText(value)
}))

const filter = reactive({ page: 1, pageSize: 20, keyword: '', status: null })
const page = ref(null)
const loading = ref(false)
const orders = ref([])
const processes = ref([])

const dialogVisible = ref(false)
const isEdit = ref(false)
const formRef = ref()
const saving = ref(false)

const form = reactive({
  id: null,
  orderId: null,
  processId: null,
  processNameSnapshot: '',
  routeSeqNo: null,
  planQuantity: null,
  assigneeId: null,
  teamId: null,
  remark: ''
})

const rules = {
  orderId: [{ required: true, message: '请选择工单', trigger: 'change' }],
  processId: [{ required: true, message: '请选择工序', trigger: 'change' }],
  planQuantity: [
    { required: true, message: '计划数量必填', trigger: 'blur' },
    optionalPositive('计划数量必须大于 0')
  ]
}

const orderMap = computed(() => new Map(orders.value.map(o => [o.id, o.orderNo])))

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

function orderNo(id) {
  return orderMap.value.get(id) || (id ? `#${id}` : '-')
}
function fmtTime(t) {
  return t ? dayjs(t).format('YYYY-MM-DD HH:mm') : '-'
}

async function load() {
  loading.value = true
  try {
    page.value = await orderTaskApi.page(filter)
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

function openForm(row) {
  if (row) {
    Object.assign(form, {
      id: row.id,
      orderId: row.orderId,
      processId: row.processId,
      processNameSnapshot: row.processNameSnapshot || '',
      routeSeqNo: row.routeSeqNo,
      planQuantity: row.planQuantity != null ? Number(row.planQuantity) : null,
      assigneeId: row.assigneeId,
      teamId: row.teamId,
      remark: row.remark || ''
    })
    isEdit.value = true
  } else {
    Object.assign(form, {
      id: null,
      orderId: null,
      processId: null,
      processNameSnapshot: '',
      routeSeqNo: null,
      planQuantity: null,
      assigneeId: null,
      teamId: null,
      remark: ''
    })
    isEdit.value = false
  }
  dialogVisible.value = true
}

function onProcessChange(id) {
  form.processNameSnapshot = processes.value.find(p => p.id === id)?.processName || ''
}

async function save() {
  await formRef.value.validate()
  saving.value = true
  try {
    await orderTaskApi.save(form)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function del(row) {
  await ElMessageBox.confirm(
    `确定删除工序「${row.processNameSnapshot || '#' + row.id}」的派工任务？`,
    '提示',
    {
      type: 'warning'
    }
  )
  await orderTaskApi.delete(row.id)
  ElMessage.success('删除成功')
  load()
}

async function init() {
  loading.value = true
  try {
    const [os, ps] = await Promise.all([productionOrderApi.options(), basicApi.processes()])
    orders.value = os || []
    processes.value = ps || []
  } finally {
    loading.value = false
  }
  load()
}

onMounted(init)
</script>
