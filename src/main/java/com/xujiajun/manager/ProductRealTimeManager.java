package com.xujiajun.manager;

import com.xujiajun.model.constant.CacheEnum;
import com.xujiajun.model.dto.ProductRealTimeDTO;
import com.xujiajun.util.JsonUtils;
import io.valkey.springframework.data.valkey.core.ValkeyTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Component
public class ProductRealTimeManager {

    @Autowired
    private ValkeyTemplate<String, Object> valkeyTemplate;

    public List<ProductRealTimeDTO> mGetRealTime(List<Long> ids) {
        // 过滤参数
        if (ids == null || ids.isEmpty()) {
            return new ArrayList<>();
        }
        List<String> filteredKeys = ids.stream()
                .filter(id -> id != null && id > 0)
                .distinct()
                .map(id -> CacheEnum.PRODUCT_REALTIME.getKey() + id)
                .collect(Collectors.toCollection(ArrayList::new));
        if (filteredKeys.isEmpty()) {
            return new ArrayList<>();
        }
        List<Object> objects = valkeyTemplate.opsForValue().multiGet(filteredKeys);
        if (objects == null || objects.isEmpty()) {
            return new ArrayList<>();
        }
        return objects
                .stream()
                .filter(Objects::nonNull)
                .map(o -> JsonUtils.convertObject(o, ProductRealTimeDTO.class))
                .collect(Collectors.toCollection(ArrayList::new));
    }
}
