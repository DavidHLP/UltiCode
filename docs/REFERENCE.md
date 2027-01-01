# API、认证与内部契约

本页汇总外部 API 入口、浏览器认证流程和跨 Owner 的内部契约。实际字段、接口和实现以 `services/api/`、各服务 controller/provider、共享类型与测试为准。

## API 与内部契约
### 外部入口


| API | 地址 | Owner |
| --- | --- | --- |
| Auth | `http://localhost:9101` / `/auth/**` | `backend-auth` |
| Admin | `http://localhost:9102` / `/admin/**`、`/moderation/**` | `backend-admin` |
| App | `http://localhost:9103` / `/users`、`/problems`、`/contest`、`/solutions`、`/forum`、`/learning-plans/**`、`/search`、`/ws/**` | `backend-app` |
| Notification | `http://localhost:9105` / `/notifications/**` | `backend-notification` |
| Submission | internal `9106` / Dubbo `20886` | `backend-submission` |
| Judge | internal Dubbo `20884` | `backend-judge` |

`GET /contest/{id}/problems` 接受比赛 ID 或 slug，按比赛题序返回公开比赛的题目。App 在本地批量读取标题、slug、难度和通过率。题目缺失时保留对应的比赛题目条目，省略缺失字段。遇到可恢复的数据访问异常时，App 最多重读整批一次。若事务或事务同步已激活，则不重试。读取最终失败时保留所有条目和题序，不逐题重试。Console 保留缺少 slug 的条目并禁用其导航，下次加载该比赛题单时重新请求。完整题单和空题单继续使用缓存。

`POST /learning-plans` 为当前已认证、有效且未封禁的用户保存已确认的学习计划。请求必须携带规范 UUID 格式的 `Idempotency-Key`，且来源提交必须属于当前用户。相同 key 和请求内容重试时返回原记录；同一 key 携带不同内容时返回 HTTP 409（业务码 `40900`）。`GET /learning-plans/{id}` 和 `GET /learning-plans/by-key/{key}` 仅返回当前用户拥有的记录。

`GET /contest/rankings/global` 的 `country` 为空或全空白时返回全球榜。按国家筛选时，`total` 只统计该国用户，`rank` 仍为全球名次，同名次按排名记录 ID 升序排列。`page` 从 1 开始，`limit` 默认 50、上限 100，超过末页时保留分页信息并返回空列表。

App 受保护路由对未认证请求返回 HTTP 401；已认证但缺少所需角色时返回 HTTP 403。显式公开路由继续允许匿名访问。

### Agent workflow API

The opt-in Python Agent service is separate from Java `/learning-plans`: it owns private multi-turn conversation history and local LearningPlan workflow drafts, while App Java owns confirmed LearningPlan records. Factory: `agent_service.app.create_app(...)`. Conversation IDs and client turn IDs are UUIDs supplied by the client; server validation binds each conversation to the authenticated owner and one eligible submission. Existing LearningPlan thread IDs remain server-generated. Every operation checks the authenticated owner; a body field cannot select a user, model, graph node, or checkpoint.

| Operation | Request body | Purpose |
| --- | --- | --- |
| `GET /agent/capabilities` | — | Read authenticated analysis/persistence availability and source mode; no model call |
| `POST /agent/threads` | `{"sourceSubmissionId": "<canonical UUID>", "question": "..."}` | Verify caller-owned eligible practice source, create thread and offline draft |
| `GET /agent/threads/{thread_id}` | — | Read caller's canonical workflow and draft |
| `GET /agent/threads/{thread_id}/events?after=N` | — | Read bounded event page; does not resume workflow |
| `POST /agent/threads/{thread_id}/analyze` | `{}` | Explicit analysis request through the shared graph; requires injected offline model factory or live model authorization |
| `PUT /agent/threads/{thread_id}/draft` | `{"draftVersion": N, "title": "...", "content": "..."}` | Compare version, update draft, invalidate confirmation |
| `POST /agent/threads/{thread_id}/confirm` | `{"draftVersion": N, "paramsDigest": "...", "confirm": true}` | Persist expiring confirmation for exact owner/version/payload; no Java write |
| `POST /agent/threads/{thread_id}/save` | `{"confirmationId": "..."}` | Explicitly dispatch the confirmed payload to Java |
| `POST /agent/threads/{thread_id}/recover` | `{"retry": false}` or `{"retry": true}` | Reconcile by original Java idempotency key; retry only when explicitly requested and all guards pass |
| `POST /agent/threads/{thread_id}/cancel` | `{}` | Fence later work; cannot roll back a dispatched Java write |
| `POST /agent/conversations` | `{"conversationId":"<UUID>","sourceSubmissionId":"<UUID>","clientTurnId":"<UUID>","question":"..."}` | Verify owner and eligibility, then create a conversation and its first queued turn |
| `GET /agent/conversations?limit=N&offset=N` | — | Read the caller's paged conversation history; returns `conversations` and nullable `nextOffset` |
| `GET /agent/conversations/{conversation_id}?limit=N&before=N` | — | Read conversation metadata and a bounded ordered turn page; `before` is optional |
| `POST /agent/conversations/{conversation_id}/turns` | `{"clientTurnId":"<UUID>","question":"..."}` | Add an idempotent queued turn after revalidating the bound submission |
| `POST /agent/conversations/{conversation_id}/turns/{turn_id}/run` | `{"sourceConsent":false,"expectedRunId":"<UUID>"}` | Explicitly run one turn; consent and the expected current run are required on every request; a stale run returns HTTP 409 `run_replaced` before model execution |
| `POST /agent/conversations/{conversation_id}/turns/{turn_id}/cancel` | `{"expectedRunId":"<UUID>"}` | Cancel only the expected run and fence its later writes; stale cancellation returns HTTP 409 `run_replaced` without changing the replacement run |
| `POST /agent/conversations/{conversation_id}/turns/{turn_id}/recover` | `{}` | Reconcile this turn's interrupted run state |
| `DELETE /agent/conversations/{conversation_id}` | — | Delete only this user's conversation and turns; active turns return HTTP 409 |
| `GET /agent/conversations/{conversation_id}/turns/{turn_id}/events/stream?after=N&runId=<UUID>` | — | Subscribe to bounded SSE for the specified run; an old run closes with `run_replaced`; omitting `runId` subscribes to the current run |

`GET /agent/capabilities` returns `{analysisAvailable, persistenceAvailable, conversationHistoryAvailable, sourceMode}`. Availability fields are booleans; `sourceMode` is `metadata` or `owner_source` (the existing manual analysis-only mode). `conversationHistoryAvailable` is currently true and independent of LearningPlan persistence. The endpoint checks the authenticated principal and current runtime configuration; it neither dispatches a model nor creates a thread. Persistence requires the explicit deployment opt-in and mounted LearningPlan write routes; manual analysis-only mode never enables it. This is a UI availability hint, not authorization or a reservation of model quota: each operation retains its own runtime, budget and ownership checks.

The owner-scoped Java submission detail includes `contestSubmission`, calculated by the existing
contest-association port, not inferred from browser routing. Agent source preflight requires that
field to be exactly `false` and status to be a known terminal verdict. Missing/null/non-boolean
context, contest or virtual-contest submissions, Pending, Judging, and unknown statuses fail closed.
Ineligible sources return HTTP `409 source_not_eligible` at creation, analysis, confirmation,
save, and explicit write retry; hiding a frontend button is not the enforcement boundary.
Read-only recovery can still reconcile an already dispatched write by its original key when source
eligibility changes, but cannot retry that write. Deploy the updated Java detail provider before enabling the new
Console entry; old providers that omit the field cannot establish eligibility. General metadata
listing tools retain their existing projection and do not gain source code, tests, or owner fields.

Conversation cancellation fences later result writes; it does not prove that a remote model request has stopped. While a cancelled turn still holds its execution file lock, adding another turn returns HTTP `409 turn_active`; retrying another turn or deleting the conversation also returns HTTP `409`. Admission and start check other active turns within the SQLite write transaction. After the lock is released, the next turn may be accepted. A lost `/run` response is not a terminal state, even if a refresh still reports `queued`: the Console retains observation until authoritative terminal state or a terminal event resolves it, without automatically resending analysis. Transient SSE errors retain native reconnection; server stream closure triggers a status refresh and reconnects observation if the turn is unresolved.

LearningPlan thread states include `draft`, `analyzing`, `awaiting_confirmation`, `confirmed`, `saving`, `saved`, `unknown`, `failed`, and `cancelled`. Agent SQLite is canonical for those drafts, thread state, and events; LangGraph checkpoints are resumable workflow control state only. Multi-turn conversation turns use separate SQLite rows and statuses `queued`, `running`, `completed`, `failed`, and `cancelled`; each turn has its own run ID, event sequence, and cancellation fence, and chat analysis does not write a LangGraph checkpoint. `saved` requires an accepted
Java record response. A timeout, lost response, or uncertain process restart remains `unknown`.
recovering an interrupted `saving` state with no Java record and `retry: false` persists `unknown`
without issuing another write. A later explicit retry retains the original business key and guards.
Reconcile by the same idempotency key before any retry. A by-key lookup is treated as not found only
for HTTP 404 with business code `40400`; transport/server errors remain unresolved. Retry is never
automatic: `retry:true` is an explicit action and still requires an eligible unexpired confirmation,
matching payload, no cancellation, and the exact not-found result. Never mint a replacement key.

GET thread responses expose `threadId`, `runId`, `status`, `sourceSubmissionId`, `question`, a
versioned `draft` (`title`, `content`, `facts`, `hypotheses`, `citations`, `citationChecks`,
`sampleScope`), `paramsDigest`, `analysis`, a redacted `confirmation` summary, and `receipt`
(`planId`, `cancelRequested`, `failureReason`). They do not expose owner IDs or the business key.
Draft facts are derived from the validated metadata projection; the general submission-list tools
never expose source code or test data. In explicit local manual analysis-only mode only, analysis may read
the exact owner-verified submission already bound to the thread through a no-argument,
request-scoped tool. Source is untrusted input and capped at 12,000 characters; missing or oversized
source fails before provider dispatch. The source body is not stored in workflow rows, events, or
checkpoints. Source citations are checked in memory and persisted without their quoted source text.
In metadata mode, the initial model prompt includes the server-verified status and user question, but
omits the bound submission ID and source code; it identifies the submission as already selected so
the model does not ask the user for another ID or infer a code-level diagnosis.
`sampleScope` identifies the analysis scope; synthetic documents are restricted to explicitly injected
offline tests, while live analysis uses selected references or the owner-authorized thread source. Model-answer citations are added only after same-run retrieval,
document-integrity, support, and derivability checks.

Conversation requests use independent conversation/turn storage and do not enter the LearningPlan thread state machine. Each run requires a strict `sourceConsent` boolean; in `owner_source` mode, consent applies to that run only, and the exact bound submission is re-fetched for the request. Fetched source and citation excerpts are not persisted in conversation rows, turns, events, or checkpoints; citation responses keep safe reference fields without excerpt text. Prior context is limited to recent completed turns and a 16,000-character cap. Conversation history remains until the owner deletes it; deletion is rejected while a turn runs and does not cascade into separately saved LearningPlans.
Conversation creation and follow-up turn requests accept an optional `context` object:
`{"includeProblem": true, "comments": [{"solutionId": "sol-s-006", "commentId": "scmt-006-001"}]}`.
For forum comments/replies, use `{"postId": "fpost-006", "commentId": "fcmt-006-005"}` instead;
each reference must contain exactly one of `solutionId` and `postId`. These IDs preserve case and accept
1–40 ASCII letters, digits, underscores or hyphens; they are opaque resource IDs, not necessarily UUIDs.
Only references are accepted (at most three distinct comments); client-provided bodies are rejected.
The Agent stores the selection per turn in its private SQLite store with an additive default for existing turns.
Each run, including retries, re-reads the selected public problem statement and session-visible solution/comments or forum thread,
checks that solutions belong to the bound submission's problem, and rejects inaccessible, missing or mismatched comments before model dispatch.
Forum references are explicitly labeled and need not belong to the selected problem.
Problem text is bounded to 8,000 characters with a truncation flag; each comment is bounded to 2,000 characters.
Only the projected statement and comment bodies enter the prompt as untrusted references; author identity, submission source,
and unrelated solution bodies are excluded. Source consent is still independent. Empty/omitted context preserves the prior behavior.

The Agent keeps the business idempotency key private. Its recovery action uses that original key
for owner-scoped by-key reconciliation; a user-facing saved-record readback uses
`GET /learning-plans/{planId}` with the returned `planId`.
Use the GET `paramsDigest` and current `draftVersion` in the confirmation request. The returned
confirmation summary contains its id, action, bound version/digest, and expiry; it never contains
the idempotency key.
Events return `{events, next}` with a bounded page. New events persist the authoritative
run identifier in `detail.runId` in the same transaction as their state transition;
older events without it retain their original payload and must not be assigned the current run.
`GET /agent/threads/{thread_id}/events/stream?after=...` authenticates the owner and
returns SSE for the run current at subscription time. `workflow` events retain their
durable sequence and include tool start/completion metadata without arguments or results.
Model start/completion events associate a server-generated call ID and node with the run;
completion records elapsed milliseconds, a bounded provider model label, budget attempt ID
when available, and nonnegative token counts. Missing usage is `null` with `usageStatus=unavailable`,
never inferred as zero. Errors use fixed reasons, without prompts, answers, credentials or
provider error bodies. The observer delegates to the existing authorized model and budget.
`text` contains only validated, persisted answer text; `terminal` reports canonical status,
failure reason and cancellation intent. SSE IDs bind run, sequence and event kind for replay
deduplication. Run replacement or the 30-second subscription limit emits `stream_closed`;
this is a transport outcome, not business completion. Disconnect ends the subscription,
while explicit cancellation uses the existing cancel endpoint and does not undo Java writes. Conversation SSE binds to the run current at subscription, replays bounded `workflow` events after `after`, and emits validated persisted answer text plus a terminal status. A replaced run or subscription timeout closes the stream; reload the canonical turn before retrying.
`after` must be between 0 and
`2^63 - 1`. Invalid or foreign submission sources return `404 source_not_owned`
during creation and analysis. Authorization failures during Java save leave the outcome
`unknown` and permit explicit recovery after session and ownership checks; payload and
idempotency rejections remain terminal. Learning-plan routes are also registered in the
opt-in Core App context.

Agent responses use `{code,message,data,traceId}` with a server-generated `traceId`; the envelope
is validated by a strict Pydantic response schema before serialization, including JSON-only data
and rejection of non-finite numbers. Upstream response bodies are not exposed. Request bodies require `application/json`, are strict and bounded
to 128 KiB, use canonical UUIDs and exact integer versions, reject extra/duplicate JSON keys and
non-finite numbers, and enforce question length 2–200 plus Java-compatible nonblank title/content
limits of 200/16,000 Unicode code points. Event reads are bounded and read-only.

#### Identity, CSRF, and runtime authorization

`/auth/me` is the sole principal source; accept only nonempty `data.user.id` with `is_active=true`
and `is_banned=false`. Each request gets an isolated client with access cookie held only in memory.
Reads require one access cookie. Malformed access/CSRF cookie values return 401/403 before
client construction. Unsafe calls require exactly one access cookie, one CSRF cookie,
and a constant-time match with `X-CSRF-Token`; ambiguous duplicate Cookie/header input fails before
upstream HTTP. If an unsafe request includes `Origin`, it must match the configured trusted origin.
Request bodies reject identity fields. The service does not refresh sessions, set login cookies, or
configure cross-origin access.

Historical acceptance artifacts, candidate commits and source fingerprints are not runtime
authorization inputs. `ULTICODE_AGENT_PERSISTENCE_ENABLED=1` explicitly mounts confirm/save/recover;
it does not authorize model calls. Live analysis requires `ULTICODE_AGENT_LIVE_ANALYSIS=1` and
provider credentials. With a loopback `ULTICODE_AGENT_ORIGIN` and no
`ULTICODE_AGENT_BUDGET_POLICY`, local development uses the model without the shared cumulative
budget ledger; per-request token and attempt limits remain, but there is no cumulative cost ceiling.
Non-loopback live mode requires an existing active budget period, its shared guard, and
policy-authorized `u03_analysis` and `u03_citation_judge` purposes. Runtime reads existing
accounting and never creates or resets it; missing or invalid authorization fails closed before a
provider request.

The existing manual analysis-only mode remains limited to read-only analysis under its fixed
budget. It may read only the owner-verified thread source through a no-argument request-scoped
tool. The source is capped at 12,000 characters and not stored; citation excerpts are redacted
after in-memory verification. This mode cannot enable confirm/save/recover.

The workflow runs analysis through the shared checkpointed action graph and read-only model/tool
kernel. Answer text must pass bounded source-fact, negation-aware boundary, source-reference, and
tool-trace checks; those safeguards do not guarantee perfect semantic correctness. Nonempty
citations must exactly match evidence retrieved during that run, pass document-integrity checks,
then receive positive support and derivability judgments. The excerpt must support every part of its claim.
For selected references, derivability uses the quoted problem/comment and verified facts within that
reference’s scope; authorized-source review uses the authorized code. Both review the whole answer,
so a valid citation cannot legitimize an unsupported implementation claim elsewhere.
Uncited answers flagged only by verdict vocabulary receive one independent review with the verified
status. Explicit causal and implementation markers remain mechanical rejections. Positive review reruns the remaining mechanical checks; malformed or negative judgments and
unknown usage still reject the answer. This review never regenerates the analysis.
In consented mixed-source analysis, selected-reference review also receives the server-numbered authorized code and integrity-checked citations with their source
kinds; implementation claims need a matching owner-source citation, never a comment as code evidence.
Without source, concrete implementation diagnoses remain forbidden even when labeled possible or hypothetical. A citation that was not retrieved in-run,
fails integrity/judging, or has unknown judge usage rejects analysis. Empty citations are allowed
only when the answer itself satisfies the boundary checks. Offline scripted-model/MockTransport
tests are not live acceptance evidence.

With persistence disabled, confirm/save/recover use the normal not-found response envelope.
Authenticated reads remain available independently of model and persistence switches. Payload
confirmation digests, citation integrity and budget/accounting checks remain in place; they are
not the removed source or acceptance SHA gates.

For startup and retained checks, see [Agent local runtime](DEVELOPMENT.md#agent-本地运行).

浏览器通常通过前端 Nginx/gateway 访问 `/api`；不要把内部 Dubbo、数据库、Redis、Nacos 或 worker 端口发布到公网。

浏览器侧统一经 `packages/http-client` 发起调用，成功结果只暴露业务 payload：`Result.code` 为 0 返回 `data`，非 0 以 `ApiError` 拒绝，非 `Result` envelope 返回 payload 本身（含 Blob），不提供原始 transport response。`apiDownload` 返回 `Promise<void>`，以 object URL 与临时 `<a download>` 元素触发浏览器保存；URL 创建后无论 DOM 步骤成功与否都会移除元素并 revoke URL，清理失败不覆盖原始错误。

### Contract modules

`services/api/` 的 provider-owned contract：

- `auth-api`：Identity、Account administration、Authorization snapshot。
- `app-api`：App-owned Problem/Contest/content、facts/recipient 例外。`GET /problem-lists/{id}/overview` 的问题条目携带 `categorySlugs`（类别 slug 列表），供题单内类别筛选使用。
- `judge-api`：Judge-owned execution contract；不包含 provider implementation 或 sandbox dependency。
- `submission-api`：intake、verdict、fence、facts、rejudge administration 和 lifecycle events。
- `notification-api`：notification administration、reconciliation、intent/delivery payload。

Contract 只包含接口、typed DTO、事件、错误码和无状态 metadata；不包含 Entity、Mapper、Repository、Spring Bean 或数据库配置。`Result<T>` 与 `RpcResult` envelope 以及字段映射保持不变。当前 contract artifacts 使用 reactor revision `2.0.0`；不兼容版本和外部消费者 drain 由 `CONTRACT_COMPAT_GATE.md` 门禁。

### 跨 Owner 调用

- App 提交：`RemoteSubmissionWritePort` → `backend-submission`。
- Admin rejudge：带 actor/trace/idempotency 的 delegation command → `backend-submission`。
- Admin 管理：按业务 Owner 调 Auth/App/Submission/Notification 的窄 provider。
- Judge：Redis Judge Stream → Problem facts + Submission fence/verdict。
- Notification：App intent event → Notification Inbox/ledger；WebSocket relay 留在 App。
- Search：Owner `SearchDocumentChanged` → Search worker → MeiliSearch；唯一索引 writer 是 worker。

Provider 校验 audience、签名、deadline、jti/replay、actor 和输入边界；Dubbo attachment 不构成信任边界。写调用自动 retry=0，查询仅使用明确的 timeout/retry/circuit/bulkhead 预算。

### 错误与兼容

业务验证/授权错误与 transport unavailable、timeout、circuit-open、bulkhead saturation 分开映射。重复 command 使用 owner receipt replay；处理中重复和不同 fingerprint 返回冲突。未知 event/schema、非法 aggregate version、坏 payload 和 owner facts 的 null/乱序/超大页 fail closed。

详细兼容规则：[`services/docs/CONTRACT_COMPAT_GATE.md`](../services/docs/CONTRACT_COMPAT_GATE.md)；服务状态：[`SERVICES_ISSUES.md`](../services/docs/SERVICES_ISSUES.md)。

## 认证流程

本文只描述浏览器认证请求的顺序；Cookie、JWT/JWKS、CSRF、WebSocket、委托身份和吊销边界的唯一权威说明是[安全架构](ARCHITECTURE.md#安全架构与信任边界)。

### Cookie 流程

1. `POST /auth/login`、`POST /auth/register` 或 OAuth callback 在 Auth 本地验证 account、credential 和 state。
2. Auth 创建 hash-only refresh session，并返回 HttpOnly `access_token`、`refresh_token` 与可读 `csrf_token`。
3. 浏览器调用其他 mutation、`POST /auth/refresh` 或 logout 时，按[安全架构](ARCHITECTURE.md#安全架构与信任边界)提交 Cookie 与 CSRF header。
4. refresh 只使用 refresh cookie；Auth 条件 revoke 旧 session 并插入新 session。

### Multiple signed-in accounts

The sidebar account menu supports up to five signed-in accounts through these Auth endpoints:

| Endpoint | Contract |
| --- | --- |
| `GET /auth/accounts` | Returns `{ id, name, email, role, current }[]` for valid active/saved sessions; credentials are never returned. |
| `POST /auth/accounts` | Accepts login credentials and optional `adminOnly`; authenticates the added account while retaining the previous account. |
| `POST /auth/accounts/switch` | Accepts `accountId` and optional `adminOnly`; validates and rotates that account's saved refresh session. |
| `GET /auth/csrf` | Issues/reuses a double-submit token without an active access token, including after logging out while other accounts remain saved. |

Adding/switching returns the existing login response and applies session cookies. Saved refresh credentials use account-bound HttpOnly `saved_account_*` cookies; the active account continues to use the existing access/refresh pair. Logging out revokes the active refresh credential and preserves other signed-in accounts. Unsafe requests require double-submit CSRF even when only saved credentials remain. A failed switch does not replace the active cookies. Password reset, revocation, expiry, inactivity, and bans remain enforced by Auth. Management's `adminOnly` option rejects non-administrator selections and does not grant permissions.

### 服务入口

- Auth HTTP owner：`/auth/**`。
- 浏览器通常经前端 Nginx 的 `/api/auth/**` 访问 Auth；不要把内部服务端口当作公网 API。
- WebSocket 使用 App 的 `/ws/**` relay；其握手认证规则见[安全架构](ARCHITECTURE.md#安全架构与信任边界)。

### 相关契约

- [API 与内部契约](REFERENCE.md#api-与内部契约)
- [安全架构与信任边界](ARCHITECTURE.md#安全架构与信任边界)
- [Services issue registry](../services/docs/SERVICES_ISSUES.md)

### Agent 选材引用边界

会话选材引用沿用现有 citation 字段；题目、题解评论与论坛评论分别标为 `problem-statement`、`solution-comment`、`forum-comment`，访问范围为 `session-authorized-current-run`，版本标识为本轮 `runId`，不表示上游历史版本或公开访问权限。`source_position` 给出本轮所选文本的字符范围，并在题目截断时注明；位置由服务端产生，不把模型提供的地址作为导航。题面保留 8,000 字上限，评论合计最多三条且单条超过 2,000 字拒绝；检索片段最多 1,200 字，查询可使用资料目录中的精确 `doc_id` 获取尚未见过的正文，或使用正文关键词；每次命中与每份回答引用仍最多三条。正文只在本轮内存中使用，持久化会话引用去除 `text`。引用必须实际命中本轮资料并通过完整性及语义核验；评论只支持对评论内容的归因，不支持实现诊断或算法正确性。无命中可以解释已知状态或给一般建议，不能补造引用；在线路径不使用合成语料回落。未授权源码的限制说明可以与合法的本轮题面或评论引用并存；引用仍须匹配当前选材并通过完整性和语义核验，不能借此引用源码或其他语料。

答案仍严格使用 `text` 与 `citations`，结论和依据沿用 `citation.claim` 关联；不增加 claims 数组、额外分析存储或双版本解析。已知事实、判断、假设与下一步在正文按需区分；一般建议不是证据，没有源码时“可能”或“假设”也不授权具体实现诊断。核验失败保持失败，不静默删除主张后报告成功，也不自动重试模型。 会话契约将实际工具决策与最终答案分开：先读取所选材料，再完成当前解释任务，不以承诺后续检索代替回答；引用的 `claim` 是有依据的结论，`text` 必须是已检索片段中的非空原文，不能从资料目录补造。 正常的事实、判断、假设与下一步章节标签不是来源标识；明确陈述的判定状态须全部与服务端事实一致，状态标注本身不构成源码诊断。数字数组赋值示例及明确返回／输出语境中的多元素数字数组不视为引用标记，但真实文档身份及原文在展示格式归一化之前仍会核对；源码限制说明与普通回答复用同一处展示归一化。未知来源标识、未引用原文和无依据的实现结论仍被拒绝。

### Agent 会话阶段事件

会话 SSE 沿用 `workflow` 帧和 `runId + seq`，增加 `stage_started` 与 `stage_finished`。`detail.stage` 仅为 `evidence`、`analysis`、`verification`；结束事件的 `outcome` 为 `completed` 或 `failed`，失败时 `reason` 固定为 `stage_failed`，具体轮次失败原因仍从 `failureReason` 读取。阶段载荷不含正文、引用主张、来源路径、提示词或私有推理。取消栅栏建立后不再写结束事件，当前轮的终态说明中断，不伪造阶段完成。

会话轮次响应的 `stages` 数组由当前 owner/current-run 的既有事件投影，不增加表或存储字段。桌面工作区按各阶段最新事件展示进度；历史轮次可恢复阶段，旧历史缺少该字段或无阶段事件时仍可读取。具体模型和工具事件保留；重连继续使用 `after` 游标，重复或乱序事件按序号合并，旧运行事件不进入当前阶段。
