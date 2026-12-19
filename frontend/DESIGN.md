# miniteam-pms 前端设计规范

> 适用于 `frontend/` 的设计 Token、基础组件（`components/ui/`）、业务范式组件（`components/patterns/`）和业务页面（`features/*`）。
> 风格定为**深绿瑞士网格**：浅灰绿画布、墨黑文字、单一深绿强调色，用网格、大号数字和色块表达信息。例图见画布 [MiniTeam PMS · 风格例图](https://claude.ai/artifact/WZNcnvBgmXcRmLFSic2ELc)（概览、任务看板、时间线）。
> 旧的暖纸信号橙报刊风格及其迁移过程见 [`audit.md`](./audit.md)、[`custom-components.md`](./custom-components.md)，仅作历史参考。

---

## 1. 设计原则

1. **结构表达含义，文字只做标签。** 状态、归属、先后关系靠色块、描边、位置和符号表达，不写解释句。页面上的文字只有三类：名称（任务名、人名、页面名）、数值（日期、天数、百分比）和 1～4 字的常用标签（逾期、进行中、计划、预测）。
2. **每页一个页头数字。** 页头用一个大号数字回答这一页最重要的问题：概览是今天的日期，任务看板是任务总数，时间线是计划完工日。其余信息都比它小。
3. **一处深绿实色块。** 深绿实底只用于两件事：当前所在位置（导航当前页、主按钮），以及这一页最需要处理的一件事（逾期任务）。其余内容用浅灰绿底、白底描边或无底区分层级。
4. **同一种含义，全站同一种画法。** 第 2 节的视觉约定在所有页面通用，新页面不另造画法。
5. **用常见词。** 不用英文装饰词、生造词和翻译腔；数字和单位分开字号（大号 `6`，小号 `天`）；能用一个词说清的不用一句话。

---

## 2. 视觉约定

### 2.1 任务状态

| 状态 | 卡片 / 列表行 | 进度条、甘特条 | 说明 |
|---|---|---|---|
| 逾期 | 深绿实底白字，整张卡片或整行反色 | 深绿实条 | 逾期是标记，叠加在进行中或阻塞之上，优先显示 |
| 进行中 | 浅灰绿底 | 浅灰绿底，已完成部分填深绿 | 进度用细条加百分比 |
| 待开始 | 白底，浅描边 | 白底，墨色实线描边 | — |
| 阻塞（等待前置任务） | 白底，灰色虚线描边，文字变灰 | 白底，灰色虚线描边 | 卡片下方用 `←` 加前置任务名 |
| 已完成 | 无底，浅描边，文字变灰 | 墨黑实条 | — |

### 2.2 符号与图形

| 含义 | 画法 |
|---|---|
| 负责人 | 圆形头像，实线圈，内写姓氏 |
| 未分配 | 圆形头像，虚线圈；有建议人选时写建议人的姓氏，没有时写 `?` |
| 关键路径 | 任务名前加 `◆`，带 `title="关键路径"` |
| 被它阻塞的任务 | `→` 加任务名 |
| 它在等待的前置任务 | `←` 加任务名 |
| 进度 | 4px 细条，右侧写百分比 |
| 数量构成（已完成 / 进行中 / 待开始） | 按数量比例分段的横条，分别为墨黑、深绿、白底描边 |
| 计划变动 | 旧值加删除线，新值放大，差值用深绿胶囊徽标（如 `+3`） |
| 今天 | 深绿竖线（时间线）或深绿列头（周视图） |
| 区块标题 | 可选的大号计数 + 短标题，下方 2px 墨线 |

### 2.3 文字

- 页面标题、区块标题、按钮、标签都用常用词：`本周`、`逾期`、`全部采纳`、`新建任务`、`搜索`、`导出`。
- 不写说明性短语：不写“按当前速度预测”“项目第 4 周”“比计划晚 3 天”，改用“预测 01.05 `+3`”“第 4 周”这样的标签加数值。
- 日期统一写 `MM.DD`，星期写“周一”，时间写 `HH:mm`。
- 列的含义已经说明日期类型时，日期前不再加“开始”“截止”。
- 空状态、错误提示等需要句子的场合，只写一句短句，说清现状和可做的事。

---

## 3. Token

三层色彩结构：`primitives.css`（原始色板）→ `semantic.css`（语义色）→ `components.css`（组件色）。组件和页面样式只引用语义色、组件色和样式 Token，不直接引用原始色板，不写死 hex / `rgba()`（SVG `<mask>` 的黑白除外）。Token 文件只允许 `:root` 下的 `--*` 声明。只实现浅色值，深色模式以后只覆写语义层。

### 3.1 原始色板（`primitives.css`）

| Token | 取值 | 用途 |
|---|---|---|
| `--gray-0` | `#ffffff` | 白 |
| `--gray-50` | `#f8f9f6` | 主内容区底色 |
| `--gray-100` | `#eef0ec` | 画布底色 |
| `--gray-200` | `#e4e8e3` | 悬停底色 |
| `--gray-300` | `#d3d9d2` | 分隔线、浅描边 |
| `--gray-400` | `#7f8983` | 虚线描边、禁用文字（与白底、画布对比度 ≥3:1） |
| `--gray-600` | `#525e57` | 次要文字 |
| `--gray-800` | `#2a2e2c` | 墨色悬停 |
| `--gray-950` | `#111111` | 墨黑 |
| `--green-100` | `#d5ddd4` | 浅灰绿（进行中底色） |
| `--green-200` | `#b7c4b6` | 浅灰绿上的进度轨道 |
| `--green-700` | `#1f5640` | 深绿（唯一强调色） |
| `--green-800` | `#173f2f` | 深绿悬停 |
| `--red-700` | `#a5372a` | 砖红，只用于错误和破坏性操作 |

### 3.2 语义色（`semantic.css`）

| Token | 取值 | 用途 |
|---|---|---|
| `--color-bg` | `--gray-100` | 画布 |
| `--color-surface` | `--gray-50` | 主内容区、抽屉 |
| `--color-surface-raised` | `--gray-0` | 白底卡片、浮层、待开始任务 |
| `--color-surface-tint` | `--green-100` | 进行中任务、次要强调块 |
| `--color-bg-subtle` | `--gray-200` | 悬停 |
| `--color-surface-inverse` | `--gray-950` | 页内选中项（筛选、分段切换）、已完成条 |
| `--color-surface-inverse-hover` | `--gray-800` | 墨色选中项悬停 |
| `--color-text` | `--gray-950` | 正文、标题、数字 |
| `--color-text-muted` | `--gray-600` | 次要文字、标签 |
| `--color-text-faint` | `--gray-400` | 占位、禁用 |
| `--color-text-inverse` | `--gray-0` | 深色底上的文字 |
| `--color-text-inverse-muted` | `rgba(255, 255, 255, 0.78)` | 深色底上的次要文字 |
| `--color-border` | `--gray-300` | 分隔线、卡片浅描边 |
| `--color-border-strong` | `--gray-950` | 控件描边、区块标题下的墨线 |
| `--color-border-dashed` | `--gray-400` | 阻塞、未分配的虚线 |
| `--color-border-inverse` / `--color-border-inverse-subtle` | `--gray-0` / `rgba(255, 255, 255, 0.24)` | 深色底上的描边、进度轨道 |
| `--color-accent` | `--green-700` | 导航当前页、主按钮、今天、逾期、焦点环 |
| `--color-accent-hover` | `--green-800` | 主按钮悬停 |
| `--color-accent-subtle` | `rgba(31, 86, 64, 0.06)` | 今天所在列、定位高亮 |
| `--color-track` | `--green-200` | 浅灰绿底上的进度轨道 |
| `--color-danger` | `--red-700` | 表单错误、删除和归档等破坏性操作 |
| `--color-danger-subtle` | `rgba(165, 55, 42, 0.08)` | 错误弱底 |
| `--color-warning` | `--color-accent` | 逾期、阻塞、超载（与强调同色，靠实色块表达） |
| `--color-success` / `--color-info` | `--gray-950` / `--gray-600` | 完成和一般信息用墨黑、灰，不另设色相 |
| `--color-chart-grid` | `--gray-300` | 图表网格线 |
| `--color-backdrop` | `rgba(17, 17, 17, 0.24)` | 抽屉、弹窗遮罩 |
| `--color-inverse-hover` | `rgba(255, 255, 255, 0.1)` | 深色底上的悬停 |
| `--color-flash-peak` | `rgba(31, 86, 64, 0.24)` | 跳转定位后的短暂高亮 |

### 3.3 组件色（`components.css`）

任务状态的颜色集中定义，任务卡、甘特条、周视图、图例共用：

| Token 组 | 逾期 `late` | 进行中 `doing` | 待开始 `todo` | 阻塞 `wait` | 已完成 `done` |
|---|---|---|---|---|---|
| `--comp-status-{状态}-bg` | `--color-accent` | `--color-surface-tint` | `--color-surface-raised` | `--color-surface-raised` | `--color-surface-inverse` |
| `--comp-status-{状态}-edge` | `--color-accent` | `--color-surface-tint` | `--color-border-strong` | `--color-border-dashed` | `--color-surface-inverse` |
| `--comp-status-{状态}-line` | `solid` | `solid` | `solid` | `dashed` | `solid` |

卡片上的已完成任务不用墨黑底，改用透明底、`--color-border` 描边和 `--color-text-muted` 文字。

深绿实底块上的配色用 `--comp-inverse-bg`、`--comp-inverse-text`、`--comp-inverse-text-muted`、`--comp-inverse-border`、`--comp-inverse-border-subtle`（重点卡、`ListRow` 的 `alert` 行、`ActivityFeed` 的 `inverse` 面）。

### 3.4 间距、圆角、描边、阴影（`layout.css`）

- **间距**：4px 基准，`--space-1`（4）、`--space-2`（8）、`--space-3`（12）、`--space-4`（16）、`--space-5`（20）、`--space-6`（24）、`--space-8`（32）、`--space-10`（40），另有 `--space-7`（28）、`--space-12`（48）和半步 `--space-0-5`（2）、`--space-1-5`（6）。网格卡片间距用 `--space-2`，区块间距用 `--space-6`，页边距用 `--space-8`。
- **圆角**：

| Token | 取值 | 用途 |
|---|---|---|
| `--radius-xs` | `4px` | 复选框、图例色块 |
| `--radius-sm` | `6px` | 导航项、输入框、菜单项 |
| `--radius-md` | `8px` | 卡片、浮层、弹窗、Toast |
| `--radius-lg` | `10px` | 主内容区 |
| `--radius-full` | `9999px` | 按钮、筛选项、徽标、头像、进度条、甘特条 |

- **描边**：`--border-width-hair`（1px）用于分隔线和卡片浅描边；`--border-width-thin`（1.5px）用于按钮、头像、输入框和状态条；`--border-width-thick`（2px）用于区块标题下的墨线、强调卡描边和焦点环。
- **外壳与一屏尺寸**：`--shell-masthead-height`（52px）、`--shell-padding-x`（`--space-6`）、`--shell-padding-bottom`（`--space-5`）、`--shell-main-padding-y`（`--space-5`）、`--shell-main-padding-x`（`--space-6`），由它们自动计算 `--shell-vh-offset` 供所有桌面一屏页使用；另规划 `--page-min-height`（480px）与 `--gantt-row-height`（30px，甘特行与 `TaskBar[data-variant="gantt"]` 共用）。
- **阴影**：页面内不用阴影，层级靠底色区分。只有浮层用 `--shadow-float: 0 8px 24px rgba(17, 17, 17, 0.12)`，并配 1px 浅描边。

### 3.5 字体（`typography.css`）

- **字体族**：`--font-sans`：`"Archivo", "Noto Sans SC", "PingFang SC", "Microsoft YaHei", sans-serif`，全站统一，数字全局开 `tabular-nums`。不再使用等宽字体。
- **字重**：`--font-weight-regular`（400）、`--font-weight-medium`（500）、`--font-weight-semibold`（600）、`--font-weight-bold`（700）。`index.html` 加载 Archivo 与 Noto Sans SC 的 400/500/600/700。
- **字号**：

| Token | 取值 | 用途 |
|---|---|---|
| `--font-size-2xs` | `11px` | 标签、图例、坐标刻度 |
| `--font-size-xs` | `12px` | 次要文字、按钮、表格 |
| `--font-size-sm` | `13px` | 正文基准 |
| `--font-size-md` | `15px` | 任务名、卡片标题、区块标题 |
| `--font-size-lg` | `20px` | 页头数字旁的单位、抽屉小标题 |
| `--font-size-xl` | `30px` | 卡片内日期、抽屉标题 |
| `--font-size-2xl` | `40px` | 无 `figure` 页的中文页头标题（文档、成员、报表、协作） |
| `--font-size-figure` | `52px` | 区块计数、预测日期等次级大数字 |
| `--font-size-display-sm` | `72px` | 窄屏（`≤900px` 或高 `≤760px`）与 `compact` 页头数字 |
| `--font-size-display` | `92px` | 页头数字 |

- **行高**：`--line-height-solid`（0.9，大号数字）、`--line-height-none`（1，单行标签）、`--line-height-tight`（1.2，标题）、`--line-height-normal`（1.45，正文）、`--line-height-relaxed`（1.7，长文本）。
- **字距**：`--letter-spacing-display`（-4px，页头数字）、`--letter-spacing-figure`（-2px，次级大数字）、`--letter-spacing-snug`（-1px，30px 日期）、`--letter-spacing-normal`（0）、`--letter-spacing-wide`（0.5px，11px 标签）。

### 3.6 动效、层级、焦点

- **动效**：`--duration-fast`（120ms）、`--duration-normal`（240ms）、`--ease-standard`（`cubic-bezier(0.4, 0, 0.2, 1)`），只用于悬停、展开和抽屉滑入；`prefers-reduced-motion` 下关闭。
- **层级**：`--z-sticky`（10）、`--z-chrome`（20）、`--z-dropdown`（30）、`--z-backdrop`（39）、`--z-modal`（40）、`--z-floating`（45）、`--z-drag`（50）、`--z-toast`（60）。
- **焦点环**：`--focus-ring: 2px solid var(--color-accent)`，外偏移 2px，贴边元素内缩 -2px；只作用于 `:focus-visible`，不允许无替代地去掉 `outline`。

---

## 4. 页面布局

- **外壳**：顶栏高 `--shell-masthead-height`（52px；左侧 `MINITEAM` 字标、当前项目和期号，右侧周进度格、通知和账户）；左侧导航宽 184px，图标加文字，当前页为深绿圆角块白字；主内容区为 `--color-surface` 底、`--radius-lg` 圆角，内边距 `--shell-main-padding-y` / `--shell-main-padding-x`（20px 24px）。画布、导航、顶栏都是 `--color-bg`，没有边框。
- **页头**：概览、看板、时间线左侧是页头数字（`--font-size-display`，92px；窄屏/矮屏及 `compact` 档位 `--font-size-display-sm`，72px），其余页面是页面名称（`--font-size-2xl`，40px）；右侧最多两行短标签或一条数量构成条，底部对齐。页头下面是工具行（筛选、搜索、主按钮），主按钮靠右。
- **网格**：主内容用 12 列网格，卡片间距 `--space-2`。重点卡片占 5 列，次要卡片占 4 列，数字卡占 3 列。
- **一屏展示**：桌面端主页面统一通过 `calc(100vh - var(--shell-vh-offset))` 锁死一屏，超长区域在容器内局部滚动（`overflow-y: auto`）；SVG 图表用定位贴合网格分配的高度，不让固有宽高比撑高页面。
- **周视图与时间线**：左列任务名（180px），中间按天或按周的格子，右列头像（36px）；今天所在列用 `--color-accent-subtle` 底，今天线用深绿实线，计划完工线用墨色虚线，预测完工线用深绿虚线，线的标签写在图下方。

---

## 5. 基础组件（`src/components/ui/`，20 项）

统一从单包 `radix-ui` 具名导入；每个组件一个 CSS Module；变体和状态用 `data-variant`、`data-size`、`data-state`、`data-loading`、`data-invalid`、`data-tone` 和标准伪类驱动，不拼接状态 class。页面传入的 `className` 只能控制布局。

| 组件 | 底层 | 变体 / 尺寸 | 外观 |
|---|---|---|---|
| `Spinner` | `<span>` | `sm` / `md` / `lg` | 继承 `currentColor` 的圆环 |
| `Button` | `<button>` | `default` / `primary` / `danger` / `dashed` / `link`；`sm`(28) / `md`(32) / `lg`(40) / `icon` | 全部为胶囊形。`default` 透明底墨色描边；`primary` 深绿底白字；`danger` 透明底砖红字和描边；`dashed` 墨色虚线描边，用于“+ N 项”展开和新建；`link` 下划线文字 |
| `Input` | `<input>` | `underline` / `boxed`；`sm` / `md` | `underline` 墨色 1px 下划线，聚焦变 2px 深绿；`boxed` 白底 `--radius-sm` 浅描边。`type="date"` 外观与文本框一致 |
| `Textarea` | `<textarea>` | `underline` / `boxed` | 同 `Input` |
| `Checkbox` | `Checkbox` | 单尺寸 16px | `--radius-xs` 方框，选中为深绿底白勾 |
| `Switch` | `Switch` | `track` / `segmented` | `track` 为胶囊轨道加圆形滑块，开为深绿；`segmented` 为两格胶囊，选中格墨底白字 |
| `Select` | `Select` | `underline` | 同 `Input` 下划线；下拉面板为浮层样式 |
| `ToggleGroup` | `ToggleGroup` | `segmented` / `chips` | 一组胶囊，选中项墨底白字，未选中透明底墨色描边 |
| `Field` | 语义容器 | `horizontal` / `vertical` | 标签 `--font-size-xs` 灰字；必填星号墨色；错误文字砖红；自动关联 `htmlFor` / `aria-describedby` |
| `Avatar` | `<span>` | `sm`(24) / `md`(28) / `lg`(32)；`assigned` / `open` | 圆形，1.5px 实线（负责人）或虚线（未分配），内写姓氏；颜色继承 `currentColor`，在深色块上自动反白 |
| `Popover` | `Popover` | `padding="default" \| "none"` | 白底 `--radius-md`，1px 浅描边加 `--shadow-float` |
| `DropdownMenu` | `DropdownMenu` | 常规 / `danger` 项 | 浮层样式；悬停项 `--color-bg-subtle` 圆角底；危险项砖红字 |
| `Drawer` | `Dialog` | `md`(640) / `lg`(880) | 从右侧滑入，`--color-surface` 底；标题 `--font-size-xl`，下方 2px 墨线；右上角圆形关闭按钮；`--color-backdrop` 遮罩 |
| `AlertDialog` | `AlertDialog` | — | 居中，白底 `--radius-md`；默认焦点在“取消”；确认按钮用 `Button(danger)` |
| `Toast` | `Toast` | `neutral` / `danger` | 右下角白底卡片，`--radius-md` 加 `--shadow-float`；`danger` 左侧 2px 砖红竖条 |
| `Badge` | `<span>` | `solid` / `outline` / `muted` / `accent`；`sm` / `md` | 胶囊。`solid` 墨底白字；`outline` 墨色描边；`muted` 浅灰绿底灰字；`accent` 深绿底白字，只用于逾期天数、计划差值等需要注意的数值 |
| `Alert` | `<div>` | `inline` / `banner` × `info` / `warning` / `danger` | `info` 浅灰绿底；`warning` 深绿 2px 左竖条；`danger` 砖红字和左竖条 |
| `Tabs` | `Tabs` | — | 胶囊组，当前项墨底白字 |
| `Progress` | `Progress` | `bar` / `stack` / `segmented` / `dual` | `bar` 4px 细条加百分比，`tone="accent"` 时深绿填充、浅灰绿轨道；`stack` 数量构成条，段间留 2px，段宽按数量；`segmented` 按周的格子，当前周深绿描边；`dual` 时间（浅灰绿）与完成（深绿）两层 |
| `Separator` | `Separator` | `hair` / `rule` / `dashed` | `hair` 1px 浅线；`rule` 2px 墨线（区块标题下）；`dashed` 1px 虚线 |

不封装：`Tooltip`（用原生 `title`）、`DatePicker`（用 `Input[type="date"]`）、`Combobox`（用 `patterns/SearchDropdown`）、骨架屏（用 `Spinner` 或短句）。

### 必须覆盖的状态

| 组件 | 悬停 | 按下 | 聚焦 | 禁用 | 加载 | 校验失败 | 选中 / 展开 |
|---|---|---|---|---|---|---|---|
| `Button` | `default`/`dashed` 底变 `--color-bg-subtle`，`primary` 变 `--color-accent-hover` | 加深，不位移 | 焦点环 | 灰字灰描边，透明底 | `Spinner` 替换文字，宽度不变 | — | — |
| `Input` / `Textarea` / `Select` | 描边加深 | — | 深绿 2px 下划线或焦点环 | 灰字，点线下划线 | — | 下划线或描边变砖红，`aria-invalid` | `Select` 展开时箭头翻转 |
| `Checkbox` / `Switch` / `ToggleGroup` / `Tabs` | 底变 `--color-bg-subtle` | 加深 | 焦点环 | 灰字灰描边，关联标签一起变灰 | `Switch` 支持 | `Checkbox` 描边变砖红 | 见上表外观 |
| `Popover` / `DropdownMenu` | 菜单项圆角浅底 | — | 焦点环 | 菜单项灰字 | — | — | 触发器 `data-state="open"` 时描边加深 |
| `Drawer` / `AlertDialog` | — | — | 打开时焦点进入并锁定，关闭后回到触发器 | — | — | — | 滑入、淡入 |

---

## 6. 业务范式组件（`src/components/patterns/`）

被两个及以上模块使用的组合才放这里；只组合 `ui/` 和 `shared/`，不调接口、不读 `stores`，数据（含 `today`）由页面通过 props 传入。

| 组件 | 职责与外观 |
|---|---|
| `BrandMark` | `MINITEAM` 字标，`size="sm" \| "md"`，`tone="default" \| "inverse"` |
| `PageHeader` | 页头：`figure`（页头数字）、`unit?`（数字旁的短词）、`label?`（数字上方的小标签，如“计划”）、`aside?`（右侧短标签或数量构成条）、`meta?`（标题下一行信息，详情页用）、`actions?`（页头行右侧）、`toolbar?`（页头下方工具行）；没有 `figure` 时显示 `title`；`size="default" \| "compact"`（详情页用 `--font-size-display-sm`） |
| `Panel` | 区块：`count?`（大号计数）、`title`、`headerRight?`、`scrollable?`；`variant="plain" \| "card" \| "tint"`，分别为无底、白底卡片、浅灰绿底。标题下方 2px 墨线（`plain`）或无线（`card`、`tint`） |
| `HeroCard` | 重点卡：`tone="alert" \| "calm" \| "surface"`，分别为深绿实底白字、浅灰绿底、白底深绿 2px 描边；内容由页面组合 |
| `MetricStrip` | 数字格：每格一个标签和一个数值，可带 `Badge(accent)` 差值；格间用 1px 浅线分隔 |
| `TaskCard`（从 `features/tasks` 上收） | 任务卡：头像、任务名、`◆`、右侧日期（`--font-size-xl`），可选进度条、前置任务 `←`、逾期天数；外观按第 2.1 节 |
| `TaskBar` | 任务条，必传 `today`；`variant="full" \| "compact" \| "gantt"`；胶囊形，外观按第 2.1 节；保留 `data-taskbar-hit` |
| `Legend` | 图例：`items: { key, label, status? , swatch? }[]`，任务状态直接取第 3.3 节组件色 |
| `LoadBar` | 工时负载：`role="meter"`，4px 细条，上限处墨色短竖线，超出部分深绿 |
| `ListRow` | 跳转或选中的列表行：`leading?`（常放 `Avatar`）、`title`、`meta?`、`trailing?`；`tone="alert"` 时整行深绿反白 |
| `ActivityFeed` | 动态列表：头像、一句动作、时间；`surface="light" \| "inverse"` |
| `FormDrawer` | 表单抽屉外壳：标题、内容、底部“取消”和主按钮、提交错误 |
| `EmptyState` / `PageState` | 空态和页面级加载、无存档、出错、空，一句短句加可选按钮 |
| `ActionPopover` | 项目切换、期切换、通知等浮层外壳：标题行计数、可滚动列表、底部按钮 |
| `SearchDropdown` | 下拉搜索：`ui/Popover` + `ui/Input` + `ui/Spinner`，完整 `combobox` 键盘交互 |
| `ConfirmDialog` | 破坏性操作确认：标题写“动词 + 对象”，说明写后果，确认按钮写明动词 |
| `ToastHost` | 全局轻提示队列，`useToast()` 调用，4 秒消失 |

只在一个模块用到的组件留在各自 `features/<域>/` 或 `layout/` 里（如 `AppShell`、`SidebarNav`、`BurndownChart`、`GanttChart`、`WeekSchedule`、`AssigneePicker`、`MentionInput`、`FileDropzone`）。

---

## 7. 使用规则

**色彩**
- 每页深绿实色块只给当前位置和最需要处理的一件事；同一视图不出现两个深绿实底的重点卡。
- 页内切换的选中态用墨底白字，导航当前页用深绿，两者不混用。
- 砖红只用于表单错误和删除、归档等破坏性操作，不用于逾期和风险。
- 不引入其他色相；完成和一般信息用墨黑、灰色表达。

**文字**
- 按第 1、2.3 节写文字；新增页面先找第 2 节已有的画法，再决定是否需要文字。
- 不使用 `// WORD` 一类英文装饰标签，区块标题直接写中文短词。

**反馈**
- 短暂结果（已保存、导出成功、操作被拦截）用 `Toast`；需要用户修正的错误用行内提示（`Field` 错误文字加 `aria-invalid`，或页面内 `Alert` / `PageState`）。
- 破坏性操作用 `ConfirmDialog` 二次确认，不用 `window.confirm` / `window.alert`。

**交互与无障碍**
- 可点击元素一律用 `<button type="button">`、`<Link>` 或 `<a href>`，不给 `div`、`span`、`article` 单绑 `onClick`。
- 只靠图形表达的信息（头像、`◆`、状态色块、箭头）要有可读名称：头像带 `title` 和 `aria-label`（如“负责人 赵鹏”“建议 刘洋”），`◆` 带 `title="关键路径"`，状态条带 `aria-label`。
- 白字在深绿底、灰字在画布底都需满足 WCAG AA：`--color-text-muted` 在画布上约 5.9:1，白字在深绿上约 8.5:1，砖红在主内容区上约 6.3:1；虚线描边等图形与底色对比度不低于 3:1。

---

## 附录：样式目录与检查

```text
frontend/src/styles/
├── tokens/
│   ├── primitives.css   # 原始色板
│   ├── semantic.css     # 语义色
│   ├── components.css   # 组件色（任务状态）
│   ├── layout.css       # 间距、圆角、描边、阴影、层级、焦点环
│   ├── typography.css   # 字体、字号、字重、行高、字距
│   └── motion.css       # 动效
├── base.css             # Reset、body 排版、:focus-visible、.sr-only、reduced-motion
└── main.css             # 入口：tokens/*.css → base.css
```

- 提交前在 `frontend/` 运行 `pnpm check`（ESLint、Stylelint、CSS 行数、类型检查、knip）和 `pnpm build`，全部通过才提交。
- `.tsx` / `.ts` 单文件有效行数建议 ≤150、上限 250，单函数 ≤80；CSS 文件建议 ≤150、上限 250。
- `/dev/ui`（`src/dev/UiShowcasePage.tsx`，仅开发环境）展示全部基础组件和状态，组件有改动时同步更新。
