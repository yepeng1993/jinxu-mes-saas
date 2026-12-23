/**
 * 离线队列业务层（Pinia）
 * <p>负责 H5 写操作的入队、网络恢复后按序补传、冲突处理与状态计数。
 * 存储落在 IndexedDB（见 @/utils/offline-db），本层只做调度与状态机。</p>
 */
import { defineStore } from 'pinia'
import { offlineDB } from '@/utils/offline-db'
import request from '@/utils/request'
import { useUserStore } from '@/store/user'

/** 补传重试上限，超过则标记 FAILED，避免死循环 */
const MAX_RETRY = 3

/** 入队防重窗口（毫秒）：同一业务键 + 相同报文的短时重复提交复用原记录 */
const DUPLICATE_WINDOW = 3000

/**
 * 报文签名（忽略幂等号 requestId）
 * <p>每次点击都会新生成 requestId，若参与比较则重复点击无法被识别。</p>
 */
function payloadSignature(data) {
  if (!data || typeof data !== 'object') {
    return JSON.stringify(data ?? null)
  }
  const { requestId, ...rest } = data
  return JSON.stringify(rest)
}

/** 生成本地主键（兼容非安全上下文，crypto.randomUUID 不可用时降级） */
function uuid() {
  if (crypto && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID()
  }
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, c => {
    const r = (Math.random() * 16) | 0
    const v = c === 'x' ? r : (r & 0x3) | 0x8
    return v.toString(16)
  })
}

/** 本地时序序号：以毫秒时间戳为基，叠加自增计数，保证同会话内单调且跨会话仍可排序 */
let seqSeed = 0
function nextSeq() {
  seqSeed += 1
  return Date.now() * 1000 + seqSeed
}

export const useOfflineStore = defineStore('offline', {
  state: () => ({
    /** 用户手动切离线 */
    forceOffline: false,
    /** 待上传数量（UI 角标） */
    pendingCount: 0,
    /** 冲突数量（需人工处理） */
    conflictCount: 0,
    /** 补传进行中，防止重复触发 */
    flushing: false
  }),

  actions: {
    /**
     * 入队一条写操作
     * @param {Object} config 请求配置 { url, method, data, params, __bizType, __bizId }
     * @returns {Promise<string>} 队列记录 id
     */
    async enqueue(config) {
      const user = useUserStore()
      // 短时重复提交：业务键与报文完全一致且刚入队 → 复用已有记录，避免补传时重复生效
      const payloadKey = `${config.__bizType}|${config.__bizId}|${payloadSignature(config.data)}|${JSON.stringify(config.params ?? '')}`
      const pending = await offlineDB.allPending()
      const duplicated = pending.find(
        rec =>
          `${rec.bizType}|${rec.bizId}|${payloadSignature(rec.data)}|${JSON.stringify(rec.params ?? '')}` ===
            payloadKey && Date.now() - rec.clientTime < DUPLICATE_WINDOW
      )
      if (duplicated) {
        return duplicated.id
      }
      const record = {
        id: uuid(),
        bizType: config.__bizType,
        bizId: config.__bizId,
        method: config.method || 'POST',
        url: config.url,
        data: config.data,
        params: config.params,
        clientId: user.userId,
        clientTime: Date.now(),
        clientSeq: nextSeq(),
        status: 'PENDING',
        retryCount: 0,
        lastError: ''
      }
      await offlineDB.add(record)
      await this.refreshCount()
      return record.id
    },

    /**
     * 补传：网络恢复或应用启动时触发，按 clientSeq 升序串行补传
     * <p>同一工单的多次报工按提交顺序补传，避免后发先至导致数量/工时错乱。</p>
     */
    async flush() {
      // 手动切离线时即便网络恢复也不自动补传，避免违背用户意图
      if (this.flushing || !navigator.onLine || this.forceOffline) return
      this.flushing = true
      try {
        const list = await offlineDB.allPending()
        for (const rec of list) {
          await offlineDB.update(rec.id, { status: 'SENDING' })
          try {
            await request({
              method: rec.method,
              url: rec.url,
              data: rec.data,
              params: rec.params,
              __offlineReplay: true
            })
            await offlineDB.remove(rec.id) // 成功即移除
          } catch (err) {
            if (this.isConflict(err)) {
              // 冲突：后端状态已变更，标记 CONFLICT 保留，待人工处理
              await offlineDB.update(rec.id, {
                status: 'CONFLICT',
                lastError: err.message || '数据冲突'
              })
            } else {
              // 网络/服务异常：回退 PENDING，超阈值标记 FAILED
              const retry = rec.retryCount + 1
              await offlineDB.update(rec.id, {
                status: retry >= MAX_RETRY ? 'FAILED' : 'PENDING',
                retryCount: retry,
                lastError: err.message || '补传失败'
              })
            }
          }
        }
      } finally {
        this.flushing = false
        await this.refreshCount()
      }
    },

    /** 判断错误是否为冲突：HTTP 409 或业务冲突码 */
    isConflict(err) {
      return err?.response?.status === 409 || err?.code === 'CONFLICT'
    },

    /** 刷新待上传 / 冲突计数 */
    async refreshCount() {
      this.pendingCount = await offlineDB.countByStatus('PENDING')
      this.conflictCount = await offlineDB.countByStatus('CONFLICT')
    },

    /**
     * 用户处理冲突记录
     * @param {string} id 队列记录 id
     * @param {'retry'|'discard'} action retry 重新入队 / discard 丢弃
     */
    async resolveConflict(id, action) {
      if (action === 'discard') {
        await offlineDB.remove(id)
      } else {
        await offlineDB.update(id, { status: 'PENDING', retryCount: 0, lastError: '' })
      }
      await this.refreshCount()
    },

    /**
     * 批量重试冲突记录：全部重置为 PENDING 并触发补传
     * <p>用户点击「全部重试」时使用，单条冲突用 resolveConflict。</p>
     */
    async retryConflicts() {
      const list = await offlineDB.allByStatus('CONFLICT')
      for (const rec of list) {
        await offlineDB.update(rec.id, { status: 'PENDING', retryCount: 0, lastError: '' })
      }
      await this.refreshCount()
      await this.flush()
    }
  },

  // 仅持久化手动离线标记，刷新/重开页面后仍保留；计数与补传状态为瞬态不入库
  persist: {
    paths: ['forceOffline']
  }
})
