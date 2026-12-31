# 03 详细设计文档（詳細設計書 / DDD）

> **【文件定位】**
> - **所属阶段**：日本 IT SIer 瀑布开发（ウォーターフォール開発）V 字模型第 3 阶段——**詳細設計（Detailed Design）**，在日本企业开发现场也常称为 **内部設計（ないぶせっけい）**。
> - **缩写说明与防混淆提示**：本篇文件名中的 **DDD** 指 **Detailed Design Document（詳細設計書）**，在日本开发现场常简称为 **DD**，绝不是软件架构领域的“领域驱动设计（Domain-Driven Design）”。
> - **上游衔接与下游验证**：本篇严格承接 **[02_bdd.md](./02_bdd.md)** 已经客户与外部对向方签字冻结的《基本設計書 v1.0（外部仕様ベースライン）》，向下游 **[04_put.md](./04_put.md)**（実装・単体テスト）的程序员输出无需猜测即可 1:1 编码的内部技术规格，并在 V 字模型右侧（底部対向）由 **[04_put.md](./04_put.md)** 的 **UT（単体テスト：C0/C1 分岐・同値境界値検証）** 逐项核验。
> - **本篇教材覆盖范围**：继续围绕 **「NexaSales ERP（Java 受発注・在庫・販売管理 ERP システム）」** 案例，在第四章将詳細設計阶段的 **23 项标准交付物拆解为 16 个结构统一的独立范本节**（每节均包含：① 目的与缺省风险、② 文档目录或 Sheet 构成表、③ 标准列结构表与 ERP 实战填写范本及 PlantUML 图、④ 避坑提醒，其中受注登録シーケンス図按 React / Thymeleaf / Flutter Web 三种前端各画一张完整对照）；在第五章按 Spring Boot 4 + MyBatis モジュラーモノリス后端、三种平行前端技术假设（每块均分社内管理画面与顧客向け画面）、Python、GCP 基盤、CI/CD・運用、共通 PM 管理逐一给出具体内部设计方法与技术规格表，并通过锚点跳转链接与前后章节双向贯通。

---

## 〇、本章导读与 V 字模型定位

### 0.1 本阶段在 V 字模型中的位置

当 **[02_bdd.md](./02_bdd.md)** 把所有“从系统外部看得见的画面布局、账票版面、接口报文与逻辑数据表”全部锁定（外部仕様凍結）之后，项目进入左翼最底层的技术深化阶段——**詳細設計（DDD / 内部設計）**，回答 **「外部仕様を満たすために、プログラム内部のパッケージ・クラス・メソッド・条件分岐・物理 SQL・設定パラメータをどう構造化するか（系统内部怎么拆类、怎么控制状态与分支、怎么写 SQL 和配置参数）」**。

| 维度 | 具体内容 |
| :--- | :--- |
| **上游输入（インプット）** | 经签字冻结的 **基本設計書 v1.0 一式**（见 [02_bdd.md 第三章](./02_bdd.md#三成果物一覧基本設計阶段标准交付物总表)：総則・命名規約、方式設計書、システム/ソフトウェア構成図、画面項目/イベント定義書、帳票レイアウト/項目定義書、バッチ一覧/ジョブネット図、外部 IF 定義書、内部 REST API 一覧、論理 ER 図・論理テーブル定義書・CRUD 図・コード定義書、共通仕様書 1/2、インフラ/運用/移行基本設計書）。 |
| **本阶段核心任务** | 1. **アプリ内部構造設計**：确定各 Maven 子模块内部包结构、クラス図、3 种前端与后端联动的シーケンス図、状態遷移図/表、IPO 処理仕様書与ディシジョンテーブル（決定表）；<br>2. **物理データ＆SQL 設計**：将逻辑表转化为 PostgreSQL 17 物理表定义、複合インデックス、Flyway DDL 脚本与 MyBatis Mapper 具体 SQL（含悲観/楽観ロック実装仕様）；<br>3. **バッチ・外部 IF・共通部品・基盤パラメータ確定**：定死 Spring Batch リスタート机制、文字コード/ゼロ埋め字节级变换、共通部品签名、構造化ログ＆例外階層、GCP 全量 **パラメータシート** 与可直接照着敲命令的 **運用手順書（初稿）**，并制定 **単体テスト計画書・UT 観点表**。 |
| **下游输出（アウトプット）** | **詳細設計書一式（`DD-DOC-01`〜`DD-DOC-21`）**、**単体テスト計画書・UT 観点表（`DD-DOC-22`）**、**要件トレーサビリティマトリクス更新版（`DD-DOC-23`）**（完整清单与跳转索引见本文 [第三章 成果物一覧](#三成果物一覧詳細設計阶段标准交付物总表)）。 |
| **V 字右侧验证阶段** | 程序员与开发组长在 **[04_put.md](./04_put.md)** 的 **コードレビュー（源码评审）** 与 **UT（単体テスト）** 中，以本阶段的クラス仕様、ディシジョンテーブル、状態遷移表和 SQL 定義書为唯一真值基准，验证每一个公开方法、分支条件（C0/C1）与边界值是否准确实现。 |

```plantuml
@startuml
title V 字モデルにおける 03. 詳細設計（DDD）の位置づけと対向検証（PUT / UT）
skinparam shadowing false
skinparam roundcorner 8
skinparam defaultFontSize 12

rectangle "01. 要件定義（RDD）\nBR-* / FR-* / NFR-*" as RDD #F2F4F4
rectangle "02. 基本設計（BDD / 外部設計）\nSCR-* / RPT-* / BAT-* / IF-* / API-* / TBL-*（凍結済）" as BDD #F2F4F4
rectangle "**【現在地】03. 詳細設計（DDD / 内部設計）**\nクラス・シーケンス・状態遷移・IPO・決定表・物理DB/DDL・MyBatis SQL・パラメータシート\n発番：CLS-* / SQL-* / BAT-STEP-* / PRM-*" as DDD #AED6F1
rectangle "**04. 実装・単体テスト（PUT / PG・UT）**\n・コーディング・静的解析・コードレビュー\n・**UT（単体テスト）**：同値分割・境界値・C0/C1 分岐網羅検証（発番：UT-*）" as PUT #FAD7A0
rectangle "05. システム統合テスト（SIT：ITa → ITb → E2E/ST）" as SIT #F2F4F4
rectangle "06. 受入テスト・本番移行（UAT）" as UAT #F2F4F4

RDD -down-> BDD
BDD -down-> DDD : 基本設計書 v1.0 引継ぎ
DDD -down-> PUT : 内部仕様確定・製造着手
PUT -up-> SIT
SIT -up-> UAT

DDD .right.> PUT : **単体テスト計画書・決定表・SQL定義に基づき UT で厳密検証**
@enduml
```

---

### 0.2 詳細設計（内部設計）到底写到多细才算合格？拒绝「日本語コーディング」反模式

在日本 SIer 行业中，关于詳細設計最著名的教训有两个极端：
- **极端 A（写得太粗，形同虚设）**：只把基本設計的画面表复制粘贴一遍，不写复杂的与信×在庫组合分支条件、不写多表更新的锁获取顺序、不写 SQL 索引利用方针。结果交给 15 名協力会社（BP）程序员后，每个人按自己的理解写 `if-else` 和 SQL，单测全绿，一上高并发联调就死锁、端数算错。
- **极端 B（写得过碎，沦为「Excel 日本語プログラミング」反模式）**：在 Excel 里把每一行 Java 代码的 `for` 循环、`if (orderStatus.equals("10"))`、甚至 `getter/setter` 赋值用日文逐行翻译写一遍。不仅写设计书耗费双倍工时，而且后期改一行代码还要同步改三页 Excel 日文伪代码，一旦忘了改文档，设计书立刻变成误导后人的废纸。

**现代日本优秀 SIer 的詳細設計黄金准则** `《工程规范》`：**「コードを見れば1秒で分かる単純代入や構文は書かず、コードだけでは意図や網羅性が保証できない『契約・状態・組み合わせ分岐・物理データ制約・SQL 性能・設定値』を図表で100%確定させる」**。具体取舍标准如下表：

| 設計対象 | **必須で詳細設計に書くべき内容（価値が高い設計）** | **書いてはいけない反パターン（無駄な日本語コーディング）** |
| :--- | :--- | :--- |
| **クラス・メソッド境界** | パッケージ依存ルール、公開 Facade / Service メソッドの引数型・戻り値型・送出業務例外・`@Transactional` 属性 | `private` ヘルパーメソッドの 1 行ずつの変数代入手順や `getter/setter` 一覧 |
| **複雑な業務分岐条件** | **ディシジョンテーブル（決定表）** や **状態遷移表**（例：与信結果×在庫充足度×ユーザー権限の 8 パターン組合せ結果） | `もしフラグAが真であり、かつ金額が100万以上の場合、変数Xに1をセットする…` という長文の日本語直訳 |
| **DB・SQL アクセス** | PostgreSQL 物理型、`CHECK`/`UNIQUE` 制約、複合インデックス対象列と順序、MyBatis 動的検索条件・`FOR UPDATE` ロック順 | 単純な 1 件主キー `INSERT` の全カラム代入文を日本語で文章化すること |
| **外部連携・バッチ** | 文字コード変換時の外字代替規則、ゼロ埋め/パディング、リトライ間隔、Spring Batch チャンク境界とリスタート状態変数 | 標準ライブラリ（Jackson や CSV パーサ）内部のループ処理説明 |
| **クラウド基盤設定** | 環境別（`dev`/`stg`/`prod`）のメモリ・タイムアウト・接続上限・WAF ルール番号を網羅した **パラメータシート** | GCP 公式マニュアルの一般機能解説のコピー＆ペースト |

---

## 一、阶段定位与大白话理解

### 1.1 「パイロット実装（先行样板制造）」与业务詳細設計并行推进法

在大中型日本 SIer 项目中，进入詳細設計时绝不会让全员 20 个人同时埋头写 Excel/Markdown 设计书。最成熟的最佳实践是采取 **「先行パイロット実装（2〜3 周）→ 全チーム横展開」** 机制：

1. **先行パイロット（样板打通）**：由方式アーキテクト和核心リード SE 挑选 **1 条最具代表性的主干功能**（例如本案例中的 `SCR-ADM-003` 社内受注登録：涵盖画面动态明细、単項目/相関チェック、跨模块 `CreditCheckFacadeApi` + `InventoryAllocationFacadeApi` 调用、悲观锁扣减、MyBatis Mapper、审计日志与单测），**先把这一条线的詳細設計書模板写出来，并亲手把真实可跑通的前后端样板代码（パイロットコード）和单测写出来跑通**！
2. **踩坑修正与模板定型**：在写样板代码时，必然会提前暴露框架细节问题（例如 MyBatis 枚举 TypeHandler 映射、JSON 日期序列化、React Hook Form 与后端 422 字段路径对齐）。アーキテクト把这些问题全部在 `erp-common` 共通部品（[4.12 节](#412-共通部品詳細設計書税額計算採番監査-aopべき等フィルタdd-doc-17)）中解决掉，固化为全员统一参照的 **詳細設計書記入サンプル ＋ パイロットコード**。
3. **4 个业务组大规模并行展開**：各业务组与 BP 工程师对照跑通的样板，批量编写其余 40 多张画面、4 个バッチ和外部 IF 的詳細設計書，设计质量整齐划一，彻底消灭后期制造阶段的框架级返工。

### 1.2 参与角色与职责分工（RACI 矩阵）

> 注意：从 `03_ddd` 开始，设计文档属于**开发方内部实现蓝图**，発注者（客户业务部门）不再参与审阅签字（仅情シス基盤担当会确认 GCP パラメータシート与運用手順書初稿）；取而代之的是 **元請け SIer 方式リード与業務リード SE 的高强度内部技术评审**。

| 成果物群 | 発注者：情報システム部門 | 元請け SIer：PM / QA 品質保証 | 元請け SIer：方式・基盤アーキテクト | 元請け SIer：業務リード SE | 協力会社（BP）：詳細設計 SE | 協力会社（BP）：PG（次工程製造者） |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **総則・パッケージ構成・共通部品・例外/ログ設計** | I | C | **R / A** | C | I（遵守） | I（遵守） |
| **パイロット詳細設計＆パイロット実装検証** | I | I | **R / A** | **R** | I（手本参照） | I（手本参照） |
| **業務クラス・シーケンス・状態遷移・IPO・決定表** | I | C（品質監査） | C | **A**（承認） | **R**（作成） | **C**（実装可能性確認） |
| **物理 DB 定義・インデックス・DDL・MyBatis SQL** | I | C | **A**（DB 性能審査） | **R** | **R** | C |
| **フロント内部部品・API マッピング詳細** | I | I | C（フロントリード） | **A** | **R** | C |
| **バッチ詳細（Restart）・帳票・外部 IF 項目編集詳細** | I | C | C | **A** | **R** | C |
| **インフラ詳細・GCP パラメータシート・運用手順初稿** | **C / A**（基盤合意） | I | **R** | I | I | I |
| **単体テスト計画書・UT 標準観点表・RTM 更新** | I | **A**（基準承認） | C | **R** | C | I（次工程実施） |

---

## 二、【現場用語】詳細設計阶段高频日文术语词典

| No | 日文术语（假名 / 简称） | 中文大白话解释 | 日本开发现场真实用法例句 |
| :--- | :--- | :--- | :--- |
| 01 | **内部設計（ないぶせっけい）** | 詳細設計的别称，聚焦软件内部模块结构、算法分支、物理表与 SQL 实现规格 | 「内部設計では顧客承認ではなく、PG が迷わず製造できる厳密さを重視する。」 |
| 02 | **パイロット実装（Pilot Implementation）** | 大规模展开详细设计前，先挑 1 个代表功能把设计书和样板代码贯通验证的做法 | 「受注登録画面でパイロット実装を行い、共通部品の不足を洗い出した。」 |
| 03 | **日本語プログラミング（反パターン）** | 把代码逐行翻译成日文填进 Excel 的低效反模式，日本现代 SIer 严令禁止 | 「変数の単純代入を文章で書く日本語プログラミングはやめ、決定表で表現せよ。」 |
| 04 | **パッケージ構成図** | 规定模块内部 Java 包或前端目录划分与单向依赖规则（如 `api` / `internal`）的结构图 | 「他モジュールからは `api` パッケージ以外を `import` 禁止とする構成にした。」 |
| 05 | **IPO（Input-Process-Output）** | 把一个业务处理单元拆成“输入参数、核心处理步骤、输出结果/DB变更”三栏描述的标准格式 | 「各 Service メソッドの処理仕様書は IPO 形式で統一して記述する。」 |
| 06 | **ディシジョンテーブル（決定表 / けっていひょう）** | 上半部列所有条件组合（`Y/N`），下半部列对应执行动作（`●`），确保复杂逻辑零遗漏的矩阵表 | 「与信判定と在庫引当の 8 通りの分岐はディシジョンテーブルで網羅性を証明する。」 |
| 07 | **状態遷移表（じょうたいせんいひょう）** | 纵轴列当前状态、横轴列触发事件，格子内填“下一状态”或“禁止（エラー）”的严密二维表 | 「状態遷移図だけでなく状態遷移表を作り、『出荷済×キャンセル押下』の拒否仕様を埋める。」 |
| 08 | **物理テーブル定義書（ぶつりテーブルていぎしょ）** | 指定具体 DBMS（PostgreSQL 17）精确物理列名、物理数据类型、`DEFAULT`、`CHECK` 约束的定义表 | 「論理型の『通貨整数』を物理テーブル定義書で `NUMERIC(15, 0) NOT NULL` に確定した。」 |
| 09 | **複合インデックス（ふくごうインデックス）** | 针对多列组合检索条件按特定列顺序建立的联合索引（需遵循最左前缀原则） | 「得意先コード＋受注日降順の複合インデックスを設計し一覧検索を高速化する。」 |
| 10 | **実行計画（`EXPLAIN ANALYZE`）** | 数据库执行 SQL 时的索引扫描路径与成本评估报告，用于防止全表扫描（Seq Scan） | 「結合件数の多い検索 SQL は詳細設計時に実行計画でインデックス利用を確認する。」 |
| 11 | **N+1 問題（エヌプラスワンもんだい）** | 先查 1 次主表得 N 行，再在循环里逐行查 N 次子表导致数据库往返暴增的典型性能缺陷 | 「受注明細の取得で N+1 問題が起きないよう、`IN` 句一括取得 SQL として定義する。」 |
| 12 | **楽観ロック（らっかんロック / Optimistic Lock）** | 不在读取时锁行，而在 `UPDATE ... WHERE id=? AND version=?` 时比对版本号防覆盖的机制 | 「画面編集系は `version` 不一致で更新件数 0 件なら `OptimisticLockConflictException` を投げる。」 |
| 13 | **悲観ロック（ひかんロック / Pessimistic Lock）** | 读取时用 `SELECT ... FOR UPDATE` 直接锁住数据库行，阻塞其他并发事务直到本事务提交 | 「在庫引当は商品コード昇順で `SELECT FOR UPDATE` を発行し売り越しを防ぐ。」 |
| 14 | **デッドロック（Deadlock）** | 两个事务以相反顺序互相等待对方释放行锁导致永久卡死、被数据库强制中断的现象 | 「全機能で在庫ロック取得順を『倉庫コード＋商品コード昇順』に統一しデッドロックを根絶する。」 |
| 15 | **ロックタイムアウト（`lock_timeout`）** | 悲观锁等待超过指定毫秒数仍拿不到锁时立即放弃报错，防止连接池线程全部卡死的参数 | 「在庫悲観ロック待ちは `lock_timeout = 3000ms` を上限とし、超過時は再試行案内を返す。」 |
| 16 | **チャンク処理（Chunk Processing）** | Spring Batch 中按固定条数（如每 100 条或每 1 家客户）分批“读取→加工→写入→提交事务”的模式 | 「月次請求締めは得意先 1 社を 1 チャンクとしてコミットしメモリ使用量を一定に保つ。」 |
| 17 | **チェックポイント / リスタート** | 批处理记录最近一次成功提交的位置（`ExecutionContext`），异常重跑时跳过已完成部分从断点续跑 | 「850 社目で失敗しても 851 社目から再開できるよう Spring Batch リスタートを設計する。」 |
| 18 | **ゼロ埋め / パディング（Zero Padding）** | 外部固定长或代码字段不足指定位数时，在左侧补 `0` 或右侧补半角空格的格式化规则 | 「仕入先 EDI 電文の明細行番号は 3 桁左ゼロ埋め（`001`〜`050`）で編集する。」 |
| 19 | **外字変換 / フォールバック** | UTF-8 向 `MS932（Shift_JIS）` 转换遇到无法编码的特殊汉字时，查表替换为近似字或 `〓` 的防崩处理 | 「変換不能文字でバッチが落ちないよう、事前外字変換辞書＋代替文字出力ルールを定義する。」 |
| 20 | **項目マッピング表（Data Mapping）** | 把前端输入框 ID、API JSON 字段、Java DTO 属性、DB 物理列名一行行对齐并注明类型转换的表 | 「項目マッピング表で日付フォーマットと null 時の初期値変換を明確にした。」 |
| 21 | **共通部品（きょうつうぶひん）** | 从业务模块抽离出来供全系统复用的高内聚工具类、切面或前端基础 UI 组件 | 「インボイス消費税の税率別集計・端数丸めは共通部品 `InvoiceTaxCalculator` に一本化する。」 |
| 22 | **集約例外ハンドラ（Global Exception Handler）** | 在框架入口层统一捕获业务异常与系统异常，转换成标准 HTTP 状态码与错误报文的组件 | 「`@RestControllerAdvice` で全例外を捕捉し、スタックトレースの外部流出を遮断する。」 |
| 23 | **構造化ログ（Structured Logging）** | 不输出自由拼接纯文本，而是按固定 JSON 键值（`timestamp`, `severity`, `traceId`, `messageId`）输出日志 | 「Cloud Logging で瞬時に検索できるよう、全 AP ログを JSON 構造化ログ形式で定義する。」 |
| 24 | **ログマスキング（Log Masking）** | 输出请求参数或异常日志前，将密码、令牌、手机号、银行账号自动脱敏替换为 `***` 的安全规则 | 「認証リクエストの `password` や API Key はログ出力部品で強制マスキングする。」 |
| 25 | **パラメータシート（Parameter Sheet）** | 逐项列出云服务、OS、DB、中间件、应用环境变量在各环境下的精确设定值与设定依据的配置总表 | 「Terraform コードと 1 対 1 で対応する GCP パラメータシートを詳細設計の正本とする。」 |
| 26 | **運用手順書（うんようてじゅんしょ / Runbook）** | 供运维值班人员在告警、跑批失败、备份恢复时无需思考即可照着逐条复制执行命令的作业手册 | 「バッチ異常終了時の一次切り分けとリランコマンドを運用手順書初稿に落とし込んだ。」 |
| 27 | **C0 / C1 カバレッジ（網羅率）** | C0 为语句覆盖率（每行代码至少跑过 1 次）；C1 为分支覆盖率（每个 `if/switch` 的真假分支都跑过） | 「単体テスト計画書にて、業務ロジック層の C1 分岐カバレッジ 85% 以上を完了基準と定めた。」 |
| 28 | **同値分割（どうちぶんかつ）** | 把无限多的输入值划分为“有效等价区间”和“无效等价区间”，每区挑代表值测试的设计方法 | 「注文数量を『負数・0（無効）』『1〜999,999（有効）』『100万以上（無効）』に同値分割する。」 |
| 29 | **境界値分析（きょうかいちぶんせき）** | 专门针对阈值边界（如最小值-1、最小值、最大值、最大值+1、满页行数±1）设计用例的防错方法 | 「与信超過判定の 100 万円閾値に対し `999,999 円` と `1,000,000 円` の境界値ケースを必須化する。」 |
| 30 | **モック / スパイ（Mock / Spy）** | 单元测试中隔离外部模块或外部 API、预设返回值并断言调用次数的测试替身对象 | 「`erp-mod-order` の単体テストでは `InventoryAllocationFacadeApi` を Mockito でモック化する。」 |
| 31 | **スライステスト（Slice Test）** | 只启动框架某一个切片层（如 `@MybatisTest` 仅测 SQL、`@WebMvcTest` 仅测 Controller）的轻量测试 | 「動的 SQL の構文と境界条件は Testcontainers PostgreSQL ＋ `@MybatisTest` で全件検証する。」 |
| 32 | **ArchUnit（アーキユニット）** | 用 JUnit 测试代码自动检查 Java 包依赖方向、严防跨模块违规 `import` 的架构守护工具 | 「モジュール境界違反をビルド時に自動検知するため ArchUnit ルールを単体テスト計画に組み込む。」 |
| 33 | **サーキットブレーカ（Circuit Breaker）** | 当外部系统（如 WMS API）连续超时报错时暂时熔断快速失败，防止耗尽自身容器线程的保护机制 | 「WMS API 障害時にオンライン画面まで共倒れしないようタイムアウトと隔離キューを設計する。」 |
| 34 | **採番設計（さいばんせっけい）** | 订单号、发票号等业务单据编号的生成算法、日期切换归零规则与并发无重号保证设计 | 「`SO-YYYYMMDD-NNNN` の日次連番は PostgreSQL 採番管理表の行ロックまたは Sequence で一意採番する。」 |
| 35 | **内部仕様凍結（ないぶしようとうけつ）** | 詳細設計書全部通过内部リード SE 评审、正式准许进入 `04_put` 编码制造阶段的里程碑 | 「詳細設計レビュー合格をもって内部仕様凍結とし、BP 製造チームへ実装を指示する。」 |

---

## 三、成果物一覧（詳細設計阶段标准交付物总表）

下表完整列出日本 SIer 在詳細設計阶段产出的 **23 项标准成果物（`DD-DOC-01` 〜 `DD-DOC-23`）**。点击最右侧「本篇范本跳转」列即可直达本文第四章对应的 4 要素详解与 ERP 实战范本表：

| 成果物 ID | 成果物名称（日文正式名） | 核心目的（回答什么问题） | 主作成者 | レビュー・承認者 | 常用形式 | 必須度 | V 字右側検証段階 | 本篇范本跳转 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **DD-DOC-01** | **詳細設計書（総則・パッケージ構成・クラス一覧）** | 规定各 Maven 模块内部包可见性边界、分层职责与全类/组件清单 | SIer 方式・リード SE | SIer チーフアーキテクト | Markdown / Excel | **必須** | `04_put`（Enforcer / ArchUnit / レビュー） | [4.1 节](#41-詳細設計書総則パッケージ構成図クラス一覧dd-doc-01) |
| **DD-DOC-02** | **クラス図・モジュール公開 Facade 詳細設計** | 锁定跨模块 Facade 接口、DTO 不变记录类、Service 与 Mapper 的精确方法签名 | SIer リード SE / BP | SIer 方式・業務リード | PlantUML / Markdown | **必須** | `04_put`（コンパイル・UT） | [4.2 节](#42-クラス図モジュール公開-facade-詳細設計dd-doc-02) |
| **DD-DOC-03** | **シーケンス図（フロント 3 方式別 ⇔ バックエンド連動）** | 按时间轴锁定前端组件、Controller、Service、跨模块 Facade、DB 锁与事务提交顺序 | SIer リード SE / BP | SIer 方式・フロントリード | PlantUML | **必須** | `04_put`（UT）・`05_sit`（ITa） | [4.3 节](#43-シーケンス図受注登録3-フロントエンド方式別対照dd-doc-03) |
| **DD-DOC-04** | **状態遷移図・状態遷移表（伝票ライフサイクル詳細）** | 用二维矩阵穷举「当前状态 × 触发动作」的全部合法迁移与非法拦截错误码 | SIer 業務 SE / BP | SIer 業務リード SE | PlantUML / Excel | **必須** | `04_put`（状態遷移 UT） | [4.4 节](#44-状態遷移図状態遷移表受注出荷ライフサイクル詳細dd-doc-04) |
| **DD-DOC-05** | **処理仕様書（IPO 形式・処理フロー図）** | 以 Input / Process / Output 三段式精确描述核心业务方法的计算步骤与异常出口 | SIer 担当 SE / BP | SIer 業務リード SE | Excel / Markdown / PlantUML | **必須** | `04_put`（Service UT） | [4.5 节](#45-処理仕様書ipo-形式処理フロー与ディシジョンテーブル決定表dd-doc-05-dd-doc-06) |
| **DD-DOC-06** | **ディシジョンテーブル（決定表）** | 用 `Y/N` 组合矩阵无遗漏定义多条件交叉业务规则（与信×在庫×端数×権限） | SIer 担当 SE / BP | SIer 業務リード SE・QA | Excel / Markdown | **必須** | `04_put`（C1 分岐網羅 UT） | [4.5 节](#45-処理仕様書ipo-形式処理フロー与ディシジョンテーブル決定表dd-doc-05-dd-doc-06) |
| **DD-DOC-07** | **物理テーブル定義書・インデックス設計書** | 锁定 PostgreSQL 17 物理数据类型、`CHECK` 约束、複合/部分インデックス与分区策略 | SIer データ SE | SIer DB アーキテクト | Excel / Markdown | **必須** | `04_put`・`05_sit`（性能 ST） | [4.6 节](#46-物理テーブル定義書インデックス設計postgresql-ddldd-doc-07-dd-doc-08) |
| **DD-DOC-08** | **DDL スクリプト（Flyway マイグレーション定義）** | 可直接在三套环境自动版本化执行的标准建表、建索引、建序列 SQL 脚本 | SIer データ SE / BP | SIer DB アーキテクト | `.sql` ファイル | **必須** | `04_put`（Testcontainers 起動） | [4.6 节](#46-物理テーブル定義書インデックス設計postgresql-ddldd-doc-07-dd-doc-08) |
| **DD-DOC-09** | **SQL 定義書（MyBatis Mapper 詳細仕様）** | 定义每条 Mapper SQL 的入参、动态 `WHERE`、ソート悲観ロック、楽観更新与 N+1 回避 | SIer 担当 SE / BP | SIer DB・業務リード | Excel / XML / Markdown | **必須** | `04_put`（`@MybatisTest` UT） | [4.7 节](#47-sql-定義書mybatis-mapper-詳細与排他制御詳細設計dd-doc-09-dd-doc-10) |
| **DD-DOC-10** | **排他制御詳細設計書** | 锁定悲観ロックソート順、`lock_timeout` 秒数、楽観ロック失敗判定とデッドロック防止規約 | SIer 方式リード | SIer チーフアーキテクト | Markdown / Excel | **必須** | `04_put`・`05_sit`（競合試験） | [4.7 节](#47-sql-定義書mybatis-mapper-詳細与排他制御詳細設計dd-doc-09-dd-doc-10) |
| **DD-DOC-11** | **画面内部コンポーネント設計・イベント処理詳細** | 将每张画面拆解为前端组件树、本地 State、校验触发时机与按钮防重状态流转 | SIer フロント SE / BP | SIer フロントリード | Markdown / Excel | **必須** | `04_put`（Component/Widget UT） | [4.8 节](#48-画面内部コンポーネント設計画面イベント処理詳細画面-api-項目マッピング表dd-doc-11-dd-doc-12) |
| **DD-DOC-12** | **画面 ⇔ API ⇔ DTO ⇔ DB 項目マッピング表** | 逐字段对齐前端属性名、JSON 键名、Java DTO 型、DB 物理列名及 null/格式转换规则 | SIer 担当 SE / BP | SIer フロント＆バックリード | Excel | **必須** | `04_put`・`05_sit`（ITa） | [4.8 节](#48-画面内部コンポーネント設計画面イベント処理詳細画面-api-項目マッピング表dd-doc-11-dd-doc-12) |
| **DD-DOC-13** | **帳票詳細設計書（テンプレート・改頁・端数制御）** | 锁定 JasperReports バンド高、パラメータ束縛、満行改ページ制御、空罫線描画式 | SIer 担当 SE / BP | SIer 業務リード SE | Excel / `.jrxml` | **必須** | `04_put`（PDF 生成 UT） | [4.9 节](#49-帳票詳細設計書jasperreports-テンプレート改ページ端数印字制御dd-doc-13) |
| **DD-DOC-14** | **バッチ詳細設計書（Chunk / Restart 内部仕様）** | 定义 `Reader`/`Processor`/`Writer` 类逻辑、チャンクサイズ、`ExecutionContext` 断点状态 | SIer バッチ SE / BP | SIer バックエンドリード | Markdown / Excel | **必須** | `04_put`（`JobLauncherTestUtils` UT） | [4.10 节](#410-バッチ詳細設計書chunkrestart-制御与ジョブ定義書dd-doc-14-dd-doc-15) |
| **DD-DOC-15** | **ジョブ定義書（Cloud Run Jobs 起動・引数・終了コード）** | 锁定バッチ起動 CLI 引数検証、二重起動防止 DB ロック、OS 終了コード（`0/4/8`）返却仕様 | SIer バッチ・運用 SE | SIer 基盤・運用リード | Excel / YAML | **必須** | `05_sit`（ジョブネット試験） | [4.10 节](#410-バッチ詳細設計書chunkrestart-制御与ジョブ定義書dd-doc-14-dd-doc-15) |
| **DD-DOC-16** | **外部インターフェース詳細設計書（項目編集・文字変換・隔離）** | 定死 `UTF-8⇔MS932` 外字フォールバック、ゼロ埋め、CSV エスケープ、リトライ＆隔離表仕様 | SIer IF 担当 SE | SIer バックエンドリード | Excel / Markdown | **必須** | `04_put`（変換 UT）・`05_sit`（ITb） | [4.11 节](#411-外部インターフェース詳細設計書項目級編集文字コードゼロ埋めリトライ制御dd-doc-16) |
| **DD-DOC-17** | **共通部品詳細設計書** | 定义インボイス税計算、伝票採番、監査 AOP、べき等フィルタの完全メソッド仕様と境界値 | SIer 共通チーム | SIer チーフアーキテクト | Markdown / Javadoc | **必須** | `04_put`（共通部品 C1=100% UT） | [4.12 节](#412-共通部品詳細設計書税額計算採番監査-aopべき等フィルタdd-doc-17) |
| **DD-DOC-18** | **例外詳細設計書** | 锁定カスタム例外クラス継承ツリー、保持プロパティ、GlobalExceptionHandler 変換ロジック | SIer 共通チーム | SIer チーフアーキテクト | Markdown / Excel | **必須** | `04_put`（例外ハンドラ UT） | [4.13 节](#413-例外詳細設計書与ログ出力詳細定義書構造化-jsonマスキング規約dd-doc-18-dd-doc-19) |
| **DD-DOC-19** | **ログ出力詳細定義書（構造化 JSON・マスキング）** | 锁定 Cloud Logging JSON スキーマ、MDC `traceId`、ログ ID 体系、機密項目自動マスク規則 | SIer 共通・運用リード | SIer 基盤・セキュリティ担当 | Markdown / Excel | **必須** | `04_put`・`05_sit`（監視検証） | [4.13 节](#413-例外詳細設計書与ログ出力詳細定義書構造化-jsonマスキング規約dd-doc-18-dd-doc-19) |
| **DD-DOC-20** | **インフラ詳細設計書・GCP パラメータシート** | 逐项锁定 `dev`/`stg`/`prod` 全 GCP リソース設定値（DB フラグ・WAF・IAM・Terraform 変数） | SIer 基盤 SE | SIer 基盤リード・顧客情シス | Excel / Terraform | **必須** | `04_put`（`terraform validate`） | [4.14 节](#414-インフラ詳細設計書gcp-パラメータシートterraform-変数確定値dd-doc-20) |
| **DD-DOC-21** | **運用手順書（初稿：監視・リラン・復旧・切り戻し）** | 编写可直接复制执行的告警初动排查、バッチリラン、Cloud SQL PITR 復元、リビジョン切戻し手順 | SIer 運用 SE | SIer 運用リード・顧客情シス | Markdown / Word | **必須** | `05_sit`・`06_uat`（OT 実証） | [4.15 节](#415-運用手順書初稿監視初動バッチリランpitr-復旧切り戻し手順dd-doc-21) |
| **DD-DOC-22 / 23** | **単体テスト計画書・UT 観点表 ＆ RTM 詳細設計更新版** | 制定 C0/C1 網羅率・同値境界値標準観点・モック基準，并将 `CLS-*`/`SQL-*` 全量绑入 RTM | SIer QA / PMO | SIer PM・QA 責任者 | Word / Excel | **必須** | `04_put`（単体テスト完了判定） | [4.16 节](#416-単体テスト計画書ut-標準観点表与-rtm-詳細設計更新版dd-doc-22-dd-doc-23) |

---

## 四、【成果物范本】詳細設計各交付物的标准格式与写法详解

> **阅读说明**：本章将第三章的 23 项交付物整理为 **16 个独立小节（`4.1` 〜 `4.16`）**。每节严格遵循 **① 目的与缺省风险 → ② 文档目录（或 Excel Sheet）构成表 → ③ 标准列结构表与 NexaSales ERP 实战填写范本（及 PlantUML 图） → ④ 【避坑提醒】常见写法错误** 的统一四要素结构，并通过可点击锚点链接与 **[02_bdd.md](./02_bdd.md)** 及本文 **[第五章 各技术线内部设计详解](#五各技术线在詳細設計阶段的产出文档与写法详解)** 双向贯通。

---

### 4.1 詳細設計書（総則・パッケージ構成図・クラス一覧）（DD-DOC-01）

#### （1）目的与缺省风险

本分册承接 [02_bdd.md 4.1 基本設計総則](./02_bdd.md#41-基本設計書総則全体構成bd-doc-01) 与 [4.2 モジュラーモノリス 8 モジュール分割](./02_bdd.md#42-方式設計書アーキテクチャ技術方式選定bd-doc-02)，把每一个 Maven 子模块内部的 **Java パッケージ階層、アクセス修飾子（公開 `api` パッケージ vs モジュール内封鎖 `internal` パッケージ）、全クラス台帳（`CLS-*`）** 一次性定死（ArchUnit 自動境界テストへの落とし込みは **[5.1 Spring Boot 后端](#51-spring-boot-4--mybatis-后端モジュラーモノリス内部統制--mybatis--spring-batch)** 参照）。
**如果不定死包可见性结构**：程序员为了省事把 `OrderMapper` 声明成 `public` 并直接被 `erp-mod-billing` 跨模块调用，不到半年模块化单体就会退化成边界失效的高耦合单体代码。

#### （2）《詳細設計総則・クラス一覧》目录与 Sheet 构成表

| 章 / Sheet | 名称 | 記載内容 |
| :--- | :--- | :--- |
| **第 1 章** | パッケージ階層標準と可視性ルール | 各 `erp-mod-*` 共通の `api`（外部公開）と `internal.{web, application, domain, infrastructure}`（内部封鎖）の依存規則 |
| **第 2 章** | Java 25 言語機能・アノテーション利用基準 | 不変 DTO への `record` 採用基準、コンストラクタ DI 規約、`@Transactional` 付与階層（`application` 層限定）の強制ルール |
| **Sheet 1** | `クラス（モジュール）一覧台帳` | 全クラス ID（`CLS-*`）、所属 Maven モジュール、パッケージ、物理クラス名、責務区分、対応機能 ID（`FR-*`） |

#### （3）モジュラーモノリス内部パッケージ構成図（PlantUML）与クラス一覧表范本

##### ① モジュラーモノリス内部パッケージ依存統制図

```plantuml
@startuml
title NexaSales ERP 各業務モジュール内部パッケージ構成と依存方向ルール
skinparam shadowing false
skinparam packageStyle rectangle
skinparam defaultFontSize 11

package "erp-mod-order（受注管理モジュール）" #E8F8F5 {
  package "jp.co.nexasales.erp.order.api 【他モジュールへ公開許可】" #D1F2EB {
    [OrderQueryFacadeApi (interface)]
    [OrderSummaryDto (Java 25 record)]
  }
  package "jp.co.nexasales.erp.order.internal 【他モジュールから参照禁止】" #FFFFFF {
    [web: AdminOrderController / PortalOrderController] as OrdWeb
    [application: OrderPlacementService / CreditApprovalService] as OrdApp
    [domain: SalesOrderAggregate / OrderStatusMachine] as OrdDom
    [infrastructure.mapper: SalesOrderMapper (package-private)] as OrdMap
  }
  OrdWeb --> OrdApp
  OrdApp --> OrdDom
  OrdApp --> OrdMap
  OrdApp ..|> [OrderQueryFacadeApi (interface)]
}

package "erp-mod-inventory（在庫管理モジュール）" #FEF9E7 {
  package "jp.co.nexasales.erp.inventory.api 【公開 Facade】" #FCF3CF {
    [InventoryAllocationFacadeApi (interface)] as InvApi
    [AllocationCommand / AllocationResult (record)]
  }
  package "jp.co.nexasales.erp.inventory.internal 【内部封鎖】" #FFFFFF {
    [application: InventoryAllocationServiceImpl] as InvApp
    [infrastructure.mapper: InventoryBalanceMapper] as InvMap
  }
  InvApp ..|> InvApi
  InvApp --> InvMap
}

package "erp-mod-billing（売上・請求・与信モジュール）" #F4ECF7 {
  package "jp.co.nexasales.erp.billing.api 【公開 Facade】" #EBDEF0 {
    [CreditCheckFacadeApi (interface)] as BilApi
  }
}

OrdApp --> InvApi : 公開インターフェースのみ直調許可
OrdApp --> BilApi : 公開インターフェースのみ直調許可
@enduml
```

##### ② クラス一覧台帳（`CLS-*` 代表抜粋）

| クラス ID | Maven モジュール | パッケージ階層 | 物理クラス / インターフェース名 | 種別 | 主な責務概要 | 関連基本設計 ID |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **`CLS-CMN-001`** | `erp-common` | `common.tax` | `InvoiceTaxCalculator` | 共通部品 | インボイス制度準拠の税率（10%/8%）別税抜集計と端数丸め計算 | `CD-003`, `CNS-001` |
| **`CLS-CMN-002`** | `erp-common` | `common.idempotency` | `IdempotencyKeyFilter` | Filter | Redis を用いた `POST` 二重送信遮断・前回正常レスポンス再生 | `BD-DOC-02` |
| **`CLS-ORD-001`** | `erp-mod-order` | `order.internal.web` | `AdminOrderController` | Controller | 社内受注一覧・詳細・新規確定・キャンセルエンドポイント受付 | `API-ORD-001〜004` |
| **`CLS-ORD-002`** | `erp-mod-order` | `order.internal.web` | `PortalOrderController` | Controller | 顧客ポータル注文確定（セッション内 `customerCode` 強制注入） | `API-CUS-002` |
| **`CLS-ORD-003`** | `erp-mod-order` | `order.internal.application` | `OrderPlacementService` | Service | 受注確定トランザクション統括（マスタ検証→与信判定→在庫引当→保存） | `FR-ORD-001/002` |
| **`CLS-ORD-004`** | `erp-mod-order` | `order.internal.domain` | `OrderStatusPolicy` | Domain | 受注ステータス（`CD-001`）の状態遷移可否検証と次状態決定純粋ロジック | `CD-001` |
| **`CLS-ORD-005`** | `erp-mod-order` | `order.internal.infrastructure.mapper` | `SalesOrderMapper` | Mapper | `ord.t_sales_order` / `t_sales_order_line` への MyBatis SQL 実行 | `TBL-ORD-001/002` |
| **`CLS-INV-001`** | `erp-mod-inventory` | `inventory.api` | `InventoryAllocationFacadeApi` | Facade IF | 他モジュールへ公開する有効在庫排他引当・引当解放契約 | `FR-INV-001` |
| **`CLS-INV-002`** | `erp-mod-inventory` | `inventory.internal.application` | `InventoryAllocationServiceImpl` | Service | 商品コード昇順ソート＋`FOR UPDATE` 悲観ロックによる在庫引当実装 | `TBL-INV-001` |
| **`CLS-BIL-001`** | `erp-mod-billing` | `billing.api` | `CreditCheckFacadeApi` | Facade IF | 他モジュールへ公開する得意先リアルタイム与信残高・超過額判定契約 | `FR-ORD-002/003` |

#### （4）【避坑提醒】常见写法错误

- **在 `Controller` 层贴 `@Transactional`**：把数据库事务边界放到 Web 控制器层会导致 JSON 序列化甚至视图渲染期间一直占着 Cloud SQL 数据库连接不释放。必须在総則硬性规定 **`@Transactional` 只能贴在 `internal.application.*Service` 业务用例层**。

---

### 4.2 クラス図・モジュール公開 Facade 詳細設計（DD-DOC-02）

#### （1）目的与缺省风险

在 [02_bdd.md 5.1 节](./02_bdd.md#51-spring-boot-4--mybatis-后端モジュラーモノリス--spring-batch) 确定了有哪些跨模块 Facade 接口后，詳細設計必须画出核心业务域的 **《クラス図》**，并用表格把每一个跨模块接口方法的 **精确 Java 类型（含 Java 25 `record` 字段）、`null` 允许性、前置约束与抛出异常类** 完全锁死。
**如果不锁死方法签名与 DTO 字段**：负责 `erp-mod-order` 的程序员以为 `allocateStock()` 库存不足时抛异常，负责 `erp-mod-inventory` 的程序员却写成返回 `AllocationResult(shortage=true)` 不抛异常，两边各自写完单测都是绿的，一合起来库存不足的订单全被当成引当成功入库了！

#### （2）《クラス・Facade 詳細設計書》构成表

| 節順 | タイトル | 記載内容 |
| :--- | :--- | :--- |
| **1** | ドメイン横断クラス図（PlantUML） | Controller、Application Service、Domain Policy、公開 Facade IF、不変 DTO（`record`）、MyBatis Mapper の構造関係 |
| **2** | 公開 Facade メソッド契約詳細表 | メソッド物理名、引数 `record` 全項目と型、戻り値 `record` 全項目、トランザクション伝播属性、送出例外クラス |

#### （3）受注・与信・在庫引当連動クラス図（PlantUML）与公開 Facade メソッド契約表范本

##### ① 受注確定〜与信・在庫引当 核心クラス図

```plantuml
@startuml
title NexaSales ERP 受注確定〜与信・有効在庫引当 クラス図
skinparam shadowing false
skinparam classAttributeIconSize 0
skinparam defaultFontSize 11

class AdminOrderController <<CLS-ORD-001>> {
  - orderPlacementService : OrderPlacementService
  + placeOrder(req : PlaceOrderRequest, idempotencyKey : String) : PlaceOrderResponse
}

class OrderPlacementService <<CLS-ORD-003>> {
  - customerFacade : CustomerFacadeApi
  - productPriceFacade : ProductPriceFacadeApi
  - creditCheckFacade : CreditCheckFacadeApi
  - inventoryFacade : InventoryAllocationFacadeApi
  - invoiceTaxCalculator : InvoiceTaxCalculator
  - salesOrderMapper : SalesOrderMapper
  + placeOrder(cmd : PlaceOrderCommand) : OrderPlacedResult
}

class OrderStatusPolicy <<CLS-ORD-004>> {
  + resolveInitialStatus(creditOk : boolean, allAllocated : boolean) : OrderStatus
  + validateTransition(current : OrderStatus, event : OrderEvent) : OrderStatus
}

interface CreditCheckFacadeApi <<CLS-BIL-001>> {
  + evaluateCredit(customerCode : String, newOrderAmountInclTax : BigDecimal) : CreditDecisionDto
}

class CreditDecisionDto <<Java 25 record>> {
  + withinLimit : boolean
  + creditRemaining : BigDecimal
  + exceededAmount : BigDecimal
}

interface InventoryAllocationFacadeApi <<CLS-INV-001>> {
  + allocateForOrder(cmd : StockAllocateCommand) : StockAllocateResultDto
  + releaseForCancel(orderNo : String, warehouseCode : String, items : List<StockLineItem>) : void
}

class StockAllocateResultDto <<Java 25 record>> {
  + allFulfilled : boolean
  + lineResults : List<LineAllocationDto>
}

interface SalesOrderMapper <<CLS-ORD-005>> {
  + insertHeader(entity : SalesOrderEntity) : int
  + insertLinesBatch(lines : List<SalesOrderLineEntity>) : int
  + updateStatusWithVersion(orderNo : String, status : String, expectedVersion : long) : int
}

AdminOrderController --> OrderPlacementService
OrderPlacementService --> OrderStatusPolicy
OrderPlacementService --> CreditCheckFacadeApi
OrderPlacementService --> InventoryAllocationFacadeApi
OrderPlacementService --> SalesOrderMapper
CreditCheckFacadeApi ..> CreditDecisionDto
InventoryAllocationFacadeApi ..> StockAllocateResultDto
@enduml
```

##### ② 公開 Facade メソッド契約詳細表（`CLS-INV-001` / `CLS-BIL-001` 抜粋）

| 対象 IF・メソッド名 | 引数仕様（物理名 : Java 型・必須制約） | 戻り値仕様（Java `record` 構造） | TX 伝播属性 | 異常・境界時の厳密な振る舞い契約 |
| :--- | :--- | :--- | :--- | :--- |
| **`CreditCheckFacadeApi`<br>`#evaluateCredit`** | ・`customerCode : String`（非 null, 6桁）<br>・`newOrderAmountInclTax : BigDecimal`（非 null, `>= 0`） | `CreditDecisionDto`<br>・`withinLimit : boolean`<br>・`creditRemaining : BigDecimal`<br>・`exceededAmount : BigDecimal`（枠内時は `0`） | `MANDATORY`（既存 TX 必須） | ・得意先未存在/停止時は `BusinessRuleException("MSG-E011")` 送出。<br>・**与信超過時は例外を投げず** `withinLimit = false` と超過額を返却する（受注を「与信承認待ち」で保存する必要があるため！）。 |
| **`InventoryAllocationFacadeApi`<br>`#allocateForOrder`** | `StockAllocateCommand`<br>・`orderNo : String`（非 null）<br>・`warehouseCode : String`（非 null, 4桁）<br>・`items : List<StockLineItem>`（1〜50件） | `StockAllocateResultDto`<br>・`allFulfilled : boolean`<br>・`lineResults : List<LineAllocationDto>`（各行の引当成功数・不足数） | `MANDATORY`（既存 TX 必須） | ・内部で必ず `items` を **`productCode` 昇順にソート**してから `SELECT ... FOR UPDATE` を実行。<br>・有効在庫が注文数以上なら全数引当加算；一部不足明細がある場合、充足明細のみ引当または業務方針（本件：充足明細は引当ロックし不足明細は `shortageQty > 0` を返却）に従い `allFulfilled = false` を返す。ロック 3 秒超過時は `PessimisticLockTimeoutException` 送出。 |

#### （4）【避坑提醒】常见写法错误

- **把“与信限度額超過”设计成抛出 `RuntimeException`**：在 Spring `@Transactional` 中，被调用的 Service 一旦抛出未捕获的 `RuntimeException`，会将整个外层事务标记为 `rollbackOnly`！而本业务要求“与信超過時はロールバックして捨てるのではなく、受注ステータス `'10'`（与信承認待ち）として DB に保存する”（见 [02_bdd.md 4.6 イベント定義](./02_bdd.md#46-画面項目定義書画面イベント定義書bd-doc-07-bd-doc-08)），因此 `evaluateCredit()` 必须返回判断结果 `record` 而不是抛异常！

---

### 4.3 シーケンス図（受注登録：3 フロントエンド方式別対照）（DD-DOC-03）

#### （1）目的与缺省风险

《シーケンス図》沿时间轴从左到右揭示一次用户操作从前端触发、跨越网络与安全过滤器、在后端模块化单体内部协调多个模块与数据库锁、直到响应返回客户端更新画面的完整调用链。
由于本教材并行讲解 **React 18 + TypeScript**、**Spring MVC + Thymeleaf**、**Flutter Web** 三种前端假设（各前端内部细节详见 **[5.2 React](#52-假设前端用-react-18--typescript-做)**、**[5.3 Thymeleaf](#53-假设前端用-thymeleafspring-mvc-服务端渲染-ssr做)**、**[5.4 Flutter Web](#54-假设前端用-flutter-web-做)**），下面针对同一个核心业务场景 **「`SCR-ADM-003` 社内受注登録確定処理」** 分别绘制 **3 张独立完整的シーケンス図**，直观呈现三种架构在防重机制、参数校验与画面迁移时序上的本质区别。

#### （2）《シーケンス図集》目录构成表

| 図番号 | 対象シナリオ・技術仮説 | 重点確認ポイント |
| :--- | :--- | :--- |
| **図 4.3-A** | 社内受注確定（仮説 A：React 18 + TypeScript SPA） | Zod 即時検証 → `Idempotency-Key` 付与 REST POST → 単一 TX（与信＋在庫悲観ロック）→ Query キャッシュ無効化＋SPA 遷移 |
| **図 4.3-B** | 社内受注確定（仮説 B：Spring MVC + Thymeleaf SSR） | `OrderEditForm` POST → CSRF＆ワンタイムトークン検証 → 単一 TX（失敗時同一 View 再描画／成功時 Flash 格納＋`303 Redirect` PRG） |
| **図 4.3-C** | 社内受注確定（仮説 C：Flutter Web） | Shortcuts(`F12`) → Notifier/Bloc `Submitting` 状態発行 → Dio REST POST → 単一 TX → `go_router` パス遷移＆SnackBar 通知 |

#### （3）3 种前端方式別 受注登録シーケンス図（PlantUML 全 3 図）

##### ① 仮説 A：React 18 + TypeScript SPA 構成における受注登録シーケンス図

```plantuml
@startuml
title 図4.3-A：社内受注確定シーケンス図（仮説A：React 18 + TypeScript SPA ⇔ Spring Boot 4）
skinparam shadowing false
skinparam defaultFontSize 11

actor "営業担当" as User
participant "OrderEditPage\n(React Hook Form + Zod)" as ReactUI
participant "IdempotencyKeyFilter\n(Redis べき等検証)" as IdemFilter
participant "AdminOrderController\n(CLS-ORD-001)" as Ctrl
participant "OrderPlacementService\n(@Transactional)" as OrdSvc
participant "CreditCheckFacadeApi\n(erp-mod-billing)" as CreditApi
participant "InventoryAllocationFacadeApi\n(erp-mod-inventory)" as InvApi
database "Cloud SQL\n(PostgreSQL 17)" as DB

User -> ReactUI : 「受注を確定する(F12)」押下 → 確認OK
ReactUI -> ReactUI : Zod 単項目・重複行検証\n確定ボタン非活性化 & UUIDべき等キー生成
ReactUI -> IdemFilter : POST /api/v1/admin/orders\n(Header: Idempotency-Key, JSON Body)
IdemFilter -> IdemFilter : Redis SETNX で処理中ロック確保
IdemFilter -> Ctrl : リクエスト委譲 (@Valid Bean Validation)
Ctrl -> OrdSvc : placeOrder(PlaceOrderCommand)
activate OrdSvc #D6EAF8

OrdSvc -> DB : 得意先有効性・契約単価検証 & 受注番号採番
OrdSvc -> CreditApi : evaluateCredit(customerCode, totalInclTax)
CreditApi -> DB : 未消込売掛残＋未出荷受注残 集計SELECT
CreditApi --> OrdSvc : CreditDecisionDto(withinLimit=true)

OrdSvc -> InvApi : allocateForOrder(StockAllocateCommand)
InvApi -> InvApi : 明細を productCode 昇順ソート
InvApi -> DB : SELECT ... FROM inv.t_inventory_balance\nFOR UPDATE (lock_timeout=3s)
InvApi -> DB : UPDATE inv.t_inventory_balance SET allocated_qty = allocated_qty + ?
InvApi --> OrdSvc : StockAllocateResultDto(allFulfilled=true)

OrdSvc -> DB : INSERT ord.t_sales_order (status='20':引当済) & 明細一括INSERT
OrdSvc -> DB : INSERT cmn.t_audit_log (@AuditLog AOP)
OrdSvc --> Ctrl : OrderPlacedResult(orderNo, status='20')
deactivate OrdSvc

Ctrl --> IdemFilter : HTTP 201 Created (messageId="MSG-I001", orderNo)
IdemFilter -> IdemFilter : Redis に正常応答 JSON を24hキャッシュ保存
IdemFilter --> ReactUI : HTTP 201 JSON レスポンス
ReactUI -> ReactUI : queryClient.invalidateQueries(['admin','orders'])\nトースト MSG-I001 表示 & navigate('/admin/orders')
@enduml
```

##### ② 仮説 B：Spring MVC + Thymeleaf SSR 構成における受注登録シーケンス図

```plantuml
@startuml
title 図4.3-B：社内受注確定シーケンス図（仮説B：Spring MVC + Thymeleaf SSR ＋ PRG パターン）
skinparam shadowing false
skinparam defaultFontSize 11

actor "営業担当" as User
participant "ブラウザ\n(admin/order/edit.html)" as Browser
participant "Spring Security &\nTransactionTokenInterceptor" as SecToken
participant "AdminOrderMvcController\n(@Controller)" as MvcCtrl
participant "OrderPlacementService\n(@Transactional)" as OrdSvc
participant "CreditCheck / Inventory\nFacadeApis" as Facades
database "Cloud SQL (PG17) &\nMemorystore (Session)" as DB

User -> Browser : 「受注を確定する」押下 → 確認ダイアログOK
Browser -> Browser : JS で確定ボタン disabled 化\nlines[0..n] インデックス連番詰め
Browser -> SecToken : POST /admin/orders\n(Form URL-Encoded: _csrf, _txToken, OrderEditForm)
SecToken -> DB : Redis Session 内の _csrf & ワンタイム _txToken 消費検証
SecToken -> MvcCtrl : placeOrder(@Valid OrderEditForm, BindingResult, RedirectAttributes)

alt 単項目エラー または 業務相関エラー発生時
  MvcCtrl -> SecToken : 新規ワンタイム _txToken 再発行
  MvcCtrl --> Browser : HTTP 200 (edit.html 直接再レンダリング)\n※入力済50行明細と th:errors 赤字を完全保持！
else バリデーション通過時
  MvcCtrl -> OrdSvc : placeOrder(PlaceOrderCommand)
  activate OrdSvc #D6EAF8
  OrdSvc -> Facades : evaluateCredit() & allocateForOrder() (商品順FOR UPDATE)
  Facades -> DB : 与信集計 & 在庫排他引当更新
  OrdSvc -> DB : INSERT ord.t_sales_order & t_sales_order_line & t_audit_log
  OrdSvc --> MvcCtrl : OrderPlacedResult(orderNo, status='20')
  deactivate OrdSvc

  MvcCtrl -> DB : RedirectAttributes (Redis FlashMap) に MSG-I001 & orderNo 保存
  MvcCtrl --> Browser : HTTP 303 See Other (Location: /admin/orders) 【PRG】
  Browser -> MvcCtrl : GET /admin/orders
  MvcCtrl -> DB : FlashMap 取出＋受注一覧1頁目 SELECT
  MvcCtrl --> Browser : HTTP 200 (list.html 描画＋上部バナー MSG-I001 表示)\n※この後ブラウザF5更新を押してもGET再実行のみで二重受注ゼロ！
end
@enduml
```

##### ③ 仮説 C：Flutter Web 構成における受注登録シーケンス図

```plantuml
@startuml
title 図4.3-C：社内受注確定シーケンス図（仮説C：Flutter Web ⇔ Spring Boot 4 REST API）
skinparam shadowing false
skinparam defaultFontSize 11

actor "営業担当" as User
participant "OrderEditScreen\n(Flutter Widget / Shortcuts)" as FlWidget
participant "OrderEditNotifier / Bloc\n(State Management)" as FlState
participant "OrderRepository\n(Dio HTTP Client)" as FlRepo
participant "Spring Boot 4 API\n(IdempotencyFilter + Controller)" as ApiEntry
participant "OrderPlacementService &\nBilling/Inventory Facades" as BackendCore
database "Cloud SQL\n(PostgreSQL 17)" as DB

User -> FlWidget : キーボード F12 押下 (SubmitOrderIntent 発火)
FlWidget -> FlState : submitOrder() 呼び出し
FlState -> FlState : Dart フォーム単項目・重複SKU検証\nemit(OrderSubmitLoading) → ボタン非活性＆スピナー描画
FlState -> FlRepo : createOrder(PlaceOrderDto, uuidIdempotencyKey)
FlRepo -> ApiEntry : POST /api/v1/admin/orders (CORS Credential / Bearer + JSON)

ApiEntry -> BackendCore : べき等キー確保 → placeOrder(cmd) (@Transactional)
activate BackendCore #D6EAF8
BackendCore -> DB : 与信判定 → 商品順ソート在庫 FOR UPDATE 引当 → 受注＆監査ログ INSERT
BackendCore --> ApiEntry : OrderPlacedResult(orderNo, status='20')
deactivate BackendCore

alt HTTP 201 Created (正常確定)
  ApiEntry --> FlRepo : 201 JSON (OrderPlacedResponseDto)
  FlRepo --> FlState : Freezed 不変 DTO デシリアライズ返却
  FlState -> FlState : emit(OrderSubmitSuccess(orderNo, 'MSG-I001'))
  FlState --> FlWidget : ref.listen / BlocListener 検知\nSnackBar('MSG-I001') 表示 & context.go('/admin/orders')
else HTTP 422 / 409 (相関エラー・在庫競合)
  ApiEntry --> FlRepo : 422 ProblemDetail JSON (fieldErrors[])
  FlRepo --> FlState : ApiBusinessException(messageId, fieldErrors)
  FlState -> FlState : emit(OrderSubmitEditing(fieldErrors))\n※50行の TextEditingController 入力値を保持したまま該当セル赤枠再描画
end
@enduml
```

#### （4）【避坑提醒】常见写法错误

- **在受注登録事务（`@Transactional`）尚未コミット之前就同步调外部 SendGrid API 发邮件**：看清上方时序图，数据库事务内只做本地 Cloud SQL 的与信、库存、订单与审计表操作；像 `IF-004` 发送受付完了通知メール这类外部网络 I/O 必须挂在 `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` 上在事务提交成功后异步执行，防止邮件服务器卡顿 10 秒把数据库的库存行锁也死死占住 10 秒！

---

### 4.4 状態遷移図・状態遷移表（受注・出荷ライフサイクル詳細）（DD-DOC-04）

#### （1）目的与缺省风险

状态迁移图（図）直观展示合法路径，而 **《状態遷移表（二维矩阵）》** 则是详细设计防止遗漏非法操作的关键表格——它强制设计师把 **「N 种当前状态 × M 种触发事件」的每一个交叉格全部填满**！
**如果只画状态迁移图、不填状态迁移表**：程序员只写了合法路径，忘了拦截“当状态已经是 `30:出荷指示済` 时，顾客在另一个未刷新的浏览器标签页点下 `キャンセル` 按钮”，导致货物已经发出去了，订单却在系统里被取消并释放了库存！

#### （2）《状態遷移設計書》构成表

| 構成要素 | 記載内容 |
| :--- | :--- |
| **1. 状態遷移図（PlantUML）** | 受注ステータス `CD-001`（`'10'`〜`'90'`）の初期状態、遷移矢印、ガード条件、終端状態 |
| **2. 状態遷移表（完全網羅マトリクス）** | 縦軸＝現ステータス 6 種 × 横軸＝業務イベント 7 種の全 42 マスに対する「次状態・副作用処理」または「拒否エラー `MSG-*`」 |

#### （3）受注ステータス状態遷移図（PlantUML）与状態遷移表范本

##### ① 受注ステータス（`CD-001`）状態遷移図

```plantuml
@startuml
title NexaSales ERP 受注ステータス（CD-001）詳細状態遷移図
skinparam shadowing false
skinparam defaultFontSize 11

[*] --> S10 : 受注確定 [与信超過]
[*] --> S20 : 受注確定 [与信OK & 全明細引当完了]
[*] --> S25 : 受注確定 [与信OK & 一部/全明細在庫不足]

state "10: 与信承認待ち\n(在庫未引当)" as S10 #FCF3CF
state "20: 引当済（出荷待ち）\n(全明細在庫ロック済)" as S20 #D6EAF8
state "25: 欠品手配中\n(充足分のみロック・発注待ち)" as S25 #FADBD8
state "30: 出荷指示済\n(WMS連携済・変更取消不可)" as S30 #E8DAEF
state "40: 出荷完了（売上済）\n(実在庫減算・売上計上済)" as S40 #D4EFDF
state "90: キャンセル\n(引当解放済・無効終端)" as S90 #EAECEE

S10 --> S20 : 特認承認 [有効在庫充足]
S10 --> S25 : 特認承認 [在庫不足あり]
S10 --> S90 : 特認却下 / 注文取消

S25 --> S20 : 入荷検収に伴う残数自動引当完了
S25 --> S90 : 出荷指示前キャンセル (既引当分解放)

S20 --> S20 : 数量変更 [再引当充足]
S20 --> S90 : 出荷指示前キャンセル (全引当解放)
S20 --> S30 : WMS出荷指示API送信完了 (IF-002)

S30 --> S40 : WMS出荷実績受信 & 自動売上計上 (FR-SAL-001)

S40 --> [*] : 正常終端 (以降の返品・値引は売上赤黒伝票 FR-SAL-002 で処理)
S90 --> [*] : 取消終端
@enduml
```

##### ② 受注ステータス 状態遷移表（現状態 × イベント 二次元完全定義マトリクス）

> 表記：`→ 'XX'` ＝ 正常遷移後の次ステータス（括弧内は同時実行する副作用） ／ **`× (MSG-E***)`** ＝ 遷移禁止（`OrderStatusPolicy` が `BusinessRuleException` を送出して遮断）。

| 現ステータス ＼ 発生イベント | ① 特認承認<br>(`API-ORD-003`) | ② 特認却下<br>(`API-ORD-003`) | ③ 入荷再引当充足<br>(`FR-INV-003`) | ④ 数量変更保存<br>(`SCR-ADM-003`) | ⑤ 注文キャンセル<br>(`API-ORD-004`) | ⑥ WMS出荷指示送信<br>(`IF-002`) | ⑦ WMS出荷実績受信<br>(`IF-002`) |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **`'10'` 与信承認待ち** | **→ `'20'`** (充足時)<br>**→ `'25'`** (不足時) | **→ `'90'`**<br>(却下理由記録) | `× (対象外)` | **→ `'10'`**<br>(再計算・承認維持) | **→ `'90'`**<br>(引当なし即時取消) | `× (MSG-E031:`<br>`未承認出荷不可)` | `× (MSG-E032:`<br>`未指示実績異常)` |
| **`'20'` 引当済（出荷待ち）** | `× (MSG-E030:`<br>`承認不要状態)` | `× (MSG-E030)` | `× (引当完了済)` | **→ `'20'` / `'25'`**<br>(差分引当/解放) | **→ `'90'`**<br>(**全引当数を即時解放**) | **→ `'30'`**<br>(出荷指示レコード生成) | `× (MSG-E032)` |
| **`'25'` 欠品手配中** | `× (MSG-E030)` | `× (MSG-E030)` | **→ `'20'`** (全数充足)<br>**→ `'25'`** (一部残) | **→ `'20'` / `'25'`**<br>(差分再引当) | **→ `'90'`**<br>(**既引当分を即時解放**) | `× (MSG-E033:`<br>`欠品中出荷不可)` | `× (MSG-E032)` |
| **`'30'` 出荷指示済** | `× (MSG-E030)` | `× (MSG-E030)` | `× (対象外)` | **`× (MSG-E034:`**<br>**`出荷指示後変更不可)`** | **`× (MSG-E034:`**<br>**`出荷指示後取消不可)`** | `べき等スキップ`<br>(二重送信防止) | **→ `'40'`**<br>(実在庫減算＋売上起票) |
| **`'40'` 出荷完了（売上済）** | `× (MSG-E030)` | `× (MSG-E030)` | `× (対象外)` | **`× (MSG-E035:`**<br>**`赤黒処理案内)`** | **`× (MSG-E035:`**<br>**`赤黒返品案内)`** | `× (完了済)` | `べき等スキップ`<br>(二重売上防止) |
| **`'90'` キャンセル** | `× (MSG-E036)` | `× (MSG-E036)` | `× (対象外)` | `× (MSG-E036:`<br>`取消済操作不可)` | `べき等スキップ` | `× (MSG-E036)` | `× (重大不整合警告)` |

#### （4）【避坑提醒】常见写法错误

- **漏考虑外部 Webhook 重发时的终态幂等格**：注意上方表格第 `'30'` 行的 ⑥ 列和第 `'40'` 行的 ⑦ 列，当 WMS 因为没收到我方 HTTP 200 ACK 而重发同一条出荷実績报文时，此时订单已经是 `'40'（出荷完了）`，如果写成抛 `500` 异常会让 WMS 无限重试报警，必须设计成 **「べき等スキップ（同一出荷指示番号処理済なら正常 `200 OK` を返して何もしない）」**。

---

### 4.5 処理仕様書（IPO 形式・処理フロー）与ディシジョンテーブル（決定表）（DD-DOC-05, DD-DOC-06）

#### （1）目的与缺省风险

针对核心业务方法，日本 SIer 标准做法是组合使用 **《IPO（Input-Process-Output）処理仕様書》**（清晰定义输入、主干步骤、数据库与外部副作用输出）与 **《ディシジョンテーブル（決定表）》**（将多变量交叉条件用 `Y/N` 规则列穷举）。这两份表直接成为下一阶段 **[04_put.md](./04_put.md)** 编写 JUnit 参数化单元测试（`@ParameterizedTest`）的用例输入表！
**如果不用決定表而写大段自然语言段落**：遇到“是否与信超限 × 超限是否满 100 万 × 库存是否充足 × 是否特认角色”4 个条件组合，文字描述一定会漏掉某一种组合情况。

#### （2）《処理仕様・決定表》シート构成表

| Sheet 順 | 名称 | 記載内容 |
| :--- | :--- | :--- |
| **Sheet 1** | `IPO 処理仕様書` | 対象クラス・メソッド ID、トランザクション属性、Input 引数、Process ステップ（1〜8）、Output 戻り値・更新対象テーブル |
| **Sheet 2** | `処理フロー図（アクティビティ図）` | 複雑ループ・ロック取得・例外分岐の視覚フロー |
| **Sheet 3** | `ディシジョンテーブル（決定表）` | 条件部（Condition Stub/Entry `Y/N/-`）と動作部（Action Stub/Entry `●/-`）のマトリクス |

#### （3）IPO 処理仕様書・処理フロー図・ディシジョンテーブル实战填写范本

##### ① IPO 処理仕様書范本（対象：`CLS-ORD-003` `OrderPlacementService#placeOrder`）

| IPO 区分 | 詳細定義内容（`@Transactional(rollbackFor = Exception.class)`） |
| :--- | :--- |
| **Input（入力）** | `PlaceOrderCommand`：`orderChannelDiv` (`'01'`/`'02'`), `customerCode` (6桁), `deliveryBranchNo` (2桁), `orderDate`, `requestedDeliveryDate`, `warehouseCode` (4桁), `lines` (1〜50件: `productCode`, `orderQty`, `manualUnitPrice`), `actorId`, `actorRole` |
| **Process（処理概要）** | **Step 1（相関・マスタ検証）**：`CustomerFacadeApi` で得意先有効性・端数区分・納入先存在を検証；`requestedDeliveryDate < orderDate` なら `MSG-E015` 送出。<br>**Step 2（単価決定・税額計算）**：`ProductPriceFacadeApi` で `orderDate` 時点の有効契約単価を一括取得（営業課長以上の手動指定単価がある場合のみ上書き許可、一般営業や顧客経路での手動単価指定は無視/拒否）。`InvoiceTaxCalculator` で 10%/8% 別税抜計・見込税込合計を算出。<br>**Step 3（受注番号一意採番）**：採番部品 `SlipNumberGenerator.next("SO", orderDate)` で `SO-YYYYMMDD-NNNN` を発番。<br>**Step 4（与信＆在庫引当分岐）**：**下記ディシジョンテーブル `DT-ORD-001` の Rule 1〜6 に従い**、`CreditCheckFacadeApi` と `InventoryAllocationFacadeApi` を呼び出し初期ステータス・承認ルート・引当実行を制御する。<br>**Step 5（永続化＆監査証跡）**：`SalesOrderMapper` でヘッダ・明細を一括 `INSERT` し、`@AuditLog` で `TBL-CMN-001` へ記録。コミット完了後に `OrderPlacedDomainEvent` を発火（`IF-004` 非同期メール送信）。 |
| **Output（出力）** | ・戻り値：`OrderPlacedResult(orderNo, orderStatus, creditCheckDiv, messageId, warningParams)`<br>・DB 更新：`TBL-ORD-001` (`INSERT` 1件), `TBL-ORD-002` (`INSERT` 1〜50件), `TBL-INV-001` (`UPDATE` 引当加算 ※与信枠内時のみ), `TBL-CMN-001` (`INSERT` 1件) |

##### ② 処理フロー図（PlantUML）

```plantuml
@startuml
title CLS-ORD-003 OrderPlacementService#placeOrder 内部処理フロー図
skinparam shadowing false
skinparam defaultFontSize 11

start
:Step 1: 得意先・納入先有効性 & 納期相関チェック;
if (検証OKか？) then (いいえ)
  #FADBD8:BusinessRuleException 送出\n(MSG-E011 / MSG-E015 → HTTP 422);
  stop
endif

:Step 2: 期間有効契約単価解決 & InvoiceTaxCalculator 税率別金額算出;
:Step 3: 受注番号採番 (SO-YYYYMMDD-NNNN);
:Step 4a: CreditCheckFacadeApi.evaluateCredit() 実行;

if (withinLimit == true ? [与信限度額以内]) then (はい：与信OK)
  :Step 4b: 明細を productCode 昇順ソートし\nInventoryAllocationFacadeApi.allocateForOrder() 実行;
  if (allFulfilled == true ? [全明細在庫充足]) then (はい)
    :status = '20'(引当済)\ncreditDiv = '01'\nmsg = MSG-I001;
  else (いいえ：一部/全明細欠品)
    :status = '25'(欠品手配中)\ncreditDiv = '01'\nPurchaseAlertApi へ不足分通知登録;
  endif
else (いいえ：与信限度額超過)
  :在庫引当は実行せず保留 (売り止め保護)\nstatus = '10'(与信承認待ち), creditDiv = '02';
  if (exceededAmount >= 1,000,000 円 ?) then (100万円以上超過)
    :承認決裁ロール = 経理部長 (FINANCE_DIR) に設定;
  else (100万円未満超過)
    :承認決裁ロール = 営業課長 (SALES_MGR) に設定;
  endif
  :msg = MSG-W002 (顧客ポータル経由時は顧客向け受付案内文言へ変換);
endif

:Step 5: ord.t_sales_order & t_sales_order_line 一括 INSERT\n監査ログ記録 → トランザクション COMMIT;
:AFTER_COMMIT: 受付メール / 承認依頼通知 非同期送信;
stop
@enduml
```

##### ③ ディシジョンテーブル（決定表 `DT-ORD-001`：受注確定・与信・在庫引当・承認ルーティング判定）

> 記号：`Y`＝はい（True）、`N`＝いいえ（False）、`-`＝無関係（Don't Care）、`●`＝当該アクションを実行する。**（注意：この 6 列がそのまま `04_put.md` 単体テストの必須 6 ケースになる！）**

| 区分 | No | 条件 / 動作項目 | Rule 1 | Rule 2 | Rule 3 | Rule 4 | Rule 5 | Rule 6 |
| :--- | :---: | :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **条件部**<br>(Condition) | C1 | 注文経路が「社内管理画面（`'02'`）」であるか？（`N`＝顧客ポータル `'01'`） | `Y` | `Y` | `N` | `N` | `Y` | `N` |
| | C2 | `与信残高 >= 今回受注税込金額`（与信枠内）であるか？ | `Y` | `Y` | `Y` | `Y` | **`N`** | **`N`** |
| | C3 | 与信超過額が **`1,000,000 円` 以上** であるか？ | `-` | `-` | `-` | `-` | `N` / `Y`（※閾値分岐） | `N` / `Y`（※閾値分岐） |
| | C4 | 全受注明細の `有効在庫数 >= 注文数量`（在庫充足）であるか？ | **`Y`** | **`N`** | **`Y`** | **`N`** | `-` | `-` |
| **動作部**<br>(Action) | A1 | `InventoryAllocationFacadeApi` で有効在庫を排他引当ロックする | **●** | **●**（充足分のみ） | **●** | **●**（充足分のみ） | —（未引当保留） | —（未引当保留） |
| | A2 | 購買部門向け欠品発注アラート（`w_purchase_alert`）を生成する | — | **●** | — | **●** | — | — |
| | A3 | 受注ステータス（`CD-001`）設定値 | **`'20'`（引当済）** | **`'25'`（欠品手配）** | **`'20'`（引当済）** | **`'25'`（欠品手配）** | **`'10'`（承認待ち）** | **`'10'`（承認待ち）** |
| | A4 | 与信判定区分（`CD-002`）設定値 | `'01'`（自動OK） | `'01'`（自動OK） | `'01'`（自動OK） | `'01'`（自動OK） | `'02'`（承認待ち） | `'02'`（承認待ち） |
| | A5 | 承認依頼通知先（超過 `<100万`＝営業課長、`>=100万`＝経理部長） | — | — | — | — | **●**（金額別決裁者） | **●**（金額別決裁者＋担当営業） |
| | A6 | クライアント返却メッセージ（顧客画面には社内与信額を秘匿！） | `MSG-I001` | `MSG-I002`（手配案内） | `MSG-I001` | `MSG-I002` | **`MSG-W002`（超過額表示）** | **`MSG-I003`（担当確認中として受付）** |

#### （4）【避坑提醒】常见写法错误

- **決定表で境界値（`1,000,000 円` ちょうど）が `>` なのか `>=` なのか曖昧にする**：如上表 C3 明确写死 **`>= 1,000,000 円` 归经理部长审批、`< 1,000,000 円（即 999,999 円以下）` 归营业课长审批**（与 [01_rdd.md RV-RD-001](./01_rdd.md#04-全系列通用的日企工程文档管理规矩全-6-阶段共通) 完全一致），一分钱都不能含糊！

---

### 4.6 物理テーブル定義書・インデックス設計・PostgreSQL DDL（DD-DOC-07, DD-DOC-08）

#### （1）目的与缺省风险

本组交付物承接 [02_bdd.md 4.10 論理 DB 設計](./02_bdd.md#410-論理-er-図テーブル一覧テーブル定義書論理crud-図コード定義書bd-doc-13bd-doc-16)，将逻辑字段精确落地为 **PostgreSQL 17 的物理数据类型、数据库级 `CHECK` 防脏数据约束、符合实际检索 SQL 最左前缀原则的複合/部分インデックス（Partial Index），以及由 Flyway 自动版本化管理的标准 `.sql` DDL 脚本**。
**如果不做物理索引与 `CHECK` 约束设计**：1）逻辑表写了“実在庫数 >= 0”，没加物理 `CHECK (physical_qty >= 0)` 兜底，万一某处批处理写出 Bug 就会把库存扣成负数而不报错；2）复合检索画面上线半年数据突破 50 万行后，因缺少复合索引触发全表扫描（`Seq Scan`），导致 Cloud SQL CPU 使用率持续达到 100%。

#### （2）物理 DB 詳細設計 Sheet 与 DDL 文件构成表

| Sheet / ファイル | 名称 | 記載・収録内容 |
| :--- | :--- | :--- |
| **Sheet 1〜15** | `物理テーブル定義書（全15表）` | スキーマ名、物理テーブル名、物理カラム名、PostgreSQL 17 厳密型、`NOT NULL`、`DEFAULT`、`CHECK` 制約式、物理コメント |
| **Sheet 16** | `インデックス設計書` | インデックス物理名、対象表、構成カラムと昇順/降順、種別（Unique / B-Tree 複合 / 部分インデックス）、利用する `SQL-*` ID |
| **`db/migration/*.sql`** | `Flyway バージョン管理 DDL` | `V1_01__create_schemas.sql`、`V1_02__create_mst_tables.sql`、`V1_03__create_ord_inv_tables.sql` 等環境共通実行スクリプト |

#### （3）物理テーブル定義書・インデックス設計表・Flyway DDL スクリプト范本

##### ① 物理テーブル定義書（対象：`ord.t_sales_order` ＆ `inv.t_inventory_balance`）

| 物理スキーマ.表名 | 列順 | 物理カラム名 | 論理名 | PostgreSQL 17 物理型 | NOT NULL | DEFAULT 値 | 物理制約（PK / UNIQUE / CHECK） |
| :--- | :---: | :--- | :--- | :--- | :---: | :--- | :--- |
| `ord.t_sales_order` | 01 | `order_no` | 受注番号 | `VARCHAR(16)` | **○** | — | `PK_t_sales_order` |
| `ord.t_sales_order` | 02 | `order_channel_div` | 注文経路区分 | `CHAR(2)` | **○** | `'01'` | `CHECK (order_channel_div IN ('01','02'))` |
| `ord.t_sales_order` | 03 | `customer_code` | 得意先コード | `VARCHAR(6)` | **○** | — | 論理参照（`mst.m_customer`） |
| `ord.t_sales_order` | 04 | `delivery_branch_no` | 納入先枝番 | `CHAR(2)` | **○** | `'01'` | — |
| `ord.t_sales_order` | 05 | `order_date` | 受注日 | `DATE` | **○** | — | — |
| `ord.t_sales_order` | 06 | `requested_delivery_date` | 希望納期 | `DATE` | **○** | — | `CHK_ord_delivery_date CHECK (requested_delivery_date >= order_date)` |
| `ord.t_sales_order` | 07 | `warehouse_code` | 出荷倉庫コード | `VARCHAR(4)` | **○** | — | — |
| `ord.t_sales_order` | 08 | `order_status` | 受注ステータス | `CHAR(2)` | **○** | `'10'` | `CHECK (order_status IN ('10','20','25','30','40','90'))` |
| `ord.t_sales_order` | 09 | `credit_check_div` | 与信判定区分 | `CHAR(2)` | **○** | — | `CHECK (credit_check_div IN ('01','02','03','09'))` |
| `ord.t_sales_order` | 10 | `total_amount_excl_tax` | 税抜合計金額 | `NUMERIC(15, 0)` | **○** | `0` | `CHECK (total_amount_excl_tax >= 0)` |
| `ord.t_sales_order` | 11 | `total_amount_incl_tax` | 税込合計金額 | `NUMERIC(15, 0)` | **○** | `0` | `CHECK (total_amount_incl_tax >= 0)` |
| `ord.t_sales_order` | 12〜16 | `created_at` / `by`, `updated_at` / `by`, `version` | 共通監査 5 列 | `TIMESTAMPTZ` / `VARCHAR(32)` / `BIGINT` | **○** | `CURRENT_TIMESTAMP` / `0` | `version >= 0`（楽観ロック用） |
| `inv.t_inventory_balance` | 01〜02 | `warehouse_code`, `product_code` | 倉庫・商品コード | `VARCHAR(4)`, `VARCHAR(20)` | **○** | — | `PK_t_inventory_balance (warehouse_code, product_code)` |
| `inv.t_inventory_balance` | 03〜05 | `physical_qty`, `allocated_qty`, `defective_qty` | 実在庫・引当・不良数 | `NUMERIC(10, 0)` × 3 列 | **○** | `0` | **`CHK_inv_non_negative CHECK (physical_qty >= 0 AND allocated_qty >= 0 AND defective_qty >= 0)`** |

##### ② インデックス設計書（PostgreSQL B-Tree 複合・部分インデックス范本）

| インデックス物理名 | 対象テーブル | インデックス種別 | 構成カラム（左からの順序とソート順） | 条件句（Partial Index） | 設計根拠（高速化する対象 `SQL-*` と画面） |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `idx_sales_order_cust_date` | `ord.t_sales_order` | B-Tree 複合 | `(customer_code ASC, order_date DESC, order_no DESC)` | なし | `SQL-ORD-001`：顧客ポータル注文履歴（`SCR-CUS-004`）および社内得意先別検索の Index Scan 保証 |
| `idx_sales_order_date_status` | `ord.t_sales_order` | B-Tree 複合 | `(order_date DESC, order_status ASC)` | なし | `SQL-ORD-002`：社内受注一覧（`SCR-ADM-002`）の期間＋ステータス絞り込み高速化 |
| **`idx_sales_order_credit_wait`** | `ord.t_sales_order` | **部分インデックス** | `(created_at ASC)` | **`WHERE order_status = '10'`** | `SQL-ORD-005`：全 27 万件中わずか数十件しかない「与信承認待ち（`'10'`）」審査画面（`SCR-ADM-005`）を極小サイズで瞬時抽出 |
| `idx_contract_price_lookup` | `mst.m_contract_price` | B-Tree 複合 | `(customer_code ASC, product_code ASC, valid_from DESC, valid_to ASC)` | なし | `SQL-MST-004`：受注確定時の期間有効契約単価（`valid_from <= ? AND valid_to >= ?`）一括解決 |
| `idx_monthly_inv_unpaid` | `bil.t_monthly_invoice` | 部分インデックス | `(customer_code ASC, closing_date ASC)` | `WHERE (total_invoice_amount > paid_amount)` | 与信残高計算および入金消込画面（`SCR-ADM-022`）での未消込請求書のみの高速集計 |

##### ③ Flyway マイグレーション DDL スクリプト范本（`V1_03__create_ord_and_inv_tables.sql`）

```sql
-- 【Flyway V1_03】受注スキーマおよび在庫スキーマ主要テーブル定義（PostgreSQL 17）
CREATE SCHEMA IF NOT EXISTS ord;
CREATE SCHEMA IF NOT EXISTS inv;

CREATE TABLE ord.t_sales_order (
    order_no                VARCHAR(16)     NOT NULL,
    order_channel_div       CHAR(2)         NOT NULL DEFAULT '01',
    customer_code           VARCHAR(6)      NOT NULL,
    delivery_branch_no      CHAR(2)         NOT NULL DEFAULT '01',
    order_date              DATE            NOT NULL,
    requested_delivery_date DATE            NOT NULL,
    warehouse_code          VARCHAR(4)      NOT NULL,
    order_status            CHAR(2)         NOT NULL DEFAULT '10',
    credit_check_div        CHAR(2)         NOT NULL,
    total_amount_excl_tax   NUMERIC(15, 0)  NOT NULL DEFAULT 0,
    total_amount_incl_tax   NUMERIC(15, 0)  NOT NULL DEFAULT 0,
    created_at              TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by              VARCHAR(32)     NOT NULL,
    updated_at              TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by              VARCHAR(32)     NOT NULL,
    version                 BIGINT          NOT NULL DEFAULT 0,
    CONSTRAINT pk_t_sales_order PRIMARY KEY (order_no),
    CONSTRAINT chk_ord_channel CHECK (order_channel_div IN ('01', '02')),
    CONSTRAINT chk_ord_delivery_date CHECK (requested_delivery_date >= order_date),
    CONSTRAINT chk_ord_status CHECK (order_status IN ('10', '20', '25', '30', '40', '90')),
    CONSTRAINT chk_ord_credit_div CHECK (credit_check_div IN ('01', '02', '03', '09')),
    CONSTRAINT chk_ord_amounts CHECK (total_amount_excl_tax >= 0 AND total_amount_incl_tax >= 0)
);

CREATE INDEX idx_sales_order_cust_date ON ord.t_sales_order (customer_code ASC, order_date DESC, order_no DESC);
CREATE INDEX idx_sales_order_credit_wait ON ord.t_sales_order (created_at ASC) WHERE order_status = '10';

CREATE TABLE inv.t_inventory_balance (
    warehouse_code VARCHAR(4)     NOT NULL,
    product_code   VARCHAR(20)    NOT NULL,
    physical_qty   NUMERIC(10, 0) NOT NULL DEFAULT 0,
    allocated_qty  NUMERIC(10, 0) NOT NULL DEFAULT 0,
    defective_qty  NUMERIC(10, 0) NOT NULL DEFAULT 0,
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by     VARCHAR(32)    NOT NULL,
    updated_at     TIMESTAMPTZ    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by     VARCHAR(32)    NOT NULL,
    version        BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT pk_t_inventory_balance PRIMARY KEY (warehouse_code, product_code),
    CONSTRAINT chk_inv_non_negative CHECK (physical_qty >= 0 AND allocated_qty >= 0 AND defective_qty >= 0)
);
```

#### （4）【避坑提醒】常见写法错误

- **复合索引列顺序写反导致索引完全失效**：例如查询条件总是 `WHERE customer_code = ? AND order_date >= ?`，如果把日期范围列 `order_date` 放在复合索引第 1 列、等值高区分度列 `customer_code` 放第 2 列，B-Tree 索引效率会大幅退化。等值过滤列在前、范围/排序列在后是铁律。

---

### 4.7 SQL 定義書（MyBatis Mapper 詳細）与排他制御詳細設計（DD-DOC-09, DD-DOC-10）

#### （1）目的与缺省风险

采用 MyBatis 3 的最大价值就是对 SQL 拥有 100% 精确控制权。詳細設計阶段必须产出 **《SQL 定義書》**（禁止程序员在 Java `for` 循环里单条查库引发 N+1 问题，禁止违规使用 `${}` 拼接引发 SQL 注入）以及 **《排他制御詳細設計書》**（定死数据库锁等待超时秒数、多行锁排序规则与并发冲突异常转换）。
**如果不写 SQL 与排他详细设计**：程序员在 50 行订单明细循环里写 50 次 `SELECT ... FOR UPDATE`，不仅产生 50 次 Cloud SQL 网络往返，而且一旦未排序就会在高并发下单时每天报出十几次 `DeadlockDetectedException`。

#### （2）《SQL 定義・排他制御詳細設計書》构成表

| 章 / Sheet | 名称 | 記載内容 |
| :--- | :--- | :--- |
| **Sheet 1** | `MyBatis Mapper SQL 一覧表` | `SQL-*` ID、所属 Mapper クラス、メソッド名、対象表、バインド変数、利用インデックス、N+1 対策、ロック方式 |
| **Sheet 2** | `重要 SQL 実装テンプレート` | 動的複合検索、一括 `IN` 句 `FOR UPDATE` 悲観ロック、バッチ一括 `INSERT`、`version` 楽観ロック `UPDATE` の標準 XML 記述 |
| **第 3 章** | `排他制御詳細仕様` | 悲観ロック待機上限（`lock_timeout`）、ソート規約、楽観ロック更新件数 `0` 件判定、リトライ可否マトリクス |

#### （3）SQL 定義表・MyBatis 標準 SQL 仕様・排他制御詳細表范本

##### ① MyBatis Mapper SQL 一覧定義表（代表抜粋）

| SQL ID | Mapper クラス・メソッド名 | 操作 | 対象物理テーブル | 性能・N+1 回避・ロック設計仕様 | 利用インデックス |
| :--- | :--- | :---: | :--- | :--- | :--- |
| **`SQL-ORD-002`** | `SalesOrderMapper#searchOrders` | `SELECT` | `ord.t_sales_order` | `<where>` 動的検索（前方一致は `LIKE #{prefix} \|\| '%'` でインデックス有効化）、必須 `LIMIT #{limit} OFFSET #{offset}` | `idx_sales_order_date_status` |
| **`SQL-ORD-003`** | `SalesOrderMapper#insertLinesBatch` | `INSERT` | `ord.t_sales_order_line` | `<foreach>` マルチバリュー一括 `INSERT`（最大 50 明細を **1 回の SQL 往復** で登録、ループ単発 INSERT 禁止） | `pk_t_sales_order_line` |
| **`SQL-ORD-004`** | `SalesOrderMapper#updateStatusOptimistic` | `UPDATE` | `ord.t_sales_order` | `WHERE order_no = #{orderNo} AND version = #{expectedVersion}` で `version = version + 1`。戻り値 `0` 件時は `OptimisticLockConflictException` 送出 | `pk_t_sales_order` |
| **`SQL-INV-001`** | `InventoryBalanceMapper#lockBalancesForUpdate` | `SELECT FOR UPDATE` | `inv.t_inventory_balance` | トランザクション内で `SET LOCAL lock_timeout = '3s'` 実行後、ソート済商品リストを `IN` 句＋`ORDER BY product_code ASC FOR UPDATE` で **1 発一括行ロック取得** | `pk_t_inventory_balance` |

##### ② MyBatis Mapper XML 詳細仕様范本（悲観ロック `SQL-INV-001` ＆ 楽観ロック `SQL-ORD-004`）

```xml
<!-- SQL-INV-001: デッドロック完全防止のため product_code 昇順で一括悲観ロックを取得する -->
<select id="lockBalancesForUpdate" resultType="jp.co.nexasales.erp.inventory.internal.domain.InventoryBalanceEntity">
  SELECT warehouse_code,
         product_code,
         physical_qty,
         allocated_qty,
         defective_qty,
         version
    FROM inv.t_inventory_balance
   WHERE warehouse_code = #{warehouseCode}
     AND product_code IN
     <foreach item="code" collection="sortedProductCodes" open="(" separator="," close=")">
       #{code}
     </foreach>
   ORDER BY product_code ASC
   FOR UPDATE
</select>

<!-- SQL-ORD-004: 楽観ロック付きステータス更新（更新件数 0 件を Service 層で競合検知） -->
<update id="updateStatusOptimistic">
  UPDATE ord.t_sales_order
     SET order_status = #{newStatus},
         updated_at   = CURRENT_TIMESTAMP,
         updated_by   = #{actorId},
         version      = version + 1
   WHERE order_no = #{orderNo}
     AND version  = #{expectedVersion}
</update>
```

##### ③ 排他制御詳細設計マトリクス

| 排他パターン | 適用業務・テーブル | ロック取得タイミング・粒度 | 待機タイムアウト設定 | 競合・タイムアウト発生時の内部処理とユーザー応答 |
| :--- | :--- | :--- | :--- | :--- |
| **1. 楽観ロック**<br>(`version` 比較) | マスタ編集、受注変更/取消、与信特認決裁、入金消込 | 画面初期表示時に `version` を取得し、保存 `UPDATE` 実行瞬間のみ比較 | 待機なし（即時判定） | 更新件数 `0` 件 → トランザクションをロールバックし `OptimisticLockConflictException`（HTTP `409` / `MSG-E021`）を返却 |
| **2. 悲観ロック**<br>(`FOR UPDATE`) | 有効在庫引当・解放・入荷加算（`inv.t_inventory_balance`） | Service 層で対象 `(warehouse_code, product_code)` を昇順ソートし `SELECT FOR UPDATE` | **`SET LOCAL lock_timeout = '3000ms'`**（3秒上限） | 3 秒以内に先行 TX がコミットすれば直列処理継続；3 秒超過時は `55P03` 例外を捕捉し HTTP `409`（一時混雑再試行案内）を返してスレッド枯渇を防止 |
| **3. バッチ二重起動排他** | 日次・月次バッチ（`BAT-001`〜`004`） | ジョブ開始時に Spring Batch メタ表＋PostgreSQL `pg_try_advisory_lock(jobHash)` | `NOWAIT`（即時失敗） | 既に同一ジョブが実行中の場合は待機せず終了コード `8`（二重起動拒否エラーログ出力）で即座に終了 |

#### （4）【避坑提醒】常见写法错误

- **只写 `SELECT ... FOR UPDATE` 而不设 `SET LOCAL lock_timeout`**：PostgreSQL 默认锁等待时间是**无限期**！如果某个慢事务卡住了热门轴承商品的行锁，后续并发点进来的 200 个请求线程会全部挂起在连接池上，10 秒内耗尽整个 Cloud Run 集群的处理线程导致服务无响应。`SET LOCAL lock_timeout = '3000ms'`（仅对当前事务生效，事务结束自动清零）是生产级高并发保护的关键细节。

---

### 4.8 画面内部コンポーネント設計・画面イベント処理詳細・画面 API 項目マッピング表（DD-DOC-11, DD-DOC-12）

#### （1）目的与缺省风险

在 [02_bdd.md 4.5〜4.6 画面基本設計](./02_bdd.md#45-画面一覧確定版画面遷移図画面レイアウトワイヤーフレームbd-doc-05-bd-doc-06) 定下外部画面契约后，詳細設計必须将复杂画面拆解为**可复用、局部重绘边界清晰的前端组件树**，并编写 **《画面 ⇔ API ⇔ DTO ⇔ DB 1:1 項目マッピング表》** 把前端变量名、JSON 属性名、Java `record` 字段名和数据库物理列名彻底对齐（React / Thymeleaf / Flutter Web 三种前端组件代码结构的差异化写法详见 **[5.2 React](#52-假设前端用-react-18--typescript-做)**、**[5.3 Thymeleaf](#53-假设前端用-thymeleafspring-mvc-服务端渲染-ssr做)**、**[5.4 Flutter Web](#54-假设前端用-flutter-web-做)** 及 **[5.5 对比总表](#55-三种前端方案在詳細設計阶段的对比学习产出物写法差异对照表)**）。
**如果不写項目マッピング表**：前端传了 `"requestedDeliveryDate": "2026/10/18"`（斜杠格式），后端 Jackson 默认只认 ISO `"2026-10-18"`（横杠格式），一联调全报 `400 JSON parse error`；或者前端数字框清空时传了 `""` 空字符串，后端 `Integer` 反序列化失败。

#### （2）《画面内部・マッピング詳細設計書》Sheet 构成表

| Sheet 順 | 名称 | 記載内容 |
| :--- | :--- | :--- |
| **Sheet 1** | `コンポーネント分割・状態責務表` | 画面内の親コンテナ・子部品の分割、保持 State、Props 受け渡し、不要な全体再レンダリング防止境界 |
| **Sheet 2** | `クライアントイベント内部処理詳細` | 前処理（トリム・半角変換）、単項目検証、通信中ロック、応答後のフォーカス移動・エラースクロール仕様 |
| **Sheet 3** | `画面 ⇔ API ⇔ DTO ⇔ DB 項目マッピング表` | 全フィールドの物理名対応、JSON シリアライズ書式、空文字/`null` 変換規約、丸め計算責務 |

#### （3）コンポーネント分割表 ＆ 画面⇔API⇔DTO⇔DB 1:1 項目マッピング表范本

##### ① 画面内部コンポーネント分割設計表（対象：`SCR-ADM-003` 社内受注登録・明細編集画面）

| 部品 ID | コンポーネント論理名 | 責務と保持・参照する状態 | 再レンダリング最適化・制御ルール |
| :--- | :--- | :--- | :--- |
| **`CMP-ADM003-00`** | `OrderEditPage`（画面ルートコンテナ） | 初期データ取得、フォーム全体コンテキスト統括、未保存離脱ブロッカー、確定送信統制 | 子明細 1 行の数量入力時にページ全体が再構築されないようフォーム購読を局所化する |
| **`CMP-ADM003-01`** | `OrderHeaderSection`（受注ヘッダ枠） | 得意先選択・納入先プルダウン・希望納期・出荷倉庫・現在与信残高表示 | 得意先変更イベント発火時のみ納入先候補と与信残高を再取得 |
| **`CMP-ADM003-02`** | `OrderLineGrid`（50行受注明細テーブル） | 行追加（`F8`）・行削除・Excel TSV 貼付パース・各行コンポーネント `OrderLineRow` の配列描画 | 各 `OrderLineRow` をメモ化（分離）し、1 行目の数量入力時は当該行とフッタ合計のみ再計算 |
| **`CMP-ADM003-03`** | `TaxSummaryFooter`（インボイス税率別試算枠） | 明細配列の `(qty, unitPrice, taxRateDiv)` 変化を購読し、10% / 8% 別税抜計と消費税見込を即時算出 | クライアント計算ロジックはバックエンド `InvoiceTaxCalculator` と完全同一の丸め式を適用 |
| **`CMP-ADM003-04`** | `CustomerProductSearchModal`（検索モーダル） | `SCR-ADM-004` 共通検索ダイアログ（`F4` 起動、キーワードページング検索、選択値コールバック返却） | 非表示時はアンマウントまたは遅延ロードし初期描画コストをゼロにする |

##### ② 画面 ⇔ API JSON / Form ⇔ Java DTO ⇔ DB 物理カラム 1:1 項目マッピング表（抜粋）

| 画面物理項目 ID | フロント内部型 | API JSON パス（または MVC Form パス） | JSON / 通信書式規約 | バックエンド Java `record` 型 | DB 物理テーブル.カラム名 | 空値・前処理・型変換詳細ルール |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `customerCode` | `string` | `$.customerCode` | `"C00128"` | `String` (`@Pattern("^[A-Z0-9]{6}$")`) | `ord.t_sales_order.customer_code` | 前後空白トリム＋全角英数→半角大文字正規化後に送信 |
| `requestedDeliveryDate` | `Date / string` | `$.requestedDeliveryDate` | **`"YYYY-MM-DD"`（ISO-8601 固定）** | `LocalDate` (`@NotNull`) | `ord.t_sales_order.requested_delivery_date` | 画面表示は `YYYY/MM/DD` だが、**API 通信電文は必ずハイフン区切り ISO 書式に統一** |
| `customerPoNo` | `string` | `$.customerPoNo` | `"PO-99812-A"` または `null` | `String` (`@Size(max=30)`) | `ord.t_sales_order.customer_po_no` | 未入力（空文字 `""`）の場合は送信または DTO 変換時に **`null` へ統一正規化** |
| `lines[].productCode` | `string` | `$.lines[i].productCode` | `"PRD-BRG-6204"` | `String` (`@NotBlank`) | `ord.t_sales_order_line.product_code` | 空行は送信前に除外し、`line_no` はサーバー側で `1` からの連番を採番付与 |
| `lines[].orderQty` | `number / int` | `$.lines[i].orderQty` | `500`（数値型、文字列不可） | `int` (`@Min(1) @Max(999999)`) | `ord.t_sales_order_line.order_qty` | 画面カンマ表示を除去した純粋整数としてシリアライズ |
| `lines[].unitPrice` | `number / int` | `$.lines[i].unitPrice` | `1200`（円単位整数） | `BigDecimal` (`scale=0`) | `ord.t_sales_order_line.unit_price` | 一般営業ロール時はフロント送信値を信用せずサーバー側マスタ単価で強制上書き |

#### （4）【避坑提醒】常见写法错误

- **后端直接信任前端传上来的 `unitPrice（单价）` 或 `totalAmount（合计金额）` 直接入库**：前端实时计算的金额仅用于界面预览！后端 `OrderPlacementService` 必须只信 `productCode` 和 `orderQty`（一般营业员与顾客门户一律由后端重查 `m_contract_price` 取单价并由后端 `InvoiceTaxCalculator` 重算总额），彻底封死篡改 HTTP 请求包实现“1 日元买轴承”的漏洞！

---

### 4.9 帳票詳細設計書（JasperReports テンプレート・改ページ・端数印字制御）（DD-DOC-13）

#### （1）目的与缺省风险

承接 [02_bdd.md 4.7 帳票基本設計](./02_bdd.md#47-帳票一覧帳票レイアウト帳票項目定義書bd-doc-09)，帳票詳細設計需锁定 JasperReports `.jrxml` 模板的**精确 Band 像素高度、Java 数据源 DTO 字段映射、满页不吐空白页的补白行数计算式、以及 PDF 字体内嵌（Font Extension）参数**。
**如果不设计空行补白逻辑**：一张只有 2 行明细的发票下面空荡荡没有表格竖线，或者刚好 15 行明细时把页脚挤到第 2 页变成一张只有签名栏的废页。

#### （2）《帳票詳細設計書》构成表

| 節順 | タイトル | 記載内容 |
| :--- | :--- | :--- |
| **1** | テンプレート Band 構成・ピクセル座標定義 | A4 縦（`595×842 pt`、余白上下左右 `28 pt`）、各 Band の高さ・出力条件式（`printWhenExpression`） |
| **2** | パラメータ（`Parameters`）＆ 明細データソース（`Fields`）定義 | Java `InvoiceReportDto` から Jasper へ渡す全フィールドの物理名・Java 型・`null` 時デフォルト式 |
| **3** | 改ページ・固定罫線ダミー行補完ロジック | 1 頁目 15 行・2 頁目以降 25 行ちょうどに揃えるためのダミー空行生成式とフォント埋め込み設定 |

#### （3）JasperReports テンプレート詳細仕様表范本（対象：`RPT-004` `tax_invoice_a4v.jrxml`）

| Jasper Band / 設定要素 | 高さ（pt） | 出力条件式（`printWhenExpression`） | 内部制御・データバインド詳細仕様 |
| :--- | :---: | :--- | :--- |
| **Font Extension 設定** | — | 常時有効 | `fonts.xml` で `IPAexGothic`（`.ttf`）をクラスパスバンドルし **`pdfEncoding="Identity-H"` かつ `isPdfEmbedded="true"`** を強制（閲覧 PC 環境による文字化け完全防止） |
| **`PageHeader` Band** | `75 pt` | 全ページ出力 | タイトル「御請求書」、請求番号 `$P{INVOICE_NO}`、登録番号 `"登録番号: " + $P{INVOICE_REG_NO}`、ページ番号 `$V{PAGE_NUMBER}` / 総頁数（`evaluationTime="Report"`） |
| **`Title`（1頁目鏡部）** | `165 pt` | `$V{PAGE_NUMBER} == 1` | 窓付き封筒宛名枠（社名 22 字超時は動的フォントサイズ `8pt` 切替）、前回繰越〜今回税込御請求額サマリ表、**10% / 8% インボイス税率別対価・消費税内訳枠** |
| **`ColumnHeader` Band** | `22 pt` | 全ページ出力 | 明細表見出し（売上日・伝票番号・品名/規格・数量・単価・税抜金額） |
| **`Detail` Band** | `20 pt`（2段時 `34 pt`） | 明細＋空罫線行分ループ | ・実データ行（`isDummy == false`）：赤伝（`redBlackDiv == '1'`）時は金額を `"▲" + NumberFormat.format(abs(amount))` で印字、8% 品は品名末尾 `" ※"` 連結。<br>・**空罫線補完**：Java 側 DataSource 生成時に総行数が `15`（複数頁時は `15 + 25×N`）の倍数になるよう `isDummy = true` の空レコードを末尾パディングし、常に美しい固定枠表を描画＆満行時の空白次頁発生をゼロにする。 |
| **`PageFooter` Band** | `45 pt` | 全ページ出力 | 振込先銀行口座情報、軽減税率 `※` 注記文言 |

#### （4）【避坑提醒】常见写法错误

- **忘记给总页数变量设置 `evaluationTime="Report"`**：在 JasperReports 中，如果不把 `1 / N ページ` 右侧的 `N` 的求值时机设为 `Report`（整份报表渲染完回填），印出来的第 1 页会错误地显示成 `1 / 1 ページ`、第 2 页显示成 `2 / 2 ページ`！

---

### 4.10 バッチ詳細設計書（Chunk/Restart 制御）与ジョブ定義書（DD-DOC-14, DD-DOC-15）

#### （1）目的与缺省风险

承接 [02_bdd.md 4.8 バッチ基本設計](./02_bdd.md#48-バッチ一覧確定版ジョブフロージョブネット図bd-doc-10)，詳細設計必须把每一个 Spring Batch 作业拆解到具体的 **`Step`、`ItemReader`、`ItemProcessor`、`ItemWriter` クラス責務、コミット境界、リスタート時の断点状態変数（`ExecutionContext`）、以及 Cloud Run Jobs 起動 CLI 終了コード制御**。
**如果不设计リスタート与べき等保護**：`BAT-004` 月次請求締めが 1,500 社中 1,000 社処理した時点で Cloud SQL 一時メンテナンス瞬断に遭遇した際、どこまで終わったか分からず手作業で DB を消してやり直す羽目になる。

#### （2）《バッチ詳細・ジョブ定義書》构成表

| 節 / 表 | タイトル | 記載内容 |
| :--- | :--- | :--- |
| **1** | Spring Batch Step・Chunk 内部クラス設計表 | 各 Step の Reader（カーソル/ページング方式）、Processor（集計・税計算）、Writer（DB 更新＋GCS PDF 書込）、コミット単位 |
| **2** | リスタート・べき等・スキップ制御仕様 | `ExecutionContext` 保存キー、既処理スキップ条件、一時通信エラー時の Step 内リトライ回数 |
| **3** | ジョブ定義書（Cloud Run Jobs 起動契約） | コンテナ起動引数、パラメータ検証、Advisory Lock 二重起動防止、終了コード（`0/4/8`）返却マッピング |

#### （3）バッチ内部詳細設計表 ＆ ジョブ定義表范本（対象：`BAT-004` `monthlyInvoiceCloseJob`）

##### ① `BAT-004` 月次請求締め・適格請求書 PDF 一括生成ジョブ 内部詳細設計表

| 構成要素 | 物理クラス名・方式 | 詳細処理アルゴリズムとリスタート・べき等保証仕様 |
| :--- | :--- | :--- |
| **Job 全体制御** | `MonthlyInvoiceCloseJobConfig` | `JobExecutionListener` 冒頭で `pg_try_advisory_lock(hashtext('BAT-004-' \|\| yearMonth \|\| closingDiv))` を取得。取得失敗時は二重起動とみなし即座に終了コード `8` で異常終了。 |
| **`ItemReader`** | `UnbilledCustomerCursorReader`<br>(`MyBatisCursorItemReader`) | 指定 `closingDiv`（`'20'` または `'99'`）かつ対象締日以前の **`invoice_no IS NULL`（未請求）売上伝票を 1 件以上持つ得意先コード一覧** を `customer_code ASC` 順でストリーミング読込（未請求売上が 0 件＝既に前実行で締め完了済の得意先は SQL 条件により自動的に除外されるため、リスタート時の二重請求が構造的に発生しない！）。 |
| **`ItemProcessor`** | `MonthlyInvoiceCalculateProcessor` | 対象得意先 1 社分の未請求売上明細を一括取得し、共通部品 `InvoiceTaxCalculator` を呼び出して **10% 対象税抜計・10% 消費税・8% 対象税抜計・8% 消費税**（各税率 1 回のみ得意先端数区分丸め）および前回繰越残高を合算、請求番号 `INV-YYYYMM-NNNN` を発番し JasperReports で PDF バイト列をメモリ生成する。 |
| **`ItemWriter`** | `MonthlyInvoicePersistAndPdfWriter` | **コミット単位：`chunk(1)`（得意先 1 社ごとに独立トランザクション確定）**。<br>① GCS バケット `gs://nexasales-docs-prod/invoices/{YYYYMM}/{invoiceNo}.pdf` へ PDF をアップロード（同一名再アップロード冪等、完了後に WORM 保持適用）；<br>② `bil.t_monthly_invoice` へ請求ヘッダ `INSERT`；<br>③ 対象 `bil.t_sales_slip` の `invoice_no` 列を一括 `UPDATE` して締め確定ロック；<br>④ 公開通知メール送信キュー表へ登録。GCS 書き込み成功後に DB コミットするため、DB コミット失敗時は次回リスタートで安全に上書き再生成される。 |
| **Step リトライ設定** | `FaultTolerantStepBuilder` | GCS API 一時 `503` や一時 DB ロックタイムアウト（`TransientDataAccessException`）に対してのみ、1 社あたり最大 **3 回（待機 2 秒）自動リトライ** を行う。業務データ不整合例外はスキップせず即座に Step を `FAILED` 停止させる。 |

##### ② ジョブ定義書（Cloud Run Jobs 実行契約范本）

| 定義項目 | `BAT-004` 設定確定値 |
| :--- | :--- |
| **Cloud Run Job リソース名** | `erp-batch-monthly-invoice`（イメージ：`asia-northeast1-docker.pkg.dev/.../erp-app-batch@sha256:...`） |
| **起動コマンド＆引数形式** | `java -XX:MaxRAMPercentage=75.0 -Duser.timezone=Asia/Tokyo -jar app.jar --spring.batch.job.name=monthlyInvoiceCloseJob yearMonth=202610 closingDiv=99` |
| **終了コード（Exit Code）変換規約** | `ExitCodeMapper` により OS 終了コードへ変換：全件正常完了＝**`0`** ／ 対象データ 0 件等の業務警告付完了＝**`4`** ／ 引数不正・二重起動・Step `FAILED` 異常停止＝**`8`**（Cloud Workflows が `!= 0` を検知し `MON-005` 重大発報） |

#### （4）【避坑提醒】常见写法错误

- **在 Spring Batch 的 `Chunk` 模式下使用普通 `OFFSET / LIMIT` 分页 Reader 一边读一边把被读数据的 `invoice_no` 从 `NULL` 改成非 `NULL`**：第 1 页处理完 100 条并把 `invoice_no` 填上后，原本的第 101〜200 条数据自动前移变成了新的第 1〜100 条，下一页用 `OFFSET 100` 去读就会**直接漏掉整整一半的客户没开账单**！遇到“边读边改查询过滤条件列”的批处理，必须使用数据库游标（`MyBatisCursorItemReader`）或始终固定 `OFFSET 0` キーセットページング（`WHERE customer_code > #{lastProcessedCode}`）！

---

### 4.11 外部インターフェース詳細設計書（項目級編集・文字コード・ゼロ埋め・リトライ制御）（DD-DOC-16）

#### （1）目的与缺省风险

在 [02_bdd.md 4.9 外部 IF 基本設計](./02_bdd.md#49-外部インターフェース一覧外部-if-定義書内部-rest-api-一覧bd-doc-11-bd-doc-12) 与对向系统签完报文契约后，詳細設計必须把**每一个字节的格式化算法（左补零、右补空格、双引号转义、`UTF-8` 转 `MS932` 遇到生僻字时的替换字典与兜底字符）、以及外部 API 挂掉时的事务外隔离队列表（Transactional Outbox）**写到毫无歧义。
**如果不写字符转换兜底与转义细节**：商品名里出现了一个双引号 `"`（如 `2" 鋼管パイプ`）直接把 CSV 列结构截断错位；或者客户收货人姓氏包含 `UTF-8` 专有汉字，转 `MS932` 时 Java 默认输出半角问号 `?` 或直接抛 `UnmappableCharacterException` 导致整批采购 EDI 崩溃。

#### （2）《外部 IF 詳細設計書》构成表

| 節順 | タイトル | 記載内容 |
| :--- | :--- | :--- |
| **1** | 文字コード変換・外字代替・CSV エスケープ共通仕様 | `UTF-8（BOMなし）` および `MS932` エンコーダ設定、外字変換マップ、RFC 4180 ダブルクォート二重化エスケープ規約 |
| **2** | 電文項目別物理フォーマット変換定義 | ゼロ埋め（Zero-pad）、符号位置、小数切捨、日付書式変換、半角/全角パディングの項目単位変換式 |
| **3** | 外部 API 非同期 Outbox 隔離・指数バックオフ再送設計 | `IF-002` WMS / `IF-004` SendGrid 送信失敗時の DB Outbox 状態遷移、サーキットブレーカ閾値、手動再送トリガー |

#### （3）電文物理編集規則表 ＆ Outbox リトライ詳細設計表范本

##### ① ファイル連携（`IF-001` 会計 CSV ＆ `IF-003` 仕入先 EDI CSV）項目編集・文字コード詳細表

| 対象 IF | 対象項目 | 内部 Java 型 | 出力物理書式・パディング・エスケープ厳密仕様 | 境界値・異常文字入力時の変換結果例 |
| :--- | :--- | :--- | :--- | :--- |
| **`IF-003`**<br>(EDI `MS932`) | 明細行番号 | `int` (`1`〜`50`) | **3 桁固定・左ゼロ埋め**（`String.format("%03d", lineNo)`）、囲み文字なし | `1` → `001`、`50` → `050` |
| **`IF-003`**<br>(EDI `MS932`) | 品名・納入先住所 | `String` (UTF-8) | ① 事前外字辞書置換（例：`髙`→`高`、`﨑`→`崎`）；<br>② `Charset.forName("MS932").newEncoder().onUnmappableCharacter(CodingErrorAction.REPLACE).replaceWith("〓".getBytes("MS932"))` で変換不能文字を全角ゲタ `〓` へ安全置換；<br>③ 文字列中の `"` は `""` へエスケープした上で両端を `"..."` で囲む；<br>④ 改行文字（`\r`, `\n`）が含まれる場合は半角スペース 1 文字へ置換。 | `2" 特殊髙圧弁` → `"2"" 特殊高圧弁"`<br>未登録絵文字混入時 → `"〓"`（例外停止させない） |
| **`IF-001`**<br>(会計 `UTF-8`) | 税抜金額（赤黒対応） | `BigDecimal` | `PlainString` 出力（指数表記禁止・カンマなし・囲みなし）。通常黒伝は符号なし正整数、取消赤伝は先頭半角マイナス `-` 付与。ファイル先頭に **`0xEF 0xBB 0xBF`（BOM）を絶対に出力しない**。 | 黒伝 `600000` → `600000`<br>赤伝 `-12000` → `-12000` |

##### ② `IF-002` WMS 出荷指示 REST API 送信・リトライ・Outbox 隔離詳細表

| 制御段階 | 内部クラス・テーブル | 詳細動作パラメータと状態遷移 |
| :--- | :--- | :--- |
| **1. Outbox 記録** | `inv.t_wms_outbox` | 出荷指示作成トランザクション内で `status = 'PENDING'`, `retry_count = 0`, `idempotency_key = shipment_no` として同一 DB に確実保存。 |
| **2. 即時送信＆リトライ** | `WmsRestClientAdapter` | Spring `RestClient`（接続タイムアウト `3,000ms`、読取タイムアウト `10,000ms`）。HTTP `200/201` で `status = 'SENT'` 更新。タイムアウトまたは HTTP `429 / 502 / 503 / 504` 時は **`2s → 4s → 8s` の指数バックオフで最大 3 回試行**。 |
| **3. 障害隔離・自動回復** | `WmsOutboxRetryScheduler` | 3 回失敗時はオンライン画面スレッドを解放し `status = 'RETRY_WAIT'`, `next_retry_at = +5分` として保存（Resilience4j サーキットブレーカ：直近 10 件中 50% 失敗で 60 秒 Open）。バックグラウンドジョブが 5 分おきに再送し、通算 10 回失敗で `status = 'DEAD_LETTER'` へ遷移させ `MON-006` 重大アラート発報。 |

#### （4）【避坑提醒】常见写法错误

- **用 `BigDecimal#toString()` 直接输出大额或科学计数法构造的数值**：在 Java 中某些途径构造的 `BigDecimal` 调用 `toString()` 可能输出 `"1.2E+7"` 科学计数法字符串，外部会计 CSV 导入瞬间报错！金额转字符串必须一律强制调用 **`BigDecimal#toPlainString()`**！

---

### 4.12 共通部品詳細設計書（税額計算・採番・監査 AOP・べき等フィルタ）（DD-DOC-17）

#### （1）目的与缺省风险

在 20 人团队并行编码前，必须把全模块共用的核心逻辑抽入 `erp-common` 并编写严密的《共通部品詳細設計書》（要求单测 C1 分支覆盖率必须达到 **100%**）。
**如果不抽共通部品**：受注模块、売上模块、月次請求バッチ三个程序员各自写一套インボイス消费税四舍五入代码，只要有一个人用错了 `BigDecimal` 舍入模式，画面预览税额与月底正式发票税额就会不一致。

#### （2）《共通部品詳細設計書》构成表

| 部品 ID | 物理クラス名 | 提供機能概要 |
| :--- | :--- | :--- |
| **`CMP-CMN-01`** | `InvoiceTaxCalculator` | インボイス制度準拠の税率（10% / 8%）別税抜合算（赤伝マイナス相殺対応）および得意先端数区分（切捨/四捨五入/切上）1 回丸め計算 |
| **`CMP-CMN-02`** | `SlipNumberGenerator` | 伝票種別（`SO`/`PO`/`SHP`/`SL`/`INV`）＋業務日付ごとの連番採番（日次/月次リセット・並行無欠番/一意保証） |
| **`CMP-CMN-03`** | `AuditLogAspect`（`@AuditLog`） | 業務更新メソッドの実行前後で操作者・IP・対象主キー・変更前後差分サマリを `cmn.t_audit_log` へ記録する AOP 切面 |
| **`CMP-CMN-04`** | `IdempotencyKeyFilter` | Memorystore Redis を用いた `Idempotency-Key` ヘッダ検証・同時二重リクエスト遮断・正常レスポンスキャッシュ再生 |

#### （3）全社共通部品 メソッド詳細仕様一覧表范本

| 部品クラス・メソッドシグネチャ | 入力引数と事前制約 | 内部アルゴリズム詳細（境界値・負数赤伝ルール） | 戻り値・例外仕様 |
| :--- | :--- | :--- | :--- |
| **`InvoiceTaxCalculator`<br>`#calculate(List<TaxableLine> lines, TaxRoundingMode mode)`** | ・`lines`：各行 `(netAmount: BigDecimal, taxRateDiv: TaxRateDiv[RATE_10/RATE_08])`<br>・`mode`：`CD-003`（`'1'`=`DOWN`, `'2'`=`HALF_UP`, `'3'`=`UP`） | 1. 税率区分ごとに `netAmount` をすべて合算する（赤伝マイナス行が含まれ合計が負数になる場合も符号を維持）；<br>2. **各税率の税抜合計額に対して 1 回のみ** `netTotal.multiply(rate).setScale(0, mode.toJavaRoundingMode())` を実行（負数時の `DOWN` は絶対値方向への切捨＝0 方向への丸め `RoundingMode.DOWN` に統一）；<br>3. 明細 0 件時は全額 `0` を返却。 | `InvoiceTaxSummary` (`record`: `taxable10`, `tax10`, `taxable08`, `tax08`, `totalExclTax`, `totalInclTax`) |
| **`SlipNumberGenerator`<br>`#nextDaily(SlipPrefix prefix, LocalDate bizDate)`** | ・`prefix`：`SO`, `SHP`, `SL` 等<br>・`bizDate`：業務日付（非 null） | `cmn.t_sequence_counter (prefix, period_key)` に対し `INSERT ... ON CONFLICT (prefix, period_key) DO UPDATE SET last_seq = t_sequence_counter.last_seq + 1 RETURNING last_seq` を独立短時間 TX（`REQUIRES_NEW`）で原子実行し、4 桁超（10,000 件目以降）は桁自動拡張で採番停止を防止。 | `"SO-20261015-0042"` 形式文字列 |
| **`IdempotencyKeyFilter`<br>`#doFilterInternal(...)`** | HTTP `POST` かつ対象 `/api/v1/**/orders`, `/purchases` パスの `Idempotency-Key` ヘッダ（UUID 形式、36文字） | 1. ヘッダ欠落時は `400 Bad Request`；<br>2. Redis `SET idem:{actorId}:{key} "IN_PROGRESS" NX EX 60` を実行。失敗かつ既存値が `"IN_PROGRESS"` なら同時連打と判定し HTTP `409` 返却；既存値が完了 JSON ならコントローラを実行せずキャッシュ済ステータス＆JSON を即時再生返却；<br>3. 業務処理が `4xx/5xx` 失敗した場合は Redis キーを `DEL` 削除しユーザーの修正再送信を許可する。 | HTTP レスポンス通過またはキャッシュ再生 |

#### （4）【避坑提醒】常见写法错误

- **`IdempotencyKeyFilter` 在业务校验失败（`400/422`）时也把错误结果锁死在 Redis 里不删 Key**：如果用户第一次点提交因为漏填了交货期收到 `400`，前端如果复用同一个幂等键或没删处理锁，用户补填完再点提交就会一直报 `409`！必须在 `4xx / 5xx` 异常时自动释放 `IN_PROGRESS` 锁（或在前端每次收到 `4xx` 后重新生成新 UUID）。

---

### 4.13 例外詳細設計書与ログ出力詳細定義書（構造化 JSON・マスキング規約）（DD-DOC-18, DD-DOC-19）

#### （1）目的与缺省风险

本组文档承接 [02_bdd.md 4.11 エラーハンドリング方針](./02_bdd.md#411-共通仕様書-1メッセージ一覧入力チェック方針エラーハンドリング方針bd-doc-17a) 与 [4.14 運用監視](./02_bdd.md#414-運用基本設計書監視バックアップジョブ運用保守体制bd-doc-19)，定死 Java 自定义异常继承树、全局异常处理器返回给前端的精确 JSON Schema，以及输出到 **GCP Cloud Logging** 的结构化 JSON 日志字段与敏感数据自动脱敏规则。
**如果不定死日志脱敏规则**：一旦某次登录失败或外部接口报错把请求体原样 `log.info("req={}", req)` 打进 Cloud Logging，客户的明文密码、OAuth Secret 和银行账号就会永久泄露在日志中心，严重违反安全合规。

#### （2）《例外・ログ詳細設計書》构成表

| 章番号 | タイトル | 記載内容 |
| :--- | :--- | :--- |
| **第 1 章** | カスタム例外クラス階層と保持属性定義 | `ErpBaseException` 基底クラスと 5 つの具象例外、`GlobalExceptionHandler` による RFC 9457 拡張 JSON 変換仕様 |
| **第 2 章** | Cloud Logging 構造化 JSON ログフォーマット定義 | Logback JSON エンコーダ出力項目（`severity`, `traceId`, `messageId`, `actorId`, `elapsedMs`）とログレベル基準 |
| **第 3 章** | 個人情報・機密情報ログマスキング規約 | 出力禁止・マスク対象キー名リストと自動置換フォーマット |

#### （3）カスタム例外変換詳細表 ＆ 構造化 JSON ログ・マスキング定義表范本

##### ① カスタム例外クラス階層 ＆ HTTP エラーレスポンス変換表

| Java 例外クラス名（すべて `RuntimeException` 継承） | 保持プロパティ | HTTP コード | ログレベル | 返却 JSON（`ErpErrorResponse`）マッピング仕様 |
| :--- | :--- | :---: | :---: | :--- |
| **`MethodArgumentNotValidException`**（Spring 標準） | `BindingResult` | `400` | `INFO` | `messageId = "MSG-E001"` 等、`fieldErrors[]` に全違反項目の `{field, messageId, message}` を格納 |
| **`BusinessRuleException`** | `messageId`, `args[]`, `targetField` | `422` | `INFO` | メッセージリソースから文言解決し、`targetField` 指定時は `fieldErrors[]` にも格納して該当入力欄を赤枠化 |
| **`ResourceNotFoundException`** | `resourceType`, `identifier` | `404` | `INFO` | `messageId = "MSG-E009"`（顧客テナント越境アクセス時も存在有無を推測させないため同一 `404` を返却） |
| **`OptimisticLockConflictException`** | `tableName`, `targetKey` | `409` | `WARN` | `messageId = "MSG-E021"`、画面再読込案内 |
| **`PessimisticLockTimeoutException`** | `warehouseCode`, `productCode` | `409` | `WARN` | `messageId = "MSG-E022"`（在庫引当集中による一時待機超過・再試行案内） |
| **`ExternalIntegrationException`** | `ifId` (`IF-002`等), `cause` | `503` | **`ERROR`** | 外部通信障害ログ＋`MON-006` 監視検知用 `ifId` タグ出力 |
| **`Exception`（未想定致命例外）** | スタックトレース全般 | `500` | **`ERROR`** | クライアントには **`MSG-E999` と `traceId` のみ** を返却（SQL 文やクラス名等の内部情報は一切 JSON に含めない！） |

##### ② Cloud Logging 構造化 JSON ログ項目 ＆ マスキング詳細定義表

| JSON キー名 | 型 | 出力内容・GCP 連携仕様 | マスキング・セキュリティ制御規則 |
| :--- | :--- | :--- | :--- |
| `timestamp` | String | ISO-8601 JST ミリ秒精度（`2026-10-15T10:23:45.123+09:00`） | — |
| `severity` | String | `INFO` / `WARN`→`WARNING` / `ERROR`（Cloud Logging 標準重大度へ自動認識マッピング） | `MON-002` 等メトリクスフィルタ条件キー |
| `logging.googleapis.com/trace` | String | `projects/{projectId}/traces/{traceId}`（ALB〜Cloud Run リクエストログと 1 クリック紐付け） | 全エラー応答 JSON の `traceId` と一致 |
| `actorId` / `customerCode` | String | 操作中社員 ID または得意先ユーザー ID（未ログイン時は `"ANONYMOUS"`） | 監査追跡用 |
| `messageId` / `eventCode` | String | 業務メッセージ ID またはバッチイベント ID（例：`BAT004_START`, `BAT004_END`） | ログベースアラート抽出キー |
| `payloadSummary` | Object | リクエスト主要業務キー（`orderNo` 等） | **マスキング強制対象**：キー名が `password`, `newPassword`, `token`, `authorization`, `apiKey`, `secret` に一致する場合は無条件で `"***MASKED***"` へ置換；電話番号・メールアドレス・銀行口座番号は末尾 4 桁以外を `*` マスクする共通 Serializer を適用 |

#### （4）【避坑提醒】常见写法错误

- **Java `record` DTO にパスワード項目を持たせたまま自動生成 `toString()` をログに出す**：Java `record` の標準 `toString()` は全コンポーネント値を平文出力してしまう！パスワードや API 鍵を含む認証系 `record`（`LoginRequest` 等）では、**必ず `toString()` をオーバーライドして `password='***'` を返すよう共通規約で強制する**こと。

---

### 4.14 インフラ詳細設計書・GCP パラメータシート（Terraform 変数確定値）（DD-DOC-20）

#### （1）目的与缺省风险

承接 [02_bdd.md 4.13 インフラ基本設計書](./02_bdd.md#413-インフラ基本設計書gcp-ネットワークサーバーサイジングbd-doc-18)，到了詳細設計阶段，基盤团队必须交付日本 SIer インフラ工程的核心成果物——**《GCP パラメータシート（全設定値確定表）》**，把每一个云资源的每一个开关、超时秒数、数据库内核 Flag、WAF 规则编号在 `dev` / `stg` / `prod` 三套环境的具体数值精确到个位数，并与 Terraform `variables.tf` / `*.tfvars` 建立 1:1 映射（Terraform 模块结构设计详见本文 **[5.7 基盤・インフラ](#57-基盤インフラgcp-パラメータシート確定と-terraform-詳細設計)**）。
**如果不写パラメータシート直接手写 Terraform**：漏配 Cloud SQL 的 `deadlock_timeout` 或 `log_min_duration_statement` 慢查询日志阈值，生产出性能瓶颈时连慢 SQL 日志都没留下。

#### （2）《インフラ詳細・パラメータシート》Excel Sheet 构成表

| Sheet 順 | Sheet 名称 | 記載対象 |
| :--- | :--- | :--- |
| **Sheet 1** | `GCP プロジェクト・有効化 API・IAM 一覧` | Project ID、有効化 API、サービスアカウント×IAM ロール厳密対応表 |
| **Sheet 2** | `VPC・サブネット・Cloud NAT・Cloud Armor 設定値` | CIDR、固定 IP 名称、WAF 優先度別ルール（SQLi/XSS/レート制限/管理拠点 IP リスト） |
| **Sheet 3** | `Cloud Run / Cloud Run Jobs / Scheduler 設定値` | CPU/メモリ、同時実行数、Startup/Liveness Probe、VPC Egress、環境変数・Secret マウントパス |
| **Sheet 4** | `Cloud SQL (PostgreSQL 17) ＆ Memorystore 設定値` | マシンタイプ、HA 構成、バックアップ時刻、**Database Flags（`postgresql.conf` 相当パラメータ）** |

#### （3）GCP 環境別確定パラメータシート范本（主要抜粋）

| パラメータ ID | 対象サービス | 設定項目名（GCP / DB Flag） | Terraform 変数・属性名 | `dev` 確定値 | `stg` 確定値 | `prod`（本番）確定値 | 設定根拠・設計意図 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **`PRM-RUN-01`** | Cloud Run (`web`) | CPU / メモリ上限 / CPU 割当 | `cpu` / `memory` / `cpu_idle` | `1` / `1Gi` / `true` | `2` / `2Gi` / `false` | **`2` / `4Gi` / `false`（常時割当）** | 非同期メール等リクエスト応答直後のバックグラウンド処理完遂保証 |
| **`PRM-RUN-02`** | Cloud Run (`web`) | インスタンス最小 / 最大 / 同時数 | `min` / `max` / `concurrency` | `0` / `3` / `80` | `1` / `10` / `80` | **`2` / `20` / `80`** | コールドスタート排除＆ピーク秒間 40 req 耐性 |
| **`PRM-RUN-03`** | Cloud Run (`web`) | Startup / Liveness Probe | `http_get.path` / `period_seconds` | `/actuator/health/liveness` (`10s`) | 同左 | **`/actuator/health/liveness` (`10s`, 失敗閾値 `3`)** | ハングアップしたコンテナの自動再起動切離し |
| **`PRM-SQL-01`** | Cloud SQL (PG17) | 可用性タイプ / マシン層 | `availability_type` / `tier` | `ZONAL` / `db-custom-2-8192` | `REGIONAL` / `db-custom-4-16384` | **`REGIONAL`（HA） / `db-custom-4-32768`** | 東京マルチゾーン同期冗長化（RPO=0） |
| **`PRM-SQL-02`** | Cloud SQL Flag | 最大接続数 / タイムゾーン | `max_connections` / `timezone` | `100` / `Asia/Tokyo` | `200` / `Asia/Tokyo` | **`300` / `Asia/Tokyo`** | Web 最大200＋Batch 最大30＋管理予備70 整合 |
| **`PRM-SQL-03`** | Cloud SQL Flag | スロークエリ記録閾値 / デッドロック検知 | `log_min_duration_statement` / `deadlock_timeout` | `500` (ms) / `1000` (ms) | `1000` (ms) / `1000` (ms) | **`1000` (1秒超SQL全記録) / `1000` (ms)** | 1 秒超の遅延 SQL を Cloud Logging へ自動出力しボトルネック特定 |
| **`PRM-RDS-01`** | Memorystore | Tier / メモリ削除ポリシー | `tier` / `maxmemory-policy` | `BASIC` (`1GB`) / `volatile-lru` | `STANDARD_HA` (`2GB`) / `volatile-lru` | **`STANDARD_HA` (`4GB`) / `volatile-lru`** | TTL 付きマスタキャッシュから優先解放しセッション消失を保護 |
| **`PRM-WAF-01`** | Cloud Armor | `/admin/**` 拠点 IP 制限ルール | `security_policy` (`priority=100`) | 開発拠点 IP のみ `allow` | 開発＋顧客検証 IP `allow` | **本社・4営業所・3倉庫固定 IP のみ `allow`、他は `deny(403)`** | 社内管理画面への外部公衆網からの不正到達をエッジで完全遮断 |

#### （4）【避坑提醒】常见写法错误

- **Cloud Run の `cpu_idle`（CPU スロットリング）をデフォルト `true`（リクエスト処理中のみ CPU 割当）のままにして `@Async` 非同期メール送信を使う**：`cpu_idle=true` だとコントローラが HTTP `201` を返した瞬間にコンテナの CPU がほぼゼロに絞られ、`AFTER_COMMIT` の非同期メール送信（`IF-004`）がタイムアウト失敗する！バックグラウンド非同期タスクを持つ本番 Cloud Run では上表 `PRM-RUN-01` の通り `cpu_idle=false`（CPU 常時割当）にするか、Cloud Tasks / PubSub へ逃がす設計が必須である。

---

### 4.15 運用手順書（初稿：監視初動・バッチリラン・PITR 復旧・切り戻し手順）（DD-DOC-21）

#### （1）目的与缺省风险

在 [02_bdd.md 4.14 運用基本設計書](./02_bdd.md#414-運用基本設計書監視バックアップジョブ運用保守体制bd-doc-19) 定下运维方针后，詳細設計阶段必须产出 **《運用手順書（初稿 / Runbook）》**，写出**具体可执行、带真实参数占位符的 `gcloud` 命令和画面确认步骤**，以便在后续 [05_sit.md](./05_sit.md) 的障害テスト与 [06_uat.md](./06_uat.md) 的 OT（運用テスト）中由真实运维人员逐行实操演练并修订定稿（CI/CD 联动详见 **[5.8 CI/CD・運用保守](#58-cicd運用保守運用手順書初稿とパイプライン詳細設計)**）。
**如果拖到上线前一天才赶写運用手順書**：未经测试环境实操检验的恢复命令里只要写错一个参数，线上事故抢修时就会发生二次人为破坏。

#### （2）《運用手順書（初稿）》章节目次表

| 手順番号 | 手順タイトル | 想定利用者・利用場面 |
| :--- | :--- | :--- |
| **RUN-01** | アラート受信時の一次切り分け手順（Cloud Logging `traceId` 追跡） | 保守一次当番（`MON-001〜006` 発報時） |
| **RUN-02** | 夜間・月次バッチ（`BAT-001〜004`）異常終了時の原因確認＆リラン実行手順 | 運用オペレータ・保守 SE（`MON-005` 検知時） |
| **RUN-03** | 本番リリース直後の異常検知に伴う Cloud Run 旧リビジョン即時切り戻し手順 | リリース責任者（デプロイ後 `5xx` 急増時） |
| **RUN-04** | Cloud SQL フェイルオーバー確認および PITR（時点指定リストア）復旧手順 | 基盤保守リード（重大データ破損・DR 訓練時） |

#### （3）標準オペレーション手順表（初稿代表 2 シナリオ范本）

| シナリオ ID | ステップ | 実行作業・具体的コマンド（`prod` 実行例） | 期待結果・次ステップ判定条件 |
| :--- | :---: | :--- | :--- |
| **`RUN-02`**<br>`BAT-002` 会計仕訳バッチ SFTP 失敗時の再送リラン | **Step 1** | Cloud Logging で `resource.type="cloud_run_job" AND labels."run.googleapis.com/job_name"="erp-batch-daily-acc" AND severity>=ERROR` を検索し、DB 抽出失敗か SFTP 接続失敗かを特定する。 | `SFTP connection timeout` 等通信系エラーの場合は `resendOnly=true`、DB 系エラーの場合は `resendOnly=false` を選択 |
| | **Step 2** | 対向会計 SFTP サーバーの復旧を情シス経由で確認後、以下の手動リランコマンドを実行する：<br>`gcloud run jobs execute erp-batch-daily-acc --region=asia-northeast1 --project=nexasales-prod --args="--spring.batch.job.name=dailyAccountingCsvJob,targetDate=20261015,resendOnly=true" --wait` | コマンド終了コード `0`、および Cloud Logging に `ACC_JOURNAL_20261015_*.end uploaded` が出力されること |
| **`RUN-03`**<br>Cloud Run Web 本番即時切り戻し（1分以内） | **Step 1** | 直近稼働していた正常旧リビジョン名を確認する：<br>`gcloud run revisions list --service=erp-app-web --region=asia-northeast1 --project=nexasales-prod --limit=3` | 前回 `100%` 稼働していた正常リビジョン名（例：`erp-app-web-00041-abc`）を控える |
| | **Step 2** | トラフィック `100%` を旧正常リビジョンへ即時切り戻す：<br>`gcloud run services update-traffic erp-app-web --region=asia-northeast1 --project=nexasales-prod --to-revisions=erp-app-web-00041-abc=100` | 30 秒以内に `/portal/health` が `200 OK` に戻り、`MON-002` の `5xx` エラー発生が `0` に収束することを Monitoring で確認 |

#### （4）【避坑提醒】常见写法错误

- **手順書に「旧バージョンへ戻す」とだけ書いて具体的な `gcloud` コマンドや前提条件（DB マイグレーションの後方互換性）を書かない**：緊急切り戻しを 1 分で成立させるには、Flyway DDL 変更も必ず **Expand-and-Contract（新リリースで既存カラムをいきなり `DROP` せず旧リビジョンでも動く後方互換 DDL にする）** とセットで設計しておく必要がある。

---

### 4.16 単体テスト計画書・UT 標準観点表与 RTM 詳細設計更新版（DD-DOC-22, DD-DOC-23）

#### （1）目的与缺省风险

对应 V 字模型底部水平虚线，詳細設計完成前必须制定 **《単体テスト計画書・UT 標準観点表》**，统一规定下一阶段 **[04_put.md](./04_put.md)** 全员写单元测试时的**分层测试工具、Mock 边界、C0/C1 覆盖率达标线以及同値分割/境界値分析的标准必测清单**，并将全部 `CLS-*` / `SQL-*` / `DT-*` 绑入 **《RTM 詳細設計更新版》**。
**如果不定 UT 標準観点表**：程序员为了凑覆盖率只写 1 条正常系“ハッピーパス”单测，完全不测 `0`、`null`、`999,999 円 vs 1,000,000 円` 边界和乐观锁更新 `0` 件异常，把大量低级 Bug 漏到 SIT 阶段。

#### （2）《単体テスト計画書》标准章节目次表

| 章番号 | 章タイトル | 記載内容 |
| :--- | :--- | :--- |
| **第 1 章** | 単体テストの目的・対象範囲とレイヤ別方針 | Domain/共通部品、Application Service、MyBatis Mapper、Web Controller、フロントエンド部品、Python ツールの各検証方式 |
| **第 2 章** | テスト設計技法と標準 UT 観点チェックリスト | 同値分割、境界値分析、ディシジョンテーブル網羅、状態遷移表（禁止遷移含む）網羅、異常系・排他競合観点 |
| **第 3 章** | カバレッジ基準（C0 / C1）と品質メトリクス | レイヤ別の命令網羅（C0）・分岐網羅（C1）合格ライン、テスト密度・バグ密度目標レンジ（詳細は [04_put.md](./04_put.md) で実績管理） |
| **第 4 章** | テスト環境・モック/Testcontainers 利用規約 | 外部 API や他モジュール Facade は Mockito モック化；**MyBatis SQL 検証のみインメモリ H2 禁止・Testcontainers 実 PostgreSQL 17 必須規約** |

#### （3）レイヤ別 UT 基準表・標準 UT 観点表・RTM 詳細設計更新版范本

##### ① レイヤ別単体テスト方式 ＆ カバレッジ完了基準表

| 対象レイヤ | 使用テストフレームワーク・方式 | 依存先の扱い（モック境界） | 完了必須カバレッジ基準 |
| :--- | :--- | :--- | :--- |
| **共通部品・Domain Policy**<br>(`InvoiceTaxCalculator`, `OrderStatusPolicy` 等) | JUnit 5 `@ParameterizedTest`（純粋 Java 高速単体） | 外部依存なし | **C0 = 100%、C1（分岐網羅）= 100%**（全決定表・全状態遷移マス完全網羅） |
| **Application Service**<br>(`OrderPlacementService` 等) | JUnit 5 ＋ Mockito（`@ExtendWith(MockitoExtension.class)`） | 他モジュール公開 Facade IF および自モジュール Mapper を `@Mock` 化 | **C0 >= 90%、C1 >= 85%**（正常系＋全業務例外・ロック競合分岐網羅） |
| **MyBatis Mapper SQL**<br>(`SalesOrderMapper`, `InventoryBalanceMapper`) | `@MybatisTest` ＋ **Testcontainers PostgreSQL 17**（Flyway DDL 自動適用） | **実 PostgreSQL 17 コンテナ実行**（方言差異のある H2 代替禁止） | 全 `SQL-*` の動的 `<if>` 条件ON/OFF・境界件数・制約・ロック更新検証 **100%** |
| **Web Controller / Security** | `@WebMvcTest` ＋ `MockMvc` | Application Service を `@MockitoBean` 化 | HTTP ステータス（`200/201/303/400/401/403/409/422`）・バリデーション・認可検証 |
| **フロントエンド（3仮説別）** | ① React: Vitest + React Testing Library<br>② Thymeleaf: `MockMvc` HTML DOM/属性検証<br>③ Flutter: `flutter_test` Widget / Notifier / Bloc Test | バックエンド API / Service をモック化 | 主要業務画面コンポーネント・状態遷移・単項目バリデーション・非活性制御 **C1 >= 80%** |
| **アーキテクチャ境界統制** | **ArchUnit**（`ModuleBoundaryArchTest`） | 全コンパイル済バイトコード静的検査 | 他モジュール `internal` パッケージへの違反 `import` **0 件** |

##### ② 標準 UT 観点チェックリスト（全プログラマ必携）

| 観点分類 | 必須テストケース設計観点 | NexaSales ERP 具体適用例 |
| :--- | :--- | :--- |
| **1. 同値・境界値（数値/金額）** | 最小値-1、最小値（`0` または `1`）、標準値、閾値-1、閾値ちょうど、最大値、最大値+1 | 注文数量：`0`（エラー）、`1`（OK）、`999,999`（OK）、`1,000,000`（エラー）；与信超過：`999,999 円`（課長承認）、`1,000,000 円`（部長承認） |
| **2. 日付・期間境界** | 開始日-1日、開始日当日、期間内、終了日当日、終了日+1日、うるう年 `2/29`、月末 `30/31` 日 | 得意先別契約単価（`m_contract_price`）：`valid_from` 当日適用、`valid_to` 翌日適用外（標準単価フォールバック） |
| **3. 文字列・文字種・NULL** | `null`、空文字 `""`、空白のみ `"   "`、最大桁数ちょうど、最大桁+1、禁則絵文字、CSV `"` 混入 | 客先注文番号 `""`→`null` 正規化、30 文字 OK / 31 文字エラー、品名絵文字 `MSG-E005` 拒否、EDI `"2"" パイプ"` エスケープ |
| **4. コレクション・明細件数** | 0 件（空リスト）、1 件、複数件（異なる税率 10% と 8% 混在＋赤伝マイナス混在）、上限 50 件、51 件（上限超） | `SCR-ADM-003` 受注明細 1 行・50 行（OK）・51 行（エラー）、重複商品コード行（`MSG-E016`） |
| **5. 状態遷移・排他エラー** | [4.4 状態遷移表](#44-状態遷移図状態遷移表受注出荷ライフサイクル詳細dd-doc-04) の全 `×` 禁止マス、楽観ロック更新 0 件、悲観ロックソート順検証 | ステータス `'30'（出荷指示済）` に対するキャンセル要求で `MSG-E034` が送出され在庫解放が呼ばれないこと |

##### ③ 要件トレーサビリティマトリクス（RTM 詳細設計更新版 `DD-DOC-23` 代表抜粋）

| 機能 / 非機能 ID | 基本設計 ID（`02_bdd`） | 詳細設計クラス / 部品 ID（`CLS-*`） | 決定表 / 状態表 / SQL ID | バッチ / 基盤パラメータ ID | 次工程単体テストスイート ID（`04_put`） |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`FR-ORD-001` / `002`** | `SCR-CUS-003`, `SCR-ADM-003`, `API-CUS-002`, `API-ORD-002` | `CLS-ORD-001〜005`, `CLS-CMN-001/002`, `CMP-ADM003-00〜04` | `DT-ORD-001`（Rule 1〜6）, `SQL-ORD-002/003` | — | `UT-ORD-001〜025`, `UT-FE-ADM003-*` |
| **`FR-ORD-003` / `005`** | `SCR-ADM-005`, `API-ORD-003/004`, `CD-001` | `CreditApprovalService`, `CLS-ORD-004` (`OrderStatusPolicy`) | 状態遷移表（42マス）, `SQL-ORD-004/005` | — | `UT-ORD-026〜048`（全禁止遷移網羅） |
| **`FR-INV-001`** | `TBL-INV-001`, `InventoryAllocationFacadeApi` | `CLS-INV-001`, `CLS-INV-002` | `SQL-INV-001`（昇順 `FOR UPDATE`） | `PRM-SQL-03` | `UT-INV-001〜015`（Testcontainers 競合） |
| **`FR-BIL-002`** | `BAT-004`, `RPT-004`, `TBL-BIL-002`, `CD-003` | `CLS-CMN-001` (`InvoiceTaxCalculator`), `MonthlyInvoice*` | `tax_invoice_a4v.jrxml` | `PRM-RUN-01` | `UT-CMN-TAX-001〜020`, `UT-BAT-004-*` |
| **`IF-002` / `IF-003`** | `BD-DOC-11`（WMS API / EDI CSV） | `WmsRestClientAdapter`, `EdiCsvFormatter` | `t_wms_outbox` リトライ遷移 | Cloud NAT 固定 IP | `UT-IF-002-*`（WireMock）, `UT-IF-003-*`（MS932外字） |
| **`NFR-AVL/PRF/SEC`** | `BD-DOC-17b/18/19` | `AuditLogAspect`, `LogMaskingSerializer` | — | `PRM-RUN/SQL/RDS/WAF-*`, `RUN-01〜04` | `UT-ARCH-001`（ArchUnit）, `UT-SEC-*` |

#### （4）【避坑提醒】常见写法错误

- **用 H2 In-Memory 数据库跑 MyBatis Mapper 单测代替 PostgreSQL 17**：H2 不支持 PostgreSQL 专有的部分索引、`ON CONFLICT DO UPDATE RETURNING`、`SET LOCAL lock_timeout` 以及 `TIMESTAMPTZ` 细节行为。在详细设计的《単体テスト計画書》中必须明确禁止 H2 替代，统一使用 **Testcontainers PostgreSQL 17** 验证真实 DDL 与 Mapper SQL！

---

## 五、各技术线在詳細設計阶段的产出文档与写法详解

**【作用与原理】**
到了詳細設計阶段，设计书直接面向即将动手写代码的程序员。不同技术栈在内部目录结构、状态管理对象、生命周期防内存泄漏、表单数据绑定上有着完全不同的工程形态。本章逐条展示各技术线在第四章通用交付物之上撰写的**技术专属详细设计规格与样表**，并通过锚点链接与第四章双向贯通。

---

### 5.1 Spring Boot 4 + MyBatis 后端（モジュラーモノリス内部統制 + MyBatis + Spring Batch）

后端组在詳細設計阶段除产出第四章的 [4.1〜4.7](#41-詳細設計書総則パッケージ構成図クラス一覧dd-doc-01) 与 [4.9〜4.13](#49-帳票詳細設計書jasperreports-テンプレート改ページ端数印字制御dd-doc-13) 外，最关键的日本 SIer モジュラーモノリス实践是用 **ArchUnit 自動境界検証ルール** と **MyBatis 型安全規約** 把设计书里的禁止事项变成编译/单测期的硬性门禁：

#### （1）ArchUnit モジュール境界・レイヤ統制ルール詳細設計表（`ModuleBoundaryArchTest`）

| ルール ID | 検証対象パッケージ / アノテーション | ArchUnit 強制検証ロジック詳細 | 防止する設計崩壊 |
| :--- | :--- | :--- | :--- |
| **`ARCH-01`** | `jp.co.nexasales.erp.*.internal..` | いかなる業務モジュールも、**他モジュールの `internal` 配下クラス（ServiceImpl, Entity, Mapper）を `import` してはならない**（他モジュールへの参照は `..api..` および `..common..` のみ許可）。 | モジュラーモノリスの密結合・スパゲッティ化の完全遮断 |
| **`ARCH-02`** | `..internal.web..`（Controller 層） | Controller クラスに `@Transactional` を付与することを禁止し、かつ `..infrastructure.mapper..` を直接 DI 注入することを禁止する（必ず `application` 層 Service を経由）。 | 長時間 DB 接続占有およびビジネスロジックの Controller 流出防止 |
| **`ARCH-03`** | `*Mapper.xml` / `@Select` 等 SQL | 静的ファイル検査テストにより、各モジュールの SQL リソース内に **自モジュール管理外のスキーマ接頭辞（例：`ord` モジュール内に `inv.` や `bil.`）および `${` 動的文字列展開（許可リスト外）** が含まれていないことを検証。 | 跨スキーマ直結 SQL `JOIN` および SQL インジェクションの根絶 |
| **`ARCH-04`** | `..api..` 公開 DTO | 公開 Facade の入出力 DTO はすべて不変な **Java 25 `record`**（または全フィールド `final`）とし、可変エンティティや MyBatis 内部モデルを外部へ露出させない。 | 呼び出し元での意図せぬ参照書き換え副作用の防止 |

#### （2）MyBatis 共通 `TypeHandler` ＆ 動的 SQL 詳細実装規約

1. **コード区分値（`CD-*`）汎用 `CodeEnumTypeHandler` 設計**：全区分値 Enum（`OrderStatus`, `TaxRoundingMode` 等、[02_bdd.md 4.10 コード定義](./02_bdd.md#410-論理-er-図テーブル一覧テーブル定義書論理crud-図コード定義書bd-doc-13bd-doc-16) 参照）に共通インターフェース `CodeEnum<String>` を実装させ、MyBatis 共通 `TypeHandler` で DB `CHAR(2)` 値と Java Enum を自動双方向変換する（SQL 側でのハードコード文字列比較ミスを排除）。
2. **バッチ大量書込時の `ExecutorType` 切替規約**：オンライン `erp-app-web` の標準 `SqlSessionTemplate` は `SIMPLE`（または `<foreach>` マルチバリュー INSERT）とし、夜間バッチ `erp-app-batch` の `MyBatisBatchItemWriter` は `ExecutorType.BATCH`（JDBC `addBatch / executeBatch`）を明示指定して Cloud SQL へのネットワーク往復を最小化する。

---

### 5.2 假设前端用 React 18 + TypeScript 做

当采用 **React 18 + TypeScript** 时，前端詳細設計的核心任务是把 [4.8 画面内部コンポーネント設計・API マッピング](#48-画面内部コンポーネント設計画面イベント処理詳細画面-api-項目マッピング表dd-doc-11-dd-doc-12) 细化为 **Feature 目录下的组件接口（Props）、Custom Hooks、Zod 校验 Schema 以及 TanStack Query 缓存状态机**（对应 [4.3 図 4.3-A シーケンス図](#43-シーケンス図受注登録3-フロントエンド方式別対照dd-doc-03)）：

#### 5.2.1 后台管理页面（社内管理画面 `SCR-ADM-*`）在詳細設計阶段怎么做

1. **Feature-based ディレクトリ分割と Custom Hooks 責務分離設計**：
   - `web-admin/src/features/orders/` 配下に `components/`（純粋描画 UI）、`hooks/`（TanStack Query 通信＆ショートカット制御）、`schemas/`（Zod バリデーション定義）、`utils/`（インボイス税額即時試算純粋関数）を分離する。UI コンポーネント内で直接 `fetch / axios` を呼ぶことを禁止する。
2. **50 行受注明細の高速再レンダリング制御（`useFieldArray` ＋ 行分離）と Zod `superRefine` 設計**：
   - 50 行 × 8 列＝400 個の入力セルを持つ `SCR-ADM-003` で、1 文字打つたびに 400 セル全体が再レンダリングされると入力遅延が生じる。詳細設計では **`useWatch` の購読範囲を個別行コンポーネント `OrderLineRow`（`React.memo` 適用）とフッタ `TaxSummaryFooter` に限定する内部構造** を定義する。
   - 単項目チェックだけでなく「同一伝票内の商品コード重複禁止（`MSG-E016`）」や「希望納期 `>=` 受注日（`MSG-E015`）」を Zod の `.superRefine()` で宣言的に記述し、バックエンドから HTTP `422` `fieldErrors[]` が返った場合は `applyServerErrorsToForm(error, form.setError)` 共通関数で該当セルへフォーカス＆スクロール移動させる。

**React 18 + TypeScript 社内受注登録画面（`SCR-ADM-003`）内部クラス・Hook 詳細設計様表**：

| 物理ファイル名 | 公開シンボル・型シグネチャ | 内部状態・メモ化・副作用詳細仕様 | 対応 UT 観点（Vitest / RTL） |
| :--- | :--- | :--- | :--- |
| `schemas/orderFormSchema.ts` | `export const orderFormSchema: z.ZodEffects<...>` | 必須・桁数・正整数チェックに加え、`superRefine` で `lines` 配列内の重複 `productCode` を検出し該当インデックス `lines.${idx}.productCode` に `MSG-E016` を付与 | 境界値（0行/1行/50行/51行）、重複 SKU 検知、過去納期エラー |
| `utils/calcInvoicePreview.ts` | `calcInvoicePreview(lines, roundingDiv): TaxPreview` | バックエンド `InvoiceTaxCalculator` と完全同一アルゴリズムで 10% / 8% 別に税抜合算後に 1 回のみ端数処理（`Math.floor / round / ceil`、赤伝負数対応） | 10%・8%混在時の切捨/四捨五入/切上の一致検証 |
| `hooks/usePlaceOrderMutation.ts` | `usePlaceOrderMutation()` | 送信開始時に `crypto.randomUUID()` で `Idempotency-Key` 生成（`409/5xx` リトライ時は同一キー維持、`400/422` 入力修正時は破棄再生成）；成功時に `['admin','orders']` キャッシュ無効化 | 二重押下時の単一 API 送信保証、422 時の `setError` 反映 |
| `components/OrderLineRow.tsx` | `React.memo(OrderLineRow)` | `control` と `index` のみ受け取り、当該行の `qty * unitPrice` のみ `useWatch` で局所監視。最終列 `Enter` 押下時に次行先頭セルへ `setFocus`（最終行なら新規行自動追加） | 他行編集時に再レンダリングされないこと、キーボードフォーカス移動 |

#### 5.2.2 客户端前端网页（顧客向け BtoB Web 発注ポータル `SCR-CUS-*`）在詳細設計阶段怎么做

1. **DB 同期型カートの Optimistic Update（楽観的 UI 更新）状態遷移詳細設計**：
   - 顧客が `SCR-CUS-002` カタログ画面で「カートに入れる」を押した際、サーバー応答を待ってからバッジ数字を増やすと体感速度が落ちる。詳細設計では TanStack Query の `onMutate` で即座にヘッダカート件数を `+1` 描画し、万一 API がエラーを返した場合は `onError` でスナップショットから元の件数へ自動ロールバック＆エラートーストを表示する仕様を定義する。
2. **認証切れ（HTTP `401`）共通インターセプタと顧客単価キャッシュ漏洩防止詳細**：
   - 無操作 30 分経過後に顧客がカート確定ボタンを押して `401 Unauthorized` を受け取った場合、共通 HTTP クライアントインターセプタがまず **`queryClient.clear()` でメモリ上の自社契約単価キャッシュを完全消去** した上で、`/portal/login?returnTo=/portal/cart` へ遷移させ、再ログイン後に元のカート画面へ復帰させる。

**React 顧客ポータル 非同期カート＆HTTP インターセプタ詳細設計様表**：

| モジュール / 処理名 | トリガー条件 | 内部処理ステップ詳細 | 異常時フォールバック挙動 |
| :--- | :--- | :--- | :--- |
| `useAddToCartMutation` | `SCR-CUS-002`「カートに入れる」押下 | `onMutate`: 進行中クエリキャンセル → 現キャッシュ退避 → カート件数即時加算描画 → `POST /api/v1/portal/cart/items` → `onSettled`: サーバー正値で再同期 | 通信失敗時は `onError` で退避スナップショットへ戻し通信エラーバナー表示 |
| `portalHttpClient` 応答インターセプタ | 全 `/api/v1/portal/**` 応答受信時 | ・`401` 検知：`queryClient.clear()` 実行 → 現在パスを `returnTo` に付与しログイン画面へ遷移<br>・`403` 検知（一般発注者が請求書 PDF API 呼出等）：権限案内モーダル表示 | ログアウト時にも必ず `queryClient.clear()` を呼び共用 PC での単価残留を防止 |

---

### 5.3 假设前端用 Thymeleaf（Spring MVC 服务端渲染 SSR）做

当采用 **Spring MVC + Thymeleaf** 时，前端与后端同处 Java 工程，詳細設計的重点不是客户端缓存，而是 **HTML Fragment 参数契约、嵌套 `Form` 校验绑定パス、服务端 Session ワンタイムトークン算法以及双 `SecurityFilterChain` Bean 的内部代码级配置**（对应 [4.3 図 4.3-B シーケンス図](#43-シーケンス図受注登録3-フロントエンド方式別対照dd-doc-03)）：

#### 5.3.1 后台管理页面（社内管理画面 `SCR-ADM-*`）在詳細設計阶段怎么做

1. **Thymeleaf 共通 Fragment シグネチャとネスト `OrderEditForm` バインディング詳細設計**：
   - 各画面プログラマが勝手に HTML クラスやエラー表示タグを書かないよう、`fragments/form_controls.html` 等の共通部品引数契約（フィールド名、必須バッジ表示フラグ、読取専用条件）を詳細設計で固定する。
   - 50 行明細を持つ `OrderEditForm` では、`@Valid private List<OrderLineForm> lines` に対する `BindingResult` のエラーパス（`lines[0].orderQty` 等）と、JavaScript で途中行を削除した際の **`name="lines[i].productCode"` 連番詰め直し関数（`reindexOrderLines()`）** をセットで定義する（連番を詰めないと削除されたインデックス位置に全フィールド `null` の空 `OrderLineForm` インスタンスが生成され `@NotBlank` 誤爆エラーが起きるため！）。
2. **ワンタイムトランザクショントークン（二重 POST 防止）内部アルゴリズム詳細**：
   - `GET` 編集画面描画時にサーバー側で `UUID` トークンを生成して Redis `HttpSession`（最大保持 10 画面分 LRU キュー、複数タブ操作対応！）と hidden 項目 `<input type="hidden" name="_txToken" ...>` の双方に格納。`POST` 受信時にインターセプタが Session から当該トークンを **原子的に削除（消費）** し、既に存在しない場合は二重送信と判定して `409` 二重送信案内画面へ遷移させる。バリデーションエラーで編集画面を再描画する際は必ず新しい `_txToken` を再発行して差し替える。

**Thymeleaf 社内管理画面 テンプレート・Form・補助 JS 詳細設計様表**：

| 構成ファイル名 | 種類 | 内部クラス / テンプレート詳細仕様 | 境界・異常系制御ポイント |
| :--- | :--- | :--- | :--- |
| `OrderEditForm.java` / `OrderLineForm.java` | MVC Form | Bean Validation アノテーション（`@NotBlank`, `@Min`, `@Size(min=1, max=50)`）＋ `@AssertTrue isDeliveryDateValid()` 相関検証メソッド定義 | 一般営業ログイン時は `OrderEditForm` の `unitPrice` 送信値を Service 変換時に破棄 |
| `templates/admin/order/edit.html` | Thymeleaf | `layout:decorate="~{admin/layout/base}"`、`th:object="${orderEditForm}"`、エラー再描画時は `th:each="line, stat : *{lines}"` で入力済全行と `#fields.errors('lines[__${stat.index}__].*')` を復元 | ステータス `>='30'` 時は `th:disabled="true"` かつ確定ボタン自体を非出力 |
| `static/js/admin/order-edit.mjs` | ES Module | ① 得意先選択時 `fetch('/api/v1/admin/customers/' + code + '/order-context')`（`_csrf` ヘッダ付与）<br>② 行追加・行削除時の `reindexOrderLines()` 連番再採番と税額即時プレビュー更新<br>③ `submit` イベント時のボタン `disabled` 化 | 途中行（例：3行中2行目）を削除した後に POST しても欠番空オブジェクトが生じないこと |

#### 5.3.2 客户端前端网页（顧客向け BtoB Web 発注ポータル `SCR-CUS-*`）在詳細設計阶段怎么做

1. **デュアル `SecurityFilterChain` Bean ＆ `@AuthenticationPrincipal` テナント隔離詳細設計**：
   - `SecurityConfig` クラス内に `@Order(1) adminSecurityFilterChain`（`securityMatcher("/admin/**", "/api/v1/admin/**")`）と `@Order(2) portalSecurityFilterChain`（`securityMatcher("/portal/**", "/api/v1/portal/**")`）の 2 つの `@Bean` を定義する。
   - **顧客テナント越境防止のコード規約**：顧客向け `PortalOrderMvcController` や `PortalDocumentController` のメソッド引数および `PortalOrderForm` には **`customerCode` フィールドを一切定義しない**！必ず `@AuthenticationPrincipal PortalUserDetails user` から `user.getCustomerCode()` を取り出して Service へ渡す詳細設計とし、パラメータ改ざん（IDOR）の入り口をコンパイル構造レベルで塞ぐ。
2. **Thymeleaf フラグメント部分返却によるカートバッジ非同期更新詳細**：
   - `POST /portal/cart/items` はページ全体ではなく `return "portal/fragments/header :: cartBadge(count=${cartCount})"` の HTML 断片（約 120 バイト）のみを返却し、ブラウザ側 `fetch` がヘッダのバッジ要素 `outerHTML` を差し替える軽量設計とする（重い SPA フレームワークなしで快適な加購 UX を実現）。

---

### 5.4 假设前端用 Flutter Web 做

当采用 **Flutter Web（Dart 3.x）** 时，詳細設計聚焦于 **Widget 树与描画隔离（`RepaintBoundary`）、不可变状态模型（Freezed + Riverpod `AsyncNotifier` 或 `flutter_bloc`）、`TextEditingController` 内存释放、以及自绘焦点遍历编号计算式**（对应 [4.3 図 4.3-C シーケンス図](#43-シーケンス図受注登録3-フロントエンド方式別対照dd-doc-03)）：

#### 5.4.1 后台管理页面（社内管理画面 `SCR-ADM-*`）在詳細設計阶段怎么做

1. **4 層パッケージ分割と不変 State / Freezed DTO 詳細設計**：
   - `app_erp_admin/lib/` 配下を `presentation`（Screen / Widget）、`application`（`OrderEditNotifier` または `OrderEditBloc`）、`domain`（`InvoicePreviewUseCase`、バリデーションルール）、`data`（`OrderRepository`, Freezed JSON DTO）に厳格分割する。
2. **50 行明細の `TextEditingController` ライフサイクル管理と `NumericFocusOrder` 計算式**：
   - Flutter で動的増減する 50 行 × 3 入力欄（商品コード・数量・単価）を扱う際、`build()` の中で毎回 `TextEditingController()` を `new` すると入力中のカーソル位置が飛びメモリリークを起こす。詳細設計では各明細行に一意のローカル `rowKey（UUID）` を付与した `LineControllerHolder` を `StatefulWidget`（または Hook）で管理し、行削除・画面破棄（`dispose()`）時に確実に全コントローラを破棄する仕様を明記する。
   - キーボード `Tab` 移動順を固定するため、ヘッダ項目に `NumericFocusOrder(1.0 〜 10.0)`、第 `i` 行目（`0..49`）の商品コード・数量・単価にそれぞれ **`NumericFocusOrder(100.0 + i * 10 + 1)`、`+ 2`、`+ 3`** を割り当てる数式を定義し、行追加・削除後も常に左から右・上から下へ正確にフォーカスが遷移することを保証する。

**Flutter Web 社内管理画面（`SCR-ADM-003`）Widget・状態クラス詳細設計様表**：

| Dart ファイル・クラス名 | 役割レイヤ | 内部状態・メソッド・描画最適化詳細 | 対応 `flutter_test` 観点 |
| :--- | :--- | :--- | :--- |
| `OrderEditState` (`@freezed`) | State モデル | `header`, `lines` (`List<OrderLineDraft>`), `taxPreview`, `isSubmitting`, `fieldErrors` (`Map<String, String>`) を不変保持 | `copyWith` による状態遷移・等価比較 |
| `OrderEditNotifier` / `Bloc` | Application | `addLine()`, `removeLine(rowKey)`, `updateQty(rowKey, qty)`（即時 `InvoicePreviewUseCase` 再計算）、`submit()`（単項目検証→`isSubmitting=true`→API呼出） | 50行上限ガード、重複SKU検証、422 `fieldErrors` マッピング |
| `OrderEditScreen` | Presentation | `Shortcuts`（`LogicalKeySet(LogicalKeyboardKey.f8)` → `AddLineIntent`, `f12` → `SubmitOrderIntent`）＋ `FocusTraversalGroup(policy: OrderedTraversalPolicy())` | キーボード `F8`/`F12`/`Tab` イベント発火 Widget テスト |
| `OrderLineGridRow` | Presentation | `ValueKey(line.rowKey)` 必須指定（行削除時の入力値ズレ防止！）＋ `RepaintBoundary` 囲み ＋ `TextInputFormatter`（全角英数→半角変換） | 中間行削除時に残りの行のコントローラ値がズレないこと |

#### 5.4.2 客户端前端网页（顧客向け BtoB Web 発注ポータル `SCR-CUS-*`）在詳細設計阶段怎么做

1. **`go_router` 認証リダイレクトガードとディープリンク復帰詳細設計**：
   - `GoRouter(redirect: (context, state) { ... })` 内で認証プロバイダ状態を監視し、未認証のままメール内リンク `/portal/orders/SO-20261015-0042` を開いた場合は `/portal/login?from=%2Fportal%2Forders%2FSO-20261015-0042` へ自動遷移、ログイン成功直後に `from` パラメータ（外部ドメインへのオープンリダイレクト防止のため先頭 `/portal/` 検証必須！）へ遷移させる。
2. **Dio 共通インターセプタと帳票 PDF ストリーミング表示詳細**：
   - `Dio` に `IdempotencyInterceptor`（`POST` 時に UUID 自動付与）と `ProblemDetailErrorInterceptor`（HTTP `401/403/409/422/500` を型付き `ErpApiException` へ一括変換）を登録する。`SCR-CUS-005` の適格請求書 PDF ダウンロードは、認証 Cookie 付きエンドポイントまたは短期有効ワンタイムダウンロードトークン経由でブラウザ新規タブの PDF ビューアを起動する。

---

### 5.5 三种前端方案在詳細設計阶段的【对比学习】产出物写法差异对照表

| 詳細設計観点 | **仮説 A：React 18 + TypeScript** | **仮説 B：Spring MVC + Thymeleaf** | **仮説 C：Flutter Web（Dart 3）** |
| :--- | :--- | :--- | :--- |
| **コンポーネント単位設計** | 関数コンポーネント Props 型＋`React.memo` 境界＋Custom Hooks 分離定義 | `layout` テンプレート＋`th:fragment(引数)` 共通部品＋補助 ES Module `.mjs` 定義 | `Stateless/StatefulWidget` ツリー＋`ValueKey`＋`RepaintBoundary` 境界定義 |
| **状態管理・フォーム詳細** | `TanStack Query`（サーバーキャッシュ）＋ `React Hook Form`（`useFieldArray`） | サーバー側 `@ModelAttribute Form` ＋ Redis `HttpSession`（`RedirectAttributes` Flash） | `@freezed` 不変 State ＋ Riverpod `AsyncNotifier`（または `Bloc`）＋ `TextEditingController` 破棄管理 |
| **単項目・相関チェック実装先** | **Zod スキーマ（`superRefine`）** でフロント事前検証 ＋ HTTP `422` `setError` 自動紐付 | Spring **Bean Validation（`@Valid` + `BindingResult`）** → エラー時同一 HTML 再描画 `th:errors` | Dart Domain バリデータ事前検証 ＋ HTTP `422` `fieldErrors` Map からの `errorText` 反映 |
| **二重送信防止の内部機構** | ボタン `isPending` 非活性 ＋ UUID `Idempotency-Key` ヘッダ ＋ Redis `IdempotencyKeyFilter` | ボタン JS `disabled` ＋ **Session ワンタイム `_txToken` 消費** ＋ **`303 See Other` PRG** | `isSubmitting` State 非活性 ＋ Dio Interceptor `Idempotency-Key` ＋ Redis `IdempotencyKeyFilter` |
| **動的明細行削除時の固有罠対策** | `useFieldArray.remove(index)`（内部 `field.id` キー管理必須、`index` を React `key` にするの禁止） | **JS `reindexOrderLines()` で `name="lines[0..n]"` を隙間なく連番に詰め直してから POST 必須** | **`ValueKey(line.rowKey)` 必須指定** ＋ 削除行の `TextEditingController.dispose()` 確実呼出 |
| **キーボードフォーカス制御** | HTML 標準 DOM 順序 ＋ `form.setFocus()` | HTML 標準 DOM 順序 ＋ `autofocus` 属性 | **`FocusTraversalGroup(OrderedTraversalPolicy)` ＋ `NumericFocusOrder` 数式割当必須** |

---

### 5.6 Python（データ移行 ETL 詳細設計・需要予測 PoC モジュール構成）

承接 [02_bdd.md 4.15 データ移行基本設計](./02_bdd.md#415-データ移行基本設計書移行計画書bd-doc-20) 与 [5.6 Python 4 ステージ構成](./02_bdd.md#56-pythonデータ移行基本設計需要予測-poc-連携-if-設計)，Python 团队在詳細設計阶段产出可直接编写 `pytest` 单元测试的 **モジュール・関数詳細設計表**，把旧 SQL Server CP932 脏数据的清洗转换逻辑精确到函数级：

**Python 3.13 データ移行ツール（`tools/erp_migrator/`）内部モジュール・関数詳細設計表**：

| Python モジュール名 | 主要クラス / 関数シグネチャ | 内部アルゴリズム・型変換・エラー隔離詳細仕様 | 対応 `pytest` 単体テスト観点 |
| :--- | :--- | :--- | :--- |
| `cleanser/text_normalizer.py` | `normalize_jp_text(raw: str \| None, gaiji_map: dict[str, str], max_len: int) -> CleanResult` | 1. `None` または空白のみは `""` へ変換；<br>2. `unicodedata.normalize("NFKC", raw)` で半角カナ（`ｶﾌﾞｼｷ`→`カブシキ`）と全角英数を一括正規化（ただし `①` 等の丸数字が `1` に潰れないよう選択的カナ変換テーブル適用）；<br>3. `gaiji_map`（CP932 PUA 外字 42 文字辞書）で JIS 標準漢字へ置換；未登録外字や制御文字検出時は例外で止めず `CleanResult(is_valid=False, reason="UNMAPPED_GAIJI")` を返却し `reject_errors.csv` へ隔離する。 | 半角カナ濁点結合（`ｶﾞ`→`ガ`）、外字 42 文字全件置換、未定義外字の `reject_errors.csv` 出力 |
| `transformers/balance_builder.py` | `recalculate_initial_allocation(inv_df: pl.DataFrame, open_orders_df: pl.DataFrame) -> pl.DataFrame` | `polars` を用い、旧未出荷受注残明細を `(warehouse_code, product_code)` で集計して初期 `allocated_qty` を算出。万一 `physical_qty < allocated_qty`（旧データのマイナス有効在庫矛盾）が存在する場合は自動補正せず警告レポートへ出力し顧客判断を仰ぐ。 | 在庫充足時・旧データ引当超過矛盾検知・0件倉庫結合 |
| `loaders/pg_copy_loader.py` | `bulk_load_all_in_tx(conn: psycopg.Connection, csv_dir: Path) -> LoadSummary` | 単一 PostgreSQL トランザクション内で `COPY mst.m_customer FROM STDIN WITH (FORMAT CSV, HEADER TRUE)` 等を依存順（`mst`→`inv`→`ord/pur`→`bil`）に高速ストリーム投入し、最後に `SELECT setval(...)` で全採番カウンタを最大値 `+1` に更新。途中 1 件でも制約違反があれば全表 `ROLLBACK`。 | `COPY` 高速投入、外部整合違反時の全表完全ロールバック、採番初期値更新 |
| `reconciler/audit_checker.py` | `verify_zero_diff(src_manifest: Path, pg_conn: psycopg.Connection) -> ReconcileReport` | 旧抽出時の件数・数量合計・売掛残高合計（`Decimal` 厳密演算）と新 Cloud SQL 集計結果を突合し、1 円でも差異があれば終了コード `1`（No-Go 判定）を返却して Excel/PDF 証跡を出力する。 | 誤差 `0 円` 合格、`+1 円` / `-1 円` 不一致時の終了コード `1` 発火 |

---

### 5.7 基盤・インフラ（GCP パラメータシート確定と Terraform 詳細設計）

GCP 基盤チームは **[4.14 GCP パラメータシート](#414-インフラ詳細設計書gcp-パラメータシートterraform-変数確定値dd-doc-20)** の全設定値を、手作業ではなく **Terraform モジュールコード** に 1 対 1 でマッピングする詳細設計を行う。環境間（`dev` / `stg` / `prod`）の構成ドリフト（設定ズレ）をゼロにするため、**共通モジュール（`modules/`）を 1 セットのみ書き、環境差分は `envs/{env}/terraform.tfvars` のパラメータ値のみとする構造** を強制する：

**Terraform ディレクトリ・モジュール詳細設計表（`infra/gcp/`）**：

| ディレクトリ / モジュールパス | 担当 GCP リソース群 | 入力変数（`variables.tf` ← パラメータシート対応） | 出力値（`outputs.tf`）＆ セキュリティ制約 |
| :--- | :--- | :--- | :--- |
| `modules/network_security/` | VPC, Subnet, PSA, Cloud Router/NAT, Cloud Armor, Global ALB | `vpc_cidr`, `allowed_admin_ips` (`PRM-WAF-01`), `domain_names` | `vpc_id`, `serverless_subnet_id`, `nat_static_ips[]`（対向ホワイトリスト提出用） |
| `modules/datastore/` | Cloud SQL (PG17), Memorystore (Redis 7), GCS (WORM 帳票/中継) | `db_tier` (`PRM-SQL-01`), `db_flags` (`PRM-SQL-02/03`), `redis_tier` (`PRM-RDS-01`), `enable_worm_retention` | `db_private_ip`, `redis_host`, `docs_bucket_name`（`deletion_protection = true` 本番強制） |
| `modules/iam_secrets/` | サービスアカウント 4 種、IAM Binding、Secret Manager 枠、Workload Identity | `project_id`, `github_repo_subject` | 各 SA メールアドレス（**シークレット実体の平文値は Terraform コードおよび State に含めず Secret Manager へ手動/専用 Vault 登録**） |
| `modules/compute_serverless/` | Cloud Run (`erp-app-web`), Cloud Run Jobs (`erp-app-batch`), Cloud Scheduler / Workflows | `image_digest`, `cpu`, `memory`, `min_instances`, `max_instances` (`PRM-RUN-01/02`) | `web_service_url`, `batch_job_names[]` |
| `modules/observability/` | Cloud Monitoring Uptime Check、Alert Policy (`MON-001〜006`)、Log Sink (5年保管) | `slack_notification_channel_id`, `alert_emails[]` | アラートポリシー ID 一覧 |

---

### 5.8 CI/CD・運用保守（運用手順書初稿とパイプライン詳細設計）

CI/CD・運用チームは [02_bdd.md 5.8 パイプライン基本設計](./02_bdd.md#58-cicd運用保守運用基本設計書の実践展開) と本文 **[4.15 運用手順書（初稿）](#415-運用手順書初稿監視初動バッチリランpitr-復旧切り戻し手順dd-doc-21)** を統合し、GitHub Actions（または Cloud Build）の各ジョブステップ・失敗時停止ゲート・イメージ署名ダイジェスト受け渡し仕様を詳細設計する：

**CI/CD ワークフロー ジョブ・ゲート詳細設計表**：

| ワークフロー / ジョブ名 | 実行タイミング | 内部実行ステップ詳細（すべて非ゼロ終了で即時ブロック） | 生成・引き継ぎアーティファクト |
| :--- | :--- | :--- | :--- |
| `ci-verify.yml`<br>（PR 品質ゲート） | 全 Pull Request 作成・更新時 | ① バックエンド：Maven `test spotless:check spotbugs:check javadoc:javadoc`（コンパイル ＋ フォーマット ＋ SpotBugs ＋ Enforcer / ArchUnit ＋ JUnit 全 UT ＋ JaCoCo C0/C1 閾値検証）<br>② フロント：型検査（`tsc --noEmit` / `dart analyze`）＋ Lint ＋ Vitest / `flutter_test`<br>③ Python / IaC：`ruff check` ＋ `pytest` ＋ `terraform fmt -check` ＆ `validate` | JaCoCo カバレッジレポート、テスト結果 XML |
| `cd-deploy-stg.yml`<br>（検証環境配備） | 統合ブランチマージ時 | Workload Identity で GCP `stg` 認証 → Buildpacks（`spring-boot:build-image`）で `erp-app-web` / `batch` OCI イメージビルド＆Artifact Registry Push → **`IMAGE_DIGEST (sha256:...)` 記録** → Cloud Run Job で Flyway `migrate` 先行実行 → `erp-app-web` 新リビジョン配備＆ヘルスチェック確認 | 不変 `IMAGE_DIGEST` マニフェスト |
| `cd-release-prod.yml`<br>（本番承認配備） | タグまたは手動 Workflow Dispatch（承認者ゲート通過後） | **`stg` 検証合格済の `IMAGE_DIGEST` を指定して Artifact Registry から本番へ昇格（ソースからの再ビルド厳禁）** → Flyway 後方互換 DDL 適用 → Cloud Run `--no-traffic` で新リビジョン起動＆Warmup 確認 → トラフィック `100%` 切替（異常時は [4.15 `RUN-03`](#415-運用手順書初稿監視初動バッチリランpitr-復旧切り戻し手順dd-doc-21) で即時旧リビジョン復帰） | リリース監査証跡ログ |

---

### 5.9 共通 PM 管理

PM 与 PMO 在詳細設計阶段的四大管控要点：
1. **先行パイロット検収完了前の全面展開禁止**：严格卡住 [1.1 节](#11-パイロット実装先行样板制造与业务詳細設計并行推进法) 的样板工程——必须等 `SCR-ADM-003` 样板详细设计书、样板代码、共通部品（`InvoiceTaxCalculator` / `IdempotencyKeyFilter`）和 ArchUnit 规则全部跑通评审后，才允许 4 个业务组铺开批量编写其余设计书，杜绝“20 个人把同一个设计缺陷复制粘贴 40 遍”。
2. **「日本語コーディング」の早期摘発**：在详细设计初期抽检各组草稿，一旦发现有人把 Java `getter/setter` 或无分支流水账翻译成大段日文作文，立即叫停纠偏为 [4.4 状態遷移表](#44-状態遷移図状態遷移表受注出荷ライフサイクル詳細dd-doc-04) 与 [4.5 ディシジョンテーブル](#45-処理仕様書ipo-形式処理フロー与ディシジョンテーブル決定表dd-doc-05-dd-doc-06)。
3. **次工程製造者（PG）を巻き込んだピアレビュー**：详细设计评审会必须让即将接手写代码的協力会社（BP）製造リーダー参会，站在“我只看这份文档、不口头问你，能不能写出 100% 正确的代码和单测？”的视角挑出一切模糊点。
4. **製造・単体テスト環境（`dev` 環境 ＆ ローカル Docker/Testcontainers 開発キット）の事前整備完了**：确保进入 `04_put` 第一天全员即可一键拉起本地 PostgreSQL 17 + Redis 7 开始编码。

---

## 六、【レビュー観点】詳細設計评审检查清单与阶段出口条件

### 6.1 詳細設計書 デザインレビュー（DR）检查清单（全 14 項目）

| No | チェックカテゴリ | レビュー確認項目（Yes で合格、No は指摘票起票） | よくある NG 例（製造・単体テストでのバグ温床） |
| :--- | :--- | :--- | :--- |
| 01 | **モジュール可視性統制** | 各業務モジュールの内部実装・Mapper が `internal` パッケージに封鎖され、跨モジュール呼び出しが `api` パッケージの公開 Facade＋不変 `record` のみに限定されているか？ | 他モジュールの Entity や Mapper を `public` にして直接参照している |
| 02 | **トランザクション境界と例外** | `@Transactional` が `application` 層 Service のみに配置され、「ロールバックせず保存すべき業務分岐（与信超過 `'10'` 保存等）」で誤って `RuntimeException` を投げていないか？ | 与信超過で例外を投げてしまい、承認待ち受注レコードまでロールバック消失する |
| 03 | **状態遷移 42 マス完全網羅** | [4.4 状態遷移表](#44-状態遷移図状態遷移表受注出荷ライフサイクル詳細dd-doc-04) の全「現状態 × イベント」交叉マスが埋まっており、禁止遷移時のエラー `MSG-*` と外部 Webhook 再受信時のべき等スキップが定義されているか？ | 出荷指示済（`'30'`）伝票へのキャンセル API 呼び出しを弾くガードが抜けている |
| 04 | **決定表による分岐・境界確定** | 複数条件が絡む業務ロジックが [4.5 ディシジョンテーブル](#45-処理仕様書ipo-形式処理フロー与ディシジョンテーブル決定表dd-doc-05-dd-doc-06) で整理され、閾値（`1,000,000 円` 等）の以上/未満（`>=` vs `>`）が一意に確定しているか？ | 自然言語の説明だけで条件組み合わせの抜けや `100万円ちょうど` の判定漏れがある |
| 05 | **物理 DB 制約・インデックス** | 金額・在庫数に `CHECK (>= 0)` 等の物理防御制約があり、主要検索 SQL の `WHERE / ORDER BY` 列順と複合・部分インデックスの左端列順が一致しているか？ | 検索頻度が高い一覧 SQL に対応するインデックスがなくフルスキャンになる |
| 06 | **N+1 回避・ロック待機上限** | 明細取得/登録が `IN` 句・マルチバリュー一括 SQL になっており、悲観ロック時に **キー昇順ソート＋`SET LOCAL lock_timeout = '3000ms'`** が明記されているか？ | 明細ループ内で 1 行ずつ `FOR UPDATE` を無制限待機で発行しデッドロック・接続枯渇を起こす |
| 07 | **項目マッピング・サーバー再計算** | [4.8 項目マッピング表](#48-画面内部コンポーネント設計画面イベント処理詳細画面-api-項目マッピング表dd-doc-11-dd-doc-12) で日付書式・空文字/`null` 正規化が統一され、かつ単価・税額・合計金額をフロント送信値任せにせずバックエンドで再取得・再計算しているか？ | 一般営業や顧客からのリクエスト JSON の `unitPrice` をそのまま信じて DB 保存してしまう |
| 08 | **フロント方式固有の罠対策** | 採用フロント方式（[5.2 React](#52-假设前端用-react-18--typescript-做) / [5.3 Thymeleaf](#53-假设前端用-thymeleafspring-mvc-服务端渲染-ssr做) / [5.4 Flutter Web](#54-假设前端用-flutter-web-做)）において、50 行明細の途中行削除時のキー/連番ズレ防止・再描画最適化・二重送信防止が設計済か？ | Thymeleaf で 2 行目削除後に連番を詰めず POST して空行バリデーションエラーになる |
| 09 | **帳票フォント埋込・空白頁防止** | JasperReports に日本語フォント埋め込み（`isPdfEmbedded=true`）、総頁数の `Report` 評価タイミング、満行時の空白次ページ抑止・空罫線補完が設計されているか？ | 明細 15 行ちょうどの時に白紙の 2 ページ目が出力される、または Linux 上で文字が消える |
| 10 | **バッチリスタートとカーソル** | 条件列を更新するバッチ（`BAT-004` 未請求→請求済更新等）で `OFFSET` ページングによる読み飛ばし罠を回避し、途中失敗時のリスタート・二重起動ロックが設計済か？ | `OFFSET` ページングで更新対象を読み飛ばし、半分の得意先の請求書が未発行になる |
| 11 | **外部 IF 文字変換・エスケープ** | `MS932` 外字変換辞書＋フォールバック `〓`、CSV ダブルクォート二重化、`BigDecimal#toPlainString()`、および外部 API 失敗時の Outbox 隔離再送が設計済か？ | 商品名に `"` が入った瞬間に CSV 列がズレて対向システム取込エラーになる |
| 12 | **共通部品集約・ログマスキング** | インボイス税額計算と採番が共通部品（[4.12 節](#412-共通部品詳細設計書税額計算採番監査-aopべき等フィルタdd-doc-17)）へ一本化され、構造化 JSON ログおよび `record#toString()` でパスワード・秘密鍵が強制マスクされるか？ | 認証 DTO の自動 `toString()` により Cloud Logging に平文パスワードが出力される |
| 13 | **GCP パラメータ・手順整合** | [4.14 パラメータシート](#414-インフラ詳細設計書gcp-パラメータシートterraform-変数確定値dd-doc-20)（特に非同期処理有無に対する Cloud Run `cpu_idle` や DB `max_connections`）と Terraform 変数・[4.15 運用手順書初稿](#415-運用手順書初稿監視初動バッチリランpitr-復旧切り戻し手順dd-doc-21) が一致しているか？ | `cpu_idle=true` のまま応答後の非同期メール送信を行い CPU 制限で送信失敗する |
| 14 | **UT 計画・H2 禁止・RTM 閉環** | [4.16 単体テスト計画書](#416-単体テスト計画書ut-標準観点表与-rtm-詳細設計更新版dd-doc-22-dd-doc-23) で C0/C1 基準・標準観点・Testcontainers 実 PostgreSQL 検証（H2 禁止）が定義され、全 `CLS-*`/`SQL-*` が RTM に紐付いているか？ | H2 でしか単体テストせず、本番 PostgreSQL 固有構文エラーに結合テストまで気づかない |

---

### 6.2 本阶段品质管理指标与阶段出口条件（Exit Criteria）

- **品質メトリクス目安**：
  - 詳細設計書ピアレビュー・リード SE レビュー工数比率：作成工数の **15% 〜 20%** 以上；
  - パイロット実装＋共通部品の単体テスト先行検証完了率：**100%（共通部品 C1 カバレッジ 100%）**；
  - 状態遷移表の未定義セル数・ディシジョンテーブルの条件漏れ件数：**0 件**；
  - RTM 未紐付けクラス・未紐付け SQL 件数：**0 件**。
- **阶段完了基準（Exit Criteria / 内部仕様凍結）**：
  1. [第三章](#三成果物一覧詳細設計阶段标准交付物总表) 所列全部 23 项詳細設計成果物（`DD-DOC-01` 〜 `DD-DOC-23`）全部通过元請けリード SE 及アーキテクト评审，指摘 100% 修正关闭并升版为 **`v1.0`**；
  2. Flyway 全初期 DDL スクリプト（`DD-DOC-08`）が開発環境および Testcontainers PostgreSQL 17 上でエラーなくクリーン適用できることを実証済み；
  3. GCP パラメータシート（`DD-DOC-20`）について顧客情シス基盤担当の合意を取得し、`dev` 環境の Terraform 構築が完了していること；
  4. 製造チーム（社内 PG および BP メンバー）への詳細設計ブリーフィング（仕様伝達会）が完了し、**内部仕様凍結** を宣言して `04_put` 製造工程への着手承認が下りていること。

---

## 七、交接到下一阶段（向 `04_put.md` 実装・単体テスト的引継ぎ）

内部仕様凍結后，项目正式到达 V 字模型谷底——**[04_put.md 実装与単体テスト（製造・PG・UT：コーディング規約に基づく高品質実装、静的解析・コードレビュー、および C0/C1・同値境界値単体テストによる内部仕様の完全実証）](./04_put.md)**。两阶段的交付物与追溯 ID 按如下关系直接交接：

| `03_ddd.md`（本段階の確定アウトプット） | 引き継ぐ ID | `04_put.md`（次段階で作成・検証する製造・単体成果物） | 次段階での製造・単体検証アクション |
| :--- | :--- | :--- | :--- |
| 総則・パッケージ構成・クラス図・共通部品・例外/ログ設計（[4.1](#41-詳細設計書総則パッケージ構成図クラス一覧dd-doc-01), [4.2](#42-クラス図モジュール公開-facade-詳細設計dd-doc-02), [4.12](#412-共通部品詳細設計書税額計算採番監査-aopべき等フィルタdd-doc-17), [4.13](#413-例外詳細設計書与ログ出力詳細定義書構造化-jsonマスキング規約dd-doc-18-dd-doc-19)） | `CLS-*`, `CMP-CMN-*`, `ARCH-01〜04` | **コーディング規約・プロダクションソースコード・コードレビュー記録票・静的解析レポート（SpotBugs / Checkstyle / ArchUnit）** | パイロット実装を手本として Java 25 / Spring Boot 4 モジュラーモノリスを実装し、CI 上で静的解析警告ゼロ＆ArchUnit 境界違反ゼロを強制する |
| 状態遷移表・IPO 処理仕様書・ディシジョンテーブル（[4.4](#44-状態遷移図状態遷移表受注出荷ライフサイクル詳細dd-doc-04), [4.5](#45-処理仕様書ipo-形式処理フロー与ディシジョンテーブル決定表dd-doc-05-dd-doc-06)） | `DT-ORD-001` 等 | **単体テスト仕様書（Service / Domain 編）・JUnit 5 テストコード・JaCoCo カバレッジレポート** | 決定表の全 Rule 列と状態遷移表の全 42 マスを `@ParameterizedTest` ケース（`UT-*`）へ 1 対 1 変換し、C0/C1 基準達成をエビデンス化する |
| 物理 DB 定義・インデックス・Flyway DDL・MyBatis SQL・排他設計（[4.6](#46-物理テーブル定義書インデックス設計postgresql-ddldd-doc-07-dd-doc-08), [4.7](#47-sql-定義書mybatis-mapper-詳細与排他制御詳細設計dd-doc-09-dd-doc-10)） | `TBL-*`, `SQL-*` | **Flyway マイグレーション実装・MyBatis Mapper XML・Testcontainers PostgreSQL 17 スライステスト成績書** | 実 PostgreSQL 17 コンテナ上で動的検索・`CHECK` 制約・昇順 `FOR UPDATE`・楽観ロック `0` 件検知・`EXPLAIN` インデックス利用を単体実証する |
| 3 フロント別シーケンス図・コンポーネント設計・項目マッピング表（[4.3](#43-シーケンス図受注登録3-フロントエンド方式別対照dd-doc-03), [4.8](#48-画面内部コンポーネント設計画面イベント処理詳細画面-api-項目マッピング表dd-doc-11-dd-doc-12), [5.2〜5.5](#52-假设前端用-react-18--typescript-做)） | `CMP-*`, `SCR-*` | **フロントエンド実装コード（React 18 / Thymeleaf / Flutter Web）・ESLint / `dart analyze`・Vitest / `MockMvc` / `flutter_test` 単体成績書** | ブラウザ手動操作に頼らず、自動コンポーネント/Widget 単体テストで 50 行明細操作・バリデーション・非活性制御・エラー保持を高速検証する |
| 帳票詳細・バッチ詳細・外部 IF 詳細・Python 移行詳細（[4.9](#49-帳票詳細設計書jasperreports-テンプレート改ページ端数印字制御dd-doc-13)〜[4.11](#411-外部インターフェース詳細設計書項目級編集文字コードゼロ埋めリトライ制御dd-doc-16), [5.6](#56-pythonデータ移行-etl-詳細設計需要予測-poc-モジュール構成)） | `RPT-*`, `BAT-*`, `IF-*` | **Jasper `.jrxml`・Spring Batch 実装・外部連携アダプタ・Python ETL コード＆`pytest` 成績書** | 満行改ページ PDF 出力、バッチ途中失敗からのリスタート再開、`MS932` 外字/エスケープ変換、Python 突合ロジックを単体テストで完全検証する |
| GCP パラメータシート・Terraform 詳細・単体テスト計画書（[4.14](#414-インフラ詳細設計書gcp-パラメータシートterraform-変数確定値dd-doc-20), [4.16](#416-単体テスト計画書ut-標準観点表与-rtm-詳細設計更新版dd-doc-22-dd-doc-23), [5.7](#57-基盤インフラgcp-パラメータシート確定と-terraform-詳細設計)） | `PRM-*`, `UT-*` | **Terraform `.tf` コード＆静的検証結果・単体テスト成績書（テスト密度/バグ密度品質分析レポート）** | パラメータシート通りの IaC 実装を検査し、全モジュールの UT 密度・バグ密度分析を経て [05_sit.md](./05_sit.md) 結合テストへの出荷判定を行う |
