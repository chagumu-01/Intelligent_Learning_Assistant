# 基于AI的智能学习助手

一个轻量级的AI学习平台，支持智能解题、文本摘要、错题管理、学习报告等功能。

## 功能特性

- **AI 智能解题** - 支持文字/拍照/语音输入，生成分步解析+知识点+易错提醒
- **文本智能摘要** - 极简/标准/详细三种版本，一键复制导出
- **错题本** - 自动收录错题，按学科/知识点分类，错误原因分析
- **学习报告** - 掌握度图表、薄弱点分析、知识点热力图
- **学习计划** - 按目标天数自动生成每日学习任务
- **AI 对话辅导** - 多轮追问，举一反三
- **三种主题** - 默认/护眼/夜间模式

## 快速开始

### 前置条件
- Java 8+
- Maven 3.6+

### 编译运行

```bash
# 编译
mvn -q -DskipTests package

# 运行
java -jar target/learning-assistant.jar
```

访问 http://localhost:8080

### 启用扣子 Coze AI（推荐）

在 [扣子开放平台](https://www.coze.cn) 创建 Bot 并获取 **PAT Token**，**切勿写入前端代码**，仅配置在服务端：

```bash
# Windows PowerShell
$env:COZE_PAT_TOKEN="pat_xxxxxxxx"
$env:COZE_BOT_ID="7644162563051896859"

# Linux / macOS
export COZE_PAT_TOKEN="pat_xxxxxxxx"
export COZE_BOT_ID="7644162563051896859"
```

- 前端仅通过 `/api/coze/config` 获取 `bot_id`
- 鉴权 Token 由 `/api/coze/token` 后端代理签发
- AI 解题 / 文本摘要 / 学习报告 支持 **流式打字机输出** 与 **多轮会话记忆**

### 启用通用 AI API（可选）

```bash
$env:AI_API_KEY="your-api-key"
$env:AI_API_URL="https://api.deepseek.com/v1/chat/completions"
$env:AI_API_MODEL="deepseek-chat"
```

未配置任何 AI 密钥时，系统使用内置规则引擎。

## 技术架构

- **后端**: Java 8, 内置 HttpServer, 手写 JSON 解析器
- **前端**: Vue 3 (CDN), Chart.js
- **存储**: 本地 JSON 文件 (`data/app-state.json`)
- **AI**: 支持 OpenAI 兼容接口

## 隐私说明

所有学习数据仅保存在本地 `data/` 目录中，不上传任何云端服务。
