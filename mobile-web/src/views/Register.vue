<template>
  <div class="page">
    <van-nav-bar title="业主注册" left-text="返回" left-arrow @click-left="router.back()" />

    <div class="intro">
      <div class="title">手机号注册，绑定房屋</div>
      <div class="sub">注册后可直接报修、查看进度、确认完工并评价</div>
    </div>

    <van-form @submit="onSubmit">
      <van-cell-group inset>
        <van-field
          v-model="phone"
          label="手机号"
          placeholder="用于登录"
          maxlength="11"
          type="tel"
          :rules="[{ required: true, message: '请输入手机号' }]"
        />
        <van-field
          v-model="realName"
          label="姓名"
          placeholder="如：陈业主"
          maxlength="50"
          :rules="[{ required: true, message: '请填写姓名' }]"
        />
        <van-field
          v-model="building"
          label="楼栋"
          placeholder="请选择"
          readonly
          is-link
          @click="showBuilding = true"
        />
        <van-field
          v-model="unit"
          label="单元"
          placeholder="可不填"
          readonly
          is-link
          @click="showUnit = true"
        />
        <van-field
          v-model="room"
          label="房号"
          placeholder="如：1201"
          maxlength="20"
          :rules="[{ required: true, message: '请填写房号' }]"
        />
        <van-field
          v-model="password"
          type="password"
          label="密码"
          placeholder="8-32 位，含字母和数字"
          :rules="[{ required: true, message: '请设置密码' }]"
        />
        <van-field
          v-model="confirm"
          type="password"
          label="确认密码"
          placeholder="再次输入密码"
          :rules="[{ required: true, message: '请再次输入密码' }]"
        />
      </van-cell-group>

      <div class="submit">
        <van-button round block type="primary" native-type="submit" :loading="submitting">
          注册并登录
        </van-button>
      </div>
    </van-form>

    <p class="login-link">
      已有账号？<span @click="router.replace('/login')">去登录</span>
    </p>

    <van-popup v-model:show="showBuilding" position="bottom" round>
      <van-picker
        :columns="buildingColumns"
        @confirm="(v: any) => { building = v.selectedValues[0]; showBuilding = false }"
        @cancel="showBuilding = false"
      />
    </van-popup>
    <van-popup v-model:show="showUnit" position="bottom" round>
      <van-picker
        :columns="unitColumns"
        @confirm="(v: any) => { unit = v.selectedValues[0]; showUnit = false }"
        @cancel="showUnit = false"
      />
    </van-popup>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { showToast, showSuccessToast } from 'vant'
import { getDict } from '../api/dict'
import { useAuthStore } from '../stores/auth'

const router = useRouter()
const auth = useAuthStore()

const phone = ref('')
const realName = ref('')
const building = ref('')
const unit = ref('')
const room = ref('')
const password = ref('')
const confirm = ref('')
const submitting = ref(false)
const showBuilding = ref(false)
const showUnit = ref(false)
const buildingOptions = ref<string[]>([])
const unitOptions = ref<string[]>([])

const buildingColumns = computed(() => buildingOptions.value.map((v) => ({ text: v, value: v })))
const unitColumns = computed(() => [
  { text: '不填', value: '' },
  ...unitOptions.value.map((v) => ({ text: v, value: v }))
])

onMounted(async () => {
  try {
    const [b, u] = await Promise.all([getDict('BUILDING'), getDict('UNIT')])
    buildingOptions.value = (b.data || []).map((item: any) => item.value)
    unitOptions.value = (u.data || []).map((item: any) => item.value)
  } catch {
    // 字典加载失败时仍可提交，由后台校验
  }
})

async function onSubmit() {
  if (!/^1\d{10}$/.test(phone.value.trim())) {
    showToast('请输入 11 位手机号')
    return
  }
  if (!realName.value.trim()) {
    showToast('请填写姓名')
    return
  }
  if (!building.value) {
    showToast('请选择楼栋')
    return
  }
  if (!room.value.trim()) {
    showToast('请填写房号')
    return
  }
  if (!/^(?=.*[A-Za-z])(?=.*\d).{8,32}$/.test(password.value)) {
    showToast('密码需 8-32 位且包含字母和数字')
    return
  }
  if (password.value !== confirm.value) {
    showToast('两次输入的密码不一致')
    return
  }

  submitting.value = true
  try {
    await auth.register({
      phone: phone.value.trim(),
      password: password.value,
      realName: realName.value.trim(),
      building: building.value,
      unit: unit.value || undefined,
      room: room.value.trim()
    })
    showSuccessToast('注册成功')
    router.replace('/tickets')
  } catch {
    // 错误提示已由拦截器处理
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.intro {
  padding: 20px 20px 8px;
}

.intro .title {
  font-size: 20px;
  font-weight: 600;
}

.intro .sub {
  margin-top: 6px;
  font-size: 13px;
  color: #969799;
  line-height: 1.5;
}

.submit {
  margin: 24px 16px 0;
}

.login-link {
  margin-top: 20px;
  text-align: center;
  font-size: 13px;
  color: #969799;
}

.login-link span {
  color: var(--brand);
}
</style>
