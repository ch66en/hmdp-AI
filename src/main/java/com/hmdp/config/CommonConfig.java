package com.hmdp.config;

import com.hmdp.aiservice.ConsultantService;
import com.hmdp.repository.RedisChatMemoryStore;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.ChatMemoryProvider;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import dev.langchain4j.service.AiServices;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.annotation.Resource;

@Configuration
public class CommonConfig {

    @Resource
    private ChatMemory chatMemory;
//    @Resource
//    private RedisChatMemoryStore redisChatMemoryStore;
    // ✅ 普通非流式模型
    @Bean
    public OpenAiChatModel openAiChatModel() {
        return OpenAiChatModel.builder()
                .baseUrl("https://dashscope.aliyuncs.com/compatible-mode/v1")
                .apiKey(System.getenv("API-KEY"))
                .modelName("qwen-plus")
                .logRequests(true)
                .logResponses(true)
                .build();
    }

    // ✅ 流式模型
    @Bean
    public OpenAiStreamingChatModel openAiStreamingChatModel() {
        return OpenAiStreamingChatModel.builder()
                .baseUrl("https://dashscope.aliyuncs.com/compatible-mode/v1")
                .apiKey(System.getenv("API-KEY"))
                .modelName("qwen-plus")
                .logRequests(true)
                .logResponses(true)
                .build();
    }

    // ✅ 注册 LangChain4j 的 AI 服务接口
    @Bean
    public ConsultantService consultantService(OpenAiChatModel model, ChatMemory chatMemory) {
        return AiServices.builder(ConsultantService.class)
                .chatModel(model) // <-- 注意这里改对了
                .chatMemory(chatMemory)
                .build();
    }
    // 流式 AI 服务
    @Bean
    public ConsultantService consultantStreamingService(OpenAiStreamingChatModel streamingModel, ChatMemoryProvider chatMemoryProvider) {
        return AiServices.builder(ConsultantService.class)
                .streamingChatModel(streamingModel)
                .chatMemoryProvider(chatMemoryProvider)
                .build();
    }
    @Bean
    public ChatMemory chatMemory(){
        MessageWindowChatMemory memory = MessageWindowChatMemory.builder()
                .maxMessages(20)
                .build();
        return memory;
    }

    //构建ChatMemoryProvider对象
    @Bean
    public ChatMemoryProvider chatMemoryProvider(){
        ChatMemoryProvider chatMemoryProvider = new ChatMemoryProvider() {
            @Override
            public ChatMemory get(Object memoryId) {
                return MessageWindowChatMemory.builder()
                        .id(memoryId)
                        .maxMessages(20)
                        .build();
            }
        };
        return chatMemoryProvider;
    }
}
