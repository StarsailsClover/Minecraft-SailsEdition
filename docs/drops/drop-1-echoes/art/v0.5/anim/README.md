# 回响灵 Echo Wisp — 动画 v0.6（Blockbench 工程 + 关键帧表）

> 对象：回响灵 `sails:echo_wisp`（v0.5「晶铃水母」造型，贴图 `echo_wisp_v05b.png` 64×64）。
> 内容：Blockbench 工程 `echo_wisp_anim_v0.6.bbmodel`（含贴图与 3 套动画）、关键帧数据 `echo_wisp_animation_v0.6.json`、动态预览 GIF ×3、分镜板 `wisp_anim_storyboard.png`。
> 状态：**已接入** `26.4.1-sails.5`（2026-12-24）：`content/src/dev/sails/content/EchoWispModel.java` 增加 `body` 主骨，`EchoWispAnimations.java` / `EchoWispRenderState.java` 按本表关键帧驱动，`EchoWisp.java` 状态机控制 idle / fly / startle 与瞬移时机；实机逐 tick 验证通过。

## 1. Rig（与 v0.5 几何完全一致，仅加一根主骨）

- 在原有 14 个 cube / 5 个 group 之上新增 **`body`**（origin `[0, 6, 0]`，parent `root`），原 5 组改为 `body` 的子级：

| 骨骼 | parent | origin (BB 编辑器坐标: x→东, y→上, z→南) | 包含 cube |
| --- | --- | --- | --- |
| `body` | `root` | [0, 6, 0] | —（主骨） |
| `bell` | `body` | [0, 10, 0] | dome_top, dome_mid |
| `skirt` | `body` | [0, 8.5, 0] | skirt_front / back / left / right |
| `core` | `body` | [0, 6, 0] | core, connector |
| `chime` | `body` | [0, 3.5, 0] | chime_bell, bead |
| `tendrils` | `body` | [0, 6, 0] | tendril_bl / br / fl / fr |

几何、UV（64×64 box_uv）、贴图均未改动；`body` 静止时 pose 与 v0.5b 完全一致（已渲染对比）。

## 2. 三套动画

| clip | Blockbench 名 | 时长 | ticks @20tps | 循环 | 用途 |
| --- | --- | --- | --- | --- | --- |
| `idle` | `animation.idle` | 2.4 s | 48 | loop | 默认悬浮待机（遗迹 / 虚晶簇附近） |
| `fly` | `animation.fly` | 1.2 s | 24 | loop | 移动 / 受惊后飘离（前倾、裙瓣收缩推进、垂丝与晶铃后拖） |
| `startle` | `animation.startle` | 0.7 s | 14 | once | 玩家靠近 4 格 / 受击时：压缩蓄力 → 向上弹射 → 回落归零 |

**状态机建议**：默认 `idle` 循环；开始移动时 0.2 s 淡入 `fly`；进入受惊（4 格 / 受击）→ 播放 `startle` 一次，在 **0.14–0.20 s（弹射伸展段）触发瞬移**，动画结束后切 `fly`；停稳后淡回 `idle`。`startle` 末帧即静止姿，可直接衔接 `idle` / `fly`。

**关键动作摘要**（完整数值见 JSON）：

- **idle**：`body` 上下浮沉 ±0.3 单位（0.6 s 顶 +0.32，1.8 s 底 −0.22）+ Z 向 ±1.2° 轻摆；`skirt` 开合呼吸 scale 0.96–1.06、±3.5° 轻扭；`bell` 反向微倾并 1.0–1.025 呼吸；`core` 心跳 0.94→1.08→0.96→1.06（每循环两次）；`chime` ±5°、`tendrils` 反向滞后 ±3–4°。
- **fly**：`body` 前倾 7°→10°（+X），Z 向 ±2.5° 摆尾，每 0.6 s 一次浮沉脉冲；`bell` scale [1.05,0.95] ↔ [0.97,1.05]，`skirt` 同步开合；`chime` 滞摆 X 5–9°；`tendrils` 后拖 X 10–18° 并 ±2° 拖尾。
- **startle**：
  - 0.00–0.10 s 压缩蓄力：`body` y −0.35、scale [1.10, 0.85, 1.10]、前倾 −4°；`skirt` 外扩 1.18；`core` 1.25；`chime` −12°、`tendrils` −8°。
  - 0.10–0.24 s 向上弹射：`body` y +1.15、scale [0.88, 1.22, 0.88]、前倾 10°；`bell` scale [0.92,1.12]；`skirt` 反收 0.82；`core` 0.80；`chime` 22°、`tendrils` 28°。
  - 0.24–0.42 s 峰值停留：`body` y +1.35、前倾 6°、scale [0.94,1.10]。
  - 0.42–0.70 s 回落：全部通道平滑归零。

## 3. 数据格式（`echo_wisp_animation_v0.6.json`）

- `rig.bones[]`：`{name, parent, origin}`；`rig.cubes_by_bone{}`：按骨骼分组的 14 个 cube（`from/to/origin/rotation/uv_offset`）。
- `animations.<idle|fly|startle>.bones.<bone>.<rotation|position|scale>[]`：`{time, value:[x,y,z]}`。
  - 坐标系：Blockbench 编辑器坐标（x 东 / y 上 / z 南）；**rotation 为角度（Euler XYZ），绕该骨骼 origin**；**position 为模型单位偏移**（1 方块 = 16 单位，加到骨骼原点上）；**scale 为倍率**（1.0 = 原尺寸）。
  - 所有关键帧为线性插值（Blockbench 工程中为 linear；需要柔和可自行套 smoothstep / Catmull-Rom）。
- 与 Java 版对应：若走 `AnimationDefinition` + `KeyframeAnimations`，可把每个 `bones.<bone>.<channel>` 直接映射为对应通道的关键帧集合（角度→弧度，position /16 转方块偏移，scale 原值）；若用其它动画库，按同一骨骼层级挂即可。**`body` 必须作为父骨骼存在**（所有子骨骼变换相对它）。

## 4. 文件

| 文件 | 说明 |
| --- | --- |
| `echo_wisp_anim_v0.6.bbmodel` | Blockbench 工程（format `modded_entity`，含内嵌贴图与三套动画；打开后切「动画模式」即可播放） |
| `echo_wisp_animation_v0.6.json` | 关键帧数据表 + rig/cube 全量数据（给 dev） |
| `echo_wisp_v05b.png` | 64×64 贴图副本（= `art/v0.5/entity/echo_wisp.png` 的 v0.5b） |
| `wisp_anim_idle.gif` · `wisp_anim_fly.gif` · `wisp_anim_startle.gif` | 由 Blockbench 逐帧截图合成的动态预览（深色底；idle 12 帧 / 2.4 s，fly 11 帧 / 1.1 s，startle 10 帧 / 0.7 s） |
| `wisp_anim_storyboard.png` | 静态分镜板：每套 6 帧 + 动作说明 |

> 说明：GIF 帧由 Blockbench offscreen view 逐帧截图（480–520 px 视口、固定机位）合成，仅用于预览；游戏内以 `.bbmodel` / JSON 数值为准。

## 5. 给 dev 的接入待办

- [x] 给 `EchoWispRenderer` 的模型加 `body` 根骨骼（或等价变换根），原五组挂到 `body` 下；几何/UV/贴图不变。
- [x] 实现三套动画并按状态机切换（idle / fly / startle，时长与 tick 见上表）。
- [x] `startle` 触发点接「玩家 4 格内 / 受击」并绑定瞬移时机（实现为 startle 第 4 tick，即 0.20s，尝试 8–16 格安全落点瞬移）。
- [x] 现有 `EchoWispRenderer` 若用原版 Allay 模型，需要换成 v0.5 晶铃水母几何（见 `art/v0.5/entity/echo_wisp.png` + 本工程 `rig.cubes_by_bone` 的 14 个 box）。