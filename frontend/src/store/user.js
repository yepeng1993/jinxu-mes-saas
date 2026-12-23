/**
 * 用户 / 租户 / 菜单状态
 * <p>登录态（token 等）由此 store 唯一持有，并通过 persistedstate 持久化；
 * 其它模块（如 request 拦截器）一律通过 store 读写，避免出现第二份来源。</p>
 */
import { defineStore } from 'pinia'

export const useUserStore = defineStore('user', {
  state: () => ({
    token: '',
    userId: null,
    username: '',
    realName: '',
    roleType: '',
    tenant: null, // { id, code, name, industryPackage, saasMode }
    menus: [], // 后端返回的动态菜单树
    menusLoaded: false // 菜单是否已拉取（避免空菜单被反复请求）
  }),
  getters: {
    isLoggedIn: s => !!s.token,
    isSaasMode: s => s.tenant?.saasMode === true,
    industryPackage: s => s.tenant?.industryPackage || 'METAL_SHEET',
    /** 后台路由菜单 */
    adminMenus: s => s.menus || []
  },
  actions: {
    login(data) {
      this.token = data.token
      this.userId = data.userId
      this.username = data.username
      this.realName = data.realName
      this.roleType = data.roleType
      this.tenant = {
        id: data.tenantId,
        code: data.tenantCode,
        name: data.tenantName,
        industryPackage: data.industryPackage,
        saasMode: data.saasMode
      }
      this.menus = []
      this.menusLoaded = false
    },
    logout() {
      this.$reset()
    },
    setMenus(list) {
      this.menus = list || []
      this.menusLoaded = true
    }
  },
  persist: {
    paths: ['token', 'userId', 'username', 'realName', 'roleType', 'tenant']
  }
})
