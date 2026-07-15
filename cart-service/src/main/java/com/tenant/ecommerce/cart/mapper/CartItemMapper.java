package com.tenant.ecommerce.cart.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.tenant.ecommerce.cart.entity.CartItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CartItemMapper extends BaseMapper<CartItem> {

    IPage<CartItem> findByUserId(IPage<CartItem> page, @Param("userId") Long userId);

    List<CartItem> findByUserIdAndSelected(@Param("userId") Long userId, @Param("selected") Boolean selected);
}
