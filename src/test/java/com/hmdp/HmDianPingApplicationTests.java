package com.hmdp;

import com.alibaba.fastjson.JSONObject;
import com.hmdp.dto.Result;
import com.hmdp.entity.Shop;
import com.hmdp.entity.User;
import com.hmdp.mapper.ShopMapper;
import com.hmdp.service.impl.ShopServiceImpl;
import com.hmdp.service.impl.UserServiceImpl;
import com.hmdp.utils.CacheClient;
import com.hmdp.utils.RedisIdWorker;
import dev.langchain4j.model.openai.OpenAiChatModel;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.redisson.api.RBloomFilter;
import org.redisson.api.RedissonClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.geo.Point;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.redis.core.StringRedisTemplate;

import javax.annotation.Resource;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static com.hmdp.utils.HttpClientUtil.doPost;
import static com.hmdp.utils.HttpClientUtil.doPost4Json;
import static com.hmdp.utils.RedisConstants.CACHE_SHOP_KEY;
import static com.hmdp.utils.RedisConstants.LOGIN_CODE_KEY;

@Slf4j
@SpringBootTest
class HmDianPingApplicationTests {

    @Resource
    private CacheClient cacheClient;
    @Resource
    private ShopServiceImpl shopService;
    @Resource
    private RedisIdWorker redisIdWorker;
    @Resource
    private StringRedisTemplate stringRedisTemplate;
    @Resource
    private UserServiceImpl userService;
    @Resource
    private ShopMapper shopMapper;
    @Resource
    private RedissonClient redissonClient;
//    @Test
//    void testSaveShop() throws InterruptedException {
//        Shop shop = shopService.getById(1L);
//        cacheClient.setWithLogicalExpire(CACHE_SHOP_KEY + 1L, shop, 10L, TimeUnit.SECONDS);
//    }
//
//    @Test
//    void testID() {
//        for (int i = 0; i < 10; i++) {
//            System.out.println(redisIdWorker.nextId("ID:test"));
//        }
//
//    }
//
//    @Test
//        //将数据库中的商家信息(id,经纬度)导入到redis
//    void loadShopData() {
//        //1.查询店铺信息
//        List<Shop> list = shopService.list();
//        //2.把店铺按照typeId分组，typeId一致的放到一个集合  第一个Long是TypeId
//        Map<Long, List<Shop>> map = list.stream().collect(Collectors.groupingBy(Shop::getTypeId));
//        //3.分批完成写入redis
//        for (Map.Entry<Long, List<Shop>> entry : map.entrySet()) {
//            //3.1获取类型id
//            Long typeId = entry.getKey();
//            String key = "shop:geo:" + typeId;
//            //3.2获取同类型店铺的list
//            List<Shop> value = entry.getValue();
//            List<RedisGeoCommands.GeoLocation<String>> locations = new ArrayList<>();
//            //3.3写入redis GEOADD key 经度 纬度 member
//            for (Shop shop : value) {
//                //stringRedisTemplate.opsForGeo().add(key,new Point(shop.getX(),shop.getY()),shop.getId().toString());
//                locations.add(new RedisGeoCommands.GeoLocation<>(
//                        shop.getId().toString(),
//                        new Point(shop.getX(), shop.getY())
//                ));//将经度 纬度 member放到一个集合中，后面一次性放redis里
//            }
//            stringRedisTemplate.opsForGeo().add(key, locations);//将点一次性放redis中
//
//        }
//    }
//
//    @Test
//    void testHyperLogLog() {
//        String[] values = new String[1000];
//        int j = 0;
//        for (int i = 0; i < 1000000; i++) {
//            j = i % 1000;
//            values[j] = "user_" + i;
//            if (j == 999) {
//                //发送到Redis
//                stringRedisTemplate.opsForHyperLogLog().add("hl2", values);
//            }
//        }
//        Long count = stringRedisTemplate.opsForHyperLogLog().size("hl2");
//        System.out.println("count : " + count);
//    }
//
//    @Test
//    void testHttp() throws Exception {
//        List<User> users = userService.query().list();
//        // 创建文件写入器
//        BufferedWriter writer = new BufferedWriter(new FileWriter("F:\\java_postgrad\\resource\\apache-jmeter-5.6.3\\tokens.txt", true));
//        try {
//            for (User user : users) {
//                String phone = user.getPhone();
//                Map<String, String> map1 = new HashMap<>();
//                map1.put("phone", phone);
//                System.out.println(doPost("http://127.0.0.1:8080/api/user/code", map1));
//                String code = stringRedisTemplate.opsForValue().get(LOGIN_CODE_KEY + phone);
//                Map<String, String> map2 = new HashMap<>();
//                map2.put("code", code);
//                map2.put("phone", user.getPhone());
//                String result = doPost4Json("http://127.0.0.1:8080/api/user/login", map2);
//                JSONObject jsonObject = JSONObject.parseObject(result);
//                String token = jsonObject.getString("data");
//                // 写入token到文件
//                writer.write(token);
//                writer.newLine(); // 换行
//            }
//        } finally {
//            // 关闭写入器
//            writer.close();
//        }
//    }
    //布隆过滤器预热
//    @Test
//    void bloomFilter() {
//        List<Long> shopIds = shopMapper.ListAllShopIds();
//        RBloomFilter<Long> bloomFilter = redissonClient.getBloomFilter("shop:bloom");
//        for (Long shopId : shopIds) {
//            bloomFilter.add(shopId);
//        }
//    }
//    @Test
//    void bloomFilter2() {
//        RBloomFilter<Long> bloomFilter = redissonClient.getBloomFilter("shop:bloom");
//        if (bloomFilter != null && !bloomFilter.contains(2L)){
//            log.debug("布隆过滤器拦截不存在的数据: {}", 2L);
//        }
//        else{
//            log.debug("布隆过滤器拦截");
//        }
//    }
    @Test
    void langChain4j00(){
        //构建OpenAiChatModel对象
        OpenAiChatModel model = OpenAiChatModel.builder()
                .baseUrl("https://dashscope.aliyuncs.com/compatible-mode/v1")
                .apiKey(System.getenv("API-KEY"))
                .modelName("qwen-plus")
                .logRequests(true)
                .logResponses(true)
                .build();
        String result = model.chat("你好，你是谁？");
        System.out.println(result);
    }

}
