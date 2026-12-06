# 📦 everhaven-bom

**EverHaven 模块版本管理 · 0.0.1-SNAPSHOT**

[项目首页](../README.md) · [POM](pom.xml)

## 当前管理范围

| Artifact | Version |
| --- | --- |
| `everhaven-core` | `0.0.1-SNAPSHOT` |
| `everhaven-i18n` | `0.0.1-SNAPSHOT` |

BOM 不再导入 Spring Boot 依赖管理。第三方 BOM（Hutool、JUnit、Mockito、AssertJ）及 Lombok 版本由根 POM 管理，不属于本 BOM 的对外版本契约。

## 构建

本 BOM 尚未加入根 Reactor，因此首次构建需先安装：

```bash
mvn -f everhaven-bom/pom.xml install
mvn -pl everhaven-i18n -am clean verify
```

以上命令尚未在本次文档更新中执行。Snapshot 版本不代表稳定发布；宿主的独立消费仍需验证。

---

[返回 EverHaven Framework](../README.md)
