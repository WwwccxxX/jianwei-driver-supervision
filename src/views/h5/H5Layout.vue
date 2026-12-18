<template>
  <div class="h5-shell">
    <div class="shell-page" :class="{ 'shell-page--with-nav': showNav }">
      <router-view />
    </div>

    <nav v-if="showNav" class="bottom-nav">
      <RouterLink v-for="item in navItems" :key="item.to" :to="item.to" class="bottom-nav__item" :class="{ 'is-active': route.path === item.to }">
        <component :is="item.icon" :size="18" class="bottom-nav__icon" />
        <span class="bottom-nav__label">{{ item.label }}</span>
      </RouterLink>
    </nav>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue';
import { useRoute } from 'vue-router';
import { FileWarning, House, IdCard, Route, ScrollText } from 'lucide-vue-next';

const route = useRoute();

const navItems = [
  { to: '/h5/home', label: '首页', icon: House },
  { to: '/h5/trips', label: '行程', icon: Route },
  { to: '/h5/violations', label: '违规', icon: FileWarning },
  { to: '/h5/reports', label: '报告', icon: ScrollText },
  { to: '/h5/profile', label: '我的', icon: IdCard },
];

const hideNavRoutes = new Set(['/h5/login']);
const showNav = computed(() => !hideNavRoutes.has(route.path));
</script>

<style scoped>
.h5-shell { min-height: 100vh; background: linear-gradient(180deg, #f3f8ff 0%, #f8fbff 38%, #ffffff 100%); color: #0f172a; }
.shell-page { min-height: 100vh; }
.shell-page--with-nav { padding-bottom: 96px; }
.bottom-nav { position: fixed; left: 12px; right: 12px; bottom: calc(env(safe-area-inset-bottom, 0px) + 12px); height: 70px; border-radius: 24px; background: rgba(255,255,255,0.98); box-shadow: 0 16px 34px rgba(148, 163, 184, 0.18); backdrop-filter: blur(18px); display: grid; grid-template-columns: repeat(5, 1fr); align-items: center; padding: 0 8px; z-index: 20; border: 1px solid rgba(219, 234, 254, 0.95); }
.bottom-nav__item { display: flex; flex-direction: column; align-items: center; justify-content: center; text-decoration: none; color: #94a3b8; gap: 4px; padding-top: 2px; }
.bottom-nav__icon { line-height: 1; }
.bottom-nav__label { font-size: 11px; font-weight: 600; }
.bottom-nav__item.is-active { color: #2563eb; }
</style>
