package com.mediqueue.mediqueue.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mediqueue.mediqueue.dto.DepartmentRequest;
import com.mediqueue.mediqueue.dto.DepartmentResponse;
import com.mediqueue.mediqueue.dto.UpdateUserStatusRequest;
import com.mediqueue.mediqueue.security.ClientIpResolver;
import com.mediqueue.mediqueue.service.DepartmentService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminDepartmentController {

    private final DepartmentService departmentService;

    public AdminDepartmentController(DepartmentService departmentService) {
        this.departmentService = departmentService;
    }

    @GetMapping("/departments")
    public List<DepartmentResponse> listDepartments(@RequestParam Long branchId) {
        return departmentService.listDepartments(branchId);
    }

    @PostMapping("/branches/{branchId}/departments")
    @ResponseStatus(HttpStatus.CREATED)
    public DepartmentResponse createDepartment(@PathVariable Long branchId,
                                               @Valid @RequestBody DepartmentRequest request,
                                               Authentication authentication,
                                               HttpServletRequest httpRequest) {
        return departmentService.createDepartment(branchId, request, authentication.getName(),
                ClientIpResolver.resolve(httpRequest));
    }

    @PutMapping("/departments/{id}")
    public DepartmentResponse updateDepartment(@PathVariable Long id,
                                               @Valid @RequestBody DepartmentRequest request,
                                               Authentication authentication,
                                               HttpServletRequest httpRequest) {
        return departmentService.updateDepartment(id, request, authentication.getName(),
                ClientIpResolver.resolve(httpRequest));
    }

    @PatchMapping("/departments/{id}/enabled")
    public DepartmentResponse setDepartmentEnabled(@PathVariable Long id,
                                                   @Valid @RequestBody UpdateUserStatusRequest request,
                                                   Authentication authentication,
                                                   HttpServletRequest httpRequest) {
        return departmentService.setDepartmentEnabled(id, request.enabled(), authentication.getName(),
                ClientIpResolver.resolve(httpRequest));
    }
}
