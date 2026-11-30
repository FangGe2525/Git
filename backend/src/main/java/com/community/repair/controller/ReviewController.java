package com.community.repair.controller;

import com.community.repair.common.ApiResponse;
import com.community.repair.common.SecurityUtils;
import com.community.repair.dto.CreateReviewRequest;
import com.community.repair.dto.FollowUpRequest;
import com.community.repair.dto.PageResponse;
import com.community.repair.dto.ReviewQuery;
import com.community.repair.dto.ReviewStats;
import com.community.repair.dto.ReviewVO;
import com.community.repair.service.ReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    /** 业主对已完成工单提交评价 */
    @PostMapping("/tickets/{id}/review")
    public ApiResponse<ReviewVO> submit(@PathVariable Long id, @Valid @RequestBody CreateReviewRequest request) {
        return ApiResponse.ok(reviewService.submit(id, request, SecurityUtils.current()));
    }

    /** 评价列表（管理端） */
    @GetMapping("/reviews")
    @PreAuthorize("hasAnyRole('CS','COMMUNITY')")
    public ApiResponse<PageResponse<ReviewVO>> list(@ModelAttribute ReviewQuery query) {
        return ApiResponse.ok(reviewService.list(query));
    }

    /** 评价统计（管理端） */
    @GetMapping("/reviews/stats")
    @PreAuthorize("hasAnyRole('CS','COMMUNITY')")
    public ApiResponse<ReviewStats> stats() {
        return ApiResponse.ok(reviewService.stats());
    }

    /** 客服回访：记录内容并清掉待回访标记 */
    @PostMapping("/reviews/{id}/follow-up")
    @PreAuthorize("hasAnyRole('CS','COMMUNITY')")
    public ApiResponse<ReviewVO> followUp(@PathVariable Long id, @Valid @RequestBody FollowUpRequest request) {
        return ApiResponse.ok(reviewService.followUp(id, request.getContent(), SecurityUtils.current()));
    }
}
