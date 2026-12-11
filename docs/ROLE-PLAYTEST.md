# 《失血》角色与疾病测试版

这是用于验证框架的测试玩法，不是正式疾病数值。使用 Minecraft 1.21.1 Fabric、Java 21，前置保持项目原有配置。骨密度、肌肉密度和物品栏限制不属于《失血》，这次也不在 VoidSalvage 实装它们。

## 游戏里验收

新建带作弊的测试世界，或在已有单人世界中临时开启作弊。联机编辑和测试需要 OP 2。

1. 输入 `/loseblood status`：默认角色 `lose_blood:baseline`，满血容量 100，并显示角色文案。也可以用 `/attribute @s lose_blood:blood_capacity get` 验证这是原版属性系统里的属性。
2. 输入 `/loseblood test 0.4`：模拟当前已失血 40%，默认角色阈值为 25%，触发一个可见的测试状态效果。再用 `status` 查看剩余病程与当前血量。这个效果不扣原版生命、不改原版战斗数值。
3. 输入 `/loseblood test reset` 清理测试状态，随后 `/loseblood role lose_blood:resilient` 和 `/loseblood test 0.4`。角色 B 容量 140，阈值 60%，同样 40% 不触发。改用 `/loseblood test 0.7` 应触发。
4. 输入 `/loseblood editor` 打开 LDLib2 角色编辑器。选角色 B，将阈值改成 `0.3`，也可编辑持续时间、血容量、增加或删除表现文案。保存成功后退出界面，再 reset 并测试 40%，这次应触发。`status` 应显示新文案。重新进世界确认改动仍在；载入数据包值后再次保存可移除当前角色覆盖。
5. 尝试把阈值填成 `1.5` 或把持续时间填成小数，编辑不应生效。正常编辑不需要 `/reload`。

## 人形血量 HUD

客户端首次启动生成 `config/lose_blood-client.json`（开发环境在版本模块的 `run/config/` 下）。默认左下角，红色液面表示剩余血量；下方数字是当前血量 / 最大血容量。HUD 不使用原版心数或测试疾病的剩余时间来推算血量。

```json
{
  "enabled": true,
  "anchor": "BOTTOM_LEFT",
  "xOffset": 10,
  "yOffset": -12,
  "showNumbers": true
}
```

`anchor` 可选 `TOP_LEFT`、`TOP_RIGHT`、`BOTTOM_LEFT`、`BOTTOM_RIGHT`；偏移按 GUI 像素计，`xOffset` 向右为正、`yOffset` 向下为正，位置会限制在画面内。例如 `TOP_RIGHT` 配 `-12, 12` 可移到右上。保存后在游戏内运行 `/loseblood_client hud_reload`（无需 OP）；格式错误会保留旧设置。物品检索调试命令已迁移到 `/loseblood_client items`，`/loseblood` 留给服务端命令。

验收：先选测试角色 A 并 `/loseblood test reset`，HUD 应显示 `100.0 / 100.0`；`/loseblood test 0.4` 后应为 `60.0 / 100.0`，液面降低并有轻微波动；用上述配置移动到右上并重读，HUD 应换位置且数值不变。按 F1 隐藏 HUD，再按一次恢复。

## 数据包与保存

角色文件放在 `data/<命名空间>/lose_blood/roles/<角色路径>.json`。优先级为疾病代码默认值 → 数据包角色配置 → 当前存档覆盖。只有已注册疾病和字段能被数据包配置。`presentation` 是有序纯文本列表；覆盖层显式写 `[]` 表示清空列表。文件示例见 [baseline](<../src/main/resources/data/lose_blood/lose_blood/roles/baseline.json>) 和 [resilient](<../src/main/resources/data/lose_blood/lose_blood/roles/resilient.json>)。

`/reload` 重新加载角色数据；角色数据校验失败时保留上一份有效配置，服务端日志会指出文件和字段。编辑器保存的是与数据包值不同的字段，位于当前世界的 `data/lose_blood/role_overrides.json`，不会改写数据包。联机编辑用版本号检查，旧界面不能覆盖别人刚保存的配置。刷新血容量时保留失血比例，已经触发的病程也不因保存或重载而重新计时。

## 开发构建

```powershell
.\gradlew.bat buildAll
.\gradlew.bat :1.21.1-fabric:runClient
```

若首次构建 Fabric 仓库超时，使用项目的网络辅助入口 `powershell -File tools/gw.ps1 buildAll`。本机 Maven 仓库需已发布 Fabric 版 CloudsLib。构建包含 `roleProfileSmoke`，覆盖默认值、参数继承、文案顺序、覆盖序列化及非法输入拒绝。
