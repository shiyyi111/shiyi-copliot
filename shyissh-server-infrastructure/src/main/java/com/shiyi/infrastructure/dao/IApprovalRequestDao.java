package com.shiyi.infrastructure.dao;

import com.shiyi.infrastructure.dao.po.ApprovalRequestPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface IApprovalRequestDao {

    int insert(ApprovalRequestPO po);

    ApprovalRequestPO queryById(@Param("id") String id);

    int updateDecision(@Param("id") String id,
                       @Param("status") String status,
                       @Param("decision") String decision,
                       @Param("planHash") String planHash,
                       @Param("decidedAt") java.time.LocalDateTime decidedAt,
                       @Param("decidedBy") String decidedBy);

    int markExpired(@Param("id") String id);

    int countAllowedByTask(@Param("taskId") String taskId);

    int countAllowedBySession(@Param("sessionId") String sessionId);
}