# frontend 补充约定

总约定见根目录 `AGENTS.md`，本文件只写前端补充，冲突时以根目录为准。设计系统与组件详细规范见 [`DESIGN.md`](./DESIGN.md)，重构过程的审计与组件盘点见 [`audit.md`](./audit.md)、[`custom-components.md`](./custom-components.md)，仅作历史参考。

---

## 目录结构与单向分层规则

新代码一律按以下结构落位：

```text
src/
├── App.tsx、main.tsx              # 入口、路由
├── styles/                        # 全局样式底座
│   ├── tokens/                    # 仅允许 CSS 自定义属性定义（primitives/semantic/components/layout/typography/motion）
│   ├── base.css                   # Reset、color-scheme、body、:focus-visible、.sr-only、reduced-motion
│   └── main.css                   # 统一入口：tokens/*.css → base.css
├── components/                    # 通用组件层
│   ├── ui/                        # 20 项无业务基础组件：基于原生语义元素与 radix-ui 单包
│   └── patterns/                  # 跨模块业务范式组件
├── dev/                           # 仅开发环境（import.meta.env.DEV）组件样式手册页 /dev/ui，生产构建彻底排除
├── features/<业务域>/              # 按业务域收敛的页面、局部组件、领域 hooks 与工具函数
├── layout/                        # 主应用外壳（AppShell、SidebarNav、SummaryCard、AccountMenu 等）
├── services/                      # 接口请求层（http.ts 及各模块 API）
├── stores/                        # 全局状态层（auth、access、config、project、issue、document、task）
└── shared/                        # 跨层通用纯函数、常量、类型（严禁反向依赖 stores/services）
```

### 硬性依赖方向红线（`eslint.config.js` 强制拦截）
- **单向依赖**：`features/*` → `components/patterns/*` → `components/ui/*` → `styles/tokens/*`。
- **`components/ui/`**：禁止引用 `components/patterns/` 及任何业务/数据层（`features`/`services`/`stores`/`api`/`state`/`pages`/`layout`/`overlays`）。
- **`components/patterns/`**：仅允许组合 `components/ui/` 与 `shared/` 纯工具，禁止依赖任何业务域或直接读取 `stores`/`state`（所有业务数据与 `today` 等状态一律由上层 props 传入）。
- **`features/<域>/`**：各 feature 之间**严禁互引**（包括相对路径跨兄弟目录）；UI/页面组件（`*.tsx`）禁止直接导入 `services/*` 或 `api/*`，网络请求必须收口在 hooks / stores / services 层。
- **Radix UI 引入规范**：统一从单包 `"radix-ui"` 按需具名导入，**禁止使用独立 `@radix-ui/*` 分包**。
- **跨模块复用检索铁律**：迁移任何模块前，先查 [`DESIGN.md`](./DESIGN.md) 的 `patterns` 登记表，并在整个 `src/` 中搜索其他模块是否有相同或相似实现；跨模块复用的组件必须进 `components/patterns/`，禁止在各模块内重复实现；需要新依赖时停下来询问。

---

## Design System 与样式红线（`stylelint.config.mjs` 强制校验）

详细 Token 数值、组件状态矩阵与 Do/Don't 规范以 [`DESIGN.md`](./DESIGN.md) 为准：

- **Token 文件纯净度**：`src/styles/tokens/*.css` **只允许 `:root`（及预留 `[data-theme="dark"]`）下的 `--*` 变量声明**，严禁写入普通选择器样式规则。
- **三层色彩红线**：`原始色板（primitives.css） → 语义色（semantic.css） → 组件色（components.css）`。组件与业务样式**严禁直接引用 `--gray-*` / `--green-*` / `--red-*` 或写死 hex / `rgba()`**（SVG `<mask>` 逻辑黑白除外）。
- **视觉基调**：深绿瑞士网格——浅灰绿画布、墨黑文字、单一深绿强调色（`--color-accent`），砖红（`--color-danger`）只用于表单错误和破坏性操作；任务状态统一取 `components.css` 的 `--comp-status-*`；本次仅实现浅色值，深色模式以后只覆写语义层。
- **样式标尺**：间距以 **4px 为基准**，另有 `--space-0-5`（`2px`）与 `--space-1-5`（`6px`）两个半步；圆角按 `--radius-xs/sm/md/lg/full` 取用（按钮、徽标、头像、进度条为胶囊或圆形）；描边 `1px` / `1.5px` / `2px` 三档；页面内不用阴影，只有浮层用 `--shadow-float`；字号与字距按 `DESIGN.md` 第 3.5 节取 Token，页头数字用 `--font-size-display`（窄屏 `--font-size-display-sm`）。
- **CSS Modules + `data-*` 驱动**：新组件与新页面样式统一使用 `*.module.css`，变体与交互态通过 `data-variant`、`data-size`、`data-state`、`data-loading`、`data-invalid` 与标准伪类（含补齐 `:active`、`:focus-visible`、`disabled` 弱化、`[aria-invalid="true"]`）驱动，**禁止拼接状态 class 名**。
- **破坏性操作与反馈**：使用 Radix `AlertDialog`（`ConfirmDialog`）统一替代原生 `window.confirm` 与双击确认，使用 `Toast` 替代 `window.alert` 与短暂操作反馈，表单/页面校验错误使用行内提示。
- **组件样式边界（`className` 传参铁律）**：页面向 `components/ui/` 传入的 `className` **只能用于布局**（`margin`、`width`、`grid`/`flex` 位置等），**不得覆盖颜色、字体、边框等视觉样式**；如既有变体或尺寸不满足需求，应在 `components/ui/` 层修正或新增明确变体/尺寸，并同步更新 `DESIGN.md` 与 `/dev/ui`。

---

## 组件清单登记表

基础组件（`src/components/ui/`，20 项）和业务范式组件（`src/components/patterns/`）的清单、变体与外观以 [`DESIGN.md`](./DESIGN.md) 第 5、6 节为准，新增或变更组件时同步更新那里和 `/dev/ui`，禁止不经登记另造重复控件。被两个及以上模块使用的组合才进 `patterns/`，只在一个模块用到的留在各自 `features/<域>/` 或 `layout/` 内。不封装 `Tooltip`（用原生 `title`）、`DatePicker`（用 `Input[type="date"]`）、`Combobox`（用 `patterns/SearchDropdown`）与骨架屏。

---

## 文件体量与工程门禁规定（提交前必跑，不配置 husky）

### 单文件与单函数有效行数红线（不含空行与注释）
- **组件与业务 TS/TSX 文件（`.tsx` / `.ts`）**：建议 **≤ 150 行**，硬上限 **250 行**（`max-lines: ["error", { max: 250, skipBlankLines: true, skipComments: true }]`）；单函数有效行数建议且硬上限 **≤ 80 行**（`max-lines-per-function: ["error", { max: 80, skipBlankLines: true, skipComments: true }]`）。
- **样式文件（`.module.css` / `base.css` / `tokens/*.css`）**：建议 **≤ 150 行**，硬上限 **250 行**（由 `scripts/check-css-lines.mjs` 强制校验，超过 150 行告警、超过 250 行退出码为 1）。
- **`/dev/ui` 展示页及各分区文件**：同样严格遵守上述行数上限。
- **拆分原则**：超过建议值（150 行）时按职责合理拆分为子组件、领域 hooks、样式分片或子展示分区；严禁为凑行数做无意义碎片化拆分。

### 提交前必跑门禁命令
- 本前端**不安装 `husky` / `lint-staged`**（不修改 Monorepo 根目录配置）。
- **每次提交前必须在 `frontend/` 目录运行以下命令，全部退出码为 0 方可提交**：
  ```bash
  pnpm check   # 串联执行 pnpm lint && pnpm lint:css && pnpm lint:lines && pnpm typecheck && pnpm knip
  pnpm build   # 验证 tsc -b && vite build 完整产物构建
  ```
- 各单项命令说明：
  - `pnpm lint`：ESLint 10 代码检查 + 单向依赖/跨 feature/Radix 单包约束 + TS/TSX 单文件（≤250）与单函数（≤80）有效行数硬上限。
  - `pnpm lint:css`：Stylelint + `stylelint-declaration-strict-value` Token 强制校验与原始色板禁令。
  - `pnpm lint:lines`：`node scripts/check-css-lines.mjs` 校验新规范 CSS / CSS Modules 单文件有效行数（建议 ≤150，硬上限 ≤250）。
  - `pnpm typecheck`：无状态全量检查 `tsconfig.app.json` 与 `tsconfig.node.json`。
  - `pnpm knip`：死文件、死导出与未用依赖检测。

---

## Git 分支

在根目录 `AGENTS.md` 的协作流程上补充：

1. 开始前先把本地 `main` 拉到最新，再切短分支（`类型/描述`，如 `feat/board-batch-assign`、`fix/gantt-overflow`）。
2. 在 `frontend/` 运行 `pnpm check` 和 `pnpm build`，全部通过后再推送并提 PR。
3. 审阅后用 merge commit 合并（不用 squash）；合并后立即删除远程和本地分支，切回 `main` 拉取最新。
4. 本地只保留 `main` 和当前正在做的一个分支。

---

## 重构记录

设计系统与架构重构（阶段 0～4，PR #40～#54）已全部完成，旧目录、静态原型和过渡样式均已删除。新页面直接按本文件和 `DESIGN.md` 写。

遗留一项后端待办：`TaskAutoStart.isAutoBlocked()` 用 `detail.contains("阻塞")` 判断系统自动阻塞，应改为与 `DETAIL_AUTO_BLOCKED`、`DETAIL_AUTO_REBLOCKED` 精确比对。

---

## 开发期辅助

- **组件样式手册 `/dev/ui`**：位于 `src/dev/UiShowcasePage.tsx`，通过 `import.meta.env.DEV` + 懒加载挂在免登录路由 `/dev/ui`，供本地 `pnpm dev` 验收基础组件视觉与交互态，生产构建自动排除。

---

## 页面与视觉约定

- **一屏展示与内联滚动**：主页面内容应尽量收敛在一屏视口内展示，避免被 SVG 固有宽高比或长列表反向撑高整页。SVG 图表外层容器使用相对/绝对定位贴合网格分配高度；多行列表区块超出高度时开启局部内联滚动（`overflow-y: auto` 配合细滚动条）。
- **结构表达含义，文字只做标签**：状态、归属、先后关系用 `DESIGN.md` 第 2 节的色块、头像、`◆`、箭头表达，不写解释句；文字只用名称、数值和 1～4 字的常用标签，不用 `// WORD` 一类英文装饰。每页页头只放一个大号数字。

---

## 常量、类型与数据来源

常量放 `src/shared/constants/`，类型放 `src/shared/types/`（全局共享的在 `global.ts`，其余按模块），字段名和结构**严格对齐** `docs/api/openapi.yaml`。页面数据一律来自后端接口（统一收口在 `src/services/`），不写假数据。

### 全局上下文（`shared/types/global.ts`、`stores/`）

多个模块共用的登录态和项目上下文统一放这里，**不要在模块文件里重复定义**：

| 内容 | 来源 |
|---|---|
| `UserBrief`、`TaskRef`、`ProjectRole`、`MemberPermissions`、`PermKey`、`Activity` 等共享接口结构 | `shared/types/global.ts`，对应 OpenAPI 公共 schema |
| 当前登录身份（用户、系统角色） | `src/stores/auth/` 的 `useAuth()` / `useMe()`，数据来自 `GET /auth/me`，已接真实接口，token 存在 `sessionStorage`（`src/services/http.ts`） |
| 能进哪些项目、在当前项目里的角色和权限、任务能不能看和改 | `src/stores/access/` 的 `useAccess()`，全站只在这里判断，页面只问不算。项目、成员、权限变更记录来自接口（`src/stores/project/` 的 `ProjectProvider` 取 `GET /projects`、`/projects/{id}`、`/members`、`/activities`），`useAccess()` 在上面加“看过去的期和已归档项目只读”。系统管理员所有项目都能进、所有权限都有，其他人只能进自己加入的项目；权限以接口的 `myPermissions` 为准 |
| 正在看哪一期、各页面的“今天” | `src/stores/issue/` 的 `useIssue()`。过去的期只读；期列表来自 `GET /projects/{projectId}/issues`（期号按项目开始日期每天一期），某期快照 `GET /projects/{projectId}/issues/{issueDate}` 由 `IssueProvider` 取回 |
| `roleLabel` 等枚举中文名 | `shared/constants/labels.ts` |

### 前端替身

目前没有替身，页面数据全部来自接口。以后新页面如果要先用假数据跑起来，假数据放在该页面目录里，并在这里列出来，接口接通时一起删；字段以 `docs/api/openapi.yaml` 为准，后端按接口文档实现，不要照着假数据反推。系统角色已统一为系统管理员 `ADMIN` 和普通用户 `USER` 两种。

### 已接真实接口的部分

请求统一走 `src/services/`：`http.ts` 是封装（自动加 token、解 `{code,message,data}`、失败抛 `ApiError`、401 回登录页），按模块拆 `auth.ts`、`system.ts`、`projects.ts`、`task.ts`、`document.ts`、`progress.ts`、`report.ts`、`collab.ts`、`notifications.ts`。接通一个模块的做法：调用 `src/services/` 的封装，加载中和失败要有提示。已接通：认证、人员、系统角色、系统参数、操作日志、项目（新建、修改、归档、切换）、项目成员（邀请、改角色、改权限）、权限变更记录、期列表、任务（看板、详情、新建、修改、删除、改状态、拖动排序、前置任务、任务动态）、成员负载、甘特图和关键路径（`/gantt`、`/critical-path`）、总览（`/overview`）、统计报表（`/reports/*`，含 Excel 导出）、往期快照（`/issues/{issueDate}`）、文档（列表、详情、上传新文档、传新版本、定稿、下载，往期读快照里的 `documents`）、讨论和评论（发起、回复、@ 成员和任务下的文档，往期读快照里的 `discussions`）、项目动态、通知（铃铛）。文档数据在 `stores/document/DocumentProvider.tsx`：列表接口不带版本记录，所以逐份取详情，再由 `stores/document/utils.ts` 的 `toDocumentItem` 转成页面用的格式（日期是 MM.DD）；上传走 `http.upload`（multipart，单个文件 ≤ 20MB，只收 doc、docx、pdf、md，提交前先校验，失败显示后端 `message`）。“文档没定稿不能完成任务”由后端检查（`PUT /tasks/{id}/status` 和 `/position` 返回 409），前端只显示它的提示；文档有写操作后任务表会跟着重新取。讨论数据在 `features/collab/hooks/useCollabData.ts`：列表接口不带评论，所以逐个取详情，动态一直取接口（过去的期按日期筛）；发起和回复成功后重新取讨论、动态和任务表（任务详情里带着讨论），失败时回复框和抽屉里显示后端 `message`。通知在 `features/notifications/hooks/useNotifications.ts`：登录后取一次、之后每分钟取一次，未读数用 `GET /notifications/unread-count`（列表只取最近 30 条），点通知标为已读并跳转（通知属于别的项目时先切过去），@ 通知带 `?discussionId=&commentId=`，协作页等数据取到后定位到那条消息。进度和报表的数据由后端算，页面用 `stores/issue/useIssueData.ts` 取：看今天调实时接口（任务表每变一次重新取），看过去的期读 `stores/issue/IssueProvider` 里取回的快照（没有存档时页面提示“这一期没有存档”）。任务数据在 `stores/task/TaskProvider.tsx`：用 `GET /projects/{projectId}/tasks?detail=true` 一次取完整任务表，写操作成功后整表重新取一遍，拖动先在页面上移动、接口失败再退回。开始过的任务不能回到待开始（`stores/task/utils.ts` 的 `canMoveStatus`，看板拖不进去、详情页按钮置灰，后端也会 409）；待开始的任务到了计划开始日由后端自动开始（前置都完成了进行中，否则阻塞）。任务条（`components/patterns/TaskBar/`）从计划开始日涂黑，不单独画晚开工（要晚开工由项目经理改计划开始日），系统自动移到阻塞的那条动态从实际开始日算阻塞。按天画的图（任务条、时间线、文档修订、侧栏时间进度）都把今天算作已过完：今天线、填充、逾期段都到今天 24:00，和逾期天数、已用天数（含今天）对得上。新建项目任何登录用户都可以，权限不足、项目已归档等失败的情况把接口的 `message` 显示给用户。
