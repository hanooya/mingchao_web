<template>
  <el-container class="page-container">
    <el-header class="page-header" height="64px">
      <div class="header-inner">
        <router-link to="/" class="brand">
          <span class="brand-mark" aria-hidden="true" />
          <span class="brand-text">
            <span class="brand-title">鸣潮人物图鉴</span>
            <span class="brand-sub">Resonators Archive</span>
          </span>
        </router-link>
        <nav class="nav-actions">
          <el-button class="ghost-btn" round @click="$router.push('/')">角色列表</el-button>
          <el-button class="admin-btn" round type="primary" plain @click="$router.push('/admin/login')">
            管理端
          </el-button>
        </nav>
      </div>
    </el-header>
    <el-main class="page-main">
      <div class="main-inner">
        <router-view />
      </div>
    </el-main>
    <footer class="site-footer">
      <span>数据来自官网公开信息与站内整理，仅供学习交流</span>
    </footer>
  </el-container>
</template>

<style scoped>
.page-container {
  min-height: 100vh;
  flex-direction: column;
}

.page-header {
  position: sticky;
  top: 0;
  z-index: 100;
  padding: 0 !important;
  height: 64px !important;
  background: rgba(8, 14, 20, 0.75);
  backdrop-filter: blur(16px);
  border-bottom: 1px solid var(--wuwa-border);
  box-shadow: 0 8px 32px rgba(0, 0, 0, 0.25);
}

.header-inner {
  max-width: 1200px;
  margin: 0 auto;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 20px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  text-decoration: none;
  color: inherit;
}

.brand-mark {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: linear-gradient(135deg, var(--wuwa-accent) 0%, #2a6a7a 50%, var(--wuwa-amber) 100%);
  box-shadow: 0 0 24px var(--wuwa-glow);
}

.brand-text {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.brand-title {
  font-weight: 700;
  font-size: 17px;
  letter-spacing: 0.06em;
  color: var(--wuwa-text);
}

.brand-sub {
  font-size: 11px;
  letter-spacing: 0.12em;
  text-transform: uppercase;
  color: var(--wuwa-text-muted);
}

.nav-actions {
  display: flex;
  gap: 10px;
  align-items: center;
}

.ghost-btn {
  --el-button-bg-color: transparent;
  --el-button-border-color: var(--wuwa-border);
  --el-button-text-color: var(--wuwa-text-muted);
}

.ghost-btn:hover {
  --el-button-text-color: var(--wuwa-accent);
  --el-button-border-color: var(--wuwa-accent-dim);
}

.admin-btn {
  --el-button-bg-color: rgba(94, 225, 255, 0.12);
  --el-button-border-color: var(--wuwa-accent-dim);
  --el-button-text-color: var(--wuwa-accent);
}

.page-main {
  padding: 28px 20px 48px !important;
  flex: 1;
}

.main-inner {
  max-width: 1200px;
  margin: 0 auto;
}

.site-footer {
  text-align: center;
  padding: 20px 16px 28px;
  font-size: 12px;
  color: var(--wuwa-text-muted);
  opacity: 0.85;
  border-top: 1px solid rgba(120, 200, 220, 0.08);
}
</style>
