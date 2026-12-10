<template>
  <div class="home">
    <!-- 01 首屏：一句主张 + 今日账本 -->
    <section class="hero" aria-labelledby="hero-title">
      <div class="wrap hero-grid">
        <div class="hero-main">
          <p class="kicker" data-reveal>钟山镇 · 扶贫助农 · 产地直发</p>
          <h1 id="hero-title" data-reveal>山货出山，<br />好日子进村。</h1>
          <p class="hero-lede" data-reveal>
            钟山镇的茶叶、米粉、茶油和蜂蜜，由 {{ stats.farmerCount || "本地" }} 位农户自己种、自己做、自己发货。
            你下的每一单，都能查到它出自哪片山坡。
          </p>
          <div class="hero-actions" data-reveal>
            <router-link class="action action-solid" to="/products">
              逛农产品商城
              <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M5 12h13M13 6l6 6-6 6" /></svg>
            </router-link>
            <router-link class="action action-text" to="/projects">
              看农家乐 <span aria-hidden="true">→</span>
            </router-link>
          </div>
        </div>

        <aside class="ledger" aria-label="今日数据">
          <p class="ledger-title">今日货架</p>
          <dl>
            <div class="ledger-row">
              <dt>在售山货</dt>
              <dd><b>{{ stats.goodsCount }}</b><i>件</i></dd>
            </div>
            <div class="ledger-row">
              <dt>最低到手价</dt>
              <dd><b>{{ stats.minPrice }}</b><i>元</i></dd>
            </div>
            <div class="ledger-row">
              <dt>累计售出</dt>
              <dd><b>{{ stats.soldTotal }}</b><i>件</i></dd>
            </div>
            <div class="ledger-row">
              <dt>可预约农家乐</dt>
              <dd><b>{{ stats.projectCount }}</b><i>处</i></dd>
            </div>
          </dl>
          <p class="ledger-note">
            数据来自平台实时内容，每次进站自动取数<span class="dot" aria-hidden="true"></span>
          </p>
        </aside>
      </div>

      <nav class="wrap hero-nav" aria-label="快捷入口">
        <router-link to="/products">农产品商城</router-link>
        <router-link to="/projects">农家乐项目</router-link>
        <router-link to="/policies">扶贫政策</router-link>
        <router-link to="/news">乡镇资讯</router-link>
        <router-link :to="isFarmer ? '/merchant/workbench' : '/join'">
          {{ isFarmer ? "商家工作台" : "农户入驻" }}
        </router-link>
      </nav>
    </section>

    <!-- 02 山货 -->
    <section id="goods" class="section" aria-labelledby="goods-title">
      <div class="wrap">
        <header class="section-head" data-reveal>
          <p class="index">02</p>
          <h2 id="goods-title">当季山货</h2>
          <router-link class="more" to="/products">全部商品 <span aria-hidden="true">→</span></router-link>
        </header>

        <div v-if="loading" class="skeleton" aria-hidden="true">
          <div class="sk-line sk-lg"></div>
          <div class="sk-line"></div>
          <div class="sk-line sk-sm"></div>
        </div>

        <p v-else-if="!home.hotProducts.length" class="empty-line">商城暂时没有上架商品，农户正在备货。</p>

        <div v-else class="goods-layout">
          <article
            v-if="featuredGoods"
            class="goods-feature"
            data-reveal
            @click="router.push(`/products/${featuredGoods.id}`)"
          >
            <p class="goods-tag">
              <span v-if="featuredGoods.isPoverty === 1">扶贫产品</span>
              <span>销量第一</span>
            </p>
            <h3>{{ featuredGoods.name }}</h3>
            <p class="goods-origin">{{ featuredGoods.origin || featuredGoods.shopName || "钟山镇" }}</p>
            <div class="goods-feature-foot">
              <p class="goods-price">
                <span class="cur">￥</span>{{ money(featuredGoods.price) }}
                <em>/ {{ featuredGoods.unit || "件" }}</em>
              </p>
              <p class="goods-note">
                已售 {{ featuredGoods.saleCount || 0 }} 件 · 库存 {{ featuredGoods.stock ?? "—" }}
              </p>
              <span class="feature-cta">看这件山货 <span aria-hidden="true">→</span></span>
            </div>
          </article>

          <ul class="goods-list">
            <li
              v-for="item in restGoods"
              :key="item.id"
              data-reveal
              @click="router.push(`/products/${item.id}`)"
            >
              <div class="row-main">
                <h3>{{ item.name }}</h3>
                <p>{{ item.origin || item.shopName || "钟山镇" }} · 已售 {{ item.saleCount || 0 }}</p>
              </div>
              <p class="row-price">￥{{ money(item.price) }}<em>/{{ item.unit || "件" }}</em></p>
            </li>
          </ul>
        </div>
      </div>
    </section>

    <!-- 03 农家乐 -->
    <section id="stays" class="section section-tint" aria-labelledby="stays-title">
      <div class="wrap">
        <header class="section-head" data-reveal>
          <p class="index">03</p>
          <h2 id="stays-title">住进村里</h2>
          <router-link class="more" to="/projects">全部项目 <span aria-hidden="true">→</span></router-link>
        </header>

        <div v-if="loading" class="skeleton" aria-hidden="true">
          <div class="sk-line sk-lg"></div>
          <div class="sk-line sk-sm"></div>
        </div>

        <p v-else-if="!home.projects.length" class="empty-line">暂无上架的农家乐项目。</p>

        <div v-else class="stays-layout">
          <article
            v-if="mainProject"
            class="stay-feature"
            data-reveal
            @click="router.push(`/projects/${mainProject.id}`)"
          >
            <p class="stay-type">{{ mainProject.projectType || "乡村体验" }}</p>
            <h3>{{ mainProject.title }}</h3>
            <p class="stay-address">{{ mainProject.address || "钟山镇" }}</p>
            <dl class="stay-facts">
              <div><dt>价格</dt><dd>{{ mainProject.priceDesc || "到店咨询" }}</dd></div>
              <div><dt>可接待</dt><dd>{{ mainProject.capacity || "—" }} 人</dd></div>
              <div><dt>经营</dt><dd>{{ mainProject.shopName || mainProject.farmerName || "本地农户" }}</dd></div>
            </dl>
            <span class="feature-cta">看这处院子 <span aria-hidden="true">→</span></span>
          </article>

          <ul class="stays-list">
            <li
              v-for="item in restProjects"
              :key="item.id"
              data-reveal
              @click="router.push(`/projects/${item.id}`)"
            >
              <h3>{{ item.title }}</h3>
              <p>{{ item.address || "钟山镇" }} · 可接待 {{ item.capacity || "—" }} 人</p>
              <p class="row-price">{{ item.priceDesc || "到店咨询" }}</p>
            </li>
          </ul>
        </div>
      </div>
    </section>

    <!-- 04 政策：一个排版时刻 -->
    <section id="policy" class="section" aria-labelledby="policy-title">
      <div class="wrap">
        <header class="section-head" data-reveal>
          <p class="index">04</p>
          <h2 id="policy-title">扶贫政策</h2>
          <router-link class="more" to="/policies">全部政策 <span aria-hidden="true">→</span></router-link>
        </header>

        <div v-if="loading" class="skeleton" aria-hidden="true">
          <div class="sk-line sk-lg"></div>
          <div class="sk-line sk-sm"></div>
        </div>

        <p v-else-if="!home.policies.length" class="empty-line">暂无已发布政策。</p>

        <div v-else class="policy-layout">
          <blockquote class="policy-quote" data-reveal @click="openPolicy(featuredPolicy.id)">
            <p class="quote-mark" aria-hidden="true">“</p>
            <h3>{{ featuredPolicy.title }}</h3>
            <p class="quote-summary">{{ featuredPolicy.summary || "政策正文已通过审核，可在政策专栏查看。" }}</p>
            <footer>
              <span>{{ featuredPolicy.issueDept || "钟山镇人民政府" }}</span>
              <span v-if="featuredPolicy.policyNo">文号 {{ featuredPolicy.policyNo }}</span>
              <span>{{ formatDate(featuredPolicy.publishTime) }}</span>
            </footer>
            <span class="feature-cta">读全文 <span aria-hidden="true">→</span></span>
          </blockquote>

          <ol class="policy-list">
            <li
              v-for="(item, index) in restPolicies"
              :key="item.id"
              data-reveal
              @click="openPolicy(item.id)"
            >
              <span class="no">{{ String(index + 2).padStart(2, "0") }}</span>
              <div>
                <h3>{{ item.title }}</h3>
                <p>{{ item.issueDept || "钟山镇人民政府" }} · {{ formatDate(item.publishTime) }}</p>
              </div>
            </li>
          </ol>
        </div>
      </div>
    </section>

    <!-- 05 资讯 -->
    <section id="news" class="section section-tint" aria-labelledby="news-title">
      <div class="wrap">
        <header class="section-head" data-reveal>
          <p class="index">05</p>
          <h2 id="news-title">乡镇资讯</h2>
          <router-link class="more" to="/news">全部资讯 <span aria-hidden="true">→</span></router-link>
        </header>

        <div v-if="loading" class="skeleton" aria-hidden="true">
          <div class="sk-line"></div>
          <div class="sk-line sk-sm"></div>
        </div>

        <p v-else-if="!home.news.length" class="empty-line">暂无已发布资讯。</p>

        <ul v-else class="news-list">
          <li v-for="item in home.news" :key="item.id" data-reveal @click="openNews(item.id)">
            <time :datetime="String(item.publishTime || '').slice(0, 10)">
              {{ formatDay(item.publishTime) }}
            </time>
            <div class="news-body">
              <h3>{{ item.title }}</h3>
              <p>{{ item.summary || "钟山镇乡镇资讯。" }}</p>
            </div>
            <span class="news-meta">
              {{ item.location || item.newsTypeName }}
              <span aria-hidden="true">→</span>
            </span>
          </li>
        </ul>
      </div>
    </section>

    <!-- 06 入驻 -->
    <section id="join" class="join" aria-labelledby="join-title">
      <div class="wrap join-grid">
        <div class="join-copy" data-reveal>
          <p class="index index-light">06</p>
          <h2 id="join-title">
            {{ isFarmer ? "今天的生意，一眼看清" : "把自家山货，摆上货架" }}
          </h2>
          <p>
            {{
              isFarmer
                ? "库存、待发货订单、今日成交和售后待办都在商家工作台，登录直接看数。"
                : "提交贫困户资料完成入驻审核，即可上架农产品、申请农家乐项目，平台协助对接买家。"
            }}
          </p>
          <router-link class="action action-light" :to="isFarmer ? '/merchant/workbench' : '/join'">
            {{ isFarmer ? "进入商家工作台" : "申请入驻" }}
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M5 12h13M13 6l6 6-6 6" /></svg>
          </router-link>
        </div>

        <ol class="join-steps" data-reveal>
          <li v-for="(step, index) in merchantSteps" :key="step.title">
            <span class="no">{{ String(index + 1).padStart(2, "0") }}</span>
            <div>
              <strong>{{ step.title }}</strong>
              <small>{{ step.desc }}</small>
            </div>
          </li>
        </ol>
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from "vue";
import { useRouter } from "vue-router";
import { getHome } from "../api/home";
import { useUserStore } from "../store/user";
import { money } from "../utils/format";

const router = useRouter();
const store = useUserStore();

const loading = ref(true);
const home = reactive({
  policies: [],
  news: [],
  projects: [],
  hotProducts: [],
});

let observer = null;

const isFarmer = computed(() => (store.state.user?.roles || []).includes("FARMER"));

const featuredPolicy = computed(() => home.policies[0] || {});
const restPolicies = computed(() => home.policies.slice(1));

const featuredGoods = computed(() => home.hotProducts[0] || null);
const restGoods = computed(() => home.hotProducts.slice(1));

const mainProject = computed(() => home.projects[0] || null);
const restProjects = computed(() => home.projects.slice(1));

/** 首页数字全部来自接口真实数据，不写死 */
const stats = computed(() => {
  const prices = home.hotProducts
    .map((item) => Number(item.price))
    .filter((value) => Number.isFinite(value) && value > 0);
  const sold = home.hotProducts.reduce((sum, item) => sum + (Number(item.saleCount) || 0), 0);
  const farmers = new Set(
    [...home.hotProducts, ...home.projects]
      .map((item) => item.shopName || item.farmerName)
      .filter(Boolean),
  );
  return {
    goodsCount: home.hotProducts.length,
    minPrice: prices.length ? money(Math.min(...prices)).replace(/\.00$/, "") : "—",
    soldTotal: sold,
    projectCount: home.projects.length,
    farmerCount: farmers.size,
  };
});

const merchantSteps = [
  { title: "提交资料", desc: "身份证与贫困户证明，线上提交" },
  { title: "平台审核", desc: "管理员核验，开通商家能力" },
  { title: "上架经营", desc: "农产品、农家乐与委托代销" },
];

function formatDate(value) {
  return value ? String(value).slice(0, 10) : "--";
}

function formatDay(value) {
  return value ? String(value).slice(5, 10) : "--";
}

function openPolicy(id) {
  if (id) router.push(`/policies/${id}`);
}

function openNews(id) {
  if (id) router.push(`/news/${id}`);
}

async function loadHome() {
  loading.value = true;
  try {
    const data = await getHome();
    home.policies = data?.policies || [];
    home.news = data?.news || [];
    home.projects = data?.projects || [];
    home.hotProducts = data?.hotProducts || [];
  } finally {
    loading.value = false;
  }
}

/** 进场：元素进入视口后按顺序浮起；用户要求减少动效时整体跳过 */
function setupReveal() {
  const container = document.querySelector(".home");
  if (!container) return;
  if (window.matchMedia?.("(prefers-reduced-motion: reduce)").matches) return;
  const targets = container.querySelectorAll("[data-reveal]");
  if (!targets.length || typeof IntersectionObserver === "undefined") return;
  // 只有 JS 就绪才隐藏元素，脚本失败时内容依然完整可见
  container.classList.add("reveal-ready");
  observer = new IntersectionObserver(
    (entries) => {
      entries.forEach((entry) => {
        if (!entry.isIntersecting) return;
        entry.target.classList.add("is-in");
        observer.unobserve(entry.target);
      });
    },
    { rootMargin: "0px 0px -12% 0px", threshold: 0.08 },
  );
  targets.forEach((el, index) => {
    el.classList.add("reveal");
    el.style.setProperty("--delay", `${Math.min(index % 6, 5) * 70}ms`);
    observer.observe(el);
  });
}

onMounted(async () => {
  await loadHome();
  await nextTick();
  setupReveal();
});

onBeforeUnmount(() => observer?.disconnect());
</script>

<style scoped>
/**
 * 版式说明：
 * 暖纸底 + 墨绿文字 + 陶土红单强调色；思源宋体做标题，思源黑体做正文。
 * 全部区块共用 1240px 的内容边界，左右边缘对齐；表格化的细线代替卡片阴影。
 */
.home {
  --paper: #f7f4ed;
  --paper-2: #efeade;
  --surface: #fffdf8;
  --ink: #1c2620;
  --ink-soft: #545f57;
  --ink-mute: #8a938c;
  --rule: #ded7c7;
  --accent: #9c4a24;
  --accent-soft: #b9663c;
  --serif: "Noto Serif SC", "Songti SC", "SimSun", serif;
  --sans: "Noto Sans SC", "PingFang SC", "Microsoft YaHei", sans-serif;
  --ease: cubic-bezier(0.22, 0.61, 0.36, 1);

  background: var(--paper);
  color: var(--ink);
  font-family: var(--sans);
  -webkit-font-smoothing: antialiased;
}

.wrap {
  width: min(1240px, calc(100% - clamp(32px, 8vw, 96px)));
  margin: 0 auto;
}

/* ---------------------------------------------------------------- 首屏 */

.hero {
  min-height: calc(100dvh - 64px);
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: clamp(48px, 9vh, 96px) 0 0;
  border-bottom: 1px solid var(--rule);
}

.hero-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.55fr) minmax(280px, 0.85fr);
  gap: clamp(32px, 6vw, 88px);
  align-items: start;
  padding-bottom: clamp(40px, 7vh, 72px);
}

.kicker {
  margin: 0 0 clamp(20px, 3vh, 32px);
  font-size: 12px;
  letter-spacing: 0.16em;
  color: var(--ink-mute);
}

.hero h1 {
  margin: 0;
  font-family: var(--serif);
  font-weight: 600;
  font-size: clamp(2.9rem, 6.4vw, 5.4rem);
  line-height: 1.08;
  letter-spacing: -0.02em;
  text-wrap: balance;
}

.hero-lede {
  max-width: 30em;
  margin: clamp(24px, 3.4vh, 36px) 0 0;
  font-size: clamp(1rem, 1.15vw, 1.0625rem);
  line-height: 1.85;
  color: var(--ink-soft);
  text-wrap: pretty;
}

.hero-actions {
  display: flex;
  align-items: center;
  gap: 28px;
  margin-top: clamp(28px, 4vh, 40px);
  flex-wrap: wrap;
}

.action {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  font-size: 15px;
  font-weight: 500;
  text-decoration: none;
  transition:
    background-color 220ms var(--ease),
    color 220ms var(--ease),
    transform 160ms var(--ease),
    box-shadow 220ms var(--ease);
}

.action svg {
  width: 17px;
  height: 17px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.6;
  transition: transform 220ms var(--ease);
}

.action-solid {
  padding: 14px 26px;
  color: var(--surface);
  background: var(--ink);
  border-radius: 2px;
  box-shadow: 0 1px 0 rgba(28, 38, 32, 0.18);
}

.action-solid:hover {
  background: #16201a;
  transform: translateY(-2px);
  box-shadow: 0 8px 18px -10px rgba(28, 38, 32, 0.6);
}

.action-solid:hover svg {
  transform: translateX(3px);
}

.action-solid:active {
  transform: translateY(0);
}

.action-text {
  color: var(--ink);
  border-bottom: 1px solid transparent;
  padding-bottom: 2px;
}

.action-text:hover {
  border-bottom-color: var(--accent);
  color: var(--accent);
}

.action:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: 3px;
}

/* 今日账本 */
.ledger {
  border-top: 1px solid var(--ink);
  padding-top: 18px;
}

.ledger-title {
  margin: 0 0 6px;
  font-size: 12px;
  letter-spacing: 0.14em;
  color: var(--ink-mute);
}

.ledger dl {
  margin: 0;
}

.ledger-row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 16px;
  padding: 13px 0;
  border-bottom: 1px solid var(--rule);
}

.ledger-row dt {
  font-size: 14px;
  color: var(--ink-soft);
}

.ledger-row dd {
  margin: 0;
  font-family: var(--serif);
  font-variant-numeric: tabular-nums;
}

.ledger-row b {
  font-size: 30px;
  font-weight: 600;
  letter-spacing: -0.02em;
}

.ledger-row i {
  margin-left: 4px;
  font-size: 12px;
  font-style: normal;
  color: var(--ink-mute);
}

.ledger-note {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 14px 0 0;
  font-size: 12px;
  color: var(--ink-mute);
}

.dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--accent);
}

/* 快捷入口：一行细线导航，不用图标卡片 */
.hero-nav {
  display: flex;
  flex-wrap: wrap;
  gap: clamp(18px, 3vw, 40px);
  padding: 20px 0 22px;
  border-top: 1px solid var(--rule);
}

.hero-nav a {
  font-size: 13px;
  color: var(--ink-soft);
  text-decoration: none;
  position: relative;
  padding-bottom: 3px;
  transition: color 200ms var(--ease);
}

.hero-nav a::after {
  content: "";
  position: absolute;
  left: 0;
  bottom: 0;
  width: 0;
  height: 1px;
  background: var(--accent);
  transition: width 240ms var(--ease);
}

.hero-nav a:hover {
  color: var(--accent);
}

.hero-nav a:hover::after {
  width: 100%;
}

/* ---------------------------------------------------------------- 区块通用 */

.section {
  padding: clamp(72px, 11vh, 128px) 0;
  border-bottom: 1px solid var(--rule);
}

.section-tint {
  background: var(--paper-2);
}

.section-head {
  display: grid;
  grid-template-columns: auto 1fr auto;
  align-items: baseline;
  gap: 18px;
  padding-bottom: 26px;
  border-bottom: 1px solid var(--ink);
  margin-bottom: clamp(32px, 4.5vh, 52px);
}

.index {
  margin: 0;
  font-family: var(--serif);
  font-size: 13px;
  font-variant-numeric: tabular-nums;
  letter-spacing: 0.12em;
  color: var(--accent);
}

.section-head h2 {
  margin: 0;
  font-family: var(--serif);
  font-weight: 600;
  font-size: clamp(1.7rem, 2.7vw, 2.45rem);
  letter-spacing: -0.015em;
}

.more {
  font-size: 13px;
  color: var(--ink-soft);
  text-decoration: none;
  border-bottom: 1px solid transparent;
  transition:
    color 200ms var(--ease),
    border-color 200ms var(--ease);
}

.more:hover {
  color: var(--accent);
  border-bottom-color: var(--accent);
}

.empty-line {
  margin: 0;
  padding: 28px 0;
  font-size: 14px;
  color: var(--ink-mute);
  border-bottom: 1px solid var(--rule);
}

/* 加载骨架 */
.skeleton {
  padding: 8px 0 20px;
}

.sk-line {
  height: 14px;
  margin-bottom: 14px;
  border-radius: 2px;
  background: linear-gradient(90deg, rgba(0, 0, 0, 0.05), rgba(0, 0, 0, 0.09), rgba(0, 0, 0, 0.05));
  background-size: 200% 100%;
  animation: sk 1.4s linear infinite;
}

.sk-lg {
  height: 34px;
  width: 52%;
}

.sk-sm {
  width: 30%;
}

@keyframes sk {
  to {
    background-position: -200% 0;
  }
}

/* ---------------------------------------------------------------- 02 山货 */

.goods-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1.25fr);
  gap: clamp(32px, 5vw, 72px);
  align-items: start;
}

.goods-feature {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: clamp(24px, 3vw, 34px);
  background: var(--surface);
  border-top: 2px solid var(--ink);
  cursor: pointer;
  transition:
    transform 260ms var(--ease),
    box-shadow 260ms var(--ease);
}

.goods-feature:hover {
  transform: translateY(-3px);
  box-shadow: 0 24px 40px -32px rgba(28, 38, 32, 0.55);
}

.goods-tag {
  display: flex;
  gap: 10px;
  margin: 0 0 clamp(18px, 3vh, 28px);
  font-size: 12px;
  letter-spacing: 0.08em;
  color: var(--accent);
}

.goods-tag span + span::before {
  content: "·";
  margin-right: 10px;
  color: var(--ink-mute);
}

.goods-feature h3 {
  margin: 0;
  font-family: var(--serif);
  font-weight: 600;
  font-size: clamp(1.5rem, 2.3vw, 2rem);
  line-height: 1.3;
  letter-spacing: -0.01em;
  text-wrap: balance;
}

.goods-origin {
  margin: 10px 0 0;
  font-size: 13px;
  color: var(--ink-mute);
}

.goods-feature-foot {
  margin-top: auto;
  padding-top: clamp(24px, 4vh, 40px);
}

.goods-price {
  margin: 0;  font-family: var(--serif);
  font-weight: 600;
  font-size: clamp(2.2rem, 3.4vw, 2.9rem);
  font-variant-numeric: tabular-nums;
  letter-spacing: -0.03em;
}

.goods-price .cur {
  font-size: 0.42em;
  margin-right: 4px;
  vertical-align: 0.75em;
}

.goods-price em {
  font-size: 0.36em;
  font-style: normal;
  font-weight: 400;
  color: var(--ink-mute);
  margin-left: 2px;
}

.goods-note {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--ink-soft);
}

.feature-cta {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  margin-top: clamp(22px, 3vh, 32px);
  font-size: 13px;
  color: var(--ink);
  border-bottom: 1px solid var(--rule);
  padding-bottom: 3px;
  transition:
    color 200ms var(--ease),
    border-color 200ms var(--ease);
}

.goods-feature:hover .feature-cta,
.stay-feature:hover .feature-cta,
.policy-quote:hover .feature-cta {
  color: var(--accent);
  border-bottom-color: var(--accent);
}

.goods-list {
  margin: 0;
  padding: 0;
  list-style: none;
  border-top: 1px solid var(--rule);
}

.goods-list li {
  display: grid;
  grid-template-columns: 1fr auto;
  align-items: baseline;
  gap: 20px;
  padding: 20px 2px;
  border-bottom: 1px solid var(--rule);
  cursor: pointer;
  transition:
    transform 220ms var(--ease),
    padding-left 220ms var(--ease);
}

.goods-list li:hover {
  transform: translateX(2px);
  padding-left: 8px;
}

.goods-list h3 {
  margin: 0;
  font-family: var(--serif);
  font-weight: 500;
  font-size: 17px;
  letter-spacing: -0.005em;
}

.goods-list p {
  margin: 6px 0 0;
  font-size: 13px;
  letter-spacing: 0.005em;
  color: var(--ink-mute);
}

.row-price {
  margin: 0;
  font-family: var(--serif);
  font-size: 18px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.row-price em {
  font-size: 11px;
  font-style: normal;
  font-weight: 400;
  color: var(--ink-mute);
  margin-left: 2px;
}

/* ---------------------------------------------------------------- 03 农家乐 */

.stays-layout {
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(0, 1fr);
  gap: clamp(32px, 5vw, 72px);
}

.stay-feature {
  padding-bottom: clamp(20px, 3vh, 28px);
  border-bottom: 1px solid var(--rule);
  cursor: pointer;
}

.stay-type {
  margin: 0 0 16px;
  font-size: 12px;
  letter-spacing: 0.12em;
  color: var(--accent);
}

.stay-feature h3 {
  margin: 0;
  font-family: var(--serif);
  font-weight: 600;
  font-size: clamp(1.8rem, 3.2vw, 2.7rem);
  line-height: 1.2;
  letter-spacing: -0.02em;
  text-wrap: balance;
}

.stay-address {
  margin: 14px 0 0;
  font-size: 13px;
  color: var(--ink-mute);
}

.stay-facts {
  display: flex;
  flex-wrap: wrap;
  gap: clamp(24px, 4vw, 48px);
  margin: clamp(24px, 3.4vh, 34px) 0 0;
}

.stay-facts dt {
  font-size: 12px;
  color: var(--ink-mute);
  margin-bottom: 6px;
}

.stay-facts dd {
  margin: 0;
  font-family: var(--serif);
  font-size: 18px;
  font-weight: 500;
}

.stays-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.stays-list li {
  padding: 20px 0;
  border-bottom: 1px solid var(--rule);
  cursor: pointer;
  transition: transform 220ms var(--ease);
}

.stays-list li:first-child {
  padding-top: 0;
}

.stays-list li:hover {
  transform: translateX(2px);
}

.stays-list h3 {
  margin: 0;
  font-family: var(--serif);
  font-weight: 500;
  font-size: 17px;
}

.stays-list p {
  margin: 6px 0 0;
  font-size: 13px;
  letter-spacing: 0.005em;
  color: var(--ink-mute);
}

.stays-list .row-price {
  margin-top: 8px;
  font-size: 16px;
  color: var(--ink);
}

/* ---------------------------------------------------------------- 04 政策 */

.policy-layout {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(0, 1fr);
  gap: clamp(36px, 5vw, 72px);
}

.policy-quote {
  margin: 0;
  cursor: pointer;
}

.quote-mark {
  margin: 0 0 -0.35em;
  font-family: var(--serif);
  font-size: clamp(3rem, 5vw, 4.4rem);
  line-height: 1;
  color: var(--rule);
}

.policy-quote h3 {
  margin: 0;
  font-family: var(--serif);
  font-weight: 600;
  font-size: clamp(1.6rem, 2.6vw, 2.3rem);
  line-height: 1.38;
  letter-spacing: -0.015em;
  text-wrap: balance;
  transition: color 220ms var(--ease);
}

.policy-quote:hover h3 {
  color: var(--accent);
}

.quote-summary {
  max-width: 34em;
  margin: 18px 0 0;
  font-size: 14.5px;
  line-height: 1.9;
  color: var(--ink-soft);
  text-wrap: pretty;
}

.policy-quote footer {
  display: flex;
  flex-wrap: wrap;
  gap: 18px;
  margin-top: 22px;
  font-size: 12px;
  color: var(--ink-mute);
}

.policy-list {
  margin: 0;
  padding: 0;
  list-style: none;
  border-top: 1px solid var(--rule);
}

.policy-list li {
  display: grid;
  grid-template-columns: auto 1fr;
  gap: 16px;
  padding: 18px 0;
  border-bottom: 1px solid var(--rule);
  cursor: pointer;
  transition: transform 220ms var(--ease);
}

.policy-list li:hover {
  transform: translateX(2px);
}

.policy-list .no {
  font-family: var(--serif);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  color: var(--accent);
  padding-top: 4px;
}

.policy-list h3 {
  margin: 0;
  font-family: var(--serif);
  font-weight: 500;
  font-size: 16px;
  line-height: 1.55;
}

.policy-list p {
  margin: 6px 0 0;
  font-size: 12px;
  color: var(--ink-mute);
}

/* ---------------------------------------------------------------- 05 资讯 */

.news-list {
  margin: 0;
  padding: 0;
  list-style: none;
  border-top: 1px solid var(--ink);
}

.news-list li {
  display: grid;
  grid-template-columns: 84px minmax(0, 1fr) auto;
  gap: clamp(16px, 3vw, 36px);
  align-items: baseline;
  padding: 22px 2px;
  border-bottom: 1px solid var(--rule);
  cursor: pointer;
  transition:
    transform 220ms var(--ease),
    padding-left 220ms var(--ease);
}

.news-list li:hover {
  transform: translateX(2px);
  padding-left: 8px;
}

.news-list time {
  font-family: var(--serif);
  font-size: 13px;
  font-variant-numeric: tabular-nums;
  color: var(--ink-mute);
}

.news-body h3 {
  margin: 0;
  font-family: var(--serif);
  font-weight: 500;
  font-size: 17.5px;
  line-height: 1.45;
}

.news-body p {
  max-width: 46em;
  margin: 7px 0 0;
  font-size: 13px;
  line-height: 1.75;
  color: var(--ink-mute);
  overflow: hidden;
  display: -webkit-box;
  -webkit-line-clamp: 1;
  -webkit-box-orient: vertical;
}

.news-meta {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  color: var(--ink-mute);
  white-space: nowrap;
}

/* ---------------------------------------------------------------- 06 入驻 */

.join {
  background: #16201a;
  color: #f2efe6;
  padding: clamp(72px, 11vh, 120px) 0;
}

.join-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.1fr) minmax(0, 0.9fr);
  gap: clamp(36px, 6vw, 96px);
  align-items: start;
}

.index-light {
  color: #c98a5f;
}

.join h2 {
  margin: 14px 0 0;
  font-family: var(--serif);
  font-weight: 600;
  font-size: clamp(1.9rem, 3.4vw, 2.9rem);
  line-height: 1.24;
  letter-spacing: -0.02em;
  text-wrap: balance;
}

.join-copy p {
  max-width: 32em;
  margin: 20px 0 0;
  font-size: 14.5px;
  line-height: 1.9;
  color: #b9bdb2;
}

.action-light {
  margin-top: 32px;
  padding: 14px 26px;
  color: #16201a;
  background: #f2efe6;
  border-radius: 2px;
}

.action-light:hover {
  background: #fff;
  transform: translateY(-2px);
}

.action-light:hover svg {
  transform: translateX(3px);
}

.action-light:focus-visible {
  outline-color: #f2efe6;
}

.join-steps {
  margin: 0;
  padding: 0;
  list-style: none;
  border-top: 1px solid rgba(242, 239, 230, 0.24);
}

.join-steps li {
  display: grid;
  grid-template-columns: auto 1fr;
  gap: 18px;
  padding: 22px 0;
  border-bottom: 1px solid rgba(242, 239, 230, 0.16);
}

.join-steps .no {
  font-family: var(--serif);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  color: #c98a5f;
  padding-top: 3px;
}

.join-steps strong {
  display: block;
  font-family: var(--serif);
  font-weight: 500;
  font-size: 17px;
}

.join-steps small {
  display: block;
  margin-top: 6px;
  font-size: 12.5px;
  color: #a7ada2;
}

/* ---------------------------------------------------------------- 进场动效 */

.home.reveal-ready .reveal {
  opacity: 0;
  transform: translateY(14px);
  transition:
    opacity 620ms var(--ease) var(--delay, 0ms),
    transform 620ms var(--ease) var(--delay, 0ms);
}

.home.reveal-ready .reveal.is-in {
  opacity: 1;
  transform: none;
}

/* ---------------------------------------------------------------- 响应式 */

@media (max-width: 1024px) {
  .hero-grid {
    grid-template-columns: 1fr;
    align-items: start;
  }

  .ledger {
    max-width: 520px;
  }

  .goods-layout,
  .stays-layout,
  .policy-layout,
  .join-grid {
    grid-template-columns: 1fr;
  }

  .section-head {
    grid-template-columns: auto 1fr;
  }

  .section-head .more {
    grid-column: 2;
    justify-self: start;
    margin-top: 6px;
  }
}

@media (max-width: 720px) {
  .hero {
    min-height: auto;
    padding-top: 40px;
  }

  .hero h1 {
    font-size: clamp(2.4rem, 10vw, 3.2rem);
  }

  .hero-nav {
    gap: 14px 22px;
  }

  .news-list li {
    grid-template-columns: 1fr;
    gap: 8px;
  }

  .news-list time {
    order: -1;
  }

  .goods-list li {
    grid-template-columns: 1fr;
    gap: 6px;
  }

  .row-price {
    justify-self: start;
  }
}

@media (prefers-reduced-motion: reduce) {
  .home.reveal-ready .reveal {
    opacity: 1;
    transform: none;
    transition: none;
  }

  .action,
  .goods-feature,
  .goods-list li,
  .stays-list li,
  .policy-list li,
  .news-list li {
    transition: none;
  }
}
</style>
