<template>
  <div class="h5-page">
    <el-card shadow="never" class="scan-card">
      <div class="scan-label">工单条码</div>
      <el-input
        v-model="code"
        placeholder="扫描或输入工单条码，如 PO:MO-20261110-001"
        clearable
        @keyup.enter="handleResolve"
      >
        <template #append>
          <el-button :loading="resolving" @click="handleResolve">解析</el-button>
        </template>
      </el-input>

      <div v-if="resolved" class="scan-result">
        <el-tag size="small">{{ codeTypeText(resolved.codeType) }}</el-tag>
        <span class="scan-result-no">{{ resolved.bizNo }}</span>
        <span class="scan-result-name">{{ resolved.bizName }}</span>
      </div>

      <el-form v-if="resolved" label-width="76px" class="report-form">
        <!-- 工单类型为工单时，需选择派工任务（报工须绑定任务以支撑工时/计件） -->
        <el-form-item v-if="resolved.codeType === CODE_TYPE.ORDER" label="派工任务">
          <el-select
            v-model="selectedTaskId"
            placeholder="选择派工任务"
            filterable
            style="width: 100%"
            @change="onTaskChange"
          >
            <el-option
              v-for="t in taskOptions"
              :key="t.id"
              :label="`${t.processNameSnapshot || t.processName || '任务'}（计划 ${formatQty(t.planQuantity)}）`"
              :value="t.id"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="完工数量">
          <el-input-number
            v-model="form.finishQty"
            :min="0"
            :precision="2"
            controls-position="right"
          />
        </el-form-item>
        <el-form-item label="返工数量">
          <el-input-number
            v-model="form.reworkQty"
            :min="0"
            :precision="2"
            controls-position="right"
          />
        </el-form-item>
        <el-form-item label="不良数量">
          <el-input-number
            v-model="form.defectQty"
            :min="0"
            :precision="2"
            controls-position="right"
          />
        </el-form-item>
        <el-form-item label="工时(h)">
          <el-input-number
            v-model="form.workHours"
            :min="0"
            :precision="2"
            controls-position="right"
          />
          <span v-if="elapsedHint" class="form-hint">距开工已 {{ elapsedHint }} 小时</span>
        </el-form-item>
        <el-form-item label="设备ID">
          <el-input-number
            v-model="form.machineId"
            :min="0"
            :controls="false"
            placeholder="选填"
            style="width: 100%"
          />
          <span class="form-hint">设备台账上线后改为下拉必选</span>
        </el-form-item>

        <!-- 存在不良时，强制选择不良原因，保证可追溯 -->
        <template v-if="form.defectQty > 0">
          <el-form-item label="不良原因" required>
            <el-select
              v-model="form.defectReasonId"
              placeholder="必选"
              filterable
              style="width: 100%"
            >
              <el-option
                v-for="r in defectReasons"
                :key="r.id"
                :label="r.name"
                :value="r.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="不良描述">
            <el-input
              v-model="form.defectDesc"
              type="textarea"
              :rows="2"
              placeholder="补充说明"
            />
          </el-form-item>
        </template>

        <el-form-item>
          <el-button type="primary" :loading="submitting" @click="handleSubmit">
            提交报工
          </el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <div class="section-title">最近报工记录</div>
    <el-skeleton v-if="loadingRecords" :rows="3" animated />
    <el-empty v-else-if="!records.length" description="暂无报工记录" :image-size="60" />
    <div v-else class="record-list">
      <div v-for="r in records" :key="r.id" class="record-item">
        <div class="record-main">工单 ID {{ r.orderId }} · 完工 {{ formatQty(r.finishQty) }}</div>
        <div class="record-sub">
          不良 {{ formatQty(r.defectQty) }} · {{ formatTime(r.reportTime || r.createdAt) }}
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref, computed } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import dayjs from 'dayjs'
import { orderReportApi, productionOrderApi, defectReasonApi, pdaApi } from '@/api'
import { codeTypeText, CODE_TYPE } from '@/constants/dict'
import { formatQty } from '@/utils/format'
import { useUserStore } from '@/store/user'

const route = useRoute()
const userStore = useUserStore()
const code = ref('')
const resolving = ref(false)
const submitting = ref(false)
const resolved = ref(null)
const loadingRecords = ref(false)
const records = ref([])
const taskOptions = ref([])
const defectReasons = ref([])

const selectedTaskId = ref(null)

const form = reactive({
  finishQty: 0,
  defectQty: 0,
  reworkQty: 0,
  workHours: 0,
  machineId: null,
  defectReasonId: null,
  defectDesc: ''
})

/** 选中的派工任务对象，用于计划数校验与工时计算（后端 OrderTaskVO 主键字段为 id） */
const selectedTask = computed(() =>
  taskOptions.value.find(t => t.id === selectedTaskId.value)
)

/** 距开工已耗工时（仅作提示，不强制写入，工人可按需调整） */
const elapsedHint = computed(() => {
  const startAt = selectedTask.value?.startAt
  if (!startAt) return ''
  const hours = dayjs().diff(dayjs(startAt), 'hour', true)
  return hours > 0 ? hours.toFixed(1) : ''
})

function formatTime(time) {
  return time ? dayjs(time).format('MM-DD HH:mm') : '—'
}

/** 解析出工单后，加载其派工任务列表 */
async function loadOrderTasks(orderId) {
  taskOptions.value = []
  selectedTaskId.value = null
  if (!orderId) return
  try {
    const list = await productionOrderApi.tasks(orderId)
    // 只能对自己的任务报工：仅保留归属当前用户的任务，避免选择他人任务提交被拒
    taskOptions.value = (list || []).filter(t => t.assigneeId === userStore.userId)
    // 单一任务自动选中，减少工人操作
    if (taskOptions.value.length === 1) {
      selectedTaskId.value = taskOptions.value[0].id
    }
  } catch {
    // 任务加载失败不阻断，提交时再校验
    taskOptions.value = []
  }
}

async function handleResolve() {
  const value = code.value.trim()
  if (!value) {
    ElMessage.warning('请输入工单条码')
    return
  }
  resolving.value = true
  try {
    resolved.value = await pdaApi.resolve(value)
    // 重置表单，避免解析新工单后残留旧数据
    form.finishQty = 0
    form.defectQty = 0
    form.reworkQty = 0
    form.workHours = 0
    form.machineId = null
    form.defectReasonId = null
    form.defectDesc = ''
    // 工单类型：加载派工任务供选择（resolve 返回 bizId 即工单ID）
    if (resolved.value.codeType === CODE_TYPE.ORDER) {
      await loadOrderTasks(resolved.value.bizId)
    }
  } catch {
    resolved.value = null
    taskOptions.value = []
    selectedTaskId.value = null
  } finally {
    resolving.value = false
  }
}

/** 任务切换：按开工时间自动带出工时，可手动调整 */
function onTaskChange() {
  const task = selectedTask.value
  if (task?.startAt) {
    const hours = dayjs().diff(dayjs(task.startAt), 'hour', true)
    form.workHours = Math.max(0, Number(hours.toFixed(2)))
  } else {
    form.workHours = 0
  }
}

async function handleSubmit() {
  // 提交中直接忽略再次点击，避免产生重复报工记录
  if (submitting.value) return
  if (!resolved.value) {
    return
  }
  // 有任务选项时，任务必选
  if (taskOptions.value.length > 0 && !selectedTaskId.value) {
    ElMessage.warning('请选择派工任务')
    return
  }
  // 超报校验：完工 + 返工 不能超过计划数
  const planQty = selectedTask.value?.planQuantity
  if (planQty != null && form.finishQty + form.reworkQty > planQty) {
    ElMessage.warning('完工数量与返工数量之和不能超过计划数')
    return
  }
  // 不良必填原因，保证可追溯
  if (form.defectQty > 0 && !form.defectReasonId) {
    ElMessage.warning('存在不良数量时，必须选择不良原因')
    return
  }

  submitting.value = true
  try {
    const res = await pdaApi.report({
      code: code.value.trim(),
      taskId: selectedTaskId.value,
      finishQty: form.finishQty,
      defectQty: form.defectQty,
      reworkQty: form.reworkQty,
      workHours: form.workHours,
      machineId: form.machineId || null,
      defectReasonId: form.defectReasonId || null,
      defectDesc: form.defectDesc
    })
    // 离线队列入队时返回 { queued: true }，提示暂存而非成功
    if (res?.queued) {
      ElMessage.success('已暂存，网络恢复后自动上传')
    } else {
      ElMessage.success('报工成功')
      resetForm()
      await loadRecords()
    }
  } finally {
    submitting.value = false
  }
}

function resetForm() {
  form.finishQty = 0
  form.defectQty = 0
  form.reworkQty = 0
  form.workHours = 0
  form.machineId = null
  form.defectReasonId = null
  form.defectDesc = ''
}

async function loadRecords() {
  loadingRecords.value = true
  try {
    const page = await orderReportApi.page({ page: 1, pageSize: 10 })
    records.value = page?.records || []
  } finally {
    loadingRecords.value = false
  }
}

onMounted(async () => {
  // 不良原因字典（报工不良原因选择）
  try {
    defectReasons.value = (await defectReasonApi.options()) || []
  } catch {
    defectReasons.value = []
  }
  const presetCode = route.query.code
  const presetTaskId = route.query.taskId
  if (presetCode) {
    code.value = String(presetCode)
    await handleResolve()
  }
  // 从任务列表进入时，预设任务，免去再次选择
  if (presetTaskId) {
    selectedTaskId.value = Number(presetTaskId)
  }
  await loadRecords()
})
</script>

<style scoped>
.scan-card {
  border-radius: 8px;
  margin-bottom: 16px;
}
.scan-label {
  font-size: 13px;
  color: #666;
  margin-bottom: 8px;
}
.scan-result {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 10px;
  font-size: 13px;
}
.scan-result-no {
  font-weight: 600;
  color: var(--mes-primary);
}
.scan-result-name {
  color: #888;
}
.form-hint {
  display: block;
  margin-top: 2px;
  font-size: 11px;
  color: #aaa;
  line-height: 1.4;
}
.report-form {
  margin-top: 12px;
}
.section-title {
  font-weight: bold;
  color: #333;
  margin-bottom: 8px;
}
.record-item {
  background: #fff;
  border-radius: 6px;
  padding: 12px;
  margin-bottom: 8px;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.06);
}
.record-main {
  font-size: 14px;
  color: #333;
}
.record-sub {
  color: #aaa;
  font-size: 12px;
  margin-top: 4px;
}
</style>
