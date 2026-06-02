<script setup lang="ts">
import { ref, computed, onMounted, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { useCartStore } from '@/stores/cart'
import SearchBar from '@/components/SearchBar.vue'

const router = useRouter()
const userStore = useUserStore()
const cartStore = useCartStore()

const isLoggedIn = computed(() => userStore.isLoggedIn)
const isAdmin = computed(() => userStore.isAdmin)
const displayName = computed(() => userStore.username)
const unreadCount = ref(0) // Phase 4 中实现 WebSocket 后更新
const cartCount = ref(0)

/** Load cart count on login, clear on logout */
onMounted(async () => {
  if (userStore.isLoggedIn) {
    await cartStore.fetchCart()
    cartCount.value = cartStore.cartCount
  }
})

watch(() => userStore.isLoggedIn, async (loggedIn) => {
  if (loggedIn) {
    await cartStore.fetchCart()
    cartCount.value = cartStore.cartCount
  } else {
    cartCount.value = 0
  }
})

watch(() => cartStore.cartCount, (val) => {
  cartCount.value = val
})

function goLogin() {
  router.push('/login')
}

function goProfile() {
  router.push('/user/profile')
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
  userStore.logout()
  router.push('/')
}

function goSeckill() {
  router.push('/seckill')
}
</script>

<template>
  <div class="default-layout">
    <!-- 顶部导航 -->
    <el-header class="header">
      <div class="header-content">
        <div class="logo" @click="router.push('/')">
          B2C 商城
        </div>

        <SearchBar />

        <div class="header-actions">
          <template v-if="isLoggedIn">
            <el-badge :value="unreadCount" :hidden="unreadCount === 0" class="badge-item">
              <el-button text @click="goNotifications">消息</el-button>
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

    <!-- 主内容区 -->
    <el-main class="main-content">
      <router-view />
    </el-main>

    <!-- 底部 -->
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
