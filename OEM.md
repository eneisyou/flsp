# AI 强化学习智能玩具：从原型验证到加密量产全流程指南

## 一、 项目背景与核心诉求（大白话版）

我们要做一款内置强化学习（RL）算法的 AI 智能玩具。为了做到**开发快、成本低、不被人抄袭**，我们定下了四条最核心的落地原则：

1. **开发和量产用同一款芯片，不折腾跨平台移植**：跳过价格贵的 Linux 开发板（如 RK3566），也跳过内存太小的入门芯片（如 ESP32-C3），直接统一使用 **ESP32-S3**。前期我们用熟悉的 Python 跑通算法和网页控制，后期交给外包团队翻译成高性能的 C 语言程序，彻底避免换芯片带来的重写风险。
2. **核心算法牢牢攥在自己手里**：强化学习模型是我们最值钱的资产，绝对不能把源码或明文权重交给外包厂。我们通过**“硬盘分区隔离 + 假模型联调 + 加密烧录器 + 芯片硬件锁”**的组合拳，让外包厂能把硬件调通，但永远拿不到真实模型。
3. **硬件分工明确，不花冤枉钱**：我们只负责算法和最终测试；电路板设计和底层 C 代码外包给**深圳电子方案商（A 厂）**；塑料外壳开模和整机组装交给**注塑组装一体厂（B 厂）**。
4. **前期省研发费，后期不被卡脖子**：前期不直接花大价钱买断 A 厂的 C 语言源码（通常能省下 20%～35% 的研发费），而是在合同里约定**“累计买够 5,000 片主板后，A 厂免费移交全套源码和电路图纸”**；B 厂的塑料模具由我们直接出钱开模，模具和 3D 图纸从第一天起就归我们所有。

---

## 二、 全流程协作流程图（PlantUML）

```plantuml
@startuml
title AI 强化学习智能玩具：从验证到加密量产全流程

|我司（算法与品牌方）|
start
:阶段一：原型验证
购买 ESP32-S3 开发板 (带 8MB PSRAM)
刷入 MicroPython 固件;
:用 Python 编写传感器读取、舵机控制与网页控制台
将 PyTorch 模型导出为 weights.bin 传入开发板
在裸机环境下跑通真机动作与控制闭环;

fork
  :导出假模型 dummy_model.espdl (结构一致、权重随机)
  编写半页纸《模型接口约定表》发给 A 厂;
  |A厂（电子方案商）|
  :阶段二：硬件定制与 C 代码移植 (EVT)
  选用乐鑫官方认证模组绘制定制 PCB
  在主板背面预留烧录与测试铜箔触点 (Test Points);
  :用 ESP-IDF (C/C++) 重写传感器、舵机与网页逻辑
  通过 esp-dl 库从 Flash 独立分区加载假模型完成联调;
  :打样生产 5~10 片工程样板 (EVT)
  交付底层固件 app.bin 与工程样板给我司;
fork again
  |我司（算法与品牌方）|
  :将 3D 外壳结构图纸 (STEP) 发给 B 厂;
  |B厂（注塑与组装一体厂）|
  :开模前先做 3~5 套 CNC 工程塑料手板;
end fork

|我司（算法与品牌方）|
:用 esptool merge_bin 命令将 A 厂的 app.bin
与我司的真模型 real_model.espdl 合并为 final_all.bin;
:将 final_all.bin 烧录进工程样板并装入 CNC 手板
实测真机动作平衡、舵机限位、Wi-Fi 信号与散热;
:确认无误后冻结结构图纸，向 B 厂支付开模费;

|B厂（注塑与组装一体厂）|
:制作正式注塑钢模 (约 20~30 天)
试注塑 20~50 套 T1 真塑料外壳寄给我司复测;

|我司（算法与品牌方）|
:阶段三：小批试产 (PVT) 与常规量产 (MP)
开启 Flash 硬件加密与安全启动，合成最终加密固件
将固件锁入带次数限制的离线加密烧录器并寄给 B 厂;

|A厂（电子方案商）|
:批量贴片生产主板，刷入硬件体检程序测通断
将合格的【空白主板 (不含真模型)】发往 B 厂;

|B厂（注塑与组装一体厂）|
:组装线上使用弹簧探针测试架 + 我司加密烧录器
2 秒内刷入真模型并烧断芯片熔丝开启硬件加密锁;
:完成主板、舵机、电池与注塑外壳的整机组装
按 SOP 逐台进行动作与连网全检并包装;

|我司（算法与品牌方）|
:按 AQL 标准对每批大货开箱抽检 (20~50 台)
抽检合格后放行出货;
:阶段四：大后期规模化升级 (单批达 3000~5000+ 台可选)
直接将加密固件交乐鑫官方代理商在模组出厂前预烧录
生成专属定制料号，凭我司书面授权按需放行给 A 厂贴片;
stop
@enduml
```

---

## 三、 开发与测试全流程细节（实操拉满版）

### 阶段一：我司内部原型开发与算法验证

这一阶段完全由我们自己团队在熟悉的 Python 环境下完成，不需要找任何外包，也不需要安装复杂的 C 语言编译环境。

1. **硬件准备与固件刷写**
   - 我们直接购买现成的 **ESP32-S3 开发板（建议选带 8MB PSRAM 的 N8R8 或 N16R8 模组）**，接上真实的陀螺仪（IMU）、角度编码器和舵机。
   - 在电脑上用 `esptool` 给开发板刷入官方的 **MicroPython 固件**。
2. **网页配网与遥控界面开发**
   - 为了方便手机连上玩具 Wi-Fi 后自动弹出控制和配网网页（强制门户 Captive Portal），我们把前端页面（HTML/CSS/JS）打包压缩成**单个 `index.html.gz` 文件**，放进开发板的文件系统里。
   - 在 ESP32-S3 上运行轻量级的 Python 异步 Web 框架（如 `Microdot`），负责向手机分发这个网页，并通过 HTTP 接口或 WebSocket 接收手机发来的控制指令。
3. **强化学习模型的本地加载与闭环测试**
   - **为什么这阶段不用 `.espdl` 格式？** 因为官方 MicroPython 固件里没有内置 C++ 的 `esp-dl` 推理引擎。在原型验证阶段，我们直接写一段几十行的 Python 脚本，把训练好的 PyTorch 策略网络权重提取成纯数字二进制文件 **`weights.bin`**。
   - 我们使用 `mpremote` 工具把 `weights.bin` 和业务代码（可用 `mpy-cross` 预编译为 `.mpy` 字节码以加快启动速度）拷贝进开发板。
   - 在代码里设置一个固定周期的循环（例如 50Hz，即每 20 毫秒执行一次）：读取传感器数据 $\rightarrow$ 喂给内存里的策略网络做矩阵乘法推理 $\rightarrow$ 输出目标角度驱动舵机转动。
   - **本阶段测试重点**：在没有外壳的“裸机”状态下，确认强化学习策略的推理速度是否满足控制周期要求，验证传感器数据方向和舵机响应逻辑是否正确。

---

### 阶段二：软硬件定制、模型脱敏对接与开模前手板测试（EVT / DVT）

当裸机算法逻辑跑通后，我们正式引入 A 厂和 B 厂，把“实验品”变成“可量产的工业产品”。

1. **模型格式转换与假模型制作（我司）**
   - 我们在电脑的 Python 环境中，先用 PyTorch 自带工具把模型导出为通用的 `.onnx` 格式，再使用乐鑫官方的量化工具（`esp-ppq`）将其转换为 ESP32-S3 专用的高性能推理格式 **`.espdl`**。
   - 为了不泄露真实算法，我们用同一套脚本生成一个**假模型 `dummy_model.espdl`**——它的网络层数、输入输出张量名称（如 `"obs"` 和 `"action"`）以及数据格式与真模型一模一样，但里面的权重参数全是随机数。
   - 我们将 `dummy_model.espdl` 连同一份半页纸的《模型接口约定表》发给 A 厂，明确约定：在芯片 Flash 分区表中划出一块独立空间，分区名字固定叫 **`"model"`**，起始地址固定在 **`0x310000`**，预留大小设为 **`512K`**（比当前模型大一倍，方便日后升级）。
2. **定制电路板与 C 代码移植（A 厂）**
   - **硬件设计**：A 厂根据我们玩具外壳的内部空间尺寸，画一块专属的定制 PCB 主板。主控直接选用**乐鑫官方认证屏蔽罩模组**（如 `ESP32-S3-MINI-1`），省去射频调试风险和无线电认证麻烦；同时在主板背面预留几个裸露的铜箔圆点（**测试点 Test Points**），方便后期产线用探针一键烧录。
   - **软件移植**：A 厂工程师使用乐鑫官方的 **ESP-IDF（C/C++）与 FreeRTOS** 重写我们的 Python 业务逻辑。在加载模型时，A 厂调用乐鑫 `esp-dl` 推理库，直接通过分区名 `"model"` 从 Flash 地址 `0x310000` 读取模型数据，并用我们的 `dummy_model.espdl` 完成内存占用、推理耗时和舵机驱动的联调。
   - **阶段交付**：A 厂打出 5～10 片工程样板（行话叫 **EVT 样板**），并将编译好的底层程序 **`app.bin`**（连同 `bootloader.bin` 和 `partition-table.bin`）发给我司。
3. **开模前 CNC 手板制作与真模型实战测试（B 厂 + 我司）**
   - **为什么不能直接开钢模？** 一套注塑钢模动辄几万到十几万元，一旦做好再修改成本极高；而且强化学习模型对玩具的真实重量、重心位置和关节摩擦力非常敏感，必须装进真材料外壳里实测。
   - **制作 CNC 手板**：在开钢模前，我们把 3D 外壳图纸（STEP 格式）发给 B 厂，花几天时间用整块真实的工程塑料（ABS、PC 或 POM 赛钢）机床雕刻出 **3～5 套 CNC 手板**（其重量、强度和顺滑度与最终注塑件有约 90% 的相似度）。
   - **我司合成真固件并实测**：我们在自己电脑上用 `esptool` 执行一条合并命令，把 A 厂的底层程序和我们保密的真模型拼在一起，生成最终测试固件 **`final_all.bin`**：
     ```bash
     esptool --chip esp32s3 merge_bin -o final_all.bin \
       0x0 bootloader.bin \
       0x8000 partition-table.bin \
       0x10000 app.bin \
       0x310000 real_model.espdl
     ```
   - **全维度装机测试**：我们亲手把 `final_all.bin` 烧录进 A 厂的 EVT 工程样板，把主板、舵机、电池装进 CNC 手板外壳里，在地面和桌面上跑全套强化学习动作。重点测试：**玩具运动时重心会不会偏倒、舵机转到极限角度会不会打到塑料壳、外壳合盖后 Wi-Fi 信号衰减大不大、连续跑半小时内部散热正不正常**。发现任何结构或重心问题，直接改 3D 图纸并微调模型。
4. **正式开钢模与 T1 试模复测（B 厂）**
   - 手板测试全部通过后，我们冻结结构图纸并支付开模费，B 厂开始制作正式注塑钢模（周期一般为 20～30 天）。
   - 模具做好后，B 厂第一次上机注塑出 20～50 套真实塑料外壳（行话叫 **T1 样品**）寄回我司。我们再拿几套 T1 真外壳装机跑一遍真模型，确认注塑件的卡扣松紧度和表面光滑度没有影响动作效果，如有细微偏差让 B 厂微调模具（修模，约 3～5 天）。

---

### 阶段三：小批试产（PVT）与加密量产烧录（MP）

模具和电路板定型后，正式大批量生产前必须走一轮 **50～200 台的小批量试产（PVT）**，验证整条产线的组装顺畅度与加密烧录流程。

1. **A 厂生产空白主板、开启安全编译开关并做硬件体检**
   - **固件安全预配置**：A 厂在 ESP-IDF 配置菜单（`menuconfig`）中提前勾选开启 **Secure Boot V2**（关闭编译期自动签名，留给我司自行签名）和 **Flash Encryption（Release 量产模式）**，编译后将未签名的 `bootloader.bin`、`partition-table.bin` 和 `app.bin` 发给我司。
   - **贴片与硬件电路体检**：A 厂批量贴片生产 PCBA 主板，贴片后在自制测试架上刷入仅用于测电路的“产测固件”，自动排查虚焊、短路、电源电压、I2C 传感器通信及舵机接口 PWM 信号是否正常。
   - **关键隔离**：A 厂全程不接触、不烧录我司的真实强化学习模型，体检合格的**空白主板**直接装箱发往 B 厂。

2. **我司在电脑端加密合成固件并锁定离线烧录器**
   - **一键生成安全启动与硬件加密固件（纯 Python 工具，无需 C 编译环境）**：利用安装 `esptool` 时附带的 `espsecure.py` 工具，在终端依次执行以下 4 步（所有密钥文件务必做好多地离线备份，**`secure_boot_signing_key.pem` 严禁外发**）：

     ```bash
     # 1. 生成安全启动签名私钥 & Flash 硬件加密密钥
     espsecure.py generate_signing_key --version 2 secure_boot_signing_key.pem
     espsecure.py generate_flash_encryption_key my_flash_encryption_key.bin

     # 2. 给 A 厂的可执行程序盖签名章（分区表和 .espdl 模型无需签名, 模型文件的防篡改与防窃取，主要靠芯片硬件 Flash 加密以及受签名保护的主程序 app_signed.bin 来间接保障）
     espsecure.py sign_data --version 2 --keyfile secure_boot_signing_key.pem --output bootloader_signed.bin bootloader.bin
     espsecure.py sign_data --version 2 --keyfile secure_boot_signing_key.pem --output app_signed.bin app.bin

     # 3. 合并真模型并用 AES-XTS 算法预加密为整包密文
     esptool.py --chip esp32s3 merge_bin -o final_all.bin 0x0 bootloader_signed.bin 0x8000 partition-table.bin 0x10000 app_signed.bin 0x310000 real_model.espdl
     espsecure.py encrypt_flash_data --aes_xts --keyfile my_flash_encryption_key.bin --address 0x0 --output final_all_encrypted.bin final_all.bin

     # 4. 导出公钥摘要（替代私钥交付给烧录器用于烧断芯片熔丝）
     espsecure.py digest_sbv2_public_key --keyfile secure_boot_signing_key.pem -o sbv2_digest.bin
     ```

   - **锁定离线烧录器并寄往 B 厂**：采购一台支持加密与次数限制的离线烧录器，在电脑端将 **`final_all_encrypted.bin`**（加密固件）、**`my_flash_encryption_key.bin`**（加密密钥）和 **`sbv2_digest.bin`**（公钥摘要）写入烧录器，设置高强度密码锁定（禁止任何人从烧录器导出 `.bin` 文件），并设定允许烧录的总次数（例如首批做 5,000 台则设上限 5,100 次，预留 2% 正常产线损耗）后寄给 B 厂。
   - **不可逆操作提示**：A 厂在 ESP-IDF 配置菜单（`menuconfig`）中勾选的 **Flash Encryption（Release 量产模式）**，会在编译时把“量产硬件锁死指令”写进引导程序（`bootloader.bin`）里；当 B 厂产线用离线烧录器第一次给空白主板刷入密钥并通电启动时，芯片硬件会自动执行这条指令，将内部一次性物理熔丝（**eFuse**）彻底烧断。熔丝一旦烧断，芯片的硬件加密就永久锁死在开启状态——既无法再通过任何命令关闭加密，也物理切断了外部串口读取通道，且芯片从此只认经过我司 `secure_boot_signing_key.pem` 私钥签名的固件（日常调试用的开发板切勿用此固件烧录，否则板子将无法再随意刷写测试代码）。同时，务必将 `secure_boot_signing_key.pem` 做好多地离线备份，一旦丢失，已出货设备未来将无法接收任何 OTA 固件升级。
   - **量产后如何进行 OTA 远程升级**：
     - **注意事项**：引导程序（`bootloader.bin`）和分区表（`partition-table.bin`）在出厂首次烧录时就已经固定并被硬件锁死，远程 OTA 升级只需更新主程序（`app_v2_signed.bin`）和独立模型分区（`real_model_v2.espdl`），一旦在远程升级中改动前两者，不仅芯片安全机制不允许，中途断电或地址偏移还会直接导致玩具变砖。
     - **A 厂（负责编译新版主程序与接入开机检查逻辑）**：当需要修复驱动 Bug 或迭代硬件功能时，修改 C 代码并编译出新的未签名程序 `app_v2.bin` 发给我司；同时在固件中编写开机联网后的版本检查逻辑（向我司后端发起 HTTP GET 请求，下载新文件并写入 Flash）。

       ```python
         """
         【使用的 HTTP 库说明】
         这里使用的是 MicroPython 官方内置的 `urequests` 库（新版固件里也直接叫 `requests`）。
         它底层直接封装了单片机的 `socket` 和 `ssl` 模块，体积极小，支持用 resp.raw.read() 一小块一小块地流式读取大文件，
         避免把整个文件一次性读进内存导致开发板报 MemoryError（内存溢出）。
         """
         import urequests as requests
         import hashlib
         import os
         import machine

         CHECK_API = "https://api.example.com/api/toy/ota/check"

         def download_and_verify(url, target_path, expected_sha256):
             resp = requests.get(url)
             hasher = hashlib.sha256()
             tmp_path = target_path + ".tmp" # 先存成临时文件，防止下载到一半断电把旧文件搞坏

             # 每次只从网络读 1KB 写入 Flash 并同步计算哈希值，非常省内存
             with open(tmp_path, "wb") as f:
                 while True:
                     chunk = resp.raw.read(1024)
                     if not chunk:
                         break
                     f.write(chunk)
                     hasher.update(chunk)
             resp.close()

             # 算出来的指纹和 Java 后端返回的一致，才把临时文件改名为正式文件覆盖旧版
             actual_sha256 = "".join("{:02x}".format(b) for b in hasher.digest())
             if actual_sha256 == expected_sha256:
                 os.rename(tmp_path, target_path)
                 return True

             os.remove(tmp_path) # 指纹对不上说明下载损坏，直接删掉临时文件
             return False

         def check_ota_on_boot(cur_app_ver="1.0.0", cur_model_ver="1.0.0"):
             # 说明：在前期 MicroPython 原型阶段，板子上跑的是 Python 脚本和 weights.bin（还不是量产的 C 固件和 .espdl），
             # 但我们可以用一模一样的 Java 接口把“自动检查 -> 流式下载 -> 哈希校验 -> 重启生效”的完整链路提前跑通。
             resp = requests.get(f"{CHECK_API}?appVer={cur_app_ver}&modelVer={cur_model_ver}")
             data = resp.json()
             resp.close()

             need_reboot = False
             # 1. 如果业务代码有更新（对应量产阶段的 app_v2_signed.bin）
             if data["app"]["needUpdate"]:
                 if download_and_verify(data["app"]["url"], "app.mpy", data["app"]["sha256"]):
                     need_reboot = True

             # 2. 如果强化学习模型有更新（对应量产阶段的 real_model_v2.espdl）
             if data["model"]["needUpdate"]:
                 if download_and_verify(data["model"]["url"], "weights.bin", data["model"]["sha256"]):
                     need_reboot = True

             if need_reboot:
                 machine.reset() # 重启开发板，加载新版业务代码和模型
       ```

       ```c
         // 【使用的 HTTP 库说明】
         // 1. `esp_http_client`：乐鑫 ESP-IDF 官方底层 HTTP/HTTPS 客户端（底层基于 lwIP 网络栈 + mbedTLS 加密库），
         //    这里用来向 Java 后端查询版本 JSON，以及把新版模型 real_model_v2.espdl 下载到内存里。
         // 2. `esp_https_ota`：乐鑫官方高层固件升级组件（内部自动调用了 esp_http_client 和分区写入接口），
         //    专门用来升级主程序 app_v2_signed.bin —— 它会边下载边调用芯片硬件加密引擎存进备用分区，并在重启前自动校验我司私钥签名。
         // 3. `secure_boot_signing_key.pem`： 作为私钥，永远留在你们本地电脑上；而量产刷机时，芯片内部熔丝（eFuse）里已经永久烧录了它对应的公钥指纹（sbv2_digest.bin）。
         #include <string.h>
         #include "esp_http_client.h"
         #include "esp_https_ota.h"
         #include "esp_partition.h"
         #include "esp_heap_caps.h"
         #include "mbedtls/sha256.h"
         #include "cJSON.h"

         void check_ota_on_boot(const char *cur_app_ver, const char *cur_model_ver) {
             // ================= 第一步：请求 Java 后端检查有没有新版本 =================
             char check_url[256];
             snprintf(check_url, sizeof(check_url),
                      "https://api.example.com/api/toy/ota/check?appVer=%s&modelVer=%s",
                      cur_app_ver, cur_model_ver);

             char json_buf[1024] = {0};
             esp_http_client_config_t chk_cfg = { .url = check_url };
             esp_http_client_handle_t client = esp_http_client_init(&chk_cfg);
             esp_http_client_open(client, 0);
             esp_http_client_fetch_headers(client);
             esp_http_client_read(client, json_buf, sizeof(json_buf) - 1);
             esp_http_client_cleanup(client);

             // 解析 Java 后端返回的 JSON，取出 app 和 model 的更新标志与下载地址
             cJSON *root = cJSON_Parse(json_buf);
             if (!root) return;
             cJSON *app_obj = cJSON_GetObjectItem(root, "app");
             cJSON *mod_obj = cJSON_GetObjectItem(root, "model");

             // ================= 第二步：如果有新版主程序，下载并升级 app_v2_signed.bin =================
             if (cJSON_IsTrue(cJSON_GetObjectItem(app_obj, "needUpdate"))) {
                 const char *app_url = cJSON_GetObjectItem(app_obj, "url")->valuestring; // 即 app_v2_signed.bin 的地址
                 esp_http_client_config_t ota_http_cfg = { .url = app_url };
                 esp_https_ota_config_t ota_cfg = { .http_config = &ota_http_cfg };

                 // 关键点：服务器上的 app_v2_signed.bin 是明文+签名，芯片调用 esp_https_ota 下载时：
                 // 1) 芯片熔丝里的 Flash Encryption 硬件引擎会自动边下载边加密成密文写入备用程序分区；
                 // 2) 写完后芯片自动用熔丝里的公钥摘要校验我司私钥签名，假固件或篡改固件直接拒收；
                 // 3) 校验通过后自动切换启动分区，重启即运行新版程序。
                 if (esp_https_ota(&ota_cfg) == ESP_OK) {
                     cJSON_Delete(root);
                     esp_restart();
                 }
             }

             // ================= 第三步：如果有新版模型，下载并覆盖写入 real_model_v2.espdl =================
             if (cJSON_IsTrue(cJSON_GetObjectItem(mod_obj, "needUpdate"))) {
                 const char *mod_url = cJSON_GetObjectItem(mod_obj, "url")->valuestring; // 即 real_model_v2.espdl 的地址
                 const char *expected_sha256 = cJSON_GetObjectItem(mod_obj, "sha256")->valuestring;

                 // 1. 先在 8MB 外部大内存 (PSRAM) 里开辟 512KB 缓冲区（清零初始化，方便后面凑齐 16 字节对齐）
                 // 为什么要先放内存而不是直接往 Flash 写？防止下载到一半突然断电，把旧模型擦了新模型又没下完导致玩具瘫痪
                 uint8_t *psram_buf = heap_caps_calloc(512 * 1024, 1, MALLOC_CAP_SPIRAM);
                 esp_http_client_config_t mod_cfg = { .url = mod_url };
                 esp_http_client_handle_t mod_client = esp_http_client_init(&mod_cfg);
                 esp_http_client_open(mod_client, 0);
                 esp_http_client_fetch_headers(mod_client);
                 int model_len = esp_http_client_read_response(mod_client, (char *)psram_buf, 512 * 1024);
                 esp_http_client_cleanup(mod_client);

                 // 2. 调用芯片硬件加速的 SHA-256 计算下载数据的指纹，转成 64 位十六进制字符串
                 uint8_t raw_hash[32];
                 char actual_sha256[65] = {0};
                 mbedtls_sha256(psram_buf, model_len, raw_hash, 0);
                 for (int i = 0; i < 32; i++) sprintf(actual_sha256 + i * 2, "%02x", raw_hash[i]);

                 // 3. 指纹和 Java 后端返回的一模一样，才动刀擦写 Flash 里的 "model" 分区 (0x310000)
                 if (model_len > 0 && strcmp(actual_sha256, expected_sha256) == 0) {
                     const esp_partition_t *part = esp_partition_find_first(
                         ESP_PARTITION_TYPE_DATA, ESP_PARTITION_SUBTYPE_ANY, "model");
                     esp_partition_erase_range(part, 0, part->size);

                     // 硬件 AES-XTS 加密要求写入长度必须是 16 字节的整数倍（不足部分前面 calloc 已自动补 0）
                     size_t aligned_len = (model_len + 15) & ~15;
                     // 关键点：调用 esp_partition_write 写入的瞬间，芯片硬件加密引擎会自动把明文模型变成密文存进 Flash！
                     esp_partition_write(part, 0, psram_buf, aligned_len);
                 }
                 heap_caps_free(psram_buf);
             }

             cJSON_Delete(root);
         }
       ```

     - **我司（负责程序签名、模型指纹生成与后台发布）**：升级服务器本质就是一套**普通的 Java（Spring Boot）后端服务 + 文件存储（阿里云 OSS / 谷歌云 GCS）**。我司在电脑端对新版主程序签名、对新版模型生成 SHA-256 校验码（**两者均无需手动预加密**），随后上传`app_v2_signed.bin`, `real_model_v2.espdl`和相应的版本号到 Java 服务器即可：

       ```bash
       # 1. 升级主程序：用私钥给 A 厂的 app_v2.bin 签名（芯片写入时会自动硬件加密）
       espsecure.py sign_data --version 2 --keyfile secure_boot_signing_key.pem --output app_v2_signed.bin app_v2.bin

       # 2. 升级模型：生成新版模型的 SHA-256 指纹码（用于防下载损坏，同样无需手动加密）
       shasum -a 256 real_model_v2.espdl
       ```

       ```java
         /**
         * 1. 签名必须永远在我司本地电脑上离线敲 espsecure.py 完成，传给 Java 后端的必须是已经签好名的 app_v2_signed.bin。
         * 2. 绝不能把secure_boot_signing_key.pem 上传到 Java 服务器去去验证 app_v2_signed.bin 的签名
         * 3. 芯片的 Secure Boot V2 机制只认程序代码，不管数据分区，所以 .espdl 模型文件无法用 secure_boot_signing_key.pem 签名。
         * 4. 板侧仅核对下载到 PSRAM 内存里的模型文件指纹与 Java 后端下发的 sha256 完全一致,确保完整无损后再写入加密分区。
         */
         import org.springframework.http.MediaType;
         import org.springframework.web.bind.annotation.*;
         import org.springframework.web.multipart.MultipartFile;
         import java.security.MessageDigest;
         import java.util.HexFormat;
         import java.util.concurrent.atomic.AtomicReference;

         @RestController
         @RequestMapping("/api/toy/ota")
         public class OtaController {

             // 用 Java 25 的 record 定义返回给玩具的 JSON 数据结构（不可变、代码极简）
             public record Artifact(String version, String url, String sha256) {}
             public record ReleaseState(Artifact app, Artifact model) {}
             public record ItemStatus(String latestVer, boolean needUpdate, String url, String sha256) {}
             public record OtaResponse(ItemStatus app, ItemStatus model) {}

             // 内存里保存当前线上最新发布的版本（实际生产环境可存进 MySQL 或 Redis，重启不丢失）
             private final AtomicReference<ReleaseState> currentRelease = new AtomicReference<>(
                 new ReleaseState(
                     new Artifact("1.0.0", "https://cdn.example.com/ota/app_v1_signed.bin", ""),
                     new Artifact("1.0.0", "https://cdn.example.com/ota/real_model_v1.espdl", "")
                 )
             );

             /**
              * 【我司管理后台调用】一键发布新固件或新模型：
              * 只需在后台页面上传：
              *   1) 签名后的主程序 app_v2_signed.bin + 版本号 "2.0.0"
              *   2) 新训练的模型 real_model_v2.espdl + 版本号 "2.0.0"
              * 注意：这两个文件上传前【都不需要】用加密密钥预加密！玩具下载写入 Flash 时，芯片硬件会自动加密。
              */
             @PostMapping(value = "/publish", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
             public ReleaseState publish(
                     @RequestPart(required = false) MultipartFile appFile,   // 传入 app_v2_signed.bin
                     @RequestParam(required = false) String appVer,        // 传入 "2.0.0"
                     @RequestPart(required = false) MultipartFile modelFile, // 传入 real_model_v2.espdl
                     @RequestParam(required = false) String modelVer) throws Exception {

                 ReleaseState prev = currentRelease.get();
                 // 哪个文件有上传，就重新计算指纹并推到云存储，没上传的保持原版本不变
                 Artifact nextApp = (appFile != null && appVer != null)
                         ? uploadToOssOrGcs(appFile, appVer) : prev.app();
                 Artifact nextModel = (modelFile != null && modelVer != null)
                         ? uploadToOssOrGcs(modelFile, modelVer) : prev.model();

                 ReleaseState updated = new ReleaseState(nextApp, nextModel);
                 currentRelease.set(updated);
                 return updated;
             }

             /**
              * 【玩具开机联网后调用】检查有没有新版本：
              * 玩具请求示例：GET /api/toy/ota/check?appVer=1.0.0&modelVer=1.0.0
              */
             @GetMapping("/check")
             public OtaResponse checkUpdate(@RequestParam String appVer, @RequestParam String modelVer) {
                 ReleaseState state = currentRelease.get();
                 return new OtaResponse(
                     // 对比玩具当前的 appVer 和线上最新版本，不一致就把 needUpdate 设为 true
                     new ItemStatus(state.app().version(), !state.app().version().equals(appVer), state.app().url(), state.app().sha256()),
                     // 对比玩具当前的 modelVer 和线上最新版本，不一致就把 needUpdate 设为 true
                     new ItemStatus(state.model().version(), !state.model().version().equals(modelVer), state.model().url(), state.model().sha256())
                 );
             }

             // 内部工具方法：自动算好文件的 SHA-256 指纹码，并把文件传到阿里云 OSS 或 Google Cloud Storage
             private Artifact uploadToOssOrGcs(MultipartFile file, String version) throws Exception {
                 byte[] bytes = file.getBytes();
                 // 自动生成 64 位小写 SHA-256 指纹，供玩具下载后核对文件有没有传残缺
                 String sha256 = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
                 String objectKey = "ota/" + version + "/" + file.getOriginalFilename();
                 // TODO: 这里调用云存储 SDK 把 bytes 上传到桶里，例如：
                 // 阿里云 OSS: ossClient.putObject(bucketName, objectKey, new ByteArrayInputStream(bytes));
                 // 谷歌云 GCS: storage.create(BlobInfo.newBuilder(bucketName, objectKey).build(), bytes);
                 return new Artifact(version, "https://cdn.example.com/" + objectKey, sha256);
             }
         }
       ```

3. **B 厂测试架一键刷机、整机组装与全检**
   - **装壳前 2 秒加密刷机**：B 厂在组装线上配置一台**弹簧探针测试架（Pogo Pins）**，连上我司的离线烧录器。工人把空白主板往测试架定位槽里一放、压下手柄按一下按钮，探针顶住主板背面的测试点，约 2 秒钟就自动刷入真模型，并烧断芯片内部的 eFuse 熔丝开启硬件加密锁（开启后芯片内部变成密文，外部串口读取功能被物理切断）。
   - **整机组装与 100% 逐台全检**：刷好机的主板立刻装入注塑外壳、接好舵机和电池。B 厂质检员按照我司编写的《出厂检验 SOP》，对每一台玩具逐一通电测试——检查开机提示音、四个方向动作是否流畅不卡顿、手机能否正常搜到热点并控制，测试合格后贴标装箱。
4. **我司出货前 AQL 抽检**
   - 每批大货准备出厂前，我司派工程师到 B 厂（或让 B 厂随机抽取 20～50 台寄回我司），按照行业通用的 AQL 抽样标准开箱复测外观与 AI 动作。抽检合格后，我司才支付尾款并放行出货。

---

### 阶段四：大后期规模化升级（乐鑫官方代理商原厂预烧录）

当产品市场验证成功、单批次出货量稳定达到 **3,000～5,000 台以上**时，我们可以把加密烧录环节进一步前置到芯片原厂，省去 B 厂产线刷机的人工和时间。

1. **原厂预烧录与定制料号**：我们直接把配置好硬件加密的 `final_all.bin` 提交给**乐鑫官方授权代理商**，每片模组只需多付几毛钱加工费，乐鑫原厂在模组出厂前就直接把密文固件写进芯片并锁定硬件加密，生成一个**我司专属的定制料号（Custom Part Number）**。
2. **严格卡死采购审批权**：我们与乐鑫代理商书面约定，**没有我司的签字或邮件授权函，任何第三方（包括 A 厂）拿着钱也买不到这个定制料号**。A 厂每次下单采购模组，我们只按实际订单数量加上 1%～2% 的贴片损耗批准放行；如果贴片过程中烤坏或摔坏了几十片模组，A 厂必须把坏片退回我司清点核销后才能增补，彻底杜绝多余带程序模组流向黑市。
3. **极简组装出货**：A 厂贴好片后直接发给 B 厂，B 厂省去烧录工位，装壳、测试、包装即可直接出货。

---

## 四、 三方核心职责与防泄密、防绑定红线总表

| 合作方                     | 具体开发与生产任务                                                                                                                                                                                                                                                     | 合同与知识产权保护红线                                                                                                                                                                                                                 |
| :------------------------- | :--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **我司（品牌与算法方）**   | 1. 负责强化学习算法训练、MicroPython 原型验证及真实物理参数标定。<br>2. 负责导出 `dummy_model.espdl`（联调用）与 `real_model.espdl`（量产用）。<br>3. 负责合并 `final_all.bin`、配置芯片加密、管理限次离线烧录器权限。<br>4. 编写《出厂检验 SOP》并执行大货 AQL 抽检。 | 1. 强化学习模型源码与真实权重**始终留在我司电脑中**，绝不外发。<br>2. 在结构定型后、交付联调前，**优先申请外观设计专利与实用新型专利**，从法律层面封死外观与机械结构抄袭。<br>3. 掌握乐鑫预烧录专属料号的唯一采购审批权。              |
| **A 厂（电子方案商）**     | 1. 基于乐鑫官方认证模组定制主板 PCB，预留背面铜箔测试点。<br>2. 用 ESP-IDF (C/C++) 重写底层驱动、网页服务与业务逻辑，按约定 Flash 分区加载模型。<br>3. 负责 PCBA 贴片加工及硬件电路产测，向 B 厂发运合格的空白主板。                                                   | 1. 签订**“阶梯释放源码”协议**：前期不买断源码以节省约 20%～35% 研发费，约定累计采购 PCBA 满 **5,000 片**后，免费无条件移交完整可编译 C 工程源码及 PCB/BOM 生产文件。<br>2. 严禁在交付源码中包含任何对方自制的闭源静态库（`.a` 文件）。 |
| **B 厂（注塑组装一体厂）** | 1. 开模前配合制作 CNC 工程塑料手板（ABS/PC/POM）。<br>2. 负责制造注塑钢模及大批量注塑塑料外壳。<br>3. 在产线上用弹簧探针测试架 + 我司限次加密烧录器完成刷机。<br>4. 负责整机组装、逐台功能全检及成品包装。                                                             | 1. 我司直接支付开模费，合同明确**注塑模具所有权与 3D 结构图纸（STEP）自第一天起归我司所有**，随时可转厂。<br>2. 产线工人仅操作受密码和次数限制的加密烧录器，无法导出固件文件，也无法超额私自生产。                                     |

---
