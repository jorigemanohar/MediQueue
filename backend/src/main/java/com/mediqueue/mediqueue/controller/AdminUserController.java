package com.mediqueue.mediqueue.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mediqueue.mediqueue.dto.CreateStaffRequest;
import com.mediqueue.mediqueue.dto.UpdateUserStatusRequest;
import com.mediqueue.mediqueue.dto.UserResponse;
import com.mediqueue.mediqueue.entity.Role;
import com.mediqueue.mediqueue.security.ClientIpResolver;
import com.mediqueue.mediqueue.service.AdminUserService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    public Page<UserResponse> listUsers(@RequestParam(required = false) Role role,
                                        @RequestParam(required = false) String query,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        return adminUserService.listUsers(role, query, pageRequest(page, size));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse createStaff(@Valid @RequestBody CreateStaffRequest request,
                                    Authentication authentication,
                                    HttpServletRequest httpRequest) {
        return adminUserService.createStaff(request, authentication.getName(), ClientIpResolver.resolve(httpRequest));
    }

    @PatchMapping("/{id}/enabled")
    public UserResponse setEnabled(@PathVariable Long id,
                                   @Valid @RequestBody UpdateUserStatusRequest request,
                                   Authentication authentication,
                                   HttpServletRequest httpRequest) {
        return adminUserService.setEnabled(id, request.enabled(), authentication.getName(),
                ClientIpResolver.resolve(httpRequest));
    }

    private PageRequest pageRequest(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        return PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
    }
}
