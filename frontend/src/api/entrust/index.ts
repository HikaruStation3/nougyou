import request from "@/utils/request";

const ADMIN_ENTRUST_BASE_URL = "/api/v1/admin/entrusts";
const ENTRUST_BASE_URL = "/api/v1/entrusts";

export interface EntrustQueryParams {
  pageNum?: number;
  pageSize?: number;
  status?: number;
  keyword?: string;
}

export interface EntrustVO {
  id: string;
  entrustNo: string;
  entrustUserId: string;
  entrustUserName?: string;
  agentUserId: string;
  agentUserName?: string;
  productId: string;
  productName?: string;
  productCover?: string;
  splitRatio?: number;
  settleCycle: number;
  agreementDesc?: string;
  startDate?: string;
  endDate?: string;
  status: number;
  confirmTime?: string;
  createTime?: string;
}

export interface SettlementVO {
  id: string;
  entrustId: string;
  entrustNo: string;
  productName?: string;
  settleMonth: string;
  saleQty?: number;
  saleAmount?: number;
  refundQty?: number;
  refundAmount?: number;
  entrustIncome?: number;
  agentIncome?: number;
  status: number;
  settleTime?: string;
}

export interface EntrustScheduleRunVO {
  runAt?: string;
  expired?: number;
  settled?: number;
  skipped?: number;
  costMs?: number;
  busy?: boolean;
  details?: string[];
}

export interface EntrustScheduleConfigVO {
  settleEnabled: boolean;
  settleDay?: number;
  settleTime?: string;
  expireEnabled: boolean;
  expireTime?: string;
  lookbackMonths?: number;
  lastSettleDate?: string;
  lastSettleResult?: string;
  lastExpireDate?: string;
  remark?: string;
  updateTime?: string;
  masterEnabled?: boolean;
}

export interface EntrustScheduleConfigForm {
  settleEnabled: boolean;
  settleDay: number;
  settleTime: string;
  expireEnabled: boolean;
  expireTime: string;
  lookbackMonths?: number;
  remark?: string;
  /** 与保存一起提交：清空「今日已执行」标记，避免重置后被旧时刻抢跑 */
  resetToday?: boolean;
}

const EntrustAPI = {
  /** 后台委托关系列表（结算页选择关系用） */
  getAdminPage(queryParams: EntrustQueryParams) {
    return request<any, PageResult<EntrustVO>>({
      url: ADMIN_ENTRUST_BASE_URL,
      method: "get",
      params: queryParams,
    });
  },

  /** 手工执行一次委托结算定时任务：到期终止 + 按月/按季自动出单（幂等） */
  runSchedule() {
    return request<any, EntrustScheduleRunVO>({
      url: `${ADMIN_ENTRUST_BASE_URL}/schedule/run`,
      method: "post",
    });
  },

  /** 读取委托结算定时任务设置 */
  getScheduleConfig() {
    return request<any, EntrustScheduleConfigVO>({
      url: `${ADMIN_ENTRUST_BASE_URL}/schedule/config`,
      method: "get",
    });
  },

  /** 保存委托结算定时任务设置（保存后下一分钟生效，无需重启） */
  saveScheduleConfig(data: EntrustScheduleConfigForm) {
    return request<any, EntrustScheduleConfigVO>({
      url: `${ADMIN_ENTRUST_BASE_URL}/schedule/config`,
      method: "put",
      data,
    });
  },

  /** 重置「今日已执行」标记：清掉上次结算/到期扫描记录，让调度器在当前时刻重新判断（演示用） */
  resetScheduleToday() {
    return request<any, EntrustScheduleConfigVO>({
      url: `${ADMIN_ENTRUST_BASE_URL}/schedule/reset`,
      method: "post",
    });
  },

  /** API-095 生成月度结算单 */
  settle(id: string, settleMonth: string) {
    return request<any, SettlementVO>({
      url: `${ADMIN_ENTRUST_BASE_URL}/${id}/settle`,
      method: "post",
      data: { settleMonth },
    });
  },

  /** API-094 结算单列表 */
  getSettlements(id: string, queryParams?: { settleMonth?: string; pageNum?: number; pageSize?: number }) {
    return request<any, PageResult<SettlementVO>>({
      url: `${ENTRUST_BASE_URL}/${id}/settlements`,
      method: "get",
      params: queryParams,
    });
  },
};

export default EntrustAPI;
