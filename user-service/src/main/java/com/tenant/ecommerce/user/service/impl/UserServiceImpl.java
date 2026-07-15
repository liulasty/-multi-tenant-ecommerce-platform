package com.tenant.ecommerce.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tenant.ecommerce.common.api.PageResponse;
import com.tenant.ecommerce.common.api.ResultCode;
import com.tenant.ecommerce.common.exception.BusinessException;
import com.tenant.ecommerce.common.tenant.TenantKeyHelper;
import com.tenant.ecommerce.user.dto.RegisterRequest;
import com.tenant.ecommerce.user.dto.UserPageRequest;
import com.tenant.ecommerce.user.dto.UserUpdateRequest;
import com.tenant.ecommerce.user.dto.UserVO;
import com.tenant.ecommerce.user.entity.User;
import com.tenant.ecommerce.user.mapper.UserMapper;
import com.tenant.ecommerce.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private static final long USER_CACHE_TTL = 1; // 1 hour
    private static final long NULL_CACHE_TTL = 1; // 1 minute for null cache (cache penetration)

    private final UserMapper userMapper;
    private final RedisTemplate<String, Object> redisTemplate;
    private final BCryptPasswordEncoder passwordEncoder;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public User register(RegisterRequest request) {
        // Check username uniqueness within tenant
        User existing = userMapper.findByUsername(request.getUsername());
        if (existing != null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "Username already exists: " + request.getUsername());
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setPhone(request.getPhone());
        user.setEmail(request.getEmail());
        user.setNickName(request.getNickName() != null ? request.getNickName() : request.getUsername());
        user.setStatus(1); // ENABLED
        user.setCreateTime(LocalDateTime.now());
        user.setUpdateTime(LocalDateTime.now());

        userMapper.insert(user);
        log.info("User registered: username={}, id={}", user.getUsername(), user.getId());

        return user;
    }

    @Override
    public UserVO getUserById(Long id) {
        String cacheKey = TenantKeyHelper.buildRedisKey("user", id.toString());

        // Try cache first
        Object cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached instanceof UserVO vo) {
            return vo;
        }

        // Cache penetration protection: cached null
        if (cached != null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在: " + id);
        }

        // DB query
        User user = userMapper.selectById(id);
        if (user == null) {
            redisTemplate.opsForValue().set(cacheKey, null, NULL_CACHE_TTL, TimeUnit.MINUTES);
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在: " + id);
        }

        UserVO vo = convertToVO(user);

        // Cache with TTL
        redisTemplate.opsForValue().set(cacheKey, vo, USER_CACHE_TTL, TimeUnit.HOURS);

        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserVO updateUser(Long id, UserUpdateRequest request) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在: " + id);
        }

        if (StringUtils.hasText(request.getPhone())) {
            user.setPhone(request.getPhone());
        }
        if (request.getEmail() != null) {
            user.setEmail(request.getEmail());
        }
        if (StringUtils.hasText(request.getNickName())) {
            user.setNickName(request.getNickName());
        }
        if (request.getAvatar() != null) {
            user.setAvatar(request.getAvatar());
        }
        user.setUpdateTime(LocalDateTime.now());

        userMapper.updateById(user);
        log.info("User updated: id={}", id);

        // Evict cache
        evictUserCache(id);

        return convertToVO(user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void disableUser(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在: " + id);
        }

        user.setStatus(0); // DISABLED
        user.setUpdateTime(LocalDateTime.now());
        userMapper.updateById(user);

        // Evict cache
        evictUserCache(id);
        log.info("User disabled: id={}", id);
    }

    @Override
    public User getUserByUsername(String username) {
        return userMapper.findByUsername(username);
    }

    @Override
    public PageResponse<UserVO> getUserPage(UserPageRequest request) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        if (request.getUsername() != null && !request.getUsername().isEmpty()) {
            wrapper.like(User::getUsername, request.getUsername());
        }
        if (request.getPhone() != null && !request.getPhone().isEmpty()) {
            wrapper.like(User::getPhone, request.getPhone());
        }
        if (request.getStatus() != null) {
            wrapper.eq(User::getStatus, request.getStatus());
        }
        wrapper.orderByDesc(User::getCreateTime);

        IPage<User> page = new Page<>(request.getPageNum(), request.getPageSize());
        IPage<User> result = userMapper.selectPage(page, wrapper);

        List<UserVO> voList = result.getRecords().stream()
                .map(this::convertToVO)
                .toList();
        return PageResponse.of(result.getTotal(), request.getPageNum(), request.getPageSize(), voList);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void enableUser(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "用户不存在: " + id);
        }
        user.setStatus(1);  // ENABLED
        user.setUpdateTime(LocalDateTime.now());
        userMapper.updateById(user);

        // Evict cache
        evictUserCache(id);
        log.info("User enabled: id={}", id);
    }

    private void evictUserCache(Long userId) {
        String cacheKey = TenantKeyHelper.buildRedisKey("user", userId.toString());
        redisTemplate.delete(cacheKey);
        log.debug("Evicted user cache for key: {}", cacheKey);
    }

    private UserVO convertToVO(User user) {
        UserVO vo = new UserVO();
        BeanUtils.copyProperties(user, vo);
        return vo;
    }
}
