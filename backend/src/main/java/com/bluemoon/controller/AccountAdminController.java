package com.bluemoon.controller;

import com.bluemoon.dto.account.AccountSummaryResponse;
import com.bluemoon.dto.account.ApproveRegistrationRequest;
import com.bluemoon.service.AccountAdminService;
import com.bluemoon.dto.account.PendingAccountResponse;
import com.bluemoon.dto.common.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@Validated
@RequiredArgsConstructor
public class AccountAdminController {

    private final AccountAdminService accounts;

    @GetMapping("/pending")
    public PageResponse<PendingAccountResponse> listPending(@RequestParam(defaultValue = "0") @Min(0) int page,
                                                            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return accounts.listPending(PageRequest.of(page, size, Sort.by("id")));
    }

    @PostMapping("/{id}/approval")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void approveRegistration(@PathVariable @Positive Long id,
                                    @Valid @RequestBody ApproveRegistrationRequest request) {
        accounts.approveRegistration(id, request.role());
    }

    @GetMapping
    public PageResponse<AccountSummaryResponse> listAccounts(@RequestParam(defaultValue = "0") @Min(0) int page,
                                                             @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return accounts.listAccounts(PageRequest.of(page, size, Sort.by("id")));
    }

    @PostMapping("/{id}/lock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void lockAccount(@PathVariable @Positive Long id, Principal principal) {
        accounts.lockAccount(id, principal.getName());
    }

    @PostMapping("/{id}/unlock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlockAccount(@PathVariable @Positive Long id) {
        accounts.unlockAccount(id);
    }
}
