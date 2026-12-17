package com.xujiajun.manager;

import com.xujiajun.model.dto.ProductRealTimeDTO;
import com.xujiajun.util.JsonUtils;
import io.valkey.springframework.data.valkey.core.ValkeyTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Component
public class ProductRealTimeManager {

    private static final String CACHE_PREFIX = "product:realtime:";

    private static final Duration CACHE_EXPIRE = Duration.ofMinutes(10L);

    private static final Duration SHORT_CACHE_EXPIRE = Duration.ofSeconds(1L);

    @Autowired
    private ValkeyTemplate<String, Object> valkeyTemplate;

    public List<ProductRealTimeDTO> mGetRealTime(List<Long> ids) {
        // 过滤参数
        if (ids == null || ids.isEmpty()) {
            return new ArrayList<>();
        }
        List<String> filteredKeys = ids.stream()
                .filter(id -> id > 0)
                .map(id -> CACHE_PREFIX + id)
                .collect(Collectors.toCollection(ArrayList::new));
        return valkeyTemplate.opsForValue().multiGet(filteredKeys)
                .stream()
                .filter(Objects::nonNull)
                .map(o -> JsonUtils.convertObject(o, ProductRealTimeDTO.class))
                .collect(Collectors.toCollection(ArrayList::new));
    }
}
