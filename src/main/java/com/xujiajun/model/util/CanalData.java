package com.xujiajun.model.util;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Setter
@Getter
public class CanalData<T> {

    private String database;

    private String table;

    private String type;

    private Boolean isDdl;

    private List<T> data;
}
