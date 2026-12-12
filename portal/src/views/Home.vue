<template>
  <div class="home">
    <!-- 01 首屏：一句主张 + 一块山地 + 今日账本 -->
    <section class="hero" aria-labelledby="hero-title">
      <div class="wrap hero-copy">
        <p class="kicker">钟山镇 · 扶贫助农 · 产地直发</p>
        <h1 id="hero-title">山货出山，<br />好日子进村。</h1>
        <p class="lede">
          钟山镇的茶叶、米粉、茶油和蜂蜜，由 {{ stats.farmerCount || "本地" }} 位农户自己种、自己做、自己发货。
          你下的每一单，都能查到它出自哪片山坡。
        </p>
        <div class="actions">
          <router-link class="action action-solid" to="/products">
            逛农产品商城
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M5 12h13M13 6l6 6-6 6" /></svg>
          </router-link>
          <router-link class="action action-quiet" to="/projects">
            看农家乐 <span aria-hidden="true">→</span>
          </router-link>
        </div>
      </div>

      <figure class="wrap hero-figure">
        <img
          src="/img/home/hero-ridge.jpg"
          alt="钟山镇清晨的梯田、水田与山脚下的农舍"
          width="1280"
          height="762"
          fetchpriority="high"
        />
      </figure>

      <div class="wrap hero-ledger">
        <p class="ledger-title">今日货架</p>
        <dl class="ledger-grid">
          <div class="stat">
            <dt>在售山货</dt>
            <dd><b>{{ stats.goodsCount }}</b><i>件</i></dd>
          </div>
          <div class="stat">
            <dt>最低到手价</dt>
            <dd><b>{{ stats.minPrice }}</b><i>元</i></dd>
          </div>
          <div class="stat">
            <dt>累计售出</dt>
            <dd><b>{{ stats.soldTotal }}</b><i>件</i></dd>
          </div>
          <div class="stat">
            <dt>可预约农家乐</dt>
            <dd><b>{{ stats.projectCount }}</b><i>处</i></dd>
          </div>
        </dl>
        <p class="ledger-note">
          数据来自平台实时内容，每次进站自动取数<span class="dot" aria-hidden="true"></span>
        </p>
      </div>
    </section>

    <!-- 02 山货 -->
    <section id="goods" class="section" aria-labelledby="goods-title">
      <div class="wrap">
        <header class="section-head">
          <h2 id="goods-title"><span class="index">02</span>当季山货</h2>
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
            @click="router.push(`/products/${featuredGoods.id}`)"
          >
            <figure v-if="showGoodsPhoto" class="goods-photo">
              <img
                src="/img/home/goods-eggs.jpg"
                alt="竹篮里装满刚收的土鸡蛋，背景是清晨的菜园"
                width="900"
                height="812"
                loading="lazy"
              />
            </figure>
            <div class="goods-body">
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
            </div>
          </article>

          <ul class="goods-list">
            <li
              v-for="item in restGoods"
              :key="item.id"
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
        <header class="section-head">
          <h2 id="stays-title"><span class="index">03</span>住进村里</h2>
          <router-link class="more" to="/projects">全部项目 <span aria-hidden="true">→</span></router-link>
        </header>

        <div v-if="loading" class="skeleton" aria-hidden="true">
          <div class="sk-line sk-lg"></div>
          <div class="sk-line sk-sm"></div>
        </div>

        <p v-else-if="!home.projects.length" class="empty-line">暂无上架的农家乐项目。</p>

        <div v-else class="stays-layout">
          <div class="stay-text">
            <article
              v-if="mainProject"
              class="stay-feature"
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
                @click="router.push(`/projects/${item.id}`)"
              >
                <h3>{{ item.title }}</h3>
                <p>{{ item.address || "钟山镇" }} · 可接待 {{ item.capacity || "—" }} 人</p>
                <p class="row-price">{{ item.priceDesc || "到店咨询" }}</p>
              </li>
            </ul>
          </div>

          <figure class="stay-photo">
            <img
              src="/img/home/stay-yard.jpg"
              alt="山脚下白墙灰瓦的农家院落，檐下挂着玉米与辣椒"
              width="1280"
              height="762"
              loading="lazy"
            />
          </figure>
        </div>
      </div>
    </section>

    <!-- 04 政策 -->
    <section id="policy" class="section" aria-labelledby="policy-title">
      <div class="wrap">
        <header class="section-head">
          <h2 id="policy-title"><span class="index">04</span>扶贫政策</h2>
          <router-link class="more" to="/policies">全部政策 <span aria-hidden="true">→</span></router-link>
        </header>

        <div v-if="loading" class="skeleton" aria-hidden="true">
          <div class="sk-line sk-lg"></div>
          <div class="sk-line sk-sm"></div>
        </div>

        <p v-else-if="!home.policies.length" class="empty-line">暂无已发布政策。</p>

        <div v-else class="policy-layout">
          <div class="policy-main">
            <blockquote class="policy-quote" @click="openPolicy(featuredPolicy.id)">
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

          <figure class="policy-photo">
            <img
              src="/img/home/village.jpg"
              alt="从山坡俯瞰的钟山镇村舍、稻田与竹林"
              width="1280"
              height="762"
              loading="lazy"
            />
          </figure>
        </div>
      </div>
    </section>

    <!-- 05 资讯 -->
    <section id="news" class="section section-tint" aria-labelledby="news-title">
      <div class="wrap">
        <header class="section-head">
          <h2 id="news-title"><span class="index">05</span>乡镇资讯</h2>
          <router-link class="more" to="/news">全部资讯 <span aria-hidden="true">→</span></router-link>
        </header>

        <div v-if="loading" class="skeleton" aria-hidden="true">
          <div class="sk-line"></div>
          <div class="sk-line sk-sm"></div>
        </div>

        <p v-else-if="!home.news.length" class="empty-line">暂无已发布资讯。</p>

        <ul v-else class="news-list">
          <li v-for="item in home.news" :key="item.id" @click="openNews(item.id)">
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
        <div class="join-copy">
          <h2 id="join-title">
            <span class="index index-light">06</span>{{ isFarmer ? "今天的生意，一眼看清" : "把自家山货，摆上货架" }}
          </h2>
          <p>
            {{
              isFarmer
                ? "库存、待发货订单、今日成交和售后待办都在商家工作台，登录直接看数。"
                : "提交贫困户资料完成入驻审核，即可上架农产品、申请农家乐项目，平台协助对接买家。"
            }}
          </p>
          <ol class="join-steps">
            <li v-for="(step, index) in merchantSteps" :key="step.title">
              <span class="no">{{ String(index + 1).padStart(2, "0") }}</span>
              <div>
                <strong>{{ step.title }}</strong>
                <small>{{ step.desc }}</small>
              </div>
            </li>
          </ol>
          <router-link class="action action-light" :to="isFarmer ? '/merchant/workbench' : '/join'">
            {{ isFarmer ? "进入商家工作台" : "申请入驻" }}
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M5 12h13M13 6l6 6-6 6" /></svg>
          </router-link>
        </div>

        <figure class="join-photo">
          <img
            src="/img/home/farmer-field.jpg"
            alt="清晨菜地里弯腰采收青菜的本地农户，田埂上放着竹编菜篮"
            width="900"
            height="812"
            loading="lazy"
          />
        </figure>
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from "vue";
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

const isFarmer = computed(() => (store.state.user?.roles || []).includes("FARMER"));

const featuredPolicy = computed(() => home.policies[0] || {});
const restPolicies = computed(() => home.policies.slice(1));

const featuredGoods = computed(() => home.hotProducts[0] || null);
const restGoods = computed(() => home.hotProducts.slice(1));

/** 主推位配图是土鸡蛋实拍，只在主推确实是禽蛋类时才用，避免图文对不上 */
const showGoodsPhoto = computed(() => /蛋|禽|肉/.test(featuredGoods.value?.categoryName || ""));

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

onMounted(loadHome);
</script>

<style scoped>
/**
 * 版式说明：
 * 暖米底 + 墨绿文字 + 山地绿主色，思源宋体做标题、思源黑体做正文。
 * 内容统一收在 1240px 边界内，区块之间用细线分隔，不用卡片阴影。
 * 图片只做「实景证据」，不配说明文字；文字在图片加载失败时依然完整可读。
 */
.home {
  --paper: #f6f5ec;
  --paper-2: #e8efe0;
  --surface: #fbfbf4;
  --ink: #15251b;
  --ink-soft: #3d5145;
  --ink-mute: #5c6a5f;
  --rule: #d9ddcd;
  --leaf: #2f6b46;
  --leaf-deep: #16301f;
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

/* ---------------------------------------------------------------- 01 首屏 */

.hero {
  padding: clamp(40px, 7vh, 84px) 0 clamp(28px, 4vh, 40px);
  border-bottom: 1px solid var(--rule);
}

.hero-copy {
  max-width: 900px;
}

.kicker {
  margin: 0 0 clamp(16px, 2.4vh, 26px);
  font-size: 12px;
  letter-spacing: 0.16em;
  color: var(--ink-mute);
}

.hero h1 {
  margin: 0;
  font-family: var(--serif);
  font-weight: 600;
  font-size: clamp(2.7rem, 6vw, 5rem);
  line-height: 1.08;
  letter-spacing: -0.02em;
  text-wrap: balance;
}

.lede {
  max-width: 32em;
  margin: clamp(20px, 2.6vh, 30px) 0 0;
  font-size: clamp(1rem, 1.1vw, 1.0625rem);
  line-height: 1.85;
  color: var(--ink-soft);
  text-wrap: pretty;
}

.actions {
  display: flex;
  align-items: center;
  gap: 28px;
  margin-top: clamp(22px, 3vh, 32px);
  flex-wrap: wrap;
}

.action {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  min-height: 46px;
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

/* 一种主按钮：实心墨绿；一种文字动作：带细下划线 */
.action-solid {
  padding: 0 26px;
  color: #f7f7ee;
  background: var(--leaf-deep);
  border-radius: 2px;
}

.action-solid:hover {
  background: #102419;
  transform: translateY(-2px);
  box-shadow: 0 10px 22px -14px rgba(16, 36, 25, 0.9);
}

.action-solid:hover svg {
  transform: translateX(3px);
}

.action-solid:active {
  transform: translateY(0);
}

.action-quiet {
  color: var(--ink);
  min-height: 46px;
  padding: 0;
  border-bottom: 1px solid var(--rule);
}

.action-quiet:hover {
  color: var(--leaf);
  border-bottom-color: var(--leaf);
}

.action:focus-visible {
  outline: 2px solid var(--leaf);
  outline-offset: 3px;
}

/* 首屏实景图 */
.hero-figure {
  margin: clamp(28px, 4vh, 44px) auto 0;
  overflow: hidden;
  background: var(--paper-2);
}

.hero-figure img {
  display: block;
  width: 100%;
  height: auto;
  aspect-ratio: 1240 / 430;
  object-fit: cover;
  object-position: center 58%;
}

/* 今日账本：一条横向数据带 */
.hero-ledger {
  margin-top: clamp(24px, 3.4vh, 36px);
}

.ledger-title {
  margin: 0 0 10px;
  font-size: 12px;
  letter-spacing: 0.14em;
  color: var(--ink-mute);
}

.ledger-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  margin: 0;
  border-top: 1px solid var(--ink);
}

.stat {
  padding: 16px 24px 4px 0;
}

.stat + .stat {
  padding-left: 24px;
  border-left: 1px solid var(--rule);
}

.stat dt {
  font-size: 13px;
  color: var(--ink-soft);
}

.stat dd {
  display: flex;
  align-items: baseline;
  gap: 4px;
  margin: 6px 0 0;
  font-family: var(--serif);
  font-variant-numeric: tabular-nums;
}

.stat b {
  font-size: 26px;
  font-weight: 600;
  letter-spacing: -0.02em;
}

.stat i {
  font-size: 12px;
  font-style: normal;
  color: var(--ink-mute);
}

.ledger-note {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 12px 0 0;
  font-size: 12px;
  color: var(--ink-mute);
}

.dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--leaf);
}

/* ---------------------------------------------------------------- 区块通用 */

.section {
  padding: clamp(64px, 10vh, 116px) 0;
  border-bottom: 1px solid var(--rule);
}

.section-tint {
  background: var(--paper-2);
}

.section-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 18px;
  padding-bottom: 24px;
  border-bottom: 1px solid var(--ink);
  margin-bottom: clamp(28px, 4vh, 46px);
}

.index {
  margin-right: 0.55em;
  font-family: var(--serif);
  font-size: 0.4em;
  font-variant-numeric: tabular-nums;
  letter-spacing: 0.1em;
  vertical-align: 0.55em;
  color: var(--leaf);
}

.section-head h2 {
  margin: 0;
  font-family: var(--serif);
  font-weight: 600;
  font-size: clamp(1.75rem, 2.6vw, 2.4rem);
  letter-spacing: -0.015em;
}

/* 三级标题统一一个字号，层级靠字重和位置区分 */
.home h3 {
  font-family: var(--serif);
  font-size: 1.375rem;
  font-weight: 500;
  line-height: 1.42;
  letter-spacing: -0.005em;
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
  color: var(--leaf);
  border-bottom-color: var(--leaf);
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
  min-height: 260px;
}

.sk-line {
  height: 14px;
  margin-bottom: 14px;
  border-radius: 2px;
  background: linear-gradient(90deg, rgba(21, 37, 27, 0.05), rgba(21, 37, 27, 0.1), rgba(21, 37, 27, 0.05));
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

/* 图片通用：只做证据，不加说明文字 */
figure {
  margin: 0;
  overflow: hidden;
  background: var(--paper-2);
}

figure img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 600ms var(--ease);
}

/* ---------------------------------------------------------------- 02 山货 */

.goods-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1.15fr);
  gap: clamp(28px, 4.5vw, 64px);
  align-items: stretch;
}

.goods-feature {
  display: flex;
  flex-direction: column;
  height: 100%;
  background: var(--surface);
  border-top: 2px solid var(--ink);
  cursor: pointer;
}

.goods-feature:hover .goods-photo img,
.stay-feature:hover .stay-photo img {
  transform: scale(1.03);
}

.goods-photo {
  flex: 1 1 auto;
  min-height: 220px;
}

.goods-body {
  display: flex;
  flex-direction: column;
  flex: 1;
  padding: clamp(20px, 2.6vw, 28px);
}

.goods-tag {
  display: flex;
  gap: 10px;
  margin: 0 0 14px;
  font-size: 12px;
  letter-spacing: 0.08em;
  color: var(--leaf);
}

.goods-tag span + span::before {
  content: "·";
  margin-right: 10px;
  color: var(--ink-mute);
}

.goods-feature h3 {
  margin: 0;
  font-weight: 600;
  text-wrap: balance;
}

.goods-origin {
  margin: 8px 0 0;
  font-size: 13px;
  color: var(--ink-mute);
}

.goods-feature-foot {
  margin-top: auto;
  padding-top: clamp(20px, 3vh, 30px);
}

.goods-price {
  margin: 0;
  font-family: var(--serif);
  font-weight: 600;
  font-size: clamp(1.9rem, 2.8vw, 2.4rem);
  font-variant-numeric: tabular-nums;
  letter-spacing: -0.03em;
}

.goods-price .cur {
  font-size: 0.42em;
  margin-right: 4px;
  vertical-align: 0.75em;
}

.goods-price em {
  font-size: 0.4em;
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
  margin-top: clamp(18px, 2.6vh, 26px);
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
  color: var(--leaf);
  border-bottom-color: var(--leaf);
}

.goods-list {
  margin: 0;
  padding: 0;
  list-style: none;
  border-top: 1px solid var(--rule);
}

.goods-list li {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: baseline;
  gap: 20px;
  padding: 18px 2px;
  border-bottom: 1px solid var(--rule);
  cursor: pointer;
  transition: padding-left 220ms var(--ease);
}

.goods-list li:hover {
  padding-left: 8px;
}

.goods-list h3 {
  margin: 0;
}

.goods-list p {
  margin: 6px 0 0;
  font-size: 13px;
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
  grid-template-columns: minmax(0, 1fr) minmax(0, 1.05fr);
  gap: clamp(28px, 4.5vw, 64px);
  align-items: start;
}

.stay-text {
  min-width: 0;
}

.stay-feature {
  cursor: pointer;
}

.stay-photo {
  aspect-ratio: 4 / 5;
  margin-bottom: 0;
}

.stay-type {
  margin: 0 0 12px;
  font-size: 12px;
  letter-spacing: 0.12em;
  color: var(--leaf);
}

.stay-feature h3 {
  margin: 0;
  font-weight: 600;
  text-wrap: balance;
}

.stay-address {
  margin: 10px 0 0;
  font-size: 13px;
  color: var(--ink-mute);
}

.stay-facts {
  display: flex;
  flex-wrap: wrap;
  gap: clamp(20px, 3.4vw, 44px);
  margin: clamp(20px, 2.8vh, 28px) 0 0;
  padding-top: clamp(16px, 2.4vh, 22px);
  border-top: 1px solid var(--rule);
}

.stay-facts dt {
  font-size: 12px;
  color: var(--ink-mute);
  margin-bottom: 6px;
}

.stay-facts dd {
  margin: 0;
  font-family: var(--serif);
  font-size: 17px;
  font-weight: 500;
}

.stays-list {
  margin: 0;
  padding: 0;
  list-style: none;
  border-top: 1px solid var(--rule);
}

.stays-list li {
  padding: 18px 0;
  border-bottom: 1px solid var(--rule);
  cursor: pointer;
  transition: padding-left 220ms var(--ease);
}

.stays-list li:hover {
  padding-left: 8px;
}

.stays-list h3 {
  margin: 0;
}

.stays-list p {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--ink-mute);
}

.stays-list .row-price {
  margin-top: 8px;
  font-size: 16px;
  color: var(--ink);
  font-family: var(--serif);
  font-variant-numeric: tabular-nums;
}

/* ---------------------------------------------------------------- 04 政策 */

.policy-layout {
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(0, 0.85fr);
  gap: clamp(28px, 4.5vw, 64px);
  align-items: start;
}

.policy-photo {
  aspect-ratio: 4 / 5;
  margin-bottom: 0;
}

.policy-main {
  min-width: 0;
}

.policy-quote {
  margin: 0;
  cursor: pointer;
}

.quote-mark {
  margin: 0 0 -0.3em;
  font-family: var(--serif);
  font-size: clamp(2.6rem, 4.4vw, 3.8rem);
  line-height: 1;
  color: var(--rule);
}

.policy-quote h3 {
  margin: 0;
  font-weight: 600;
  text-wrap: balance;
  transition: color 220ms var(--ease);
}

.policy-quote:hover h3 {
  color: var(--leaf);
}

.quote-summary {
  max-width: 34em;
  margin: 16px 0 0;
  font-size: 14.5px;
  line-height: 1.9;
  color: var(--ink-soft);
  text-wrap: pretty;
}

.policy-quote footer {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  margin-top: 18px;
  font-size: 12px;
  color: var(--ink-mute);
}

.policy-list {
  margin: clamp(26px, 4vh, 36px) 0 0;
  padding: 0;
  list-style: none;
  border-top: 1px solid var(--rule);
}

.policy-list li {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  gap: 14px;
  padding: 16px 0;
  border-bottom: 1px solid var(--rule);
  cursor: pointer;
  transition: padding-left 220ms var(--ease);
}

.policy-list li:hover {
  padding-left: 8px;
}

.policy-list .no {
  font-family: var(--serif);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  color: var(--leaf);
  padding-top: 4px;
}

.policy-list h3 {
  margin: 0;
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
  gap: clamp(14px, 3vw, 32px);
  align-items: baseline;
  padding: 20px 2px;
  border-bottom: 1px solid var(--rule);
  cursor: pointer;
  transition: padding-left 220ms var(--ease);
}

.news-list li:hover {
  padding-left: 8px;
}

.news-list time {
  font-family: var(--serif);
  font-size: 13px;
  font-variant-numeric: tabular-nums;
  color: var(--ink-mute);
}

.news-body {
  min-width: 0;
}

.news-body h3 {
  margin: 0;
}

.news-body p {
  margin: 6px 0 0;
  font-size: 13px;
  line-height: 1.7;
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
  background: var(--leaf-deep);
  color: #f0efe2;
  padding: clamp(60px, 9vh, 108px) 0;
}

.join-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(0, 0.95fr);
  gap: clamp(32px, 5vw, 80px);
  align-items: start;
}

.index-light {
  color: #a9c6ac;
}

.join h2 {
  margin: 12px 0 0;
  font-family: var(--serif);
  font-weight: 600;
  font-size: clamp(1.7rem, 2.5vw, 2.3rem);
  line-height: 1.26;
  letter-spacing: -0.02em;
  text-wrap: balance;
}

.join-copy > p {
  max-width: 30em;
  margin: 18px 0 0;
  font-size: 14.5px;
  line-height: 1.9;
  color: #c3d0be;
}

.join-steps {
  margin: clamp(22px, 3.4vh, 30px) 0 0;
  padding: 0;
  list-style: none;
  border-top: 1px solid rgba(240, 239, 226, 0.22);
}

.join-steps li {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  gap: 16px;
  padding: 16px 0;
  border-bottom: 1px solid rgba(240, 239, 226, 0.14);
}

.join-steps .no {
  font-family: var(--serif);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  color: #a9c6ac;
  padding-top: 3px;
}

.join-steps strong {
  display: block;
  font-family: var(--serif);
  font-weight: 500;
  font-size: 16px;
}

.join-steps small {
  display: block;
  margin-top: 5px;
  font-size: 12.5px;
  color: #9fb09a;
}

.action-light {
  margin-top: clamp(24px, 3.4vh, 32px);
  padding: 0 26px;
  color: #14251a;
  background: #f0efe2;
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
  outline-color: #f0efe2;
}

.join-photo {
  aspect-ratio: 4 / 5;
  background: #12251a;
}

/* ---------------------------------------------------------------- 响应式 */

@media (max-width: 1024px) {
  .goods-layout,
  .stays-layout,
  .policy-layout,
  .join-grid {
    grid-template-columns: 1fr;
  }

  .policy-photo {
    aspect-ratio: 16 / 9;
  }

  .join-photo {
    aspect-ratio: 16 / 10;
  }

  .stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 720px) {
  .hero {
    padding-top: 32px;
  }

  .hero h1 {
    font-size: clamp(2.3rem, 9vw, 3rem);
  }

  .hero-figure img {
    aspect-ratio: 4 / 3;
  }

  .ledger-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .stat {
    padding: 14px 12px 2px 0;
  }

  .stat + .stat {
    padding-left: 14px;
  }

  .stat:nth-child(3) {
    padding-left: 0;
    border-left: 0;
  }

  .stat b {
    font-size: 23px;
  }

  /* 标题回到内容左边线，编号与“更多”各占一行 */
  .section-head {
    flex-direction: column;
    align-items: flex-start;
    gap: 4px;
    padding-bottom: 14px;
  }

  .section-head .more {
    align-self: flex-start;
    display: inline-flex;
    align-items: center;
    min-height: 44px;
    margin-top: 2px;
  }

  .goods-price {
    font-size: 1.55rem;
  }

  .more,
  .feature-cta,
  .news-meta,
  .goods-list li,
  .stays-list li,
  .policy-list li,
  .news-list li {
    min-height: 44px;
  }

  .goods-list li,
  .stays-list li,
  .policy-list li,
  .news-list li {
    align-items: start;
  }

  .goods-list li {
    grid-template-columns: 1fr;
    gap: 4px;
  }

  .row-price {
    justify-self: start;
  }

  .news-list li {
    grid-template-columns: 1fr;
    gap: 6px;
  }

  .news-list time {
    order: -1;
  }

  .news-meta {
    margin-top: 2px;
  }

  .stay-photo {
    aspect-ratio: 16 / 10;
  }

  .goods-photo {
    flex: 0 0 auto;
    aspect-ratio: 4 / 3;
    min-height: 0;
  }
}

@media (prefers-reduced-motion: reduce) {
  .action,
  .goods-list li,
  .stays-list li,
  .policy-list li,
  .news-list li,
  figure img {
    transition: none;
  }
}
</style>
