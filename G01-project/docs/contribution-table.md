# 成员分工与提交统计

统计范围为仓库 `main` 分支的全部提交，截至 2026-12-22。甲、乙、丙为分工方案代号，分别对应刘豪、黄浩冉、谢俊荣。

## 总览

| 代号 | 姓名 | GitHub 账号 | 负责模块 | 提交次数 |
| --- | --- | --- | --- | --- |
| 甲 | 刘豪 | Topman-LH | 公共层、会议与审批核心、工程配置与测试 | 12 |
| 乙 | 黄浩冉 | jijingjiangshang | 参会人员与会务过程 | 7 |
| 丙 | 谢俊荣 | jrxie | 账号权限与基础数据 | 17 |

## 甲 刘豪（Topman-LH）

负责模块：公共层、会议与审批核心、工程配置与单元测试。

- 启动与公共层：`MeetingPlatformApplication`；`common` 下的 `Result`、`BusinessException`、`GlobalExceptionHandler`、`JwtUtil`、`LoginInterceptor`、`LoginUser`、`CurrentUserContext`、`DataScope`、`JacksonConfig`、`MybatisPlusConfig`、`PasswordConfig`、`OpenApiConfig`、`WebConfig`
- Controller：`MeetingController`、`MeetingApprovalController`、`DashboardController`、`HealthController`
- Service：`MeetingService`、`MeetingApprovalService`、`MeetingStatusLogService` 及对应实现类
- Mapper：`MeetingMapper`（含 `MeetingMapper.xml`）、`MeetingApprovalMapper`、`MeetingStatusLogMapper`、`StatMapper`、`ViewQueryMapper`
- 实体：`Meeting`、`MeetingApproval`、`MeetingStatusLog`
- DTO / VO：`MeetingDTO`、`MeetingDetailVO`、`ApprovalDetailVO`
- 配置与测试：`backend/pom.xml`、`application.yml`、`application-prod.yml`、`static` 下的页面与脚本、`database/schema.sql`、`database/seed.sql`、`DtoValidationTest`、`MeetingServiceTransactionTest`

提交 12 次：12-18 初始化项目骨架 1 次；12-20 按公共层、实体、Mapper、Service 接口、DTO/VO、Service 实现、Controller、配置、测试提交 9 次；12-22 补充根目录文档与整理 `G01-project` 目录结构各 1 次。

## 乙 黄浩冉（jijingjiangshang）

负责模块：参会人员与会务过程，包括参会邀请与确认、会议签到、站内消息、会议反馈、通知和会议纪要。

- Controller：`MeetingParticipantController`、`MeetingCheckinController`、`UserMessageController`、`MeetingFeedbackController`、`MeetingNoticeController`、`MeetingMinutesController`
- Service：`MeetingParticipantService`、`MeetingCheckinService`、`UserMessageService`、`MeetingFeedbackService`、`MeetingNoticeService`、`MeetingMinutesService` 及对应实现类
- Mapper：`MeetingParticipantMapper`、`MeetingCheckinMapper`、`UserMessageMapper`、`MeetingFeedbackMapper`、`MeetingNoticeMapper`、`MeetingMinutesMapper`
- 实体：`MeetingParticipant`、`MeetingCheckin`、`UserMessage`、`MeetingFeedback`、`MeetingNotice`、`MeetingMinutes`
- DTO / VO：`ParticipantDTO`、`BatchParticipantDTO`、`FeedbackDTO`、`ParticipantDetailVO`

提交 7 次：实体、Mapper、Service 接口、DTO/VO 各 1 次，Service 实现 2 次，Controller 1 次。

## 丙 谢俊荣（jrxie）

负责模块：账号权限与基础数据，包括登录注册、用户、部门、会议室、会议资源及领用、操作日志。

- Controller：`AuthController`、`UserController`、`DepartmentController`、`MeetingRoomController`、`MeetingResourceController`、`MeetingResourceUseController`、`OperationLogController`
- Service：`UserService`、`DepartmentService`、`MeetingRoomService`、`MeetingResourceService`、`MeetingResourceUseService`、`OperationLogService` 及对应实现类
- Mapper：`UserMapper`、`DepartmentMapper`、`MeetingRoomMapper`、`MeetingResourceMapper`、`MeetingResourceUseMapper`、`OperationLogMapper`
- 实体：`User`、`Department`、`MeetingRoom`、`MeetingResource`、`MeetingResourceUse`、`OperationLog`
- DTO / VO：`LoginDTO`、`RegisterDTO`、`UserDTO`、`LoginVO`、`RoomUsageVO`

提交 17 次：实体 6 次，Mapper 6 次，Service 接口 1 次，DTO/VO 1 次，Service 实现 2 次，Controller 1 次。
