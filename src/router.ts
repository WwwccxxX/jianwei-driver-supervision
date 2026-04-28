import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router';
import Landing from './views/Landing.vue';
import Login from './views/Login.vue';
import Admin from './views/Admin.vue';
import { 
  History, UserCog, ShieldAlert, Megaphone, 
  FileBarChart, Newspaper, Settings, LayoutDashboard,
  ShieldCheck, Users, Radio
} from 'lucide-vue-next';

const routes: RouteRecordRaw[] = [
  { path: '/', component: Landing },
  { path: '/login', component: Login },
  { 
    path: '/admin', 
    component: Admin,
    redirect: '/admin/monitor',
    children: [
      { path: 'monitor', component: () => import('./views/admin/MonitorOverview.vue') },
      { path: 'history', component: () => import('./views/admin/HistoryPlayback.vue') },
      { path: 'drivers', component: () => import('./views/admin/DriverProfiles.vue') },
      { path: 'violations', component: () => import('./views/admin/ViolationsManagement.vue') },
      { path: 'announcements', component: () => import('./views/admin/Announcements.vue') },
      { path: 'reports', component: () => import('./views/admin/SecurityReports.vue') },
      { path: 'news', component: () => import('./views/admin/SmartNews.vue') },
      { path: 'settings', component: () => import('./views/admin/SystemSettings.vue') },
    ]
  },
  {
    path: '/driver',
    component: () => import('./views/Driver.vue'),
    redirect: '/driver/home',
    children: [
      { path: 'home', component: () => import('./views/driver/Home.vue') },
      { path: 'violations', component: () => import('./views/driver/Violations.vue') },
      { path: 'history', component: () => import('./views/driver/HistoryPlayback.vue') },
      { path: 'announcements', component: () => import('./views/driver/Announcements.vue') },
      { path: 'reports', component: () => import('./views/driver/SecurityReports.vue') },
      { path: 'news', component: () => import('./views/driver/SmartNews.vue') },
      { path: 'settings', component: () => import('./views/driver/Settings.vue') },
    ]
  },
  {
    path: '/super-admin',
    component: () => import('./views/SuperAdmin.vue'),
    redirect: '/super-admin/home',
    children: [
      { path: 'home', component: () => import('./views/super-admin/Home.vue') },
      { path: 'admins', component: () => import('./views/super-admin/AdminManage.vue') },
      { path: 'announcements', component: () => import('./views/super-admin/Announcements.vue') },
      { path: 'news', component: () => import('./views/super-admin/SmartNews.vue') },
    ]
  }
];

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior(to, from, savedPosition) {
    if (to.hash) {
      return {
        el: to.hash,
        behavior: 'smooth',
      };
    }
    return { top: 0 };
  },
});

export default router;
