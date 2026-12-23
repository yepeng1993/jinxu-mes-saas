<template>
  <el-drawer v-model="visible" :title="title" size="720px" append-to-body>
    <el-tabs v-model="tab" :class="['doc-detail-tabs', { 'is-single': hasDetail !== hasLog }]">
      <el-tab-pane v-if="hasDetail" label="明细" name="detail">
        <div v-loading="loading">
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item
              v-for="(f, i) in fields"
              :key="i"
              :label="f.label"
              :span="f.span || 1"
            >
              {{ display(f.value) }}
            </el-descriptions-item>
          </el-descriptions>

          <template v-if="columns.length">
            <div class="doc-detail-subtitle">明细</div>
            <el-table :data="rows" border size="small">
              <el-table-column v-for="c in columns" :key="c.prop" v-bind="c" />
            </el-table>
          </template>
        </div>
      </el-tab-pane>
      <el-tab-pane v-if="bizType" label="操作日志" name="log">
        <FlowLogTimeline :biz-type="bizType" :biz-id="bizId" />
      </el-tab-pane>
    </el-tabs>
  </el-drawer>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import FlowLogTimeline from './FlowLogTimeline.vue'

/**
 * 单据只读详情抽屉
 * <p>列表页统一挂载方式：行内「详情」按钮 → 打开本抽屉 → 只读展示头字段 + 可选行项目。
 * 传入 bizType/bizId 时，抽屉内以 Tab 形式附加「操作日志」。</p>
 */
const props = defineProps({
  /** 抽屉显隐（v-model） */
  modelValue: { type: Boolean, default: false },
  /** 抽屉标题 */
  title: { type: String, default: '' },
  /** 加载中 */
  loading: { type: Boolean, default: false },
  /** 头部字段，元素形如 { label, value, span } */
  fields: { type: Array, default: () => [] },
  /** 行项目表头，元素形如 { prop, label, width } */
  columns: { type: Array, default: () => [] },
  /** 行项目数据（已是展示用字符串） */
  rows: { type: Array, default: () => [] },
  /** 单据类型编码，取值见 constants/dict.js FLOW_BIZ_TYPE；传入后展示「操作日志」Tab */
  bizType: { type: String, default: '' },
  /** 单据ID，用于加载操作日志 */
  bizId: { type: [Number, String], default: null }
})

const emit = defineEmits(['update:modelValue'])

const visible = computed({
  get: () => props.modelValue,
  set: value => emit('update:modelValue', value)
})

/** 是否存在明细数据（头字段或行项目） */
const hasDetail = computed(() => props.fields.length > 0 || props.columns.length > 0)

/** 是否接入操作日志 */
const hasLog = computed(() => !!props.bizType)

/** 当前 Tab */
const tab = ref('detail')

/** 每次打开都回到默认 Tab：有明细回「明细」，否则回「操作日志」 */
watch(
  () => props.modelValue,
  value => {
    if (value) tab.value = hasDetail.value ? 'detail' : 'log'
  }
)

/**
 * 字段值 → 展示文案
 * <p>空值统一显示「-」。</p>
 * @param {*} v 字段值
 * @returns {*} 展示文案
 */
function display(v) {
  return v === null || v === undefined || v === '' ? '-' : v
}
</script>

<style scoped>
.doc-detail-subtitle {
  font-size: 14px;
  font-weight: bold;
  margin: 16px 0 8px;
}

/* 未接入操作日志时仅有一个「明细」页签，隐藏页签栏避免多余视觉噪音 */
.doc-detail-tabs.is-single :deep(.el-tabs__header) {
  display: none;
}
</style>
