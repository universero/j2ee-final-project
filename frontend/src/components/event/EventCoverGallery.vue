<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, useTemplateRef } from 'vue'
import type { SimpleActivity } from '@/services/activity'

const props = defineProps<{ activities: SimpleActivity[] }>()    // 接收父组件传递的活动数据
const stage = useTemplateRef('stage')                      // 获取ref="stage"的DOM元素引用
const reducedMotion = ref(false)                           // 默认使用正常动画模式
const center = ref(0)                                      // 中心位置索引
const slotRadius = ref(10)                                 // 渲染半径, 即渲染中心位置索引前后半径长度的活动


// 循环索引的工具函数
function wrap(index: number, count: number) {
  return ((index % count) + count) % count
}

// 计算需要展示的海报
const posters = computed(() => {
  // 静态模式
  if (reducedMotion.value) {
    return props.activities.map((activity, index) => ({ activity, index }))
  }

  // 计算出虚拟的循环展示队列
  return Array.from({ length: slotRadius.value * 2 + 1 }, (_, offset) => {
    const index = center.value - slotRadius.value + offset
    return { index, activity: props.activities[wrap(index, props.activities.length)]! }
  })
})

let observer: IntersectionObserver | undefined             // 浏览器提供的交叉观察器, 用于检测元素是否在视口中, 画廊进入视口时开始动画, 离开视口时停止动画
let resizeObserver: ResizeObserver | undefined             // 浏览器提供的大小观察器, 用于检测元素大小变化, 画廊大小变化时重新计算海报尺寸
let preference: MediaQueryList | undefined                 // 浏览器提供的媒体查询列表, 用于检测用户是否开启了减少动画的偏好设置
let frame = 0                                              // requestAnimationFrame的ID, 用于取消动画帧
let previousTime = 0                                       // 上一帧的时间戳, 用于计算时间差
let previousScroll = 0                                     // 上一帧的滚动位置, 用于计算滚动差
let visible = false                                        // 画廊是否在视口中, 用于控制动画的开始和停止
let position = 0                                           // 当前画廊的位置, 用于计算海报的偏移量
let target = 0                                             // 目标位置, 用于计算画廊的平滑滚动
let spacing = 120                                          // 海报之间的间距, 用于计算海报的位置
let phase = 0                                              // 波动相位, 用于计算海报的波动效果
let wave = 0                                               // 波动幅度, 用于计算海报的波动效果, 滚动快时波动幅度大, 滚动慢时波动幅度小
let velocity = 0                                           // 画廊的速度, 用于计算画廊的惯性滚动
let hovered = false                                        // 鼠标是否悬停在画廊上, 用于控制波动幅度
let drag:                                                  // 拖拽状态, 用于计算画廊的拖拽滚动
  | {
    id: number                                           // 拖拽指针的ID, 用于区分不同的拖拽事件
    x: number                                            // 拖拽指针的X坐标, 用于计算拖拽的偏移量
    y: number                                            // 拖拽指针的Y坐标, 用于计算拖拽的偏移量
    lastX: number                                        // 上一次拖拽指针的X坐标, 用于计算拖拽的速度
    lastTime: number                                     // 上一次拖拽指针的时间戳, 用于计算拖拽的速度
    active: boolean                                      // 拖拽是否激活, 用于区分点击和拖拽
  }
  | undefined

// 计算海报尺寸和间距
function measure() {
  const width = stage.value?.clientWidth ?? 0
  const size = Math.min(Math.max(width * (width < 640 ? 0.42 : 0.16), 164), 360)
  spacing = size * 0.43
  slotRadius.value = Math.ceil((width / 2 + size) / spacing) + 2
  stage.value?.style.setProperty('--poster-size', `${size}px`)
}


function animate(time: number) {
  const element = stage.value                              // 获取画廊的DOM元素引用
  if (!element || !visible || reducedMotion.value) {       // 如果画廊不存在, 不在视口中, 或者用户开启了减少动画的偏好设置, 则停止动画
    frame = 0
    return
  }

  const elapsed = previousTime ? Math.min((time - previousTime) / 1000, 0.05) : 0       // 计算时间差, 最大为0.05秒, 用于控制动画的平滑度
  const scroll = window.scrollY                                                         // 获取当前滚动位置, 用于计算滚动差
  if (!drag?.active) {                                                                  // 如果没有拖拽, 则根据滚动位置计算目标位置和波动幅度
    const scrollDelta = scroll - previousScroll                                         // 计算滚动差, 用于控制画廊的惯性滚动
    target -= scrollDelta * 0.65                                                        // 根据滚动差计算目标位置, 乘以0.65是为了控制滚动的灵敏度
    const idleSpeed = hovered && element.matches(':has(.cover-poster:hover)') ? 8 : 24  // 根据鼠标是否悬停在画廊上, 设置不同的惯性滚动速度, 悬停时速度较慢, 便于用户查看海报
    target -= elapsed * idleSpeed                                                       // 根据时间差和惯性滚动速度计算目标位置, 用于控制画廊的惯性滚动
    target += velocity * elapsed                                                        // 根据时间差和画廊的速度计算目标位置, 用于控制画廊的惯性滚动
    velocity *= Math.exp(-elapsed * 4)                                                  // 根据时间差和衰减系数计算画廊的速度, 用于控制画廊的惯性滚动, 速度会随着时间逐渐减小
    wave += Math.min(Math.abs(scrollDelta) / 240, 0.18)                                 // 根据滚动差计算波动幅度, 用于控制海报的波动效果, 滚动快时波动幅度大, 滚动慢时波动幅度小
  }
  previousScroll = scroll                                                               // 更新上一帧的滚动位置
  previousTime = time                                                                   // 更新上一帧的时间戳
  position += (target - position) * (1 - Math.exp(-elapsed * 12))                       // 根据目标位置和当前画廊位置计算画廊的当前位置, 用于控制画廊的平滑滚动, 乘以一个衰减系数是为了控制滚动的平滑度
  phase += elapsed * (0.8 + wave)                                                       // 根据时间差和波动幅度计算波动相位, 用于控制海报的波动效果, 波动幅度越大, 波动速度越快
  wave *= Math.exp(-elapsed * 4)                                                        // 根据时间差和衰减系数计算波动幅度, 用于控制海报的波动效果, 波动幅度会随着时间逐渐减小
  center.value = Math.round(-position / spacing)                                        // 根据画廊的当前位置和海报间距计算中心位置索引, 用于控制海报的渲染顺序

  for (const node of element.children) {
    const poster = node as HTMLElement                                                  // 获取每个海报的DOM元素引用
    const index = Number(poster.dataset.index)                                          // 获取每个海报的索引, 用于计算海报的位置和波动效果
    const x = index * spacing + position                                                // 根据海报的索引和画廊的当前位置计算海报的X坐标, 用于控制海报的位置
    const motion = Math.sin(x / 220 - phase) * (7 + Math.min(wave, 1) * 36)             // 根据海报的X坐标和波动相位计算海报的Y坐标, 用于控制海报的波动效果, 波动幅度会随着时间逐渐减小
    const y = -x * 0.33 + motion                                                        // 根据海报的X坐标和波动效果计算海报的Y坐标, 用于控制海报的位置
    poster.style.transform = `translate3d(${x + motion * 0.24}px, ${y}px, 0)`           // 设置海报的CSS transform属性, 用于控制海报的位置和波动效果
    poster.style.zIndex = String(2000 - Math.round(x))                                  // 设置海报的CSS z-index属性, 用于控制海报的层叠顺序, 让靠近中心位置的海报显示在上方
    poster.style.visibility = 'visible'                                                 // 设置海报的CSS visibility属性, 用于控制海报的可见性, 让靠近中心位置的海报显示出来
  }

  frame = requestAnimationFrame(animate)
}

// 更新动画状态, 当画廊进入视口时开始动画, 离开视口时停止动画, 用户开启减少动画的偏好设置时停止动画
function updateMotion() {
  reducedMotion.value = preference?.matches ?? false

  // 如果画廊不在视口中或者用户开启了减少动画的偏好设置, 则取消动画帧, 否则开始动画帧
  if (!visible || reducedMotion.value) {
    cancelAnimationFrame(frame)
    frame = 0
    return
  }
  // 如果画廊在视口中并且用户没有开启减少动画的偏好设置, 则开始动画帧
  if (!frame) {
    previousTime = 0
    previousScroll = window.scrollY
    frame = requestAnimationFrame(animate)
  }
}


function startDrag(event: PointerEvent) {
  // 如果用户开启了减少动画的偏好设置, 或者不是主指针, 或者不是鼠标左键点击, 则不处理拖拽事件
  if (reducedMotion.value || !event.isPrimary || event.button !== 0) return
  velocity = 0                                             // 重置画廊的速度, 用于控制画廊的惯性滚动
  drag = {                                                 // 初始化拖拽状态, 用于计算画廊的拖拽滚动
    id: event.pointerId,
    x: event.clientX,
    y: event.clientY,
    lastX: event.clientX,
    lastTime: event.timeStamp,
    active: false,
  }
}


function moveDrag(event: PointerEvent) {
  if (!drag || event.pointerId !== drag.id) return         // 如果没有拖拽状态, 或者不是当前拖拽指针, 则不处理拖拽事件
  const dx = event.clientX - drag.x                        // 计算拖拽的X偏移量, 用于判断是否激活拖拽状态
  const dy = event.clientY - drag.y                        // 计算拖拽的Y偏移量, 用于判断是否激活拖拽状态
  if (!drag.active) {                                      // 如果拖拽状态没有激活, 则判断是否激活拖拽状态
    if (Math.abs(dx) < 7 || Math.abs(dx) <= Math.abs(dy)) return // 如果X偏移量小于7像素, 或者X偏移量小于等于Y偏移量, 则不激活拖拽状态
    drag.active = true                                     // 激活拖拽状态, 用于计算画廊的拖拽滚动
    stage.value?.setPointerCapture(event.pointerId)        // 捕获拖拽指针, 用于接收拖拽指针的后续事件, 即使鼠标移出画廊区域也能继续拖拽
  }


  // 更新拖拽状态
  const delta = event.clientX - drag.lastX
  const elapsed = Math.max((event.timeStamp - drag.lastTime) / 1000, 0.008)
  target += delta * 1.15
  velocity = Math.max(-1600, Math.min(1600, delta / elapsed))
  wave = Math.max(wave, Math.min(Math.abs(delta) / 25, 1))
  drag.lastX = event.clientX
  drag.lastTime = event.timeStamp
}

// 结束拖拽事件, 当鼠标松开或者拖拽指针丢失时触发
function endDrag(event: PointerEvent) {
  if (event.pointerId !== drag?.id) return
  if (event.type !== 'pointerup' || event.timeStamp - drag.lastTime > 85) velocity = 0
  drag = undefined
}


function enterStage(event: PointerEvent) {
  hovered = event.pointerType === 'mouse'
}

function leaveStage(event: PointerEvent) {
  hovered = false
  endDrag(event)
}

function moveBy(cards: number) {
  target += cards * spacing
  wave = Math.max(wave, 0.45)
}

function onWheel(event: WheelEvent) {
  if (
    reducedMotion.value ||
    (!event.shiftKey && Math.abs(event.deltaX) <= Math.abs(event.deltaY))
  ) {
    return
  }

  const delta = event.shiftKey && !event.deltaX ? event.deltaY : event.deltaX
  const unit =
    event.deltaMode === 1 ? 16 : event.deltaMode === 2 ? (stage.value?.clientWidth ?? 1) : 1
  event.preventDefault()
  target -= delta * unit
  wave = Math.max(wave, Math.min(Math.abs(delta * unit) / 65, 1))
}

// 监听页面加载完成后, 初始化动画状态和观察器
onMounted(() => {
  preference = window.matchMedia('(prefers-reduced-motion: reduce)')
  preference.addEventListener('change', updateMotion)
  observer = new IntersectionObserver(                     // 创建交叉观察器, 用于检测画廊是否在视口中
    ([entry]) => {
      visible = entry?.isIntersecting ?? false
      updateMotion()
    },
    { rootMargin: '120px' },                               // 设置根元素的边距, 用于提前触发动画, 让画廊在进入视口前就开始动画 
  )

  if (stage.value) {                                       // 如果画廊的DOM元素存在, 则开始观察画廊的大小变化和视口交叉状态
    measure()                                              // 测量画廊的大小和海报的尺寸, 用于计算海报的位置和波动效果
    resizeObserver = new ResizeObserver(measure)           // 创建大小观察器, 用于检测画廊的大小变化, 当画廊大小变化时重新测量海报的尺寸
    resizeObserver.observe(stage.value)                    // 开始观察画廊的大小变化
    observer.observe(stage.value)                          // 开始观察画廊的视口交叉状态
  }

  updateMotion()
})

// 监听页面卸载前, 清理动画状态和观察器
onUnmounted(() => {
  cancelAnimationFrame(frame)                              // 取消动画帧, 停止动画
  observer?.disconnect()                                   // 断开交叉观察器, 停止观察画廊的视口交叉状态
  resizeObserver?.disconnect()                             // 断开大小观察器, 停止观察画廊的大小变化
  preference?.removeEventListener('change', updateMotion)  // 移除媒体查询监听器, 停止监听用户是否开启了减少动画的偏好设置
})
</script>

<template>
  <div class="cover-gallery" role="region" aria-label="校园活动封面" :tabindex="!reducedMotion ? 0 : undefined"
    @keydown.left.prevent="moveBy(1)" @keydown.right.prevent="moveBy(-1)">
    <ul class="sr-only">
      <li v-for="activity in activities" :key="activity.id">{{ activity.title }}</li>
    </ul>
    <div ref="stage" class="cover-stage" :class="{ 'cover-stage--static': reducedMotion }" aria-hidden="true"
      @pointerdown="startDrag" @pointermove="moveDrag" @pointerup="endDrag" @pointercancel="endDrag"
      @lostpointercapture="endDrag" @pointerenter="enterStage" @pointerleave="leaveStage" @wheel="onWheel">
      <div v-for="{ activity, index } in posters" :key="index" class="cover-poster" :data-index="index">
        <figure>
          <img :src="activity.coverUrl" alt="" draggable="false" decoding="async" />
          <figcaption>{{ activity.title }}</figcaption>
        </figure>
      </div>
    </div>
  </div>
</template>

<style scoped>
.cover-gallery {
  overflow: hidden;
}

.cover-stage {
  --poster-size: 200px;
  position: relative;
  height: max(38rem, 100svh);
  container-type: inline-size;
  touch-action: pan-y;
  cursor: grab;
  isolation: isolate;
}

.cover-stage:active {
  cursor: grabbing;
}

.cover-poster {
  position: absolute;
  top: calc(57% - var(--poster-size) / 2);
  left: calc(50% - var(--poster-size) / 2);
  width: var(--poster-size);

  visibility: hidden;
  user-select: none;
}

.cover-poster figure {
  position: relative;
  overflow: hidden;
  aspect-ratio: 1;
  border-radius: 0.4rem;
  transform: skewY(12deg);
  background: #25212b;
  transition: transform 240ms ease;
}

.cover-poster img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.cover-poster figcaption {
  position: absolute;
  inset: auto 0 0;
  padding: 2.5rem 1rem 0.9rem;
  background: linear-gradient(transparent, #0a0a0aee);
  color: white;
  font-size: clamp(1rem, 2.2vw, 1.5rem);
  font-weight: 800;
}

@media (max-width: 639px) {
  .cover-poster {
    top: calc(65% - var(--poster-size) / 2);
  }
}

@media (hover: hover) and (prefers-reduced-motion: no-preference) {
  .cover-poster {
    pointer-events: none;
  }

  /* Keep the hover target on the track while the image lifts away from it. */
  .cover-poster::before {
    position: absolute;
    inset: 0;
    transform: skewY(12deg);
    pointer-events: auto;
    content: '';
  }

  .cover-stage:not(:active) .cover-poster:hover figure {
    transform: translateY(-68%) rotate(12deg) skewY(8deg);
  }

  .cover-stage:not(:active) .cover-poster:hover+.cover-poster figure {
    transform: translate(14%, -5%) skewY(12deg);
  }

  .cover-stage:not(:active) .cover-poster:has(+ .cover-poster:hover) figure {
    transform: translate(-14%, 5%) skewY(12deg);
  }
}

.cover-stage--static {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 1rem;
  height: auto;
  padding: 1rem;
  cursor: auto;
}

.cover-stage--static .cover-poster {
  position: static;
  transform: none !important;
  visibility: visible !important;
}

.cover-stage--static .cover-poster figure {
  transform: none;
  transition: none;
}
</style>
