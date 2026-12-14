# one-table 后端

定制酒席上门服务小程序的**后端服务**。Maven 多模块工程，一套代码同时服务小程序端（`/wx`）与后台管理端（`/web`），两端账号体系隔离、互不串用。

---

## 1. 技术栈总览

| 类别 | 技术 | 版本 | 说明 |
|---|---|---|---|
| 语言 | Java | **21** | LTS，用了 record / 模式匹配等新特性 |
| 基础框架 | Spring Boot | **4.1.3** | 对应 Spring Framework 7.0.11 |
| ORM | MyBatis-Plus | **3.5.18.1** | `mybatis-plus-spring-boot4-starter` |
| 分页 | mybatis-plus-jsqlparser | 3.5.18.1 | MP 3.5.9+ 已与核心解耦，分页必须单独引入 |
| 认证鉴权 | Sa-Token | **1.46.0** | `sa-token-spring-boot4-starter`，双账号体系 |
| 数据库 | MySQL | 8.0 | 本地跑在 Docker |
| 缓存 | Redis | 7-alpine | 本地跑在 Docker，AOF 持久化 |
| 对象存储 | MinIO | latest | 本地跑在 Docker，配置已就绪（Java 客户端待接入） |
| 接口文档 | springdoc-openapi | **3.2.1** | Boot 4 必须 3.x，2.x 只支持 Boot 3 |
| 工具库 | Hutool | 5.8.45 | `hutool-all` |
| 代码简化 | Lombok | 继承自 parent | 需在 parent 配置 `annotationProcessorPaths` |
| 构建 | Maven | 3.9.x | 项目自带 `mvnw`（当前 wrapper 配置有缺，见 §9） |

### Boot 4 的三个"坐标陷阱"

这三个依赖**必须**用 Boot 4 专用坐标，写成旧坐标会启动失败，且报错不指向根因：

| 别写 | 要写 |
|---|---|
| `mybatis-plus-boot-starter` / `-spring-boot3-starter` | `mybatis-plus-spring-boot4-starter` |
| `sa-token-spring-boot-starter` | `sa-token-spring-boot4-starter` |
| `springdoc-openapi-starter-webmvc-ui` 2.x | 同坐标 **3.x** |

另外 `spring-boot-starter-web` 要写成 `spring-boot-starter-webmvc`，`aop` 要写成 `aspectj`；测试依赖也必须按技术拆开（`webmvc-test` / `data-redis-test` / `jdbc-test` / `validation-test`），Boot 4 的 `starter-test` 不再包罗万象。

---

## 2. 模块结构

```
one-table/                              ← 父 POM（packaging=pom，只管版本与构建）
├── one-table-common/                   ← 公共基础层
│   └── com.hjyp.onetable.common
│       ├── result/       Result, ResultCode
│       ├── exception/    BizException
│       └── entity/       BaseEntity
├── one-table-infrastructure/           ← 基础设施层（组件装配）
│   └── com.hjyp.onetable.infrastructure
│       ├── config/       RedisConfig, CorsConfig, MybatisPlusConfig,
│       │                 MybatisPlusMetaHandler, SaTokenConfig, GlobalExceptionHandler
│       └── util/         RedisUtil, WebStpUtil, WxStpUtil
├── one-table-wx/                       ← 小程序端业务（接口前缀 /wx）
│   └── com.hjyp.onetable.module.wx
│       └── controller/   WxPingController
├── one-table-web/                      ← 后台管理端业务（接口前缀 /web）
│   └── com.hjyp.onetable.module.web
│       └── controller/   WebPingController
└── one-table-bootstrap/                ← 启动层（唯一可执行模块）
    ├── com.hjyp.onetable.OneTableApplication
    └── resources/        application.yaml, application-dev.yaml
```

**模块顺序即构建顺序**，被依赖的在前：`common → infrastructure → wx/web → bootstrap`。

---

## 3. 各模块作用与技术栈

### 3.1 one-table-common — 公共基础层

**作用**：存放整个项目共用的"语言"——统一响应体、错误码、业务异常、实体基类。它定义了前后端交互的契约，也定义了所有表的公共字段。

**依赖的内部模块**：无（它是叶子）

**依赖的技术栈**

| 依赖 | 用途 | 注意 |
|---|---|---|
| `mybatis-plus-annotation` | 仅注解（`@TableId` / `@TableLogic` / `@Version` / `@TableField`） | **刻意不引 starter**，避免 common 绑定持久化实现 |
| `hutool-all` | 通用工具 | |
| `lombok` | `@Data` | optional |

**技术特征：零 Spring 依赖。** 这个模块里不要出现 `@Service`、`@Component`、`@Autowired`，也不要有 Web 相关类。保持它能在任何环境（包括单元测试、纯 Java 程序）里被复用。

**核心内容**

- `Result<T>` — 统一响应体，静态工厂 `success()` / `error()`
- `ResultCode` — 9 个通用业务码：

  | code | 含义 |
  |---|---|
  | 200 | 操作成功 |
  | 400 | 参数错误 |
  | 401 | 未登录或登录已过期 |
  | 403 | 无权限访问 |
  | 404 | 资源不存在 |
  | 405 | 请求方式不支持 |
  | 429 | 请求过于频繁 |
  | 500 | 操作失败 |
  | 503 | 服务暂不可用 |

  业务专属错误码建议单独建枚举（如 `OrderErrorCode`），不要往这里堆。

- `BizException` — 业务异常，带 `throwIf` 静态辅助方法
- `BaseEntity` — 实体基类，**继承它等于表里必须有以下 5 列**：

  | 列名 | 类型 | 说明 |
  |---|---|---|
  | `id` | BIGINT | 主键，`IdType.ASSIGN_ID`（雪花算法，19 位 Long） |
  | `create_time` | DATETIME | 插入时自动填充 |
  | `update_time` | DATETIME | 插入/更新时自动填充 |
  | `version` | INT | 乐观锁版本号，更新时自动 +1 |
  | `deleted` | TINYINT | 逻辑删除，0 未删 / 1 已删 |

---

### 3.2 one-table-infrastructure — 基础设施层

**作用**：把第三方组件装配成项目可直接用的能力——Redis 客户端、MyBatis-Plus 插件、Sa-Token 双账号体系、跨域、全局异常处理、Redis 操作工具类。业务模块不需要关心这些组件怎么配，直接用就行。

**依赖的内部模块**：`common`

**依赖的技术栈**

| 依赖 | 用途 |
|---|---|
| `spring-boot-starter-webmvc` | 全局异常处理、拦截器、跨域配置需要 Web 环境 |
| `spring-boot-starter-validation` | 参数校验（配合 `@Valid`） |
| `spring-boot-starter-data-redis` | Redis 客户端 |
| `commons-pool2` | Lettuce 连接池（不引则池化配置无效） |
| `mybatis-plus-spring-boot4-starter` | ORM |
| `mybatis-plus-jsqlparser` | 分页插件依赖 |
| `sa-token-spring-boot4-starter` | 认证鉴权 |
| `spring-boot-configuration-processor` | 生成配置元数据，IDEA 里写 yaml 有提示 |
| `lombok` | |

**核心内容**

| 类 | 职责 | 关键点 |
|---|---|---|
| `MybatisPlusConfig` | 注册插件 | `@MapperScan("com.hjyp.onetable.**.mapper")` 用通配，新增模块免改配置；**乐观锁插件必须排在分页插件之前** |
| `MybatisPlusMetaHandler` | 自动填充 `createTime` / `updateTime` | |
| `RedisConfig` | `RedisTemplate<String, Object>` | 用 `GenericJacksonJsonRedisSerializer`（**不是** `GenericJackson3JsonRedisSerializer`），且 `defaultTyping` 默认 false，必须显式 `.enableDefaultTyping(...)`，否则读回来全是 `LinkedHashMap` |
| `SaTokenConfig` | 双账号体系 + 拦截器 | 两个 `StpLogic` Bean：`stpWxLogic`("wx") / `@Primary stpWebLogic`("web")；`/wx/**` 与 `/web/**` 各自 `checkLogin` |
| `CorsConfig` | 跨域 | 白名单读 `cors.allowed-origins`（dev 已配 5173 / 3000 / 8080） |
| `GlobalExceptionHandler` | 统一异常 → `Result` | 见 §6 |
| `RedisUtil` | Redis 常用操作封装 | String / Hash / List / Set 四类，含 `setIfAbsent`（可做简易分布式锁、防重复提交） |
| `WebStpUtil` / `WxStpUtil` | 分别操作后台端 / 小程序端登录态 | 业务代码不要直接 `StpUtil.xxx()`，用这两个以免串号 |

---

### 3.3 one-table-wx — 小程序端业务层

**作用**：小程序（C 端用户）的全部业务接口，统一前缀 `/wx`。规划范围：微信登录、菜品/套餐浏览、下单、订单查询、用户中心。

**依赖的内部模块**：`common`、`infrastructure`

**依赖的技术栈**：`spring-boot-starter-webmvc`、`spring-boot-starter-validation`、`lombok`
（MyBatis-Plus / Sa-Token / Redis 通过 infrastructure 传递进来，无需重复声明）

**包名约定**：`com.hjyp.onetable.module.wx.{controller|service|mapper|entity|dto|vo}`

**当前内容**：仅 `WxPingController`（`GET /wx/ping`），自检用，业务开发后可删。

---

### 3.4 one-table-web — 后台管理端业务层

**作用**：后台管理系统（B 端运营/管理）的全部接口，统一前缀 `/web`。规划范围：菜品与套餐维护、订单管理、派单、财务对账。

**依赖的内部模块**：`common`、`infrastructure`

**依赖的技术栈**：同 wx 模块

**包名约定**：`com.hjyp.onetable.module.web.{controller|service|mapper|entity|dto|vo}`

**当前内容**：仅 `WebPingController`（`GET /web/ping`），自检用。

> **wx 与 web 是平行模块，互不依赖。** 需要跨端复用的东西往上提——提不到 common（那是零依赖的模型层）就说明该建独立的 `domain` 模块了，别在两边复制粘贴。

---

### 3.5 one-table-bootstrap — 启动层

**作用**：整个应用的入口与出口。装配业务模块、加载配置、打包成可执行 jar。**唯一有 `@SpringBootApplication` 和唯一打成 fat jar 的模块。**

**依赖的内部模块**：`wx`、`web`（`common`、`infrastructure` 靠传递依赖间接引入）

**依赖的技术栈**

| 依赖 | 用途 |
|---|---|
| `springdoc-openapi-starter-webmvc-ui` | Swagger UI，访问 `/swagger-ui.html` |
| `mysql-connector-j` | MySQL 驱动（`runtime`） |
| `spring-boot-devtools` | 热部署（`runtime` + optional，不参与打包） |
| `spring-boot-starter-webmvc-test` 等 4 个 | 按技术拆分的测试 starter |
| `spring-boot-maven-plugin` | **只在本模块配置**，其他模块保持普通 jar |

**核心内容**

- `OneTableApplication` — `@SpringBootApplication(scanBasePackages = "com.hjyp.onetable")`。
  指向包根而不是默认的本包，是因为业务模块的包在 `com.hjyp.onetable.module.*` 下，不在启动类所在包的子包里，否则扫不到。
- `application.yaml` — 只有 `spring.application.name` 和 `spring.profiles.active=dev`
- `application-dev.yaml` — 本地开发全部配置（数据源、Redis、MyBatis-Plus、Sa-Token、springdoc、CORS、MinIO、日志级别）

---

## 4. 依赖关系图

```
                    ┌──────────────────────────┐
                    │   one-table-bootstrap    │  可执行 jar · 唯一入口
                    │  springdoc · mysql 驱动   │
                    └────────────┬─────────────┘
                                 │
                 ┌───────────────┴───────────────┐
                 │                               │
        ┌────────▼────────┐            ┌─────────▼────────┐
        │  one-table-wx   │            │  one-table-web   │
        │   前缀 /wx      │  平行关系   │   前缀 /web      │
        └────────┬────────┘            └─────────┬────────┘
                 │                               │
                 └───────────────┬───────────────┘
                                 │
                    ┌────────────▼─────────────┐
                    │ one-table-infrastructure │  Web·Redis·MP·Sa-Token 装配
                    └────────────┬─────────────┘
                                 │
                    ┌────────────▼─────────────┐
                    │     one-table-common     │  零 Spring 依赖
                    └──────────────────────────┘
```

**依赖方向铁律：只能向下，不能向上，不能横向。**

- common 不依赖任何内部模块
- infrastructure 只依赖 common
- wx / web 只依赖 common + infrastructure，**彼此不依赖**
- bootstrap 依赖 wx + web，自己不写业务代码

---

## 5. 后端统一约定

### 5.1 响应格式

**HTTP 状态码永远 200，业务结果看 `code`。**

```json
{ "code": 200, "message": "操作成功", "data": { } }
{ "code": 401, "message": "未登录或登录已过期", "data": null }
```

前端只需判断 `code === 200`，不用处理 HTTP 4xx/5xx 分支。

### 5.2 双账号体系

| 端 | 接口前缀 | 登录态操作类 | StpLogic |
|---|---|---|---|
| 小程序 | `/wx/**` | `WxStpUtil` | `stpWxLogic`（loginType = "wx"） |
| 后台 | `/web/**` | `WebStpUtil` | `stpWebLogic`（loginType = "web"，`@Primary`） |

Token 通过请求头 `Authorization: Bearer <token>` 传递（`is-read-cookie: false`，小程序不走 Cookie）。

两套 token 互不通用——C 端 token 拿不到后台接口，从框架层就切开。

### 5.3 新增一个业务接口的完整路径

```
1. entity   → module.wx.entity.Xxx，继承 BaseEntity（表里必须有那 5 列）
2. mapper   → module.wx.mapper.XxxMapper，放在 **.mapper 包下（自动被 @MapperScan 扫到）
3. service  → module.wx.service.XxxService
4. dto/vo   → 入参出参对象，入参加 @Valid 校验注解
5. controller → module.wx.controller.XxxController，@RequestMapping("/wx/xxx")
6. 返回值 → 一律 Result<T>，用 Result.success(data) / 抛 BizException
```

---

## 6. 全局异常处理

`GlobalExceptionHandler`（`@RestControllerAdvice`）把所有异常翻译成 `Result`：

| 异常 | 业务码 | 日志级别 |
|---|---|---|
| `NotLoginException` | 401 | warn |
| `NotRoleException` / `NotPermissionException` | 403 | warn |
| `MethodArgumentNotValidException` / `BindException` | 400 | warn |
| `MaxUploadSizeExceededException` | 400 | warn |
| `BizException` | 自定义 | warn |
| `NoResourceFoundException` | 404 | **trace** |
| 其他 `Exception` | 500 | error |

### 关于 `NoResourceFoundException`

- 它来自 Spring 6.1+ 的静态资源兜底映射 `/**`：请求没匹配到任何 Controller，也没匹配到 static 文件时抛出。
- 触发者通常是浏览器自动请求 `/favicon.ico`（**这是独立于你接口的第二个请求**）、扫描器探测 `/.env`、或手误写错路径。
- **不是错误**，日志级别设为 `trace`，默认不输出。需要排查路由问题时把 `com.hjyp.onetable` 调到 `trace` 即可看到全部未命中路径。
- 不要试图关掉静态资源映射（`spring.web.resources.add-mappings=false`）：这会让"没有 handler"直接落到 `Exception` 兜底，变成 error + 完整堆栈，且响应退化成 `{"code":500}`。

---

## 7. 本地开发环境

### 7.1 中间件（Docker）

```bash
docker compose up -d          # 启动 MySQL + Redis + MinIO
docker compose ps             # 查看状态（mysql/redis 应为 healthy）
docker compose down           # 停止
```

> **铁律：`down` 永远不要加 `-v`。** 加了会把三个数据卷连数据一起删掉。

| 服务 | 容器名 | 本机端口 | 账号 / 密码 | 库 / 桶 |
|---|---|---|---|---|
| MySQL | `onetable-mysql` | 3306 | `onetable` / `zzzyyy`（或 `root` / `zzzyyy`） | `one_table` |
| Redis | `onetable-redis` | 6379 | 密码 `zzzyyy` | db `0` |
| MinIO | `onetable-minio` | 9000（API） / 9001（控制台） | `minioadmin` / `minioadminzzzyyy` | `one-table`（需控制台手动建） |

以上密码**仅用于本地开发**，与 `application-dev.yaml` 里写死的值一一对应。改任何一处必须同步改另一处，否则连接失败且报错看不出根因。

### 7.2 应用启动

`application-dev.yaml` 里所有配置都是**字面值，不用环境变量占位符**。原因：本地只有一种环境、排查只看一个文件、且环境变量优先级高于 yaml 会让"改配置看起来不生效"。

测试/生产环境请另建 `application-test.yaml` / `application-prod.yaml`，在那里用 `${MYSQL_PASSWORD}` 这类占位符从环境变量注入。

启动要点：

- **JDK 必须是 21。** 本机系统 `java` 可能是 17，`JAVA_HOME` 可能指向 8，IDEA 里要单独指定 `C:\Users\yi.zhang\.jdks\temurin-21.0.13.1`
- 打包：`mvn clean package -DskipTests`（产物在 `one-table-bootstrap/target/`，约 49 MB）
- 运行：`java -jar one-table-bootstrap/target/one-table-bootstrap-*.jar`

### 7.3 验证

| 地址 | 期望 |
|---|---|
| `GET /wx/ping` | `{"code":200,"data":"one-table wx ok"}` |
| `GET /web/ping` | `{"code":200,"data":"one-table web ok"}` |
| `/swagger-ui.html` | Swagger UI 页面 |
| `/v3/api-docs` | OpenAPI JSON |

### 7.4 用 Navicat 连接

| | 主机 | 端口 | 用户 | 密码 | 备注 |
|---|---|---|---|---|---|
| MySQL | `localhost` | 3306 | `onetable` | `zzzyyy` | 别填 `mysql`，那是容器内主机名 |
| Redis | `localhost` | 6379 | 留空 | `zzzyyy` | 需要 Navicat Premium 16+ 或 for Redis，`Navicat for MySQL` 连不了 |

---

## 8. 配置项速查（application-dev.yaml）

| 配置 | 值 | 说明 |
|---|---|---|
| `server.port` | 8080 | |
| `spring.datasource.url` | `jdbc:mysql://localhost:3306/one_table?...` | 带 `allowPublicKeyRetrieval=true&useSSL=false`，MySQL 8 必需 |
| `spring.data.redis.database` | 0 | Redis 由本项目独享 |
| `sa-token.timeout` | 2592000 | 30 天，小程序端用户习惯长期免登录 |
| `mybatis-plus.mapper-locations` | `classpath*:/mapper/**/*.xml` | **必须带星号**，否则多模块下只能扫到当前 jar 的 XML |
| `mybatis-plus.global-config.db-config.id-type` | `assign_id` | 雪花算法 |
| `springdoc.swagger-ui.path` | `/swagger-ui.html` | |
| `cors.allowed-origins` | 5173 / 3000 / 8080 | |
| `minio.endpoint` | `http://localhost:9000` | S3 **API** 端口，不是控制台 9001 |
| `minio.access-key` / `secret-key` | `minioadmin` / `minioadminzzzyyy` | 对应 compose 的 `MINIO_ROOT_USER` / `MINIO_ROOT_PASSWORD`，MinIO 强制密码 ≥8 位 |
| `minio.bucket-name` | `one-table` | 需在控制台 9001 手动创建一次 |
| `spring.servlet.multipart.max-file-size` | 10MB | 菜品图、完工照片上传上限 |
| `logging.level.com.hjyp.onetable` | `debug` | 生产环境记得调回 `info` |

---

## 9. 已知问题与待办

| 项 | 状态 | 说明 |
|---|---|---|
| `one_table` 库里的表 | 已完成 | `dish` 表已建（12 字段 + 2 索引），演示数据 5 条。后续表沿用 `docs/sql/` 维护 |
| `docs/sql/` | 已完成 | `001_create_dish.sql`（幂等：DDL + 种子合并，可反复执行）。脚本必须与代码一起进 Git，不能只存在容器里 |
| MinIO 的 Java 客户端 | 未接入 | `application-dev.yaml` 已配好 `minio.*`，但缺 `io.minio:minio` 依赖 + `MinioConfig` / `MinioUtil` |
| MinIO 的桶 `one-table` | 待手动创建 | 不会自动建，需在控制台 9001 建一次 |
| MinIO 改密码的方式 | 注意 | 密码在**容器创建时固化**存进容器元数据，`docker restart` 不会重读 compose 文件、无效；必须 `docker compose up -d minio` 重建容器。数据在命名卷里，重建不丢。当前 compose / yaml / 运行容器三处已统一为 `minioadminzzzyyy` |
| `bootstrap` 未显式依赖 common / infrastructure | 设计瑕疵 | 目前靠 `web → infrastructure → common` 传递。摘掉任一业务模块就会缺 Bean，建议显式声明 |
| `infrastructure` 混入 webmvc 依赖 | 设计瑕疵 | `GlobalExceptionHandler` / `CorsConfig` 需要 Web 环境，导致 infrastructure 绑死 Web；纯后台任务若想复用得拆模块 |
| 缺共享 domain 层 | 待观察 | 按"端"拆分，跨端复用的业务逻辑目前无处安放，容易演变成复制粘贴 |
| `mvnw` 包装器 | 可用 | `distributionType=only-script` + `wrapperVersion=3.3.4`，不依赖 `maven-wrapper.jar`（该 jar 已被 `.gitignore` 排除）。首次执行会自行下载 Maven 3.10.2 |
| `GlobalExceptionHandler` 注释过期 | 待清理 | `handleNoResourceFound` 的 Javadoc 仍写着「favicon 已由 FaviconController 接走」，那个类已删除。改成「favicon 请求也会落到这里」即可，纯注释无行为影响 |
| 无 `static/` 目录 | 正常 | 纯 API 项目不需要；`/favicon.ico` 的 404 已降为 trace，不用处理 |

---

## 10. 代码提交前检查

- [ ] 新增模块/包后，确认 `MybatisPlusConfig` 的通配扫描能覆盖（Mapper 放在 `**.mapper` 下）
- [ ] 改了 `docker-compose.yml` 的密码 → 同步改 `application-dev.yaml`
- [ ] 新增接口的返回类型是 `Result<T>`，没有裸返回实体
- [ ] 业务异常抛 `BizException`，不抛 `RuntimeException`
- [ ] 登录态操作用 `WxStpUtil` / `WebStpUtil`，不用 `StpUtil`
- [ ] 实体继承 `BaseEntity`，且对应的表有那 5 个公共列
