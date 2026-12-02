package com.shiyi.infrastructure.dao;

import com.shiyi.infrastructure.dao.po.AgentTaskPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface IAgentTaskDao {

    int insert(AgentTaskPO po);

    AgentTaskPO queryById(@Param("id") String id);

    int countActiveBySession(@Param("sessionId") String sessionId);

    int updateStatus(@Param("id") String id,
                     @Param("fromStatus") String fromStatus,
                     @Param("toStatus") String toStatus);

    int updateResult(@Param("id") String id,
                     @Param("diagnosis") String diagnosis,
                     @Param("changeId") String changeId,
                     @Param("reportId") String reportId);

    int updateContract(@Param("id") String id,
                       @Param("contractJson") String contractJson,
                       @Param("action") String action,
                       @Param("target") String target,
                       @Param("risk") String risk);
}