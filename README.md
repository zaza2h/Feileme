<p align="center">
  <img src="docs/images/feileme.svg" width="96" alt="飞了么的火箭水滴图标">
</p>

<h1 align="center">飞了么 Feileme</h1>

<p align="center">
  一款离线使用的 Android 私人日历，可按日期查看记录、间隔与频率变化。
</p>

<p align="center">
  <strong>Android 12 及以上</strong> &ensp; 无需账号 &ensp; 无网络权限
</p>

<p align="center">
  <a href="https://github.com/zaza2h/Feileme/releases/latest"><strong>下载最新正式版</strong></a>
  &ensp; <a href="https://github.com/zaza2h/Feileme/releases">所有版本</a>
  &ensp; <a href="CHANGELOG.txt">更新日志</a>
  &ensp; <a href="#自行构建">自行构建</a>
</p>

## 界面预览

| 首页 | 时间轴 | 日历 | 统计 |
| :---: | :---: | :---: | :---: |
| ![首页用点阵水球显示距上次记录的时间](docs/images/home.png) | ![时间轴按周列出记录次数和指数贡献](docs/images/timeline.png) | ![月历标记每天的次数，两类记录可以分别编辑](docs/images/calendar.png) | ![统计页展示近 30 天指数变化和近 7 天次数趋势](docs/images/statistics.png) |

截图来自 1.0.0 正式版，所示记录均为虚构数据。

## 日常记录

首页的「记录现在」按当前时间新增一条记录。日历中可按日期和类型补记或修改。在「记录时间」列表中，轻点一条记录可修改时间。长按选中记录，核对标红的条目后点「删除」。可以逐条删除多条记录，最后点「保存」统一生效。

时间不详时，可只选时段或仅保留日期。首页以「约」标注估算的间隔和水位。

### 水位与指数

水位与指数仅统计首页「记录现在」对应的那一类记录，日历中的同类补记也会计入。

水位随距上次记录的时间逐渐上升，默认 72 小时充满。充满时长可在设置中调整。

指数为近 100 天内各条记录的分值之和。每条记录初始计 3 分，此后每 10 天递减 0.3 分，满 100 天后不再计入。轻触水球可展开时间轴，按周查看各条记录对当前指数的贡献。

水位、指数和等级仅供个人回顾，不设目标值。等级与经验可分别隐藏。

### 统计

统计页提供近 7 天、近 30 天和近 12 个月的次数趋势。年度热力图展示全年记录的疏密，分布图可按星期和时段查看。

## 安装与迁移

从 [GitHub Releases](https://github.com/zaza2h/Feileme/releases/latest) 的 **Assets** 下载 `.apk` 文件，在 Android 设备上打开并安装。官方 Beta 版支持覆盖升级，建议升级前备份。

备份、恢复与导入均位于 **设置 → 数据管理**。

| 用途 | 操作 |
| --- | --- |
| 换机 | 在原设备上选择「立即备份」，将 `.flm` 文件传至新设备后选择「恢复备份」。记录与偏好设置可分别恢复。 |
| Daymark / Alpha 迁移 | 新旧版本包名不同。在支持导出的旧版中选择「导出 CSV」，再在新版中选择「导入 CSV」。CSV 不含偏好设置。请核对记录后再卸载旧版。 |
| 正气迁移 | 选择「从正气导入」，载入第 2 版 `backup.txt`。同日同类记录仅补足次数差额，新增记录的时间标为未知。 |
| 自动备份 | 在「自动备份」中指定文件夹和保留份数。备份每日一次，执行时间由 Android 调度。 |

恢复时保留本机已有记录。确认前可预览新增和跳过的条数，以及将被替换的偏好设置。应用锁与自动备份计划不随备份迁移。单个备份或导入文件的上限为 5 万条记录。

## 隐私与数据

记录与偏好设置默认保存在本机，Android 系统备份已禁用。启用应用锁后，可通过系统生物识别或设备凭据解锁。项目主页与下载链接由外部应用打开。

> [!IMPORTANT]
> **备份和 CSV 文件未经加密，不受应用锁保护。** 请妥善保存在私人目录中。云盘目录中的文件可能由相应服务同步。

为避免重复提交，本机数据库会保留操作结果，其中可能包含修改或删除前的记录。清除应用数据或卸载应用会删除本机数据库。另存的备份与导出文件需单独删除。

## 自行构建

项目使用 Kotlin、Jetpack Compose、Material 3 和 SQLite，开发与测试过程中使用了 AI 辅助工具。

构建需要 JDK 21 和 Android SDK Platform 36.1。可在 Android Studio 中打开项目根目录并完成 Gradle 同步，或配置 SDK 路径后在根目录运行 Gradle Wrapper。

| 任务 | Windows PowerShell | macOS / Linux |
| --- | --- | --- |
| 构建演示版 | `.\gradlew.bat :app:assembleDemo` | `sh gradlew :app:assembleDemo` |
| 构建调试版 | `.\gradlew.bat :app:assembleDebug` | `sh gradlew :app:assembleDebug` |
| 运行单元测试 | `.\gradlew.bat :app:testDebugUnitTest` | `sh gradlew :app:testDebugUnitTest` |

演示版安装包位于 `app/build/outputs/apk/demo/app-demo.apk`。演示版使用独立包名 `com.hitgum.feileme.demo`，数据库为空时会生成模拟记录，可以和正式版共存。调试版与正式版包名相同、签名不同，无法直接覆盖安装。

## 反馈与许可

请通过 [Issues](https://github.com/zaza2h/Feileme/issues) 反馈问题，并注明应用版本、Android 版本和复现步骤。截图请使用模拟数据，避免上传个人记录、备份文件或设备标识。

原创代码采用 [GPL-3.0-only](LICENSE)。应用名称和应用 Logo 的使用范围见 [NOTICE.txt](NOTICE.txt)。对外发布修改版时，请按声明更换应用名称和图标。

## 致谢

「飞了么」的创作灵感源自「撸了么」。

在这一想法的基础上，项目围绕个人记录、数据回顾与隐私保护展开设计，并结合 Material Design 3 构建界面与交互。

感谢原作者带来的启发。
