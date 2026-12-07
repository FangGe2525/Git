<template>
  <div>
    <el-card shadow="never" class="system-card">
      <div class="sys-row">
        <div class="sys-info">
          <div class="sys-title">自动派单</div>
          <div class="sys-tip">建单后按技能匹配 + 维修工当前负载最低自动指派；没有匹配技能时保持待派单，转人工。</div>
        </div>
        <el-switch v-model="system.dispatchAutoEnabled" @change="saveSystem" />
      </div>
      <el-divider />
      <div class="sys-row">
        <div class="sys-info">
          <div class="sys-title">AI 智能分类</div>
          <div class="sys-tip" v-if="system.aiConfigured">
            已配置：{{ system.aiModel }}。业主未填分类/问题类型时由 AI 补全，失败自动回退人工派单。
          </div>
          <div class="sys-tip warning" v-else>
            未配置 DeepSeek API Key（DEEPSEEK_API_KEY），AI 分类暂不可用；自动派单规则不受影响。
          </div>
        </div>
        <el-switch
          v-model="system.aiEnabled"
          :disabled="!system.aiConfigured"
          @change="saveSystem"
        />
      </div>
      <div class="qr-tip">二维码报修入口：{{ system.qrBaseUrl }}（由 QR_BASE_URL 配置，部署时改为公网地址）</div>
    </el-card>

    <el-card shadow="never">
      <el-tabs v-model="activeType" @tab-change="load">
        <el-tab-pane v-for="t in TYPES" :key="t.value" :label="t.label" :name="t.value" />
      </el-tabs>

      <div class="toolbar">
        <el-input
          v-model="newValue"
          :placeholder="`新增${currentLabel}，如 ${placeholderOf(activeType)}`"
          style="width: 260px"
          maxlength="50"
          @keyup.enter="onAdd"
        />
        <el-button type="primary" :loading="saving" @click="onAdd">添加</el-button>
        <span class="tip">停用后前台不再显示；历史工单保留原值，不受影响</span>
      </div>

      <el-table v-loading="loading" :data="items" stripe>
        <el-table-column label="排序" width="90">
          <template #default="{ row }">{{ row.sortNo }}</template>
        </el-table-column>
        <el-table-column prop="value" label="名称" min-width="200" />
        <el-table-column label="状态" width="120">
          <template #default="{ row }">
            <el-switch
              :model-value="!!row.enabled"
              active-text="启用"
              inactive-text="停用"
              inline-prompt
              @change="onToggle(row)"
            />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="onRename(row)">重命名</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createDictItem, getAdminDict, updateDictItem, type DictType } from '../api/dict'
import { getSystemSettings, updateSystemSettings } from '../api/settings'

const TYPES: { value: DictType; label: string }[] = [
  { value: 'BUILDING', label: '楼栋' },
  { value: 'UNIT', label: '单元' },
  { value: 'CATEGORY', label: '工种' },
  { value: 'PROBLEM_TYPE', label: '问题类型' }
]

const activeType = ref<DictType>('BUILDING')
const items = ref<any[]>([])
const loading = ref(false)
const saving = ref(false)
const newValue = ref('')

const system = reactive({
  dispatchAutoEnabled: true,
  aiEnabled: true,
  aiConfigured: false,
  aiModel: '',
  qrBaseUrl: ''
})

const currentLabel = computed(() => TYPES.find((t) => t.value === activeType.value)?.label || '')

function placeholderOf(type: DictType) {
  const map: Record<DictType, string> = {
    BUILDING: 'B4',
    UNIT: '3',
    CATEGORY: '水暖',
    PROBLEM_TYPE: '渗水'
  }
  return map[type]
}

async function loadSystem() {
  const res: any = await getSystemSettings()
  Object.assign(system, res.data)
}

async function saveSystem() {
  try {
    const res: any = await updateSystemSettings({
      dispatchAutoEnabled: system.dispatchAutoEnabled,
      aiEnabled: system.aiEnabled
    })
    Object.assign(system, res.data)
    ElMessage.success('设置已保存')
  } catch {
    await loadSystem()
  }
}

async function load() {
  loading.value = true
  try {
    const res: any = await getAdminDict(activeType.value)
    items.value = res.data || []
  } finally {
    loading.value = false
  }
}

async function onAdd() {
  const value = newValue.value.trim()
  if (!value) {
    ElMessage.warning('请填写名称')
    return
  }
  saving.value = true
  try {
    await createDictItem({ type: activeType.value, value })
    newValue.value = ''
    ElMessage.success('已添加')
    await load()
  } catch {
    // 接口错误已提示
  } finally {
    saving.value = false
  }
}

async function onToggle(row: any) {
  await updateDictItem(row.id, { value: row.value, enabled: !row.enabled })
  ElMessage.success(row.enabled ? '已停用' : '已启用')
  await load()
}

async function onRename(row: any) {
  const result = await ElMessageBox.prompt('修改名称（历史工单保留原值）', `重命名${currentLabel.value}`, {
    inputValue: row.value,
    inputValidator: (v: string) => (v && v.trim() ? true : '请填写名称')
  }).catch(() => null)
  if (!result?.value) return
  if (result.value.trim() === row.value) return
  await updateDictItem(row.id, { value: result.value.trim() })
  ElMessage.success('已修改')
  await load()
}

onMounted(async () => {
  await Promise.all([load(), loadSystem()])
})
</script>

<style scoped>
.system-card {
  margin-bottom: 12px;
}

.sys-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
}

.sys-info {
  flex: 1;
}

.sys-title {
  font-size: 15px;
  font-weight: 600;
  color: #303133;
}

.sys-tip {
  margin-top: 6px;
  font-size: 12px;
  color: #909399;
  line-height: 1.5;
}

.sys-tip.warning {
  color: #e6a23c;
}

.qr-tip {
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px dashed #ebeef5;
  font-size: 12px;
  color: #c0c4cc;
}

.toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 14px;
}

.tip {
  font-size: 12px;
  color: #909399;
}
</style>
