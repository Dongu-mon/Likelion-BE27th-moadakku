
package com.moadakku.admin.controller;

import com.moadakku.admin.service.AdminService;
import com.moadakku.product.enums.ProductCategory;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {
    private final AdminService adminService;

    @GetMapping
    public String getDashboard(Model model) {
        model.addAttribute("dashboard", adminService.getDashboard());
        return "admin/dashboard";
    }

    @GetMapping("/users")
    public String getUsers(
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) String status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        Model model
    ){
        model.addAttribute("users", adminService.getUsers(keyword, status, page, size));
        model.addAttribute("keyword", keyword);
        model.addAttribute("status", status);
        return "admin/users";

    }

    @GetMapping("/products")
    public String getProducts(
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) String category,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        Model model
    ) {
        model.addAttribute("products", adminService.getProducts(keyword, category, page, size));
        model.addAttribute("keyword", keyword);
        model.addAttribute("category", category);
        model.addAttribute("categories", ProductCategory.values());
        return "admin/products";
    }

    @GetMapping("/products/new")
    public String newProductForm(Model model) {
        model.addAttribute("categories", ProductCategory.values());
        return "admin/product-new";
    }

    @GetMapping("/products/{productId}")
    public String editProductForm(@PathVariable Integer productId, Model model) {
        model.addAttribute("product", adminService.getProduct(productId));
        model.addAttribute("categories", ProductCategory.values());
        return "admin/product-edit";
    }

    @GetMapping("/products/{productId}/tags")
    public String productTags(@PathVariable Integer productId, Model model) {
        model.addAttribute("product", adminService.getProduct(productId));
        model.addAttribute("colors", adminService.getColorOptions());
        model.addAttribute("themes", adminService.getThemeOptions());
        return "admin/product-tags";
    }


}
