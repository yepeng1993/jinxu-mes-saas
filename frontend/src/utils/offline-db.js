/**
 * 离线队列底层存储（IndexedDB）
 * <p>仅承载 H5 写操作（报工/开工/完工/出入库）的离线暂存与补传，不介入读操作。
 * 每条记录以本地 UUID 为主键，保证补传可重入；按 clientSeq 升序补传，保证时序。</p>
 */
const DB_NAME = 'mes-offline'
const DB_VERSION = 1
const STORE = 'queue'

let dbPromise = null

/** 打开数据库（单例），建表时挂 status 与 seq 两个索引 */
function openDB() {
  if (dbPromise) return dbPromise
  dbPromise = new Promise((resolve, reject) => {
    const req = indexedDB.open(DB_NAME, DB_VERSION)
    req.onupgradeneeded = () => {
      const db = req.result
      if (!db.objectStoreNames.contains(STORE)) {
        const s = db.createObjectStore(STORE, { keyPath: 'id' })
        s.createIndex('status', 'status')
        s.createIndex('seq', 'clientSeq')
      }
    }
    req.onsuccess = () => resolve(req.result)
    req.onerror = () => reject(req.error)
  })
  return dbPromise
}

export const offlineDB = {
  /** 新增一条队列记录 */
  add(record) {
    return openDB().then(
      db =>
        new Promise((resolve, reject) => {
          const tx = db.transaction(STORE, 'readwrite')
          const req = tx.objectStore(STORE).add(record)
          req.onsuccess = () => resolve(req.result)
          tx.onerror = () => reject(tx.error)
          tx.onabort = () => reject(tx.error)
        })
    )
  },

  /** 按主键局部更新记录 */
  update(id, patch) {
    return openDB().then(
      db =>
        new Promise((resolve, reject) => {
          const tx = db.transaction(STORE, 'readwrite')
          const getReq = tx.objectStore(STORE).get(id)
          getReq.onsuccess = () => {
            const record = getReq.result
            if (!record) {
              reject(new Error('队列记录不存在: ' + id))
              return
            }
            Object.assign(record, patch)
            const putReq = tx.objectStore(STORE).put(record)
            putReq.onsuccess = () => resolve(record)
          }
          getReq.onerror = () => reject(getReq.error)
          tx.onerror = () => reject(tx.error)
          tx.onabort = () => reject(tx.error)
        })
    )
  },

  /** 按 clientSeq 升序取待补传记录（PENDING / SENDING） */
  allPending() {
    return openDB().then(
      db =>
        new Promise((resolve, reject) => {
          const tx = db.transaction(STORE, 'readonly')
          const req = tx.objectStore(STORE).getAll()
          req.onsuccess = () => {
            const list = (req.result || [])
              .filter(r => r.status === 'PENDING' || r.status === 'SENDING')
              .sort((a, b) => a.clientSeq - b.clientSeq)
            resolve(list)
          }
          req.onerror = () => reject(req.error)
          tx.onerror = () => reject(tx.error)
        })
    )
  },

  /** 按主键删除（补传成功或丢弃冲突记录） */
  remove(id) {
    return openDB().then(
      db =>
        new Promise((resolve, reject) => {
          const tx = db.transaction(STORE, 'readwrite')
          const req = tx.objectStore(STORE).delete(id)
          req.onsuccess = () => resolve()
          tx.onerror = () => reject(tx.error)
          tx.onabort = () => reject(tx.error)
        })
    )
  },

  /** 按状态统计数量（UI 角标） */
  countByStatus(status) {
    return openDB().then(
      db =>
        new Promise((resolve, reject) => {
          const tx = db.transaction(STORE, 'readonly')
          const req = tx.objectStore(STORE).index('status').getAll(status)
          req.onsuccess = () => resolve(req.result.length)
          req.onerror = () => reject(req.error)
          tx.onerror = () => reject(tx.error)
        })
    )
  },

  /** 按状态取全部记录（如批量重置冲突记录为待补传） */
  allByStatus(status) {
    return openDB().then(
      db =>
        new Promise((resolve, reject) => {
          const tx = db.transaction(STORE, 'readonly')
          const req = tx.objectStore(STORE).index('status').getAll(status)
          req.onsuccess = () => resolve(req.result || [])
          req.onerror = () => reject(req.error)
          tx.onerror = () => reject(tx.error)
        })
    )
  }
}
