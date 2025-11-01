package com.hmdp.config;

import com.hmdp.utils.LoginInterceptior;
import com.hmdp.utils.RefreshTokenInterceptior;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Locale;
@Configuration
public class MvcConfig implements WebMvcConfigurer {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new LoginInterceptior())//添加拦截器2(登录用)
                .excludePathPatterns(
                        "/shop/**",   //**表示放行所有
                        "/voucher/**",
                        "/shop-type/**",
                        "/upload/**",
                        "/blog/hot",
                        "/user/code",
                        "/user/login",
                        "/chat",
                        "/aihelper"
                ).order(1);
        registry.addInterceptor(new RefreshTokenInterceptior(stringRedisTemplate))//添加拦截器1(刷新token用)
                .addPathPatterns("/**").order(0);//order保证顺序
    }
}
