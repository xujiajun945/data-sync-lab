package com.xujiajun.model.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Setter
@Getter
public class ProductRealTimeDTO {

    private Long id;

    private Integer stock;

    private BigDecimal flashPrice;
}
