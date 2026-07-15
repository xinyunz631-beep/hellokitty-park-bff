package com.example.hellokitty.order.runtime.verifier;

import com.example.hellokitty.order.mapper.VerifierAuthMapper;
import com.example.hellokitty.common.error.BizException;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * 核销应用运行时认证仓库。
 */
@Repository
public class VerifierAuthRepository {

    private final VerifierAuthMapper mapper;

    public VerifierAuthRepository(VerifierAuthMapper mapper) {
        this.mapper = mapper;
    }

    public Optional<VerifierLoginAccount> findLoginAccount(String username) {
        return Optional.ofNullable(mapper.findLoginAccountByUsername(normalizeUsername(username)));
    }

    public List<VerifierSessionRoleView> findEnabledRoles(String accountNo) {
        return mapper.findEnabledRolesByAccount(normalizeAccountNo(accountNo));
    }

    public List<VerifierPermissionView> findEnabledPermissions(String accountNo) {
        return mapper.findEnabledPermissionsByAccount(normalizeAccountNo(accountNo));
    }

    public void touchLastLogin(String accountNo) {
        mapper.touchLastLogin(normalizeAccountNo(accountNo));
    }

    private String normalizeUsername(String username) {
        if (!StringUtils.hasText(username)) {
            throw new BizException("ADMIN_ACCESS_USERNAME_EMPTY", "用户名不能为空");
        }
        return username.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeAccountNo(String accountNo) {
        if (!StringUtils.hasText(accountNo)) {
            throw new BizException("ADMIN_ACCESS_CODE_EMPTY", "accountNo 不能为空");
        }
        return accountNo.trim().toUpperCase(Locale.ROOT);
    }
}
