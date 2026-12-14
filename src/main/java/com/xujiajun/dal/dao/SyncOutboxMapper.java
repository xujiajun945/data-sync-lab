package com.xujiajun.dal.dao;

import com.xujiajun.model.SyncOutbox;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SyncOutboxMapper {

    void insert(SyncOutbox outbox);
}
