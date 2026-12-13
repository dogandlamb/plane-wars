# AI 使用日志

> 用途：课程要求记录 AI 在实验过程中的使用情况（目的、提问、采纳与改写、自己判断）。
> 说明：本文件按实验整理的是**本次整改中真实发生的技术决策与代码落点**，日期为占位（请按你实际对话时间补填）；
> 每条都能在代码里找到对应实现，不虚构未做的工作。

## 通用约定

- 智能工具只用于：查 API 用法、生成骨架代码、解释报错、检查实现与文档是否对得上。
- 涉及游戏规则（碰撞、计分、难度曲线）的判断以 `shared/core` 的既有实现为准，不采纳与之冲突的生成结果。
- 所有 AI 生成的代码都经人工改写并落到项目既有风格（无第三方 HTTP 库、UI 用代码搭建、注释用中文/英文既有风格）。

## 实验一 · 任务书

| 项 | 内容 |
| --- | --- |
| 时间 | （待填） |
| 目的 | 把 Windows 版代码按「可复用 / 需替换 / 后续实验」三类盘点 |
| 提问要点 | 「Swing 的 Graphics/ImageIO 在 Android 里分别对应什么」「哪些逻辑与平台无关可以照搬」 |
| 采纳 | 分类框架（纯逻辑照搬、平台相关替换、后续实验补）；图片 `ImageIO→BitmapFactory`、绘制 `Graphics→Canvas`、输入 `MouseListener→MotionEvent` 的映射 |
| 自己改写 | 结合本项目实际类名列出迁移清单，补上「Intent 页面跳转」「SQLite 排行榜」两条替换项 |
| 产物 | `docs/实验一-任务书.docx` |

## 实验二 · 代码迁移

| 项 | 内容 |
| --- | --- |
| 时间 | （待填） |
| 目的 | 搭 Activity + SurfaceView 的游戏循环，替换绘制与输入 |
| 提问要点 | 「SurfaceView 子线程循环怎么写才不 ANR」「surfaceDestroyed 里如何安全退出线程」「BitmapFactory 如何避免重复 decode」 |
| 采纳 | `SurfaceHolder.lockCanvas → 绘制 → unlockCanvasAndPost` 的循环骨架；`surfaceDestroyed` 置标志位并 `join` 渲染线程 |
| 自己改写 | 把循环改成帧驱动（`Frame` 快照 + `renderThread`），加入低特效开关和触屏拖动偏移，避免每次 decode 图片（改为 `ImageManager` 一次解码复用） |
| 落点 | `GameSurface`、`ImageManager`、`WorldPainter` |
| 未采纳 | 生成的「在 onDraw 里 new Paint()」写法（会持续分配对象），改为字段复用 |

## 实验三 · 界面、Intent 与音频

| 项 | 内容 |
| --- | --- |
| 时间 | （待填） |
| 目的 | 难度选择页、页面跳转、音乐开关、BGM/音效封装 |
| 提问要点 | 「MediaPlayer 切歌时如何避免两个播放器同时出声」「SoundPool 在 load 未完成时 play 会怎样」「startActivityForResult 的回传写法」 |
| 采纳 | 单例式音频封装思路（`MyMediaPlayer` / `MySoundPool`，再由 `SoundRack` 做门面）；`SoundPool.OnLoadCompleteListener` 里才允许播放 |
| 自己改写 | Boss 曲与主 BGM 用同一 MediaPlayer 切 `dataSource`，切曲前 `reset()`，避免叠音；音量与静音统一走 `GamePreferences` 并用 `OnSharedPreferenceChangeListener` 即时生效；难度页改为独立 `DifficultyActivity`，用 `Intent` 传 `stage`/`difficulty`、用 `setResult` 回传 |
| 落点 | `music/MyMediaPlayer`、`music/MySoundPool`、`SoundRack`、`DifficultyActivity`、`MainActivity.onActivityResult` |
| 未采纳 | 生成的「用 Service 播 BGM」方案：本项目 BGM 生命周期与 Activity 一致，Service 反而增加泄漏面；Service 只用于联机保活 |

## 实验四 · 排行榜与 SQLite

| 项 | 内容 |
| --- | --- |
| 时间 | （待填） |
| 目的 | ListView + 自定义 BaseAdapter + 删除 + SQLite 持久化 |
| 提问要点 | 「BaseAdapter 的 ViewHolder 复用怎么写」「SQLiteOpenHelper 单例的正确写法」「删除后如何只刷新列表」 |
| 采纳 | ViewHolder 复用骨架；`SQLiteOpenHelper` + DAO 接口分层的结构 |
| 自己改写 | 删除用主键 `id` 而不是列表下标，避免删错行；旧 SharedPreferences JSON 记录做一次性迁移（`records_migrated_to_sqlite` 标记）；排序写在 SQL（`ORDER BY score DESC, time DESC`），不在 Java 里排 |
| 落点 | `dao/RankDbHelper`、`dao/SQLiteScoreRecordDao`、`dao/ScoreRecordDao`、`RankAdapter`、`res/layout/screen_scores.xml` |

## 实验五 · 网络与联机

| 项 | 内容 |
| --- | --- |
| 时间 | （待填） |
| 目的 | 联机对战 + 独立服务端 + 另一项网络功能（云排行榜） |
| 提问要点 | 「TCP 长连接如何做到 20Hz 快照不粘包」「服务端如何判定双方都结束」「HttpURLConnection 在 Android 主线程的限制」「不引第三方库怎么起 HTTP 服务」 |
| 采纳 | 定长头 + 长度前缀的帧格式思路；`ServerSocket` 每连接一线程；JDK `com.sun.net.httpserver` 起 HTTP 服务 |
| 自己改写 | 协议改为版本化（`WireCodec.VERSION=3`）+ 固定帧上限 1MB；结算改为「先到者挂起 `waitForRival`，两人都结束才广播」；云排行榜用扁平 JSON 手写解析（避免给服务端引入依赖），并做分数/关卡/名字长度校验与 500 条截断；客户端 `HttpURLConnection` 放到单线程池，回调统一 `Handler(mainLooper)` |
| 落点 | `shared/net/*`、`server/CloudRankService`、`CloudRanks`、`MainActivity.uploadBestScore/showCloudRanks` |
| 未采纳 | 生成的「用 OkHttp + Gson」方案：课程示例是 OkHttp，但本项目要保持零第三方依赖的离线构建，改用 `HttpURLConnection` + `org.json`（Android 内置） |

## 本次整改（2026-12-13）

| 项 | 内容 |
| --- | --- |
| 目的 | 按评审结论补齐「另一项网络功能」与「Intent 跳转」 |
| 做法 | 服务端新增 `CloudRankService`（HTTP + TSV 持久化），客户端新增 `CloudRanks` + 排行榜页两个入口 + 设置页服务器地址；新增 `DifficultyActivity` 并接回关卡页 |
| 验证 | `javac --release 11` 编译 `shared`+`server` 共 60 个源文件通过；实跑服务端并用 curl 验证 health/上传/排序/400/落盘/UTF-8 中文名 |
| 人工把关 | 中文乱码先怀疑服务端，实际用 UTF-8 文件复测后确认是 git-bash 控制台编码问题，未改服务端代码 |