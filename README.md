## 项目介绍
Hify 是一个**简版 AI Agent 开发平台**，供团队内部使用，本地私有化部署。
目标用户规模：20-50 人同时在线；开发模式：单人开发，长期自维护。
对标参考：Dify 的核心功能子集，去掉所有 SaaS 运营类和生态类功能。  

## 功能清单

- [x] 多模型管理
- [ ] Chatbot
- [ ] Agent
- [ ] 简版工作流
- [ ] 知识库（RAG）
- [ ] 工具链
- [ ] 控制台
- [ ] 基础权限

## 技术栈

| 层 | 选型 |
|---|---|
| 后端 | Java 21 + Spring Boot 3.x + MyBatis-Plus |
| 前端 | Vue 3 + TypeScript + Vite + Element Plus |
| 数据库 | MySQL 8.x（业务数据）+ PostgreSQL + pgvector（向量检索） |
| 缓存 | Redis 7.x |
| 容器化 | Docker + Docker Compose |
