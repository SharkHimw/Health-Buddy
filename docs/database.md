# 健康伙伴数据库迁移指南

## 换电脑时选一种方式

| 目标 | 在旧电脑上 | 在新电脑首次启动后端前 |
| --- | --- | --- |
| 只需要表结构和初始数据 | 带上完整项目 | 双击 `db-init.cmd`，准备空库 |
| 连账号、宠物、运动和背包一起带走 | 暂停写入，双击 `db-backup.cmd` | 双击 `db-restore.cmd`，将可信的备份文件拖进窗口，回车 |
| 原电脑已有 Flyway 记录 | 更新代码即可 | 保持原连接，启动后端 |

这些命令都在项目根目录。需要 Node.js、MySQL 8 和 PATH 中的 `mysql`、`mysqldump`。后端还需要 JDK 22，先用 `java -version` 和 `$env:JAVA_HOME` 检查终端使用的版本。首次用 Maven 可能需要联网。

1. 确认脚本显示的连接地址和库名，按提示输入 MySQL 密码。默认连接本机 `127.0.0.1:3306/health_buddy`，用户 `root`。脚本只连本机，可通过 `HB_DATABASE`、`HB_MYSQL_PORT`、`DB_USERNAME`、`DB_PASSWORD` 覆盖。使用自定义 `DB_URL` 时请明确设置脚本的目标库和端口。脚本不读取本机 Spring 配置。
2. 配置后端。将 `backend/config/application-local.properties.example` 复制为同目录的 `application-local.properties`，填入本机密码。地址、用户可以通过 `DB_URL` 和 `DB_USERNAME` 配置。数据库用户应有目标库建表、建索引、修改表和读写权限。新建数据库需要相应权限。
3. 在项目根目录运行 `npm run backend`。Flyway 在启动时自动执行缺少的版本。前端在另一终端运行 `npm install` 和 `npm run dev`。
4. 确认版本后登录，检查宠物、记录和背包。头像文件存放在 `AVATAR_DIRECTORY` 指定的目录（默认后端工作目录下的 `uploads/avatars`），如需保留请单独复制。浏览器本地数据也不在 MySQL 备份中。

也可直接从终端执行下列命令。初始化和恢复按需选择，恢复时应在首次启动后端前导入。

```powershell
node scripts/database.mjs init
node scripts/database.mjs backup
node scripts/database.mjs restore "D:\备份\原始文件名.sql"
```

## 备份和恢复的边界

- 备份写入 `%USERPROFILE%\Heath-Buddy-backups`，包含表结构、业务数据和已有的 Flyway 历史。文件名末尾的摘要用于检查复制是否完整，请保留原文件名。失败的 `.partial` 文件不可恢复。
- SQL 含账号密码哈希、健康数据等个人信息，明文存放。请加密传输、限制访问，不要提交或上传到公共仓库。摘要不能鉴别文件来源，只恢复自己的可信备份。
- 工具适用于本项目的 InnoDB 表，不包含 MySQL 账号、触发器、事件和存储过程。备份时避免并发修改表结构。恢复仅接受空库或尚不存在的库，不覆盖已有表，也不合并两台电脑上的修改。
- 目标库已有数据时，可在新的 PowerShell 窗口中先设置 `$env:HB_DATABASE='health_buddy_copy'`，再执行恢复命令。测试时将后端的 `DB_URL` 指向同一新库，保留原连接参数。确认新库正常后再决定是否长期切换。
- 恢复中断可能留下部分表。保留原库和原备份，排查日志后换新空库重试。

## 已有表但从未接入 Flyway

先备份，核对实际连接和表结构。空库、已经有历史表的库不需要设置基线。恢复自接入 Flyway **以前** 的备份也属于旧库。

```sql
SELECT DATABASE(), @@port;
SHOW TABLES;
SHOW CREATE TABLE users;
```

| 版本 | 迁移内容 |
| --- | --- |
| V1 | users |
| V2 | 邮箱长度、宠物种类与领养、3 种初始伙伴 |
| V3 | 运动、饮食、计划，含 steps 和 route_json |
| V4 | 宠物健康日记 |
| V5 | 集市商品、购物车、钱包、订单与明细 |
| V6 | 聊天电量 |
| V7 | 伙伴圈的 6 张表 |
| V8 | 背包的 4 张表和 8 个初始物品定义 |

可在另一个空库从零迁移，对比 `SHOW CREATE TABLE`、索引、约束和初始数据编码。完整 V8 共 23 张业务表。基线只登记版本，不会验证或补齐被跳过的内容。不能单凭表数量推断版本。特别是早期短用户名表，V2 依赖原有的 `ck_users_1` 检查约束。若约束名不同、表结构不完整或版本不连续，先在副本中核对并修复差异。

**仅对已核实的旧库操作**。例如已完整达到 V8，在本机忽略提交的 `backend/config/application-local.properties` 临时增加以下两行。

```properties
spring.flyway.baseline-on-migrate=true
spring.flyway.baseline-version=8
```

启动后端一次，确认历史表新增基线记录，随即移除两行并重启。若只完整达到 V6，则版本填 6，启动时执行 V7 和 V8。公共配置保留 `baseline-on-migrate=false` 和 `clean-disabled=true`。

## 验证和后续开发

```sql
SELECT installed_rank, version, description, type, success
FROM flyway_schema_history ORDER BY installed_rank;
```

空库首次升级到 V8 应有 8 行成功记录。原有完整库接入后只有一条 V8 的 BASELINE 记录也正常。重启应显示无需迁移。Flyway 依据已记录的版本和校验值判断待执行的脚本，手工删表后不会重新执行旧版本。

- 唯一生效的脚本目录为 [backend/src/main/resources/db/migration](../backend/src/main/resources/db/migration)。下次变更从 `V9__描述.sql` 开始，用两个下划线。每次先核对最新编号，再和代码一起提交。已执行过的文件不要修改、删除或重命名。
- 不写固定库名、`USE` 或 `CREATE DATABASE`。基础字典数据可以随版本初始化，真实用户和私密数据不进迁移脚本。
- 在独立测试库验证空库启动、旧版升级、再次启动。需要运行数据库测试时在测试终端设置以下变量，确认本机配置没有覆盖测试连接。

```powershell
$env:DB_URL='jdbc:mysql://127.0.0.1:3306/health_buddy_test?characterEncoding=UTF-8&connectionTimeZone=UTC'
$env:HB_HEALTH_DB_TEST='true'
$env:HB_INVENTORY_DB_TEST='true'
$env:HB_CIRCLE_DB_TEST='true'
npm run backend -- test
```

提前准备好独立的 `health_buddy_test` 空库。首次测试会建表，第二次应跳过迁移。若报校验错误，先核对版本和 Git 中的原脚本。MySQL 的结构变更可能已部分生效，先备份并对照实际结构排查，不要直接删除历史表或盲目运行 repair。
