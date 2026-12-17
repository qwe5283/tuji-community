// 配合接收端 linxi 停留在私信页，演示 yuwei 离线期间的发送重试。
import { randomUUID } from 'node:crypto'
import { call, login } from './api.mjs'
import assert from 'node:assert/strict'

const password = process.env.DEMO_PASSWORD
const receiver = await login('linxi', password)
const sender = await login('yuwei', password)
const room = await call('/chat/conversations', sender.token, { peerId: receiver.user.id })
const messages = '/chat/' + room.id + '/messages'
if (process.argv[2] === 'send') {
  const id1 = randomUUID()
  const id2 = randomUUID()
  for (const [clientId, content] of [[id1, '湖边的树开始变色了。'], [id2, '周六见，记得带画板。'], [id2, '周六见，记得带画板。']]) {
    const data = await call(messages, sender.token, { clientId, content })
    console.log('发送', clientId.slice(0, 8), '→ 消息', data.id)
  }
  const recent = (await call(messages, sender.token)).records
  assert.equal(recent.filter(m => m.senderId === sender.user.id && [id1, id2].includes(m.clientId)).length, 2)
}
const inbox = await call('/chat/conversations', receiver.token)
const history = await call(messages, receiver.token)
console.log('会话', room.id, '总条数', history.total, '未读数', inbox.records.find(it => it.id === room.id)?.unreadCount || 0)
