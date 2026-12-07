<template>
  <div class="page">
    <van-nav-bar title="我的工单">
      <template #right>
        <van-badge :content="unread > 0 ? unread : ''" :max="99">
          <van-icon name="bell" size="20" @click="router.push('/notifications')" />
        </van-badge>
      </template>
    </van-nav-bar>

    <div class="me">
      <div class="avatar">{{ (auth.user?.realName || auth.user?.username || '?').slice(0, 1) }}</div>
      <div class="who">
        <div class="name">{{ auth.user?.realName || auth.user?.username }}</div>
        <div class="role">{{ roleLabel }}</div>
      </div>
      <span class="logout" @click="showPwd = true">修改密码</span>
      <span class="logout" @click="onLogout">退出</span>
    </div>

    <van-pull-refresh v-model="refreshing" @refresh="onRefresh">
      <van-list
        v-model:loading="loading"
        :finished="finished"
        finished-text="没有更多了"
        @load="onLoad"
      >
        <div v-for="t in list" :key="t.id" class="card" @click="router.push(`/tickets/${t.id}`)">
          <div class="row">
            <span class="no">{{ t.ticketNo }}</span>
            <van-tag :type="STATUS_TYPE[t.status]" plain>{{ STATUS_LABEL[t.status] }}</van-tag>
          </div>
          <div class="desc">{{ t.description }}</div>
          <div class="meta">
            <span>{{ locationText(t) }}</span>
            <span>{{ formatTime(t.createdAt) }}</span>
          </div>
          <div v-if="t.mediaUrls?.length" class="meta">
            <span>📷 {{ t.mediaUrls.length }} 张照片</span>
          </div>
        </div>
      </van-list>
    </van-pull-refresh>

    <van-empty v-if="!list.length && finished" description="还没有工单" />

    <div v-if="auth.isOwner" class="fab">
      <van-button type="primary" round icon="plus" @click="router.push('/report')">我要报修</van-button>
    </div>

    <van-popup v-model:show="showPwd" position="bottom" round>
      <div class="pwd-popup">
        <h3>修改密码</h3>
        <van-field v-model="oldPwd" type="password" label="原密码" placeholder="请输入原密码" />
        <van-field v-model="newPwd" type="password" label="新密码" placeholder="8-32 位，含字母数字" />
        <van-field v-model="confirmPwd" type="password" label="确认" placeholder="再次输入新密码" />
        <van-button type="primary" block round :loading="pwdSaving" @click="onChangePassword">
          保存
        </van-button>
      </div>
    </van-popup>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import { listTickets } from '../api/ticket'
import { getUnreadCount } from '../api/notification'
import { changePassword } from '../api/auth'
import { subscribeNotifications } from '../utils/sse'
import { useAuthStore } from '../stores/auth'
import { STATUS_LABEL, STATUS_TYPE, formatTime } from '../utils/status'

const router = useRouter()
const auth = useAuthStore()

const list = ref<any[]>([])
const loading = ref(false)
const finished = ref(false)
const refreshing = ref(false)
const page = ref(1)
const size = 10
const unread = ref(0)

const showPwd = ref(false)
const oldPwd = ref('')
const newPwd = ref('')
const confirmPwd = ref('')
const pwdSaving = ref(false)

let stopSse: (() => void) | null = null

const roleLabel = computed(() => {
  const map: Record<string, string> = {
    OWNER: '业主',
    WORKER: '维修工',
    CS: '物业客服',
    COMMUNITY: '社区工作人员'
  }
  return map[auth.role] || ''
})

function locationText(t: any) {
  return [t.building, t.unit && t.unit + '单元', t.room && t.room + '室'].filter(Boolean).join(' ') || '未填写位置'
}

async function onLoad() {
  loading.value = true
  try {
    const res: any = await listTickets({ page: page.value, size })
    const records = res.data.records || []
    list.value = page.value === 1 ? records : list.value.concat(records)
    finished.value = page.value >= res.data.pages
    page.value += 1
  } catch {
    finished.value = true
  } finally {
    loading.value = false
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

/** 收到推送后静默刷新首屏，避免打断正在加载的列表 */
async function refreshSilently() {
  if (loading.value) return
  page.value = 1
  finished.value = false
  await onLoad()
}

function onLogout() {
  auth.logout()
  router.replace('/login')
}

async function onChangePassword() {
  if (!oldPwd.value) {
    showToast('请输入原密码')
    return
  }
  if (!/^(?=.*[A-Za-z])(?=.*\d).{8,32}$/.test(newPwd.value)) {
    showToast('新密码需 8-32 位且包含字母和数字')
    return
  }
  if (newPwd.value !== confirmPwd.value) {
    showToast('两次输入的新密码不一致')
    return
  }
  pwdSaving.value = true
  try {
    await changePassword(oldPwd.value, newPwd.value)
    showToast('密码已修改')
    showPwd.value = false
    oldPwd.value = ''
    newPwd.value = ''
    confirmPwd.value = ''
  } catch {
    // 错误提示已由拦截器处理
  } finally {
    pwdSaving.value = false
  }
}

onMounted(async () => {
  try {
    const res: any = await getUnreadCount()
    unread.value = Number(res.data || 0)
  } catch {
    // 未登录或网络异常时静默失败
  }
  stopSse = subscribeNotifications(auth.token, (payload) => {
    if (payload?.unreadCount != null) {
      unread.value = Number(payload.unreadCount)
    }
    if (payload?.title) {
      showToast(payload.title)
    }
    refreshSilently()
  })
})

onUnmounted(() => {
  stopSse?.()
  stopSse = null
})
</script>

<style scoped>
.logout {
  font-size: 13px;
  color: #969799;
}

.me {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px;
  background: #fff;
}

.avatar {
  width: 44px;
  height: 44px;
  border-radius: 50%;
  background: var(--brand);
  color: #fff;
  text-align: center;
  line-height: 44px;
  font-size: 18px;
}

.who {
  flex: 1;
}

.name {
  font-size: 16px;
  font-weight: 600;
}

.role {
  font-size: 12px;
  color: #969799;
  margin-top: 2px;
}

.card {
  margin: 12px;
  padding: 14px;
  background: #fff;
  border-radius: 10px;
}

.row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.no {
  font-size: 13px;
  color: #969799;
  font-family: ui-monospace, monospace;
}

.desc {
  margin: 8px 0;
  font-size: 15px;
  line-height: 1.5;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.meta {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  color: #c8c9cc;
  margin-top: 4px;
}

.fab {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 24px;
  text-align: center;
}

.pwd-popup {
  padding: 20px 16px 28px;
}

.pwd-popup h3 {
  margin: 0 0 12px;
  font-size: 16px;
  text-align: center;
}
</style>
