/**
 * 通用表单校验规则
 * <p>正则与规则工厂集中在此维护，避免同一规则散落各表单导致口径漂移。
 * 与后端 jakarta.validation 约束保持一致（见 ErrorMsg）。</p>
 * <p>约定：所有 optional* 规则都是「留空放行、填写才校验」，
 * 因此可以安全地加在非必填字段上，不会凭空产生必填约束。</p>
 */
import dayjs from 'dayjs'

/** 手机号（11 位）或带区号座机，座机兼容 023-6789-2200 / 028-85236611 / 0816-231-8890 */
export const PHONE_REGEX = /^(1[3-9]\d{9}|0\d{2,3}-?\d{3,4}-?\d{4})$/

/** 纳税人识别号 / 统一社会信用代码：15~20 位数字或字母 */
export const TAX_NO_REGEX = /^[0-9A-Za-z]{15,20}$/

/** 编码类：不含空格与中文即可（对历史编码足够宽松，只拦明显异常输入） */
export const CODE_REGEX = /^[^\s\u4e00-\u9fa5]+$/

/** 身份证号：18 位（末位可为 X/x） */
export const ID_CARD_REGEX = /^[1-9]\d{5}(18|19|20)\d{2}(0[1-9]|1[0-2])(0[1-9]|[12]\d|3[01])\d{3}[\dXx]$/

/** 银行账号：8~30 位数字 */
export const BANK_ACCOUNT_REGEX = /^\d{8,30}$/

/** 取值的字符串形式，null/undefined 归一为空串 */
function toText(value) {
  return value == null ? '' : String(value).trim()
}

/**
 * 通用可选校验：留空放行，填写时执行 validate(value)，返回错误文案则校验失败
 *
 * @param {(value: any) => string|null} validate 校验函数
 * @param {string} message 兜底错误文案
 * @param {string} trigger 触发时机，默认 blur
 * @returns {object} Element Plus 表单项规则
 */
export function optionalCustom(validate, message, trigger = 'blur') {
  return {
    trigger,
    validator: (_rule, value, callback) => {
      const text = toText(value)
      if (text === '') {
        callback()
        return
      }
      const error = validate(value)
      error ? callback(new Error(error || message)) : callback()
    }
  }
}

/**
 * 可选格式规则：留空放行，填写时按正则校验
 *
 * @param {RegExp} pattern 校验正则
 * @param {string} message 错误提示
 * @returns {object} Element Plus 表单项规则
 */
export function optionalPattern(pattern, message) {
  return optionalCustom(value => (pattern.test(toText(value)) ? null : message), message)
}

/** 联系电话（可选） */
export function optionalPhone(message = '联系电话格式不正确，请输入手机号或带区号座机') {
  return optionalPattern(PHONE_REGEX, message)
}

/** 联系邮箱（可选） */
export function optionalEmail(message = '联系邮箱格式不正确') {
  return { type: 'email', message, trigger: 'blur' }
}

/** 税号 / 统一社会信用代码（可选） */
export function optionalTaxNo(message = '税号格式不正确（15~20 位数字或字母）') {
  return optionalPattern(TAX_NO_REGEX, message)
}

/** 编码类（可选）：不含空格与中文 */
export function optionalCode(message = '编码不能包含空格或中文') {
  return optionalPattern(CODE_REGEX, message)
}

/** 身份证号（可选） */
export function optionalIdCard(message = '身份证号格式不正确') {
  return optionalPattern(ID_CARD_REGEX, message)
}

/** 银行账号（可选） */
export function optionalBankAccount(message = '银行账号应为 8~30 位数字') {
  return optionalPattern(BANK_ACCOUNT_REGEX, message)
}

/**
 * 可选数值规则：留空放行，填写时须为数字且落在 [min, max]
 *
 * @param {{min?: number, max?: number, message?: string, scale?: number}} options 约束
 * @returns {object} Element Plus 表单项规则
 */
export function optionalNumber(options = {}) {
  const { min, max, scale, message } = options
  const defaultMsg = [
    min != null && max != null ? `应为 ${min}~${max} 之间的数字`
      : min != null ? `应不小于 ${min}`
        : max != null ? `应不大于 ${max}` : '应为数字',
    scale != null ? `最多 ${scale} 位小数` : ''
  ].filter(Boolean).join('，')

  return optionalCustom(value => {
    const num = Number(value)
    if (!Number.isFinite(num)) return message || '应为数字'
    if (min != null && num < min) return message || defaultMsg
    if (max != null && num > max) return message || defaultMsg
    if (scale != null) {
      const dot = toText(value).indexOf('.')
      if (dot >= 0 && toText(value).length - dot - 1 > scale) return message || defaultMsg
    }
    return null
  }, message || defaultMsg)
}

/** 可选正数（> 0） */
export function optionalPositive(message = '应大于 0') {
  return optionalCustom(value => {
    const num = Number(value)
    if (!Number.isFinite(num)) return '应为数字'
    return num > 0 ? null : message
  }, message)
}

/** 可选非负数（>= 0） */
export function optionalNonNegative(message = '不能小于 0') {
  return optionalCustom(value => {
    const num = Number(value)
    if (!Number.isFinite(num)) return '应为数字'
    return num >= 0 ? null : message
  }, message)
}

/** 可选百分比（0~100，按百分数填写） */
export function optionalPercent(message = '比例应在 0~100 之间') {
  return optionalNumber({ min: 0, max: 100, message })
}

/** 可选比率（0~1，如损耗率） */
export function optionalRate(message = '比率应在 0~1 之间') {
  return optionalNumber({ min: 0, max: 1, message })
}

/**
 * 跨字段：当前日期不得早于参照日期
 *
 * @param {() => any} getStart 取参照日期的方法（返回日期字符串/Date）
 * @param {string} startLabel 参照日期字段的中文名
 * @param {string} [message] 自定义错误提示
 * @returns {object} Element Plus 表单项规则
 */
export function dateNotBefore(getStart, startLabel, message) {
  return optionalCustom(value => {
    const start = getStart()
    if (!start) return null
    const end = dayjs(value)
    if (!end.isValid()) return '日期格式不正确'
    return end.isBefore(dayjs(start), 'day')
      ? (message || `不能早于${startLabel}`)
      : null
  }, message)
}

/**
 * 跨字段通用规则：留空放行，填写时执行 validate(value) 返回错误文案即失败
 *
 * @param {(value: any) => string|null} validate 校验函数
 * @param {string} message 兜底错误文案
 * @returns {object} Element Plus 表单项规则
 */
export function optionalCrossField(validate, message) {
  return optionalCustom(validate, message)
}
