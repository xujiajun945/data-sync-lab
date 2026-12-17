package com.xujiajun.model.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Setter
@Getter
public class ProductDTO {

    private Long id;

    private String title;

    private String brand;

    private String category;

    private BigDecimal price;

    private Integer sales;

    private String status;

    private Integer stock;

    private BigDecimal flashPrice;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
