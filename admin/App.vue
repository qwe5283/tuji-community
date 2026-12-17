<script setup>
import { ref } from 'vue'
import { User, Notebook, ChatDotRound, SwitchButton, PictureFilled } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { session, setSession, request } from './api'
import Management from './Management.vue'

const modules = [
  { key: 'users', label: '用户', icon: User, search: '用户名或昵称', states: ['已禁用', '正常'], action: '禁用' },
  { key: 'posts', label: '笔记', icon: Notebook, search: '标题或正文', states: ['已下架', '已发布'], action: '下架' },
  { key: 'comments', label: '评论', icon: ChatDotRound, search: '评论内容', action: '删除' }
]
const active = ref(0)
const username = ref('')
const password = ref('')
const busy = ref(false)

async function login() {
  if (busy.value) return
  if (!username.value || !password.value) return ElMessage.warning('请输入用户名和密码')
  busy.value = true
  try {
    const data = await request('/user/login', 'POST', { username: username.value, password: password.value })
    if (data.user?.role !== 'ADMIN' || !data.token) throw new Error('该账号没有管理员权限')
    setSession({ token: data.token, user: data.user })
    active.value = 0
    password.value = ''
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    busy.value = false
  }
}

async function logout() {
  if (await ElMessageBox.confirm('确定退出当前账号？', '退出登录', { confirmButtonText: '退出', cancelButtonText: '取消' }).catch(() => false)) {
    setSession(null)
  }
}
</script>

<template>
  <section v-if="!session" class="login">
    <form class="card" @submit.prevent="login">
      <div class="brand"><el-icon><PictureFilled /></el-icon>图记</div>
      <h1>管理员登录</h1>
      <label>用户名<el-input v-model.trim="username" size="large" autocomplete="username" placeholder="请输入管理员用户名" /></label>
      <label>密码<el-input v-model="password" size="large" autocomplete="current-password" type="password" show-password placeholder="请输入密码" /></label>
      <el-button native-type="submit" type="primary" size="large" :loading="busy">登录</el-button>
    </form>
  </section>
  <div v-else class="layout">
    <aside>
      <div class="brand"><el-icon><PictureFilled /></el-icon>图记 <small>社区管理</small></div>
      <button v-for="(item,i) in modules" :key="item.key" :class="{ active: active === i }" @click="active = i">
        <el-icon><component :is="item.icon" /></el-icon>{{ item.label }}管理
      </button>
      <footer>
        <strong>{{ session.user.nickname || session.user.username }}</strong>
        <button @click="logout"><el-icon><SwitchButton /></el-icon>退出登录</button>
      </footer>
    </aside>
    <Management :key="active" :section="modules[active]" />
  </div>
</template>
