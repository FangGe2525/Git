<template>
  <div>
    <el-card shadow="never">
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="二维码内容为扫码报修链接，打印张贴后业主扫码即可自动带入点位。单次最多生成 300 个。"
        class="notice"
      />

      <el-tabs v-model="mode">
        <el-tab-pane label="按房号批量" name="room">
          <el-form :inline="true" class="form">
            <el-form-item label="楼栋">
              <el-select v-model="building" placeholder="请选择" style="width: 130px">
                <el-option v-for="b in buildings" :key="b" :label="b" :value="b" />
              </el-select>
            </el-form-item>
            <el-form-item label="单元">
              <el-select v-model="unit" clearable placeholder="可不选" style="width: 100px">
                <el-option v-for="u in units" :key="u" :label="u" :value="u" />
              </el-select>
            </el-form-item>
          </el-form>
          <el-form label-width="60px">
            <el-form-item label="房号">
              <el-input
                v-model="roomsText"
                type="textarea"
                :rows="5"
                placeholder="1201, 1202&#10;1203-1206&#10;每行一个或用逗号分隔，支持数字区间"
                style="max-width: 520px"
              />
            </el-form-item>
          </el-form>
        </el-tab-pane>

        <el-tab-pane label="自定义点位" name="custom">
          <el-input
            v-model="customText"
            type="textarea"
            :rows="7"
            placeholder="B3-1-电梯厅,3栋1单元电梯厅&#10;B3-地下车库入口,地下车库入口&#10;每行一个：点位码,显示名称（名称可省略）"
            style="max-width: 560px"
          />
        </el-tab-pane>
      </el-tabs>

      <div class="summary">
        共 <b>{{ points.length }}</b> 个点位
        <span v-if="points.length" class="first">首个：{{ points[0].code }}</span>
        <span v-if="points.length > 300" class="over">超过 300 个，请分批生成</span>
      </div>

      <div class="actions">
        <el-button :disabled="!points.length" @click="onPreview">预览首个</el-button>
        <el-button
          type="primary"
          :loading="downloading"
          :disabled="!points.length || points.length > 300"
          @click="onDownload"
        >
          下载二维码 ZIP
        </el-button>
      </div>

      <el-table v-if="points.length" :data="points.slice(0, 20)" size="small" class="table">
        <el-table-column type="index" label="#" width="60" />
        <el-table-column prop="code" label="点位码" width="220" />
        <el-table-column prop="label" label="显示名称" />
      </el-table>
      <div v-if="points.length > 20" class="more">表格仅预览前 20 个，ZIP 内含全部点位与 index.csv。</div>
    </el-card>

    <el-dialog v-model="previewVisible" title="二维码预览" width="360px">
      <div class="preview" v-if="previewImage">
        <img :src="previewImage" alt="二维码" />
        <div class="url">{{ previewContent }}</div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getDict } from '../api/dict'
import { downloadQrZip, previewQr, type QrPoint } from '../api/qr'

const mode = ref<'room' | 'custom'>('room')
const building = ref('')
const unit = ref('')
const roomsText = ref('')
const customText = ref('')
const buildings = ref<string[]>([])
const units = ref<string[]>([])

const downloading = ref(false)
const previewVisible = ref(false)
const previewImage = ref('')
const previewContent = ref('')

const points = computed<QrPoint[]>(() => {
  if (mode.value === 'room') {
    if (!building.value) return []
    const seen = new Set<string>()
    const list: QrPoint[] = []
    for (const room of expandRooms(roomsText.value)) {
      const code = [building.value, unit.value, room].filter(Boolean).join('-')
      if (seen.has(code)) continue
      seen.add(code)
      const label = [building.value, unit.value && unit.value + '单元', room && room + '室']
        .filter(Boolean)
        .join(' ')
      list.push({ code, label })
    }
    return list
  }
  const seen = new Set<string>()
  const list: QrPoint[] = []
  for (const line of customText.value.split(/\r?\n/)) {
    const text = line.trim()
    if (!text) continue
    const [code, ...labelParts] = text.split(/[,，]/)
    const trimmed = code.trim()
    if (!trimmed || seen.has(trimmed)) continue
    seen.add(trimmed)
    list.push({ code: trimmed, label: labelParts.join(',').trim() || trimmed })
  }
  return list
})

function expandRooms(text: string): string[] {
  const tokens = text.split(/[\s,，、;；]+/).filter(Boolean)
  const result: string[] = []
  for (const token of tokens) {
    const range = token.match(/^(\d{3,5})-(\d{3,5})$/)
    if (range) {
      const start = Number(range[1])
      const end = Number(range[2])
      if (end >= start && end - start <= 200) {
        const width = range[1].length
        for (let i = start; i <= end; i++) {
          result.push(String(i).padStart(width, '0'))
        }
        continue
      }
    }
    result.push(token)
  }
  return result
}

async function onPreview() {
  if (!points.value.length) return
  const res: any = await previewQr(points.value[0])
  previewImage.value = res.data.image
  previewContent.value = res.data.content
  previewVisible.value = true
}

async function onDownload() {
  downloading.value = true
  try {
    const blob: any = await downloadQrZip(points.value)
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `qrcodes-${building.value || 'custom'}.zip`
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    URL.revokeObjectURL(url)
    ElMessage.success(`已生成 ${points.value.length} 个二维码`)
  } catch {
    ElMessage.error('下载失败，请稍后重试')
  } finally {
    downloading.value = false
  }
}

onMounted(async () => {
  try {
    const [b, u] = await Promise.all([getDict('BUILDING'), getDict('UNIT')])
    buildings.value = (b.data || []).map((item: any) => item.value)
    units.value = (u.data || []).map((item: any) => item.value)
  } catch {
    // 字典加载失败时仍可自定义点位
  }
})
</script>

<style scoped>
.notice {
  margin-bottom: 12px;
}

.form {
  margin-bottom: 4px;
}

.summary {
  margin: 8px 0;
  font-size: 14px;
  color: #606266;
}

.first {
  margin-left: 12px;
  color: #909399;
  font-size: 13px;
}

.over {
  margin-left: 12px;
  color: #f56c6c;
  font-size: 13px;
}

.actions {
  margin-bottom: 14px;
}

.table {
  max-width: 900px;
}

.more {
  margin-top: 10px;
  font-size: 12px;
  color: #909399;
}

.preview {
  text-align: center;
}

.preview img {
  width: 260px;
  height: 260px;
}

.url {
  margin-top: 10px;
  font-size: 12px;
  color: #909399;
  word-break: break-all;
}
</style>
