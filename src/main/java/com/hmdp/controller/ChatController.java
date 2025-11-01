package com.hmdp.controller;

import com.hmdp.aiservice.ConsultantService;
import com.hmdp.entity.Shop;
import com.hmdp.repository.RedisChatMemory;
import com.hmdp.service.impl.ShopServiceImpl;
import dev.langchain4j.model.openai.OpenAiChatModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import javax.annotation.Resource;
import java.util.List;

@RestController
@CrossOrigin(origins = "*")
public class ChatController {

//    @Autowired
//    private OpenAiChatModel model;
//    @GetMapping ("/chat")
//    public String chat(String message){
//        String result = model.chat(message);
//        return result;
//    }
//    @Autowired
//    private ConsultantService consultantService;
//    @GetMapping ("/chat")
//    public String chat(String message){
//        String result = consultantService.chat(message);
//        return result;
//    }
    @Autowired
    private ConsultantService consultantService;

    @Autowired
    private ConsultantService consultantStreamingService;

    @Resource
    private RedisChatMemory redisChatMemory;

    @Resource
    private ShopServiceImpl shopService;
    @RequestMapping (value = "/chat",produces = "text/html;charset=utf-8")
    public Flux<String> chat(String memoryId,String message){
//        Flux<String> result = consultantStreamingService.chat(memoryId,message);
//        return result;


        // 加载历史对话
        List<String> history = redisChatMemory.getHistory(memoryId);
        StringBuilder prompt = new StringBuilder();
        for (String msg : history) {
            prompt.append(msg).append("\n");
        }
        prompt.append("User: ").append(message).append("\nAI:");

        // 流式生成回复（RAG会自动检索相关店铺信息）
        StringBuilder aiResponse = new StringBuilder();
        return consultantStreamingService.chat(memoryId, prompt.toString())
                .doOnNext(aiResponse::append)
                .doOnComplete(() -> {
                    redisChatMemory.saveMessage(memoryId, message, aiResponse.toString());
                })
                .doOnError(e -> System.err.println("AI流输出出错：" + e.getMessage()));
    }
}
