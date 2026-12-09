import axios from "axios";
import { ElMessage } from "element-plus";

// 登录态存在 localStorage：同一浏览器只保留一份凭证，
// 任意标签页登录新账号都会覆盖旧账号（一个浏览器 = 一个账号）。
const TOKEN_KEY = "portal_token";
const REFRESH_TOKEN_KEY = "portal_refresh_token";
const USER_KEY = "portal_user";

/**
 * 读取当前访问令牌。SSE（fetch 读流）这类走不到 axios 拦截器的场景统一用它，
 * 以后存储介质再变（sessionStorage/localStorage）只需改这一处。
 */
export function getAccessToken() {
  return localStorage.getItem(TOKEN_KEY);
}

const http = axios.create({
  baseURL: "/api/v1",
  timeout: 15000,
});

http.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY);
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

/** 多个请求同时 403 时只刷新一次令牌，其余请求复用这次结果 */
let refreshing = null;

function clearLoginState() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(REFRESH_TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
}

/**
 * 用刷新令牌换一个访问令牌。
 * 后端 refresh 时会重新查库组装权限，所以管理员改过角色后，
 * 旧 token 里还是升级前的权限，刷新一次就能拿到新权限，用户不用重新登录。
 */
function refreshAccessToken() {
  if (refreshing) {
    return refreshing;
  }
  const refreshToken = localStorage.getItem(REFRESH_TOKEN_KEY);
  if (!refreshToken) {
    return Promise.reject(new Error("没有可用的刷新令牌"));
  }
  refreshing = axios
    .post(`/api/v1/auth/refresh-token?refreshToken=${encodeURIComponent(refreshToken)}`)
    .then((response) => {
      const body = response.data;
      if (body?.code !== "00000" || !body.data?.accessToken) {
        const err = new Error(body?.msg || "刷新登录态失败");
        err.business = true;
        throw err;
      }
      localStorage.setItem(TOKEN_KEY, body.data.accessToken);
      if (body.data.refreshToken) {
        localStorage.setItem(REFRESH_TOKEN_KEY, body.data.refreshToken);
      }
      return body.data.accessToken;
    })
    .finally(() => {
      refreshing = null;
    });
  return refreshing;
}

http.interceptors.response.use(
  (response) => {
    const body = response.data;
    if (body && body.code !== undefined) {
      if (body.code === "00000") {
        return body.data;
      }
      // silent：后台轮询类请求（如购物车角标）失败时不打扰用户
      if (!response.config?.silent) {
        ElMessage.error(body.msg || "请求失败");
      }
      return Promise.reject(new Error(body.msg || "请求失败"));
    }
    return body;
  },
  (error) => {
    const data = error.response?.data;
    const status = error.response?.status;
    if (status === 401) {
      clearLoginState();
      if (!window.location.hash.startsWith("#/login")) {
        window.location.hash = "#/login";
      }
      ElMessage.error(data?.msg || "登录已过期，请重新登录");
      return Promise.reject(error);
    }
    if (status === 403) {
      const config = error.config || {};
      // 角色/权限刚被管理员改过时，浏览器里还是旧 token，先静默换一次令牌再重试；
      // _retried 保证只重试一次，避免死循环。
      if (!config._retried) {
        config._retried = true;
        return refreshAccessToken()
          .then((token) => {
            config.headers = config.headers || {};
            config.headers.Authorization = `Bearer ${token}`;
            return http(config);
          })
          .catch((retryError) => {
            // 换过令牌仍然 403：是真的没有这个权限，按原样提示
            if (retryError?.response?.status === 403) {
              if (!config.silent) {
                ElMessage.error(retryError.response.data?.msg || "权限不足");
              }
              return Promise.reject(retryError);
            }
            // 刷新令牌被后端拒绝（业务错误 / 401）：登录态不可用，回登录页
            const authFailed =
              retryError?.business ||
              retryError?.response?.status === 401 ||
              retryError?.message === "没有可用的刷新令牌";
            if (authFailed) {
              clearLoginState();
              if (!window.location.hash.startsWith("#/login")) {
                window.location.hash = "#/login";
              }
              ElMessage.error("账号权限已更新，请重新登录");
              return Promise.reject(error);
            }
            // 纯网络异常：只提示，不动登录态
            if (!config.silent) {
              ElMessage.error("网络异常，请稍后重试");
            }
            return Promise.reject(error);
          });
      }
      if (!config.silent) {
        ElMessage.error(data?.msg || "权限不足");
      }
      return Promise.reject(error);
    }
    if (!error.config?.silent) {
      ElMessage.error(data?.msg || error.message || "网络异常，请稍后重试");
    }
    return Promise.reject(error);
  }
);

export { TOKEN_KEY, REFRESH_TOKEN_KEY, USER_KEY };
export default http;
