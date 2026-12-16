# Heath-Buddy 后端

Spring Boot 4.0.9 / Java 22 / Maven Wrapper 3.9.6。端口 `8081`。用户账号、运动记录、饮食记录和任务计划保存在 MySQL。

## 运行

在此目录执行：

```powershell
.\mvnw.cmd spring-boot:run
```

macOS/Linux：`sh ./mvnw spring-boot:run`。项目根目录也可以执行 `npm run backend`。

IDEA 打开此目录中的 `pom.xml`，SDK 设置为 JDK 22，重新加载 Maven，然后运行 `com.heathbuddy.HeathBuddyApplication`。

如果端口 8081 被之前的 springboot_vue 示例占用，请先停止那个示例。

## 数据库与登录

在领养和运动饮食表就绪后执行 `database/upgrade_pet_health.sql`。小鹅健康按宠物、账号和北京时间日期记录在 `pet_health_days`，换日后首次读取时结算。当天的照料和计划快照与当天起始状态分开存放。过去的生病日期会保留，成长汇总按运动开始日排除此类记录。更改当天记录会重新计算当天分数，历史健康结算不回滚。

登录后 `GET /api/pet-health` 读取状态。通过 `POST /api/pet-health` 提交睡眠反馈、已生效的手动餐次和睡眠时段、跳过或撤销、摸头和喂食。客户端不能直接设置真实健康值。可在测试环境设置 `HB_HEALTH_DB_TEST=true` 运行 MySQL 集成测试，每项测试使用独立事务并回滚。

使用已有的 `health_buddy.users` 表，不在启动时重建表。JDBC 连接默认指向 `127.0.0.1:3306/health_buddy`，用户 `root`。本机密码在 `config/application-local.properties` 中，文件不提交。其他机器可复制 `config/application-local.properties.example` 并修改，或设置环境变量 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD`。

四页引导升级使用 `database/upgrade_onboarding.sql`，本机已执行：username 扩为 254，新增数据字典中的 pet_species/user_pets，初始化三种首批可领养宠物。不覆盖现有用户和宠物配置。新环境先建 users，再执行升级。

| 方法 | 地址 | 用途 |
| --- | --- | --- |
| GET | `/api/auth/csrf` | 获取写操作安全凭证，返回 `token`、`headerName` |
| POST | `/api/auth/register` | `{username,password,nickname}`，写入用户表并自动登录 |
| POST | `/api/auth/login` | `{username,password}`，验证 BCrypt 密码并建立会话 |
| POST | `/api/auth/dev-login` | 无需账号密码；仅开启本地临时入口时创建或复用独立体验账号、准备默认宠物并建立会话，关闭时返回 404 |
| GET | `/api/auth/me` | 返回当前登录用户的安全资料 |
| PUT | `/api/auth/me` | `{nickname,avatarUrl,petName}`，更新昵称、头像地址及当前宠物名称；avatarUrl=null 恢复默认头像 |
| POST | `/api/auth/pet` | `{species,name}`，首次领养 GOOSE / CAT / RABBIT；重复提交返回现有宠物 |
| POST | `/api/auth/avatar` | multipart 的 file 字段，上传头像，返回 avatarUrl，再提交到 me 保存资料 |
| GET | `/api/avatars/{userId}/{name}` | 读取当前用户的头像文件，其他账号不可读取 |
| POST | `/api/auth/logout` | 使服务端会话失效并清除 Cookie |

新注册使用邮箱或中国大陆手机号；邮箱最长 254 字符，统一去空格、转小写；手机号 +86 前缀统一移除。原有 3–32 位字母/数字/下划线账号可继续登录。昵称、宠物名 1–40 字，密码 8–64 字符且 UTF-8 不超过 72 字节。唯一索引防止重复注册，冲突返回 409；登录错误统一返回“账号或密码不正确”。停用账号不能登录或访问用户数据。

临时入口默认 `app.dev-login-enabled=false`；本机忽略配置开启为 true，部署时关闭。Vue 仅在开发模式显示按钮。入口使用正常用户无法注册的内部账号 `dev:quick-entry`，随机密码只保存 BCrypt 摘要，密码不发送给前端。首次点击才创建体验账号及小鹅“团团”，后续复用，保留体验资料；所有开发者共用此体验账号。账号与宠物准备在同一事务中完成，锁定用户行防止重复领养，停用后不能通过临时入口登录。临时登录也必须携带 CSRF 凭证，登录后使用与普通账号相同的会话和用户隔离规则。

响应沿用 `{code,message,data}`。用户资料含 `id`（字符串）、`username`、`nickname`、`avatarUrl`、`status`、`createdAt`、`pet`，不返回密码或密码摘要。pet 尚未领养时为 null，前端继续第四页；已领养时包含 id/species/name/level/growth/fullness/mood。首次领养锁定用户行，配合当前宠物唯一索引及锁定读取，避免多标签页重复领养。

头像支持 3MB 内有效 JPG/PNG，限制 2000 万像素；服务端验证并重编码成 512×512 PNG，随机文件名，无原始文件名或执行内容。前端选图时预裁切并清理图片元数据。默认文件目录为启动目录的 uploads/avatars，可用 `AVATAR_DIRECTORY` 设为固定绝对目录。头像 URL 必须属于当前用户，资料更新与宠物改名在同一事务内完成。

浏览器使用 HttpOnly、SameSite=Lax 的 `JSESSIONID` Cookie。写请求必须先获取 CSRF 凭证，再通过返回的请求头名称提交该 token；登录成功后重新获取凭证。客户端还发送 `X-User-Id`，只用于检测其他标签页切换账号，实际身份以服务端会话为准。会话空闲超时 30 分钟，后端重启后失效。上线使用 HTTPS 和 `SESSION_COOKIE_SECURE=true`。

未登录访问受保护接口返回 401；CSRF 失效返回 HTTP 403、业务 `code=419`，前端仅对此情况重新获取凭证并重试一次；数据库暂时不可用返回 503，不返回 SQL 及连接详情。

## 健康记录与任务计划

已有 users 表后执行 `database/upgrade_health_records.sql`，建立 `exercise_records`、`diet_records` 和 `task_plans`。表关联用户账号，读写均从服务端会话确定 `user_id`。删除后保留记录编号，重复提交旧请求不会把已删数据写回来。

| 方法 | 地址 | 用途 |
| --- | --- | --- |
| GET / POST | `/api/workouts` | 读取或保存已结束的跑步、步行 |
| GET / POST | `/api/meals` | 读取或保存已确认的饮食及食物、热量估算、识别来源 |
| GET / POST / PUT | `/api/plans` | 列出、新增或更新单日任务、周计划、阶段目标 |
| DELETE | `/api/workouts?id=…`、`/api/meals?id=…`、`/api/plans?id=…` | 删除相应记录或计划 |

周计划由所选周的周一起算，保存一个计划内各项安排的顺序、星期、目标与用餐时段。前端按本机日期筛出当天任务。更新计划携带已有的 `revision`，与服务器版本冲突时请重新打开计划。浏览器的旧计划使用 `POST /api/plans?importing=true` 导入，标记用于兼容旧版没有用餐时段的计划格式。

### POST /api/workouts

需要登录，并携带会话 Cookie 和 CSRF 请求头。通过 `@RequestBody` 接收 JSON，请求头 `Content-Type: application/json`：

```json
{
  "id": "workout:2026-11-18T01:00:00.000Z:run",
  "type": "run",
  "startedAt": "2026-11-18T01:00:00.000Z",
  "at": "2026-11-18T01:00:00.000Z",
  "elapsedSeconds": 600,
  "distanceKm": null,
  "estimatedCalories": null
}
```

- `type` 仅支持 `run` / `walk`。
- `id` 非空且最多 200 字符；同一用户重复 id 返回最初保存的记录，不重复插入。不同用户可使用相同记录编号。
- `startedAt`、`at` 是合法的带时区时间字符串。
- `elapsedSeconds` 是大于 0 的整数秒。
- 距离和热量允许 null；提供时必须为非负有限数字。
- 后端生成中文 `label`（跑步/步行）和 `receivedAt`（接收时间）。

成功返回 HTTP 200 和 `{ "code": 200, "message": "success", "data": 运动对象 }`。运动对象包含请求字段，以及后端生成的 `label`、`receivedAt`。

参数错误返回 HTTP 400 和 `{ "code": 400, "message": "具体错误", "data": null }`。

### GET /api/workouts

需要登录。只返回当前用户的运动记录，按开始时间倒序排列，没有记录时 `data` 为 `[]`。可通过 `@RequestParam` 筛选类型：

```text
GET /api/workouts?type=run
GET /api/workouts?type=walk
```

## 集市与模拟订单

已有用户表后执行 `database/upgrade_shop.sql`，创建商品、购物车、订单、订单明细与健康币账户共五张表。脚本初始化运动水壶，每个账号首次读取集市时获得 128 枚演示健康币。

| 请求 | 用途 |
| --- | --- |
| GET `/api/shop` | 读取商品、购物车和健康币余额 |
| PUT `/api/shop/cart/{productId}` | 设置商品数量，数量为 0 时移除 |
| GET `/api/shop/quote?useCoins=true` | 核对结算清单和可抵扣金额 |
| POST `/api/shop/orders` | 使用结算凭证和请求编号提交模拟订单 |
| GET `/api/shop/orders` | 查询账号下的订单和明细 |
| POST `/api/shop/orders/{orderNo}/transition` | 模拟支付、取消、模拟发货或确认收货 |

服务端用整数分计价。默认 100 枚健康币抵 ¥1，抵扣金额最多为合资格商品小计的 10% 且不超过 ¥5。上限与比例可通过 `app.shop.max-discount-cents`、`app.shop.discount-percent` 设置。下单时冻结库存和健康币，模拟支付后扣除，取消或超过 30 分钟未支付时释放。

## DeepSeek 健康宠物伙伴

在启动后端的环境中设置 `DEEPSEEK_API_KEY`，或在本机的 `config/application-local.properties` 中填写 `app.ai.deepseek.api-key`，重启后端即可从记录页的「聊一聊」发送消息。默认模型为 `deepseek-flash`，可以通过 `DEEPSEEK_MODEL` 指定其他 DeepSeek 模型。 [DeepSeek API 文档](https://api-docs.deepseek.com/api/create-chat-completion/)

`POST /api/chat` 需要登录和 CSRF 凭证，请求体是按时间顺序排列的消息数组，例如 `[{"role":"user","content":"帮我想一个课间活动"}]`。后端接受最近六轮对话及本次提问，返回统一结构中的 `data` 字符串。DeepSeek 按健康话题规则简短回复，对话历史留在页面内存中。

- `POST /api/chat/analysis` 在用户同意后，汇总当前账号最近 7、14 或 30 天的运动次数、时长和已测里程，再将摘要交给 DeepSeek。
- `POST /api/chat/plan` 根据用户选定的周期和可用时间生成周计划或阶段目标草稿。勾选参考运动记录时才使用最近 14 天的运动摘要。草稿填入原有的「创建大计划」表单，由用户编辑并保存。

## 代码

- `src/main/java/com/heathbuddy/HeathBuddyApplication.java`：启动类。
- `controller/` 接收登录、运动、饮食和计划等 HTTP 请求。
- `service/` 处理业务规则、参数校验及事务。
- `repository/` 通过 JdbcTemplate 执行 MySQL 查询和写入。
- `model/` 定义运动记录、饮食记录、任务计划及用户资料等数据对象。
- `common/` 提供统一的 `Result` 返回格式和异常处理。
- `config/` 配置跨域、会话、密码校验和 CSRF。
- `ai/` 封装 DeepSeek 请求、超时和返回结果解析。

以保存饮食为例，请求依次经过 `MealController → MealService → MealRepository → MySQL`，保存结果以 `Result<MealRecord>` 返回。

本次仅做构建与静态检查，没有执行测试。跳过测试打包：`npm run backend -- -Dmaven.test.skip=true package`（在项目根目录执行）。
