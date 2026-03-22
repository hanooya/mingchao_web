<script setup>
import { reactive } from "vue";
import { ElMessage } from "element-plus";
import { useRouter } from "vue-router";
import client from "../api/client";
import { useAuthStore } from "../stores/auth";

const router = useRouter();
const auth = useAuthStore();
const form = reactive({
  username: "admin",
  password: "admin123456",
});

const submit = async () => {
  try {
    const { data } = await client.post("/admin/auth/login", form);
    if (data.code !== 0) {
      ElMessage.error(data.message || "登录失败");
      return;
    }
    auth.setToken(data.data.token);
    router.push("/admin/characters");
  } catch (err) {
    ElMessage.error("登录失败");
  }
};
</script>

<template>
  <div class="login-wrap">
    <el-card class="login-card">
      <template #header>管理员登录</template>
      <el-form label-width="80px">
        <el-form-item label="账号"><el-input v-model="form.username" /></el-form-item>
        <el-form-item label="密码"><el-input v-model="form.password" type="password" show-password /></el-form-item>
        <el-form-item>
          <el-button type="primary" @click="submit">登录</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<style scoped>
.login-wrap { min-height: 100vh; display: flex; align-items: center; justify-content: center; }
.login-card { width: 420px; }
</style>

