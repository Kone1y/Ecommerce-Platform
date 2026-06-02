<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { useCartStore } from '@/stores/cart'
import { useNotificationStore } from '@/stores/notification'
import { Search, Bell } from '@element-plus/icons-vue'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()
const cartStore = useCartStore()
const notificationStore = useNotificationStore()

const searchKeyword = ref('')
const cartCount = ref(0)

const isLoggedIn = computed(() => userStore.isLoggedIn)
const isAdmin = computed(() => userStore.isAdmin)
const displayName = computed(() => userStore.username)
const unreadCount = computed(() => notificationStore.unreadCount)

onMounted(async () => {
  if (userStore.isLoggedIn) {
    notificationStore.connect()
    await cartStore.fetchCart()
    cartCount.value = cartStore.cartCount
  }
})

function handleSearch() {
  if (searchKeyword.value.trim()) {
    router.push({ path: '/search', query: { keyword: searchKeyword.value.trim() } })
  }
}

function goLogin() {
  router.push('/login')
}

function goProfile() {
  router.push('/user/profile')
}

function goAddresses() {
  router.push('/user/addresses')
}

function goCart() {
  router.push('/cart')
}

function goOrders() {
  router.push('/orders')
}

function goAdmin() {
  router.push('/admin')
}

function goNotifications() {
  router.push('/notifications')
}

function handleLogout() {
  notificationStore.disconnect()
  cartCount.value = 0
  userStore.logout()
  router.push('/')
}

function goSeckill() {
  router.push('/seckill')
}
</script>

<template>
  <div class="default-layout">
    <el-header class="header">
      <div class="header-content">
        <div class="logo" @click="router.push('/')">
          B2C 商城
        </div>

        <div class="search-bar">
          <el-input
            v-model="searchKeyword"
            placeholder="搜索商品..."
            :prefix-icon="Search"
            clearable
            @keyup.enter="handleSearch"
            size="large"
          />
        </div>

        <div class="header-actions">
          <template v-if="isLoggedIn">
            <el-badge :value="unreadCount" :hidden="unreadCount === 0" class="badge-item">
              <el-button text @click="goNotifications">
                <el-icon><Bell /></el-icon>
                消息
              </el-button>
            </el-badge>
            <el-badge :value="cartCount" :hidden="cartCount === 0" class="badge-item">
              <el-button text @click="goCart">购物车</el-button>
            </el-badge>
            <el-button text @click="goOrders">我的订单</el-button>
            <el-button text @click="goSeckill">秒杀</el-button>
            <el-dropdown @command="handleLogout">
              <span class="user-name">{{ displayName }} ▾</span>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item @click="goProfile">个人中心</el-dropdown-item>
                  <el-dropdown-item @click="goAddresses">地址管理</el-dropdown-item>
                  <el-dropdown-item v-if="isAdmin" @click="goAdmin">管理后台</el-dropdown-item>
                  <el-dropdown-item divided @click="handleLogout">退出登录</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
          <template v-else>
            <el-button type="primary" @click="goLogin">登录 / 注册</el-button>
          </template>
        </div>
      </div>
    </el-header>

    <el-main class="main-content">
      <router-view />
    </el-main>

    <el-footer class="footer">
      <p>B2C 电商平台 &copy; 2026 — 基于 Vue 3 + Spring Boot 3</p>
    </el-footer>
  </div>
</template>

<style scoped>
.default-layout {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

.header {
  background: #fff;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.08);
  position: sticky;
  top: 0;
  z-index: 100;
  height: 60px;
}

.header-content {
  max-width: 1200px;
  margin: 0 auto;
  display: flex;
  align-items: center;
  height: 100%;
  gap: 24px;
  padding: 0 20px;
}

.logo {
  font-size: 20px;
  font-weight: 700;
  color: #409eff;
  cursor: pointer;
  white-space: nowrap;
}

.search-bar {
  flex: 1;
  max-width: 480px;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  white-space: nowrap;
}

.badge-item {
  margin-right: 8px;
}

.user-name {
  cursor: pointer;
  font-size: 14px;
}

.main-content {
  flex: 1;
  padding: 20px;
  max-width: 1200px;
  width: 100%;
  margin: 0 auto;
  box-sizing: border-box;
}

.footer {
  background: #f5f5f5;
  text-align: center;
  color: #999;
  font-size: 13px;
  height: 60px;
  display: flex;
  align-items: center;
  justify-content: center;
}
</style>
