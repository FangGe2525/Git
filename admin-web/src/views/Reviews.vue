<template>
  <div>
    <el-row :gutter="12" class="stats">
      <el-col :span="8">
        <el-card shadow="never">
          <div class="stat-label">累计评价</div>
          <div class="stat-value">{{ stats.total }}</div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card shadow="never">
          <div class="stat-label">综合均分</div>
          <div class="stat-value score">{{ stats.avgScore }}</div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card shadow="never">
          <div class="stat-label">待回访（低分）</div>
          <div class="stat-value warn">{{ stats.pendingFollowUp }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="never">
      <div class="toolbar">
        <el-checkbox v-model="onlyPending" @change="onSearch">仅看低分待回访</el-checkbox>
        <span class="tip">综合分 ≤ 2 自动进入回访队列，回访后自动关闭</span>
      </div>

      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column prop="ticketNo" label="单号" width="150" />
        <el-table-column label="位置" width="140">
          <template #default="{ row }">{{ row.location || '-' }}</template>
        </el-table-column>
        <el-table-column label="业主" width="90">
          <template #default="{ row }">{{ row.ownerName || '-' }}</template>
        </el-table-column>
        <el-table-column label="维修工" width="90">
          <template #default="{ row }">{{ row.workerName || '-' }}</template>
        </el-table-column>
        <el-table-column label="评分（响应/质量/态度）" width="175">
          <template #default="{ row }">
            {{ row.speedScore }} / {{ row.qualityScore }} / {{ row.attitudeScore }}
          </template>
        </el-table-column>
        <el-table-column label="均分" width="80">
          <template #default="{ row }">
            <span :class="['avg', row.avgScore <= 2 ? 'low' : '']">{{ row.avgScore }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="comment" label="评价内容" min-width="220" show-overflow-tooltip />
        <el-table-column label="回访" width="220">
          <template #default="{ row }">
            <el-tag v-if="row.needsFollowUp" type="warning" size="small">待回访</el-tag>
            <span v-else-if="row.followUp" class="follow-text" :title="row.followUp">
              {{ row.followUp }}
            </span>
            <span v-else class="muted">未回访</span>
          </template>
        </el-table-column>
        <el-table-column label="评价时间" width="150">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="onFollowUp(row)">
              {{ row.needsFollowUp ? '回访' : '补充回访' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        class="pager"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next"
        @current-change="load"
        @size-change="onSearch"
      />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { followUpReview, listReviews, reviewStats } from '../api/review'
import { formatTime } from '../utils/dict'

const rows = ref<any[]>([])
const total = ref(0)
const loading = ref(false)
const onlyPending = ref(false)

const stats = reactive({
  total: 0,
  avgSpeed: 0,
  avgQuality: 0,
  avgAttitude: 0,
  avgScore: 0,
  pendingFollowUp: 0
})

const query = reactive({ page: 1, size: 10 })

async function load() {
  loading.value = true
  try {
    const params: Record<string, unknown> = { page: query.page, size: query.size }
    if (onlyPending.value) params.needsFollowUp = true
    const res: any = await listReviews(params)
    rows.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

async function loadStats() {
  const res: any = await reviewStats()
  Object.assign(stats, res.data)
}

function onSearch() {
  query.page = 1
  load()
}

async function onFollowUp(row: any) {
  const result = await ElMessageBox.prompt('记录本次回访结果（业主反馈、处理措施）', '客服回访', {
    inputType: 'textarea',
    inputPlaceholder: '如：已电话致电业主致歉，安排师傅次日上门复检',
    inputValidator: (v: string) => (v && v.trim() ? true : '请填写回访内容')
  }).catch(() => null)
  if (!result?.value) return
  await followUpReview(row.id, result.value.trim())
  ElMessage.success('回访已记录')
  await Promise.all([load(), loadStats()])
}

onMounted(async () => {
  await Promise.all([load(), loadStats()])
})
</script>

<style scoped>
.stats {
  margin-bottom: 12px;
}

.stat-label {
  font-size: 13px;
  color: #909399;
}

.stat-value {
  margin-top: 8px;
  font-size: 26px;
  font-weight: 600;
  color: #303133;
}

.stat-value.score {
  color: #e6a23c;
}

.stat-value.warn {
  color: #f56c6c;
}

.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}

.tip {
  font-size: 12px;
  color: #909399;
}

.avg {
  font-weight: 600;
  color: #303133;
}

.avg.low {
  color: #f56c6c;
}

.follow-text {
  display: inline-block;
  max-width: 200px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  vertical-align: middle;
  color: #606266;
  font-size: 13px;
}

.muted {
  color: #c0c4cc;
  font-size: 13px;
}

.pager {
  margin-top: 16px;
  justify-content: flex-end;
}
</style>
