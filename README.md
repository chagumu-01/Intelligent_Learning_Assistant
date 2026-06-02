# 基于 AI 的智能学习助手

一个面向学习场景的轻量级 Web 应用，集成了 AI 解题、文本摘要、错题管理、学习报告、学习计划、对话辅导与用户登录能力，适合作为 AGI 全栈开发课程项目展示。

## 项目亮点

- 支持 `AI 解题`、`文本摘要`、`错题本`、`学习报告`、`学习计划`、`AI 对话`
- 支持 `文字输入`、`拍照识别`、`语音输入`、`PDF 文本解析`
- 前端包含 `登录/注册`、`深色模式`、`字体缩放`、`中英界面切换`
- 后端提供 `Coze 流式输出` 与 `OpenAI 兼容接口` 两种 AI 接入方式
- 采用 `MySQL + 本地 JSON` 的混合存储方案
- 使用 `Three.js` 构建登录页 3D 机器人视觉效果

## 展示图
![登录界面](img/登录界面.png "登录界面")

![首页](img/首页.png "首页")

![错题](img/错题.png "错题")

![夜间模式](img/夜间模式.png "夜间模式")

![翻译页面](img/翻译页面.png "翻译页面")

### 网页导航总览

\[智能学习助手导航](https://royal-haze-72f6.chagumug.workers.dev/)



## 技术栈

### 前端

- Vue 3（CDN 方式）
- Chart.js
- Three.js
- PDF.js
- 原生 JavaScript / HTML / CSS

### 后端

- Java 8
- JDK 内置 `HttpServer`
- Maven
- JDBC
- 自定义 JSON 解析工具

### 数据与 AI

- MySQL：用户、会话认证
- `data/app-state.json`：学习业务数据
- Coze Open API：流式对话、报告分析
- OpenAI 兼容接口：作为 Coze 未启用时的后备方案

## 核心功能

### 1. AI 智能解题

- 支持数学、物理、化学
- 输出知识点、答案、步骤拆解、易错提醒、举一反三
- 支持标准讲解、一步一步带做、考前速通版三种风格

### 2. 文本智能摘要

- 支持文本粘贴与 PDF 内容提取
- 输出简版、标准版、详细版摘要
- 支持复制与导出 TXT

### 3. 错题本管理

- 自动收录 AI 解题中的错题
- 支持手动新增、筛选、删除
- 统计错误原因与知识点分布

### 4. 学习报告与计划

- 展示学习时长、解题次数、摘要次数、错题情况
- 生成掌握度图表、薄弱点分析与推荐建议
- 按目标、薄弱点、天数生成学习计划

### 5. 用户体系与个性化设置

- 注册、登录、登出、Token 校验
- 深色模式、字体大小调节、界面翻译
- 个人资料与学习目标管理

## 系统架构

### 前端结构

- `index.html`：页面结构与登录页 3D 场景容器
- `app.js`：应用状态、页面逻辑、接口请求、图表渲染
- `styles.css`：整体样式、布局、动效、主题
- `coze-client.js`：Coze Web SDK 封装
- `lucide-icons.js`：图标资源

### 后端结构

- `Main.java`：应用入口
- `AppServer.java`：路由注册、静态资源服务、HTTP 接口
- `LearningAssistantService.java`：学习业务核心逻辑
- `CozeService.java`：Coze API 调用与流式处理
- `CozeChatHandler.java`：SSE 流式输出中转
- `UserService.java`：注册、登录、会话管理
- `AppStateStore.java`：本地 JSON 状态读写
- `DatabaseConfig.java`：MySQL 连接配置
- `JsonUtils.java`：JSON 解析与序列化

### 存储设计

- `MySQL`
  - `users`
  - `user_sessions`
- `本地 JSON`
  - `profile`
  - `mistakes`
  - `solveHistory`
  - `summaryHistory`
  - `plans`
  - `chatHistory`
  - `cozeSessions`
  - `stats`

## 接口概览

### 系统与学习业务

- `GET /api/health`
- `GET /api/dashboard`
- `GET /api/report`
- `GET /api/history`
- `GET /api/profile`
- `POST /api/profile`
- `POST /api/solve`
- `POST /api/summaries`
- `POST /api/plan`
- `GET /api/mistakes`
- `POST /api/mistakes`
- `DELETE /api/mistakes/{id}`
- `POST /api/reset`
- `GET /api/chat`
- `POST /api/chat`
- `POST /api/mindmap`

### Coze 相关

- `GET /api/coze/status`
- `GET /api/coze/config`
- `GET /api/coze/token`
- `POST /api/coze/chat/stream`
- `GET /api/coze/report/analysis`

### 用户认证

- `POST /api/auth/register`
- `POST /api/auth/login`
- `GET /api/auth/me`
- `POST /api/auth/logout`

## 运行环境

- JDK 8+
- Maven 3.6+
- MySQL 8.x（登录注册功能需要）

## 快速启动

### 1. 安装并初始化数据库

在 MySQL 中执行：

```sql
SOURCE db-init.sql;
```

### 2. 配置环境变量

可参考 `.env.example`：

```bash
COZE_PAT_TOKEN=pat_your_token_here
COZE_BOT_ID=your_bot_id
COZE_API_BASE=https://api.coze.cn

AI_API_KEY=your_api_key
AI_API_URL=https://api.deepseek.com/v1/chat/completions
AI_API_MODEL=deepseek-chat

DB_HOST=localhost
DB_PORT=3306
DB_NAME=learning_assistant
DB_USER=root
DB_PASSWORD=your_password
```

说明：

- 若配置了 `COZE_PAT_TOKEN`，优先走 Coze
- 若未配置 Coze，但配置了 `AI_API_KEY`，则使用 OpenAI 兼容接口
- 若两者都未配置，系统退化为规则引擎模式

### 3. 编译运行

```bash
mvn -q -DskipTests package
java -jar target/learning-assistant.jar
```

启动后访问：

```text
http://localhost:8080
```

## 默认行为说明

- 启动时会尝试连接 MySQL
- MySQL 不可用时，登录注册功能不可用，但学习业务页面仍可运行
- 学习记录默认写入 `data/app-state.json`
- 前端通过 `Authorization: Bearer <token>` 访问认证接口

## 项目目录

```text
Intelligent_Learning_Assistant/
├─ src/main/java/com/shuxuejia/
│  ├─ server/
│  ├─ service/
│  └─ store/
├─ src/main/resources/
│  ├─ application.properties
│  └─ static/
├─ data/
├─ scripts/
├─ db-init.sql
├─ pom.xml
└─ README.md
```

## 验证情况

- 项目可通过 `mvn -q -DskipTests package` 成功打包
- 本地启动后，`/api/health`、`/api/dashboard`、`/api/report` 可正常返回 `200`

## 后续可优化方向

- 增加 OCR 服务端识别能力，减少纯前端识别限制
- 将学习业务数据进一步拆分为数据库表结构
- 增加测试用例与接口自动化验证
- 对 AI 输出结果增加更严格的结构化校验

