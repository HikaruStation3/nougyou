import { Storage } from "./storage";
import { STORAGE_KEYS, ROLE_ROOT } from "@/constants";
import { useUserStoreHook } from "@/stores/user";
import router from "@/router";

// 负责本地凭证与偏好的读写
//
// 登录态统一存放在 localStorage：同一浏览器只保留一份凭证，
// 任意标签页登录新账号都会覆盖旧账号，保证「一个浏览器 = 一个账号」。
// 其他标签页切换账号或退出登录时，由 setupAuthSync 监听 storage 事件同步。
export const AuthStorage = {
  getAccessToken(): string {
    return Storage.get(STORAGE_KEYS.ACCESS_TOKEN, "");
  },

  getRefreshToken(): string {
    return Storage.get(STORAGE_KEYS.REFRESH_TOKEN, "");
  },

  setTokens(accessToken: string, refreshToken: string, rememberMe: boolean): void {
    // token 写 localStorage：全标签页共用同一份，后登录的账号直接覆盖先前的
    Storage.set(STORAGE_KEYS.ACCESS_TOKEN, accessToken);
    Storage.set(STORAGE_KEYS.REFRESH_TOKEN, refreshToken);
    // 清理旧版本残留在 sessionStorage 的凭证，避免历史标签页还留着过期身份
    Storage.sessionRemove(STORAGE_KEYS.ACCESS_TOKEN);
    Storage.sessionRemove(STORAGE_KEYS.REFRESH_TOKEN);
    Storage.set(STORAGE_KEYS.REMEMBER_ME, rememberMe);
  },

  clearAuth(): void {
    Storage.remove(STORAGE_KEYS.ACCESS_TOKEN);
    Storage.remove(STORAGE_KEYS.REFRESH_TOKEN);
    Storage.sessionRemove(STORAGE_KEYS.ACCESS_TOKEN);
    Storage.sessionRemove(STORAGE_KEYS.REFRESH_TOKEN);
  },

  getRememberMe(): boolean {
    return Storage.get<boolean>(STORAGE_KEYS.REMEMBER_ME, false);
  },

  /** 记住的登录账号（只有用户名，不含凭证） */
  getRememberedUsername(): string {
    return Storage.get<string>(STORAGE_KEYS.REMEMBERED_USERNAME, "");
  },

  setRememberedUsername(username: string, remember: boolean): void {
    if (remember && username) {
      Storage.set(STORAGE_KEYS.REMEMBERED_USERNAME, username);
    } else {
      Storage.remove(STORAGE_KEYS.REMEMBERED_USERNAME);
    }
  },
};

/**
 * 权限判断
 */
export function hasPerm(value: string | string[], type: "button" | "role" = "button"): boolean {
  const { roles, perms } = useUserStoreHook().userInfo;

  if (!roles || !perms) {
    return false;
  }

  // 超级管理员拥有所有权限
  if (type === "button" && roles.includes(ROLE_ROOT)) {
    return true;
  }

  const auths = type === "button" ? perms : roles;
  return typeof value === "string"
    ? auths.includes(value)
    : value.some((perm) => auths.includes(perm));
}

/**
 * 重定向到登录页面
 */
export async function redirectToLogin(message: string = "请重新登录"): Promise<void> {
  ElNotification({
    title: "提示",
    message,
    type: "warning",
    duration: 3000,
  });

  await useUserStoreHook().resetAllState();

  try {
    // 跳转到登录页，保留当前路由用于登录后跳转
    const currentPath = router.currentRoute.value.fullPath;
    await router.push(`/login?redirect=${encodeURIComponent(currentPath)}`);
  } catch (error) {
    console.error("Redirect to login error:", error);
    // 强制跳转，即使路由重定向失败
    window.location.href = "/login";
  }
}

/**
 * 从 JWT 载荷里取用户标识（uid）
 *
 * 只用来判断「登录身份有没有变」，不做任何校验，后端仍然按签名验签。
 */
export function tokenUid(raw: string | null | undefined): string {
  if (!raw) return "";

  try {
    // localStorage 里的值经过 JSON.stringify，先去掉外层引号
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
function toBase64(input: string): string {
  const base64 = input.replace(/-/g, "+").replace(/_/g, "/");
  return base64 + "=".repeat((4 - (base64.length % 4)) % 4);
}

/**
 * 跨标签页同步登录态
 *
 * 凭证放在 localStorage，天然会被所有标签页共享。当别的标签页登录了另一个
 * 账号（或退出登录），本页内存里的用户信息、权限路由、静态缓存就都过期了，
 * 直接整页重载拿新身份，比逐个模块打补丁可靠。
 */
export function setupAuthSync(): void {
  window.addEventListener("storage", (event) => {
    // event.key === null 表示其他标签页执行了 localStorage.clear()
    if (event.key !== null && event.key !== STORAGE_KEYS.ACCESS_TOKEN) {
      return;
    }

    const prevUid = tokenUid(event.oldValue);
    const nextUid = tokenUid(AuthStorage.getAccessToken());

    // 同一账号只是刷新了 accessToken：内存状态仍然有效，不用打断用户
    if (prevUid && prevUid === nextUid) {
      return;
    }

    // 本来就没登录、且正停在登录页：不必打扰正在输入的人
    if (!prevUid && router.currentRoute.value.path === "/login") {
      return;
    }

    ElNotification({
      title: "登录态已变更",
      message: nextUid
        ? "该浏览器已在其他标签页登录其他账号，正在同步"
        : "该浏览器已在其他标签页退出登录",
      type: "warning",
      duration: 1500,
    });

    setTimeout(() => window.location.reload(), 600);
  });
}
