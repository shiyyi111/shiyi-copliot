package com.shiyi.domain.verify.model.entity;

import com.shiyi.domain.verify.model.valobj.CheckType;
import com.shiyi.domain.verify.model.valobj.OnFail;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class VerificationCheck {

    private String id;

    private CheckType type;

    private String target;

    private String expected;

    private int timeoutMs;

    private OnFail onFail;
}