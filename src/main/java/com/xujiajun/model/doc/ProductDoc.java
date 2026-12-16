package com.xujiajun.model.doc;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Setter
@Getter
public class ProductDoc {

    private String id;

    private String title;

    private String brand;

    private String category;

    private BigDecimal price;

    private Integer sales;

    private String status;

    private Long version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
