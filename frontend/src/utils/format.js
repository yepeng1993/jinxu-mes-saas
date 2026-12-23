/**
 * 数量格式化：工件/板材以「个、张」计，去掉无意义的小数位（最多保留 2 位）
 * <p>后端 BigDecimal 会返回 "60.0000" 这类定长字符串，直接展示冗余且易误读，
 * 统一在此收敛展示形态（千分位 + 最多 2 位小数）。</p>
 * @param {number|string} value 原始数量
 * @param {string} [fallback='0'] 不可解析时的兜底展示
 * @returns {string}
 */
export function formatQty(value, fallback = '0') {
  if (value === null || value === undefined || value === '') {
    return fallback
  }
  const num = Number(value)
  if (!Number.isFinite(num)) {
    return fallback
  }
  return num.toLocaleString('zh-CN', { maximumFractionDigits: 2 })
}
