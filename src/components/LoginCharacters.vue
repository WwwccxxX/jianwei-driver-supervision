<script setup lang="ts">
import { ref, onMounted, onUnmounted, watch } from 'vue';

const props = defineProps<{
  isTyping: boolean;
  isPasswordFocused: boolean;
  showPassword: boolean;
  isLoginError: boolean;
  mirrored?: boolean;
}>();

const mousePos = ref({ x: 0, y: 0 });
const isPurpleBlinking = ref(false);
const isBlackBlinking = ref(false);
const isPurplePeeking = ref(false);
const isLookingAtEachOther = ref(false);
const typingTimer = ref<ReturnType<typeof setTimeout> | null>(null);

// Template Refs
const charPurple = ref<HTMLElement | null>(null);
const charBlack = ref<HTMLElement | null>(null);
const charOrange = ref<HTMLElement | null>(null);
const charYellow = ref<HTMLElement | null>(null);
const purpleEyeL = ref<HTMLElement | null>(null);
const blackEyeL = ref<HTMLElement | null>(null);
const orangePupilL = ref<HTMLElement | null>(null);
const yellowPupilL = ref<HTMLElement | null>(null);

// Performance Optimization: Cache centers to avoid getBoundingClientRect in RAF loop
const centers = {
  purple: { x: 0, y: 0 },
  black: { x: 0, y: 0 },
  orange: { x: 0, y: 0 },
  yellow: { x: 0, y: 0 },
  purpleEye: { x: 0, y: 0 },
  blackEye: { x: 0, y: 0 },
  orangePupil: { x: 0, y: 0 },
  yellowPupil: { x: 0, y: 0 }
};

const updateCenters = () => {
  const getCenter = (el: HTMLElement | null, yOffsetRatio = 0.5) => {
    if (!el) return { x: 0, y: 0 };
    const rect = el.getBoundingClientRect();
    return {
      x: rect.left + rect.width / 2,
      y: rect.top + rect.height * yOffsetRatio
    };
  };

  centers.purple = getCenter(charPurple.value, 1/3);
  centers.black = getCenter(charBlack.value, 1/3);
  centers.orange = getCenter(charOrange.value, 1/3);
  centers.yellow = getCenter(charYellow.value, 1/3);
  
  centers.purpleEye = getCenter(purpleEyeL.value);
  centers.blackEye = getCenter(blackEyeL.value);
  centers.orangePupil = getCenter(orangePupilL.value);
  centers.yellowPupil = getCenter(yellowPupilL.value);
};

const handleMouseMove = (e: MouseEvent) => {
  mousePos.value = { x: e.clientX, y: e.clientY };
};

const handleResize = () => {
  updateCenters();
};

onMounted(() => {
  window.addEventListener('mousemove', handleMouseMove);
  window.addEventListener('resize', handleResize);
  // Small delay to ensure layout is stable
  setTimeout(updateCenters, 100);
  scheduleBlinkPurple();
  scheduleBlinkBlack();
});

onUnmounted(() => {
  window.removeEventListener('mousemove', handleMouseMove);
  window.removeEventListener('resize', handleResize);
  if (typingTimer.value) clearTimeout(typingTimer.value);
});

watch(() => props.isTyping, (typing) => {
  if (typing) {
    isLookingAtEachOther.value = true;
    if (typingTimer.value) clearTimeout(typingTimer.value);
    typingTimer.value = setTimeout(() => {
      isLookingAtEachOther.value = false;
    }, 800);
  } else {
    isLookingAtEachOther.value = false;
  }
});

watch(() => props.showPassword, (show) => {
  if (show) schedulePeek();
});

function scheduleBlinkPurple() {
  setTimeout(() => {
    isPurpleBlinking.value = true;
    setTimeout(() => {
      isPurpleBlinking.value = false;
      scheduleBlinkPurple();
    }, 150);
  }, Math.random() * 4000 + 3000);
}

function scheduleBlinkBlack() {
  setTimeout(() => {
    isBlackBlinking.value = true;
    setTimeout(() => {
      isBlackBlinking.value = false;
      scheduleBlinkBlack();
    }, 150);
  }, Math.random() * 4000 + 3000);
}

function schedulePeek() {
  if (props.showPassword) {
    setTimeout(() => {
      if (props.showPassword) {
        isPurplePeeking.value = true;
        setTimeout(() => {
          isPurplePeeking.value = false;
          schedulePeek();
        }, 800);
      }
    }, Math.random() * 3000 + 2000);
  }
}

const getCharStylesFromCenter = (centerX: number, centerY: number) => {
  let dx = mousePos.value.x - centerX;
  const dy = mousePos.value.y - centerY;
  
  if (props.mirrored) dx = -dx;
  
  const faceX = Math.max(-15, Math.min(15, dx / 20));
  const faceY = Math.max(-10, Math.min(10, dy / 30));
  const bodySkew = Math.max(-6, Math.min(6, -dx / 120));
  
  return { faceX, faceY, bodySkew };
};

const getPupilOffsetFromCenter = (centerX: number, centerY: number, maxDist: number) => {
  let dx = mousePos.value.x - centerX;
  const dy = mousePos.value.y - centerY;
  
  if (props.mirrored) dx = -dx;
  
  const dist = Math.min(Math.sqrt(dx * dx + dy * dy), maxDist);
  const angle = Math.atan2(dy, dx);
  
  return { x: Math.cos(angle) * dist, y: Math.sin(angle) * dist };
};

const purpleStyles = ref({ faceX: 0, faceY: 0, bodySkew: 0, pupilX: 0, pupilY: 0 });
const blackStyles = ref({ faceX: 0, faceY: 0, bodySkew: 0, pupilX: 0, pupilY: 0 });
const orangeStyles = ref({ faceX: 0, faceY: 0, bodySkew: 0, pupilX: 0, pupilY: 0 });
const yellowStyles = ref({ faceX: 0, faceY: 0, bodySkew: 0, pupilX: 0, pupilY: 0 });

const updateAllStyles = () => {
  const p = getCharStylesFromCenter(centers.purple.x, centers.purple.y);
  const pPo = getPupilOffsetFromCenter(centers.purpleEye.x, centers.purpleEye.y, 5);
  purpleStyles.value = { ...p, pupilX: pPo.x, pupilY: pPo.y };

  const b = getCharStylesFromCenter(centers.black.x, centers.black.y);
  const bPo = getPupilOffsetFromCenter(centers.blackEye.x, centers.blackEye.y, 4);
  blackStyles.value = { ...b, pupilX: bPo.x, pupilY: bPo.y };

  const o = getCharStylesFromCenter(centers.orange.x, centers.orange.y);
  const oPo = getPupilOffsetFromCenter(centers.orangePupil.x, centers.orangePupil.y, 5);
  orangeStyles.value = { ...o, pupilX: oPo.x, pupilY: oPo.y };

  const y = getCharStylesFromCenter(centers.yellow.x, centers.yellow.y);
  const yPo = getPupilOffsetFromCenter(centers.yellowPupil.x, centers.yellowPupil.y, 5);
  yellowStyles.value = { ...y, pupilX: yPo.x, pupilY: yPo.y };
};

let rafId: number;
const loop = () => {
  if (!props.isTyping && !props.isLoginError) {
    updateAllStyles();
  }
  rafId = requestAnimationFrame(loop);
};

onMounted(() => {
  rafId = requestAnimationFrame(loop);
});

onUnmounted(() => {
  cancelAnimationFrame(rafId);
});
</script>

<template>
  <div class="characters-scene relative w-[480px] h-[360px] pointer-events-none scale-75 md:scale-100 origin-bottom">
    <!-- Purple character -->
    <div 
      ref="charPurple"
      class="character char-purple absolute bottom-0 left-[60px] w-[170px] bg-[#6C3FF5] rounded-t-[10px] z-[1] transition-all duration-700 ease-in-out origin-bottom"
      :style="{
        height: props.isPasswordFocused && !props.showPassword ? '410px' : '370px',
        transform: props.isPasswordFocused && !props.showPassword 
          ? 'skewX(-14deg) translateX(-20px)' 
          : props.isTyping 
            ? `skewX(${(purpleStyles.bodySkew || 0) - 12}deg) translateX(40px)` 
            : `skewX(${purpleStyles.bodySkew}deg)`
      }"
    >
      <div 
        class="eyes absolute flex transition-all duration-700 ease-in-out"
        :class="{ 'shake-head': props.isLoginError }"
        :style="{
          left: props.isLoginError ? '30px' : (props.isPasswordFocused && !props.showPassword ? '20px' : (props.showPassword ? '20px' : (isLookingAtEachOther ? '55px' : (45 + purpleStyles.faceX) + 'px'))),
          top: props.isLoginError ? '55px' : (props.isPasswordFocused && !props.showPassword ? '25px' : (props.showPassword ? '35px' : (isLookingAtEachOther ? '65px' : (40 + purpleStyles.faceY) + 'px'))),
          gap: '28px'
        }"
      >
        <div class="eyeball w-[18px] bg-white rounded-full flex items-center justify-center overflow-hidden transition-[height] duration-150" :style="{ height: isPurpleBlinking ? '2px' : '18px' }">
          <div ref="purpleEyeL" class="pupil w-[7px] h-[7px] bg-[#2D2D2D] rounded-full transition-transform duration-100" :style="{ transform: props.isLoginError ? 'translate(-3px, 4px)' : (props.isPasswordFocused && !props.showPassword ? 'translate(-5px, -5px)' : (props.showPassword ? `translate(${isPurplePeeking ? 4 : -4}px, ${isPurplePeeking ? 5 : -4}px)` : (isLookingAtEachOther ? 'translate(3px, 4px)' : `translate(${purpleStyles.pupilX}px, ${purpleStyles.pupilY}px)`))) }"></div>
        </div>
        <div class="eyeball w-[18px] bg-white rounded-full flex items-center justify-center overflow-hidden transition-[height] duration-150" :style="{ height: isPurpleBlinking ? '2px' : '18px' }">
          <div class="pupil w-[7px] h-[7px] bg-[#2D2D2D] rounded-full transition-transform duration-100" :style="{ transform: props.isLoginError ? 'translate(-3px, 4px)' : (props.isPasswordFocused && !props.showPassword ? 'translate(-5px, -5px)' : (props.showPassword ? `translate(${isPurplePeeking ? 4 : -4}px, ${isPurplePeeking ? 5 : -4}px)` : (isLookingAtEachOther ? 'translate(3px, 4px)' : `translate(${purpleStyles.pupilX}px, ${purpleStyles.pupilY}px)`))) }"></div>
        </div>
      </div>
    </div>

    <!-- Black character -->
    <div 
      ref="charBlack"
      class="character char-black absolute bottom-0 left-[220px] w-[115px] h-[290px] bg-[#2D2D2D] rounded-t-[8px] z-[2] transition-all duration-700 ease-in-out origin-bottom"
      :style="{
        transform: props.isPasswordFocused && !props.showPassword 
          ? 'skewX(12deg) translateX(-10px)' 
          : isLookingAtEachOther 
            ? `skewX(${(blackStyles.bodySkew || 0) * 1.5 + 10}deg) translateX(20px)` 
            : props.isTyping 
              ? `skewX(${(blackStyles.bodySkew || 0) * 1.5}deg)` 
              : `skewX(${blackStyles.bodySkew}deg)`
      }"
    >
      <div 
        class="eyes absolute flex transition-all duration-700 ease-in-out"
        :class="{ 'shake-head': props.isLoginError }"
        :style="{
          left: props.isLoginError ? '15px' : (props.isPasswordFocused && !props.showPassword ? '10px' : (props.showPassword ? '10px' : (26 + blackStyles.faceX) + 'px')),
          top: props.isLoginError ? '40px' : (props.isPasswordFocused && !props.showPassword ? '20px' : (props.showPassword ? '28px' : (32 + blackStyles.faceY) + 'px')),
          gap: '20px'
        }"
      >
        <div class="eyeball w-[16px] bg-white rounded-full flex items-center justify-center overflow-hidden transition-[height] duration-150" :style="{ height: isBlackBlinking ? '2px' : '16px' }">
          <div ref="blackEyeL" class="pupil w-[6px] h-[6px] bg-[#2D2D2D] rounded-full transition-transform duration-100" :style="{ transform: props.isLoginError ? 'translate(-3px, 4px)' : (props.isPasswordFocused && !props.showPassword ? 'translate(-4px, -5px)' : (props.showPassword ? 'translate(-4px, -4px)' : (isLookingAtEachOther ? 'translate(0px, -4px)' : `translate(${blackStyles.pupilX}px, ${blackStyles.pupilY}px)`))) }"></div>
        </div>
        <div class="eyeball w-[16px] bg-white rounded-full flex items-center justify-center overflow-hidden transition-[height] duration-150" :style="{ height: isBlackBlinking ? '2px' : '16px' }">
          <div class="pupil w-[6px] h-[6px] bg-[#2D2D2D] rounded-full transition-transform duration-100" :style="{ transform: props.isLoginError ? 'translate(-3px, 4px)' : (props.isPasswordFocused && !props.showPassword ? 'translate(-4px, -5px)' : (props.showPassword ? 'translate(-4px, -4px)' : (isLookingAtEachOther ? 'translate(0px, -4px)' : `translate(${blackStyles.pupilX}px, ${blackStyles.pupilY}px)`))) }"></div>
        </div>
      </div>
    </div>

    <!-- Orange character -->
    <div 
      ref="charOrange"
      class="character char-orange absolute bottom-0 left-0 w-[230px] h-[190px] bg-[#FF9B6B] rounded-t-[115px] z-[3] transition-all duration-700 ease-in-out origin-bottom"
      :style="{
        transform: props.showPassword ? 'skewX(0deg)' : `skewX(${orangeStyles.bodySkew}deg)`
      }"
    >
      <div 
        class="eyes absolute flex transition-all duration-700 ease-in-out"
        :class="{ 'shake-head': props.isLoginError }"
        :style="{
          left: props.isLoginError ? '60px' : (props.isPasswordFocused && !props.showPassword ? '50px' : (props.showPassword ? '50px' : (82 + orangeStyles.faceX) + 'px')),
          top: props.isLoginError ? '95px' : (props.isPasswordFocused && !props.showPassword ? '75px' : (props.showPassword ? '85px' : (90 + orangeStyles.faceY) + 'px')),
          gap: '28px'
        }"
      >
        <div ref="orangePupilL" class="bare-pupil w-[12px] h-[12px] bg-[#2D2D2D] rounded-full transition-transform duration-700 ease-in-out" :style="{ transform: props.isLoginError ? 'translate(-3px, 4px)' : (props.isPasswordFocused && !props.showPassword ? 'translate(-5px, -5px)' : (props.showPassword ? 'translate(-5px, -4px)' : `translate(${orangeStyles.pupilX}px, ${orangeStyles.pupilY}px)`)) }"></div>
        <div class="bare-pupil w-[12px] h-[12px] bg-[#2D2D2D] rounded-full transition-transform duration-700 ease-in-out" :style="{ transform: props.isLoginError ? 'translate(-3px, 4px)' : (props.isPasswordFocused && !props.showPassword ? 'translate(-5px, -5px)' : (props.showPassword ? 'translate(-5px, -4px)' : `translate(${orangeStyles.pupilX}px, ${orangeStyles.pupilY}px)`)) }"></div>
      </div>
      <div 
        class="orange-mouth absolute w-[28px] h-[14px] border-[3px] border-[#2D2D2D] border-t-0 rounded-b-[14px] transition-all duration-700 ease-in-out"
        :class="{ 'visible opacity-100': props.isLoginError, 'opacity-0': !props.isLoginError, 'shake-head': props.isLoginError }"
        :style="{
          left: props.isLoginError ? (80 + orangeStyles.faceX) + 'px' : '90px',
          top: props.isLoginError ? '130px' : '120px'
        }"
      ></div>
    </div>

    <!-- Yellow character -->
    <div 
      ref="charYellow"
      class="character char-yellow absolute bottom-0 left-[290px] w-[135px] h-[215px] bg-[#E8D754] rounded-t-[68px] z-[4] transition-all duration-700 ease-in-out origin-bottom"
      :style="{
        transform: props.showPassword ? 'skewX(0deg)' : `skewX(${yellowStyles.bodySkew}deg)`
      }"
    >
      <div 
        class="eyes absolute flex transition-all duration-700 ease-in-out"
        :class="{ 'shake-head': props.isLoginError }"
        :style="{
          left: props.isLoginError ? '35px' : (props.isPasswordFocused && !props.showPassword ? '20px' : (props.showPassword ? '20px' : (52 + yellowStyles.faceX) + 'px')),
          top: props.isLoginError ? '45px' : (props.isPasswordFocused && !props.showPassword ? '30px' : (props.showPassword ? '35px' : (40 + yellowStyles.faceY) + 'px')),
          gap: '20px'
        }"
      >
        <div ref="yellowPupilL" class="bare-pupil w-[12px] h-[12px] bg-[#2D2D2D] rounded-full transition-transform duration-700 ease-in-out" :style="{ transform: props.isLoginError ? 'translate(-3px, 4px)' : (props.isPasswordFocused && !props.showPassword ? 'translate(-5px, -5px)' : (props.showPassword ? 'translate(-5px, -4px)' : `translate(${yellowStyles.pupilX}px, ${yellowStyles.pupilY}px)`)) }"></div>
        <div class="bare-pupil w-[12px] h-[12px] bg-[#2D2D2D] rounded-full transition-transform duration-700 ease-in-out" :style="{ transform: props.isLoginError ? 'translate(-3px, 4px)' : (props.isPasswordFocused && !props.showPassword ? 'translate(-5px, -5px)' : (props.showPassword ? 'translate(-5px, -4px)' : `translate(${yellowStyles.pupilX}px, ${yellowStyles.pupilY}px)`)) }"></div>
      </div>
      <div 
        class="yellow-mouth absolute w-[50px] h-[4px] bg-[#2D2D2D] rounded-[2px] transition-all duration-700 ease-in-out"
        :class="{ 'shake-head': props.isLoginError }"
        :style="{
          left: props.isLoginError ? '30px' : (props.isPasswordFocused && !props.showPassword ? '15px' : (props.showPassword ? '10px' : (40 + yellowStyles.faceX) + 'px')),
          top: props.isLoginError ? '92px' : (props.isPasswordFocused && !props.showPassword ? '78px' : (props.showPassword ? '88px' : (88 + yellowStyles.faceY) + 'px')),
          transform: props.isLoginError ? 'rotate(-8deg)' : 'rotate(0deg)'
        }"
      ></div>
    </div>
  </div>
</template>

<style scoped>
@keyframes shakeHead {
  0%, 100% { translate: 0 0; }
  10%  { translate: -9px 0; }
  20%  { translate: 7px 0; }
  30%  { translate: -6px 0; }
  40%  { translate: 5px 0; }
  50%  { translate: -4px 0; }
  60%  { translate: 3px 0; }
  70%  { translate: -2px 0; }
  80%  { translate: 1px 0; }
  90%  { translate: -0.5px 0; }
}

.shake-head {
  animation: shakeHead 0.8s cubic-bezier(0.36, 0.07, 0.19, 0.97) both;
}
</style>
