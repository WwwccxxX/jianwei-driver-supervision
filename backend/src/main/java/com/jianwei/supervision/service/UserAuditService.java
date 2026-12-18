package com.jianwei.supervision.service;

import com.jianwei.supervision.common.PageResponse;
import com.jianwei.supervision.dto.user.UserAuditQueryRequest;
import com.jianwei.supervision.vo.user.UserAuditItemVO;

public interface UserAuditService {
    PageResponse<UserAuditItemVO> page(UserAuditQueryRequest request, Long operatorId);
    void updateStatus(Long id, Integer status, Long operatorId);
}
