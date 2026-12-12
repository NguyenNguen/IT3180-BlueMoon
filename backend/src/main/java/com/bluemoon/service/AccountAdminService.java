package com.bluemoon.service;

import com.bluemoon.dto.account.AccountRole;
import com.bluemoon.dto.account.AccountSummaryResponse;
import com.bluemoon.dto.account.PendingAccountResponse;
import com.bluemoon.dto.common.PageResponse;
import org.springframework.data.domain.Pageable;
import com.bluemoon.entity.User;
import com.bluemoon.exception.BadRequestException;
import com.bluemoon.exception.DuplicateResourceException;
import com.bluemoon.exception.ResourceNotFoundException;
import com.bluemoon.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AccountAdminService {

    private final UserRepository users;

    @Transactional(readOnly = true)
    public PageResponse<PendingAccountResponse> listPending(Pageable page) {
        var pending = users.findByIsActiveFalseAndRoleIsNull(page)
                .map(user -> new PendingAccountResponse(user.getId(), user.getUsername(), user.getFullName()));
        return new PageResponse<>(pending.getContent(), pending.getNumber(), pending.getSize(), pending.getTotalElements());
    }

    @Transactional
    public void approveRegistration(Long id, AccountRole role) {
        User user = findForUpdate(id);
        if (user.getRole() != null || !Boolean.FALSE.equals(user.getIsActive())) {
            throw new DuplicateResourceException("Tài khoản không ở trạng thái chờ duyệt.");
        }
        user.setRole(role.name());
        user.setIsActive(true);
    }

    @Transactional(readOnly = true)
    public PageResponse<AccountSummaryResponse> listAccounts(Pageable page) {
        var accounts = users.findByRoleIsNotNull(page)
                .map(user -> new AccountSummaryResponse(user.getId(), user.getUsername(), user.getFullName(),
                        user.getEmail(), user.getPhone(), user.getRole(), Boolean.TRUE.equals(user.getIsActive())));
        return new PageResponse<>(accounts.getContent(), accounts.getNumber(), accounts.getSize(), accounts.getTotalElements());
    }

    @Transactional
    public void lockAccount(Long id, String currentUsername) {
        User user = findForUpdate(id);
        if (user.getUsername().equals(currentUsername)) {
            throw new BadRequestException("Không thể tự khóa tài khoản của chính mình.");
        }
        if (user.getRole() == null || !Boolean.TRUE.equals(user.getIsActive())) {
            throw new DuplicateResourceException("Tài khoản không ở trạng thái hoạt động.");
        }
        user.setIsActive(false);
    }

    @Transactional
    public void unlockAccount(Long id) {
        User user = findForUpdate(id);
        if (user.getRole() == null || !Boolean.FALSE.equals(user.getIsActive())) {
            throw new DuplicateResourceException("Tài khoản không ở trạng thái bị khóa.");
        }
        user.setIsActive(true);
    }

    private User findForUpdate(Long id) {
        return users.findForUpdateById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản."));
    }
}
