<script setup lang="ts">
import { RouterLink } from 'vue-router'
import { onMounted, onUnmounted, ref } from 'vue'
import { ArrowUpRight } from 'lucide-vue-next'
import EventCoverGallery from '@/components/event/EventCoverGallery.vue'
import {
  fetchLandingActivities,
  hasLandingActivitiesEndpoint,
  type SimpleActivity,
} from '@/services/activity'

const features = [
  {
    title: '发起活动',
    description: '把时间、地点和活动亮点放在同一个页面',
    image: 'campus-music.webp',
    portrait: 'campus-music-portrait.webp',
    alt: '大学生音乐社在校园里排练草地音乐会',
    scene: '草地音乐会',
  },
  {
    title: '报名参加',
    description: '从百团大战到周末工作坊，找到感兴趣的活动，提前安排。',
    image: 'campus-club-fair.webp',
    portrait: 'campus-club-fair-portrait.webp',
    alt: '学生在校园社团招新摊位用手机报名',
    scene: '社团招新',
  },
  {
    title: '查看活动详情',
    description: '出门前打开活动页，确认集合地点和需要带的物品。',
    image: 'campus-volunteers.webp',
    portrait: 'campus-volunteers-portrait.webp',
    alt: '大学生志愿者在教学楼前集合，准备参加校园清洁活动',
    scene: '校园志愿服务',
  },
]

const sampleEvents: SimpleActivity[] = [
  ...features.map(({ image, scene }, index) => ({
    id: index + 1,
    title: scene,
    coverUrl: `/images/${image}`,
  })),
  {
    id: features.length + 1,
    title: '周末校园聚会',
    coverUrl: '/images/landing-party.png',
  },
]

const events = ref<SimpleActivity[]>(hasLandingActivitiesEndpoint ? [] : sampleEvents)
const loadingEvents = ref(hasLandingActivitiesEndpoint)
const eventsFailed = ref(false)
const eventsRequest = new AbortController()

async function loadEvents() {
  if (!hasLandingActivitiesEndpoint) return

  loadingEvents.value = true
  eventsFailed.value = false
  try {
    events.value = await fetchLandingActivities(eventsRequest.signal)
  } catch {
    if (!eventsRequest.signal.aborted) eventsFailed.value = true
  } finally {
    if (!eventsRequest.signal.aborted) loadingEvents.value = false
  }
}

onMounted(loadEvents)
onUnmounted(() => eventsRequest.abort())
</script>

<template>
  <div class="bg-[#0a0a0a] text-white">
    <main>
      <div class="hero-shell">
        <header
          class="mx-auto flex w-full max-w-[1440px] flex-wrap items-center justify-between gap-x-5 gap-y-3 px-5 py-5 sm:px-10 lg:px-16"
        >
          <RouterLink
            to="/"
            aria-label="Actiful 首页"
            class="landing-wordmark text-3xl tracking-[-0.045em]"
          >
            Actiful<span class="prism-text">.</span>
          </RouterLink>

          <nav aria-label="主导航" class="flex items-center gap-3 text-sm font-semibold sm:gap-7">
            <!-- <RouterLink :to="{ name: 'explore' }" class="hover:text-[#f7accf]">发现活动</RouterLink> -->
            <RouterLink
              :to="{ name: 'login' }"
              class="rounded-full border border-white/35 px-4 py-2 hover:border-white hover:bg-white hover:text-black"
            >
              登录
            </RouterLink>
          </nav>
        </header>

        <section
          aria-labelledby="landing-title"
          class="mx-auto flex w-full max-w-[1440px] flex-1 items-center px-5 sm:px-10 lg:px-16"
        >
          <div class="hero-grid grid w-full items-center gap-6 py-5 lg:gap-14">
            <div>
              <h1 id="landing-title" class="landing-display hero-title">
                <span>校园开场</span>
                <span class="prism-text">算你一个</span>
              </h1>
              <p class="mt-6 max-w-md text-lg leading-relaxed text-neutral-300 sm:text-xl">
                约上室友，去听现场、打场球。
              </p>

              <div class="mt-8 flex flex-wrap gap-3">
                <RouterLink
                  :to="{ name: 'explore' }"
                  class="inline-flex min-h-12 items-center gap-2 rounded-full prism-button px-5 font-bold text-black"
                >
                  发现活动
                  <ArrowUpRight aria-hidden="true" :size="18" />
                </RouterLink>
                <RouterLink
                  :to="{ name: 'login' }"
                  class="inline-flex min-h-12 items-center rounded-full border border-white/35 px-5 font-bold hover:border-white"
                >
                  开始使用
                </RouterLink>
              </div>
            </div>

            <figure class="hero-photo relative self-center">
              <img
                src="/images/landing-party.png"
                alt="大学生在校园聚会中相聚"
                width="1312"
                height="1199"
                fetchpriority="high"
                class="aspect-[5/4] w-full rounded-[1.25rem] object-cover"
              />
            </figure>
          </div>
        </section>
      </div>

      <section id="features" aria-labelledby="features-title" class="bg-[#f5f5f5] text-[#161616]">
        <div
          class="mx-auto flex min-h-svh max-w-[1440px] flex-col justify-center px-5 py-12 sm:px-10 lg:px-16 lg:py-16"
        >
          <div class="mx-auto max-w-3xl text-center">
            <h2
              id="features-title"
              class="landing-display text-[clamp(2rem,5vw,4.5rem)] leading-tight tracking-[-0.035em]"
            >
              想去？直接报名。
            </h2>
            <p class="mt-2 text-base leading-relaxed text-[#4d4b45] sm:text-lg">
              时间、地点、报名，都在同一页。
            </p>
          </div>

          <ul
            class="mx-auto mt-10 grid max-w-lg gap-5 md:max-w-none md:grid-cols-3 lg:mt-14 lg:gap-7"
          >
            <li v-for="feature in features" :key="feature.title" class="min-w-0">
              <figure class="relative">
                <img
                  :src="`/images/${feature.portrait}`"
                  :alt="feature.alt"
                  width="800"
                  height="1000"
                  loading="lazy"
                  decoding="async"
                  class="feature-photo aspect-[4/5] w-full rounded-[0.875rem] object-cover"
                />
                <figcaption
                  class="absolute bottom-2 left-2 rounded-full bg-white px-3 py-1 text-xs font-bold"
                >
                  {{ feature.scene }}
                </figcaption>
              </figure>
              <div class="mx-auto mt-4 max-w-sm px-2 text-center">
                <h3 class="landing-display text-2xl tracking-tight">{{ feature.title }}</h3>
                <p class="mt-1.5 text-sm leading-relaxed text-[#3c3934]">
                  {{ feature.description }}
                </p>
              </div>
            </li>
          </ul>
        </div>
      </section>

      <section
        id="event-covers"
        aria-labelledby="event-covers-title"
        class="event-showcase bg-[#f0edf4] text-[#161616]"
      >
        <div class="event-showcase-intro">
          <h2
            id="event-covers-title"
            class="landing-display text-[clamp(2.25rem,4.5vw,4.25rem)] leading-tight tracking-tight"
          >
            周末有局
          </h2>
          <p class="mt-2 text-base sm:text-lg">从草地音乐会到球场，挑一场就出发。</p>

          <p v-if="loadingEvents" role="status" class="mt-8">正在加载活动封面…</p>
          <div v-else-if="eventsFailed" class="mt-8">
            <p role="status">活动暂时加载失败。</p>
            <button type="button" class="mt-2 cursor-pointer underline" @click="loadEvents">
              重新加载
            </button>
          </div>

          <p v-else-if="!events.length" role="status" class="mt-8">暂时还没有活动。</p>

          <RouterLink
            :to="{ name: 'explore' }"
            class="mt-4 inline-flex min-h-11 items-center gap-2 rounded-full bg-[#161616] px-4 text-sm font-bold text-white hover:bg-neutral-700"
          >
            浏览校园活动
            <ArrowUpRight aria-hidden="true" :size="18" />
          </RouterLink>
        </div>
        <EventCoverGallery
          v-if="!loadingEvents && !eventsFailed && events.length"
          class="event-showcase-gallery"
          :activities="events"
        />
      </section>
    </main>
  </div>
</template>

<style scoped>
@font-face {
  font-family: 'Landing Noto Serif SC';
  src: url('@/assets/fonts/landing-noto-serif-sc-900.woff2') format('woff2');
  font-style: normal;
  font-weight: 900;
  font-display: swap;
}

@font-face {
  font-family: 'Landing Fraunces';
  src: url('@/assets/fonts/landing-fraunces-800-italic.woff2') format('woff2');
  font-style: italic;
  font-weight: 800;
  font-display: swap;
}

.landing-display {
  font-family: 'Landing Noto Serif SC', 'Songti SC', SimSun, serif;
  font-weight: 900;
}

.landing-wordmark {
  font-family: 'Landing Fraunces', Georgia, serif;
  font-style: italic;
  font-weight: 800;
}

.event-showcase {
  display: grid;
  isolation: isolate;
}

.event-showcase-intro {
  grid-area: 1 / 1;
  align-self: start;
  z-index: 1;
  width: fit-content;
  max-width: min(24rem, 100%);
  margin-inline-start: clamp(1.25rem, 13vw, 18rem);
  padding-block: clamp(2rem, 12svh, 9rem) 2rem;
  padding-inline-end: 1.25rem;
}

.event-showcase-gallery {
  grid-area: 1 / 1;
}

@media (min-width: 768px) {
  .feature-photo {
    max-height: clamp(15rem, calc(100svh - 24rem), 37rem);
  }
}

@media (max-width: 639px) {
  .event-showcase-intro {
    margin-inline-start: 1.25rem;
  }
}

@media (prefers-reduced-motion: reduce) {
  .event-showcase-intro,
  .event-showcase-gallery {
    grid-area: auto;
  }
}

.hero-title {
  font-size: clamp(3rem, 7.8vw, 7.75rem);
  letter-spacing: -0.06em;
  line-height: 1.08;
}

.hero-shell {
  --prism: linear-gradient(110deg, #f5a9d2, #c5b4ff, #a5d9ff, #ffd1a4, #f5a9d2);
  position: relative;
  isolation: isolate;
  display: flex;
  min-height: 80svh;
  flex-direction: column;
}

.hero-shell::before {
  position: absolute;
  z-index: -1;
  inset: 0 0 auto;
  height: 11rem;
  background-image: var(--prism);
  mask-image: linear-gradient(#000 0%, transparent 95%);
  opacity: 0.34;
  pointer-events: none;
  content: '';
}

.prism-text {
  color: #f5a9d2;
  background-image: var(--prism);
  background-clip: text;
  -webkit-text-fill-color: transparent;
}

.prism-button {
  background-color: #f5a9d2;
  background-image: var(--prism);
}

.prism-button:hover {
  box-shadow: 0 0 1.25rem #f5a9d250;
}

.hero-shell::before,
.prism-text,
.prism-button,
.hero-photo {
  background-size: 240% 100%;
  animation: prism-drift 12s ease-in-out infinite alternate;
}

@keyframes prism-drift {
  from {
    background-position: 0% 50%;
  }
  to {
    background-position: 100% 50%;
  }
}

@media (prefers-reduced-motion: reduce) {
  .hero-shell::before,
  .prism-text,
  .prism-button,
  .hero-photo {
    animation: none;
  }
}

.hero-photo img {
  max-height: 26svh;
}

.hero-title span {
  display: block;
  white-space: nowrap;
}

.hero-photo {
  width: min(100% - 0.5rem, 38rem);
  margin-inline: auto;
  padding: 0.375rem;
  border-radius: 1.625rem;
  background-color: #e7c4f4;
  background-image: var(--prism);
  box-shadow: 0 0.8rem 2.5rem #b8a5ff25;
}

@media (min-width: 768px) {
  .hero-grid {
    grid-template-columns: 0.95fr 1.05fr;
  }

  .hero-photo img {
    max-height: 54svh;
  }

  .hero-photo {
    margin-inline: 0;
    justify-self: end;
    transform: rotate(2deg);
  }
}

@media (max-height: 720px) {
  .hero-title {
    font-size: clamp(2rem, min(7.8vw, 11svh), 6rem);
  }

  .hero-grid {
    gap: min(3vw, 1.5rem);
    padding-block: 0.75rem;
  }

  .hero-title + p {
    margin-top: 0.75rem;
  }

  .hero-title + p + div {
    margin-top: 1rem;
  }
}
</style>
