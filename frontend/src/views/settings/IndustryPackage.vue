<template>
  <div>
    <!-- 行业包卡片 -->
    <div v-loading="loading" class="page-list" style="margin-bottom: 16px">
      <el-row :gutter="16">
        <el-col v-for="pkg in packages" :key="pkg.packageCode" :span="12">
          <el-card shadow="never" style="margin-bottom: 16px">
            <template #header>
              <div class="pkg-header">
                <span class="pkg-name">{{ pkg.packageName }}</span>
                <el-tag v-if="pkg.version" size="small" type="info">{{ pkg.version }}</el-tag>
                <el-tag :type="pkg.enabled ? 'success' : 'info'" size="small">
                  {{ pkg.enabled ? '已启用' : '已停用' }}
                </el-tag>
              </div>
            </template>
            <div class="pkg-desc">{{ pkg.description }}</div>
            <div class="pkg-codes">
              <el-tag
                v-for="code in pkg.featureCodes"
                :key="code"
                size="small"
                style="margin: 2px 4px 2px 0"
              >
                {{ code }}
              </el-tag>
            </div>
          </el-card>
        </el-col>
      </el-row>
    </div>

    <!-- 功能开关 -->
    <div class="page-list">
      <div class="section-title">功能开关</div>
      <el-table :data="features" stripe border>
        <el-table-column prop="featureCode" label="功能码" width="220" />
        <el-table-column prop="featureName" label="功能名称" min-width="180" />
        <el-table-column label="状态" width="140">
          <template #default="{ row }">
            <el-switch
              v-model="row.enabled"
              :loading="toggling === row.featureCode"
              @change="onToggle(row)"
            />
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { packageApi } from '@/api'

const packages = ref([])
const features = ref([])
const loading = ref(false)
const toggling = ref('')

async function load() {
  loading.value = true
  try {
    const [pkgs, feats] = await Promise.all([packageApi.packages(), packageApi.features()])
    packages.value = pkgs
    features.value = feats
  } finally {
    loading.value = false
  }
}

async function onToggle(row) {
  toggling.value = row.featureCode
  try {
    await packageApi.toggle({ featureCode: row.featureCode, enabled: row.enabled })
    ElMessage.success('设置成功')
  } catch {
    row.enabled = !row.enabled
  } finally {
    toggling.value = ''
  }
}

onMounted(load)
</script>

<style scoped>
.pkg-header {
  display: flex;
  align-items: center;
  gap: 8px;
}
.pkg-name {
  font-weight: 600;
}
.pkg-desc {
  color: #606266;
  font-size: 13px;
  min-height: 36px;
}
.pkg-codes {
  margin-top: 8px;
}
.section-title {
  font-weight: 600;
  margin-bottom: 12px;
}
</style>
