package com.jianwei.supervision.service;

import com.jianwei.supervision.common.PageResponse;
import com.jianwei.supervision.dto.violation.ViolationAppealRequest;
import com.jianwei.supervision.dto.violation.ViolationAppealReviewRequest;
import com.jianwei.supervision.dto.violation.ViolationCreateRequest;
import com.jianwei.supervision.dto.violation.ViolationQueryRequest;
import com.jianwei.supervision.vo.violation.ViolationManageItemVO;
import com.jianwei.supervision.vo.violation.ViolationClipExportVO;
import com.jianwei.supervision.vo.violation.ViolationPlaybackVO;
import com.jianwei.supervision.vo.violation.ViolationStatsVO;

public interface ViolationManageService {
    PageResponse<ViolationManageItemVO> page(ViolationQueryRequest request, Long operatorId);
    ViolationStatsVO stats(Long operatorId);
    ViolationPlaybackVO playback(Long id, Long operatorId);
    ViolationClipExportVO exportClip(Long id, Long operatorId);
    void create(ViolationCreateRequest request, Long operatorId);
    void delete(Long id, Long operatorId);
    void submitAppeal(Long id, ViolationAppealRequest request, Long operatorId);
    void reviewAppeal(Long appealId, ViolationAppealReviewRequest request, Long operatorId);
}
