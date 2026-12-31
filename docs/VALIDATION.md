# 验证记录

验证日期：2026-12-31（Asia/Shanghai）

本仓库的验证范围仅包含 Android 工程与 Android 安装包。

## 构建工具链

- JDK：Microsoft Build of OpenJDK 17.0.21.1 LTS
- Gradle：8.9
- Android Gradle Plugin：8.7.3
- compileSdk / targetSdk：35
- minSdk：26
- Android SDK Build-Tools：35.0.0
- Robolectric：4.14.1（API 35，`GraphicsMode.LEGACY`）

执行命令（在 `android/` 目录）：

```bash
./gradlew assembleDebug assembleRelease testDebugUnitTest lintDebug
```

## 结果

| 检查项 | 结果 |
| --- | --- |
| `assembleDebug` | 通过 |
| `assembleRelease` | 通过（未签名包） |
| `testDebugUnitTest` | 15 个测试全部通过，0 failures / 0 errors / 0 skipped |
| `lintDebug` | 0 errors，2 warnings |
| `apksigner verify` | 通过（APK Signature Scheme v2） |
| APK 可安装包签名 | Android Debug 证书，仅供安装测试 |

剩余的 2 条 Lint 警告均为非阻塞项：

- `[ObsoleteSdkInt]` 建议把 `mipmap-anydpi-v26` 改名为 `mipmap-anydpi`。实测 AAPT2 在未带 `-v26` 资源目录中无法解析 `<adaptive-icon>`（资源链接报 `mipmap/ic_launcher not found`），因此保留 `-v26`。
- `[MonochromeLauncherIcon]` 未提供 Android 13 主题图标（monochrome）资源。为保持 API 26–32 兼容性未加入该元素，不影响图标显示。

## 几何单元测试（`CrosshairMathTest`，5 项）

1. `defaultsPlaceOverlayCentreAtDisplayCentre`
2. `landscapeUsesTheCurrentDisplayDimensions`
3. `offsetsMoveTheCentreByTheRequestedPixels`
4. `overlaySideIsEvenAndLargeEnoughForTheCrosshair`
5. `clampKeepsSettingsInsideSupportedRanges`

## Robolectric 组件测试（`MainActivityTest`，10 项）

1. `screenInflatesWithMovePadAndPermissionPrompt`：设置界面可加载，方向键、中央复位按钮、粗细/长度四枚 −/+ 按钮均存在；默认居中时中央按钮禁用；状态和主按钮文案正确。
2. `directionButtonsMoveAndCenterResets`：方向键移动会持久化偏移；水平/垂直方向互不影响；中央按钮把两个偏移归零并禁用自身。
3. `movementButtonsDisableAtTheirLimits`：偏移到达上下限时，对应的方向键被禁用，其余方向仍可用。
4. `shapeButtonsAdjustThicknessAndLength`：粗细、长度 −/+ 分别修改 `SharedPreferences` 中对应值，互不干扰。
5. `shapeButtonsDisableAtTheirLimits`：粗细到最小值、长度到最大值时，对应 −/+ 按钮被禁用，反方向仍可用。
6. `holdingDirectionRepeatsThenStopsOnRelease`：发送真实触摸序列，按住方向键后会连续移动多次；抬起后停止计时器，偏移不再变化。
7. `rotationKeepsOffsetsAndControlsRemainUsable`：在偏移为 −1/−1、粗细 1、长度 18 时触发 Activity 旋转重建；重建后四项数值全部保留，再通过粗细 +、长度 +、方向键和中央按钮操作都正常，没有崩溃。
8. `overlayButtonOpensSystemPermissionScreenWhenMissing`：没有悬浮窗权限时点击按钮，跳转到 `ACTION_MANAGE_OVERLAY_PERMISSION` 且带上当前包名。
9. `overlayButtonStartsServiceWhenPermissionIsGranted`：具备悬浮窗权限与通知权限时，点击按钮会启动 `CrosshairService`。
10. `foregroundServiceAddsOverlayAndStopsCleanly`：前台服务可进入前台、挂载悬浮窗并上报 `running=true`，销毁后移除窗口并回到 `running=false`。

## 旋转问题的回归说明

1.0.0 中四个 Material Slider 共用了同一个 ID。修复前用 Robolectric 复现旋转重建时，界面读数仍是 `-1 dp`，但 Slider 内部值已被恢复成另一行的 `1.0`（连同 `valueFrom=1`、`valueTo=8` 等范围一起恢复），后续调节会把偏移写成低于下限的值并触发崩溃。1.1.0 删除了滑杆控件和重复 ID，第 7 项测试验证偏移未被重置且控件可用。1.2.0 新增的粗细/长度按钮全部使用唯一 ID 且不依赖视图状态恢复，旋转后从 `SharedPreferences` 读取。

Robolectric 使用 legacy graphics，只验证 UI 加载、事件与组件生命周期，不验证实际像素渲染。当前执行环境的用户目录处于写沙箱之外，因此测试运行时预置了 Robolectric 的 Android 15 运行时 jar，并将测试 JVM 的 `user.home` 指向工作区；仓库工程本身不包含这些绝对路径，普通本机直接运行 Gradle 命令即可。

## APK 元数据（`aapt2 dump badging`）

- package：`com.crosshair.app`
- versionName：`1.2.0`，versionCode：`3`
- minSdkVersion：`26`，targetSdkVersion：`35`
- application-label：`十字准星`
- 权限：`SYSTEM_ALERT_WINDOW`、`FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_SPECIAL_USE`、`POST_NOTIFICATIONS`
- Service：`com.crosshair.app.CrosshairService`，`foregroundServiceType=specialUse`，并声明 `PROPERTY_SPECIAL_USE_FGS_SUBTYPE=floating_crosshair_overlay`

## 交付 APK

- 路径：`dist/Crosshair-1.2.0-android-debug.apk`
- 大小：5,882,359 bytes
- SHA-256：`2DAAC39AC923CF1F4782BA625586864431960C086326BD358F763CA59E37DC7E`
- 签名：Android Debug（`CN=Android Debug`，v2 签名校验通过）

未执行的项目：未连接真实 Android 设备或模拟器。Robolectric 已验证组件接线、旋转后设置保留和生命周期，但悬浮窗的真实渲染效果、系统权限页面文案差异和厂商 ROM 的后台策略仍需要在真机上做一次确认。

## 结论

- Android：可安装包已生成并通过构建、15 项自动化测试、Lint、签名与清单检查；尚缺一次真机运行确认。
