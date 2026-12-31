# 群龙军械（Draconic Arsenal）

独立的 GWRE × Saint's Dragons 附属模组开发工程。模组 ID 为 `draconic_arsenal`，Gradle 工程名为 `draconic-arsenal`。目前可试玩殷雷龙的「殷雷之息」和噬焰龙的「焰颚」。

Minecraft 1.20.1 · Forge 47.4.20 · JDK 17

[首次克隆与启动](#在-idea-中启动) · [前置模组版本](#固定版本) · [构建命令](#命令行备用入口)

## 焰颚 0.3.5 试玩版

[0.3.5 三焰原声实录 · 白天自动合爪与夜间提前合爪](docs/cindermaw-0.3.5.mp4) · [四张实机截图](docs/cindermaw-035-live.png)

[0.3.4 原声实录 · 空膛起步、点按与蓄力](docs/cindermaw-0.3.4.mp4)

[0.3.3 心膛原声实录 · 昼夜换手](docs/cindermaw-0.3.3.mp4) · [五个状态的实机特写](docs/cindermaw-033-live.png) · [像素动画稿](docs/cindermaw-033-heartlock-final.gif) · [定稿细节](docs/cindermaw-033-heartlock-final.png)

[0.3.2 三焰实录 · 自动与提前合爪](docs/cindermaw-0.3.2.mp4) · [右键和 R 同按慢放，左旧右新](docs/cindermaw-032-trigger-ab.mp4) · [四阶段实机截图](docs/cindermaw-032-live.png)

[0.3.1 原速实录](docs/cindermaw-0.3.1.mp4) · [普攻、一焰和二焰慢放](docs/cindermaw-031-slow.mp4) · [实机特写](docs/cindermaw-031-live.png) · [旧版实录](docs/cindermaw-0.3.0.mp4)

在创造栏的「群龙军械」或「战斗」里取出**焰颚**和**噬焰霰弹**。主手持枪，**按住右键连续普攻**。即使三格全满，松开右键也不会花焰。每枪消耗一枚霰弹。

**心膛**　持枪时看屏幕右侧，左手持枪时看左侧。弹壳下方的小火星表示能收回的余焰，壳内的火苗表示已存焰能。底边变成金色就攒够了一焰。三焰命中后，上方的龙心和护爪随熔日一起展开。合爪时龙心收拢，刚收回的焰能仍留在弹膛里。

**普攻命中自动收火**　攒够一焰后，点按 GWRE 枪技键（默认 R）打出快射。弹膛满了，多出的余焰暂存在命中点。花掉焰能后会自动补入，不用再按键收火。

**长按 R 选档，松开 R 开火**　伸出几枚弹壳，准星下就亮几点。蓄力只会升到焰能足够的档位。右键可以全程按住，蓄力时普攻暂停，技能打完会恢复。上一枪仍在冷却时，松开 R 会记住选中的档位，冷却一结束就发射。切枪可取消。熔日在场时按 R 只合爪。

| 招式 | 操作 | 试玩版基础伤害 | 用法 |
| --- | --- | --- | --- |
| 普攻 | 点按或按住右键 | 五颗合计 15 | 命中自动收火 |
| 一焰 · 快射 | 点按 R | 五颗合计 20 | 五枚火牙扇开，命中炸出短焰 |
| 二焰 · 噬心 | 按住 R 约 0.45 秒后松开 | 首目标 38 | 弹芯慢 15%，命中返半格，碎焰飞向后方最多三只，各造成 9.12 伤害 |
| 三焰 · 熔日 | 按住 R 至少 0.9 秒后松开 | 直击 20，合爪 28 至 40 | 火圈在 3 秒内从半径 2 格扩至 8 格。按 R 提前合爪，3.5 秒自动收 |

二焰单体也能吃满首目标伤害。命中后，返还的半焰从下方回到枪口，碎焰从上方分向后排，约 0.35 秒后到达。只选择首目标身后 5 格内扇区里的敌人，途中躲进掩体可以避开伤害。表中数值不含护甲、附魔和持续燃烧。

**三焰的时机**　命中后熔日悬在落点上方。两侧各三道焰爪向外展开，合爪按当时的范围与威力结算，最多命中八只。1.5 秒时半径为 5 格，合爪伤害为 34。3 秒时有满蓄提示音，之后 0.5 秒内都能打出最高伤害。单体直击加满蓄合爪合计 60，与三次一焰全中相同。

**合爪与陨石**　副手托起熔核，碎岩在目标上空聚成陨石。自动合爪时，副手先握紧，地爪向内扣，陨石在第 3.5 秒落地。按 R 提前合爪时，伤害在按下时结算，地面立即出现冲击波，陨石在最多 0.2 秒内落地。扩圈、落地喷发和飞散的岩片都不会额外造成伤害。第一人称触地震动跟随游戏的受伤倾斜强度设置。

**熔日回火**　张爪期间优先收取这轮普攻击中的新火。碎焰从目标沿准星下方飞回枪口，侧边相应弹膛闪亮并响起入膛声。焰能在命中时到账。合爪后如果还有空位，附近未过期的余焰会自动补上。

**焰能**　每次普攻有效命中收半格，命中已燃烧的敌人、击杀或开枪时 4 格内有火焰、岩浆、点燃的营火，额外收四分之一格。每枪只加一次。余焰最多存三格，保留 12 秒，可在同维度 56 格内收取。

**合成**　获得噬焰龙牙齿解锁枪配方。工作台上排放牙齿、噬焰龙心脏、牙齿，中排放烈焰粉、GWRE 下界合金霰弹枪、烈焰粉，下排中间放铜锭。获得噬焰龙翼膜解锁弹药配方，翼膜、火药、烈焰粉、铜锭各一份，无序合成 64 枚。

**制作与验证**　枪身和束箍的造型参考了 [Double Barrel Shotgun](https://opengameart.org/content/double-barrel-shotgun) 和 [Steampunk Quad Shotgun](https://opengameart.org/content/steampunk-quad-shotgun)。弹芯断尾和火焰展开节奏参考了 [Fireball Spritesheet](https://opengameart.org/content/fireball-spritesheet) 和 [Fire Spell Explosion](https://opengameart.org/content/fire-spell-explosion)。熔日两侧的卷焰和火核分层参考了 [Fire Wrath](https://opengameart.org/content/fire-wrath-magic-effect)。本项目手绘贴图，音效暂时调用群龙的噬焰龙和原版声音事件。

构建时运行 `checkCinderFlow` 和 `checkStormFlow`。独立 Forge 测试服已验证空弹、切枪、打空、石墙、重复收火、二焰返还、按合爪瞬间位置结算、自动合爪及八只上限。实录用生存模式和高血量训练目标，尚未实测多人服压力和不同 Boss 的数值平衡。

0.3.5 在独立单人客户端中验证了左右手、昼夜、第一和第三人称及最少粒子设置。满蓄时八个目标各受到 40 点合爪伤害，约 1.25 秒时提前合爪，范围内四个目标各受到 33 点伤害。构建时检查副手和场地动画的图集、自动下坠时间及手动合爪的衔接。

0.3.4 在独立单人客户端中从空膛起步，验证了右键连射、极短点按、正常点按、二焰返还、三焰期间回火、自动和提前合爪。按键由测试脚本驱动。

0.3.3 在独立单人客户端中检查了左右手、昼夜、第一和第三人称、界面缩放 2 和 3、状态图标和隐藏界面。构建时检查心膛图集中的 128 帧龙心、28 种弹膛状态各 6 帧，以及余焰和回火动画。与 0.3.2 相比，战斗规则、左下角龙爪和场地特效保持原样。

## 殷雷之息 0.2.25 试玩版

[0.2.25 原声实录](docs/stormcall-0.2.25.mp4) · [雷弹与超载电弧原速对比](docs/stormcall-0225-arcs-ab.mp4) · [同帧对照图](docs/stormcall-0225-arcs.png) · [音源与许可](src/main/resources/META-INF/STORMCALL-AUDIO.md)

对照画面左侧为 [0.2.24](docs/stormcall-0.2.24.mp4)，右侧为 0.2.25。雷弹离开枪口后短暂亮起，接近准星时融入电流。在约 11 格的距离上，常态飞行动画约 0.22 秒，超载约 0.20 秒，其中亮芯较明显的时间约 0.07 至 0.08 秒。超载时三股喷射电弧都切换为白金色。实际命中时间、伤害和弹药消耗保持不变。

首次开火时，雷环贴着枪口前的电流向前展开，随后碎散。松手就停止发射，枪口余电逐渐消退。从最后一次松手算起，0.4 秒内（含第 8 个游戏刻）再次按下，会接着喷射，省去完整起火动作、重后坐和起火音。

持续喷射时，首次成链触发一次分裂。后续雷链放电和小雷弹不会重复触发雷环。常态每 0.5 秒射出一颗小雷弹。超载时第三道电弧用约 0.15 秒从枪口向前展开，小雷弹间隔缩短到 0.4 秒。雷弹沿实际弹道移动，属于视觉反馈，不额外消耗弹药或造成伤害。

早期演示包括 [0.2.20 实机能力展示](docs/stormcall-0.2.20.mp4)、[枪口点射与扫射](docs/stormcall-nozzle-demo.mp4)、[0.2.15 实机演示](docs/stormcall-0.2.15.mp4)、[回链交互演示](docs/stormcall-link-study.html) 和[雷龙喷射对照](docs/stormcall-iaf-study.png)。

旧版枪口资料包括[常态与超载实机慢放（左为常态）](docs/stormcall-nozzle-slow.gif)、[穿圈特写](docs/stormcall-nozzle-coil.png)、[左手持枪](docs/stormcall-nozzle-left.png)、[超载持续喷射](docs/stormcall-nozzle-overload.png) 和[早期枪口电流原型对比](docs/stormcall-nozzle-prototype.mp4)。

[雷牙回链实机对比](docs/stormcall-0220-audio-ab.mp3)　前半段是 0.2.19，第 7 秒起是 0.2.20。两段使用相同的录制音量和导出增益。对比第 1 秒和第 8 秒的常态回链，或第 3.5 秒和第 10.5 秒的超载回链。新版略微调高了雷牙音量，咬合时喷射声短暂减弱，随后平滑恢复。落雷和超载起手的音量保持不变。

**基本操作**　主手按住右键持续喷射。扫过敌人即可挂上雷印，最多五枚。停在目标身上约 0.2 秒进入集火，雷链会自动连接已有雷印。

**回链**　持续集火约 2.4 秒后，电流会沿雷链逐段回流到准星目标并触发雷牙咬合。回链不使用 Shift，也不会要求双端操作。

**超载**　直喷累计命中 4 秒后，只要至少有一枚雷印即可按 GWRE 枪技键（默认 R）。超载持续 6 秒，附近最多三只未标记敌人获得临时印并接入一跳传导，整次脉冲最多影响八只目标。

**弹药**　殷雷息弹是殷雷之息专用弹药。松手后未用余量会保留。创造栏中可在「群龙军械」标签找到殷雷之息和殷雷息弹，生存模式需要先准备弹药。

### 数值概览

- 直喷持续伤害约为 16 点每秒，集火后每 16 刻追加一次 8 点殷雷。
- 雷链每 0.5 秒放电一次，目标越多会自动降低单目标脉冲伤害，避免群体收益过高。
- 回链伤害为 2 枚主印 12 点，之后每增加一枚主印增加 3 点，最高 21 点。
- 超载持续 6 秒，落雷间隔缩短为 8 刻，临时传导最多三只，整次脉冲最多八只。
- 这些数值以训练目标和现有 Boss 体型为基准，正式多人服还需要压力测试。

### 开发验证

JDK 17 下离线执行 build prepareRunClient 和 checkStormFlow 已通过。独立 Forge 客户端已验证五枚雷印、自动回链、单印超载、临时传导、第一人称喷射和创造栏注册。

<details>
<summary>旧版截图和设计资料</summary>

[0.2.24 雷弹速度对比](docs/stormcall-0224-speed-ab.mp4) · [0.2.23 原声实录](docs/stormcall-0.2.23.mp4)

[0.2.23 雷弹原速对比](docs/stormcall-0223-projectile-ab.mp4) · [第二发雷弹逐帧对照](docs/stormcall-0223-projectile.png) · [0.2.22 原声实录](docs/stormcall-0.2.22.mp4)

[0.2.22 枪口实机四倍慢放](docs/stormcall-0222-outlet-ab.mp4) · [枪口电弧对照图](docs/stormcall-0222-outlet.png) · [0.2.21 原声实录](docs/stormcall-0.2.21.mp4)

[0.2.21 雷环实机慢放](docs/stormcall-0221-ring-ab.mp4) · [雷环对照图](docs/stormcall-0221-ring.png) · [调整雷环前的实录](docs/stormcall-ring-pulse-live.mp4)

[0.2.18 与 0.2.19 雷牙音量对比](docs/stormcall-0219-audio-ab.mp3)

[0.2.18 雷牙实机试听](docs/stormcall-0218-live.mp3)　第 1 秒是常态回链，第 3.5、5.9 和 8.3 秒是超载回链。四次咬合都使用内置的雷牙 C2，无需安装试听资源包。

[0.2.17 殷雷之息实机试听](docs/stormcall-0217-live.mp3)　这次试射约第 4.5 秒按下枪技键。短促的电裂声后接一记重雷，随后切换到独立的超载吐息。约第 10.5 秒恢复常态，最后松开右键。超载期间松手重喷不会重复播放起手惊雷。

[0.2.16 实机音效对比](docs/stormcall-0216-audio-ab.mp3)

[0.2.13 实录](docs/stormcall-0.2.13.mp4) · [0.2.13 粒子与收链截图](docs/stormcall-0213-live.png)

[0.2.12 实录](docs/stormcall-0.2.12.mp4) · [0.2.12 收链截图](docs/stormcall-0212-live.png) · [0.2.11 与 0.2.12 同音量对比](docs/stormcall-0212-audio-ab.mp3)

[上版喷射与重踢](docs/stormcall-0211-live.png) · [旧版声音对比](docs/stormcall-0211-audio-ab.mp3)

[左右手实机与展翼特写](docs/stormcall-0210-live.png) · [三版动画对比](docs/stormcall-compact-detail.gif)

[横版与首版侧边仪表](docs/stormcall-029-compare-live.png) · [印记特写](docs/stormcall-029-live.png) · [三版超载像素稿](docs/stormcall-compact-4x.png)

[旧版横向龙形仪表](docs/stormcall-028-live.png) · [侧边版像素稿](docs/stormcall-side-029-4x.png)

[旧版仪表对照](docs/stormcall-hud-026.png) · [旧版雷息](docs/stormcall-effects-026.png) · [原始像素稿](docs/stormcall-concepts-4x.png)

[侧面飞行](docs/stormcall-flight-025.png) · [旧版电流链](docs/stormcall-links-025.png) · [旧版超载](docs/stormcall-claws-025.png) · [早期叠印预演](docs/stormcall-hold.html)

[0.2.3 集中吐息](docs/stormcall-first-breath.png) · [0.2.3 龙首](docs/stormcall-maw.png) · [0.2.3 双雷](docs/stormcall-discharge.png)

[0.2.2 新旧对照](docs/stormcall-comparison.png) · [0.2.2 超载](docs/stormcall-overload.png) · [0.2.2 侧面龙影](docs/stormcall-surge.png)

[旧的点击标记预演](docs/stormcall-marks.html) · [群伤与红雷设计预演](docs/stormcall-028-design.md)

</details>

## 在 IDEA 中启动

首次克隆后，先用 JDK 17 在 Windows PowerShell 中执行以下命令。确保 `JAVA_HOME` 指向 JDK 17。依赖恢复脚本根据 `dependencies.lock.json` 从 Modrinth 下载 5 个前置模组并核对 SHA512。

```powershell
git clone https://github.com/meng-zjy/Draconic-Arsenal.git
Set-Location Draconic-Arsenal
./tools/Restore-Dependencies.ps1
./gradlew.bat build prepareRunClient
```

1. 在 IDEA 中用 **Open** 打开含有 `settings.gradle` 的仓库根目录，按 Gradle 工程导入。项目 SDK 和 Gradle JVM 都选择 **JDK 17**。
2. 第一次同步和构建需要联网。依赖缓存完成后，选择顶部的 **Run Client** 运行配置。此配置使用 `--offline`。需要联网更新依赖时可在 Gradle 面板运行 `runClient`。
3. 需要断点调试时，先运行 `./gradlew.bat genIntellijRuns`，刷新 Gradle 工程，再用生成的 **runClient** Application 配置启动 Debug。

开发客户端使用仓库下的 `run/` 目录，世界保存在 `run/saves/`。IDEA 会直接加载源码和资源，无需把本工程的 JAR 放入 `run/mods/`。开发测试账号名为 `DragonDeveloper`。

## 固定版本

| 组件 | 版本 |
| --- | --- |
| Minecraft | 1.20.1 |
| Forge | 47.4.20 |
| Java | 17 |
| Gradle Wrapper | 8.8 |
| ForgeGradle | 6.0.54 |
| Guns Without Roses | 1.20.1-2.6.3 |
| GWRE | 1.2.9 |
| Saint's Dragons | 0.9.88 Forge |
| GeckoLib | 4.8.4 |
| Cloth Config | 11.1.136 Forge |

群龙 0.9.88 的发布 JAR 要求 Forge ≥ 47.4.0，因此没有沿用 GWRE 参考源码里的 Forge 47.3.24。

依赖来自 Modrinth 的发布文件，固定下载链接和 SHA512 记录在 `dependencies.lock.json`。JAR 位于 `libs/`，由 ForgeGradle 反混淆后同时用于编译和运行。**不要再把同一批 JAR 复制到 `run/mods/`，否则会重复加载。**

开发运行已配置 `mixin.env.remapRefMap` 和 `mixin.env.refMapRemappingFile`，以便群龙等发布 JAR 的 Mixin 在 Mojang 名称的开发环境中运行。修改运行配置时需要保留这两个系统属性；`genIntellijRuns` 会自动生成它们。

## 命令行备用入口

在本目录的 PowerShell 中执行：

```powershell
# 启动开发客户端；脚本仅为当前进程选择 JDK 17。
./tools/Dev.ps1

# 使用已下载缓存启动，绕过远程依赖检查。
./tools/Dev.ps1 -Tasks runClient,--offline

# 构建自己的附属模组 JAR。
./tools/Dev.ps1 -Tasks build,--offline

# 重新生成 IDEA 的运行/调试配置。
./tools/Dev.ps1 -Tasks genIntellijRuns,--offline

# 换电脑或缺少 libs 文件时，下载并校验已锁定的模组依赖。
./tools/Restore-Dependencies.ps1
```

若 JDK 17 安装在其他位置，给 `Dev.ps1` 传入 `-JdkPath '你的 JDK 17 路径'`。脚本不会修改系统 Java 配置。

## 从哪里开始开发

- 模组入口：`src/main/java/dev/draconicarsenal/DraconicArsenal.java`。
- 依赖声明和模组信息：`src/main/resources/META-INF/mods.toml`。
- 自己的纹理、模型、语言文件放在 `src/main/resources/assets/draconic_arsenal/` 下。
- 自己的合成配方、标签等放在 `src/main/resources/data/draconic_arsenal/` 下。
- 构建产物为 `build/libs/draconic_arsenal-0.3.5.jar`。
- GWRE 参考源码：`reference/GWRE/`，它不属于本模组的编译源目录。

在开发客户端中新建允许作弊的测试世界，使用创造模式查看群龙物品和实体；需要观察实际战斗时切换生存模式。以当前安装版本的游戏内容为准，旧版百科的召唤命令和内容可能已经变化。

## VFX 参考与 GWRE 上游快照

本节的 `reference/` 目录仅保存在开发机上。克隆后可以直接构建，无需这些参考文件。

- `reference/minecraft-vfx/` 保存 Minecraft 1.20.1 像素特效与 HUD 技能说明。本版采用硬边像素色阶、逐帧绘制的电弧和爪痕、原生粒子调用与第一人称视野保护。
- `reference/GWRE/` 已同步到 [GWRE master 的 03b4e9a](https://github.com/Juitar/GunswithoutrosesExpansions/commit/03b4e9a48e1b46c3e67a90cb62b39b994b4e339a)。`reference/GWRE-upstream-03b4e9a/` 为同一提交的腾炎渲染代码摘录。两个目录仅供阅读，运行时仍使用 `libs` 内的 GWRE 1.2.9 发布包。

侧边版的布局参考了 [GWRE 86a208e](https://github.com/Juitar/GunswithoutrosesExpansions/commit/86a208e9349f4f5ec9bf554dbd493b6412580e33) 的 `WeaponHudLayout` 和遗响刃牙的 HUD。GWRE 1.2.9 发布包没有这个布局类，侧边定位和镜像由附属自己处理。

特效对照了腾炎的图集分层、咒魂的短时命中特效、雷霆刻律的电弧路径，以及利维坦和空棘花的异形仪表。殷雷之息的 [竖龙图集](src/main/resources/assets/draconic_arsenal/textures/gui/storm_dragon.png)、[准星反馈](src/main/resources/assets/draconic_arsenal/textures/gui/storm_meter.png) 和 [红雷图集](src/main/resources/assets/draconic_arsenal/textures/effect/storm_current.png) 为本项目单独绘制。渲染沿用 Forge 实体管线，不依赖上游 master 独有的着色器接口。

## 上游来源

- [Forge 1.20.1 官方下载页](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html)
- [GWRE](https://modrinth.com/mod/gunswithoutrosesexpansion-s) / [源码](https://github.com/Juitar/GunswithoutrosesExpansions)
- [Guns Without Roses](https://modrinth.com/mod/guns-without-roses)
- [Saint's Dragons](https://modrinth.com/mod/saints-dragons)
- [GeckoLib](https://modrinth.com/mod/geckolib)
- [Cloth Config](https://modrinth.com/mod/cloth-config)

第三方 JAR、参考源码、缓存和测试世界不纳入本工程的版本管理。发布时只发布自己构建的附属模组 JAR，并声明前置依赖；借用上游素材前另行核对其资产授权。

## 0.2.14 验证

- JDK 17 离线构建 `build prepareRunClient` 和 `checkStormFlow` 通过。逐项比较 0.2.13 与 0.2.14 的 JAR，除版本信息外，仅 `StormPlume.class` 和 `storm_current.png` 变化。新图案只占用原图集的透明区域。13 个声音事件和 15 条音轨保持原样。
- 在独立 Forge 单人客户端以 1280×720 试射，检查了左右手、第一人称、侧面、F5 和三档粒子。对比起手结束后的第 134 至 159 刻，在枪口与目标之间的固定区域（横坐标 690 至 911，纵坐标 324 至 448）计数，满足 R ≥ 225、G ≥ 170、R − B > 75 的亮色像素平均每帧由 306 个增至 881 个。这里只统计该机位的画面颜色，粒团数量与发射间隔保持原值。
- 抽查的 193 帧超载仪表均与图集一致。两次超载、超载收链和常态收链均触发，先松右键或由测试脚本取消伤害时没有咬合反馈。一次超载脉冲最多命中 8 只。
- 测试日志为 `.downloads/build214.log` 和 `.downloads/rt214-trial.log`。原有的两条利维坦战利品表错误和 `Sampler2` 警告仍在，未中断试射。未验证多人或第三方光影。

## 0.2.13 验证

- JDK 17 离线构建及 `checkStormFlow` 通过。发布包核对了中英文字幕、13 个声音事件、15 个单声道 Vorbis 文件、三张图集和音效署名。旧版 12 条音轨未改动。未打入录制脚本。
- 在独立 Forge 单人客户端以 1280×720 录制。对比常态连续喷射第 18 至 33 刻，在枪口和目标之间同一块区域内统计亮红像素，平均由约 5142 个降至 3133 个，减少约 39%。这是固定机位的画面测量。抽查的 193 帧侧边龙形仪表与旧图集一致。
- 录制中第 222 和 368 刻分别确认超载和常态收链。先松右键、测试脚本在 Forge 伤害事件中取消收链伤害，两种情况都没有触发咬合。一次超载脉冲最多伤害 8 只。试射检查了三档粒子、左右手、墙体拦截、松手后飞行和射程。
- 同一音量设置下，超载锁定和咬合各取 0.4 秒，实录混音从 −29.0 到 −23.8 LUFS，常态从 −28.6 到 −23.9 LUFS。实际听感还取决于环境声与设备。测试日志为 `.downloads/build213b.log`、`.downloads/rt213b-trial.log` 和 `.downloads/audit213.log`。上游利维坦战利品表错误与 `Sampler2` 警告仍在，未影响试射。未做多人或光影测试。

## 0.2.12 验证

- `build prepareRunClient` 和 `checkStormFlow` 通过。新的 JAR 已核对 11 个声音事件、12 条单声道 Vorbis、两种语言、音效署名、免疫标签和 3 张图集。仪表和头顶印记像素沿用 0.2.11，已从包中移除屏幕边缘爪纹。没有打入录制或测试代码。
- 独立 Forge 单人客户端在生存模式下完成常态和超载收链。按住潜行转火、金框确认、松潜行收链、先松右键取消均已检查。同一次超载脉冲最多伤害 8 只。玻璃挡住后排时分支转移，撤去遮挡后恢复。无敌目标没有受到直喷伤害或提供蓄能。
- 试演用固定尸壳的移速属性为 0.23。缓慢 VI 期间测得 0.023，结束后恢复。缓慢 VII 期间为 0。两轮最终版测试中，同一只怪的缓慢间隔均至少 40 刻。尚未在其他整合包中测试自定义移动与控制免疫。
- 录像使用 1280×720，192 帧超载仪表与原图集的可见像素一致。前 24 秒中漏录了第 11 和 164 刻，各用相邻画面补一帧。录制时另做的远射检查因横移后瞄准偏离约 0.70 格而未命中。按目标距离修正测试瞄准后，在途雷息能在松开右键后命中 31 格目标，未伤及 38 格目标。
- 相同游戏音量下，按 EBU R128 测得 1.06 至 4.65 秒的实录从 −30.7 提高至 −28.1 LUFS，6.05 至 6.45 秒的超载起手从 −22.0 提高至 −21.2 LUFS。这些数值包含游戏环境声，实际听感还与播放设备有关。
- 本机日志在 `.downloads/build212b.log`、`.downloads/rt212b-trial.log`、`.downloads/rt212c-trial.log` 和 `.downloads/audit212.log`。GWRE 的两条利维坦战利品表报错以及发光着色器的 `Sampler2` 警告仍在，未中断加载和试射。未验证多人服务器或第三方光影。

## 0.2.11 验证

- 离线构建 `build prepareRunClient` 和 `checkStormFlow` 通过。发布包核对了 11 个声音事件、12 个单声道 Vorbis 文件、4 张图集、中英文字幕和音效署名，未包含录制脚本。侧边龙形仪表、印记、碰撞、叠印、计伤和传导上限保持原有设定。
- 独立 Forge 单人客户端在生存模式下录制 680 帧，抽查的 193 帧超载仪表与原图集逐像素一致。复测了两次 GWRE 枪技、重按、左右手、状态图标、F5、不同粒子档位和界面缩放。雷链单次最多命中 8 只。两次起手都各触发一次重击和龙吼。
- 使用相同的主音量和玩家音量重录前后两版。按 EBU R128 测量实录混音，1.06 至 4.65 秒的持续喷射段从 −35.9 提高到 −30.7 LUFS，6.05 至 6.45 秒的超载起手段从 −25.9 提高到 −22.0 LUFS。数值包含场景声音，实际听感还受设备和其他声源影响。
- 本机日志在 `.downloads/build211.log` 和 `.downloads/rt211d-trial.log`。运行时仍有两条 GWRE 利维坦战利品表解析错误和发光着色器的 `Sampler2` 警告，实录正常完成。尚未做多人压力测试或第三方光影兼容测试。

## 0.2.10 验证

- 通过离线构建 `build prepareRunClient` 和 `checkStormFlow`。逐项对比 0.2.9 与 0.2.10 的 JAR，除版本信息外，仅竖龙图集中的 72 帧超载动画变化。逐帧核对鼻尖、眼睛、角根、五片颈鳞和尾部余弹位置，检查了 0 至 40 刻的余弹贴图。
- 在独立 Forge 单人客户端中以 1280×720 录制。抽取 193 帧比对实际 HUD 与图集，覆盖左右手、第一和第三人称，以及右上角同时显示两排状态图标的情形。成片中两次超载均使用「全部」粒子设置。
- 日志见 `.downloads/build210.log` 和 `.downloads/rt210-trial.log`。原有的两条 GWRE 利维坦战利品表报错及发光渲染的 `Sampler2` 警告仍在，未影响试射。未测试多人压力或第三方光影。

## 0.2.9 验证

- 使用 JDK 17 离线执行 `build prepareRunClient`，`checkStormFlow` 通过。逐项核对发布包，除两处客户端显示类和相关资源外，战斗类与音频和 0.2.8 一致。未打包自动录制工具。
- 两轮独立 Forge 单人客户端使用 1280×720 画面、界面缩放 2 和 3，检查第一人称、第三人称、换手、两排状态图标和训练血条。第一轮超载起手时枪角短暂触及龙尾，第二轮调整小窗口高度后复核，两次起手都留出了间隔。小窗口内若右侧有第二排效果图标，仪表会稍向下避让。
- 第二轮抽查 30 帧的图像，核对竖龙朝向和客户端记录的余弹。首次命中后的第 4 刻叠印，累计 80 刻就绪。分链放电一次最多记录到 8 个目标。实录保留原声，最后 6 秒为放大慢放。
- 日志见 `.downloads/build29b.log` 和 `.downloads/rt29b-trial.log`。两条原有的 GWRE 利维坦战利品表报错和发光渲染的 `Sampler2` 警告仍在，未影响本轮试射。未测试多人压力、第三方光影或其他模组自定义的侧栏。

## 0.2.8 验证

- 通过 `build prepareRunClient` 和 `checkStormFlow`。新增边界用例覆盖首跳、换印、重按继承间隔、两端与中段半径、重叠目标。资源包核验覆盖 3 张渲染图集、12 个单声道 OGG、11 个声音事件和中英文。音效署名随包放在 `META-INF/STORMCALL-AUDIO.md`。
- 两次独立单人客户端测试。分链超载中一次实测命中两个端点、三个沿线目标和三个分支目标。中段和两个端点均有出弧记录，玻璃遮挡期间后排目标停止受传导，移除玻璃后恢复。录屏使用单独的存档和自动操作，未测试多人压力或第三方光影。
- 开发环境仍有 GWRE 的利维坦手枪与 Cataclysm 利维坦两个战利品表解析错误，未阻止本武器加载或试射。运行依赖仍为 GWRE 1.2.9，参考源码另核对至远程 master 的 86a208e。

## 0.2.7 验证

离线构建 `build prepareRunClient` 和 `checkStormFlow` 通过。自动测试覆盖第 4 刻叠印、短暂扫过、转移中断、重新集中、落雷间隔和超载计时。发布包已核对中英文、两张图集、两段新音效和版本信息，无旧的 HUD 切换类和测试工具。

单人实机中检查了 7 次叠印或转移，进度均为 25%、50%、75%，第 4 刻生效。双印后第 16 个持续命中刻追加普通落雷，超载时仍为 8 刻。第 79 个有效接触刻不能释放，第 80 刻就绪。分链超载一次脉冲最多命中 8 只。已用旧版龙瞳配置验证启动后仅显示双翼，且不再注册切换键。未测试多人压力和第三方光影。

本机验证日志为 `.downloads/build27.log` 和 `.downloads/rt27-trial.log`。下方记录的两条 GWRE 战利品表报错仍存在。

## 0.2.6 验证

- 在 JDK 17 下离线执行 `build prepareRunClient`，`checkStormFlow` 检查了飞行、碰撞、蓄能、叠印、转移、超载和冷却。发布包校验通过，包含两张新图集和中英文本，未打入录制工具。
- 以 1280×720 分辨率、界面缩放 2 和 3 在独立 Forge 单人客户端里复测。切换覆盖喷射、超载、冷却与空闲状态。重启读回上次的晶核布局。另将测试客户端的键位临时改为 J，持弹药按 J、持枪按旧键均未切换。切回枪后，三套仪表都正确预览了同一份 43/80 的已存蓄能。
- 实机中第 79 个有效命中刻尚未就绪，第 80 刻就绪。一次双印集中起手，另一次双印分开，两端雷击后的一次连锁命中 8 只。另检查了第一人称、左右手、F5、侧面、昼夜、三档粒子、近处石墙和松手后飞行。尚未测试多人服务器压力和第三方光影。
- 记录见 `.downloads/final26-trial.log`、`.downloads/rt26a-trial.log`、`.downloads/rt26b-trial.log` 和 `.downloads/idle26-trial.log`。下方记录的两条 GWRE 战利品表报错仍会出现。

## 0.2.5 验证

离线构建 `build` 通过。独立 Forge 单人客户端复测了第一人称、第三人称和侧面视角。普通喷吐已由三段短促喷口雷息组成，飞行中的雷息继续使用实际路径碰撞，松手后仍会飞完。雷链改为断续像素电流节，超载落雷收缩为短分叉，落点和强化命中保留四道短爪痕。原版使用物品时的移动减速、持续按住右键、双印超载和雷链人数上限均保留。尚未做多人服务器压力测试。

本轮[侧面飞行截图](docs/stormcall-flight-025.png)和[超载截图](docs/stormcall-claws-025.png)保留在 `docs/` 中。

## 0.2.4 验证

离线构建 `build prepareRunClient` 和 `checkStormFlow` 通过。新增 [StormFlight](src/main/java/dev/draconicarsenal/StormFlight.java) 的飞行距离、坐标精度与碰撞标识测试。每名玩家最多保留 12 段在途雷息，共用一个实体。飞行速度由 `SPEED` 控制，`RANGE` 为射程。

独立 Forge 客户端在生存模式下检查了第一人称、左右手、F5 和侧面视角。11 格外的训练目标在第 4 刻被击中。石墙拦截、目标在飞行中移开、另一只怪中途拦截、松手后命中 31 格外的目标、38 格外的目标不受伤均符合预期。直喷第 80 个有效接触刻蓄满，双印超载起手和最多 8 只的单次雷链均已复测。尚未做多人服务器压力测试。

本机日志为 `.downloads/arc24-build.log` 和 `.downloads/arc24-trial.log`。下方记录的两条上游战利品表报错仍会出现。

## 0.2.3 验证

离线构建 `build prepareRunClient` 通过。构建中的 `checkStormFlow` 覆盖叠印、伤害、印记转移、蓄能与冷却，并新增了双印集中与分开时的起手伤害、起手后重计落雷间隔的检查。

独立 Forge 单人客户端在生存模式下对 9 只训练目标进行了测试。累计命中 79 刻时不能释放，第 80 刻就绪。通过 GWRE 枪技触发两次超载，分别验证了集中重击和两端落雷，单次超载雷链最多击中 8 只。超载时重复按键或松手重喷均未重复引爆。直喷无敌目标时没有命中短音或蓄能增长。另检查了左右手、横移扫射、向下喷吐、击杀和 F5 视角。尚未进行多人专用服务器压力测试。

本机日志为 `.downloads/howl-build.log` 和 `.downloads/howl-trial.log`。下方记录的两条上游战利品表报错仍会出现。

## 0.2.2 验证

`./tools/Dev.ps1 -Tasks build,prepareRunClient,--offline` 通过。构建会检查 80 刻蓄能、落雷进度、双印转移、技能释放条件及 300 刻超载和冷却计时。可在 [StormFlow.java](src/main/java/dev/draconicarsenal/StormFlow.java) 的 `FULL_CHARGE` 调整蓄能刻数，修改后需同步更新语言文件和相应测试。

独立 Forge 客户端在生存模式下对 9 只固定训练目标进行了验证。首次累计命中 46 刻后松手，再次喷射时从原进度继续，第 80 刻才可释放。提前按键、超载中重复按键和冷却未结束时按键均未触发。普通和超载雷链的单次伤害记录分别最多涉及 5 和 8 只。另检查了左右手持枪、F5 正反视角、配方加载和发布包内容。未进行多人专用服务器压力测试。

## 0.2.1 验证

`./tools/Dev.ps1 -Tasks build,prepareRunClient,--offline` 包含 300 刻超载与回充的逐刻检查，以及积攒、转移、松手和就绪状态切换。独立 Forge 测试客户端在 1280×720、界面缩放 2 和 3 下验证了原版样式训练血条、物品切换、改键、回充和位置偏移。训练目标的血条由录制环境添加。其他模组的自定义界面布局需单独适配。

## 0.2.0 验证

`./tools/Dev.ps1 -Tasks build,--offline` 会执行 `checkStormFlow`，检查叠印时序、伤害、转移、死亡、雷链到期和超载间隔。集成服务端另行验证生存模式供能与消耗、非专用弹药拒用、GWRE 枪技包、雷链人数上限、两张配方加载、实体方块遮挡、两只目标交叉移动和创造模式免弹药。未做多玩家专用服务器压力测试。

## 0.1 搭建验证记录（2026-12-15）

- 五个第三方模组的 SHA512 校验通过，依赖恢复脚本校验通过。
- `build genIntellijRuns --offline` 执行成功，生成独立 JAR 和 IDEA 运行配置。
- 首次搭建时（旧名 Guns Connect），`runClient --offline` 成功启动开发客户端；日志确认附属模组加载，游戏纹理与音效初始化完成。
- 已修复群龙发布包在开发环境中的 Mixin 映射问题，并核对生成的 IDEA 配置包含相应属性。
- 在本机单人集成服务器验证了殷雷之息的双向回扫、单体上挑、第三印覆盖、打空保留、墙体遮挡及重载试演场。演示目标固定，移动目标和多人专用服务器尚未验证。

已知上游问题：加载世界数据时，GWRE 1.2.9 内附的两张灾变联动战利品表会引用未安装的灾变物品，以及未注册的 `gwrexpansions:tidal_pistol`，因此日志可能出现两条 loot table 解析错误。该组合下客户端继续运行，群龙配置继续加载；本工程保留上游发布 JAR 原样，尚未修改这些无关联动资源。

本机验证日志在 `.downloads/final-build.log`、`.downloads/client.log` 和 `run/logs/` 下。`LICENSE.txt` 是官方 MDK 附带的 Forge 许可说明。

工程已统一更名为 Draconic Arsenal；重命名后的 `clean build genIntellijRuns --offline` 验证通过，日志为 `.downloads/rename-build.log`。IDEA 中重新加载 Gradle 工程即可刷新模块名称。


