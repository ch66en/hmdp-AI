package com.hmdp.aiservice;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.spring.AiService;
import dev.langchain4j.service.spring.AiServiceWiringMode;
import reactor.core.publisher.Flux;

import java.util.List;

//@AiService(
//        wiringMode = AiServiceWiringMode.EXPLICIT,
//        chatModel = "OpenAiChatModel",
//        streamingChatModel = "OpenAiStreamingChatModel",
//        chatMemory = "ChatMemory"//配置会话记忆对象
//)
public interface ConsultantService {

//    @UserMessage("你是我的吃喝玩乐消费推荐助手，凡是其他问题与吃喝玩乐消费不相干的都拒绝回答,{{it}}")
//    @SystemMessage("你是我的吃喝玩乐消费推荐助手，我会告诉你所有的店铺(Shop)与店铺地址(Address),你只能根据我给你的信息回答我，凡是其他问题与吃喝玩乐消费的都拒绝回答")
    @SystemMessage("你是我的吃喝玩乐消费推荐助手，会使用提供的店铺信息回答问题。" + "回答必须基于检索到的店铺数据，不编造信息,语气热情，与消费无关的问题直接拒绝。")
    public Flux<String> chat(@MemoryId String memoryId ,@UserMessage String message);

    @SystemMessage("给我通过我给你的打分表（5分制）与返回的店铺信息，基于检索到的店铺数据，写评论,只输出评论，50字左右")
    public Flux<String> aiHelp(@MemoryId String memoryId ,@UserMessage String message);


}
