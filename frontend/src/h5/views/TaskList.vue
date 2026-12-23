<template>
  <div class="h5-page">
    <el-skeleton v-if="loading" :rows="3" animated />
    <el-empty v-else-if="!tasks.length" description="暂无待办任务" />
    <div v-else class="task-list">
      <div v-for="task in tasks" :key="task.taskId" class="task-card">
        <div class="task-card-top">
          <span class="task-no">{{ task.orderNo }}</span>
          <el-tag size="small" :type="taskStatusTag(task.status)">
            {{ task.statusName || taskStatusText(task.status) }}
          </el-tag>
        </div>
        <div class="task-card-body">
          <div class="task-process">{{ task.processName || '—' }}</div>
          <div class="task-sub">
            计划 {{ formatQty(task.planQuantity) }} / 已完成 {{ formatQty(task.finishedQty) }}
            <template v-if="Number(task.defectQty) > 0">
              / 不良 {{ formatQty(task.defectQty) }}
            </template>
          </div>
        </div>
        <div v-if="task.interlockBlocked" class="task-lock">
          <el-icon><Lock /></el-icon>
          <span
            >前道工序「{{ task.blockedPrevProcessName }}」（第{{ task.blockedPrevSeqNo }}道）未完工</span
          >
        </div>
        <div class="task-card-actions">
          <!-- 可领取：无主任务，先领取再开工（领取后才能开工/报工，责任落到人） -->
          <el-button
            v-if="task.claimable"
            type="success"
            size="small"
            :loading="actingId === task.taskId"
            @click="handleClaim(task)"
          >
            领取
          </el-button>
          <!-- 我的任务：开工 -->
          <el-button
            v-if="
              task.owned &&
              (task.status === TASK_STATUS.RECEIVED || task.status === TASK_STATUS.PAUSED)
            "
            type="primary"
            size="small"
            :disabled="task.interlockBlocked"
            :loading="actingId === task.taskId"
            @click="handleStart(task)"
          >
            开工
          </el-button>
          <el-button
            v-if="task.owned && task.interlockBlocked && task.canForceStart"
            link
            type="warning"
            size="small"
            @click="handleForceStart(task)"
          >
            强制开工
          </el-button>
          <!-- 我的任务：报工 -->
          <el-button
            v-if="task.owned && task.status === TASK_STATUS.PROCESSING"
            type="primary"
            size="small"
            @click="goReport(task)"
          >
            报工
          </el-button>
          <span
            v-if="
              task.owned &&
              task.status !== TASK_STATUS.RECEIVED &&
              task.status !== TASK_STATUS.PAUSED &&
              task.status !== TASK_STATUS.PROCESSING
            "
            class="task-done-hint"
            >已完成</span
          >
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Lock } from '@element-plus/icons-vue'
import { pdaApi } from '@/api'
import { TASK_STATUS, taskStatusTag, taskStatusText } from '@/constants/dict'
import { formatQty } from '@/utils/format'

const router = useRouter()
const loading = ref(false)
const actingId = ref(null)
const tasks = ref([])

async function loadTasks() {
  loading.value = true
  try {
    tasks.value = (await pdaApi.myTasks()) || []
  } finally {
    loading.value = false
  }
}

async function handleStart(task) {
  // 已有操作在处理中，忽略再次点击
  if (actingId.value) return
  actingId.value = task.taskId
  try {
    const res = await pdaApi.startTask(task.taskId)
    if (res?.queued) {
      // 离线暂存：任务状态尚未在服务端变更，不刷新列表
      ElMessage.success('已暂存，网络恢复后自动上传')
    } else {
      ElMessage.success('已开工')
      await loadTasks()
    }
  } finally {
    actingId.value = null
  }
}

/**
 * 领取无主任务：领取成功后刷新列表，切换为「我的任务」可开工状态
 *
 * @param task 可领取任务
 */
async function handleClaim(task) {
  if (actingId.value) return
  actingId.value = task.taskId
  try {
    await pdaApi.claimTask(task.taskId)
    ElMessage.success('已领取，可开工')
    await loadTasks()
  } finally {
    actingId.value = null
  }
}

/** 带着工单码 + 任务ID跳到报工页（报工必须绑定本人任务） */
function goReport(task) {
  router.push({ path: '/h5/report', query: { code: 'PO:' + task.orderNo, taskId: task.taskId } })
}

/**
 * 强制开工：越过前道工序联锁，必须填写原因（服务端留痕：原因 + 操作人）
 *
 * @param task 被联锁阻塞的待办任务
 */
async function handleForceStart(task) {
  // 已有操作在处理中，忽略再次点击
  if (actingId.value) return
  let reason
  try {
    const { value } = await ElMessageBox.prompt(
      `前道工序「${task.blockedPrevProcessName}」（第${task.blockedPrevSeqNo}道）尚未完工。强制开工将被留痕记录，请填写原因：`,
      '强制开工',
      {
        confirmButtonText: '确认强制开工',
        cancelButtonText: '取消',
        inputPlaceholder: '如：客户急件，先做后道',
        inputValidator: v => (v && v.trim() ? true : '请填写强制开工原因')
      }
    )
    reason = value
  } catch {
    // 用户取消，不做任何处理
    return
  }
  actingId.value = task.taskId
  try {
    const res = await pdaApi.startTask(task.taskId, { force: true, forceReason: reason.trim() })
    if (res?.queued) {
      // 离线暂存：任务状态尚未在服务端变更，不刷新列表
      ElMessage.success('已暂存，网络恢复后自动上传')
    } else {
      ElMessage.success('已强制开工')
      await loadTasks()
    }
  } finally {
    actingId.value = null
  }
}

onMounted(loadTasks)
</script>

<style scoped>
.task-card {
  background: #fff;
  border-radius: 8px;
  padding: 14px;
  margin-bottom: 12px;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.06);
}
.task-card-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 8px;
}
.task-no {
  font-weight: bold;
  color: var(--mes-primary);
  font-size: 15px;
}
.task-card-body {
  color: #333;
  font-size: 14px;
}
.task-process {
  font-weight: 500;
}
.task-sub {
  color: #888;
  font-size: 12px;
  margin-top: 4px;
}
.task-card-actions {
  margin-top: 10px;
  display: flex;
  justify-content: flex-end;
  align-items: center;
}
.task-lock {
  margin-top: 8px;
  display: flex;
  align-items: center;
  gap: 4px;
  color: #e6a23c;
  font-size: 12px;
}
.task-done-hint {
  color: var(--app-green);
  font-size: 13px;
}
</style>
