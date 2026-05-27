from docx import Document
from docx.oxml import OxmlElement
from docx.text.paragraph import Paragraph


SRC = r"D:\AGI\Intelligent_Learning_Assistant\report-template.docx"
OUT = r"D:\AGI\Intelligent_Learning_Assistant\智能学习助手-AGI全栈开发大作业报告.docx"


doc = Document(SRC)


def remove_paragraph(paragraph):
    element = paragraph._element
    parent = element.getparent()
    parent.remove(element)
    paragraph._p = paragraph._element = None


def insert_paragraph_after(paragraph, text="", style=None):
    new_p = OxmlElement("w:p")
    paragraph._p.addnext(new_p)
    new_para = Paragraph(new_p, paragraph._parent)
    if style is not None:
        new_para.style = style
    new_para.add_run(text)
    return new_para


def norm(text):
    return " ".join((text or "").split())


def find_index(target, start=0, exact=True):
    target_norm = norm(target)
    for idx in range(start, len(doc.paragraphs)):
        current = norm(doc.paragraphs[idx].text)
        if exact and current == target_norm:
            return idx
        if not exact and target_norm in current:
            return idx
    raise ValueError(f"Paragraph not found: {target}")


def set_paragraph_text(target, new_text, start=0, exact=False):
    idx = find_index(target, start=start, exact=exact)
    paragraph = doc.paragraphs[idx]
    for run in paragraph.runs:
        run.text = ""
    if paragraph.runs:
        paragraph.runs[0].text = new_text
    else:
        paragraph.add_run(new_text)
    return idx


def replace_section(start_text, end_text, content_lines, search_from=0, exact=True, end_exact=True):
    start_idx = find_index(start_text, start=search_from, exact=exact)
    end_idx = find_index(end_text, start=start_idx + 1, exact=end_exact) if end_text else len(doc.paragraphs)
    body = doc.paragraphs[start_idx + 1:end_idx]
    style = body[0].style if body else doc.styles["Normal"]
    anchor = doc.paragraphs[start_idx]
    for paragraph in list(body):
        remove_paragraph(paragraph)
    current = anchor
    for line in content_lines:
        current = insert_paragraph_after(current, line, style)
    return start_idx


set_paragraph_text("项目组长 学号", "项目组长：待补充             学号：待补充")
set_paragraph_text("项目组员 学号", "项目组员：待补充             学号：待补充")
set_paragraph_text("学号", "项目组员：待补充             学号：待补充", start=10)
set_paragraph_text("实验项目名称", "实验项目名称        基于AI的智能学习助手")
set_paragraph_text("完成时间 年 月 日", "完成时间        2026 年 5 月 27 日")

base = find_index("1 项目计划", start=40)

replace_section(
    "1.2 项目简介",
    "1.2 项目背景",
    [
        "本项目名称为“基于AI的智能学习助手”，属于教育科技与智慧学习服务领域，是一个面向学生日常学习场景的轻量级 Web 应用。系统围绕“学、练、评、改、记”五个核心环节展开，重点解决学生在解题辅导、知识梳理、错题归档和学习复盘中的高频需求。",
        "项目主要功能包括：AI 智能解题、文本摘要、错题本管理、学习报告生成、学习计划生成、AI 对话辅导、知识点思维导图生成，以及登录注册、主题切换、字体缩放、界面翻译等个性化能力。前端提供多入口交互，支持文字输入、拍照上传、语音输入和 PDF 文本解析；后端则提供统一接口、AI 服务接入、认证管理和学习状态持久化。",
        "从项目定位看，它不是单一的“题库工具”或“笔记工具”，而是将智能问答、学习分析和个人学习空间整合到同一系统中，目标是帮助学生形成“提问—理解—记录—复盘—提升”的闭环学习流程。",
    ],
    search_from=base,
)

replace_section(
    "1.2 项目背景",
    "1.3 功能需求分析",
    [
        "随着教育数字化和人工智能应用持续推进，学习平台正在从单纯的资源展示工具向智能化、个性化、交互式学习助手演进。学生在真实学习中往往面临三个突出问题：第一，遇到题目时缺少可持续追问的辅导对象；第二，课堂与资料中的关键信息难以快速归纳；第三，错题与学习过程数据分散，复盘成本较高。",
        "本项目正是在这一背景下设计实现的。它尝试用统一的前后端系统，把 AI 解题、文本摘要、错题沉淀、学习报告和学习计划串联起来，既满足即时答疑需求，也强调长期学习数据积累，从而提高学习效率与自主复盘能力。",
        "政策与行业背景方面，教育部持续推进国家教育数字化战略行动，国家智慧教育平台建设也体现出数字教育资源整合与智能化服务的发展方向；同时，《新一代人工智能发展规划》明确提出推动人工智能与教育等领域深度融合，这为本类学习应用提供了清晰的政策环境和技术应用场景。",
        "参考链接：",
        "（1）教育部：《国家教育数字化战略行动2025年部署会召开》 https://www.moe.gov.cn/jyb_xwfb/gzdt_gzdt/moe_1485/202503/t20250328_1185222.html",
        "（2）教育部：《国家智慧教育平台正式上线》 https://www.moe.gov.cn/jyb_xwfb/s5147/202203/t20220329_611601.html",
        "（3）中国政府网：《国务院印发〈新一代人工智能发展规划〉》 https://www.gov.cn/xinwen/2017-07/20/content_5212064.htm",
    ],
    search_from=base,
)

replace_section(
    "1.3.1 痛点问题/核心业务",
    "1.3.2 产品结构图",
    [
        "本项目聚焦的核心痛点主要有三类。其一，学生在做题时常常只能获得“答案”，却得不到过程化讲解和可追问的辅导，因此难以真正掌握知识点。其二，课件、教材、PDF 资料内容较长，复习时提炼重点耗时较高，影响学习效率。其三，错题往往分散在纸面、聊天记录或多个软件中，无法形成稳定的数据积累与阶段性复盘。",
        "围绕上述问题，系统设计的核心业务逻辑是：用户进入系统后，通过首页快速进入 AI 解题、文本摘要、错题本或学习报告等功能；解题结果会自动产生知识点、步骤分析和易错提醒，并可选择加入错题本；摘要、计划和对话记录会被持续沉淀到本地学习档案中；系统再基于这些学习数据生成统计看板、掌握度评估和下一阶段学习建议。",
        "因此，项目的本质业务不是单点工具调用，而是“学习数据驱动的智能学习闭环”，既强调实时交互，也强调历史记录沉淀和个性化反馈。",
    ],
    search_from=base,
)

replace_section(
    "1.3.2 产品结构图",
    "1.3.3 主要业务流程描述",
    [
        "系统产品结构可概括为“用户层—学习能力层—数据层—AI 接入层”四层。",
        "（1）用户层：登录/注册、个人中心、主题切换、字体调节、界面翻译。",
        "（2）学习能力层：首页仪表盘、AI 解题、文本摘要、错题本、学习报告、学习计划、AI 对话、知识点思维导图。",
        "（3）数据层：用户信息、会话信息、个人档案、解题记录、摘要记录、错题记录、计划记录、聊天记录、统计数据。",
        "（4）AI 接入层：Coze 流式对话接口、OpenAI 兼容接口、规则引擎降级方案。",
        "如果用树状结构描述，本项目的核心产品结构如下：",
        "智能学习助手",
        "├─ 用户与认证",
        "├─ 学习首页与数据看板",
        "├─ AI 解题中心",
        "├─ 文本/PDF 摘要中心",
        "├─ 错题本与错因分析",
        "├─ 学习报告与掌握度评估",
        "├─ 学习计划生成",
        "└─ 个人中心与系统设置",
    ],
    search_from=base,
)

replace_section(
    "1.3.3 主要业务流程描述",
    "1.3.4 信息结构图",
    [
        "本项目的主要业务流程可以分为四条主线。",
        "（1）AI 解题流程：用户选择学科与讲解风格，输入题目文本或上传图片/语音内容，前端将请求发送至 `/api/solve` 或 Coze 流式接口，后端生成答案、步骤、知识点与易错提示，再将结果返回前端展示；若用户勾选“加入错题本”或判定答错，则系统自动写入错题记录。",
        "（2）文本摘要流程：用户粘贴文本或上传 PDF，前端完成 PDF 文本提取后调用 `/api/summaries`，后端返回简版、标准版、详细版摘要与关键要点，并保存到摘要历史中。",
        "（3）学习报告流程：系统根据本地状态中的解题、摘要、错题和统计信息调用 `/api/report`，生成概览指标、薄弱点、推荐建议、掌握度图和热力数据；当 Coze 可用时，还可以进一步生成 AI 版学习分析报告。",
        "（4）认证与会话流程：用户通过 `/api/auth/register` 或 `/api/auth/login` 完成认证，服务端在 MySQL 中创建用户与会话记录，前端将 Token 保存在本地，并在后续请求中通过 `Authorization` 头部附带。",
        "从整体上看，系统形成了“输入学习任务—AI 处理—结果展示—数据沉淀—统计反馈—再学习”的闭环流程。",
    ],
    search_from=base,
)

replace_section(
    "1.3.4 信息结构图",
    "2 前端设计与开发",
    [
        "本项目的信息结构由认证信息、学习档案信息、业务记录信息和统计分析信息四部分组成。",
        "（1）认证信息：包括 `users` 表中的用户基础资料，以及 `user_sessions` 表中的登录会话信息。",
        "（2）学习档案信息：包括姓名、年级、目标、考试日期、个人简介、深色模式、护眼模式等字段，统一保存在 `profile` 节点中。",
        "（3）业务记录信息：包括 `solveHistory`、`summaryHistory`、`mistakes`、`plans`、`chatHistory`、`cozeSessions` 等，分别对应解题、摘要、错题、计划、对话和流式会话状态。",
        "（4）统计分析信息：包括 `studyMinutes`、`solvedCount`、`summaryCount`、`mistakeCount`、`correctCount` 等指标，用于首页看板和学习报告。",
        "从信息流向上看，用户前端操作先触发后端接口，再由后端统一写入 MySQL 或本地 JSON，最后由仪表盘、错题本、报告等页面读取并二次组织展示。",
    ],
    search_from=base,
)

replace_section(
    "2.1 模块架构设计",
    "2.1.1 模块命名与结构",
    [
        "前端采用单页面应用式组织方式，核心界面由一个主入口页面承载，通过 `currentPage` 状态切换首页、解题、摘要、错题、报告和个人中心等功能区域。虽然项目未使用前端脚手架和路由框架，但从结构上已经形成了清晰的模块边界。",
        "整体模块可划分为：认证模块、导航模块、仪表盘模块、解题模块、摘要模块、错题模块、报告模块、个人中心模块，以及公共工具模块（接口请求、提示框、主题切换、字体缩放、翻译、图标与图表渲染等）。",
        "这种组织方式的优点是实现成本低、交互路径短、便于课程项目快速迭代；同时通过 Vue 3 的响应式状态管理，使页面切换与数据刷新保持一致。",
    ],
    search_from=base,
)

replace_section(
    "2.1.1 模块命名与结构",
    "2.1.2 页面命名与结构",
    [
        "前端模块命名直接围绕业务语义展开，具备较好的可读性。主要包括：`auth`（登录注册）、`home`（首页仪表盘）、`solve`（AI 解题）、`summary`（文本摘要）、`mistakes`（错题本）、`report`（学习报告）、`profile`（个人中心）。",
        "在实现层面，模块并未拆分成多个独立文件，而是统一组织在 `app.js` 中，通过 `ref`、`reactive`、`computed`、`watch` 和函数分组来形成逻辑分区。这样做符合课程项目“小而全”的特点，降低了文件跳转成本。",
        "公共结构方面，`api()` 负责统一 HTTP 请求，`showToast()` 负责反馈提示，`showConfirm()` 负责确认弹窗，`applyTheme()`、`applyFontSize()` 和 `applyTranslation()` 分别负责界面个性化控制。",
    ],
    search_from=base,
)

replace_section(
    "2.1.2 页面命名与结构",
    "2.2 核心构造块设计",
    [
        "页面命名与结构同样以用户任务为中心。首页负责展示统计卡片、快捷入口和最近活动；AI 解题页负责承载文字、图片、语音三种输入与解题结果；文本摘要页负责文本/PDF 解析与摘要输出；错题本页面负责筛选、统计、删除与手动新增；学习报告页负责图表分析和计划生成；个人中心负责档案与显示设置。",
        "这种页面结构保证了用户从首页进入任一功能后，都能在同一应用上下文中完成数据查看、保存和回流，不需要多页面跳转，也降低了学习记录分散的问题。",
    ],
    search_from=base,
)

set_paragraph_text("2.2.1 页面：XXX页面", "2.2.1 页面：核心页面设计")
set_paragraph_text("2.2.2 组件：XXX组件", "2.2.2 组件：公共组件设计")
set_paragraph_text("2.2.3 服务：XXX服务", "2.2.3 服务：数据与接口服务")
set_paragraph_text("2.2.4 管道：XXX管道", "2.2.4 管道：数据转换与辅助逻辑")

replace_section(
    "2.2.1",
    "2.2.2",
    [
        "本项目的页面设计以首页、AI 解题页、学习报告页为代表。",
        "1）HTML 页面模板 DOM 结构：整体采用“侧边栏 + 主内容区”的布局。登录前是“表单卡片 + 3D 展示区”；登录后左侧为品牌、导航、提示和用户信息，右侧按当前页面渲染统计卡片、表单区、结果区、图表区等模块。首页包含统计卡片、快捷提问、快捷入口、最近活动和专注建议；AI 解题页包含输入方式切换、题目输入区、选项区、结果展示区和追问区；学习报告页包含概览指标、掌握度图表、热力区域、AI 报告文本和学习计划表单。",
        "2）CSS 样式与特殊效果：项目采用卡片式布局、蓝白主色调和统一圆角风格，通过 `styles.css` 管理全局配色、间距和组件表现。较有代表性的特殊效果包括登录页 Three.js 机器人场景、流式文本打字机效果、统计卡片动画、弹窗反馈、深色模式切换以及字体缩放。",
        "3）JS 函数逻辑：页面核心逻辑集中在 `navigate()`、`loadDashboard()`、`handleSolve()`、`handleSummary()`、`loadMistakes()`、`loadReport()`、`handleGeneratePlan()`、`saveProfile()` 等函数中。它们分别承担页面切换、数据拉取、业务提交和状态刷新职责，并通过 Vue 响应式机制驱动 DOM 更新。",
    ],
    search_from=base,
    exact=False,
    end_exact=False,
)

replace_section(
    "2.2.2",
    "2.2.3",
    [
        "项目虽然没有将组件拆分为多个 `.vue` 文件，但在页面结构和样式层面已经形成了可复用的组件化思想。",
        "代表性公共组件包括：侧边栏导航组件、统计卡片组件、确认弹窗组件、提示消息组件、图表面板组件、聊天消息列表组件、文件上传占位组件、知识标签组件和 3D 登录展示组件。",
        "这些组件的共同特点是：结构清晰、视觉风格统一、能够在多个业务场景中复用。例如统计卡片既用于首页，也为报告页的数据概览提供了表达方式；确认弹窗则被退出登录、删除错题和清空记录等高风险操作复用。",
    ],
    search_from=base,
    exact=False,
    end_exact=False,
)

replace_section(
    "2.2.3",
    "2.2.4",
    [
        "前端服务层主要体现在“接口封装 + 外部能力封装”两个方面。",
        "第一类是统一接口服务，典型实现是 `api()` 方法，它负责拼装请求头、自动注入登录 Token、处理 401 状态、解析 JSON 结果并统一反馈错误信息。这样做避免了每个页面重复书写请求逻辑。",
        "第二类是外部能力服务，包括 `runCozeStream()` 和 `initCozeSdk()` 对 Coze Web Chat SDK 的封装、PDF.js 对本地 PDF 文本提取的封装、Web Speech API 的语音识别封装，以及主题/翻译/字体缩放等界面服务函数。",
        "这些服务共同保证了前端既能访问自建后端接口，也能稳定接入外部智能能力。",
    ],
    search_from=base,
    exact=False,
    end_exact=False,
)

replace_section(
    "2.2.4",
    "3 微服务设计与开发",
    [
        "本项目未采用 Angular 等框架中的独立“管道”机制，但实现了等价的数据转换与辅助逻辑层。",
        "例如，`greeting` 计算属性负责根据时间段生成问候语，`filteredMistakes` 负责按学科和关键词对错题进行过滤，`fontSizeLabel` 负责把字体等级转换成可视化标签，`getHeatColor()` 负责把错题频次转换成热力颜色，`getStatIcon()` 与 `getActionIcon()` 负责不同业务内容到图标的映射。",
        "这些辅助逻辑提高了页面表达的清晰度，也体现出“表现层只负责展示，转换层负责数据解释”的前端设计思路。",
    ],
    search_from=base,
    exact=False,
)

replace_section(
    "3.1 UML类图的设计",
    "3.2 关系数据库模式设计",
    [
        "严格来说，本项目没有采用 Spring Cloud 式微服务拆分，而是基于 Java 内置 `HttpServer` 实现了一个轻量级单体服务端。因此，本节从 UML 类图思路出发，对服务端核心类与它们之间的关系进行说明。",
        "核心类关系可以概括为：`Main` 负责启动应用；`AppServer` 负责注册 HTTP 路由、处理静态资源和接口分发；`LearningAssistantService` 负责解题、摘要、错题、报告、计划、对话等核心业务；`CozeChatHandler` 负责流式输出中转和会话衔接；`CozeService` 负责对接 Coze Open API；`UserService` 负责注册、登录、Token 校验和退出；`AppStateStore` 负责本地 JSON 状态读写；`DatabaseConfig` 负责 MySQL 连接；`JsonUtils` 负责 JSON 解析与序列化。",
        "若转化为 UML 关系，可理解为：`AppServer` 聚合 `LearningAssistantService`、`CozeChatHandler` 与 `AppStateStore`；`LearningAssistantService` 依赖 `CozeService` 与 `AppStateStore`；`UserService` 依赖 `DatabaseConfig`；各接口最终通过 `AppServer` 统一暴露。",
        "这种类设计方式有两个特点：一是依赖层次清晰，二是业务入口集中，适合课程项目快速开发和功能联调。",
    ],
    search_from=base,
)

replace_section(
    "3.2 关系数据库模式设计",
    "3.3 范式数据的看板导入",
    [
        "本项目采用“认证数据入库，学习数据本地化”的混合存储模式。关系数据库主要承担用户登录注册与会话管理职责。",
        "表 1：`users`。字段包括 `id`、`username`、`password_hash`、`email`、`created_at`、`updated_at`。其中 `username` 用于唯一标识用户，`password_hash` 使用 PBKDF2 哈希存储密码，`email` 作为可选联系方式。",
        "表 2：`user_sessions`。字段包括 `id`、`user_id`、`token`、`created_at`、`expires_at`。该表用于维持登录态，支持基于 Bearer Token 的会话校验。",
        "除 MySQL 外，项目还使用 `data/app-state.json` 保存学习业务状态，其中包括 `profile`、`mistakes`、`solveHistory`、`summaryHistory`、`plans`、`chatHistory`、`cozeSessions` 与 `stats` 等节点。这样既能降低部署复杂度，也能让学习行为数据便于课程项目本地演示。",
        "SQL 设计方面，`db-init.sql` 中提供了数据库创建、两张核心表的 `CREATE TABLE` 语句，以及会话表索引创建语句。项目运行时，`UserService.initTables()` 也会在启动后自动补齐用户相关表结构。",
        "从数据库范式角度看，用户表和会话表已将用户基本属性与会话信息分离，避免了重复字段冗余，满足认证业务场景下的基本规范化要求。",
    ],
    search_from=base,
)

replace_section(
    "3.3 范式数据的看板导入",
    "4 难点功能设计",
    [
        "当前项目并未接入 ParseDashboard 一类的外部数据库看板工具，而是采用“SQL 初始化 + 本地 JSON 模拟数据”的方式完成开发与演示。",
        "其中，`db-init.sql` 负责导入用户认证相关的范式数据结构；`data/app-state.json` 则保存了学习档案、解题记录、摘要记录和计划记录等演示数据。根据当前项目文件，系统已经具备实际可读取的统计样本，例如学习时长、解题次数、摘要次数和计划数据等。",
        "如果后续需要满足更严格的课程展示要求，可进一步将 MySQL 中的表结构导入数据库管理可视化工具，并补充表结构截图、模拟数据截图和查询结果截图作为佐证材料。",
    ],
    search_from=base,
)

replace_section(
    "4 难点功能设计",
    "5 项目代码分析",
    [
        "本项目的难点功能主要体现在以下四个方面。",
        "第一，AI 流式交互设计。项目不仅要实现普通接口返回，还要支持 Coze 流式输出、会话保持和前端逐字展示，因此需要同时处理服务端 Token 代理、SSE 事件解析、流式文本回填和异常兜底逻辑。",
        "第二，多模态输入整合。系统在同一个解题入口中整合了文本、图片和语音三种输入方式；在摘要模块中又补充了 PDF 文本解析，这意味着前端需要同时协调浏览器文件 API、摄像头、语音识别和 PDF.js。",
        "第三，学习业务闭环与数据联动。解题、错题、报告、计划并不是孤立功能，项目需要将用户操作持续沉淀到本地状态中，再由报告模块进行统计与推荐，因此状态结构设计和读写一致性较为关键。",
        "第四，界面表现与交互体验。登录页 Three.js 机器人场景、深色模式、字体缩放、打字机式流式结果和图表联动都提高了项目展示效果，但也增加了前端实现复杂度。",
        "综合来看，本项目的技术难点不在单一算法，而在于“多种交互方式 + 多类数据 + AI 接入 + 可视化反馈”的系统协同设计。",
    ],
    search_from=base,
)

replace_section(
    "5.1 项目开发周期分析",
    "5.2 项目成员贡献分析",
    [
        "根据当前 Git 仓库记录，项目的主要开发提交集中在 2026-05-25 至 2026-05-26，文档整理与交付完成时间为 2026-05-27，整体呈现出“快速搭建—功能补齐—交互优化—联调修复”的开发节奏。",
        "从提交主题看，开发周期大致可分为四个阶段：第一阶段完成项目初始化与页面骨架搭建；第二阶段完成登录注册与数据库能力；第三阶段补充主题切换、弹窗、图标与 3D 机器人等交互表现；第四阶段接入 Coze AI 并进行 Bug 修复和最终调整。",
        "这种周期安排符合课程项目先搭主链路、后做体验增强的典型开发路径，也说明项目已经完成从功能原型到可演示成品的过渡。",
    ],
    search_from=base,
)

replace_section(
    "5.2 项目成员贡献分析",
    "5.3 项目代码总量分析",
    [
        "从当前仓库的 Git 贡献记录看，主要开发作者为 `chagumu`，累计 11 次提交，覆盖初始化、页面结构、登录注册、数据库构建、主题切换、弹窗优化、机器人效果、图标调整、Coze AI 接入和最终修复等内容。",
        "如果项目组在实际协作中存在多人共同开发、但代码统一由同一账号提交的情况，建议在最终答辩材料中补充每位成员的功能负责范围、页面截图或个人分支/练习项目记录，以便更准确体现分工。",
        "就当前代码仓库本身而言，项目呈现的是“单账号主导开发”的贡献特征。",
    ],
    search_from=base,
)

replace_section(
    "5.3 项目代码总量分析",
    "6 项目成品展示",
    [
        "按当前项目源码统计，在排除 `node_modules`、`target`、`out` 等依赖与构建目录后，项目核心源码总量约为 8599 行。",
        "其中，Java 代码约 3040 行，主要负责 HTTP 服务、业务逻辑、认证、AI 接入和本地存储；HTML 约 2057 行，CSS 约 1909 行，JavaScript 约 1355 行，主要负责前端页面结构、样式交互、图表与多模态能力；此外还包含 SQL、Markdown 和配置文件等配套内容。",
        "从单文件看，`LearningAssistantService.java`、`index.html`、`app.js` 和 `styles.css` 是项目体量最大的几个核心文件，说明本项目的工作量主要集中在业务逻辑实现与前端交互组织两个层面。",
    ],
    search_from=base,
)

replace_section(
    "6 项目成品展示",
    None,
    [
        "项目成品已经具备完整的课程展示形态，主要页面包括：登录注册页、首页学习仪表盘、AI 解题页、文本摘要页、错题本页、学习报告页和个人中心页。",
        "（1）登录注册页：展示 3D 机器人场景与账号认证表单，突出项目的视觉识别度。",
        "（2）首页仪表盘：集中展示学习时长、解题次数、摘要次数、错题数量、快捷提问入口和最近活动。",
        "（3）AI 解题页：支持文本、图片、语音三种输入方式，并输出分步讲解、知识点、易错提示和举一反三内容。",
        "（4）文本摘要页：支持文本/PDF 内容处理，生成多层级摘要并支持复制导出。",
        "（5）错题本页：支持错题筛选、统计图展示、手动添加和删除。",
        "（6）学习报告页：展示掌握度、热力分布、AI 分析报告和学习计划生成。",
        "（7）个人中心：支持资料维护、深色模式、字体缩放、界面翻译和清空记录。",
        "项目运行入口为 `http://localhost:8080`。仓库同目录下还提供了演示视频文件《智能学习助手.mp4》，可作为 30 秒以上项目展示视频材料。若后续提交纸质版或终稿版报告，建议从运行页面或视频中截取各功能页面截图补充到本节下方。",
    ],
    search_from=base,
)

doc.save(OUT)
print(OUT)
