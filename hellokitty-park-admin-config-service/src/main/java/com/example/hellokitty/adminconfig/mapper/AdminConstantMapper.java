package com.example.hellokitty.adminconfig.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 管理后台全局常量中心 Mapper。
 */
@Mapper
public interface AdminConstantMapper {

    long countGroups(
            @Param("keyword") String keyword,
            @Param("bizDomain") String bizDomain,
            @Param("sceneCode") String sceneCode,
            @Param("configType") String configType,
            @Param("status") String status
    );

    List<GroupRow> findGroups(
            @Param("keyword") String keyword,
            @Param("bizDomain") String bizDomain,
            @Param("sceneCode") String sceneCode,
            @Param("configType") String configType,
            @Param("status") String status,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    GroupRow findGroupById(@Param("groupId") String groupId);

    GroupRow findGroupByCode(@Param("groupCode") String groupCode);

    long countGroupCodeConflicts(@Param("groupCode") String groupCode, @Param("excludeGroupId") String excludeGroupId);

    int insertGroup(
            @Param("groupId") String groupId,
            @Param("groupCode") String groupCode,
            @Param("groupName") String groupName,
            @Param("bizDomain") String bizDomain,
            @Param("sceneCode") String sceneCode,
            @Param("configType") String configType,
            @Param("controlType") String controlType,
            @Param("allowCustomItem") boolean allowCustomItem,
            @Param("allowDelete") boolean allowDelete,
            @Param("linkable") boolean linkable,
            @Param("defaultLinked") boolean defaultLinked,
            @Param("systemBuiltIn") boolean systemBuiltIn,
            @Param("status") String status,
            @Param("sortOrder") int sortOrder,
            @Param("remark") String remark,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int updateGroup(
            @Param("groupId") String groupId,
            @Param("groupName") String groupName,
            @Param("bizDomain") String bizDomain,
            @Param("sceneCode") String sceneCode,
            @Param("configType") String configType,
            @Param("controlType") String controlType,
            @Param("allowCustomItem") boolean allowCustomItem,
            @Param("allowDelete") boolean allowDelete,
            @Param("linkable") boolean linkable,
            @Param("defaultLinked") boolean defaultLinked,
            @Param("status") String status,
            @Param("sortOrder") int sortOrder,
            @Param("remark") String remark,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int softDeleteGroup(@Param("groupId") String groupId, @Param("operator") String operator, @Param("now") OffsetDateTime now);

    long countGroupItems(@Param("groupId") String groupId);

    long countGroupReferences(@Param("groupCode") String groupCode);

    long countItems(
            @Param("groupId") String groupId,
            @Param("groupCode") String groupCode,
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("includeDisabled") boolean includeDisabled
    );

    List<ItemRow> findItems(
            @Param("groupId") String groupId,
            @Param("groupCode") String groupCode,
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("includeDisabled") boolean includeDisabled,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    List<ItemRow> findItemsByGroupCode(
            @Param("groupCode") String groupCode,
            @Param("includeDisabled") boolean includeDisabled
    );

    ItemRow findItemById(@Param("itemId") String itemId);

    ItemRow findItemByGroupCodeAndItemCode(
            @Param("groupCode") String groupCode,
            @Param("itemCode") String itemCode
    );

    long countItemCodeConflicts(
            @Param("groupId") String groupId,
            @Param("itemCode") String itemCode,
            @Param("excludeItemId") String excludeItemId
    );

    int insertItem(
            @Param("itemId") String itemId,
            @Param("groupId") String groupId,
            @Param("groupCode") String groupCode,
            @Param("itemCode") String itemCode,
            @Param("label") String label,
            @Param("value") String value,
            @Param("extra") String extra,
            @Param("defaultFlag") boolean defaultFlag,
            @Param("systemBuiltIn") boolean systemBuiltIn,
            @Param("status") String status,
            @Param("sortOrder") int sortOrder,
            @Param("remark") String remark,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int updateItem(
            @Param("itemId") String itemId,
            @Param("itemCode") String itemCode,
            @Param("label") String label,
            @Param("value") String value,
            @Param("extra") String extra,
            @Param("defaultFlag") boolean defaultFlag,
            @Param("status") String status,
            @Param("sortOrder") int sortOrder,
            @Param("remark") String remark,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int clearOtherDefaultItems(
            @Param("groupId") String groupId,
            @Param("itemId") String itemId,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int softDeleteItem(@Param("itemId") String itemId, @Param("operator") String operator, @Param("now") OffsetDateTime now);

    long countItemReferences(@Param("itemId") String itemId);

    List<ReferenceRow> findReferencesByItemId(@Param("itemId") String itemId);

    record GroupRow(
            String groupId,
            String groupCode,
            String groupName,
            String bizDomain,
            String sceneCode,
            String configType,
            String controlType,
            boolean allowCustomItem,
            boolean allowDelete,
            boolean linkable,
            boolean defaultLinked,
            boolean systemBuiltIn,
            String status,
            int sortOrder,
            String remark,
            int itemCount,
            int referenceCount,
            String operatorName,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    record ItemRow(
            String itemId,
            String groupId,
            String groupCode,
            String itemCode,
            String label,
            String value,
            String extra,
            boolean defaultFlag,
            boolean systemBuiltIn,
            String status,
            int sortOrder,
            String remark,
            int referenceCount,
            String operatorName,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    record ReferenceRow(
            String referenceId,
            String sourceType,
            String sourceId,
            String sourceName,
            String groupCode,
            String itemId,
            String itemCode,
            String labelSnapshot,
            String valueSnapshot,
            boolean linked,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }
}
