import http from "./http";

/** 钱包概览：余额、累计充值、累计消费 */
export function getWallet() {
  return http.get("/wallet");
}

/** 流水分页，type 为空表示全部 */
export function getWalletTransactions(params) {
  return http.get("/wallet/transactions", { params });
}

/** 充值：配置了支付宝沙箱返回 payUrl，否则 mock=true 直接到账 */
export function rechargeWallet(amount) {
  return http.post("/wallet/recharge", { amount });
}

/** 提现（演示环境为模拟到账） */
export function withdrawWallet(data) {
  return http.post("/wallet/withdraw", data);
}

/** 沙箱充值单查询，回跳后可轮询 */
export function getRechargeStatus(rechargeNo) {
  return http.get(`/wallet/recharge/${rechargeNo}`);
}
