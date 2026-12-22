# 接口文档材料

| 文件 | 说明 |
| --- | --- |
| `接口文档.md` | 通用约定、17 个分组 110 个接口清单、关键接口说明、异常提示与调试方式 |
| `openapi.json` | 服务启动后从 `GET /api/v3/api-docs` 导出的 OpenAPI 3.0.1 文档，可用 Swagger Editor 或 Postman 导入 |

在线调试：启动服务后访问 `http://localhost:8083/api/doc.html`（Knife4j 4.4.0），先调用 `/auth/login` 获取 token，在全局参数里填 `Authorization: Bearer <token>`。
