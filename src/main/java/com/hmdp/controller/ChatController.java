package com.hmdp.controller;

import com.hmdp.aiservice.ConsultantService;
import com.hmdp.repository.RedisChatMemory;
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
    @RequestMapping (value = "/chat",produces = "text/html;charset=utf-8")
    public Flux<String> chat(String memoryId,String message){
//        Flux<String> result = consultantStreamingService.chat(memoryId,message);
//        return result;
        // 1️⃣ 从 Redis 加载历史上下文
//        List<String> history = redisChatMemory.getHistory(memoryId);
//
//        // 2️⃣ 拼接完整上下文
//        StringBuilder prompt = new StringBuilder();
//        for (String msg : history) {
//            prompt.append(msg).append("\n");
//        }
//        prompt.append("User: ").append(message).append("\nAI:");

        // 3️⃣ 流式生成回复
        Flux<String> responseFlux = consultantStreamingService.chat(memoryId, message);

        // 4️⃣ 收集 AI 回复
        StringBuilder aiResponse = new StringBuilder();

        // 5️⃣ 返回 Flux，并在完成后将完整对话存入 Redis
        return responseFlux
                .doOnNext(aiResponse::append) // 每接收一段 AI 输出就拼接
                .doOnComplete(() -> {
                    // 保存完整对话：用户消息 + AI 回复
                    redisChatMemory.saveMessage(memoryId, message, aiResponse.toString());
                })
                .doOnError(e -> {
                    System.err.println("AI流输出出错：" + e.getMessage());
                });
    }
}
