<script setup lang="ts">
import { onMounted, ref, useTemplateRef, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { ArrowLeft, UsersRound } from 'lucide-vue-next'
import { getActivityDetail, type ActivityDetail } from '@/services/activity'
import { ApiError } from '@/services/request'
import { formatActivityTime } from '@/utils/activityTime'

const props = defineProps<{ activityId: string }>()
const page = useTemplateRef('page')
const detail = ref<ActivityDetail>()
const loading = ref(true)
const errorMessage = ref('')

watch(
  () => props.activityId,
  async (id, _, onCleanup) => {
    const controller = new AbortController()
    onCleanup(() => controller.abort())
    const { signal } = controller
    detail.value = undefined
    errorMessage.value = ''
    loading.value = true

    try {
      const activity = await getActivityDetail(id, signal)
      if (!signal.aborted) detail.value = activity
    } catch (error) {
      if (!signal.aborted) {
        errorMessage.value =
          error instanceof ApiError && error.status === 404
            ? '未找到该活动'
            : '活动详情暂时无法加载'
      }
    } finally {
      if (!signal.aborted) loading.value = false
    }
  },
  { immediate: true },
)

onMounted(() => page.value?.closest('main')?.scrollTo({ top: 0 }))
</script>

<template>
  <div
    ref="page"
    class="min-h-full bg-neutral-950 py-10 pr-5 pl-[calc(var(--app-sidebar-width)+1.25rem)] sm:pr-10 sm:pl-[calc(var(--app-sidebar-width)+2.5rem)]"
  >
    <div class="mx-auto max-w-4xl">
      <RouterLink
        :to="{ name: 'explore' }"
        class="inline-flex items-center gap-2 text-sm font-medium text-neutral-300 hover:text-white"
      >
        <ArrowLeft :size="16" aria-hidden="true" />
        返回活动发现
      </RouterLink>

      <article v-if="detail" class="mt-8 grid items-start gap-6 md:grid-cols-2 md:gap-10">
        <img
          :src="detail.coverImageUrl || '/images/landing-party.png'"
          alt=""
          class="aspect-square w-full rounded-2xl object-cover"
        />
        <div>
          <p class="text-sm font-medium text-neutral-400">{{ detail.campus }}</p>
          <h1 class="mt-2 text-3xl font-bold tracking-tight text-white sm:text-4xl">
            {{ detail.title }}
          </h1>
          <time :datetime="detail.startTime" class="mt-3 block text-sm text-neutral-400">
            {{ formatActivityTime(detail.startTime) }}
          </time>
          <p class="mt-4 leading-relaxed text-neutral-300">{{ detail.description }}</p>
          <p class="mt-6 flex items-center gap-2 text-sm text-neutral-400">
            <UsersRound :size="18" aria-hidden="true" />
            {{ detail.participantCount }} 人参加
          </p>
        </div>
      </article>

      <p v-else-if="loading" role="status" class="mt-8 text-neutral-400">正在加载活动详情…</p>
      <h1 v-else class="mt-8 text-2xl font-bold">{{ errorMessage }}</h1>
    </div>
  </div>
</template>
