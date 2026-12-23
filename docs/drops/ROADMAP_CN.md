# Sails Drop 路线图（末地线）

> 状态：活文档，随每次 Drop 复盘更新。策划流水线：上游雷达 → 提案 → 设计稿 → 拆任务 → 实现与验收 → 发版复盘。

## 节奏

- 跟随 Mojang 的季度 game drop：每个新基线发布后 2–4 周内发对应的 Sails Drop，不另开时间表。
- 技术版本号沿用 `<mc_version>-sails.<N>`；每个功能批次另起 Drop 代号。

## 末地三部曲

| Drop | 代号 | 主题 | 主要内容 | 依赖的 v3 能力 | 状态 |
| --- | --- | --- | --- | --- | --- |
| Drop 1 | 末地回响 Echoes of the Void | 被遗忘的末地 | 星陨遗迹、虚晶石方块组、回响灵、回响之眼；新食物（烤紫颂果 / 紫颂果煲 / 紫颂蘑菇炖）、闪现、静视 | 类注入与注册 hook、`call-redirect` 静态转发、`json-patch` | 已发布（`26.4.1-sails.5`） |
| Drop 2 | 龙之再临 Dragon's Return | 龙战革新与龙鳞装备 | 龙冢结构、龙骨石方块组、龙裔、龙鳞套、再临之龙三阶段 Boss | `hook-inject`（实体 tick / 玩家 tick）、`call-redirect`、`json-patch` | 提案与设计稿 v1.0 已定稿，任务见 `TASKS_CN.md` |
| Drop 3 | 新末地群系 | 外岛生态 | 新末地群系与地貌 | 改 `TheEndBiomeSource` 世界生成代码 | 待立项 |

## 备选池

| 代号 | 主题 | 摘要 |
| --- | --- | --- |
| 潮间带 Tideline | 海岸拾贝 | 寄居蟹、螺壳、贝壳石六件套（原 Drop 1 候选，暂缓） |
| 季风航路 Trade Wind | 船与风 | 帆布系列方块、信天翁、船受风影响 |
| 灯塔海岸 Lantern Coast | 光与航标 | 航标灯方块实体、灯鱼 |