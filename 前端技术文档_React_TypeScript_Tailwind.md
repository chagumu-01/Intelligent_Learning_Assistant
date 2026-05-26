# 智能学习助手 —— 前端技术文档

> **技术栈**：React 18 + TypeScript + Tailwind CSS  
> **基础架构**：Vite + React Router v6 + Zustand + React Query  
> **文档版本**：v1.0 | **日期**：2026-05-26

---

## 目录

1. [页面清单与路由设计](#1-页面清单与路由设计)
2. [组件树结构](#2-组件树结构)
3. [状态管理方案](#3-状态管理方案)
4. [API 接口调用清单](#4-api-接口调用清单)
5. [UI 组件库选择建议](#5-ui-组件库选择建议)
6. [响应式设计要求](#6-响应式设计要求)

---

## 1. 页面清单与路由设计

### 1.1 路由表

| 路径 | 页面名称 | 对应功能 | 是否需要登录 | 说明 |
|------|----------|----------|-------------|------|
| `/auth/login` | 登录页 | 用户登录 | 否 | 含用户名/密码表单，切换注册入口 |
| `/auth/register` | 注册页 | 用户注册 | 否 | 用户名/邮箱/密码/确认密码表单 |
| `/` | 学习仪表盘（首页） | 今日统计/快速提问/快捷入口/最近活动 | 是 | 应用入口首页 |
| `/solve` | AI 智能解题 | 文字/拍照/语音输入，AI解题结果展示 | 是 | 核心功能页 |
| `/summary` | 文本智能摘要 | 文本粘贴/PDF上传，多版本摘要 | 是 | 文本处理页 |
| `/mistakes` | 错题本 | 错题列表/筛选/手动录入/错题分析图表 | 是 | 数据管理页 |
| `/report` | 学习报告 | 掌握度图表/薄弱点/热力图/学习计划 | 是 | 数据分析页 |
| `/profile` | 个人中心 | 个人资料/显示设置/AI设置/关于/危险操作 | 是 | 设置页 |

### 1.2 路由架构设计

```tsx
// App.tsx - 路由配置
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { AuthGuard } from '@/components/AuthGuard';
import { AppLayout } from '@/layouts/AppLayout';
import { AuthLayout } from '@/layouts/AuthLayout';

export const AppRouter: React.FC = () => (
  <BrowserRouter>
    <Routes>
      {/* 未登录路由 */}
      <Route element={<AuthLayout />}>
        <Route path="/auth/login" element={<LoginPage />} />
        <Route path="/auth/register" element={<RegisterPage />} />
      </Route>

      {/* 需要登录的路由 */}
      <Route element={<AuthGuard><AppLayout /></AuthGuard>}>
        <Route path="/" element={<HomePage />} />
        <Route path="/solve" element={<SolvePage />} />
        <Route path="/summary" element={<SummaryPage />} />
        <Route path="/mistakes" element={<MistakesPage />} />
        <Route path="/report" element={<ReportPage />} />
        <Route path="/profile" element={<ProfilePage />} />
      </Route>

      {/* 默认重定向 */}
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  </BrowserRouter>
);
```

### 1.3 页面级懒加载

```tsx
// pages/index.ts
import { lazy } from 'react';

export const LoginPage = lazy(() => import('@/pages/auth/LoginPage'));
export const RegisterPage = lazy(() => import('@/pages/auth/RegisterPage'));
export const HomePage = lazy(() => import('@/pages/home/HomePage'));
export const SolvePage = lazy(() => import('@/pages/solve/SolvePage'));
export const SummaryPage = lazy(() => import('@/pages/summary/SummaryPage'));
export const MistakesPage = lazy(() => import('@/pages/mistakes/MistakesPage'));
export const ReportPage = lazy(() => import('@/pages/report/ReportPage'));
export const ProfilePage = lazy(() => import('@/pages/profile/ProfilePage'));
```

### 1.4 侧边栏导航结构

```
📋 导航项:
├── 🏠 首页         → /
├── 🧠 AI 解题      → /solve
├── 📄 文本摘要     → /summary
├── 📖 错题本       → /mistakes
├── 📊 学习报告     → /report
└── ⚙️ 个人中心     → /profile
```

---

## 2. 组件树结构

### 2.1 总体组件层级

```
<App>
├── <BrowserRouter>
│   ├── <AuthLayout>                          // 登录/注册布局
│   │   ├── <AuthCard>                        // 表单卡片容器
│   │   │   ├── <Logo />                      // 品牌标识
│   │   │   ├── <LoginForm />                 // 登录表单
│   │   │   │   ├── <FormInput label="用户名" />
│   │   │   │   ├── <FormInput label="密码" type="password" />
│   │   │   │   ├── <ErrorMessage />
│   │   │   │   └── <LoadingButton />
│   │   │   └── <RegisterForm />              // 注册表单
│   │   │       ├── <FormInput label="用户名" />
│   │   │       ├── <FormInput label="邮箱" type="email" />
│   │   │       ├── <FormInput label="密码" type="password" />
│   │   │       ├── <FormInput label="确认密码" type="password" />
│   │   │       ├── <ErrorMessage />
│   │   │       └── <LoadingButton />
│   │   └── <Auth3DViewer />                  // 3D 智慧空间展示
│   │
│   └── <AppLayout>                           // 主应用布局
│       ├── <Sidebar>                         // 侧边栏
│       │   ├── <SidebarBrand />              // 品牌标题 + 折叠按钮
│       │   ├── <SidebarNav>                  // 导航菜单
│       │   │   └── <NavItem /> × 6           // 单个导航项
│       │   └── <SidebarFooter>               // 底部区域
│       │       ├── <DailyTip />               // 每日学习建议
│       │       ├── <UserAvatar />             // 用户头像
│       │       └── <LogoutButton />           // 退出登录
│       │
│       ├── <MainContent>                     // 主内容区
│       │   ├── <TopBar>                      // 顶部栏（可选，移动端面包屑）
│       │   └── <Outlet />                    // 路由内容区
│       │
│       ├── <ToastContainer />                // 全局 Toast 通知
│       └── <ConfirmDialog />                 // 全局确认弹窗
```

### 2.2 核心页面组件明细

#### 首页 (HomePage)

```
<HomePage>
├── <PageHeader title="学习仪表盘" subtitle={greeting} />
├── <StatsGrid>                               // 统计卡片区
│   └── <StatCard /> × 4                      // 今日时长/解题/摘要/错题
├── <QuickAskCard>                            // 快速提问卡片
│   ├── <SubjectSelect />                     // 学科选择器
│   ├── <TextArea placeholder="输入题目..." />
│   └── <Button />                             // AI 解题按钮
├── <ShortcutsCard>                           // 快捷入口卡片
│   └── <ShortcutButton /> × 4               // AI解题/文本摘要/错题本/学习报告
├── <RecentActivityCard>                      // 最近活动卡片
│   └── <ActivityItem /> × N                  // 活动记录列表
└── <FocusTipsCard>                           // 专注建议卡片
    └── <TipItem /> × N                       // 建议列表
```

#### AI 解题页 (SolvePage)

```
<SolvePage>
├── <PageHeader title="AI智能解题" />
├── <SolveInputArea>                          // 输入区域
│   ├── <InputTabs>                           // 输入方式标签
│   │   └── <TabButton /> × 3                // 文字/拍照/语音
│   │
│   ├── <TextInputPanel>                      // 文字输入面板
│   │   ├── <SubjectSelect />                 // 学科
│   │   ├── <StyleSelect />                   // 讲解风格
│   │   ├── <TextArea placeholder="题目内容" />
│   │   ├── <Checkbox label="我答对了" />
│   │   ├── <Checkbox label="加入错题本" />
│   │   └── <LoadingButton>开始解题</LoadingButton>
│   │
│   ├── <CameraInputPanel>                    // 拍照输入面板
│   │   ├── <ImagePreview />                  // 预览/重拍
│   │   ├── <CameraCapture>                   // 摄像头/文件选择
│   │   ├── <SubjectSelect />
│   │   └── <LoadingButton>识别并解题</LoadingButton>
│   │
│   └── <VoiceInputPanel>                     // 语音输入面板
│       ├── <VoiceStatus />                   // 聆听状态指示
│       ├── <VoiceText />                     // 识别结果文本
│       ├── <VoiceControlButton />            // 开始/停止录音
│       └── <SubjectSelect />
│
└── <SolveResult>                             // 解题结果
    ├── <ResultHeader>
    │   ├── <ResultTitle />
    │   ├── <CopyButton />
    │   └── <CloseButton />
    ├── <KnowledgeTag />                      // 知识点标签
    ├── <ResultSection title="答案">
    │   └── <MarkdownContent />               // 答案内容（支持 Markdown）
    ├── <ResultSection title="分步解析">
    │   └── <StepList />                      // 有序列表
    ├── <ResultSection title="易错提醒">
    │   └── <TagList type="warning" />
    ├── <ResultSection title="举一反三">
    │   └── <SimilarQuestionList />
    ├── <EncouragementMessage />               // 鼓励语
    └── <FollowUpChat>                         // 追问对话
        ├── <ChatMessages>                     // 消息列表
        │   └── <ChatBubble /> × N             // 用户/AI消息气泡
        └── <ChatInput />                      // 追问输入框
```

#### 文本摘要页 (SummaryPage)

```
<SummaryPage>
├── <PageHeader title="文本智能摘要" />
├── <SummaryInputArea>
│   ├── <SourceTypeSelect />                  // 粘贴文本/PDF上传
│   ├── <LevelSelect />                       // 极简/标准/详细
│   ├── <TextArea placeholder="粘贴文本..." rows={8} />
│   └── <LoadingButton>生成摘要</LoadingButton>
│
└── <SummaryResult>
    ├── <ResultHeader>
    │   ├── <ResultTitle />
    │   ├── <CopyTabs />                      // 复制极简/标准/详细版
    │   ├── <ExportButton />                  // 导出TXT
    │   └── <CloseButton />
    ├── <VersionTabs>                         // 版本切换标签
    └── <ResultSection title="关键要点">
        └── <TagList />
```

#### 错题本页 (MistakesPage)

```
<MistakesPage>
├── <PageHeader title="错题本" />
├── <MistakesToolbar>
│   ├── <SubjectFilter />                     // 学科筛选
│   ├── <KeywordSearch />                     // 知识点搜索
│   └── <AddMistakeToggle />                  // 展开/收起表单
│
├── <AddMistakeForm>                          // 手动录入表单（可折叠）
│   ├── <SubjectSelect />
│   ├── <KnowledgePointInput />
│   ├── <ReasonSelect />                      // 错误原因
│   ├── <TextArea placeholder="题目内容" />
│   ├── <TextArea placeholder="正确解析" />
│   └── <Button>保存错题</Button>
│
├── <MistakeList>                             // 错题列表
│   └── <MistakeCard /> × N
│       ├── <MistakeHeader>
│       │   ├── <Tag>学科</Tag>
│       │   ├── <Tag>知识点</Tag>
│       │   └── <Tag>错误原因</Tag>
│       ├── <MistakeBody>                     // 题目+解析
│       └── <MistakeFooter>
│           ├── <Timestamp />
│           └── <DeleteButton />
│
├── <EmptyState />                            // 空状态提示
│
└── <MistakeAnalysis>                         // 错题分析图表
    ├── <ChartCard title="错误原因分布">
    │   └── <DoughnutChart />                 // Chart.js 饼图
    └── <ChartCard title="知识点错误统计">
        └── <BarChart />                      // Chart.js 柱状图
```

#### 学习报告页 (ReportPage)

```
<ReportPage>
├── <PageHeader title="学习报告" />
├── <OverviewGrid>                            // 概览数据卡片
│   └── <OverviewCard /> × 4                  // 时长/答题/正确率/错题
│
├── <ReportGrid>                              // Row 1
│   ├── <ChartCard title="学科掌握度">
│   │   └── <HorizontalBarChart />            // 水平柱状图（按掌握度着色）
│   └── <WeaknessCard title="薄弱点TOP">
│       └── <WeaknessItem /> × 5              // 进度条样式
│
├── <ReportGrid>                              // Row 2
│   ├── <ChartCard title="知识点热力图">
│   │   └── <HeatmapGrid />                   // 热力图矩阵
│   └── <RecommendCard title="学习建议">
│       └── <RecommendItem /> × N             // 建议卡片
│
└── <PlanSection>                             // 学习计划生成
    ├── <PlanForm>
    │   ├── <FormInput label="学习目标" />
    │   ├── <FormInput label="薄弱知识点" />
    │   ├── <FormInput label="计划天数" type="number" />
    │   └── <LoadingButton>生成学习计划</LoadingButton>
    └── <PlanResult>                          // 计划结果
        └── <PlanTimeline>
            └── <PlanDay /> × N               // 每日任务卡片
```

#### 个人中心页 (ProfilePage)

```
<ProfilePage>
├── <PageHeader title="个人中心" />
├── <ProfileGrid>
│   ├── <ProfileCard title="个人资料">
│   │   ├── <FormInput label="昵称" />
│   │   ├── <FormInput label="年级" />
│   │   ├── <FormInput label="学习目标" />
│   │   ├── <FormInput label="目标考试日期" type="date" />
│   │   ├── <TextArea label="个人简介" />
│   │   └── <Button>保存资料</Button>
│   │
│   ├── <ProfileCard title="显示设置">
│   │   └── <ToggleSetting label="夜间模式" />
│   │
│   ├── <ProfileCard title="AI设置">
│   │   └── <AIStatusIndicator />
│   │
│   ├── <ProfileCard title="危险操作" variant="danger">
│   │   └── <DangerButton>清空所有记录</DangerButton>
│   │
│   └── <ProfileCard title="关于本项目">
│       └── <AboutContent />
```

### 2.3 通用/公共组件

```
src/components/
├── ui/                          // 基础 UI 组件
│   ├── Button.tsx               // 按钮 (primary/ghost/danger/large/small)
│   ├── LoadingButton.tsx        // 带加载状态的按钮
│   ├── FormInput.tsx            // 表单输入框
│   ├── TextArea.tsx             // 多行文本输入
│   ├── Select.tsx               // 下拉选择器
│   ├── Checkbox.tsx             // 复选框
│   ├── Toggle.tsx               // 开关按钮
│   ├── Tag.tsx                  // 标签
│   ├── Badge.tsx                // 徽章
│   └── Skeleton.tsx             // 加载骨架屏
│
├── layout/                      // 布局组件
│   ├── Sidebar.tsx              // 侧边栏
│   ├── SidebarBrand.tsx         // 品牌标识
│   ├── SidebarNav.tsx           // 导航菜单
│   ├── SidebarFooter.tsx        // 侧边栏底部
│   ├── PageHeader.tsx           // 页面标题 + 副标题
│   ├── Card.tsx                 // 通用卡片容器
│   ├── StatsGrid.tsx            // 统计卡片网格
│   └── StatCard.tsx             // 单个统计卡片
│
├── feedback/                    // 反馈组件
│   ├── Toast.tsx                // Toast 通知
│   ├── ToastContainer.tsx       // Toast 容器
│   ├── ConfirmDialog.tsx        // 确认弹窗
│   ├── EmptyState.tsx           // 空状态提示
│   ├── ErrorMessage.tsx         // 错误提示
│   └── LoadingSpinner.tsx       // 加载动画
│
├── solve/                       // AI 解题专用组件
│   ├── InputTabs.tsx            // 输入方式切换
│   ├── TextInputPanel.tsx       // 文字输入
│   ├── CameraInputPanel.tsx     // 拍照输入
│   ├── VoiceInputPanel.tsx      // 语音输入
│   ├── SolveResult.tsx          // 解题结果容器
│   ├── FollowUpChat.tsx         // 追问对话
│   └── ChatBubble.tsx           // 对话气泡
│
├── chart/                       // 图表组件
│   ├── DoughnutChart.tsx        // 环形图
│   ├── BarChart.tsx             // 柱状图
│   ├── HorizontalBarChart.tsx   // 水平柱状图
│   └── HeatmapGrid.tsx          // 热力图
│
└── guards/
    └── AuthGuard.tsx            // 路由鉴权守卫
```

---

## 3. 状态管理方案

### 3.1 状态架构

采用 **Zustand + React Query (TanStack Query)** 的组合方案：

- **Zustand**：管理客户端全局状态（用户认证、UI状态、表单草稿）
- **React Query**：管理服务端状态（API数据缓存、轮询、乐观更新、缓存失效）

```
┌─────────────────────────────────────────────────────┐
│                    Zustand Stores                     │
│  ┌──────────┐ ┌──────────┐ ┌───────────────────┐   │
│  │ useAuth  │ │  useUI   │ │  useSolveDraft    │   │
│  │  Store   │ │  Store   │ │     Store         │   │
│  └──────────┘ └──────────┘ └───────────────────┘   │
├─────────────────────────────────────────────────────┤
│                  React Query (服务端状态)              │
│  useDashboardQuery  useSolveMutation  useSummaryQuery│
│  useMistakesQuery   useReportQuery    useProfileQuery│
└─────────────────────────────────────────────────────┘
```

### 3.2 Zustand Store 设计

#### useAuthStore —— 认证状态

```typescript
// stores/authStore.ts
import { create } from 'zustand';
import { persist } from 'zustand/middleware';

interface User {
  id: number;
  username: string;
  email: string;
}

interface AuthState {
  token: string | null;
  user: User | null;
  isLoggedIn: boolean;
  isChecking: boolean;

  // Actions
  login: (username: string, password: string) => Promise<void>;
  register: (username: string, password: string, email: string) => Promise<void>;
  logout: () => Promise<void>;
  checkAuth: () => Promise<void>;
}

export const useAuthStore = create<AuthState>()(
  persist(
    (set, get) => ({
      token: null,
      user: null,
      isLoggedIn: false,
      isChecking: true,

      login: async (username, password) => {
        const res = await fetch('/api/auth/login', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ username, password }),
        });
        const data = await res.json();
        if (data.success) {
          set({ token: data.token, user: data.user, isLoggedIn: true });
        } else {
          throw new Error(data.message || '登录失败');
        }
      },

      register: async (username, password, email) => {
        const res = await fetch('/api/auth/register', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ username, password, email }),
        });
        const data = await res.json();
        if (data.success) {
          set({ token: data.token, user: data.user, isLoggedIn: true });
        } else {
          throw new Error(data.message || '注册失败');
        }
      },

      logout: async () => {
        const token = get().token;
        if (token) {
          await fetch('/api/auth/logout', {
            method: 'POST',
            headers: { 'Authorization': `Bearer ${token}` },
          }).catch(() => {});
        }
        set({ token: null, user: null, isLoggedIn: false });
      },

      checkAuth: async () => {
        const token = get().token;
        if (!token) {
          set({ isLoggedIn: false, isChecking: false });
          return;
        }
        try {
          const res = await fetch('/api/auth/me', {
            headers: { 'Authorization': `Bearer ${token}` },
          });
          if (res.ok) {
            const user = await res.json();
            set({ user, isLoggedIn: true, isChecking: false });
          } else {
            set({ token: null, user: null, isLoggedIn: false, isChecking: false });
          }
        } catch {
          set({ isLoggedIn: false, isChecking: false });
        }
      },
    }),
    { name: 'auth-storage', partialize: (state) => ({ token: state.token }) }
  )
);
```

#### useUIStore —— UI 状态

```typescript
// stores/uiStore.ts
import { create } from 'zustand';

interface Toast {
  id: string;
  message: string;
  type: 'success' | 'error' | 'info';
}

interface ConfirmDialogState {
  show: boolean;
  title: string;
  message: string;
  type: 'danger' | 'warning' | 'info';
  confirmText?: string;
  cancelText?: string;
  resolve?: (value: boolean) => void;
}

interface UIState {
  sidebarCollapsed: boolean;
  toasts: Toast[];
  confirmDialog: ConfirmDialogState;

  toggleSidebar: () => void;
  showToast: (message: string, type?: Toast['type']) => void;
  removeToast: (id: string) => void;
  showConfirm: (options: Omit<ConfirmDialogState, 'show' | 'resolve'>) => Promise<boolean>;
  hideConfirm: () => void;
}

export const useUIStore = create<UIState>()((set, get) => ({
  sidebarCollapsed: false,
  toasts: [],
  confirmDialog: {
    show: false,
    title: '',
    message: '',
    type: 'warning',
    confirmText: '确定',
    cancelText: '取消',
  },

  toggleSidebar: () => set((s) => ({ sidebarCollapsed: !s.sidebarCollapsed })),

  showToast: (message, type = 'info') => {
    const id = Date.now().toString();
    set((s) => ({ toasts: [...s.toasts, { id, message, type }] }));
    setTimeout(() => get().removeToast(id), 2500);
  },

  removeToast: (id) => set((s) => ({ toasts: s.toasts.filter((t) => t.id !== id) })),

  showConfirm: (options) => {
    return new Promise((resolve) => {
      set({
        confirmDialog: {
          ...options,
          show: true,
          resolve,
          confirmText: options.confirmText || '确定',
          cancelText: options.cancelText || '取消',
        },
      });
    });
  },

  hideConfirm: () => {
    const resolve = get().confirmDialog.resolve;
    if (resolve) resolve(false);
    set({ confirmDialog: { ...get().confirmDialog, show: false } });
  },
}));
```

#### useSolveDraftStore —— 解题草稿状态

```typescript
// stores/solveDraftStore.ts
import { create } from 'zustand';

interface SolveDraftState {
  inputType: 'text' | 'camera' | 'voice';
  subject: string;
  style: string;
  question: string;
  isCorrect: boolean;
  addToMistake: boolean;
  capturedImage: string | null;
  voiceText: string;

  setInputType: (type: 'text' | 'camera' | 'voice') => void;
  setSubject: (subject: string) => void;
  setQuestion: (q: string) => void;
  setCapturedImage: (img: string | null) => void;
  setVoiceText: (text: string) => void;
  resetDraft: () => void;
}

const initialState = {
  inputType: 'text' as const,
  subject: '数学',
  style: '标准讲解',
  question: '',
  isCorrect: false,
  addToMistake: true,
  capturedImage: null,
  voiceText: '',
};

export const useSolveDraftStore = create<SolveDraftState>()((set) => ({
  ...initialState,

  setInputType: (type) => set({ inputType: type }),
  setSubject: (subject) => set({ subject }),
  setQuestion: (question) => set({ question }),
  setCapturedImage: (img) => set({ capturedImage: img }),
  setVoiceText: (text) => set({ voiceText: text }),
  resetDraft: () => set(initialState),
}));
```

### 3.3 React Query Hooks 设计

```typescript
// hooks/useDashboard.ts
export const useDashboard = () => {
  return useQuery({
    queryKey: ['dashboard'],
    queryFn: () => api.get('/api/dashboard'),
    staleTime: 5 * 60 * 1000,          // 5分钟内不重新请求
  });
};

// hooks/useSolve.ts
export const useSolve = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (payload: SolvePayload) =>
      api.post('/api/solve', payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['dashboard'] });
      queryClient.invalidateQueries({ queryKey: ['mistakes'] });
    },
  });
};

// hooks/useSummary.ts
export const useSummary = () => {
  return useMutation({
    mutationFn: (payload: SummaryPayload) =>
      api.post('/api/summaries', payload),
  });
};

// hooks/useMistakes.ts
export const useMistakes = (filters?: MistakeFilters) => {
  return useQuery({
    queryKey: ['mistakes', filters],
    queryFn: () => api.get('/api/mistakes', { params: filters }),
  });
};

export const useAddMistake = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: NewMistake) =>
      api.post('/api/mistakes', payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['mistakes'] });
    },
  });
};

export const useDeleteMistake = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: number) =>
      api.delete('/api/mistakes', { data: { id } }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['mistakes'] });
    },
  });
};

// hooks/useReport.ts
export const useReport = () => {
  return useQuery({
    queryKey: ['report'],
    queryFn: () => api.get('/api/report'),
    staleTime: 5 * 60 * 1000,
  });
};

// hooks/usePlan.ts
export const useGeneratePlan = () => {
  return useMutation({
    mutationFn: (payload: PlanPayload) =>
      api.post('/api/plan', payload),
  });
};

// hooks/useProfile.ts
export const useProfile = () => {
  return useQuery({
    queryKey: ['profile'],
    queryFn: () => api.get('/api/profile'),
  });
};

export const useSaveProfile = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: ProfileData) =>
      api.post('/api/profile', payload),
    onSuccess: (data) => {
      queryClient.setQueryData(['profile'], data);
    },
  });
};

// hooks/useFollowUp.ts
export const useSendFollowUp = () => {
  return useMutation({
    mutationFn: (message: string) =>
      api.post('/api/chat', { message }),
  });
};

// hooks/useReset.ts
export const useReset = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () => api.post('/api/reset'),
    onSuccess: () => {
      queryClient.invalidateQueries();  // 清除所有缓存
    },
  });
};
```

### 3.4 API 客户端封装

```typescript
// lib/api.ts
import { useAuthStore } from '@/stores/authStore';

const BASE_URL = '';

class ApiClient {
  private async request(path: string, options: RequestInit = {}) {
    const token = useAuthStore.getState().token;
    const headers: Record<string, string> = {
      'Content-Type': 'application/json',
      ...((options.headers as Record<string, string>) || {}),
    };
    if (token) {
      headers['Authorization'] = `Bearer ${token}`;
    }

    const res = await fetch(`${BASE_URL}${path}`, {
      ...options,
      headers,
    });

    if (res.status === 401) {
      useAuthStore.getState().logout();
      throw new Error('Unauthorized');
    }

    if (!res.ok) {
      const error = await res.json().catch(() => ({}));
      throw new Error(error.message || `HTTP ${res.status}`);
    }

    return res.json();
  }

  get = (path: string, config?: { params?: Record<string, unknown> }) => {
    const query = config?.params
      ? '?' + new URLSearchParams(
          Object.entries(config.params)
            .filter(([_, v]) => v !== undefined && v !== '')
            .map(([k, v]) => [k, String(v)])
        ).toString()
      : '';
    return this.request(`${path}${query}`);
  };

  post = (path: string, body?: unknown) =>
    this.request(path, {
      method: 'POST',
      body: body ? JSON.stringify(body) : undefined,
    });

  delete = (path: string, body?: unknown) =>
    this.request(path, {
      method: 'DELETE',
      body: body ? JSON.stringify(body) : undefined,
    });
}

export const api = new ApiClient();
```

---

## 4. API 接口调用清单

### 4.1 认证接口

| 方法 | 路径 | 描述 | 请求体 | 响应 |
|------|------|------|--------|------|
| POST | `/api/auth/login` | 用户登录 | `{ username, password }` | `{ success, token, user }` |
| POST | `/api/auth/register` | 用户注册 | `{ username, password, email }` | `{ success, token, user }` |
| POST | `/api/auth/logout` | 退出登录 | — | `{ success }` |
| GET | `/api/auth/me` | 获取当前用户 | — | `{ id, username, email }` |

### 4.2 首页看板接口

| 方法 | 路径 | 描述 | 请求体 | 响应 |
|------|------|------|--------|------|
| GET | `/api/dashboard` | 获取仪表盘数据 | — | `{ cards[], quickActions[], recentActivity[], focusTips[] }` |

### 4.3 AI 解题接口

| 方法 | 路径 | 描述 | 请求体 | 响应 |
|------|------|------|--------|------|
| POST | `/api/solve` | 提交解题请求 | `{ subject, question, expectation, inputType, isCorrect, addMistake }` | `{ answer, steps[], knowledgePoint, pitfalls[], similarTraining[], encouragement }` |
| POST | `/api/chat` | 追问对话 | `{ message }` | `{ reply }` |

### 4.4 文本摘要接口

| 方法 | 路径 | 描述 | 请求体 | 响应 |
|------|------|------|--------|------|
| POST | `/api/summaries` | 生成摘要 | `{ text, level, sourceType }` | `{ title, simple, standard, detailed, keyPoints[] }` |

### 4.5 错题本接口

| 方法 | 路径 | 描述 | 请求体 | 响应 |
|------|------|------|--------|------|
| GET | `/api/mistakes` | 获取错题列表 | — | `{ items[] }` |
| POST | `/api/mistakes` | 添加错题 | `{ subject, knowledgePoint, reason, question, analysis }` | `{ id }` |
| DELETE | `/api/mistakes` | 删除错题 | `{ id }` | `{ success }` |

### 4.6 学习报告接口

| 方法 | 路径 | 描述 | 请求体 | 响应 |
|------|------|------|--------|------|
| GET | `/api/report` | 获取学习报告 | — | `{ overview[], weaknesses[], recommendations[], masteryMap[], heatmapData[] }` |
| POST | `/api/plan` | 生成学习计划 | `{ goal, weakPoint, days }` | `{ goal, tasks[] }` |

### 4.7 用户设置接口

| 方法 | 路径 | 描述 | 请求体 | 响应 |
|------|------|------|--------|------|
| GET | `/api/profile` | 获取用户资料 | — | `{ name, grade, goal, targetExamDate, bio, darkMode }` |
| POST | `/api/profile` | 保存用户资料 | `{ name, grade, goal, targetExamDate, bio, darkMode }` | `{ ...profile }` |
| GET | `/api/health` | AI健康检查 | — | `{ aiEnabled }` |
| POST | `/api/reset` | 清空所有记录 | — | `{ success }` |

### 4.8 TypeScript 类型定义

```typescript
// types/api.ts

// ===== Auth =====
export interface LoginRequest {
  username: string;
  password: string;
}

export interface RegisterRequest {
  username: string;
  password: string;
  email?: string;
}

export interface AuthResponse {
  success: boolean;
  token?: string;
  user?: UserProfile;
  message?: string;
}

export interface UserProfile {
  id: number;
  username: string;
  email: string;
}

// ===== Dashboard =====
export interface DashboardData {
  cards: StatCard[];
  quickActions: string[];
  recentActivity: Activity[];
  focusTips: string[];
}

export interface StatCard {
  title: string;
  value: number;
  description: string;
}

export interface Activity {
  type: string;
  title: string;
  createdAt: string;
}

// ===== Solve =====
export interface SolveRequest {
  subject: string;
  question: string;
  expectation: string;
  inputType?: 'text' | 'camera' | 'voice';
  isCorrect: boolean;
  addMistake: boolean;
}

export interface SolveResult {
  answer: string;
  steps: string[];
  knowledgePoint: string;
  pitfalls: string[];
  similarTraining: string[];
  encouragement: string;
}

export interface ChatRequest {
  message: string;
}

export interface ChatResponse {
  reply: string;
}

// ===== Summary =====
export interface SummaryRequest {
  text: string;
  level: 'simple' | 'standard' | 'detailed';
  sourceType: string;
}

export interface SummaryResult {
  title: string;
  simple: string;
  standard: string;
  detailed: string;
  keyPoints: string[];
}

// ===== Mistakes =====
export interface MistakeItem {
  id: number;
  subject: string;
  knowledgePoint: string;
  reason: string;
  question: string;
  analysis: string;
  source: string;
  createdAt: string;
}

export interface NewMistakeRequest {
  subject: string;
  knowledgePoint: string;
  reason: string;
  question: string;
  analysis: string;
}

// ===== Report =====
export interface ReportData {
  overview: OverviewItem[];
  weaknesses: Weakness[];
  recommendations: Recommendation[];
  masteryMap: MasteryItem[];
  heatmapData: HeatmapSubject[];
}

export interface OverviewItem {
  label: string;
  value: number;
  suffix: string;
}

export interface MasteryItem {
  label: string;
  value: number;
}

export interface Weakness {
  label: string;
  value: number;
  suffix: string;
}

export interface Recommendation {
  title: string;
  description: string;
}

export interface HeatmapSubject {
  subject: string;
  topics: { topic: string; count: number }[];
}

// ===== Plan =====
export interface PlanRequest {
  goal: string;
  weakPoint: string;
  days: number;
}

export interface PlanResult {
  goal: string;
  tasks: PlanTask[];
}

export interface PlanTask {
  day: string;
  focus: string;
  task: string;
  deliverable: string;
}

// ===== Profile =====
export interface ProfileData {
  name: string;
  grade: string;
  goal: string;
  targetExamDate: string;
  bio: string;
  darkMode: boolean;
}
```

---

## 5. UI 组件库选择建议

### 5.1 推荐方案

| 维度 | 选择 | 理由 |
|------|------|------|
| **核心 UI 库** | **shadcn/ui** | 基于 Radix UI + Tailwind，源码可控，组件 copy-paste 到项目中，无第三方依赖锁定 |
| **图表库** | **Recharts** | React-native 声明式图表，全部组件化，与 React 生态完美集成，替代 Chart.js |
| **图标库** | **Lucide React** | 轻量（tree-shaking），700+ 线条风格图标，完美替代 emoji + 自定义 SVG |
| **Markdown** | **react-markdown** + **rehype-katex** | 解题结果/摘要结果支持 Markdown + LaTeX 数学公式渲染 |
| **Toast** | **sonner** | 现代化 Toast 库，支持 Promise API、自定义样式、定位控制 |
| **表单验证** | **react-hook-form** + **zod** | 声明式表单 + 类型安全校验 |
| **日期处理** | **date-fns** | 学习计划日期计算、活动时间格式化 |
| **动画** | **framer-motion** | 页面过渡、侧边栏折叠、卡片入场动画 |
| **工具函数** | **clsx** + **tailwind-merge** | 条件类名合并 + Tailwind 冲突去重 |

### 5.2 安装依赖清单

```bash
# 核心
npm install react react-dom react-router-dom
npm install @tanstack/react-query zustand

# UI
npm install lucide-react
npm install sonner
npm install framer-motion
npm install recharts

# Markdown
npm install react-markdown rehype-katex remark-math

# 表单
npm install react-hook-form zod @hookform/resolvers

# 工具
npm install clsx tailwind-merge date-fns

# 开发依赖
npm install -D tailwindcss postcss autoprefixer
npm install -D @types/react @types/react-dom
npm install -D vite @vitejs/plugin-react typescript

# Tailwind 初始化
npx tailwindcss init -p
```

### 5.3 不推荐引入

| 不推荐库 | 原因 |
|----------|------|
| **Ant Design / MUI** | 太重，打包体积大，样式覆盖困难，不符合"轻量无广告"定位 |
| **Bootstrap** | 与 Tailwind 冲突，不需要网格系统 |
| **jQuery** | 不符合 React 生态 |
| **Chart.js** | 非声明式，需要 useRef + DOM 操作；改用 Recharts 更 React 化 |
| **Three.js (主应用)** | 3D 场景仅登录页展示用，可作为可选优化，非必要引入 |

### 5.4 图标映射（Lucide React → 原有场景）

| 场景 | Lucide 图标 | import name |
|------|------------|-------------|
| 导航-首页 | `<Home />` | `home` |
| 导航-AI解题 | `<BrainCircuit />` | `brain-circuit` |
| 导航-文本摘要 | `<FileText />` | `file-text` |
| 导航-错题本 | `<BookOpen />` | `book-open` |
| 导航-学习报告 | `<BarChart3 />` | `bar-chart-3` |
| 导航-个人中心 | `<Settings />` | `settings` |
| 品牌-学位帽 | `<GraduationCap />` | `graduation-cap` |
| 用户头像 | `<User />` | `user` |
| 退出登录 | `<LogOut />` | `log-out` |
| 统计数据-时长 | `<Clock />` | `clock` |
| 统计数据-解题 | `<PenLine />` | `pen-line` |
| 统计数据-摘要 | `<File />` | `file` |
| 快速提问 | `<Zap />` | `zap` |
| 快捷入口 | `<Rocket />` | `rocket` |
| 最近活动 | `<Clipboard />` | `clipboard` |
| 专注建议 | `<Target />` | `target` |
| 拍照 | `<Camera />` | `camera` |
| 语音 | `<Mic />` | `mic` |
| 关闭 | `<X />` | `x` |
| 警告 | `<AlertTriangle />` | `alert-triangle` |
| 刷新/举一反三 | `<RefreshCw />` | `refresh-cw` |
| 消息/追问 | `<MessageSquare />` | `message-square` |
| 下载/导出 | `<Download />` | `download` |
| 关键要点 | `<Key />` | `key` |
| 趋势图 | `<TrendingUp />` | `trending-up` |
| 日历/计划 | `<Calendar />` | `calendar` |
| 回形针 | `<Paperclip />` | `paperclip` |
| 调色板 | `<Palette />` | `palette` |
| 信息提示 | `<Info />` | `info` |
| 锁 | `<Lock />` | `lock` |
| 通知铃 | `<Bell />` | `bell` |
| 菜单/汉堡 | `<Menu />` | `menu` |

---

## 6. 响应式设计要求

### 6.1 断点定义（遵循 Tailwind 默认）

| 断点 | 宽度 | 目标设备 | 策略 |
|------|------|----------|------|
| `sm` | ≥640px | 手机横屏 | 单列布局 |
| `md` | ≥768px | 平板竖屏 | 双列网格，侧边栏可折叠 |
| `lg` | ≥1024px | 平板横屏/小屏笔记本 | 完整侧边栏 + 双列内容 |
| `xl` | ≥1280px | 台式显示器 | 完整侧边栏 + 多列内容 |
| `2xl` | ≥1536px | 大屏/宽屏 | 最大宽度约束，居中显示 |

### 6.2 布局响应式策略

#### 侧边栏

```
sm (<640px):
  ┌─────────────────────┐
  │ ☰  页面标题    👤  │  ← 顶部导航栏（hamburger 展开抽屉）
  ├─────────────────────┤
  │                     │
  │     内容区域        │
  │                     │
  └─────────────────────┘

md (≥768px):
  ┌──────┬──────────────────────────┐
  │ 🎓   │  页面标题                │
  │ 📊   ├──────────────────────────┤
  │ ...  │  内容区域                │
  │ 👤   │                          │
  └──────┴──────────────────────────┘
  侧边栏折叠（仅图标，无文字）
  宽度: w-16 (64px)

lg (≥1024px):
  ┌──────────┬──────────────────────┐
  │ 🎓 智能   │  页面标题           │
  │   学习助手├──────────────────────┤
  │ 📊 AI解题 │  内容区域           │
  │ ...      │                      │
  └──────────┴──────────────────────┘
  侧边栏展开（图标+文字）
  宽度: w-64 (256px)
```

#### 卡片网格

```
统计卡片:
  sm:  grid-cols-1 (单列)
  md:  grid-cols-2 (双列)
  lg:  grid-cols-4 (四列)

首页内容:
  sm:  grid-cols-1 (上下堆叠)
  lg:  grid-cols-2 (左右并列)

学习报告图表:
  sm:  grid-cols-1
  md:  grid-cols-2

个人中心:
  sm:  grid-cols-1
  lg:  grid-cols-2
```

### 6.3 Tailwind Config 扩展

```typescript
// tailwind.config.ts
import type { Config } from 'tailwindcss';

export default {
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  darkMode: 'class',  // 通过 .theme-dark CSS 类控制夜间模式
  theme: {
    extend: {
      colors: {
        primary: {
          50: '#e6f0ff',
          100: '#b3d4ff',
          200: '#80b8ff',
          300: '#4d9cff',
          400: '#1a80ff',
          500: '#1677FF',   // PRD 定义蓝色主色调
          600: '#1260cc',
          700: '#0d4999',
          800: '#093266',
          900: '#041b33',
        },
        danger: {
          500: '#FF4D4F',
          600: '#E04444',
        },
        success: {
          500: '#6BCB77',
        },
        warning: {
          500: '#FFD93D',
        },
      },
      fontFamily: {
        sans: [
          'Source Han Sans SC',   // 思源黑体
          'PingFang SC',          // 苹方
          'Microsoft YaHei',      // 微软雅黑
          'system-ui',
          'sans-serif',
        ],
      },
      spacing: {
        sidebar: '16rem',   // 256px sidebar width
        'sidebar-collapsed': '4rem',  // 64px collapsed width
      },
      maxWidth: {
        app: '1400px',  // 最大内容宽度约束
      },
      animation: {
        'fade-in': 'fadeIn 0.2s ease-out',
        'slide-up': 'slideUp 0.3s ease-out',
        'pulse-record': 'pulseRecord 1.5s ease-in-out infinite',
      },
      keyframes: {
        fadeIn: {
          '0%': { opacity: '0' },
          '100%': { opacity: '1' },
        },
        slideUp: {
          '0%': { opacity: '0', transform: 'translateY(10px)' },
          '100%': { opacity: '1', transform: 'translateY(0)' },
        },
        pulseRecord: {
          '0%, 100%': { opacity: '1' },
          '50%': { opacity: '0.5' },
        },
      },
    },
  },
  plugins: [],
} satisfies Config;
```

### 6.4 响应式关键控件

```tsx
// 侧边栏响应式逻辑
export const Sidebar: React.FC = () => {
  const { sidebarCollapsed, toggleSidebar } = useUIStore();
  const [mobileOpen, setMobileOpen] = useState(false);
  const isMobile = useMediaQuery('(max-width: 767px)');

  return (
    <>
      {/* 移动端：顶部导航栏 */}
      {isMobile && (
        <header className="fixed top-0 z-50 flex h-14 w-full items-center justify-between bg-white px-4 shadow-sm lg:hidden">
          <button onClick={() => setMobileOpen(true)}>
            <Menu className="h-6 w-6" />
          </button>
          <h1 className="text-lg font-bold">智能学习助手</h1>
          <User className="h-6 w-6" />
        </header>
      )}

      {/* 移动端：抽屉菜单 */}
      {isMobile && mobileOpen && (
        <div className="fixed inset-0 z-50 bg-black/50" onClick={() => setMobileOpen(false)}>
          <aside
            className="absolute left-0 top-0 h-full w-64 bg-white p-4 shadow-lg"
            onClick={(e) => e.stopPropagation()}
          >
            {/* 导航内容 */}
          </aside>
        </div>
      )}

      {/* 桌面端：固定侧边栏 */}
      {!isMobile && (
        <aside
          className={cn(
            'fixed left-0 top-0 z-40 flex h-screen flex-col border-r bg-white transition-all duration-300',
            sidebarCollapsed ? 'w-16' : 'w-64'
          )}
        >
          {/* 导航内容 */}
        </aside>
      )}
    </>
  );
};
```

### 6.5 响应式检查清单

| 项目 | 手机 (<768px) | 平板 (768-1024px) | 桌面 (>1024px) |
|------|:---:|:---:|:---:|
| 侧边栏 | 顶部导航 + 抽屉 | 折叠(仅图标) | 完整展开 |
| 统计卡片 | 1列 | 2列 | 4列 |
| 解题输入区 | 全宽 | 全宽 | 全宽(最大800px) |
| 解题结果 | 全宽 | 全宽 | 全宽(最大900px) |
| 摘要区域 | 全宽 | 全宽 | 全宽(最大900px) |
| 错题列表 | 单卡片 | 单卡片 | 单卡片 |
| 报告图表 | 1列 | 2列 | 2列 |
| 个人中心 | 1列 | 1列 | 2列 |
| 弹窗宽度 | w-[90vw] | w-[420px] | w-[480px] |
| 字体大小 | text-sm | text-base | text-base |
| 按钮尺寸 | 中等 | 正常 | 正常 |
| 触摸目标 | ≥44px | ≥40px | ≥36px |

### 6.6 暗色模式策略

```css
/* 通过 body.theme-dark 控制，不依赖 Tailwind dark: 前缀 */
/* 使用 CSS 变量 + Tailwind 自定义颜色实现 */

:root {
  --bg-primary: #ffffff;
  --bg-secondary: #f5f7fa;
  --text-primary: #1a1a2e;
  --text-secondary: #6b7280;
  --border-color: #e5e7eb;
}

.theme-dark {
  --bg-primary: #121212;
  --bg-secondary: #1e1e2e;
  --text-primary: #e4e4e7;
  --text-secondary: #a1a1aa;
  --border-color: #2d2d3f;
}

/* 在 Tailwind 中通过任意值语法引用：bg-[var(--bg-primary)] */
```

### 6.7 目录结构

```
src/
├── components/             # 公共组件
│   ├── ui/                 # 基础 UI
│   │   ├── Button.tsx
│   │   ├── LoadingButton.tsx
│   │   ├── FormInput.tsx
│   │   ├── TextArea.tsx
│   │   ├── Select.tsx
│   │   ├── Checkbox.tsx
│   │   ├── Toggle.tsx
│   │   ├── Tag.tsx
│   │   ├── Badge.tsx
│   │   └── Skeleton.tsx
│   ├── layout/
│   │   ├── Sidebar.tsx
│   │   ├── SidebarBrand.tsx
│   │   ├── SidebarNav.tsx
│   │   ├── SidebarFooter.tsx
│   │   ├── PageHeader.tsx
│   │   ├── Card.tsx
│   │   └── StatsGrid.tsx
│   ├── feedback/
│   │   ├── Toast.tsx
│   │   ├── ConfirmDialog.tsx
│   │   ├── EmptyState.tsx
│   │   └── LoadingSpinner.tsx
│   ├── solve/
│   │   ├── InputTabs.tsx
│   │   ├── TextInputPanel.tsx
│   │   ├── CameraInputPanel.tsx
│   │   ├── VoiceInputPanel.tsx
│   │   ├── SolveResult.tsx
│   │   ├── FollowUpChat.tsx
│   │   └── ChatBubble.tsx
│   ├── chart/
│   │   ├── DoughnutChart.tsx
│   │   ├── BarChart.tsx
│   │   ├── HorizontalBarChart.tsx
│   │   └── HeatmapGrid.tsx
│   └── guards/
│       └── AuthGuard.tsx
│
├── layouts/
│   ├── AuthLayout.tsx        # 未登录布局
│   └── AppLayout.tsx         # 主应用布局（侧边栏+内容）
│
├── pages/
│   ├── auth/
│   │   ├── LoginPage.tsx
│   │   └── RegisterPage.tsx
│   ├── home/
│   │   └── HomePage.tsx
│   ├── solve/
│   │   └── SolvePage.tsx
│   ├── summary/
│   │   └── SummaryPage.tsx
│   ├── mistakes/
│   │   └── MistakesPage.tsx
│   ├── report/
│   │   └── ReportPage.tsx
│   └── profile/
│       └── ProfilePage.tsx
│
├── stores/                   # Zustand 状态
│   ├── authStore.ts
│   ├── uiStore.ts
│   └── solveDraftStore.ts
│
├── hooks/                    # React Query Hooks
│   ├── useDashboard.ts
│   ├── useSolve.ts
│   ├── useSummary.ts
│   ├── useMistakes.ts
│   ├── useReport.ts
│   ├── useProfile.ts
│   ├── useFollowUp.ts
│   └── useReset.ts
│
├── lib/
│   ├── api.ts                # API 客户端
│   └── utils.ts              # 工具函数 (cn, copyToClipboard, etc.)
│
├── types/
│   └── api.ts                # TypeScript 类型定义
│
├── App.tsx                   # 根组件 + 路由配置
├── main.tsx                  # 入口
└── index.css                 # Tailwind 基础样式 + 全局 CSS 变量
```

---

## 附录 A：与原 Vue 实现的关键差异

| 维度 | 原 Vue 3 实现 | 新 React 方案 |
|------|-------------|--------------|
| 路由方式 | 条件渲染 (`v-if currentPage === 'xxx'`) | React Router v6 声明式路由 |
| 状态管理 | Vue `reactive()` / `ref()` 组件内状态 | Zustand (全局) + React Query (服务端) |
| 图标方案 | 内联 SVG 字符串配合 `v-html` | Lucide React JSX 组件 |
| 表单处理 | `v-model` 双向绑定 | react-hook-form 受控组件 |
| 图表库 | Chart.js (DOM 操作 + useRef) | Recharts (声明式 React 组件) |
| 样式方案 | 手写 CSS (1598行) | Tailwind CSS 原子类 + 组件级 CSS 变量 |
| 组件复用 | 模板内联结构 | 拆分独立组件文件 |
| 类型安全 | 无 TypeScript | 全面 TypeScript + Zod 校验 |
| 暗色模式 | CSS 类切换 CSS 变量 | 同样使用 CSS 变量策略 |
| 3D 场景 | Three.js 内联脚本 | 可选迁移至 `@react-three/fiber` 或保留原生 |

## 附录 B：实施优先级建议

| 优先级 | 阶段 | 内容 | 预估工期 |
|--------|------|------|----------|
| P0 | 基础架构 | Vite + React + Router + Zustand + Tailwind 项目搭建 | 1天 |
| P0 | 认证系统 | AuthLayout + LoginPage + RegisterPage + AuthGuard | 1天 |
| P0 | 主布局 | AppLayout + Sidebar + 响应式适配 | 1天 |
| P1 | 首页 | HomePage + StatsGrid + QuickAsk + Shortcuts | 1天 |
| P1 | AI 解题 | SolvePage + 三种输入面板 + SolveResult + FollowUpChat | 2天 |
| P1 | 文本摘要 | SummaryPage + 多版本切换 + 导出 | 1天 |
| P1 | 错题本 | MistakesPage + 筛选 + 录入表单 + 图表分析 | 1.5天 |
| P2 | 学习报告 | ReportPage + 掌握度图表 + 热力图 + 学习计划 | 1.5天 |
| P2 | 个人中心 | ProfilePage + 设置 + 暗色模式 + 数据重置 | 1天 |
| P3 | 公共组件完善 | Toast/Confirm/EmptyState/Skeleton/LoadingButton | 1天 |
| P3 | 优化与测试 | 性能优化、错误边界、边界情况处理 | 1天 |
| **合计** | | | **约13天** |
