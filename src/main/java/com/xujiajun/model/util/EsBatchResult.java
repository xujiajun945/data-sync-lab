package com.xujiajun.model.util;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class EsBatchResult {

    private Integer batchSize;

    private Integer successCount;

    private Integer failCount;

    private Integer conflictCount;

    public EsBatchResult(Integer batchSize, Integer successCount, Integer failCount, Integer conflictCount) {
        this.batchSize = batchSize;
        this.successCount = successCount;
        this.failCount = failCount;
        this.conflictCount = conflictCount;
    }

    public static EsBatchResult empty() {
        return new EsBatchResult(0, 0, 0, 0);
    }

    public void merge(EsBatchResult... results) {
        for (EsBatchResult result : results) {
            this.batchSize += result.batchSize;
            this.successCount += result.successCount;
            this.failCount += result.failCount;
            this.conflictCount += result.conflictCount;
        }
    }
}
