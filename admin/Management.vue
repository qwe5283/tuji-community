<script setup>
import { ref, onMounted } from 'vue'
import { Search } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { request, session } from './api'

const { section } = defineProps({ section: Object })
const endpoint = '/admin/' + section.key
const users = section.key === 'users'
const posts = section.key === 'posts'
const comments = section.key === 'comments'
const keyword = ref('')
const status = ref('')
const page = ref(1)
const size = 10
const rows = ref([])
const total = ref(0)
const loading = ref(false)
const saving = ref(false)
const failure = ref('')
const detail = ref(null)
let filters = {}
let sequence = 0

function search(reset = false) {
  if (reset) {
    keyword.value = ''
    status.value = ''
  }
  filters = { keyword: keyword.value }
  if (status.value === 0 || status.value === 1) filters.status = status.value
  load(1)
}

async function load(number) {
  const id = ++sequence
  loading.value = true
  failure.value = ''
  page.value = number
  try {
    const query = new URLSearchParams({ ...filters, pageNum: number, pageSize: size })
    const data = await request(endpoint + '?' + query)
    if (id !== sequence) return
    const last = Math.max(1, Math.ceil(data.total / size))
    if (number > last) return load(last)
    total.value = data.total
    rows.value = data.records
  } catch (error) {
    if (id !== sequence) return
    failure.value = error.message
    if (!session.value) ElMessage.error(error.message)
  } finally {
    if (id === sequence) loading.value = false
  }
}

const action = row => comments || row.status === 1 ? section.action : '恢复'
const formatTime = value => value?.replace('T', ' ')
const images = row => row.imageUrls?.length ? row.imageUrls : row.coverImage ? [row.coverImage] : []

async function change(row) {
  const verb = action(row)
  const name = users ? row.username : posts ? row.title : row.content
  const warning = comments ? '将同时删除这条评论下的回复，管理端无法恢复。' : ''
  const confirmed = await ElMessageBox.confirm(
    '确定' + verb + section.label + '「' + (name || '#' + row.id).slice(0, 60) + '」？' + warning,
    verb + section.label, { type: 'warning', confirmButtonText: verb, cancelButtonText: '取消' }
  ).catch(() => false)
  if (!confirmed) return
  saving.value = true
  try {
    const path = endpoint + '/' + row.id
    if (comments) await request(path, 'DELETE')
    else await request(path + '/status', 'PUT', { status: 1 - row.status })
    ElMessage.success('已' + verb + section.label)
    await load(page.value)
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

onMounted(() => load(1))
</script>

<template>
  <main>
    <h1>{{ section.label }}管理</h1>
    <div class="card" v-loading="saving">
      <form class="filters" @submit.prevent="search()">
        <el-input v-model.trim="keyword" :prefix-icon="Search" :placeholder="'搜索' + section.search" clearable />
        <el-select v-if="section.states" v-model="status" placeholder="全部状态" clearable>
          <el-option v-for="(text,i) in section.states" :key="i" :label="text" :value="i" />
        </el-select>
        <el-button native-type="submit" type="primary">查询</el-button>
        <el-button @click="search(true)">重置</el-button>
      </form>
      <el-result v-if="failure" icon="error" :title="failure">
        <template #extra><el-button @click="load(page)">重新加载</el-button></template>
      </el-result>
      <template v-else>
        <el-table v-loading="loading" :data="rows" row-key="id">
          <template #empty><el-empty v-if="!loading" description="暂无符合条件的数据" /></template>
          <el-table-column prop="id" label="ID" width="78" />
          <template v-if="users">
            <el-table-column label="用户" min-width="210">
              <template #default="{ row }">
                <div class="identity">
                  <el-avatar :src="row.avatar || undefined">{{ (row.nickname || row.username)?.[0] }}</el-avatar>
                  <div>{{ row.nickname }}<small>@{{ row.username }}</small></div>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="角色" width="120">
              <template #default="{ row }">{{ row.role === 'ADMIN' ? '管理员' : '普通用户' }}</template>
            </el-table-column>
          </template>
          <template v-else>
            <el-table-column v-if="posts" label="笔记" min-width="230">
              <template #default="{ row }">
                <div class="identity">
                  <el-image v-if="images(row).length" :src="images(row)[0]" fit="cover" />
                  <div>{{ row.title || '无标题' }}<small>{{ row.likeCount }} 赞 · {{ row.commentCount }} 评论</small></div>
                </div>
              </template>
            </el-table-column>
            <template v-else>
              <el-table-column label="评论内容" min-width="220">
                <template #default="{ row }">
                  <small v-if="row.parentId">回复评论 #{{ row.parentId }}</small>
                  {{ row.content }}
                </template>
              </el-table-column>
              <el-table-column label="所属笔记" min-width="150">
                <template #default="{ row }">{{ row.postTitle }}<small>#{{ row.postId }}</small></template>
              </el-table-column>
            </template>
            <el-table-column label="发布者" min-width="116">
              <template #default="{ row }">{{ row.authorNickname }}<small>ID {{ row.userId }}</small></template>
            </el-table-column>
          </template>
          <el-table-column v-if="section.states" label="状态" width="92">
            <template #default="{ row }">
              <el-tag round :type="row.status === 1 ? 'success' : 'info'">{{ section.states[row.status] }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column :label="users ? '注册时间' : '发布时间'" width="176">
            <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
          </el-table-column>
          <el-table-column label="操作" fixed="right" :width="posts ? 124 : 82">
            <template #default="{ row }">
              <el-button v-if="posts" link type="primary" @click="detail = row">详情</el-button>
              <span v-if="users && row.role === 'ADMIN'">—</span>
              <el-button v-else link :type="comments || row.status ? 'danger' : 'primary'" @click="change(row)">{{ action(row) }}</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-pagination v-if="total" background layout="total, prev, pager, next" :total="total" :current-page="page" :page-size="size" @current-change="load" />
      </template>
    </div>
    <el-drawer :model-value="!!detail" title="笔记详情" size="540px" @close="detail = null">
      <article v-if="detail">
        <h2>{{ detail.title || '无标题' }}</h2>
        <small>{{ detail.authorNickname }} · {{ formatTime(detail.createTime) }}</small>
        <p>{{ detail.content }}</p>
        <el-image v-for="(url,i) in images(detail)" :key="i" :src="url" fit="cover"
          :preview-src-list="images(detail)" :initial-index="i" preview-teleported />
      </article>
    </el-drawer>
  </main>
</template>
