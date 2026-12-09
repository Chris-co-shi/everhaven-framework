# everhaven-core

> **模块定位** · 不依赖 Spring、Web 运行时和数据库实现的最小 Java 契约；包含少量纯数据 HTTP 协议类型。  
> **当前阶段** · 已被独立 i18n 模块引用；尚未完成跨应用集成验收。

[← 返回项目首页](../README.md) · [查看源代码](src/main/java/com/everhaven/core)

---

## 🎯 设计边界

`everhaven-core` 只承载**有真实消费者、语义稳定、无需特定基础设施即可理解的共享类型**。

- **放在 Core**：少量稳定的值类型、通用契约、与运行环境无关的不变量；`Result<T>` 作为自有 JSON API 的**纯数据响应契约**是有意保留的边界例外。
- **不放在 Core**：请求 Filter、Spring Security、Jackson Serializer/配置、ORM、Redis、线程池、虚拟线程执行器、日志/追踪实现、事务与任何 WMS 业务模型。
- **默认使用原生能力**：JDK 已经解决的问题不再重复发明一层框架。
- **不以代码存在证明已交付**：有源文件 ≠ 有可编译 API ≠ 有消费者 ≠ 经过运行验证。

## 📦 当前内容

下表按当前源码列出可用契约与保留的草案。

| 包 | 关键类型 | 现状 | 责任与限制 |
| --- | --- | --- | --- |
| [`error`](src/main/java/com/everhaven/core/error/ErrorCode.java) | `ErrorCode` | **有效源码** | 统一机器错误码、消息 Key 和默认消息；HTTP 映射由上层处理 |
| [`i18n`](src/main/java/com/everhaven/core/i18n/I18nMessageResolver.java) | `I18nMessageResolver` | **有效源码** | 只定义翻译解析 SPI；Classpath 与 Store 实现位于 everhaven-i18n |
| [`entity` — 响应](src/main/java/com/everhaven/core/entity/Result.java) | `Result<T>` | **有效源码** | 自有普通 JSON API 的 `code/message/data` 信封；不负责 HTTP 异常映射或自动包装 |
| [`entity` — 分页](src/main/java/com/everhaven/core/entity/PageQuery.java) | `PageQuery<T>`、[`PageResult<T>`](src/main/java/com/everhaven/core/entity/PageResult.java) | **有效源码** | 与 ORM/HTTP 无关的分页契约，按调用方提供的上限校验查询 |
| [`id`](src/main/java/com/everhaven/core/id/IdGenerator.java) | `IdGenerator` | **有效源码** | 定义 `String nextId()`；十进制 ID 的约束尚待验证 |
| [`security`](src/main/java/com/everhaven/core/security) | [`CurrentUserProvider<U>`](src/main/java/com/everhaven/core/security/CurrentUserProvider.java) | **有效源码** | 提供当前用户对象，身份来源、对象类型和认证失败处理由宿主定义 |
| [`context`](src/main/java/com/everhaven/core/context) | `CorrelationContext` 等 | **源码整体注释** | 旧请求关联/幂等 Header 草案；当前不提供可用 Java 类型 |

### `error` — 稳定的错误标识

`ErrorCode` 定义 `code()`、`messageKey()`、`defaultMessage()`。

- 上层模块负责自己的错误码命名空间。
- HTTP 状态、异常映射、国际化与客户端展示不属于 Core。
- 不应依赖展示消息进行业务分支判断。

**待确认**：是否有多个真实业务消费者；是否需要统一异常类型，而不是只有错误码接口。

### `i18n` — 解析接口，而非国际化平台

`I18nMessageResolver.resolve(messageKey, locale, args)` 只约定如何得到展示文案。

- 翻译资源的所有权、Locale 选择、缓存和失败回退属于各自应用/适配层。
- 核心错误码不能因为翻译失败而变化。
- 不应为了通用化引入跨服务实时翻译依赖。

**已发现消费者**：[`everhaven-i18n`](../everhaven-i18n/README.md) 的 Classpath / Store Resolver 均实现此 SPI；真实宿主集成仍待验证。

### `entity.Result<T>` — 自有 JSON API 统一信封

[`Result<T>`](src/main/java/com/everhaven/core/entity/Result.java) 已随当前提交移入 Core，字段为 `code`、`message`、`data`；成功机器码为 `"0"`，成功文案默认为 `"success"`，`data` 可为空。`Result` 仅表达 **Controller/API 响应协议**，不应成为 Application 层所有方法的返回类型。

- **已决策**：自有普通 JSON API 统一使用 `Result<T>`，分页返回可直接使用 `Result<PageResult<T>>`。
- **协议例外**：文件下载、SSE、OAuth2/OIDC 等规范化端点或非 JSON 响应，遵循其自身协议，不强制包装。
- **尚未实现**：Core 不负责 `@RestControllerAdvice`、Validation 异常映射、Spring Security 401/403 响应适配、HTTP 状态码或 Controller 自动包装。这些由实际 Web 宿主处理并测试，异常的 HTTP Status 不应全部伪装成 200。

### `entity.PageQuery` / `entity.PageResult` — 分页契约

`PageQuery<T>` 接收 `params`、`pageNo`、`pageSize`。页码从 `1` 开始，每页条数必须大于 `0`；非法值会在构造时抛出 [`InvalidPageQueryException`](src/main/java/com/everhaven/core/error/InvalidPageQueryException.java)。依赖旧版本自动填充页码和每页条数的调用方需要提供合法值。

查询前可调用 `validateLimits(maxPageSize, maxOffset)`，由调用方提供当前查询的每页条数和偏移量上限。越界也抛出同一种异常。ORM 页索引转换和 HTTP 响应映射由调用方负责。

`PageResult<T>` 包含记录、页码、页大小、总条数和总页数，提供 `map` 保留分页元数据并映射记录类型。构造函数用 `List.copyOf` 复制列表，但**尚未检验 total/totalPages 等元数据的不变量**。


### `id` — 尚未明确跨应用复用价值

`IdGenerator` 目前只定义返回字符串 ID 的接口，注释却要求“十进制字符串 ID”，并残留旧 MOM 术语。

**待确认**：这是实际持久化契约，还是既有实现的偶然约束；如果只有一个消费者，优先在消费者所在模块管理。

### JSON 数据协议决策（2026-11-15；尚未提供序列化配置）

**Core 只定义 Java 数据契约，不依赖 Jackson 或 Spring MVC。** JSON 由具体 Spring Boot 宿主的消息转换器完成；先用真实 API 测试验证默认行为，再决定是否需要宿主的 `config/json` 配置。

| 议题 | V1 约定 / 判断 | 不应采取的做法 |
| --- | --- | --- |
| ID | 数据库可使用 `BIGINT`；Java 内部按领域/持久化选择 `Long` 或 `String`；**对前端暴露的大整数 ID 使用 JSON 字符串**，避免 JavaScript 安全整数精度问题。 | 为解决 ID 问题而全局将所有 `Long` 转为字符串。 |
| 绝对时间 | 创建/更新时间等时间点使用 `Instant`，对外采用明确 UTC 偏移的 ISO 8601 表示；**前端按用户时区展示**。`LocalDate` 等业务日历日期不强制转 UTC 瞬间。 | 将所有日期时间统一格式化为无时区的本地字符串，或提前增加日期转换模块。 |
| `BigDecimal` | Java 侧使用精确类型；需要 JavaScript 端精确十进制运算/保真的字段，按 API 契约采用 JSON 字符串并配合前端精确数值方案；普通数值可保留 JSON Number。 | 假设 Java `BigDecimal` 序列化成 JSON Number 后，前端 `number` 就一定无精度损失。 |
| Enum | 业务 API 需要稳定对外值时定义独立 Code 或 DTO 映射；由业务决定，无统一强制 `CodeEnum<T>` 接口。 | 全局强制枚举 `ordinal()` 或固定 Code 接口。 |
| Null | 保留缺失、`null`、空集合、零值等不同语义；按业务 API 明确约定。 | 全局把 `null` 自动转为空字符串、零或空集合。 |

**当前实现边界**：源码未提供自定义 ID / 时间 / Decimal Serializer、Jackson 全局配置、`everhaven-json` 模块或独立 `everhaven-webmvc`。只有多个真实宿主出现相同配置与验证需求时，才评估提取可选 JSON 支持模块；不能仅因约定已经写入文档就认为序列化行为已生效。

**最小验收证据**：大整数 ID 前端接收不丢位；同一个 `Instant` 在不同时区显示仍代表同一时间点；高精度十进制值端到端无意外舍入；Enum 对外 Code 稳定；`null`/缺失含义在实际 API 中可区分。

### `security.CurrentUserProvider<U>` — 当前认证用户

`find()` 返回当前已认证用户的对象，缺少可信身份时返回空值。`require()` 用于必须认证的用例，缺少身份时由宿主按自己的认证规则拒绝调用。WMS 在应用侧定义包含用户 ID 和会话 ID 的身份对象，由 JWT 适配器提供给业务入口及 JPA 审计组件。

### 旧审计与请求上下文草案

`AuditActor`、`CurrentActorProvider`、`CorrelationContext` 和 `IdempotencyHeaders` 仍以注释草案保存。

- **审计主体**：认证用户、定时任务与消息消费的身份来源、所有者和失败行为必须能够验证；一个接口不需要独立完成全部业务闭环，但必须存在可信的实现与消费者。
- **请求关联**：旧实现采用 `ThreadLocal`，不能据此假设异步线程或 Reactor 链路自动传播；关联 ID 是可观测性需求，不等于必须在 Core 实现上下文。
- **幂等标识**：定义 `Idempotency-Key` 常量不意味着具备幂等执行、原子性或重放保护。

**当前决定**：不将注释草案自动恢复为公共 API；是否迁移由真实 WMS 场景和代码证据决定。

---

## 🧵 并发：为什么不提供线程池或虚拟线程封装？

**结论：`everhaven-core` 暂不引入线程池、`ExecutorService` 包装器、虚拟线程执行器或上下文传播框架。**

| 工作负载 | 典型选择 | 需要管理的实际约束 |
| --- | --- | --- |
| CPU 密集计算 | 有界平台线程池，或由应用选择的并行方案 | 核数、排队、CPU 使用率、任务取消 |
| 大量同步阻塞 I/O | JDK 虚拟线程（经实测决定） | 数据库连接、下游限流、超时、内存和故障恢复 |
| 定时任务 | 应用内调度或独立调度系统 | 重复触发、停机、恢复、幂等性 |
| 消息消费 | 消费者自己的并发设置 | 消息顺序、背压、重试、库存事务一致性 |

JDK 25 自带 `Executors.newVirtualThreadPerTaskExecutor()`，每个任务新建虚拟线程，**不是虚拟线程池，也不限制提交任务数量**。限流应针对真正有限的资源，例如数据库连接池或 `Semaphore`；不要把虚拟线程数量当成容量控制。

虚拟线程不会让 CPU 密集任务自动加速。JDK 24 的 JEP 491 改进了 `synchronized` 导致的部分 pinning 问题，但下游阻塞、native 调用、线程局部变量、取消/超时与第三方库仍需评估。

涉及并发机制时，在**实际应用**中明确 `ExecutorService` 的创建与关闭者、提交者、异常上报、超时、取消与负载证据。只有出现多个真正重复且稳定的消费者，才评审是否提取独立基础设施模块。

**官方依据**

- [Oracle Java 25 · Virtual Threads](https://docs.oracle.com/en/java/javase/25/core/virtual-threads.html)
- [JDK 25 · Executors API](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/concurrent/Executors.html)
- [OpenJDK JEP 444](https://openjdk.org/jeps/444) / [JEP 491](https://openjdk.org/jeps/491)

---

## 🛠️ 构建和使用

当前父 POM 指定 **Java 25**，本模块暂无第三方依赖声明。使用本地可用的 JDK 25 和 Maven：

```bash
java -version
mvn -version

# 在仓库根目录执行，包含所需的 Reactor 模块
mvn -pl everhaven-core -am clean verify
```

需要安装到本机 Maven 仓库时：

```bash
mvn -pl everhaven-core -am install
```

应用侧可在**确认兼容并本地安装后**添加：

```xml
<dependency>
    <groupId>com.everhaven</groupId>
    <artifactId>everhaven-core</artifactId>
    <version>0.0.1-SNAPSHOT</version>
</dependency>
```

> 构建命令是操作说明，**并不表示本次已在用户环境执行**。Core 模块尚无测试源码；真实宿主集成及稳定版本发布记录仍待验证。POM 中 `0.0.1-SNAPSHOT` 仅为当前版本字段，不代表生产级稳定性或 Maven Central 发布。

## ✅ 继续审查时的验收标准

1. **消费者**：给出业务引用或重复问题的真实位置。
2. **契约**：说明输入、不变量、返回与错误语义，消除注释/代码矛盾。
3. **边界**：谁拥有实现、资源生命周期、配置与失败处理？
4. **证据**：单元测试、集成路径、构建与实际运行分别记录；缺失明确标注。
5. **取舍**：保留、修正、下沉、暂停或删除必须有具体理由，不因模块原来存在就复制。

**本模块文档维护规则**：Core 的 API、行为、审查与并发边界写在此处；[项目根 README](../README.md) 只放定位、模块索引和全仓入门说明。更多项目约定见 [AGENTS.md](../AGENTS.md)。

---

[← EverHaven Framework](../README.md) · [源代码](src/main/java/com/everhaven/core)
