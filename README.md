# one-table · 合家壹品后台系统

> 基于 Spring Boot 的多模块后台系统，同时服务**微信小程序端**与**后台管理端**。
> 项目名取「一张桌子」（one-table），寓意堂食点餐场景。

## 一、技术栈

| 类别 | 技术 | 版本 |
|------|------|------|
| 语言 | Java | 21 |
| 框架 | Spring Boot | 4.1.3 |
| ORM | MyBatis-Plus | 3.5.19 |
| 权限 | Sa-Token | 1.46.0 |
| 工具 | Hutool | 5.8.45 |
| 接口文档 | springdoc (OpenAPI 3) | 3.2.1 |
| 小程序 SDK | weixin-java-miniapp (WxJava) | 4.8.6 |
| 数据库 | MySQL | 8.0 |
| 缓存 | Redis | 7 |
| 对象存储 | MinIO | latest |

## 二、模块结构

模块顺序即构建顺序（被依赖的在前）：

```
one-table
├── one-table-common          通用层：统一响应体 Result/ResultCode、业务异常 BizException
├── one-table-infrastructure  基础设施：配置、实体基类 BaseEntity、Redis/鉴权工具
├── one-table-wx              小程序端业务层（接口前缀 /wx）：微信登录、菜品浏览、下单、用户中心
├── one-table-web             后台管理端业务层（接口前缀 /web）：菜品套餐维护、订单管理、派单、财务对账
└── one-table-bootstrap       启动层：Spring Boot 入口、配置文件、API 文档、可执行打包
```

依赖方向：`wx` / `web` → `infrastructure` → `common`；`bootstrap` 聚合 `wx` + `web`。

包结构约定：`com.hjyp.onetable.{module}.{controller|service|service.impl|mapper|entity|dto|config}`

## 三、快速开始

### 环境要求

- JDK 21
- Maven 3.8+（项目自带 mvnw，也可直接用 `./mvnw`）
- Docker + Docker Compose（跑中间件）

### 1. 启动中间件（MySQL + Redis + MinIO）

```bash
docker compose up -d
```

> ⚠️ `docker compose down` 永远不要加 `-v`，否则会连数据卷一起删掉。
> 各中间件的账号密码以 `docker-compose.yml` 与 `application-dev.yaml` 为准，两者必须一致，改一处要同步改另一处。

| 服务 | 端口 | 说明 |
|------|------|------|
| MySQL | 3306 | 库 `one_table`，账号密码见 `docker-compose.yml` |
| Redis | 6379 | 密码见 `docker-compose.yml`，使用 0 号库 |
| MinIO | 9000 (S3) / 9001 (控制台) | 账号密码见 `docker-compose.yml`，桶 `one-table` 需在控制台手动创建 |

### 2. 初始化数据库

按顺序执行 `docs/sql/` 下的建表脚本：

```
docs/sql/001_wx_user.sql
docs/sql/002_dish.sql
docs/sql/003_set_menu.sql
docs/sql/004_set_menu_item.sql
docs/sql/005_table_order.sql
docs/sql/006_order_item.sql
```

### 3. 启动应用

```bash
./mvnw spring-boot:run
# 或
./mvnw clean package && java -jar one-table-bootstrap/target/one-table-bootstrap-*.jar
```

默认端口 `8080`，激活 `dev` profile。

### 4. 访问接口文档

- Swagger UI：<http://localhost:8080/swagger-ui.html>

## 四、相关文档

| 文档 | 说明 |
|------|------|
| [docs/wechat-login.md](docs/wechat-login.md) | 微信一键登录实现方案（从 0 到跑通） |
| [docs/sql/](docs/sql/) | 建表脚本（按序号执行） |
| [docker-compose.yml](docker-compose.yml) | 本地中间件编排 |

---

## 五、开发规范

### 1. Git 提交规范（约定式提交 / 阿里规范）

提交信息统一采用 `<type>(<scope>): <subject>` 格式，三段式结构：

```
<type>(<scope>): <subject>

<body>

<footer>
```

- **Header**（首行）必填；**Body**、**Footer** 可选，与首行用空行分隔。
- 描述默认使用**中文**，时态用**一般现在时**（`add` 不写 `added`），**句尾不加句号**。
- `subject` 不超过 50 个字符，首行整体不超过 100 个字符。

**type 类型（只允许以下取值）：**

| type | 含义 | 使用场景 |
|------|------|---------|
| `feat` | 新增功能 | 新接口、新页面、新业务 |
| `fix` | 修复 bug | 线上问题、逻辑异常 |
| `docs` | 文档 | 只改注释 / README，无代码逻辑变更 |
| `style` | 格式 | 缩进、空格、删分号，不影响代码运行 |
| `refactor` | 重构 | 重命名、逻辑优化，不加功能也不修 bug |
| `perf` | 性能优化 | 提速、缓存、资源压缩 |
| `test` | 测试 | 新增 / 修改测试用例 |
| `chore` | 杂项 | 构建脚本、依赖、配置等以上都不属于的 |
| `build` | 构建 / 依赖 | 改 pom、依赖版本 |
| `revert` | 回滚 | 恢复之前的提交 |

**scope** 用模块名，本项目的取值：`common` / `infrastructure` / `wx` / `web` / `bootstrap`。

**正确示例：**

```bash
git commit -m "feat(wx): 新增微信一键登录接口"
git commit -m "fix(web): 修复订单金额精度丢失问题"
git commit -m "refactor(infrastructure): 抽取 Redis 操作到 RedisUtil"
git commit -m "feat(wx): 新增菜品分类接口

- 支持按分类查询菜品列表
- 增加缓存，减少数据库查询

Closes #123"
```

**铁律：** 一次提交只做一件事，不要把「加功能 + 修 bug + 改格式」混在一起提交。

### 2. 分支规范

- 常驻分支：`main`（与线上代码一致）。
- 开发分支：`feature/功能名` 或 `fix/问题描述`，从 `main` 切出，合入 `main` 后删除。
- 命名统一小写 + 连字符，例如 `feature/wx-login`、`fix/order-price-precision`。

### 3. 代码结构规范

- 分层：`controller → service → service.impl → mapper → entity`，Service 必须有接口与实现分离。
- DTO 入参、VO 出参，禁止直接用 entity 接收前端参数或直接返回 entity。
- 依赖注入用 `@RequiredArgsConstructor`（配合 Lombok），禁止 `@Autowired` 字段注入。
- 入参校验用 `@Validated` + `@RequestBody`。

### 4. 数据库规范

- 实体统一继承 `BaseEntity`，包含 4 个固定列：
  - `id`：BIGINT 主键，**雪花算法**（`ASSIGN_ID`），不用自增；
  - `create_time`：创建时间，仅插入时填充，之后永不变；
  - `update_time`：更新时间，插入与每次更新自动刷新；
  - `version`：乐观锁版本号（`@Version`），由插件自动 +1。
- 不启用逻辑删除，商品停用统一走 `status = 0`。
- 字段命名下划线风格，开启 `map-underscore-to-camel-case` 自动映射。
- 表结构变更一律通过 `docs/sql/` 下新增序号脚本维护，禁止只在本地改库不落脚本。

### 5. 接口与响应规范

- 统一响应体 `Result<T>`：`{ code, message, data }`。
- **HTTP 状态码恒为 200**，业务结果由 `code` 表达，前端只判断 `code == 200`。
- 业务状态码统一在 `ResultCode` 枚举维护；模块特有错误码单独建枚举（如 `OrderErrorCode`），不要全堆在 `ResultCode`。
- 鉴权：请求头 `Authorization: Bearer <token>`（Sa-Token 配置）。
- 接口前缀：小程序端 `/wx/**`，后台管理端 `/web/**`。

### 6. 代码风格

- 遵循《阿里巴巴 Java 开发手册》，IDEA 建议安装 Alibaba Java Coding Guidelines 插件。
- Lombok 统一用 `@Data` / `@RequiredArgsConstructor`，编译期注解处理已在根 pom 统一配置。
