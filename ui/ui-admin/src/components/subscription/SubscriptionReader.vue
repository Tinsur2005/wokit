<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { ArrowLeft, ArrowRight, Link as LinkIcon, Lock, Reading } from '@element-plus/icons-vue'
import { sourceBrand } from '@/utils/subscriptionBrand'

const props = defineProps({
  item: { type: Object, default: null },
  loading: { type: Boolean, default: false },
  sourceType: { type: Number, default: 1 }
})
const emit = defineEmits(['navigate'])

const bodyRef = ref(null)
const activeToc = ref('')
const activeBrand = computed(() => sourceBrand(props.sourceType))

const toc = computed(() => {
  const raw = Array.isArray(props.item?.toc) ? props.item.toc : []
  return raw
    .map((entry, index) => ({
      id: entry.id || `toc-${index}`,
      name: entry.name || entry.text || entry.title || '',
      level: Number(entry.level) || 2
    }))
    .filter((entry) => entry.name && entry.level > 1)
})
const canReadExternal = computed(() => Boolean(props.item?.externalUrl))

const typeLabel = computed(() => {
  if (!props.item) return ''
  const kind = props.item.kind
  if (kind === 'pdf') return 'PDF'
  return activeBrand.value.label
})

const formatTime = (value) => {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  return date.toLocaleString('zh-CN', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit'
  })
}

const scrollToToc = async (entry) => {
  activeToc.value = entry.id
  await nextTick()
  const target = bodyRef.value?.querySelector(`#${entry.id}`)
  target?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

const openExternal = () => {
  if (props.item?.externalUrl) {
    window.open(props.item.externalUrl, '_blank', 'noopener,noreferrer')
  }
}

watch(
  () => props.item?.itemId,
  () => {
    activeToc.value = ''
  }
)
</script>

<template>
  <div v-if="item" class="reader">
    <div class="reader-head">
      <div class="reader-kicker">
        <img class="reader-source-icon" :src="activeBrand.icon" alt="" />
        <span class="reader-type" :class="`tone-${activeBrand.tone}`">{{ typeLabel }}</span>
        <span v-if="item.category" class="reader-category">{{ item.category }}</span>
        <span v-if="item.hasUpdate" class="reader-update">有更新</span>
      </div>
      <h2 class="reader-title">{{ item.title }}</h2>
      <div class="reader-meta">
        <span v-if="item.author">{{ item.author }}</span>
        <span v-if="item.publishedAt">{{ formatTime(item.publishedAt) }}</span>
        <span v-if="!item.readAt && !item.locked" class="unread-dot">未读</span>
      </div>
    </div>

    <div v-if="loading" class="reader-loading">
      <el-icon class="is-loading" :size="20"><Reading /></el-icon>
      <span>正在加载正文…</span>
    </div>

    <div v-else-if="item.locked" class="reader-locked">
      <el-icon :size="34"><Lock /></el-icon>
      <p>这篇文档已加密，订阅目录只同步了标题和更新时间。</p>
      <el-button v-if="canReadExternal" type="primary" plain :icon="LinkIcon" @click="openExternal">
        前往 MerinDocs 解锁阅读
      </el-button>
    </div>

    <template v-else-if="item.contentHtml">
      <div class="reader-toolbar">
        <span class="toolbar-hint">
          {{ item.kind === 'pdf' ? 'PDF 文档' : '正文由数据源同步' }}
        </span>
        <el-button v-if="canReadExternal" text :icon="LinkIcon" @click="openExternal">
          打开原站
        </el-button>
      </div>

      <div class="reader-body">
        <aside v-if="toc.length > 1" class="toc">
          <p class="toc-title">本文目录</p>
          <button
            v-for="entry in toc"
            :key="entry.id"
            type="button"
            class="toc-item"
            :class="{ 'is-active': activeToc === entry.id }"
            :style="{ paddingLeft: `${(entry.level - 2) * 10}px` }"
            :title="entry.name"
            @click="scrollToToc(entry)"
          >
            {{ entry.name }}
          </button>
        </aside>

        <article ref="bodyRef" class="doc-content" v-html="item.contentHtml"></article>
      </div>

      <div v-if="item.prev || item.next" class="reader-nav">
        <button
          v-if="item.prev"
          type="button"
          class="nav-card"
          :disabled="!item.prev.itemId"
          @click="item.prev.itemId && emit('navigate', item.prev.itemId)"
        >
          <span class="nav-label"><el-icon><ArrowLeft /></el-icon> 上一篇</span>
          <span class="nav-title">{{ item.prev.name || item.prev.title || '上一篇' }}</span>
        </button>
        <span v-else class="nav-placeholder"></span>
        <button
          v-if="item.next"
          type="button"
          class="nav-card is-next"
          :disabled="!item.next.itemId"
          @click="item.next.itemId && emit('navigate', item.next.itemId)"
        >
          <span class="nav-label">下一篇 <el-icon><ArrowRight /></el-icon></span>
          <span class="nav-title">{{ item.next.name || item.next.title || '下一篇' }}</span>
        </button>
      </div>
    </template>

    <div v-else class="reader-empty">
      <p>这个数据源没有提供正文，请打开原站阅读。</p>
      <el-button v-if="canReadExternal" type="primary" plain :icon="LinkIcon" @click="openExternal">
        阅读原文
      </el-button>
    </div>
  </div>
</template>

<style scoped>
.reader {
  padding: 0 2px 20px;
}

.reader-head {
  padding: 2px 0 16px;
  border-bottom: 1px solid var(--wk-line-soft);
}

.reader-kicker {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.reader-source-icon {
  display: block;
  width: 22px;
  height: 22px;
  object-fit: contain;
}

.reader-type {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 8px;
  border-radius: 6px;
  background: #fff5e8;
  color: #b45309;
  font-size: 11px;
  font-weight: 500;
}

.reader-type.tone-merin {
  background: #eef4ff;
  color: #1d4ed8;
}

.reader-type.tone-wordpress {
  background: #eef2f6;
  color: #374151;
}

.reader-type.tone-halo {
  background: #eef6ff;
  color: #1d4ed8;
}

.reader-category {
  color: var(--wk-text-3);
  font-size: 11.5px;
}

.reader-update {
  color: #b42318;
  font-size: 11px;
}

.reader-title {
  margin: 10px 0 0;
  font-size: 22px;
  font-weight: 650;
  line-height: 1.4;
  letter-spacing: -0.3px;
}

.reader-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 8px;
  color: var(--wk-text-3);
  font-size: 12px;
}

.unread-dot {
  color: #f04438;
}

.reader-loading {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 42px 0;
  color: var(--wk-text-3);
  font-size: 13px;
}

.reader-locked,
.reader-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  padding: 48px 20px;
  color: var(--wk-text-2);
  text-align: center;
}

.reader-locked .el-icon {
  color: #d97706;
}

.reader-locked p,
.reader-empty p {
  max-width: 360px;
  margin: 0;
  font-size: 13px;
  line-height: 1.7;
}

.reader-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 11px 0;
  color: var(--wk-text-3);
  font-size: 11.5px;
}

.reader-body {
  display: flex;
  gap: 24px;
  align-items: flex-start;
}

.toc {
  position: sticky;
  top: 12px;
  width: 168px;
  flex: 0 0 168px;
  max-height: 62vh;
  overflow-y: auto;
  padding: 2px 10px 2px 0;
  border-right: 1px solid var(--wk-line-soft);
}

.toc-title {
  margin: 0 0 7px;
  color: var(--wk-text-3);
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.4px;
  text-transform: uppercase;
}

.toc-item {
  display: block;
  width: 100%;
  overflow: hidden;
  padding: 5px 0;
  border: 0;
  background: transparent;
  color: var(--wk-text-2);
  font-size: 12px;
  line-height: 1.4;
  text-align: left;
  text-overflow: ellipsis;
  white-space: nowrap;
  cursor: pointer;
}

.toc-item:hover,
.toc-item.is-active {
  color: #0b8b4f;
}

.doc-content {
  min-width: 0;
  flex: 1;
  font-size: 14px;
  line-height: 1.85;
  color: #344054;
}

.doc-content :deep(h1),
.doc-content :deep(h2),
.doc-content :deep(h3),
.doc-content :deep(h4) {
  margin: 1.35em 0 0.55em;
  color: var(--wk-text);
  font-weight: 600;
  line-height: 1.45;
}

.doc-content :deep(h1) {
  margin-top: 0;
  font-size: 22px;
}

.doc-content :deep(h2) {
  padding-bottom: 5px;
  border-bottom: 1px solid var(--wk-line-soft);
  font-size: 18px;
}

.doc-content :deep(h3) {
  font-size: 16px;
}

.doc-content :deep(p) {
  margin: 0.75em 0;
}

.doc-content :deep(a) {
  color: #0b8b4f;
  text-decoration: none;
}

.doc-content :deep(a:hover) {
  text-decoration: underline;
}

.doc-content :deep(ul),
.doc-content :deep(ol) {
  padding-left: 1.5em;
  margin: 0.7em 0;
}

.doc-content :deep(li) {
  margin: 0.28em 0;
}

.doc-content :deep(blockquote) {
  margin: 1em 0;
  padding: 8px 14px;
  border-left: 3px solid var(--wk-primary-line);
  background: #f7faf9;
  color: #475467;
}

.doc-content :deep(pre) {
  overflow-x: auto;
  margin: 1em 0;
  padding: 13px 15px;
  border: 1px solid #e4e9ef;
  border-radius: 9px;
  background: #f7f9fb;
  font-size: 12.5px;
  line-height: 1.65;
}

.doc-content :deep(code) {
  padding: 1px 5px;
  border-radius: 4px;
  background: #f2f4f7;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12.5px;
}

.doc-content :deep(pre code) {
  padding: 0;
  background: transparent;
}

.doc-content :deep(table) {
  width: 100%;
  margin: 1em 0;
  border-collapse: collapse;
  font-size: 12.5px;
}

.doc-content :deep(th),
.doc-content :deep(td) {
  padding: 7px 9px;
  border: 1px solid var(--wk-line-soft);
  text-align: left;
}

.doc-content :deep(th) {
  background: #f9fafb;
  font-weight: 600;
}

.doc-content :deep(img) {
  display: block;
  max-width: 100%;
  height: auto;
  margin: 1em auto;
  border-radius: 8px;
}

.reader-nav {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
  margin-top: 28px;
  padding-top: 16px;
  border-top: 1px solid var(--wk-line-soft);
}

.nav-card {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
  padding: 11px 13px;
  border: 1px solid var(--wk-line);
  border-radius: 9px;
  background: #fff;
  color: inherit;
  text-align: left;
  cursor: pointer;
}

.nav-card:hover:not(:disabled) {
  border-color: var(--wk-primary-line);
  background: var(--wk-primary-soft);
}

.nav-card.is-next {
  text-align: right;
}

.nav-card:disabled {
  opacity: 0.5;
  cursor: default;
}

.nav-label {
  display: flex;
  align-items: center;
  gap: 3px;
  color: var(--wk-text-3);
  font-size: 11px;
}

.nav-card.is-next .nav-label {
  justify-content: flex-end;
}

.nav-title {
  overflow: hidden;
  font-size: 12.5px;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.nav-placeholder {
  display: block;
}

@media (max-width: 900px) {
  .reader-body {
    display: block;
  }

  .toc {
    display: none;
  }
}

@media (max-width: 600px) {
  .reader-title {
    font-size: 19px;
  }

  .reader-nav {
    grid-template-columns: 1fr;
  }

  .nav-placeholder {
    display: none;
  }
}
</style>
