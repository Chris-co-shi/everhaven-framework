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
  <p><strong>中文</strong> · <a href="everhaven-core/README.md">Core 模块文档</a> · <a href="AGENTS.md">设计与协作规则</a></p>
</div>

---

## ✨ 项目概览

**EverHaven** 是一个正在独立化与审查的 Java 基础组件项目，从 [MOM Platform](https://github.com/Chris-co-shi/mom-platform) 的公共 Framework 代码中按需提取。

它不是另一个“大而全”的应用框架，也不是对旧模块的整体复制。目标是仅沉淀**真实业务需要、语义稳定、依赖清晰、具备验证证据**的基础契约和工程组件。

> [!IMPORTANT]
> **当前状态：架构审查中 / Work in Progress。** 仓库目前只有 `everhaven-core` 和 `everhaven-bom` 两个 Maven 子模块。尚无充分的自动化测试、应用集成或生产验证证据；Maven 版本字段 `1.0.0` 不代表稳定发布。

## 🧭 从这里开始

| 入口 | 内容 | 进度 |
| --- | --- | --- |
| **[`everhaven-core`](everhaven-core/README.md)** | 错误码、国际化解析、分页、ID 契约；旧审计与请求上下文草案及并发取舍 | 独立审查中 |
| **[`everhaven-bom`](everhaven-bom/README.md)** | 预留的版本管理模块；目前尚未配置依赖版本清单 | 占位 |
| **[协作约定](AGENTS.md)** | README 分层规则、事实/证据边界与维护要求 | 项目级规则 |
| **[原项目](https://github.com/Chris-co-shi/mom-platform)** | 来源代码与历史业务背景 | 只读对照 |

**详细设计、API 行为与待验证事项统一进入模块 README；根目录只承载导航、项目概览和快速入门。**

## 🧱 当前结构

```text
everhaven-framework/
├── README.md                  # 项目门面、导航与快速开始
├── AGENTS.md                  # 持续生效的项目协作约定
├── pom.xml                    # Maven 聚合父 POM
├── everhaven-bom/
│   ├── README.md              # BOM 责任、现状、验收边界
│   └── pom.xml                # BOM 占位；尚无实际版本清单
└── everhaven-core/
    ├── README.md              # Core 职责、API、边界、审查
    ├── pom.xml
    └── src/main/java/com/everhaven/core/
        ├── error/             # ErrorCode
        ├── i18n/              # I18nMessageResolver
        ├── page/              # PageQuery / PageResult
        ├── id/                # IdGenerator
        ├── security/          # 旧审计草案，源码整体注释
        └── context/           # 旧请求上下文草案，源码整体注释
```

## 🧠 工程原则

**01 · Consumer first** — 有真实使用场景，再提取公共抽象。  
**02 · Small core** — Core 不接管 Spring、数据库、线程池和业务事实。  
**03 · Explicit ownership** — 资源、失败、事务与生命周期由真正的责任方管理。  
**04 · Evidence over claims** — 静态源码、可构建、测试通过、业务验收分别标记。  
**05 · Native before wrapper** — 优先使用 JDK 与成熟框架原生 API，避免没有收益的二次封装。

> [!NOTE]
> **关于线程池与虚拟线程**：`everhaven-core` 暂不提供并发执行器或虚拟线程封装。具体原因、JDK 25 依据与工程选型见 [Core · 并发设计](everhaven-core/README.md)。

## 🚀 快速开始

需要 **JDK 25** 和 Maven。当前没有 Maven Wrapper。

```bash
git clone https://github.com/Chris-co-shi/everhaven-framework.git
cd everhaven-framework

java -version
mvn -version

# 从仓库根目录验证 Core 与所需的 Reactor 模块
mvn -pl everhaven-core -am clean verify
```

> 命令仅作为本地执行入口；仓库目前未提供自动化测试源码。本次文档更新也不代表已实际完成构建或运行验证。

依赖示例、当前类型行为与已知不一致，请阅读 [`everhaven-core/README.md`](everhaven-core/README.md)。

## 📍 当前阶段与下一步

- **已存在**：Maven 聚合结构、Core 中的少量无外部框架依赖的接口与类型。
- **仍在审查**：分页边界、错误码消费者、审计身份、请求关联与 ID 生成契约。
- **尚未证明**：正式多应用复用、自动化测试覆盖、稳定发布、生产可用性。
- **暂不扩展**：为了补全 Framework 而增加线程池、虚拟线程组件或旧 MOM 的全部公共模块。

后续的模块引入和架构决策以真实消费者与验证结果为准，不因 README 中出现某项候选能力就视为开发任务已批准。

## 📄 License

基于 [MIT License](LICENSE) 开源许可文件。来源项目与迁移代码的适用约束仍需按具体代码检查。

---

<div align="center">
  <p><strong>Keep the core small. Let real problems shape the framework.</strong></p>
  <p><a href="#-everhaven-framework">回到顶部 ↑</a></p>
</div>
