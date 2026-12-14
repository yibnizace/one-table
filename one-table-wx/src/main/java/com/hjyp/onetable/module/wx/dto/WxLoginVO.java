package com.hjyp.onetable.module.wx.dto;

import com.hjyp.onetable.module.wx.entity.WxUser;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class WxLoginVO {
    private String token;       // Sa-Token 令牌

    private WxUser user;        // 用户信息（前端缓存昵称/头像/手机号）
}