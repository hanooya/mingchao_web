<script setup>
import { useAuthStore } from "../stores/auth";
import { useRouter } from "vue-router";

const auth = useAuthStore();
const router = useRouter();

const logout = () => {
  auth.logout();
  router.push("/admin/login");
};
</script>

<template>
  <el-container class="admin-container">
    <el-aside width="220px" class="admin-aside">
      <el-menu router :default-active="$route.path">
        <el-menu-item index="/admin/characters">角色管理</el-menu-item>
        <el-menu-item index="/admin/crawler">采集任务</el-menu-item>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="admin-header">
        <span>管理后台</span>
        <el-button type="danger" plain @click="logout">退出</el-button>
      </el-header>
      <el-main>
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped>
.admin-container { min-height: 100vh; }
.admin-aside { border-right: 1px solid #eee; }
.admin-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  border-bottom: 1px solid #eee;
}
</style>

