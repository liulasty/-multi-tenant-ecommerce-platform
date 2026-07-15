package com.tenant.ecommerce.gateway.filter;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Optional;

/**
 * 安全响应头全局过滤器
 *
 * 为所有 HTTP 响应添加安全相关的响应头，防止常见 Web 攻击。
 *
 * 支持的响应头:
 * - X-Content-Type-Options: 禁止 MIME 嗅探
 * - X-Frame-Options: 防止点击劫持（Clickjacking）
 * - X-XSS-Protection: 启用浏览器 XSS 过滤
 * - Strict-Transport-Security: 强制 HTTPS（生产环境）
 * - Cache-Control: 敏感数据不缓存
 * - Content-Security-Policy: 内容安全策略
 * - Referrer-Policy: 来源引用策略
 * - Permissions-Policy: 功能权限策略
 * - X-Permitted-Cross-Domain-Policies: Flash 跨域策略
 *
 * 接入方式:
 * 将此文件放入 api-gateway 模块 (api-gateway/src/main/java/.../filter/)，
 * 自动被 Spring 扫描为全局 Filter。
 */
@Component
public class SecurityHeadersGatewayFilter implements GlobalFilter, Ordered {

    /**
     * 生产环境 HSTS max-age（365 天，包含子域名）
     */
    private static final String HSTS_HEADER_VALUE = "max-age=31536000; includeSubDomains; preload";

    /**
     * 开发环境 HSTS（仅 max-age=0 表示禁用，避免本地开发被 HSTS 锁定）
     */
    private static final String HSTS_DEV_HEADER_VALUE = "max-age=0";

    private final boolean isProduction;

    /**
     * 构造器，可通过构造函数参数注入是否生产环境
     * 默认 false（开发环境），生产环境建议通过配置注入
     */
    public SecurityHeadersGatewayFilter() {
        this.isProduction = Optional.ofNullable(System.getenv("PRODUCTION"))
                .map("true"::equalsIgnoreCase)
                .orElse(false);
    }

    public SecurityHeadersGatewayFilter(boolean isProduction) {
        this.isProduction = isProduction;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpResponse response = exchange.getResponse();
        HttpHeaders headers = response.getHeaders();

        // 1. 禁止 MIME 嗅探
        //    防止浏览器自动检测响应 Content-Type，降低 XSS 风险
        headers.set("X-Content-Type-Options", "nosniff");

        // 2. 防止点击劫持
        //    DENY: 禁止在任何 iframe 中加载
        //    SAMEORIGIN: 仅允许同源 iframe 中加载
        headers.set("X-Frame-Options", "DENY");

        // 3. 启用浏览器 XSS 过滤
        //    mode=block: 检测到 XSS 时直接阻止页面渲染
        headers.set("X-XSS-Protection", "1; mode=block");

        // 4. HTTP Strict Transport Security
        //    告知浏览器只能通过 HTTPS 访问（生产环境启用）
        headers.set("Strict-Transport-Security",
                isProduction ? HSTS_HEADER_VALUE : HSTS_DEV_HEADER_VALUE);

        // 5. 内容安全策略
        //    限制资源加载来源，有效防御 XSS 和数据注入攻击
        headers.set("Content-Security-Policy",
                "default-src 'self'; " +
                "script-src 'self'; " +
                "style-src 'self' 'unsafe-inline'; " +
                "img-src 'self' data: https:; " +
                "font-src 'self'; " +
                "frame-ancestors 'none'; " +
                "form-action 'self'");

        // 6. 来源引用策略
        //    控制 HTTP Referer 头携带的信息量
        headers.set("Referrer-Policy", "strict-origin-when-cross-origin");

        // 7. 功能权限策略
        //    限制浏览器 API 权限：禁止摄像头、麦克风、地理位置等
        headers.set("Permissions-Policy",
                "camera=(), " +
                "microphone=(), " +
                "geolocation=(), " +
                "fullscreen=(self), " +
                "payment=()");

        // 8. Flash 跨域策略
        //    禁止 Flash 跨域加载当前页面资源
        headers.set("X-Permitted-Cross-Domain-Policies", "none");

        // 9. 敏感数据不缓存（涉及租户业务数据的响应）
        //    注意: 静态资源应允许缓存，如有需要可针对具体路由细分
        headers.set("Cache-Control", "no-store, no-cache, must-revalidate, proxy-revalidate");
        headers.set("Pragma", "no-cache");
        headers.set("Expires", "0");

        // 10. 移除 Server 头，避免泄露服务器版本信息
        headers.remove("Server");
        headers.remove("X-Powered-By");

        return chain.filter(exchange);
    }

    /**
     * 优先级: 在所有 Gateway Filter 中靠前执行
     * 值越小优先级越高，此处设为 -1 确保在业务 Filter 之前添加安全头
     */
    @Override
    public int getOrder() {
        return -1;
    }
}
