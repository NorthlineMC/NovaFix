# NovaFix

NovaFix is an unofficial Paper plugin that fixes two Nova inventory issues in memory. It leaves the installed Nova JAR unchanged.

NovaFix 是一个独立的 Paper 插件，修复 Nova 物品浏览器的装饰格点击和默认分类读取问题。无需修改 Nova 文件、安装客户端模组或添加新的 JVM 参数。

## 修复内容

| 场景 | 启用 NovaFix 后 |
| --- | --- |
| 手持物品点击 Nova 菜单中的 `NoSlotItem` 装饰格 | 左右键均不执行丢弃操作，物品留在光标上 |
| 缺少 `item_categories.yml`，Nova 将配置根节点解析为 `{}` | 使用默认分类，避免打开 `/nova items` 时报告数组解析错误 |

其他自定义分类仍由 Nova 解析。客户端的格子高亮、Jade 提示和服务器资源包托管不在本插件的处理范围内。

## 兼容环境

| 组件 | 已验证版本 |
| --- | --- |
| Java | 25 |
| Paper | 26.3 build 277 |
| [Nova](https://github.com/xenondevs/Nova) | 0.25.0-alpha.11 for MC 26.3 |

插件依赖 Nova 内部类和方法签名，因此会核对 Nova JAR 的 SHA-256。即使版本号相同，文件哈希不匹配也会禁用 NovaFix。当前支持的哈希为

```text
a85f346940ff29211ab6fbf3df855d5b618fac85589f1d523e1d2c32bbc188a9
```

## 从源码构建

准备 JDK 25 和 PowerShell 7。构建脚本从已启动过的 Paper 26.3-277 服务端目录读取 `libraries/` 下的依赖，不会启动或修改该服务器。

在仓库根目录运行以下命令，将示例路径换成你的 Paper 所在目录。

```powershell
./build.ps1 -PaperHome 'D:\Minecraft\Paper'
```

也可以设置环境变量 `PAPER_HOME` 后运行 `./build.ps1`。构建产物为 `build/NovaFix.jar`。

## 安装与验证

1. 正常关闭服务器，确认已经安装受支持的 Nova，并保留 Nova 原有的 `-javaagent` 启动参数。
2. 将 `build/NovaFix.jar` 放入服务器的 `plugins/` 目录，启动服务器。
3. 确认启动日志中出现 `[NovaFix] Applied 2 fixes in memory`。
4. 使用有权限的玩家执行 `/nova items`，确认分类正常显示。用普通物品分别左击和右击装饰空格，检查光标上的数量是否保持不变。

## 原理与维护

[NovaFix.java](src/main/java/local/novafix/NovaFix.java) 通过 Nova 自带的 Origami 获取 Java Instrumentation，使用 JDK Class-File API 在内存中修改两个方法。完成转换后立即移除转换器。

- `NoSlotItem.handleClick` 直接返回。
- `ConfigStorage$ConfigProviderImpl.deserializeFirstOrNull` 仅在读取 `nova:item_categories` 根节点且值为空对象时返回缺省结果。

卸载时请停服，移走 `plugins/NovaFix.jar` 后重新启动。热卸载不会撤销当前 JVM 已应用的修改。

升级 Nova 前请核对兼容性。Windows 上运行中的 Java Agent 可能锁定 Nova JAR，请停服后离线替换，避免将 Nova 本体放入 `plugins/update/`。

## 许可证

NovaFix 使用 [Apache License 2.0](LICENSE)。[Nova](https://github.com/xenondevs/Nova/tree/0.25.0-alpha.11) 由其维护者按 LGPL-3.0-or-later 授权，需单独安装。本项目与 Nova 官方团队无隶属关系。
