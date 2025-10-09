package com.sonatel.autofibertask.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class APIResponse<T> {

    private String status;     // SUCCESS ou ERROR
    private Integer httpStatus;
    private String message;
    private T data;

    // ✅ Réponse de succès avec data seule
    public static <T> APIResponse<T> success(T data) {
        return APIResponse.<T>builder()
                .status("SUCCESS")
                .httpStatus(HttpStatus.OK.value())
                .data(data)
                .build();
    }

    // ✅ Réponse de succès avec message et data
    public static <T> APIResponse<T> success(String message, T data) {
        return APIResponse.<T>builder()
                .status("SUCCESS")
                .httpStatus(HttpStatus.OK.value())
                .message(message)
                .data(data)
                .build();
    }

    // ✅ Réponse d'erreur avec message
    public static <T> APIResponse<T> error(String message) {
        return APIResponse.<T>builder()
                .status("ERROR")
                .httpStatus(HttpStatus.BAD_REQUEST.value())
                .message(message)
                .build();
    }

    // ✅ Réponse d'erreur avec code HTTP custom
    public static <T> APIResponse<T> error(HttpStatus status, String message) {
        return APIResponse.<T>builder()
                .status("ERROR")
                .httpStatus(status.value())
                .message(message)
                .build();
    }
}
