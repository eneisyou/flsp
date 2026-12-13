# 原始 3D 模型放置指南（本目录下大体积模型文件已被 `.gitignore` 忽略）

1. **个人 3D 肖像（对接 `doc/vision.md`）**：
   - 将照片生 3D 网站导出的粗糙模型放到：`py_model_blend/assets/raw/avatar/self.glb`
   - 运行命令一键精修、黑青橙打光并渲染 96 张 `.webp` 序列帧：
     ```bash
     uv run py-model-blend avatar --input-glb py_model_blend/assets/raw/avatar/self.glb --frames 96
     ```
2. **MicroDuck 15-DoF 外部部件二次加工**：
   - 将按刚体命名的开源/自制部件网格（如 `trunk.stl`、`left_thigh.stl`、`head.stl`、`jaw_beak.stl` 等，完整刚体名见 `py_lib_common/src/py_lib_common/microduck_spec.py`）放到：`py_model_blend/assets/raw/microduck/`
   - 运行命令自动转米制、拆视觉/凸包碰撞网格并生成 `duck.xml` + `scene.xml`：
     ```bash
     uv run py-model-blend microduck --unit-scale 0.001 --save-blend
     ```
