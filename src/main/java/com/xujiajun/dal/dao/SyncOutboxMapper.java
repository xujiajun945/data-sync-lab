package com.xujiajun.dal.dao;

import com.xujiajun.model.SyncOutbox;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface SyncOutboxMapper {

    int insert(SyncOutbox outbox);

    List<SyncOutbox> schedulingList(int number);

    int updateById(SyncOutbox newOutbox);

    SyncOutbox getById(Long id);
}
