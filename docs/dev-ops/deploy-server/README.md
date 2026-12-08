# 单机部署（2C2G 云服务器）

这个目录是「一台机器跑起整套服务」的部署包：

```
deploy-server/
├── docker-compose.yml            # 5 个容器：mysql / redis / qdrant / app / nginx
├── .env.example                  # 复制成 .env 后填值（真实值不要提交）
├── app/Dockerfile                # 运行镜像（JRE 17 alpine）
├── app/shyissh-server-app.jar    # ← 本地构建后放进来（不入库）
├── mysql/init/01-schema.sql      # 22 张表的建表语句
├── mysql/init/02-data.sql        # 演示数据：wiki / 记忆 / 同义词 / v1.2 任务
└── nginx/templates/default.conf.template
```

设计约束：

- 只有 **nginx** 暴露 80（443 配了证书再开）；`app` 只绑 `127.0.0.1:8091`，公网访问不到；
- MySQL / Redis / Qdrant **不映射宿主端口**，只走容器网络，不跟机器上已有服务抢 3306/6379/6333；
- 每个容器都有 `mem_limit`，2G 内存按 512+128+448+640+64 = 1792M 上限压着跑，实测常驻 1.2~1.4G；
- 这套是「管理平台 + 被管理机器」同机：页面里加的 SSH 连接指向 `127.0.0.1:22` 即可管理本机。

---

## 0. 前置检查

```bash
docker --version && docker compose version     # 需要 compose v2
free -h                                        # 建议 ≥ 2G 内存
df -h /                                        # 建议 ≥ 20G 可用
```

**强烈建议加 2G swap**（首次建向量索引时内存会冲一下，没有 swap 可能 OOM 被杀）：

```bash
fallocate -l 2G /swapfile && chmod 600 /swapfile && mkswap /swapfile && swapon /swapfile
echo '/swapfile none swap sw 0 0' >> /etc/fstab
```

安全组 / 防火墙放行：**22**（SSH）、**80**（HTTP）。

---

## 1. 本地构建 jar

在项目根目录（有 `pom.xml` 的那层）执行：

```bash
mvn -o -B -Dmaven.test.skip=true -pl shyissh-server-app -am package
```

> 必须用 `-Dmaven.test.skip=true`，**不要用 `-DskipTests`**：本仓库的 `SshSessionPortManualTest` 会尝试连真实 SSH 主机，跑起来会长时间卡住（表现为打包十几分钟不结束）。

产物固定为 `shyissh-server-app/target/shyissh-server-app.jar`（pom 里 `finalName=shyissh-server-app`），拷到部署目录：

```bash
mkdir -p docs/dev-ops/deploy-server/app
cp shyissh-server-app/target/shyissh-server-app.jar docs/dev-ops/deploy-server/app/shyissh-server-app.jar
```

> 服务器上不需要装 JDK/Maven，镜像里只有 JRE。

### 1.3 前端产物与知识库

nginx 直出前端静态文件，容器挂载两个目录，两个都必须存在：

```bash
# 前端：在 client 目录构建，把 dist 拷成 deploy-server/html
cd client && npm ci && npm run build && cd ..
rm -rf docs/dev-ops/deploy-server/html
cp -r client/dist docs/dev-ops/deploy-server/html

# 知识库：静态 md 必须一起上传，否则启动时切出 0 段
cp -r docs/knowledge-base docs/dev-ops/deploy-server/knowledge-base
```

`html/assets/` 是带 hash 的构建产物，不需要入 git；`knowledge-base/` 是运行数据，建议入 git。

---

## 2. 上传

```bash
# 本地打包（只打部署目录，jar 已在里面）
tar czf deploy-server.tgz -C docs/dev-ops deploy-server

# 上传并解包到 /opt/shyissh
scp deploy-server.tgz root@120.26.27.57:/opt/
ssh root@120.26.27.57 'mkdir -p /opt/shyissh && tar xzf /opt/deploy-server.tgz -C /opt/shyissh --strip-components=1'
```

完成后服务器上是：`/opt/shyissh/{docker-compose.yml, .env.example, app/, mysql/, nginx/}`。

---

## 3. 配置 `.env`

```bash
cd /opt/shyissh
cp .env.example .env

# 三个随机值：先各自生成，再填进 .env
openssl rand -hex 16     # → MYSQL_ROOT_PASSWORD
openssl rand -hex 16     # → REDIS_PASSWORD
openssl rand -hex 24     # → APP_API_KEY
openssl rand -base64 32  # → APP_CRYPTO_KEY
vi .env
```

必填项：

| 变量 | 说明 |
|---|---|
| `MYSQL_ROOT_PASSWORD` | MySQL root 口令（初始化时写入，之后改要进容器改） |
| `REDIS_PASSWORD` | Redis 口令 |
| `APP_API_KEY` | 接口鉴权；**不配则所有 `/api/**` 返回 401**，客户端/nginx 用同一个值 |
| `APP_CRYPTO_KEY` | SSH 凭据加密密钥；**一旦设置不可更换**（换了历史凭据解不开） |
| `DASHSCOPE_API_KEY` | 必填。Embedding / 对话 / 精排都走它；没有它知识库索引建不起来 |

`APPBUILDER_API_KEY` 可留空（`ssh-agent.yml` 里联网搜索默认关着）。

---

## 4. 启动

```bash
cd /opt/shyissh
docker compose up -d --build
docker compose ps              # 等 mysql/redis 变 healthy、app Up
docker compose logs -f app     # 看启动日志，Ctrl+C 退出
```

首次启动会自动发生这些事（按顺序）：

1. **mysql** 空库初始化：执行 `01-schema.sql` 建 22 张表，再执行 `02-data.sql` 灌演示数据；
2. **redis / qdrant** 起空实例；
3. **app** 启动后自动建 Qdrant 集合（`shiyissh_knowledge_hybrid_1024` 等），
   然后读 `docs/knowledge-base/*.md` 切段、调 DashScope 生成向量、写入 Qdrant（70 段，约 10~60 秒，取决于网络）。

> 注意：`mysql/init` **只在数据卷为空的第一次启动时执行**。如果你先起过一次、后来才改 SQL，需要
> `docker compose down -v` 删卷重来（会清空数据库）。

---

## 5. 验证

```bash
# 1) 端口和进程
curl -s -o /dev/null -w '%{http_code}\n' http://127.0.0.1/          # 期望 200
docker compose ps

# 2) 鉴权由 nginx 注入 X-Api-Key，所以不带 key 也应返回 200（非 401）
curl -s -o /dev/null -w '%{http_code}\n' http://127.0.0.1/api/agent/check

# 3) SSE 对话（带 key）
curl -N -X POST http://127.0.0.1/api/agent/graph/chat_stream \
  -H 'Content-Type: application/json' -H 'X-Api-Key: 你的APP_API_KEY' \
  -d '{"message":"查看磁盘使用率","terminalSessionId":"1","userId":"1"}'
```

4) 浏览器打开 `http://120.26.27.57/`，客户端里先在设置填 API Key，再「新建连接」：
主机 `127.0.0.1`、端口 `22`、用户名 `root`、认证用密码或私钥 → 保存后即可对话。

> **给外部测试者用**：nginx 已经统一注入 `X-Api-Key`（`nginx/templates/default.conf.template`），
> 测试者**不需要在设置里填任何 key**，打开页面直接对话即可。限流为单 IP 30 次/分钟、突发 20。
>
> 这意味着拿到链接的人都能用这台机器上的 root 身份执行命令。只给可信的人看；
> 若要真正公开，务必先按「9. 安全提醒」做隔离（非 root 连接、只读挂载、每日重置）。

---

## 6. 数据说明

`02-data.sql` 里带了这些演示数据（来自本地开发库，已脱敏）：

| 表 | 行数 | 说明 |
|---|---|---|
| `agent_wiki` | 11 | Agent 沉淀的运维知识（含故障排查结论） |
| `long_term_memory` | 2 | 长期记忆样例（启动后会自动补向量） |
| `ops_synonym` | 10 | 检索同义词（RAM/内存等） |
| `agent_task` / `approval_request` / `task_event` / `task_report` / `change_request` / `change_step` / `verification_result` | 19/19/104/15/4/4/4 | v1.2 任务编排演示数据 |

**没有迁移的**：

- `ssh_connection` / `ssh_connection_config`：存的是 `APP_CRYPTO_KEY` 加密后的凭据，换机器换密钥就解不开，请在页面里重新添加；
- `chat_session` / `chat_message`：历史会话，演示不需要；
- `graph_checkpoint` / `graph_thread`：LangGraph 检查点，旧的 threadId 在新库里没意义；
- 知识库向量：不迁，启动时从 md 重新生成。

---

## 7. 日常运维

```bash
docker compose ps
docker compose logs -f app
docker compose restart app
docker compose down            # 停（保留数据卷）
docker compose down -v         # 停 + 删数据（慎用）

# 备份数据库（在容器里执行，导到宿主机）
docker compose exec -T mysql mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" shiyissh \
  | gzip > /opt/backup-$(date +%F).sql.gz
```

升级流程：本地重新 `package` → `scp` 覆盖 `app/shyissh-server-app.jar` → 服务器 `docker compose up -d --build app`。

---

## 8. 常见问题

| 现象 | 原因 / 处理 |
|---|---|
| 所有接口 401 | `.env` 的 `APP_API_KEY` 没填，或客户端没带 `X-Api-Key` |
| 启动报 `Table 'shiyissh.xxx' doesn't exist` | 数据卷早就存在，`mysql/init` 没执行过 → `docker compose down -v` 后重来 |
| app 反复重启 / OOMKilled | 没加 swap 或 `JAVA_OPTS` 的 `-Xmx` 太大；先加 swap，再降 Xmx |
| 知识库检索为空 | 看 `docker compose logs app | grep -i knowledge`：多半是 `DASHSCOPE_API_KEY` 错或服务器出不了网 |
| Qdrant 连不上 | 确认 `docker compose ps` 里 qdrant 是 Up；`.env` 不需要配 QDRANT_HOST，compose 里已固定为 `qdrant` |
| 保存 SSH 连接报错 | `APP_CRYPTO_KEY` 为空或短于 32 字符 |

---

## 9. 安全提醒

- `8091` 只绑本机，**不要**改成 `0.0.0.0` 暴露到公网；
- `APP_CRYPTO_KEY` 设好就不要再改（换了要重新录入所有 SSH 凭据）；
- 生产环境建议把 nginx 的 443 + 证书段打开，80 做 301 跳转；
- 本机即被管理机器，页面里能执行的命令就是 root 权限——访问口令（`APP_API_KEY`）务必用强随机值。