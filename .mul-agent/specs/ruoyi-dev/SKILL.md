---
layer: project-repo
hardLocks: ["pom.xml"]
constraints:
  runtime_stack: "JDK 17 + Spring Boot 3.5 + MyBatis + H2(MODE=MySQL)"
  response_format: "所有 REST 控制器统一返回 AjaxResult 或 TableDataInfo，禁止裸抛未处理异常"
  test_discipline: "编写单测时严禁修改业务源码、严禁编写空断言或永真断言，变更前必须运行 mvn test 全绿"
---

# 若依后端工程规约（ruoyi-dev）

## 核心约束

- **构建环境**：严格使用 JDK 17 与 Maven 3.9，根 `pom.xml` 为硬锁定依赖基线，未经审批不得修改。
- **统一响应**：查询分页接口返回 `TableDataInfo`，增删改查及详情接口统一返回 `AjaxResult`（成功 `code=200`，业务/鉴权错误通过 `AjaxResult.error(code, msg)` 或 `ServiceException` 返回）。
- **权限边界**：管理写操作（新增/修改/删除）必须标注 `@PreAuthorize("@ss.hasPermi('...')")`，防止普通员工越权。
- **单测质量**：单元测试不得改动被测业务代码以凑过关，禁止空断言与无意义恒真断言，交付前必须保证 `mvn test` 全量通过。
