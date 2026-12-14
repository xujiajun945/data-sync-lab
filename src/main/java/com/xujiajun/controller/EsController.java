package com.xujiajun.controller;

import com.xujiajun.model.util.ResponseData;
import com.xujiajun.service.EsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/es")
public class EsController {

    @Autowired
    private EsService esService;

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

}
