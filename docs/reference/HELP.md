# 与当前项目对应的开发参考

先读[项目入口](../../README.md)和[学习路线](../learning/00-learning-roadmap.md)。外部文档解释框架，本地源文件决定本项目实际行为。

## 本地版本依据（A）

- [build.gradle](../../build.gradle)：Spring Boot 3.4.1、dependency-management 插件 1.1.7、Java toolchain 17、JJWT 0.11.5。
- [Wrapper 配置](../../gradle/wrapper/gradle-wrapper.properties)：Gradle 9.3.1。
- [package.json](../../frontend/package.json)与 [package-lock.json](../../frontend/package-lock.json)：分别提供前端版本范围和锁定依赖；不要把 caret 范围当成固定安装版本。

## 官方参考及验证范围

2026-09-27 联网读取了 [Spring Boot 官方仓库 v3.4.1](https://github.com/spring-projects/spring-boot/tree/v3.4.1)，页面标签与本地 Boot 声明相同。可从该标签阅读其源码和文档目录；外部页面可访问不代表本项目的部署已经验证。

原文指向 Boot 4.0.3 的入门链接已移除，不能拿它解释本地 3.4.1 的具体配置或依赖版本。本次访问 Spring 官方 3.4 系列页面时显示 3.4.13，不能作为 3.4.1 精确依赖清单；因此这里不把浮动系列文档列为精确版本依据。

Gradle 9.3.1 固定版 Wrapper 文档本次访问失败；current 入口虽可读取，但会随版本变化，本页不把它作为 9.3.1 已验证参考。Wrapper 当前行为先看本地配置和脚本，官方兼容范围待进一步确认。未为更新参考而改动任何项目依赖。
