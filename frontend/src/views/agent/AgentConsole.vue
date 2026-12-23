<template>
  <div>
    <!-- ① 能力清单 -->
    <el-card shadow="never" class="mb16">
      <template #header>
        <div class="card-header">
          <span>能力清单</span>
          <el-button :icon="Refresh" size="small" @click="loadCapabilities">刷新</el-button>
        </div>
      </template>
      <el-table v-loading="capLoading" :data="capabilities" stripe border size="small">
        <el-table-column prop="capability" label="能力码" width="200" />
        <el-table-column prop="provider" label="提供者" width="100" />
        <el-table-column prop="version" label="版本" width="90" />
        <el-table-column prop="priority" label="优先级" width="90" />
        <el-table-column label="依赖" min-width="180">
          <template #default="{ row }">
            <el-tag v-for="d in row.dependsOn || []" :key="d" size="small" type="info" class="mr6">
              {{ d }}
            </el-tag>
            <span v-if="!(row.dependsOn && row.dependsOn.length)">无</span>
          </template>
        </el-table-column>
        <el-table-column label="异步" width="80">
          <template #default="{ row }">
            <el-tag size="small" :type="row.async ? 'warning' : 'success'">
              {{ row.async ? '是' : '否' }}
            </el-tag>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!capLoading && !capabilities.length" description="当前租户暂无可用能力" />
    </el-card>

    <!-- ② 执行区 -->
    <el-card shadow="never" class="mb16">
      <template #header>
        <div class="card-header"><span>能力执行（产物链 A→B→C→D）</span></div>
      </template>
      <el-form inline>
        <el-form-item label="执行方式">
          <el-radio-group v-model="mode">
            <el-radio-button label="pipeline">流水线</el-radio-button>
            <el-radio-button label="single">单能力</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="mode === 'pipeline'" label="流水线">
          <el-select v-model="pipelineName" style="width: 220px">
            <el-option label="A→B 图纸→用料预算" value="drawing-to-budget" />
            <el-option label="A→B→C 图纸→成本测算" value="drawing-to-cost" />
            <el-option label="全链路 A→B→C→报价→工单" value="full-chain" />
          </el-select>
        </el-form-item>
        <el-form-item v-else label="能力码">
          <el-select v-model="capability" style="width: 220px" placeholder="选择能力">
            <el-option
              v-for="c in capabilities"
              :key="c.capability"
              :label="c.capability"
              :value="c.capability"
            />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="VideoPlay" :loading="running" @click="run">执行</el-button>
          <el-button :icon="DocumentCopy" @click="fillSample">填充示例</el-button>
        </el-form-item>
      </el-form>

      <el-form-item label="入参 payload（JSON）">
        <el-input
          v-model="payloadText"
          type="textarea"
          :rows="12"
          class="mono"
          placeholder="粘贴业务 payload JSON"
        />
      </el-form-item>

      <div v-if="runResult" class="result-box">
        <el-alert
          v-if="mode === 'pipeline'"
          :title="runResult.success ? '流水线执行成功' : '流水线执行失败'"
          :type="runResult.success ? 'success' : 'error'"
          :closable="false"
          show-icon
          class="mb10"
        />
        <el-alert
          v-else
          :title="'执行状态：' + (runResult.status || '-')"
          :type="runResult.status === 'SUCCESS' ? 'success' : runResult.status === 'NEED_CONFIRM' ? 'warning' : 'error'"
          :closable="false"
          show-icon
          class="mb10"
        />

        <!-- 流水线分步 -->
        <el-table
          v-if="mode === 'pipeline'"
          :data="runResult.steps || []"
          border
          size="small"
          class="mb10"
        >
          <el-table-column prop="capability" label="步骤" width="200" />
          <el-table-column label="状态" width="140">
            <template #default="{ row }">
              <el-tag size="small" :type="statusType(row.status)">{{ row.status }}</el-tag>
            </template>
          </el-table-column>
        </el-table>

        <div class="sub-title">{{ mode === 'pipeline' ? '最终产物' : '结果' }}</div>
        <pre class="json-view">{{ prettyJson(mode === 'pipeline' ? runResult.finalPayload : runResult.payload) }}</pre>
      </div>
    </el-card>

    <!-- ③ 调用日志 -->
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span>调用日志</span>
          <el-form inline>
            <el-form-item label="能力码">
              <el-input v-model="logFilter.capability" clearable placeholder="模糊匹配" style="width: 180px" />
            </el-form-item>
            <el-form-item label="状态">
              <el-select v-model="logFilter.status" clearable placeholder="全部" style="width: 140px">
                <el-option label="SUCCESS" value="SUCCESS" />
                <el-option label="NEED_CONFIRM" value="NEED_CONFIRM" />
                <el-option label="FAIL" value="FAIL" />
              </el-select>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :icon="Search" size="small" @click="loadLogs">查询</el-button>
            </el-form-item>
          </el-form>
        </div>
      </template>
      <el-table v-loading="logLoading" :data="logs.records" stripe border size="small">
        <el-table-column prop="capability" label="能力码" width="180" />
        <el-table-column prop="provider" label="提供者" width="100" />
        <el-table-column prop="version" label="版本" width="80" />
        <el-table-column label="状态" width="130">
          <template #default="{ row }">
            <el-tag size="small" :type="statusType(row.status)">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="costMs" label="耗时(ms)" width="100" />
        <el-table-column prop="traceId" label="追踪ID" min-width="180" show-overflow-tooltip />
        <el-table-column prop="createdAt" label="时间" min-width="170" />
      </el-table>
      <el-pagination
        style="margin-top: 16px; justify-content: flex-end; display: flex"
        :current-page="logFilter.page"
        :page-size="logFilter.pageSize"
        :total="logs.total || 0"
        layout="total, prev, pager, next"
        @current-change="p => { logFilter.page = p; loadLogs() }"
      />
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh, VideoPlay, DocumentCopy, Search } from '@element-plus/icons-vue'
import { agentApi } from '@/api'

// ---- 能力清单 ----
const capabilities = ref([])
const capLoading = ref(false)

async function loadCapabilities() {
  capLoading.value = true
  try {
    capabilities.value = await agentApi.capabilities()
  } finally {
    capLoading.value = false
  }
}

// ---- 执行 ----
const mode = ref('pipeline')
const pipelineName = ref('full-chain')
const capability = ref('')
const running = ref(false)
const runResult = ref(null)
const payloadText = ref('')

const SAMPLE_PAYLOAD = {
  drawingName: '样件-钣金箱体',
  parts: [
    { name: '侧板', qty: 2, lengthMm: 300, widthMm: 200, thicknessMm: 1.5, material: 'SPCC' },
    { name: '底板', qty: 1, lengthMm: 400, widthMm: 300, thicknessMm: 1.5, material: 'SPCC' }
  ],
  sheetLengthMm: 1000,
  sheetWidthMm: 1000,
  thicknessMm: 1.5,
  density: 7.85,
  nestingYield: 0.78,
  materialPricePerKg: 5.5,
  laborHours: 0.6,
  laborRatePerHour: 60,
  machineHours: 0.3,
  machineRatePerHour: 80,
  qty: 100,
  marginRate: 25,
  taxRate: 13,
  discountRate: 0,
  productName: '钣金箱体',
  planQty: 100
}

function fillSample() {
  payloadText.value = JSON.stringify(SAMPLE_PAYLOAD, null, 2)
}

function parsePayload() {
  if (!payloadText.value || !payloadText.value.trim()) {
    return {}
  }
  return JSON.parse(payloadText.value)
}

async function run() {
  if (mode.value === 'single' && !capability.value) {
    ElMessage.warning('请选择能力码')
    return
  }
  let payload
  try {
    payload = parsePayload()
  } catch (e) {
    ElMessage.error('payload 不是合法 JSON：' + e.message)
    return
  }
  running.value = true
  runResult.value = null
  try {
    if (mode.value === 'pipeline') {
      runResult.value = await agentApi.pipeline({ pipelineName: pipelineName.value, payload })
    } else {
      runResult.value = await agentApi.invoke({ capability: capability.value, payload })
    }
    ElMessage.success('执行完成')
    await loadLogs()
  } finally {
    running.value = false
  }
}

function statusType(status) {
  if (status === 'SUCCESS') return 'success'
  if (status === 'NEED_CONFIRM') return 'warning'
  return 'danger'
}

function prettyJson(obj) {
  if (obj == null) return '（无）'
  try {
    return JSON.stringify(obj, null, 2)
  } catch {
    return String(obj)
  }
}

// ---- 调用日志 ----
const logs = ref({ records: [], total: 0 })
const logLoading = ref(false)
const logFilter = reactive({ page: 1, pageSize: 20, capability: '', status: '' })

async function loadLogs() {
  logLoading.value = true
  try {
    logs.value = await agentApi.logs(logFilter)
  } finally {
    logLoading.value = false
  }
}

onMounted(async () => {
  fillSample()
  await loadCapabilities()
  await loadLogs()
})
</script>

<style scoped>
.mb16 { margin-bottom: 16px; }
.mb10 { margin-bottom: 10px; }
.mr6 { margin-right: 6px; }
.card-header { display: flex; align-items: center; justify-content: space-between; }
.sub-title { font-weight: 600; margin: 8px 0; }
.mono :deep(textarea) { font-family: Menlo, Consolas, monospace; font-size: 12px; }
.result-box { margin-top: 12px; }
.json-view {
  background: #f6f8fa;
  border: 1px solid #ebeef5;
  border-radius: 4px;
  padding: 12px;
  max-height: 420px;
  overflow: auto;
  font-family: Menlo, Consolas, monospace;
  font-size: 12px;
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
