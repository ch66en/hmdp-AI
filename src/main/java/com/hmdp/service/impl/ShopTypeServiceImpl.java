package com.hmdp.service.impl;

import com.hmdp.entity.ShopType;
import com.hmdp.mapper.ShopTypeMapper;
import com.hmdp.service.IShopTypeService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Service
public class ShopTypeServiceImpl extends ServiceImpl<ShopTypeMapper, ShopType> implements IShopTypeService {

    @Resource
    private RedisTemplate<String, Object> redisTemplate;
    @Override
    public List<ShopType> queryTypeList() {
        //1.获取redis
        List<Object> objects  = redisTemplate.opsForList().range("cache:shoptype:", 0, -1);

        //2.redis存在，直接返回
        if(objects != null && objects.size() != 0){
            List<ShopType> shopTypes = new ArrayList<>();
            for (Object obj : objects) {
                if (obj instanceof ShopType) {
                    shopTypes.add((ShopType) obj);
                }
            }
            return shopTypes;
        }
        //3.查询数据库
        List<ShopType> typeList =query().orderByAsc("sort").list();
        //4.加入redis
        redisTemplate.opsForList().rightPushAll("cache:shoptype:", typeList.toArray());
        //5.返回
        return typeList;
    }
}
