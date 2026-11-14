# everhaven-core

> **模块定位** · 与 Spring / Web / 数据库无关的最小 Java 契约。  
> **当前阶段** · 已被独立 i18n 模块引用；尚未完成跨应用集成验收。

[← 返回项目首页](../README.md) · [查看源代码](src/main/java/com/everhaven/core)

---

## 🎯 设计边界

`everhaven-core` 只承载**有真实消费者、语义稳定、无需特定基础设施即可理解的共享类型**。

- **放在 Core**：少量稳定的值类型、通用契约、与运行环境无关的不变量。
- **不放在 Core**：请求 Filter、Spring Security、ORM、Redis、线程池、虚拟线程执行器、日志/追踪实现、事务与任何 WMS 业务模型。
- **默认使用原生能力**：JDK 已经解决的问题不再重复发明一层框架。
- **不以代码存在证明已交付**：有源文件 ≠ 有可编译 API ≠ 有消费者 ≠ 经过运行验证。

## 📦 当前内容

以下来自当前 `main` 源码，不是已完成迁移或产品 API 承诺。

| 包 | 关键类型 | 现状 | 责任与限制 |
| --- | --- | --- | --- |
| [`error`](src/main/java/com/everhaven/core/error/ErrorCode.java) | `ErrorCode` | **有效源码** | 统一机器错误码、消息 Key 和默认消息；HTTP 映射由上层处理 |
| [`i18n`](src/main/java/com/everhaven/core/i18n/I18nMessageResolver.java) | `I18nMessageResolver` | **有效源码** | 只定义翻译解析 SPI；具体 Classpath/Store 实现位于 everhaven-i18n |
| [`page`](src/main/java/com/everhaven/core/page/PageQuery.java) | `PageQuery<T>`、[`PageResult<T>`](src/main/java/com/everhaven/core/page/PageResult.java) | **有效源码** | 不绑定数据库分页框架；参数默认值和结果一致性待审查 |
| [`id`](src/main/java/com/everhaven/core/id/IdGenerator.java) | `IdGenerator` | **有效源码** | 定义 `String nextId()`；十进制 ID 的约束尚待验证 |
| [`security`](src/main/java/com/everhaven/core/security) | `AuditActor` 等 | **源码整体注释** | 旧审计模型草案；当前不提供可用 Java 类型 |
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

**已发现消费者**：[`everhaven-i18n`](../everhaven-i18n/README.md) 的 Classpath / Store Resolver 均实现此 SPI；真实业务宿主的调用与集成验收仍待证明。

### `page` — 分页契约（存在已知问题）

`PageQuery<T>` 接收 `params`、`pageNo`、`pageSize`。**当前实际代码会把小于 1 的页码改为 1，把小于 1 的页大小改为 10**；它不拒绝 `params == null`。

> ⚠️ 当前 `PageQuery` JavaDoc 仍写着“非法输入不做静默纠正”及“params 不能为空”，与实现冲突。这里按实际代码记录，**尚未决定应该默认还是报错**。

`PageResult<T>` 包含记录、页码、页大小、总条数和总页数，提供 `map` 保留分页元数据并映射记录类型。构造函数用 `List.copyOf` 复制列表，但**尚未检验 total/totalPages 等元数据的不变量**。

**待确认**：是否真的需要跨业务统一分页数据结构；校验责任由 Core、Web 还是数据访问适配器承担。不要在审查前盲目修改 API。

### `id` — 尚未明确跨应用复用价值

`IdGenerator` 目前只定义返回字符串 ID 的接口，注释却要求“十进制字符串 ID”，并残留旧 MOM 术语。

**待确认**：这是实际持久化契约，还是既有实现的偶然约束；如果只有一个消费者，优先在消费者所在模块管理。

### `security` 与 `context` — 暂存审查资料

当前两个包中的 Java 文件**整份以注释形式保留**，因此不应在依赖本模块的代码中引用 `AuditActor`、`CurrentActorProvider`、`CorrelationContext` 或 `IdempotencyHeaders` 作为可用 API。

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
    <version>1.0.0</version>
</dependency>
```

> 构建命令是操作说明，**并不表示本次已在用户环境执行**。当前项目尚无测试源码、可核对的运行集成证据和稳定版本发布记录。POM 中 `1.0.0` 仅为当前版本字段，不代表生产级稳定性或 Maven Central 发布。

## ✅ 继续审查时的验收标准

1. **消费者**：给出业务引用或重复问题的真实位置。
2. **契约**：说明输入、不变量、返回与错误语义，消除注释/代码矛盾。
3. **边界**：谁拥有实现、资源生命周期、配置与失败处理？
4. **证据**：单元测试、集成路径、构建与实际运行分别记录；缺失明确标注。
5. **取舍**：保留、修正、下沉、暂停或删除必须有具体理由，不因模块原来存在就复制。

**本模块文档维护规则**：Core 的 API、行为、审查与并发边界写在此处；[项目根 README](../README.md) 只放定位、模块索引和全仓入门说明。更多项目约定见 [AGENTS.md](../AGENTS.md)。

---

[← EverHaven Framework](../README.md) · [源代码](src/main/java/com/everhaven/core)
