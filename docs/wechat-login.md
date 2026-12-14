# 微信登录实现方案（从 0 到跑通）

> 日期：2026-12-09
> 范围：one-table 小程序端「微信一键登录」
> 状态：方案定稿，待实施（本文只描述方案，不改代码）
> 前置结论：**个人主体小程序**只能走 `wx.login()` 静默登录拿 `openid`，不涉及手机号组件、不涉及微信支付。

---

## 0. 一句话结论

小程序端 `wx.login()` 拿临时 `code` → 后端用 `appid + secret + code` 调微信 `jscode2session` 换 `openid` → 用 `openid` 查 `wx_user` 表，查不到就自动注册 → `WxStpUtil.login(userId)` 签发 token → 返回 `{token, 用户信息}`。整个链路**不需要手机号，也不需要把 `session_key` 存库**。

## 1. 登录时序

```mermaid
sequenceDiagram
    participant MP as 小程序
    participant BE as 后端 /wx/login
    participant WX as 微信服务器
    participant DB as MySQL wx_user

    MP->>MP: wx.login() 拿临时 code
    MP->>BE: POST /wx/login {code}
    BE->>WX: jscode2session(appid, secret, code)
    WX-->>BE: {openid, session_key}（或 errcode）
    BE->>DB: 按 openid 查 wx_user
    alt 首次登录（查不到）
        DB-->>BE: 无
        BE->>DB: insert 自动注册（雪花 id）
    else 老用户
        DB-->>BE: 命中
        BE->>DB: update last_login_time
    end
    BE->>BE: WxStpUtil.login(userId) 签 token
    BE-->>MP: {token, userInfo}
    MP->>MP: 存 token，后续请求带 Authorization: Bearer xxx
```

文字版：`wx.login → code → jscode2session → openid → 查/建用户 → 签 token → 回前端`。

---

## 2. 现状盘点（2026-12-09 实测）

### 2.1 已经有的，直接用，不用重写

| 组件 | 位置 | 说明 |
|---|---|---|
| Sa-Token 双账号体系 | `SaTokenConfig` | `stpWxLogic`("wx") / `stpWebLogic`("web") 已隔离；拦截器 `/wx/**` 走 wx 体系，`/wx/login` 已在白名单 |
| 登录态工具 | `WxStpUtil` | `login/logout/checkLogin/getLoginId/getLoginIdAsLong/getTokenValue` 已封装 |
| 统一响应 | `Result / ResultCode / BizException` | 登录失败直接 `throw new BizException(...)` |
| 全局异常 | `GlobalExceptionHandler` | `NotLoginException → 401`、`BizException → 500/业务码` 已接好 |
| 实体基类 | `BaseEntity` | `id`(雪花) / `createTime` / `updateTime` / `version` 已就绪 |
| Mapper 扫描 | `MybatisPlusConfig` | `@MapperScan("com.hjyp.onetable.**.mapper")`，Mapper 放对包即自动生效 |
| Redis | `RedisConfig / RedisUtil` | 已配好，但 **Sa-Token 还没接 Redis（token 存内存）**，见 §6.4 |
| Hutool | `one-table-common/pom.xml` 已声明 `hutool-all` | wx 依赖 common，compile 作用域**自动传递**，wx 模块无需再加（见 §5.1） |
| `wx_user` 表 | `docs/sql/001_wx_user.sql` | 字段齐、`uk_openid` 唯一索引就位 |

### 2.2 缺的，本次要新建/改

| 类 | 状态 | 职责 |
|---|---|---|
| `WxUser` 实体 | 新建 | 对应 `wx_user` 表 |
| `WxUserMapper` | 新建 | MP BaseMapper |
| `WxProperties` 配置类 | 新建 | 读 `wx.appid` / `wx.secret` |
| `WxLoginDTO / WxSessionDTO / WxLoginVO` | 新建 | 入参 / 微信返回 / 出参 |
| `WxUserService(+Impl)` | 新建 | 核心登录逻辑（换 openid、查建用户、签 token） |
| `WxLoginController` | 修改 | `GET` 占位 → `POST /wx/login` 真实现 |

---

## 3. 文件与改动清单

```
one-table-wx/src/main/java/com/hjyp/onetable/module/wx/
├── controller/
│   └── WxLoginController.java          [改] GET 占位 → POST 真实现
├── config/
│   └── WxProperties.java               [新] @ConfigurationProperties(prefix="wx")
├── entity/
│   └── WxUser.java                     [新] @TableName("wx_user")
├── mapper/
│   └── WxUserMapper.java               [新] extends BaseMapper<WxUser>
├── dto/
│   ├── WxLoginDTO.java                 [新] { code }
│   ├── WxSessionDTO.java               [新] 微信 jscode2session 响应
│   └── WxLoginVO.java                  [新] { token, user }
└── service/
    ├── WxUserService.java              [新] 接口
    └── impl/
        └── WxUserServiceImpl.java      [新] 实现

one-table-bootstrap/.../application-dev.yaml  [改] 加 wx.appid / wx.secret
```

---

## 4. 前置准备（一次性，非代码）

1. **拿 appid / appsecret**：登录 [微信公众平台](https://mp.weixin.qq.com) →「开发管理 → 开发设置」→ AppID、AppSecret。
2. **开发期联调**：小程序开发者工具里勾选「详情 → 本地设置 → 不校验合法域名」，否则 `http://localhost:8080` 会被拦。上线前再去后台把正式域名加进「request 合法域名」。

---

## 5. 分步实现

### 5.1 依赖确认（Hutool 已就绪，无需加依赖）

`one-table-common/pom.xml` 已经声明了 `hutool-all`（compile 作用域），而 wx 模块依赖 common，
Maven 依赖会**自动传递**，所以 wx 里直接 `import cn.hutool.http.HttpUtil` / `cn.hutool.json.JSONUtil` 即可，
**不需要在 wx 模块 pom 里再加一遍**。

> 说明：根 pom 的 `<dependencyManagement>` 只管理版本号，本身不引入依赖；
> 真正把 hutool 放进 classpath 的是 common 模块那一条 `<dependency>`，它随依赖链传到了 wx。
> 备选：若哪天不想用 Hutool，可换 Spring 6 自带 `RestClient`（零依赖，但代码稍长）。

### 5.2 配置类 `WxProperties`

```java
package com.hjyp.onetable.module.wx.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "wx")
public class WxProperties {
    /** 小程序 AppID */
    private String appid;
    /** 小程序 AppSecret */
    private String secret;
}
```

`application-dev.yaml` 追加（值先用占位符，等你拿到真实 appid/secret 填进去）：

```yaml
wx:
  appid: wx你的AppID
  secret: 你的AppSecret
```

### 5.3 实体 `WxUser`

字段与 `001_wx_user.sql` 逐列对齐；`id / createTime / updateTime / version` 由 `BaseEntity` 提供。

```java
package com.hjyp.onetable.module.wx.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hjyp.onetable.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wx_user")
public class WxUser extends BaseEntity {

    /** 微信 openid，登录身份凭据，唯一 */
    private String openid;

    /** 个人主体拿不到（需绑开放平台），可空 */
    private String unionid;

    /** 用户手填电话，仅作下单默认值，非登录凭据 */
    private String phone;

    private String nickname;

    private String avatarUrl;

    /** 1 正常 / 0 停用 */
    private Integer status;

    /** 最近一次登录时间 */
    private LocalDateTime lastLoginTime;
}
```

### 5.4 Mapper

```java
package com.hjyp.onetable.module.wx.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hjyp.onetable.module.wx.entity.WxUser;

public interface WxUserMapper extends BaseMapper<WxUser> {
}
```

`MybatisPlusConfig` 的 `@MapperScan("com.hjyp.onetable.**.mapper")` 会自动扫到它。

### 5.5 DTO

**入参 `WxLoginDTO`**（`wx.login` 给的 code）：

```java
package com.hjyp.onetable.module.wx.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class WxLoginDTO {
    @NotBlank(message = "code 不能为空")
    private String code;
}
```

**微信响应 `WxSessionDTO`**（`jscode2session` 返回）：

```java
@Data
public class WxSessionDTO {
    private String openid;
    private String sessionKey;   // 不落库、不下发
    private String unionid;      // 个人主体通常拿不到，可空
    private Integer errcode;     // 成功时此字段缺失（解析后为 null）
    private String errmsg;
}
```

> 注意：微信**成功**响应只有 `openid / session_key`（可能带 `unionid`），**失败**才带 `errcode / errmsg`。所以判断失败用 `errcode != null && errcode != 0`，不能用 `errcode == 0` 判断成功。

**出参 `WxLoginVO`**：

```java
@Data
@AllArgsConstructor
public class WxLoginVO {
    private String token;       // Sa-Token 令牌
    private WxUser user;        // 用户信息（前端缓存昵称/头像/手机号）
}
```

### 5.6 调微信 code2session

封装成一个私有方法，放在 service 里：

```java
private WxSessionDTO code2Session(String code) {
    String url = "https://api.weixin.qq.com/sns/jscode2session";
    Map<String, Object> params = new HashMap<>();
    params.put("appid", wxProperties.getAppid());
    params.put("secret", wxProperties.getSecret());
    params.put("js_code", code);
    params.put("grant_type", "authorization_code");

    // 5 秒超时，别让一个慢请求拖垮整个登录接口
    String body = HttpRequest.get(url)
            .form(params)
            .timeout(5000)
            .execute()
            .body();

    return JSONUtil.toBean(body, WxSessionDTO.class);
}
```

### 5.7 核心登录逻辑 `WxUserServiceImpl`

```java
@Service
@RequiredArgsConstructor
public class WxUserServiceImpl implements WxUserService {

    private final WxUserMapper wxUserMapper;
    private final WxProperties wxProperties;

    @Override
    public WxLoginVO login(String code) {
        // 1. 换 openid（code 只能用一次，失败直接抛业务异常）
        WxSessionDTO session = code2Session(code);
        if (session.getErrcode() != null && session.getErrcode() != 0) {
            throw new BizException("微信登录失败：" + session.getErrmsg());
        }
        String openid = session.getOpenid();

        // 2. 查用户，查不到就自动注册
        WxUser user = wxUserMapper.selectOne(
                new LambdaQueryWrapper<WxUser>().eq(WxUser::getOpenid, openid));

        if (user == null) {
            user = new WxUser();
            user.setOpenid(openid);
            user.setUnionid(session.getUnionid());
            user.setStatus(1);
            user.setLastLoginTime(LocalDateTime.now());
            try {
                wxUserMapper.insert(user);        // id 由雪花算法生成
            } catch (DuplicateKeyException e) {
                // 并发首次登录：uk_openid 兜底，别人已插入 → 重查
                user = wxUserMapper.selectOne(
                        new LambdaQueryWrapper<WxUser>().eq(WxUser::getOpenid, openid));
            }
        } else {
            user.setLastLoginTime(LocalDateTime.now());
            wxUserMapper.updateById(user);
        }

        // 3. 签 token（token 值写进 Sa-Token，session_key 这里直接丢弃，见 §6.1）
        WxStpUtil.login(user.getId());

        // 4. 组装返回
        return new WxLoginVO(WxStpUtil.getTokenValue(), user);
    }
}
```

### 5.8 Controller 改造

把占位的 `GET /wx/login` 换成 `POST /wx/login`：

```java
@RestController
@RequestMapping("/wx")
@RequiredArgsConstructor
public class WxLoginController {

    private final WxUserService wxUserService;

    @PostMapping("/login")
    public Result<WxLoginVO> login(@Validated @RequestBody WxLoginDTO dto) {
        return Result.success(wxUserService.login(dto.getCode()));
    }
}
```

---

## 6. 关键决策与坑

### 6.1 `session_key` 不落库、不下发

微信明确要求 `session_key` 不下发前端。本项目**用不到它解密**（不存用户手机号、不搞「获取微信步数/敏感数据」），所以拿到后直接丢弃。`wx_user` 表里也没有 `session_key` 列，全链路一致。

### 6.2 `code` 一次性 + 5 分钟有效

- 每次登录都要前端**重新 `wx.login()` 拿新 code**，不能复用旧 code（复用会返回 `errcode 40163`）。
- 常见错误码：`40029` code 无效、`45011` 频率超限、`40163` code 已使用、`-1` 系统繁忙。文档里把 errmsg 透传出来便于排查。

### 6.3 并发首次登录：靠 `uk_openid` 兜底

两个请求同时带同一 openid 首次登录，都查到 null、都去 insert，其中一个会抛 `DuplicateKeyException`。方案：catch 后重查，保证拿到同一条记录。`uk_openid` 唯一索引是这道保险的根基，**不要删**。

### 6.4 token 存内存 vs Redis（当前是内存）

Sa-Token 当前**没接 Redis**，token 存 JVM 内存：**服务一重启，所有用户都要重新登录**。开发期够用；上线前建议接入（引入 sa-token 的 redis 集成，让 token 落到已有的 Redis）。

> 风险提示：Sa-Token 的 Redis 集成在 **Boot 4 + Jackson 3** 下的兼容性需要实测验证，实施时单独确认依赖坐标，不在本文展开。

### 6.5 `appsecret` 敏感

项目目前明文提交配置（历史决定）。`appsecret` 属于泄露即可被盗用小程序身份的凭据，建议至少放到环境变量或独立 `*-secret.yaml`（`.gitignore` 排除）。是否照做由你定，本文只提示。

### 6.6 `status=0` 停用用户（可选，一期可不做）

如果要封禁用户，登录时加一句：查到 `user.getStatus() == 0` → `throw new BizException("账号已停用")`。一期没这个诉求可以先不加。

---

## 7. 小程序端配合（前端）

### 7.1 拿 code

```js
wx.login({
  success(res) {
    if (res.code) {
      // 把 code 发给后端
    }
  }
});
```

### 7.2 调登录 + 存 token

```js
wx.request({
  url: 'http://localhost:8080/wx/login',
  method: 'POST',
  data: { code: res.code },
  success(r) {
    const body = r.data;              // { code, message, data: { token, user } }
    if (body.code === 200) {
      wx.setStorageSync('token', body.data.token);
      wx.setStorageSync('user', body.data.user);
    }
  }
});
```

### 7.3 统一请求头封装

后续所有请求封装一层，自动带 token：

```js
function request(options) {
  const token = wx.getStorageSync('token');
  options.header = Object.assign({}, options.header, {
    Authorization: token ? 'Bearer ' + token : ''
  });
  return new Promise((resolve, reject) => {
    wx.request({
      ...options,
      success: resolve,
      fail: reject
    });
  });
}
```

后端 `SaTokenConfig` 已经配了 `token-name: Authorization`、`token-prefix: Bearer`、`is-read-cookie: false`，正好对上。

---

## 8. 验收清单

- [ ] `POST /wx/login` 传 code，返回 `{token, user}`，token 非空
- [ ] 首次登录自动插入一条 `wx_user`，`openid` 正确、`version=1`、`create_time/update_time` 非空
- [ ] 二次登录不重复插，只更新 `last_login_time`
- [ ] 带 `Authorization: Bearer <token>` 访问 `/wx/**` 通过；不带 token 返回 `401`
- [ ] 传假 code / 复用 code，返回业务错误（errcode 40029 / 40163）
- [ ] 并发首次登录不产生两条记录（`uk_openid` 兜底）
- [ ] `session_key` 未出现在任何返回值和数据库里

---

## 9. 下一步

1. 你拿到 AppID / AppSecret 后，我按 §3 的清单把代码落地（当前已明确：新建 7 个类 + 改 1 个 Controller + 改 `application-dev.yaml`）。
2. 跑通登录后，接着做「我的」页用户信息回填（`phone / nickname / avatar` 的补全接口）。
3. 待办清单里还有几件未决的事，等你有空一起定：`order` 表名（保留字问题）、`application-dev.yaml` 里残留的 `logic-delete-field: deleted`、`README.md` §9 三处过时描述。
