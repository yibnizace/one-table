package com.hjyp.onetable.module.wx.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class WxLoginDTO {
    @NotBlank(message = "code 不能为空")
    private String code;
}