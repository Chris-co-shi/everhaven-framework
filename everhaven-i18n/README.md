# everhaven-i18n

> **定位**：为服务端提供技术错误的 Classpath 翻译、当前业务 Owner 的动态翻译能力，以及可选的 JDBC 存储实现。  
> **状态**：本轮设计审查已由项目 Owner 决定收束；仍缺完整构建、真实数据库与宿主集成的验收证据，不代表生产可用。

[← 返回项目首页](../README.md) · [Core 解析契约](../everhaven-core/src/main/java/com/everhaven/core/i18n/I18nMessageResolver.java) · [源码](src/main/java/com/everhaven/i18n)

## 🎯 模块职责与边界

| 所在组件 | 负责 | 不负责 |
| --- | --- | --- |
| [Core SPI](../everhaven-core/src/main/java/com/everhaven/core/i18n/I18nMessageResolver.java) | 定义 `resolve(messageKey, locale, args)` | 资源加载、数据库、Web |
| [ClasspathI18nMessageResolver](src/main/java/com/everhaven/i18n/resolver/ClasspathI18nMessageResolver.java) | 读取本 JAR 的 Framework 技术消息 properties | 访问业务数据库 |
| [StoreI18nMessageResolver](src/main/java/com/everhaven/i18n/resolver/StoreI18nMessageResolver.java) | 从当前 Owner 的 Store 精确查询业务 Key、语言回退及参数格式化 | 根据 Key 前缀猜测数据来源 |
| [I18nRuntimeService](src/main/java/com/everhaven/i18n/runtime/I18nRuntimeService.java) | 批量加载当前 Owner 的启用消息，构建不可变 Bundle | HTTP Controller、JVM 缓存 |
| [I18nManagementService](src/main/java/com/everhaven/i18n/management/I18nManagementService.java) | 创建/更新消息与译文，校验占位符、声明事务边界 | 自建数据库连接池或事务管理器 |
| [I18nStore](src/main/java/com/everhaven/i18n/store/I18nStore.java) / [JdbcI18nStore](src/main/java/com/everhaven/i18n/store/JdbcI18nStore.java) | 定义当前 Owner 的持久化契约、提供可选 JDBC 实现 | Schema 迁移、跨服务查询 |
| 应用宿主 / i18n 专属 HTTP Adapter（不在本模块） | Bean 装配、异常来源识别、i18n HTTP/授权入口、数据源和事务基础设施 | 重新实现以上 i18n 用例 |

**已确定的 Web 边界**：不为旧 MOM 中的 i18n Controller 保留一个通用 `everhaven-webmvc` 模块；当多个应用确实需要相同的 i18n HTTP 端点时，再评估可选的 i18n 专属 Web Adapter。该 Adapter 是职责候选，**当前未创建 Maven 模块，也没有内置 Controller**。\n\n**已确定的设计取舍**：只有两种明确的消息来源，不增加 Resolver Router、动态策略注册表或责任链。由**已知异常来源或调用上下文**显式选择解析器，不能仅根据 `framework.*` 前缀推断；数据库中即使存在同名 Key，也应保持相互独立。

```mermaid
flowchart TD
    A[Framework 技术异常调用方] --> C[ClasspathI18nMessageResolver]
    B[业务异常调用方] --> D[StoreI18nMessageResolver]
    C --> E[本地 framework-messages properties]
    D --> F[I18nStore]
    F --> G[(当前业务 Owner 数据库)]
    H[业务 Bundle 调用方] --> I[I18nRuntimeService]
    I --> F
```

> 上图是**设计调用关系**，不是已验证的 MVC 宿主运行链。

## 🌍 Framework 技术消息：本地 Classpath

使用 `ResourceBundleMessageSource` 加载：

```text
src/main/resources/i18n/
├── framework-messages.properties
├── framework-messages_zh_CN.properties
└── framework-messages_en_US.properties
```

源码中的基准 Locale 为 `zh-CN`，关闭宿主机默认 Locale 回退。解析顺序为请求 Locale → 固定基准 Locale → 稳定 `messageKey`。不依赖 `I18nStore`，数据库不可用时仍可使用 Classpath Resolver。

```java
I18nMessageResolver framework = new ClasspathI18nMessageResolver();
String text = framework.resolve("framework.error.internal", Locale.SIMPLIFIED_CHINESE);
```

这里只展示直接构造能力；并不表示 Framework 自动将其注册成某个固定名称的 Spring Bean。

## 🗃️ 当前业务 Owner 的动态翻译

### Store Resolver：单条业务错误

[StoreI18nMessageResolver](src/main/java/com/everhaven/i18n/resolver/StoreI18nMessageResolver.java) 的查找顺序：

1. 按完整 `messageKey` 从当前 Owner 的 Store 读取消息；缺失或停用直接返回 Key。
2. 查询请求 Locale 和基础 Locale 的译文（当前 JDBC 实现使用一次批量译文查询）。
3. 回退：请求语言 → 基础语言 → 稳定 Key。**数据库故障直接传播**，不当作缺失译文。
4. 参数存在时使用 `MessageFormat`，对普通文本中的单引号做转义；无参数时返回原文。

调用契约：`messageKey` 不得为空白；`args` 不得为 `null`（空数组可用）。**不会**因为业务 Key 以 `framework.` 开头而转向 Classpath 解析器。

### Runtime Bundle：批量加载

[I18nRuntimeService.load(requestedLocale)](src/main/java/com/everhaven/i18n/runtime/I18nRuntimeService.java) 批量读取启用的 Message 与所需 Locale 的 Translation，返回 `I18nBundle`（消息 Map 使用 `Map.copyOf`）。当前每次调用都访问 Store，**未实现 JVM 缓存**；是否值得缓存须以实际访问量和 SQL 成本为依据。

### Management：译文管理

- `I18nManagementService` 使用 Spring `@Transactional` 声明本地事务：宿主负责提供/启用匹配的事务管理器，调用需要经过 Spring 事务代理。
- `saveTranslation` 锁定所属 Message 行，校验跨 Locale 的数字位置占位符集合一致，并通过版本号进行并发写入控制。
- [I18nRules](src/main/java/com/everhaven/i18n/validation/I18nRules.java) 校验消息 Key、Locale、纯文本及 `{0}`、`{1}` 等占位符；不把任意 HTML 当作译文。
- [I18nChangePublisher](src/main/java/com/everhaven/i18n/runtime/I18nChangePublisher.java) 仅定义变更通知契约，明确要求**提交后通知、回滚不通知**。本模块**没有默认跨 JVM 广播实现**；由宿主的具体实现兑现 after-commit 语义，不能仅凭接口声明认为已经保证。

## 🔌 JDBC 适配与宿主装配

### 自动配置事实

本模块的 `AutoConfiguration.imports` 仅列入 [I18nJdbcAutoConfiguration](src/main/java/com/everhaven/i18n/autoconfigure/I18nJdbcAutoConfiguration.java)。

```yaml
everhaven:
  i18n:
    jdbc:
      enabled: true
```

该属性设为 `true` 且上下文中不存在自定义 `I18nStore` 时，配置尝试创建 `JdbcI18nStore`。宿主需提供：

- `DataSource`、对应的 `PlatformTransactionManager`（源码要求实际类型为 `DataSourceTransactionManager`，且其 `DataSource` 为同一实例）。
- `IdGenerator`、`Clock`。
- 业务 Schema / 表、必要索引和约束，及事务代理基础设施。

配置还在没有自定义 `I18nLocalePolicy` 时提供 `LocalBaseLocalePolicy("zh-CN")`，**此默认策略不以 JDBC enabled 为条件**。Spring Bean 的装配与 Web 入口由宿主决定，当前 i18n 模块并**不会**自动创建 `I18nRuntimeService`、`I18nManagementService`、各 Resolver 或 HTTP Controller；这符合“i18n 定义与实现能力、宿主负责使用”的约定。

**表名与 Schema 边界**：当前 [JdbcI18nStore](src/main/java/com/everhaven/i18n/store/JdbcI18nStore.java) 固定访问 `i18n_message` 与 `i18n_translation`，没有实现动态 Schema/表名前缀切换；因此由**连接配置/默认 Schema** 决定访问哪一组表，不支持依靠请求参数在多个 Schema 之间切换。模块没有内置 Flyway Migration。

**已知限制**：JDBC 写入的 `created_by` / `updated_by` 当前写入空字符串；与实际审计约束是否兼容需要按宿主 Schema 检验，不能当作已完成的审计身份功能。多数据源/事务管理器选取、默认 Schema 和真实 PostgreSQL 约束同样尚待集成验证。

## 🧪 测试与成熟度

仓库含单元测试、自动配置测试和一个基于 H2 + Mock Store 的 Spring 事务代理测试；**这些文件的存在不代表当前仓库已执行并全部通过**。其中 [StoreI18NMessageResolverTest](src/test/java/com/everhaven/i18n/resolver/StoreI18NMessageResolverTest.java) 仍保留“业务解析器按 framework 前缀转向 classpath”的旧断言，**与现行设计冲突**，需要修正后再宣称回归通过。

```bash
# 仓库根目录；当前独立 BOM 需先安装
mvn -f everhaven-bom/pom.xml install

# 包含 Core 与 i18n 的编译、测试与打包验证
mvn -pl everhaven-i18n -am clean verify
```

仍需实测的验收点：Classpath 不访问 Store、Store 不读取 Framework properties、同名 Key 互不影响、回退/占位符正确、事务提交/回滚及行锁、真实数据库 Schema、宿主装配。尚无生产可靠性证明。

## 🧭 后续研究（不属于本轮 i18n 审查）

已登记 [JVM 本地 Bundle 缓存与多实例一致性](https://app.notion.com/p/417cd4dc1e9081cfa5cbc59f9c0fcb60)：候选方案为 Cache-aside、提交后失效通知与 TTL/版本校验；需实测命中率、通知丢失、并发重建竞态和跨实例一致性。**当前未实现，也不因此启动新的基础设施开发。**

---

[← EverHaven Framework](../README.md) · [项目文档规则](../AGENTS.md)
