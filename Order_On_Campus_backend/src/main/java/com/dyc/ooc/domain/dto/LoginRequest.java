package com.dyc.ooc.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.ToString;

@Data
@Schema(description = "登录请求参数")
public class LoginRequest {

    @Schema(description = "学号")
    private String userId;

    @Schema(description = "密码")
    @ToString.Exclude
    private String password;
}
