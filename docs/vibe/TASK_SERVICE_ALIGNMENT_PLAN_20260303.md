# Task 服务对齐实施计划（基于 Yuxi-Know Python 全链路）

## 1. 结论先行

基于对 Python 实现的完整观察，Task 在知识库链路中并非仅“记录状态”，而是承担：
- 任务入队与执行（内置 worker）
- 进度/消息/结果持续回写
- 可取消与终态管理
- 服务重启后的任务状态收敛

因此 Java 下一步应优先补齐 task 的“执行能力闭环”，而不只是 create/get/list/cancel 的接口层。

---

## 2. Python 实现要点（对齐基线）

### 2.1 入口与生命周期
- API：`/api/tasks`（list/get/cancel/delete）
- 应用启动：`tasker.start()`
- 应用关闭：`tasker.shutdown()`
- 任务持久化：`tasks` 表（payload/result/error/progress/status/started_at/completed_at/cancel_requested）

### 2.2 任务执行模型
- `tasker.enqueue(...)` 仅负责落库+入内存队列
- worker 异步消费队列，执行协程
- 执行过程中通过 `TaskContext` 回写：
  - `set_progress`
  - `set_message`
  - `set_result`
  - `raise_if_cancelled`

### 2.3 状态机语义（Python）
- 初始：`pending`
- 执行中：`running`
- 终态：`success | failed | cancelled`
- 取消策略：`cancel_requested=true`，worker 在执行前与执行中检查
- 重启收敛：启动时把未终态任务标记为失败，避免悬挂

### 2.4 与知识库的协作方式
- 文档入口不会直接阻塞执行，返回 `task_id`
- task 中执行三阶段：
  1) add_file_record（uploaded）
  2) parse_file（parsing -> parsed / error_parsing）
  3) index_file（indexing -> indexed / error_indexing，可选）
- 每阶段可局部失败，最终聚合 items 结果和失败计数

---

## 3. Java 当前现状（与 Python 差异）

### 3.1 已有能力
- task-service 具备：create/get/list/cancel/delete/retry/updateStatus
- task-service 具备：任务表、超时扫描、Redis 队列写入
- knowledge-service 的 `files/process` 已通过 Dubbo 调用 task-service 创建任务

### 3.2 关键缺口
- 缺少实际 worker 消费执行器（当前仅入 Redis 队列，无文档解析/入库执行闭环）
- 缺少与 knowledge-service 的“任务执行回调协议”或共享执行模块
- 缺少 Python 同级别的阶段进度与局部失败聚合语义
- `files/process` 对 task-service 可用性强依赖，provider 缺失即 500
- 取消逻辑存在实现瑕疵（更新状态后再判断 pending，导致无法正确从队列移除）

---

## 4. 目标架构（建议）

采用“Task 负责编排，Knowledge 负责具体文档处理”的分层：

- task-service：
  - 负责任务生命周期与调度
  - 负责状态/进度/取消/重试/超时
  - 通过 Dubbo 调用 knowledge-service 的执行接口（parse/index）

- knowledge-service：
  - 提供幂等的文档执行原子接口
  - 返回阶段结果（成功/失败原因/chunk_count）

这样既保留服务边界，也避免把知识处理逻辑搬进 task-service。

---

## 5. 分阶段实施计划（新版）

## Phase A（P0）— 打通最小可运行闭环（优先）

目标：让 `POST /api/knowledge/files/process` 在本地与联调环境稳定可用。

任务：
1. 在 task-service 新增 worker（定时拉取 Redis ZSET 或独立消费线程池）
2. 定义任务类型执行器：至少支持 `document_parse`
3. 执行器流程：
   - pending -> running
   - 调 knowledge-service 执行 parse/index 原子步骤
   - 持续 updateTaskStatus(progress/message)
   - 终态写入 result/error
4. 修复 cancel 逻辑中队列移除判断顺序问题

验收：
- 调用 `files/process` 返回 task_id 后，任务能自动进入终态
- `/api/tasks/{id}` 能看到进度变化与最终结果
- 无 task provider 时给出可观测降级错误，不出现静默悬挂

## Phase B（P1）— 对齐 Python 阶段语义

目标：对齐 Python 的三阶段任务行为与可观测性。

任务：
1. 统一任务类型：`knowledge_ingest / knowledge_parse / knowledge_index`
2. 支持阶段进度模板（如 5%~30%~60%~100%）
3. 支持 items 级别结果聚合（每个 file_id 的 status/error/chunk_count）
4. 对齐文件状态流转：
   - uploaded -> parsing -> parsed / error_parsing
   - parsed -> indexing -> indexed / error_indexing

验收：
- 一次批量任务可部分成功，最终 result 含 items 明细
- 前端可用统一任务详情展示阶段与失败原因

## Phase C（P2）— 取消/重试/超时/恢复增强

目标：达到可生产运行的任务韧性。

任务：
1. 引入 cancel_requested 语义（不仅是直接改 cancelled）
2. worker 在关键阶段检查取消并安全退出
3. 重启恢复策略：
   - running/pending 非终态任务在启动时收敛（failed 或 requeue，二选一并文档化）
4. 重试策略：按 task_type 配置 max_retries 与退避
5. 超时策略：按任务类型配置 timeout

验收：
- 强制重启后无“永远 running”任务
- cancel/retry 行为可预测，状态迁移合法

## Phase D（P3）— 可观测与运维能力

目标：方便排障与容量管理。

任务：
1. 增加任务指标：队列长度、运行中数、失败率、平均耗时
2. 增加任务日志关联键：task_id/db_id/file_id
3. 增加管理接口：按类型/时间窗口筛选、失败重放

验收：
- 能快速定位“某文件为什么失败”
- 能做失败任务批量重放与审计

---

## 6. 接口与数据模型对齐建议

## 6.1 任务状态枚举（统一）
- `pending`
- `running`
- `success`
- `failed`
- `cancelled`

## 6.2 任务结果结构（建议）
- 顶层：`db_id / submitted / failed / summary`
- 明细：`items[]`，每项至少含：
  - `file_id`
  - `status`
  - `stage`（parse/index）
  - `error`（可空）
  - `chunk_count`（可空）

## 6.3 关键幂等约束
- 同 file_id + 同阶段重复提交应可安全重试
- 索引前先清理旧 chunks（re-index 语义）

---

## 7. 执行优先级建议（与你当前进度匹配）

1. 先做 Phase A（必须）：让 Java task 真正执行起来
2. 再做 Phase B（高价值）：对齐 Python 的阶段化体验
3. 然后做 Phase C（稳定性）：取消/恢复/重试闭环
4. 最后做 Phase D（运维）：指标与治理

> 建议本周目标：完成 Phase A + B 的最小版本，再回归你们已通过的 Graph 编排链路做联合冒烟。

---

## 8. 当前执行进展（2026-03-03）

### 已完成（P0-第一步）
- `task-service` 新增 Redis 队列消费 worker：
  - 文件：`task-service/src/main/java/com/yuxi/taskservice/service/TaskQueueWorker.java`
  - 能从 `task:queue` 拉取 pending 任务并执行
  - 已接入 `document_parse` 执行分支
- `task-service` 新增 `RestTemplate` 配置：
  - 文件：`task-service/src/main/java/com/yuxi/taskservice/config/RestTemplateConfig.java`
- 修复取消逻辑中的队列移除判断顺序问题：
  - 文件：`task-service/src/main/java/com/yuxi/taskservice/service/TaskService.java`
  - 由“变更后判断”改为“基于取消前状态判断”
- 新增 worker 运行配置：
  - 文件：`task-service/src/main/resources/application.yml`
  - 配置项：
    - `task.executor.enabled`
    - `task.executor.poll-delay-ms`
    - `task.executor.batch-size`
    - `task.executor.knowledge-base-url`

### 编译验证
- 命令：`mvn -pl task-service -am -DskipTests compile`
- 结果：`BUILD SUCCESS`

### 下一步
- 在联调环境启动 `task-service + knowledge-service`，验证 `files/process` 任务状态可从 `pending -> running -> completed/failed` 自动流转。
- 根据联调结果补齐 `knowledge_parse/knowledge_index` 分支与结果结构。

### 本轮新增进展（继续执行）
- 修复 `task-service` 启动阻塞问题：
  - `Task` 实体主键注解从 `org.springframework.data.annotation.Id` 修正为 `jakarta.persistence.Id`
  - 修复后 `task-service` 可正常启动
- 扩展 worker 任务类型支持：
  - 已新增 `knowledge_parse` 分支
  - 已新增 `knowledge_index` 分支
  - 两者统一复用批量执行与结果校验流程（读取 `failed` 计数判定终态）

### 当前联调阻塞（本地环境）
- `knowledge-service /api/knowledge/files/process` 当前走 Dubbo 调 `com.yuxi.api.task.TaskService` 创建任务。
- 在本地关闭 nacos discovery/config 的模式下，`knowledge-service` 无法从注册中心发现 task provider，返回：
  - `No provider available ... for service com.yuxi.api.task.TaskService`

### 处理建议
- 方案 A（推荐用于联调）：启动可用 nacos 并让 `knowledge-service` 与 `task-service` 走正常 Dubbo 注册发现。
- 方案 B（本地无 nacos 快速验证）：在 `knowledge-service` 增加“Dubbo 调用失败时的本地降级路径”（例如走兼容 index/parse 直执行），用于开发环境。

### 方案 A 执行结果（2026-03-03）
- 已按方案 A 完成联调验证，`files/process` 状态流转打通：
  - `DB_ID=3e31124774264a648dccd3143034fcc9`
  - `FILE_ID=726a20d7188d4895acddf2cb6a0d7821`
  - `TASK_ID=ae4fc94a33784a7fb2d7182e126e8474`
  - 轮询结果：`STATUS=completed`、`PROGRESS=100`、`MSG=Document parse completed`

### 本次关键修复
- `knowledge-service` Dubbo consumer 与 `task-service` provider 分组不一致导致 provider 不可发现。
  - 修复文件：`knowledge-service/src/main/java/com/yuxi/knowledgeservice/service/DocumentFileService.java`
  - 修复内容：`@DubboReference(check = false)` -> `@DubboReference(check = false, group = "yuxi-know", version = "1.0.0")`

### 备注
- 冒烟脚本清理步骤已切换为兼容删除接口，避免 `dbId` query 参数绑定差异引发误报。

### 下一步执行结果（2026-03-03）
- 已继续推进 Phase B 的“任务类型统一”子项：
  - `TaskQueueWorker` 新增 `knowledge_ingest` 执行分支
  - `knowledge_parse/knowledge_index/knowledge_ingest` 三类任务均可被 worker 消费执行
- 任务类型专项冒烟（`scripts/smoke-task-types.ps1`）通过：
  - `knowledge_index`：`INDEX_TASK_FINAL=completed`
  - `knowledge_ingest`：`INGEST_TASK_FINAL=completed`
  - 清理结果：`FILE_CLEANUP=OK`、`DB_CLEANUP=OK`

### 阶段状态更新
- Phase A（P0）：已完成并联调通过。
- Phase B（P1）：已完成“任务类型统一”的核心执行链路，待补“阶段进度模板标准化 + items 结果结构规范化”。

### 本轮继续执行（2026-03-03，P1 收口）
- 已在 `TaskQueueWorker` 完成阶段进度文案标准化：
  - 启动：`[initializing] ...`
  - 执行：`[executing] ...`
  - 校验：`[validating] ...`
  - 终态：`[completed] ...` / `[failed] ...`
- 已完成任务结果结构标准化（对齐 `items[]` 明细语义）：
  - 新增标准化输出字段：`task_type/success/total/succeeded/failed/items`
  - `items[]` 每项统一包含：`file_id/status/stage/error/chunk_count`
  - 适配 `document_parse/knowledge_parse/knowledge_index/knowledge_ingest`
- 验证结果：
  - `mvn -pl task-service clean compile -DskipTests`：`BUILD SUCCESS`
  - 任务类型冒烟脚本仍通过（`index/ingest` 均 `completed`）

### 阶段状态（最新）
- Phase A（P0）：完成。
- Phase B（P1）：核心执行链路 + 进度模板 + result schema 已完成；待与运行中的 `task-service` 进程重启后做一次在线回归确认。

### P2 启动执行结果（2026-03-03）
- 已落地 `cancel_requested` 语义（非直接取消）：
  - `Task` 新增 `cancelRequested` 字段并持久化（默认 `false`）
  - `cancelTask` 行为调整：
    - `pending`：立即转 `cancelled` 并出队
    - `running`：仅置 `cancelRequested=true`，由 worker 协作收敛到 `cancelled`
- worker 已新增关键阶段取消检查：
  - 执行前检查（调度前/分发前）
  - 执行中检查（远程调用前后）
  - 取消后防护：不再被后续 progress/failed 回写覆盖
- DTO/接口可观测性已补齐：
  - `TaskStatusDto` 与 `yuxi-api TaskInfo` 新增 `cancelRequested`
  - Dubbo 映射已透传该字段

### P2 取消专项回归（通过）
- 场景 1（pending 立即取消）：
  - `PENDING_TASK_ID=f4e0fb65f2074886990d6383b93d0a16`
  - 结果：`STATUS=cancelled`，`CANCEL_REQ=True`
- 场景 2（running 取消请求）：
  - `RUNNING_TASK_ID=0db420ce05054e49ac3e430558bf1be9`
  - 过程：先进入 `running`，后发送 cancel
  - 结果：`STATUS=cancelled`，`CANCEL_REQ=True`，消息显示协作取消收敛

### 阶段状态（P2-当前）
- Phase C（P2）：已完成第 1/2 子项（`cancel_requested` + worker 协作取消检查）。
- 下一步建议：继续实现“重启恢复策略（pending/running 启动收敛）”。

### P2 第二步执行结果（2026-03-03）
- 已实现启动收敛策略（`ApplicationReadyEvent`）：
  - 扫描 `pending/running` 非终态任务并收敛为终态
  - 策略：
    - `cancelRequested=true` -> `cancelled`
    - 其他 -> `failed`
  - 收敛时统一写入 `completedAt/progress=100/message/error`，并从队列移除
- 实现位置：
  - `task-service/src/main/java/com/yuxi/taskservice/service/TaskService.java`
  - `task-service/src/main/java/com/yuxi/taskservice/repository/TaskRepository.java`

### P2 启动收敛回归（通过）
- 构造用例：手动将任务置为 `running`
  - `RECOVERY_TASK_ID=f916ee2c7da64354abb058dc6a7afc0d`
  - 重启前：`STATUS=running`，`PROGRESS=42`
- 重启后结果：
  - `STATUS=failed`
  - `PROGRESS=100`
  - `MSG=[failed] Task recovered on startup from non-terminal state`
  - `ERROR=Task recovered on startup from stale status: running`

### 阶段状态（P2-最新）
- Phase C（P2）：已完成 3/5 子项（取消语义、worker 取消检查、启动收敛）。
- 后续待做：重试退避策略、任务类型化超时策略。

### P2 第三步执行结果（2026-03-03）
- 已实现按任务类型的重试策略（`max_retries + 指数退避`）：
  - `TaskService#createTask` 按 `taskType` 初始化 `maxRetries`
  - `TaskService#retryTask` 按 `taskType` 计算退避秒数并延迟入队
  - 退避公式：`base_backoff * 2^(attempt-1)`，并设置上限（300s）
- 队列调度能力升级为“到期时间驱动”：
  - Redis ZSET score 从“priority”改为“schedule timestamp(ms)”
  - worker 仅消费到期任务（未到期任务保留在队列）

### P2 重试退避回归（通过）
- 验证任务：`RETRY_TEST_TASK_ID=80bb7304e36c4192bc775c4e95b1675d`（故意失败类型）
- 关键观测：
  - 重试后立即：`STATUS=pending`，`MSG=[retrying] Retry #1 scheduled in 2s`
  - 1 秒后：仍为 `pending`（未提前执行）
  - 4 秒后：任务再次执行并进入终态（本用例为 `failed`）

### 阶段状态（P2-当前）
- Phase C（P2）：已完成 4/5 子项（取消语义、取消检查、启动收敛、重试退避）。
- 剩余：任务类型化超时策略（将 timeout 配置按 `taskType` 下沉并回归验证）。

### P2 第四步执行结果（2026-03-03）
- 已完成任务类型化超时策略：
  - `TaskService#createTask` 按 `taskType` 下沉设置 `timeoutSeconds`
  - 超时扫描改为可配置间隔：`task.timeout.scan-interval-ms`
  - 新增配置分层：
    - `task.timeout.defaultSeconds`
    - `task.timeout.by-type.document_parse`
    - `task.timeout.by-type.knowledge_parse`
    - `task.timeout.by-type.knowledge_index`
    - `task.timeout.by-type.knowledge_ingest`
- 同时修复超时扫描根因：
  - 原逻辑按 `defaultTimeout` 预过滤，导致“小于默认超时”的任务类型可能扫不到
  - 现改为按“最小配置超时窗口”预过滤，再按任务自身 `timeoutSeconds` 精确判定

### P2 超时策略回归（通过）
- 回归环境：`worker=false`，扫描间隔 `3s`，`document_parse timeout=4s`
- 验证任务：`TIMEOUT_TEST_TASK_ID_3=f09880b186a645b39e4dd76463e62164`
- 结果：约第 4 秒转为 `failed`，并写入 `ERROR=Task timed out after 4 seconds`

### 阶段状态（P2-完成）
- Phase C（P2）：5/5 子项全部完成。
- 已覆盖：取消语义、worker 协作取消、启动收敛、重试退避、任务类型化超时。

### Phase D 启动进展（2026-03-03）
- 已完成第一批可观测指标落地（P3-任务 1）：
  - 队列长度：`task.queue.depth`
  - 运行中任务数：`task.running.count`
  - 失败率：`task.failed.rate`
  - 平均耗时（秒）：`task.duration.avg.seconds`
- 新增聚合接口：`GET /api/tasks/stats/metrics`
  - 返回：`queueDepth/runningCount/failedRate/avgDurationSeconds`

### Phase D 指标回归（通过）
- 编译：`mvn -pl task-service -am -DskipTests compile` -> `BUILD SUCCESS`
- 接口：`GET /api/tasks/stats/metrics` 返回成功（示例）：
  - `failedRate=0.5`
  - `runningCount=0`
  - `queueDepth=0`
  - `avgDurationSeconds=38.173...`

### 阶段状态（P3-当前）
- Phase D（P3）：已完成 1/3 子项（核心指标）。
- 下一步建议：补齐日志关联键（task_id/db_id/file_id）并新增失败任务筛选/重放管理接口。

### Phase D 第二步执行结果（2026-03-04）
- 已完成日志关联键补齐（`task_id/db_id/file_id`）：
  - `TaskService`：create/cancel/retry/update/timeout/recover 关键日志统一键名
  - `TaskQueueWorker`：parse/index/ingest 执行与失败日志补齐关联键
- 已完成失败任务管理接口（P3-任务 3 的最小版本）：
  - `GET /api/tasks/admin/failed`：按 `taskType/hours` 筛选失败任务（分页）
  - `POST /api/tasks/admin/replay-failed`：按筛选条件批量重放失败任务

### Phase D 管理接口回归（通过）
- `GET /api/tasks/admin/failed?page=1&pageSize=5&hours=24`：返回失败任务分页成功
- `POST /api/tasks/admin/replay-failed?taskType=unsupported_retry_probe&hours=24&limit=3`：
  - `selected=2`
  - `succeeded=2`
  - `failed=0`

### 阶段状态（P3-最新）
- Phase D（P3）：已完成 2/3 子项（核心指标 + 关联日志 + 失败任务筛选/重放管理接口）。
- 剩余：增强审计信息与批量重放治理能力（如 dry-run/原因分类/重放结果留痕）。

### Phase D 第三步执行结果（2026-03-04）
- 已完成失败任务重放治理增强（P3 最后一项）：
  - `POST /api/tasks/admin/replay-failed` 新增 `dryRun` 参数：
    - `dryRun=true` 时仅做候选预演，不执行实际重试
    - 返回 `eligible/skipped` 与 `reasonSummary`（原因分类）
  - 新增重放审计留痕表：`task_schema.task_replay_audits`
    - 每次重放（含 dry-run）都会持久化审计记录
    - 审计信息包含：筛选条件、候选任务、重放结果、原因分类统计
  - 新增审计查询接口：`GET /api/tasks/admin/replay-audits`
    - 支持按 `taskType/hours/dryRun` 过滤并分页查询

### Phase D 治理能力回归（通过）
- 编译：`mvn -pl task-service -am -DskipTests compile` -> `BUILD SUCCESS`
- `POST /api/tasks/admin/replay-failed?taskType=unsupported_retry_probe&hours=24&limit=3&dryRun=true`：
  - 返回 `eligible/skipped/reasonSummary`，不触发实际重试
- `POST /api/tasks/admin/replay-failed?taskType=unsupported_retry_probe&hours=24&limit=3&dryRun=false`：
  - 返回 `auditId` 与实际重放统计（`selected/succeeded/failed`）
- `GET /api/tasks/admin/replay-audits?page=1&pageSize=5`：
  - 返回重放审计分页记录

### 阶段状态（P3-完成）
- Phase D（P3）：3/3 子项全部完成。
