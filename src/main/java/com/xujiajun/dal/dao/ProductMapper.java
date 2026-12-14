package com.xujiajun.dal.dao;

import com.xujiajun.model.ProductEsDoc;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

@Mapper
public interface ProductMapper {

    @Update("UPDATE data_sync_lab.t_product SET price = #{newPrice}, version = version + 1 WHERE id = #{productId}")
    void updatePriceByVersion(@Param("productId") Long productId, @Param("newPrice") BigDecimal newPrice);

    @Select("SELECT * FROM data_sync_lab.t_product WHERE id = #{productId}")
    ProductEsDoc getById(@Param("productId") Long productId);
}
