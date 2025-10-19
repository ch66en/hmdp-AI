package com.hmdp.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.hmdp.dto.Result;
import com.hmdp.entity.VoucherOrder;
import com.hmdp.mapper.VoucherOrderMapper;
import com.hmdp.service.ISeckillVoucherService;
import com.hmdp.service.IVoucherOrderService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.utils.RedisIdWorker;
import com.hmdp.utils.UserHolder;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.redisson.mapreduce.MapReduceTimeoutException;
import org.springframework.aop.framework.AopContext;
import org.springframework.context.ApplicationContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.connection.stream.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.PostConstruct;
import javax.annotation.Resource;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Service
@Slf4j
public class VoucherOrderServiceImpl extends ServiceImpl<VoucherOrderMapper, VoucherOrder> implements IVoucherOrderService {

    // 新增：注入 Spring 容器上下文
    @Resource
    private ApplicationContext applicationContext;
    @Resource
    private ISeckillVoucherService seckillVoucherService;
    @Resource
    private RedisIdWorker redisIdWorker;
    @Resource
    private StringRedisTemplate stringRedisTemplate;
    @Resource
    private RedissonClient redissonClient;


    private static final DefaultRedisScript<Long> SECKILL_SCRIPT;
//    private IVoucherOrderService proxy;

    static {
        SECKILL_SCRIPT = new DefaultRedisScript<>();
        SECKILL_SCRIPT.setLocation(new ClassPathResource("seckill.lua"));//加载lua脚本,后面unlock时候用
        SECKILL_SCRIPT.setResultType(Long.class);
    }

//    //阻塞队列
//    private BlockingQueue<VoucherOrder> orderTasks = new ArrayBlockingQueue<>(1024 * 1024);
//    //线程池（单线程）


    @PostConstruct //类初始化后就会执行VoucherOrderHandler中的run方法
    private void init() {
        SECKILL_ORDER_EXECUTOR.submit(new VoucherOrderHandler());
    }
    private static final ExecutorService SECKILL_ORDER_EXECUTOR = Executors.newSingleThreadExecutor();
    private class VoucherOrderHandler implements Runnable {//保存订单的线程的回调函数
        String queueName = "stream.order";
        @Override
        public void run() {
            while (true) {
                try {
                    //创建Xgroup create stream.order g1 0 Mkstream
                    //1.获取队列中的订单信息 XREADGROUP GROUP g1 c1 COUNT 1 BLOCK 2000 STREAMS stream.order >
                    List<MapRecord<String, Object, Object>> list= stringRedisTemplate.opsForStream().read(
                            Consumer.from("g1", "c1"),
                            StreamReadOptions.empty().count(1).block(Duration.ofSeconds(2)),
                            StreamOffset.create(queueName, ReadOffset.lastConsumed())
                    );
                    //2.判断消息获取是否成功
                    if(list == null || list.isEmpty()){
                        //获取失败，继续循环
                        continue;
                    }
                    //获取消息中订单的消息
                    MapRecord<String, Object, Object> record = list.get(0);
                    /**
                     * record.getId(): 返回消息的ID（如"1662345678900-0"）
                     * record.getStream(): 返回Stream的名称（即queueName）
                     * record.getValue(): 返回一个Map<Object, Object>，包含消息的所有字段键值对
                     */
                    Map<Object,Object> values = record.getValue();
                    VoucherOrder voucherOrder = BeanUtil.fillBeanWithMap(values,new VoucherOrder(),true);
                    //获取成功，可以下单
                    handleVoucherOrder(voucherOrder);
                    //3.ACK确认 SACK stream.orders g1 id
                    stringRedisTemplate.opsForStream().acknowledge(queueName,"g1",record.getId());
                } catch (Exception e) {
                    log.info("订单处理异常",e);
                    //没有ACK
                    handlePendingList();
                }
            }
        }

        private void handlePendingList() {
            while (true) {
                try {
                    //1.获取pending-list队列中的订单信息 XREADGROUP GROUP g1 c1 COUNT 1 STREAMS stream.order 0
                    List<MapRecord<String, Object, Object>> list= stringRedisTemplate.opsForStream().read(
                            Consumer.from("g1", "c1"),
                            StreamReadOptions.empty().count(1),
                            StreamOffset.create(queueName, ReadOffset.from("0"))
                    );
                    //2.判断消息获取是否成功
                    if(list == null || list.isEmpty()){
                        //获取失败，说明pending-list没有异常消息，结束循环
                        break;
                    }
                    //获取消息中订单的消息
                    MapRecord<String, Object, Object> record = list.get(0);
                    /**
                     * record.getId(): 返回消息的ID（如"1662345678900-0"）
                     * record.getStream(): 返回Stream的名称（即queueName）
                     * record.getValue(): 返回一个Map<Object, Object>，包含消息的所有字段键值对
                     */
                    Map<Object,Object> values = record.getValue();
                    VoucherOrder voucherOrder = BeanUtil.fillBeanWithMap(values,new VoucherOrder(),true);
                    //获取成功，可以下单
                    handleVoucherOrder(voucherOrder);
                    //3.ACK确认 SACK stream.orders g1 id
                    stringRedisTemplate.opsForStream().acknowledge(queueName,"g1",record.getId());
                } catch (Exception e) {
                    log.info("订单pending-list处理异常",e);
                    try {
                        Thread.sleep(20);
                    } catch (InterruptedException interruptedException) {
                        interruptedException.printStackTrace();
                    }
                }
            }
        }
    }
//    private static final ExecutorService SECKILL_ORDER_EXECUTOR = Executors.newSingleThreadExecutor();
//    private class VoucherOrderHandler implements Runnable {//保存订单的线程的回调函数
//
//        @Override
//        public void run() {
//            while (true) {
//                try {
//                    //1.获取队列中的订单信息
//                    VoucherOrder voucherOrder = orderTasks.take();
//                    //2.创建订单
//                    handleVoucherOrder(voucherOrder);
//                } catch (Exception e) {
//                    e.printStackTrace();
//                }
//            }
//        }
//    }

    private void handleVoucherOrder(VoucherOrder voucherOrder) {
//        // 新增日志：打印voucherOrder的核心字段
//        log.info("待处理订单：id={}, userId={}, voucherId={}",
//                voucherOrder.getId(), voucherOrder.getUserId(), voucherOrder.getVoucherId());
        //1获取用户，由于这是新的线程，所以不能从线程中获取id，从voucherOrder拿
        Long userId = voucherOrder.getUserId();
        //创建锁对象
        RLock lock = redissonClient.getLock("lock:order:" + userId);
        //获取锁
        boolean isLock = lock.tryLock();//无参默认不重试直接返回 ,过期时间为30s
        if (!isLock) {//获取锁不成功
            log.error("不允许重复下单");
            return;
        }
        try {
            // 关键修改：从 Spring 容器获取 IVoucherOrderService 代理对象
            IVoucherOrderService proxy = applicationContext.getBean(IVoucherOrderService.class);
            proxy.createVoucherOrder(voucherOrder);
        } finally {
            lock.unlock();//记得手动释放锁
        }
    }

    @Override
    public Result seckillVoucher(Long voucherId) {
        //获取用户
        Long userId = UserHolder.getUser().getId();
        long orderId = redisIdWorker.nextId("order");//获取订单id
        //1.执行lua脚本
        Long result = stringRedisTemplate.execute(
                SECKILL_SCRIPT,
                Collections.emptyList(),//没有key传入一个空list
                voucherId.toString(), userId.toString(),String.valueOf(orderId)
        );
        //2.判断结果为0
        int r = result.intValue();
        if (r != 0) {
            //2.1不为0，代表没有购买资格
            return Result.fail(r == 1 ? "库存不足" : "不能重复下单");
        }

        //获取代理对象（事务）,创建优惠卷订单是一个事务createVoucherOrder
//        proxy = (IVoucherOrderService) AopContext.currentProxy();
        return Result.ok(orderId);
        /*//获取用户
        Long userId = UserHolder.getUser().getId();
        //1.执行lua脚本
        Long result = stringRedisTemplate.execute(
                SECKILL_SCRIPT,
                Collections.emptyList(),//没有key传入一个空list
                voucherId.toString(), userId.toString()//这是两个参数
        );
        //2.判断结果为0
        int r = result.intValue();
        if (r != 0) {
            //2.1不为0，代表没有购买资格
            return Result.fail(r == 1 ? "库存不足" : "不能重复下单");
        }
        //2.2为0 有购买资格，将下单信息保存到阻塞队列中
        long orderId = redisIdWorker.nextId("order");//获取订单id

        //3.创建订单
        VoucherOrder voucherOrder = new VoucherOrder();
        //3.1订单id
        voucherOrder.setId(orderId);
        //3.2用户id
        voucherOrder.setUserId(userId);
        //3.3代金券id
        voucherOrder.setVoucherId(voucherId);
        orderTasks.add(voucherOrder);
        //获取代理对象（事务）,创建优惠卷订单是一个事务createVoucherOrder
        proxy = (IVoucherOrderService) AopContext.currentProxy();
        return Result.ok(orderId);*/
    }
//    @Override
//    public Result seckillVoucher(Long voucherId) {
//        //1.查询优惠劵
//        SeckillVoucher voucher = seckillVoucherService.getById(voucherId);
//        //2.判断秒杀是否开始
//        if (voucher.getBeginTime().isAfter(LocalDateTime.now())) {
//            //还没开始
//            return Result.fail("秒杀尚未开始！");
//        }
//        //3.判断秒杀是否已经结束
//        if (voucher.getEndTime().isBefore(LocalDateTime.now())) {
//            //已经结束
//            return Result.fail("秒杀已经结束！");
//        }
//        //4.判断库存是否充足
//        if (voucher.getStock() < 1) {
//            //库存不足
//            return Result.fail("库存不足！");
//        }
//        Long userId = UserHolder.getUser().getId();
//        //创建锁对象
//        //SimpleRedisLock lock = new SimpleRedisLock("order:" + userId, stringRedisTemplate);
//        RLock lock = redissonClient.getLock("lock:order:" + userId);
//        //获取锁
//        boolean isLock = lock.tryLock();//无参默认不重试直接返回 ,过期时间为30s
//        if (!isLock) {//获取锁不成功
//            return Result.fail("一个用户只能下一单");
//        }
//        try {
//            //获取锁成功，获取代理对象（事务）
//            IVoucherOrderService proxy = (IVoucherOrderService) AopContext.currentProxy();
//            IVoucherOrderService proxy = (IVoucherOrderService) AopContext.currentProxy();
//            //7.返回订单id
//            return proxy.createVoucherOrder(voucherId);
//        } finally {
//            lock.unlock();//记得手动释放锁
//        }
//
//    }

    @Transactional
    public void createVoucherOrder(VoucherOrder voucherOrder) {
        //一人一单
        Long userId = voucherOrder.getUserId();
        //以id为锁
        //toString()每次会返回一个新的String，加intern()确保取池中去取，保证一个用户锁是一把

        //5.1查询订单
        int count = query().eq("user_id", userId).eq("voucher_id", voucherOrder.getVoucherId()).count();
        if(count > 0 ){
            log.info("用户已经购买过了");
            return;
        }
        //5.扣减库存
        boolean success = seckillVoucherService.update()
                .setSql("stock = stock - 1")
                .eq("voucher_id", voucherOrder.getVoucherId())
                .gt("stock", 0)//乐观锁，只要库存不是0(看看库存是不是之前查出来的)
                .update();
        if (!success) {
            log.info("库存不足！");
            return;
        }


        save(voucherOrder);
        return ;


    }
}
