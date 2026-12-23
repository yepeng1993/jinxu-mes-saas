<template>
  <div v-loading="loading" class="dashboard">
    <!-- ===== 顶部工具条 ===== -->
    <div class="board-head">
      <div class="board-title">
        生产看板
        <span class="board-updated">{{ updatedText }}</span>
      </div>
      <div class="board-actions">
        <el-button :icon="Refresh" text @click="loadAll">刷新</el-button>
      </div>
    </div>

    <!-- ===== 统计卡片 ===== -->
    <div class="stat-grid">
      <div v-for="card in cards" :key="card.label" class="stat-card">
        <div class="stat-icon" :style="{ background: card.tint, color: card.color }">
          <el-icon><component :is="card.icon" /></el-icon>
        </div>
        <div class="stat-meta">
          <div class="stat-label">{{ card.label }}</div>
          <div class="stat-value">{{ card.value }}</div>
        </div>
      </div>
    </div>

    <!-- ===== 图表区 ===== -->
    <div class="chart-grid">
      <div class="board-panel">
        <div class="panel-title">工单状态分布</div>
        <AppChart :option="orderStatusOption" height="280px" />
      </div>
      <div class="board-panel">
        <div class="panel-title">近 30 天完工产量</div>
        <AppChart :option="outputOption" height="280px" />
      </div>
      <div class="board-panel">
        <div class="panel-title">近 30 天出入库趋势</div>
        <AppChart :option="stockOption" height="280px" />
      </div>
      <div class="board-panel">
        <div class="panel-title">质检合格率</div>
        <AppChart :option="qcOption" height="280px" />
      </div>
      <div class="board-panel panel-wide">
        <div class="panel-title">不良原因 TOP</div>
        <AppChart :option="defectOption" height="280px" />
      </div>
      <div class="board-panel">
        <div class="panel-title">派工任务状态</div>
        <AppChart :option="taskOption" height="280px" />
      </div>
    </div>

    <!-- ===== 最近工单 ===== -->
    <div class="page-list list-block">
      <div class="section-title">最近工单</div>
      <el-table :data="summary?.recentOrders" empty-text="暂无数据">
        <el-table-column prop="orderNo" label="工单编号" width="180" />
        <el-table-column prop="productName" label="产品名称" min-width="200" show-overflow-tooltip />
        <el-table-column label="状态" width="120">
          <template #default="{ row }">
            <el-tag :type="productionStatusTag(row.status)" effect="light">
              {{ productionStatusText(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="计划数量" width="120" align="right">
          <template #default="{ row }">{{ fmtQty(row.plannedQty) }}</template>
        </el-table-column>
        <el-table-column label="已完工数量" width="120" align="right">
          <template #default="{ row }">{{ fmtQty(row.completedQty) }}</template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import {
  Tickets,
  Odometer,
  CircleCheckFilled,
  Box,
  Coin,
  Download,
  Upload,
  Clock,
  Refresh
} from '@element-plus/icons-vue'
import AppChart from '@/components/AppChart.vue'
import { dashboardApi } from '@/api'
import { productionStatusText, productionStatusTag } from '@/constants/dict'

/** 轮询间隔（毫秒） */
const POLL_INTERVAL = 15000
/** 图表调色板 */
const PALETTE = ['#0071e3', '#34c759', '#ff9500', '#ff3b30', '#5e5ce6', '#00c7be', '#af52de', '#8e8e93']

const loading = ref(false)
const summary = ref(null)
const board = ref(null)
/** 本次数据刷新成功的本地时刻（不使用后端返回的服务器时间，避免时区偏差） */
const refreshedAt = ref(null)
let timer = null

const fmtQty = v => (v == null ? '-' : Number(v).toFixed(2))

const updatedText = computed(() => {
  if (!refreshedAt.value) return ''
  return '更新于 ' + refreshedAt.value.toLocaleTimeString('zh-CN')
})

const cards = computed(() => {
  const s = summary.value ?? {}
  const b = board.value ?? {}
  return [
    { label: '工单总数', value: s.orderTotal ?? 0, icon: Tickets, color: '#0071e3', tint: 'rgba(0,113,227,0.10)' },
    { label: '生产中工单', value: b.inProgressOrderCount ?? s.orderInProgress ?? 0, icon: Odometer, color: '#ff9500', tint: 'rgba(255,149,0,0.12)' },
    { label: '已完工工单', value: s.orderCompleted ?? 0, icon: CircleCheckFilled, color: '#34c759', tint: 'rgba(52,199,89,0.12)' },
    { label: '物料数', value: s.materialCount ?? 0, icon: Box, color: '#5e5ce6', tint: 'rgba(94,92,230,0.12)' },
    { label: '库存总量', value: fmtQty(b.stockTotalQty ?? s.stockTotalQty ?? 0), icon: Coin, color: '#0071e3', tint: 'rgba(0,113,227,0.10)' },
    { label: '本月入库', value: fmtQty(s.monthInQty ?? 0), icon: Download, color: '#34c759', tint: 'rgba(52,199,89,0.12)' },
    { label: '本月出库', value: fmtQty(s.monthOutQty ?? 0), icon: Upload, color: '#ff3b30', tint: 'rgba(255,59,48,0.12)' },
    { label: '待处理任务', value: b.pendingTaskCount ?? s.pendingTaskCount ?? 0, icon: Clock, color: '#ff9500', tint: 'rgba(255,149,0,0.12)' }
  ]
})

const orderStatusOption = computed(() => ({
  color: PALETTE,
  tooltip: { trigger: 'item' },
  legend: { bottom: 0, icon: 'circle', itemWidth: 8, itemHeight: 8, textStyle: { color: '#606266' } },
  series: [
    {
      type: 'pie',
      radius: ['45%', '68%'],
      center: ['50%', '44%'],
      avoidLabelOverlap: true,
      label: { show: false },
      data: (board.value?.orderStatusDist ?? []).map(i => ({ name: i.name, value: Number(i.value) }))
    }
  ]
}))

const taskOption = computed(() => ({
  color: PALETTE,
  tooltip: { trigger: 'item' },
  legend: { bottom: 0, icon: 'circle', itemWidth: 8, itemHeight: 8, textStyle: { color: '#606266' } },
  series: [
    {
      type: 'pie',
      radius: '62%',
      center: ['50%', '44%'],
      label: { show: false },
      data: (board.value?.taskStatusDist ?? []).map(i => ({ name: i.name, value: Number(i.value) }))
    }
  ]
}))

const outputOption = computed(() => {
  const trend = board.value?.outputTrend ?? []
  return {
    color: [PALETTE[0]],
    tooltip: { trigger: 'axis' },
    grid: { left: 8, right: 16, top: 20, bottom: 8, containLabel: true },
    xAxis: { type: 'category', data: trend.map(i => i.date), axisLine: { lineStyle: { color: '#dcdfe6' } }, axisLabel: { color: '#909399' } },
    yAxis: { type: 'value', splitLine: { lineStyle: { color: '#f0f2f5' } }, axisLabel: { color: '#909399' } },
    series: [
      {
        type: 'line',
        smooth: true,
        symbol: 'circle',
        symbolSize: 5,
        areaStyle: { opacity: 0.12 },
        data: trend.map(i => Number(i.value))
      }
    ]
  }
})

const stockOption = computed(() => {
  const trend = board.value?.stockTrend ?? []
  return {
    color: [PALETTE[1], PALETTE[3]],
    tooltip: { trigger: 'axis' },
    legend: { top: 0, itemWidth: 10, itemHeight: 10, textStyle: { color: '#606266' } },
    grid: { left: 8, right: 16, top: 32, bottom: 8, containLabel: true },
    xAxis: { type: 'category', data: trend.map(i => i.date), axisLine: { lineStyle: { color: '#dcdfe6' } }, axisLabel: { color: '#909399' } },
    yAxis: { type: 'value', splitLine: { lineStyle: { color: '#f0f2f5' } }, axisLabel: { color: '#909399' } },
    series: [
      { name: '入库', type: 'bar', stack: 'flow', data: trend.map(i => Number(i.inQty)) },
      { name: '出库', type: 'bar', stack: 'flow', data: trend.map(i => Number(i.outQty)) }
    ]
  }
})

const qcOption = computed(() => ({
  series: [
    {
      type: 'gauge',
      startAngle: 200,
      endAngle: -20,
      min: 0,
      max: 100,
      radius: '92%',
      center: ['50%', '62%'],
      progress: { show: true, width: 14, itemStyle: { color: PALETTE[1] } },
      axisLine: { lineStyle: { width: 14, color: [[1, '#f0f2f5']] } },
      pointer: { show: false },
      axisTick: { show: false },
      splitLine: { show: false },
      axisLabel: { show: false },
      detail: {
        valueAnimation: true,
        formatter: '{value}%',
        fontSize: 26,
        fontWeight: 600,
        color: '#303133',
        offsetCenter: [0, '-4%']
      },
      data: [{ value: Number(board.value?.qcPassRate ?? 0) }]
    }
  ]
}))

const defectOption = computed(() => {
  const top = (board.value?.defectTop ?? []).slice().reverse()
  return {
    color: [PALETTE[3]],
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: 8, right: 24, top: 12, bottom: 8, containLabel: true },
    xAxis: { type: 'value', splitLine: { lineStyle: { color: '#f0f2f5' } }, axisLabel: { color: '#909399' } },
    yAxis: { type: 'category', data: top.map(i => i.name), axisLine: { show: false }, axisTick: { show: false }, axisLabel: { color: '#606266' } },
    series: [
      {
        type: 'bar',
        barWidth: 12,
        itemStyle: { borderRadius: [0, 6, 6, 0] },
        data: top.map(i => Number(i.value))
      }
    ]
  }
})

async function loadAll() {
  loading.value = true
  try {
    const [s, b] = await Promise.all([dashboardApi.summary(), dashboardApi.board()])
    summary.value = s
    board.value = b
    refreshedAt.value = new Date()
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  loadAll()
  timer = setInterval(loadAll, POLL_INTERVAL)
})

onBeforeUnmount(() => {
  if (timer) {
    clearInterval(timer)
    timer = null
  }
})
</script>

<style scoped>
.dashboard {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.board-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}
.board-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}
.board-actions .el-button + .el-button {
  margin-left: 0;
}
.board-title {
  font-size: 20px;
  font-weight: 600;
  color: var(--app-text);
}
.board-updated {
  margin-left: 10px;
  font-size: 12px;
  font-weight: 400;
  color: var(--app-text-3);
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.stat-card {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 18px 20px;
  background: var(--app-surface);
  border: 1px solid var(--app-border);
  border-radius: var(--app-radius);
  box-shadow: var(--app-shadow-sm);
  transition: box-shadow 0.2s ease, transform 0.2s ease;
}
.stat-card:hover {
  box-shadow: var(--app-shadow);
  transform: translateY(-1px);
}

.stat-icon {
  width: 42px;
  height: 42px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 12px;
  font-size: 21px;
}

.stat-meta {
  min-width: 0;
}
.stat-card .stat-label {
  font-size: 13px;
  font-weight: 500;
  color: var(--app-text-2);
}
.stat-card .stat-value {
  margin-top: 3px;
  font-size: 24px;
  font-weight: 600;
  letter-spacing: -0.02em;
  line-height: 1.15;
  color: var(--app-text);
  font-variant-numeric: tabular-nums;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.chart-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}
.board-panel {
  padding: 16px 18px 10px;
  background: var(--app-surface);
  border: 1px solid var(--app-border);
  border-radius: var(--app-radius);
  box-shadow: var(--app-shadow-sm);
}
.panel-wide {
  grid-column: span 2;
}
.panel-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--app-text);
  margin-bottom: 4px;
}

.list-block {
  margin-top: 0;
}

@media (max-width: 1280px) {
  .stat-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
  .chart-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
@media (max-width: 900px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .chart-grid {
    grid-template-columns: minmax(0, 1fr);
  }
  .panel-wide {
    grid-column: span 1;
  }
}
/* 手机端：标题与操作按钮分行铺满，指标卡单列，图表间距收紧 */
@media (max-width: 640px) {
  .board-head {
    flex-direction: column;
    align-items: stretch;
    gap: 12px;
  }
  .board-actions {
    justify-content: flex-end;
  }
  .board-title {
    font-size: 18px;
  }
  .board-updated {
    display: block;
    margin: 4px 0 0;
  }
  .stat-grid {
    grid-template-columns: minmax(0, 1fr);
    gap: 12px;
  }
  .stat-card {
    padding: 14px 16px;
  }
  .stat-card .stat-value {
    font-size: 22px;
  }
  .chart-grid {
    gap: 12px;
  }
  .board-panel {
    padding: 14px 14px 8px;
  }
}
</style>
