import { randomBytes } from 'node:crypto'
import { writeFileSync } from 'node:fs'
const key = bytes => randomBytes(bytes).toString('hex')
const config = [
  'MYSQL_ROOT_PASSWORD=' + key(24),
  'MYSQL_PASSWORD=' + key(24),
  'MINIO_ACCESS_KEY=tuji-local',
  'MINIO_SECRET_KEY=' + key(18),
  'JWT_SECRET=' + key(32),
  'ADMIN_USERNAME=admin',
  'ADMIN_PASSWORD=' + key(9),
  'DEMO_PASSWORD=' + key(6),
  'API_PORT=8080',
  'ADMIN_PORT=8081',
  ''
]
try {
  writeFileSync(new URL('../.env', import.meta.url), config.join('\n'), { flag: 'wx', mode: 0o600 })
  console.log('已生成本地 .env，管理员初始账号和密码见 ADMIN_USERNAME 和 ADMIN_PASSWORD。')
} catch (error) {
  if (error.code !== 'EEXIST') throw error
  console.log('.env 已存在，未覆盖。')
}
