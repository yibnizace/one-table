package com.hjyp.onetable.module.wx.service;

import com.hjyp.onetable.module.wx.dto.WxLoginVO;

public interface WxUserService {
    /**
     * 微信登录
     *
     * @param code 微信登录凭证
     * @return 登录成功返回用户信息，登录失败返回 null
     */
    WxLoginVO login(String code);
}
