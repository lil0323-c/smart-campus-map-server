package com.foxl0323.smartcampus.controller;

import com.foxl0323.smartcampus.ai.AiChatService;
import com.foxl0323.smartcampus.common.ApiResponse;
import com.foxl0323.smartcampus.dto.ai.AiChatRequest;
import com.foxl0323.smartcampus.dto.ai.AiSessionRenameRequest;
import com.foxl0323.smartcampus.security.CurrentUserProvider;
import com.foxl0323.smartcampus.security.annotation.RequireAuth;
import com.foxl0323.smartcampus.dto.ai.AiMessageResponse;
import com.foxl0323.smartcampus.dto.ai.AiSessionResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Tag(name = "AI 对话", description = "AI 助手问答接口")
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiChatController {

    private final AiChatService aiChatService;
    private final CurrentUserProvider currentUserProvider;

    @Operation(summary = "多轮问答（SSE 流式）",
        description = "事件序列：delta（增量文本）→ done（会话ID）或 error（错误信息）。POST + Bearer 鉴权，前端需用 fetch 流式解析（EventSource 不支持自定义头）")
    @PostMapping("/chat/stream")
    @RequireAuth
    @SecurityRequirement(name = "BearerAuth")
    public SseEmitter chatStream(@RequestBody @Valid AiChatRequest request, HttpServletResponse response) {
        // 防代理缓冲：Nginx 需要 X-Accel-Buffering: no，否则流式被攒成一次性返回
        response.setHeader("Cache-Control", "no-cache");
        response.setHeader("X-Accel-Buffering", "no");
        Long userId = currentUserProvider.currentUser().getId();
        return aiChatService.chatStream(userId, request.sessionId(), request.message());
    }

    @Operation(summary = "会话列表", description = "当前用户的 AI 会话，按最近活跃倒序")
    @GetMapping("/sessions")
    @RequireAuth
    @SecurityRequirement(name = "BearerAuth")
    public ApiResponse<List<AiSessionResponse>> sessions() {
        Long userId = currentUserProvider.currentUser().getId();
        return ApiResponse.success(aiChatService.listSessions(userId));
    }

    @Operation(summary = "会话消息", description = "指定会话的全部消息，按时间正序")
    @GetMapping("/sessions/{sessionId}/messages")
    @RequireAuth
    @SecurityRequirement(name = "BearerAuth")
    public ApiResponse<List<AiMessageResponse>> messages(@PathVariable Long sessionId) {
        Long userId = currentUserProvider.currentUser().getId();
        return ApiResponse.success(aiChatService.listMessages(userId, sessionId));
    }

    @Operation(summary = "重命名会话", description = "修改指定会话的标题；不影响会话的最近活跃排序")
    @PatchMapping("/sessions/{sessionId}")
    @RequireAuth
    @SecurityRequirement(name = "BearerAuth")
    public ApiResponse<Void> renameSession(@PathVariable Long sessionId,
                                           @RequestBody @Valid AiSessionRenameRequest request) {
        Long userId = currentUserProvider.currentUser().getId();
        aiChatService.renameSession(userId, sessionId, request.title());
        return ApiResponse.success("重命名成功");
    }

    @Operation(summary = "删除会话", description = "物理删除指定会话，连带其全部消息与用量记录，不可恢复")
    @DeleteMapping("/sessions/{sessionId}")
    @RequireAuth
    @SecurityRequirement(name = "BearerAuth")
    public ApiResponse<Void> deleteSession(@PathVariable Long sessionId) {
        Long userId = currentUserProvider.currentUser().getId();
        aiChatService.deleteSession(userId, sessionId);
        return ApiResponse.success("删除成功");
    }
}
