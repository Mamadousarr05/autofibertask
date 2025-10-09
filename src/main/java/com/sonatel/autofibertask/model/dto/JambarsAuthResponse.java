package com.sonatel.autofibertask.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class JambarsAuthResponse {
    private AuthData data;

    @Data
    public static class AuthData {
        @JsonProperty("access_token")
        private String accessToken;
    }
}
