# 图记 · 移动端图文社区

Android 负责发布、浏览、互动与文字私信。管理员通过浏览器管理用户、笔记和评论。Spring Boot 统一处理权限与数据，MySQL 保存业务记录，MinIO 私有桶保存图片。

## 本机运行

在仓库根目录使用 Docker Compose v2 和 Node.js 22.4+。首次构建需要联网拉取镜像与依赖。以下命令适用于 PowerShell。

```powershell
node scripts/init.mjs
docker compose up -d --build --wait
node --env-file=.env scripts/demo.mjs
```

初始化脚本只在缺少 `.env` 时生成随机口令。管理员的初始用户名和密码在 `ADMIN_USERNAME`、`ADMIN_PASSWORD`，只在首次创建该账号时写入数据库。导入演示内容是可选步骤，导入后可用 `linxi`、`yuwei`、`anran` 和本机 `DEMO_PASSWORD` 登录 Android。六张示例插画位于 `scripts/fixtures/`，导入脚本按作者与标题检查已有笔记。

| 用途 | 本机地址 |
| --- | --- |
| 管理员登录 | [http://localhost:8081](http://localhost:8081) |
| 公开笔记列表 | [http://localhost:8080/api/post/list](http://localhost:8080/api/post/list) |
| 接口调试 | [Knife4j](http://localhost:8080/api/doc.html) · [OpenAPI](http://localhost:8080/api/v3/api-docs) |

`docker compose ps` 查看状态，`docker compose logs backend` 查看启动日志。`docker compose stop` 停止服务，`docker compose start` 再次启动。保留 `.env` 和数据卷。`sql/schema.sql` 仅在新 MySQL 卷初始化时执行。不要把口令、私信、调试日志或个人资料提交到仓库。

## Android

Android Studio 打开 `android/`，安装 SDK 36.1 和 JDK 21。Gradle Wrapper 在项目内，最低运行版本为 Android 12（API 31）。在已启动的 Android 模拟器上运行以下命令。

```powershell
cd android
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
cd ..
```

模拟器默认访问 `http://10.0.2.2:8080/`。真机 USB 调试可执行 `adb reverse tcp:8080 tcp:8080`，构建时附加 `"-Pcommunity.baseUrl=http://127.0.0.1:8080/"`。如更改宿主端口，也要调整构建参数。默认仅在本机开放端口，开发包允许明文 HTTP，仅适用于受控演示环境。

## 验证

- 后端使用 JDK 17 和 Maven 3.9，在根目录运行 `mvn -f backend/pom.xml test`。Docker 构建也会执行单测。
- Web 单独开发时在 `admin/` 执行 `npm ci` 和 `npm run dev`，开发代理指向本机 8080。`npm run build` 构建静态文件。
- 真实接口验收会创建新用户、上传图片、发送私信并修改合成数据。以下命令在独立的 `tuji-check` 项目中执行，使用单独的数据库与对象存储卷。

```powershell
$env:API_PORT = '18080'
$env:ADMIN_PORT = '18081'
try {
    docker compose -p tuji-check up -d --build --wait
    if ($LASTEXITCODE -ne 0) { throw '验收环境启动失败' }
    node --env-file=.env tests/smoke.mjs
    if ($LASTEXITCODE -ne 0) { throw '接口验收失败' }
} finally {
    docker compose -p tuji-check down
    Remove-Item Env:API_PORT, Env:ADMIN_PORT -ErrorAction SilentlyContinue
}
```

### 原页断网恢复

导入演示数据后，让 `linxi` 在 Android 打开与余味的会话，待历史加载完成。运行 `node --env-file=.env scripts/offline.mjs` 查看初始条数和未读数。只断开接收端网络，保持聊天页打开。在电脑执行 `node --env-file=.env scripts/offline.mjs send`，两条消息中第二条会重试一次。恢复接收端网络后，重新执行不带 `send` 的命令，核对总数只增加 2、未读数回到 0、聊天页两条各出现一次。

## 接口约定

REST 前缀为 `/api`，鉴权使用 `Authorization: Bearer <token>`。响应的 `code = 200` 表示成功。分页参数为 `pageNum` 和 `pageSize`。笔记点赞、收藏用 PUT 指定目标状态。聊天记录由 REST 发送、查询和标记已读，重试复用 `clientId`。

WebSocket 地址为 `/ws/chat?token=<token>`，直连 API 端口。帧包含 `type`、`ts`、`data`。连接首帧 `hello`，心跳 `ping` / `pong`，下行 `chat.msg`、`chat.read`、`notify.unread`。重连后客户端请求历史并按消息 ID 合并。不要记录含令牌的连接地址。

## 提交约定

后续提交沿用 Conventional Commits，标题为 `类型(范围): 简短说明`，范围可省略。例如 `fix(android): 修正搜索词中的空格`、`test(chat): 覆盖跨页补拉与消息去重`。
