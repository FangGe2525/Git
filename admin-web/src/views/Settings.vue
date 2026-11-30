<template>
  <div>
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
import { ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createDictItem, getAdminDict, updateDictItem, type DictType } from '../api/dict'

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
  const { value } = await ElMessageBox.prompt('修改名称（历史工单保留原值）', `重命名${currentLabel.value}`, {
    inputValue: row.value,
    inputValidator: (v: string) => (v && v.trim() ? true : '请填写名称')
  })
  if (value.trim() === row.value) return
  await updateDictItem(row.id, { value: value.trim() })
  ElMessage.success('已修改')
  await load()
}

onMounted(load)
</script>

<style scoped>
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
