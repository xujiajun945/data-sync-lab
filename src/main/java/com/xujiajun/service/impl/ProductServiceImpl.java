package com.xujiajun.service.impl;

import com.xujiajun.dal.dao.ProductMapper;
import com.xujiajun.manager.EsManager;
import com.xujiajun.manager.ProductManager;
import com.xujiajun.manager.ProductRealTimeManager;
import com.xujiajun.model.Product;
import com.xujiajun.model.doc.ProductDoc;
import com.xujiajun.model.dto.ProductDTO;
import com.xujiajun.model.dto.ProductQuery;
import com.xujiajun.model.dto.ProductRealTimeDTO;
import com.xujiajun.model.util.EsBatchResult;
import com.xujiajun.service.ProductService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ProductServiceImpl implements ProductService {

    @Autowired
    private ProductMapper productMapper;

    @Autowired
    private ProductManager productManager;

    @Autowired
    private ProductRealTimeManager realTimeManager;

    @Autowired
    private EsManager esManager;

    @Override
    public EsBatchResult syncAllToEs() {
        // 每10条一次查询
        int batchSize = 10;
        long start = 0;
        boolean flag = true;
        EsBatchResult result = EsBatchResult.empty();
        while (flag) {
            List<Product> productBatch = productMapper.selectBatch(start, batchSize);
            if (productBatch.isEmpty()) {
                break;
            }
            if (productBatch.size() < batchSize) {
                flag = false;
            }
            List<ProductDoc> productDocs = new ArrayList<>();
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
                log.error("Error occurred while syncing products to ES", e);
            }
        }
        return result;
    }

    @Override
    public EsBatchResult reconcile(Long hours) {
        // 每10条一次查询
        int batchSize = 10;
        int start = 0;
        boolean flag = true;
        // 计算时间, 查询hours小时以内的数据
        LocalDateTime startTime = LocalDateTime.now().minusHours(hours);
        EsBatchResult result = EsBatchResult.empty();
        while (flag) {
            List<Product> products = productMapper.selectByUpdateTime(startTime, start, batchSize);
            if (products.isEmpty()) {
                break;
            }
            if (products.size() < batchSize) {
                flag = false;
            }
            List<Long> ids = products.stream().map(Product::getId).toList();
            List<Long> needsToUpdateList = new ArrayList<>();
            try {
                Map<Long, Long> esVersionMap = esManager.queryByIds(ids);
                for (Product product : products) {
                    Long id = product.getId();
                    Long esVersion = esVersionMap.get(id);
                    if (esVersion == null || !esVersion.equals(product.getVersion())) {
                        // ES 中不存在或版本号不一致，需要更新
                        needsToUpdateList.add(id);
                    }
                }
            } catch (Exception e) {
                log.error("Error occurred while querying ES for existing versions", e);
            }
            if (needsToUpdateList.isEmpty()) {
                continue;
            }
            List<ProductDoc> needUpdateProductDocs = products
                    .stream()
                    .filter(product -> needsToUpdateList.contains(product.getId()))
                    .map(esManager::transport)
                    .toList();
            try {
                EsBatchResult esBatchResult = esManager.batchUpdate(needUpdateProductDocs);
                result.merge(esBatchResult);
            } catch (IOException e) {
                log.error("Error occurred while updating products in ES", e);
            }
        }
        return result;
    }

    @Override
    public List<ProductDTO> searchByQuery(ProductQuery productQuery) {
        List<ProductDoc> productDocs = null;
        try {
            // 查询es
            productDocs = esManager.queryByParam(productQuery);
        } catch (IOException e) {
            log.error("Error occurred while querying ES for products", e);
        }
        if (productDocs == null || productDocs.isEmpty()) {
            return List.of();
        }
        List<Long> ids = new ArrayList<>();
        Map<Long, ProductDoc> idDocMap = new HashMap<>();
        for (ProductDoc productDoc : productDocs) {
            Long id = productDoc.getId();
            ids.add(id);
            idDocMap.put(id, productDoc);
        }
        // 从valkey拿实时数据
        Map<Long, ProductRealTimeDTO> productRealTimeDTOMap = realTimeManager.mGetRealTime(ids)
                .stream()
                .collect(Collectors.toMap(ProductRealTimeDTO::getId, dto -> dto));
        // 拼数据
        List<ProductDTO> productDTOList = new ArrayList<>(productDocs.size());
        for (Map.Entry<Long, ProductDoc> entry : idDocMap.entrySet()) {
            Long id = entry.getKey();
            ProductDoc productDoc = entry.getValue();
            ProductRealTimeDTO productRealTimeDTO = productRealTimeDTOMap.get(id);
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
        return convertToProductDTO(product);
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
        return productDTO;
    }
}
