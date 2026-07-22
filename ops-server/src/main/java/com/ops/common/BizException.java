package com.ops.common;

import lombok.Getter;

@Getter
public class BizException extends RuntimeException {
    private final int status;

    public BizException(String message) {
        this(400, message);
    }

    public BizException(int status, String message) {
        super(message);
        this.status = status;
    }
}
