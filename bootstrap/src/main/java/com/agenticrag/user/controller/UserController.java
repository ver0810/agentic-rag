package com.agenticrag.user.controller;

import com.agenticrag.user.auth.AuthConstants;
import com.agenticrag.user.auth.CurrentUser;
import com.agenticrag.user.auth.RefreshTokenRequest;
import com.agenticrag.user.auth.RequireRole;
import com.agenticrag.user.dto.*;
import com.agenticrag.user.service.UserService;
import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.*;

/**
 * 用户管理控制器，处理注册、登录、刷新令牌、密码修改及用户信息查询。
 * 主要端点：POST /user/register、POST /user/login、POST /user/refresh、
 * POST /user/logout、POST /user/password/update、GET /user/info、
 * GET /user/list（管理员）、DELETE /user/{id}（管理员）。
 */
@RestController
@RequestMapping("/user")
@Tag(name = "用户认证与管理", description = "注册、登录、令牌刷新、密码修改及用户信息管理")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @Operation(summary = "用户注册")
    @ApiResponse(responseCode = "200", description = "注册成功，返回提示信息")
    @PostMapping("/register")
    public String register(@RequestBody UserRegisterRequest request) {
        return userService.register(request);
    }

    @Operation(summary = "用户登录")
    @ApiResponse(responseCode = "200", description = "登录成功，返回访问令牌与刷新令牌")
    @PostMapping("/login")
    public LoginResponse login(@RequestBody UserLoginRequest request) {
        return userService.login(request);
    }

    @Operation(summary = "刷新访问令牌")
    @ApiResponse(responseCode = "200", description = "刷新成功，返回新的访问令牌")
    @PostMapping("/refresh")
    public LoginResponse refresh(@RequestBody RefreshTokenRequest request) {
        return userService.refreshToken(request.getRefreshToken());
    }

    @Operation(summary = "用户登出")
    @ApiResponse(responseCode = "200", description = "登出成功")
    @PostMapping("/logout")
    public void logout(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                       @RequestBody(required = false) RefreshTokenRequest request) {
        String accessToken = extractBearerToken(authorization);
        String refreshToken = request == null ? null : request.getRefreshToken();
        userService.logout(accessToken, refreshToken);
    }

    @Operation(summary = "修改密码")
    @ApiResponse(responseCode = "200", description = "密码修改成功")
    @SecurityRequirement(name = "BearerAuth")
    @PostMapping("/password/update")
    public void updatePassword(@CurrentUser String userId, @RequestBody UserUpdatePasswordRequest request) {
        userService.updatePassword(userId, request);
    }

    @Operation(summary = "获取当前登录用户信息")
    @ApiResponse(responseCode = "200", description = "返回用户信息")
    @SecurityRequirement(name = "BearerAuth")
    @GetMapping("/info")
    public UserDTO getUserInfo(@CurrentUser String userId) {
        return userService.getUserInfo(userId);
    }

    @Operation(summary = "查询用户列表（管理员）")
    @ApiResponse(responseCode = "200", description = "返回用户列表")
    @SecurityRequirement(name = "BearerAuth")
    @GetMapping("/list")
    @RequireRole("admin")
    public List<UserDTO> listUsers() {
        return userService.listUsers();
    }

    @Operation(summary = "删除用户（管理员）")
    @ApiResponse(responseCode = "200", description = "删除成功")
    @SecurityRequirement(name = "BearerAuth")
    @DeleteMapping("/{id}")
    @RequireRole("admin")
    public void deleteUser(@PathVariable String id) {
        userService.removeById(id);
    }

    private String extractBearerToken(String authorization) {
        if (authorization == null || !authorization.startsWith(AuthConstants.TOKEN_PREFIX)) {
            return null;
        }
        return authorization.substring(AuthConstants.TOKEN_PREFIX.length()).trim();
    }
}
