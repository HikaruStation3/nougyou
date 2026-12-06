<template>
  <div class="wallet-page">
    <section class="page-hero">
      <h1>我的钱包</h1>
      <p>余额可直接用于订单支付，售后退款原路退回余额；充值走支付宝沙箱，未配置时自动模拟到账。</p>
    </section>

    <section class="wallet-card">
      <div class="wallet-balance">
        <span class="wallet-balance__label">可用余额</span>
        <strong class="wallet-balance__value">￥{{ money(wallet.balance) }}</strong>
        <div class="wallet-balance__meta">
          累计收入 ￥{{ money(wallet.totalIncome) }}
          <span class="dot">·</span>
          累计充值 ￥{{ money(wallet.totalRecharge) }}
          <span class="dot">·</span>
          累计消费 ￥{{ money(wallet.totalExpense) }}
        </div>
      </div>
      <div class="wallet-actions">
        <el-button type="primary" icon="plus" @click="openRecharge">充值</el-button>
        <el-button icon="minus" @click="openWithdraw">提现</el-button>
      </div>
    </section>

    <el-card shadow="never" class="table-card">
      <div class="toolbar">
        <el-select v-model="type" placeholder="全部类型" clearable style="width: 150px" @change="handleSearch">
          <el-option label="充值" :value="1" />
          <el-option label="消费" :value="2" />
          <el-option label="退款" :value="3" />
          <el-option label="提现" :value="4" />
          <el-option label="结算收入" :value="5" />
        </el-select>
        <el-button icon="refresh" @click="handleSearch">刷新</el-button>
      </div>

      <el-table v-loading="loading" :data="records" border stripe empty-text="暂无资金流水">
        <el-table-column prop="createTime" label="时间" width="170" />
        <el-table-column label="类型" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="typeTag(row.type)" effect="plain">{{ row.typeName }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="金额" width="130" align="right">
          <template #default="{ row }">
            <span :class="isIncome(row.type) ? 'amount-in' : 'amount-out'">
              {{ isIncome(row.type) ? "+" : "-" }}￥{{ money(row.amount) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="变动后余额" width="130" align="right">
          <template #default="{ row }">￥{{ money(row.balanceAfter) }}</template>
        </el-table-column>
        <el-table-column prop="remark" label="说明" min-width="220" show-overflow-tooltip />
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="pageNum"
          v-model:page-size="pageSize"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          @current-change="loadTransactions"
          @size-change="handleSearch"
        />
      </div>
    </el-card>

    <el-dialog v-model="rechargeVisible" title="钱包充值" width="460px">
      <el-alert
        v-if="alipayReady"
        type="info"
        :closable="false"
        show-icon
        title="将跳转支付宝沙箱收银台"
        description="使用沙箱买家账号付款，成功后自动回到本页入账，不会产生真实扣款。"
        class="mb-3"
      />
      <el-alert
        v-else
        type="warning"
        :closable="false"
        show-icon
        title="当前为模拟充值"
        description="未配置支付宝沙箱（alipay.enabled=true 且填写三要素），确认后余额立即到账。"
        class="mb-3"
      />

      <div class="quick-amounts">
        <el-button v-for="item in quickAmounts" :key="item" :type="rechargeAmount === item ? 'primary' : ''" plain @click="rechargeAmount = item">
          ￥{{ item }}
        </el-button>
      </div>
      <el-form label-width="80px">
        <el-form-item label="充值金额">
          <el-input-number v-model="rechargeAmount" :min="1" :max="1000" :precision="2" :step="10" style="width: 100%" />
        </el-form-item>
      </el-form>
      <p class="dialog-tip">单笔 1~1000 元；充值金额仅用于毕业设计演示。</p>

      <template #footer>
        <el-button @click="rechargeVisible = false">取消</el-button>
        <el-button type="primary" :loading="rechargeLoading" @click="submitRecharge">
          {{ alipayReady ? "去支付宝付款" : "确认充值" }}
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="withdrawVisible" title="钱包提现" width="460px">
      <el-alert
        type="warning"
        :closable="false"
        show-icon
        title="演示环境为模拟提现"
        description="沙箱转账需要签约与收款方账号，且到账是异步的；这里直接扣减余额并记账，便于演示。"
        class="mb-3"
      />
      <el-form label-width="80px">
        <el-form-item label="提现金额">
          <el-input-number v-model="withdrawAmount" :min="1" :max="Number(wallet.balance) || 0" :precision="2" :step="10" style="width: 100%" />
        </el-form-item>
        <el-form-item label="提现到">
          <el-input v-model="withdrawAccount" placeholder="支付宝账号（选填，仅用于备注）" maxlength="64" />
        </el-form-item>
      </el-form>
      <p class="dialog-tip">可提现余额 ￥{{ money(wallet.balance) }}，提现后立即从余额中扣除。</p>

      <template #footer>
        <el-button @click="withdrawVisible = false">取消</el-button>
        <el-button type="primary" :loading="withdrawLoading" @click="submitWithdraw">确认提现</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, ref } from "vue";
import { ElMessage, ElMessageBox } from "element-plus";
import { getWallet, getWalletTransactions, rechargeWallet, withdrawWallet } from "../api/wallet";
import { alipayStatus } from "../utils/alipay";
import { money } from "../utils/format";

const wallet = ref({ balance: 0, totalRecharge: 0, totalExpense: 0, totalIncome: 0 });
const records = ref([]);
const total = ref(0);
const pageNum = ref(1);
const pageSize = ref(10);
const type = ref(null);
const loading = ref(false);

const rechargeVisible = ref(false);
const rechargeAmount = ref(50);
const rechargeLoading = ref(false);
const alipayReady = ref(false);
const quickAmounts = [10, 50, 100, 200];

const withdrawVisible = ref(false);
const withdrawAmount = ref(10);
const withdrawAccount = ref("");
const withdrawLoading = ref(false);

async function loadWallet() {
  wallet.value = await getWallet();
}

async function loadTransactions() {
  loading.value = true;
  try {
    const params = { pageNum: pageNum.value, pageSize: pageSize.value };
    if (type.value !== null && type.value !== "") {
      params.type = type.value;
    }
    const data = await getWalletTransactions(params);
    records.value = data?.list || [];
    total.value = data?.total || 0;
  } catch {
    records.value = [];
    total.value = 0;
  } finally {
    loading.value = false;
  }
}

function handleSearch() {
  pageNum.value = 1;
  loadTransactions();
}

async function openRecharge() {
  rechargeVisible.value = true;
  try {
    const status = await alipayStatus();
    alipayReady.value = !!status.ready;
  } catch {
    alipayReady.value = false;
  }
}

async function submitRecharge() {
  if (!rechargeAmount.value || rechargeAmount.value < 1) {
    ElMessage.warning("单笔充值不能少于 1 元");
    return;
  }
  rechargeLoading.value = true;
  try {
    const result = await rechargeWallet(Number(rechargeAmount.value));
    if (result.mock) {
      ElMessage.success(`充值成功，当前余额 ￥${money(result.balance)}`);
      rechargeVisible.value = false;
      await Promise.all([loadWallet(), handleSearch()]);
      return;
    }
    ElMessage.success("正在跳转支付宝沙箱收银台…");
    window.location.href = result.payUrl;
  } finally {
    rechargeLoading.value = false;
  }
}

async function openWithdraw() {
  if (Number(wallet.value.balance) <= 0) {
    ElMessage.warning("当前没有可提现余额");
    return;
  }
  withdrawAmount.value = Math.min(10, Number(wallet.value.balance));
  withdrawVisible.value = true;
}

async function submitWithdraw() {
  const amount = Number(withdrawAmount.value);
  if (!amount || amount < 1) {
    ElMessage.warning("单笔提现不能少于 1 元");
    return;
  }
  try {
    await ElMessageBox.confirm(
      `确认提现 ￥${money(amount)}？演示环境为模拟到账，提交后立即扣减余额。`,
      "确认提现",
      { type: "warning", confirmButtonText: "确认提现" },
    );
  } catch {
    return;
  }
  withdrawLoading.value = true;
  try {
    wallet.value = await withdrawWallet({ amount, account: withdrawAccount.value.trim() });
    ElMessage.success("提现已处理（模拟到账）");
    withdrawVisible.value = false;
    await loadTransactions();
  } finally {
    withdrawLoading.value = false;
  }
}

function isIncome(t) {
  // 1 充值 / 3 退款 / 5 结算收入 都是进账；2 消费 / 4 提现 是出账
  return t === 1 || t === 3 || t === 5;
}

function typeTag(t) {
  return { 1: "success", 2: "warning", 3: "primary", 4: "info", 5: "success" }[t] || "info";
}

onMounted(async () => {
  try {
    await Promise.all([loadWallet(), loadTransactions()]);
  } catch {
    /* 未登录时由路由守卫处理 */
  }
});
</script>

<style scoped>
.wallet-page {
  max-width: 1100px;
  margin: 0 auto;
  padding: 32px 20px 48px;
}

.page-hero {
  margin-bottom: 20px;
}

.page-hero h1 {
  margin: 0 0 6px;
  font-size: 24px;
}

.page-hero p {
  margin: 0;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}

.wallet-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  padding: 28px 32px;
  margin-bottom: 20px;
  border-radius: 14px;
  color: #fff;
  background: linear-gradient(135deg, #1f7a4d, #2f9e6b 55%, #57b98a);
}

.wallet-balance__label {
  font-size: 13px;
  opacity: 0.85;
}

.wallet-balance__value {
  display: block;
  margin: 8px 0 6px;
  font-size: 40px;
  line-height: 1.1;
  letter-spacing: 0.5px;
}

.wallet-balance__meta {
  font-size: 12px;
  opacity: 0.85;
}

.wallet-balance__meta .dot {
  margin: 0 8px;
}

.wallet-actions :deep(.el-button) {
  min-width: 92px;
}

.table-card {
  border-radius: 12px;
}

.toolbar {
  display: flex;
  gap: 12px;
  margin-bottom: 12px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

.amount-in {
  color: var(--el-color-success);
  font-weight: 600;
}

.amount-out {
  color: var(--el-color-danger);
  font-weight: 600;
}

.quick-amounts {
  display: flex;
  gap: 8px;
  margin: 4px 0 14px;
}

.dialog-tip {
  margin: 0;
  color: var(--el-text-color-secondary);
  font-size: 12px;
}

.mb-3 {
  margin-bottom: 14px;
}
</style>
