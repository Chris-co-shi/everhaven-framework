# EverHaven Framework

> **状态：独立化与架构审查中（Work in Progress）**  
> **定位：面向 Java 应用的轻量、可选择性复用的基础契约与工程组件。**  
> 当前仓库由旧 MOM 项目的部分 Framework 代码提取而来，尚不是完整、稳定或经过生产验证的通用框架。

*For my daughter — may the things we build have a quiet, enduring haven.*

## 1. 为什么存在

EverHaven 的目标不是打造另一个 Spring 全家桶，也不是将旧 MOM 的公共模块全部搬过来。它只保留**经真实消费者验证、语义稳定、边界明确**的代码，帮助业务应用减少重复实现，同时避免业务模型与基础设施耦合。

设计约束：

1. **需求先于抽象**：没有明确消费者与重复问题，不新增公共接口或模块。
2. **契约与实现分离**：Core 尽量只表达值对象、通用约束和稳定接口；Web、数据库、安全等适配实现由对应模块或应用承担。
3. **依赖方向清晰**：业务不应因使用 Core 而被强制绑定到 Spring、Redis、ORM 或消息中间件。
4. **失败语义优先**：明确异常、默认值、超时、重试、并发、资源归属与生命周期，不用“统一封装”掩盖风险。
5. **按需提取，不预设架构**：来自旧 MOM 的代码必须重新验证，不因曾经存在就默认适合新项目。
6. **证据驱动**：源码存在、构建成功、集成成功、业务验收分别是不同级别的证据。

## 2. 当前仓库结构

```text
everhaven-framework/
├── pom.xml                  # Maven 聚合与父 POM
├── everhaven-bom/
│   └── pom.xml              # BOM 占位，目前未管理具体依赖版本
└── everhaven-core/
    ├── pom.xml              # JDK 基础契约，无外部业务框架依赖
    └── src/main/java/com/everhaven/core/
        ├── error/           # 稳定错误码契约
        ├── i18n/            # 消息解析接口
        ├── page/            # 分页请求与结果
        ├── id/              # ID 生成接口
        ├── security/        # 审计身份旧草案：当前源码已注释
        └── context/         # 请求上下文旧草案：当前源码已注释
```

当前 Maven 聚合模块只有 `everhaven-bom` 和 `everhaven-core`。**它们不代表旧 MOM 全部 Framework 已迁移**，也不代表新 WMS 已经接入。

### Core：按真实源码标记成熟度

| 包 / 主要类型 | 当前源码状态 | 设计判断与边界 |
| --- | --- | --- |
| `error / ErrorCode` | 有可编译接口源码 | 稳定机器错误码、消息 Key、默认消息；不负责 HTTP 状态映射 |
| `i18n / I18nMessageResolver` | 有可编译接口源码 | 定义解析契约，不包含翻译数据、缓存或具体实现 |
| `page / PageQuery` | 有 record 实现 | 当前对非法页码和页大小静默改为默认值；需要重新审查该行为是否符合 API 契约 |
| `page / PageResult` | 有 record 实现 | 支持列表复制和 `map`；尚未校验分页元数据的一致性 |
| `id / IdGenerator` | 有接口源码 | 仅有生成字符串 ID 的接口；“十进制字符串”及旧 MOM 注释待清理和验证 |
| `security / *` | Java 文件目前整体注释 | 旧审计 Actor 契约草案，不属于当前可调用 API；需审查真实消费者 |
| `context / *` | Java 文件目前整体注释 | 旧 Correlation / Idempotency 契约草案，不属于当前可调用 API；传播策略待定 |
| `everhaven-bom` | 只有 POM 基础元数据 | 目前没有实际依赖版本清单，不宣称已提供可用的依赖治理 BOM |

> 上表只描述**仓库静态源码**。当前尚未完成构建、自动化测试、运行集成与生产适用性验证；“有实现”不等于“已验收”。

## 3. 核心边界：什么不放入 Core

Core **不管理**以下职责：

- Spring Boot 自动配置、Spring Security Context、HTTP Filter、统一 Web 响应格式；
- JDBC/MyBatis/Redis/消息队列、事务、连接池和数据库审计字段自动填充；
- `ThreadLocal` 的请求生命周期或跨线程上下文传播；
- 线程池创建、虚拟线程执行器、任务队列、调度器、异步重试与拒绝策略；
- WMS 库存、物料、批次、仓库等具体业务模型；
- 不明用途的 `StringUtils`、`BeanUtils`、`DateUtils` 等工具集合。

这些能力应由**拥有其资源与故障语义的应用层或独立基础设施模块**负责。Core 的目标是低耦合，不是集中一切公共代码。

## 4. 并发设计：线程池与虚拟线程

**当前决定：`everhaven-core` 不引入线程池，也不封装虚拟线程。** 本项目以 JDK 25 为当前编译基线，优先使用 JDK 原生并发 API。

### 选择依据

| 场景 | 优先考虑 | 关注点 |
| --- | --- | --- |
| CPU 密集任务 | 有界平台线程池或明确控制的并行计算 | CPU 核数、任务开销、队列和拒绝策略 |
| 大量同步阻塞 I/O | JDK 虚拟线程，按实测决定是否启用 | 下游连接池、外部系统容量、超时、取消和任务数 |
| 定时任务 | 应用所选调度机制 | 重复执行、停机、故障恢复和持久化需求 |
| 消息消费 / 批量写入 | 由消费者和业务 Owner 控制并发 | 幂等、顺序、数据库锁、背压与重试 |
| 异步请求上下文 | 所在技术栈显式传递上下文 | 不假设 `ThreadLocal` 自动跨任务继承 |

`Executors.newVirtualThreadPerTaskExecutor()` 是**每个任务创建一个虚拟线程**，不是可以配置固定大小的“虚拟线程池”；它本身不提供业务并发上限。虚拟线程适合大量等待型任务，不会自动提高 CPU 密集计算速度，也不能替代数据库连接数、资源配额或背压控制。

如未来出现**至少一个真实并发需求**，先在对应应用中比较平台线程池与虚拟线程，记录吞吐、延迟、线程/内存、排队、连接池等待、超时和失败数据，再决定是否提取通用基础设施。即使需要可注入的 `Executor`，也优先使用 JDK 原生接口，不另造一层 Core 抽象。

JDK 24 引入 JEP 491，改善了 `synchronized` 场景下的虚拟线程 pinning；但这**不代表所有阻塞行为和第三方库都无需评估**。

官方资料：

- [Java 25 — Virtual Threads](https://docs.oracle.com/en/java/javase/25/core/virtual-threads.html)
- [OpenJDK JEP 444 — Virtual Threads](https://openjdk.org/jeps/444)
- [OpenJDK JEP 491 — Synchronize Virtual Threads without Pinning](https://openjdk.org/jeps/491)

## 5. 本地构建与使用

### 环境

- **JDK 25**（当前 POM 的 `maven.compiler.source/target` 均为 `25`）
- Maven（使用与 JDK 25 兼容的版本；仓库暂未提供 Maven Wrapper）

检查环境：

```bash
java -version
mvn -version
```

在仓库根目录执行：

```bash
mvn -pl everhaven-core -am clean verify
```

需要将当前模块安装到本地 Maven 仓库时：

```bash
mvn -pl everhaven-core -am install
```

> 这些是预期的本地执行命令，**本 README 编写时未实际运行**；当前仓库尚未发现自动化测试源码，因此不能把 `verify` 成功等同于功能或架构通过验收。

本地安装后，应用可按实际需要声明依赖：

```xml
<dependency>
    <groupId>com.everhaven</groupId>
    <artifactId>everhaven-core</artifactId>
    <version>1.0.0</version>
</dependency>
```

这里的 `1.0.0` 是当前 POM 使用的**项目版本号**，不代表已经发布稳定 1.0 产品，也不代表已上传 Maven Central。依赖消费者仍需自行确定兼容性。

`everhaven-bom` 目前尚不包含 `dependencyManagement` 版本清单，请勿当作已可投入实际使用的 BOM 对外推荐。

## 6. 设计审查与待验证项

当前处于从旧 MOM 提取基础资产的阶段，以下是**待验证问题，不是自动获批的开发任务**：

1. **分页契约**：`PageQuery` 的实际默认值行为与注释存在差异；过滤参数是否允许 `null`，页大小上限由哪一层统一校验？`PageResult` 如何保障元数据有效？
2. **错误与国际化**：哪些真实消费者同时需要 `ErrorCode` 与 `I18nMessageResolver`？错误码是否稳定，缺少翻译资源时如何回退？
3. **审计身份**：旧 `AuditActor` 模型的身份建立者、写入者和失败语义是否形成闭环？如果没有消费者，不恢复为默认公共 API。
4. **关联标识**：是否确实需要自行维护 Correlation 上下文？如果需要，同步调用、异步线程、WebFlux 和消息链路分别怎样传播？
5. **ID 生成**：统一接口是否有跨模块价值？十进制字符串是否属于真实的业务/存储约束？
6. **BOM 与模块边界**：出现实际多模块共享版本的需求后再配置 BOM；不为模块数量而拆分。
7. **测试与维护**：补足真实契约的单元测试、兼容性与错误路径测试，并清理从旧 MOM 复制过来的不准确注释。

审查每个公共能力时，至少记录：

| 检查项 | 必须回答 |
| --- | --- |
| 消费者 | 谁正在使用？没有它会产生什么重复或问题？ |
| 责任归属 | 谁管理实现、配置、生命周期和失败处理？ |
| 依赖 | 是否迫使其他模块引入不必要的库或运行时？ |
| 边界 | 哪些场景明确不支持？ |
| 证据 | 源码位置、测试、真实调用、性能或故障记录是什么？ |
| 决策 | 保留、调整、下沉、暂缓或移除，以及原因 |

## 7. 开发约定

- 默认以 **需求 → 本人设计判断 → 源码/实验反证 → 最小实现 → 验收** 推进。
- 新抽象需要明确真实消费者；必要时优先直接使用 JDK / 框架原生 API。
- 业务专属类型留在业务 Owner，不因为被两处引用就无条件提升到 Core。
- 公共 API 变更需同时评估现有消费者、错误语义和兼容性。
- 不把静态文档结论冒充已运行的性能、正确性或安全验证。
- 本仓库当前仅用于独立化与审查；**未宣称可用于生产环境**。

## 8. 来源与许可

- 来源项目：[MOM Platform](https://github.com/Chris-co-shi/mom-platform)
- 当前项目：[EverHaven Framework](https://github.com/Chris-co-shi/everhaven-framework)
- 许可证：[MIT License](LICENSE)

---

**原则：Build only what real consumers need. Keep the core small, explicit, and dependable.**
