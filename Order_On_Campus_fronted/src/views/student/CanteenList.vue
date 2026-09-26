<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { canteenApi } from '@/api/canteen'
import { NSkeleton, NCard, NIcon, NTag, NEmpty, NText } from 'naive-ui'
import { LocationOutline, ChevronForwardOutline, ChevronBackOutline } from '@vicons/ionicons5'

const slides = ['/images/canteen-1.jpg', '/images/canteen-2.jpg', '/images/canteen-3.jpg']
const currentSlide = ref(0)
let slideTimer = null

function startSlideshow() {
  slideTimer = setInterval(() => {
    currentSlide.value = (currentSlide.value + 1) % slides.length
  }, 4500)
}

onMounted(() => startSlideshow())
onUnmounted(() => clearInterval(slideTimer))

const router = useRouter()
const canteens = ref([])
const loading = ref(true)

onMounted(async () => {
  try { const res = await canteenApi.list({ status: 1 }); canteens.value = res.data.records || [] } catch {}
  finally { loading.value = false }
})
</script>

<template>
  <div class="canteen-page">
    <div class="hero-banner">
      <div class="hero-slides">
        <img v-for="(img, i) in slides" :key="i" :src="img" class="hero-slide" :class="{ active: currentSlide === i }" alt="食堂轮播" />
      </div>
      <div class="hero-overlay"></div>
      <div class="hero-content">
        <p class="hero-subtitle">ORDER ON CAMPUS</p>
        <h1 class="hero-title">探索美味</h1>
        <p class="hero-desc">选择食堂，开始你的点餐之旅</p>
      </div>
      <button class="hero-arrow left" @click="currentSlide = (currentSlide - 1 + slides.length) % slides.length" aria-label="上一张">
        <NIcon :component="ChevronBackOutline" size="28" />
      </button>
      <button class="hero-arrow right" @click="currentSlide = (currentSlide + 1) % slides.length" aria-label="下一张">
        <NIcon :component="ChevronForwardOutline" size="28" />
      </button>
      <div class="hero-dots">
        <button v-for="(img, i) in slides" :key="i" class="hero-dot" :class="{ active: currentSlide === i }" @click="currentSlide = i" />
      </div>
    </div>

    <div class="content-section">
      <div class="section-header">
        <h2 class="section-title">全部食堂</h2>
        <NText depth="3">点击卡片进入菜单浏览</NText>
      </div>

      <div v-if="loading" class="loading-skeleton">
        <NSkeleton v-for="i in 3" :key="i" height="200px" :sharp="false" class="skeleton-card" />
      </div>

      <div v-else-if="canteens.length" class="canteen-grid">
        <NCard v-for="c in canteens" :key="c.id" hoverable class="canteen-card" @click="router.push(`/canteen/${c.id}`)">
          <!-- Full-card background image -->
          <img :src="c.image || `/images/canteen-${(c.id % 3) + 1}.jpg`" :alt="c.name" class="canteen-bg" loading="lazy"
               @error="$event.target.src = `/images/canteen-${(c.id % 3) + 1}.jpg`" />

          <!-- Gradient overlay -->
          <div class="canteen-overlay"></div>

          <!-- Status badge -->
          <div class="canteen-tag">
            <span class="status-badge">营业中</span>
          </div>

          <!-- Text content overlaid on image -->
          <div class="canteen-info">
            <div class="canteen-info-top">
              <h3 class="canteen-name">{{ c.name }}</h3>
              <span class="canteen-windows">{{ c.windowCount }} 个窗口</span>
            </div>
            <div class="canteen-info-middle">
              <NText class="canteen-desc">{{ c.description }}</NText>
              <div class="canteen-address">
                <NIcon size="13" color="rgba(255,255,255,0.65)" :component="LocationOutline" />
                <span class="address-text">{{ c.address }}</span>
              </div>
            </div>
            <span class="enter-hint">进入菜单 →</span>
          </div>
        </NCard>
      </div>

      <NEmpty v-else description="暂无食堂数据" style="margin-top:60px;" />
    </div>
  </div>
</template>

<style scoped>
.canteen-page { width: 100%; }

.content-section {
  max-width: 1600px;
  margin: 0 auto;
  padding: 32px 24px 48px;
  width: 100%;
}
.section-header {
  margin: 32px 0 24px;
}
.section-title {
  margin: 0;
  font-size: 1.5rem;
  display: flex;
  align-items: center;
  gap: 8px;
}

.hero-banner{
  position: relative;
  max-width: 99%;
  height: 300px;
  border-radius: 3px;
  margin:10px auto 0;
  overflow: hidden;
}
.hero-slides { position: absolute; inset: 0;}
.hero-slide {
  position: absolute; inset: 0; width: 100%; height: 100%;
  object-fit: cover; opacity: 0;
  transition: opacity 1.2s ease-out;
}
.hero-slide.active { opacity: 1; }
.hero-overlay {
  position: absolute; inset: 0; z-index: 1;
  background: linear-gradient(180deg, rgba(0,0,0,0.30) 0%, rgba(0,0,0,0.55) 100%);
}
.hero-content { position: relative; z-index: 2; text-align: center; padding-top: 70px; }
.hero-subtitle { font-family: monospace; font-size: 0.85rem; letter-spacing: 4px; color: rgba(255,255,255,0.7); margin: 0; text-transform: uppercase; }
.hero-title { font-size: 3.2rem; color: #fff; margin: 8px 0 4px; text-shadow: 0 2px 12px rgba(0,0,0,0.3); }
.hero-desc { font-size: 1.1rem; color: rgba(255,255,255,0.75); margin: 0; }

.hero-dots {
  position: absolute; bottom: 18px; left: 50%; transform: translateX(-50%);
  z-index: 3; display: flex; gap: 10px;
}
.hero-dot {
  width: 10px; height: 10px; border-radius: 50%;
  border: 2px solid rgba(255,255,255,0.6);
  background: transparent; cursor: pointer;
  transition: all .3s ease-out; padding: 0;
}
.hero-dot.active {
  background: #fff; border-color: #fff;
  transform: scale(1.25); box-shadow: 0 0 8px rgba(255,255,255,0.4);
}

.hero-arrow {
  position: absolute; top: 50%; transform: translateY(-50%);
  z-index: 3; width: 44px; height: 44px;
  border: none; border-radius: 50%;
  background: rgba(255,255,255,0.15);
  backdrop-filter: blur(6px);
  color: rgba(255,255,255,0.8);
  cursor: pointer; display: flex; align-items: center; justify-content: center;
  transition: all .25s ease-out;
  padding: 0;
}
.hero-arrow.left { left: 16px; }
.hero-arrow.right { right: 16px; }
.hero-arrow:hover {
  background: rgba(255,255,255,0.35);
  color: #fff;
  transform: translateY(-50%) scale(1.1);
}

.canteen-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(420px, 1fr));
  gap: 12px;
}
.canteen-card {
  position: relative;
  height: 260px;
  padding: 0 !important;
  border-radius: 14px !important;
  overflow: hidden;
  cursor: pointer;
  border: none !important;
  transition: transform .35s ease, box-shadow .35s ease;
}
.canteen-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 12px 32px rgba(0,0,0,0.18) !important;
}

/* Full-card background image */
.canteen-bg {
  position: absolute; inset: 0; width: 100%; height: 100%;
  object-fit: cover;
  transition: transform .5s ease;
}
.canteen-bg-placeholder {
  background: linear-gradient(135deg, #4F8BC9, #5A96D4);
}
.canteen-card:hover .canteen-bg { transform: scale(1.06); }

/* Gradient overlay for text readability */
.canteen-overlay {
  position: absolute; inset: 0; z-index: 1;
  background: linear-gradient(180deg,
    rgba(0,0,0,0.10) 0%,
    rgba(0,0,0,0.15) 40%,
    rgba(0,0,0,0.60) 75%,
    rgba(0,0,0,0.75) 100%
  );
  pointer-events: none;
}

/* Status badge */
.canteen-tag {
  position: absolute; top: 14px; right: 14px; z-index: 2;
}
.status-badge {
  font-size: 0.72rem; font-weight: 600; padding: 3px 12px;
  background: rgba(45,139,110,0.88); color: #fff;
  border-radius: 20px;
  backdrop-filter: blur(6px);
}

/* Overlaid text content */
.canteen-info {
  position: absolute; bottom: 0; left: 0; right: 0; z-index: 2;
  padding: 20px 28px 18px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.canteen-info-top {
  display: flex;
  align-items: center;
  gap: 8px;
}
.canteen-name {
  margin: 0;
  font-size: 1.2rem;
  font-weight: 700;
  color: #fff;
  text-shadow: 0 1px 8px rgba(0,0,0,0.25);
}
.canteen-windows {
  font-size: 0.72rem;
  color: rgba(255,255,255,0.75);
  background: rgba(255,255,255,0.15);
  padding: 2px 10px;
  border-radius: 20px;
  font-weight: 500;
  backdrop-filter: blur(4px);
}
.canteen-info-middle {
  display: flex;
  flex-direction: column;
  gap: 3px;
  margin-top: 2px;
}
.canteen-desc {
  font-size: 0.85rem;
  color: rgba(255,255,255,0.78) !important;
  display: block;
  text-shadow: 0 1px 4px rgba(0,0,0,0.2);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.canteen-address {
  display: flex;
  align-items: center;
  gap: 5px;
}
.address-text {
  font-size: 0.78rem;
  color: rgba(255,255,255,0.6);
}
.enter-hint {
  position: absolute;
  right: 20px;
  bottom: 20px;
  font-size: 0.78rem;
  color: rgba(255,255,255,0.8);
  font-weight: 600;
  opacity: 0;
  transform: translateX(-6px);
  transition: all .25s ease;
}
.canteen-card:hover .enter-hint {
  opacity: 1;
  transform: translateX(0);
}
.loading-skeleton {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.skeleton-card { border-radius: 12px; }

@media (max-width: 900px) {
  .canteen-grid { grid-template-columns: 1fr; }
  .hero-title { font-size: 2.4rem; }
  .content-section { padding: 0 16px 32px; }
}
</style>