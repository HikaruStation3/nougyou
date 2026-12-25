import request from "@/utils/request";

/** 业务场景：经营咨询 / 销售数据统计 / 销售可行性分析 */
export type AiSceneCode = "BIZ_CONSULT" | "SALE_STAT" | "SALE_ANALYSIS";

export interface ChatSession {
  id: number;
  userId?: number;
  /** 管理员监控视角返回 */
  userName?: string;
  sceneCode: AiSceneCode;
  sceneName: string;
  title: string;
  model: string;
  msgCount: number;
  createTime: string;
  updateTime: string;
}

export interface ChatMessage {
  id: number;
  sessionId: number;
  role: "user" | "assistant";
  content: string;
  flagged: boolean;
  createTime: string;
}

const AI_BASE_URL = "/api/v1/ai";
const ADMIN_AI_BASE_URL = "/api/v1/admin/ai";

/* ------------------------------- FR-027 销售统计 ------------------------------- */

export interface SalesPoint {
  /** yyyy-MM */
  month: string;
  qty: number;
  amount: number;
}

export interface SalesStatItem {
  productId: number;
  productName: string;
  cover?: string;
  stock: number;
  unit?: string;
  saleQty: number;
  saleAmount: number;
  refundQty: number;
  refundAmount: number;
  trend: SalesPoint[];
  /** 商品所属商家 id（管理端平台视角用于区分店铺） */
  farmerId?: number;
  /** 商品所属店铺展示名 */
  shopName?: string;
}

export interface SalesStatQuery {
  /** 店铺筛选：仅管理员有效，不传为全平台；农户账号会被后端忽略 */
  shopId?: number;
  productId?: number;
  startDate?: string;
  endDate?: string;
  groupBy?: "product" | "month";
}

export interface SalesStatResult {
  startDate: string;
  endDate: string;
  groupBy: "product" | "month";
  totalQty: number;
  totalAmount: number;
  refundQty: number;
  refundAmount: number;
  productCount: number;
  stockTotal: number;
  items: SalesStatItem[];
  trend: SalesPoint[];
}

/* ------------------------------- FR-028 可行性分析 ------------------------------- */

export interface SalesAnalysisRequest {
  productId: number;
  months?: number;
  sessionId?: number;
}

export interface ProductAnalysis {
  productId: number;
  productName: string;
  saleQty: number;
  trendDirection: "up" | "flat" | "down";
  suggestion: string;
  /** 商品所属店铺展示名，明确建议对象 */
  shopName?: string;
}

export interface SalesAnalysisResult {
  sessionId: number;
  messageId: number;
  answer: string;
  products: ProductAnalysis[];
  tokenCount: number;
  /** 分析对象商品 */
  productId?: number;
  productName?: string;
  /** 分析对象所属店铺（建议的接收方） */
  shopName?: string;
}

/* ------------------------------- 店铺经营体检 ------------------------------- */

export interface ShopOption {
  farmerId: number;
  shopName: string;
  productCount: number;
}

export interface ShopCheckRequest {
  shopId?: number;
  months?: number;
  sessionId?: number;
}

export interface ShopCheckResult {
  shopId: number;
  shopName: string;
  startDate: string;
  endDate: string;
  months: number;
  totalQty: number;
  totalAmount: number;
  refundQty: number;
  refundAmount: number;
  /** 退款金额占销售额比例（%） */
  refundRate: number;
  productCount: number;
  stockTotal: number;
  /** 店铺整体库存周转天数，-1 表示区间无成交无法测算 */
  turnoverDays: number;
  slowCount: number;
  topProducts: SalesStatItem[];
  slowProducts: SalesStatItem[];
  sessionId: number;
  messageId: number;
  answer: string;
  tokenCount: number;
}

/* ------------------------------- FR-036 对话监控 ------------------------------- */

export interface AdminSessionQuery {
  pageNum?: number;
  pageSize?: number;
  userId?: number;
  sceneCode?: AiSceneCode;
  startTime?: string;
  endTime?: string;
  keyword?: string;
}

export interface AiOverview {
  sessionCount: number;
  messageCount: number;
  flaggedCount: number;
  todaySessions: number;
  activeUsers: number;
}

/* ------------------------------- FR-037 提示词管理 ------------------------------- */

export interface PromptConfig {
  id: number;
  sceneCode: string;
  sceneName: string;
  promptContent: string;
  version: number;
  isEnable: number;
  updateUserId?: number;
  updateUserName?: string;
  updateTime: string;
}

export interface PromptSaveRequest {
  sceneCode: string;
  sceneName: string;
  promptContent: string;
}


const AIAPI = {
  /** 销量与库存统计（FR-027），仅本店数据 */
  salesStat(params: SalesStatQuery = {}) {
    return request<any, SalesStatResult>({
      url: `${AI_BASE_URL}/sales/stat`,
      method: "get",
      params,
    });
  },

  /** 销售可行性分析（FR-028），传入 sessionId 可继续追问 */
  salesAnalysis(data: SalesAnalysisRequest) {
    return request<any, SalesAnalysisResult>({
      url: `${AI_BASE_URL}/sales/analysis`,
      method: "post",
      data,
      timeout: 120000,
    });
  },

  /** 统计页店铺下拉：管理员返回全部店铺，农户只返回自己 */
  salesShops() {
    return request<any, ShopOption[]>({
      url: `${AI_BASE_URL}/sales/shops`,
      method: "get",
    });
  },

  /** 店铺经营体检：主体是店铺，产出风险诊断与建议动作 */
  salesShopCheck(data: ShopCheckRequest) {
    return request<any, ShopCheckResult>({
      url: `${AI_BASE_URL}/sales/shop-check`,
      method: "post",
      data,
      timeout: 120000,
    });
  },

  /** 管理员：AI 监控概览（FR-036） */
  adminOverview() {
    return request<any, AiOverview>({
      url: `${ADMIN_AI_BASE_URL}/overview`,
      method: "get",
    });
  },

  /** 管理员：全平台 AI 会话分页（FR-036） */
  adminSessions(params: AdminSessionQuery = {}) {
    return request<any, PageResult<ChatSession>>({
      url: `${ADMIN_AI_BASE_URL}/sessions`,
      method: "get",
      params,
    });
  },

  /** 管理员：会话全文，命中管控规则的消息 flagged=true（FR-036） */
  adminMessages(sessionId: number, params: { pageNum?: number; pageSize?: number } = {}) {
    return request<any, PageResult<ChatMessage>>({
      url: `${ADMIN_AI_BASE_URL}/sessions/${sessionId}/messages`,
      method: "get",
      params,
    });
  },

  /** 管理员：提示词全部版本（FR-037） */
  listPrompts(sceneCode?: string) {
    return request<any, PromptConfig[]>({
      url: `${ADMIN_AI_BASE_URL}/prompts`,
      method: "get",
      params: { sceneCode },
    });
  },

  /** 管理员：新增提示词版本并立即启用（FR-037） */
  createPrompt(data: PromptSaveRequest) {
    return request<any, PromptConfig>({
      url: `${ADMIN_AI_BASE_URL}/prompts`,
      method: "post",
      data,
    });
  },

  /** 管理员：回滚启用指定版本（FR-037） */
  enablePrompt(id: number) {
    return request<any, PromptConfig>({
      url: `${ADMIN_AI_BASE_URL}/prompts/${id}/enable`,
      method: "put",
    });
  },
};

export default AIAPI;
