package com.ops.adapter;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AdapterResult {
    private boolean success;
    private String externalId;
    private String message;
    private String responseJson;
    private boolean retryable;

    public static AdapterResult ok(String externalId, String responseJson) {
        return AdapterResult.builder().success(true).externalId(externalId).responseJson(responseJson).message("ok").build();
    }

    public static AdapterResult fail(String message, boolean retryable) {
        return AdapterResult.builder().success(false).message(message).retryable(retryable).build();
    }
}
