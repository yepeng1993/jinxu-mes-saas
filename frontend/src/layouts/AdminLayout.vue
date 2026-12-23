<template>
  <div
    class="admin-layout"
    :class="{ 'is-collapsed': collapsed, 'is-mobile': isMobile, 'is-mobile-open': mobileOpen }"
  >
    <!-- 移动端抽屉遮罩：点击收起菜单 -->
    <div
      v-if="isMobile && mobileOpen"
      class="sidebar-mask"
      aria-hidden="true"
      @click="mobileOpen = false"
    ></div>

    <!-- ========== 侧边栏 ========== -->
    <aside class="admin-sidebar">
      <div class="brand">
        <div class="brand-mark">金</div>
        <span v-show="!collapsed || isMobile" class="brand-name">金序 MES</span>
        <button
          v-if="isMobile"
          class="drawer-close"
          type="button"
          aria-label="关闭菜单"
          @click="mobileOpen = false"
        >
          <el-icon><Close /></el-icon>
        </button>
      </div>

      <el-scrollbar class="nav-scroll">
        <el-menu
          class="admin-menu"
          :default-active="route.path"
          :collapse="collapsed && !isMobile"
          :collapse-transition="false"
          router
        >
          <template v-for="m in userStore.adminMenus" :key="m.id">
            <el-sub-menu v-if="m.children?.length" :index="`/${m.routePath}`">
              <template #title>
                <el-icon><component :is="m.icon || 'Menu'" /></el-icon>
                <span>{{ m.menuName }}</span>
              </template>
              <el-menu-item
                v-for="c in m.children"
                :key="c.id"
                :index="`/${m.routePath}/${c.routePath}`"
              >
                {{ c.menuName }}
              </el-menu-item>
            </el-sub-menu>

            <el-menu-item v-else :index="`/${m.routePath}`">
              <el-icon><component :is="m.icon || 'Menu'" /></el-icon>
              <template #title>{{ m.menuName }}</template>
            </el-menu-item>
          </template>
        </el-menu>
      </el-scrollbar>

      <div v-if="!isMobile" class="sidebar-foot">
        <button class="collapse-btn" type="button" :title="collapsed ? '展开菜单' : '收起菜单'" @click="collapsed = !collapsed">
          <el-icon><component :is="collapsed ? 'Expand' : 'Fold'" /></el-icon>
        </button>
      </div>
    </aside>

    <!-- ========== 主区域 ========== -->
    <main class="admin-main">
      <header class="admin-header">
        <button
          v-if="isMobile"
          class="mobile-menu-btn"
          type="button"
          aria-label="打开菜单"
          @click="mobileOpen = true"
        >
          <el-icon><Menu /></el-icon>
        </button>

        <el-breadcrumb separator="/">
          <el-breadcrumb-item v-for="(c, i) in crumbs" :key="i">{{ c.title }}</el-breadcrumb-item>
        </el-breadcrumb>

        <div class="header-right">
          <!-- 大屏入口常驻头部：任意页面、任意屏宽都能一键打开 -->
          <el-button class="screen-btn" text :icon="Monitor" title="进入生产大屏" @click="openScreen">
            <span class="screen-btn-text">进入大屏</span>
          </el-button>

          <el-tag v-if="userStore.isSaasMode" class="tenant-tag" type="success" effect="light" round>
            SaaS · {{ userStore.tenant?.name }}
          </el-tag>

          <!-- 消息通知：未读角标超过 99 由 el-badge 的 max 统一渲染为 99+；点击展开快捷面板 -->
          <el-popover
            v-model:visible="notifyOpen"
            placement="bottom-end"
            :width="panelWidth"
            :offset="12"
            :show-arrow="false"
            trigger="click"
            popper-class="notify-popover"
            @show="openNotifyPanel"
          >
            <template #reference>
              <el-badge
                class="notify-badge"
                :value="unreadTotal"
                :max="99"
                :hidden="unreadTotal === 0"
                :offset="[-4, 6]"
              >
                <button class="notify-btn" type="button" title="消息通知" aria-label="消息通知">
                  <el-icon><Bell /></el-icon>
                </button>
              </el-badge>
            </template>

            <div class="notify-panel">
              <div class="np-head">
                <span class="np-title">消息通知</span>
                <span v-if="unreadTotal > 0" class="np-unread">未读 {{ unreadTotal }}</span>
                <el-button
                  class="np-read-all"
                  link
                  type="primary"
                  :disabled="unreadTotal === 0"
                  @click="markAllReadInPanel"
                  >全部已读</el-button
                >
              </div>

              <div v-loading="panelLoading" class="np-body">
                <el-scrollbar max-height="352px">
                  <button
                    v-for="row in panelList"
                    :key="row.id"
                    type="button"
                    class="np-item"
                    :class="{ 'is-read': row.read }"
                    @click="openNotifyItem(row)"
                  >
                    <span class="ni-dot" :class="`is-${row.category.toLowerCase()}`"></span>
                    <span class="ni-main">
                      <span class="ni-line">
                        <span class="ni-title">{{ row.title }}</span>
                        <span class="ni-time">{{ relativeTime(row.createTime) }}</span>
                      </span>
                      <span class="ni-text">{{ row.content }}</span>
                    </span>
                  </button>
                </el-scrollbar>
                <div v-if="!panelLoading && panelList.length === 0" class="np-empty">
                  <el-icon><BellFilled /></el-icon>
                  <span>暂无消息</span>
                </div>
              </div>

              <div class="np-foot">
                <el-button link type="primary" @click="goNotify">查看全部消息</el-button>
              </div>
            </div>
          </el-popover>

          <el-dropdown trigger="click">
            <div class="user-chip">
              <span class="user-avatar">{{ avatarText }}</span>
              <span class="user-name">{{ userStore.realName || userStore.username }}</span>
              <el-icon class="user-caret"><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item @click="logout">
                  <el-icon><SwitchButton /></el-icon>
                  <span>退出登录</span>
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <div class="admin-content">
        <router-view v-slot="{ Component }">
          <transition name="fade" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </div>
    </main>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  ArrowDown,
  Bell,
  BellFilled,
  Close,
  Menu,
  Monitor,
  SwitchButton
} from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import { notificationApi } from '@/api'
import { useUserStore } from '@/store/user'

/** 移动端断点：与之匹配的样式见 styles/global.scss 第 10 节 */
const MOBILE_QUERY = '(max-width: 992px)'

/** 未读角标轮询间隔（毫秒）：后端方案为前端轮询，不引入 SSE */
const UNREAD_POLL_MS = 60000

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

/** 侧边栏折叠态（仅桌面端生效） */
const collapsed = ref(false)

/** 是否为移动端视口 */
const isMobile = ref(window.matchMedia(MOBILE_QUERY).matches)
/** 移动端抽屉开关 */
const mobileOpen = ref(false)

let mql = null
/** 未读轮询定时器句柄（组件卸载时清理，避免内存泄漏） */
let unreadTimer = null

function handleMediaChange(e) {
  isMobile.value = e.matches
  // 回到桌面宽度时关掉抽屉，避免遮罩残留
  if (!e.matches) mobileOpen.value = false
}

onMounted(() => {
  mql = window.matchMedia(MOBILE_QUERY)
  handleMediaChange(mql)
  mql.addEventListener('change', handleMediaChange)
  loadUnread()
  // 未读角标定时轮询：后端方案为前端轮询（不引入 SSE），保证他人触发的预警能自动出现
  unreadTimer = setInterval(loadUnread, UNREAD_POLL_MS)
})
onBeforeUnmount(() => {
  mql?.removeEventListener('change', handleMediaChange)
  clearInterval(unreadTimer)
})

/** 移动端切换页面后自动收起抽屉 */
watch(
  () => route.path,
  () => {
    mobileOpen.value = false
    // 离开通知页时回顶栏刷新未读角标（页内的已读操作不回传，避免额外的跨组件状态）
    if (route.path !== '/notification') loadUnread()
  }
)

/** 未读消息数（顶栏铃铛角标） */
const unreadTotal = ref(0)

/** 拉取未读数；接口异常时角标归零，不阻塞布局渲染 */
async function loadUnread() {
  try {
    const { total } = await notificationApi.unreadCount()
    unreadTotal.value = total
  } catch {
    unreadTotal.value = 0
  }
}

/** 铃铛面板：开关 / 预览列表 / 加载态 */
const notifyOpen = ref(false)
const panelList = ref([])
const panelLoading = ref(false)
/** 面板只做「扫一眼并处理」，条数不宜多；完整列表走通知中心页 */
const PANEL_SIZE = 8

/** 面板宽度：移动端不超出视口，桌面固定 360 */
const panelWidth = computed(() => (isMobile.value ? Math.min(window.innerWidth - 24, 340) : 360))

/** 展开面板：未读数与列表一起刷新，避免角标与列表不一致 */
function openNotifyPanel() {
  loadUnread()
  loadPanelList()
}

/**
 * 拉取面板预览消息
 * 未读优先：铃铛面板回答的是「现在要我处理什么」，只有全读时才退化为最近消息
 */
async function loadPanelList() {
  panelLoading.value = true
  try {
    const unread = await notificationApi.page({ page: 1, pageSize: PANEL_SIZE, status: 'UNREAD' })
    panelList.value = unread.records.length
      ? unread.records
      : (await notificationApi.page({ page: 1, pageSize: PANEL_SIZE })).records
  } catch {
    panelList.value = []
  } finally {
    panelLoading.value = false
  }
}

/** 标记单条已读，同时刷新角标与面板列表 */
async function markReadInPanel(id) {
  await notificationApi.read(id)
  await Promise.all([loadUnread(), loadPanelList()])
}

/**
 * 点击面板消息：有跳转目标则标已读并跳转，系统公告仅标已读
 * @param {object} row 当前消息
 */
async function openNotifyItem(row) {
  notifyOpen.value = false
  if (!row.read) await markReadInPanel(row.id)
  if (row.route) router.push(row.route)
}

/** 面板内全部标为已读 */
async function markAllReadInPanel() {
  await notificationApi.readAll()
  ElMessage.success('已全部标为已读')
  await Promise.all([loadUnread(), loadPanelList()])
}

/** 面板内时间用相对时间：列表很密，相对时间比完整时间戳更易扫读 */
function relativeTime(time) {
  const minutes = dayjs().diff(dayjs(time), 'minute')
  if (minutes < 1) return '刚刚'
  if (minutes < 60) return `${minutes}分钟前`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return `${hours}小时前`
  const days = Math.floor(hours / 24)
  return days < 7 ? `${days}天前` : dayjs(time).format('MM-DD')
}

/** 打开消息通知栏目（完整列表） */
function goNotify() {
  notifyOpen.value = false
  router.push('/notification')
}

/** 头像文字：取姓名/用户名首字 */
const avatarText = computed(() => {
  const name = userStore.realName || userStore.username || 'U'
  return name.charAt(0).toUpperCase()
})

/** 面包屑：根据当前路由在菜单树中回溯「分组 / 页面」 */
const crumbs = computed(() => {
  const path = route.path
  const menus = userStore.adminMenus || []
  for (const m of menus) {
    const groupPath = `/${m.routePath}`
    if (groupPath === path) {
      return [{ title: m.menuName }]
    }
    for (const c of m.children || []) {
      if (`${groupPath}/${c.routePath}` === path) {
        return [{ title: m.menuName }, { title: c.menuName }]
      }
    }
  }
  return [{ title: route.meta?.title || '金序 MES' }]
})

/** 打开生产大屏（新标签页，避免大屏轮询干扰后台操作） */
function openScreen() {
  window.open(router.resolve('/screen').href, '_blank')
}

function logout() {
  userStore.logout()
  router.push('/login')
}
</script>

<style scoped>
/* 品牌区 */
.brand {
  height: 62px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 0 18px;
  border-bottom: 1px solid var(--app-border);
  overflow: hidden;
}
.brand-mark {
  width: 30px;
  height: 30px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 9px;
  /* 系统图标统一画法：深海军蓝渐变底 + 香槟金汉字（令牌见 styles/global.scss） */
  background: linear-gradient(140deg, var(--brand-navy-1) 0%, var(--brand-navy-2) 100%);
  color: var(--brand-gold);
  border: 1px solid rgba(255, 255, 255, 0.09);
  box-shadow: 0 2px 8px rgba(12, 26, 48, 0.16), inset 0 1px 0 rgba(255, 255, 255, 0.13);
  font-size: 15px;
  font-weight: 700;
}
.brand-name {
  font-size: 16px;
  font-weight: 700;
  letter-spacing: 0.02em;
  color: var(--app-text);
  white-space: nowrap;
}

/* 导航滚动区 */
.nav-scroll {
  flex: 1;
  min-height: 0;
  padding: 8px 0;
}

/* 底部折叠按钮 */
.sidebar-foot {
  flex-shrink: 0;
  padding: 10px;
  border-top: 1px solid var(--app-border);
  display: flex;
  justify-content: center;
}
.collapse-btn {
  width: 100%;
  height: 36px;
  display: flex;
  align-items: center;
  justify-content: center;
  border: none;
  border-radius: 10px;
  background: transparent;
  color: var(--app-text-2);
  font-size: 16px;
  cursor: pointer;
  transition: background 0.15s ease, color 0.15s ease;
}
.collapse-btn:hover {
  background: rgba(0, 0, 0, 0.05);
  color: var(--app-text);
}

/* 头部右侧 */
.header-right {
  display: flex;
  align-items: center;
  gap: 16px;
}
.screen-btn {
  font-weight: 500;
}

/* 消息通知铃铛 */
.notify-badge {
  display: flex;
  align-items: center;
}
.notify-btn {
  width: 36px;
  height: 36px;
  display: flex;
  align-items: center;
  justify-content: center;
  border: none;
  border-radius: 10px;
  background: transparent;
  color: var(--app-text-2);
  font-size: 18px;
  cursor: pointer;
  transition: background 0.15s ease, color 0.15s ease;
}
.notify-btn:hover {
  background: rgba(0, 0, 0, 0.05);
  color: var(--app-text);
}
/* 角标：白描边胶囊，与毛玻璃头部融合 */
.notify-badge :deep(.el-badge__content) {
  height: 18px;
  line-height: 14px;
  padding: 0 5px;
  border: 2px solid var(--app-surface);
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
}

/* 铃铛快捷面板（元素随 el-popover teleport 到 body，但仍带本组件 scope id） */
.np-head {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 11px 14px 10px;
  border-bottom: 1px solid var(--app-border);
}
.np-title {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--app-text);
}
.np-unread {
  padding: 1px 8px;
  border-radius: 999px;
  background: rgba(255, 59, 48, 0.1);
  color: var(--app-red);
  font-size: 11.5px;
  font-weight: 600;
}
.np-read-all {
  margin-left: auto;
  font-size: 12.5px;
}
.np-body {
  min-height: 108px;
  padding: 4px 0;
}
.np-item {
  width: 100%;
  display: flex;
  align-items: flex-start;
  gap: 9px;
  padding: 9px 14px;
  border: none;
  background: transparent;
  text-align: left;
  cursor: pointer;
  transition: background 0.15s ease;
}
.np-item:hover {
  background: rgba(0, 0, 0, 0.035);
}
.ni-dot {
  width: 7px;
  height: 7px;
  margin-top: 6px;
  flex-shrink: 0;
  border-radius: 50%;
}
/* 分类色点：与通知中心标签语义一致（红=待办 / 橙=预警 / 蓝=业务动态 / 灰=公告） */
.ni-dot.is-todo {
  background: var(--app-red);
}
.ni-dot.is-alert {
  background: var(--app-orange);
}
.ni-dot.is-business {
  background: var(--app-blue);
}
.ni-dot.is-system {
  background: var(--app-gray);
}
.ni-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.ni-line {
  display: flex;
  align-items: baseline;
  gap: 10px;
}
.ni-title {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  font-weight: 600;
  color: var(--app-text);
}
.ni-time {
  flex-shrink: 0;
  font-size: 11.5px;
  color: var(--app-text-3);
}
.ni-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12px;
  color: var(--app-text-2);
}
/* 已读消息整体降噪：扫一眼就知道哪些还需要动手 */
.np-item.is-read .ni-dot {
  background: var(--app-border-strong);
}
.np-item.is-read .ni-title {
  font-weight: 400;
  color: var(--app-text-2);
}
.np-item.is-read .ni-text {
  color: var(--app-text-3);
}
.np-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 26px 0;
  color: var(--app-text-3);
  font-size: 12.5px;
}
.np-empty .el-icon {
  font-size: 22px;
  color: var(--app-border-strong);
}
.np-foot {
  display: flex;
  justify-content: center;
  padding: 8px 0 9px;
  border-top: 1px solid var(--app-border);
  background: var(--app-surface-2);
}
.np-foot .el-button {
  font-size: 12.5px;
}

/* 用户信息胶囊 */
.user-chip {
  display: flex;
  align-items: center;
  gap: 9px;
  height: 38px;
  padding: 0 12px 0 4px;
  border-radius: 999px;
  cursor: pointer;
  outline: none;
  transition: background 0.15s ease;
}
.user-chip:hover {
  background: rgba(0, 0, 0, 0.045);
}
.user-avatar {
  width: 30px;
  height: 30px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: linear-gradient(135deg, #0071e3 0%, #0058b0 100%);
  color: #fff;
  font-size: 13px;
  font-weight: 600;
}
.user-name {
  font-size: 13.5px;
  font-weight: 500;
  color: var(--app-text);
  max-width: 140px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.user-caret {
  font-size: 12px;
  color: var(--app-text-3);
}

/* ---------------- 移动端 ---------------- */
/* 抽屉遮罩 */
.sidebar-mask {
  position: fixed;
  inset: 0;
  z-index: 50;
  background: rgba(0, 0, 0, 0.4);
  backdrop-filter: blur(2px);
  -webkit-backdrop-filter: blur(2px);
}

/* 头部汉堡按钮 */
.mobile-menu-btn {
  width: 36px;
  height: 36px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  border: none;
  border-radius: 10px;
  background: transparent;
  color: var(--app-text);
  font-size: 20px;
  cursor: pointer;
  transition: background 0.15s ease;
}
.mobile-menu-btn:hover {
  background: rgba(0, 0, 0, 0.05);
}

/* 抽屉内关闭按钮 */
.drawer-close {
  width: 30px;
  height: 30px;
  margin-left: auto;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--app-text-3);
  font-size: 16px;
  cursor: pointer;
}
.drawer-close:hover {
  background: rgba(0, 0, 0, 0.05);
  color: var(--app-text);
}

@media (max-width: 992px) {
  .header-right {
    gap: 8px;
  }
  /* 空间紧张：收起租户标签与用户名（头像仍可点开菜单），大屏入口保留文字便于发现 */
  .tenant-tag,
  .user-name,
  .user-caret {
    display: none;
  }
  .user-chip {
    padding: 0;
    height: 36px;
  }
  .screen-btn {
    padding: 0 6px;
  }
  .brand {
    padding: 0 14px;
  }
}
</style>
