package com.xujiajun.service;

import java.math.BigDecimal;

public interface EsService {

    void mockAndTestUpsertWithExternalVersion(Long id, Long version, BigDecimal price);

    void updatePrice(Long productId, BigDecimal newPrice);
}
