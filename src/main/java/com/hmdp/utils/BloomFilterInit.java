package com.hmdp.utils;

import com.hmdp.mapper.ShopMapper;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RBloomFilter;
import org.redisson.api.RedissonClient;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.List;

@Component
@Slf4j
public class BloomFilterInit implements CommandLineRunner {

    @Resource
    private RedissonClient redissonClient;
    @Resource
    private ShopMapper shopMapper;
    @Override
    public void run(String... args) throws Exception {
        //获取布隆过滤器
        RBloomFilter<Long> bloomFilter = redissonClient.getBloomFilter("shop:bloom");

        //初始化
        bloomFilter.tryInit(shopMapper.selectCount(null),0.01);

        //将所有合法的shopId加入布隆过滤器
        List<Long> shopIds = shopMapper.getAllShopIds();
        for (Long shopId : shopIds) {
            bloomFilter.add(shopId);
        }
        log.info("布隆过滤器初始化完成,已经加载shopId的数量为{}", shopIds.size());
    }
}
