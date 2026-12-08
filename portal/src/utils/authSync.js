import { ElMessage } from "element-plus";
import { TOKEN_KEY } from "../api/http";

/**
 * 从 JWT 载荷里取用户标识（uid）
 *
 * 只用来判断「登录身份有没有变」，不做任何校验，后端仍然按签名验签。
 */
function tokenUid(raw) {
  if (!raw) return "";

  try {
    const token = String(raw).replace(/^"|"$/g, "");
    const payload = token.split(".")[1];
    if (!payload) return "";

    const json = JSON.parse(atob(toBase64(payload)));
    return String(json.uid ?? json.sub ?? "");
  } catch {
    return "";
  }
}

/** base64url → 标准 base64，并补齐被去掉的 = 号 */
function toBase64(input) {
  const base64 = input.replace(/-/g, "+").replace(/_/g, "/");
  return base64 + "=".repeat((4 - (base64.length % 4)) % 4);
}

/**
 * 跨标签页同步登录态
 *
 * 凭证放在 localStorage，天然被所有标签页共享。其他标签页登录了别的账号
 * （或退出登录）后，本页内存里的用户信息、路由守卫判断全过期了，
 * 直接整页重载拿新身份，保证「一个浏览器 = 一个账号」。
 */
export function installAuthSync() {
  window.addEventListener("storage", (event) => {
    // event.key === null 表示其他标签页执行了 localStorage.clear()
    if (event.key !== null && event.key !== TOKEN_KEY) {
      return;
    }

    const prevUid = tokenUid(event.oldValue);
    const nextUid = tokenUid(localStorage.getItem(TOKEN_KEY));

    // 同一账号只是刷新了 accessToken：内存状态仍然有效，不打断用户
    if (prevUid && prevUid === nextUid) {
      return;
    }

    // 本来就没登录、且正停在登录页：不必打扰正在输入的人
    if (!prevUid && window.location.hash.startsWith("#/login")) {
      return;
    }

    ElMessage.warning(
      nextUid
        ? "该浏览器已在其他标签页登录其他账号，正在同步"
        : "该浏览器已在其他标签页退出登录"
    );

    setTimeout(() => window.location.reload(), 600);
  });
}
