
package com.moadakku.admin.controller;

import com.moadakku.admin.service.AdminService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/admin")
public class AdminController {
    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping
    public String getDashboard(Model model) {
        model.addAttribute("dashboard", adminService.getDashboard());
        return "admin/dashboard";
    }

}
