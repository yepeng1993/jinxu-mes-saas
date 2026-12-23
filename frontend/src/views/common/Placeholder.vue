<template>
  <el-empty :title="title" :description="description" />
</template>

<script setup>
defineProps({
  title: { type: String, default: '页面建设中' },
  description: { type: String, default: '该功能正在开发中，敬请期待' }
})
</script>
