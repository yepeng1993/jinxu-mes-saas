/**
 * Axios 请求封装
 * <p>统一 baseURL、token 注入、R<T> 解包与 401/403 处理。</p>
 * <p>token 以 user store 为唯一来源，禁止在请求层直接读写 localStorage，
 * 否则会出现「内存态已登出、持久化态仍带 token」的脏状态。</p>
 */
import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'
import { useUserStore } from '@/store/user'

const request = axios.create({
  baseURL: import.meta.env.VITE_API_BASE || '/api',
  timeout: 15000
})

/** 参与防重的写方法 */
const WRITE_METHODS = ['post', 'put', 'patch', 'delete']
/** 短时重复提交拦截窗口（毫秒）：首次成功后该窗口内相同请求视为重复提交 */
const DUPLICATE_WINDOW = 3000
/** 免防重接口：登录密码输错后需要允许立即重试 */
const DEDUPE_EXEMPT = ['/auth/login']
/** 进行中的写请求签名 → 发起时间 */
const writingKeys = new Map()
/** 已成功的写请求签名 → 完成时间 */
const finishedKeys = new Map()

/**
 * 生成写请求签名：方法 + 路径 + 查询参数 + 请求体
 * <p>签名相同即视为「同一个提交」，与按钮/页面无关，因此全局生效。</p>
 */
function buildWriteKey(config) {
  const data = config.data
  // 文件流等无法稳定序列化的报文不参与防重
  if (data instanceof FormData || data instanceof Blob || data instanceof ArrayBuffer) {
    return null
  }
  // 忽略幂等号：每次点击都会生成新的 requestId，参与签名会让重复点击绕过防重
  let body = ''
  if (typeof data === 'string') {
    body = data
  } else if (data && typeof data === 'object') {
    const { requestId, ...rest } = data
    body = JSON.stringify(rest)
  }
  return `${(config.method || 'get').toLowerCase()}|${config.url}|${JSON.stringify(config.params ?? '')}|${body}`
}

/**
 * 拒绝重复提交且不产生未处理告警
 * <p>多数表单提交只写 try/finally、不写 catch，未标记处理的 rejection 会在控制台
 * 输出 Unhandled rejection；这里先挂一个空 catch，调用方仍能收到拒绝。</p>
 */
function rejectSilently(message) {
  const err = new Error(message)
  err.__duplicate = true
  const rejected = Promise.reject(err)
  rejected.catch(() => {})
  return rejected
}

/** 写请求结束后清理进行中标记；成功时再记录窗口起点 */
function markWriteSettled(config, success) {
  const key = config?.__dedupeKey
  if (!key) return
  writingKeys.delete(key)
  if (success) finishedKeys.set(key, Date.now())
}

/** 登录态失效：清理 store 并跳转登录页 */
function handleUnauthorized(msg) {
  const store = useUserStore()
  if (store.isLoggedIn) {
    ElMessage.warning(msg || '登录已过期，请重新登录')
  }
  store.logout()
  const current = router.currentRoute.value
  if (current.path !== '/login') {
    router.push('/login?redirect=' + encodeURIComponent(current.fullPath))
  }
}

// 请求拦截：注入 token（Sa-Token 未启用 token-prefix，直接放裸 token）与客户端标识头（反爬）
request.interceptors.request.use(config => {
  config.headers['X-Client'] = 'web'
  const { token } = useUserStore()
  if (token) {
    config.headers.Authorization = token
  }

  // 写请求防重：离线队列补传与豁免接口不参与，避免重放被误拦
  const method = (config.method || 'get').toLowerCase()
  if (
    WRITE_METHODS.includes(method) &&
    config.__offlineReplay !== true &&
    !DEDUPE_EXEMPT.includes(config.url)
  ) {
    const now = Date.now()
    // 清理过期签名，避免 Map 无限增长
    for (const [key, at] of finishedKeys) {
      if (now - at >= DUPLICATE_WINDOW) finishedKeys.delete(key)
    }
    const key = buildWriteKey(config)
    if (!key) {
      return config
    }
    config.__dedupeKey = key
    if (writingKeys.has(key)) {
      // 首次请求仍在处理中：静默拦截（此时按钮通常处于 loading 态）
      return rejectSilently('操作处理中，请勿重复提交')
    }
    if (finishedKeys.has(key)) {
      // 首次已成功但仍在防重窗口内：提示后拦截
      ElMessage.warning('请勿重复提交')
      return rejectSilently('请勿重复提交')
    }
    writingKeys.set(key, now)
  }
  return config
})

/**
 * 把 R<T> 业务错误包装为带 code 的 Error。
 * <p>离线补传需按业务码识别冲突（409/CONFLICT），响应拦截器不能只抛普通 Error，
 * 否则补传层无法区分冲突与其它失败，会把冲突误判为可重试的网络错误。</p>
 */
function makeBizError(body) {
  const err = new Error(body.msg || '请求失败')
  err.code = body.code
  return err
}

// 响应拦截：统一解包 R<T>
request.interceptors.response.use(
  resp => {
    const body = resp.data
    // 二进制流（导出等）不做解包
    if (resp.config.responseType === 'blob' || resp.config.responseType === 'arraybuffer') {
      markWriteSettled(resp.config, true)
      return body
    }
    // 仅业务成功才进入防重窗口；校验失败等应立即允许用户修正后重提
    markWriteSettled(resp.config, body.code === 200)
    if (body.code === 200) {
      return body.data
    }
    // __offlineReplay：离线队列补传请求，错误/冲突由队列层标记并交用户处理，不在此弹提示
    const silent = resp.config.__offlineReplay === true
    if (body.code === 401) {
      handleUnauthorized(body.msg)
      return Promise.reject(makeBizError(body))
    }
    if (body.code === 403) {
      if (!silent) ElMessage.error(body.msg || '无权限访问')
      return Promise.reject(makeBizError(body))
    }
    if (body.code === 429) {
      if (!silent) ElMessage.warning(body.msg || '操作过于频繁，请稍后再试')
      return Promise.reject(makeBizError(body))
    }
    if (!silent) ElMessage.error(body.msg || '请求失败')
    return Promise.reject(makeBizError(body))
  },
  err => {
    markWriteSettled(err.config, false)
    // 重复提交在请求拦截层已给出提示，这里静默返回，避免叠加 toast
    if (err.__duplicate) {
      return Promise.reject(err)
    }
    if (err.response?.status === 401) {
      handleUnauthorized()
    } else if (err.response?.status === 429) {
      ElMessage.warning('操作过于频繁，请稍后再试')
    } else if (err.config?.__offlineReplay) {
      // 离线补传失败：冲突/网络错误由队列层标记处理，不在此重复提示
    } else if (err.request && !err.response && err.config?.__offlineWrite) {
      // 离线写的网络层失败由 offlineWrite 统一入队并提示「已暂存」，不在此重复 toast
    } else {
      ElMessage.error(err.message || '网络异常')
    }
    return Promise.reject(err)
  }
)

export default request
