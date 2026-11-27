/**
 * 媒体地址工具。
 * <p>
 * 后端上传接口返回的是相对路径（如 `/api/v1/files/local/idcard/2026/11/xxx.png`），
 * 直接丢给 `<a target="_blank">` 会落到前端的 SPA 首页（vite 对未知路径返回 index.html），
 * 看起来就像"点了没反应"。统一在这里补上请求前缀，绝对地址原样返回。
 */

/** 相对地址补前缀；http(s)、协议相对、blob、data 原样返回 */
export function mediaUrl(url?: string | null): string {
  if (!url) return "";
  if (/^(https?:)?\/\//i.test(url) || url.startsWith("blob:") || url.startsWith("data:")) {
    return url;
  }
  // 只有后端接口返回的文件（/api/...）需要补接口前缀；
  // 前端 public 下的静态资源（如种子头像 /img/avatar/a1.png）要原样返回，否则会 404
  if (!url.startsWith("/api/")) {
    return url;
  }
  return `${import.meta.env.VITE_APP_BASE_API}${url}`;
}

/** 是否是可以直接在浏览器里预览的图片（pdf/zip 等走"打开文件"） */
export function isImageUrl(url?: string | null): boolean {
  if (!url) return false;
  const path = url.split("?")[0].split("#")[0];
  return /\.(png|jpe?g|gif|webp|bmp|svg)$/i.test(path);
}

/** 取扩展名（小写，不含点），用于展示文件类型 */
export function fileExtension(url?: string | null): string {
  if (!url) return "";
  const path = url.split("?")[0].split("#")[0];
  const dot = path.lastIndexOf(".");
  return dot >= 0 ? path.slice(dot + 1).toLowerCase() : "";
}
