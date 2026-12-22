# 会议预约与会务平台

JavaWeb 课程设计小组项目（G01）。后端基于 Spring Boot，前端是仓库里的静态页面，所有请求统一走 `/api` 前缀。

## 技术栈

- Java 21，Spring Boot 3.3.13
- MyBatis-Plus 3.5.17，MySQL
- JWT（HS256）+ 拦截器做登录和角色校验
- springdoc / Knife4j 生成接口文档

## 目录结构

```
sql/                        建库脚本与演示数据
src/main/java/              后端源码（controller / service / mapper / entity / dto / vo / common）
src/main/resources/         配置文件、Mapper XML、静态页面
src/test/java/              单元测试
```

## 启动方式

1. 启动 MySQL（默认 3306），依次导入建库脚本和演示数据。`schema.sql` 会先删除并重建 `meeting_platform` 库：

   ```
   mysql -uroot -p --default-character-set=utf8mb4 < sql/schema.sql
   mysql -uroot -p --default-character-set=utf8mb4 < sql/seed.sql
   ```

2. 数据源默认连 `localhost:3306`，账号 `root`，密码 `123456`。本机不一致时改 `src/main/resources/application.yml`，或设置环境变量 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD` 覆盖。

3. 启动项目：

   ```
   mvn spring-boot:run
   ```

   也可以先执行 `mvn -DskipTests package`，再运行 `java -jar target/meeting-platform-1.0.0.jar`。

4. 前端页面：<http://localhost:8083/api/index.html>，接口文档：<http://localhost:8083/api/swagger-ui.html>。端口默认 8083，可用环境变量 `SERVER_PORT` 修改。

## 演示账号

- 总管理员：`admin` / `111111`
- 部门管理员：`AAA` 到 `LLL`，密码与账号相同
- 普通工作人员：`A001` 到 `L020`，每个部门 20 人，密码与账号相同

完整账号见 `sql/seed.sql` 中的注释。

## 分工与说明

- 成员分工、负责的类和提交次数见 [contribution-table.md](contribution-table.md)
- AI 工具使用情况见 [ai-usage-statement.md](ai-usage-statement.md)
- 最终版本以 Git tag `v1.0` 为准
