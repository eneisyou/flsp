# MicroDuck 15-DoF 外部部件网格放置指南（大体积文件已被根目录 `.gitignore` 忽略）

> 本目录对应 `robot/lib_common/src/robot_common/paths.py` 中 `WorkspacePaths.model_raw_dir`。

- 将按刚体名精确命名的开源或自制部件网格（如 `trunk.stl`、`left_thigh.stl`、`head.stl`、`jaw_beak.stl` 等，完整 16 节刚体名见 `robot/lib_common/src/robot_common/microduck_spec.py`）放到：`robot/model/assets/raw/microduck/`
- 在 `robot/` 目录运行以下命令，由 `robot/model/src/robot_model/pipeline.py` 自动按 `--unit-scale` 转米制、导出视觉网格与凸包碰撞网格，并写出 `robot/duckrl/assets/microduck/{duck.xml,scene.xml,manifest.json}`：
  ```bash
  cd robot
  uv run robot-model microduck --unit-scale 0.001 --save-blend
  ```
- 个人 3D 肖像渲染已按领域边界解耦迁至 `blend/assets/raw/`。
