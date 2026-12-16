package com.xujiajun.model.util;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class LockResult<T> {

    private boolean locked;

    private T result;

    public LockResult(boolean locked, T result) {
        this.locked = locked;
        this.result = result;
    }

    public static <T> LockResult<T> tryLockFail() {
        return new LockResult<>(false, null);
    }
}
