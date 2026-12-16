# PVE 独立物理机只读监控接入说明

## 1. 创建只读 API Token

1. 登录 Proxmox VE Web 后台，进入 **数据中心 → 权限 → 用户**（可选新建专用用户 `framepad@pve`，或复用现有低权限用户）。
2. 进入 **数据中心 → 权限 → API 令牌**，点击 **添加**：
   - 用户：`framepad@pve`（或实际用户名）
   - 令牌 ID：`ro`
   - **特权分离**：取消勾选（或单独给令牌授予 `PVEAuditor`）
3. 进入 **数据中心 → 权限 → 添加 → API 令牌权限**：
   - 路径：`/`
   - API 令牌：`framepad@pve!ro`
   - 角色：**`PVEAuditor`**（纯只读权限，不可修改或启停虚拟机）
4. 记录生成的 `Authorization` 请求头格式：
   ```text
   PVEAPIToken=framepad@pve!ro=<你的UUID密钥>
   ```

## 2. FramePad 拉取的核心只读接口

- `GET https://<pve-ip>:8006/api2/json/nodes/{node}/status`：CPU 使用率、LoadAvg、内存、Rootfs、运行时长
- `GET https://<pve-ip>:8006/api2/json/nodes/{node}/qemu`：KVM 虚拟机列表与资源占用
- `GET https://<pve-ip>:8006/api2/json/nodes/{node}/lxc`：LXC 容器列表与资源占用
- `GET https://<pve-ip>:8006/api2/json/nodes/{node}/storage`：存储池容量

> 注：PVE 默认使用自签名 HTTPS 证书，在 FramePad 设置页开启「允许自签名证书」即可直连 `:8006`。

## 3. （可选）补充物理机硬件温度

PVE 原生 `/status` API 不包含 CPU 温度传感器；如需在 FramePad 展示 PVE 主板/CPU 温度，可在 PVE 宿主机安装只读 `glances` 服务（监听 `61208`）：

```bash
apt update && apt install -y glances lm-sensors
sensors-detect --auto
glances -w -p 61208 --disable-webui
```
