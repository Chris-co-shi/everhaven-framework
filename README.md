<div align="center">
  <h1>🌿 EverHaven Framework</h1>
  <p><strong>Small contracts. Clear boundaries. Reliable foundations.</strong></p>
  <p><em>For my daughter — may the things we build have a quiet, enduring haven.</em></p>
  <p>
    <img alt="Java 25" src="https://img.shields.io/badge/Java-25-1F6FEB?style=flat-square" />
    <img alt="Maven" src="https://img.shields.io/badge/Build-Maven-8B5CF6?style=flat-square" />
    <img alt="Architecture Review" src="https://img.shields.io/badge/Status-Architecture%20Review-E1A23B?style=flat-square" />
    <img alt="MIT License" src="https://img.shields.io/badge/License-MIT-10B981?style=flat-square" />
  </p>
  <p><strong>中文</strong> · <a href="everhaven-core/README.md">Core</a> · <a href="everhaven-i18n/README.md">I18n</a> · <a href="everhaven-bom/README.md">BOM</a> · <a href="AGENTS.md">协作规则</a></p>
</div>

---

## ✨ 项目定位

**EverHaven** 是从 [MOM Platform](https://github.com/Chris-co-shi/mom-platform) 中按真实复用需求逐步提取的 Java 公共组件项目。目标是沉淀职责明确、可测试、可替换的基础能力，而不是完整复制旧 MOM 或预先搭建“大而全”的框架。

**当前工程方向**：优先审查、完善 Framework；旧 WMS 的业务实现不作为新 WMS 的默认复用基线。旧仓库仅在出现具体业务或工程问题时作为参考。没有生产用户与实际业务验证的代码，不应直接称为可复用的成熟产品能力；公共组件同样要经消费者与运行测试检验。

> [!IMPORTANT]
> **状态：i18n 核心能力已完成源码重构，整仓仍属 Work in Progress。** JDBC 与 Spring 依赖已移除；真实宿主集成及构建验收待完成。当前版本 `0.0.1-SNAPSHOT` 不代表稳定发布。

## 🧭 模块导航

| 模块 | 当前职责 | 文档 |
| --- | --- | --- |
| **everhaven-core** | 不依赖 Spring Web 实现的纯 Java 契约：错误码、i18n SPI、分页、`Result<T>`、ID 接口 | [Core README](everhaven-core/README.md) |
| **everhaven-i18n** | Classpath / Store 消息解析、Locale 回退、格式化、Runtime Bundle、聚合管理与事务 SPI | [I18n README](everhaven-i18n/README.md) |
| **everhaven-bom** | 管理 Core 与 I18n 的版本；独立消费与构建流程尚待验证 | [BOM README](everhaven-bom/README.md) |
| **AGENTS.md** | 项目文档归属、证据标准和协作边界 | [协作约定](AGENTS.md) |
| **来源仓库** | 原 MOM 中 Framework 和业务代码的历史参考 | [mom-platform](https://github.com/Chris-co-shi/mom-platform) |

**模块细节只写在模块 README；根 README 负责项目定位、导航和构建入口。**

## 🧱 代码结构与装配边界

```text
everhaven-framework/
├── README.md
├── AGENTS.md
├── pom.xml                 # Maven 父 POM；当前 Reactor 包含 core、i18n
├── everhaven-bom/         # 独立 BOM POM；当前不在根 POM 的 <modules> 中
│   ├── pom.xml
│   └── README.md
├── everhaven-core/
│   ├── pom.xml
│   └── README.md
└── everhaven-i18n/
    ├── pom.xml
    ├── README.md
    └── src/main/
        ├── java/com/everhaven/i18n/
        └── resources/i18n/framework-messages*.properties
```

- **Core 定义契约**：不引入 Spring、数据库或 Web 基础设施；`Result<T>` 是纯数据 HTTP JSON 信封的明确例外，不是 Application 层业务返回类型。
- **I18n 提供能力**：Classpath / Store Resolver、Runtime Bundle 与 ManagementService 均有有效源码；业务 Key 不通过 `framework.` 前缀自动路由。
- **宿主负责装配与资源**：数据源、事务管理器、ID / Clock、Resolver 的选择及 HTTP / 后台入口均不由 Core 决定。
- **不预付架构复杂度**：不为尚未出现的第三种翻译来源增加 Router、策略注册表或责任链。

## 🧩 Web 与 JSON 复用裁决（2026-11-15）

| 议题 | 当前决策 |
| --- | --- |
| WebMVC 模块 | **暂不建立 `everhaven-webmvc`**：旧 MOM 的通用 Web 能力较少，不因历史模块存在就直接迁移。 |
| 公共 API 契约 | `Result<T>`、`PageQuery<T>`、`PageResult<T>` 已位于 Core；**自有普通 JSON API** 约定统一使用 `Result<T>`。 |
| HTTP 适配 | Validation、异常到 HTTP/Result 的映射、Security 401/403 入口等由宿主应用负责；文件下载、SSE、OAuth2/OIDC 标准端点不机械包装为 JSON 信封。 |
| 功能专属接口 | i18n 的管理/运行时 HTTP Controller 按实际复用需求提供专属 Adapter；**Code Rule 定位为业务工具，不纳入 EverHaven Framework**。 |
| JSON 行为 | 先在宿主应用定义和验证 ID、时间、精度、Enum、Null 等协议规则，优先使用 Spring Boot / Jackson 原生机制；暂不建立 `everhaven-json`。 |
| 后续提取条件 | 当多个真实应用重复相同的 HTTP/JSON 适配实现，并有可检查的集成测试后，再评估独立支持模块。 |

具体数据契约及尚待验证项见 [Core README](everhaven-core/README.md)；i18n HTTP 边界见 [I18n README](everhaven-i18n/README.md)。本表是**设计决策与已核对源码的区分记录**，并不表示 JSON 配置或 HTTP 统一异常适配已实现。

## 🚀 本地构建入口

需要 JDK 25 和 Maven；当前仓库不带 Maven Wrapper。

```bash
git clone https://github.com/Chris-co-shi/everhaven-framework.git
cd everhaven-framework
java -version
mvn -version

# 根 POM 导入了独立 BOM，但 <modules> 尚不包含 BOM；先安装该 BOM
mvn -f everhaven-bom/pom.xml install

# Reactor：Core + I18n 及其模块依赖
mvn -pl everhaven-i18n -am clean verify
```

> 以上是**建议执行的命令**，不是本次文档修改中已通过的构建记录。构建失败应根据实际 Maven 输出定位；不能将 `-DskipTests` 视作测试通过的证据。具体配置与待验证风险见 [I18n README](everhaven-i18n/README.md)。

## ✅ 工程原则与成熟度

1. **Consumer first**：有可说明的真实使用场景，再提取共享能力。
2. **明确归属**：数据 Owner、事务管理器、异常出口、线程/连接资源与通知机制有明确责任方。
3. **证据分层**：区分代码静态存在、构建成功、单测通过、集成运行和生产使用。
4. **按需复用**：旧 MOM Framework 仅在经过审查后迁移；旧 WMS 业务先不逐模块搬运。
5. **延后性能扩展**：JVM Bundle 缓存、跨实例失效与可靠通知作为后续独立实验，当前并未实现。

### 当前已知的验证边界

- **已核对源码**：i18n 已移除 JDBC 与 Spring 自动配置，保留 Store Resolver、独立读取与管理 SPI、规则及聚合模型；ManagementService 已恢复，一致性读取与写入依赖宿主工作单元；Classpath Resolver 与 Runtime Bundle 已恢复；真实宿主适配与集成测试待完成。
- **尚缺完整证据**：真实宿主装配、事务/数据库集成、全部测试绿灯、跨 JVM 通知、生产运行。
- **阶段清理不等于功能验收**：已知风险应继续保留在模块文档中，不把阶段收束误写为生产就绪。

## 📄 License

项目采用 [MIT License](LICENSE)。迁移代码的来源与适用许可应按文件及依赖逐项核对。

---

<div align="center">
  <p><strong>Keep the core small. Let real problems shape the framework.</strong></p>
</div>
