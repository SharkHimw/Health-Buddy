# Heath-Buddy 后端

Spring Boot 4.0.9 / Java 22 / Maven Wrapper 3.9.6。端口 `8081`。用户账号、运动记录、饮食记录和任务计划保存在 MySQL。

## 运行

首次运行请先按[数据库迁移指南](../docs/database.md)准备空库或恢复备份。Spring Boot 启动时执行 [Flyway 脚本](src/main/resources/db/migration)。在此目录执行以下命令。

```powershell
.\mvnw.cmd spring-boot:run
```

macOS/Linux：`sh ./mvnw spring-boot:run`。项目根目录也可以执行 `npm run backend`。

IDEA 打开此目录中的 `pom.xml`，SDK 设置为 JDK 22，重新加载 Maven，然后运行 `com.heathbuddy.HeathBuddyApplication`。

如果端口 8081 被之前的 springboot_vue 示例占用，请先停止那个示例。

## 伙伴手机电量

V6 新增 `chat_battery_days`。每个账号按北京时间自然日独立计费，零点自动使用新的一行，不依赖客户端时钟或定时任务。

- 登录后 `GET /api/chat/battery` 读取主电量、备用电量、今日已获奖励、本周达标天数和距下次重置的秒数。`POST /api/chat/battery/recharge` 只转入能装下的备用电量，沿用登录和 CSRF 校验。
- 每日基础电量 100%。聊天、追问 4%，AI 修改草稿 5%，分析运动 8%，生成或重新生成计划 12%。聊天入口按后端校验后的结果结算。普通统计预览、空记录分析、手动编辑和保存不计费。模型失败不扣电。每账号每天同一时刻只允许一个 AI 请求，90 秒后可回收失效请求。
- 在当天保存运动时，按记录结束日匹配单日和周计划的步行、跑步、运动任务，只统计计划创建后开始的记录。至少一项且全部达标时发 5%，周一至周日的第 5 个达标日另发 15%。奖励按天只结算一次，不因删除、重新提交或打开聊天重复发放。历史补录、累计阶段目标、普通打卡不参与。未充入的电量也会在零点清空。
- 额度仅适用于宠物聊天及其 AI 工具，饮食拍照识别保持原逻辑。

## 数据库与登录

V4 创建宠物健康表。小鹅健康按宠物、账号和北京时间日期记录在 `pet_health_days`，换日后首次读取时结算。当天的照料和计划快照与当天起始状态分开存放。过去的生病日期会保留，成长汇总按运动开始日排除此类记录。更改当天记录会重新计算当天分数，历史健康结算不回滚。

登录后 `GET /api/pet-health` 读取状态。通过 `POST /api/pet-health` 提交睡眠反馈、已生效的手动餐次和睡眠时段、跳过或撤销、摸头和喂食。客户端不能直接设置真实健康值。可在测试环境设置 `HB_HEALTH_DB_TEST=true` 运行 MySQL 集成测试，每项测试使用独立事务并回滚。

JDBC 连接默认指向 `127.0.0.1:3306/health_buddy`，用户 `root`。本机密码在 `config/application-local.properties` 中，文件不提交。其他机器可复制 `config/application-local.properties.example` 并修改，或设置环境变量 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD`。

V1 创建用户表，V2 支持 254 字符的用户名并创建 `pet_species`、`user_pets`，初始化三种可领养宠物。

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

V3 建立 `exercise_records`、`diet_records` 和 `task_plans`。表关联用户账号，读写均从服务端会话确定 `user_id`。删除后保留记录编号，重复提交旧请求不会把已删数据写回来。

| 方法 | 地址 | 用途 |
| --- | --- | --- |
| GET / POST | `/api/workouts` | 读取或保存已结束的跑步、步行 |
| GET / POST | `/api/meals` | 读取或保存已确认的饮食及食物、热量估算、识别来源 |
| POST | `/api/meals/recognize` | 登录后上传单张餐食照片获取预览，不写入数据库 |
| GET / POST / PUT | `/api/plans` | 列出、新增或更新单日任务、周计划、阶段目标 |
| DELETE | `/api/workouts?id=…`、`/api/meals?id=…`、`/api/plans?id=…` | 删除相应记录或计划 |

识别接口使用会话和 CSRF 凭证，以 `multipart/form-data` 提交 `file` 和 `sharePhoto=true`。前端将照片缩放到长边不超过 1440 像素，后端接受不超过 3 MB、每边不超过 2048 像素的 JPEG 或 PNG，重新编码后通过 DeepSeek 图像接口发送。使用聊天共用的后端 `DEEPSEEK_API_KEY`，视觉模型固定为 `deepseek-flash`，无需额外建表。请勿将密钥放在前端或提交到 Git。

返回的 `status` 为 `food`、`not_food` 或 `uncertain`。只有 `food` 返回食物明细 `items[{name, portion, calories}]`。总千卡 `estimatedCalories` 仅在所有项都有估算时求和。用户确认后仍使用原有的 `POST /api/meals` 保存名称、份量、总千卡及用餐信息。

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

V3 补充可空的 `route_json` 列。保存运动时可选传 `route`，包含 `online` 和 `points`。每个点有 `lat`、`lng` 和 `newSegment`，首点和恢复后的首点标记为新段。列表只返回 `hasRoute` 标识。登录后可用 `GET /api/workouts/route?id=…` 单独读取当前账号的路线。没有路线、记录已删除或不属于该账号均返回 404。删除记录时同时清空坐标。

需要登录。只返回当前用户的运动记录，按开始时间倒序排列，没有记录时 `data` 为 `[]`。可通过 `@RequestParam` 筛选类型：

```text
GET /api/workouts?type=run
GET /api/workouts?type=walk
```

## 集市与模拟订单

V5 创建商品、购物车、订单、订单明细与健康币账户共五张表。脚本初始化运动水壶，每个账号首次读取集市时获得 128 枚演示健康币。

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

聊天接口均需登录和 CSRF 凭证。聊天页面通过 `POST /api/chat/turn` 提交最近六轮及本次消息 `messages`、本地日期 `today`、可选的当前草稿 `draft`、需求摘要 `brief`、宠物喂食加成 `feedingBonus` 和本轮运动摘要授权 `shareWorkouts`。只有明确勾选时才附上近 14 天运动统计。使用统计摘要的对话轮次不进入后续聊天历史。手动编辑带回的草稿也将随下一轮发送给 DeepSeek。

返回的 `data.topic` 可以是 `health`、`unrelated`、`ask`、`draft`、`edit` 或 `review`。后端把局部改动合并进当前草稿，计算实际日期，校验目标、星期和用餐时段，返回完整的无主键草稿。此接口不写入正式计划。每个账号在当前浏览器保留一份未完成的计划、需求摘要、待回答的问题及最近八次修改。取消或成功保存后清理本地草稿。

用户核对最新卡片后，点击「确认创建」、在完整表单中提交或紧接卡片明确要求保存，页面才通过现有 `POST /api/plans` 创建。失败后可以使用同一编号重试。跨日需重新核对原日期，已过期的草稿需调整后再提交。已保存的计划仍通过「管理计划」修改。

旧版 `POST /api/chat` 仍可使用，请求体是按时间顺序排列的消息数组，例如 `[{"role":"user","content":"还想吃点东西吗？"}]`。页面在内存中保留最近六轮普通对话，发送时连同本次提问交给后端，响应的 `data` 是字符串。问候、身份和状态问题都会调用 DeepSeek。

每轮普通对话都会把上述消息和宠物当前的游戏状态发给 DeepSeek。后端读取当前账号的宠物档案，提供物种、心情、饱食度、成长点、等级、阶段、进度及升级所需点数。小鹅还会按宠物面板的逻辑更新健康值、今日变化、健康状态和成长暂停状态。猫和兔没有小鹅的健康值，前端通过可选查询参数 `feedingBonus` 传入当天本机的饱食度加成（整数 0–100），只用于生成本轮回复。开发预览不会改变实际数值。

宠物状态不包含账号资料、运动明细、睡眠、用餐记录或日程。模型用 `{{petName}}` 指代宠物名，后端在展示前替换。用户主动写在消息中的内容会随对话发送。

- 在聊天框询问“你能帮我分析我的运动数据吗？”时，前端调用 `POST /api/chat/summary`，只提交 `{"days":14}`。支持最近 7、14 或 30 天，默认 14 天。后端按当前账号统计步行和跑步，计算单次平均时长，并与此前等长时段比较。该轮提问和统计结果不进入普通聊天历史。
- `POST /api/chat/analysis` 需要 `shareWorkouts: true`。后端重新统计所选时段的运动次数、时长和已测里程。用户从统计卡片确认时，将本次问题 `question` 和摘要交给 DeepSeek。手动点击“分析运动”只分享摘要。没有记录时直接提示，不调用模型。
- `POST /api/chat/plan` 根据用户选定的周期和可用时间生成周计划或阶段目标草稿。勾选参考运动记录时才使用最近 14 天的运动摘要。草稿进入同一张聊天卡片，也可在「创建大计划」表单里手动编辑。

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
