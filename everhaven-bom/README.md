# everhaven-bom

> **模块定位**：Maven BOM，管理已引用的 Spring Boot 依赖版本及 EverHaven Core 版本。  
> **当前状态**：具备实际 \`dependencyManagement\` 条目；独立使用与多模块构建流程尚未完成验收。

[← 返回项目首页](../README.md) · [查看 POM](pom.xml)

## 当前实际内容

[现有 POM](pom.xml) 声明了：

- \`org.springframework.boot:spring-boot-dependencies:4.1.2\`（通过 \`type=pom\` / \`scope=import\` 导入）。
- \`com.everhaven:everhaven-core:1.0.0\` 版本管理条目。

它**不是空白占位 BOM**，但也不意味着所有第三方依赖都已受控或兼容性已经验证。

## 重要的 Maven 构建边界

根 [\`pom.xml\`](../pom.xml) 当前在 \`dependencyManagement\` 导入本 BOM，**但根 \`<modules>\` 只有 \`everhaven-core\`、\`everhaven-i18n\`，不包含 \`everhaven-bom\`**。因此全新本地仓库可能无法单靠 \`mvn -pl everhaven-i18n -am verify\` 解析这一 BOM。

建议先执行（命令尚未在此次文档修改中实测）：

\`\`\`bash
mvn -f everhaven-bom/pom.xml install
mvn -pl everhaven-i18n -am clean verify
\`\`\`

后续若调整 Reactor 与 BOM 的关系，应一并更新根 README 与本模块说明，并提供可复现的构建证据。POM 中的 \`1.0.0\` 不是稳定发布证明。

## 扩展原则

只有出现真实共享版本管理需要，才补充新的 dependencyManagement 条目。不要把 BOM 变成无人使用的全量依赖清单，也不要将构建命令写成已验证事实。
