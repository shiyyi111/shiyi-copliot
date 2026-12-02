package com.shiyi.domain.multihost.service;

import com.shiyi.domain.multihost.model.entity.MultiHostResult;

import java.util.List;

public interface MultiHostDispatcher {

    MultiHostResult dispatch(List<String> hosts, String task, int maxConcurrency);
}