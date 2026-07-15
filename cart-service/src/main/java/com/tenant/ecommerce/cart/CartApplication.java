package com.tenant.ecommerce.cart;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.annotation.EnableTransactionManagement;

@SpringBootApplication(scanBasePackages = {
    "com.tenant.ecommerce.cart",
    "com.tenant.ecommerce.common"
})
@MapperScan("com.tenant.ecommerce.cart.mapper")
@EnableTransactionManagement
@EnableScheduling
public class CartApplication {

    public static void main(String[] args) {
        SpringApplication.run(CartApplication.class, args);
    }
}
