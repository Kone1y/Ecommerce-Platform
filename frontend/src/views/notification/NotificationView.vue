<script setup lang="ts">
import { ref, onMounted } from 'vue'
import {
  getNotifications,
  markNotificationRead,
  markAllNotificationsRead,
} from '@/api/notification'
import { useNotificationStore } from '@/stores/notification'
import { ElMessage } from 'element-plus'
import type { NotificationVO } from '@/types/api'
import { formatDateTime } from '@/utils/format'

const notificationStore = useNotificationStore()

const notifications = ref<NotificationVO[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)

function getNotificationTypeText(type: string): string {
  const map: Record<string, string> = {
    ORDER: '订单',
    SYSTEM: '系统',
    PROMOTION: '促销',
  }
  return map[type] || '通知'
}

function getTypeTag(type: string): '' | 'success' | 'warning' | 'info' | 'danger' {
  const map: Record<string, '' | 'success' | 'warning' | 'info' | 'danger'> = {
    ORDER: '',
    SYSTEM: 'warning',
    PROMOTION: 'success',
  }
  return map[type] ?? 'info'
}

async function fetchNotifications() {
  loading.value = true
  try {
    const res: any = await getNotifications(pageNum.value, pageSize.value)
    notifications.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch {
  } finally {
    loading.value = false
  }
}

async function handleMarkRead(notification: NotificationVO) {
  if (notification.isRead === 1) return

  try {
    await markNotificationRead(notification.id)
    notification.isRead = 1
    await notificationStore.fetchUnreadCount()
  } catch {
  }
}

async function handleMarkAllRead() {
  try {
    await markAllNotificationsRead()
    notifications.value.forEach((n) => {
      n.isRead = 1
    })
    notificationStore.clearUnread()
    ElMessage.success('已全部标记为已读')
  } catch {
  }
}

function handlePageChange(page: number) {
  pageNum.value = page
  fetchNotifications()
}

onMounted(() => {
  fetchNotifications()
})
</script>

<template>
  <div class="notification-page">
    <div class="page-header">
      <h2>消息通知</h2>
      <el-button
        type="primary"
        plain
        size="small"
        :disabled="notificationStore.unreadCount === 0"
        @click="handleMarkAllRead"
      >
        全部已读
      </el-button>
    </div>

    <div v-loading="loading" class="notification-list">
      <el-empty v-if="!loading && notifications.length === 0" description="暂无消息" />

      <div
        v-for="item in notifications"
        :key="item.id"
        class="notification-item"
        :class="{ unread: item.isRead === 0 }"
        @click="handleMarkRead(item)"
      >
        <div class="notification-left">
          <el-tag :type="getTypeTag(item.type)" size="small" class="type-tag">
            {{ getNotificationTypeText(item.type) }}
          </el-tag>
          <div class="notification-body">
            <div class="notification-title">{{ item.title }}</div>
            <div class="notification-content">{{ item.content }}</div>
          </div>
        </div>
        <div class="notification-right">
          <span v-if="item.isRead === 0" class="unread-dot" />
          <span class="notification-time">{{ formatDateTime(item.createTime) }}</span>
        </div>
      </div>
    </div>

    <div v-if="total > pageSize" class="pagination-wrapper">
      <el-pagination
        :current-page="pageNum"
        :page-size="pageSize"
        :total="total"
        layout="prev, pager, next"
        @current-change="handlePageChange"
      />
    </div>
  </div>
</template>

<style scoped>
.notification-page {
  max-width: 800px;
  margin: 0 auto;
}

.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 20px;
}

.page-header h2 {
  font-size: 20px;
  font-weight: 600;
}

.notification-list {
  display: flex;
  flex-direction: column;
  gap: 1px;
  background: #ebeef5;
  border-radius: 8px;
  overflow: hidden;
}

.notification-item {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding: 16px;
  background: #fff;
  cursor: pointer;
  transition: background 0.2s;
}

.notification-item:hover {
  background: #f5f7fa;
}

.notification-item.unread {
  background: #ecf5ff;
}

.notification-item.unread:hover {
  background: #d9ecff;
}

.notification-left {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  flex: 1;
  min-width: 0;
}

.type-tag {
  flex-shrink: 0;
  margin-top: 2px;
}

.notification-body {
  flex: 1;
  min-width: 0;
}

.notification-title {
  font-size: 15px;
  font-weight: 500;
  color: #303133;
  margin-bottom: 4px;
}

.notification-content {
  font-size: 13px;
  color: #909399;
  line-height: 1.5;
  overflow: hidden;
  text-overflow: ellipsis;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.notification-right {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 8px;
  flex-shrink: 0;
}

.unread-dot {
  width: 8px;
  height: 8px;
  background: #409eff;
  border-radius: 50%;
}

.notification-time {
  font-size: 12px;
  color: #c0c4cc;
  white-space: nowrap;
}

.pagination-wrapper {
  display: flex;
  justify-content: center;
  margin-top: 20px;
}
</style>
