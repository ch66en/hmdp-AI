package com.hmdp.config;

import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration//Redisson配置类
public class RedissonConfig {
    @Bean
    public RedissonClient redissonClient(){
        //Redisson配置
        Config config = new Config();
        config.useSingleServer().setAddress("redis://192.168.88.150:6379").setPassword("123321");
        //创建RedissionClient对象
        return Redisson.create(config);
    }
}
