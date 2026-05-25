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

### 启用 AI 大模型能力

设置环境变量以接入真实的AI大模型（支持 DeepSeek、OpenAI 等）：

```bash
# Windows PowerShell
$env:AI_API_KEY="your-api-key"
$env:AI_API_URL="https://api.deepseek.com/v1/chat/completions"
$env:AI_API_MODEL="deepseek-chat"

# Linux / macOS
export AI_API_KEY="your-api-key"
export AI_API_URL="https://api.deepseek.com/v1/chat/completions"
export AI_API_MODEL="deepseek-chat"
```

不设置 API Key 时，系统会使用内置的规则引擎提供基础解答。

## 技术架构

- **后端**: Java 8, 内置 HttpServer, 手写 JSON 解析器
- **前端**: Vue 3 (CDN), Chart.js
- **存储**: 本地 JSON 文件 (`data/app-state.json`)
- **AI**: 支持 OpenAI 兼容接口

## 隐私说明

所有学习数据仅保存在本地 `data/` 目录中，不上传任何云端服务。
