/**
 * 路由配置
 * - /login   登录
 * - /h5/*    工人端（与后台共用同一套登录态）
 * - /*       后台管理（动态菜单路由在登录后由后端返回并注册）
 *
 * 说明：根路径 `/` 与兜底通配符均不写死 redirect，避免在动态菜单尚未注册时
 *       形成「/ → /dashboard（未注册）→ 通配符 → /」的无限重定向（栈溢出）。
 *       默认首页由登录后的全局守卫按已注册菜单动态决定。
 */
import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/store/user'
import { authApi } from '@/api'

/** 登录后默认落地路由，由 addDynamicRoutes 依据后端菜单动态计算 */
let defaultLandingPath = '/login'

const routes = [
  { path: '/login', name: 'Login', component: () => import('@/views/login/Login.vue') },
  {
    // 生产大屏：独立全屏页，不进 AdminLayout 侧边栏；登录态复用同一套 token
    path: '/screen',
    name: 'BoardScreen',
    component: () => import('@/views/dashboard/BoardScreen.vue'),
    meta: { title: '生产大屏' }
  },
  {
    path: '/h5',
    component: () => import('@/layouts/H5Layout.vue'),
    children: [
      { path: '', redirect: '/h5/tasks' },
      {
        path: 'tasks',
        name: 'H5Tasks',
        component: () => import('@/h5/views/TaskList.vue'),
        meta: { title: '待办任务' }
      },
      {
        path: 'report',
        name: 'H5Report',
        component: () => import('@/h5/views/Report.vue'),
        meta: { title: '扫码报工' }
      },
      {
        path: 'stock',
        name: 'H5Stock',
        component: () => import('@/h5/views/StockScan.vue'),
        meta: { title: '扫码出入库' }
      },
      {
        path: 'wage',
        name: 'H5Wage',
        component: () => import('@/h5/views/MyWage.vue'),
        meta: { title: '我的工资' }
      }
    ]
  },
  {
    // 必须命名：动态菜单路由以它作为父级挂载（addRoute 的第一个参数是「父路由名称」）
    path: '/',
    name: 'AdminRoot',
    component: () => import('@/layouts/AdminLayout.vue'),
    children: [
      {
        // 消息通知：顶栏铃铛直达，不依赖后端菜单，故在此静态注册。
        // 后端后续若下发同路径菜单，addDynamicRoutes 会因路径已存在而自动跳过，不会重复注册。
        path: 'notification',
        name: 'Notification',
        component: () => import('@/views/common/Notification.vue'),
        meta: { title: '消息通知' }
      }
    ]
  },
  {
    // 兜底：动态菜单尚未注册时的临时落点，由全局守卫决定去留
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: () => import('@/views/common/Placeholder.vue'),
    meta: { title: '页面不存在' }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

/**
 * 注册动态路由（登录后调用）
 * 取后端菜单树的叶子节点，按 routePath + componentPath 映射到本地组件
 * @param {Array} menus 菜单树
 */
export function addDynamicRoutes(menus) {
  const viewModules = import.meta.glob('@/views/**/*.vue', { eager: false })
  const h5Modules = import.meta.glob('@/h5/**/*.vue', { eager: false })
  const fallback = () => import('@/views/common/Placeholder.vue')

  function flatten(list, parent = '') {
    const result = []
    for (const m of list || []) {
      if (m.routePath && m.componentPath) {
        // componentPath 约定形如 "views/inventory/StockIn"，对应 src/views/inventory/StockIn.vue
        result.push({
          path: parent + m.routePath,
          component:
            viewModules['/src/' + m.componentPath + '.vue'] ||
            h5Modules['/src/' + m.componentPath + '.vue'] ||
            fallback,
          meta: { title: m.menuName, icon: m.icon, featureCode: m.featureCode }
        })
      }
      const nextParent = m.routePath ? parent + m.routePath + '/' : parent
      result.push(...flatten(m.children, nextParent))
    }
    return result
  }

  const registered = new Set(router.getRoutes().map(r => r.path))
  for (const route of flatten(menus)) {
    // 子路由 path 相对父级（不含前导 /），比对去重时需还原为完整路径
    const fullPath = '/' + route.path
    if (!registered.has(fullPath)) {
      router.addRoute('AdminRoot', route)
      registered.add(fullPath)
    }
  }

  // 计算默认首页：优先「首页概览」，否则退化为第一个已注册的后台菜单
  const adminPaths = [...registered].filter(
    p =>
      p !== '/' &&
      p !== '/login' &&
      p !== '/screen' &&
      // 消息通知为顶栏铃铛专用入口，不参与默认首页候选
      p !== '/notification' &&
      !p.startsWith('/h5') &&
      !p.includes(':')
  )
  if (adminPaths.includes('/dashboard')) {
    defaultLandingPath = '/dashboard'
  } else if (adminPaths.length > 0) {
    defaultLandingPath = adminPaths[0]
  }
}

// 全局前置守卫
router.beforeEach(async (to, _from, next) => {
  const store = useUserStore()

  if (to.path === '/login') {
    return next()
  }

  if (!store.isLoggedIn) {
    return next('/login?redirect=' + encodeURIComponent(to.fullPath))
  }

  // 首次进入：拉取菜单并注册动态路由后重进当前路由
  if (!store.menusLoaded) {
    try {
      const menus = await authApi.menus()
      store.setMenus(menus)
      addDynamicRoutes(menus)
      return next({ path: to.fullPath, replace: true })
    } catch {
      store.logout()
      return next('/login')
    }
  }

  // 菜单已就绪：根路径与未命中菜单的地址统一落地到默认首页
  if (to.path === '/' || to.name === 'NotFound') {
    return next(defaultLandingPath)
  }

  next()
})

export default router
