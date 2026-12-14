package com.hjyp.onetable.module.wx.dto;

import lombok.Data;

@Data
public class WxSessionDTO {
    private String openid;

    private String sessionKey;   // 不落库、不下发

    private String unionid;      // 个人主体通常拿不到，可空

    private Integer errcode;     // 成功时此字段缺失（解析后为 null）

    private String errmsg;
}
