# 猜词大挑战（Guess Word Game）

适用于大屏 / 投影仪的猜词游戏，使用 **Kotlin/Native + Compose Multiplatform** 构建，通过 Git 子模块引入 [`cmp-pc-native`](https://github.com/RJMultiDev/cmp-pc-native)，目标平台为 **Linux (`linuxX64`)** 与 **Windows (`mingwX64`)**。

## 功能概览

- **顶部记分与总计时**：左上角 A 组记分区、右上角 B 组记分区（`+1` / `-1`），正中 **10 分钟总倒计时**（支持开始/暂停/重置，最后 60 秒高亮，归零弹出结算画面）。
- **双卡片抽题**：左侧 **① 表演要求**，右侧 **② 猜词内容**。点击「开始抽题」后高速滚动切换，点击「停！」定格随机抽取一组。
- **10 秒记忆与自动隐藏**：定格后显示 10 秒倒计时进度条，结束后 **② 猜词内容自动隐藏**，**① 表演要求保持显示**。支持「立即隐藏」与「揭晓/隐藏答案」。
- **防剧透 CSV 导入**：不再在大屏界面上展示词库内容，点击右下角「导入 CSV」即可通过系统文件选择器或路径加载 UTF-8 CSV 文件（仅显示导入条数，不剧透词条），也支持启动时直接传参加载。② 猜词库默认不重复抽取，抽完自动重置。
- **快捷键**：`Space` 开始/停/立即隐藏 · `S` 跳过 · `H` 揭晓/隐藏答案 · `A` / `B` 给 A/B 组加分 · `T` 开始/暂停总计时。

## CSV 词库格式

一行一组，逗号分隔（支持 UTF-8 / UTF-8 BOM、可选表头、英文双引号转义；两列不等长时对应列留空即可）。参考项目根目录的 [`words.csv`](words.csv)：

```csv
表演要求,猜词内容
只能说英语,老乐子韩奕
捏着鼻子说话,郭老师数学组最帅
,风情万种
```

## 子模块说明

本项目将 `cmp-pc-native` 作为 Git 子模块挂载在 `cmp-pc-native/` 目录，并通过 Gradle Composite Build（`includeBuild("cmp-pc-native")`）引入。

```bash
git submodule sync --recursive
git submodule update --init --recursive
```

## Linux x64 构建与运行

确保系统已安装 `libsdl2-dev`、`libfontconfig1-dev`、`libgl-dev`、`clang`、`cmake` 以及中文字体（如 Noto Sans CJK）：

```bash
# 首次需要准备 Linux 原生运行库（或直接将预构建 libCmpLinux.so 放入 cmp-pc-native/build/linux/）
./cmp-pc-native/tools/prepare-linux.sh

# 运行单元测试
./gradlew :app:linuxX64Test

# 编译可执行文件
./gradlew :app:linkDebugExecutableLinuxX64

# 冒烟测试（无显示器环境可加 xvfb-run -a）
LD_LIBRARY_PATH="$PWD/cmp-pc-native/build/linux" app/build/bin/linuxX64/debugExecutable/GuessWordGame.kexe --smoke

# 正常运行（可选：直接传入 CSV 词库路径启动，不传则使用内置默认词库）
LD_LIBRARY_PATH="$PWD/cmp-pc-native/build/linux" app/build/bin/linuxX64/debugExecutable/GuessWordGame.kexe words.csv
```

## Windows x64 构建与运行

需要 Windows x64、JDK 21、PowerShell 7、CMake 3.21+ 以及包含 Windows SDK、MSVC x64 工具和 ClangCL 的 Visual Studio Build Tools：

```powershell
# 下载校验 Skia 预构建包并编译 CmpWinSkiko.dll
./cmp-pc-native/tools/prepare-runtime.ps1

# 编译 Release 可执行文件
./gradlew.bat :app:linkReleaseExecutableMingwX64

# 复制运行依赖到 EXE 同级目录并启动
$runtime = 'build/cmp-pc-native/Release'
$bin = 'app/build/bin/mingwX64/releaseExecutable'
Copy-Item "$runtime/CmpWinSkiko.dll", "$runtime/icudtl.dat" $bin
& "$bin/GuessWordGame.exe"
```

分发到其他 Windows 电脑时，请将 `GuessWordGame.exe`、`CmpWinSkiko.dll` 和 `icudtl.dat` 放在同一目录。
