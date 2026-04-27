## 系统现状总结（功能 + 安全）

本仓库实现「移动支付安全」教学 / Demo（前端 React + Ant Design；后端 Java + Spring Boot + SQLite），本文档是 **唯一总览**：只描述 **现有能力（功能）** 与 **现有安全机制/边界**。

---

## 1. 功能（现有能力）

### 1.1 前端页面

- `/register`：注册
- `/login`：登录
- `/wallet`：我的钱包（需登录；资产概览 + 账户卡片 + 创建钱包）
- `/shop`：购买（需登录）
- `/bag`：背包（需登录；一行 4 个商品卡片展示，含封面图/价格/购买时间/状态）

### 1.2 后端 API（核心）

- **健康检查**：`GET /api/health`（匿名）
- **认证**：`POST /api/auth/register`、`/login`、`/refresh`、`/logout`
- **商品目录**：`GET /api/products`（匿名）
- **账户 / 钱包**：`POST /api/accounts`、`GET /api/accounts`、`GET /api/accounts/{id}`
  - 创建钱包时会自动绑定首张演示银行卡
- **银行卡（钱包绑定）**
  - `GET /api/accounts/{accountId}/bank-cards`
  - `POST /api/accounts/{accountId}/bank-cards`（再领一张卡）
- **支付方式令牌化**
  - `POST /api/payment-methods/tokenize`：将「已绑定银行卡」签发为 `paymentMethodToken`（仅存 token 元数据；前端不接触 PAN）
- **服务端订单（报价权威）**
  - `POST /api/orders`：创建订单，返回 `orderId/amountCents/payee/amountYuan/expiresAt`
  - `GET /api/orders`、`GET /api/orders/{orderId}`：查询当前用户订单
- **购买（统一入口）**
  - `POST /api/purchases`：付费购买入口（金额必须 > 0，必须携带 `paymentProof(secure)` + `bankCardId` + `checkoutOrderId`）
  - `GET /api/purchases`：购买记录
  - `POST /api/purchases/{purchaseId}/refund`：退款（商户池 → 原钱包；需 `COMPLETED`）
- **背包（已购商品视图）**
  - `GET /api/inventory`：以购买记录为数据源，仅展示 `COMPLETED` 的购买
- **密钥 / 加密演示**
  - `GET /api/keys/rsa-public`（需登录）：用于前端构造加密载荷演示

---

## 2. 付费购买闭环（现有实现）

1. 前端 `POST /api/orders` 创建服务端订单（金额与 payee 以服务端为准）
2. 前端拉取/准备：
  - `POST /api/payment-methods/tokenize`（支付令牌）
  - `GET /api/keys/rsa-public`（RSA 公钥）
3. 前端构造 `paymentProof/secure`：
  - AES-GCM 加密敏感 JSON（含 `paymentMethodToken`）
  - RSA-OAEP 封装 AES 会话密钥
  - 对 canonical 参数做 HMAC-SHA256 签名
  - 携带 `timestamp + nonce`
4. 前端 `POST /api/purchases` 提交购买
5. 后端校验通过后：扣款、落库购买记录、将订单标记为已支付
6. 前端跳转 `/bag`，调用 `GET /api/inventory` 展示已购商品

---

## 3. 安全机制（现有能力）

### 3.1 身份认证与会话

- **口令**：BCrypt
- **JWT**：Access/Refresh（RS256）
- **Refresh token 落库**：支持撤销/轮换
- **设备绑定（Demo 版）**：refresh 与交易密钥 `kid` 会校验设备指纹一致性

### 3.2 交易完整性 / 防篡改

- **服务端订单报价**：金额与 `payee` 以 `POST /api/orders` 为准；购买时必须与订单一致
- **HMAC-SHA256**：对 canonical 参数验签（`signature_invalid`）
- **敏感字段加密**：AES-256-GCM + RSA-OAEP(SHA-256)（会话密钥封装 + AEAD）
- **交易签名 key 轮换（单机也按生产习惯）**：`app.tx.hmac-master-keys` 支持配置多把 master key（逗号分隔），验签可同时接受多把 key；签名使用首把 key（主 key）

### 3.3 防重放（anti-replay）

- **timestamp 时间窗**：允许偏移 ±5 分钟（`timestamp_out_of_range`）
- **nonce 去重（唯一约束替代“先查再写”）**
  - `nonce_records` 对 `(user_id, nonce)` 建唯一约束
  - 服务端直接插入；唯一约束冲突 → `nonce_replay`
  - 过期 nonce 由定时任务清理（避免每次请求都写 delete，降低 SQLite 写锁竞争）

### 3.4 并发与幂等（防重复扣款 / 防越权利用幂等键）

- **购买幂等**：`purchases.idempotencyKey` 唯一
- **转账幂等**：转账先抢占幂等键，再扣款/入账
- **退款幂等**：退款使用独立幂等键
- **幂等键绑定用户**：跨用户复用幂等键 → `idempotency_key_conflict`
- **幂等语义一致性**：同一幂等键若关键字段不一致（`accountId/amount/payee/productId`）→ `idempotency_key_mismatch`

---

## 4. SQLite 并发写入的工程化缓解（现有实现）

- 数据源 URL：启用 `busy_timeout` 与 `journal_mode=WAL`
- 关键写路径：对 SQLite busy 类错误做轻量重试（短暂退避）
- nonce：采用“唯一约束 + 直接插入 + 后台清理”，减少写热点

---

## 5. 安全边界 / 非生产项（与安全直接相关）

- **PAN 接口默认禁用**：旧接口 `GET /api/accounts/{accountId}/bank-cards/{cardId}/pan` 默认关闭（`app.demo.pan-api-enabled=false`），避免浏览器接触 PAN 明文；现已由令牌化替代
- **前端 localStorage**：Access/Refresh 存在 `localStorage` 有 XSS 风险（生产通常用 HttpOnly Cookie / 原生安全存储）
- **机密管理（演示 vs 生产）**：
  - 关键机密支持环境变量注入（例如 `APP_DEVICE_HMAC_KEY`、`APP_TX_HMAC_MASTER_KEY` / `APP_TX_HMAC_MASTER_KEYS`、`SSL_KEYSTORE_PASSWORD`）
  - 开启 `app.require-secrets=true`（或环境变量 `APP_REQUIRE_SECRETS=true`）时，缺失/弱口令（如 `dev-` 前缀、`changeit`、长度过短）会启动失败（fail fast）
- **SQLite 单写者特性**：吞吐与并发能力有限；当前缓解仅用于演示稳定性

---

## 6. 课堂讲解稿（文件 → 关键代码 → 讲解要点）

本节按“**文件 → 关键代码片段 → 课堂讲解要点**”组织，便于投屏逐段讲解。

### 6.1 防重放（nonce + timestamp 时间窗）

- **文件**：`backend/src/main/java/com/ns/paymentsecurity/service/security/NonceService.java`

```java
// ALLOWED_SKEW: ±5 分钟时间窗；NONCE_TTL: 6 分钟有效期
@Transactional(propagation = Propagation.REQUIRES_NEW)
public void validateAndStore(String userId, long timestampMillis, String nonce) {
  // 时间窗校验（防“旧包重放/时间回拨”）
  if (skew.compareTo(ALLOWED_SKEW) > 0) throw new IllegalArgumentException("timestamp_out_of_range");

  // 直接插入（依赖 (user_id, nonce) 唯一约束）；冲突即重放
  try { nonceRecordRepository.save(r); }
  catch (DataIntegrityViolationException e) { throw new IllegalArgumentException("nonce_replay"); }
}
```

- **讲解要点**
  - **为什么不用“先查再写”**：并发下会出现 TOCTOU（两请求同时查到不存在，再同时写入），导致重放/并发重复请求绕过。
  - **为什么 `REQUIRES_NEW`**：nonce 的写入独立提交，避免外层业务事务回滚导致 nonce 被“撤销”，从而可被重复利用。
  - **时间窗 + 去重**：时间窗防“长期重放”，nonce 唯一约束防“短期并发/短时间重复提交”。

- **文件**：`backend/src/main/java/com/ns/paymentsecurity/jobs/NonceCleanupJob.java`

```java
@Scheduled(fixedDelay = 60_000L)
@Transactional
public void cleanupExpired() {
  nonceRecordRepository.deleteExpiredBefore(Instant.now());
}
```

- **讲解要点**
  - 把清理从“每次请求都 delete”移到定时任务，减少写热点与锁冲突（尤其 SQLite）。

- **文件**：`backend/src/main/java/com/ns/paymentsecurity/service/PaymentInitiateVerificationService.java`

```java
public VerifiedSecurePayment verify(UserPrincipal p, InitiatePaymentRequest req) {
  nonceService.validateAndStore(p.userId(), req.timestamp(), req.nonce());
  // ... kid / device / user 校验 + HMAC 验签 + 解密 ...
}
```

- **讲解要点**
  - 防重放放在“安全边界层”最前面：任何后续业务（扣款/落库）之前先拒绝重放包。

### 6.2 参数绑定/参数化查询（SQL 注入防护）

- **结论**：当前仓库主要使用 **Spring Data JPA 方法派生** + **JPQL 命名参数**，未引入原生 SQL，符合参数化查询实践。

- **文件**：`backend/src/main/java/com/ns/paymentsecurity/repo/AccountRepository.java`

```java
@Query(
  "update Account a set a.balanceCents = a.balanceCents - :amount " +
  "where a.id = :accountId and a.balanceCents >= :amount")
int debitIfSufficient(@Param("accountId") String accountId, @Param("amount") long amount);
```

- **文件**：`backend/src/main/java/com/ns/paymentsecurity/repo/NonceRecordRepository.java`

```java
@Query("DELETE FROM NonceRecord n WHERE n.expiresAt < :now")
int deleteExpiredBefore(@Param("now") Instant now);
```

- **讲解要点**
  - `:amount / :accountId / :now` 走参数绑定，不会把输入拼接为 SQL 结构，避免注入。
  - “动态排序/字段名”属于结构注入风险点：若未来支持按字段排序，必须做字段白名单（参数绑定不覆盖此类风险）。

### 6.3 KMS / 密钥与机密管理（外部化 + fail fast + 可轮换）

- **文件**：`backend/src/main/resources/application.properties`

```properties
app.device.hmac-key=${APP_DEVICE_HMAC_KEY:dev-device-hmac-key-change-me}
app.tx.hmac-master-key=${APP_TX_HMAC_MASTER_KEY:dev-tx-hmac-master-key-change-me}
app.tx.keyring.enabled=${APP_TX_KEYRING_ENABLED:false}
app.require-secrets=${APP_REQUIRE_SECRETS:false}
```

- **讲解要点**
  - **外部化**：关键机密通过环境变量注入；代码仓库不携带生产机密。
  - **可轮换形态**：支持 keyring 模式（文件 provider + 热刷新），便于单机也模拟生产轮换流程。

- **文件**：`backend/src/main/java/com/ns/paymentsecurity/config/SecretsValidator.java`

```java
if (requireSecrets) {
  assertStrongSecret("app.device.hmac-key", deviceHmacKey);
  // keyring 模式：强制 keyring 文件存在；非 keyring：强制 master key(s) 强度合格
  if (txKeyRingEnabled) assertExistingFile("app.tx.keyring.path", txKeyRingPath);
  else assertStrongSecretList("app.tx.hmac-master-keys", txHmacMasterKeys);
}
```

- **讲解要点**
  - **fail fast**：生产模式（开关打开）下缺失/弱机密直接启动失败，防止“带着 demo key 上线”。

- **文件**：`backend/src/main/java/com/ns/paymentsecurity/service/TxHmacService.java`

```java
private final AtomicReference<byte[][]> masterKeysRef = new AtomicReference<>();

public boolean verify(String kid, String canonical, String signatureB64Url) {
  for (byte[] mk : masterKeysRef.get()) { /* 任一 key 验签通过即可 */ }
  return false;
}

public void updateMasterKeys(byte[][] newKeys) { masterKeysRef.set(newKeys); }
```

- **讲解要点**
  - **热更新**：把 master key 集合放进可更新引用，实现不重启轮换。
  - **轮换窗口**：签名用主 key；验签接受主 + 旧 key（平滑过渡）。

- **文件**：`backend/src/main/java/com/ns/paymentsecurity/jobs/TxKeyRingRefreshJob.java`

```java
@Scheduled(fixedDelayString = "${app.tx.keyring.refresh-ms:10000}")
public void refresh() {
  if (!enabled) return;
  TxKeyRing ring = provider.load();
  txHmacService.updateMasterKeys(TxKeyRingCodec.toMasterKeys(ring, System.currentTimeMillis()));
}
```

- **讲解要点**
  - **热加载来源解耦**：provider 可从文件/（未来 Vault）加载，不影响 HMAC 业务逻辑。

### 6.4 防并发/防重复扣款（幂等 + 原子更新 + 重试）

- **文件**：`backend/src/main/java/com/ns/paymentsecurity/service/purchase/SecurePurchaseWorkflowService.java`

```java
int maxAttempts = 5;
try { return executePaidWithCryptoTx(p, req); }
catch (CannotAcquireLockException | JpaSystemException e) {
  // SQLite busy 短暂退避重试（演示稳定性）
}
```

- **文件**：`backend/src/main/java/com/ns/paymentsecurity/service/ledger/TransferService.java`

```java
// 先插入 transfer 抢占幂等键（唯一约束）；再做扣款/入账
try { t = transferRepository.save(t); }
catch (DataIntegrityViolationException e) { return transferRepository.findByIdempotencyKey(idempotencyKey).get(); }

// 原子扣款：where balance >= amount（避免“先查余额再扣款”的并发穿透）
int debited = accountRepository.debitIfSufficient(fromAccountId, amountCents);
if (debited != 1) throw new IllegalArgumentException("insufficient_funds");
```

- **讲解要点**
  - **幂等键**：先抢占幂等键（唯一约束）避免并发重复执行。
  - **原子扣款**：余额校验与扣款在同一条更新语句完成，避免并发下余额被“穿透”。
  - **SQLite busy 重试**：只作为演示稳定性措施；生产数据库一般用更强的并发控制与隔离级别。

- **文件**：`backend/src/main/java/com/ns/paymentsecurity/service/purchase/PurchaseService.java`

```java
// 幂等键必须绑定到同一 user；否则会泄露他人的 purchaseId/transferId
if (existing.isPresent() && !userId.equals(existing.get().getUserId())) {
  throw new IllegalArgumentException("idempotency_key_conflict");
}
assertIdempotentRequestMatches(existing.get(), accountId, payee, productId, amountCents);
```

- **讲解要点**
  - 防“跨用户幂等键撞库”越权：幂等键不仅去重，还要绑定 user 并校验请求语义一致性。

### 6.5 防未授权（前后端双层）

- **后端（强制鉴权）文件**：`backend/src/main/java/com/ns/paymentsecurity/config/SecurityConfig.java`

```java
.requestMatchers("/api/health", "/api/auth/**").permitAll()
.requestMatchers(HttpMethod.GET, "/api/products").permitAll()
.anyRequest().authenticated()
```

- **讲解要点**
  - 后端永远是最终防线：未携带/无效 token 直接 401。
  - `/error` 放开避免反序列化/校验失败被误判为 401（课堂可解释“安全与可用性的边界”）。

- **前端（路由防护）文件**：`frontend/src/router.tsx`

```tsx
function RequireAuth({ children }: { children: ReactNode }) {
  if (!isAuthenticated()) return <Navigate to="/login" replace />
  // 再请求一次受保护接口确认后端仍认可登录态
  void api.get('/api/accounts').then(() => setPhase('in'), () => setPhase('out'))
  return <>{children}</>
}
```

- **讲解要点**
  - 前端的作用是“提升体验与降低误操作”，不是安全边界；真正授权校验在后端。

### 6.6 RSA/AES 加密主题（敏感字段加密 + 会话密钥封装）

- **目标**：让浏览器端提交“敏感字段”时，做到**机密性 + 完整性**，并把校验绑定到“服务端订单权威”（orderId/amount/payee/userId/timestamp）。

#### 6.6.1 前端如何构造加密载荷（WebCrypto）

- **文件**：`frontend/src/lib/crypto.ts`

```ts
// 1) 导入后端返回的 RSA 公钥（SPKI / X.509 DER base64）
export async function importRsaOaepPublicKeyFromDerBase64(derB64: string) {
  return await crypto.subtle.importKey(
    'spki',
    der,
    { name: 'RSA-OAEP', hash: 'SHA-256' },
    false,
    ['encrypt'],
  )
}

// 2) RSA-OAEP(SHA-256) 加密 AES 会话密钥（只用公钥做加密）
export async function rsaOaepEncrypt(publicKey: CryptoKey, data: Uint8Array) {
  const enc = await crypto.subtle.encrypt({ name: 'RSA-OAEP' }, publicKey, data)
  return base64UrlEncode(enc)
}

// 3) AES-GCM 加密敏感 JSON，并用 AAD 绑定上下文（orderId/userId/timestamp）
export async function aesGcmEncrypt(keyBytes: Uint8Array, plaintextUtf8: string, aadUtf8: string) {
  const iv = crypto.getRandomValues(new Uint8Array(12))
  const ct = await crypto.subtle.encrypt(
    { name: 'AES-GCM', iv, additionalData: aad, tagLength: 128 },
    key,
    pt,
  )
  return { ivB64Url, ciphertextB64Url }
}
```

- **文件**：`frontend/src/pages/ShopPage.tsx`

```ts
// AAD：把敏感密文绑定到订单 + 用户 + 时间戳（避免“挪用密文到别的订单/用户/时间”）
const aad = `orderId=${orderId}&userId=${userId}&timestamp=${timestamp}`
const sensitiveJson = JSON.stringify({ paymentMethodToken: pm.token })
const enc = await aesGcmEncrypt(aesKey, sensitiveJson, aad)
const encryptedKeyB64 = await rsaOaepEncrypt(rsaPk, aesKey)
```

- **讲解要点**
  - **为什么“RSA 加密 AES key + AES 加密数据”**：RSA 只适合封装小数据；大数据用 AES 更高效，这是经典的 hybrid encryption。
  - **为什么用 AES-GCM**：GCM 是 AEAD，同时提供机密性与完整性；密文被篡改会解密失败。
  - **AAD（Additional Authenticated Data）**：不加密但参与认证，常用来把密文绑定到业务上下文（订单/用户/时间戳），防止“搬运密文”。

#### 6.6.2 后端如何解密与校验（RSA 私钥 + OAEP 参数对齐）

- **文件**：`backend/src/main/java/com/ns/paymentsecurity/service/PaymentCryptoService.java`

```java
// 1) 用 RSA 私钥解包 AES 会话密钥（RSA-OAEP / SHA-256 + MGF1(SHA-256)）
public byte[] decryptSessionKeyRsaOaepSha256(String encryptedKeyB64) {
  OAEPParameterSpec oaep = new OAEPParameterSpec(
      "SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT);
  Cipher cipher = Cipher.getInstance("RSA/ECB/OAEPPadding");
  cipher.init(Cipher.DECRYPT_MODE, sk, oaep);
  return cipher.doFinal(enc);
}

// 2) 用 AES-GCM 解密敏感 JSON；AAD 不一致或密文篡改都会失败
public String decryptAesGcmUtf8(byte[] aesKey, String ivB64, String ciphertextB64, String aadUtf8) {
  cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, iv));
  cipher.updateAAD(aadUtf8.getBytes(StandardCharsets.UTF_8));
  return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
}
```

- **文件**：`backend/src/main/java/com/ns/paymentsecurity/service/KeyMaterialService.java`

```java
// RSA 私钥来自服务端 keystore（本地 demo 用；生产一般托管到 KMS/HSM）
KeyStore ks = KeyStore.getInstance(type);
ks.load(is, password.toCharArray());
PrivateKey priv = (PrivateKey) ks.getKey(alias, password.toCharArray());
PublicKey pub = ks.getCertificate(alias).getPublicKey();
return new KeyPair(pub, priv);
```

- **讲解要点**
  - **OAEP 参数显式化**：后端明确指定 SHA-256 + MGF1(SHA-256)，保证与浏览器 WebCrypto 兼容。
  - **解密失败即拒绝**：密文篡改、AAD 不一致、key unwrap 失败都会抛错（`key_unwrap_failed` / `aes_gcm_decrypt_failed`）。
  - **私钥边界**：私钥只存在服务端（demo 为 keystore；生产应 KMS/HSM 托管 + 轮换 + 审计）。

#### 6.6.3 公钥如何对外提供（最小暴露）

- **文件**：`backend/src/main/java/com/ns/paymentsecurity/api/keys/KeyController.java`

```java
@GetMapping("/rsa-public")
public Map<String, Object> rsaPublic() {
  PublicKey pk = jwtService.getPublicKey();
  return Map.of("kty","RSA","kid", keyMaterialService.getKid(), "format","x509-der-base64", "publicKey", b64);
}
```

- **讲解要点**
  - 只暴露公钥（可公开），并带上 `kid/format` 便于版本化；私钥不出服务端。

### 6.7 课堂总结（把机制串起来讲）

- **从请求进入到资金变更**的安全链路：
  - **前端**：下单拿权威订单 → token 化 → 组装 proof（HMAC + nonce/timestamp + RSA/AES-GCM）
  - **后端安全边界**：鉴权 → 防重放（时间窗 + nonce 唯一约束）→ kid/user/device 校验 → HMAC 验签 → 解密敏感字段（RSA-OAEP + AES-GCM + AAD）
  - **后端业务边界**：订单权威校验（amount/payee/productId）→ 幂等（绑定 user + 语义一致性）→ 转账（先抢占幂等键 + 原子扣款）→ 背包可见（仅 COMPLETED）
- **一句话总结**：把“可被攻击者重放/并发/篡改/越权利用”的点，全部收敛到“**不可绕过的服务端校验 + 原子写入约束 + 可轮换机密**”。

