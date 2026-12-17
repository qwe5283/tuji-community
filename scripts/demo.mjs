// 通过正式接口导入合成账号与原创插画，只补充缺少的数据。
import { call, login, upload } from './api.mjs'

const password = process.env.DEMO_PASSWORD
if (!password || password.length < 6 || password.length > 20) throw Error('请在 .env 中设置 6 至 20 位 DEMO_PASSWORD')
const accounts = []
for (const [username, nickname] of [['linxi', '林溪'], ['yuwei', '余味'], ['anran', '安然']]) {
  try {
    await call('/user/register', null, { username, nickname, password })
  } catch (err) {
    if (err.code !== 1003) throw err
  }
  accounts.push(await login(username, password))
}
const samples = [
  ['清晨六点的湖边', '从北门沿步道往东走，十分钟就能看到这片水面。今天风很小，远山在湖里倒映了两次。'],
  ['晚自习后的城市灯火', '在桥上等车时画下了对岸的楼群。最先亮起来的是街角那家面包店。'],
  ['山路转弯处的落日', '爬到半山腰，太阳刚好从松树之间露出来。建议带一件薄外套，下山时有点凉。'],
  ['蓝色山谷配色练习', '用四种蓝色试着画出远近。把最远一层的饱和度降低后，树林的轮廓清楚了很多。'],
  ['把月亮画进湖水里', '试了一次用横向短线表现波纹。留下一点空白，倒影似乎更亮了。'],
  ['桥上的最后一班车', '离开画室那天，河边的夕阳把整个街区染成了橙色。把这一幕留在这里。']
]
for (const [i, [title, content]] of samples.entries()) {
  const { token, user } = accounts[i % accounts.length]
  const page = await call('/post/my?keyword=' + encodeURIComponent(title), token)
  let post = page.records.find(p => p.title === title)
  if (!post) {
    const imageUrls = [await upload(token, i + 1)]
    post = await call('/post/create', token, { title, content, imageUrls })
    const reader = accounts[(i + 1) % 3].token
    await call('/like/post/' + post.id + '?liked=true', reader, undefined, 'PUT')
    await call('/collect/post/' + post.id + '?collected=true', reader, undefined, 'PUT')
    const replies = ['周末也去这边走走。', '最喜欢窗户里的暖光！', '这条路线适合傍晚去吗？', '这组蓝色很舒服。', '水面上的月光画得真好。', '橙色和深棕很搭。']
    await call('/comment/create', reader, { postId: post.id, content: replies[i] })
  }
  if (i < 3 && !user.avatar) {
    await call('/user/update', token, { avatar: post.coverImage }, 'PUT')
  }
  console.log(user.nickname, post.id, post.title)
}
const [a,b] = accounts
if (!(await call('/follow/status/' + b.user.id, a.token)).followed) await call('/follow/' + b.user.id, a.token, {}, 'POST')
const conversation = await call('/chat/conversations', b.token, { peerId: a.user.id })
await call('/chat/' + conversation.id + '/messages', b.token, { content: '周末一起去湖边写生吗？', clientId: 'tuji-demo-greeting' })
console.log('演示账号 linxi、yuwei、anran，密码见本地 .env 的 DEMO_PASSWORD。')
