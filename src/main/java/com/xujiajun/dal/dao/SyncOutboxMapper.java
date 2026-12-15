package com.xujiajun.dal.dao;

import com.xujiajun.model.SyncOutbox;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface SyncOutboxMapper {

    void insert(SyncOutbox outbox);

    List<SyncOutbox> SchedulingList(int number);

    void updateById(SyncOutbox newOutbox);
}
