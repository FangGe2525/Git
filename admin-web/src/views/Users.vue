<template>
  <div>
    <el-card shadow="never" class="filters">
      <el-form :inline="true" @submit.prevent>
        <el-form-item label="角色">
          <el-select v-model="query.role" clearable placeholder="全部" style="width: 140px">
            <el-option v-for="r in ROLE_OPTIONS" :key="r.value" :label="r.label" :value="r.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键字">
          <el-input
            v-model="query.keyword"
            clearable
            placeholder="账号 / 姓名 / 手机号"
            style="width: 200px"
            @keyup.enter="onSearch"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="onSearch">查询</el-button>
          <el-button @click="onReset">重置</el-button>
        </el-form-item>
        <el-form-item class="actions">
          <el-button type="primary" plain @click="openCreate">新建账号</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column prop="username" label="账号" width="130" />
        <el-table-column prop="realName" label="姓名" width="100" />
        <el-table-column label="角色" width="110">
          <template #default="{ row }">
            <el-tag size="small" :type="ROLE_TAG[row.role]">{{ row.roleLabel }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="phone" label="手机号" width="120" />
        <el-table-column label="房屋" width="150">
          <template #default="{ row }">
            {{ [row.building, row.unit && row.unit + '单元', row.room && row.room + '室'].filter(Boolean).join(' ') || '-' }}
          </template>
        </el-table-column>
        <el-table-column label="技能" width="150">
          <template #default="{ row }">
            <span v-if="row.role === 'WORKER'">{{ row.skillTags || '未设置' }}</span>
            <span v-else class="muted">-</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === 'ACTIVE' ? 'success' : 'info'" size="small">
              {{ row.statusLabel }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="150">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="primary" @click="onResetPassword(row)">重置密码</el-button>
            <el-button
              v-if="row.id !== auth.user?.userId"
              link
              :type="row.status === 'ACTIVE' ? 'danger' : 'success'"
              @click="onToggleStatus(row)"
            >
              {{ row.status === 'ACTIVE' ? '停用' : '启用' }}
            </el-button>
            <span v-else class="muted self">当前账号</span>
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

    <el-dialog v-model="dialog" :title="editingId ? '编辑账号' : '新建账号'" width="540px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="角色" prop="role">
          <el-select v-model="form.role" :disabled="editingId === auth.user?.userId" style="width: 100%">
            <el-option v-for="r in ROLE_OPTIONS" :key="r.value" :label="r.label" :value="r.value" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="!editingId" label="账号" prop="username">
          <el-input v-model="form.username" placeholder="留空则使用手机号" maxlength="50" />
        </el-form-item>
        <el-form-item v-if="!editingId" label="初始密码" prop="password">
          <el-input v-model="form.password" type="password" show-password placeholder="8-32 位，含字母数字" />
        </el-form-item>
        <el-form-item label="姓名" prop="realName">
          <el-input v-model="form.realName" maxlength="50" />
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="form.phone" maxlength="11" placeholder="登录账号，唯一" />
        </el-form-item>
        <template v-if="form.role === 'OWNER'">
          <el-form-item label="楼栋" prop="building">
            <el-input v-model="form.building" placeholder="如 B3" />
          </el-form-item>
          <el-form-item label="单元">
            <el-input v-model="form.unit" placeholder="如 1" />
          </el-form-item>
          <el-form-item label="房号" prop="room">
            <el-input v-model="form.room" placeholder="如 1201" />
          </el-form-item>
        </template>
        <el-form-item v-if="form.role === 'WORKER'" label="技能标签">
          <el-input v-model="form.skillTags" placeholder="逗号分隔，如 电工,水工" maxlength="200" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSave">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { createUser, listUsers, resetUserPassword, setUserStatus, updateUser } from '../api/user'
import { useAuthStore } from '../stores/auth'
import { formatTime } from '../utils/dict'

const auth = useAuthStore()

const ROLE_OPTIONS = [
  { value: 'WORKER', label: '维修工' },
  { value: 'CS', label: '物业客服' },
  { value: 'COMMUNITY', label: '社区工作人员' },
  { value: 'OWNER', label: '业主' }
]

const ROLE_TAG: Record<string, 'primary' | 'success' | 'warning' | 'info'> = {
  WORKER: 'primary',
  CS: 'success',
  COMMUNITY: 'warning',
  OWNER: 'info'
}

const rows = ref<any[]>([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ page: 1, size: 10, role: '', keyword: '' })

const dialog = ref(false)
const editingId = ref<number | null>(null)
const saving = ref(false)
const formRef = ref<FormInstance>()

const emptyForm = () => ({
  username: '',
  password: '',
  realName: '',
  phone: '',
  role: 'WORKER',
  building: '',
  unit: '',
  room: '',
  skillTags: ''
})
const form = reactive(emptyForm())

const rules: FormRules = {
  role: [{ required: true, message: '请选择角色', trigger: 'change' }],
  realName: [{ required: true, message: '请填写姓名', trigger: 'blur' }],
  phone: [{ required: true, message: '请填写手机号', trigger: 'blur' }],
  password: [
    { required: true, message: '请设置初始密码', trigger: 'blur' },
    {
      validator: (_rule: unknown, value: string) =>
        /^(?=.*[A-Za-z])(?=.*\d).{8,32}$/.test(value) || '密码需 8-32 位且包含字母和数字',
      trigger: 'blur'
    }
  ],
  building: [{ required: true, message: '业主需要填写楼栋', trigger: 'blur' }],
  room: [{ required: true, message: '业主需要填写房号', trigger: 'blur' }]
}

async function load() {
  loading.value = true
  try {
    const params: Record<string, unknown> = { page: query.page, size: query.size }
    if (query.role) params.role = query.role
    if (query.keyword.trim()) params.keyword = query.keyword.trim()
    const res: any = await listUsers(params)
    rows.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

function onSearch() {
  query.page = 1
  load()
}

function onReset() {
  query.role = ''
  query.keyword = ''
  query.page = 1
  load()
}

function openCreate() {
  editingId.value = null
  Object.assign(form, emptyForm())
  dialog.value = true
}

function openEdit(row: any) {
  editingId.value = row.id
  Object.assign(form, {
    username: row.username,
    password: '',
    realName: row.realName || '',
    phone: row.phone || '',
    role: row.role,
    building: row.building || '',
    unit: row.unit || '',
    room: row.room || '',
    skillTags: row.skillTags || ''
  })
  dialog.value = true
}

async function onSave() {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  saving.value = true
  try {
    const payload: Record<string, unknown> = {
      realName: form.realName.trim(),
      phone: form.phone.trim(),
      role: form.role,
      building: form.building.trim() || undefined,
      unit: form.unit.trim() || undefined,
      room: form.room.trim() || undefined,
      skillTags: form.role === 'WORKER' ? form.skillTags.trim() || undefined : undefined
    }
    if (editingId.value) {
      await updateUser(editingId.value, payload)
    } else {
      payload.username = form.username.trim() || undefined
      payload.password = form.password
      await createUser(payload)
    }
    ElMessage.success(editingId.value ? '已保存' : '账号已创建')
    dialog.value = false
    await load()
  } catch {
    // 校验失败或接口报错已提示
  } finally {
    saving.value = false
  }
}

async function onResetPassword(row: any) {
  const result = await ElMessageBox.prompt(
    `为「${row.realName || row.username}」设置新密码，留空则重置为默认密码 Wx123456`,
    '重置密码',
    {
      inputPlaceholder: '新密码（8-32 位，含字母数字，可留空）',
      inputType: 'password',
      inputValidator: (v: string) => !v || /^(?=.*[A-Za-z])(?=.*\d).{8,32}$/.test(v) || '密码需 8-32 位且包含字母和数字'
    }
  ).catch(() => null)
  if (!result) return
  const custom = result.value?.trim()
  await resetUserPassword(row.id, custom || undefined)
  ElMessage.success(custom ? '密码已重置' : '密码已重置为 Wx123456')
}

async function onToggleStatus(row: any) {
  const next = row.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE'
  try {
    await ElMessageBox.confirm(
      next === 'DISABLED'
        ? `停用后「${row.realName || row.username}」将无法登录，确定停用？`
        : `确定启用「${row.realName || row.username}」？`,
      next === 'DISABLED' ? '停用账号' : '启用账号',
      { type: 'warning' }
    )
  } catch {
    return
  }
  await setUserStatus(row.id, next)
  ElMessage.success(next === 'DISABLED' ? '已停用' : '已启用')
  await load()
}

onMounted(load)
</script>

<style scoped>
.filters {
  margin-bottom: 12px;
}

.filters :deep(.el-form-item) {
  margin-bottom: 0;
}

.actions {
  margin-left: auto;
}

.muted {
  color: #c0c4cc;
  font-size: 13px;
}

.self {
  margin-left: 8px;
}

.pager {
  margin-top: 16px;
  justify-content: flex-end;
}
</style>
