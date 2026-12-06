<p align="center"><img src="icon-512.png" width="88" alt="应用图标"></p>

# AI马桶智联 · 第三方 Android 客户端

从微信小程序「AI马桶智联」逆向出 BLE 通讯协议，并实现了一个功能对等的原生 Android APP。
不依赖微信，打开即用。v1.2 起改为「控制 / 设置 / 日志」三页布局并支持应用内更新；v1.3 加入应用图标，12 项功能改为点按即执行。

- **APK**：`AI马桶智联-v1.3.apk`（另见 `app/build/app-debug.apk`）
- **最新版本**：v1.3（versionCode 4）
- **Releases**：https://github.com/youyoudezhuzhu/ai-toilet-remote/releases
- **协议文档**：[PROTOCOL.md](PROTOCOL.md)
- **实测设备**：一加 7 Pro（GM1911，Android 17 / crDroid，KernelSU root）+ TT 智能马桶
- **实测结果**：扫描 → 连接 → 握手同步 → 状态解析（DP24–49）→ 下发指令 → 设备回显，全链路通过

## 功能对照（小程序 → APP）

| 小程序功能 | APP 实现 |
|---|---|
| 扫描适配设备（PID `q3s6ps`） | ✅ 自动识别并标记「适配」，可切换显示全部 BLE 设备 |
| 连接 / 断开 / 上次设备自动连接 | ✅ 含 133 错误自动重试 |
| 设备重命名（本地保存） | ✅ 长按设备行或已连接名称 |
| 设备状态实时显示 | ✅ 握手后查询 + 每 10 s 刷新，DP1–49 全量展示 |
| 12 项功能：翻盖/冲水/翻圈/泡泡卫/烘干/自洁/臀洗/童洗/妇洗/节能/夜间/照明 | ✅ DP28=1..12；点按执行，不保持选中 |
| 停止当前动作 | ✅ DP28=0；结束清洗、烘干等动作，不是关机 |
| 水温（关/35/37/40） | ✅ DP24 |
| 座温（关/35/37/39） | ✅ DP25 |
| 风温（1–4 档） | ✅ DP26 |
| 智能温度（关闭/春秋/夏/冬，含联动预设） | ✅ DP27 + 联动 DP24/25/26 |
| 清洗水压 / 清洗位置（1–4 档） | ✅ DP29 / DP30（滑杆） |
| 移动清洗 / 坐浴模式 / 冷热按摩 / 强弱按摩 | ✅ DP31–34 |
| 电源开关 | ✅ DP1 |
| 自动冲水 / 入座润壁 / 智能翻盖 / 脚部感应 | ✅ DP46–49 |
| 自动连接附近设备 | ✅ DP35 |
| 模拟人体入座 | ✅ DP36 |
| 入座启动泡泡 | ✅ DP37 |
| UV 紫外线杀菌 | ✅ DP38 |
| 语音系统 | ✅ DP39 |
| 冲水方式（烘干前/离座后） | ✅ DP40 |
| 雷达感应距离 1–5 档 | ✅ DP41 |
| 自动闭盖 0/1/2/5 min | ✅ DP42 |
| 水箱冲水 1–4 min | ✅ DP43 |
| 单次清洗 60/90/120/240 s | ✅ DP44 |
| 恢复默认设置 | ✅ DP45（带确认弹窗） |
| 启动自动连接上次设备（本地） | ✅ 设置 → 启动时自动连接 |
| 原始报文日志 | ✅ 日志页（复制 / 清空） |
| 检查与安装更新 | ✅ 设置 → 检查更新，GitHub Release 直连 |
| 签名固定、免卸载升级 | ✅ 所有版本使用同一个 release key |

> 小程序本身只走 BLE，没有云端接口，因此控制链路也不需要服务器；更新检查只访问 GitHub。

## 界面

- **控制**：设备卡 → 当前状态（模式 / 水温 / 座温 / 风温 / 水压）→ 12 项功能宫格 → 温度调节 → 清洗（水压 / 位置滑杆 + 按摩）→ 智能感应。
- **设置**：设备名称 / 自动连接 / 电源 / 设备参数 / 维护 / 更新 / 诊断。
- **日志**：完整收发报文与连接状态，等宽字体，可复制、清空。

## 在线更新

- 启动后最多每 6 小时静默检查一次；设置 → 检查更新可手动触发。
- 更新清单：[`update.json`](update.json)（拉取仓库 `main` 分支），安装包来自 GitHub Release。
- 下载后校验 SHA-256，校验通过才交给系统安装器覆盖安装。
- 首次安装需要在系统中允许「AI马桶智联」安装未知应用。
- 装有 Google Play 的设备可能弹出「Play 保护机制」扫描提示，选择「扫描应用」→「安装」即可。
- 新旧版本使用同一签名，升级不需要卸载；已在真机上验证 1.1 → 1.2 的应用内升级。

发版流程：

1. 修改 `app/build.sh` 中的 `--version-code` / `--version-name`；
2. 执行 `bash app/build.sh`；
3. 用生成的 APK 创建 GitHub Release（资产名建议 `AI-Toilet-<版本>.apk`）；
4. 更新 `update.json` 的 `versionCode`、`versionName`、`apkUrl`、`sha256`、`notes` 并推送到 `main`。

## 签名（重要）

- 所有版本固定使用 `app/ai-toilet.keystore`（不是每次构建新生成）。
- 该 keystore **不进入公开仓库**，请自行备份；丢失后新版本将无法覆盖安装，只能卸载重装。
- 证书 SHA-256：`02:1B:D9:F7:84:8C:49:61:F2:A8:BA:80:AC:D3:7F:AF:6B:47:81:06:53:73:01:10:58:F3:9A:09:72:2C:3E:E7`
- `app/build.sh` 在缺少 keystore 时会直接报错，不会自动生成新密钥。

## 构建

不需要 Gradle。使用本机已有的 Android SDK（`C:/work/fusionplay/toolchain/android-sdk`）：

```powershell
bash C:/work/selfop/toilet/app/build.sh
```

脚本会依次执行 aapt2 → javac → d8 → zip → zipalign → apksigner，
输出 `app/build/app-debug.apk`（固定签名，直接安装即可）。

环境：Android SDK build-tools 35、platform android-36、JDK 21（toolchain 自带）。

## 安装与使用

```powershell
adb install -r C:/work/selfop/toilet/app/build/app-debug.apk
```

1. 打开「AI马桶智联」，首次授予附近设备/蓝牙权限（Android 12+ 为「附近的设备」）。
2. 自动扫描 20 秒；列表中出现带「适配」标记的 `TT` 设备即为马桶。
3. 点击设备行连接；状态卡显示「已同步」后出现全量数据。
4. 控制页点击功能/温度/开关即下发；清洗水压和位置拖动滑杆，松手后下发。
5. 设置页可改名、调整设备参数、恢复默认、检查更新。
6. 断线后 APP 自动重试 3 次；连接卡内可「重新同步」。

## 目录

```
toilet/
├─ app/
│  ├─ AndroidManifest.xml
│  ├─ build.sh                     # 一键构建脚本（固定签名）
│  ├─ res/                         # 自适应应用图标（矢量前景/背景）
│  └─ src/com/selfop/tmc/
│     ├─ Protocol.java             # 分帧/CRC/DP 编解码
│     ├─ BleController.java        # 扫描/GATT/队列/重试/握手
│     ├─ MainActivity.java         # 三页 UI 与交互
│     ├─ IconView.java             # 自绘线性图标
│     ├─ SignalView.java           # RSSI 信号格
│     ├─ UpdateChecker.java        # GitHub 更新检查/下载/校验
│     └─ UpdateProvider.java       # 把 APK 交给系统安装器
├─ PROTOCOL.md                     # 协议与 DP 表
├─ update.json                     # 在线更新清单
├─ AI马桶智联-v1.3.apk              # 构建产物
├─ icon-512.png                    # 应用图标预览
├─ tools/
│  ├─ wxunpack.py                  # wxapkg 解包
│  ├─ parse_btsnoop.py             # HCI 抓包解析
│  └─ ui_find.py                   # 测试辅助（按文本找控件坐标）
└─ screenshot.png                  # 真机运行截图
```

> 反编译得到的小程序源码（`unpacked/`）、原始 wxapkg 与 HCI 抓包日志属于第三方代码/本机数据，
> 未上传到仓库（已加入 `.gitignore`）；协议结论与复现步骤见 [PROTOCOL.md](PROTOCOL.md)。

## 已知限制

- 仅在一台 TT 马桶（固件 PID `q3s6ps`）上验证；同系列不同型号的 DP 含义可能略有差异。
- 设备密钥 `8910199948`、PID `q3s6ps` 来自当前小程序版本，厂商更新后可能需要重新提取。
- 设备使用随机 BLE 地址，自动连接依赖地址不变；地址变化时重新扫描即可。
- 连接信号较弱时可能连续出现 `status=133`，重试机制通常能恢复；靠近马桶效果更好。
- 在线更新需要能够访问 GitHub；网络不可达时会提示检查失败，不影响本地控制。
- 小程序的多语言（中/英/韩/日）未复刻，APP 为中文界面。

## 免责声明

仅供个人对自己拥有的设备做互操作/学习用途。请勿用于未经授权的设备。
