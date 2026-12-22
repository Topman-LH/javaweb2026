# 会议预约与会务平台（G01）

Java Web 后端开发技术课程设计小组项目。后端用 Spring Boot 3 提供 REST 接口，前端是放在 `resources/static` 的原生页面，接口统一挂在 `/api` 下。

小组：刘豪（组长）、黄浩冉、谢俊荣。分工和提交统计见 `docs/contribution-table.md`。

## 目录说明

| 路径 | 内容 |
| --- | --- |
| `backend/` | 后端工程，含 `pom.xml`、`src/` 和可选的 `Dockerfile` |
| `database/` | `schema.sql`（建库、15 张表、4 个视图、4 个触发器、2 个存储过程）与 `seed.sql`（演示数据） |
| `docs/requirements.md` | 角色权限、功能需求、业务规则和状态流转图 |
| `docs/database-design.md` | ER 图、表结构、索引、视图、触发器与存储过程 |
| `docs/api-doc/` | 接口文档（Markdown 与 OpenAPI 导出） |
| `docs/api-test/` | Postman 测试集合、自动化脚本与测试结果 |
| `docs/business-flow-record.md` | 主流程、异常流程、统计的测试数据与结果 |
| `docs/contribution-table.md` | 成员分工、负责的类和提交次数 |
| `docs/ai-usage-statement.md` | AI 工具使用说明 |
| `docs/images/` | ER 图与状态流转图 |
| `课程设计报告.docx` | 课程设计报告 |

## 环境要求

- JDK 21
- Maven 3.9 及以上
- MySQL 8.0.16 及以上（用到 CHECK 约束，本机在 MySQL 9.6 上验证）

## 启动步骤

1. 启动 MySQL，导入建库脚本与演示数据。`schema.sql` 会先删除并重建 `meeting_platform` 库，重跑即可回到初始状态：

   ```
   mysql -uroot -p --default-character-set=utf8mb4 < database/schema.sql
   mysql -uroot -p --default-character-set=utf8mb4 < database/seed.sql
   ```

2. 数据源默认连接 `localhost:3306`，账号 `root`，密码 `123456`。本机不一致时，改 `backend/src/main/resources/application.yml`，或用环境变量覆盖：

   | 环境变量 | 默认值 | 说明 |
   | --- | --- | --- |
   | `DB_URL` | `jdbc:mysql://localhost:3306/meeting_platform?...` | 数据库连接串 |
   | `DB_USERNAME` | `root` | 数据库用户 |
   | `DB_PASSWORD` | `123456` | 数据库密码 |
   | `SERVER_PORT` | `8083` | 服务端口，上下文路径固定 `/api` |
   | `JWT_SECRET` | 配置文件内的课程用字符串 | JWT 密钥，生产环境用 `application-prod.yml` 时没有默认值，必须设置 |
   | `JWT_EXPIRATION` | `7200000` | 令牌有效期（毫秒） |

3. 进入 `backend` 目录构建并启动：

   ```
   cd backend
   mvn -DskipTests package
   java -jar target/meeting-platform-1.0.0.jar
   ```

   开发时也可以直接 `mvn spring-boot:run`。

4. 访问地址：

   - 前端页面：<http://localhost:8083/api/index.html>
   - 接口文档：<http://localhost:8083/api/doc.html>
   - 健康检查：<http://localhost:8083/api/health>

5. 可选容器构建：`backend/Dockerfile` 用两阶段构建，运行阶段需要外部 MySQL，通过 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD`、`JWT_SECRET` 注入。正常本机运行不需要 Docker。

## 演示账号

- 总管理员：`admin` / `111111`
- 部门管理员：`AAA` 到 `LLL`，密码与账号相同（12 个）
- 普通工作人员：`A001` 到 `L020`，每个部门 20 人，密码与账号相同（240 个）

账号和绑定的 11 位手机号都能登录，完整清单见 `database/seed.sql`。

## 测试

- 单元测试：在 `backend` 目录执行 `mvn test`，共 12 项（参数校验 8 项、会议事务 4 项），需要数据库为初始数据。
- 接口测试：先启动服务并保证数据库为初始数据，再进入 `docs/api-test/scripts` 执行：

  ```
  python api_test.py          # 90 项接口场景
  python data_driven_test.py  # 21 条数据驱动用例
  python load_test.py         # 20/50 并发读接口、并发抢会议室与 N+1 对比
  ```

  脚本默认访问 `http://localhost:8083/api`，只依赖 Python 标准库，运行结果写到脚本同目录的 json 文件。测试后重新导入两个 sql 可恢复演示数据。
- Postman / Apifox：导入 `docs/api-test/接口测试集合.postman_collection.json`，变量 `baseUrl` 默认 `http://localhost:8083/api`。
