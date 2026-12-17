package com.xujiajun.service;

import com.xujiajun.model.dto.ProductDTO;
import com.xujiajun.model.dto.ProductQuery;
import com.xujiajun.model.util.EsBatchResult;

import java.util.List;

public interface ProductService {

    EsBatchResult syncAllToEs();

    EsBatchResult reconcile(Long hours);

    List<ProductDTO> searchByQuery(ProductQuery productQuery);

    ProductDTO detail(Long id);
}
