/**
 * 通知跳转条件消费：把 URL 上的 keyword 查询参数同步到页面筛选条件。
 *
 * 背景：消息通知点击「去处理」时跳转的是带条件的地址（形如
 * `/inventory/stock?keyword=MT-SCREW-6M`），落地页需要据此把列表过滤到该单据，
 * 而不是只打开模块页面。
 *
 * 覆盖两种进入方式：
 * - 首次进入：setup 阶段预填 filter.keyword，首屏加载仍由页面自身的 onMounted 负责；
 * - 已停留在该页面（同路由仅 query 变化，组件被复用、不会重新 mount）：
 *   监听 query 变化后重新过滤。
 *
 * @param {object} filter 页面筛选对象（需含 keyword 字段，含 page 字段时会重置到第 1 页）
 * @param {Function} reload 重新加载数据的方法
 */
import { watch } from 'vue'
import { useRoute } from 'vue-router'

export function useQueryKeyword(filter, reload) {
  const route = useRoute()

  const apply = (keyword, reloadData) => {
    if (keyword == null || keyword === '') {
      return
    }
    filter.keyword = String(keyword)
    if ('page' in filter) {
      filter.page = 1
    }
    if (reloadData) {
      reload()
    }
  }

  // 首次进入只预填筛选条件，避免与 onMounted 的加载重复执行
  apply(route.query.keyword, false)
  // 同页面重复点击同类通知时组件复用，需要靠 query 变化驱动重新过滤
  watch(
    () => route.query.keyword,
    keyword => apply(keyword, true)
  )
}
