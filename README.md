# Sleep Is All You Need · 大睡哨兵

**AI 负责卷，人负责睡。**

> *Sleep Is All You Need* (formerly *While You Slept*) is a sleep-first Android app that watches for new AI model
> releases from the vendors you choose — and, by default, never wakes you up
> for them. Overnight releases are bundled into one morning digest. An alarm
> exists, but only if you opt in, and only for flagship models.

一个 Android App：当你关注的厂商发布新模型时提醒你——但默认绝不在你睡觉时吵你。
它替你守夜，你安心大睡；醒来时，一条简报告诉你昨夜 AI 们卷出了什么。

仓库：https://github.com/534pine/sleep-is-all-you-need

## 大睡理论如何落地

“大睡理论”一句话：模型迭代快到追不上，今天熬夜学的技巧下个版本就过时，
与其焦虑追赶，不如先睡好觉，等更强的模型落地。这个 App 把它做成产品规则：

1. **默认不打扰**：默认静默时段 22:00–08:00。期间发现的新模型不发通知，
   先存入“睡醒简报”，静默结束时汇总成**一条**通知送达。
2. **默认睡醒汇总**：提醒模式默认是“睡醒汇总”，不是实时推送。
3. **闹钟是叛逆选项**：全屏闹钟叫醒必须用户主动开启，且**只对旗舰级模型**
   （Opus / Ultra / Pro / Max / 新一代旗舰等启发式判断）触发；普通新模型永远不配叫醒你。
4. **不制造焦虑**：文案是“你睡的这段时间，X 发了 Y。AI 卷完了，醒了再看。”
   没有倒计时、没有红点、没有“再不看就落后了”。
5. **低频守夜**：后台约每 6 小时检查一次（JobScheduler，需网络），省电、不刷接口。
6. **首次不刷屏**：第一次运行只建立基线，记住已有模型，绝不为旧模型发通知；
   之后勾选新厂商也不会把它的存量模型一股脑推给你。

## 功能

- 勾选关注的厂商：OpenAI、Anthropic、Google、Meta、xAI、DeepSeek、阿里 Qwen、
  Moonshot Kimi、智谱、Mistral、字节跳动、MiniMax、Cohere、NVIDIA、Microsoft
  （默认勾选 OpenAI / Anthropic / Google / DeepSeek / Qwen）
- 三种提醒模式：睡醒汇总（默认）/ 立即通知 / 旗舰闹钟叫醒
- 静默时段开关与起止小时可调；简报在静默结束时送达（AlarmManager）
- 全屏闹钟界面：响铃 + 震动，可停止或 10 分钟后稍后再叫
- 立即检查、测试通知、最近发现列表、守夜状态
- 开机/更新后自动恢复后台任务；电池优化白名单入口
- 多语言：简体中文 / 繁體中文 / English / 日本語 / 한국어 / Español / Français /
  Deutsch 共 8 种，随系统语言自动切换（v1.1.0 起）；系统语言不在列表时回退英文

## 数据源与局限

- **主数据源**：OpenRouter 公开模型目录 `GET https://openrouter.ai/api/v1/models`
  （无需 API key）。以“目录里新出现的模型 ID”为新发布信号，厂商由 ID 前缀判断，
  `:free` 等变体 ID 会被过滤，`created` 超过 21 天的重新上架旧模型不会通知。
- **补充数据源**：OpenAI / Anthropic / Google DeepMind / Google AI / Meta AI 官方博客 RSS，
  用关键词过滤“发布新模型”类文章；任一 feed 失败不影响主流程。
- **局限**：
  - 目录上架时间 ≠ 官方发布瞬间，可能晚几小时；没上架 OpenRouter 的模型
    （如纯图像/视频/语音模型、区域限定模型）可能漏报，RSS 只能部分补齐。
  - 厂商覆盖以 OpenRouter 目录为准；前缀映射写在 `Vendors.java`，厂商改名时需更新。
  - “旗舰级”是名称启发式判断（`Logic.isFlagship`），可能误判；
    它只影响闹钟模式，不影响普通通知。
  - 后台检查受系统省电策略影响，6 小时是目标间隔而非精确承诺；
    国产 ROM 建议把 App 加入电池优化白名单/自启动。

## 权限说明

| 权限 | 用途 |
|---|---|
| INTERNET / ACCESS_NETWORK_STATE | 拉取模型目录与 RSS |
| POST_NOTIFICATIONS | 发送睡醒简报/新模型通知（运行时申请） |
| SCHEDULE_EXACT_ALARM | 清晨简报准时送达、闹钟稍后提醒（闹钟模式会引导授权） |
| USE_FULL_SCREEN_INTENT | 旗舰闹钟全屏显示（仅闹钟模式触发） |
| VIBRATE / WAKE_LOCK | 闹钟震动与亮屏 |
| RECEIVE_BOOT_COMPLETED | 开机后恢复守夜任务 |
| REQUEST_IGNORE_BATTERY_OPTIMIZATIONS | 可选：加入白名单保后台 |

App 不收集任何用户数据，不需要账号，设置与记录只存在本机 SharedPreferences。

## 安装

把 `while-you-slept.apk` 传到手机上点击安装（需允许“安装未知应用”）。
首次打开：勾选厂商 → 保存并开始守夜 → 允许通知权限。
建议再点“允许后台运行”加入电池白名单。Android 8.0（API 26）及以上。

## 构建

纯 Java、无 AndroidX、无 Gradle，手动 `aapt2 + javac + d8 + zipalign + apksigner`。

前置：JDK 17+，Android SDK（`platforms;android-34`、`build-tools;34.0.0`）：

```bash
# 安装 SDK 命令行工具后：
sdkmanager "platforms;android-34" "build-tools;34.0.0"
export ANDROID_HOME="$HOME/android-sdk"   # 按你的 SDK 位置调整
./build.sh          # 产出 build/while-you-slept.apk
./build.sh --test   # 桌面逻辑自检（静默时段/旗舰判断/厂商映射）
```

签名 keystore 默认生成在 `~/.while-you-slept/release.keystore`（仓库外），
仓库里不含任何默认口令：首次构建会生成随机口令并存到 keystore 旁的
`keystore-pass.txt`（chmod 600），也可用环境变量 `KEYSTORE` / `KEYSTORE_PASS` 覆盖。
**请备份 keystore 和口令**，丢了就无法用同一签名覆盖升级已安装的 App。

## 结构

```
src/com/pine/sleepfirst/
  MainActivity.java    单 Activity 程序化 UI（深色助眠风）
  ModelChecker.java    拉目录/RSS、diff、睡优先的投递决策
  Logic.java           纯逻辑：静默时段、旗舰判断（可桌面测试）
  Vendors.java         厂商与 OpenRouter 前缀映射
  Labels.java          厂商显示名的本地化映射
  ResultText.java      检查结果按当前系统语言渲染
  Store.java           SharedPreferences 持久化
  Notifier.java        简报通知与旗舰闹钟通知
  Scheduler.java       JobScheduler 周期检查 + 清晨简报闹钟
  CheckJobService.java / BootReceiver.java / DigestReceiver.java / AlarmReceiver.java
  AlarmActivity.java   全屏闹钟界面
test/                  桌面逻辑自检
res/values*/           8 种语言 strings.xml（默认 values/ 为英文回退）
```

## License

MIT — see [LICENSE](LICENSE).
