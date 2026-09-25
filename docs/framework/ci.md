# CI 接入 run-checks（最小样例）

阶段三收尾（B4）文档页：把 `run-checks.bat` 挂到 CI 的**最小 YAML 片段**。
文档页性质——**非仓库 CI 配置**（零基础设施承诺）：本仓库不附带任何 CI 工作流文件，
业务方按需复制下述片段到自己的仓库。

## 前提

- run-checks.bat 是 **Windows batch**（JDK 1.8 目标），CI 必须用 Windows runner；
- `build.bat` 先行：动态收集 `src/**/*.java` 编译到 `out/` 并跑组件 self-check 门禁；
- `run-checks.bat` 随后执行全量 140 项自检（含 DocSnippetCheck 文档-代码一致性），
  退出码 0 = 全部通过、1 = 存在失败；
- JDK 8：本仓库目标 JDK 1.8（`build.bat` 优先取 `C:\Program Files\Java\jdk1.8.0_311`，
  不存在则回落 PATH 上的 javac/java——CI 上装好 Temurin 8 并保证其在 PATH 或装到该路径）。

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
