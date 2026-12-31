# 十字准星 · Crosshair（Android）

一个黑色、默认位于屏幕正中央的原生 Android 十字准星应用，通过系统悬浮窗显示在其他应用上方，设置界面提供上下左右方向键和准星外形调节。本仓库只包含 Android 工程与可安装包。

<p align="center">
  <img src="docs/icon.png" width="140" alt="十字准星应用图标">
</p>

## 功能

- 默认位置为物理屏幕正中央；十字准星为纯黑 `#000000`、不透明，不随主题变色。
- 设置界面**不显示任何微调数值，也没有滑杆**：位置用上、下、左、右方向键移动，外形用两组 −/+ 按钮调整。
- 方向键每次移动 1 dp；线条粗细每次 ±1（范围 1 ～ 8，默认 2）；准星长度每次 ±1（范围 12 ～ 72，默认 28）。
- 长按方向键或 −/+ 按钮会连续调整，到达边界后自动停止。
- 点击中央图标，准星回到屏幕正中央（只重置位置，不改变线条粗细和准星长度）。
- **旋转屏幕后保留已调好的偏移和外形**，不会清零，也不会自动回到正中。
- 到达范围边界时，对应按钮会淡出并禁用；中央按钮在已居中时禁用。
- 设置界面带实时预览，浅色网格背景方便判断黑色准星的位置和外形。
- 切换应用后准星继续显示；通知栏提供“停止”按钮。
- 不申请网络权限，不读取屏幕内容，不收集任何数据。

可调范围（内部限制，界面不显示数值）：水平/垂直偏移 −50 ～ +50 dp；线条粗细 1 ～ 8；准星长度（臂长）12 ～ 72；步进均为 1。

## 权限与隐私

应用申请以下权限：

- `SYSTEM_ALERT_WINDOW`：在其他应用上方绘制准星。由用户在系统“显示在其他应用上层”页面手动授权。
- `FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_SPECIAL_USE`：以前台服务维持悬浮窗显示（`specialUse` 类型）。
- `POST_NOTIFICATIONS`：用于 Android 13+ 的常驻运行通知。拒绝通知权限不会阻止准星启动，但通知栏可能不显示该通知。

应用没有 `INTERNET` 权限；悬浮窗只绘制准星，不读取、不截取屏幕内容。所有参数只保存在本机 `SharedPreferences` 中。

系统在锁屏、部分安全输入界面、系统权限弹窗和通知栏中会隐藏悬浮窗；这是 Android 的保护机制。部分厂商系统还会限制后台服务，如遇到自动关闭，可在系统设置中允许本应用自启动、关闭电池优化。

## 交付物

- Android 可安装包（**Android Debug 签名**）：[dist/Crosshair-1.2.0-android-debug.apk](dist/Crosshair-1.2.0-android-debug.apk)
- Android 工程：[android/](android/)
- 验证记录：[docs/VALIDATION.md](docs/VALIDATION.md)

Debug 签名仅用于直接安装和测试。上架应用商店或对外分发前，请用自己的发布密钥重新签名，并替换 `applicationId`。

## 安装

1. 将 `dist/Crosshair-1.2.0-android-debug.apk` 传到 Android 手机（Android 8.0 / API 26 及以上）。
2. 允许浏览器或文件管理器“安装未知应用”，然后安装 APK。已安装 1.0.0、1.1.0 测试版的手机可以直接覆盖安装。
3. 打开“十字准星”，点击“授权并开启”。
4. 在系统页面打开“允许显示在其他应用上层”，返回应用。若弹出通知权限请求，建议允许，以便从常驻通知中随时停止准星；拒绝也不影响悬浮准星本身。
5. 此时准星出现在屏幕正中央。切到任意应用，准星仍保持显示；可随时回到本应用移动位置、调整粗细和长度。

悬浮窗不可点击、不拦截触摸。设置界面中调整位置或外形时，屏幕上的准星和预览会同步变化。

## 从源码构建

环境要求：

- JDK 17
- Android SDK Platform 35
- Android SDK Build-Tools 35.0.0
- 可访问 Google Maven / Maven Central
- 首次运行 Robolectric 组件测试时需要联网下载约 200 MB 的 Android 15 测试运行时（之后会缓存在本机）

```bash
cd android
# macOS / Linux
chmod +x gradlew
./gradlew assembleDebug

# Windows
gradlew.bat assembleDebug
```

产物：`android/app/build/outputs/apk/debug/app-debug.apk`。

运行单元测试、Robolectric 组件测试和 Lint：

```bash
./gradlew testDebugUnitTest lintDebug
```

构建未签名的 Release 包：

```bash
./gradlew assembleRelease
# android/app/build/outputs/apk/release/app-release-unsigned.apk
```

Gradle Wrapper 固定使用 Gradle 8.9（带 SHA-256 校验），Android Gradle Plugin 为 8.7.3。`applicationId` 为 `com.crosshair.app`，`compileSdk` / `targetSdk` 为 35，`minSdk` 为 26。

## 发布签名

请先生成并妥善保管自己的密钥：

```bash
keytool -genkeypair -keystore crosshair-release.jks -alias crosshair \
  -keyalg RSA -keysize 2048 -validity 10000

apksigner sign --ks crosshair-release.jks \
  --out Crosshair-release.apk \
  android/app/build/outputs/apk/release/app-release-unsigned.apk
```

如果使用 Android Gradle Plugin 的 `signingConfigs`，只需签发 Release 变体。Play 上架时还需要在 Play Console 申报 `specialUse` 前台服务用途，并填写隐私政策。

## 工程结构

```text
crosshair-app/
├── android/
│   ├── app/src/main/
│   │   ├── AndroidManifest.xml
│   │   ├── java/com/crosshair/app/
│   │   │   ├── MainActivity.java          # 设置界面、方向键/外形控件、权限流程
│   │   │   ├── CrosshairService.java      # 前台服务 + 悬浮窗生命周期
│   │   │   ├── CrosshairOverlayView.java  # 透明悬浮窗中的黑色准星
│   │   │   ├── PreviewView.java           # 设置界面实时预览
│   │   │   ├── CrosshairPrefs.java        # SharedPreferences 持久化
│   │   │   └── CrosshairMath.java         # 居中/尺寸几何计算（可单测）
│   │   └── res/                           # 布局、图标、文案、主题
│   └── app/src/test/java/com/crosshair/app/
│       ├── CrosshairMathTest.java         # 几何单元测试
│       └── MainActivityTest.java          # Robolectric 界面/服务组件测试
├── dist/
│   └── Crosshair-1.2.0-android-debug.apk
├── docs/
│   ├── icon.png
│   └── VALIDATION.md
├── .gitignore
└── README.md
```

## 实现要点

- 使用 `TYPE_APPLICATION_OVERLAY` 类型的透明、不可触摸窗口承载准星，`WindowManager` 直接按物理屏幕尺寸和偏移计算窗口坐标。
- 窗口坐标使用绝对 `TOP | LEFT`，不受 RTL 布局方向影响；Android 11+ 关闭系统对该窗口的 insets 自动适配，避免状态栏/导航栏把准星推离预期位置。
- 偏移基准始终是新方向物理屏幕的中心，再叠加用户保存的偏移。旋转时不会改动 `SharedPreferences`，因此已调好的偏移、粗细和长度都会保留。
- 默认偏移为 0 时，窗口中心与物理屏幕中心重合；误差来源只剩物理像素取整（例如奇数分辨率屏幕最多 0.5 px）。
- `CrosshairService` 以前台服务运行（`specialUse` 类型），监听 `SharedPreferences`、屏幕旋转和显示参数变化，实时更新窗口位置与尺寸。
- 方向键和 −/+ 按钮共用一套自定义触摸处理：按下立即调整一步，持续按住后每 55 ms 调整一次；抬起、取消、窗口失焦或 Activity 暂停都会停止重复。`performClick()` 路径保留给无障碍服务。
- 线条粗细与准星长度分别写入 `SharedPreferences`，`PreviewView` 和悬浮窗服务都读取同一组值；旋转重建只从持久化数据恢复，不依赖控件自身状态。
- 中央复位只重置水平偏移和垂直偏移，不会改动线条粗细和准星长度。
- 权限流程：先引导授予悬浮窗权限，返回后请求可选的通知权限，再启动前台服务；拒绝通知权限也会继续启动准星。

## 更新记录

### 1.2.0

- 增加**线条粗细**和**准星长度**调整：每组提供 −/+ 按钮，不显示数值，不使用滑杆。
- 长按 −/+ 按钮可连续调整；旋转屏幕后偏移、粗细、长度全部保留。
- Android `versionCode 3` / `versionName 1.2.0`。

### 1.1.0

- **修复旋转屏幕后偏移归零、随后调节时崩溃的问题。** 1.0.0 的四个 Material Slider 共用了同一个 `android:id="@+id/slider"`；Activity 因旋转重建时，Android 按 ID 合并并恢复视图状态，导致四个滑杆互相覆盖了取值范围和值。之后点击调节会写入低于已恢复下限的值而崩溃，期间读数也会出现归零。1.1.0 移除了滑杆，改用不保存状态的方向键，旋转后只从 `SharedPreferences` 读取原始偏移。
- 设置界面改为方向键 + 中央复位，不再显示微调数值和滑杆。
- 设置页文案改为旋转后保留已调好的偏移，而不是自动居中。

## 已知限制

- 未在真实 Android 设备上运行；悬浮窗与前台服务行为基于代码审查、自动化组件测试和构建验证，不同厂商 ROM 的后台策略可能有差异。
- 界面按需求不显示任何微调数值，只能通过预览和实际准星判断当前状态；所有范围和步进均已固定（偏移 ±50 dp、粗细 1 ～ 8、长度 12 ～ 72，步进 1），如需要调整范围，请同步修改 `CrosshairPrefs`、`MainActivity` 与相关测试。
- 准星为纯黑色，不提供颜色切换。
- 中央复位只把位置归零，不会把粗细和长度恢复默认。

## 版本

1.2.0 · 2026-12-31
