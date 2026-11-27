<script setup>
import { computed } from 'vue'
import { Reading } from '@element-plus/icons-vue'
import merinDocsIcon from '@/assets/subscription/merindocs.png'
import rssIcon from '@/assets/subscription/rss.png'

const props = defineProps({
  sources: { type: Array, default: () => [] },
  activeId: { type: [Number, String], default: null }
})
const emit = defineEmits(['select', 'add'])

const orderedSources = computed(() =>
  [...props.sources].sort(
    (a, b) => Number(a.sortOrder || 0) - Number(b.sortOrder || 0) || Number(a.id) - Number(b.id)
  )
)

const iconOf = (source) => (Number(source.type) === 2 ? merinDocsIcon : rssIcon)
const toneOf = (source) => (Number(source.type) === 2 ? 'merin' : 'rss')
</script>

<template>
  <aside class="source-rail wk-card">
    <div class="rail-head">
      <div>
        <p class="rail-title">订阅源</p>
        <p class="rail-sub">{{ sources.length }} 个数据源</p>
      </div>
    </div>

    <div class="rail-list">
      <button
        v-for="source in orderedSources"
        :key="source.id"
        type="button"
        class="source-item"
        :class="{ 'is-active': Number(activeId) === Number(source.id) }"
        @click="emit('select', source)"
      >
        <span class="source-icon" :class="`tone-${toneOf(source)}`">
          <img :src="iconOf(source)" alt="" class="source-icon-img" />
        </span>
        <span class="source-main">
          <span class="source-name">{{ source.name }}</span>
          <span class="source-foot">
            <span class="source-type">{{ Number(source.type) === 2 ? 'MerinDocs' : 'RSS' }}</span>
            <span v-if="Number(source.unreadCount || 0) > 0" class="source-unread">
              {{ source.unreadCount }}
            </span>
          </span>
        </span>
        <span class="source-dot" :class="`status-${source.syncStatus || 0}`"></span>
      </button>

      <button type="button" class="source-add" @click="emit('add')">
        <el-icon :size="15"><Reading /></el-icon>
        <span>连接新的数据源</span>
      </button>
    </div>
  </aside>
</template>

<style scoped>
.source-rail {
  width: 248px;
  flex: 0 0 248px;
  min-height: 560px;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.rail-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 18px 18px 14px;
  border-bottom: 1px solid var(--wk-line-soft);
}

.rail-title {
  font-size: 15px;
  font-weight: 600;
}

.rail-sub {
  margin-top: 2px;
  color: var(--wk-text-3);
  font-size: 11.5px;
}

.rail-list {
  display: flex;
  flex-direction: column;
  gap: 5px;
  padding: 10px;
  overflow-y: auto;
}

.source-item {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  min-height: 62px;
  padding: 9px 10px;
  border: 1px solid transparent;
  border-radius: 11px;
  background: transparent;
  color: inherit;
  text-align: left;
  cursor: pointer;
  transition: background 0.16s ease, border-color 0.16s ease, box-shadow 0.16s ease;
}

.source-item:hover {
  background: #f8fafb;
}

.source-item.is-active {
  border-color: #d9e0e8;
  background: #f5f7f9;
  box-shadow: none;
}

.source-item.is-active .source-name {
  font-weight: 600;
}

.source-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  padding: 3px;
  border: 1px solid #e8edf3;
  border-radius: 11px;
  box-sizing: border-box;
  background: #fff;
  box-shadow: 0 2px 7px rgba(15, 23, 42, 0.06);
  flex-shrink: 0;
}

.source-icon-img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: contain;
}

.source-icon.tone-rss {
  border-color: #ffe4d3;
  background: #fff9f4;
}

.source-icon.tone-merin {
  border-color: #dce8ff;
  background: #f8fbff;
}

.source-main {
  min-width: 0;
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.source-name {
  overflow: hidden;
  color: var(--wk-text);
  font-size: 13.5px;
  font-weight: 500;
  line-height: 1.3;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.source-foot {
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--wk-text-3);
  font-size: 11px;
}

.source-unread {
  min-width: 17px;
  height: 17px;
  padding: 0 5px;
  border-radius: 999px;
  background: #f04438;
  color: #fff;
  font-size: 10px;
  line-height: 17px;
  text-align: center;
}

.source-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  flex-shrink: 0;
  background: #cbd5e1;
}

.source-dot.status-1 {
  background: var(--wk-primary);
}

.source-dot.status-2 {
  background: #f04438;
}

.source-add {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  margin-top: 6px;
  padding: 10px;
  border: 1px dashed #d8dfe8;
  border-radius: 10px;
  background: #fbfcfd;
  color: var(--wk-text-2);
  font-size: 12px;
  cursor: pointer;
}

.source-add:hover {
  border-color: var(--wk-primary-line);
  background: var(--wk-primary-soft);
  color: #0b8b4f;
}

@media (max-width: 860px) {
  .source-rail {
    width: 100%;
    flex-basis: auto;
    min-height: 0;
  }

  .rail-list {
    flex-direction: row;
    overflow-x: auto;
    overflow-y: hidden;
    padding: 9px;
  }

  .source-item {
    width: auto;
    min-width: 176px;
  }

  .source-add {
    min-width: 140px;
    margin-top: 0;
  }
}
</style>
