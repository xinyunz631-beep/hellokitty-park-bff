package com.example.hellokitty.order.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 小程序订单评价运行态 Mapper。
 */
@Mapper
public interface OrderReviewRuntimeMapper {

    long countMiniProgramReviews(
            @Param("memberNo") String memberNo,
            @Param("orderNo") String orderNo,
            @Param("itemId") String itemId,
            @Param("businessType") String businessType,
            @Param("reviewStatus") String reviewStatus
    );

    List<ReviewRow> findMiniProgramReviews(
            @Param("memberNo") String memberNo,
            @Param("orderNo") String orderNo,
            @Param("itemId") String itemId,
            @Param("businessType") String businessType,
            @Param("reviewStatus") String reviewStatus,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    ReviewRow findReviewByOrderAndItem(
            @Param("orderNo") String orderNo,
            @Param("itemId") String itemId,
            @Param("memberNo") String memberNo
    );

    int insertReview(
            @Param("reviewId") String reviewId,
            @Param("orderNo") String orderNo,
            @Param("itemId") String itemId,
            @Param("businessType") String businessType,
            @Param("reviewStatus") String reviewStatus,
            @Param("payload") String payload,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    record ReviewRow(
            String reviewId,
            String orderNo,
            String itemId,
            String businessType,
            String reviewStatus,
            String payload,
            String operator,
            OffsetDateTime updatedAt
    ) {
    }
}
