package com.foxl0323.smartcampus.controller;

import com.foxl0323.smartcampus.common.ApiResponse;
import com.foxl0323.smartcampus.dto.system.PingResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "系统", description = "服务连通性检查")
@RestController
@RequestMapping("/api/system")
public class SystemController {

    @Operation(summary = "服务连通性检查")
    @GetMapping("/ping")
    public ApiResponse<PingResponse> ping() {
        return ApiResponse.success(new PingResponse(
            "UP",
            OffsetDateTime.now(ZoneId.of("Asia/Shanghai"))));
    }
}
