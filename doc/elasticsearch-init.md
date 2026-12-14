1. 物理索引名：mall_product_v1（number_of_shards: 1，number_of_replicas: 0）
2. 绑定别名：mall_product（Java 代码全程只读写别名）
3. 严格映射："dynamic": "strict"

| 字段名 | ES 类型与参数 | 说明 |
| --- | --- | --- |
| `id` | `long` | 商品 ID（同时作为 ES 文档 `_id`） |
| `title` | `text`（`analyzer: ik_max_word`，`search_analyzer: ik_smart`） | 中文全文检索 |
| `brand` | `keyword` | 精确筛选 / 分桶 |
| `category` | `keyword` | 精确筛选 / 分桶 |
| `price` | `scaled_float`（`scaling_factor: 100`） | 金额防精度丢失 |
| `sales` | `integer` | 排序 / 加权 |
| `status` | `keyword` | 存字符串 `"1"` / `"0"` |
| `version` | `long` | 冗余存一份版本号，供第 3 节 `mget` 对账直接比对 |
| `update_time` | `date`（`format: "yyyy-MM-dd HH:mm:ss.SSS\|\|yyyy-MM-dd HH:mm:ss\|\|epoch_millis"`） | 兼容毫秒/秒/时间戳 |

