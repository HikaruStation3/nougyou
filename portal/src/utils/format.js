/**
 * 金额格式化：统一保留两位小数，空值按 0 处理。
 * 后端价格字段为元（DECIMAL(10,2)），前端展示统一走该函数，避免出现 12.5 这类不整齐的价格。
 * @param {number|string|null|undefined} value 金额
 * @returns {string} 形如 12.50
 */
export function money(value) {
  const num = Number(value);
  if (!Number.isFinite(num)) {
    return "0.00";
  }
  return num.toFixed(2);
}

/**
 * 正文分段：政策与资讯正文以纯文本入库，用换行分段。
 * 返回段落数组，模板里逐段渲染，避免把整段文本塞进一个 <p> 影响阅读。
 * @param {string|null|undefined} content 正文
 * @returns {string[]}
 */
export function toParagraphs(content) {
  return String(content || "")
    .split(/\r?\n/)
    .map((line) => line.trim())
    .filter(Boolean);
}

