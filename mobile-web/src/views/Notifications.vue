<template>
  <div class="page">
    <van-nav-bar title="消息通知" left-text="返回" left-arrow @click-left="router.back()" />

    <div class="bar">
      <span class="count">未读 {{ unread }} 条</span>
      <span v-if="unread > 0" class="read-all" @click="onReadAll">全部已读</span>
    </div>

    <van-pull-refresh v-model="refreshing" @refresh="onRefresh">
      <van-list
        v-model:loading="loading"
        :finished="finished"
        finished-text="没有更多了"
        @load="onLoad"
      >
        <div
          v-for="item in list"
          :key="item.id"
          class="item"
          :class="{ unread: !item.read }"
          @click="openItem(item)"
        >
          <div class="head">
            <span class="dot" v-if="!item.read" />
            <span class="title">{{ item.title }}</span>
            <span class="time">{{ formatTime(item.createdAt) }}</span>
          </div>
          <div v-if="item.content" class="content">{{ item.content }}</div>
          <div class="foot">
            <van-tag plain size="medium">{{ item.typeLabel || '通知' }}</van-tag>
            <span v-if="item.ticketNo" class="no">{{ item.ticketNo }}</span>
          </div>
        </div>
      </van-list>
    </van-pull-refresh>

    <van-empty v-if="!list.length && finished" description="暂无消息" />
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import {
  getUnreadCount,
  listNotifications,
  markAllNotificationsRead,
  markNotificationRead
} from '../api/notification'
import { formatTime } from '../utils/status'

const router = useRouter()

const list = ref<any[]>([])
const loading = ref(false)
const finished = ref(false)
const refreshing = ref(false)
const page = ref(1)
const size = 15
const unread = ref(0)

async function loadUnread() {
  try {
    const res: any = await getUnreadCount()
    unread.value = Number(res.data || 0)
  } catch {
    // 静默失败
  }
}

async function onLoad() {
  loading.value = true
  try {
    const res: any = await listNotifications({ page: page.value, size })
    const records = res.data.records || []
    list.value = page.value === 1 ? records : list.value.concat(records)
    finished.value = page.value >= res.data.pages
    page.value += 1
  } catch {
    finished.value = true
  } finally {
    loading.value = false
    await loadUnread()
  }
}

async function onRefresh() {
  page.value = 1
  finished.value = false
  list.value = []
  refreshing.value = true
  try {
    await onLoad()
  } finally {
    refreshing.value = false
  }
}

async function openItem(item: any) {
  if (!item.read) {
    item.read = true
    try {
      await markNotificationRead(item.id)
      unread.value = Math.max(0, unread.value - 1)
    } catch {
      // 标记失败不阻塞跳转
    }
  }
  if (item.ticketId) {
    router.push(`/tickets/${item.ticketId}`)
  }
}

async function onReadAll() {
  await markAllNotificationsRead()
  list.value.forEach((n) => (n.read = true))
  unread.value = 0
}

onMounted(loadUnread)
</script>

<style scoped>
.bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 16px;
  background: #fff;
  border-bottom: 1px solid #f2f3f5;
}

.count {
  font-size: 13px;
  color: #969799;
}

.read-all {
  font-size: 13px;
  color: var(--brand);
}

.item {
  margin: 10px 12px;
  padding: 14px;
  background: #fff;
  border-radius: 10px;
}

.item.unread {
  border-left: 3px solid var(--brand);
}

.head {
  display: flex;
  align-items: center;
  gap: 6px;
}

.dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #ee0a24;
  flex-shrink: 0;
}

.title {
  flex: 1;
  font-size: 15px;
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.time {
  font-size: 12px;
  color: #c8c9cc;
  flex-shrink: 0;
}

.content {
  margin-top: 8px;
  font-size: 14px;
  line-height: 1.5;
  color: #646566;
}

.foot {
  margin-top: 10px;
  display: flex;
  align-items: center;
  gap: 8px;
}

.no {
  font-size: 12px;
  color: #c8c9cc;
  font-family: ui-monospace, monospace;
}
</style>
