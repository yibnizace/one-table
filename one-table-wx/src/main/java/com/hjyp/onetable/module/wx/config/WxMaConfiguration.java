package com.hjyp.onetable.module.wx.config;

import cn.binarywang.wx.miniapp.api.WxMaService;
import cn.binarywang.wx.miniapp.api.impl.WxMaServiceImpl;
import cn.binarywang.wx.miniapp.config.impl.WxMaDefaultConfigImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 微信小程序 SDK 装配。
 *
 * 不用 wx-java-miniapp-spring-boot-starter，手动 new WxMaServiceImpl + setWxMaConfig，
 * 规避 starter 自动配置在 Spring Boot 4 下的兼容风险。
 */
@Configuration
@RequiredArgsConstructor
public class WxMaConfiguration {

    private final WxProperties wxProperties;

    @Bean
    public WxMaService wxMaService() {
        WxMaDefaultConfigImpl config = new WxMaDefaultConfigImpl();
        config.setAppid(wxProperties.getAppid());
        config.setSecret(wxProperties.getSecret());

        WxMaService service = new WxMaServiceImpl();
        service.setWxMaConfig(config);
        return service;
    }
}
