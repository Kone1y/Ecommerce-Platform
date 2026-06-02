<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { Search } from '@element-plus/icons-vue'
import { searchSuggest } from '@/api/search'
import type { SuggestVO } from '@/types/api'

const router = useRouter()

const keyword = ref('')
const suggestions = ref<SuggestVO[]>([])
const showSuggestions = ref(false)
const loading = ref(false)

let debounceTimer: ReturnType<typeof setTimeout> | null = null

watch(keyword, (val) => {
  // Clear previous timer
  if (debounceTimer) clearTimeout(debounceTimer)

  if (!val.trim()) {
    suggestions.value = []
    showSuggestions.value = false
    return
  }

  // Debounce 300ms
  debounceTimer = setTimeout(async () => {
    loading.value = true
    try {
      const res = await searchSuggest(val.trim()) as any
      suggestions.value = res.data || []
      showSuggestions.value = suggestions.value.length > 0
    } catch {
      suggestions.value = []
    } finally {
      loading.value = false
    }
  }, 300)
})

function handleSearch() {
  showSuggestions.value = false
  if (keyword.value.trim()) {
    router.push({ path: '/search', query: { keyword: keyword.value.trim() } })
  }
}

function handleSelectSuggestion(item: SuggestVO) {
  suggestions.value = []
  showSuggestions.value = false
  keyword.value = ''
  // Navigate to the product detail
  router.push(`/products/${item.productId}`)
}

function handleBlur() {
  // Delay hiding to allow click on suggestion
  setTimeout(() => {
    showSuggestions.value = false
  }, 200)
}

function handleFocus() {
  if (suggestions.value.length > 0) {
    showSuggestions.value = true
  }
}
</script>

<template>
  <div class="search-bar" v-click-outside="() => showSuggestions = false">
    <el-input
      v-model="keyword"
      placeholder="搜索商品..."
      :prefix-icon="Search"
      clearable
      size="large"
      @keyup.enter="handleSearch"
      @focus="handleFocus"
      @blur="handleBlur"
    />
    <div v-if="showSuggestions" class="search-bar__suggestions">
      <div
        v-for="item in suggestions"
        :key="item.productId"
        class="search-bar__suggestion-item"
        @mousedown.prevent="handleSelectSuggestion(item)"
      >
        <el-icon class="search-bar__suggestion-icon"><Search /></el-icon>
        <span>{{ item.text }}</span>
      </div>
    </div>
    <div v-if="showSuggestions && loading" class="search-bar__loading">
      <el-icon class="is-loading"><Loading /></el-icon>
      <span>搜索中...</span>
    </div>
  </div>
</template>

<script lang="ts">
// v-click-outside directive (inline simple version)
import { type Directive } from 'vue'

const ClickOutside: Directive = {
  beforeMount(el, binding) {
    el._clickOutside = (event: MouseEvent) => {
      if (!(el as any).contains(event.target)) {
        binding.value()
      }
    }
    document.addEventListener('mousedown', el._clickOutside as EventListener)
  },
  unmounted(el) {
    document.removeEventListener('mousedown', el._clickOutside as EventListener)
  },
}

export default {
  directives: { ClickOutside },
}
</script>

<style scoped>
.search-bar {
  position: relative;
  flex: 1;
  max-width: 480px;
}

.search-bar__suggestions {
  position: absolute;
  top: 100%;
  left: 0;
  right: 0;
  background: #fff;
  border: 1px solid #e4e7ed;
  border-radius: 4px;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.1);
  z-index: 200;
  max-height: 300px;
  overflow-y: auto;
}

.search-bar__suggestion-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 16px;
  font-size: 14px;
  color: #333;
  cursor: pointer;
  transition: background 0.15s;
}

.search-bar__suggestion-item:hover {
  background: #f5f7fa;
}

.search-bar__suggestion-icon {
  color: #c0c4cc;
  font-size: 14px;
  flex-shrink: 0;
}

.search-bar__loading {
  padding: 10px 16px;
  font-size: 14px;
  color: #999;
  display: flex;
  align-items: center;
  gap: 6px;
}
</style>
