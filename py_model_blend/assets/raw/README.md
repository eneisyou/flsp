# 原始 3D 模型放置指南（本目录下大体积模型文件已被 `.gitignore` 忽略）

> 本目录对应 `py_lib_common/src/py_lib_common/paths.py` 中 `WorkspacePaths.blend_raw_dir` 路径，仅用于在本地存放个人 3D 原始输入文件；根目录 `.gitignore` 已排除大体积 `.glb` / `.stl` / `.obj` 源文件，避免撑大 Git 仓库体积。

1. **个人 3D 肖像（对接 `doc/vision.md` 与 `fl_pkg_widget/lib/src/stage/avatar_stage.dart`）**：
   - 将照片生 3D 工具导出的原始高模放到：`py_model_blend/assets/raw/avatar/self.glb`
   - 运行以下命令，由 `py_model_blend/src/py_model_blend/avatar/pipeline.py` 自动完成减面、归零缩放、黑·青·橙三点光棚打光并渲染 96 张透明背景 `.webp` 序列帧（默认输出到 `py_model_blend/assets/exported/avatar/`）：
     ```bash
     uv run py-model-blend avatar --input-glb py_model_blend/assets/raw/avatar/self.glb --frames 96
     ```
2. **MicroDuck 15-DoF 外部部件二次加工（对接 `py_algo_duckrl/assets/microduck/`）**：
   - 将按刚体名精确命名的开源或自制部件网格（如 `trunk.stl`、`left_thigh.stl`、`head.stl`、`jaw_beak.stl` 等，支持 `.stl` / `.obj` / `.glb`，完整 16 节刚体名见 `py_lib_common/src/py_lib_common/microduck_spec.py`）放到：`py_model_blend/assets/raw/microduck/`
   - 运行以下命令，由 `py_model_blend/src/py_model_blend/microduck/pipeline.py` 自动按 `--unit-scale` 转米制、导出视觉网格与 `convex_hull` 凸包碰撞网格、生成 `duck.xml` + `scene.xml` + `manifest.json`，并保存可视化 `.blend` 快照：
     ```bash
     uv run py-model-blend microduck --unit-scale 0.001 --save-blend
     ```
