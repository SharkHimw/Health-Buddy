# SDD ledger — plan: docs/superpowers/plans/2026-11-18-onboarding.md

Pre-flight: 原 App 登录后立即卸载 auth.vue；调整为有已领养宠物后才进入 BuddyApp。头像、宠物均从当前用户资料读取，沿用现有会话与 CSRF。
Ruling: 按用户明确四页要求直接执行，不另设设计审批；保留旧用户名登录，仅新注册限定邮箱或手机号。
Ruling: 依照原数据字典使用 pet_species/user_pets，首次领养以用户行锁与当前宠物唯一索引保证不重复；资料更新保存头像地址和宠物名。
Ruling: 用户要求不做测试，改用构建及静态审查；工作区无 Git，不创建提交或工作树。
Task 1: complete — 邮箱/手机号、用户资料/头像文件、领养接口已实现；升级脚本已在现有 MySQL 执行，账号容量确认为 254，三张表存在；未创建测试用户。
Task 2: complete — 两幅原生插图、四页引导、纸箱点击打开与宠物取名已实现；注册/刷新后按真实 pet 状态继续引导。
Task 3: complete — 首页/资料/记录/餐食中的宠物统一显示；资料编辑含头像预览与上传；演示记录页及入口删除，自动同步保留。
Task 4: complete — 前后端最终打包通过；四页外观截图已逐页检查，独立静态审阅的重要问题已处理。
Ruling: 按原字典持久化宠物类型与姓名，颜色保留原有按用户本机存储；头像以独立文件持久化，数据库只保存地址。
Ruling: 视觉预览使用独立临时浏览器及纯展示身份，不发送真实注册/领养/上传请求；未执行测试。
Static review: 独立只读审阅发现删除演示页后缺少历史详情中的手动同步入口；已补回单条运动的同步按钮、进行中/失败/成功反馈，避免服务恢复但浏览器 online 状态未改变时无法重试。
Review rulings: 未使用的 workoutSync 列表状态暂保留，属于内部清理而非用户可见问题；旧头像保留清理策略后续再定。验证码、宠物切换、游戏指标结算不在本次要求内。
Ruling: 领养事务首先锁定用户行，再建立读取快照，避免同一账号多标签页等待后仍使用旧快照；不对无宠物的范围做 gap lock。

Verification: 最终 `npm run build` 成功（139 modules）；Maven 3.9.6 `-o -B -Dmaven.test.skip=true package` 成功，明确跳过测试编译及执行。数据库升级执行成功，原用户保留，username 容量 254，users/pet_species/user_pets 三张表存在。
Visual QA: 独立临时展示页分别渲染四页，检查真实插图、注册表单及打开后的纸箱。图片保存到本次 visualizations/onboarding/guide-1.png 至 guide-4.png。预览网页已删除，5185/5186 临时服务已关闭，临时浏览器资料已清理。
Verification limits: 遵照用户要求，没有新增或运行测试，没有用真实账号进行注册、登录、领养或头像上传联调；数据库操作限于本次必要结构升级和宠物种类配置。
