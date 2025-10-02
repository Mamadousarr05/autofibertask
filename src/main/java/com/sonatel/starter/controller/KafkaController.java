package com.sonatel.starter.controller;

import com.sonatel.starter.model.dto.APIResponse;
import com.sonatel.starter.service.KafkaProducerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class KafkaController {

    @Autowired
    private KafkaProducerService kafkaProducerService;

    @GetMapping("/send")
    public ResponseEntity<APIResponse<String>> sendMessage(@RequestParam("message") String message) {
        kafkaProducerService.sendMessage(message);
        APIResponse<String> response = new APIResponse<>("success", 200, "message envoyé !", message);
        return new ResponseEntity<>(response, HttpStatus.OK);
    }
}