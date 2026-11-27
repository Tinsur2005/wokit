<script setup>
import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Loading, Plus, Search } from '@element-plus/icons-vue'
import subscriptionApi from '@/api/subscription'
import merinDocsIcon from '@/assets/subscription/merindocs.png'
import rssIcon from '@/assets/subscription/rss.png'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  initialType: { type: Number, default: 2 }
})
const emit = defineEmits(['update:modelValue', 'created'])

const form = ref({
  sourceType: 2,
  url: '',
  name: ''
})
const preview = ref(null)
const detecting = ref(false)
const submitting = ref(false)

const title = computed(() => '添加订阅源')
const previewTypeName = computed(() => {
  if (!preview.value) return ''
  return Number(preview.value.type) === 2 ? 'MerinDocs 文档站' : 'RSS / Atom 订阅'
})
const urlPlaceholder = computed(() =>
  Number(form.value.sourceType) === 2
    ? 'https://docs.example.com'
    : 'https://example.com/feed.xml 或 https://example.com'
)

const reset = () => {
  form.value = { sourceType: Number(props.initialType) === 1 ? 1 : 2, url: '', name: '' }
  preview.value = null
  detecting.value = false
  submitting.value = false
}

watch(
  () => props.modelValue,
  (visible) => {
    if (visible) reset()
  }
)

watch(
  () => form.value.url,
  () => {
    if (preview.value) preview.value = null
  }
)

const close = () => emit('update:modelValue', false)

const chooseType = (value) => {
  form.value.sourceType = value
  preview.value = null
}

const detect = async () => {
  const url = form.value.url.trim()
  if (!url) {
    ElMessage.warning('请先填写数据源地址')
    return
  }
  detecting.value = true
  preview.value = null
  try {
    const res = await subscriptionApi.detect({
      url,
      sourceType: Number(form.value.sourceType)
    })
    if (res.code === 1 && res.data) {
      preview.value = res.data
      if (!form.value.name.trim()) {
        form.value.name = res.data.name || ''
      }
    } else {
      ElMessage.error(res.msg || '检测失败')
    }
  } finally {
    detecting.value = false
  }
}

const submit = async () => {
  const inputUrl = form.value.url.trim()
  if (!inputUrl) {
    ElMessage.warning('请填写数据源地址')
    return
  }
  const url = Number(preview.value?.type) === 1 && preview.value?.url
    ? preview.value.url
    : inputUrl
  submitting.value = true
  try {
    const res = await subscriptionApi.create({
      url,
      sourceType: Number(form.value.sourceType),
      name: form.value.name.trim() || null
    })
    if (res.code === 1 && res.data) {
      ElMessage.success('订阅已添加')
      emit('created', res.data)
      close()
    } else {
      ElMessage.error(res.msg || '添加失败')
    }
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <el-dialog
    :model-value="props.modelValue"
    :title="title"
    width="min(560px, 92vw)"
    :close-on-click-modal="false"
    class="subscription-add-dialog"
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div class="type-switch">
      <button
        type="button"
        class="type-option"
        :class="{ 'is-active': Number(form.sourceType) === 2 }"
        @click="chooseType(2)"
      >
        <span class="type-icon merin"><img :src="merinDocsIcon" alt="" class="type-icon-img" /></span>
        <span>
          <strong>MerinDocs</strong>
          <small>原生目录、搜索与全文阅读</small>
        </span>
      </button>
      <button
        type="button"
        class="type-option"
        :class="{ 'is-active': Number(form.sourceType) === 1 }"
        @click="chooseType(1)"
      >
        <span class="type-icon rss"><img :src="rssIcon" alt="" class="type-icon-img" /></span>
        <span>
          <strong>RSS / Atom</strong>
          <small>通用订阅地址，自动发现</small>
        </span>
      </button>
    </div>

    <el-form label-position="top" class="add-form">
      <el-form-item label="数据源地址" required>
        <div class="url-row">
          <el-input
            v-model="form.url"
            :placeholder="urlPlaceholder"
            clearable
            @keyup.enter="detect"
          />
          <el-button :icon="Search" :loading="detecting" @click="detect">检测</el-button>
        </div>
        <p class="form-hint">
          {{ Number(form.sourceType) === 2
            ? '填写 MerinDocs 站点根地址即可，系统会读取原生订阅目录。'
            : '可以直接填写 Feed 地址；填写普通网页地址时会尝试自动发现 RSS。' }}
        </p>
      </el-form-item>

      <el-form-item label="显示名称">
        <el-input
          v-model="form.name"
          maxlength="60"
          show-word-limit
          placeholder="留空则使用数据源名称"
        />
      </el-form-item>
    </el-form>

    <div v-if="detecting" class="preview loading">
      <el-icon class="is-loading" :size="18"><Loading /></el-icon>
      <span>正在读取数据源信息…</span>
    </div>

    <div v-else-if="preview" class="preview">
      <div class="preview-head">
        <span class="preview-badge" :class="{ merin: Number(preview.type) === 2 }">
          {{ previewTypeName }}
        </span>
        <span v-if="preview.duplicate" class="preview-dup">已订阅</span>
      </div>
      <p class="preview-name">{{ preview.name }}</p>
      <p v-if="Number(preview.type) === 1 && preview.url" class="preview-feed-url">
        订阅地址：{{ preview.url }}
      </p>
      <p v-if="preview.description" class="preview-desc">{{ preview.description }}</p>
      <div class="preview-stats">
        <span v-if="preview.itemCount != null">最新 {{ preview.itemCount }} 条</span>
        <span v-if="preview.docCount != null">{{ preview.docCount }} 篇文档</span>
        <span v-if="preview.categoryCount != null">{{ preview.categoryCount }} 个目录</span>
        <span v-if="preview.latestAt">{{ String(preview.latestAt).replace('T', ' ').slice(0, 16) }}</span>
      </div>
      <p v-if="preview.duplicate" class="dup-hint">这个地址已经在你的订阅列表里了，可直接在列表中查看。</p>
    </div>

    <template #footer>
      <el-button @click="close">取消</el-button>
      <el-button
        type="primary"
        :icon="Plus"
        :loading="submitting"
        :disabled="Boolean(preview && preview.duplicate)"
        @click="submit"
      >
        添加订阅
      </el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.type-switch {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
  margin-bottom: 18px;
}

.type-option {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 12px;
  border: 1px solid var(--wk-line);
  border-radius: 11px;
  background: #fff;
  color: inherit;
  text-align: left;
  cursor: pointer;
}

.type-option.is-active {
  border-color: var(--wk-primary);
  background: var(--wk-primary-soft);
  box-shadow: 0 0 0 3px rgba(16, 185, 129, 0.08);
}

.type-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 42px;
  height: 42px;
  padding: 3px;
  border: 1px solid #e4eaf1;
  border-radius: 10px;
  box-sizing: border-box;
  background: #fff;
  box-shadow: 0 2px 7px rgba(15, 23, 42, 0.05);
  flex-shrink: 0;
}

.type-icon-img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: contain;
}

.type-icon.merin {
  border-color: #dce8ff;
  background: #f8fbff;
}

.type-icon.rss {
  border-color: #ffe4d3;
  background: #fff9f4;
}

.type-option strong {
  display: block;
  font-size: 13.5px;
}

.type-option small {
  display: block;
  margin-top: 2px;
  color: var(--wk-text-3);
  font-size: 11.5px;
  line-height: 1.4;
}

.add-form :deep(.el-form-item__label) {
  padding-bottom: 5px;
  font-size: 13px;
}

.url-row {
  display: flex;
  gap: 8px;
  width: 100%;
}

.url-row .el-input {
  flex: 1;
}

.form-hint {
  margin: 6px 0 0;
  color: var(--wk-text-3);
  font-size: 11.5px;
  line-height: 1.5;
}

.preview {
  margin-bottom: 6px;
  padding: 13px 14px;
  border: 1px solid var(--wk-line-soft);
  border-radius: 10px;
  background: #f9fbfc;
}

.preview.loading {
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--wk-text-2);
  font-size: 12.5px;
}

.preview-head {
  display: flex;
  align-items: center;
  gap: 8px;
}

.preview-badge {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 8px;
  border-radius: 6px;
  background: #fff5e8;
  color: #b45309;
  font-size: 11.5px;
}

.preview-badge.merin {
  background: #eef4ff;
  color: #1d4ed8;
}

.preview-dup {
  color: #f04438;
  font-size: 11.5px;
}

.preview-name {
  margin: 9px 0 0;
  font-size: 14px;
  font-weight: 600;
}

.preview-feed-url {
  overflow: hidden;
  margin: 4px 0 0;
  color: var(--wk-text-3);
  font-size: 11px;
  line-height: 1.5;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.preview-desc {
  display: -webkit-box;
  overflow: hidden;
  margin: 5px 0 0;
  color: var(--wk-text-2);
  font-size: 12px;
  line-height: 1.6;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.preview-stats {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 8px;
  color: var(--wk-text-3);
  font-size: 11.5px;
}

.dup-hint {
  margin: 9px 0 0;
  color: #b42318;
  font-size: 11.5px;
}

@media (max-width: 640px) {
  .type-switch {
    grid-template-columns: 1fr;
  }

  .subscription-add-dialog {
    width: calc(100vw - 24px) !important;
  }
}
</style>
