<script setup lang="ts">
import { ref, onMounted, onUnmounted, computed } from 'vue';
import { useTheme } from './composables/useTheme';

const { currentTheme } = useTheme();
const cursorRef = ref<HTMLElement | null>(null);
const followerRef = ref<HTMLElement | null>(null);
const isHovering = ref(false);

const mouse = { x: 0, y: 0 };
const cursor = { x: 0, y: 0 };
const follower = { x: 0, y: 0 };

const handleMouseMove = (e: MouseEvent) => {
  mouse.x = e.clientX;
  mouse.y = e.clientY;
};

const handleMouseOver = (e: MouseEvent) => {
  const target = e.target as HTMLElement;
  if (target && target.closest('button, a, .interactive, select, input, textarea')) {
    isHovering.value = true;
  } else {
    isHovering.value = false;
  }
};

let rafId: number;
const render = () => {
  if (cursorRef.value && followerRef.value) {
    // Linear interpolation (lerp) for smooth but responsive follower
    cursor.x = mouse.x;
    cursor.y = mouse.y;
    
    // Follower follows with a bit of delay for the "trail" effect
    follower.x += (mouse.x - follower.x) * 0.15;
    follower.y += (mouse.y - follower.y) * 0.15;

    cursorRef.value.style.transform = `translate3d(${cursor.x - 10}px, ${cursor.y - 10}px, 0) scale(${isHovering.value ? 2.5 : 1})`;
    followerRef.value.style.transform = `translate3d(${follower.x - 20}px, ${follower.y - 20}px, 0) scale(${isHovering.value ? 1.5 : 1})`;
    followerRef.value.style.opacity = isHovering.value ? '0' : '1';
  }
  rafId = requestAnimationFrame(render);
};

onMounted(() => {
  window.addEventListener('mousemove', handleMouseMove, { passive: true });
  window.addEventListener('mouseover', handleMouseOver);
  rafId = requestAnimationFrame(render);
});

onUnmounted(() => {
  window.removeEventListener('mousemove', handleMouseMove);
  window.removeEventListener('mouseover', handleMouseOver);
  cancelAnimationFrame(rafId);
});
</script>

<template>
  <div class="relative min-h-screen bg-background overflow-x-hidden selection:bg-white selection:text-black">
    <div class="noise-overlay" />
    
    <!-- Custom Cursor -->
    <div
      ref="cursorRef"
      :class="['custom-cursor hidden md:block', currentTheme]"
    />
    <div
      ref="followerRef"
      :class="['custom-cursor-follower hidden md:block', currentTheme]"
    />

    <router-view v-slot="{ Component }">
      <transition 
        enter-active-class="transition duration-700 ease-out"
        enter-from-class="opacity-0"
        enter-to-class="opacity-100"
        leave-active-class="transition duration-500 ease-in"
        leave-from-class="opacity-100"
        leave-to-class="opacity-0"
        mode="out-in"
      >
        <component :is="Component" />
      </transition>
    </router-view>
  </div>
</template>

<style>
.custom-cursor {
  position: fixed;
  top: 0;
  left: 0;
  width: 20px;
  height: 20px;
  background: white;
  border-radius: 50%;
  pointer-events: none;
  z-index: 9999;
  mix-blend-mode: difference;
  will-change: transform;
  transition: transform 0.1s ease-out, opacity 0.3s ease;
}

.custom-cursor.snow {
  background: #C3B091; /* Khaki */
  mix-blend-mode: normal;
  box-shadow: 0 0 20px rgba(195, 176, 145, 0.3);
}

.custom-cursor-follower {
  position: fixed;
  top: 0;
  left: 0;
  width: 40px;
  height: 40px;
  border: 1px solid rgba(255, 255, 255, 0.3);
  border-radius: 50%;
  pointer-events: none;
  z-index: 9998;
  will-change: transform;
  transition: transform 0.1s ease-out, opacity 0.3s ease;
}

.custom-cursor-follower.snow {
  border-color: rgba(195, 176, 145, 0.4);
}
</style>
