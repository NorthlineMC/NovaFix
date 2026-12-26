# NovaFix

NovaFix 1.2.0 为 Paper 26.3 上的 [Nova](https://github.com/xenondevs/Nova) 提供两项菜单修复、按玩家协议控制的附属访问权限，以及可选的 Fabric EMI 配方查询。

| 需要的功能 | 安装文件 | 安装位置 |
| --- | --- | --- |
| 修复 Nova 物品菜单 | `NovaFix.jar` | Paper 服务端的 `plugins/` |
| 仅向 26.3 玩家开放附属交互 | `NovaFix.jar` 和 ViaVersion | Paper 服务端的 `plugins/` |
| 在 EMI 查询配方与用途 | `NovaFix-EMI-26.3.jar`、Fabric API 和 [EMI Port Forward](https://modrinth.com/mod/pf-emi/version/GMv7pih4) | Fabric 26.3 客户端的 `mods/` |

服务端修复独立运行，玩家无需安装 EMI。仓库提供源码，两个 JAR 的生成方式见[从源码构建](#从源码构建)。

## 安装与验证

1. 确认服务器使用 Java 25、Paper 26.3 build 277 和 Nova 0.25.0-alpha.11。跨版本限制在 ViaVersion 5.13.2 上验证过。
2. 正常停服，将 `NovaFix.jar` 放入 `plugins/`，保留 Nova 原有的 `-javaagent` 启动参数。若安装露庭 0.1.2，需同时安装 NovaFix 1.2.0。
3. 启动后检查日志中是否出现 `[NovaFix] Applied 2 fixes in memory`。启用 ViaVersion 时还应出现 `ViaVersion addon access enabled`。
4. 用有权限的账号执行 `/nova items`，检查默认分类。用光标拿起物品，分别左击和右击装饰空格，确认物品没有掉落、数量不变。
5. 需要配方查询的玩家安装上表中的客户端文件。先移除旧的 `DewGarden-EMI`，避免重复注册。进服接受 Nova 资源包后，在 EMI 中查看物品配方和用途。若列表没有刷新，可按 `F3+T` 重载资源。

**版本校验**　插件依赖 Nova 内部方法签名。启动时会校验 Nova JAR 的 SHA-256，文件不匹配时停用 NovaFix。当前支持的哈希为

```text
a85f346940ff29211ab6fbf3df855d5b618fac85589f1d523e1d2c32bbc188a9
```

## 服务端行为

[菜单修复](src/main/java/local/novafix/NovaFix.java) 通过 Nova 自带的 Origami 获取 Java Instrumentation，使用 JDK Class-File API 在内存中转换两个方法，完成后移除转换器。磁盘上的 Nova JAR 保持原样。

- `NoSlotItem.handleClick` 忽略装饰格点击，防止误丢物品。客户端仍可能绘制悬停高亮或 Jade 提示。
- `ConfigStorage$ConfigProviderImpl.deserializeFirstOrNull` 在 `nova:item_categories` 根节点是空对象时使用默认分类。其他自定义分类仍由 Nova 解析。

[附属访问控制](src/main/java/local/novafix/AddonAccess.java) 在检测到 ViaVersion 后启用。协议 777 的玩家可正常使用下表中的附属。其他协议仍可进服，插件会限制附属物品使用、合成、放置与破坏、菜单入口和喷气背包起飞，并通过操作栏提示版本要求。

这项限制不删除已有物品，也不停止共享世界的机器或其他插件发起的自动化。相同协议的不同客户端构建无法区分。旧版客户端仍可能缺少新版物品模型。

## EMI 配方覆盖

| 附属 | 当前测试配方数 | 查询内容 |
| --- | ---: | --- |
| Machines | 177 | 工作台、熔炉、粉碎、压板、齿轮、结晶、流体灌注和电动酿造 |
| Logistics | 371 | 管线、储存设备、过滤器和电缆外墙 |
| Jetpacks | 8 | 喷气背包及装甲升级 |
| Simple Upgrades | 5 | 机器升级组件 |
| DewGarden | 6 | 种子获取、种植收获和营火烹饪 |

[EMI 模块](emi/src/Bridge.java) 根据客户端已加载的模型筛选配方。当前测试集共 **567 条**。电动酿造展示基础效果，机器时间按配置中的游戏刻显示。只支持查询，不提供自动填充。

配方在构建时读取，服务端改动不会自动同步到已安装的客户端。修改配方后需重新构建并分发客户端 JAR。更换附属版本时还需核对[物品映射表](emi/resources/novafix-models.txt)，每行依次为 Nova 物品 ID、客户端载体物品和模型 ID。露庭交互配方由 [GardenEmi.java](emi/src/GardenEmi.java) 定义。

## 从源码构建

在仓库根目录使用 PowerShell 7 和 JDK 25。将示例路径改为本机目录。构建脚本只读取游戏安装及服务端依赖，不会启动服务器。

### Paper 插件

准备已运行过的 Paper 26.3 build 277 目录，确保 `libraries/` 已生成，`plugins/` 中有 Nova 和 ViaVersion 的 JAR。即使运行时只使用菜单修复，编译时也需要 ViaVersion。

```powershell
$env:PAPER_HOME = 'D:\Minecraft\Paper'
./build.ps1
```

产物为 `build/NovaFix.jar`。也可通过 `-PaperHome` 指定目录。

### 可选的 Fabric 客户端扩展

沿用上面的 `PAPER_HOME`。另需 Python 3、原版 26.3 客户端 JAR 和版本 JSON、游戏依赖库。无界面测试使用 Fabric Loader 0.20.1。服务器需已生成四个附属的配方目录和 `plugins/Nova/resource_pack/.self_host/*.zip`。构建时会选择最近修改的 ZIP。

```powershell
$env:MINECRAFT_HOME = 'D:\Minecraft\.minecraft'
./emi/build.ps1
./emi/check.ps1
```

首次构建会从 Modrinth 下载并校验 EMI 编译依赖。产物为 `build/NovaFix-EMI-26.3.jar`。脚本也接受 `-MinecraftHome` 参数。

[无界面测试](emi/Check.java) 在真实的 Minecraft 和 EMI 类库上检查物品匹配、配方注册、分类数及资源缺失时的行为。输出 `EMI_OK` 表示通过。测试计数对应本表中的附属组合，修改配方集后需同步更新预期值。游戏内布局仍需在客户端核验。

## 升级与卸载

更换 Nova 版本前核对方法签名和哈希。Windows 运行中的 Java Agent 可能锁定 Nova JAR，请停服后离线替换，避免将 Nova 本体放入 `plugins/update/`。

卸载前先检查依赖 NovaFix 的附属。正常停服后移走 `plugins/NovaFix.jar`，再重启服务器。热卸载无法撤销当前 JVM 已应用的修改。客户端扩展可单独移除。

## 许可证

NovaFix 使用 [Apache License 2.0](LICENSE)。[Nova](https://github.com/xenondevs/Nova/tree/0.25.0-alpha.11) 由其维护者按 LGPL-3.0-or-later 授权，需单独安装。本项目与 Nova 官方团队无隶属关系。
