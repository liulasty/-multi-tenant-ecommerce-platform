package com.tenant.ecommerce.user.controller;

import com.tenant.ecommerce.common.api.PageResponse;
import com.tenant.ecommerce.common.api.Result;
import com.tenant.ecommerce.user.dto.UserPageRequest;
import com.tenant.ecommerce.user.dto.UserUpdateRequest;
import com.tenant.ecommerce.user.dto.UserVO;
import com.tenant.ecommerce.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/{id}")
    public Result<UserVO> getUserById(@PathVariable Long id) {
        UserVO vo = userService.getUserById(id);
        return Result.success(vo);
    }

    @PutMapping("/{id}")
    public Result<UserVO> updateUser(@PathVariable Long id,
                                     @Valid @RequestBody UserUpdateRequest request) {
        UserVO vo = userService.updateUser(id, request);
        return Result.success(vo);
    }

    @PutMapping("/{id}/disable")
    public Result<Void> disableUser(@PathVariable Long id) {
        userService.disableUser(id);
        return Result.success();
    }

    @GetMapping("/page")
    public Result<PageResponse<UserVO>> getUserPage(@Valid UserPageRequest request) {
        PageResponse<UserVO> page = userService.getUserPage(request);
        return Result.success(page);
    }

    @PutMapping("/{id}/enable")
    public Result<Void> enableUser(@PathVariable Long id) {
        userService.enableUser(id);
        return Result.success();
    }
}
