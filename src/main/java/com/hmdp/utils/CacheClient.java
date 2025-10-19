package com.hmdp.utils;

import cn.hutool.core.util.BooleanUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.hmdp.entity.Shop;
import com.hmdp.service.impl.ShopServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RBloomFilter;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

import static com.hmdp.utils.RedisConstants.*;

@Slf4j
@Component
public class CacheClient {



    private StringRedisTemplate stringRedisTemplate;
    @Resource
    private ShopServiceImpl shopService;
    public CacheClient(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }



    public void set(String key, Object value, Long time, TimeUnit unit) {
        stringRedisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(value), time, unit);
    }

    public void setWithLogicalExpire(String key, Object value, Long time, TimeUnit unit) {
        //设置逻辑过期
        RedisData redisData = new RedisData();
        redisData.setData(value);
        redisData.setExpireTime(LocalDateTime.now().plusSeconds(unit.toSeconds(time)));//用unit将time转换为秒数
        //写入Redis
        stringRedisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(redisData));
    }

    public <R, ID> R queryWithPassThrough(String keyPrefix, ID id,
                                          Class<R> type, Function<ID, R> dbFallback
            , Long time, TimeUnit unit) {
        String key = keyPrefix + id;
        //1.查询redis
        String Json = stringRedisTemplate.opsForValue().get(key);
        //2.判断是否存在
        if (StrUtil.isNotBlank(Json)) {
            //3.存在直接返回
            return JSONUtil.toBean(Json, type);
        }
        //判断命中redis的是否是空值
        if (Json != null) {
            //返回错误信息
            return null;
        }
        //4.不存在查数据库
        R r = dbFallback.apply(id);
        //5.若数据库都不存在就返回错误
        if (r == null) {
            stringRedisTemplate.opsForValue().set(key, "", CACHE_NULL_TTL, TimeUnit.MINUTES);
            return null;
        }
        //将店铺存入redis
        this.set(key,r,time,unit);
        //7.返回
        return r;
    }


    //建立线程池，后面冲击缓存 开线程用
    private static final ExecutorService CACHE_REBUILD_EXECUTOR = Executors.newFixedThreadPool(10);

    //逻辑过期,因为数据会提前存到redis中，redis没有直接返回空，所以不用处理缓存穿透
    public <R , ID> R queryWithLogicalExpire(String keyPrefix, ID id,Class<R> type,Function<ID,R>dbFallback, Long time, TimeUnit unit){

        String key = keyPrefix + id;
        //1.查询redis
        String Json = stringRedisTemplate.opsForValue().get(key);
        //2.判断是否存在
        if(StrUtil.isBlank(Json)){
            R r = (R)shopService.getById((Long)id);
            //5.若数据库都不存在就返回错误
            if(r == null){
                stringRedisTemplate.opsForValue().set(key,"",CACHE_NULL_TTL , TimeUnit.MINUTES);
                return null;
            }
            //将店铺存入redis
            stringRedisTemplate.opsForValue().set(key,JSONUtil.toJsonStr(r),CACHE_SHOP_TTL , TimeUnit.MINUTES);
            //6.1获取互斥锁
            String lockKey = LOCK_SHOP_KEY + id;
            boolean isLock = tryLock(lockKey);
            //6.3成功，开启独立线程，实现缓存重建
            if(isLock){
                CACHE_REBUILD_EXECUTOR.submit(() -> {
                    try {
                        //开一个线程 重建缓存
                        R r1 = dbFallback.apply(id);
                        this.setWithLogicalExpire(key,r1,time,unit);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }finally {
                        //释放锁
                        unlock(lockKey);
                    }

                });
            }

        }
        //4.命中，需要把json序列化为对象
        com.hmdp.entity.RedisData redisData = JSONUtil.toBean(Json, com.hmdp.entity.RedisData.class);
        JSONObject data = (JSONObject) redisData.getData();
        R r = JSONUtil.toBean(data,type);
        LocalDateTime expireTime = redisData.getExpireTime();
        //5.判断是否过期
        if(expireTime.isAfter(LocalDateTime.now())){
            //5.1未过期，直接返回店铺信息
            return r;
        }
        //5.2已过期，需要缓存重建
        //6.缓存重建
        //6.1获取互斥锁
        String lockKey = LOCK_SHOP_KEY + id;
        boolean isLock = tryLock(lockKey);
        //6.2判断是否获取锁
        if(isLock){
            //二次检查，redis缓存是否过期
            //1.查询redis
            Json = stringRedisTemplate.opsForValue().get(key);
            //2.判断是否存在
            if(StrUtil.isBlank(Json)){
                //3.不存在直接返回null
                return null;
            }
            //4.命中，需要把json序列化为对象
            redisData = JSONUtil.toBean(Json, com.hmdp.entity.RedisData.class);
            data = (JSONObject) redisData.getData();
            r = JSONUtil.toBean(data,type);
            expireTime = redisData.getExpireTime();
            //5.判断是否过期
            if(expireTime.isAfter(LocalDateTime.now())){
                //5.1未过期，直接返回店铺信息
                return r;
            }
            //二次检查还是过期，重建缓存
            //6.3成功，开启独立线程，实现缓存重建
            CACHE_REBUILD_EXECUTOR.submit(() -> {
                try {
                    //开一个线程 重建缓存
                    R r1 = dbFallback.apply(id);
                    this.setWithLogicalExpire(key,r1,time,unit);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }finally {
                    //释放锁
                    unlock(lockKey);
                }

            });
        }
        //6.4取锁失败，返回过期的商铺信息
        return r;
    }

    private boolean tryLock(String key){
        Boolean flag = stringRedisTemplate.opsForValue().setIfAbsent(key,"1",10,TimeUnit.SECONDS);
        return BooleanUtil.isTrue(flag);//万一flag为null，所以不能直接返回flag
    }
    private void unlock(String key){
        stringRedisTemplate.delete(key);
    }

}
