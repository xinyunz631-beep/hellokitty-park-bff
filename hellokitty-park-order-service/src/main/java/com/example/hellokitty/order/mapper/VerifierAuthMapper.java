package com.example.hellokitty.order.mapper;

import com.example.hellokitty.order.runtime.verifier.VerifierLoginAccount;
import com.example.hellokitty.order.runtime.verifier.VerifierPermissionView;
import com.example.hellokitty.order.runtime.verifier.VerifierSessionRoleView;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 核销应用运行时认证 Mapper。
 */
@Mapper
public interface VerifierAuthMapper {

    VerifierLoginAccount findLoginAccountByUsername(@Param("username") String username);

    List<VerifierSessionRoleView> findEnabledRolesByAccount(@Param("accountNo") String accountNo);

    List<VerifierPermissionView> findEnabledPermissionsByAccount(@Param("accountNo") String accountNo);

    int touchLastLogin(@Param("accountNo") String accountNo);
}
