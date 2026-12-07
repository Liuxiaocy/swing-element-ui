# CI 接入 run-checks

本仓库自带 GitHub Actions 工作流 `.github/workflows/ci.yml`（开发规范 §14.2）：JDK 8 + Windows 跑全量门禁，
JDK 11 / 17 / 21 与 Linux 只跑编译 + JUnit + 离屏冒烟；macOS 用 Zulu 8 跑同一通道，放在单独的工作流
`.github/workflows/ci-macos.yml` 里只观察，不影响 CI 的结论和徽章。另有 Maven 任务验证 `pom.xml`。仓库的远端镜像在 GitHub 上时，推送和拉取请求都会触发。

下面的最小片段留给要把门禁挂到自己 CI 上的业务方，按需复制。

## 前提

- 全量门禁 `run-checks.bat` 是 **Windows batch**（JDK 1.8 目标），CI 必须用 Windows runner；
  跨平台的等价入口是 `python tools/run-checks.py --all`；
- `build.bat` 先行：动态收集 `src/**/*.java` 编译到 `out/`；
- `run-checks.bat` 随后执行全量自检（项数以 run-checks.bat 清单为准，含 DocSnippetCheck 文档-代码一致性），
  退出码 0 = 全部通过、1 = 存在失败；
- JDK 8：本仓库目标 JDK 1.8（`build.bat` 等脚本经 `tools/jdk8.bat` 定位 JDK 8，
  都找不到则回落 PATH 上的 javac/java——CI 上装好 Temurin 8 并保证其在 PATH 上）；
- 仓库里会打印中文的 Python 脚本（`tools/` 下的六个与 `docs/generate-offline.py`，需要 Python 3.7 或更高）自己把输出
  切成 UTF-8，不依赖 runner 的语言设置：输出被管道接走时 Python
  默认按系统区域选编码，英文 Windows 上是 cp1252，打印中文会直接崩溃（本仓库 CI 的 Windows 作业首跑
  就是这样失败的）。自己写脚本时同理，不要靠 `PYTHONUTF8` 这类环境变量兜底。

## GitHub Actions（windows-latest）

```yaml
name: checks
on: [push, pull_request]
jobs:
  run-checks:
    runs-on: windows-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '8'
      - name: Build + full self-checks
        shell: cmd
        run: |
          call build.bat || exit /b 1
          call run-checks.bat || exit /b 1
```

要点：`shell: cmd` 下用 `call` 串联两个批处理（批处理间不加 `call` 会提前终止）；
任一 bat 退出码非 0 直接失败。

## Jenkins（Windows agent，Pipeline）

```groovy
pipeline {
    agent { label 'windows' }
    tools { jdk 'jdk8' }
    stages {
        stage('checks') {
            steps {
                bat 'call build.bat'
                bat 'call run-checks.bat'
            }
        }
    }
}
```

要点：`bat` 步骤天然以 cmd 执行，非零退出码即阶段失败；`tools { jdk }` 保证
PATH 上是 JDK 8（bat 内的回落探测会取到它）。

## 手动探针（不进 CI）

`MemoryProbe` 与 `UiLargeBench`/`BenchRunner` 同为手动 runner，**不在门禁脚本
清单**：需要内存趋势数据时在真机上单独执行
`java -cp out org.swelement.framework.MemoryProbe`（输出运行产物
`benchmark-memory-probe.json`，不入库）。
