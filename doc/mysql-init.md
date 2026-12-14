1. 商品主表 t_product（唯一真相源）

| 字段名 | 类型与约束 | 说明 / 设计意图 |
| --- | --- | --- |
| `id` | `BIGINT PRIMARY KEY AUTO_INCREMENT` | 商品主键 |
| `title` | `VARCHAR(255) NOT NULL` | 商品标题（低频静态 → 同步 ES） |
| `brand` | `VARCHAR(64) NOT NULL` | 品牌（同步 ES） |
| `category` | `VARCHAR(64) NOT NULL` | 类目（同步 ES） |
| `price` | `DECIMAL(10, 2) NOT NULL` | 基础价（同步 ES 做价格区间过滤） |
| `sales` | `INT NOT NULL DEFAULT 0` | 累计销量 |
| `status` | `TINYINT NOT NULL DEFAULT 1` | `1`=在售，`0`=下架 |
| `version` | `BIGINT NOT NULL DEFAULT 1` | 核心：每次修改原子 `+1`，传给 ES `VersionType.External` 防乱序覆盖 |
| `update_time` | `DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3)` | 加普通索引 `idx_update_time`，供后续 24h 离线对账快速扫描 |

```sql
CREATE TABLE t_product (
    id BIGINT AUTO_INCREMENT COMMENT '商品主键',
    title VARCHAR(255) NOT NULL DEFAULT '' COMMENT '商品标题（低频静态 → 同步 ES）',
    brand VARCHAR(64) NOT NULL DEFAULT '' COMMENT '品牌（同步 ES）',
    category VARCHAR(64) NOT NULL DEFAULT '' COMMENT '类目（同步 ES）',
    price DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '基础价（同步 ES 做价格区间过滤）',
    sales INT NOT NULL DEFAULT 0 COMMENT '累计销量',
    status TINYINT NOT NULL DEFAULT 1 COMMENT ' 1=在售，0=下架',
    version BIGINT NOT NULL DEFAULT 1 COMMENT  '核心：每次修改原子 +1，传给 ES VersionType.External 防乱序覆盖',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '加普通索引 `idx_update_time`，供后续 24h 离线对账快速扫描',
    PRIMARY KEY (id),
    KEY idx_update_time(update_time)
) ENGINE = innoDB DEFAULT CHARACTER SET = utf8mb4 COMMENT '商品主表';
```

2. 本地消息表 t_sync_outbox（第 2 节用，顺手一起建好）

| 字段名 | 类型与约束 | 说明 / 设计意图 |
| --- | --- | --- |
| `id` | `BIGINT PRIMARY KEY AUTO_INCREMENT` | 事件主键 |
| `aggregate_id` | `BIGINT NOT NULL` | 业务主键 `product_id`（加普通索引） |
| `op_type` | `VARCHAR(16) NOT NULL` | 操作类型：`UPSERT` / `DELETE` |
| `biz_version` | `BIGINT NOT NULL` | 本次变更对应的商品 `version` |
| `status` | `VARCHAR(16) NOT NULL DEFAULT 'PENDING'` | `PENDING`（待发）/ `SENT`（已发）/ `DEAD`（超限死信） |
| `retry_count` | `INT NOT NULL DEFAULT 0` | 已重试次数 |
| `next_retry_time` | `DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)` | 下次允许投递时间（指数退避）；建联合索引 `(status, next_retry_time)` |
| `last_error` | `VARCHAR(512) NULL` | 最近一次投递失败原因 |
| `create_time` | `DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)` | 创建时间 |
| `update_time` | `DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3)` | 更新时间 |

```sql
CREATE TABLE t_sync_outbox (
    id BIGINT AUTO_INCREMENT COMMENT '事件主键',
    aggregate_id BIGINT NOT NULL DEFAULT 0 COMMENT '业务主键 `product_id`（加普通索引）',
    op_type VARCHAR(16) NOT NULL DEFAULT '' COMMENT '操作类型：`UPSERT` / `DELETE`',
    biz_version BIGINT NOT NULL DEFAULT 0 COMMENT '本次变更对应的商品 `version`',
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT '`PENDING`（待发）/ `SENT`（已发）/ `DEAD`（超限死信）',
    retry_count INT NOT NULL DEFAULT 0 COMMENT '最近一次投递失败原因',
    next_retry_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT ' 下次允许投递时间（指数退避）；建联合索引 `(status, next_retry_time)` ',
    last_error VARCHAR(512) NULL COMMENT '最近一次投递失败原因',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_aggregate_id(aggregate_id),
    KEY uk_status_next_retry_time(status, next_retry_time)
) ENGINE = innoDB DEFAULT CHARACTER SET = utf8mb4 COMMENT '本地消息表';
```

3. 25条商品信息插入
```sql
INSERT INTO t_product (id, title, brand, category, price, sales, status, version, update_time) VALUES
-- 一、耳机（10条：高/中/低价位 + 4品牌 + 下架 + 同销量平局 + 无“耳机”二字 + 高销量配件干扰）
(1001, '索尼 WH-1000XM5 头戴式主动降噪无线蓝牙耳机', 'Sony',   '耳机', 2299.00,  3200, 1, 1, '2026-01-12 10:15:00.000'),
(1002, '苹果 AirPods Pro 2 主动降噪无线入耳式蓝牙耳机', 'Apple',  '耳机', 1799.50,  8500, 1, 1, '2026-02-08 14:20:00.000'),
(1003, '华为 FreeBuds Pro 3 无损音质主动降噪蓝牙耳机',  'Huawei', '耳机', 1299.00,  4100, 1, 1, '2026-03-05 09:30:00.000'),
(1004, '小米入门级有线运动耳麦',                       'Xiaomi', '耳机',   99.90,  9000, 0, 1, '2026-03-19 18:00:00.000'),
(1005, '索尼 WF-1000XM5 真无线降噪豆',                 'Sony',   '耳机', 1599.00,  2700, 1, 1, '2026-04-11 11:45:00.000'),
(1006, '索尼 LinkBuds S 轻巧舒适降噪蓝牙耳机',         'Sony',   '耳机',  899.00,  4100, 1, 1, '2026-05-03 16:10:00.000'),
(1007, '苹果 AirPods 4 半入耳式无线蓝牙耳机',           'Apple',  '耳机',  999.00,  6200, 1, 1, '2026-06-18 20:00:00.000'),
(1008, '华为 FreeClip 耳夹式开放无线蓝牙耳机',         'Huawei', '耳机', 1199.00,  3800, 1, 1, '2026-07-22 13:25:00.000'),
(1009, '小米 Buds 5 Pro 旗舰降噪无线蓝牙耳机',         'Xiaomi', '耳机',  699.00,  5400, 1, 1, '2026-08-14 08:50:00.000'),
(1010, '通用耳机清洁笔 蓝牙耳机盒除尘神器',             'Misc',   '配件',   19.90, 58000, 1, 1, '2026-08-29 19:40:00.000'),

-- 二、手机（6条：高客单价 3299~8999，拉大价格分档跨度）
(1011, '苹果 iPhone 16 Pro 256G 5G智能手机',           'Apple',  '手机', 7999.00,  6400, 1, 1, '2026-09-02 10:00:00.000'),
(1012, '苹果 iPhone 16 128G 5G智能手机',               'Apple',  '手机', 5499.00,  9200, 1, 1, '2026-09-15 15:30:00.000'),
(1013, '华为 Mate 70 Pro 卫星通信旗舰手机',            'Huawei', '手机', 6999.00,  5300, 1, 1, '2026-10-01 12:00:00.000'),
(1014, '华为 Pura 70 Ultra 影像旗舰5G手机',            'Huawei', '手机', 8999.00,  2100, 1, 1, '2026-10-18 17:10:00.000'),
(1015, '小米 15 Ultra 徕卡影像旗舰智能手机',           'Xiaomi', '手机', 6499.00,  4800, 1, 1, '2026-11-05 09:20:00.000'),
(1016, '小米 Redmi K80 Pro 性能游戏手机',              'Xiaomi', '手机', 3299.00, 11200, 1, 1, '2026-11-11 00:05:00.000'),

-- 三、键鼠（5条：含下架 + 0销量新品预售）
(1017, '罗技 MX Mechanical 无线矮轴机械键盘',          'Logi',     '键鼠',  899.00,  1900, 1, 1, '2026-11-20 11:00:00.000'),
(1018, '罗技 MX Master 3S 静音无线办公鼠标',           'Logi',     '键鼠',  599.00,  7300, 1, 1, '2026-11-28 14:40:00.000'),
(1019, '罗技 G Pro X Superlight 无线游戏鼠标',         'Logi',     '键鼠',  849.00,  5100, 1, 1, '2026-12-01 16:00:00.000'),
(1020, 'Keychron K2 Pro 蓝牙无线热插拔机械键盘',       'Keychron', '键鼠',  548.00,  2600, 1, 1, DATE_SUB(NOW(3), INTERVAL 5 HOUR)),
(1021, '苹果 Magic Keyboard 妙控无线键盘',             'Apple',    '键鼠',  799.00,  1500, 0, 1, DATE_SUB(NOW(3), INTERVAL 4 HOUR)),

-- 四、配件 & 跨类干扰 + 0销量边界（均设在近几小时内，供24h对账任务精准命中）
(1022, '苹果 MagSafe 磁吸无线充电器 25W',              'Apple',  '配件',  329.00,  4600, 1, 1, DATE_SUB(NOW(3), INTERVAL 3 HOUR)),
(1023, '索尼原装头戴式耳机收纳保护硬壳包',             'Sony',   '配件',  129.00,  1400, 1, 1, DATE_SUB(NOW(3), INTERVAL 2 HOUR)),
(1024, '华为 66W 超级快充氮化镓充电头',                'Huawei', '配件',  169.00,  8800, 1, 1, DATE_SUB(NOW(3), INTERVAL 1 HOUR)),
(1025, '罗技 G915 X 旗舰无线机械键盘（新品预售）',      'Logi',   '键鼠', 1499.00,     0, 1, 1, NOW(3));
```