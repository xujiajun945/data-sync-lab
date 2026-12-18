package com.xujiajun.dal.dao;

import com.xujiajun.model.Product;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface ProductMapper {

    @Update("UPDATE data_sync_lab.t_product SET price = #{newPrice}, version = version + 1 WHERE id = #{productId}")
    int updatePriceByVersion(@Param("productId") Long productId, @Param("newPrice") BigDecimal newPrice);

    @Select("SELECT * FROM data_sync_lab.t_product WHERE id = #{productId}")
    Product getById(@Param("productId") Long productId);

    List<Product> selectBatch(@Param("start") long start, @Param("batchSize") int batchSize);

    List<Product> selectByUpdateTime(@Param("startTime") LocalDateTime startTime,
                                     @Param("start") long start,
                                     @Param("batchSize") int batchSize);

    List<Product> listByIds(@Param("ids") List<Long> ids);
}
