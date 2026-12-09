<template>
  <div class="assistant-page">
    <aside class="session-pane">
      <el-button type="primary" class="new-btn" :icon="Plus" @click="startNew">新建对话</el-button>
      <div v-loading="loadingSessions" class="session-list">
        <div
          v-for="item in sessions"
          :key="item.id"
          class="session-item"
          :class="{ active: item.id === sessionId }"
          @click="openSession(item.id)"
        >
          <div class="session-title">{{ item.title || "新对话" }}</div>
          <div class="session-meta">{{ formatTime(item.updateTime) }} · {{ item.msgCount || 0 }} 条</div>
        </div>
        <el-empty
          v-if="!loadingSessions && !sessions.length"
          description="还没有对话记录"
          :image-size="56"
        />
      </div>
    </aside>

    <section class="chat-pane">
      <header class="chat-head">
        <div class="chat-head-text">
          <h3>AI 智能客服</h3>
          <p>基于你自己店铺的商品、库存、订单与销量数据回答，查不到其他商家的数据</p>
        </div>
        <el-tag v-if="isFarmer" type="success" effect="plain" size="small">商家专属</el-tag>
      </header>

      <div ref="scrollRef" class="chat-body">
        <div v-if="!messages.length && !streaming" class="chat-empty">
          <div class="empty-title">你好，我是你的经营助手</div>
          <div class="empty-desc">商品价格库存、我的订单、近期销量，都可以直接问我</div>
          <div class="quick-grid">
            <button v-for="q in quickQuestions" :key="q" class="quick-card" @click="askQuick(q)">
              {{ q }}
            </button>
          </div>
        </div>

        <div v-for="(msg, index) in messages" :key="index" class="msg" :class="msg.role">
          <div class="avatar">{{ msg.role === "user" ? userInitial : "AI" }}</div>
          <div class="bubble">
            <div v-if="msg.content" class="text">{{ msg.content }}</div>
            <div v-else-if="msg.pending" class="typing"><span></span><span></span><span></span></div>
            <div v-if="msg.role === 'assistant'" class="msg-meta">
              <span v-if="msg.flagged" class="flagged">内容已合规处理</span>
              <span v-if="msg.stopped" class="stopped">已停止生成</span>
            </div>
          </div>
        </div>
      </div>

      <footer class="chat-input">
        <el-input
          v-model="question"
          type="textarea"
          :rows="2"
          resize="none"
          maxlength="500"
          show-word-limit
          placeholder="问我：这个月卖得怎么样？哪些商品快没货了？"
          @keydown.enter.exact.prevent="send"
        />
        <div class="input-actions">
          <span class="input-tip">Enter 发送，Shift + Enter 换行</span>
          <div class="input-btns">
            <el-button v-if="streaming" :icon="VideoPause" @click="stop">停止生成</el-button>
            <el-button v-else type="primary" :icon="Promotion" :disabled="!question.trim()" @click="send">
              发送
            </el-button>
          </div>
        </div>
      </footer>
    </section>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import { Plus, Promotion, VideoPause } from "@element-plus/icons-vue";
import aiApi from "../api/ai";
import { getAccessToken } from "../api/http";
import { useUserStore } from "../store/user";

const SCENE_CODE = "BIZ_CONSULT";

const router = useRouter();
const store = useUserStore();

const sessions = ref([]);
const sessionId = ref(null);
const messages = ref([]);
const question = ref("");
const streaming = ref(false);
const loadingSessions = ref(false);
const scrollRef = ref(null);
let controller = null;

const isFarmer = computed(() => (store.state.user?.roles || []).includes("FARMER"));
const userInitial = computed(() => {
  const name = store.state.user?.nickname || store.state.user?.username || "我";
  return name.slice(0, 1).toUpperCase();
});

const quickQuestions = [
  "我最近三个月卖得怎么样？",
  "哪些商品快没货了？",
  "我有哪些商品在售？",
  "我最近的订单有哪些？",
];

function formatTime(value) {
  if (!value) return "";
  const text = String(value).replace("T", " ");
  return text.slice(5, 16);
}

function scrollToBottom() {
  nextTick(() => {
    const el = scrollRef.value;
    if (el) el.scrollTop = el.scrollHeight;
  });
}

async function refreshSessions() {
  loadingSessions.value = true;
  try {
    const page = await aiApi.listSessions({ pageNum: 1, pageSize: 20, sceneCode: SCENE_CODE });
    sessions.value = page?.list || [];
  } catch {
    sessions.value = [];
  } finally {
    loadingSessions.value = false;
  }
}

async function openSession(id) {
  if (streaming.value || id === sessionId.value) return;
  sessionId.value = id;
  try {
    const page = await aiApi.listMessages(id, { pageNum: 1, pageSize: 200 });
    messages.value = (page?.list || []).map((item) => ({
      role: item.role,
      content: item.content,
      flagged: item.flagged,
    }));
    scrollToBottom();
  } catch {
    messages.value = [];
  }
}

function startNew() {
  if (streaming.value) stop();
  sessionId.value = null;
  messages.value = [];
  question.value = "";
}

function askQuick(text) {
  question.value = text;
  send();
}

async function send() {
  if (streaming.value) return;
  const text = question.value.trim();
  if (!text) return;

  messages.value.push({ role: "user", content: text });
  const reply = { role: "assistant", content: "", pending: true, flagged: false, stopped: false };
  messages.value.push(reply);
  question.value = "";
  streaming.value = true;
  scrollToBottom();

  controller = new AbortController();
  try {
    await aiApi.chatStream(
      { sessionId: sessionId.value || undefined, sceneCode: SCENE_CODE, question: text },
      {
        onMeta(meta) {
          if (meta?.sessionId) sessionId.value = meta.sessionId;
        },
        onDelta(chunk) {
          reply.content += chunk;
          scrollToBottom();
        },
        onDone(done) {
          if (done?.content) reply.content = done.content;
          reply.flagged = Boolean(done?.flagged);
          reply.pending = false;
        },
        onError(message) {
          reply.pending = false;
          if (!reply.content) reply.content = message || "AI 服务暂时不可用，请稍后再试。";
          ElMessage.error(message || "AI 服务暂时不可用");
        },
      },
      controller.signal
    );
  } catch (error) {
    reply.pending = false;
    if (error?.name === "AbortError") {
      // 用户主动停止：保留已生成内容
      reply.stopped = true;
      if (!reply.content) reply.content = "（已取消本次提问）";
    } else {
      if (!reply.content) reply.content = error?.message || "网络异常，请稍后重试。";
      ElMessage.error(error?.message || "网络异常，请稍后重试");
    }
  } finally {
    reply.pending = false;
    streaming.value = false;
    controller = null;
    scrollToBottom();
    refreshSessions();
  }
}

function stop() {
  if (controller) controller.abort();
}

onMounted(async () => {
  // 未登录直接引导去登录，避免发请求拿 401
  if (!getAccessToken()) {
    ElMessage.warning("请先登录后使用智能客服");
    router.replace({ name: "login", query: { redirect: "/assistant" } });
    return;
  }
  try {
    await store.loadUser();
  } catch {
    // 忽略：令牌失效由 http 拦截器统一处理
  }
  await refreshSessions();
});

onBeforeUnmount(() => {
  if (controller) controller.abort();
});
</script>

<style scoped>
.assistant-page {
  display: flex;
  gap: 18px;
  width: min(1180px, calc(100% - 48px));
  margin: 24px auto 40px;
  height: calc(100vh - 210px);
  min-height: 560px;
}

.session-pane {
  display: flex;
  flex-direction: column;
  width: 260px;
  flex-shrink: 0;
  padding: 14px;
  background: #fff;
  border: 1px solid var(--portal-border);
  border-radius: 14px;
}

.new-btn {
  width: 100%;
  margin-bottom: 12px;
}

.session-list {
  flex: 1;
  overflow-y: auto;
  min-height: 120px;
}

.session-item {
  padding: 10px 12px;
  margin-bottom: 8px;
  border-radius: 10px;
  cursor: pointer;
  transition: background 0.15s;
}

.session-item:hover {
  background: #f3f8f5;
}

.session-item.active {
  background: var(--el-color-primary-light-9);
  box-shadow: inset 3px 0 0 var(--el-color-primary);
}

.session-title {
  font-size: 14px;
  color: var(--portal-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.session-meta {
  margin-top: 4px;
  font-size: 12px;
  color: var(--portal-muted);
}

.chat-pane {
  display: flex;
  flex: 1;
  min-width: 0;
  flex-direction: column;
  background: #fff;
  border: 1px solid var(--portal-border);
  border-radius: 14px;
  overflow: hidden;
}

.chat-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 14px 20px;
  border-bottom: 1px solid var(--portal-border);
}

.chat-head-text h3 {
  margin: 0;
  font-size: 16px;
}

.chat-head-text p {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--portal-muted);
}

.chat-body {
  flex: 1;
  padding: 18px 20px;
  overflow-y: auto;
  background: #fbfdfc;
}

.chat-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 100%;
  text-align: center;
}

.empty-title {
  font-size: 17px;
  font-weight: 600;
}

.empty-desc {
  margin-top: 8px;
  font-size: 13px;
  color: var(--portal-muted);
}

.quick-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
  margin-top: 22px;
  width: min(560px, 100%);
}

.quick-card {
  padding: 12px 14px;
  font-size: 13px;
  text-align: left;
  color: var(--portal-text);
  background: #fff;
  border: 1px solid var(--portal-border);
  border-radius: 10px;
  cursor: pointer;
  transition: all 0.15s;
}

.quick-card:hover {
  border-color: var(--el-color-primary);
  color: var(--el-color-primary);
  background: var(--el-color-primary-light-9);
}

.msg {
  display: flex;
  gap: 10px;
  margin-bottom: 16px;
}

.msg.user {
  flex-direction: row-reverse;
}

.avatar {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  flex-shrink: 0;
  font-size: 13px;
  font-weight: 600;
  color: #fff;
  background: var(--el-color-primary);
  border-radius: 50%;
}

.msg.assistant .avatar {
  background: #4a5d52;
}

.bubble {
  max-width: 78%;
  padding: 10px 14px;
  font-size: 14px;
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
  background: #fff;
  border: 1px solid var(--portal-border);
  border-radius: 12px;
}

.msg.user .bubble {
  color: #fff;
  background: var(--el-color-primary);
  border-color: var(--el-color-primary);
}

.msg-meta {
  margin-top: 6px;
  font-size: 12px;
  color: var(--portal-muted);
}

.msg-meta .flagged,
.msg-meta .stopped {
  margin-right: 8px;
}

.typing {
  display: flex;
  gap: 4px;
  padding: 4px 0;
}

.typing span {
  width: 6px;
  height: 6px;
  background: #b6c6bd;
  border-radius: 50%;
  animation: blink 1.2s infinite ease-in-out;
}

.typing span:nth-child(2) {
  animation-delay: 0.2s;
}

.typing span:nth-child(3) {
  animation-delay: 0.4s;
}

@keyframes blink {
  0%,
  80%,
  100% {
    opacity: 0.3;
  }
  40% {
    opacity: 1;
  }
}

.chat-input {
  padding: 12px 20px 14px;
  background: #fff;
  border-top: 1px solid var(--portal-border);
}

.input-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 8px;
}

.input-tip {
  font-size: 12px;
  color: var(--portal-muted);
}

@media (max-width: 900px) {
  .assistant-page {
    flex-direction: column;
    width: 100%;
    height: auto;
    margin: 12px 0 24px;
    padding: 0 12px;
  }

  .session-pane {
    width: 100%;
    max-height: 200px;
  }

  .chat-pane {
    height: 62vh;
    min-height: 420px;
  }
}
</style>
