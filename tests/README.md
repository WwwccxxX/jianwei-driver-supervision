# 见微离线回归用例

在项目根目录运行以下命令。测试环境为 JDK 21（编译目标17）、Python 3.12、NumPy 2.3.5 和 Node.js 24。各脚本会使用临时目录，保留源文件不变。无需真实云服务、摄像头或数据库账号。

| 范围 | 命令 | 组数 | 结果 |
| --- | --- | ---: | --- |
| S 行程计分 | python tests/score/run.py | 12 | score/results.tsv |
| R 违规处理与服务方法 | python tests/backend/run.py | 48 | backend/results.tsv |
| V 录像时间定位 | python tests/playback/run.py | 11 | playback/results.tsv |
| C 云端录像选择 | python tests/vod/run.py | 13 | vod/results.tsv |
| A、P、F、D、E、X 时序和规则 | python tests/inference/verify_rules.py . | 44 | inference/results.csv |
| 客户端 | node tests/client.mjs | 18 | client-results.txt |

共146组。另可执行 python tests/inference/verify_weights.py . 核对权重文件的参数名称和形状。此项不计入146组。规则测试按原始字节核对源码摘要，若使用版本控制工具，请保持文件换行符不变。客户端和计分程序在终端打印结果，随附文本保存本次验证记录。

计分测试使用只有两个属性的实体替身。业务服务和回放测试在内存中实现数据访问及外部服务。推理测试构造连续特征与可控时间戳。客户端使用虚拟时钟和模拟接口。请将实机联调与这些离线测试分开记录。具体实现和依赖见各子目录及 README-client.md。
