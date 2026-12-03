# HyperWallpaper4 · 四壁纸

给 **小米 MIX Fold 3（babylon）** 的内屏 / 外屏、锁屏 / 桌面分别设置四张独立静态壁纸。

|          | 锁屏     | 桌面     |
| -------- | -------- | -------- |
| **内屏** | 内屏锁屏 | 内屏桌面 |
| **外屏** | 外屏锁屏 | 外屏桌面 |

项目由两部分组成：

- **`module/`**：Vector / Xposed 模块，Hook `com.miui.miwallpaper` 的壁纸渲染器，按屏幕和场景返回不同图片。
- **`companion/`**：配套 App「四壁纸」，负责选图、裁剪、生成目标尺寸 JPEG、写入系统并重启壁纸服务。

> 已在 HyperOS `OS3.0.304.0.WMVCNXM` / Android 16 + KernelSU + Vector 2.2（libxposed API 102）上验证，四个槽位均正常。
> 配套 App 已在外屏完成端到端测试：相册导入、裁剪、应用、恢复原生、快捷设置磁贴。

## 界面预览

<p align="center">
  <img src="docs/screenshots/home.jpg" width="300" alt="四壁纸首页">
  &nbsp;&nbsp;
  <img src="docs/screenshots/crop.jpg" width="300" alt="裁剪页面">
</p>

---

## 特性

- **四槽位完全独立**：内屏锁屏、内屏桌面、外屏锁屏、外屏桌面互不影响。
- **保留原生壁纸体验**：直接替换 MiWallpaper 的静态壁纸位图，不占用动态壁纸，不额外常驻绘制服务。
- **相册导入**：使用系统 Photo Picker 选图，无需存储权限。
- **像素级裁剪**：
  - 双指缩放（1×–4×）、单指拖动；
  - `填满`：等比放大裁切铺满屏幕；
  - `适应`：完整显示图片，可选黑底 / 白底补边；
  - 旋转 90°、一键重置。
- **自动适配分辨率**：内屏 1916 × 2160，外屏 1080 × 2520。
- **一键应用四张**：App 内直接写入系统目录并重启壁纸服务。
- **恢复原生壁纸**：删除四张自定义文件，模块自动回退 MIUI 原图。
- **快捷设置磁贴**：添加「四壁纸」磁贴后，可一键重新应用当前四张图。
- **环境自检**：首页显示 Root、模块、Vector 的就绪状态。
- **完全离线**：不申请网络权限，不上传任何图片。

---

## 工作原理

整体流程：

```text
四壁纸 App：选图 → 裁剪 / 旋转 / 缩放 → 生成目标尺寸 JPEG
        │
        │ root 写入
        ▼
系统目录 /data/system/theme_magic/users/0/wallpaper/image/
  wallpaper4_inner_home.jpg
  wallpaper4_inner_lock.jpg
  wallpaper4_outer_home.jpg
  wallpaper4_outer_lock.jpg
        │
        │ 读取
        ▼
MIUI 壁纸服务 getBitmap() ───── Hook ───── Vector + Xposed 模块
        │
        ▼
四个槽位：内屏锁屏 / 内屏桌面 / 外屏锁屏 / 外屏桌面
```

具体步骤：

1. App 将选中的图片裁剪、旋转并渲染成内屏 `1916×2160` 或外屏 `1080×2520` 的 JPEG。
2. App 通过 root 把四张图写入系统目录，并设置 `system:system 644`。
3. App 执行 `am force-stop com.miui.miwallpaper`，让壁纸服务重新加载。
4. 模块 Hook `getBitmap()`，根据当前渲染 Surface 的宽度和调用场景返回对应文件；文件缺失时调用原方法回退。

模块 Hook 的两个方法：

```text
com.miui.miwallpaper.container.openGL.DesktopAnimImageWallpaperRenderer.getBitmap()
com.miui.miwallpaper.container.openGL.KeyguardAnimImageWallpaperRenderer.getBitmap()
```

- 读取当前渲染器的 `mContext` / `mSurfaceSize`；
- Surface 宽度 `< 1500` 判定为外屏，否则为内屏；
- 解码对应的 `wallpaper4_*.jpg` 并直接返回；
- 文件不存在或解码失败时，调用原方法，回退 MIUI 原生壁纸。

配套 App 通过 root 把渲染好的 JPEG 复制到系统目录，设置 `system:system 644`，然后
`am force-stop com.miui.miwallpaper`，让模块在下次取图时生效。

> 包名仍保留 `com.wallpaper4.module` / `com.wallpaper4.app`，以便覆盖安装和兼容已有配置；项目名称已改为 HyperWallpaper4。

---

## 目录结构

```text
HyperWallpaper4/
├── module/                       # Xposed 模块（Java）
│   ├── src/com/wallpaper4/module/
│   │   └── Wallpaper4Module.java
│   ├── resources/META-INF/xposed/
│   │   ├── module.prop
│   │   ├── java_init.list
│   │   └── scope.list
│   └── AndroidManifest.xml
├── companion/                    # 配套 App（Kotlin + Jetpack Compose）
│   ├── app/src/main/java/com/wallpaper4/app/
│   │   ├── MainActivity.kt
│   │   ├── data/                 # 图片处理、状态、root 写入
│   │   ├── ui/                   # 首页与裁剪页
│   │   └── tile/                 # 快捷设置磁贴
│   ├── app/src/main/assets/defaults/   # 首次启动示例图
│   ├── gradlew
│   └── settings.gradle.kts
├── docs/screenshots/             # README 界面截图
├── images/                       # 开发用示例图
├── build.sh                      # 构建 Xposed 模块
├── apply_images.sh               # 命令行推送四张图的备用脚本
├── apply_images_device.sh        # 在手机上以 root 执行的推送脚本
└── README.md
```

---

## 环境要求

| 项目 | 要求 |
| ---- | ---- |
| 手机 | 小米 MIX Fold 3（babylon） |
| 系统 | HyperOS `OS3.0.304.0.WMVCNXM` / Android 16（其它 HyperOS 版本请自行测试） |
| Root | KernelSU 或 Magisk |
| 框架 | Vector 2.2+，libxposed API 102 |
| 构建模块 | JDK 17+、Android SDK Platform 36、Build Tools 36.0.0、libxposed API 102 |
| 构建 App | JDK 17+、Android SDK、Gradle Wrapper（Gradle 9.6.1） |

> 模块依赖 HyperOS 的私有类名和 `theme_magic` 壁纸目录。系统大版本升级后如果类名或路径变化，模块可能需要同步适配。

---

## 安装

1. 从 [Releases](https://github.com/0xav10086/HyperWallpaper4/releases/latest) 下载：
   - `wallpaper4-poc.apk`（Xposed 模块）
   - `wallpaper4-companion.apk`（配套 App）
2. 安装两个 APK：

   ```bash
   adb install -r wallpaper4-poc.apk
   adb install -r wallpaper4-companion.apk
   ```

3. 打开 **Vector** → 模块 → 启用 **HyperWallpaper4**；
4. 作用域勾选 `com.miui.miwallpaper`（模块已内置静态作用域）；
5. 重启壁纸服务或重启手机：

   ```bash
   adb shell am force-stop com.miui.miwallpaper
   ```

6. 打开「四壁纸」，按提示授予 root 权限。

---

## 使用

1. 首页顶部确认 **Root / 模块 / Vector** 三项均为 `✓`。
2. 点击任意卡片进入裁剪页：
   - `换图`：从系统相册选择新图片；
   - 双指缩放、单指拖动；
   - `填满` / `适应` 切换显示方式；
   - `适应` 模式下可切换 `黑底` / `白底`；
   - `旋转 90°`、`重置`；
   - `确定` 保存并生成目标尺寸 JPEG。
3. 返回首页，点击 **「应用四张壁纸」**。
4. 如果壁纸没有立即刷新，锁屏再解锁一次。
5. 需要撤销时，点击 **「恢复原生壁纸」**。
6. 快捷设置：编辑快捷设置面板，添加「四壁纸」磁贴；点击即可重新应用当前四张图。

### 裁剪按钮说明

| 按钮 | 作用 |
| ---- | ---- |
| 填满 | 等比放大图片，裁切边缘以铺满整个屏幕 |
| 适应 | 完整显示图片，不足部分用黑底或白底补齐 |
| 黑底 / 白底 | 仅在「适应」模式下出现，切换补边颜色 |
| 旋转 90° | 顺时针旋转；旋转后会重置缩放和偏移 |
| 重置 | 恢复默认「填满」状态，缩放 1×、偏移 0 |

> 源图和渲染结果保存在 App 私有目录 `files/sources/` 与 `files/rendered/`；卸载 App 会一并清除，请保留原图。

---

## 从源码构建

### 1. 构建 Xposed 模块

`build.sh` 支持通过环境变量指定工具链，默认从 `$HOME/tools` 查找：

```bash
cd HyperWallpaper4
TOOLS=/path/to/tools ./build.sh
```

预期的工具目录结构：

```text
tools/
├── jdk-21.0.13.1+2/
├── platform36/android-36/android.jar
├── android-16/                  # d8、aapt2、zipalign、apksigner
└── libxposed-api-102/classes.jar
```

也可以分别覆盖：

```bash
JAVA_HOME=/path/to/jdk \
ANDROID_JAR=/path/to/android.jar \
BUILD_TOOLS=/path/to/build-tools \
LIBXPOSED=/path/to/libxposed/classes.jar \
./build.sh
```

输出：`module/wallpaper4-poc.apk`

### 2. 构建配套 App

```bash
cd companion
echo "sdk.dir=/path/to/Android/Sdk" > local.properties
JAVA_HOME=/path/to/jdk-21 ./gradlew assembleDebug
```

输出：`companion/app/build/outputs/apk/debug/app-debug.apk`

- 工程使用 AGP 9.3.0、Kotlin Compose 插件 2.4.10、Gradle 9.6.1；
- 默认配置了阿里云 Maven 镜像，海外网络可在 `companion/settings.gradle.kts` 中调整仓库顺序；
- 依赖缓存完整时可以离线构建：`./gradlew --offline assembleDebug`。

---

## 常见问题

**Q：应用后壁纸没有变化？**

先锁屏再解锁；或者执行：

```bash
adb shell am force-stop com.miui.miwallpaper
```

**Q：内屏桌面显示了锁屏图？**

确认是在正常 PIN / 指纹解锁后观察，而不是在锁屏界面直接上滑进入桌面；同时确认模块作用域包含 `com.miui.miwallpaper`。

**Q：动态壁纸 / 视频壁纸为什么无效？**

模块只 Hook 静态图片渲染器。使用动态或视频壁纸时，`getBitmap()` 不会被调用，系统会回退原生效果。

**Q：升级模块后需要卸载重装吗？**

如果使用同一个签名（同一份 `debug.keystore`）构建，可以直接覆盖安装；自行构建并使用新签名时，需要先卸载旧模块。

**Q：支持其它折叠屏或 HyperOS 版本吗？**

未验证。不同机型的壁纸类名、Surface 尺寸阈值和系统目录可能不同，需要自行适配 `Wallpaper4Module.java` 中的 Hook 点和判定逻辑。

**Q：卸载 App 会删除我的图片吗？**

会删除 App 私有目录中的源图和渲染结果；系统目录中的四张 `wallpaper4_*.jpg` 需要点击「恢复原生壁纸」或手动删除。

---

## 已知限制

- 仅支持 **静态图片壁纸**，不支持动态壁纸、视频壁纸。
- 仅适配 **小米 MIX Fold 3 + HyperOS**，其他机型/系统未验证。
- 依赖 **Root + Vector/Xposed**，无法以普通 App 方式使用。
- 每个槽位只保存 **一张图片**，暂无多图轮换、预设组合、自动切换和锁屏手势。
- 目标分辨率固定为内屏 1916 × 2160、外屏 1080 × 2520。
- 首次启动内置的示例图片仅用于演示，版权归原作者所有；如需公开分发请替换为自己的图片。

---

## 致谢

- 感谢 **西宫夏纪** 创作的「琉璃壁纸」。本项目配套 App 的界面布局、裁剪交互和产品思路参考了琉璃壁纸（vivo X Fold3 Pro 专用）。原作者目前没有公开 GitHub 仓库，介绍视频：[BV1m412zgEGW](https://www.bilibili.com/video/BV1m412zgEGW/)。
- 感谢 Vector / libxposed、KernelSU 以及 Jetpack Compose 等开源项目。

---

## 免责声明

- 本项目仅供个人学习、研究与自用，使用风险自负。
- 修改系统壁纸目录需要 root，操作不当可能导致壁纸服务异常；请提前备份。
- 本项目与小米、HyperOS、Vector 官方无关联。
- 示例图片来自网络，仅用于功能演示，版权归原作者所有；如有侵权请联系删除。

---

## 更新日志

### 2026-12-03

- 新增配套 App「四壁纸」v0.2.0：四槽位预览、相册导入、裁剪/旋转、一键应用、恢复原生、快捷设置磁贴。
- 内屏桌面验证通过，四个槽位全部可用。
- 项目更名为 **HyperWallpaper4**。
