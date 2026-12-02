package com.shiyi.domain.rollback.service;

import com.shiyi.domain.change.model.entity.ChangeRequest;
import com.shiyi.domain.execute.model.entity.ExecutionContext;
import com.shiyi.domain.rollback.model.entity.RollbackResult;

import java.util.Set;

public interface RollbackExecutor {

    RollbackResult rollback(ChangeRequest change, Set<Integer> executedSeqs);

    default RollbackResult rollback(ChangeRequest change, Set<Integer> executedSeqs, ExecutionContext context) {
        return rollback(change, executedSeqs);
    }
}