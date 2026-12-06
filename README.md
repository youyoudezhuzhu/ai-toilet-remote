# AI马桶智联 · 第三方 Android 客户端

从微信小程序「AI马桶智联」逆向出 BLE 通讯协议，并实现了一个功能对等的原生 Android APP。
不依赖微信，打开即用；界面为深色卡片式布局，包含设备扫描、连接、状态同步与全部控制项。

- **APK**：`app/build/app-debug.apk`（另见根目录 `AI马桶智联-v1.0.apk`）
- **协议文档**：[PROTOCOL.md](PROTOCOL.md)
- **实测设备**：一加 7 Pro（GM1911，Android 17 / crDroid，KernelSU root）+ TT 智能马桶
- **实测结果**：扫描 → 连接 → 握手同步 → 状态解析（DP24–49）→ 下发指令 → 设备回显，全链路通过

## 功能对照（小程序 → APP）

| 小程序功能 | APP 实现 |
|---|---|
| 扫描适配设备（PID `q3s6ps`） | ✅ 自动识别并标记「适配」，可切换显示全部 BLE 设备 |
| 连接 / 断开 / 上次设备自动连接 | ✅ 含 133 错误自动重试 |
| 设备重命名（本地保存） | ✅ 长按设备行或已连接标题 |
| 设备状态实时显示 | ✅ 握手后查询 + 每 10 s 刷新，DP1–49 全量展示 |
| 12 项功能：翻盖/冲水/翻圈/泡泡卫/烘干/自洁/臀洗/童洗/妇洗/节能/夜间/照明 | ✅ DP28=1..12 |
| 停止 | ✅ DP28=0 |
| 水温（关/35/37/40） | ✅ DP24 |
| 座温（关/35/37/39） | ✅ DP25 |
| 风温（1–4 档） | ✅ DP26 |
| 智能温度（关闭/春秋/夏/冬，含联动预设） | ✅ DP27 + 联动 DP24/25/26 |
| 清洗水压 / 清洗位置（1–4 档） | ✅ DP29 / DP30 |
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
| 启动自动连接上次设备（本地） | ✅ 设置区开关 |
| 原始报文日志 | ✅ 底部日志区（可复制/清空） |

> 小程序本身只走 BLE，没有云端接口，因此 APP 也不需要服务器。

## 构建

不需要 Gradle。使用本机已有的 Android SDK（`C:/work/fusionplay/toolchain/android-sdk`）：

```powershell
bash C:/work/selfop/toilet/app/build.sh
```

脚本会依次执行 aapt2 → javac → d8 → zip → zipalign → apksigner，
输出 `app/build/app-debug.apk`（debug 签名，直接安装即可）。

环境：Android SDK build-tools 35、platform android-36、JDK 21（toolchain 自带）。

## 安装与使用

```powershell
adb install -r C:/work/selfop/toilet/app/build/app-debug.apk
```

1. 打开「AI马桶智联」，首次授予附近设备/蓝牙权限（Android 12+ 为「附近的设备」）。
2. 自动扫描 20 秒；列表中出现带「适配」标记的 `TT` 设备即为马桶。
3. 点击设备行连接；状态栏依次显示「连接」→「同步完成」，状态区出现全量数据。
4. 所有功能按钮点击即下发；温度、档位、开关会有蓝色选中态。
5. 长按设备行或「已连接：…」标题可改名；长按会保存到本机。
6. 断线后 APP 自动重试 3 次；也可点「重新同步」重发握手包。

## 目录

```
toilet/
├─ app/
│  ├─ AndroidManifest.xml
│  ├─ build.sh                     # 一键构建脚本
│  └─ src/com/selfop/tmc/
│     ├─ Protocol.java             # 分帧/CRC/DP 编解码
│     ├─ BleController.java        # 扫描/GATT/队列/重试/握手
│     └─ MainActivity.java         # 全部 UI 与交互
├─ PROTOCOL.md                     # 协议与 DP 表
├─ AI马桶智联-v1.0.apk              # 构建产物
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
- 小程序的多语言（中/英/韩/日）未复刻，APP 为中文界面。

## 免责声明

仅供个人对自己拥有的设备做互操作/学习用途。请勿用于未经授权的设备。
