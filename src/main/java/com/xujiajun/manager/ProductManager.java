package com.xujiajun.manager;

import com.xujiajun.dal.dao.ProductMapper;
import com.xujiajun.model.Product;
import com.xujiajun.model.constant.GlobalConstant;
import com.xujiajun.model.constant.CacheEnum;
import com.xujiajun.util.JsonUtils;
import io.valkey.springframework.data.valkey.core.SessionCallback;
import io.valkey.springframework.data.valkey.core.ValkeyOperations;
import io.valkey.springframework.data.valkey.core.ValkeyTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Component
public class ProductManager {

    @Autowired
    private ProductMapper productMapper;

    @Autowired
    private ValkeyTemplate<String, Object> valkeyTemplate;

    public Product getProductById(Long id) {
        if (id <= 0) {
            throw new IllegalArgumentException("id must be > 0");
        }
        Object object = valkeyTemplate.opsForValue().get(CacheEnum.PRODUCT_DETAIL.getKey() + id);
        if (object == null) {
            // 查mysql
            Product product = productMapper.getById(id);
            Duration ttl = product == null ?
                    CacheEnum.PRODUCT_DETAIL.getShortCacheExpire()
                    : CacheEnum.PRODUCT_DETAIL.getCacheExpire();
            Object cacheProduct = product == null ? GlobalConstant.CACHE_NULL : product;
            valkeyTemplate.opsForValue().set(CacheEnum.PRODUCT_DETAIL.getKey() + id, cacheProduct, ttl);
            return product;
        }
        if (GlobalConstant.CACHE_NULL.equals(object)) {
            return null;
        }
        return JsonUtils.convertObject(object, Product.class);
    }

    public List<Product> mGet(List<Long> ids) {
        // 过滤无效id
        List<String> effectiveKeys = ids.stream()
                .distinct()
                .filter(id -> id > 0)
                .map(id -> CacheEnum.PRODUCT_DETAIL.getKey() + id)
                .toList();
        // 批量查询valkey
        List<Object> objectsFromValkey = valkeyTemplate.opsForValue().multiGet(effectiveKeys);
        // 收集missId
        List<String> missKeys = new ArrayList<>();
        List<Product> productsFromValkey = new ArrayList<>(effectiveKeys.size());
        for (int i = 0; i < effectiveKeys.size(); i++) {
            Object object = objectsFromValkey.get(i);
            if (object == null) {
                missKeys.add(effectiveKeys.get(i));
            } else {
                // 获得valkey非null结果集
                productsFromValkey.add(JsonUtils.convertObject(object, Product.class));
            }
        }
        if (!missKeys.isEmpty()) {
            // 查询mysql
            List<Product> productsFromDb = productMapper.listByIds(missKeys.stream()
                    .map(key -> Long.valueOf(key.split(CacheEnum.PRODUCT_DETAIL.getKey())[1]))
                    .toList());
            if (!productsFromDb.isEmpty()) {
                // 合并结果
                productsFromValkey.addAll(productsFromDb);
                // 将mysql查询结果写入valkey
                valkeyTemplate.executePipelined(new SessionCallback<>() {

                    @Override
                    public <K, V> Object execute(ValkeyOperations<K, V> operations) throws DataAccessException {
                        ValkeyTemplate<String, Object> ops = (ValkeyTemplate<String, Object>) operations;
                        for (Product product : productsFromDb) {
                            ops.opsForValue().set(CacheEnum.PRODUCT_DETAIL.getKey() + product.getId(),
                                    product, CacheEnum.PRODUCT_DETAIL.getCacheExpire());
                        }
                        return null;
                    }
                });
            }
        }
        return productsFromValkey;
    }

}
