# Stormcall audio attribution / 殷雷之息音效来源

## 0.2.18 雷牙咬合

回链命中时，`storm_bite` 固定播放雷牙 C2。素材来自项目作者提供的 `leiya_B.wav` 和 `leiya_C.wav`。剪辑保留 C 的回收声和收尾电弧，将 B 的咬合声与 C 的主冲击对齐，减轻开头的尖响并缩短碎电尾音。成品与试听资源包中的 48 kHz 单声道 Vorbis 音轨一致。下方 0.2.13 的两条旧咬合音轨已停用。

## 0.2.17 殷雷之息分段音效

本版采用项目作者提供的五段 `huiting` 音效。完整的 8 秒样带用于核对分段和衔接。游戏根据开火、超载与松手分别触发声音，超载时机由玩家决定。

| 游戏事件 | 源文件 | 处理 |
|---|---|---|
| `storm_pulse` | `huiting_start.wav` | 保留 0.30 秒起音，末端与常态循环衔接。 |
| `storm_sweep` | `huiting_loop.wav` | 常态循环 4.20 秒，保留原接缝。 |
| `storm_gather` | `huiting_overload_start.wav` | 先响电裂，约 65 毫秒后接原片的主雷，叠加近雷，保留 0.65 秒含尾音的完整起手。 |
| `storm_overload_loop` | `huiting_overload_loop.wav` | 超载循环 2.50 秒，在起手后约 0.45 秒淡入。 |
| `storm_tail` | `huiting_stop.wav` | 剪除末尾静音，保留 0.20 秒收束声。 |

五段音效均转为 48 kHz 单声道 Vorbis，并调整增益和峰值。起手另使用下方署名的 InspectorJ 近雷录音（CC BY 3.0）与 Brian MacIntosh 的特斯拉线圈录音（CC0），经裁切、变速、滤波和分层混音。原有的 `storm_howl` 降低音量作为背景龙吼。下方第三方素材许可仅适用于相应的原作品。

## 0.2.16 近雷与放电

殷雷之息沿用下方列出的授权素材。开火、落雷和超载起手取自 InspectorJ 近雷录音中的两次雷击，叠加 BMacZero 的特斯拉线圈放电和 rubberduck 的烟花爆响。两条喷射循环用 trazzz123 的怪兽喉音、短雷和不等间隔的电火花混音，移除了原先的风声循环和炉火底噪。雷龙吐息仅作动作和声音节奏参考。成品未使用群龙或冰火传说的音频采样。

| 声音事件 | 处理 |
|---|---|
| `storm_pulse`、`storm_tail` | 开火先响电弧，再接近雷和喉音。松手后用短促的降调放电收尾。 |
| `storm_sweep` | 两条变体分别长 6.81 和 7.27 秒，首尾交叉淡化 0.55 秒。 |
| `storm_fall`、`storm_surge` | 落雷缩至 0.38 秒，雷链脉冲约 0.26 秒，减少密集打击时的尾音重叠。 |
| `storm_gather` | 超载起手保留两次相隔约 0.11 秒的重击。移除长滚雷，沿用独立的 `storm_howl` 龙吼。 |

以上七条音轨均经过裁切、变速、分频、包络调整和限幅，以 48 kHz 单声道 Vorbis 编码。

## 0.2.13 收链音效

锁定声 `storm_lock` 用绞盘、锁扣、金属和高频火花剪出两声短响。两条 `storm_bite` 变体在链条回收后叠入咬合、断裂和低频冲击，再用变调喉音和电火花收尾。经裁剪、反向、变速、分频和包络调整，混为单声道 Vorbis。新增素材均按发布页标注的 [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) 使用。

| 作品 | 作者 | 选段 |
|---|---|---|
| [Chain winch sounds](https://opengameart.org/content/chain-winch-sounds) | bart | Marker #2、#7 |
| [80 CC0 RPG SFX](https://opengameart.org/content/80-cc0-rpg-sfx) | rubberduck | chain_01、chain_02、lock_01、metal_01、metal_03 |
| [Crunchy bite](https://opengameart.org/content/crunchy-bite) | fvcalderan | 作者用自己声音录制的咬合声 |
| [Deep Bone Crack/Break SFX](https://opengameart.org/content/deep-bone-crackbreak-sfx) | Zane Little Music | Deep Break 6、9、10 |

其余使用下方 BMacZero 的电火花、Almitory 的气流、trazzz123 的怪兽吼声和 rubberduck 的烟花音效。

## 0.2.12 混音

本版重新剪辑了开火、停喷、两段持续喷射、超载重击和龙吼共六条音轨。持续喷射用变调喉音、风声、火焰爆裂和电火花分层，两条变体各长 3.13 秒，首尾交叉淡化。超载起手用倒放气流、近雷、滚雷和怪兽吼声叠加，前 0.4 秒压低持续喷射，给重击和吼声留出空间。音源沿用下列授权素材。

## 0.2.11 混音

开火用变调的怪兽喉音叠加风声、短促气流和放电。持续喷吐在两组不同的气流和喉音之间切换。落雷加入近雷的前沿和滚雷尾声。超载开头由短促吸气、两次重击和拉长的低频滚雷组成，龙吼稍后进入。启动节奏参考了灾厄模组的肾上腺素效果，所有采样取自下列授权来源。未使用灾厄音轨、示例视频音轨或 MIDI。

## 使用与署名

以下两份作品使用 [Creative Commons Attribution 3.0 Unported](https://creativecommons.org/licenses/by/3.0/) 授权。若发布含这些片段的模组、资源包、音频或视频，请保留作者、作品、来源、许可链接和修改说明。可随包附上本文件。

- [“Thunder, Very Close, Rain, 01.wav”](https://opengameart.org/content/thunder-very-close-rain-01) by InspectorJ ([www.jshaw.co.uk](https://www.jshaw.co.uk/))。作者用 Zoom H1 在英国录制的近雷，录于 2016 年 9 月 15 日。本次截出雷头和次级雷声，对部分片段反向、变速、滤波、调整包络并分层混音。
- [Wind Loop](https://opengameart.org/content/wind-loop) by AntumDeluge，基于 [Jonathan Shaw (InspectorJ) 的原始风声](https://freesound.org/people/InspectorJ/sounds/376415/) 制作循环。本次使用的是 OpenGameArt 上的循环版，做了裁剪、变速、滤波、包络、声像处理和分层混音。

其余片段来自标注 [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) 的作品。所有来源按页面标注记录，只有页面明确说明录音设备或录制过程的部分按实录介绍。

| 原作品 | 作者 | 用法 |
|---|---|---|
| [Electricity Sound Effects](https://opengameart.org/content/electricity-sound-effects-0) | Brian MacIntosh / BMacZero | 小型特斯拉线圈实录，裁切单次和连续电火花 |
| [Rain + Long Thunder](https://opengameart.org/content/rain-long-thunder) | WuxiaScrub | 截取约第 22 秒附近的滚雷与低频尾音 |
| [25 CC0 bang / firework SFX](https://opengameart.org/content/25-cc0-bang-firework-sfx) | rubberduck | 烟花录音包中 bang_01、bang_04、cannon_02、shot_01 到 shot_03 的瞬态和短尾音 |
| [CC0 Deep Monster Roar](https://opengameart.org/content/cc0-deep-monster-roar) | trazzz123 | 现成的怪兽音效，分层变调做喉音和超载啸声 |
| [Fire Crackling](https://opengameart.org/content/fire-crackling) | AntumDeluge | 炉火爆裂片段经滤波后作碎电声 |
| [Air Woosh Move](https://opengameart.org/content/air-woosh-move) | Almitory | 空气掠过声，配合吸气、喷口和转火 |


InspectorJ (www.jshaw.co.uk), "Thunder, Very Close, Rain, 01.wav" https://opengameart.org/content/thunder-very-close-rain-01 ; Jonathan Shaw (InspectorJ), https://freesound.org/people/InspectorJ/sounds/376415/ looped by AntumDeluge, "Wind Loop" https://opengameart.org/content/wind-loop . Both CC BY 3.0 https://creativecommons.org/licenses/by/3.0/ . Edited, filtered, pitched, layered and mixed with CC0 effects from OpenGameArt by WuxiaScrub, BMacZero, rubberduck, trazzz123, AntumDeluge and Almitory.

Samples have been trimmed, pitched, filtered, mixed, and encoded to mono Vorbis. See sounds.json for the in-game events.
