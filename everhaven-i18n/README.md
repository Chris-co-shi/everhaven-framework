# 🌐 everhaven-i18n

**独立的服务端国际化能力库 · Java 25 · 0.0.1-SNAPSHOT**

[项目首页](../README.md) · [Core SPI](../everhaven-core/src/main/java/com/everhaven/core/i18n/I18nMessageResolver.java) · [源码](src/main/java/com/everhaven/i18n) · [测试](src/test/java/com/everhaven/i18n)

> [!IMPORTANT]
> 当前处于基础设施解耦阶段。JDBC、Spring 自动配置及 Spring 依赖已移除；ManagementService 与一致性读取 Resolver 已恢复或重构为可调用源码；Classpath Resolver、Runtime Bundle Service 尚未恢复。真实宿主适配器和集成验证仍待完成。

## ✨ 当前能力

| 组件 | 状态与职责 |
| --- | --- |
| [StoreI18nMessageResolver](src/main/java/com/everhaven/i18n/resolver/StoreI18nMessageResolver.java) | 可用源码：按完整 Key 查询当前 Owner 的译文，支持回退与参数格式化 |
| [I18nReadStore](src/main/java/com/everhaven/i18n/store/I18nReadStore.java) | Runtime 读取 SPI；宿主提供实现 |
| [ValidatedI18nReadStore](src/main/java/com/everhaven/i18n/store/ValidatedI18nReadStore.java) | 校验 SPI 返回值、查询范围与唯一性；工作单元自动装配 |
| [I18nManagementQueryStore](src/main/java/com/everhaven/i18n/store/I18nManagementQueryStore.java) | 只读管理查询 SPI |
| [I18nManagementStore](src/main/java/com/everhaven/i18n/store/I18nManagementStore.java) | 管理端聚合读取与原子条件写入 SPI；宿主提供实现 |
| [ValidatedI18nManagementStore](src/main/java/com/everhaven/i18n/store/ValidatedI18nManagementStore.java) | 校验管理 SPI 的返回值、聚合内容及版本推进；ManagementService 经工作单元自动接入 |
| [I18nUnitOfWork](src/main/java/com/everhaven/i18n/transaction/I18nUnitOfWork.java) / [ValidatedI18nUnitOfWork](src/main/java/com/everhaven/i18n/transaction/ValidatedI18nUnitOfWork.java) | 一致性读取、原子写入、提交后任务及回调作用域防御；宿主提供事务实现 |
| [I18nManagementService](src/main/java/com/everhaven/i18n/management/I18nManagementService.java) | 创建/查询/更新消息及单语言译文保存，聚合版本控制 |
| [LocalBaseLocalePolicy](src/main/java/com/everhaven/i18n/runtime/LocalBaseLocalePolicy.java) | 校验语言格式并提供固定基础语言 |
| [I18nRules](src/main/java/com/everhaven/i18n/validation/I18nRules.java) | Key、Locale、上下文、版本、文本与位置占位符校验 |
| [model](src/main/java/com/everhaven/i18n/model) / [I18nFailure](src/main/java/com/everhaven/i18n/management/I18nFailure.java) | 不可变数据模型、Bundle 与稳定失败码 |
| [I18nChangePublisher](src/main/java/com/everhaven/i18n/runtime/I18nChangePublisher.java) | 类型化变更事件交付契约；实际提交后由工作单元调度，无默认发布器 |
| [技术消息资源](src/main/resources/i18n) | 默认、简体中文、英文 properties；当前无可执行 Classpath Resolver |

## 🧩 架构边界

```mermaid
flowchart LR
    Host["宿主应用"] --> Resolver["Store Resolver"]
    Resolver --> Policy["Locale Policy"]
    Resolver --> Work["Validated UnitOfWork"]
    Management["ManagementService"] --> Work
    Work --> Guard["Scoped Validated Stores"]
    Guard --> SPI["I18nReadStore SPI"]
    Guard --> ManagementSPI
    Work --> Tx["宿主事务适配器"]
    Tx --> Storage
    Adapter["宿主持久化适配器"] -. implements .-> SPI
    ManagementSPI["I18nManagementStore SPI"] --> Aggregate["Versioned Aggregate"]
    Adapter -. implements .-> ManagementSPI
    Adapter --> Storage[("Owner 数据源")]
```

- 生产依赖仅直接声明 `everhaven-core`；测试使用 JUnit Jupiter、Mockito、AssertJ。
- 宿主负责 Store 实现、数据所有权、事务、审计、装配及 HTTP 入口；Runtime SPI 仅使用稳定消息键及语言标签；管理 SPI 使用完整聚合及聚合版本；旧版混合读写 SPI 已移除。
- 技术消息与业务消息是独立来源；不根据 `framework.` 前缀自动切换解析器。
- 不提供缓存、跨实例广播、数据库迁移或自动配置。

## 🚀 使用方式

宿主提供 `I18nUnitOfWork`，在对应回调内装配同 Owner 的 Store。Framework 不提供生产事务适配器，也无需 Spring 容器。

```java
var resolver = new StoreI18nMessageResolver(
        unitOfWork, new LocalBaseLocalePolicy("zh-CN"));
String text = resolver.resolve(
        "wms.stock.not_found", Locale.US, "A-001");
```

**当前解析规则：**规范化完整 Key → 启用消息 → 请求语言译文 → 基础语言译文 → 原始 Key。请求语言为空或校验失败时使用基础语言。参数存在时使用 JDK MessageFormat，单引号作为普通文本处理；无参数时返回原文。缺失或停用消息不查询译文，Store 故障直接传播。每次解析访问 Store，不缓存；消息及候选译文必须由宿主在同一一致性读取视图中提供。

## 🛡️ 契约与防御

| 边界 | 保证 |
| --- | --- |
| Message | Key 与可空 context 规范化；显式状态或使用双参数构造器默认启用 |
| Translation | Key、Locale、非空纯文本及位置占位符合法 |
| Aggregate | 完整译文快照，同一 Key、Locale 唯一、占位符集合一致；按 Locale 排序 |
| Versioned | value 非空，version 非负；不执行并发控制或深拷贝 |
| Bundle | 保留原始请求语言，实际语言合法；规范 Key、非空文案、不可变 Map |
| ReadStore | Optional/List 非空，消息身份匹配、译文范围正确、组合唯一；结果集合不可变 |

宿主没有启停字段时，可用 `new I18nMessage(key, context)`。已有状态字段却返回 null 时应显式拒绝；核心无法识别被反序列化或映射为 false 的缺失状态。

- 合法缺失、停用 → 返回原始 Key。
- SPI 返回非法数据 → 抛出 `I18nStoreContractException`，不静默回退。
- 底层访问失败 → 原异常传播。
- 输入非法 → 拒绝。语言标签使用严格 BCP 47 解析，同时保留现有受支持格式范围；Key 查询统一小写，回退保留原 Key。
- 聚合构造保证快照内的跨译文占位符一致性；快照是否完整、Owner 隔离、实际查询次数及事务一致性仍需宿主集成测试。

## 📦 管理端聚合与并发契约

`I18nMessageAggregate` 表示一个 Message 和全部 Translation，允许暂时没有译文。管理端通过 `Versioned<I18nMessageAggregate>` 读取或写入；运行时继续使用无版本的模型。

| 操作 | 行为 |
| --- | --- |
| findAggregate | 完整聚合及版本来自同一一致性视图 |
| findAllMessages | 包含启用和停用消息；返回各自聚合版本 |
| findDuplicateMessageKeys | 同 Locale 精确文本查询，仅提示，不约束写入 |
| create | 原子创建完整聚合，不覆盖已有 Key |
| replace | 按预期版本原子替换完整聚合；任何修改均推进聚合版本 |

`replace` 不是 PATCH：未包含的译文不再属于新状态，但不要求物理删除后重建。即使内容未变化，成功替换也须推进版本；版本必须严格递增、不可回绕或自动重试。初始版本由适配器决定且非负。

条件写入拒绝使用 `I18nStoreWriteException`（DUPLICATE_KEY、NOT_FOUND、VERSION_CONFLICT、VERSION_EXHAUSTED）；访问故障保留原异常。装饰器能验证可观察返回值，但不能证明真实 CAS、提交或回滚。

> [!WARNING]
> ManagementService 自动接入防御工作单元；宿主不得先提交再校验。直接使用 Store SPI 或绕过工作单元不享有该服务的事务防御。

## 🔄 工作单元与提交后通知

| 入口 | 回调能力 |
| --- | --- |
| readRuntime | 只读 Runtime Store、一致性读取视图 |
| readManagement | 只读 Management Query Store |
| writeManagement | 聚合读写、CAS、afterCommit 注册 |

回调必须在调用线程同步执行一次，无法进入事务时可以不执行；不重试，不吞掉失败。兼容外层事务必须加入，不兼容则拒绝。Store/Context 仅在当前回调有效。工作单元自动装配 ValidatedStore，并在回调返回前拒绝被业务捕获的 Store 失败。适配器必须回滚或将外层事务标记 rollback-only。加入外层事务时，方法返回不代表最终提交。

```java
var service = new I18nManagementService(unitOfWork, localePolicy, publisher);
var created = service.createMessage("wms.stock.title", "库存页面标题");
var translated = service.saveTranslation("wms.stock.title", "zh-CN",
        "库存", created.version());
```

所有编辑（含首次译文）需要读取时的聚合版本。单 Locale 编辑保留其他译文；跨语言占位符不一致拒绝。暂不提供删除、重命名或整组占位符签名迁移用例。创建默认启用仅通过双参数 API 明确选择。

- 新建启用消息、启停切换、基础语言译文变化：ALL_LOCALES。
- 其他可见译文变化：LOCALE；停用消息的译文编辑、上下文修改、无变化替换不通知。
- `I18nChangedEvent` 携带 Key、聚合版本及明确 Scope，不使用通配符 Locale。
- 实际最外层提交后、其工作单元返回前同步执行通知；内层返回不等待外层提交。回滚或提交失败不通知。通知异常不得伪装成写入失败，宿主记录、补偿且继续其他任务。
- 防御层可观察回调次数、线程、结果、过期能力及回调内提前通知，但无法证明真实提交时机、CAS、隔离和 Owner 边界；某些宿主违规只能在适配器返回后发现，无法撤销已发生的提交。适配器必须通过集成测试。进程崩溃、跨实例可靠交付、提交结果不确定等问题不由本 SPI 消除。

## 🧪 测试

| 测试 | 覆盖范围 |
| --- | --- |
| [StoreI18nMessageResolverTest](src/test/java/com/everhaven/i18n/resolver/StoreI18nMessageResolverTest.java) | 语言回退、格式化、来源隔离、无缓存、批量读取调用、失败及契约异常传播 |
| [LocalBaseLocalePolicyTest](src/test/java/com/everhaven/i18n/runtime/LocalBaseLocalePolicyTest.java) | 语言规范化、基础语言、非法输入 |
| [I18nRulesTest](src/test/java/com/everhaven/i18n/validation/I18nRulesTest.java) | Key、Locale、context、版本、文本边界与占位符 |
| [I18nMessageTest](src/test/java/com/everhaven/i18n/model/I18nMessageTest.java) / [I18nTranslationTest](src/test/java/com/everhaven/i18n/model/I18nTranslationTest.java) / [VersionedTest](src/test/java/com/everhaven/i18n/model/VersionedTest.java) | 模型构造不变量、默认状态、非法输入 |
| [ValidatedI18nReadStoreTest](src/test/java/com/everhaven/i18n/store/ValidatedI18nReadStoreTest.java) | SPI 违规、范围和唯一性、不可变结果、异常传播 |
| [I18nMessageAggregateTest](src/test/java/com/everhaven/i18n/model/I18nMessageAggregateTest.java) | 聚合身份、Locale 唯一、跨语言占位符、不可变快照 |
| [ValidatedI18nManagementStoreTest](src/test/java/com/everhaven/i18n/store/ValidatedI18nManagementStoreTest.java) | 管理 SPI 违规、条件写入结果、版本推进、失败传播（不证明实际 CAS） |
| [I18nBundleTest](src/test/java/com/everhaven/i18n/model/I18nBundleTest.java) | 防御性复制、不可变 Map、空值 |
| [I18nUnitOfWorkContract](src/test/java/com/everhaven/i18n/transaction/I18nUnitOfWorkContract.java) / [InMemoryI18nUnitOfWorkTest](src/test/java/com/everhaven/i18n/transaction/InMemoryI18nUnitOfWorkTest.java) | 可复用事务行为测试：原子性、嵌套事务、回滚、并发版本、稳定读取、通知 |
| [ValidatedI18nUnitOfWorkTest](src/test/java/com/everhaven/i18n/transaction/ValidatedI18nUnitOfWorkTest.java) | 回调违规、跨线程、失效作用域、写入契约失败回滚 |
| [I18nManagementServiceTest](src/test/java/com/everhaven/i18n/management/I18nManagementServiceTest.java) / [I18nChangedEventTest](src/test/java/com/everhaven/i18n/runtime/I18nChangedEventTest.java) | 管理用例、聚合版本、错误码、事务通知及 Resolver 联动 |
| [I18nFailureTest](src/test/java/com/everhaven/i18n/management/I18nFailureTest.java) | 稳定失败语义 |
| [FrameworkMessagesTest](src/test/java/com/everhaven/i18n/resource/FrameworkMessagesTest.java) | UTF-8 资源加载、各语言 Key 一致、译文非空 |

从仓库根目录运行（JDK 25、Maven；独立 BOM 需先安装）：

```bash
mvn -f everhaven-bom/pom.xml install
mvn -pl everhaven-i18n -am clean verify
mvn -pl everhaven-i18n -am dependency:tree
```

测试源码不等于通过记录。内存适配器位于 test 源码，模拟锁、暂存状态、提交和回滚，不是生产实现。宿主可在自己的集成测试中复用事务契约套件（当前未独立发布测试 JAR），还须验证真实数据库隔离、外层事务和持久性。

## 🛠️ 后续待完成

- 恢复 Runtime Bundle Service 与 JDK Classpath Resolver，并统一回退和格式化策略。
- 实现真实宿主事务适配器并验证实际提交、隔离、回滚与故障语义。
- 通过真实宿主适配器验证唯一性、并发更新、回滚、快照及通知语义。
- [Bundle 缓存与多实例一致性](https://app.notion.com/p/417cd4dc1e9081cfa5cbc59f9c0fcb60) 仍属于后续研究。

---

[返回 EverHaven Framework](../README.md) · [协作规则](../AGENTS.md)
