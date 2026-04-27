# payment_security（课堂演示项目）

本项目是「支付安全」教学/演示工程：前端 React + Ant Design，后端 Java Spring Boot + SQLite（本地），覆盖登录/钱包/商品购买/背包，并包含防重放、幂等与密钥管理（keyring）等安全要点。

## 目录结构

- `backend/`：Spring Boot 后端（HTTPS 8443，SQLite `paysec.db`）
- `frontend/`：Vite 前端（开发端口 5173）
- `docs/`：系统现状与课堂讲解稿（见 `docs/system-summary.md`）
- `scripts/`：e2e/启动脚本（包含一键重启）

## 环境要求

- **Node.js**：建议 18+（本机已能跑 Vite）
- **Java**：建议 17+（你当前环境可用）
- **Maven**：用于启动/编译后端
- **Windows PowerShell**：本 README 的命令以 PowerShell 为例

## 快速启动（开发模式）

### 方式 A：一键重启（推荐）

在项目根目录执行：

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\restart-dev.ps1
```

启动后：

- 前端：`https://localhost:5173`
- 后端：`https://localhost:8443`

> 说明：本项目后端是自签 HTTPS，浏览器首次访问会提示不安全，手动信任即可。

### 方式 B：分别启动

1) 启动后端（带 keyring 模式）

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\run-backend-keyring.ps1
```

2) 启动前端

```powershell
Set-Location .\frontend
npm install
npm run dev -- --host
```

## 配置说明（安全相关）

### HTTPS（后端）

- 端口：`8443`
- keystore：`backend/src/main/resources/keystore.p12`
- 密码（可通过环境变量注入）：
  - `SSL_KEYSTORE_PASSWORD`

### 机密外部化 + fail fast

后端关键配置位于 `backend/src/main/resources/application.properties`：

- `APP_DEVICE_HMAC_KEY`
- `APP_TX_HMAC_MASTER_KEY` / `APP_TX_HMAC_MASTER_KEYS`
- `APP_REQUIRE_SECRETS=true` 时，会进行启动校验（缺失/弱机密直接启动失败）

### Tx HMAC keyring（热加载/可选轮换）

默认由脚本启用：

- `APP_TX_KEYRING_ENABLED=true`
- `APP_TX_KEYRING_BOOTSTRAP_IF_MISSING=true`

可选启用自动轮换：

- `APP_TX_KEYRING_ROTATE_ENABLED=true`

keyring 文件默认位置：

- `backend/keys/tx-hmac-keyring.json`

## e2e（付费购买回归）

后端启动后，在项目根目录执行：

```powershell
node .\scripts\e2e-paid-purchase.mjs
```

脚本会自动注册、建户、下单并完成付费购买（HTTPS 自签已在脚本里关闭校验）。

## 课堂讲解材料

详见：

- `docs/system-summary.md`（包含：防重放/幂等/防并发/参数绑定/密钥管理/RSA+AEs 加密/总结）

## 打包与分发

### 生成压缩包

在项目根目录执行（会排除 `node_modules` / `dist` / 后端 `target` 等构建产物）：

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "if(Test-Path .\\payment_security.zip){Remove-Item .\\payment_security.zip -Force};" ^
  "$exclude=@('frontend\\node_modules\\*','frontend\\dist\\*','backend\\target\\*','**\\*.log','**\\.DS_Store');" ^
  "Compress-Archive -Path backend,frontend,docs,scripts,tools,README.md -DestinationPath payment_security.zip -Force"
```

生成文件：

- `payment_security.zip`

