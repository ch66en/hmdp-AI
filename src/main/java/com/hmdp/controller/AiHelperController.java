package com.hmdp.controller;

import com.hmdp.aiservice.ConsultantService;
import com.hmdp.dto.AIHelperRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@CrossOrigin(origins = "*")
public class AiHelperController {

    @Resource
    private ConsultantService consultantStreamingService;
    @RequestMapping(value = "/aihelper",produces = "text/html;charset=utf-8")
    public Flux<String> aiHelper(String memoryId,String message, String[] imageList){
        Flux<String> result = consultantStreamingService.aiHelp(memoryId,message);
        return result;
    }
//    @PostMapping(value = "/aihelper",produces = "text/html;charset=utf-8")
//    public Flux<String> aiHelper(@RequestBody AIHelperRequest request){
//        String message = request.getShopName();
//        Map<String, Integer> scores = request.getScores();
//        message += scores.toString();
//        String memoryId = request.getMemoryId();
//        List<String> imageList = request.getImageList();
//        for (String s : imageList) {
//            System.out.println(s);
//        }
//        Flux<String> result = consultantStreamingService.aiHelp(memoryId,message);
//        return result;
//    }
}
