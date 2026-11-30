<template>
  <div class="page">
    <van-nav-bar title="工单详情" left-text="返回" left-arrow @click-left="router.back()">
      <template #right>
        <span class="account">{{ auth.displayName }}·{{ roleText }}</span>
      </template>
    </van-nav-bar>

    <template v-if="ticket">
      <div class="head">
        <div class="row">
          <span class="no">{{ ticket.ticketNo }}</span>
          <van-tag :type="STATUS_TYPE[ticket.status]">{{ STATUS_LABEL[ticket.status] }}</van-tag>
        </div>
        <div class="desc">{{ ticket.description }}</div>
        <div class="tags">
          <van-tag v-if="ticket.priority === 'HIGH'" type="danger" plain>紧急</van-tag>
          <van-tag v-if="ticket.category" plain>{{ ticket.category }}</van-tag>
          <van-tag v-if="ticket.problemType" plain>{{ ticket.problemType }}</van-tag>
          <van-tag type="default" plain>{{ SOURCE_LABEL[ticket.source] }}</van-tag>
        </div>
      </div>

      <van-cell-group inset class="section" title="报修信息">
        <van-cell title="位置" :value="locationText" />
        <van-cell v-if="ticket.locationDetail" title="具体位置" :value="ticket.locationDetail" />
        <van-cell title="报修人" :value="ticket.reporterName || '-'" />
        <van-cell title="报修时间" :value="formatTime(ticket.createdAt)" />
        <van-cell v-if="ticket.feeAmount" title="维修费用" :value="`¥${ticket.feeAmount}`" />
        <van-cell v-if="ticket.reworkCount" title="返修次数" :value="`${ticket.reworkCount} 次`" />
      </van-cell-group>

      <van-cell-group v-if="ticket.mediaUrls?.length" inset class="section" title="报修照片">
        <div class="images">
          <van-image
            v-for="(url, i) in ticket.mediaUrls"
            :key="i"
            :src="url"
            width="88"
            height="88"
            fit="cover"
            radius="6"
            @click="preview(i)"
          />
        </div>
      </van-cell-group>

      <van-cell-group v-if="ticket.finishMediaUrls?.length" inset class="section" title="完工照片">
        <div class="images">
          <van-image
            v-for="(url, i) in ticket.finishMediaUrls"
            :key="i"
            :src="url"
            width="88"
            height="88"
            fit="cover"
            radius="6"
            @click="previewFinish(i)"
          />
        </div>
      </van-cell-group>

      <van-cell-group v-if="review" inset class="section" title="我的评价">
        <div class="review">
          <div v-for="row in reviewScoreRows" :key="row.label" class="review-row">
            <span class="review-label">{{ row.label }}</span>
            <van-rate :model-value="row.value" readonly size="16" color="#ffd21e" void-color="#ebedf0" />
          </div>
          <div v-if="review.comment" class="review-comment">{{ review.comment }}</div>
          <div v-if="review.followUp" class="review-follow">客服回访：{{ review.followUp }}</div>
          <div class="review-time">{{ formatTime(review.createdAt) }}</div>
        </div>
      </van-cell-group>

      <van-cell-group inset class="section" title="进度">
        <div class="timeline">
          <div v-for="log in logs" :key="log.id" class="item">
            <div class="dot" />
            <div class="content">
              <div class="line1">
                <span class="action">{{ log.actionLabel }}</span>
                <span class="time">{{ formatTime(log.createdAt) }}</span>
              </div>
              <div class="line2">
                <span v-if="log.fromStatus" class="flow">
                  {{ STATUS_LABEL[log.fromStatus] }} → {{ STATUS_LABEL[log.toStatus] }}
                </span>
                <span class="op">{{ log.operatorName || '系统' }}</span>
              </div>
              <div v-if="log.remark" class="remark">{{ log.remark }}</div>
            </div>
          </div>
        </div>
      </van-cell-group>

      <div class="actions">
        <van-button v-if="canAccept" type="primary" block round :loading="acting" @click="act('accept')">
          接单
        </van-button>
        <van-button v-if="canStart" type="primary" block round :loading="acting" @click="act('start')">
          到场开始处理
        </van-button>
        <van-button v-if="canFinish" type="primary" block round @click="showFinish = true">
          完工提交
        </van-button>
        <van-button v-if="canConfirm" type="success" block round :loading="acting" @click="act('confirm')">
          确认完工
        </van-button>
        <van-button v-if="canReview" type="warning" block round @click="openReview">
          评价本次服务
        </van-button>
        <van-button v-if="canRework" type="warning" block round plain @click="onRework">
          申请返修
        </van-button>
        <van-button v-if="canReturn" block round plain @click="onReturn">退回工单</van-button>
        <van-button v-if="canUrge" block round plain size="small" @click="act('urge')">催办</van-button>
      </div>
    </template>

    <van-popup v-model:show="showFinish" position="bottom" round>
      <div class="popup">
        <h3>完工提交</h3>
        <van-field
          v-model="finishResult"
          type="textarea"
          rows="3"
          maxlength="500"
          show-word-limit
          placeholder="请填写维修结果，如：更换角阀，已试水无渗漏"
        />
        <van-field
          v-model="feeAmount"
          type="number"
          label="费用"
          placeholder="无偿维修可留空"
        />
        <div class="photo-block">
          <div class="photo-label">完工照片 <span class="required">*</span></div>
          <div class="photo-tip">拍摄维修后的现场，业主凭此确认完工，最多 6 张</div>
          <van-uploader
            v-model="finishFiles"
            :max-count="6"
            accept="image/*"
            capture="camera"
            :after-read="onFinishPhoto"
            @delete="onDeleteFinishPhoto"
          />
        </div>
        <van-button type="primary" block round :loading="acting" @click="onFinish">提交</van-button>
      </div>
    </van-popup>

    <van-popup v-model:show="showReason" position="bottom" round>
      <div class="popup">
        <h3>{{ reasonAction === 'rework' ? '申请返修' : '退回工单' }}</h3>
        <van-field
          v-model="reasonText"
          type="textarea"
          rows="3"
          maxlength="200"
          show-word-limit
          :placeholder="reasonAction === 'rework' ? '如：水管仍在渗水' : '如：缺少配件，需重新派单'"
        />
        <van-button type="primary" block round :loading="acting" @click="onSubmitReason">提交</van-button>
      </div>
    </van-popup>

    <van-popup v-model:show="showReview" position="bottom" round>
      <div class="popup">
        <h3>评价本次维修服务</h3>
        <div class="review-form">
          <div v-for="row in reviewFormRows" :key="row.key" class="review-row">
            <span class="review-label">{{ row.label }}</span>
            <van-rate v-model="reviewForm[row.key]" :count="5" size="22" color="#ffd21e" void-color="#ebedf0" />
          </div>
        </div>
        <van-field
          v-model="reviewComment"
          type="textarea"
          rows="3"
          maxlength="500"
          show-word-limit
          placeholder="说说哪里满意，或哪里需要改进（选填）"
        />
        <van-button type="primary" block round :loading="acting" @click="onSubmitReview">提交评价</van-button>
      </div>
    </van-popup>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showToast, showSuccessToast, showConfirmDialog, showImagePreview } from 'vant'
import {
  acceptTicket,
  confirmTicket,
  finishTicket,
  getTicket,
  returnTicket,
  reworkTicket,
  startTicket,
  uploadFile,
  urgeTicket
} from '../api/ticket'
import { compressImage } from '../utils/image'
import { submitReview } from '../api/review'
import { subscribeNotifications } from '../utils/sse'
import { useAuthStore } from '../stores/auth'
import { SOURCE_LABEL, STATUS_LABEL, STATUS_TYPE, formatTime } from '../utils/status'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

// 顶部显示当前登录身份，避免多标签页切换账号时看错
const roleText = computed(() => {
  const map: Record<string, string> = { OWNER: '业主', WORKER: '维修工', CS: '客服', COMMUNITY: '社区' }
  return map[auth.role] || ''
})

const detail = ref<any>(null)
const acting = ref(false)
const showFinish = ref(false)
const finishResult = ref('')
const feeAmount = ref('')
const finishFiles = ref<any[]>([])

const showReview = ref(false)
const reviewComment = ref('')
const reviewForm = reactive({ speed: 5, quality: 5, attitude: 5 })

const review = computed(() => detail.value?.review)
const reviewScoreRows = computed(() => {
  if (!review.value) return []
  return [
    { label: '响应速度', value: review.value.speedScore },
    { label: '维修质量', value: review.value.qualityScore },
    { label: '服务态度', value: review.value.attitudeScore }
  ]
})
const reviewFormRows = [
  { key: 'speed' as const, label: '响应速度' },
  { key: 'quality' as const, label: '维修质量' },
  { key: 'attitude' as const, label: '服务态度' }
]

const ticket = computed(() => detail.value?.ticket)
const logs = computed(() => detail.value?.logs || [])

const locationText = computed(() => {
  const t = ticket.value
  if (!t) return ''
  return [t.building, t.unit && `${t.unit}单元`, t.room && `${t.room}室`].filter(Boolean).join(' ') || '-'
})

const isAssignedWorker = computed(
  () => auth.isWorker && ticket.value?.assignedWorkerId === auth.userId
)
const isTicketOwner = computed(() => ticket.value?.ownerId === auth.userId)
const isTerminal = computed(() => ['COMPLETED', 'CANCELED'].includes(ticket.value?.status))

const canAccept = computed(() => isAssignedWorker.value && ticket.value?.status === 'PENDING')
const canStart = computed(() => isAssignedWorker.value && ticket.value?.status === 'ACCEPTED')
const canFinish = computed(() => isAssignedWorker.value && ticket.value?.status === 'REPAIRING')
const canConfirm = computed(
  () => (isTicketOwner.value || auth.isStaff) && ticket.value?.status === 'VERIFYING'
)
const canRework = computed(
  () => (isTicketOwner.value || auth.isStaff) && ticket.value?.status === 'VERIFYING'
)
const canReview = computed(
  () => isTicketOwner.value && ticket.value?.status === 'COMPLETED' && !review.value
)
const canReturn = computed(
  () => isAssignedWorker.value && ['ACCEPTED', 'REPAIRING'].includes(ticket.value?.status)
)
const canUrge = computed(() => !!ticket.value && !isTerminal.value)

async function load() {
  const res: any = await getTicket(route.params.id as string)
  detail.value = res.data
}

async function act(type: 'accept' | 'start' | 'confirm' | 'urge') {
  acting.value = true
  try {
    const id = route.params.id as string
    if (type === 'accept') await acceptTicket(id)
    if (type === 'start') await startTicket(id)
    if (type === 'confirm') await confirmTicket(id)
    if (type === 'urge') await urgeTicket(id)
    showSuccessToast('操作成功')
    await load()
    // 业主确认完工后顺势邀请评价
    if (type === 'confirm' && canReview.value) {
      openReview()
    }
  } catch {
    // 统一提示
  } finally {
    acting.value = false
  }
}

async function onFinishPhoto(item: any) {
  item.status = 'uploading'
  item.message = '上传中'
  try {
    const compressed = await compressImage(item.file)
    const res: any = await uploadFile(compressed)
    item.url = res.data.url
    item.status = 'done'
    item.message = ''
  } catch {
    item.status = 'failed'
    item.message = '上传失败'
  }
}

function onDeleteFinishPhoto(item: any) {
  if (item?.url) {
    finishFiles.value = finishFiles.value.filter((f) => f !== item)
  }
}

async function onFinish() {
  if (!finishResult.value.trim()) {
    showToast('请填写维修结果')
    return
  }
  if (finishFiles.value.some((f) => f.status === 'uploading')) {
    showToast('照片还在上传，请稍候')
    return
  }
  const photos = finishFiles.value.filter((f) => f.url).map((f) => f.url)
  if (photos.length === 0) {
    showToast('请至少拍摄一张完工照片')
    return
  }
  acting.value = true
  try {
    const fee = feeAmount.value ? Number(feeAmount.value) : undefined
    await finishTicket(route.params.id as string, finishResult.value.trim(), photos, fee)
    showFinish.value = false
    finishFiles.value = []
    finishResult.value = ''
    feeAmount.value = ''
    showSuccessToast('已提交，等待业主确认')
    await load()
  } catch {
    // 统一提示
  } finally {
    acting.value = false
  }
}

const showReason = ref(false)
const reasonText = ref('')
const reasonAction = ref<'rework' | 'return'>('rework')

function onRework() {
  reasonAction.value = 'rework'
  reasonText.value = ''
  showReason.value = true
}

function onReturn() {
  reasonAction.value = 'return'
  reasonText.value = ''
  showReason.value = true
}

async function onSubmitReason() {
  if (!reasonText.value.trim()) {
    showToast('请填写原因')
    return
  }
  acting.value = true
  try {
    const reason = reasonText.value.trim()
    if (reasonAction.value === 'rework') {
      await reworkTicket(route.params.id as string, reason)
    } else {
      await returnTicket(route.params.id as string, reason)
    }
    showReason.value = false
    showSuccessToast(reasonAction.value === 'rework' ? '已申请返修' : '已退回')
    await load()
  } catch {
    // 统一提示
  } finally {
    acting.value = false
  }
}

function preview(index: number) {
  showImagePreview({ images: ticket.value.mediaUrls, startPosition: index })
}

function previewFinish(index: number) {
  showImagePreview({ images: ticket.value.finishMediaUrls, startPosition: index })
}

function openReview() {
  reviewForm.speed = 5
  reviewForm.quality = 5
  reviewForm.attitude = 5
  reviewComment.value = ''
  showReview.value = true
}

async function onSubmitReview() {
  acting.value = true
  try {
    await submitReview(route.params.id as string, {
      speedScore: reviewForm.speed,
      qualityScore: reviewForm.quality,
      attitudeScore: reviewForm.attitude,
      comment: reviewComment.value.trim() || undefined
    })
    showReview.value = false
    showSuccessToast('评价已提交')
    await load()
  } catch {
    // 统一提示
  } finally {
    acting.value = false
  }
}

let stopSse: (() => void) | null = null

onMounted(() => {
  load()
  stopSse = subscribeNotifications(auth.token, (payload) => {
    if (payload?.ticketId && String(payload.ticketId) === String(route.params.id)) {
      load()
    }
  })
})

onUnmounted(() => {
  stopSse?.()
  stopSse = null
})
</script>

<style scoped>
.head {
  background: #fff;
  padding: 16px;
}

.account {
  font-size: 12px;
  color: #969799;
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
  margin: 10px 0;
  font-size: 16px;
  line-height: 1.6;
}

.tags {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

.images {
  display: flex;
  gap: 8px;
  padding: 12px 16px;
  flex-wrap: wrap;
}

.timeline {
  padding: 16px;
}

.item {
  display: flex;
  gap: 10px;
  padding-bottom: 18px;
  position: relative;
}

.item::before {
  content: '';
  position: absolute;
  left: 4px;
  top: 14px;
  bottom: 0;
  width: 1px;
  background: #ebedf0;
}

.item:last-child::before {
  display: none;
}

.dot {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: var(--brand);
  margin-top: 5px;
  flex-shrink: 0;
}

.content {
  flex: 1;
}

.line1 {
  display: flex;
  justify-content: space-between;
  font-size: 14px;
}

.action {
  font-weight: 600;
}

.time {
  color: #c8c9cc;
  font-size: 12px;
}

.line2 {
  margin-top: 4px;
  font-size: 12px;
  color: #969799;
  display: flex;
  gap: 8px;
}

.remark {
  margin-top: 6px;
  font-size: 13px;
  color: #646566;
  background: #f7f8fa;
  padding: 8px 10px;
  border-radius: 6px;
  line-height: 1.5;
}

.review {
  padding: 12px 16px;
}

.review-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 4px 0;
  font-size: 14px;
}

.review-label {
  color: #646566;
}

.review-comment {
  margin-top: 8px;
  font-size: 14px;
  color: #323233;
  line-height: 1.5;
  background: #f7f8fa;
  padding: 8px 10px;
  border-radius: 6px;
}

.review-follow {
  margin-top: 8px;
  font-size: 13px;
  color: #1989fa;
}

.review-time {
  margin-top: 8px;
  font-size: 12px;
  color: #c8c9cc;
}

.review-form {
  padding: 4px 0 12px;
}

.actions {
  margin: 16px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.popup {
  padding: 20px 16px 28px;
}

.popup h3 {
  margin: 0 0 12px;
  font-size: 16px;
  text-align: center;
}

.photo-block {
  padding: 12px 0 16px;
}

.photo-label {
  font-size: 14px;
  color: #323233;
  margin-bottom: 4px;
}

.required {
  color: #ee0a24;
}

.photo-tip {
  font-size: 12px;
  color: #969799;
  margin-bottom: 10px;
}
</style>
