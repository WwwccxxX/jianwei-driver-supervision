package com.jianwei.supervision.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApiResponse<T> {
    private Integer code;
    private String message;
    private T data;

    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<T>(200, "success", data);
    }

    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<T>(200, message, data);
    }

    public static ApiResponse<Object> success() {
        return new ApiResponse<Object>(200, "success", null);
    }

    public static ApiResponse<Object> fail(String message) {
        return new ApiResponse<Object>(500, message, null);
    }

    public static ApiResponse<Object> fail(Integer code, String message) {
        return new ApiResponse<Object>(code, message, null);
    }
}
