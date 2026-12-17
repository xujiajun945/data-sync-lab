package com.xujiajun.model.doc;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Setter
@Getter
public class ProductDoc {

    private Long id;

    private String title;

    private String brand;

    private String category;

    private BigDecimal price;

    private Integer sales;

    private String status;

    private Long version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    public static final class Field {
        public static final String ID = "id";
        public static final String TITLE = "title";
        public static final String BRAND = "brand";
        public static final String CATEGORY = "category";
        public static final String PRICE = "price";
        public static final String SALES = "sales";
        public static final String STATUS = "status";
        public static final String VERSION = "version";
        public static final String CREATE_TIME = "create_time";
        public static final String UPDATE_TIME = "update_time";
    }
}
