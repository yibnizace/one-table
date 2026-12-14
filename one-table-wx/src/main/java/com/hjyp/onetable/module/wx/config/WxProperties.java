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