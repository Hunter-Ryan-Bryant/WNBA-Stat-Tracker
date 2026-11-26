package com.hunterbryant.wnbastats.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TestController {

    @GetMapping("/test")
    public String verifySetup() {
        return "Spring Boot Environment Phase 1: Operational!";
    }
}
