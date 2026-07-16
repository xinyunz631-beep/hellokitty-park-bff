package com.example.hellokitty.menu.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 小程序广告配置 MyBatis Mapper。
 */
@Mapper
public interface MiniProgramAdRuntimeMapper {

    long countPages(
            @Param("keyword") String keyword,
            @Param("pageCode") String pageCode,
            @Param("status") String status
    );

    List<PageRow> findPageRows(
            @Param("keyword") String keyword,
            @Param("pageCode") String pageCode,
            @Param("status") String status,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    PageRow findPageRow(@Param("pageCode") String pageCode);

    PageRow findPageRowByIdentity(@Param("identity") String identity);

    PageRow findVisiblePageRow(@Param("pageCode") String pageCode);

    int upsertPage(
            @Param("pageNo") String pageNo,
            @Param("pageCode") String pageCode,
            @Param("pageName") String pageName,
            @Param("fieldConfig") String fieldConfig,
            @Param("sortOrder") int sortOrder,
            @Param("status") String status,
            @Param("description") String description,
            @Param("createdBy") String createdBy,
            @Param("updatedBy") String updatedBy,
            @Param("now") OffsetDateTime now
    );

    int updatePageStatus(
            @Param("pageCode") String pageCode,
            @Param("status") String status,
            @Param("updatedBy") String updatedBy
    );

    int deletePage(
            @Param("pageCode") String pageCode,
            @Param("updatedBy") String updatedBy
    );

    long countSlots(
            @Param("keyword") String keyword,
            @Param("pageId") String pageId,
            @Param("pageCode") String pageCode,
            @Param("status") String status
    );

    List<SlotRow> findSlotRows(
            @Param("keyword") String keyword,
            @Param("pageId") String pageId,
            @Param("pageCode") String pageCode,
            @Param("status") String status,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    List<SlotRow> findSlotsByPageCode(@Param("pageCode") String pageCode);

    List<SlotRow> findVisibleSlotsByPageCode(@Param("pageCode") String pageCode);

    SlotRow findSlotRow(@Param("slotCode") String slotCode);

    SlotRow findSlotRowByIdentity(@Param("identity") String identity);

    SlotRow findVisibleSlotRow(@Param("slotCode") String slotCode);

    int upsertSlot(
            @Param("slotNo") String slotNo,
            @Param("pageCode") String pageCode,
            @Param("slotCode") String slotCode,
            @Param("slotName") String slotName,
            @Param("fieldConfig") String fieldConfig,
            @Param("sortOrder") int sortOrder,
            @Param("status") String status,
            @Param("description") String description,
            @Param("createdBy") String createdBy,
            @Param("updatedBy") String updatedBy,
            @Param("now") OffsetDateTime now
    );

    int updateSlotStatus(
            @Param("slotCode") String slotCode,
            @Param("status") String status,
            @Param("updatedBy") String updatedBy
    );

    int deleteSlot(
            @Param("pageCode") String pageCode,
            @Param("slotCode") String slotCode,
            @Param("updatedBy") String updatedBy
    );

    long countAds(
            @Param("keyword") String keyword,
            @Param("pageId") String pageId,
            @Param("pageCode") String pageCode,
            @Param("slotId") String slotId,
            @Param("status") String status
    );

    List<AdRow> findAdRows(
            @Param("keyword") String keyword,
            @Param("pageId") String pageId,
            @Param("pageCode") String pageCode,
            @Param("slotId") String slotId,
            @Param("status") String status,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    List<AdRow> findAdRowsByPageCode(@Param("pageCode") String pageCode);

    List<AdRow> findVisibleAdRowsByPageCode(@Param("pageCode") String pageCode);

    List<AdRow> findVisibleAdRowsBySlotCode(@Param("slotCode") String slotCode);

    List<AdRow> findAdRowsByAdNos(@Param("adNos") List<String> adNos);

    AdRow findAdRow(@Param("adNo") String adNo);

    AdRow findAdRowByIdentity(@Param("identity") String identity);

    AdRow findVisibleAdRowByIdentity(@Param("identity") String identity);

    int upsertAd(
            @Param("adNo") String adNo,
            @Param("pageCode") String pageCode,
            @Param("slotCode") String slotCode,
            @Param("adName") String adName,
            @Param("title") String title,
            @Param("subtitle") String subtitle,
            @Param("content") String content,
            @Param("richText") String richText,
            @Param("imageUrl") String imageUrl,
            @Param("mobileImageUrl") String mobileImageUrl,
            @Param("backgroundImage") String backgroundImage,
            @Param("materialImage") String materialImage,
            @Param("iconImage") String iconImage,
            @Param("jumpType") String jumpType,
            @Param("jumpTarget") String jumpTarget,
            @Param("jumpMiniProgramAppId") String jumpMiniProgramAppId,
            @Param("sortOrder") int sortOrder,
            @Param("status") String status,
            @Param("effectiveAt") OffsetDateTime effectiveAt,
            @Param("expiredAt") OffsetDateTime expiredAt,
            @Param("description") String description,
            @Param("createdBy") String createdBy,
            @Param("updatedBy") String updatedBy,
            @Param("now") OffsetDateTime now
    );

    int updateAdStatus(
            @Param("adNo") String adNo,
            @Param("status") String status,
            @Param("updatedBy") String updatedBy
    );

    int deleteAd(
            @Param("adNo") String adNo,
            @Param("updatedBy") String updatedBy
    );

    int updateAdSort(
            @Param("adNo") String adNo,
            @Param("sortOrder") int sortOrder,
            @Param("updatedBy") String updatedBy
    );

    int upsertAdLike(
            @Param("likeNo") String likeNo,
            @Param("adNo") String adNo,
            @Param("userKey") String userKey,
            @Param("liked") boolean liked,
            @Param("now") OffsetDateTime now
    );

    long countAdLikes(@Param("adNo") String adNo);

    long countAdLikeByUser(
            @Param("adNo") String adNo,
            @Param("userKey") String userKey
    );

    long countPage(@Param("pageCode") String pageCode);

    long countSlot(@Param("pageCode") String pageCode, @Param("slotCode") String slotCode);

    record PageRow(
            String id,
            String pageNo,
            String pageCode,
            String pageName,
            String fieldConfig,
            int sortOrder,
            String status,
            String description,
            String createdBy,
            String updatedBy,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    record SlotRow(
            String id,
            String slotNo,
            String pageCode,
            String pageName,
            String slotCode,
            String slotName,
            String fieldConfig,
            int sortOrder,
            String status,
            String description,
            String createdBy,
            String updatedBy,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    record AdRow(
            String id,
            String adNo,
            String pageCode,
            String pageId,
            String pageName,
            String slotCode,
            String slotId,
            String slotName,
            String adName,
            String title,
            String subtitle,
            String content,
            String richText,
            String imageUrl,
            String mobileImageUrl,
            String backgroundImage,
            String materialImage,
            String iconImage,
            String jumpType,
            String jumpTarget,
            String jumpMiniProgramAppId,
            int sortOrder,
            String status,
            OffsetDateTime effectiveAt,
            OffsetDateTime expiredAt,
            String description,
            String createdBy,
            String updatedBy,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }
}
