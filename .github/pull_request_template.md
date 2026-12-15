## 概述

<!-- 一句话说明这个 PR 做什么、为什么 -->

## 改动内容

<!-- 要点列表；接口出入参、表结构、配置项变动必须显式说明 -->

-

## 验证

- [ ] `./mvnw test` 通过
- [ ] `./mvnw -DskipTests package` 通过
- [ ] 涉及接口或请求/响应模型变更：`@Tag` / `@Operation` / `@Schema` 已补齐，`/v3/api-docs` 可导入
- [ ] 涉及表结构：Flyway 迁移脚本与对应代码在本 PR 内
- [ ] 涉及新增配置项：`application-local.yml.example` 与 README 已同步

## 关联

<!-- 关联 issue / spec 路径，无则删除本节 -->
