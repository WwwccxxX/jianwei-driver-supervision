# 行程安全评分独立测试

Java 版本为 Temurin OpenJDK 21.0.12.1。为对齐项目编译目标，使用 javac --release 17。TripSafetyScoreCalculator.java 是项目原文件，校验值见 source.sha256。实体替身仅保留计分类读取的两个字段和相应 getter，不需数据库及 Lombok。

在此目录的 PowerShell 运行

```powershell
New-Item -ItemType Directory -Path classes -Force | Out-Null
$sources = Get-ChildItem -Path .\src -File -Recurse -Filter '*.java' | Select-Object -ExpandProperty FullName
javac --release 17 -encoding UTF-8 -d classes $sources
if ($LASTEXITCODE -eq 0) { java -cp classes ScoreCheck }
```

results.tsv 含 12 行结果。输入的每个二元组依次为违规类别号、危险等级。S07 检查未配置类别的基础扣分，S12 用越界等级检查默认乘数。每项对照预先给出的目标值，核对 calculateScore 的分数和 buildBreakdown 的事件数、总扣分、分数。本次单元测试覆盖计分函数，不涉及网络、短信与数据库。
