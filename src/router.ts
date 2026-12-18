import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router';
import Landing from './views/Landing.vue';
import Login from './views/Login.vue';
import Admin from './views/Admin.vue';
import { getCurrentUser } from './api/auth';
import { readCachedUser } from './composables/useAuth';

const h5Routes: RouteRecordRaw = {
  path: '/h5',
  component: () => import('./views/h5/H5Layout.vue'),
  children: [
    { path: '', redirect: '/h5/login' },
    { path: 'login', component: () => import('./views/h5/H5Login.vue') },
    { path: 'home', component: () => import('./views/h5/H5Home.vue') },
    { path: 'announcements', component: () => import('./views/h5/H5Announcements.vue') },
    { path: 'trips', component: () => import('./views/h5/H5Trips.vue') },
    { path: 'violations', component: () => import('./views/h5/H5Violations.vue') },
    { path: 'playback', component: () => import('./views/h5/H5Playback.vue') },
    { path: 'reports', component: () => import('./views/h5/H5Reports.vue') },
    { path: 'report-detail', component: () => import('./views/h5/H5ReportDetail.vue') },
    { path: 'profile', component: () => import('./views/h5/H5Profile.vue') },
    { path: 'monitor', component: () => import('./views/h5/H5Monitor.vue') },
  ]
};

const routes: RouteRecordRaw[] = [
  { path: '/', component: Landing },
  { path: '/login', component: Login },
  h5Routes,
  { path: '/login', redirect: '/h5/login' },
  { path: '/h5/monitor', component: () => import('./views/h5/H5Monitor.vue') },
  {
    path: '/admin',
    component: Admin,
    meta: { requiresAuth: true, roles: [2] },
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

let validatedToken = '';

const clearLocalAuth = () => {
  validatedToken = '';
  localStorage.removeItem('jw_token');
  localStorage.removeItem('jw_user');
};

const resolveHomeByRole = (role: number) => {
  if (role === 3) return '/driver';
  if (role === 1) return '/super-admin';
  return '/admin';
};

const ensureAuthenticatedUser = async () => {
  const token = localStorage.getItem('jw_token');
  const cachedUser = readCachedUser();
  if (!token || !cachedUser) {
    clearLocalAuth();
    return null;
  }

  if (validatedToken === token) {
    return cachedUser;
  }

  try {
    const freshUser = await getCurrentUser();
    localStorage.setItem('jw_user', JSON.stringify(freshUser));
    validatedToken = token;
    return freshUser;
  } catch {
    clearLocalAuth();
    return null;
  }
};

router.beforeEach(async (to) => {
  const user = await ensureAuthenticatedUser();

  if (to.meta.requiresAuth) {
    if (!user) return '/login';
    const roles = to.meta.roles as number[] | undefined;
    if (roles && !roles.includes(user.role)) {
      return resolveHomeByRole(user.role);
    }
  }

  if (to.path === '/login' && user) {
    return resolveHomeByRole(user.role);
  }

  return true;
});

export default router;
