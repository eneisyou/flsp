# 原始个人 3D 肖像模型放置指南（大体积文件已被根目录 `.gitignore` 忽略）

> 本目录对应 `blend/src/blend/core/paths.py` 中 `BlendPaths.raw_dir`，仅用于在本地存放个人 3D 原始输入文件。

- **个人 3D 肖像（对接 `doc/vision.md` 与 `react/lib_ui/src/stage/AvatarStage.jsx`）**：
  - 将照片生 3D 工具导出的原始高模放到：`blend/assets/raw/avatar/self.glb`
  - 运行以下命令，由 `blend/src/blend/avatar/pipeline.py` 自动完成减面、归零缩放、黑·青·橙三点光棚打光并渲染 96 张透明背景 `.webp` 序列帧（默认输出到 `blend/assets/exported/avatar/`）：
    ```bash
    cd blend
    uv run jaxp-blend avatar --input-glb assets/raw/avatar/self.glb --frames 96
    ```
- MicroDuck 15-DoF 外部部件加工已按领域边界解耦迁至 `robot/model/assets/raw/`。
