# everhaven-bom

> **当前状态：保留的 Maven 模块占位；未形成有效的依赖版本管理清单。**

[← 返回项目首页](../README.md) · [查看 POM](pom.xml)

## 职责

BOM（Bill of Materials）适合在多个真正的消费者需要**统一管理依赖版本**时提供版本约束。

当前 [`pom.xml`](pom.xml) 只有 `groupId`、`artifactId`、`version` 和 Java 编译属性；**没有 `dependencyManagement` 版本清单，也没有经验证的导入/发布流程**。

因此：

- 不要把当前模块宣传为可直接应用的第三方依赖版本平台。
- 不要仅因为“Framework 应该有 BOM”就添加一批未使用的依赖。
- 在真实多个模块出现共享版本管理需求时，再明确受管坐标、版本兼容、导入方式与回归证据。
- 配置 Maven BOM 时，需要单独核查 `type=pom` / `scope=import` 的消费者用法及发布链路。

## 验收前提

至少给出实际消费模块、版本对齐收益、有效的 Maven dependency tree / 构建证据，并确认该 BOM 与父 POM 的职责关系。

文档分层和维护要求见 [AGENTS.md](../AGENTS.md)。本文件描述当前事实，不代表 BOM 功能已获实施批准。
