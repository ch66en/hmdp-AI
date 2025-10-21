package com.hmdp.aiservice;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.spring.AiService;
import dev.langchain4j.service.spring.AiServiceWiringMode;
import reactor.core.publisher.Flux;

//@AiService(
//        wiringMode = AiServiceWiringMode.EXPLICIT,
//        chatModel = "OpenAiChatModel",
//        streamingChatModel = "OpenAiStreamingChatModel",
//        chatMemory = "ChatMemory"//配置会话记忆对象
//)
public interface ConsultantService {

//    @UserMessage("你是我的吃喝玩乐消费推荐助手，凡是其他问题与吃喝玩乐消费不相干的都拒绝回答,{{it}}")
    @SystemMessage("你是我的吃喝玩乐消费推荐助手，凡是其他问题与吃喝玩乐消费不相干的都拒绝回答")
    public Flux<String> chat(@MemoryId String memoryId ,@UserMessage String message);
}
