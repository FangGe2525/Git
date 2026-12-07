<template>
  <el-container class="layout">
    <el-aside v-if="!isNarrow" width="200px" class="aside">
      <div class="logo">物业工单通</div>
      <el-menu :default-active="activeMenu" router class="menu">
        <el-menu-item v-for="item in MENUS" :key="item.path" :index="item.path">
          {{ item.label }}
        </el-menu-item>
      </el-menu>
    </el-aside>

    <el-container class="body">
      <el-header class="header">
        <div class="head-left">
          <el-button v-if="isNarrow" class="menu-btn" text @click="drawer = true">☰</el-button>
          <div class="title">工单管理</div>
        </div>
        <div class="user">
          <el-popover placement="bottom-end" :width="340" trigger="click" @show="loadNotices">
            <template #reference>
              <el-badge :value="unread" :hidden="unread === 0" :max="99" class="bell">
                <span class="bell-icon" title="消息通知">🔔</span>
              </el-badge>
            </template>
            <div class="notice-head">
              <span>未读消息</span>
              <el-button v-if="unread > 0" link type="primary" size="small" @click="onReadAll">
                全部已读
              </el-button>
            </div>
            <div v-if="!notices.length" class="notice-empty">暂无未读消息</div>
            <div v-for="n in notices" :key="n.id" class="notice-item" @click="openNotice(n)">
              <div class="notice-title">{{ n.title }}</div>
              <div v-if="n.content" class="notice-content">{{ n.content }}</div>
              <div class="notice-time">{{ n.createdAt }}</div>
            </div>
          </el-popover>
          <span class="name">{{ auth.user?.realName }}</span>
          <el-tag class="role-tag" size="small" type="info">{{ auth.roleLabel }}</el-tag>
          <el-button link type="primary" @click="onLogout">退出</el-button>
        </div>
      </el-header>

      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>

    <el-drawer v-model="drawer" direction="ltr" size="220px" :with-header="false" class="menu-drawer">
      <div class="logo">物业工单通</div>
      <el-menu :default-active="activeMenu" router class="menu" @select="drawer = false">
        <el-menu-item v-for="item in MENUS" :key="item.path" :index="item.path">
          {{ item.label }}
        </el-menu-item>
      </el-menu>
    </el-drawer>
  </el-container>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../stores/auth'
import {
  getUnreadCount,
  listNotifications,
  markAllNotificationsRead,
  markNotificationRead
} from '../api/notification'
import { subscribeNotifications } from '../utils/sse'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

const activeMenu = computed(() => route.path)

const MENUS = [
  { path: '/tickets', label: '工单中心' },
  { path: '/reviews', label: '评价与回访' },
  { path: '/users', label: '账号管理' },
  { path: '/settings', label: '基础配置' },
  { path: '/qrcodes', label: '点位二维码' }
]

const isNarrow = ref(false)
const drawer = ref(false)

function syncLayout() {
  isNarrow.value = window.innerWidth <= 900
  if (!isNarrow.value) {
    drawer.value = false
  }
}

const unread = ref(0)
const notices = ref<any[]>([])
let stopSse: (() => void) | null = null

async function loadUnread() {
  try {
    const res: any = await getUnreadCount()
    unread.value = Number(res.data || 0)
  } catch {
    // 静默失败
  }
}

async function loadNotices() {
  try {
    const res: any = await listNotifications({ page: 1, size: 8, unreadOnly: true })
    notices.value = res.data.records || []
  } catch {
    notices.value = []
  }
}

async function openNotice(n: any) {
  try {
    await markNotificationRead(n.id)
  } catch {
    // 标记失败不阻塞跳转
  }
  await loadUnread()
  notices.value = notices.value.filter((item) => item.id !== n.id)
  if (n.ticketId) {
    router.push({ path: '/tickets', query: { ticketId: String(n.ticketId) } })
  }
}

async function onReadAll() {
  await markAllNotificationsRead()
  unread.value = 0
  notices.value = []
}

function onLogout() {
  auth.logout()
  router.replace('/login')
}

onMounted(() => {
  syncLayout()
  window.addEventListener('resize', syncLayout)
  loadUnread()
  stopSse = subscribeNotifications(auth.token, (payload) => {
    if (payload?.unreadCount != null) {
      unread.value = Number(payload.unreadCount)
    }
    if (payload?.title) {
      ElMessage.info(payload.title)
    }
    loadNotices()
  })
})

onUnmounted(() => {
  window.removeEventListener('resize', syncLayout)
  stopSse?.()
  stopSse = null
})
</script>

<style scoped>
.layout {
  height: 100vh;
  overflow: hidden;
}

.body {
  min-width: 0;
}

.aside {
  background: #1f2d3d;
  color: #fff;
  flex-shrink: 0;
}

.logo {
  height: 56px;
  line-height: 56px;
  text-align: center;
  font-size: 16px;
  font-weight: 600;
  letter-spacing: 1px;
  color: #fff;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
}

.menu {
  border-right: none;
  background: transparent;
}

.menu :deep(.el-menu-item) {
  color: #bfcbd9;
}

.menu :deep(.el-menu-item.is-active) {
  color: #fff;
  background: #1677ff;
}

.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  background: #fff;
  border-bottom: 1px solid #e4e7ed;
  flex-shrink: 0;
}

.head-left {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.menu-btn {
  font-size: 18px;
  padding: 4px 8px;
}

.title {
  font-size: 16px;
  font-weight: 600;
}

.user {
  display: flex;
  align-items: center;
  gap: 10px;
}

.bell {
  cursor: pointer;
}

.bell-icon {
  font-size: 18px;
  line-height: 1;
}

.name {
  font-size: 14px;
}

.notice-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 6px;
  border-bottom: 1px solid #f0f2f5;
  font-size: 13px;
  color: #909399;
}

.notice-empty {
  padding: 16px 0;
  text-align: center;
  font-size: 13px;
  color: #c0c4cc;
}

.notice-item {
  padding: 10px 0;
  border-bottom: 1px solid #f5f7fa;
  cursor: pointer;
}

.notice-item:last-child {
  border-bottom: none;
}

.notice-title {
  font-size: 14px;
  font-weight: 500;
  color: #303133;
}

.notice-content {
  margin-top: 4px;
  font-size: 13px;
  color: #606266;
  line-height: 1.4;
}

.notice-time {
  margin-top: 4px;
  font-size: 12px;
  color: #c0c4cc;
}

.main {
  padding: 16px;
  overflow: auto;
  min-width: 0;
}

@media (max-width: 900px) {
  .main {
    padding: 12px;
  }

  .header {
    padding: 0 12px;
  }

  .name,
  .role-tag {
    display: none;
  }
}

@media (max-width: 480px) {
  .title {
    font-size: 14px;
  }

  .user {
    gap: 6px;
  }
}

:global(.menu-drawer .el-drawer__body) {
  padding: 0;
  background: #1f2d3d;
}

:global(.menu-drawer .logo) {
  color: #fff;
}
</style>
