# 🌐 everhaven-i18n

**独立的服务端国际化能力库 · Java 25 · 0.0.1-SNAPSHOT**

[项目首页](../README.md) · [Core SPI](../everhaven-core/src/main/java/com/everhaven/core/i18n/I18nMessageResolver.java) · [源码](src/main/java/com/everhaven/i18n) · [测试](src/test/java/com/everhaven/i18n)

> [!IMPORTANT]
> 当前处于基础设施解耦阶段。JDBC、Spring 自动配置及 Spring 依赖已移除；Classpath Resolver、Management、Runtime Service 的源码暂时整体注释，尚不是可调用 API。

## ✨ 当前能力

| 组件 | 状态与职责 |
| --- | --- |
| [StoreI18nMessageResolver](src/main/java/com/everhaven/i18n/resolver/StoreI18nMessageResolver.java) | 可用源码：按完整 Key 查询当前 Owner 的译文，支持回退与参数格式化 |
| [I18nStore](src/main/java/com/everhaven/i18n/store/I18nStore.java) | SPI：批量读取、版本化写入与并发控制；无内置实现 |
| [LocalBaseLocalePolicy](src/main/java/com/everhaven/i18n/runtime/LocalBaseLocalePolicy.java) | 校验语言格式并提供固定基础语言 |
| [I18nRules](src/main/java/com/everhaven/i18n/validation/I18nRules.java) | Key、Locale、ID、版本、文本与位置占位符校验 |
| [model](src/main/java/com/everhaven/i18n/model) / [I18nFailure](src/main/java/com/everhaven/i18n/management/I18nFailure.java) | 不可变数据模型、Bundle 与稳定失败码 |
| [I18nChangePublisher](src/main/java/com/everhaven/i18n/runtime/I18nChangePublisher.java) | 通知契约；无默认实现，事务提交后通知由适配器保证 |
| [技术消息资源](src/main/resources/i18n) | 默认、简体中文、英文 properties；当前无可执行 Classpath Resolver |

## 🧩 架构边界

```mermaid
flowchart LR
    Host["宿主应用"] --> Resolver["Store Resolver"]
    Resolver --> Policy["Locale Policy"]
    Resolver --> SPI["I18nStore SPI"]
    Adapter["宿主持久化适配器"] -. implements .-> SPI
    Adapter --> Storage[("Owner 数据源")]
```

- 生产依赖仅直接声明 `everhaven-core`；测试使用 JUnit Jupiter、Mockito、AssertJ。
- 宿主负责 Store 实现、数据所有权、事务、审计、装配及 HTTP 入口；当前 SPI 仍包含 Schema、版本和排他读取等持久化语义，后续重构。
- 技术消息与业务消息是独立来源；不根据 `framework.` 前缀自动切换解析器。
- 不提供缓存、跨实例广播、数据库迁移或自动配置。

## 🚀 使用方式

宿主先实现并提供 `I18nStore`，再直接构造解析器，无需 Spring 容器。

```java
var resolver = new StoreI18nMessageResolver(
        store, new LocalBaseLocalePolicy("zh-CN"));
String text = resolver.resolve(
        "wms.stock.not_found", Locale.US, "A-001");
```

**当前解析规则：**完整 Key → 启用消息 → 请求语言译文 → 基础语言译文 → 原始 Key。请求语言为空或校验失败时使用基础语言。参数存在时使用 JDK MessageFormat，单引号作为普通文本处理；无参数时返回原文。缺失或停用消息不查询译文，Store 故障直接传播。每次解析访问 Store，不缓存；不保证多次读取具备同一事务快照。

当前校验规则仍限制数字 ID（1–19 位）、部分 BCP 47 格式、Key 长度及纯文本占位符；`Locale.forLanguageTag` 不是完整的严格输入校验。这些是现状，不是未来 SPI 的最终设计。

## 🧪 测试

| 测试 | 覆盖范围 |
| --- | --- |
| [StoreI18nMessageResolverTest](src/test/java/com/everhaven/i18n/resolver/StoreI18nMessageResolverTest.java) | 语言回退、格式化、来源隔离、无缓存、批量读取调用、失败传播 |
| [LocalBaseLocalePolicyTest](src/test/java/com/everhaven/i18n/runtime/LocalBaseLocalePolicyTest.java) | 语言规范化、基础语言、非法输入 |
| [I18nRulesTest](src/test/java/com/everhaven/i18n/validation/I18nRulesTest.java) | Key、Locale、ID、版本、文本边界与占位符 |
| [I18nBundleTest](src/test/java/com/everhaven/i18n/model/I18nBundleTest.java) | 防御性复制、不可变 Map、空值 |
| [I18nFailureTest](src/test/java/com/everhaven/i18n/management/I18nFailureTest.java) | 稳定失败语义 |
| [FrameworkMessagesTest](src/test/java/com/everhaven/i18n/resource/FrameworkMessagesTest.java) | UTF-8 资源加载、各语言 Key 一致、译文非空 |

从仓库根目录运行（JDK 25、Maven；独立 BOM 需先安装）：

```bash
mvn -f everhaven-bom/pom.xml install
mvn -pl everhaven-i18n -am clean verify
mvn -pl everhaven-i18n -am dependency:tree
```

测试源码不等于通过记录。本次未执行 Maven 构建；Mock 验证的是调用契约，而非真实 SQL、事务、锁或 Owner 隔离。

## 🛠️ 后续待完成

- 重构持久化 SPI、事务工作单元与提交后通知。
- 恢复 Management、Runtime 与 JDK Classpath Resolver，并补齐对应单元测试。
- 通过真实宿主适配器验证唯一性、并发更新、回滚、快照及通知语义。
- [Bundle 缓存与多实例一致性](https://app.notion.com/p/417cd4dc1e9081cfa5cbc59f9c0fcb60) 仍属于后续研究。

---

[返回 EverHaven Framework](../README.md) · [协作规则](../AGENTS.md)
