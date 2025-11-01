package com.hmdp.config;

import com.hmdp.aiservice.ConsultantService;
import com.hmdp.repository.RedisChatMemoryStore;
import com.hmdp.service.impl.ShopServiceImpl;
import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.loader.ClassPathDocumentLoader;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.ChatMemoryProvider;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.EmbeddingStoreIngestor;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Configuration
public class CommonConfig {

//    @Resource
//    private RedisChatMemoryStore redisChatMemoryStore;
    // ✅ 普通非流式模型
//    @Bean
//    public OpenAiChatModel openAiChatModel() {
//        return OpenAiChatModel.builder()
//                .baseUrl("https://dashscope.aliyuncs.com/compatible-mode/v1")
//                .apiKey(System.getenv("API-KEY"))
//                .modelName("qwen-plus")
//                .logRequests(true)
//                .logResponses(true)
//                .build();
//    }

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
//    @Bean
//    public ConsultantService consultantService(OpenAiChatModel model, ChatMemory chatMemory) {
//        return AiServices.builder(ConsultantService.class)
//                .chatModel(model) // <-- 注意这里改对了
//                .chatMemory(chatMemory)
//                .build();
//    }
    // 流式 AI 服务
    @Bean
    public ConsultantService consultantStreamingService(OpenAiStreamingChatModel streamingModel, ChatMemoryProvider chatMemoryProvider,ContentRetriever contentRetriever) {
        return AiServices.builder(ConsultantService.class)
                .streamingChatModel(streamingModel)
                .chatMemoryProvider(chatMemoryProvider)
                .contentRetriever(contentRetriever)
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
    // 1. 配置嵌入模型（用于将文本转为向量）
    @Bean
    public OpenAiEmbeddingModel embeddingModel() {
        return OpenAiEmbeddingModel.builder()
                .baseUrl("https://dashscope.aliyuncs.com/compatible-mode/v1") // 阿里云通义千问兼容接口
                .apiKey(System.getenv("API-KEY")) // 与聊天模型共用API密钥
                .modelName("text-embedding-v1") // 阿里云对应的嵌入模型（需确认实际模型名）
                .build();
    }

    // 2. 配置向量存储（这里用内存存储，生产可替换为Pinecone/Milvus等）
    @Bean
    public EmbeddingStore embeddingStore(EmbeddingModel embeddingModel, ShopServiceImpl shopService) {
        // 从数据库加载店铺数据转换为文档
        List<Document> documents = shopService.list().stream()
                .map(shop -> Document.from(
                        "店铺名称：" + shop.getName() + "\n" +
                                "地址：" + shop.getAddress() + "\n" +
                                "id：" + shop.getId() + "\n" +
                                "人均：" + shop.getAvgPrice() + "\n" +
                                "评分：" + (shop.getScore() != null ? shop.getScore() : "")
                ))
                .collect(Collectors.toList());

        // 过滤空文档
        documents.removeIf(doc -> doc.text().trim().isEmpty());

        // 文档分块（避免超出模型token限制）
        List<Document> chunkedDocs = new ArrayList<>();
        for (Document doc : documents) {
            String text = doc.text();
            int chunkSize = 500; // 按500字符分块
            for (int i = 0; i < text.length(); i += chunkSize) {
                int end = Math.min(text.length(), i + chunkSize);
                chunkedDocs.add(Document.from(text.substring(i, end)));
            }
        }

        // 初始化向量存储并写入文档
        InMemoryEmbeddingStore store = new InMemoryEmbeddingStore();
        EmbeddingStoreIngestor.builder()
                .embeddingStore(store)
                .embeddingModel(embeddingModel)
                .build()
                .ingest(chunkedDocs);

        return store;
    }
    // 3. 配置内容检索器（从向量库检索相关文档）
    @Bean
    public ContentRetriever contentRetriever(EmbeddingStore embeddingStore, EmbeddingModel embeddingModel) {
        return EmbeddingStoreContentRetriever.builder()
                .embeddingStore(embeddingStore)
                .embeddingModel(embeddingModel)
                .minScore(0.6) // 最低匹配分数（0-1，越高越精准）
                .maxResults(5) // 最多返回5条相关文档
                .build();
    }
//    @Bean
//    public EmbeddingStore MyEmbeddingStore(){
//        List<Document> documents = ClassPathDocumentLoader.loadDocuments("content");
//
//        InMemoryEmbeddingStore store = new InMemoryEmbeddingStore();
//        EmbeddingStoreIngestor ingestor = EmbeddingStoreIngestor.builder()
//                .embeddingStore(store)
//                .build();
//        ingestor.ingest(documents);
//        return store;
//    }
//    @Bean
//    public ContentRetriever contentRetriever(){
//        return EmbeddingStoreContentRetriever.builder()
//                .minScore(0.5)
//                .maxResults(3)
//                .build();
//    }

//    @Bean
//    public OpenAiEmbeddingModel embeddingModel() {
//        return OpenAiEmbeddingModel.builder()
//                .apiKey(System.getenv("API-KEY"))
//                .modelName("text-embedding-3-small")
//                .build();
//    }
//
//    @Bean
//    public ContentRetriever contentRetriever(OpenAiEmbeddingModel embeddingModel) {
//        // 1️⃣ 加载文档
//        List<Document> documents = ClassPathDocumentLoader.loadDocuments("content");
//
//        // 2️⃣ 过滤掉空文档（防止 Qwen 报长度错误）
//        documents.removeIf(doc -> doc.text().trim().isEmpty());
//
//        // 3️⃣ 可选：对每个文档进行分块（防止超出 token 限制）
//        List<Document> chunkedDocs = new java.util.ArrayList<>();
//        for (Document doc : documents) {
//            String text = doc.text();
//            int chunkSize = 1000;
//            for (int i = 0; i < text.length(); i += chunkSize) {
//                int end = Math.min(text.length(), i + chunkSize);
//                chunkedDocs.add(Document.from(text.substring(i, end)));
//            }
//        }
//
//        // 4️⃣ 创建向量存储
//        InMemoryEmbeddingStore store = new InMemoryEmbeddingStore();
//
//        // 5️⃣ 构建 ingestor
//        EmbeddingStoreIngestor ingestor = EmbeddingStoreIngestor.builder()
//                .embeddingStore(store)
//                .embeddingModel(embeddingModel)
//                .build();
//
//        // 6️⃣ 执行嵌入（embedding）
//        ingestor.ingest(chunkedDocs);
//
//        // 7️⃣ 返回 ContentRetriever
//        return EmbeddingStoreContentRetriever.builder()
//                .embeddingStore(store)
//                .embeddingModel(embeddingModel)
//                .minScore(0.5)
//                .maxResults(3)
//                .build();
//    }


}
