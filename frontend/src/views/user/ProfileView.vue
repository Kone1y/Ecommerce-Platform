<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { useUserStore } from '@/stores/user'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { formatDate } from '@/utils/format'

const userStore = useUserStore()

const formRef = ref<FormInstance>()
const loading = ref(false)
const editing = ref(false)

const form = reactive({
  nickname: '',
  email: '',
  phone: '',
  avatar: '',
})

const rules: FormRules = {
  nickname: [
    { max: 50, message: '昵称不超过 50 个字符', trigger: 'blur' },
  ],
  email: [
    { type: 'email', message: '请输入正确的邮箱地址', trigger: 'blur' },
  ],
  phone: [
    { pattern: /^1[3-9]\d{9}$/, message: '请输入正确的手机号', trigger: 'blur' },
  ],
}

function loadUserInfo() {
  const user = userStore.userInfo
  if (user) {
    form.nickname = user.nickname || ''
    form.email = user.email || ''
    form.phone = user.phone || ''
    form.avatar = user.avatar || ''
  }
}

function startEdit() {
  loadUserInfo()
  editing.value = true
}

function cancelEdit() {
  editing.value = false
}

async function handleSave() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    await userStore.updateUserInfo({
      nickname: form.nickname || undefined,
      email: form.email || undefined,
      phone: form.phone || undefined,
      avatar: form.avatar || undefined,
    })
    ElMessage.success('个人信息已更新')
    editing.value = false
  } catch {
    // error handled by interceptor
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  if (!userStore.userInfo) {
    userStore.fetchUserInfo()
  }
  loadUserInfo()
})
</script>

<template>
  <div class="profile-page">
    <el-card class="profile-card">
      <template #header>
        <div class="card-header">
          <span class="title">个人信息</span>
          <el-button v-if="!editing" type="primary" size="small" @click="startEdit">
            编辑
          </el-button>
          <template v-else>
            <el-button type="primary" size="small" :loading="loading" @click="handleSave">
              保存
            </el-button>
            <el-button size="small" @click="cancelEdit">
              取消
            </el-button>
          </template>
        </div>
      </template>

      <el-descriptions v-if="!editing" :column="1" border>
        <el-descriptions-item label="用户名">
          {{ userStore.userInfo?.username || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="昵称">
          {{ userStore.userInfo?.nickname || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="邮箱">
          {{ userStore.userInfo?.email || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="手机号">
          {{ userStore.userInfo?.phone || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="头像">
          <el-avatar
            v-if="userStore.userInfo?.avatar"
            :src="userStore.userInfo.avatar"
            :size="64"
          />
          <span v-else>未设置</span>
        </el-descriptions-item>
        <el-descriptions-item label="角色">
          <el-tag :type="userStore.isAdmin ? 'danger' : 'info'" size="small">
            {{ userStore.isAdmin ? '管理员' : '普通用户' }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="注册时间">
          {{ formatDate(userStore.userInfo?.createTime) }}
        </el-descriptions-item>
      </el-descriptions>

      <el-form v-else ref="formRef" :model="form" :rules="rules" label-width="80px" style="max-width: 500px;">
        <el-form-item label="用户名">
          <el-input :model-value="userStore.userInfo?.username" disabled />
          <div class="form-tip">用户名不可修改</div>
        </el-form-item>
        <el-form-item label="昵称" prop="nickname">
          <el-input v-model="form.nickname" placeholder="请输入昵称" maxlength="50" show-word-limit />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="form.email" placeholder="请输入邮箱" />
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="form.phone" placeholder="请输入手机号" maxlength="11" />
        </el-form-item>
        <el-form-item label="头像" prop="avatar">
          <el-input v-model="form.avatar" placeholder="请输入头像 URL" />
          <div class="form-tip">输入头像图片的 URL 地址</div>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<style scoped>
.profile-page {
  max-width: 800px;
  margin: 0 auto;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.card-header .title {
  font-size: 18px;
  font-weight: 600;
}

.form-tip {
  font-size: 12px;
  color: #999;
  margin-top: 4px;
}
</style>
