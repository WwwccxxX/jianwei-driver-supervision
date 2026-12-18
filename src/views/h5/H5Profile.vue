<template>
  <div v-if="profile" class="profile-page">
    <div class="profile-top">
      <label class="avatar-wrap avatar-upload-wrap">
        <img
          v-if="avatarImageSrc && !avatarLoadFailed"
          :key="avatarImageSrc"
          :src="avatarImageSrc"
          class="avatar-image"
          crossorigin="anonymous"
          referrerpolicy="no-referrer"
          @error="avatarLoadFailed = true"
        />
        <div v-else class="avatar-circle">{{ avatarText }}</div>
        <input hidden type="file" accept="image/*" @change="uploadAvatarAction" />
      </label>
      <div class="profile-name">{{ profile.name }}</div>
    </div>

    <div class="profile-shell profile-shell--highlighted">
      <div class="profile-shell-top">
        <div class="stats-strip profile-stats profile-stats--embedded">
          <div class="stat-item"><div class="stat-value">{{ profile.totalTrips }}</div><div class="stat-label">累计行程</div></div>
          <div class="stat-divider"></div>
          <div class="stat-item"><div class="stat-value">{{ profile.totalViolations }}</div><div class="stat-label">违规次数</div></div>
          <div class="stat-divider"></div>
          <div class="stat-item"><div class="stat-value">{{ documents.length }}</div><div class="stat-label">证件资料</div></div>
        </div>
      </div>
      <div class="box-head"><div class="box-title">个人信息</div><div class="action-links"><button class="box-link" @click="toggleEdit">{{ editing ? '完成修改' : '修改信息' }}</button><button v-if="editing" class="box-link" @click="togglePasswordEdit">{{ changingPassword ? '取消密码修改' : '修改密码' }}</button></div></div>
      <div class="info-row"><span>手机号</span><input v-model="form.phone" class="inline-input" :disabled="!editing" /></div>
      <div class="info-row"><span>邮箱</span><input v-model="form.email" class="inline-input" :disabled="!editing" /></div>
      <div class="info-row"><span>准驾车型</span><span>{{ profile.licenseType }}</span></div>
      <div class="info-row"><span>最近登录</span><span>{{ profile.lastLogin || '暂无记录' }}</span></div>
      <div class="info-row"><span>地址</span><input v-model="form.address" class="inline-input" :disabled="!editing" /></div>
      <button v-if="editing" class="save-btn" :disabled="saving" @click="saveProfile">保存资料</button>
      <div v-if="changingPassword && editing" class="edit-panel password-panel">
        <div class="edit-title">修改密码</div>
        <div class="form-row"><div class="form-label">原密码</div><input v-model="passwordForm.oldPassword" type="password" class="form-input" placeholder="请输入原密码" /></div>
        <div class="form-row"><div class="form-label">新密码</div><input v-model="passwordForm.newPassword" type="password" class="form-input" placeholder="请输入新密码" /></div>
        <div class="form-row"><div class="form-label">确认新密码</div><input v-model="passwordForm.confirmPassword" type="password" class="form-input" placeholder="请再次输入新密码" /></div>
        <button class="save-btn" :disabled="saving" @click="changePasswordAction">确认修改</button>
      </div>
      <div class="doc-divider"><div class="divider-title">证件资料</div></div>
      <div v-if="!documents.length" class="empty-card">当前暂无证件资料，请上传相关信息。</div>
      <div v-for="item in documents" :key="item.name" class="doc-row doc-upload-row"><div><div>{{ item.name }}</div><div v-if="item.fileUrl" class="doc-url">{{ item.fileUrl }}</div></div><div class="doc-actions"><span class="doc-status">{{ item.uploaded ? '已上传' : '待上传' }}</span><label class="doc-upload-btn">上传<input hidden type="file" @change="uploadDoc($event, item.name)" /></label></div></div>
    </div>
    <div class="logout-wrap"><button class="logout-btn" @click="handleLogout">退出登录</button></div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';
import { driverLogout, fetchDriverProfile, updateDriverPassword, updateDriverProfile, uploadDriverAvatar, uploadDriverDocument, type DriverProfile } from '@/src/api/h5-driver';

const router = useRouter();
const toBrowserSafeUrl = (rawUrl?: string) => {
  if (!rawUrl) return '';
  try {
    const currentOrigin = window.location.origin;
    const parsed = new URL(rawUrl, currentOrigin);
    if (window.location.protocol === 'https:' && parsed.protocol === 'http:' && parsed.pathname.startsWith('/uploads/')) {
      return `${currentOrigin}${parsed.pathname}${parsed.search}`;
    }
    return parsed.toString();
  } catch {
    return rawUrl;
  }
};
const profile = ref<DriverProfile | null>(null);
const documents = ref<{name:string;uploaded:boolean;fileUrl?:string}[]>([]);
const editing = ref(false);
const saving = ref(false);
const changingPassword = ref(false);
const avatarLoadFailed = ref(false);
const avatarVersion = ref(Date.now());
const passwordForm = ref({ oldPassword: '', newPassword: '', confirmPassword: '' });
const form = ref({ realName: '', phone: '', email: '', address: '' });
const avatarUrl = computed(() => toBrowserSafeUrl(profile.value?.avatarUrl || profile.value?.avatar || ''));
const avatarImageSrc = computed(() => avatarUrl.value ? `${avatarUrl.value}${avatarUrl.value.includes('?') ? '&' : '?'}t=${avatarVersion.value}` : '');
const avatarText = computed(() => profile.value?.name?.slice(0, 1) || '驾');
const loadProfile = async () => {
  const res = await fetchDriverProfile();
  profile.value = res;
  avatarVersion.value = Date.now();
  avatarLoadFailed.value = false;
  documents.value = (res.docs || res.documents || []).map((item) => ({ ...item, fileUrl: item.fileUrl || '' }));
  form.value = { realName: res.name || '', phone: res.phone || '', email: res.email || '', address: res.address || '' };
};
const toggleEdit = async () => { if (editing.value) { await saveProfile(); return; } editing.value = true; changingPassword.value = false; passwordForm.value = { oldPassword: '', newPassword: '', confirmPassword: '' }; };
const togglePasswordEdit = () => { if (!editing.value) return; changingPassword.value = !changingPassword.value; passwordForm.value = { oldPassword: '', newPassword: '', confirmPassword: '' }; };
const saveProfile = async () => { saving.value = true; try { await updateDriverProfile(form.value); editing.value = false; await loadProfile(); } catch (e) { window.alert(e instanceof Error ? e.message : '保存失败'); } finally { saving.value = false; } };
const changePasswordAction = async () => { if (!passwordForm.value.oldPassword || passwordForm.value.newPassword !== passwordForm.value.confirmPassword) return; saving.value = true; try { await updateDriverPassword({ oldPassword: passwordForm.value.oldPassword, newPassword: passwordForm.value.newPassword }); changingPassword.value = false; passwordForm.value = { oldPassword: '', newPassword: '', confirmPassword: '' }; } catch (e) { window.alert(e instanceof Error ? e.message : '修改失败'); } finally { saving.value = false; } };
const uploadAvatarAction = async (event: Event) => {
  const input = event.target as HTMLInputElement;
  const file = input.files?.[0];
  if (!file) return;
  try {
    const newAvatarUrl = await uploadDriverAvatar(file);
    avatarVersion.value = Date.now();
    avatarLoadFailed.value = false;
    if (profile.value) {
      profile.value = { ...profile.value, avatarUrl: newAvatarUrl, avatar: newAvatarUrl };
    }
  } catch (e) {
    window.alert(e instanceof Error ? e.message : '头像上传失败');
  } finally {
    input.value = '';
  }
};
const uploadDoc = async (event: Event, docName: string) => { const file = (event.target as HTMLInputElement).files?.[0]; if (!file) return; documents.value = await uploadDriverDocument(docName, file); };
const handleLogout = async () => { await driverLogout().catch(() => undefined); localStorage.removeItem('jw_token'); localStorage.removeItem('jw_user'); router.replace('/h5/login'); };
onMounted(loadProfile);
</script>

<style scoped src="./styles/profile.css"></style>
