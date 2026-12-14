# one-table 数据库设计文档（一期）

> 日期：2026-12-04
> 范围：酒席定制小程序**一期必须建的表**
> 状态：设计定稿；7 个建表 SQL 已生成在 `docs/sql/`，代码侧 `BaseEntity` / `MybatisPlusMetaHandler` 已同步
>
> **v4 修订（2026-12-04 11:19）** —— 公共列 6 → 4，DDL 落地：
> ① 删 `create_by` / `update_by`（没有后台账号体系、填充器也从未实现，留着只是恒为 NULL 的假审计）；
> ② `BaseEntity` / `MybatisPlusMetaHandler` 已按 4 列改完，`mvn compile` 通过；
> ③ `docs/sql/` 改为**一张表一个 SQL 文件**共 7 个，删除原空文件 `001_create_dish.sql`；
> ④ 明确 `version + 1` 由 `OptimisticLockerInnerInterceptor` 负责，填充器只给插入初值 1；
> ⑤ **DDL 列顺序（2026-12-04 12:00 补）**：4 个公共列必须紧跟 `id` 之后、业务列之前，**不放列尾**，与 `BaseEntity` 字段顺序一致，7 个 SQL 已统一调整。
> ⑥ **命名调整（2026-12-04 13:45 补）**：`combo` 全套改为 `set_menu` —— 表 `set_menu` / `set_menu_item`、列 `set_menu_id`、索引 `uk_set_menu_dish`、SQL 文件名及全文引用。DB 用下划线命名（`set_menu`），不用带空格的 `set menu`；Java 侧将来对应实体为 `SetMenu` / `SetMenuItem`。
>
> **v3 修订（2026-12-04 10:34）** —— 根据新拍板的业务口径整体重写：
> ① **桌数作用于所有明细行**：套餐 A + 单品 C + 单品 D 选 10 桌 = 10 份 A + 10 份 C + 10 份 D。推翻 v2「单品不按桌翻倍」的假设，§3.2 整段重写。
> ② `order_item` 新增 `quantity_per_table`；`item_snapshot` 由「可选」改为**套餐行必填**。
> ③ 明确**订单明细只存套餐 id、不展开成单品菜**，新增「计价视角 / 备料视角」分离（§3.3）。
> ④ 购物车改为只存「一桌的菜单」，不存桌数、不存价格。
> ⑤ 新增下单重算、改桌数同步重算、套餐已含菜被单独加购等落地约定（§3.5 / §3.6）。
> ⑥ 二期新增派生表 `order_dish_item`（后厨/采购统计用）。

| 版本 | 时间 | 主要变化 |
|---|---|---|
| v1 | 2026-12-04 09:30 | 首版，7 张表，含逻辑删除、7 个公共列 |
| v2 | 2026-12-04 09:55 | 对齐修改后的 `BaseEntity`：`created_by`→`create_by`、`updated_by`→`update_by`、**删除 `deleted` 列**、公共列 7→6 |
| v3 | 2026-12-04 10:34 | 桌数口径、订单明细不展开、快照必填、派生表规划 |
| **v4** | **2026-12-04 11:19** | **公共列 6→4（删 create_by/update_by）；代码与 7 个 SQL 文件同步落地** |

---

## 0. 设计前提

这一版的前提直接决定字段取舍，改动前提时要同步复核本文件。

| 前提 | 对表结构的影响 |
|---|---|
| 小程序是**个人主体** | 只能走 `wx.login()` 静默登录拿 `openid`；不能用手机号验证组件、不接微信支付 |
| 用户无感登录 | `wx_user` 以 `openid` 为身份主键来源，**登录环节不需要 `phone` 字段** |
| 联系人电话由用户手填 | 主要落在订单头 `contact_phone` 快照；`wx_user.phone` 作为「下次默认带出」的可选列 |
| 套餐 + 单品允许混买 | 购物车与订单明细统一用多态关联 `item_type + item_id` |
| **桌数作用于所有明细行** | 购物车只存「一桌的菜单」；`order_item.quantity = quantity_per_table × table_count`，套餐与单品计价完全一致 |
| **套餐是整桌打包价**，不等于内含菜单价之和 | 订单明细存套餐 id **一行**，套餐内容以 JSON 快照记录，**不展开计价** |
| 下单 = 提交预约，商家电话确认 | 不建支付流水表；订单头保留 `pay_status` 但不使用 |
| 购物车一期不入库 | 不建 `cart` 表，放小程序 `wx.setStorageSync` |
| **不做逻辑删除** | 所有表无 `deleted` 列；商品下架用 `status=0`，删除即真删 |

### 全库统一约定

1. **公共列（4 列，每张表都有）** —— 来自 `common/entity/BaseEntity.java`，继承它的实体必须齐全：

   | Java 字段 | 列名 | 类型 | 谁负责 |
   |---|---|---|---|
   | `id` | `id` | `BIGINT NOT NULL` | MP 主键策略 `IdType.ASSIGN_ID` 在 Java 侧生成，**不要 AUTO_INCREMENT** |
   | `createTime` | `create_time` | `DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP` | `insertFill` 填入，之后永不变 |
   | `updateTime` | `update_time` | `DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP` | `insertFill` / `updateFill` 各填一次 |
   | `version` | `version` | `INT NOT NULL DEFAULT 1` | `insertFill` 给初值 1；`+1` 与并发校验由 `OptimisticLockerInnerInterceptor` 做 |

   **没有 `create_by` / `update_by`**：当前没有 `admin_user` 表和后台登录，`WebStpUtil` 拿不到真实操作人，留着只会恒为 NULL 或写死 `system` 的假审计。二期有账号体系后 `ALTER TABLE` 加回来即可。
   **没有 `deleted` 列**：不启用逻辑删除，MP 不会给查询追加 `deleted = 0`。

   DDL 上的 `DEFAULT` 是**双保险**：即使 Java 侧自动填充没生效，插入也不会写入 NULL。

   **列顺序约定**：`CREATE TABLE` 里这 4 列必须**紧跟 `id` 之后、业务列之前**，不放列尾，与 `BaseEntity` 的字段声明顺序一致。7 个 SQL 文件统一如此，`DESCRIBE` 一张表时公共列一眼可见；改列序时 7 个文件必须一起动。

   ⚠️ `version` 的 `+1` **绝不能写进 `MetaHandler.updateFill`** —— 插件从实体读旧值生成 `SET version=旧值+1 WHERE version=旧值`，填充器若提前改值会让 WHERE 恒不匹配（源码实证见 §5）。

2. **金额**一律 `DECIMAL(10,2)`，Java 侧 `BigDecimal`，禁用 `Double`/`Float`。
3. **表名避开 MySQL 保留字**：订单主表叫 `banquet_order`，不叫 `order`。
4. 字符集统一 `InnoDB` + `utf8mb4` + `utf8mb4_0900_ai_ci`（MySQL 8.0）。
5. **唯一索引可以直接建纯唯一约束**：`uk_openid(openid)`、`uk_set_menu_dish(set_menu_id,dish_id)` 不再需要考虑「逻辑删除后同值插不进去」的问题。
6. **不加数据库外键**：多态关联无法用外键表达，且商品可能被物理删除，外键会拦住删除；一致性由应用层事务保证。
7. **金额只有一个真相来源**：`banquet_order.total_amount = SUM(order_item.subtotal_amount)`。任何「展开出来的菜」都不参与计价，`order_item` 里每一行都是计价行，SUM 时**不需要过滤父行/子行**。

### ⚠️ 取消逻辑删除后必须守住的两条

1. **一期商品一律「下架」，不要物理删除。** `dish` / `set_menu` 停用改 `status=0`，记录保留。真要物理删除菜品，得先清理 `set_menu_item` 里引用它的行，否则套餐里会留下孤儿引用。
2. **订单明细的价格/名称/套餐内容快照是历史订单唯一的凭据。** 商品可能被物理删除，`set_menu_item` 又是「改套餐内容 = 物理删旧行再批量插」—— 半年后套餐一改，靠 `set_menu_id → set_menu_item → dish` 查出来的是**新菜单**。所以 `item_name` / `unit_price` / `item_cover_url` / `item_snapshot` 一个字段都不能省（见 §2.6、§3.3）。

> 如果以后要恢复「回收站」能力重新加 `deleted` 列，必须同步：① `BaseEntity` 加回 `@TableLogic`；② `MetaHandler` 补 insert 填充；③ 重新评估所有唯一索引（逻辑删除 + 唯一约束冲突）；④ 所有自定义 SQL 复查过滤条件。

---

## 1. 表总览

| # | 表名 | 域 | 作用 | 一期 |
|---|---|---|---|---|
| 1 | `wx_user` | 用户 | 微信用户账号（openid） | ✅ 必需 |
| 2 | `dish` | 商品 | 单品菜 | ✅ 必需 |
| 3 | `set_menu` | 商品 | 酒席套餐（按桌计价） | ✅ 必需 |
| 4 | `set_menu_item` | 商品 | 套餐含哪些菜（多对多关联，仅展示） | ✅ 必需 |
| 5 | `banquet_order` | 交易 | 订单主表 | ✅ 必需 |
| 6 | `order_item` | 交易 | 订单明细（计价行 + 全量快照） | ✅ 必需 |
| 7 | `order_status_log` | 交易 | 状态流转记录 | ✅ 必需 |

**关系（文字版 ER）**

```
wx_user ──1:N──> banquet_order ──1:N──> order_item
                       │                    │
                       └──1:N──> order_status_log
                                         │
                        item_type=1 ──────┴──> dish.id
                        item_type=2 ──────┴──> set_menu.id
set_menu ──1:N──> set_menu_item ──N:1──> dish
                          │
                          └── 下单时拷贝进 order_item.item_snapshot（快照，不是关联）
```

`order_item` 的两条出边是**多态**的，同一列 `item_id` 按 `item_type` 决定指向哪张表，数据库层无法建外键。

**同一张订单的两种视角**（v3 核心）：

| 视角 | 数据来源 | 面向 | 参与计价 |
|---|---|---|---|
| 计价视角 | `order_item` 的每一行 | 用户订单详情 / 财务对账 | ✅ 唯一金额来源 |
| 备料视角 | 套餐行 `item_snapshot` + 单品计价行，按 `dish_id` 合并 | 后厨 / 采购 | ❌ 完全不计价 |

---

## 2. 表详细设计

> 以下各表字段表**只列业务列**，每表都要额外带 §0 的 4 个公共列。字段表按业务阅读顺序排列，**不代表建表列序**；实际 DDL 中 4 个公共列紧跟 `id` 之后（列顺序约定见 §0）。

### 2.1 `wx_user` — 微信用户

登录链路：`wx.login()` → code → 后端 `code2Session` → `openid` → 查不到就插入（自动注册）→ `WxStpUtil.login(userId)` 签 token。

| 字段 | 类型 | 空/默认 | 说明 |
|---|---|---|---|
| `openid` | `VARCHAR(64)` | NOT NULL | 微信账号在本小程序的唯一 ID，永久不变 |
| `unionid` | `VARCHAR(64)` | NULL | 个人主体拿不到（需绑开放平台），留可空 |
| `phone` | `VARCHAR(20)` | NULL | 用户手填的联系电话，仅作下单默认值；**非登录凭据** |
| `nickname` | `VARCHAR(64)` | NULL | 微信已不静默提供，用户主动填才有 |
| `avatar_url` | `VARCHAR(512)` | NULL | 同上 |
| `status` | `TINYINT` | NOT NULL DEFAULT 1 | 1 正常 / 0 停用。停用只改状态，不删记录 |
| `last_login_time` | `DATETIME` | NULL | |

**索引**：`uk_openid(openid)` 唯一。

**不存的字段**：`session_key`（微信明确要求不下发前端，本项目用不到解密，直接不存）、微信 token（Sa-Token + Redis 管，不建会话表）、`deleted`（全库统一取消）、`create_by` / `update_by`（v4 已删）。

---

### 2.2 `dish` — 单品菜

| 字段 | 类型 | 空/默认 | 说明 |
|---|---|---|---|
| `name` | `VARCHAR(64)` | NOT NULL | 菜品名称 |
| `category` | `VARCHAR(32)` | NOT NULL | 凉菜 / 热菜 / 汤 / 主食 |
| `price` | `DECIMAL(10,2)` | NOT NULL | 单价（元）。**只在单独加购时生效**，套餐内含的菜不按此价计价 |
| `cover_url` | `VARCHAR(512)` | NULL | MinIO 返回的地址 |
| `description` | `VARCHAR(512)` | NULL | 简介 |
| `status` | `TINYINT` | NOT NULL DEFAULT 1 | 1 上架 / 0 下架。**停用改这里，不要 DELETE** |
| `sort` | `INT` | NOT NULL DEFAULT 0 | 越小越靠前 |

**索引**：`idx_category_status(category, status)` —— 列表页按分类筛上架菜品。

---

### 2.3 `set_menu` — 酒席套餐

套餐与单品属性差异大（每桌价、每桌人数、宴席类型），分成两张表，避免一张表一堆 NULL 列。

| 字段 | 类型 | 空/默认 | 说明 |
|---|---|---|---|
| `name` | `VARCHAR(64)` | NOT NULL | 如「喜宴十全席」 |
| `price` | `DECIMAL(10,2)` | NOT NULL | **每桌打包价**，不是整单价，也不等于内含菜单价之和 |
| `people_per_table` | `INT` | NULL | 每桌几位，如 10-12 |
| `dish_count` | `INT` | NULL | 含几道菜（展示用，可由 `set_menu_item` 统计） |
| `banquet_type` | `VARCHAR(32)` | NULL | 喜宴 / 寿宴 / 满月 / 商务 |
| `cover_url` | `VARCHAR(512)` | NULL | |
| `description` | `VARCHAR(512)` | NULL | |
| `status` | `TINYINT` | NOT NULL DEFAULT 1 | 停用改状态，不删记录 |
| `sort` | `INT` | NOT NULL DEFAULT 0 | |

**索引**：`idx_status_sort(status, sort)`。

---

### 2.4 `set_menu_item` — 套餐含哪些菜（多对多中间表）

一个套餐含多道菜、一道菜可属于多个套餐，标准的双向一对多，用中间表表达。

⚠️ **只用于前端展示「这个套餐有什么菜」，不参与计价**。套餐价整体取 `set_menu.price`。

| 字段 | 类型 | 空/默认 | 说明 |
|---|---|---|---|
| `set_menu_id` | `BIGINT` | NOT NULL | 套餐 ID |
| `dish_id` | `BIGINT` | NOT NULL | 菜品 ID |
| `quantity` | `INT` | NOT NULL DEFAULT 1 | **这道菜在一桌套餐里几份**（每桌份数） |
| `sort` | `INT` | NOT NULL DEFAULT 0 | 展示顺序 |

**绝对不要加 `price` 列** —— 套餐是整桌打包定价，里面的菜没有各自价格。加了就会有人想去 `SUM(dish.price)` 算套餐价。

**命名对齐**：这里的 `quantity`、购物车里的 `qtyPerTable`、`order_item.quantity_per_table` 是同一层概念，都是「一桌的配置」，别跟 `order_item.quantity`（放大后的最终份数）混。

**索引**：
- `uk_set_menu_dish(set_menu_id, dish_id)` 唯一 —— 防止同一道菜在同一套餐里重复添加；它同时是最左前缀索引，按 `set_menu_id` 查套餐内容直接命中，**不用再单建 `set_menu_id` 索引**。
- `idx_dish(dish_id)` —— 反查「这道菜被哪些套餐用了」，后台下架菜品前要提示影响范围。

**维护方式**：改套餐内容 = 物理删除该 `set_menu_id` 全部行 + 批量插入（纯关联表，无历史价值，允许物理删）。**正因为会被物理删，下单时必须把内容拷进 `order_item.item_snapshot`**。

---

### 2.5 `banquet_order` — 订单主表

桌数、联系人、地址、上门时间都是**整单一份**，直接放订单头，且天然是快照语义（用户以后改地址不影响历史订单）。

| 字段 | 类型 | 空/默认 | 说明 |
|---|---|---|---|
| `order_no` | `VARCHAR(32)` | NOT NULL | 业务单号，`yyyyMMdd` + 6 位序列；客服报单号用这个，不用 19 位雪花 ID |
| `user_id` | `BIGINT` | NOT NULL | `wx_user.id` |
| `table_count` | `INT` | NOT NULL | **整单放大器**：所有明细行的 `quantity` 都等于 `quantity_per_table × table_count`，不只是套餐行 |
| `total_amount` | `DECIMAL(10,2)` | NOT NULL | 商品合计 = `SUM(order_item.subtotal_amount)` |
| `discount_amount` | `DECIMAL(10,2)` | NOT NULL DEFAULT 0 | 优惠，一期恒 0 |
| `pay_amount` | `DECIMAL(10,2)` | NOT NULL | 应付金额 = 合计 − 优惠 |
| `status` | `TINYINT` | NOT NULL | 见 §3.8 状态机 |
| `pay_status` | `TINYINT` | NOT NULL DEFAULT 0 | 0 未支付 / 1 已支付 / 2 已退款；**一期不使用** |
| `contact_name` | `VARCHAR(32)` | NOT NULL | 联系人 |
| `contact_phone` | `VARCHAR(20)` | NOT NULL | 手填；默认带出 `wx_user.phone`，允许改 |
| `service_time` | `DATETIME` | NOT NULL | 上门制作时间，精确到分钟 |
| `service_period` | `TINYINT` | NOT NULL DEFAULT 1 | 1 午宴 / 2 晚宴，厨师按半天排期 |
| `province` / `city` / `district` | `VARCHAR(32)` | NULL | 结构化地址 |
| `address_detail` | `VARCHAR(255)` | NOT NULL | 详细地址 |
| `longitude` / `latitude` | `DECIMAL(10,6)` | NULL | 便于以后派单/导航，一期可空 |
| `remark` | `VARCHAR(512)` | NULL | 用户备注 |
| `confirm_time` / `cancel_time` / `finish_time` | `DATETIME` | NULL | 关键节点时间 |

**索引**：`uk_order_no(order_no)` 唯一、`idx_user_status(user_id, status)`（我的订单）、`idx_service_time(service_time)`（后台按日期排期）。

⚠️ 改 `table_count` 时**必须同步重算所有明细行和金额**，见 §3.6。

---

### 2.6 `order_item` — 订单明细（计价行 + 快照表）

**本设计里最重要的一条**：`order_item` 的**每一行都是计价行**，`SUM(subtotal_amount)` 直接等于订单头金额，不存在需要过滤的父子行。菜品会改价、下架甚至被物理删除，所以明细必须自解释。

| 字段 | 类型 | 空/默认 | 说明 |
|---|---|---|---|
| `order_id` | `BIGINT` | NOT NULL | 订单 ID |
| `item_type` | `TINYINT` | NOT NULL | **1 单品菜 → `dish.id`；2 套餐 → `set_menu.id`**。只有这两种，**不存「套餐内的菜」** |
| `item_id` | `BIGINT` | NOT NULL | 多态指向，**无外键**；允许指向已被删除的商品 |
| `item_name` | `VARCHAR(128)` | NOT NULL | 快照：下单时的名称 |
| `item_cover_url` | `VARCHAR(512)` | NULL | 快照 |
| `unit_price` | `DECIMAL(10,2)` | NOT NULL | 快照：单品行取 `dish.price`，套餐行取 `set_menu.price`（每桌价） |
| `quantity_per_table` | `INT` | NOT NULL DEFAULT 1 | **v3 新增**：每桌几份。让快照自解释，且兼容二期「不按桌算」的商品 |
| `quantity` | `INT` | NOT NULL | 最终份数 = `quantity_per_table × table_count` |
| `subtotal_amount` | `DECIMAL(10,2)` | NOT NULL | = `unit_price × quantity`，冗余便于对账 |
| `item_snapshot` | `TEXT` | **套餐行 NOT NULL / 单品行为 NULL** | **v3 改为必填**：套餐当时含哪些菜的 JSON 数组 |

**`item_snapshot` 格式**（套餐行）：

```json
[{"dish_id":1001,"name":"鸿运乳猪","qty_per_table":1},
 {"dish_id":1002,"name":"白灼虾","qty_per_table":1},
 {"dish_id":1003,"name":"老火例汤","qty_per_table":1}]
```

必须带 `name` 而不能只存 `dish_id` 去 JOIN：`set_menu_item` 是物理删改的，半年后 JOIN 出来的是新菜单，历史订单会显示成别的东西。

**索引**：`idx_order_id(order_id)`。明细只插不改（改桌数例外，见 §3.6），`version` 仍按公共列约定保留。

---

### 2.7 `order_status_log` — 状态流转记录

酒席要人工确认、可能改期，没有这张表以后扯不清「谁在什么时候把单子改成了什么」。成本很低，一期就建。

| 字段 | 类型 | 空/默认 | 说明 |
|---|---|---|---|
| `order_id` | `BIGINT` | NOT NULL | |
| `from_status` | `TINYINT` | NULL | NULL 表示新建 |
| `to_status` | `TINYINT` | NOT NULL | |
| `operator_type` | `TINYINT` | NOT NULL | 1 用户 / 2 后台 / 3 系统 |
| `operator_id` | `BIGINT` | NULL | 系统触发时为空 |
| `remark` | `VARCHAR(255)` | NULL | 改期原因等 |

**索引**：`idx_order_id(order_id)`。

---

## 3. 关键设计决策

### 3.1 套餐 + 单品混买：多态关联

购物车和订单明细共用一套结构：`item_type + item_id + quantity_per_table`。加购时不需要区分「这是套餐还是菜」，下单时按 `item_type` 分两次批量查价即可。代价是 JOIN 要分两次、不能建外键，换来混合下单不用写两套逻辑。

### 3.2 桌数作用于所有明细行（v3 重写）

**业务口径**：用户选「套餐 A + 单品 C + 单品 D」再选 10 桌，代表 **10 份套餐 A + 10 份单品 C + 10 份单品 D**。桌数是整单级别的放大器，不分套餐/单品。

| | v2 旧假设（已作废） | v3 现行口径 |
|---|---|---|
| 套餐行 `quantity` | = 桌数 | = `quantity_per_table × table_count` |
| 单品行 `quantity` | 用户填的份数，**不按桌** | = `quantity_per_table × table_count` |
| 计价逻辑 | 两种语义混着算 | 全表统一 `unit_price × quantity` |

**好处**：套餐和单品在计价上从此没有区别，一个循环算到底，比 v2 更干净。

**完整示例**：套餐 `2001` 喜宴十全席 ¥1388/桌（含乳猪、白灼虾、例汤各 1 份/桌），用户又单选乳猪、例汤各 1 份/桌，下单 **10 桌**。

| item_type | item_id | item_name | unit_price | per_table | quantity | subtotal |
|---|---|---|---|---|---|---|
| 2 套餐 | 2001 | 喜宴十全席 | 1388.00 | 1 | 10 | 13880.00 |
| 1 单品 | 1001 | 鸿运乳猪 | 888.00 | 1 | 10 | 8880.00 |
| 1 单品 | 1003 | 老火例汤 | 36.00 | 1 | 10 | 360.00 |

`banquet_order.table_count = 10`，`total_amount = 23120.00`。

### 3.3 订单明细存套餐 id，不展开成单品菜（v3 新增 · 核心）

**结论**：套餐在 `order_item` 里就是一行（`item_type=2`），但套餐实际含的菜以 `item_snapshot` JSON 记下来。不是二选一，是「计价」和「备料」两个用途分开存。

**为什么不能把套餐拆成一条条单品菜存**：

1. **套餐价摊不平（最致命）**：喜宴十全席卖 1388/桌，10 道菜单买总和可能是 1680 —— 套餐本来就是打包折扣价。展开后每行 `unit_price` 只能按 `1388/1680 ≈ 0.82619` 分摊，除不尽、要处理尾差，还造出「例汤值 29.76 元」这种从未定义过的价格。
2. **改菜没法退钱**：用户说「不要例汤了，退我钱」，套餐里的例汤值多少？没定义。所以套餐只能整体计价、整体退改。
3. **用户看到的东西对不上**：下单时是「喜宴十全席 ¥1388 × 10 桌」，订单详情却变成 10 道菜各带一个小数价格，客诉来源。

**但「一条条存」的直觉有一半是对的** —— 后厨不关心「喜宴十全席」，他要知道这单总共几份乳猪。所以同一订单需要两种视角：

| 视角 | 数据 | 面向 |
|---|---|---|
| 计价视角 | `order_item` 三行 | 用户 / 财务，`total_amount = 23120.00` |
| 备料视角 | 套餐行 `item_snapshot` + 单品计价行按 `dish_id` 合并 | 后厨 / 采购，**不参与计价** |

上例的后厨清单：乳猪 **20 份**（套餐 10 + 单选 10）、白灼虾 **10 份**、例汤 **20 份**。同一道菜两种来源合并成一行，厨房不用自己加。

**四种做法的取舍**：

| 做法 | 金额能算清 | 备料能查 | 评价 |
|---|---|---|---|
| **A 存套餐 id + 快照 JSON** | ✅ | ✅ 解析快照即可 | **一期选这个**，不加表 |
| B 全展开成单品菜一条条 | ❌ 套餐价摊不平 | ✅ | 别选，金额是编出来的 |
| C 父子行 `parent_item_id` 自关联 | ⚠️ SUM 必须过滤子行 | ✅ | 一张表混两种语义，漏一次过滤就重复计账 |
| D A + 派生表 `order_dish_item` | ✅ | ✅ 可直接 GROUP BY | 二期再上，见 §6 |

C 是「一条条存」的折中版（套餐行带价、菜挂下面且 `unit_price=NULL`），能跑，但从此每个金额查询都要记得过滤，对一人维护的项目不划算。

### 3.4 购物车不入库，且只存「一桌的菜单」

一期放小程序本地 Storage，结构：

```js
[{ itemType: 2, itemId: 2001, qtyPerTable: 1 },   // 套餐 A
 { itemType: 1, itemId: 1001, qtyPerTable: 1 },   // 单品 乳猪
 { itemType: 1, itemId: 1003, qtyPerTable: 2 }]   // 单品 例汤，每桌两份
```

**不存桌数、不存价格**。桌数是提交时才填的整单参数，所以用户把 10 桌改成 8 桌时购物车一个字节都不用动，前端重算总价即可。一个事务内写 `banquet_order` + `order_item` + `order_status_log`，成功后清本地购物车。

### 3.5 下单接口：后端必须重算

`POST /wx/order/submit` 收 `{ tableCount, items[] }`，四步用 `@Transactional` 包住：

1. 校验 `tableCount` 范围（如 1–100）。
2. 按 `itemType` 分两批查 `dish` / `set_menu`，**价格只取后端查出来的**，前端传价一律丢弃；同时校验 `status=1`。
3. `quantity = qtyPerTable × tableCount`，`subtotal = unit_price × quantity`，写 `order_item` 全量快照；套餐行同时把 `set_menu_item` 内容拷进 `item_snapshot`。
4. `total_amount = Σ subtotal_amount`，写订单头。

前端传价等于让用户自己改账单，这一步不能省。

### 3.6 两个容易出事的后续操作

- **后台改桌数**（酒席业务很常见）：改 `table_count` 时**必须同步重算所有明细行的 `quantity` / `subtotal_amount` 和订单头 `total_amount`**，只改订单头会对不上账；用 `version` 乐观锁防并发，并写一条 `order_status_log`。
- **套餐已含的菜又被单独加购**：喜宴里已有乳猪，用户再加一份 = 每桌 2 份乳猪。表结构不用管（两行明细各算各的），但前端要提示「套餐已含此菜，加购后每桌共 2 份」，避免客诉。

### 3.7 编号与幂等

`order_no` 建议 `yyyyMMdd + Redis INCR 六位`（如 `20261204000017`），加数据库唯一索引兜底。下单接口要防重复提交（前端按钮置灰 + 后端按用户+购物车指纹做短时幂等）。

### 3.8 状态机

| 值 | 含义 | 触发方 |
|---|---|---|
| `10` | 待确认 | 用户提交 |
| `20` | 已确认 | 后台电话确认后 |
| `30` | 服务中 | 后台 / 上门当天 |
| `40` | 已完成 | 后台 |
| `0` | 已取消 | 用户 / 后台 |

每次变更同步写一条 `order_status_log`。**取消订单只改 `status`，不删记录**（无逻辑删除，更要靠状态留痕）。

---

## 4. 建表顺序与脚本组织

无外键，理论上任意顺序都行，但按依赖顺序执行便于阅读：

1. `wx_user`
2. `dish`
3. `set_menu`
4. `set_menu_item`
5. `banquet_order`
6. `order_item`
7. `order_status_log`

**脚本组织（v4 已落地）：一张表一个 SQL 文件，共 7 个**，编号即上表顺序：

| 文件 | 表 |
|---|---|
| `docs/sql/001_wx_user.sql` | `wx_user` |
| `docs/sql/002_dish.sql` | `dish`（含 5 条幂等演示种子，可整段删） |
| `docs/sql/003_set_menu.sql` | `set_menu` |
| `docs/sql/004_set_menu_item.sql` | `set_menu_item` |
| `docs/sql/005_banquet_order.sql` | `banquet_order` |
| `docs/sql/006_order_item.sql` | `order_item` |
| `docs/sql/007_order_status_log.sql` | `order_status_log` |

原来的空文件 `001_create_dish.sql` 已删除 —— 不保留「只建 dish」和「建全部表」两份 DDL 并存，否则以后改列必然漏改一处。

执行（按编号顺序；把 `YOUR_PASSWORD` 换成本地 MySQL 密码）：

```bash
for f in docs/sql/0*.sql; do
  docker exec -i onetable-mysql mysql -uonetable -pYOUR_PASSWORD one_table < "$f"
done
```

每个文件都带 `CREATE TABLE IF NOT EXISTS` 保证幂等；`version` / `create_time` / `update_time` 都有 `DEFAULT`（见 §0 双保险）；4 个公共列统一排在 `id` 之后、业务列之前。
**改公共列时必须同步改 7 个 SQL + `BaseEntity` + `MetaHandler` + 本文 §0；调整列顺序时 7 个 SQL 必须一起改，不能只动一个。**

---

## 5. 落地前必须处理的现状问题

2026-12-04 11:19 复核：**原先列出的 1~4 项已全部完成**，剩下的是环境事实。

| # | 原问题 | 现状 |
|---|---|---|
| 1 | `001_create_dish.sql` 是 0 字节空文件、库里无表 | ✅ 空文件已删，7 个 SQL 已生成；库仍未执行，等你在本地按 §4 跑一遍 |
| 2 | DDL 要补 `create_by` / `update_by`、不能有 `deleted` | ✅ 口径变了：v4 起公共列只有 4 列，这两列都不建 |
| 3 | `version` 上 `@Version` + `fill=INSERT_UPDATE` 可能重复写 | ✅ 已改完：`fill` 改为 `INSERT`，`updateFill` 不碰 version；`+1` 归插件。本地 `mybatis-plus-extension-3.5.18.1-sources.jar` 实证 `OptimisticLockerInnerInterceptor:159/168/174` |
| 4 | `deleted` 死代码、`TableLogic` import、`<pre>` 注释过期 | ✅ 全部清理，两个 Java 文件已改，`mvn compile` 通过 |

仍需知道的环境事实：

1. Git 目前处于**零提交**状态（你要求回退），34 个文件在暂存区；提交备份在 `E:\workbuddy-memory\one-table\backup-before-undo.bundle`，需要时 `git fetch <bundle> master && git reset --hard FETCH_HEAD` 可恢复。这批新 SQL 和文档改动都还没提交。
2. 命令行 `mvn` 默认跑在 **JDK 8**，编 Spring Boot 4 会报「类文件具有错误的版本 61.0, 应为 52.0」。验证编译要显式指定 `JAVA_HOME=C:\Users\yi.zhang\.jdks\temurin-21.0.13.1`；IDEA 里 Project SDK 已设 21，不受影响。
3. MySQL 容器是 **8.0.46**，7 个 SQL 用 `utf8mb4_0900_ai_ci` 没问题；换到 5.7 需改排序规则。

---

## 6. 二期再建（本期不要动）

| 表 | 什么时候建 |
|---|---|
| **`order_dish_item`** | **要做采购单 / 库存扣减 / 按菜品统计销量时**。从 `item_snapshot` + 单品计价行展开的**纯派生表，不参与计价、可随时重建**。建议字段：`order_id` / `dish_id` / `dish_name` / `quantity` / `source_type`（1 套餐内含 / 2 用户单选），索引 `idx_order_id`、`idx_dish_id` |
| `user_address` | 需要「常用地址一键带出」时 |
| `cart` | 需要跨设备同步购物车时 |
| `admin_user` | 后台要账号体系时（现在 `WebStpUtil` 还没接账号） |
| `payment_record` | 接微信支付时（需先升级主体资质） |
| `dish_category` | 分类要后台动态维护时（一期用枚举） |
| `banner` | 首页轮播要后台配置时 |

`order_dish_item` 是 §3.3 里方案 D 的落点：一期用 JSON 快照足够，等真要 `GROUP BY dish_id` 做统计时再加表，从快照回填即可，**不会堵死路**。

---

## 7. 验收清单

**结构**

- [ ] 7 张表都含 **4 个公共列**（`id` / `create_time` / `update_time` / `version`），`id` 为 BIGINT 无自增
- [ ] **4 个公共列紧跟 `id` 之后、业务列之前**，7 个 SQL 的列顺序一致，没有把填充字段留在列尾
- [ ] 7 张表的公共列定义与 `BaseEntity` / `MetaHandler` 一致，且 `version` 只在 `insertFill` 里赋 1
- [ ] **所有表都没有 `create_by` / `update_by` / `deleted` 列**，自定义 SQL 里也没有 `deleted = 0` 条件
- [ ] 7 个 SQL 文件与本文 §2 的字段逐列一致
- [ ] 所有金额列为 `DECIMAL(10,2)`
- [ ] `wx_user.openid`、`banquet_order.order_no`、`set_menu_item(set_menu_id,dish_id)` 唯一索引存在
- [ ] `dish.idx_category_status`、`set_menu.idx_status_sort`、`set_menu_item.idx_dish`、`order_item.idx_order_id`、`order_status_log.idx_order_id`、`banquet_order` 的 3 个索引都存在
- [ ] 无任何外键

**v3 业务口径**

- [ ] `order_item` 含 `quantity_per_table`，且每行满足 `quantity = quantity_per_table × table_count`
- [ ] `order_item.item_snapshot`：**套餐行 NOT NULL 且能解析出菜名**，单品行为 NULL
- [ ] `order_item` 中**只有 `item_type` 1 / 2**，不存在「套餐内的菜」这类行
- [ ] `SUM(order_item.subtotal_amount) = banquet_order.total_amount`，SUM 时无需过滤父子行
- [ ] 购物车只存 `itemType / itemId / qtyPerTable`，不存桌数、不存价格
- [ ] 下单接口按 `itemType` 分两批重查后端价格，前端传价被丢弃
- [ ] 改桌数会同步重算所有明细行 + 订单头金额

**运行时**

- [ ] 插入一条 `wx_user` 后，`version=1`、`create_time` / `update_time` 非 NULL
- [ ] 商品停用走 `status=0`，不做物理删除
- [ ] 用 JDK 21 编译通过

---

> **DDL 已生成**：`docs/sql/001_wx_user.sql` ~ `007_order_status_log.sql`，一张表一个文件，按编号顺序执行（见 §4）。本文只描述设计、不重复贴 `CREATE TABLE`，改字段时两处都要动。


