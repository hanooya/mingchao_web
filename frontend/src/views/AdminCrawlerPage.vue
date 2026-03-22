<script setup>
import { ref } from "vue";
import { ElMessage } from "element-plus";
import client from "../api/client";

const loading = ref(false);
const jobs = ref([]);
const logs = ref([]);
const selectedJobId = ref(null);

const loadJobs = async () => {
  const { data } = await client.get("/admin/crawler/jobs");
  jobs.value = data.data || [];
};

const runCrawler = async (mode = "incremental") => {
  loading.value = true;
  try {
    // 采集改在后台线程跑，此处只等「任务创建」；仍加长超时防止代理/网络慢
    await client.post("/admin/crawler/run", null, {
      params: { mode },
      timeout: 60000,
    });
    ElMessage.success(
      (mode === "full" ? "全量同步" : "增量采集") + "任务已创建，正在后台执行；请几秒后点「刷新」看摘要",
    );
    await loadJobs();
  } catch (e) {
    const msg =
      e?.response?.data?.message || e?.message || "请求失败（检查后端是否启动、管理端是否已登录）";
    ElMessage.error(String(msg));
  } finally {
    loading.value = false;
  }
};

const loadLogs = async (jobId) => {
  selectedJobId.value = jobId;
  const { data } = await client.get("/admin/crawler/logs", { params: { jobId } });
  logs.value = data.data || [];
};

loadJobs();
</script>

<template>
  <el-alert
    type="info"
    show-icon
    :closable="false"
    style="margin-bottom: 16px"
    title="说明"
    description="MainMenu 采集会扫库洛 CDN 里整份菜单里符合标题规则的文章，不是按你填的某个 Wiki ID 只采一个人。增量会跳过 source_hash 未变的角色。若只想少采几条，可在后端 application.yml 把 wuwa.crawler.main-menu-relaxed-titles 设为 false。点运行后任务在后台执行，请用「刷新」看状态是否从 running 变为 success。"
  />
  <el-row :gutter="16">
    <el-col :span="12">
      <el-card>
        <template #header>
          <div style="display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 8px">
            <span>采集任务</span>
            <div style="display: flex; gap: 8px; flex-wrap: wrap">
              <el-button type="primary" :loading="loading" @click="runCrawler('incremental')">增量采集</el-button>
              <el-button :loading="loading" @click="runCrawler('full')">全量同步</el-button>
              <el-button :disabled="loading" @click="loadJobs">刷新</el-button>
            </div>
          </div>
        </template>
        <el-table :data="jobs">
          <el-table-column prop="id" label="Job ID" width="100" />
          <el-table-column prop="mode" label="模式" width="90" />
          <el-table-column prop="status" label="状态" width="90" />
          <el-table-column prop="summary" label="摘要" min-width="200" show-overflow-tooltip />
          <el-table-column label="操作" width="100" fixed="right">
            <template #default="{ row }">
              <el-button size="small" @click="loadLogs(row.id)">日志</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-card>
    </el-col>
    <el-col :span="12">
      <el-card>
        <template #header>日志（Job {{ selectedJobId || "-" }}）</template>
        <el-table :data="logs">
          <el-table-column prop="id" label="ID" width="80" />
          <el-table-column prop="level" label="级别" width="100" />
          <el-table-column prop="message" label="消息" />
          <el-table-column prop="created_at" label="时间" width="180" />
        </el-table>
      </el-card>
    </el-col>
  </el-row>
</template>

