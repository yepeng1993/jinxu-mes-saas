<template>
  <div ref="el" class="app-chart" :style="{ height }"></div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount, watch, nextTick } from 'vue'
import * as echarts from 'echarts'

/**
 * 轻量 ECharts 封装
 * - 传入 option 自动渲染，option 变化时增量更新
 * - 容器尺寸变化自动 resize，卸载时销毁实例
 */
const props = defineProps({
  option: { type: Object, required: true },
  height: { type: String, default: '300px' }
})

const el = ref(null)
let chart = null
let observer = null

function render() {
  if (!chart) return
  chart.setOption(props.option, true)
}

onMounted(() => {
  nextTick(() => {
    if (!el.value) return
    chart = echarts.init(el.value)
    render()
    observer = new ResizeObserver(() => chart && chart.resize())
    observer.observe(el.value)
  })
})

watch(() => props.option, render, { deep: true })

onBeforeUnmount(() => {
  observer && observer.disconnect()
  chart && chart.dispose()
  chart = null
  observer = null
})
</script>

<style scoped>
.app-chart {
  width: 100%;
}
</style>
