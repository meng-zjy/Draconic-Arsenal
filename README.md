# 群龙军械（Draconic Arsenal）

独立的 GWRE × Saint's Dragons 附属模组开发工程。模组 ID 为 `draconic_arsenal`，Gradle 工程名为 `draconic-arsenal`。首个可玩原型为殷雷龙主题的「回霆」。

Minecraft 1.20.1 · Forge 47.4.20 · JDK 17

[首次克隆与启动](#在-idea-中启动) · [前置模组版本](#固定版本) · [构建命令](#命令行备用入口)

## 回霆 0.2.12 试玩版

[30 秒实机演示](docs/stormcall-0.2.12.mp4) · [粒子、超载和收链截图](docs/stormcall-0212-live.png) · [同音量试听两版游戏声](docs/stormcall-0212-audio-ab.mp3) · [传导范围](docs/stormcall-028-range.png) · [音源与许可](src/main/resources/META-INF/STORMCALL-AUDIO.md)

**先试一条链。** 主手拿回霆，按住右键，扫过第一只怪，在最后一只身上停 0.2 秒。连线后一直保持右键，按住左 Shift 固定两端，把准星移到中间的怪。等四角变金，**只松 Shift**，两端的雷电会一起打向选中的怪。先松右键可以取消收链，已经喷出的雷息和链上余电会继续结算。

**再试超载。** 持续命中同一只怪 0.2 秒即可集中双印。累计直喷有效命中 4 秒，双印齐全且龙眼点亮时按 R。可以在分链状态开超载，然后再收链。改过键位时以提示里的潜行键和 GWRE 枪技键为准。

![第一人称、侧面、超载起手与收链过程](docs/stormcall-0212-live.png)

开发客户端启动后，新建一个创造模式世界即可试枪。已有本地存档的开发者也可以进入 **单人游戏 → 回霆 · 殷雷龙试演场**。仓库不包含存档。初次加载新版本请完全退出旧客户端并重新运行。这次改动涉及 Java 代码，`/reload` 无法单独加载。

在创造模式战斗用品栏搜索「回霆」或「殷雷息弹」。也可以在允许命令的世界中执行以下两条指令。

```mcfunction
/give @s draconic_arsenal:stormcall 1
/give @s draconic_arsenal:raevyx_cell 64
```

### 龙形仪表与印记

- 右手持枪时，竖向龙首贴在屏幕右侧。把主手设为左手后，龙首、翅膀和尾鳞整体镜像到左侧，龙嘴始终朝向画面中央。默认距侧边 14 个界面像素。仪表由 128×52 改为 40×64，外框面积减少约 62%。
- 五片颈鳞由下往上点亮，龙眼亮起时可以按枪技键。超载时保留常态的 40×64 外框，龙首固定，三段红色翼膜沿背部展开，龙口雷球向下分叉放电。颈鳞逐片熄灭提示剩余时间。收翼后从尾部开始恢复暖色，蓝色冷却期仍能蓄能。未喷射且冷却结束时整条龙自动隐藏。
- 生存模式看龙尾的四枚浅金色小鳞，每格表示当前一枚殷雷息弹的四分之一，约 0.5 秒。松手后可在物品提示里查看精确余量。创造模式不显示尾部弹量。
- 头顶单片红鳞代表首印，金色双角代表集中双印。分链时两个钩形印记相向，放电时闪亮，超载时带雷纹。准星只在命中时短闪，叠印或转印期间下方短暂出现三格进度。
- 蓄能按玩家保存，松手、切枪和换目标都保留进度。喷空、雷链和传导不增加能量。仪表位置可在客户端配置 `config/draconic_arsenal-client.toml` 的 `[stormcall]` 中用 `meterOffsetX`、`meterOffsetY` 调整，正值向右或向下。

### 合成与供能

- [回霆](src/main/resources/data/draconic_arsenal/recipes/stormcall.json)工作台第一排为殷雷龙翼爪、殷雷龙翼膜、殷雷龙翼爪，第二排为紫水晶碎片、GWR 铁枪、紫水晶碎片，最后一排只在中间放铜锭。
- [殷雷息弹](src/main/resources/data/draconic_arsenal/recipes/raevyx_cell.json)用殷雷龙翼膜、红石粉、紫水晶碎片和铜锭各一份无序合成 64 枚。殷雷龙基础战利品表给 2 个翼爪、1 至 4 张翼膜。合成本体和首批弹药总计需 2 张翼膜。
- 生存模式从副手或背包自动补充殷雷息弹。每枚供能 40 刻，正常游戏速度下为 2 秒。喷空也耗能，松手保留余量，每用完一枚扣 1 点耐久。连锁与殷雷不另收费。创造模式免消耗。

### 按住主手右键

主手拿回霆，按住右键即可持续喷吐。保持原版使用物品时的移动减速。扫射、叠印和启动超载都可以在一次长按中完成。

每刻喷出一段雷息，沿出膛时的方向每刻前进 3 格，最远 36 格。以 20 刻每秒计算，11 格外的目标约 0.2 秒后受击。瞄准横向移动的怪物时要留出提前量。实体方块会挡住雷息，前方的敌人也可以截住它。保持持枪时，松手前喷出的雷息仍会继续飞。印记和蓄能按抵达时的实际接触计算。即使不同距离的雷息在同一刻到达，也只推进一次叠印和蓄能。

1. 首次命中挂第一印。首刻计入进度，连续命中同一只满 4 刻时叠第二印。集中增伤从下一次命中生效。直接伤害从每秒 10 点提升到 16 点，之后每持续命中 16 刻追加 8 点单体殷雷。伤害为减免前数值。
2. 也可以碰到第一只就扫向最后一只，保持命中 4 刻即可把第二印留在那里。扫过中间的目标有伤害。只擦过 1 至 3 刻不会抢走原来的第二印。换目标或断开接触会重置本次转移的进度，回到第一只连续命中 4 刻可重新集火。
3. 每名玩家至多一条主链。首次成链立即放电，此后每 10 刻一次，换印和重按共用间隔。持续喷射时两端各受 8 点伤害，沿途最多三只各受 5 点。松手后余电最多保留 60 刻，此时两端各受 5 点。换掉回霆或重新按下会结束旧链。死亡、出界和遮挡会使连线失效。
4. 蓄满后，双印齐全且技能就绪时保持喷射，按 GWRE 枪技键（默认 R）。**起手立即按每印 8 点追加殷雷伤害**。双印重合时对同一目标造成一次 16 点伤害，分开时两端各受 8 点，均为减免前的暂定数值。起手后重新计算集中落雷间隔。
5. 超载持续 6 秒，集中吐息的落雷间隔缩至 8 刻。持续喷射时雷链两端各受 11 点伤害。端点 10 格内或距主链 5 格内的目标可以接到传导，额外最多 3 只，各受 5 点。传导仅一跳，分支检查遮挡并排除本次主链目标，整次脉冲最多 8 只。随后回充 9 秒，从触发开始共冷却 15 秒。期间仍可持续喷射，重新按住右键不会重复触发起手伤害。

### 收链与短暂缓慢

- 有两个不同端点时，按住潜行可以固定它们。准星橙框向内收，连续命中同一只满 4 刻，且链已放电、路径畅通后变金。可以瞄准任意一端，也可以选另一只直喷命中的怪。更换目标需要重新确认，短暂脱靶最多保留金框 3 刻。
- 金框亮起时结束潜行，服务端复核三个目标和视线，消耗雷链。选定目标成为新首印，普通收链额外造成 12 点伤害，超载时 16 点，均为减免前的试玩值。继续喷这只就会重新叠印。未选中时松潜行只解除固定。
- 使用原版缓慢，普通直喷不会反复减速。首次放电的两端和集中落雷附加缓慢 VI（0.3 秒），超载传导分支附加缓慢 VI（0.2 秒）。超载起手的标记目标附加缓慢 VII（0.5 秒），收链附加缓慢 VII（0.6 秒）。仅在持续喷射期间触发的相应攻击实际造成伤害后生效。
- 每个目标在各射手间共用 2 秒的缓慢冷却。只影响生物的移速，攻击和技能仍可使用。玩家、Forge 首领标签和[额外免疫列表](src/main/resources/data/draconic_arsenal/tags/entity_types/storm_slow_immune.json)中的实体不受这项减速影响。其他模组可通过 `draconic_arsenal:storm_slow_immune` 实体类型标签追加免疫对象。

### 雷息、雷链和超载

按住时从枪口推进带暗部和碎电的红色气浪。第二印转移时，雷链从第一印向新落点亮一次。此后的伤害脉冲仍从两端向中央汇合。

- 第一人称和旁观视角共用服务端的飞行路径。常态沿弹道喷出分散的红色像素粒子，超载时在相邻粒子间跳出短电弧。命中处会向外溅出短促的碎电和方块状余烬。开火时枪身后坐一次，持续喷吐只保留受力时的轻微抖动，收链时再短促回弹。后坐不改变瞄准方向。
- 命中方块会散出碎电。目标生命或伤害吸收值实际减少时，准星四角会收拢并响起短音。双印分开时，链节的正面和侧扣交错排列，放电脉冲从两端向中间汇合。
- 超载时枪身双角张开，亮粒增多。起手时枪身先收后踢，冲击环向前扩散，约 0.4 秒后退场。爪痕只在目标身上出现，屏幕两侧保持干净。短暂视野变化受原版视野效果滑块控制。
- 落雷沿同一条不规则主干先闪、回击、衰减，分支逐渐变细。超载起手时还有地面雷纹和逐帧划开的三爪痕。集中吐息的强化落雷也会留下短暂爪痕。普通和强化雷击的最大高度分别为 18 和 24 格。遇到天花板时向下截短。超载分链每约 2 秒强调一次重雷，视觉重雷不额外结算伤害。
- 使用同一张像素图集批量绘制雷息和雷击，按粒子选项及观察距离减少碎电。粒子设为「全部」时，适当距离的雷击会调用群龙注册的殷雷龙碎电粒子。

### 声音与实录

[同音量实录](docs/stormcall-0212-audio-ab.mp3)先播 0.2.11，第 9 秒切入 0.2.12。两版分别在约第 6 秒和第 15 秒启动超载。录音保留游戏的混音电平。开火时有一道短喉音，持续喷射使用一条随开关同步的循环声。超载起手时降低持续声，前 0.4 秒内暂停新的命中、传导和落雷提示，让近雷重击和龙吼更容易听清。声音跟随原版主音量和玩家音量。

[实机演示](docs/stormcall-0.2.12.mp4)使用独立 Forge 客户端自动操作。第 6 秒开启超载，第 11 秒收链，第 15 秒看侧面，约第 18 秒再试常态收链。前 24 秒保留游戏原声原速，最后 6 秒慢放超载和收链。训练血条、固定目标和侧面观察机位仅用于录制。

<details>
<summary>旧版截图和设计资料</summary>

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
- 构建产物为 `build/libs/draconic_arsenal-0.2.12.jar`。
- GWRE 参考源码：`reference/GWRE/`，它不属于本模组的编译源目录。

在开发客户端中新建允许作弊的测试世界，使用创造模式查看群龙物品和实体；需要观察实际战斗时切换生存模式。以当前安装版本的游戏内容为准，旧版百科的召唤命令和内容可能已经变化。

## VFX 参考与 GWRE 上游快照

本节的 `reference/` 目录仅保存在开发机上。克隆后可以直接构建，无需这些参考文件。

- `reference/minecraft-vfx/` 保存 Minecraft 1.20.1 像素特效与 HUD 技能说明。本版采用硬边像素色阶、逐帧绘制的电弧和爪痕、原生粒子调用与第一人称视野保护。
- `reference/GWRE/` 已同步到 [GWRE master 的 03b4e9a](https://github.com/Juitar/GunswithoutrosesExpansions/commit/03b4e9a48e1b46c3e67a90cb62b39b994b4e339a)。`reference/GWRE-upstream-03b4e9a/` 为同一提交的腾炎渲染代码摘录。两个目录仅供阅读，运行时仍使用 `libs` 内的 GWRE 1.2.9 发布包。

侧边版的布局参考了 [GWRE 86a208e](https://github.com/Juitar/GunswithoutrosesExpansions/commit/86a208e9349f4f5ec9bf554dbd493b6412580e33) 的 `WeaponHudLayout` 和遗响刃牙的 HUD。GWRE 1.2.9 发布包没有这个布局类，侧边定位和镜像由附属自己处理。

特效对照了腾炎的图集分层、咒魂的短时命中特效、雷霆刻律的电弧路径，以及利维坦和空棘花的异形仪表。回霆的 [竖龙图集](src/main/resources/assets/draconic_arsenal/textures/gui/storm_dragon.png)、[准星反馈](src/main/resources/assets/draconic_arsenal/textures/gui/storm_meter.png) 和 [红雷图集](src/main/resources/assets/draconic_arsenal/textures/effect/storm_current.png) 为本项目单独绘制。渲染沿用 Forge 实体管线，不依赖上游 master 独有的着色器接口。

## 上游来源

- [Forge 1.20.1 官方下载页](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html)
- [GWRE](https://modrinth.com/mod/gunswithoutrosesexpansion-s) / [源码](https://github.com/Juitar/GunswithoutrosesExpansions)
- [Guns Without Roses](https://modrinth.com/mod/guns-without-roses)
- [Saint's Dragons](https://modrinth.com/mod/saints-dragons)
- [GeckoLib](https://modrinth.com/mod/geckolib)
- [Cloth Config](https://modrinth.com/mod/cloth-config)

第三方 JAR、参考源码、缓存和测试世界不纳入本工程的版本管理。发布时只发布自己构建的附属模组 JAR，并声明前置依赖；借用上游素材前另行核对其资产授权。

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
- 在本机单人集成服务器验证了回霆的双向回扫、单体上挑、第三印覆盖、打空保留、墙体遮挡及重载试演场。演示目标固定，移动目标和多人专用服务器尚未验证。

已知上游问题：加载世界数据时，GWRE 1.2.9 内附的两张灾变联动战利品表会引用未安装的灾变物品，以及未注册的 `gwrexpansions:tidal_pistol`，因此日志可能出现两条 loot table 解析错误。该组合下客户端继续运行，群龙配置继续加载；本工程保留上游发布 JAR 原样，尚未修改这些无关联动资源。

本机验证日志在 `.downloads/final-build.log`、`.downloads/client.log` 和 `run/logs/` 下。`LICENSE.txt` 是官方 MDK 附带的 Forge 许可说明。

工程已统一更名为 Draconic Arsenal；重命名后的 `clean build genIntellijRuns --offline` 验证通过，日志为 `.downloads/rename-build.log`。IDEA 中重新加载 Gradle 工程即可刷新模块名称。
