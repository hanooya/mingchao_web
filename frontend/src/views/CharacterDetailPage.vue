<script setup>
import { onMounted, ref } from "vue";
import { useRoute } from "vue-router";
import client from "../api/client";

const route = useRoute();
const detail = ref(null);

const load = async () => {
  const { data } = await client.get(`/characters/${route.params.slug}`);
  detail.value = data.data;
};

onMounted(load);
</script>

<template>
  <div v-if="detail" class="detail-page">
    <div class="detail-hero">
      <div class="hero-bg">
        <img v-if="detail.coverUrl" :src="detail.coverUrl" class="hero-bg-img" :alt="detail.nameZh" />
        <div class="hero-bg-fallback" v-else />
        <div class="hero-scrim" />
      </div>
      <div class="hero-content">
        <div class="avatar-block">
          <img v-if="detail.avatarUrl" :src="detail.avatarUrl" class="detail-avatar" :alt="detail.nameZh" />
          <div v-else class="detail-avatar-placeholder">{{ detail.nameZh?.charAt(0) }}</div>
        </div>
        <div class="hero-text">
          <h1 class="detail-title">{{ detail.nameZh }}</h1>
          <p v-if="detail.intro" class="detail-intro">{{ detail.intro }}</p>
        </div>
      </div>
    </div>

    <el-card class="detail-card" shadow="never">
      <h2 class="section-title">基础信息</h2>
      <el-descriptions :column="2" border class="desc-block">
        <el-descriptions-item label="稀有度">{{ detail.rarity }} ★</el-descriptions-item>
        <el-descriptions-item label="Slug">{{ detail.slug }}</el-descriptions-item>
        <el-descriptions-item label="属性 ID">{{ detail.elementId ?? "—" }}</el-descriptions-item>
        <el-descriptions-item label="武器类型 ID">{{ detail.weaponTypeId ?? "—" }}</el-descriptions-item>
      </el-descriptions>

      <template v-if="detail.profile">
        <h2 class="section-title section-title-spaced">档案正文</h2>
        <div class="profile-body">{{ detail.profile }}</div>
      </template>
    </el-card>
  </div>
</template>

<style scoped>
.detail-page {
  animation: fade-in 0.4s ease-out;
}

@keyframes fade-in {
  from {
    opacity: 0;
    transform: translateY(6px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

.detail-hero {
  position: relative;
  border-radius: calc(var(--wuwa-radius) + 4px);
  overflow: hidden;
  margin-bottom: 24px;
  border: 1px solid var(--wuwa-border);
  box-shadow: 0 24px 48px rgba(0, 0, 0, 0.35);
}

.hero-bg {
  position: relative;
  height: min(42vw, 280px);
  min-height: 200px;
  background: #0c1820;
}

.hero-bg-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  filter: saturate(1.05);
}

.hero-bg-fallback {
  width: 100%;
  height: 100%;
  background: linear-gradient(135deg, #1a3544 0%, #0a1218 60%, #1a2830 100%);
}

.hero-scrim {
  position: absolute;
  inset: 0;
  background: linear-gradient(
    180deg,
    rgba(6, 12, 18, 0.15) 0%,
    rgba(6, 12, 18, 0.55) 55%,
    rgba(6, 12, 18, 0.92) 100%
  );
}

.hero-content {
  position: relative;
  display: flex;
  flex-wrap: wrap;
  gap: 20px;
  align-items: flex-end;
  padding: 0 24px 24px;
  margin-top: -56px;
}

.avatar-block {
  flex-shrink: 0;
}

.detail-avatar {
  width: 112px;
  height: 112px;
  object-fit: cover;
  border-radius: 24px;
  border: 4px solid rgba(12, 24, 32, 0.9);
  box-shadow: 0 12px 32px rgba(0, 0, 0, 0.45), 0 0 0 1px rgba(94, 225, 255, 0.2);
}

.detail-avatar-placeholder {
  width: 112px;
  height: 112px;
  border-radius: 24px;
  border: 4px solid rgba(12, 24, 32, 0.9);
  background: linear-gradient(145deg, rgba(50, 90, 108, 0.9), rgba(20, 36, 48, 0.95));
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 40px;
  font-weight: 800;
  color: var(--wuwa-accent);
}

.hero-text {
  flex: 1;
  min-width: 200px;
  padding-bottom: 4px;
}

.detail-title {
  margin: 0 0 10px;
  font-size: clamp(1.5rem, 4vw, 2rem);
  font-weight: 800;
  letter-spacing: 0.08em;
  color: var(--wuwa-text);
  text-shadow: 0 2px 24px rgba(0, 0, 0, 0.5);
}

.detail-intro {
  margin: 0;
  font-size: 14px;
  line-height: 1.65;
  color: var(--wuwa-text-muted);
  max-width: 640px;
}

.detail-card {
  padding: 4px 4px 8px;
}

.section-title {
  margin: 0 0 14px;
  font-size: 15px;
  font-weight: 700;
  letter-spacing: 0.12em;
  color: var(--wuwa-accent);
  text-transform: uppercase;
}

.section-title-spaced {
  margin-top: 28px;
}

.desc-block {
  border-radius: 10px;
  overflow: hidden;
}

.profile-body {
  white-space: pre-wrap;
  line-height: 1.85;
  font-size: 15px;
  color: var(--wuwa-text);
  padding: 4px 2px 12px;
  border-left: 3px solid rgba(94, 225, 255, 0.35);
  padding-left: 16px;
  margin-left: 4px;
  background: linear-gradient(90deg, rgba(94, 225, 255, 0.06), transparent);
  border-radius: 0 8px 8px 0;
}
</style>
