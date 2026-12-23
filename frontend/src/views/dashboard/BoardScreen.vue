<template>
  <div
    v-loading="loading"
    class="screen"
    :class="isLight ? 'theme-light' : 'theme-dark'"
    :element-loading-background="isLight ? 'rgba(246,248,252,0.72)' : 'rgba(6,10,20,0.72)'"
  >
    <!-- 背景光晕 + 细网格（纯装饰） -->
    <div class="screen-bg" aria-hidden="true"></div>

    <!-- 1920×1080 设计稿舞台：整体等比缩放，保证任意分辨率下版式一致 -->
    <div class="screen-stage" :style="stageStyle">
      <!-- ===== 顶栏 ===== -->
      <header class="head">
        <div class="head-left">
          <div class="logo">金</div>
          <div class="titles">
            <h1>金序 MES</h1>
            <p>智能制造数据大屏</p>
          </div>
        </div>

        <div class="head-center">
          <div class="clock">{{ clock.time }}</div>
          <div class="date">{{ clock.date }}</div>
        </div>

        <div class="head-right">
          <button
            type="button"
            class="theme-toggle"
            :title="isLight ? '切换到深色模式' : '切换到浅色模式'"
            :aria-label="isLight ? '切换到深色模式' : '切换到浅色模式'"
            :aria-pressed="isLight"
            @click="toggleTheme"
          >
            <!-- key 绑定主题，切换时重挂载以重放图标动效 -->
            <component :is="isLight ? Moon : Sunny" :key="theme" class="theme-icon" />
          </button>
          <div class="meta">
            <span class="dot"></span>
            <span>{{ updatedText }}</span>
          </div>
          <button type="button" class="exit" @click="exit">退出大屏</button>
        </div>
      </header>

      <!-- ===== KPI 指标 ===== -->
      <section class="kpi-row">
        <div v-for="k in kpis" :key="k.label" class="kpi" :style="{ '--k': k.color }">
          <div class="kpi-label">{{ k.label }}</div>
          <div class="kpi-value">{{ k.value }}</div>
        </div>
      </section>

      <!-- ===== 图表矩阵 ===== -->
      <section class="grid">
        <div class="panel span-3">
          <div class="panel-head"><span class="panel-accent"></span><span class="panel-title">工单状态分布</span></div>
          <AppChart :option="orderStatusOption" height="100%" />
        </div>
        <div class="panel span-6">
          <div class="panel-head"><span class="panel-accent"></span><span class="panel-title">近 30 天完工产量趋势</span></div>
          <AppChart :option="outputOption" height="100%" />
        </div>
        <div class="panel span-3">
          <div class="panel-head"><span class="panel-accent"></span><span class="panel-title">质检合格率</span></div>
          <AppChart :option="qcOption" height="100%" />
        </div>

        <div class="panel span-6">
          <div class="panel-head"><span class="panel-accent"></span><span class="panel-title">近 30 天出入库趋势</span></div>
          <AppChart :option="stockOption" height="100%" />
        </div>
        <div class="panel span-3">
          <div class="panel-head"><span class="panel-accent"></span><span class="panel-title">不良原因 TOP</span></div>
          <AppChart :option="defectOption" height="100%" />
        </div>
        <div class="panel span-3">
          <div class="panel-head"><span class="panel-accent"></span><span class="panel-title">派工任务状态</span></div>
          <AppChart :option="taskOption" height="100%" />
        </div>

        <div class="panel span-4">
          <div class="panel-head"><span class="panel-accent"></span><span class="panel-title">成本构成</span></div>
          <AppChart :option="costOption" height="100%" />
        </div>
        <div class="panel span-4">
          <div class="panel-head"><span class="panel-accent"></span><span class="panel-title">库存 TOP10</span></div>
          <AppChart :option="stockTopOption" height="100%" />
        </div>
        <div class="panel span-4">
          <div class="panel-head"><span class="panel-accent"></span><span class="panel-title">本月产品达成率</span></div>
          <AppChart :option="achieveOption" height="100%" />
        </div>
      </section>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { Sunny, Moon } from '@element-plus/icons-vue'
import AppChart from '@/components/AppChart.vue'
import { dashboardApi, reportApi, orderCostApi } from '@/api'

/** 看板轮询间隔（毫秒） */
const POLL_BOARD = 15000
/** 业务报表轮询间隔（毫秒，数据量大、变化慢，放慢频率） */
const POLL_BIZ = 60000
/** 大屏设计稿尺寸：版式按 1920×1080 固定，再按窗口等比缩放，避免不同分辨率下面板被压扁、图表溢出 */
const DESIGN_W = 1920
const DESIGN_H = 1080
/** 主题本地存储键 */
const THEME_KEY = 'mes-screen-theme'

const router = useRouter()
const loading = ref(false)
const board = ref(null)
/** 业务报表聚合数据（成本 / 毛利 / 库存 / 达成率） */
const biz = ref({
  revenue: 0,
  grossProfit: 0,
  cost: { material: 0, outsource: 0, labor: 0, overhead: 0 },
  stockTop: [],
  achieve: [],
  planTotal: 0,
  finishedTotal: 0
})
const clock = ref({ time: '', date: '' })
/** 本次看板数据刷新成功的本地时刻（不使用后端返回的服务器时间，避免时区偏差） */
const refreshedAt = ref(null)

let boardTimer = null
let bizTimer = null
let clockTimer = null

/* ---------------- 主题 ---------------- */
const theme = ref('dark')
const isLight = computed(() => theme.value === 'light')

function readSavedTheme() {
  const saved = localStorage.getItem(THEME_KEY)
  if (saved === 'light' || saved === 'dark') theme.value = saved
}
function setTheme(t) {
  theme.value = t
  localStorage.setItem(THEME_KEY, t)
}
/** 在深色 / 浅色之间切换（供太阳-月亮按钮调用） */
function toggleTheme() {
  setTheme(isLight.value ? 'dark' : 'light')
}
readSavedTheme()

/**
 * 图表主题令牌：黑白两套统一走这里，保证 ECharts 配色随主题联动
 */
const CT = computed(() =>
  isLight.value
    ? {
        palette: ['#2f6df6', '#12a594', '#e08a00', '#e5484d', '#7c5cf0', '#0891b2', '#db2777', '#64748b'],
        axis: '#5b6b84',
        axisLine: 'rgba(23,42,80,0.16)',
        split: 'rgba(23,42,80,0.09)',
        weak: 'rgba(23,42,80,0.10)',
        strong: '#14203a',
        panelSolid: '#ffffff',
        tooltipBg: 'rgba(255,255,255,0.98)',
        tooltipBorder: 'rgba(23,42,80,0.12)',
        tooltipText: '#14203a',
        tooltipShadow: '0 10px 28px rgba(23,42,80,0.14)'
      }
    : {
        palette: ['#5b9dff', '#2fd6b6', '#f7b955', '#ff6b81', '#a78bfa', '#38bdf8', '#f472b6', '#8fa3c0'],
        axis: '#8ba6cc',
        axisLine: 'rgba(140,175,225,0.22)',
        split: 'rgba(255,255,255,0.07)',
        weak: 'rgba(255,255,255,0.10)',
        strong: '#eaf4ff',
        panelSolid: '#0d1526',
        tooltipBg: 'rgba(12,20,36,0.96)',
        tooltipBorder: 'rgba(90,150,230,0.30)',
        tooltipText: '#eaf4ff',
        tooltipShadow: '0 10px 28px rgba(0,0,0,0.40)'
      }
)

/* ---------------- 通用工具 ---------------- */
const num = v => {
  const n = Number(v)
  return Number.isFinite(n) ? n : 0
}

/** 数量：保留 2 位小数 */
const fmtQty = v => (v == null ? '-' : Number(v).toFixed(2))

/** 金额：按量级显示 万 / 亿 */
function fmtMoney(v) {
  const n = num(v)
  if (n === 0) return '0'
  const abs = Math.abs(n)
  if (abs >= 1e8) return (n / 1e8).toFixed(2) + '亿'
  if (abs >= 1e4) return (n / 1e4).toFixed(2) + '万'
  return n.toLocaleString('zh-CN', { maximumFractionDigits: 2 })
}

/** #rrggbb → rgba(r,g,b,a)，用于渐变透明度 */
function hexA(hex, a) {
  const n = parseInt(hex.replace('#', ''), 16)
  return `rgba(${(n >> 16) & 255},${(n >> 8) & 255},${n & 255},${a})`
}

/** 当前月份（yyyy-MM） */
function currentPeriod() {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`
}

const updatedText = computed(() => {
  if (!refreshedAt.value) return '等待数据'
  return '更新于 ' + refreshedAt.value.toLocaleTimeString('zh-CN', { hour12: false })
})

/* ---------------- ECharts 公共片段 ---------------- */
function tooltip(extra = {}) {
  const t = CT.value
  return {
    backgroundColor: t.tooltipBg,
    borderColor: t.tooltipBorder,
    borderWidth: 1,
    padding: [8, 12],
    textStyle: { color: t.tooltipText, fontSize: 12 },
    extraCssText: `border-radius:10px;box-shadow:${t.tooltipShadow};`,
    ...extra
  }
}

function legendBottom(t) {
  return {
    bottom: 0,
    left: 'center',
    icon: 'circle',
    itemWidth: 8,
    itemHeight: 8,
    itemGap: 16,
    textStyle: { color: t.axis, fontSize: 12 }
  }
}

function legendTop(t) {
  return {
    top: 0,
    right: 0,
    icon: 'roundRect',
    itemWidth: 10,
    itemHeight: 10,
    itemGap: 16,
    textStyle: { color: t.axis, fontSize: 12 }
  }
}

function axisCategory(t, data, fontSize = 11) {
  return {
    type: 'category',
    data,
    boundaryGap: true,
    axisLine: { lineStyle: { color: t.axisLine } },
    axisTick: { show: false },
    axisLabel: { color: t.axis, fontSize, margin: 10, hideOverlap: true }
  }
}

function axisValue(t, fontSize = 11) {
  return {
    type: 'value',
    axisLine: { show: false },
    axisTick: { show: false },
    splitLine: { lineStyle: { color: t.split, type: 'dashed' } },
    axisLabel: { color: t.axis, fontSize }
  }
}

/** 横向条形图（带渐变、圆角、右端数值） */
function horizontalBar(t, rows, color) {
  return {
    color: [color],
    tooltip: tooltip({ trigger: 'axis', axisPointer: { type: 'shadow', shadowStyle: { color: t.weak } } }),
    grid: { left: 12, right: 34, top: 10, bottom: 6, containLabel: true },
    xAxis: axisValue(t),
    yAxis: {
      type: 'category',
      data: rows.map(i => i.name),
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: t.axis, fontSize: 11 }
    },
    series: [
      {
        type: 'bar',
        barWidth: 12,
        itemStyle: {
          borderRadius: [0, 6, 6, 0],
          color: {
            type: 'linear',
            x: 0,
            y: 0,
            x2: 1,
            y2: 0,
            colorStops: [
              { offset: 0, color: hexA(color, 0.5) },
              { offset: 1, color }
            ]
          }
        },
        label: { show: true, position: 'right', color: t.axis, fontSize: 11 },
        data: rows.map(i => Number(i.value))
      }
    ]
  }
}

/** 环形图（分段留白 + 圆角） */
function donut(t, data, { radius = ['48%', '72%'], center = ['50%', '45%'], money = false } = {}) {
  return {
    color: t.palette,
    tooltip: tooltip({
      trigger: 'item',
      valueFormatter: v => (money ? fmtMoney(v) : v)
    }),
    legend: legendBottom(t),
    series: [
      {
        type: 'pie',
        radius,
        center,
        itemStyle: { borderColor: t.panelSolid, borderWidth: 2, borderRadius: 6 },
        label: { show: false },
        labelLine: { show: false },
        data
      }
    ]
  }
}

/* ---------------- KPI ---------------- */
const achieveRate = computed(() => {
  const { planTotal, finishedTotal } = biz.value
  return planTotal > 0 ? (finishedTotal / planTotal) * 100 : 0
})

const kpis = computed(() => {
  const b = board.value ?? {}
  const z = biz.value
  const p = CT.value.palette
  return [
    { label: '生产中工单', value: b.inProgressOrderCount ?? 0, color: p[0] },
    { label: '待处理任务', value: b.pendingTaskCount ?? 0, color: p[2] },
    { label: '任务进行中', value: b.processingTaskCount ?? 0, color: p[5] },
    { label: '库存总量', value: fmtQty(b.stockTotalQty ?? 0), color: p[1] },
    { label: '质检合格率', value: (b.qcPassRate ?? 0) + '%', color: p[3] },
    { label: '本月产值', value: fmtMoney(z.revenue), color: p[6] },
    { label: '本月毛利', value: fmtMoney(z.grossProfit), color: p[1] },
    { label: '平均达成率', value: achieveRate.value.toFixed(1) + '%', color: p[4] }
  ]
})

/* ---------------- 图表 option ---------------- */
const orderStatusOption = computed(() => {
  const t = CT.value
  const data = (board.value?.orderStatusDist ?? []).map(i => ({ name: i.name, value: Number(i.value) }))
  return donut(t, data)
})

const taskOption = computed(() => {
  const t = CT.value
  const data = (board.value?.taskStatusDist ?? []).map(i => ({ name: i.name, value: Number(i.value) }))
  return donut(t, data, { radius: ['52%', '74%'] })
})

const costOption = computed(() => {
  const t = CT.value
  const c = biz.value.cost
  const data = [
    { name: '材料', value: num(c.material) },
    { name: '外协', value: num(c.outsource) },
    { name: '人工', value: num(c.labor) },
    { name: '制造费用', value: num(c.overhead) }
  ]
  return donut(t, data, { money: true })
})

const outputOption = computed(() => {
  const t = CT.value
  const trend = board.value?.outputTrend ?? []
  const c = t.palette[0]
  return {
    color: [c],
    tooltip: tooltip({ trigger: 'axis' }),
    grid: { left: 16, right: 24, top: 18, bottom: 8, containLabel: true },
    xAxis: { ...axisCategory(t, trend.map(i => i.date)), boundaryGap: false },
    yAxis: axisValue(t),
    series: [
      {
        type: 'line',
        smooth: true,
        showSymbol: false,
        symbol: 'circle',
        symbolSize: 6,
        lineStyle: { width: 3, shadowBlur: 12, shadowColor: hexA(c, 0.35) },
        areaStyle: {
          color: {
            type: 'linear',
            x: 0,
            y: 0,
            x2: 0,
            y2: 1,
            colorStops: [
              { offset: 0, color: hexA(c, 0.3) },
              { offset: 1, color: hexA(c, 0) }
            ]
          }
        },
        data: trend.map(i => Number(i.value))
      }
    ]
  }
})

const stockOption = computed(() => {
  const t = CT.value
  const trend = board.value?.stockTrend ?? []
  return {
    color: [t.palette[1], t.palette[2]],
    tooltip: tooltip({ trigger: 'axis', axisPointer: { type: 'shadow', shadowStyle: { color: t.weak } } }),
    legend: legendTop(t),
    grid: { left: 16, right: 24, top: 38, bottom: 8, containLabel: true },
    xAxis: axisCategory(t, trend.map(i => i.date)),
    yAxis: axisValue(t),
    series: [
      { name: '入库', type: 'bar', stack: 'flow', barMaxWidth: 22, data: trend.map(i => Number(i.inQty)) },
      {
        name: '出库',
        type: 'bar',
        stack: 'flow',
        barMaxWidth: 22,
        itemStyle: { borderRadius: [4, 4, 0, 0] },
        data: trend.map(i => Number(i.outQty))
      }
    ]
  }
})

const qcOption = computed(() => {
  const t = CT.value
  const v = Number(board.value?.qcPassRate ?? 0)
  return {
    series: [
      {
        type: 'gauge',
        startAngle: 210,
        endAngle: -30,
        min: 0,
        max: 100,
        radius: '90%',
        center: ['50%', '58%'],
        progress: {
          show: true,
          width: 14,
          roundCap: true,
          itemStyle: {
            color: {
              type: 'linear',
              x: 0,
              y: 0,
              x2: 1,
              y2: 0,
              colorStops: [
                { offset: 0, color: t.palette[1] },
                { offset: 1, color: t.palette[0] }
              ]
            }
          }
        },
        axisLine: { roundCap: true, lineStyle: { width: 14, color: [[1, t.weak]] } },
        pointer: { show: false },
        axisTick: { show: false },
        splitLine: { show: false },
        axisLabel: { show: false },
        anchor: { show: false },
        title: { show: false },
        detail: {
          valueAnimation: true,
          offsetCenter: [0, '0%'],
          formatter: val => `{v|${val}}{u|%}`,
          rich: {
            v: { fontSize: 34, fontWeight: 800, color: t.strong },
            u: { fontSize: 15, fontWeight: 600, color: t.axis, padding: [0, 0, 0, 2] }
          }
        },
        data: [{ value: v }]
      }
    ]
  }
})

const defectOption = computed(() => {
  const t = CT.value
  const top = (board.value?.defectTop ?? []).slice().reverse()
  return horizontalBar(t, top, t.palette[3])
})

const stockTopOption = computed(() => {
  const t = CT.value
  const top = biz.value.stockTop.slice().reverse()
  return horizontalBar(t, top, t.palette[1])
})

const achieveOption = computed(() => {
  const t = CT.value
  const rows = biz.value.achieve.slice().reverse()
  return {
    color: [t.palette[4], t.palette[1]],
    tooltip: tooltip({ trigger: 'axis', axisPointer: { type: 'shadow', shadowStyle: { color: t.weak } } }),
    legend: legendTop(t),
    grid: { left: 12, right: 34, top: 34, bottom: 6, containLabel: true },
    xAxis: axisValue(t),
    yAxis: {
      type: 'category',
      data: rows.map(i => i.name),
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: t.axis, fontSize: 11 }
    },
    series: [
      {
        name: '计划',
        type: 'bar',
        barWidth: 8,
        barGap: '30%',
        itemStyle: { borderRadius: [0, 4, 4, 0] },
        data: rows.map(i => Number(i.plan))
      },
      {
        name: '完工',
        type: 'bar',
        barWidth: 8,
        itemStyle: { borderRadius: [0, 4, 4, 0] },
        data: rows.map(i => Number(i.finished))
      }
    ]
  }
})

/* ---------------- 数据加载 ---------------- */
const scale = ref(1)
const stageStyle = computed(() => ({ transform: `scale(${scale.value})` }))

function calcScale() {
  scale.value = Math.min(window.innerWidth / DESIGN_W, window.innerHeight / DESIGN_H)
}

async function loadBoard() {
  loading.value = true
  try {
    board.value = await dashboardApi.board()
    refreshedAt.value = new Date()
  } finally {
    loading.value = false
  }
}

/** 拉取业务报表并做前端轻量聚合（单项失败不影响其他） */
async function loadBiz() {
  const period = currentPeriod()
  const [costRows, stockRows, prodRows] = await Promise.all([
    orderCostApi.grossProfit().catch(() => []),
    reportApi.stock().catch(() => []),
    reportApi.production({ period }).catch(() => [])
  ])
  const costList = Array.isArray(costRows) ? costRows : []
  const stockList = Array.isArray(stockRows) ? stockRows : []
  const prodList = Array.isArray(prodRows) ? prodRows : []

  // 成本 / 毛利汇总
  const cost = { material: 0, outsource: 0, labor: 0, overhead: 0 }
  let revenue = 0
  let grossProfit = 0
  for (const r of costList) {
    cost.material += num(r.materialCost)
    cost.outsource += num(r.outsourceCost)
    cost.labor += num(r.laborCost)
    cost.overhead += num(r.mfgOverhead)
    revenue += num(r.revenue)
    grossProfit += num(r.grossProfit)
  }

  // 库存 TOP10：按物料名称汇总
  const stockMap = new Map()
  for (const r of stockList) {
    const key = r.materialName || r.materialCode || '未知'
    stockMap.set(key, (stockMap.get(key) || 0) + num(r.quantity))
  }
  const stockTop = [...stockMap.entries()]
    .map(([name, value]) => ({ name, value }))
    .sort((a, b) => b.value - a.value)
    .slice(0, 10)

  // 产品达成率：按产品汇总本月计划 / 完工
  const prodMap = new Map()
  for (const r of prodList) {
    const key = r.productName || r.orderNo || '未知'
    const cur = prodMap.get(key) || { plan: 0, finished: 0 }
    cur.plan += num(r.planQuantity)
    cur.finished += num(r.finishedQty)
    prodMap.set(key, cur)
  }
  const achieveAll = [...prodMap.entries()].map(([name, v]) => ({ name, ...v }))
  achieveAll.sort((a, b) => b.plan - a.plan)
  const planTotal = achieveAll.reduce((s, i) => s + i.plan, 0)
  const finishedTotal = achieveAll.reduce((s, i) => s + i.finished, 0)

  biz.value = {
    revenue,
    grossProfit,
    cost,
    stockTop,
    achieve: achieveAll.slice(0, 8),
    planTotal,
    finishedTotal
  }
}

function tickClock() {
  const d = new Date()
  clock.value = {
    time: d.toLocaleTimeString('zh-CN', { hour12: false }),
    date: d.toLocaleDateString('zh-CN', {
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      weekday: 'long'
    })
  }
}

function exit() {
  if (window.opener && !window.opener.closed) {
    window.close()
  } else {
    router.push('/dashboard')
  }
}

onMounted(() => {
  calcScale()
  window.addEventListener('resize', calcScale)
  tickClock()
  loadBoard()
  loadBiz()
  clockTimer = setInterval(tickClock, 1000)
  boardTimer = setInterval(loadBoard, POLL_BOARD)
  bizTimer = setInterval(loadBiz, POLL_BIZ)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', calcScale)
  clearInterval(clockTimer)
  clearInterval(boardTimer)
  clearInterval(bizTimer)
  clockTimer = null
  boardTimer = null
  bizTimer = null
})
</script>

<style scoped>
/* ============ 主题变量：黑 / 白 两套 ============ */
.screen {
  position: fixed;
  inset: 0;
  z-index: 10;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  background: var(--bg);
  color: var(--text);
  font-variant-numeric: tabular-nums;
  transition: background 0.35s ease, color 0.35s ease;
}

.screen.theme-dark {
  --bg: #070b14;
  --glow: radial-gradient(900px 480px at 16% -10%, rgba(70, 130, 255, 0.22), transparent 62%),
    radial-gradient(900px 520px at 88% 112%, rgba(24, 190, 170, 0.16), transparent 60%);
  --text: #e9f1ff;
  --text-2: #9db2d4;
  --text-3: #6d82a6;
  --surface: rgba(255, 255, 255, 0.035);
  --border: rgba(120, 160, 220, 0.14);
  --border-strong: rgba(120, 160, 220, 0.26);
  --accent: #5b9dff;
  --accent-soft: rgba(91, 157, 255, 0.18);
  --shadow: 0 10px 30px rgba(0, 0, 0, 0.35);
  --grid-line: rgba(255, 255, 255, 0.045);
}

.screen.theme-light {
  --bg: #eef2f9;
  --glow: radial-gradient(900px 480px at 14% -12%, rgba(70, 130, 255, 0.16), transparent 60%),
    radial-gradient(900px 520px at 90% 112%, rgba(24, 190, 170, 0.14), transparent 60%);
  --text: #14203a;
  --text-2: #53617c;
  --text-3: #7a879e;
  --surface: #ffffff;
  --border: rgba(23, 42, 80, 0.1);
  --border-strong: rgba(23, 42, 80, 0.2);
  --accent: #2f6df6;
  --accent-soft: rgba(47, 109, 246, 0.14);
  --shadow: 0 10px 26px rgba(23, 42, 80, 0.08);
  --grid-line: rgba(23, 42, 80, 0.05);
}

/* 背景装饰层 */
.screen-bg {
  position: absolute;
  inset: 0;
  background: var(--glow);
  pointer-events: none;
}
.screen-bg::after {
  content: '';
  position: absolute;
  inset: 0;
  background-image: linear-gradient(var(--grid-line) 1px, transparent 1px),
    linear-gradient(90deg, var(--grid-line) 1px, transparent 1px);
  background-size: 48px 48px;
  -webkit-mask-image: radial-gradient(circle at 50% 38%, #000 30%, transparent 86%);
  mask-image: radial-gradient(circle at 50% 38%, #000 30%, transparent 86%);
}

/* 舞台：固定设计稿尺寸，由 JS 计算 scale 等比缩放 */
.screen-stage {
  position: relative;
  flex: none;
  width: 1920px;
  height: 1080px;
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 20px 28px 24px;
  transform-origin: center center;
}

/* ============ 顶栏 ============ */
.head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 62px;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--border);
}
.head-left {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 320px;
}
.logo {
  width: 42px;
  height: 42px;
  border-radius: 12px;
  display: grid;
  place-items: center;
  font-size: 19px;
  font-weight: 800;
  /* 系统图标统一画法：深海军蓝渐变底 + 香槟金汉字（令牌见 styles/global.scss） */
  color: var(--brand-gold);
  background: linear-gradient(140deg, var(--brand-navy-1) 0%, var(--brand-navy-2) 100%);
  border: 1px solid rgba(255, 255, 255, 0.09);
  box-shadow: 0 8px 20px rgba(8, 18, 36, 0.4), inset 0 1px 0 rgba(255, 255, 255, 0.13);
}
.titles h1 {
  margin: 0;
  font-size: 20px;
  font-weight: 700;
  letter-spacing: 0.05em;
}
.titles p {
  margin: 3px 0 0;
  font-size: 11px;
  letter-spacing: 0.28em;
  color: var(--text-3);
}
.head-center {
  text-align: center;
}
.clock {
  font-size: 30px;
  font-weight: 700;
  line-height: 1;
  letter-spacing: 0.06em;
  color: var(--text);
}
.date {
  margin-top: 7px;
  font-size: 12px;
  letter-spacing: 0.12em;
  color: var(--text-3);
}
.head-right {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 14px;
  min-width: 320px;
}

.theme-toggle {
  display: grid;
  place-items: center;
  width: 38px;
  height: 38px;
  padding: 0;
  border: 1px solid var(--border);
  border-radius: 11px;
  background: var(--surface);
  color: var(--text-2);
  font-size: 18px;
  cursor: pointer;
  transition: color 0.25s ease, border-color 0.25s ease, box-shadow 0.25s ease,
    transform 0.25s ease;
}
.theme-toggle:hover {
  color: var(--accent);
  border-color: var(--border-strong);
  box-shadow: 0 0 0 4px var(--accent-soft);
  transform: translateY(-1px);
}
.theme-toggle:active {
  transform: translateY(0);
}
/* Element Plus 图标是 svg，显式给定尺寸避免撑满按钮 */
.theme-icon {
  width: 20px;
  height: 20px;
  animation: theme-icon-in 0.35s cubic-bezier(0.22, 1, 0.36, 1);
}
@keyframes theme-icon-in {
  from {
    transform: rotate(-90deg) scale(0.4);
    opacity: 0;
  }
  to {
    transform: rotate(0deg) scale(1);
    opacity: 1;
  }
}

.meta {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  color: var(--text-3);
}
.meta .dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #22c55e;
  box-shadow: 0 0 8px rgba(34, 197, 94, 0.8);
}
.exit {
  padding: 8px 16px;
  border: 1px solid var(--border-strong);
  border-radius: 10px;
  background: transparent;
  color: var(--text-2);
  font-size: 12.5px;
  cursor: pointer;
  transition: color 0.2s ease, border-color 0.2s ease;
}
.exit:hover {
  color: var(--text);
  border-color: var(--accent);
}

/* ============ KPI ============ */
.kpi-row {
  display: grid;
  grid-template-columns: repeat(8, minmax(0, 1fr));
  gap: 14px;
}
.kpi {
  position: relative;
  padding: 15px 18px 14px;
  border-radius: 14px;
  background: var(--surface);
  border: 1px solid var(--border);
  box-shadow: var(--shadow);
  overflow: hidden;
  transition: background 0.35s ease, border-color 0.35s ease;
}
.kpi::before {
  content: '';
  position: absolute;
  left: 0;
  top: 14px;
  bottom: 14px;
  width: 3px;
  border-radius: 0 3px 3px 0;
  background: var(--k);
}
.kpi-label {
  font-size: 12.5px;
  letter-spacing: 0.04em;
  color: var(--text-2);
}
.kpi-value {
  margin-top: 9px;
  font-size: 26px;
  font-weight: 700;
  line-height: 1;
  color: var(--text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

/* ============ 图表矩阵 ============ */
.grid {
  flex: 1;
  min-height: 0;
  display: grid;
  grid-template-columns: repeat(12, minmax(0, 1fr));
  grid-auto-rows: minmax(0, 1fr);
  gap: 14px;
}
.panel {
  display: flex;
  flex-direction: column;
  min-height: 0;
  padding: 14px 16px 10px;
  border-radius: 16px;
  background: var(--surface);
  border: 1px solid var(--border);
  box-shadow: var(--shadow);
  transition: background 0.35s ease, border-color 0.35s ease;
}
.panel-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}
.panel-accent {
  width: 3px;
  height: 14px;
  border-radius: 2px;
  background: var(--accent);
}
.panel-title {
  font-size: 14px;
  font-weight: 600;
  letter-spacing: 0.02em;
  color: var(--text);
}
.panel :deep(.app-chart) {
  flex: 1;
  min-height: 0;
}

.span-3 {
  grid-column: span 3;
}
.span-4 {
  grid-column: span 4;
}
.span-6 {
  grid-column: span 6;
}
</style>
