import http, { TOKEN_KEY } from "./http";

/** 业务场景：经营咨询（商家客服主场景） */
export const AI_SCENES = [
  { code: "BIZ_CONSULT", name: "经营咨询" },
];

const AI_BASE = "/api/v1/ai";
/** done / error 到达后最多再等多久让服务端关连接，避免「停止生成」按钮卡住 */
const STREAM_END_TIMEOUT_MS = 5000;

function parseFrame(raw) {
  let event = "message";
  const dataLines = [];
  for (const line of raw.split("\n")) {
    if (!line || line.startsWith(":")) continue;
    if (line.startsWith("event:")) {
      event = line.slice(6).trim();
    } else if (line.startsWith("data:")) {
      dataLines.push(line.slice(5).replace(/^ /, ""));
    }
  }
  if (!dataLines.length) return null;
  const data = dataLines.join("\n");
  try {
    return { event, data: JSON.parse(data) };
  } catch {
    return { event, data };
  }
}

function dispatch(frame, handlers) {
  if (!frame) return;
  switch (frame.event) {
    case "meta":
      handlers.onMeta?.(frame.data);
      break;
    case "delta": {
      const content = typeof frame.data === "string" ? frame.data : frame.data?.content;
      if (content) handlers.onDelta?.(content);
      break;
    }
    case "done":
      handlers.onDone?.(frame.data);
      break;
    case "error":
      handlers.onError?.(frame.data?.message || "AI 服务暂时不可用");
      break;
    default:
      break;
  }
}

const aiApi = {
  /** 新建会话（也可在首条提问时由后端自动创建） */
  createSession(payload = {}) {
    return http.post("/ai/sessions", payload);
  },

  /** 我的会话列表 */
  listSessions(params = {}) {
    return http.get("/ai/sessions", { params });
  },

  /** 会话历史消息 */
  listMessages(sessionId, params = {}) {
    return http.get(`/ai/sessions/${sessionId}/messages`, { params });
  },

  /**
   * 流式问答。EventSource 不能带 Authorization 和请求体，所以用 fetch 读 SSE。
   * 事件序列：meta → delta… → done / error
   */
  async chatStream(payload, handlers, signal) {
    const token = sessionStorage.getItem(TOKEN_KEY);
    const response = await fetch(`${AI_BASE}/chat/stream`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json;charset=utf-8",
        Accept: "text/event-stream",
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: JSON.stringify(payload),
      signal,
    });

    if (!response.ok || !response.body) {
      let message = `请求失败（${response.status}）`;
      try {
        const body = await response.json();
        message = body?.msg || body?.message || message;
      } catch {
        // 非 JSON 响应沿用默认提示
      }
      if (response.status === 401) message = "登录状态已过期，请重新登录";
      throw new Error(message);
    }

    const reader = response.body.getReader();
    const decoder = new TextDecoder("utf-8");
    let buffer = "";
    let finished = false;
    let watchdog = null;
    const armWatchdog = () => {
      if (watchdog) return;
      watchdog = setTimeout(() => reader.cancel().catch(() => undefined), STREAM_END_TIMEOUT_MS);
    };
    const wrapped = {
      ...handlers,
      onDone(done) {
        finished = true;
        handlers.onDone?.(done);
        armWatchdog();
      },
      onError(message) {
        finished = true;
        handlers.onError?.(message);
        armWatchdog();
      },
    };

    try {
      for (;;) {
        const { done, value } = await reader.read();
        if (done) break;
        buffer += decoder.decode(value, { stream: true }).replace(/\r\n/g, "\n");
        let boundary = buffer.indexOf("\n\n");
        while (boundary >= 0) {
          dispatch(parseFrame(buffer.slice(0, boundary)), wrapped);
          buffer = buffer.slice(boundary + 2);
          boundary = buffer.indexOf("\n\n");
        }
      }
      // 流结束时补处理最后一个未以空行收尾的事件
      if (!finished && buffer.trim()) dispatch(parseFrame(buffer), wrapped);
    } finally {
      if (watchdog) clearTimeout(watchdog);
    }
  },
};

export default aiApi;
