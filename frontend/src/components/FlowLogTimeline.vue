<template>
  <div class="flow-log">
    <el-empty v-if="!loading && logs.length === 0" description="暂无操作记录" :image-size="60" />
    <el-timeline v-else>
      <el-timeline-item
        v-for="item in logs"
        :key="item.id"
        :timestamp="item.createdAt"
        placement="top"
        :type="isSystem(item) ? 'info' : 'primary'"
      >
        <div class="flow-log__head">
          <span class="flow-log__action">{{ item.actionName || item.action }}</span>
          <el-tag size="small" :type="isSystem(item) ? 'info' : 'success'">
            {{ item.operatorName || '-' }}
          </el-tag>
        </div>
        <div v-if="statusChangeText(item)" class="flow-log__status">{{ statusChangeText(item) }}</div>
        <div v-if="item.content" class="flow-log__content">{{ item.content }}</div>
      </el-timeline-item>
    </el-timeline>
  </div>
</template>

<script setup>
import { ref, watch } from 'vue'
import { flowLogApi } from '@/api'
import { FLOW_OPERATOR_TYPE, flowStatusText } from '@/constants/dict'

/**
 * 单据操作日志时间线
 * <p>按单据类型 + 单据ID 自动加载日志，展示「谁、何时、做了什么、状态如何变更」。
 * 日志只增不改不删，本组件只读。</p>
 */
const props = defineProps({
  /** 单据类型编码，取值见后端 FlowBizTypeEnum */
  bizType: { type: String, required: true },
  /** 单据ID，为空时不加载 */
  bizId: { type: [Number, String], default: null }
})

const logs = ref([])
const loading = ref(false)

function isSystem(item) {
  return item.operatorType === FLOW_OPERATOR_TYPE.SYSTEM
}

/**
 * 状态变更文案：双端都有显示箭头，只变更一侧时按语义化简
 * @param {object} item 日志行
 * @returns {string} 展示文案
 */
function statusChangeText(item) {
  const from = item.fromStatus ? flowStatusText(props.bizType, item.fromStatus) : ''
  const to = item.toStatus ? flowStatusText(props.bizType, item.toStatus) : ''
  if (from && to) return `状态：${from} → ${to}`
  if (to) return `状态：${to}`
  if (from) return `原状态：${from}`
  return ''
}

async function load() {
  if (!props.bizId) {
    logs.value = []
    return
  }
  loading.value = true
  try {
    logs.value = (await flowLogApi.listByBiz(props.bizType, props.bizId)) || []
  } finally {
    loading.value = false
  }
}

watch(() => [props.bizType, props.bizId], load, { immediate: true })
</script>

<style scoped>
.flow-log {
  margin-top: 16px;
}

.flow-log__head {
  display: flex;
  align-items: center;
  gap: 8px;
}

.flow-log__action {
  font-weight: 600;
}

.flow-log__status {
  margin-top: 4px;
  color: #606266;
  font-size: 13px;
}

.flow-log__content {
  margin-top: 4px;
  color: #909399;
  font-size: 13px;
}
</style>
