<script setup>
import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import {
  Check,
  Grid,
  Loading,
  Plus,
  Search,
  WarningFilled
} from '@element-plus/icons-vue'
import subscriptionApi from '@/api/subscription'
import merinDocsIcon from '@/assets/subscription/merindocs.png'
import rssIcon from '@/assets/subscription/rss.png'
import { SOURCE_MERINDOCS, SOURCE_RSS, SOURCE_WORDPRESS, sourceBrand } from '@/utils/subscriptionBrand'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  initialType: { type: Number, default: SOURCE_MERINDOCS }
})
const emit = defineEmits(['update:modelValue', 'created'])

const wordpressIcon = sourceBrand(SOURCE_WORDPRESS).icon
const form = ref({
  sourceType: SOURCE_MERINDOCS,
  url: '',
  name: ''
})
const preview = ref(null)
const detecting = ref(false)
const submitting = ref(false)

const title = computed(() => '添加订阅源')
const previewTypeName = computed(() => {
  if (!preview.value) return ''
  const type = Number(preview.value.type)
  if (type === SOURCE_MERINDOCS) return 'MerinDocs 文档站'
  if (type === SOURCE_WORDPRESS) return 'WordPress 站点'
  return 'RSS / Atom 订阅'
})
const urlPlaceholder = computed(() => {
  const type = Number(form.value.sourceType)
  if (type === SOURCE_MERINDOCS) return 'https://docs.example.com'
  if (type === SOURCE_WORDPRESS) return 'https://your-site.com'
  return 'https://example.com/feed.xml 或 https://example.com'
})
const usePreviewFeedUrl = computed(() => [SOURCE_RSS, SOURCE_WORDPRESS].includes(Number(preview.value?.type)))
const showPreviewFeedUrl = computed(() => Number(preview.value?.type) === SOURCE_RSS)

const reset = () => {
  const initial = Number(props.initialType)
  const sourceType = [SOURCE_RSS, SOURCE_MERINDOCS, SOURCE_WORDPRESS].includes(initial)
    ? initial
    : SOURCE_MERINDOCS
  form.value = { sourceType, url: '', name: '' }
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

const moreSelected = computed({
  get: () => (Number(form.value.sourceType) === SOURCE_WORDPRESS ? SOURCE_WORDPRESS : null),
  set: (value) => {
    if (value === SOURCE_WORDPRESS) chooseType(SOURCE_WORDPRESS)
  }
})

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
      type: Number(form.value.sourceType)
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
  const url = usePreviewFeedUrl.value && preview.value?.url
    ? preview.value.url
    : inputUrl
  submitting.value = true
  try {
    const res = await subscriptionApi.create({
      url,
      type: Number(form.value.sourceType),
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
    body-class="subscription-add-dialog-body"
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div class="type-switch">
      <button
        type="button"
        class="type-option"
        :class="{ 'is-active': Number(form.sourceType) === SOURCE_MERINDOCS }"
        @click="chooseType(SOURCE_MERINDOCS)"
      >
        <span class="type-icon merin"><img :src="merinDocsIcon" alt="" class="type-icon-img" /></span>
        <span>
          <strong>MerinDocs</strong>
          <small>原生目录、搜索与全文阅读</small>
        </span>
        <el-icon
          v-if="Number(form.sourceType) === SOURCE_MERINDOCS"
          class="type-option-check"
          :size="14"
        >
          <Check />
        </el-icon>
      </button>
      <button
        type="button"
        class="type-option"
        :class="{ 'is-active': Number(form.sourceType) === SOURCE_RSS }"
        @click="chooseType(SOURCE_RSS)"
      >
        <span class="type-icon rss"><img :src="rssIcon" alt="" class="type-icon-img" /></span>
        <span>
          <strong>RSS / Atom</strong>
          <small>通用订阅地址，自动发现</small>
        </span>
        <el-icon
          v-if="Number(form.sourceType) === SOURCE_RSS"
          class="type-option-check"
          :size="14"
        >
          <Check />
        </el-icon>
      </button>
    </div>

    <el-select
      v-model="moreSelected"
      class="more-select"
      :class="{ 'is-selected': Number(form.sourceType) === SOURCE_WORDPRESS }"
      placeholder="选择更多订阅源"
      popper-class="more-source-select-popper"
    >
      <template #prefix>
        <span class="more-select-prefix" :class="{ 'is-wordpress': Number(form.sourceType) === SOURCE_WORDPRESS }">
          <img
            v-if="Number(form.sourceType) === SOURCE_WORDPRESS"
            :src="wordpressIcon"
            alt=""
            class="more-select-prefix-img"
          />
          <el-icon v-else :size="16"><Grid /></el-icon>
        </span>
      </template>
      <el-option :value="SOURCE_WORDPRESS" label="WordPress">
        <span class="more-select-option">
          <span class="more-select-option-icon"><img :src="wordpressIcon" alt="" class="more-select-option-img" /></span>
          <span>WordPress</span>
        </span>
      </el-option>
    </el-select>

    <div v-if="Number(form.sourceType) === SOURCE_WORDPRESS" class="wp-tip">
      <el-icon class="wp-tip-icon" :size="17"><WarningFilled /></el-icon>
      <div>
        <strong>请先到 WordPress 后台开启 RSS 订阅开关</strong>
        <p>部分主题或插件会关闭站点的 RSS 输出。未开启时，WordPress 订阅将不可用。</p>
      </div>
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
          {{ Number(form.sourceType) === SOURCE_MERINDOCS
            ? '填写 MerinDocs 站点根地址即可，系统会读取原生订阅目录。'
            : Number(form.sourceType) === SOURCE_WORDPRESS
              ? '直接填写 WordPress 站点地址即可，系统会自动识别站点订阅。'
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
        <span
          class="preview-badge"
          :class="{ merin: Number(preview.type) === SOURCE_MERINDOCS, wordpress: Number(preview.type) === SOURCE_WORDPRESS }"
        >
          {{ previewTypeName }}
        </span>
        <span v-if="preview.duplicate" class="preview-dup">已订阅</span>
      </div>
      <p class="preview-name">{{ preview.name }}</p>
      <p v-if="showPreviewFeedUrl && preview.url" class="preview-feed-url">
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
:deep(.subscription-add-dialog-body) {
  max-height: 70vh;
  overflow-y: auto;
}

.type-switch {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
  margin-bottom: 10px;
}

.type-option {
  position: relative;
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

.type-option-check {
  position: absolute;
  top: 9px;
  right: 10px;
  color: var(--wk-primary);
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

.more-select {
  width: 100%;
  margin-bottom: 16px;
}

.more-select :deep(.el-select__wrapper) {
  min-height: 46px;
  padding: 0 12px;
  border-radius: 10px;
  background: #fff;
  box-shadow: 0 0 0 1px var(--wk-line) inset;
}

.more-select :deep(.el-select__wrapper.is-focused) {
  box-shadow: 0 0 0 1px var(--wk-primary) inset;
}

.more-select.is-selected :deep(.el-select__wrapper) {
  background: var(--wk-primary-soft);
  box-shadow:
    0 0 0 1px var(--wk-primary) inset,
    0 0 0 3px rgba(16, 185, 129, 0.08);
}

.more-select :deep(.el-select__prefix) {
  margin-right: 8px;
}

.more-select :deep(.el-select__placeholder) {
  color: var(--wk-text-3);
  font-size: 13px;
}

.more-select :deep(.el-select__selected-item) {
  color: var(--wk-text);
  font-size: 13px;
}

.more-select-prefix {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  padding: 3px;
  border: 1px solid #e3e8ef;
  border-radius: 7px;
  box-sizing: border-box;
  background: #f8fafc;
  color: #64748b;
}

.more-select-prefix.is-wordpress {
  border-color: #e1e5ea;
  background: #f8f9fa;
}

.more-select-prefix-img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: contain;
}

.more-select-option {
  display: flex;
  align-items: center;
  gap: 9px;
}

.more-select-option-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 24px;
  padding: 2px;
  border: 1px solid #e1e5ea;
  border-radius: 6px;
  box-sizing: border-box;
  background: #f8f9fa;
}

.more-select-option-img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: contain;
}

:global(.more-source-select-popper .el-select-dropdown__item) {
  height: 40px;
  line-height: 40px;
}

.wp-tip {
  display: flex;
  align-items: flex-start;
  gap: 9px;
  margin-bottom: 15px;
  padding: 10px 12px;
  border: 1px solid #f7dfb5;
  border-radius: 9px;
  background: #fffaf0;
}

.wp-tip-icon {
  margin-top: 1px;
  color: #b45309;
  flex-shrink: 0;
}

.wp-tip strong {
  display: block;
  color: #92400e;
  font-size: 12px;
  line-height: 1.5;
}

.wp-tip p {
  margin: 3px 0 0;
  color: #a16207;
  font-size: 11.5px;
  line-height: 1.6;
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

.preview-badge.wordpress {
  background: #eef2f6;
  color: #374151;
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
