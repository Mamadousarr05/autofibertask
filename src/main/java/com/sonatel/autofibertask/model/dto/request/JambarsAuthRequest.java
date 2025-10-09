package com.sonatel.autofibertask.model.dto.request;

import lombok.Data;

@Data
public class JambarsAuthRequest {
    private String username;
    private String password;
    private String application;
}
