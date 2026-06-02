<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted } from 'vue'

const props = withDefaults(defineProps<{
  endTime: string
  startTime?: string
  isActive: boolean
}>(), {
  startTime: undefined,
})

const emit = defineEmits<{
  (e: 'expired'): void
  (e: 'started'): void
}>()

const now = ref(Date.now())
let timer: ReturnType<typeof setInterval> | null = null

const targetTime = computed(() => new Date(props.endTime).getTime())
const startTimeMs = computed(() => props.startTime ? new Date(props.startTime).getTime() : 0)

const remainingMs = computed(() => {
  return Math.max(0, targetTime.value - now.value)
})

const isNotStarted = computed(() => {
  return props.startTime && now.value < startTimeMs.value
})

const beforeStartMs = computed(() => {
  return props.startTime ? Math.max(0, startTimeMs.value - now.value) : 0
})

const hours = computed(() => {
  const ms = isNotStarted.value ? beforeStartMs.value : remainingMs.value
  return Math.floor(ms / 3600000).toString().padStart(2, '0')
})

const minutes = computed(() => {
  const ms = isNotStarted.value ? beforeStartMs.value : remainingMs.value
  return Math.floor((ms % 3600000) / 60000).toString().padStart(2, '0')
})

const seconds = computed(() => {
  const ms = isNotStarted.value ? beforeStartMs.value : remainingMs.value
  return Math.floor((ms % 60000) / 1000).toString().padStart(2, '0')
})

const isExpired = computed(() => remainingMs.value <= 0 && !isNotStarted.value)

const statusText = computed(() => {
  if (isExpired.value) return '已结束'
  if (isNotStarted.value) return '距开始还有'
  return '距结束还有'
})

onMounted(() => {
  timer = setInterval(() => {
    now.value = Date.now()

    if (isNotStarted.value && props.startTime && Date.now() >= startTimeMs.value) {
      emit('started')
    }

    if (remainingMs.value <= 0 && !isExpired.value) {
      emit('expired')
    }
  }, 1000)
})

onUnmounted(() => {
  if (timer) {
    clearInterval(timer)
    timer = null
  }
})
</script>

<template>
  <div class="countdown-timer">
    <span class="status-text">{{ statusText }}</span>
    <div v-if="!isExpired" class="time-blocks">
      <span class="time-block">{{ hours }}</span>
      <span class="separator">:</span>
      <span class="time-block">{{ minutes }}</span>
      <span class="separator">:</span>
      <span class="time-block">{{ seconds }}</span>
    </div>
    <span v-else class="expired-text">活动已结束</span>
  </div>
</template>

<style scoped>
.countdown-timer {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
}

.status-text {
  color: #666;
}

.time-blocks {
  display: inline-flex;
  align-items: center;
}

.time-block {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 24px;
  height: 24px;
  padding: 0 4px;
  background: #333;
  color: #fff;
  border-radius: 3px;
  font-size: 13px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.separator {
  color: #333;
  font-weight: 700;
}

.expired-text {
  color: #999;
  font-size: 13px;
}
</style>
