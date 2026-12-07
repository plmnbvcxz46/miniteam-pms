# 后端对接说明

给后端同学看。前端页面已全部接通接口，不再读假数据。后端按 `docs/api/openapi.yaml` 实现，不要照着假数据反推字段。本文说明哪些接口前端用到了、哪些没用、哪些前端自己算了、哪些需要先定设计。

## 一、安全：前端的过滤不是安全边界

前端 `src/state/access/` 和各页面的可见性过滤只负责界面显示，隐藏的按钮和页面，别人改请求照样能发。后端必须独立保证：

- 身份只认 JWT，不信请求里传的用户 id。
- 每个请求都校验“当前用户是否是这个项目的成员、有没有这项权限”。系统管理员所有项目都能进、所有权限都有。
- 列表接口在服务端过滤；单个资源（任务、文档、讨论）没权限返回 403。
- 往期（`/issues/{issueDate}` 的快照）和当前用同一套权限规则。
- 所有写接口自己校验权限和参数，不信任前端已经校验过。

## 二、前端已用到的接口（优先实现）

按“前端换数据来源就能用”的顺序，建议先做增删改查类：

1. 认证：`/auth/login`、`/auth/register`、`/auth/logout`、`/auth/me`、`/auth/password`（已做）
2. 项目和成员：`/projects`、`/projects/{id}`、归档、`/projects/{id}/members`、`/users/search`（已做）
3. 用户和设置：`/users`（含状态、重置密码）、`GET /roles`、`/configs`、`/logs`（已做）
4. 任务：`/projects/{id}/tasks`、`/tasks/{id}`、状态、位置、`/tasks/{id}/predecessors`、`/tasks/{id}/activities`、`DELETE /tasks/{id}`（只有项目经理和系统管理员能删，过去的期不能删，删除后其他任务的前置、后续里要去掉它）（已做，见第六节交接）
5. 讨论、文档、通知：`/discussions`、评论、`/documents`、定稿、版本下载、`/notifications`、`/projects/{id}/activities`（已做，见第八、九节交接）

每个接口的字段以 openapi 为准，前端 `types/` 里的类型和它对齐。

## 三、前端自己算了的数据（已全部换成接口）

任务优先级、关键路径、预测完工、总览、待办、统计报表、Excel 导出、往期快照，都已经由后端接口提供（任务模块、进度和报表模块），前端现算的替身和假数据已经删除。后端的计算放在纯函数里、有单元测试：`task/PriorityCalculator`、`task/CriticalPath`、`progress/ProgressCalculator`、`progress/ProgressForecast`、`report/ReportCalculator`，输入都是 `task/ProjectTaskSnapshot`（某一天的全部任务和依赖），所以实时接口和往期快照用的是同一份代码。

## 四、需要先定设计的事

### 往期快照

已定并做完（进度和报表模块）：
- 每天零点（`Asia/Shanghai`）给每个还没归档的项目存一份“昨天结束时”的原始数据，写进 `daily_issue`：`snapshot` 里是 `{tasks, dependencies, members}`，另外把头条、预测完工、延期天数存进各自的列。服务启动时会补一次昨天缺的（存的是启动那一刻的状态）。
- 读往期（`GET /issues/{issueDate}`）时不直接返回存下来的结果，而是用同一套计算类，按存档数据和那一天的日期重新算出 `overview`、`gantt`、`criticalPath`、`reports`、`tasks`、`members`，并按调用人的权限过滤。好处是不会把“只有项目经理看得到的任务”固化进别人的视图，也不用维护两份计算逻辑。
- 当前这一期（今天，已归档的项目是结束日期）不用存档，按实时数据算。服务没有跑过的日子没有存档，读它返回 404“这一期没有存档”，前端往期页面显示提示。
- 文档和讨论的原始数据也在 `StoredState` 里（`documents`、`discussions`，旧存档没有这两项按空算），读往期时分别用 `DocumentViews.asOf`、`DiscussionViews.asOf` 按那一天还原。

### 系统角色

已定：系统角色只有 `ADMIN` 系统管理员和 `USER` 普通用户，`V2__system_roles.sql` 已把种子改成这两个。项目经理、普通成员、测试人员是项目内的角色，存在 `project_member.project_role`，不属于系统角色。注册的账号默认是 `USER`。

### 缺陷、里程碑、数据字典

这三块不做了：接口、schema、表（`V4__drop_unused_modules.sql`）、`task.milestone_id`、`TaskCard`/`TaskDetail` 里的 `milestoneId`/`milestone` 都已删除，通知类型里也去掉了 `DEFECT`。角色只保留 `GET /roles`，不做新建、修改、删除和 `GET /permissions`。

## 五、暂不实现的接口

`openapi.yaml` 里这类接口在方法名上一行写了 `# 暂不实现：前端没有对应功能，之后按需补充`，一共 35 个：

- 里程碑全套
- 缺陷全套，以及 `/reports/defect-density`
- 字典 `/dicts` 全套
- 推荐指派 `/assign-suggestions` 和 `/apply`
- 角色的新建、修改、删除，`GET /permissions`
- 依赖的列表、新增，`DELETE /dependencies/{id}`（前端保存时走的是 `PUT /tasks/{id}/predecessors`）
- 恢复项目、删除项目
- 单独改进度、改负责人
- 成员的移除（修改角色岗位、改权限前端在用，已实现）
- 删除讨论、删除评论
- 文档的修改信息、删除（新建文档、上传新版本已实现）
- `GET /users/{userId}`

这些之后会按需补，先不用做。用 `grep -n "暂不实现" docs/api/openapi.yaml` 可以列出来。

## 六、任务模块交接（给做下一个模块的人）

> 这一节是任务模块留下的交接，当时“进度和报表”还没做。那个模块现在做完了，做了什么见第七节；下面的内容原样保留，当作规则和历史参考，其中“还在前端现算、要换成接口的东西”和“前端要一起做的事”两小节里的 1、2 两项已经完成。

任务模块把任务、看板、前置任务、任务动态、优先级、关键路径标记、成员负载做完了。下一个模块是**进度和报表**：甘特图、关键路径面板、总览、待办、优先级排名、统计报表、导出，顺带往期快照。下面是接着做需要知道的事。

### 已经有的东西，直接用

| 东西 | 位置 | 说明 |
|---|---|---|
| 关键路径（CPM） | `task/CriticalPath.java` | `CriticalPath.compute(nodes)` 输入任务 id、计划工期、前置 id，返回每个任务的 es/ef/ls/lf/slack 和总工期，slack 为 0 即关键。甘特图、`/critical-path`、预测完工都复用它，不要再写一份 |
| 优先级得分 | `task/PriorityCalculator.java` | 输入任务和系统参数，返回得分和高/中/低。`/priority-ranking`、`/todo` 直接用 |
| 工作日 | `task/WorkdayCalendar.java` | 加工作日、数工作日、逾期天数，周六日不算，没有法定节假日 |
| 依赖成环检查 | `task/DependencyGraph.java` | |
| 项目内权限 | `project/ProjectAccess` | 每个接口第一步 `require(projectId)`，同任务模块 |
| 一次取项目全部任务和依赖 | `TaskService.Snapshot`（私有类） | 把任务、依赖、关键路径、优先级一次算好。进度和报表模块要用时，把它抽成独立的类（比如 `task/ProjectTaskSnapshot`）再被 `TaskService` 和新模块共用，不要各算各的 |
| 看板可见范围 | `TaskService.visible` | 有“编辑任务”权限的看全部，其他人只看自己负责的和关键路径上的。总览、甘特图、待办等要用同一条规则 |
| 成员负载 | `report/service/WorkloadService`、`GET /projects/{id}/workload` | `weeklyHours` 目前和 `loadHours` 同一口径（未完成任务预估工时之和），做报表时如果要区分“本周”的工时，改这里和 `MemberVO` |

### 任务模块里已经定下的规则（做报表要对得上）

- 任务编号 `taskNo` 是项目内 `MAX+1`，和 `id` 不同。前端显示 `T-编号`，链接用 `id`。
- 已完成的任务 `critical` 为 false、优先级得分为 0（不参与评分）；`overdueDays` 已完成为 0，未完成是今天减去截止日。
- “今天”取项目当前所在的那一天：`IssueCalendar.effectiveDate(startDate, actualEnd, today)`，已归档项目停在结束日期。
- 状态变化的副作用：进入已完成记完成日、进度 100；离开已完成清完成日、进度 0；第一次离开待开始记实际开始；开始过的不能移回待开始（409）。待开始的任务到了计划开始日自动开始（`TaskService.autoStart`，规则在纯函数 `task/TaskAutoStart`）：前置都完成了进行中，否则阻塞，实际开始日记为计划开始日；`TaskAutoStartJob` 每天 00:05（零点存完往期快照之后）跑，启动时补跑，新建任务和改计划开始时也跑。
- 任务动态（`operation_log`，`targetType=TASK`）里状态变化的 `detail` 是“某某 把任务移到阻塞”，前端时间线用文案里有没有“阻塞”推算阻塞区间，**没有结构化的前后状态**。报表要统计阻塞时长、甘特图要画阻塞段时，建议在日志里加结构化字段（或另建状态变更表）再改前端 `getBlockedSpans`。
- 任务列表 `?detail=true` 返回 `TaskDetail`（`TaskCard` 的超集），前端靠它一次取完整任务表。任务多了以后再考虑分页。
- 预估工时 `estHours` 默认 `planDays × 8`，前端表单目前不让填，所有任务都是这个值，所以负载、燃尽图的“工时”口径现在等于工期×8。

### 还在前端现算、要换成接口的东西

| 前端位置 | 现在 | 换成 |
|---|---|---|
| `pages/timeline/utils.ts` 的 `computeCpm`、`getForecast`、时间线页 | 用任务表现算关键路径和预测 | `GET /gantt`、`GET /critical-path`。后端预测完工的算法文档里没写细，前端 `getForecast` 的口径是“关键路径上未完成任务里逾期最多的那个，把整体往后拖几个工作日”，先照这个做，和前端对得上再删前端 |
| `pages/overview/` 的 `utils.ts`、总览各面板 | 用任务表现算统计、头条、待办、成员排期、关键链 | `GET /overview`、`/todo`。**待办口径不一致**：前端取“逾期或今天到期”的任务，接口写的是“当前用户未完成任务按优先级得分排序”，做的时候和前端确认选哪个，改接口文档或改前端 |
| `pages/reports/derive.ts`、`utils/xlsx.ts` | 报表概况、燃尽、每周完成、工期偏差、预测、负载、Excel | `GET /reports/*`、`/reports/export` |
| 往期（`issue/IssueProvider`、各页面的 `isPast`） | 往期任务页**显示当前任务、只读**，不存快照；成员工时用 `data/issueMemberHours.ts` | 要做快照时见本文“四、往期快照”；做了之后前端把任务页往期改读 `GET /issues/{issueDate}` 的 `snapshot`，并删掉 `data/issueMemberHours.ts` |

### 前端要一起做的事（下个模块接通时）

1. 时间线、总览、报表改读新接口后，删掉 `computeCpm`、`getForecast`、`pages/overview/utils.ts` 里的现算、`pages/reports/derive.ts`，同步 `frontend/AGENTS.md` 的“前端替身”表。
2. 任务页往期的提示：现在往期只是把写操作禁用，页面上没有“显示的是当前数据”的提示，做快照前可以加一句，做了快照就不用了。
3. `TaskProvider` 现在一次取最多 100 条任务动态给时间线用，任务多、动态多时会被截断，换成结构化的阻塞数据后可以删。
4. 文档、讨论还没接，`TaskProvider` 里任务的 `documents` 仍由前端的文档假数据按 `taskId` 拼出来，“文档没定稿不能完成任务”也是前端本地检查；做文档模块时要把这条规则放到后端 `PUT /tasks/{id}/status`、`/position` 里，并让 `TaskDetail.documents`、`discussions` 返回真实数据（现在是空数组）。

### 开发库里的测试数据

联调时造的测试账号（`ptk` 开头）、测试项目（“任务联调…”）已经清掉。id=1 的“测试项目 App”里有一批演示任务（管理员是项目经理），文档、讨论的假数据里写死的任务 id（128 到 150）对不上这些真实任务，所以演示项目里从文档、讨论点进任务会回到看板，做文档和讨论模块时一起处理。

## 七、进度和报表模块交接（给做文档、讨论、协作模块的人）

进度和报表模块把甘特图、关键路径面板、总览、今日待办、优先级排名、统计报表、Excel 导出、往期列表和往期快照做完了，前端时间线、总览、报表三个页面和顶栏的往期切换都读真实接口。下面是后面的模块要知道的事。

### 已经有的东西，直接用

| 东西 | 位置 | 说明 |
|---|---|---|
| 某一天的任务快照 | `task/ProjectTaskSnapshot` | 输入“今天”、全部任务、依赖、系统参数，算好前置/后续、关键路径（CPM）、任务卡上的 `critical`、优先级。不读库。可见范围规则 `visibleTo` 也在这里 |
| 读库并交给计算类 | `progress/service/ProjectDataLoader` | `load(project)` 取项目现在的样子，`load(project, date)` 指定“今天”；`viewer(ctx)` 得到“谁在看” |
| 进度计算 | `progress/ProgressCalculator`、`ProgressForecast` | 甘特图、关键路径、总览、待办、优先级排名、预测完工 |
| 报表计算 | `report/ReportCalculator`、`ReportExport`、`XlsxWriter` | 概况、燃尽、每周完成、工期偏差、成员负载、Excel（`java.util.zip` 手写，没有加依赖） |
| 往期 | `progress/service/IssueSnapshotService` | 每日零点生成、启动补生成、列表、某一期。接口在 `IssueController` |

### 口径（前后端要对得上）

- **可见范围**：有“编辑任务”权限的看全部任务，其他人看自己负责的和关键路径上未完成的。统计数字、列表、报表里的数量都只算看得见的任务；关键路径和预测完工用项目全部任务算，不随可见范围变。
- **预测完工**：计划完成日 = 全部任务截止日的最大值（没有任务取项目计划结束日）；延期天数 = 未完成的关键路径任务里逾期最多的那个（逾期天数相同取编号小的）；预测完成日 = 计划完成日加延期天数个工作日。
- **关键路径标记有两种**：任务卡上的 `critical` 是“在关键路径上且没完成”；甘特图、关键路径面板的 `critical` 是总时差为 0，已完成的也算。
- **甘特图字母编号**：有排期（计划开始和截止日都有）的任务按计划开始日、任务编号排，A、B、…、Z、AA…；对所有人一样。没有排期的任务不在甘特图和关键路径面板里。
- **今日待办**：当前用户负责的未完成任务按优先级得分从高到低，得分相同先到期的在前，取系统参数 `priority.top_n` 条；`dueTag` 是逾期 / 今天 / 周几 / 下周几 / M月D日 / 无截止。
- **燃尽图**：以“项”为单位；实际 = 这一天结束时还没完成的任务数；计划 = 截止日在这一天之后的任务数；预测从今天剩余项数线性降到预测完成日。
- **工期偏差**：最近完成的 5 个，实际天数按日历天（含首尾）算。
- **总览的 `headline`**：先看关键路径上的逾期任务，再看逾期最久的；`title` 是整句话（逗号前后各一段）。
- **往期**：`GET /issues` 里当前这一期的头条是实时算的，过去的期用存档里的列。往期页面（任务看板、时间线、总览、报表、成员页）都读 `GET /issues/{issueDate}` 的 `snapshot`，只读。

### 还没做、后面的模块要接的

1. **讨论进快照**：文档已经进了快照（`StoredState.documents`，读往期时 `DocumentViews.asOf` 按日期还原，前端读 `snapshot.documents`）。`IssueSnapshotService.pages` 里的 `discussions` 现在还是空数组，往期的协作页前端还在从假数据里按时间筛。做讨论模块时把讨论的原始数据也加进 `StoredState`（存档格式向前兼容：读的时候忽略不认识的字段、缺的字段是空），前端改读 `snapshot.discussions`。
2. **任务详情里的讨论**：“文档没定稿不能完成任务”已经搬进后端（`TaskService.move` 返回 409），`TaskDetail.documents` 返回真实数据；`TaskDetail.discussions` 仍是空数组，要等讨论模块。
3. **阻塞区间**：时间线任务条的阻塞段仍靠任务动态文案里有没有“阻塞”推算（`getBlockedSpans`），`TaskProvider` 因此一次取 100 条任务动态。要精确就加结构化的状态变更记录，再改前端并删掉这次取动态。
4. **`ProjectSummaryVO.headline`**：项目列表里的 `headline` 仍是 null（避免列表接口给每个项目都读一遍任务）；顶栏的头条来自往期列表。
5. **成员页的 `weeklyHours`**：仍和 `loadHours` 同一口径（未完成任务预估工时之和），要区分“本周”的工时要同时改 `WorkloadService`、`ReportCalculator.workload`、`MemberVO`。

### 注意

- 没存档的日子（项目开始后服务没有跑过零点）读往期是 404。开发库里除了刚做这个模块之后的日子，之前的期都没有存档；id=1 的“测试项目 App”补了几期演示用的存档。
- 启动补生成会给开发库里所有进行中的项目写一份“昨天”的存档（只写缺的），这是正常的。
- 存档的 JSON 直接序列化了 `Task`、`TaskDependency`、`ProjectMember` 这几个实体：以后给它们**删字段或改字段类型**会让旧存档读不出来（新增字段没事，读的时候缺的是 null，未知字段会被忽略）。要改，先想好怎么迁移旧存档。

## 八、文档模块交接（给做讨论、通知模块的人）

文档模块（PR #27）把文档的列表、详情、上传新文档、传新版本、定稿、下载做完了，前端文档页和任务详情里的文档都读真实接口。剩下的是**讨论 + 通知**（团队协作页、顶栏通知铃铛、任务详情里的讨论），做完后接口文档里有前端页面的模块就全部接通了；缺陷、里程碑、字典、推荐指派前端没有页面，保持“暂不实现”。

### 已经有的东西，直接用

| 东西 | 位置 | 说明 |
|---|---|---|
| 文件存取 | `common/storage/FileStorage`、`S3FileStorage` | 业务代码只用接口，背后是 S3 协议的对象存储（线上是服务器本机的 MinIO），换阿里云 OSS、腾讯 COS 只改 `OSS_*` 环境变量。讨论里如果要传附件也用它 |
| 文档展示口径 | `document/DocumentViews` | 纯函数：逾期天数、绑定任务的截止日、按日期还原（`asOf`）。往期快照和实时接口共用 |
| 文档读取 | `document/service/DocumentService.loadAll(projectId)` | 全部文档带全部版本（新的在前），往期存档用 |
| 文档引用 | `DocumentBriefVO`（任务详情）、接口里的 `DocumentRef`（评论里 @文档） | 评论返回的 `documents` 可以直接用 `DocumentMapper.findById` 取出文档再转 |
| 项目权限、操作日志 | `ProjectAccess.require`、`OperationLogService.record` | 和其他模块一样；文档的 `EDIT_DOC` 权限管上传、传版本、定稿，不管讨论 |

### 口径（前后端要对得上）

- **版本号**：新文档第一版 `v0.1`，之后次版本号加 1（`DocumentVersionNo`）；上传时也可以自己传，必须是 `v主.次` 且不重复。
- **定稿**：单向，不能改回修订中（409）；已定稿的不能再传新版本（409）；还没传过文件的不能定稿。
- **文档和任务**：任务有没定稿的文档时不能移到“已完成”（`TaskService.move`，409，提示写明是哪份文档）；已完成的任务不能再挂新文档；绑定了任务的文档，截止日用任务的截止日，逾期天数 = 没定稿且过了截止日的天数。
- **可见范围**：文档对项目成员都可见，不像任务按负责人和关键路径过滤。
- **往期**：存档里的文档是“存档那一刻”的原始数据（含版本元数据，不含文件内容），读往期时按日期过滤：只留那天以前的版本，最新版本取其中最新，定稿时间在那天之后的算修订中，第一个版本还没传的文档不出现。旧存档没有这一项，按没有文档算。
- **下载**：后端校验项目成员身份后从对象存储读出文件再返回，不发预签名链接，桶是私有的。

### 还没做、讨论 + 通知要接的

1. **讨论进快照**：`IssueSnapshotService.pages` 里的 `discussions` 现在是空数组，往期的协作页前端还在按时间从假数据里筛。把讨论和评论的原始数据加进 `StoredState`（和文档一样，缺这一项按空处理），前端改读 `snapshot.discussions`。
2. **`TaskDetail.discussions`**：任务详情里的讨论简要信息现在返回空数组（`TaskService.detail`），要等讨论模块。
3. **评论里 @文档**：表 `comment` 只有 `mentions`（@人的 id 数组），**没有存 @了哪些文档的列**，要新写 Flyway 脚本（新序号，不能改 V1、V2）加一列 JSON 或建关联表。`DiscussionCreate.documentIds`、`CommentCreate.documentIds` 要校验文档属于这个任务（接口文档里写了）。
4. **通知**：表 `notification` 已有；前端铃铛现在是本地假数据（`layout/Shell.tsx`、`data/global.ts`）。接口文档里 `GET /notifications/unread-count` 和 `PUT /notifications/read-all` 标了“暂不实现”，但前端铃铛在用未读数和全部已读，**要补实现并改文档**。通知类型有 ASSIGN、MENTION、DELAY、DEFECT、SYSTEM，生成点：@人（讨论模块）、指派任务（任务模块）、逾期（可以放定时任务）。
5. **删假数据**：`frontend/src/data/documents.ts` 现在只剩讨论页在用（`pages/collab/utils.ts` 取文档所属任务），`data/collab.ts` 是讨论的假数据，讨论接通后一起删；`MentionInput` 里 @文档 的候选要改读 `DocumentProvider` 的真实文档。
6. **同一个文档页的小限制**：文档的截止日取自任务，任务改了截止日后文档页要刷新才更新（`DocumentProvider` 不监听任务表）。

### 服务器和环境（合并 PR #27 前后要知道的）

- **对象存储**：服务器上的 MinIO 是**从源码在本机交叉编译**后装上的（官网不再提供社区版二进制，服务器连不上 GitHub）。布局和备份见 `docs/deploy-oss.md`。桶 `app`（线上）、`app-dev`（开发，全组共用），各有一个只能访问自己桶的用户，密钥在服务器 `/root/minio-keys.txt`。
- **环境变量**：`/opt/app/app.env` 里已经加了 `OSS_ENDPOINT`、`OSS_BUCKET`、`OSS_ACCESS_KEY`、`OSS_SECRET_KEY`（线上桶）。**nginx 还要加 `client_max_body_size 25m;`**，默认 1MB，不加上传返回 413，这条要组长做。
- **本机开发连开发桶**：MinIO 只监听服务器本机，用 SSH 隧道 `ssh -N -L 9000:127.0.0.1:9000 aliyun`，再在 `backend/application-local.yaml` 里写 `app.storage.access-key`、`secret-key`（`app-dev-user` 的密钥，向组长要）。
- **开发库和开发桶是配套的**：清理联调数据时要同时删库里的行和桶里的对象（`mc rm --recursive --force pms/app-dev/<项目id>/`）。
- **docker 自部署包**：另开 PR（compose + Dockerfile + `.env.example`），线上服务器保持原生部署（MySQL 是 apt 安装的，后端 systemd 托管）；`application.yaml` 里 `DB_URL` 的默认值指向我们的开发库，compose 里必须显式设置。

### 联调脚本的坑（Windows）

- Python 的 `urllib` 要关代理，上传用手拼的 multipart（`filename` 里的中文要 UTF-8）；URL 里的中文要 `urllib.parse.quote`。
- 缺少 `file` 部分、文件超过 20MB 原来会返回 500，现在 `GlobalExceptionHandler` 返回 400。
- 测试往期快照里的文档：把 `document_version.created_at` 改到前几天，再重启后端让启动补生成给“昨天”存档（已归档的项目不会生成，测试项目别归档）。

## 九、讨论和通知模块交接（做完了，给以后改它们的人）

讨论、评论、通知（含未读数、全部已读）、往期快照里的讨论、任务详情里的讨论简要信息都做完了，前端协作页和铃铛读真实接口。到这里 openapi 里前端有页面的模块全部接通，剩下的“暂不实现”都是前端没有页面的功能。

### 后端放在哪

| 东西 | 位置 | 说明 |
|---|---|---|
| 讨论、评论 | `collab/service/DiscussionService`、`DiscussionController` | 项目成员都能看、发起、回复（没有单独的权限位）；归档的项目只读（409）；每次发起、回复记一条操作日志（`targetType=DISCUSSION`，动作 `CREATE`、`COMMENT`，文案里 `<b>标题</b>` 前端会加粗），协作页右边的动态栏读的就是它 |
| 展示口径 | `collab/DiscussionViews` | 纯函数：列表项、详情、按日期还原（`asOf`，评论数和最后评论时间按留下的评论重算）、按任务分组。实时接口和往期快照共用 |
| 通知 | `collab/service/NotificationService`、`NotificationController` | `send(...)` 给别的模块发通知（失败只打印，不影响业务）；读、标已读只能动自己的（别人的 404）；列表跨项目 |
| 逾期通知 | `collab/service/OverdueNoticeJob` | 每天 9 点（`Asia/Shanghai`）给每个有逾期任务的负责人发一条汇总（一个项目一条，今天发过不重发），类型 `DELAY` |
| 表 | `V3__comment_documents.sql` | `comment` 加了 `documents` JSON 列（@ 的文档 ID，和 `mentions` 并列），类型转换用 `common/mybatis/JsonLongListTypeHandler` |

### 规则

- **@**：`mentionIds` 必须是项目成员（最多 20 个，重复的去掉）；`documentIds` 必须属于讨论所属的任务，没有关联任务的讨论不能 @ 文档（都是 400）。被 @ 的人（不含自己）收到 `MENTION` 通知，`link` 是 `/collab?discussionId=&commentId=`。
- **指派**：新建任务、改负责人时给新负责人发 `ASSIGN` 通知（自己指派给自己不发），`link` 是 `/board/task?id=`。生成点在 `TaskService.notifyAssign`。
- **往期**：`snapshot.discussions` 是 `DiscussionDetail` 数组（含评论），只留那天以前发起的讨论和写下的评论；关联任务的状态、逾期天数按那一天的任务算。动态（`/activities`）只增不改，前端过去的期按日期筛，不放进快照。
- **任务详情**：`TaskDetail.discussions` 是挂在任务上的讨论简要信息（最近有回复的在前）。`TaskService.Links` 把文档和讨论的简要信息一起带进 `detail(...)`，往期快照用同一个。
- **通知跨项目**：铃铛显示所有项目的通知，点进别的项目的通知时前端先切项目再跳转。
- 没有通知的系统类型（`SYSTEM`）的生成点：系统通知暂时没人发。

### 前端

`pages/collab/CollabPage.tsx` 读 `useCollabData`（讨论、动态），写完重新取；`layout/useNotifications.ts` 每分钟取一次通知；`data/collab.ts`、`data/documents.ts` 和 `data/global.ts` 里的 `notifications` 假数据已删，`isDemoProject` 一并删掉（不再有只有演示项目才有内容的页面）。

### 还可以做的（没人要求，没做）

- 评论、讨论的删除（接口标了“暂不实现”）；讨论的“已读/未读”红点。
- 通知现在靠每分钟轮询，没有推送；通知列表只取最近 30 条，更早的看不到（没有“更多”）。
- 讨论列表和详情现在是“列表 + 逐个取详情”，讨论上百条时要加分页或懒加载详情。
- 逾期通知按“项目内的逾期任务”汇总，没有区分刚逾期和一直逾期。
