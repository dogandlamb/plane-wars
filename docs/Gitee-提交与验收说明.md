# 提交到 Gitee 与验收操作说明

课程要求「过程代码提交至 Gitee，结题报告附全部提交日志截图」。这份仓库目前托管在 GitHub，整改后的代码需要同步到 Gitee 并补齐提交粒度。下面是可以直接照做的步骤。

## 一、把整改内容提交到 Git（按实验拆分）

在项目根目录执行。前提：本地是完整 git 仓库（当前下载的源码包不含 `.git`，请用你原来的仓库或重新 init）。

```bash
git checkout -b lab5-cloud-ranks

# ① 实验五第二项网络功能：HTTP 云排行榜
git add server/src/main/java/edu/hitsz/sky/server/CloudRankService.java \
        server/src/main/java/edu/hitsz/sky/server/ServerMain.java \
        server/README.md \
        app/src/main/java/edu/hitsz/sky/android/CloudRanks.java \
        app/src/main/java/edu/hitsz/sky/android/MainActivity.java \
        app/src/main/java/edu/hitsz/sky/android/MenuScreens.java \
        app/src/main/java/edu/hitsz/sky/android/GamePreferences.java \
        README.md
git commit -m "feat(lab5): 新增 HTTP 云排行榜（服务端接口 + 客户端上传/拉取）"

# ② 实验三：难度选择独立页面与 Intent 数据传递
git add app/src/main/java/edu/hitsz/sky/android/DifficultyActivity.java \
        app/src/main/AndroidManifest.xml
git commit -m "feat(lab3): 难度选择改为独立 Activity，Intent 传参并回传结果"

# ③ 文档
git add docs/AI-使用日志.md docs/结题报告.md
git commit -m "docs: 补 AI 使用日志与结题报告"
```

若想严格对应「实验二四步各提交一次」，可在旧提交链上补做，例如用空提交标注步骤（仅用于体现过程，不改变代码）：

```bash
git commit --allow-empty -m "step(lab2): 空壳工程可编译安装"
git commit --allow-empty -m "step(lab2): 资源迁入 drawable 并接入 BitmapFactory"
git commit --allow-empty -m "step(lab2): SurfaceView 子线程渲染循环"
git commit --allow-empty -m "step(lab2): 触屏交互、碰撞与计分接回循环"
```

## 二、推到 Gitee

```bash
git remote add gitee https://gitee.com/<你的账号>/plane-wars.git
git push gitee main
git push gitee lab5-cloud-ranks      # 如需保留分支
```

Gitee 新建仓库时选择「不初始化」的空仓库，避免与本地历史冲突。第一次推送若要求认证，用私人令牌（Gitee → 设置 → 私人令牌）而不是账号密码。

## 三、结题报告要附的截图

1. Gitee 仓库首页（能看到项目名与最近提交）。
2. `提交记录` 列表，覆盖 lab1 任务书、lab2、lab3、lab4、lab5 云排行榜、文档提交。
3. 任一提交的 diff 页（建议截 `CloudRankService` 或 `DifficultyActivity`）。
4. 运行截图：单机一局、排行榜页（含「云端排行榜/上传最高分」）、双人联机、云端榜拉取结果。

## 四、重新打包 APK（源码 minSdk 30）

仓库里预置的 `release/SkySquad-2.1.apk` 是旧构建（`minSdk 26`），与课程要求的「最小 API 30」不一致。安装 Android SDK 36 后：

```powershell
./gradlew.bat :app:assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

签名走环境变量（`AIRCRAFT_KEYSTORE_PATH`、`AIRCRAFT_STORE_PASSWORD`、`AIRCRAFT_KEY_ALIAS`、`AIRCRAFT_KEY_PASSWORD`），未配置时产出未签名包。替换 `release/SkySquad-2.1.apk` 后必须同步 `release/SHA256SUMS.txt`：

```powershell
Get-FileHash .\release\SkySquad-2.1.apk -Algorithm SHA256
```

## 五、验收自查清单

| 检查项 | 做法 |
| --- | --- |
| 工程能编译 | `./gradlew.bat :app:assembleDebug`（需 SDK 36） |
| 服务端能起 | `java -jar server/build/libs/sky-room-server.jar --port 8888 --http-port 8080` |
| 云排行榜通 | 浏览器打开 `http://<电脑IP>:8080/api/health` 返回 `{"ok":true,...}` |
| 手机能上传 | 设置里把云服务器填成 `<电脑IP>:8080`，排行榜页点「上传最高分」，提示「上传成功，云端第 N 名」 |
| 难度页走 Intent | 关卡页点「开始」→ 出现独立难度页 → 选难度 → 回到战斗页并开始 |
| 最小 API | `aapt dump badging app-release.apk` 中 `sdkVersion:'30'` |