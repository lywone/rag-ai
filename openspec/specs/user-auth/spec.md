# 用户与鉴权规格

## 目的

为知识库能力提供最基础的账号体系与访问控制：注册、登录、当前用户、登出，以及前后端的会话维持与失效处理。系统采用**单用户数据隔离**模型——每个知识库、文档、切片、服务调用均归属某个用户，跨用户访问一律表现为「不存在」。

## 需求

### 需求：注册新用户

系统应当允许以用户名和密码注册新账号，并保证用户名全局唯一。

#### 场景：注册成功

- **当** 请求 `POST /api/user/register`，`username` 长度为 3–50 且仅含字母、数字、下划线、连字符，`password` 长度为 8–72
- **那么** 创建用户，密码以 bcrypt（cost = 12）哈希存入 `users.password_hash`
- **并且** 返回 `{ data: { id, username }, success: true }`，不返回任何密码信息

#### 场景：用户名已存在

- **当** 注册的用户名已被占用
- **那么** 返回 HTTP 409，`message` 为「用户名已存在」
- **并且** 数据库唯一约束竞态导致的 `23505` 错误同样映射为上述 409

#### 场景：参数不合法

- **当** 用户名含非法字符、用户名长度不在 3–50、密码长度不在 8–72
- **那么** 返回 HTTP 400，并给出字段级校验信息（NestJS `ValidationPipe(whitelist, forbidNonWhitelisted, transform)`；FastAPI 将 `RequestValidationError` 归一为 `{ error, message: string[], statusCode: 400 }`，并剥离 `Value error, ` 前缀）

### 需求：用户登录并签发令牌

系统应当校验账号密码并签发 JWT 访问令牌。

#### 场景：登录成功

- **当** 请求 `POST /api/auth/login` 且凭据正确
- **那么** 返回 `{ data: { access_token, user: { id, username } }, success: true }`
- **并且** 令牌使用 HS256、载荷为 `{ sub: <userId>, username }`、有效期 `JWT_EXPIRES_IN_SECONDS`（默认 86400 秒）

#### 场景：凭据错误

- **当** 用户名不存在或密码不匹配
- **那么** 返回 HTTP 401，`message` 为「用户名或密码错误」

### 需求：JWT 同时用于两套服务端

系统应当在 NestJS 与 FastAPI 之间共用签名密钥与令牌格式，使同一个令牌可在任一服务端通过校验。

#### 场景：令牌互通

- **当** 使用 NestJS 签发的令牌调用 FastAPI 接口（或反之），且两侧 `JWT_SECRET` 相同
- **那么** 鉴权通过并解析出同一 `sub`
- **并且** FastAPI 侧要求 `JWT_SECRET` 长度 ≥ 32，否则启动配置校验失败

#### 场景：令牌无效或过期

- **当** 请求头 `Authorization` 非 `Bearer`、令牌签名错误或已过期
- **那么** 返回 HTTP 401，`message` 为「登录状态已失效」（NestJS 由 Passport JWT 策略抛出）

### 需求：受保护接口每次请求校验用户仍存在

系统应当在解析令牌后回查用户，避免已删除账号的令牌继续可用。

#### 场景：用户已被删除

- **当** 令牌有效但 `users` 中对应记录不存在
- **那么** 返回 HTTP 401，`message` 为「登录状态已失效」

### 需求：查询当前用户

系统应当提供当前登录用户信息查询。

#### 场景：已登录查询

- **当** 携带有效令牌请求 `GET /api/currentUser`
- **那么** 返回 `{ data: { id, username }, success: true }`

### 需求：登出

系统应当提供登出入口；当前实现为无状态登出。

#### 场景：调用登出

- **当** 携带有效令牌请求 `POST /api/auth/logout`
- **那么** 返回 `{ success: true }`
- **并且** 服务端**不**吊销令牌（无令牌黑名单），真正的登出效果由客户端清除本地令牌达成
- **并且** 过期令牌调用登出会返回 401，此时客户端仍需自行清理本地会话

### 需求：前端会话维持

前端应当把登录态持久化到浏览器本地，并在请求与路由两层做拦截。

#### 场景：令牌自动附加

- **当** 前端调用任一 `/api` 接口
- **那么** 自动附加 `Authorization: Bearer <token>`（React 与 Vue 的 `services/api.ts` 行为一致）

#### 场景：401 自动登出

- **当** 任一请求返回 HTTP 401
- **那么** 清除本地会话（`localStorage` 键 `auth-session`，含 token 与 username），并触发 `auth-session-changed` 事件
- **并且** 业务层把错误信息以 Toast 或行内提示展示

#### 场景：未登录访问受保护路由

- **当** 本地无令牌访问需要鉴权的路由
- **那么** 重定向到 `/account/login?redirect=<原路径>`
- **并且** 登录成功后回到 `redirect` 指定页面（React 用 `AuthRoute` 包装 + `Navigate`；Vue 用 `router.beforeEach` 检查 `meta.requiresAuth`）

#### 场景：再次打开页面

- **当** 浏览器已存有令牌并刷新页面
- **那么** 从 `localStorage` 恢复登录态，无需重新登录
- **并且** 用户名缺失时界面回退显示「YW用户」
