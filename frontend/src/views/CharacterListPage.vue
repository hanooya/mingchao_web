<script setup>
import { onMounted, ref } from "vue";
import client from "../api/client";

const loading = ref(false);
const list = ref([]);
const total = ref(0);
const page = ref(1);
const size = ref(12);
const keyword = ref("");

const load = async () => {
  loading.value = true;
  try {
    const { data } = await client.get("/characters", {
      params: { page: page.value, size: size.value, keyword: keyword.value || undefined },
    });
    list.value = data.data.records || [];
    total.value = data.data.total || 0;
  } finally {
    loading.value = false;
  }
};

const stars = (r) => {
  const n = Math.min(6, Math.max(1, Number(r) || 5));
  return "★".repeat(n);
};

const onPageChange = (p) => {
  page.value = p;
  load();
};

onMounted(load);
</script>

<template>
  <div class="list-page">
    <section class="hero">
      <h1 class="hero-title">共鸣者档案</h1>
      <p class="hero-desc">浏览已收录角色，支持按名称搜索</p>
    </section>

    <el-card class="list-card" shadow="never">
      <template #header>
        <div class="toolbar">
          <el-input
            v-model="keyword"
            placeholder="搜索角色名…"
            class="search-input"
            clearable
            @keyup.enter="load"
          />
          <el-button type="primary" class="search-btn" @click="load">搜索</el-button>
          <span class="total-hint" v-if="total > 0">共 {{ total }} 位</span>
        </div>
      </template>

      <div v-loading="loading" class="grid-wrap">
        <el-empty v-if="!loading && list.length === 0" description="暂无角色，可在管理端执行采集或导入" />

        <el-row v-else :gutter="20">
          <el-col v-for="item in list" :key="item.id" :xs="24" :sm="12" :md="8" :lg="6">
            <div class="char-card" @click="$router.push(`/characters/${item.slug}`)">
              <div class="char-card-glow" />
              <div class="char-avatar-wrap">
                <img
                  v-if="item.avatarUrl || item.coverUrl"
                  :src="item.avatarUrl || item.coverUrl"
                  class="char-avatar"
                  :alt="item.nameZh"
                />
                <div v-else class="char-avatar-placeholder">
                  <span>{{ item.nameZh?.charAt(0) || "?" }}</span>
                </div>
              </div>
              <div class="char-body">
                <div class="char-title">{{ item.nameZh }}</div>
                <div class="char-meta">
                  <span class="rarity-stars">{{ stars(item.rarity) }}</span>
                  <span class="rarity-label">{{ item.rarity }} 星</span>
                </div>
              </div>
            </div>
          </el-col>
        </el-row>
      </div>

      <el-pagination
        v-if="total > size"
        class="pager"
        background
        layout="prev, pager, next, total"
        :total="total"
        :current-page="page"
        :page-size="size"
        @current-change="onPageChange"
      />
    </el-card>
  </div>
</template>

<style scoped>
.list-page {
  animation: fade-in 0.45s ease-out;
}

@keyframes fade-in {
  from {
    opacity: 0;
    transform: translateY(8px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

.hero {
  margin-bottom: 24px;
  text-align: center;
}

.hero-title {
  margin: 0 0 10px;
  font-size: clamp(1.75rem, 4vw, 2.25rem);
  font-weight: 800;
  letter-spacing: 0.12em;
  background: linear-gradient(120deg, var(--wuwa-text) 0%, var(--wuwa-accent) 45%, var(--wuwa-amber) 100%);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

.hero-desc {
  margin: 0;
  color: var(--wuwa-text-muted);
  font-size: 14px;
}

.list-card {
  overflow: hidden;
}

.toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  align-items: center;
}

.search-input {
  width: min(100%, 280px);
}

.search-btn {
  background: linear-gradient(135deg, #2a7a8c, var(--wuwa-accent)) !important;
  border: none !important;
}

.total-hint {
  margin-left: auto;
  font-size: 13px;
  color: var(--wuwa-text-muted);
}

.grid-wrap {
  min-height: 200px;
}

.char-card {
  position: relative;
  cursor: pointer;
  border-radius: var(--wuwa-radius);
  padding: 20px 16px 18px;
  margin-bottom: 20px;
  background: linear-gradient(160deg, rgba(28, 48, 62, 0.55) 0%, rgba(12, 22, 32, 0.85) 100%);
  border: 1px solid var(--wuwa-border);
  transition:
    transform 0.22s ease,
    box-shadow 0.22s ease,
    border-color 0.22s ease;
  overflow: hidden;
}

.char-card:hover {
  transform: translateY(-4px);
  border-color: rgba(94, 225, 255, 0.35);
  box-shadow: 0 16px 40px rgba(0, 0, 0, 0.35), 0 0 28px var(--wuwa-glow);
}

.char-card-glow {
  position: absolute;
  inset: -40% -20% auto;
  height: 80%;
  background: radial-gradient(ellipse, rgba(94, 225, 255, 0.12), transparent 70%);
  pointer-events: none;
}

.char-avatar-wrap {
  position: relative;
  height: 112px;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 14px;
}

.char-avatar {
  width: 96px;
  height: 96px;
  object-fit: cover;
  border-radius: 20px;
  border: 2px solid rgba(94, 225, 255, 0.25);
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.35);
}

.char-avatar-placeholder {
  width: 96px;
  height: 96px;
  border-radius: 20px;
  background: linear-gradient(145deg, rgba(40, 70, 88, 0.8), rgba(20, 36, 48, 0.95));
  border: 2px dashed var(--wuwa-border);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 32px;
  font-weight: 700;
  color: var(--wuwa-accent-dim);
}

.char-body {
  text-align: center;
}

.char-title {
  font-size: 17px;
  font-weight: 700;
  color: var(--wuwa-text);
  letter-spacing: 0.04em;
}

.char-meta {
  margin-top: 8px;
  display: flex;
  flex-direction: column;
  gap: 4px;
  align-items: center;
}

.rarity-stars {
  color: var(--wuwa-amber);
  font-size: 13px;
  letter-spacing: 2px;
  text-shadow: 0 0 12px rgba(232, 192, 120, 0.35);
}

.rarity-label {
  font-size: 12px;
  color: var(--wuwa-text-muted);
}

.pager {
  margin-top: 8px;
  justify-content: center;
  flex-wrap: wrap;
}
</style>
