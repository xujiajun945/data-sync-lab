package com.xujiajun.model.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Setter
@Getter
public class ProductQuery {

    private String keyword;

    private String brand;

    private BigDecimal minPrice;

    private BigDecimal maxPrice;

    private Integer size;
}
