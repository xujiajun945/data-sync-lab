package com.xujiajun.service.impl;

import com.xujiajun.dal.dao.ProductMapper;
import com.xujiajun.manager.EsManager;
import com.xujiajun.manager.ProductManager;
import com.xujiajun.manager.ProductRealTimeManager;
import com.xujiajun.model.Product;
import com.xujiajun.model.constant.EsMustacheEnum;
import com.xujiajun.model.doc.ProductDoc;
import com.xujiajun.model.dto.ProductDTO;
import com.xujiajun.model.dto.ProductQuery;
import com.xujiajun.model.dto.ProductRealTimeDTO;
import com.xujiajun.model.util.EsBatchResult;
import com.xujiajun.model.util.LockResult;
import com.xujiajun.service.ProductService;
import com.xujiajun.util.ValkeyDistributedLock;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ProductServiceImpl implements ProductService {

    private static final int MAX_SEARCH_SIZE = 100;
    private static final int SYNC_BATCH_SIZE = 200;

    @Autowired
    private ProductMapper productMapper;

    @Autowired
    private ProductManager productManager;

    @Autowired
    private ProductRealTimeManager realTimeManager;

    @Autowired
    private EsManager esManager;

    @Autowired
    private ValkeyDistributedLock valkeyDistributedLock;

    @Override
    public EsBatchResult syncAllToEs() {
        LockResult<EsBatchResult> lockResult = valkeyDistributedLock.lockWithDog("lock:es:sync:all", 30, () -> {
            long start = 0;
            boolean flag = true;
            EsBatchResult result = EsBatchResult.empty();
            while (flag) {
                List<Product> productBatch = productMapper.selectBatch(start, SYNC_BATCH_SIZE);
                if (productBatch.isEmpty()) {
                    break;
                }
                if (productBatch.size() < SYNC_BATCH_SIZE) {
                    flag = false;
                }
                List<ProductDoc> productDocs = new ArrayList<>(productBatch.size());
                for (Product product : productBatch) {
                    Long id = product.getId();
                    // 更新查询锚点
                    start = Math.max(start, id);
                    ProductDoc productDoc = esManager.transport(product);
                    productDocs.add(productDoc);
                }
                // 批量写入ES
                try {
                    EsBatchResult esBatchResult = esManager.batchUpdate(productDocs);
                    result.merge(esBatchResult);
                } catch (Exception e) {
                    log.error("Error occurred while syncing products to ES, start={}", start, e);
                    result.merge(new EsBatchResult(productDocs.size(), 0, productDocs.size(), 0));
                }
            }
            return result;
        });
        if (!lockResult.isLocked()) {
            throw new IllegalStateException("syncAllToEs is already running");
        }
        return lockResult.getResult();
    }

    @Override
    public EsBatchResult reconcile(Long hours) {
        if (hours == null || hours <= 0) {
            throw new IllegalArgumentException("hours must be > 0");
        }
        LockResult<EsBatchResult> lockResult = valkeyDistributedLock.lockWithDog("lock:es:sync:reconcile", 30, () -> {
            long start = 0;
            boolean flag = true;
            // 计算时间, 查询hours小时以内的数据
            LocalDateTime startTime = LocalDateTime.now().minusHours(hours);
            EsBatchResult result = EsBatchResult.empty();
            while (flag) {
                List<Product> products = productMapper.selectByUpdateTime(startTime, start, SYNC_BATCH_SIZE);
                if (products.isEmpty()) {
                    break;
                }
                if (products.size() < SYNC_BATCH_SIZE) {
                    flag = false;
                }
                // 先更新分页游标（SQL 按 id ASC 排序），避免后续异常导致游标不前进而死循环
                start = products.get(products.size() - 1).getId();

                List<Long> ids = products.stream().map(Product::getId).toList();
                Set<Long> needsToUpdateSet = new HashSet<>();
                try {
                    Map<Long, Long> esVersionMap = esManager.queryByIds(ids);
                    for (Product product : products) {
                        Long id = product.getId();
                        Long esVersion = esVersionMap.get(id);
                        if (esVersion == null || !esVersion.equals(product.getVersion())) {
                            // ES 中不存在或版本号不一致，需要更新
                            needsToUpdateSet.add(id);
                        }
                    }
                } catch (Exception e) {
                    log.error("Error occurred while querying ES for existing versions, start={}", start, e);
                    result.merge(new EsBatchResult(products.size(), 0, products.size(), 0));
                    continue;
                }
                if (needsToUpdateSet.isEmpty()) {
                    continue;
                }
                List<ProductDoc> needUpdateProductDocs = products
                        .stream()
                        .filter(product -> needsToUpdateSet.contains(product.getId()))
                        .map(esManager::transport)
                        .toList();
                try {
                    EsBatchResult esBatchResult = esManager.batchUpdate(needUpdateProductDocs);
                    result.merge(esBatchResult);
                } catch (Exception e) {
                    log.error("Error occurred while updating products in ES, start={}", start, e);
                    result.merge(new EsBatchResult(needUpdateProductDocs.size(), 0, needUpdateProductDocs.size(), 0));
                }
            }
            return result;
        });
        if (!lockResult.isLocked()) {
            throw new IllegalStateException("reconcile is already running");
        }
        return lockResult.getResult();
    }

    @Override
    public List<ProductDTO> searchByQuery(ProductQuery productQuery) {
        if (productQuery == null) {
            throw new IllegalArgumentException("productQuery must not be null");
        }
        if (productQuery.getMinPrice() != null && productQuery.getMaxPrice() != null
                && productQuery.getMinPrice().compareTo(productQuery.getMaxPrice()) > 0) {
            throw new IllegalArgumentException("minPrice must be <= maxPrice");
        }
        if (productQuery.getSize() != null && productQuery.getSize() > MAX_SEARCH_SIZE) {
            productQuery.setSize(MAX_SEARCH_SIZE);
        }
        List<ProductDoc> productDocs;
        try {
            // 查询es
            productDocs = esManager.queryByParam(productQuery, EsMustacheEnum.PRODUCT_QUERY_V2);
        } catch (IOException e) {
            log.error("Error occurred while querying ES for products", e);
            throw new RuntimeException("ES search failed", e);
        }
        if (productDocs == null || productDocs.isEmpty()) {
            return List.of();
        }
        List<Long> ids = productDocs.stream().map(ProductDoc::getId).toList();
        // 从valkey拿实时数据
        Map<Long, ProductRealTimeDTO> productRealTimeDTOMap = realTimeManager.mGetRealTime(ids)
                .stream()
                .collect(Collectors.toMap(ProductRealTimeDTO::getId, dto -> dto, (a, b) -> a));
        // 按 ES 返回顺序拼数据，保持相关性/排序结果
        List<ProductDTO> productDTOList = new ArrayList<>(productDocs.size());
        for (ProductDoc productDoc : productDocs) {
            ProductRealTimeDTO productRealTimeDTO = productRealTimeDTOMap.get(productDoc.getId());
            ProductDTO dto = convertToProductDTO(productDoc);
            if (productRealTimeDTO != null) {
                dto.setStock(productRealTimeDTO.getStock());
                dto.setFlashPrice(productRealTimeDTO.getFlashPrice());
            }
            productDTOList.add(dto);
        }
        return productDTOList;
    }

    @Override
    public ProductDTO detail(Long id) {
        Product product = productManager.getProductById(id);
        if (product == null) {
            return null;
        }
        ProductDTO dto = convertToProductDTO(product);
        try {
            List<ProductRealTimeDTO> realTimeList = realTimeManager.mGetRealTime(List.of(id));
            if (!realTimeList.isEmpty()) {
                ProductRealTimeDTO realTime = realTimeList.get(0);
                dto.setStock(realTime.getStock());
                dto.setFlashPrice(realTime.getFlashPrice());
            }
        } catch (Exception e) {
            log.warn("Failed to load realtime data for productId={}", id, e);
        }
        return dto;
    }

    private ProductDTO convertToProductDTO(ProductDoc productDoc) {
        ProductDTO productDTO = new ProductDTO();
        productDTO.setId(productDoc.getId());
        productDTO.setTitle(productDoc.getTitle());
        productDTO.setBrand(productDoc.getBrand());
        productDTO.setCategory(productDoc.getCategory());
        productDTO.setPrice(productDoc.getPrice());
        productDTO.setSales(productDoc.getSales());
        productDTO.setStatus(productDoc.getStatus());
        productDTO.setCreateTime(productDoc.getCreateTime());
        productDTO.setUpdateTime(productDoc.getUpdateTime());
        return productDTO;
    }

    private ProductDTO convertToProductDTO(Product product) {
        ProductDTO productDTO = new ProductDTO();
        productDTO.setId(product.getId());
        productDTO.setTitle(product.getTitle());
        productDTO.setBrand(product.getBrand());
        productDTO.setCategory(product.getCategory());
        productDTO.setPrice(product.getPrice());
        productDTO.setSales(product.getSales());
        productDTO.setStatus(product.getStatus());
        productDTO.setCreateTime(product.getCreateTime());
        productDTO.setUpdateTime(product.getUpdateTime());
        return productDTO;
    }
}
