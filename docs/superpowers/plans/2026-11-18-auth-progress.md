# SDD ledger — plan: docs/superpowers/plans/2026-11-18-auth.md

Pre-flight: 用户表字段和现有 Result 响应兼容；所有消费者统一通过会话获取用户身份。后端与前端同时切换认证，禁止只做登录页面。

Ruling: 按现有工作区直接实施，无 Git 仓库可创建分支；用户已授权功能开发，无需重复询问实现选择。
Ruling: 用户明确要求不做测试，因此跳过 TDD 和测试执行；以构建和独立静态审查交付，并说明验证范围。

Task 1: complete — 用户表 JDBC、安全会话、注册/登录/当前资料/昵称更新/退出、运动隔离已实现，最终编译及打包通过。
Task 2: complete — 登录注册、登录后挂载原界面、资料与账号弹层、本地数据隔离、上传生命周期处理已实现。
Ruling: 通过 X-User-Id 做会话身份一致性检查，防止其他标签页切换 Cookie 后旧页面误上传；该头不作为身份来源。
Ruling: 现有运动接口测试只调整构造依赖以维持代码兼容，未新增、未运行测试。
Task 3: complete — 文档、本机忽略配置、前端构建、后端编译及打包、独立静态审阅已完成。

Static review: 独立只读审阅发现预览端口 4173 未加入 CORS；已补充预览来源，并固定开发/预览端口、启用 strictPort，防止自动换端口后认证失败。没有其他重要发现。
Review rulings: 匿名记录不迁移、内存运动记录、演示模块保留均符合本次范围；跨标签页即时刷新暂不实现，服务端身份一致性检查阻止错账号写入；密码找回、限流与管理界面不在本次本地账号功能范围。

Verification: `npm run build` 成功（128 modules）；Maven 3.9.6 `-o -B -Dmaven.test.skip=true compile` 成功；`-B -U -Dmaven.test.skip=true package` 成功，生成可执行 Spring Boot jar。首次打包因依赖下载中网络解析中断失败，重新下载后成功。
Verification limits: 遵照用户要求，没有运行测试、启动应用做联调或创建测试账号；仅做构建与静态审阅。MySQL 原表和已有数据未做迁移或修改。
