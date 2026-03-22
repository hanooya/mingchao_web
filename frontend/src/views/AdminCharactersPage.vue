<script setup>
import { onMounted, reactive, ref } from "vue";
import { ElMessage } from "element-plus";
import client from "../api/client";

const loading = ref(false);
const list = ref([]);
const keyword = ref("");
const page = ref(1);
const size = ref(20);
const total = ref(0);
const dialogVisible = ref(false);
const editingId = ref(null);
const form = reactive({
  slug: "",
  nameZh: "",
  rarity: 5,
  elementId: 1,
  weaponTypeId: 1,
  intro: "",
  profile: "",
  isPublished: 1,
});

const load = async () => {
  loading.value = true;
  try {
    const { data } = await client.get("/admin/characters", {
      params: { page: page.value, size: size.value, keyword: keyword.value || undefined },
    });
    list.value = data.data.records || [];
    total.value = data.data.total || 0;
  } finally {
    loading.value = false;
  }
};

const openCreate = () => {
  editingId.value = null;
  Object.assign(form, { slug: "", nameZh: "", rarity: 5, elementId: 1, weaponTypeId: 1, intro: "", profile: "", isPublished: 1 });
  dialogVisible.value = true;
};

const openEdit = (row) => {
  editingId.value = row.id;
  Object.assign(form, row);
  dialogVisible.value = true;
};

const submit = async () => {
  if (editingId.value) {
    await client.put(`/admin/characters/${editingId.value}`, form);
    ElMessage.success("更新成功");
  } else {
    await client.post("/admin/characters", form);
    ElMessage.success("创建成功");
  }
  dialogVisible.value = false;
  load();
};

const removeOne = async (id) => {
  await client.delete(`/admin/characters/${id}`);
  ElMessage.success("删除成功");
  load();
};

onMounted(load);
</script>

<template>
  <el-card>
    <template #header>
      <div class="toolbar">
        <el-input v-model="keyword" style="width: 220px" clearable placeholder="搜索角色名" @keyup.enter="load" />
        <el-button type="primary" @click="load">搜索</el-button>
        <el-button type="success" @click="openCreate">新建角色</el-button>
      </div>
    </template>

    <el-table :data="list" v-loading="loading">
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="nameZh" label="名称" />
      <el-table-column prop="slug" label="Slug" />
      <el-table-column prop="rarity" label="稀有度" width="100" />
      <el-table-column label="操作" width="220">
        <template #default="{ row }">
          <el-button size="small" @click="openEdit(row)">编辑</el-button>
          <el-button size="small" type="danger" @click="removeOne(row.id)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination
      style="margin-top: 16px"
      background
      layout="prev, pager, next, total"
      :total="total"
      :current-page="page"
      :page-size="size"
      @current-change="(p) => { page = p; load(); }"
    />
  </el-card>

  <el-dialog v-model="dialogVisible" :title="editingId ? '编辑角色' : '新建角色'" width="720px">
    <el-form label-width="90px">
      <el-form-item label="Slug"><el-input v-model="form.slug" /></el-form-item>
      <el-form-item label="角色名"><el-input v-model="form.nameZh" /></el-form-item>
      <el-form-item label="稀有度"><el-input-number v-model="form.rarity" :min="1" :max="5" /></el-form-item>
      <el-form-item label="属性ID"><el-input-number v-model="form.elementId" :min="1" /></el-form-item>
      <el-form-item label="武器ID"><el-input-number v-model="form.weaponTypeId" :min="1" /></el-form-item>
      <el-form-item label="简介"><el-input v-model="form.intro" /></el-form-item>
      <el-form-item label="详情"><el-input v-model="form.profile" type="textarea" :rows="4" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="dialogVisible = false">取消</el-button>
      <el-button type="primary" @click="submit">保存</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.toolbar { display: flex; gap: 8px; align-items: center; }
</style>

