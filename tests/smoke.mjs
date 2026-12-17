// Node 22.4+，仅在独立验收实例上创建合成数据。脚本不会清库。
import assert from 'node:assert/strict'
import { randomBytes, randomUUID } from 'node:crypto'
import { call, base, login, upload } from '../scripts/api.mjs'

if (!process.env.API_PORT || process.env.API_PORT === '8080') {
  throw Error('请按 README 使用独立验收实例，测试账号和私信会持久化')
}
const run = randomBytes(4).toString('hex')
const password = randomBytes(8).toString('hex')
function passed(name) { console.log('通过 · ' + name) }
async function account(suffix) {
  const username = 'qa' + run + suffix
  await call('/user/register', null, { username, password, nickname: '验收' + suffix, role: 'ADMIN' })
  const result = await login(username, password)
  assert.equal(result.user.role, 'USER')
  return result
}
const put = (path, token, body) => call(path, token, body, 'PUT')
const del = (path, token) => call(path, token, undefined, 'DELETE')
const admin = await login(process.env.ADMIN_USERNAME, process.env.ADMIN_PASSWORD)
assert.equal(admin.user.role, 'ADMIN')
const a = await account('A')
const b = await account('B')
const c = await account('C')
await assert.rejects(call('/admin/users'), { status: 401 })
await assert.rejects(call('/admin/users', b.token), { status: 403 })
await assert.rejects(put('/admin/users/' + a.user.id + '/status', b.token, { status: 0 }), { status: 403 })
await assert.rejects(put('/admin/users/' + admin.user.id + '/status', admin.token, { status: 0 }), { code: 5001 })
const people = await call('/admin/users?keyword=qa' + run, admin.token)
assert.equal(people.total, 3)
assert(!people.records.some(u => 'password' in u))
passed('账号注册、登录、角色隔离与管理员保护')

const url = await upload(a.token)
assert.equal((await fetch(url)).headers.get('content-type'), 'image/jpeg')
const title = '湖边散步-' + run
await assert.rejects(call('/post/create', null, {title, imageUrls:[url]}), {status:401})
await assert.rejects(call('/post/create', a.token, {title, imageUrls:[]}), {code:2005})
await assert.rejects(call('/post/create', a.token, {title, imageUrls:Array(10).fill(url)}), {code:2004})
const post = await call('/post/create', a.token, {title, content:'合成图文', imageUrls:[url, await upload(a.token, 2)]})
const id = post.id
assert.equal(post.images.length, 2)
assert.equal(post.images[0].width, 700)
const search = '/post/list?keyword=' + encodeURIComponent(title)
assert.equal((await call(search)).records[0].id, id)
assert.equal((await call('/post/' + id, b.token)).authorNickname, a.user.nickname)
await assert.rejects(del('/post/delete/' + id,b.token), {code:2003})
passed('图片上传读取、图数校验、图文发布、游客搜索、详情和作者权限')

const like = flag => put('/like/post/' + id + '?liked=' + flag, b.token)
const collect = flag => put('/collect/post/' + id + '?collected=' + flag, b.token)
await Promise.all([like(true), like(true), collect(true), collect(true)])
const detail = () => call('/post/' + id,b.token)
let current = await detail()
assert.deepEqual([current.likeCount,current.collectCount,current.liked,current.collected], [1,1,true,true])
assert((await call('/like/status/post/' + id,b.token)).liked)
assert((await call('/collect/status/post/' + id,b.token)).collected)
assert.equal((await call(search,b.token)).records[0].likeCount, 1)
await Promise.all([like(false),like(false),collect(false),collect(false)])
current = await detail()
assert.deepEqual([current.likeCount,current.collectCount,current.liked,current.collected], [0,0,false,false])
passed('并发重复提交点赞收藏与取消，列表、详情、状态及计数一致')

await call('/follow/' + a.user.id, b.token, {})
assert.equal((await call('/post/following-feed', b.token)).records[0].id, id)
const root = await call('/comment/create', b.token, {postId:id,content:'测试评论-' + run})
await call('/comment/create', a.token, {postId:id,parentId:root.id,content:'测试回复-' + run})
assert.equal((await call('/comment/replies/' + root.id)).total,1)
assert((await call('/notification/unread-count', b.token)).commentUnread > 0)
await put('/notification/read-all', b.token)
assert.equal((await call('/notification/unread-count', b.token)).unreadCount, 0)
passed('关注流、评论回复、通知已读与未读数')

const status = value => put('/admin/posts/' + id + '/status', admin.token, {status:value})
await status(0)
assert.equal((await call(search)).total,0)
assert.equal((await call('/post/following-feed', b.token)).total,0)
await assert.rejects(detail(), {code:2002})
await assert.rejects(call('/comment/replies/' + root.id),{code:2001})
const hidden = await call('/admin/posts?status=0&keyword=' + run, admin.token)
assert.equal(hidden.records[0].imageUrls.length,2)
assert.equal((await call('/admin/comments?keyword=' + run, admin.token)).total,2)
await del('/admin/comments/' + root.id,admin.token)
await status(1)
assert.equal((await detail()).commentCount,0)
assert.equal((await call('/admin/comments?keyword=' + run, admin.token)).total,0)
assert.equal((await call(search)).total,1)
passed('管理员查询、下架、下架期间清理评论与回复、恢复笔记')

const {id: room} = await call('/chat/conversations',a.token,{peerId:b.user.id})
assert.equal((await call('/chat/conversations',b.token,{peerId:a.user.id})).id,room)
const path = '/chat/' + room + '/messages'
await assert.rejects(call(path,c.token),{code:8001})
await assert.rejects(call(path,admin.token),{code:8001})
const send = (clientId, content) => call(path,a.token,{clientId,content})
const originalId = randomUUID()
const pair = await Promise.all([send(originalId,'第一条'), send(originalId,'第一条')])
assert.equal(pair[0].id,pair[1].id)
assert.equal(pair[0].clientId,originalId)
for (let i = 2; i <= 25; ++i) await send(randomUUID(),'第' + i + '条')
const one = await call(path + '?pageNum=1&pageSize=20', b.token)
const two = await call(path + '?pageNum=2&pageSize=20', b.token)
const history = [...two.records,...one.records]
assert.equal(one.total,25)
assert.equal(history.length,25)
assert(history.every((msg,i) => !i || msg.id > history[i-1].id))
assert.equal(history[0].id,pair[0].id)
const unread = async () => (await call('/chat/conversations',b.token)).records[0].unreadCount
assert.equal(await unread(),25)
await put('/chat/' + room + '/read', b.token)
assert.equal(await unread(),0)
passed('非成员拒绝、并发私信去重、25 条离线消息分两页补取及已读校正')

const socket = new WebSocket(base.replace(/^http/, 'ws') + '/ws/chat?token=' + encodeURIComponent(b.token))
function event(type) {
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(Error('等待 ' + type + ' 超时')), 7000)
    const handle = e => {
      const frame = JSON.parse(e.data)
      if (frame.type === type) {
        clearTimeout(timer)
        socket.removeEventListener('message',handle)
        resolve(frame.data)
      }
    }
    socket.addEventListener('message',handle)
  })
}
try {
  await event('hello')
  const pushed = event('chat.msg')
  const online = await send(randomUUID(),'在线推送')
  assert.equal((await pushed).id,online.id)
  const closed = new Promise(resolve => socket.addEventListener('close',resolve,{once:true}))
  await put('/admin/users/' + b.user.id + '/status',admin.token,{status:0})
  await Promise.race([closed, new Promise((_,reject) => setTimeout(() => reject(Error('仍在线')),5000).unref())])
  await assert.rejects(call('/user/me',b.token),{code:1004})
  await assert.rejects(login(b.user.username,password),{code:1004})
  await put('/admin/users/' + b.user.id + '/status',admin.token,{status:1})
  await login(b.user.username,password)
} finally {
  socket.close()
}
passed('WebSocket 实时到达、禁用断连、旧凭证拒绝、账号恢复与重新登录')
await del('/post/delete/' + id, a.token)
assert.equal((await call(search)).total,0)
passed('作者删除本人笔记')
