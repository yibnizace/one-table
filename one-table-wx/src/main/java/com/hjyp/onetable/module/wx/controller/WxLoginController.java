package com.hjyp.onetable.module.wx.controller;

import com.hjyp.onetable.common.result.Result;
import com.hjyp.onetable.module.wx.dto.WxLoginDTO;
import com.hjyp.onetable.module.wx.dto.WxLoginVO;
import com.hjyp.onetable.module.wx.service.WxUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;


@RestController
@RequiredArgsConstructor
@RequestMapping("/wx")
public class WxLoginController {

    private final WxUserService wxUserService;

    @PostMapping("/login")
    public Result<WxLoginVO> login(@Validated @RequestBody WxLoginDTO dto) {
        return Result.success(wxUserService.login(dto.getCode()));
    }

}
