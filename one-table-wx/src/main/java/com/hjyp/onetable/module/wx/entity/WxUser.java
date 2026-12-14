package com.hjyp.onetable.module.wx.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hjyp.onetable.infrastructure.entity.BaseEntity;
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