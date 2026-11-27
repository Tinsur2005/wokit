<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ArrowRight,
  Check,
  Clock,
  Delete,
  Document,
  FolderOpened,
  Grid,
  Plus,
  Refresh,
  Search
} from '@element-plus/icons-vue'
import subscriptionApi from '@/api/subscription'
import merinDocsIcon from '@/assets/subscription/merindocs.png'
import rssIcon from '@/assets/subscription/rss.png'
import { SOURCE_HALO, SOURCE_WORDPRESS, sourceBrand } from '@/utils/subscriptionBrand'
import SubscriptionAddDialog from '@/components/subscription/SubscriptionAddDialog.vue'
import SubscriptionReader from '@/components/subscription/SubscriptionReader.vue'
import SubscriptionSourceRail from '@/components/subscription/SubscriptionSourceRail.vue'
import hasBtnPermission from '@/utils/btnPermission'

const sources = ref([])
const pageLoading = ref(true)
const activeId = ref(null)
const items = ref([])
const total = ref(0)
const page = ref(1)
const limit = 12
const filter = ref('all')
const keyword = ref('')
const itemsLoading = ref(false)

const viewMode = ref('latest')
const catalogTree = ref([])
const treeLoading = ref(false)
const searchQuery = ref('')
const searchResults = ref([])
const searching = ref(false)

const addVisible = ref(false)
const addType = ref(2)
const syncing = ref(false)
const markingAll = ref(false)

const moreSourceOptions = [
  {
    type: SOURCE_WORDPRESS,
    name: 'WordPress',
    description: '直接填写站点地址订阅文章'
  },
  {
    type: SOURCE_HALO,
    name: 'Halo',
    description: '需要先安装 Halo RSS 订阅插件'
  }
]

const readerVisible = ref(false)
const readerItem = ref(null)
const readerLoading = ref(false)

const canAdd = computed(() => hasBtnPermission('subscription:add'))
const canRefresh = computed(() => hasBtnPermission('subscription:refresh'))
const canDelete = computed(() => hasBtnPermission('subscription:delete'))
const activeSource = computed(() => sources.value.find((item) => Number(item.id) === Number(activeId.value)) || null)
const activeBrand = computed(() => sourceBrand(activeSource.value?.type))
const isMerin = computed(() => Number(activeSource.value?.type) === 2)
const hasMultiple = computed(() => sources.value.length > 1)
const showSearchResults = computed(() => Boolean(searchQuery.value) && isMerin.value)

const isMobileViewport = () => window.innerWidth <= 768

const openExternal = (url) => {
  if (url) window.open(url, '_blank', 'noopener,noreferrer')
}

const merinDocUrl = (path) => {
  const base = activeSource.value?.siteUrl || activeSource.value?.url || ''
  if (!base || !path) return ''
  const encodedPath = String(path)
    .split('/')
    .map((part) => encodeURIComponent(part))
    .join('/')
  return `${base.replace(/\/+$/, '')}/doc/${encodedPath}`
}

const formatTime = (value, withTime = false) => {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  return date.toLocaleString('zh-CN', withTime
    ? { year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' }
    : { year: 'numeric', month: '2-digit', day: '2-digit' })
}

const statusText = (source) => source?.syncStatusName || ['等待同步', '已同步', '同步失败'][Number(source?.syncStatus || 0)] || '等待同步'

const fetchSources = async (selectId = null) => {
  const res = await subscriptionApi.list()
  if (res.code !== 1) {
    ElMessage.error(res.msg || '订阅列表加载失败')
    sources.value = []
    return
  }
  sources.value = Array.isArray(res.data) ? res.data : []
  if (!sources.value.length) {
    activeId.value = null
    items.value = []
    total.value = 0
    return
  }
  const exists = sources.value.some((source) => Number(source.id) === Number(activeId.value))
  if (selectId != null || !exists) {
    activeId.value = selectId != null ? Number(selectId) : Number(sources.value[0].id)
  }
}

const loadItems = async () => {
  if (!activeSource.value) return
  itemsLoading.value = true
  try {
    const res = await subscriptionApi.items(activeSource.value.id, {
      page: page.value,
      limit,
      filter: filter.value,
      keyword: keyword.value.trim() || undefined
    })
    if (res.code === 1 && res.data) {
      items.value = Array.isArray(res.data.records) ? res.data.records : []
      total.value = Number(res.data.total || 0)
    } else {
      ElMessage.error(res.msg || '订阅内容加载失败')
    }
  } finally {
    itemsLoading.value = false
  }
}

const loadTree = async (force = false) => {
  if (!activeSource.value || !isMerin.value) return
  if (!force && catalogTree.value.length) return
  treeLoading.value = true
  try {
    const res = await subscriptionApi.tree(activeSource.value.id)
    catalogTree.value = res.code === 1 && Array.isArray(res.data) ? res.data : []
  } finally {
    treeLoading.value = false
  }
}

const reloadActive = async () => {
  filter.value = 'all'
  page.value = 1
  keyword.value = ''
  searchQuery.value = ''
  searchResults.value = []
  viewMode.value = 'latest'
  catalogTree.value = []
  items.value = []
  total.value = 0
  await Promise.all([loadItems(), isMerin.value ? loadTree(true) : Promise.resolve()])
}

const selectSource = async (source) => {
  if (!source || Number(source.id) === Number(activeId.value)) return
  activeId.value = Number(source.id)
  await reloadActive()
}

const loadWorkspace = async (selectId = null) => {
  pageLoading.value = true
  try {
    await fetchSources(selectId)
    if (activeSource.value) {
      await reloadActive()
    }
  } finally {
    pageLoading.value = false
  }
}

const openAdd = (type = 2) => {
  addType.value = type
  addVisible.value = true
}

const chooseMoreSource = (type) => {
  openAdd(Number(type))
}

const onCreated = async (source) => {
  await loadWorkspace(source?.id || null)
}

const changeView = async (mode) => {
  if (viewMode.value === mode) return
  viewMode.value = mode
  if (mode === 'catalog') {
    await loadTree()
  }
}

const changeFilter = async (value) => {
  if (filter.value === value) return
  filter.value = value
  page.value = 1
  await loadItems()
}

const changePage = async (value) => {
  page.value = value
  await loadItems()
}

const submitSearch = async () => {
  const query = keyword.value.trim()
  if (!query) {
    await clearSearch()
    return
  }
  if (!isMerin.value) {
    filter.value = 'all'
    page.value = 1
    await loadItems()
    return
  }
  searching.value = true
  searchResults.value = []
  searchQuery.value = query
  try {
    const res = await subscriptionApi.search(activeSource.value.id, query)
    if (res.code === 1 && Array.isArray(res.data)) {
      searchResults.value = res.data
    } else {
      ElMessage.error(res.msg || '搜索失败')
      searchQuery.value = ''
    }
  } finally {
    searching.value = false
  }
}

const clearSearch = async () => {
  keyword.value = ''
  searchQuery.value = ''
  searchResults.value = []
  if (!isMerin.value || viewMode.value === 'latest') {
    page.value = 1
    await loadItems()
  }
}

const refreshSource = async () => {
  if (!activeSource.value || syncing.value) return
  syncing.value = true
  try {
    const res = await subscriptionApi.refresh(activeSource.value.id)
    if (res.code !== 1) {
      ElMessage.error(res.msg || '刷新失败')
      return
    }
    ElMessage.success('订阅源已刷新')
    const keepId = activeSource.value.id
    await fetchSources(keepId)
    await reloadActive()
  } finally {
    syncing.value = false
  }
}

const deleteSource = async () => {
  if (!activeSource.value) return
  try {
    await ElMessageBox.confirm(
      `确定取消订阅「${activeSource.value.name}」吗？本地已同步的内容也会一并删除。`,
      '取消订阅',
      { confirmButtonText: '取消订阅', cancelButtonText: '保留', type: 'warning' }
    )
  } catch {
    return
  }
  const res = await subscriptionApi.remove(activeSource.value.id)
  if (res.code !== 1) {
    ElMessage.error(res.msg || '删除失败')
    return
  }
  ElMessage.success('已取消订阅')
  await loadWorkspace()
}

const markRead = async (detail) => {
  if (!detail || detail.readAt || !activeSource.value) return
  const res = await subscriptionApi.markRead(activeSource.value.id, detail.id)
  if (res.code !== 1) return
  detail.readAt = new Date().toISOString()
  const row = items.value.find((item) => Number(item.id) === Number(detail.id))
  if (row) {
    row.readAt = detail.readAt
    row.hasUpdate = false
  }
  if (activeSource.value.unreadCount > 0) {
    activeSource.value.unreadCount = Number(activeSource.value.unreadCount) - 1
  }
  if (activeSource.value.updateCount > 0 && detail.hasUpdate) {
    activeSource.value.updateCount = Number(activeSource.value.updateCount) - 1
  }
}

const markAllRead = async () => {
  if (!activeSource.value || !Number(activeSource.value.unreadCount || 0)) return
  const sourceId = activeSource.value.id
  markingAll.value = true
  try {
    const res = await subscriptionApi.markAllRead(sourceId)
    if (res.code !== 1) {
      ElMessage.error(res.msg || '标记失败')
      return
    }
    ElMessage.success(res.msg || '已全部标记为已读')
    await fetchSources(sourceId)
    if (!(isMerin.value && viewMode.value === 'catalog')) {
      await loadItems()
    }
  } finally {
    markingAll.value = false
  }
}

const afterOpen = async (detail) => {
  readerItem.value = detail
  readerLoading.value = false
  await markRead(detail)
}

const openItem = async (row) => {
  if (!row || !activeSource.value) return
  if (isMobileViewport()) {
    const externalUrl = row.externalUrl || row.link
    if (externalUrl) {
      openExternal(externalUrl)
      return
    }
  }
  readerVisible.value = true
  readerLoading.value = true
  readerItem.value = row
  try {
    const res = await subscriptionApi.item(activeSource.value.id, row.id)
    if (res.code === 1 && res.data) {
      await afterOpen(res.data)
    } else {
      ElMessage.error(res.msg || '正文加载失败')
      readerVisible.value = false
    }
  } finally {
    readerLoading.value = false
  }
}

const openItemById = async (itemId) => {
  if (!itemId || !activeSource.value) return
  readerVisible.value = true
  readerLoading.value = true
  readerItem.value = null
  try {
    const res = await subscriptionApi.item(activeSource.value.id, itemId)
    if (res.code === 1 && res.data) {
      await afterOpen(res.data)
    } else {
      ElMessage.error(res.msg || '正文加载失败')
    }
  } finally {
    readerLoading.value = false
  }
}

const openByPath = async (path) => {
  if (!path || !activeSource.value) return
  if (isMobileViewport()) {
    const externalUrl = merinDocUrl(path)
    if (externalUrl) {
      openExternal(externalUrl)
      return
    }
  }
  readerVisible.value = true
  readerLoading.value = true
  readerItem.value = { title: '正在读取文档…' }
  try {
    const res = await subscriptionApi.itemByPath(activeSource.value.id, path)
    if (res.code === 1 && res.data) {
      await afterOpen(res.data)
    } else {
      ElMessage.error(res.msg || '文档打开失败')
      readerVisible.value = false
    }
  } finally {
    readerLoading.value = false
  }
}

const onTreeNodeClick = (data) => {
  if (data?.type === 'file' && data.path) {
    openByPath(data.path)
  }
}

const openSearchResult = (result) => {
  if (result?.redirect) {
    window.open(result.redirect, '_blank', 'noopener,noreferrer')
    return
  }
  openByPath(result.path)
}

onMounted(async () => {
  await loadWorkspace()
})
</script>

<template>
  <section class="wk-page subscription-page">
    <div class="wk-page-head">
      <div>
        <h1 class="wk-page-title">订阅</h1>
        <p class="wk-page-desc">添加订阅源，把更新集中到工作台。</p>
      </div>
      <div class="wk-page-actions">
        <el-button v-if="canAdd" type="primary" :icon="Plus" @click="openAdd(2)">添加订阅</el-button>
      </div>
    </div>

    <div v-if="pageLoading" v-loading="true" class="workspace-loading wk-card"></div>

    <section v-else-if="!sources.length" class="subscription-empty wk-card">
      <span class="empty-icon">
        <img :src="merinDocsIcon" alt="" class="empty-logo merin" />
        <img :src="rssIcon" alt="" class="empty-logo rss" />
      </span>
      <h2>让信息主动来到工作台</h2>
      <p class="empty-desc">
        添加订阅源，把文档和文章更新集中到工作台，不用来回切换站点。
      </p>
      <div v-if="canAdd" class="empty-options">
        <button type="button" class="empty-option is-merin" @click="openAdd(2)">
          <span class="option-recommend">推荐</span>
          <span class="option-icon"><img :src="merinDocsIcon" alt="" class="option-icon-img" /></span>
          <span class="option-main">
            <strong>MerinDocs</strong>
            <small>原生目录、全文搜索和正文阅读</small>
          </span>
          <el-icon class="option-arrow"><ArrowRight /></el-icon>
        </button>
        <button type="button" class="empty-option" @click="openAdd(1)">
          <span class="option-icon rss"><img :src="rssIcon" alt="" class="option-icon-img" /></span>
          <span class="option-main">
            <strong>RSS / Atom</strong>
            <small>博客、资讯站和任意标准 Feed</small>
          </span>
          <el-icon class="option-arrow"><ArrowRight /></el-icon>
        </button>
        <el-dropdown
          class="empty-more-wrap"
          trigger="click"
          placement="bottom-start"
          popper-class="empty-more-dropdown"
          @command="chooseMoreSource"
        >
          <button type="button" class="empty-option empty-more">
            <span class="option-icon more"><el-icon :size="18"><Grid /></el-icon></span>
            <span class="option-main">
              <strong>更多订阅源</strong>
              <small>更多站点型内容，后续还会继续增加</small>
            </span>
            <el-icon class="option-arrow"><ArrowRight /></el-icon>
          </button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item
                v-for="source in moreSourceOptions"
                :key="source.type"
                :command="source.type"
              >
                <span class="more-choice">
                  <span class="more-choice-icon" :class="{ halo: source.type === SOURCE_HALO }">
                    <img :src="sourceBrand(source.type).icon" alt="" class="more-choice-img" />
                  </span>
                  <span class="more-choice-main">
                    <strong>{{ source.name }}</strong>
                    <small>{{ source.description }}</small>
                  </span>
                </span>
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
      <p v-else class="empty-foot">当前账号没有新增订阅的权限，请联系管理员授权。</p>
      <p class="empty-foot">
        推荐使用 <strong>MerinDocs</strong> 文档，体验原生订阅！<a
          class="empty-foot-link"
          href="https://github.com/Tinsur2005/MerinDocs"
          target="_blank"
          rel="noopener noreferrer"
        >点击此处查看 MerinDocs</a>
      </p>
    </section>

    <div v-else class="subscription-workspace" :class="{ 'is-single': !hasMultiple }">
      <SubscriptionSourceRail
        v-if="hasMultiple"
        :sources="sources"
        :active-id="activeId"
        @select="selectSource"
        @add="openAdd(2)"
      />

      <main v-if="activeSource" class="subscription-content wk-card">
        <header class="source-banner">
          <div class="source-banner-main">
            <span class="banner-icon" :class="`tone-${activeBrand.tone}`">
              <img :src="activeBrand.icon" alt="" class="banner-icon-img" />
            </span>
            <div class="banner-info">
              <div class="banner-title-row">
                <h2>{{ activeSource.name }}</h2>
                <span class="banner-type">{{ activeBrand.label }}</span>
                <span class="banner-status" :class="`status-${activeSource.syncStatus || 0}`">
                  <i></i>{{ statusText(activeSource) }}
                </span>
              </div>
              <p v-if="activeSource.description" class="banner-desc">{{ activeSource.description }}</p>
              <div class="banner-meta">
                <span v-if="activeSource.lastSuccessAt">更新于 {{ formatTime(activeSource.lastSuccessAt, true) }}</span>
                <span v-if="isMerin">{{ activeSource.docCount || 0 }} 篇文档</span>
                <span v-else>{{ activeSource.itemCount || 0 }} 条内容</span>
                <span v-if="activeSource.unreadCount" class="meta-unread">{{ activeSource.unreadCount }} 条未读</span>
              </div>
            </div>
          </div>
          <div class="banner-actions">
            <el-button
              v-if="canRefresh"
              :icon="Refresh"
              :loading="syncing"
              @click="refreshSource"
            >
              刷新
            </el-button>
            <el-button
              v-if="activeSource.unreadCount"
              text
              :icon="Check"
              :loading="markingAll"
              @click="markAllRead"
            >
              一键已读
            </el-button>
            <el-button v-if="canDelete" text type="danger" :icon="Delete" @click="deleteSource">取消订阅</el-button>
          </div>
        </header>

        <p v-if="activeSource.syncStatus === 2 && activeSource.lastError" class="sync-error">
          最近一次同步失败：{{ activeSource.lastError }}
        </p>

        <div class="content-toolbar">
          <div class="toolbar-left">
            <div v-if="isMerin" class="view-switch">
              <button type="button" :class="{ 'is-active': viewMode === 'latest' }" @click="changeView('latest')">
                最新更新
              </button>
              <button type="button" :class="{ 'is-active': viewMode === 'catalog' }" @click="changeView('catalog')">
                目录浏览
              </button>
            </div>
            <div v-else class="filter-switch">
              <button type="button" :class="{ 'is-active': filter === 'all' }" @click="changeFilter('all')">
                全部
              </button>
              <button type="button" :class="{ 'is-active': filter === 'unread' }" @click="changeFilter('unread')">
                未读
              </button>
              <button type="button" :class="{ 'is-active': filter === 'update' }" @click="changeFilter('update')">
                有更新
              </button>
            </div>

            <div v-if="isMerin && viewMode === 'latest'" class="filter-switch compact">
              <button type="button" :class="{ 'is-active': filter === 'all' }" @click="changeFilter('all')">全部</button>
              <button type="button" :class="{ 'is-active': filter === 'unread' }" @click="changeFilter('unread')">未读</button>
              <button type="button" :class="{ 'is-active': filter === 'update' }" @click="changeFilter('update')">更新</button>
            </div>
          </div>

          <div class="toolbar-right">
            <el-input
              v-model="keyword"
              class="search-input"
              :prefix-icon="Search"
              :placeholder="isMerin ? '搜索文档内容，回车确认' : '筛选标题，回车确认'"
              clearable
              @keyup.enter="submitSearch"
              @clear="clearSearch"
            />
          </div>
        </div>

        <div v-if="!isMerin && !showSearchResults" class="feed-hint">
          <span>{{ filter === 'unread' ? '只看未读内容' : filter === 'update' ? '只看有更新的内容' : '按发布时间排序' }}</span>
          <span>{{ formatTime(activeSource.lastSyncAt, true) || '等待首次同步' }}</span>
        </div>

        <div v-if="isMerin && viewMode === 'catalog' && !showSearchResults" class="catalog-panel">
          <div class="catalog-head">
            <div>
              <h3>文档目录</h3>
              <p>按原站分类浏览，点击文档即可在 Wokit 内阅读。</p>
            </div>
            <el-button text :icon="Refresh" :loading="treeLoading" @click="loadTree(true)">刷新目录</el-button>
          </div>
          <div v-loading="treeLoading" class="catalog-tree">
            <el-tree
              v-if="catalogTree.length"
              :data="catalogTree"
              node-key="path"
              :props="{ label: 'name', children: 'children' }"
              default-expand-all
              :expand-on-click-node="false"
              @node-click="onTreeNodeClick"
            >
              <template #default="{ data }">
                <span class="tree-label" :class="{ 'is-file': data.type === 'file' }">
                  <el-icon :size="15">
                    <FolderOpened v-if="data.type === 'dir'" />
                    <Document v-else />
                  </el-icon>
                  <span>{{ data.name }}</span>
                  <span v-if="data.type === 'file' && data.kind === 'pdf'" class="tree-kind">PDF</span>
                </span>
              </template>
            </el-tree>
            <div v-else-if="!treeLoading" class="inline-empty">目录暂时为空，刷新订阅后再试。</div>
          </div>
        </div>

        <div v-else-if="searching" v-loading="true" class="list-loading">
          正在搜索…
        </div>

        <div v-else-if="showSearchResults" class="search-panel">
          <div class="search-head">
            <div>
              <h3>“{{ searchQuery }}”的搜索结果</h3>
              <p>{{ searchResults.length }} 条匹配，来自 MerinDocs 全文索引</p>
            </div>
            <el-button text @click="clearSearch">退出搜索</el-button>
          </div>
          <div v-if="searchResults.length" class="search-list">
            <button
              v-for="result in searchResults"
              :key="result.path"
              type="button"
              class="search-item"
              @click="openSearchResult(result)"
            >
              <el-icon :size="15"><Document /></el-icon>
              <span class="search-item-main">
                <span class="search-item-title">{{ result.title }}</span>
                <span v-if="result.category" class="search-item-category">{{ result.category }}</span>
                <span v-if="result.snippet" class="search-item-snippet">{{ result.snippet }}</span>
              </span>
              <el-icon class="search-arrow"><ArrowRight /></el-icon>
            </button>
          </div>
          <div v-else class="inline-empty">没有找到匹配的文档，换个关键词试试。</div>
        </div>

        <div v-else v-loading="itemsLoading" class="feed-area">
          <div v-if="items.length" class="feed-list">
            <article
              v-for="item in items"
              :key="item.id"
              class="feed-item"
              :class="{ 'is-unread': !item.readAt, 'has-update': item.hasUpdate }"
              @click="openItem(item)"
            >
              <div class="feed-mark"></div>
              <div class="feed-main">
                <div class="feed-top">
                  <span v-if="item.category" class="feed-category">{{ item.category }}</span>
                  <span v-if="item.hasUpdate" class="feed-update">有更新</span>
                  <span class="feed-time">
                    <el-icon :size="12"><Clock /></el-icon>
                    {{ formatTime(item.publishedAt || item.sourceUpdatedAt) }}
                  </span>
                </div>
                <h3 class="feed-title">{{ item.title }}</h3>
                <p v-if="item.summary" class="feed-summary">{{ item.summary }}</p>
                <div class="feed-foot">
                  <span v-if="item.author">{{ item.author }}</span>
                  <span v-if="item.kind" class="feed-kind">{{ item.kind === 'pdf' ? 'PDF' : '文档' }}</span>
                  <span v-if="!item.readAt" class="feed-unread-label">未读</span>
                  <span class="feed-open">阅读全文 <el-icon><ArrowRight /></el-icon></span>
                </div>
              </div>
            </article>
          </div>
          <div v-else class="inline-empty feed-empty">
            {{ filter === 'unread' ? '所有内容都已读完。' : filter === 'update' ? '暂时没有更新的内容。' : '这个数据源还没有同步到内容。' }}
          </div>

          <el-pagination
            v-if="total > limit"
            background
            layout="prev, pager, next"
            :total="total"
            :page-size="limit"
            :current-page="page"
            @current-change="changePage"
          />
        </div>
      </main>
    </div>

    <SubscriptionAddDialog
      v-model="addVisible"
      :initial-type="addType"
      @created="onCreated"
    />

    <el-dialog
      v-model="readerVisible"
      width="min(1120px, 92vw)"
      top="4vh"
      :title="readerItem?.category ? `阅读 · ${readerItem.category}` : '阅读'"
      class="subscription-reader-dialog"
      header-class="subscription-reader-dialog-head"
      body-class="subscription-reader-dialog-body"
      :close-on-click-modal="false"
      destroy-on-close
    >
      <SubscriptionReader
        :item="readerItem"
        :loading="readerLoading"
        :source-type="Number(activeSource?.type || 1)"
        @navigate="openItemById"
      />
    </el-dialog>
  </section>
</template>

<style scoped>
.subscription-page {
  padding-bottom: 12px;
}

.workspace-loading {
  min-height: 420px;
}

.subscription-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 52px 32px 44px;
  text-align: center;
}

.empty-icon {
  position: relative;
  display: block;
  width: 84px;
  height: 78px;
  margin: 0 auto;
}

.empty-logo {
  position: absolute;
  display: block;
  width: 60px;
  height: 60px;
  padding: 3px;
  border: 1px solid #e6ebf2;
  border-radius: 18px;
  box-sizing: border-box;
  background: #fff;
  box-shadow: 0 10px 24px rgba(15, 23, 42, 0.09);
  object-fit: contain;
}

.empty-logo.merin {
  top: 0;
  left: 0;
  transform: rotate(-6deg);
}

.empty-logo.rss {
  right: 0;
  bottom: 0;
  width: 48px;
  height: 48px;
  border-color: #ffe4d3;
  border-radius: 15px;
  background: #fff9f4;
  transform: rotate(7deg);
}

.subscription-empty h2 {
  margin: 14px 0 0;
  font-size: 23px;
  font-weight: 650;
  letter-spacing: -0.4px;
}

.empty-desc {
  max-width: 530px;
  margin: 10px 0 0;
  color: var(--wk-text-2);
  font-size: 13.5px;
  line-height: 1.75;
}

.empty-options {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  width: 100%;
  max-width: 620px;
  margin-top: 26px;
}

.empty-option {
  position: relative;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 16px;
  border: 1px solid var(--wk-line);
  border-radius: 12px;
  background: #fff;
  color: inherit;
  text-align: left;
  cursor: pointer;
  transition: border-color 0.16s ease, box-shadow 0.16s ease, transform 0.16s ease;
}

.empty-option:hover {
  border-color: var(--wk-primary-line);
  box-shadow: 0 8px 20px rgba(15, 23, 42, 0.06);
  transform: translateY(-1px);
}

.empty-option.is-merin {
  background: #fff;
}

.empty-more-wrap {
  grid-column: 1 / -1;
  display: block;
  width: 100%;
}

.empty-more {
  width: 100%;
  padding: 11px 16px;
  border-style: dashed;
  background: #fbfcfd;
}

.empty-more:hover {
  border-style: solid;
  background: #fff;
}

.more-choice {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
}

.more-choice-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  padding: 3px;
  border: 1px solid #e1e5ea;
  border-radius: 8px;
  box-sizing: border-box;
  background: #f8f9fa;
  flex-shrink: 0;
}

.more-choice-icon.halo {
  border-color: #cfe6ff;
  background: #f4f9ff;
}

.more-choice-img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: contain;
}

.more-choice-main {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.more-choice-main strong {
  color: var(--wk-text);
  font-size: 13px;
  font-weight: 600;
  line-height: 1.35;
}

.more-choice-main small {
  color: var(--wk-text-3);
  font-size: 11px;
  line-height: 1.4;
}

:global(.empty-more-dropdown) {
  width: min(600px, 88vw);
}

:global(.empty-more-dropdown .el-dropdown-menu__item) {
  height: auto;
  padding: 8px 12px;
  line-height: 1.4;
}

.option-recommend {
  position: absolute;
  top: 0;
  right: 0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 20px;
  padding: 0 10px;
  border-radius: 0 11px 0 9px;
  background: linear-gradient(135deg, #f3f8ff 0%, #e4efff 100%);
  color: #2563eb;
  font-size: 10px;
  font-weight: 600;
  line-height: 20px;
  letter-spacing: 0.04em;
  box-shadow: -1px 1px 6px rgba(37, 99, 235, 0.06);
}

.option-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  padding: 3px;
  border: 1px solid #e4eaf1;
  border-radius: 11px;
  box-sizing: border-box;
  background: #fff;
  box-shadow: 0 2px 8px rgba(15, 23, 42, 0.05);
  flex-shrink: 0;
}

.option-icon-img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: contain;
}

.option-icon.rss {
  border-color: #ffe4d3;
  background: #fff9f4;
}

.option-icon.more {
  color: #64748b;
  border-color: #e3e8ef;
  background: #f8fafc;
  box-shadow: none;
}

.option-main {
  flex: 1;
  min-width: 0;
}

.option-main strong {
  display: block;
  font-size: 14px;
}

.option-main small {
  display: block;
  margin-top: 3px;
  color: var(--wk-text-3);
  font-size: 11.5px;
  line-height: 1.45;
}

.option-arrow {
  color: var(--wk-text-3);
}

.empty-foot {
  margin: 20px 0 0;
  color: var(--wk-text-3);
  font-size: 11.5px;
}

.empty-foot strong {
  color: var(--wk-text-2);
  font-weight: 600;
}

.empty-foot-link {
  margin-left: 2px;
  color: #0b8b4f;
  font-weight: 600;
  text-decoration: none;
  border-bottom: 1px dashed rgba(11, 139, 79, 0.35);
}

.empty-foot-link:hover {
  color: #08713f;
  border-bottom-color: rgba(8, 113, 63, 0.6);
}

.subscription-workspace {
  display: flex;
  align-items: flex-start;
  gap: 14px;
}

.subscription-workspace.is-single {
  display: block;
}

.subscription-content {
  flex: 1;
  min-width: 0;
  overflow: hidden;
}

.source-banner {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 18px;
  padding: 20px 22px 18px;
  border-bottom: 1px solid var(--wk-line-soft);
  background: linear-gradient(180deg, #fbfdfc 0%, #ffffff 100%);
}

.source-banner-main {
  display: flex;
  align-items: flex-start;
  gap: 14px;
  min-width: 0;
}

.banner-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 52px;
  height: 52px;
  padding: 4px;
  border: 1px solid #ffe4d3;
  border-radius: 14px;
  box-sizing: border-box;
  background: #fff9f4;
  box-shadow: 0 3px 10px rgba(217, 119, 6, 0.08);
  flex-shrink: 0;
}

.banner-icon-img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: contain;
}

.banner-icon.tone-merin {
  border-color: #dce8ff;
  background: #f8fbff;
  box-shadow: 0 3px 10px rgba(37, 99, 235, 0.09);
}

.banner-icon.tone-wordpress {
  border-color: #e1e5ea;
  background: #f8f9fa;
  box-shadow: 0 3px 10px rgba(15, 23, 42, 0.06);
}

.banner-icon.tone-halo {
  border-color: #cfe6ff;
  background: #f4f9ff;
  box-shadow: 0 3px 10px rgba(37, 99, 235, 0.08);
}

.banner-info {
  min-width: 0;
}

.banner-title-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.banner-title-row h2 {
  max-width: 100%;
  overflow: hidden;
  margin: 0;
  font-size: 19px;
  font-weight: 650;
  line-height: 1.35;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.banner-type {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 7px;
  border-radius: 5px;
  background: #f2f4f7;
  color: var(--wk-text-2);
  font-size: 10.5px;
  font-weight: 500;
}

.banner-status {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: var(--wk-text-3);
  font-size: 11px;
}

.banner-status i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #cbd5e1;
}

.banner-status.status-1 {
  color: #0b8b4f;
}

.banner-status.status-1 i {
  background: #0b8b4f;
}

.banner-status.status-2 {
  color: #b42318;
}

.banner-status.status-2 i {
  background: #f04438;
}

.banner-desc {
  display: -webkit-box;
  overflow: hidden;
  max-width: 720px;
  margin: 6px 0 0;
  color: var(--wk-text-2);
  font-size: 12.5px;
  line-height: 1.6;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.banner-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
  margin-top: 9px;
  color: var(--wk-text-3);
  font-size: 11.5px;
}

.meta-unread {
  color: #b42318;
}

.banner-actions {
  display: flex;
  align-items: center;
  gap: 4px;
  flex-shrink: 0;
}

.sync-error {
  margin: 0;
  padding: 9px 22px;
  border-bottom: 1px solid #fee4e2;
  background: #fffafa;
  color: #b42318;
  font-size: 11.5px;
  line-height: 1.5;
}

.content-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 12px 22px;
  border-bottom: 1px solid var(--wk-line-soft);
}

.toolbar-left,
.toolbar-right {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.view-switch,
.filter-switch {
  display: inline-flex;
  padding: 3px;
  border-radius: 8px;
  background: #f2f5f7;
}

.view-switch button,
.filter-switch button {
  height: 28px;
  padding: 0 11px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: var(--wk-text-2);
  font-size: 12px;
  cursor: pointer;
  transition: background 0.15s ease, color 0.15s ease, box-shadow 0.15s ease;
}

.view-switch button.is-active,
.filter-switch button.is-active {
  background: #fff;
  color: #0b8b4f;
  box-shadow: 0 1px 4px rgba(15, 23, 42, 0.08);
}

.filter-switch.compact button {
  padding: 0 8px;
  font-size: 11.5px;
}

.search-input {
  width: 220px;
}

.feed-hint {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 22px;
  color: var(--wk-text-3);
  font-size: 11.5px;
}

.feed-area {
  min-height: 300px;
  padding: 0 22px 18px;
}

.feed-list {
  border-top: 1px solid var(--wk-line-soft);
}

.feed-item {
  position: relative;
  display: flex;
  gap: 10px;
  padding: 15px 8px 15px 3px;
  border-bottom: 1px solid var(--wk-line-soft);
  cursor: pointer;
  transition: background 0.15s ease;
}

.feed-item:hover {
  background: #fbfdfc;
}

.feed-mark {
  width: 3px;
  border-radius: 3px;
  background: transparent;
  flex-shrink: 0;
}

.feed-item.is-unread .feed-mark {
  background: #0b8b4f;
}

.feed-main {
  min-width: 0;
  flex: 1;
}

.feed-top {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  color: var(--wk-text-3);
  font-size: 11px;
}

.feed-category {
  max-width: 220px;
  overflow: hidden;
  padding: 1px 7px;
  border-radius: 4px;
  background: #f4f6f8;
  color: var(--wk-text-2);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.feed-update {
  color: #b42318;
}

.feed-time {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  margin-left: auto;
}

.feed-title {
  margin: 6px 0 0;
  font-size: 15.5px;
  font-weight: 550;
  line-height: 1.5;
  transition: color 0.15s ease;
}

.feed-item:hover .feed-title {
  color: #0b8b4f;
}

.feed-summary {
  display: -webkit-box;
  overflow: hidden;
  margin: 5px 0 0;
  color: var(--wk-text-2);
  font-size: 12.5px;
  line-height: 1.65;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.feed-foot {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin-top: 7px;
  color: var(--wk-text-3);
  font-size: 11px;
}

.feed-kind {
  padding: 1px 6px;
  border-radius: 4px;
  background: #f2f4f7;
}

.feed-unread-label {
  color: #0b8b4f;
}

.feed-open {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  margin-left: auto;
  color: #0b8b4f;
}

.inline-empty {
  padding: 48px 16px;
  color: var(--wk-text-3);
  font-size: 12.5px;
  text-align: center;
}

.feed-empty {
  border-top: 1px solid var(--wk-line-soft);
}

.catalog-panel {
  min-height: 300px;
}

.catalog-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 16px 22px 10px;
}

.catalog-head h3 {
  margin: 0;
  font-size: 14.5px;
  font-weight: 600;
}

.catalog-head p {
  margin: 3px 0 0;
  color: var(--wk-text-3);
  font-size: 11.5px;
}

.catalog-tree {
  min-height: 220px;
  padding: 4px 22px 22px;
}

.catalog-tree :deep(.el-tree) {
  background: transparent;
  color: var(--wk-text);
  font-size: 12.5px;
}

.catalog-tree :deep(.el-tree-node__content) {
  height: 32px;
  border-radius: 6px;
}

.catalog-tree :deep(.el-tree-node__content:hover) {
  background: #f2f9f6;
}

.tree-label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  color: var(--wk-text-2);
}

.tree-label.is-file {
  color: var(--wk-text);
  cursor: pointer;
}

.tree-label.is-file:hover {
  color: #0b8b4f;
}

.tree-kind {
  margin-left: 2px;
  padding: 0 4px;
  border-radius: 3px;
  background: #f2f4f7;
  color: var(--wk-text-3);
  font-size: 9.5px;
}

.search-panel {
  min-height: 300px;
  padding-bottom: 16px;
}

.search-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 16px 22px 10px;
}

.search-head h3 {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
}

.search-head p {
  margin: 3px 0 0;
  color: var(--wk-text-3);
  font-size: 11.5px;
}

.search-list {
  padding: 0 14px;
}

.search-item {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  width: 100%;
  padding: 12px 8px;
  border: 0;
  border-bottom: 1px solid var(--wk-line-soft);
  background: transparent;
  color: inherit;
  text-align: left;
  cursor: pointer;
}

.search-item:hover {
  background: #fbfdfc;
}

.search-item > .el-icon {
  margin-top: 2px;
  color: #2563eb;
}

.search-item-main {
  min-width: 0;
  flex: 1;
}

.search-item-title {
  display: block;
  font-size: 13.5px;
  font-weight: 550;
}

.search-item-category {
  display: inline-block;
  margin-top: 3px;
  color: var(--wk-text-3);
  font-size: 11px;
}

.search-item-snippet {
  display: -webkit-box;
  overflow: hidden;
  margin-top: 4px;
  color: var(--wk-text-2);
  font-size: 12px;
  line-height: 1.6;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.search-arrow {
  margin-top: 2px;
  color: var(--wk-text-3);
}

.list-loading {
  min-height: 300px;
}

:global(.subscription-reader-dialog) {
  overflow: hidden;
  border-radius: 16px;
  box-shadow: 0 28px 80px rgba(15, 23, 42, 0.22);
}

:global(.subscription-reader-dialog-head) {
  margin: 0;
  padding: 16px 24px;
  border-bottom: 1px solid var(--wk-line-soft);
}

:global(.subscription-reader-dialog-head .el-dialog__title) {
  color: var(--wk-text);
  font-size: 15px;
  font-weight: 600;
}

:global(.subscription-reader-dialog .el-dialog__headerbtn) {
  top: 12px;
  right: 14px;
  width: 36px;
  height: 36px;
}

:global(.subscription-reader-dialog-body) {
  overflow-y: auto;
  max-height: calc(92vh - 70px);
  padding: 22px 28px 32px;
}

@media (max-width: 640px) {
  :global(.subscription-reader-dialog-body) {
    padding: 16px;
  }
}

@media (max-width: 860px) {
  .subscription-workspace {
    display: block;
  }

  .subscription-content {
    margin-top: 12px;
  }

  .source-banner {
    display: block;
  }

  .banner-actions {
    margin-top: 12px;
    margin-left: 62px;
  }
}

@media (max-width: 640px) {
  .subscription-empty {
    padding: 38px 18px 32px;
  }

  .empty-options {
    grid-template-columns: 1fr;
  }

  .source-banner {
    padding: 16px;
  }

  .banner-icon {
    width: 42px;
    height: 42px;
  }

  .banner-title-row h2 {
    font-size: 17px;
  }

  .banner-actions {
    margin-left: 0;
  }

  .content-toolbar {
    display: block;
    padding: 12px 16px;
  }

  .toolbar-left,
  .toolbar-right {
    flex-wrap: wrap;
  }

  .toolbar-right {
    margin-top: 9px;
  }

  .search-input {
    width: 100%;
  }

  .feed-hint,
  .catalog-head,
  .search-head {
    padding-left: 16px;
    padding-right: 16px;
  }

  .feed-area,
  .catalog-tree,
  .search-list {
    padding-left: 16px;
    padding-right: 16px;
  }

  .feed-title {
    font-size: 14.5px;
  }
}
</style>
