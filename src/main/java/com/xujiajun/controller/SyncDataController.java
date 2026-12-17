package com.xujiajun.controller;

import com.xujiajun.model.dto.ProductDTO;
import com.xujiajun.model.dto.ProductQuery;
import com.xujiajun.model.util.EsBatchResult;
import com.xujiajun.model.util.ResponseData;
import com.xujiajun.service.EsService;
import com.xujiajun.service.ProductService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/es")
public class SyncDataController {

    @Autowired
    private EsService esService;

    @Autowired
    private ProductService productService;

    @PutMapping(value = "/upsert_with_external_version")
    public ResponseData upsertWithExternalVersion(@RequestParam("id") Long id,
                                                  @RequestParam("version") Long version,
                                                  @RequestParam("price") BigDecimal price) {
        esService.mockAndTestUpsertWithExternalVersion(id, version, price);
        return new ResponseData();
    }

    @PutMapping(value = "/product/update/{productId}")
    public ResponseData updatePrice(@PathVariable("productId") Long productId,
                                    @RequestParam("newPrice") BigDecimal newPrice) {
        esService.updatePrice(productId, newPrice);
        return new ResponseData();
    }

    /**
     * 同步mysql t_product所有数据到ES
     */
    @PostMapping(value = "/sync/all")
    public ResponseData syncAll() {
        EsBatchResult result = productService.syncAllToEs();
        return new ResponseData(result);
    }

    /**
     * 对账，检查ES中数据是否与MySQL一致
     */
    @PostMapping(value = "/sync/reconcile")
    public ResponseData reconcile(@RequestParam("hours") Long hours) {
        EsBatchResult result = productService.reconcile(hours);
        return new ResponseData(result);
    }

    @GetMapping(value = "/product/search")
    public ResponseData search(ProductQuery productQuery) {
        List<ProductDTO> productDTOList = productService.searchByQuery(productQuery);
        return new ResponseData(productDTOList);
    }

    @GetMapping(value = "/product/detail")
    public ResponseData detail(@RequestParam("id") Long id) {
        return new ResponseData(productService.detail(id));
    }

}
