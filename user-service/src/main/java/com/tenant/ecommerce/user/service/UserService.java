package com.tenant.ecommerce.user.service;

import com.tenant.ecommerce.common.api.PageResponse;
import com.tenant.ecommerce.user.dto.RegisterRequest;
import com.tenant.ecommerce.user.dto.UserPageRequest;
import com.tenant.ecommerce.user.dto.UserUpdateRequest;
import com.tenant.ecommerce.user.dto.UserVO;
import com.tenant.ecommerce.user.entity.User;

public interface UserService {

    User register(RegisterRequest request);

    UserVO getUserById(Long id);

    UserVO updateUser(Long id, UserUpdateRequest request);

    void disableUser(Long id);

    User getUserByUsername(String username);

    PageResponse<UserVO> getUserPage(UserPageRequest request);

    void enableUser(Long id);
}
