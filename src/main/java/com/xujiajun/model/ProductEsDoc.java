package com.xujiajun.model;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Setter
@Getter
public class ProductEsDoc {

    private Long id;

    private String title;

    private String brand;

    private String category;

    private BigDecimal price;

    private Integer sales;

    private String status;

    private Long version;

    private LocalDateTime createTime;

    private LocalDateTime update_time;
}
