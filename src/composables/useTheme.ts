import { ref, computed } from 'vue';

export type Theme = 'obsidian' | 'snow' | 'sky';
const currentTheme = ref<Theme>('obsidian');

export function useTheme() {
  const themes = [
    { id: 'obsidian', label: '曜石', bg: 'bg-[#0A0A0A]', text: 'text-white', icon: 'Box' },
    { id: 'snow', label: '极简', bg: 'bg-[#F2F4F7]', text: 'text-slate-900', icon: 'Wind' },
    { id: 'sky', label: '远山', bg: 'bg-[#020D1F]', text: 'text-blue-50', icon: 'Cloud' },
  ];

  const themeClasses = computed(() => {
    return {
      obsidian: {
        bg: 'bg-[#0A0A0A]',
        surface: 'bg-[#121212]',
        border: 'border-white/10',
        text: 'text-white',
        muted: 'text-white/30',
        item: 'bg-white/5',
        accent: 'bg-white text-black',
        grid: 'rgba(255, 255, 255, 0.05)'
      },
      snow: {
        bg: 'bg-[#F2F4F7]',
        surface: 'bg-white shadow-[0_0_50px_rgba(0,0,0,0.02)]',
        border: 'border-slate-200',
        text: 'text-slate-900',
        muted: 'text-slate-400',
        item: 'bg-slate-50',
        accent: 'bg-slate-900 text-white shadow-xl shadow-slate-200',
        grid: 'rgba(0, 0, 0, 0.04)'
      },
      sky: {
        bg: 'bg-[#020D1F]',
        surface: 'bg-[#0A192F]',
        border: 'border-blue-500/10',
        text: 'text-blue-50',
        muted: 'text-blue-500/40',
        item: 'bg-blue-500/5',
        accent: 'bg-blue-400 text-[#020D1F] shadow-xl shadow-blue-500/10',
        grid: 'rgba(59, 130, 246, 0.05)'
      }
    }[currentTheme.value];
  });

  return {
    currentTheme,
    themes,
    themeClasses
  };
}
