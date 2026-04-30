import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router';
import Landing from './views/Landing.vue';
import Login from './views/Login.vue';
import Admin from './views/Admin.vue';

const routes: RouteRecordRaw[] = [
  { path: '/', component: Landing },
  { path: '/login', component: Login },
  { 
    path: '/admin', 
    component: Admin,
    meta: { requiresAuth: true, roles: [1, 2] },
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
    meta: { requiresAuth: true, roles: [3] },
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
    meta: { requiresAuth: true, roles: [1] },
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
  scrollBehavior(to) {
    if (to.hash) return { el: to.hash, behavior: 'smooth' };
    return { top: 0 };
  },
});

router.beforeEach((to) => {
  const token = localStorage.getItem('jw_token');
  const rawUser = localStorage.getItem('jw_user');
  const user = rawUser ? JSON.parse(rawUser) : null;
  if (to.meta.requiresAuth) {
    if (!token || !user) return '/login';
    const roles = to.meta.roles as number[] | undefined;
    if (roles && !roles.includes(user.role)) {
      if (user.role === 3) return '/driver';
      if (user.role === 1) return '/super-admin';
      return '/admin';
    }
  }
  if (to.path === '/login' && token && user) {
    if (user.role === 3) return '/driver';
    if (user.role === 1) return '/super-admin';
    return '/admin';
  }
  return true;
});

export default router;
