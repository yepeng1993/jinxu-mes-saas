<template>
  <div class="h5-page">
    <!-- 期间切换：左右箭头切上月/下月，不可切到未来月份 -->
    <div class="period-bar">
      <button class="period-arrow" :disabled="loading" @click="shiftMonth(-1)">
        <el-icon><ArrowLeft /></el-icon>
      </button>
      <span class="period-label">{{ periodLabel }}</span>
      <button class="period-arrow" :disabled="loading || !canGoNext" @click="shiftMonth(1)">
        <el-icon><ArrowRight /></el-icon>
      </button>
    </div>

    <!-- 主视觉：本月金额大卡片 -->
    <div class="wage-hero">
      <div class="wage-hero-label">本月计件工资</div>
      <div class="wage-hero-amount">
        <span class="wage-hero-symbol">¥</span>
        <span class="wage-hero-number">{{ formatMoney(wage.totalAmount) }}</span>
      </div>
      <div class="wage-hero-meta">
        <span>计件数量合计 {{ formatQty(wage.totalFinishQty) }}</span>
        <span class="wage-hero-dot">·</span>
        <span>记录 {{ wage.recordCount ?? 0 }} 条</span>
      </div>
    </div>

    <div class="wage-section-title">计件明细</div>

    <el-skeleton v-if="loading" :rows="3" animated />
    <el-empty v-else-if="!items.length" description="本月暂无计件工资" />
    <div v-else class="wage-items">
      <div v-for="item in items" :key="item.id" class="wage-item">
        <div class="wage-item-main">
          <div class="wage-item-title">
            <span class="wage-item-order">{{ item.orderNo || '—' }}</span>
            <span class="wage-item-sep">·</span>
            <span class="wage-item-process">{{ item.processName || '—' }}</span>
          </div>
          <div class="wage-item-sub">{{ formatQty(item.finishQty) }} × ¥{{ formatMoney(item.unitPrice) }}</div>
        </div>
        <div class="wage-item-amount">¥{{ formatMoney(item.amount) }}</div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ArrowLeft, ArrowRight } from '@element-plus/icons-vue'
import { pdaApi } from '@/api'

/** 期间格式 yyyy-MM */
const PERIOD_PATTERN = /^(\d{4})-(\d{2})$/

/** 取当前月（yyyy-MM） */
function currentPeriod() {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`
}

const loading = ref(false)
const period = ref(currentPeriod())
const wage = ref({ totalAmount: 0, totalFinishQty: 0, recordCount: 0, items: [] })

const items = computed(() => wage.value.items || [])

/** 期间展示文案，如「2026年11月」 */
const periodLabel = computed(() => {
  const m = PERIOD_PATTERN.exec(period.value)
  return m ? `${m[1]}年${Number(m[2])}月` : period.value
})

/** 是否可切到下月（不可超过当前月） */
const canGoNext = computed(() => period.value < currentPeriod())

/** 加载本月计件工资；错误提示由请求封装统一弹出 */
async function loadWage() {
  loading.value = true
  try {
    const data = await pdaApi.myWage(period.value)
    wage.value = data || { totalAmount: 0, totalFinishQty: 0, recordCount: 0, items: [] }
  } catch {
    // 拦截器已弹出错误提示，这里保持页面结构
  } finally {
    loading.value = false
  }
}

/** 按偏移量切换月份（delta=-1 上月，+1 下月），禁止切到未来月份 */
function shiftMonth(delta) {
  const [year, month] = period.value.split('-').map(Number)
  const target = new Date(year, month - 1 + delta, 1)
  const next = `${target.getFullYear()}-${String(target.getMonth() + 1).padStart(2, '0')}`
  if (next > currentPeriod()) {
    return
  }
  period.value = next
  loadWage()
}

/** 金额格式化：千分位 + 保留 2 位 */
function formatMoney(value) {
  const num = Number(value)
  if (!Number.isFinite(num)) {
    return '0.00'
  }
  return num.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

/** 数量格式化：千分位，最多 2 位小数 */
function formatQty(value) {
  const num = Number(value)
  if (!Number.isFinite(num)) {
    return '0'
  }
  return num.toLocaleString('zh-CN', { maximumFractionDigits: 2 })
}

onMounted(loadWage)
</script>

<style scoped>
/* 期间切换 */
.period-bar {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12px;
  padding: 4px 0 14px;
}
.period-label {
  min-width: 120px;
  text-align: center;
  font-size: 17px;
  font-weight: 600;
  color: var(--app-text);
  letter-spacing: -0.01em;
}
.period-arrow {
  width: 36px;
  height: 36px;
  border: none;
  border-radius: 50%;
  background: #fff;
  color: var(--app-blue);
  font-size: 16px;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.08);
  cursor: pointer;
}
.period-arrow:disabled {
  color: var(--app-text-3);
  opacity: 0.4;
  cursor: not-allowed;
}

/* 主视觉金额卡片 */
.wage-hero {
  background: linear-gradient(135deg, #2b6cf6 0%, #0071e3 55%, #0a84ff 100%);
  border-radius: 22px;
  padding: 26px 22px 22px;
  color: #fff;
  box-shadow: 0 12px 30px rgba(0, 113, 227, 0.28);
}
.wage-hero-label {
  font-size: 13px;
  font-weight: 500;
  opacity: 0.85;
}
.wage-hero-amount {
  margin-top: 8px;
  display: flex;
  align-items: baseline;
}
.wage-hero-symbol {
  font-size: 22px;
  font-weight: 600;
  margin-right: 2px;
}
.wage-hero-number {
  font-size: 42px;
  font-weight: 700;
  letter-spacing: -0.02em;
  font-variant-numeric: tabular-nums;
  font-feature-settings: 'tnum';
  line-height: 1.1;
}
.wage-hero-meta {
  margin-top: 14px;
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  opacity: 0.9;
}
.wage-hero-dot {
  opacity: 0.6;
}

/* 明细 */
.wage-section-title {
  margin: 20px 4px 10px;
  font-size: 14px;
  font-weight: 600;
  color: var(--app-text-2);
}
.wage-items {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.wage-item {
  background: #fff;
  border-radius: 16px;
  padding: 14px 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.05);
}
.wage-item-main {
  min-width: 0;
  flex: 1;
}
.wage-item-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 15px;
  font-weight: 600;
  color: var(--app-text);
}
.wage-item-order {
  color: var(--app-blue);
}
.wage-item-sep {
  color: var(--app-text-3);
  font-weight: 400;
}
.wage-item-process {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.wage-item-sub {
  margin-top: 6px;
  font-size: 12.5px;
  color: var(--app-text-3);
  font-variant-numeric: tabular-nums;
}
.wage-item-amount {
  font-size: 17px;
  font-weight: 700;
  color: var(--app-text);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}
</style>
