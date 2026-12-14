package com.xujiajun.config.handler;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class ESConfig {

    private String sslContextCaFingerprint;

    private String host;

    private String username;

    private String password;
}
