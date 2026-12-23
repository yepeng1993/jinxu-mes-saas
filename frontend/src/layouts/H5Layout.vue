<template>
  <div class="h5-layout">
    <header class="h5-header">
      <span class="h5-header-title">{{ pageTitle }}</span>
      <span class="h5-header-user">{{ userName }}</span>
      <!-- 手动切离线：无网络或网络不稳时，可主动进入离线模式，写操作全部本地暂存 -->
      <el-tag
        class="h5-header-offline"
        :type="offline.forceOffline ? 'warning' : 'info'"
        size="small"
        effect="plain"
        @click="toggleOffline"
      >
        {{ offline.forceOffline ? '离线' : '在线' }}
      </el-tag>
      <el-icon class="h5-header-action" @click="handleLogout"><SwitchButton /></el-icon>
    </header>
    <!-- 离线状态条：手动离线 / 有待传 / 有冲突时提示，可重试冲突 -->
    <div
      v-if="offline.forceOffline || offline.pendingCount > 0 || offline.conflictCount > 0"
      class="h5-offline-bar"
    >
      <el-icon><WarningFilled /></el-icon>
      <span>
        <template v-if="offline.conflictCount > 0">
          {{ offline.conflictCount }} 条冲突待处理 · {{ offline.pendingCount }} 条待上传
        </template>
        <template v-else-if="offline.forceOffline">
          <template v-if="offline.pendingCount > 0">
            离线模式，已暂存 {{ offline.pendingCount }} 条，切回在线后自动上传
          </template>
          <template v-else>离线模式已开启，写操作将本地暂存</template>
        </template>
        <template v-else>已暂存 {{ offline.pendingCount }} 条，恢复网络后自动上传</template>
      </span>
      <el-button
        v-if="offline.conflictCount > 0"
        link
        type="warning"
        size="small"
        @click="handleRetryConflicts"
      >
        全部重试
      </el-button>
    </div>
    <div class="h5-content">
      <router-view />
    </div>
    <nav class="h5-bottom-nav">
      <router-link v-for="item in navList" :key="item.path" :to="item.path" class="h5-nav-item">
        <el-icon><component :is="item.icon" /></el-icon>
        <span>{{ item.label }}</span>
      </router-link>
    </nav>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Box, EditPen, SwitchButton, Tickets, Wallet, WarningFilled } from '@element-plus/icons-vue'
import { useUserStore } from '@/store/user'
import { useOfflineStore } from '@/store/offline'
import { authApi } from '@/api'

const route = useRoute()
const router = useRouter()
const store = useUserStore()
const offline = useOfflineStore()

const navList = [
  { path: '/h5/tasks', label: '待办', icon: Tickets },
  { path: '/h5/report', label: '报工', icon: EditPen },
  { path: '/h5/stock', label: '出入库', icon: Box },
  { path: '/h5/wage', label: '工资', icon: Wallet }
]

const pageTitle = computed(() => route.meta.title || '金序 MES')
const userName = computed(() => store.realName || store.username || '')

/** 网络恢复：触发补传；断网：刷新计数以便状态条及时反映 */
function handleOnline() {
  offline.flush()
}
function handleOffline() {
  offline.refreshCount()
}

/** 手动切换离线/在线：切回在线时立即尝试补传积压记录 */
async function toggleOffline() {
  offline.forceOffline = !offline.forceOffline
  if (offline.forceOffline) {
    ElMessage.warning('已切到离线模式，写操作将本地暂存')
  } else {
    ElMessage.success('已切回在线，开始补传')
    await offline.flush()
  }
}

async function handleRetryConflicts() {
  try {
    await ElMessageBox.confirm('将重试所有冲突记录，是否继续？', '提示', { type: 'warning' })
  } catch {
    return
  }
  await offline.retryConflicts()
}

async function handleLogout() {
  try {
    await ElMessageBox.confirm('确认退出登录？', '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await authApi.logout()
  } catch {
    // 服务端登出失败不影响本地清理
  }
  store.logout()
  ElMessage.success('已退出登录')
  router.replace('/login')
}

onMounted(async () => {
  await offline.refreshCount()
  // 应用启动即尝试补传（在线场景下静默消化积压）
  await offline.flush()
  window.addEventListener('online', handleOnline)
  window.addEventListener('offline', handleOffline)
})

onUnmounted(() => {
  window.removeEventListener('online', handleOnline)
  window.removeEventListener('offline', handleOffline)
})
</script>

<style scoped>
.h5-header-offline {
  cursor: pointer;
  user-select: none;
}
.h5-offline-bar {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px 12px;
  background: #fdf6ec;
  color: #e6a23c;
  font-size: 12px;
  border-bottom: 1px solid #f5dab1;
}
.h5-offline-bar .el-icon {
  font-size: 14px;
}
.h5-nav-item {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-decoration: none;
  color: var(--app-text-3);
  font-size: 11.5px;
  font-weight: 500;
  gap: 3px;
  transition: color 0.15s ease;
}
.h5-nav-item .el-icon {
  font-size: 20px;
}
.h5-nav-item.router-link-active {
  color: var(--app-blue);
}
</style>
