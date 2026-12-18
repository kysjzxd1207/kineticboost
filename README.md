# Create: Kinetic Boost

面向 **Minecraft 1.21.1 / NeoForge / Create 6.x** 的动力学网络底层优化模组。
不改玩法、不加物品、不动配方，只针对 Create 动力学（Kinetic）系统在大基地下的架构级开销做定点优化。

- 模组 ID：`kineticboost`
- 版本：1.0.0
- 目标环境：MC 1.21.1 · NeoForge 21.1.x · Create 6.0.x（针对 6.0.11 源码编写）

---

## 一、为什么要做这个

Create 的应力系统核心是 `KineticNetwork`（一个动力学网络 = 一组通过轴/齿轮连在一起的方块）。
读了 1.21.1 分支的真实源码后，问题非常明确：

```java
// com.simibubi.create.content.kinetics.base.KineticBlockEntity#tick
if (networkDirty) {
    if (hasNetwork())
        getOrCreateNetwork().updateNetwork();   // ← 每次调用都全网络重扫一遍
    networkDirty = false;
}
```

`networkDirty` 是**每个方块实体各自一份**的标记，而 `updateNetwork()` 做的事是
「遍历这个网络的**全部**成员，重算应力与产能，再向全部成员下发」。
于是同一个网络里如果有 n 个方块在同一个 tick 都置脏，这个 O(n) 的全量重算就会被执行 n 次 ——
**一个 tick 内 O(n²)**。

现实中的触发场景很常见，而且都是「一次性动一大批方块」的那种最卡的时候：

- 进入区块 / 世界加载，大批动力学方块同时 `initialize()`
- 蓝图（Schematicannon / 蓝图加农炮）一次性粘贴几十上百个轴与机器
- 装置（Contraption）组装 / 拆卸、列车挂接
- 一排红石控制的机器同时启停、变速

另外 `KineticNetwork.sync()` 每次都会把 `应力/产能/成员数` 写给全部成员，即使这三个值跟上次下发的**完全一样**。

---

## 二、三处优化

### 1. 同 tick 重算合并（O(n²) → O(n)）

对 `updateNetwork()` / `updateStress()` / `updateCapacity()` 在方法头加一个拦截：
如果这个网络的成员数达到阈值（默认 16），本次调用不入栈执行，而是把网络放进
「本 tick 待结算集合」，服务端 tick 结束时统一结算一次。

- 同一 tick 内被 n 次请求的网络，实际只重算 1 次
- 结算发生在 `ServerTickEvent.Post`，仍落在**同一个服务端 tick 内**，不跨 tick
- 成员数低于阈值的网络**完全走原逻辑**，小基地行为与不加模组一模一样

### 2. 重复全网同步抑制

`sync()` 在下发前做一次三元组比较：`(应力, 产能, 成员数)`。
与上次真正下发过的值完全相同则跳过 —— 因为成员的 `overStressed` 只由这三个值推导，
相同输入必然得到相同结果，这次下发是纯冗余的 O(n) 写入。

正确性靠归纳保证：`sync()` 是唯一写入成员应力的地方；而增删成员会改变「成员数」，已纳入比较。

### 3. 结算可观测

`/kineticboost stats` 可以直接看到运行期到底省了多少活：

```
[KineticBoost] 合并重算=开 (阈值 16) | 同步去重=开
  本 tick 待结算网络: 0
  已合并的重算请求: 18421
  结算批次: 1908 次 / 实算网络: 1908 个
  跳过的重复全网同步: 2603 次 (省下 141372 次成员写入)
  结算异常: 0
```

---

## 三、安装

1. 装好 NeoForge 21.1.x 的 1.21.1 客户端/服务端，并放入 Create 6.0.x
2. 把 `kineticboost-1.0.0.jar` 丢进 `mods/`
3. 启动即可，无前置依赖、无需额外配置

> 服务端与客户端**都要装**（本模组是服务端逻辑优化，但保持双端同版本最省事）。

Create 没装时本模组**不生效也不会报错**：所有 Mixin 目标用字符串寻址 + `@Pseudo`，
配置为 `required = false`，找不到 Create 就直接跳过。

---

## 四、构建

本仓库是完整的 Gradle 工程（ModDevGradle 2.0.91），不需要 Create 的编译依赖。

### 方式 A：GitHub Actions（已配好）

推送到任意分支自动构建，成功后自动发布到 Releases（`v1.0.0`）；
失败时会把编译日志回写到 `build-failure.log`，方便定位。

### 方式 B：本地构建

需要 **JDK 21** 与 **Gradle 8.8+**（仓库未附带 `gradlew` 二进制，用系统 Gradle 即可）：

```bash
cd KineticBoost
gradle build
# 产物：build/libs/kineticboost-1.0.0.jar
```

首次构建会从 `maven.neoforged.net` 拉取 NeoForge 与 Minecraft 依赖，需要良好的网络环境。

---

## 五、配置

`config/kineticboost-common.toml`，四项都可热改（改完重进世界生效）：

| 键 | 默认 | 说明 |
| --- | --- | --- |
| `enableNetworkCoalescing` | `true` | 合并重算总开关 |
| `coalesceThreshold` | `16` | 成员数 ≥ 该值才合并；设 0 = 全部合并 |
| `enableSyncDedup` | `true` | 跳过重复全网同步 |
| `logFlushes` | `false` | 每次结算打一行日志（调试） |

指令：`/kineticboost`、`/kineticboost stats`、`/kineticboost reset`（reset 需 OP）。

---

## 六、边界与兼容性

- **最坏延迟 1 tick**：合并后的结算发生在 tick 末，读应力的逻辑在同一 tick 内可能读到上一轮的值。
  Create 自己的 `networkDirty` 也是延迟到 tick 里处理的，粒度一致；表现上最多是过载提示晚 1 tick。
- **不做破坏性改写**：没有任何 `@Overwrite`，全部是 `@Inject(HEAD, cancellable)` + `require = 0`。
  如果未来 Create 改了这几个方法名，注入会静默失效，退化为**原版 Create 行为**，不会崩档。
- **与其它改动力学模组的叠加**：同为 `@Inject` 的模组可共存；如果对方用 `@Overwrite` 改写
  `updateNetwork`/`sync`，以加载顺序靠后者为准。
- **不处理渲染**：渲染侧的瓶颈属于 Flywheel 的范围，本模组只管服务端应力结算这条链路。

---

## 七、代码结构

```
src/main/java/com/kineticboost/
├── KineticBoost.java            # @Mod 入口：配置注册、tick 末结算、/kineticboost 指令
├── KbLog.java
├── config/
│   ├── KbConfig.java            # ModConfigSpec（COMMON）
│   └── KbSettings.java          # 注入代码用的兜底读取（绝不抛异常）
├── core/
│   ├── KbDeferral.java          # 每 tick 待结算网络队列 + bypass 保护
│   ├── KbNetworkDuck.java       # 跨模组鸭子接口（不引用任何 Create 类型）
│   └── KbStats.java             # 运行期计数器
└── mixin/
    └── KineticNetworkMixin.java # 唯一的 Mixin：合并 + 去重
```

设计上的一个刻意选择：**编译期不依赖 Create**。
所有对 Create 类的引用都通过 Mixin 字符串目标 + 鸭子接口完成，
好处是 Create 升级（哪怕换了方法签名）永远不会让本模组编译失败。

---

## 八、验证状态

- ✅ 已在 GitHub Actions（JDK 21 + Gradle 8.12 + ModDevGradle 2.0.91）成功构建，
  产出 `kineticboost-1.0.0.jar`（23 个条目，class 字节码版本 65 = Java 21）。
- ✅ 产物结构已校验：`META-INF/neoforge.mods.toml`、`kineticboost.mixins.json`、
  9 个 class、中英文语言文件齐全；mixin class 里能读到完整的
  `@Mixin(targets="com.simibubi.create.content.kinetics.KineticNetwork", remap=false)`、
  `@Shadow`/`@Unique`/`@Inject(HEAD, require=0, cancellable)` 元数据。
- ⚠️ 尚未在真实游戏内跑过。首次进游戏建议按此顺序确认：
  1. `latest.log` 里没有 `Mixin apply failed` / `Shadow field ... was not located`
  2. 进一个有大网络的存档，`/kineticboost stats` 的「已合并的重算请求」会持续增长
  3. 把 `enableNetworkCoalescing` 关掉，对比同一场景的 tick 耗时
